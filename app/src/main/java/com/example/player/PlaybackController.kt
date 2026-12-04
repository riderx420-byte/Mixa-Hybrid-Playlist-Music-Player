package com.example.player

import android.content.ComponentName
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import coil.imageLoader
import coil.request.ImageRequest
import com.example.data.innertube.InnerTubeClient
import com.example.data.repository.MusicRepository
import com.example.data.streams.StreamQualityResolver
import com.example.domain.model.AudioQualityTier
import com.example.domain.model.PlaybackProgress
import com.example.domain.model.PlaybackState
import com.example.domain.model.PreferredStreamQuality
import com.example.domain.model.RepeatModeState
import com.example.domain.model.Track
import com.example.domain.model.TrackSource
import com.example.domain.model.formatSampleRateKhz
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class PlaybackController(
    private val context: Context,
    private val repository: MusicRepository,
    private val innerTubeClient: InnerTubeClient,
    private val audioEffectsManager: AudioEffectsManager? = null
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var progressJob: Job? = null
    private var recoveryJob: Job? = null
    private var preResolveJob: Job? = null
    private var artworkUpgradeJob: Job? = null
    private var lastPreResolvedKey: String? = null
    private var lastArtworkCheckedTrackId: String? = null
    private val upgradedArtworkByTrackId = java.util.concurrent.ConcurrentHashMap<String, String>()
    private var pendingQueue: Pair<List<Track>, Int>? = null
    private var radioSeedIds = hashSetOf<String>()

    private val streamErrorHandler = StreamErrorHandler(innerTubeClient)

    @Volatile
    private var preferOpusSetting: Boolean = true

    @Volatile
    private var autoSkipBrokenSetting: Boolean = false

    @Volatile
    private var isYoutubeSignedInSetting: Boolean = false

    @Volatile
    private var preferredStreamQualitySetting: PreferredStreamQuality = PreferredStreamQuality.AUTO_BEST

    @Volatile
    private var directFloatPcmBypassEqSetting: Boolean = false

    @Volatile
    private var isRecoveringStream: Boolean = false

    private val _playbackState = MutableStateFlow(PlaybackState())
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    private val _playbackProgress = MutableStateFlow(PlaybackProgress())
    val playbackProgress: StateFlow<PlaybackProgress> = _playbackProgress.asStateFlow()

    init {
        scope.launch {
            SonoraPlaybackService.resolvedStreamFlow.collect { res ->
                if (res != null) {
                    val current = _playbackState.value.currentTrack
                    if (current?.videoId == res.videoId) {
                        _playbackState.update {
                            it.copy(
                                activeStreamInfo = "${res.codecLabel} • ${res.bitrateKbps} KBPS • ${res.clientLabel}"
                            )
                        }
                    }
                }
            }
        }
        scope.launch {
            SonoraPlaybackService.resolvedExtensionFlow.collect { res ->
                if (res != null) {
                    _playbackState.update { state ->
                        val active = state.currentTrack
                        if (active?.source == TrackSource.EXTENSION) {
                            val updatedTrack = active.copy(
                                variants = if (res.variants.isNotEmpty()) res.variants else active.variants,
                                activeVariantId = active.activeVariantId ?: res.variants.firstOrNull()?.id,
                                resolvedByExtensionId = res.resolvedByExtensionId ?: active.resolvedByExtensionId
                            )
                            val updatedInfo = buildExtensionStreamBanner(updatedTrack, state.audioTelemetry, res.resolvedByLabel)
                            state.copy(
                                currentTrack = updatedTrack,
                                activeStreamInfo = updatedInfo
                            )
                        } else {
                            state
                        }
                    }
                }
            }
        }
        scope.launch {
            SonoraPlaybackService.audioTelemetryFlow.collect { telemetry ->
                if (telemetry != null) {
                    _playbackState.update { state ->
                        val activeTrack = state.currentTrack
                        val updatedStreamInfo = when (activeTrack?.source) {
                            TrackSource.DIRECT_STREAM -> buildDirectStreamBanner(activeTrack, telemetry)
                            TrackSource.EXTENSION -> buildExtensionStreamBanner(activeTrack, telemetry, null)
                            else -> state.activeStreamInfo
                        }
                        state.copy(
                            audioTelemetry = telemetry,
                            activeStreamInfo = updatedStreamInfo
                        )
                    }
                }
            }
        }
        scope.launch {
            repository.userSettings.collect { settings ->
                preferOpusSetting = settings.preferOpusStream
                autoSkipBrokenSetting = settings.autoSkipBrokenTracks
                isYoutubeSignedInSetting = settings.isYoutubeSignedIn
                preferredStreamQualitySetting = settings.preferredStreamQuality
                directFloatPcmBypassEqSetting = settings.directFloatPcmBypassEq
                updateDirectPcmBypassState(_playbackState.value.currentTrack)
            }
        }
    }

    fun connect() {
        if (controllerFuture != null) return
        val sessionToken = SessionToken(
            context,
            ComponentName(context, SonoraPlaybackService::class.java)
        )
        val future = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching {
                    val controller = future.get()
                    mediaController = controller
                    attachPlayerListener(controller)
                    syncFromPlayer(controller)
                    pendingQueue?.let { (tracks, startIndex) ->
                        pendingQueue = null
                        playTracksInternal(controller, tracks, startIndex)
                    }
                }
            },
            MoreExecutors.directExecutor()
        )
    }

    fun disconnect() {
        progressJob?.cancel()
        recoveryJob?.cancel()
        preResolveJob?.cancel()
        artworkUpgradeJob?.cancel()
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        mediaController = null
    }

    fun playTracks(tracks: List<Track>, startIndex: Int = 0, enableAutoRadio: Boolean = false) {
        if (tracks.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        val unmeteredWifi = isUnmeteredWifi()
        val resolvedTracks = tracks.map { track ->
            StreamQualityResolver.applyPolicyToTrack(
                track = track,
                isUnmeteredWifi = unmeteredWifi,
                preference = preferredStreamQualitySetting
            )
        }
        val target = resolvedTracks[safeIndex]

        recoveryJob?.cancel()
        isRecoveringStream = false
        streamErrorHandler.resetAll()
        _playbackState.update {
            it.copy(
                isRadioActive = enableAutoRadio && target.source == TrackSource.YOUTUBE,
                radioSeedTitle = if (enableAutoRadio) target.title else null,
                errorMessage = null,
                streamError = null
            )
        }
        radioSeedIds.clear()
        resolvedTracks.mapNotNullTo(radioSeedIds) { it.videoId }

        val controller = mediaController
        if (controller == null) {
            pendingQueue = resolvedTracks to safeIndex
            connect()
            return
        }
        playTracksInternal(controller, resolvedTracks, safeIndex)
    }

    fun switchStreamVariant(
        variantId: String,
        trackOverride: Track? = null,
        targetIndexOverride: Int? = null
    ) {
        val controller = mediaController ?: return
        val idx = targetIndexOverride ?: controller.currentMediaItemIndex
        if (idx !in 0 until controller.mediaItemCount) return
        val currentTrack = trackOverride
            ?: Track.fromMediaItem(controller.getMediaItemAt(idx))
            ?: _playbackState.value.currentTrack
            ?: return

        if (currentTrack.source == TrackSource.YOUTUBE && !currentTrack.videoId.isNullOrBlank()) {
            val useOpus = variantId == "yt_opus"
            val vid = currentTrack.videoId
            val resumePos = controller.currentPosition.coerceAtLeast(0L)
            launchStreamRecovery(
                controller = controller,
                targetIndex = idx,
                track = currentTrack,
                videoId = vid,
                resumePositionMs = resumePos,
                decision = RecoveryDecision.RetryStream(
                    preferOpus = useOpus,
                    allowHlsFallback = true,
                    purgeVideoCache = true,
                    statusHint = if (useOpus) "Switching to Opus 160 kbps…" else "Switching to AAC / HLS…"
                )
            )
            return
        }

        val targetVariant = currentTrack.variants.firstOrNull { it.id == variantId } ?: return
        val updatedTrack = StreamQualityResolver.applyPolicyToTrack(
            track = currentTrack,
            isUnmeteredWifi = isUnmeteredWifi(),
            preference = preferredStreamQualitySetting,
            explicitVariantId = targetVariant.id
        )
        val resumePos = if (updatedTrack.isLiveStream) 0L else controller.currentPosition.coerceAtLeast(0L)

        recoveryJob?.cancel()
        isRecoveringStream = false
        controller.replaceMediaItem(idx, updatedTrack.toMediaItem())
        controller.seekTo(idx, resumePos)
        controller.prepare()
        controller.play()
        syncFromPlayer(controller)
    }

    fun startRadio(seedTrack: Track) {
        val videoId = seedTrack.videoId ?: return
        _playbackState.update {
            it.copy(
                isRadioActive = true,
                isLoadingRadio = true,
                radioSeedTitle = seedTrack.title,
                errorMessage = null,
                streamError = null
            )
        }
        playTracks(listOf(seedTrack), startIndex = 0, enableAutoRadio = true)
        fetchAndAppendRadioTracks(videoId)
    }

    fun playNext(track: Track) {
        val controller = mediaController
        val resolved = StreamQualityResolver.applyPolicyToTrack(
            track = track,
            isUnmeteredWifi = isUnmeteredWifi(),
            preference = preferredStreamQualitySetting
        )
        if (controller == null || controller.mediaItemCount == 0) {
            playTracks(listOf(resolved), 0)
            return
        }
        val insertIndex = (controller.currentMediaItemIndex + 1)
            .coerceAtMost(controller.mediaItemCount)
        controller.addMediaItem(insertIndex, resolved.toMediaItem())
        syncFromPlayer(controller)
    }

    fun addToQueue(track: Track) {
        val controller = mediaController
        val resolved = StreamQualityResolver.applyPolicyToTrack(
            track = track,
            isUnmeteredWifi = isUnmeteredWifi(),
            preference = preferredStreamQualitySetting
        )
        if (controller == null || controller.mediaItemCount == 0) {
            playTracks(listOf(resolved), 0)
            return
        }
        controller.addMediaItem(resolved.toMediaItem())
        syncFromPlayer(controller)
    }

    fun skipToQueueIndex(index: Int) {
        val controller = mediaController ?: return
        if (index in 0 until controller.mediaItemCount) {
            recoveryJob?.cancel()
            isRecoveringStream = false
            _playbackState.update { it.copy(errorMessage = null, streamError = null) }
            controller.seekTo(index, 0L)
            controller.prepare()
            controller.play()
            syncFromPlayer(controller)
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val controller = mediaController ?: return
        val count = controller.mediaItemCount
        if (fromIndex == toIndex || fromIndex !in 0 until count || toIndex !in 0 until count) return
        runCatching {
            controller.moveMediaItem(fromIndex, toIndex)
            syncFromPlayer(controller)
        }
    }

    fun removeQueueItem(index: Int) {
        val controller = mediaController ?: return
        if (index in 0 until controller.mediaItemCount) {
            runCatching {
                controller.removeMediaItem(index)
                syncFromPlayer(controller)
            }
        }
    }

    fun togglePlayPause() {
        val controller = mediaController ?: return
        if (controller.isPlaying) {
            controller.pause()
        } else {
            val hasActiveError = _playbackState.value.streamError != null ||
                _playbackState.value.errorMessage != null
            if (hasActiveError) {
                retryCurrentTrack(forceAlternateFormat = false)
                return
            }
            _playbackState.update { it.copy(errorMessage = null, streamError = null) }
            if (controller.playbackState == Player.STATE_IDLE && controller.mediaItemCount > 0) {
                controller.prepare()
            }
            controller.play()
        }
    }

    fun skipNext() {
        val controller = mediaController ?: return
        if (controller.hasNextMediaItem()) {
            recoveryJob?.cancel()
            isRecoveringStream = false
            _playbackState.update { it.copy(errorMessage = null, streamError = null) }
            controller.seekToNextMediaItem()
            controller.prepare()
            controller.play()
        }
    }

    fun skipPrevious() {
        val controller = mediaController ?: return
        recoveryJob?.cancel()
        isRecoveringStream = false
        _playbackState.update { it.copy(errorMessage = null, streamError = null) }
        if (controller.currentPosition > 3500L) {
            controller.seekTo(0L)
        } else if (controller.hasPreviousMediaItem()) {
            controller.seekToPreviousMediaItem()
            controller.prepare()
            controller.play()
        } else {
            controller.seekTo(0L)
        }
    }

    fun seekTo(positionMs: Long) {
        val controller = mediaController ?: return
        if (_playbackState.value.currentTrack?.isLiveStream == true) return
        val clamped = positionMs.coerceAtLeast(0L)
        controller.seekTo(clamped)
        _playbackProgress.update { it.copy(positionMs = clamped) }
    }

    fun toggleShuffle() {
        val controller = mediaController ?: return
        controller.shuffleModeEnabled = !controller.shuffleModeEnabled
        syncFromPlayer(controller)
    }

    fun cycleRepeatMode() {
        val controller = mediaController ?: return
        controller.repeatMode = when (controller.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        syncFromPlayer(controller)
    }

    fun setAutoRadioEnabled(enabled: Boolean) {
        _playbackState.update {
            it.copy(
                isRadioActive = enabled,
                radioSeedTitle = if (enabled) it.currentTrack?.title else null
            )
        }
        if (enabled) {
            checkAndTriggerAutoRadio()
        }
    }

    fun retryCurrentTrack(forceAlternateFormat: Boolean = false) {
        val controller = mediaController ?: return
        val idx = controller.currentMediaItemIndex
        val currentTrack = if (idx in 0 until controller.mediaItemCount) {
            Track.fromMediaItem(controller.getMediaItemAt(idx))
        } else {
            null
        } ?: _playbackState.value.currentTrack ?: return
        val resumePos = if (currentTrack.isLiveStream) 0L else _playbackProgress.value.positionMs.coerceAtLeast(0L)
        val videoId = currentTrack.videoId

        streamErrorHandler.resetAttempts(currentTrack.id)

        if (currentTrack.source == TrackSource.DIRECT_STREAM || currentTrack.source == TrackSource.EXTENSION) {
            if (currentTrack.source == TrackSource.EXTENSION) {
                repository.clearStreamCache()
            }
            if (forceAlternateFormat) {
                val downgrade = StreamQualityResolver.downgradeVariant(currentTrack)
                if (downgrade != null) {
                    switchStreamVariant(downgrade.id, trackOverride = currentTrack, targetIndexOverride = idx)
                    return
                }
            }
            _playbackState.update {
                it.copy(isBuffering = true, errorMessage = null, streamError = null)
            }
            if (idx in 0 until controller.mediaItemCount) {
                controller.replaceMediaItem(idx, currentTrack.toMediaItem())
                controller.seekTo(idx, resumePos)
            }
            controller.prepare()
            controller.play()
            return
        }

        if (currentTrack.source != TrackSource.YOUTUBE || videoId.isNullOrBlank()) {
            _playbackState.update {
                it.copy(isBuffering = true, errorMessage = null, streamError = null)
            }
            if (idx in 0 until controller.mediaItemCount) {
                controller.seekTo(idx, resumePos)
            }
            controller.prepare()
            controller.play()
            return
        }

        innerTubeClient.clearFailedUrlsForVideo(videoId)
        val decision = if (forceAlternateFormat) {
            RecoveryDecision.RetryStream(
                preferOpus = !preferOpusSetting,
                allowHlsFallback = true,
                purgeVideoCache = true,
                statusHint = "Switching to AAC / HLS stream…"
            )
        } else {
            RecoveryDecision.RetryStream(
                preferOpus = preferOpusSetting,
                allowHlsFallback = true,
                purgeVideoCache = true,
                statusHint = "Retrying stream connection…"
            )
        }
        launchStreamRecovery(controller, idx, currentTrack, videoId, resumePos, decision)
    }

    fun retryCurrentWithHls() {
        retryCurrentTrack(forceAlternateFormat = true)
    }

    fun clearStreamCache() {
        streamErrorHandler.resetAll()
        innerTubeClient.clearAllStreamCaches()
        repository.clearStreamCache()
    }

    fun clearError() {
        _playbackState.update { it.copy(errorMessage = null, streamError = null) }
    }

    private fun playTracksInternal(controller: MediaController, tracks: List<Track>, startIndex: Int) {
        scope.launch {
            repository.cacheTracksMetadata(tracks)
        }
        val mediaItems = tracks.map { it.toMediaItem() }
        controller.setMediaItems(mediaItems, startIndex, 0L)
        controller.prepare()
        controller.play()
        syncFromPlayer(controller)
    }

    private fun attachPlayerListener(controller: MediaController) {
        controller.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                syncFromPlayer(controller)
                if (isPlaying) startProgressLoop() else progressJob?.cancel()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    isRecoveringStream = false
                    streamErrorHandler.resetAttempts(_playbackState.value.currentTrack?.id)
                    _playbackState.update { it.copy(errorMessage = null, streamError = null) }
                    scheduleNextTrackPreResolve(controller)
                } else if (playbackState == Player.STATE_IDLE || playbackState == Player.STATE_ENDED) {
                    progressJob?.cancel()
                }
                syncFromPlayer(controller)
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                recoveryJob?.cancel()
                isRecoveringStream = false
                lastPreResolvedKey = null
                _playbackState.update { it.copy(errorMessage = null, streamError = null) }
                syncFromPlayer(controller)
                mediaItem?.let { item ->
                    Track.fromMediaItem(item)?.let { track ->
                        streamErrorHandler.resetAttempts(track.id)
                        scope.launch { repository.recordTrackPlayed(track) }
                    }
                }
                checkAndTriggerAutoRadio()
                scheduleNextTrackPreResolve(controller)
            }

            override fun onTimelineChanged(timeline: Timeline, reason: Int) {
                syncFromPlayer(controller)
                scheduleNextTrackPreResolve(controller)
            }

            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                lastPreResolvedKey = null
                syncFromPlayer(controller)
                scheduleNextTrackPreResolve(controller)
            }

            override fun onRepeatModeChanged(repeatMode: Int) {
                lastPreResolvedKey = null
                syncFromPlayer(controller)
                scheduleNextTrackPreResolve(controller)
            }

            override fun onPlayerError(error: PlaybackException) {
                progressJob?.cancel()
                val failingIdx = controller.currentMediaItemIndex
                val failingItem = if (failingIdx in 0 until controller.mediaItemCount) {
                    controller.getMediaItemAt(failingIdx)
                } else {
                    null
                }
                val currentTrack = failingItem?.let { Track.fromMediaItem(it) }
                    ?: _playbackState.value.currentTrack
                val savedResumePos = if (currentTrack?.isLiveStream == true) 0L else controller.currentPosition.coerceAtLeast(0L)

                val isHlsRedirect = hasCause<HlsStreamRedirectException>(error)

                // Automatic tier step-down for multi-variant direct & extension Hi-Res streams
                // (Skip step-down when stream explicitly redirected to adaptive HLS)
                if (!isHlsRedirect &&
                    (currentTrack?.source == TrackSource.DIRECT_STREAM ||
                        currentTrack?.source == TrackSource.EXTENSION)
                ) {
                    val lowerVariant = StreamQualityResolver.downgradeVariant(currentTrack)
                    if (lowerVariant != null) {
                        _playbackState.update {
                            it.copy(
                                isBuffering = true,
                                activeStreamInfo = "Stepping down to ${lowerVariant.codecLabel}…",
                                errorMessage = null,
                                streamError = null
                            )
                        }
                        switchStreamVariant(
                            variantId = lowerVariant.id,
                            trackOverride = currentTrack,
                            targetIndexOverride = failingIdx
                        )
                        return
                    }
                }

                val videoId = currentTrack?.videoId
                val decision = streamErrorHandler.evaluateAndPlanRecovery(
                    track = currentTrack,
                    error = error,
                    defaultPreferOpus = preferOpusSetting,
                    isYoutubeSignedIn = isYoutubeSignedInSetting,
                    autoSkipBrokenTracks = autoSkipBrokenSetting,
                    hasNextTrack = controller.hasNextMediaItem()
                )

                when (decision) {
                    is RecoveryDecision.SwitchToHlsManifest -> {
                        if (currentTrack != null && failingIdx in 0 until controller.mediaItemCount) {
                            _playbackState.update {
                                it.copy(
                                    isBuffering = true,
                                    isPlaying = false,
                                    activeStreamInfo = decision.statusHint,
                                    errorMessage = null,
                                    streamError = null
                                )
                            }
                            val hlsItem = currentTrack.toMediaItem(
                                overrideUrl = decision.hlsUrl,
                                overrideMimeType = MimeTypes.APPLICATION_M3U8
                            )
                            controller.replaceMediaItem(failingIdx, hlsItem)
                            controller.seekTo(failingIdx, 0L)
                            controller.prepare()
                            controller.play()
                        }
                    }

                    is RecoveryDecision.RetryStream -> {
                        if (currentTrack?.source == TrackSource.YOUTUBE && !videoId.isNullOrBlank()) {
                            launchStreamRecovery(
                                controller = controller,
                                targetIndex = failingIdx,
                                track = currentTrack,
                                videoId = videoId,
                                resumePositionMs = savedResumePos,
                                decision = decision
                            )
                        } else if (currentTrack != null &&
                            (currentTrack.source == TrackSource.EXTENSION ||
                                currentTrack.source == TrackSource.DIRECT_STREAM) &&
                            failingIdx in 0 until controller.mediaItemCount
                        ) {
                            if (decision.purgeVideoCache) {
                                repository.clearStreamCache()
                            }
                            isRecoveringStream = false
                            _playbackState.update {
                                it.copy(
                                    isBuffering = true,
                                    isPlaying = false,
                                    activeStreamInfo = decision.statusHint,
                                    errorMessage = null,
                                    streamError = null
                                )
                            }
                            controller.replaceMediaItem(failingIdx, currentTrack.toMediaItem())
                            controller.seekTo(failingIdx, savedResumePos)
                            controller.prepare()
                            controller.play()
                        }
                    }

                    is RecoveryDecision.AutoSkipNext -> {
                        isRecoveringStream = false
                        if (controller.hasNextMediaItem()) {
                            _playbackState.update {
                                it.copy(
                                    isBuffering = true,
                                    isPlaying = false,
                                    activeStreamInfo = "Skipped unplayable track",
                                    errorMessage = null,
                                    streamError = null
                                )
                            }
                            controller.seekToNextMediaItem()
                            controller.prepare()
                            controller.play()
                        } else {
                            applyTerminalError(decision.info, savedResumePos)
                        }
                    }

                    is RecoveryDecision.SurfaceError -> {
                        isRecoveringStream = false
                        if (videoId != null) {
                            innerTubeClient.invalidateCachedStream(videoId)
                        }
                        applyTerminalError(decision.info, savedResumePos)
                    }
                }
            }
        })
        if (controller.isPlaying) {
            startProgressLoop()
        }
    }

    private inline fun <reified T : Throwable> hasCause(error: Throwable): Boolean {
        var cur: Throwable? = error
        var depth = 0
        while (cur != null && depth < 12) {
            if (cur is T) return true
            cur = cur.cause
            depth++
        }
        return false
    }

    private fun launchStreamRecovery(
        controller: MediaController,
        targetIndex: Int,
        track: Track,
        videoId: String,
        resumePositionMs: Long,
        decision: RecoveryDecision.RetryStream
    ) {
        recoveryJob?.cancel()
        isRecoveringStream = true
        if (decision.purgeVideoCache) {
            innerTubeClient.clearFailedUrlsForVideo(videoId)
        } else {
            innerTubeClient.invalidateCachedStream(videoId)
        }
        _playbackProgress.update { it.copy(positionMs = resumePositionMs) }
        _playbackState.update {
            it.copy(
                isBuffering = true,
                isPlaying = false,
                activeStreamInfo = decision.statusHint,
                errorMessage = null,
                streamError = null
            )
        }
        recoveryJob = scope.launch {
            val result = innerTubeClient.resolveStream(
                videoId = videoId,
                preferOpus = decision.preferOpus,
                allowHlsFallback = decision.allowHlsFallback
            )
            result.onSuccess { res ->
                isRecoveringStream = false
                val idx = when {
                    targetIndex in 0 until controller.mediaItemCount &&
                        controller.getMediaItemAt(targetIndex).mediaId == track.id -> targetIndex
                    controller.currentMediaItemIndex in 0 until controller.mediaItemCount &&
                        controller.getMediaItemAt(controller.currentMediaItemIndex).mediaId == track.id ->
                        controller.currentMediaItemIndex
                    else -> -1
                }
                if (idx >= 0) {
                    val baseItem = track.toMediaItem()
                    val codecQuery = if (decision.preferOpus) "opus" else "aac"
                    val updatedItem = if (res.isHls) {
                        baseItem.buildUpon()
                            .setUri(Uri.parse("${Track.YOUTUBE_HLS_SCHEME}$videoId?codec=$codecQuery"))
                            .setMimeType(MimeTypes.APPLICATION_M3U8)
                            .build()
                    } else {
                        baseItem.buildUpon()
                            .setUri(Uri.parse("${Track.YOUTUBE_VIRTUAL_SCHEME}$videoId?codec=$codecQuery"))
                            .build()
                    }
                    controller.replaceMediaItem(idx, updatedItem)
                    controller.seekTo(idx, resumePositionMs)
                    controller.prepare()
                    controller.play()
                    _playbackState.update {
                        it.copy(
                            activeStreamInfo = "${res.codecLabel} • ${res.bitrateKbps} KBPS • ${res.clientLabel}",
                            errorMessage = null,
                            streamError = null
                        )
                    }
                }
            }.onFailure { err ->
                isRecoveringStream = false
                val terminalInfo = streamErrorHandler.classifyError(
                    track = track,
                    error = err,
                    attemptCount = 3,
                    isYoutubeSignedIn = isYoutubeSignedInSetting
                )
                if (autoSkipBrokenSetting && controller.hasNextMediaItem()) {
                    _playbackState.update {
                        it.copy(
                            isBuffering = true,
                            isPlaying = false,
                            activeStreamInfo = "Skipped unplayable track",
                            errorMessage = null,
                            streamError = null
                        )
                    }
                    controller.seekToNextMediaItem()
                    controller.prepare()
                    controller.play()
                } else {
                    applyTerminalError(terminalInfo, resumePositionMs)
                }
            }
        }
    }

    private fun applyTerminalError(info: com.example.domain.model.StreamErrorInfo, positionMs: Long) {
        _playbackProgress.update { it.copy(positionMs = positionMs) }
        _playbackState.update {
            it.copy(
                isBuffering = false,
                isPlaying = false,
                errorMessage = info.title,
                streamError = info
            )
        }
    }

    private fun startProgressLoop() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                val controller = mediaController ?: break
                if (!controller.isPlaying || controller.playbackState != Player.STATE_READY) {
                    break
                }
                val currentTrack = _playbackState.value.currentTrack
                val isLive = currentTrack?.isLiveStream == true
                val duration = if (isLive) {
                    0L
                } else {
                    controller.duration.takeIf { it > 0L }
                        ?: currentTrack?.durationMs
                        ?: 0L
                }
                val safePos = if (isLive) {
                    0L
                } else {
                    controller.currentPosition.coerceIn(0L, duration.coerceAtLeast(1L))
                }
                val buffered = controller.bufferedPosition.coerceAtLeast(safePos)
                _playbackProgress.value = PlaybackProgress(
                    positionMs = safePos,
                    durationMs = duration,
                    bufferedPositionMs = buffered,
                    isLiveStream = isLive
                )
                delay(120L)
            }
        }
    }

    /**
     * Silently pre-resolves the next track in queue (respecting shuffle & repeat modes)
     * and prefetches its artwork so skipping or track transitions start almost instantly.
     */
    private fun scheduleNextTrackPreResolve(controller: MediaController) {
        preResolveJob?.cancel()
        val nextIndex = controller.nextMediaItemIndex
        if (nextIndex == C.INDEX_UNSET || nextIndex !in 0 until controller.mediaItemCount) return
        val nextTrack = Track.fromMediaItem(controller.getMediaItemAt(nextIndex)) ?: return
        val key = "${nextTrack.id}|${nextTrack.activeVariantId.orEmpty()}"
        if (key == lastPreResolvedKey) return

        preResolveJob = scope.launch(Dispatchers.IO) {
            // Debounce rapid multi-skips before doing background resolution work
            delay(800L)
            lastPreResolvedKey = key
            runCatching {
                when (nextTrack.source) {
                    TrackSource.YOUTUBE -> {
                        val vid = nextTrack.videoId?.takeIf { it.isNotBlank() }
                        if (vid != null && innerTubeClient.getCachedStream(vid) == null) {
                            innerTubeClient.resolveStream(
                                videoId = vid,
                                preferOpus = preferOpusSetting,
                                allowHlsFallback = true
                            )
                        }
                    }
                    TrackSource.EXTENSION -> {
                        repository.preResolveExtensionTrack(nextTrack)
                    }
                    else -> Unit
                }
                val hdArtUri = repository.ensureHighResArtwork(nextTrack)?.also { upgraded ->
                    upgradedArtworkByTrackId[nextTrack.id] = upgraded
                } ?: upgradedArtworkByTrackId[nextTrack.id] ?: nextTrack.artworkUri
                hdArtUri?.takeIf { it.isNotBlank() }?.let { artUri ->
                    val prefetchReq = ImageRequest.Builder(context)
                        .data(artUri)
                        .size(1440)
                        .build()
                    context.imageLoader.enqueue(prefetchReq)
                }
            }
        }
    }

    private fun scheduleHighResArtworkUpgrade(track: Track?) {
        if (track == null) return
        if (track.id == lastArtworkCheckedTrackId) return
        lastArtworkCheckedTrackId = track.id

        artworkUpgradeJob?.cancel()
        artworkUpgradeJob = scope.launch(Dispatchers.IO) {
            runCatching {
                val upgradedUri = repository.ensureHighResArtwork(track) ?: return@launch
                if (upgradedUri == track.artworkUri) return@launch
                upgradedArtworkByTrackId[track.id] = upgradedUri

                // Prefetch upgraded cover at full Now Playing resolution before swapping UI
                val prefetchReq = ImageRequest.Builder(context)
                    .data(upgradedUri)
                    .size(1440)
                    .build()
                context.imageLoader.enqueue(prefetchReq)

                _playbackState.update { state ->
                    val updatedCurrent = state.currentTrack?.let { cur ->
                        if (cur.id == track.id) cur.copy(artworkUri = upgradedUri) else cur
                    }
                    val updatedQueue = state.queue.map { item ->
                        if (item.id == track.id) item.copy(artworkUri = upgradedUri) else item
                    }
                    state.copy(
                        currentTrack = updatedCurrent,
                        queue = updatedQueue
                    )
                }
            }
        }
    }

    private fun syncFromPlayer(controller: MediaController) {
        val count = controller.mediaItemCount
        val queue = (0 until count).mapNotNull { idx ->
            Track.fromMediaItem(controller.getMediaItemAt(idx))?.let { raw ->
                val upgraded = upgradedArtworkByTrackId[raw.id]
                if (!upgraded.isNullOrBlank()) raw.copy(artworkUri = upgraded) else raw
            }
        }
        val currentIdx = controller.currentMediaItemIndex.takeIf { it in queue.indices } ?: -1
        val currentTrack = if (currentIdx >= 0) queue[currentIdx] else null

        updateDirectPcmBypassState(currentTrack)
        scheduleHighResArtworkUpgrade(currentTrack)

        val cachedRes = currentTrack?.videoId?.let { innerTubeClient.getCachedStream(it) }
        val telemetry = SonoraPlaybackService.audioTelemetryFlow.value
        val prevStreamInfo = _playbackState.value.activeStreamInfo

        val streamInfo = when {
            isRecoveringStream && prevStreamInfo.isNotBlank() -> prevStreamInfo
            currentTrack == null -> ""
            currentTrack.source == TrackSource.DIRECT_STREAM -> buildDirectStreamBanner(currentTrack, telemetry)
            currentTrack.source == TrackSource.EXTENSION -> buildExtensionStreamBanner(currentTrack, telemetry, null)
            currentTrack.source == TrackSource.LOCAL -> buildString {
                append("LOCAL • ${currentTrack.audioFormatLabel}")
                if (currentTrack.isLossless && telemetry != null && telemetry.sampleRateHz > 0) {
                    append(" • ${formatSampleRateKhz(telemetry.sampleRateHz)}")
                }
            }
            cachedRes != null -> "${cachedRes.codecLabel} • ${cachedRes.bitrateKbps} KBPS • ${cachedRes.clientLabel}"
            else -> "YT MUSIC • ${currentTrack.audioFormatLabel}"
        }

        val activeTier = currentTrack?.activeVariant?.tier ?: when {
            currentTrack == null -> null
            currentTrack.isHiRes -> AudioQualityTier.HI_RES_LOSSLESS
            currentTrack.isLossless -> AudioQualityTier.CD_LOSSLESS
            else -> AudioQualityTier.HIGH_ADAPTIVE
        }

        val duration = if (currentTrack?.isLiveStream == true) {
            0L
        } else {
            controller.duration.takeIf { it > 0L } ?: currentTrack?.durationMs ?: 0L
        }

        val safePosition = if (currentTrack?.isLiveStream == true) 0L else controller.currentPosition.coerceAtLeast(0L)
        val safeBuffered = controller.bufferedPosition.coerceAtLeast(safePosition)
        _playbackProgress.value = PlaybackProgress(
            positionMs = safePosition,
            durationMs = duration,
            bufferedPositionMs = safeBuffered,
            isLiveStream = currentTrack?.isLiveStream == true
        )

        _playbackState.update { prev ->
            prev.copy(
                currentTrack = currentTrack,
                queue = queue,
                currentIndex = currentIdx,
                isPlaying = controller.isPlaying,
                isBuffering = (controller.playbackState == Player.STATE_BUFFERING || isRecoveringStream) &&
                    prev.errorMessage == null && prev.streamError == null,
                durationMs = duration,
                shuffleEnabled = controller.shuffleModeEnabled,
                repeatMode = when (controller.repeatMode) {
                    Player.REPEAT_MODE_ALL -> RepeatModeState.ALL
                    Player.REPEAT_MODE_ONE -> RepeatModeState.ONE
                    else -> RepeatModeState.OFF
                },
                activeStreamInfo = streamInfo,
                audioTelemetry = telemetry ?: prev.audioTelemetry,
                activeQualityTier = activeTier
            )
        }
    }

    private fun buildDirectStreamBanner(
        track: Track,
        telemetry: com.example.domain.model.LiveAudioFormatTelemetry?
    ): String {
        val variant = track.activeVariant
        val codec = telemetry?.codecLabel?.takeIf { it.isNotBlank() } ?: variant?.codecLabel ?: track.audioFormatLabel
        val sr = (telemetry?.sampleRateHz ?: 0).takeIf { it > 0 } ?: variant?.sampleRateHz ?: track.sampleRateHz ?: 0
        val depth = variant?.bitDepth ?: track.bitDepth ?: telemetry?.bitDepth?.takeIf { it > 0 } ?: 0
        val kbps = variant?.bitrateKbps ?: telemetry?.bitrateKbps?.takeIf { it > 0 } ?: track.bitrateKbps

        return buildList {
            add(codec)
            if (depth >= 24 && sr > 0) {
                add("${depth}-BIT / ${formatSampleRateKhz(sr)}")
            } else if (sr > 0) {
                add(formatSampleRateKhz(sr))
            }
            if (kbps != null && kbps > 0) {
                add("$kbps KBPS")
            }
            if (track.isLiveStream) add("LIVE")
        }.joinToString(" • ")
    }

    private fun buildExtensionStreamBanner(
        track: Track,
        telemetry: com.example.domain.model.LiveAudioFormatTelemetry?,
        resolvedByLabel: String?
    ): String {
        val origin = (track.sourceLabel ?: track.extensionId ?: "EXT").uppercase()
        val bridge = resolvedByLabel ?: track.resolvedByExtensionId
        val prefix = if (!bridge.isNullOrBlank() && !bridge.equals(track.extensionId, ignoreCase = true)) {
            "$origin → ${bridge.uppercase()}"
        } else {
            origin
        }
        val variant = track.activeVariant
        val codec = telemetry?.codecLabel?.takeIf { it.isNotBlank() } ?: variant?.codecLabel ?: track.audioFormatLabel
        val sr = (telemetry?.sampleRateHz ?: 0).takeIf { it > 0 } ?: variant?.sampleRateHz ?: track.sampleRateHz ?: 0
        val depth = variant?.bitDepth ?: track.bitDepth ?: telemetry?.bitDepth?.takeIf { it > 0 } ?: 0
        return buildList {
            add(prefix)
            add(codec)
            if (depth >= 24 && sr > 0) {
                add("${depth}-BIT / ${formatSampleRateKhz(sr)}")
            } else if (sr > 0) {
                add(formatSampleRateKhz(sr))
            }
        }.joinToString(" • ")
    }

    private fun updateDirectPcmBypassState(currentTrack: Track?) {
        val shouldBypass = directFloatPcmBypassEqSetting && (currentTrack?.isLossless == true)
        audioEffectsManager?.setBypassedForDirectPcm(shouldBypass)
    }

    private fun isUnmeteredWifi(): Boolean {
        return runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return true
            val network = cm.activeNetwork ?: return true
            val caps = cm.getNetworkCapabilities(network) ?: return true
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        }.getOrDefault(true)
    }

    private fun checkAndTriggerAutoRadio() {
        val state = _playbackState.value
        if (!state.isRadioActive || state.isLoadingRadio) return
        val remaining = state.queue.size - 1 - state.currentIndex
        if (remaining <= 2) {
            val seedVideoId = state.queue.lastOrNull { it.videoId != null }?.videoId
                ?: state.currentTrack?.videoId
                ?: return
            fetchAndAppendRadioTracks(seedVideoId)
        }
    }

    private fun fetchAndAppendRadioTracks(videoId: String) {
        _playbackState.update { it.copy(isLoadingRadio = true) }
        scope.launch {
            val result = repository.getRadioQueue(videoId)
            result.onSuccess { fetched ->
                val newTracks = fetched.filter { track ->
                    val vid = track.videoId
                    vid != null && radioSeedIds.add(vid)
                }
                if (newTracks.isNotEmpty()) {
                    repository.cacheTracksMetadata(newTracks)
                    mediaController?.let { controller ->
                        controller.addMediaItems(newTracks.map { it.toMediaItem() })
                        syncFromPlayer(controller)
                    }
                }
            }.onFailure { err ->
                _playbackState.update {
                    it.copy(errorMessage = "Radio queue update failed: ${err.localizedMessage}")
                }
            }
            _playbackState.update { it.copy(isLoadingRadio = false) }
        }
    }
}
