package com.example.ui.components.radio

import android.content.Context
import android.media.AudioManager
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.model.PlaybackProgress
import com.example.domain.model.PlaybackState
import com.example.domain.model.Track
import com.example.domain.model.TrackSource
import com.example.ui.components.TrackArtwork
import com.example.ui.components.glass.LiquidGlassSpec
import com.example.ui.components.glass.liquidGlassSurface
import com.example.ui.theme.LocalSonoraTokens
import com.example.ui.theme.MixaHaptics
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Bridge connecting the centered Cover Flow radio station on RadioScreen
 * to the single persistent bottom GlassmorphicNowPlayingDock.
 */
data class RadioDockContext(
    val station: Track,
    val spec: RadioVisualSpec,
    val isStationCurrent: Boolean,
    val isStationPlaying: Boolean,
    val isFavorite: Boolean,
    val canNavigatePrev: Boolean,
    val canNavigateNext: Boolean,
    val onPrev: () -> Unit,
    val onPlayPause: () -> Unit,
    val onNext: () -> Unit,
    val onToggleFavorite: () -> Unit,
    val onPlayNext: () -> Unit,
    val onAddToQueue: () -> Unit,
    val onAddToPlaylist: () -> Unit,
    val onDeleteDirectStream: (() -> Unit)?
)

/**
 * Persistent floating pill-shaped glassmorphic Now Playing control dock used across
 * ALL screens in Mixa (Main, Library, Radio, Playlists, Settings, and inside Now Playing).
 *
 * Crash-safe architecture:
 * - Unconditional StateFlow collection & guarded Canvas math prevent zero-size / slot-table crashes.
 * - Unified non-competing gesture handling ensures tapping or swiping up on the center pill
 *   reliably opens Now Playing without fighting horizontal skip gestures.
 */
@Composable
fun GlassmorphicNowPlayingDock(
    playbackState: PlaybackState,
    playbackProgressFlow: StateFlow<PlaybackProgress> = remember { MutableStateFlow(PlaybackProgress()) },
    favoriteIds: Set<String>,
    isAmbientMeshBackdrop: Boolean,
    radioContext: RadioDockContext?,
    onExpandNowPlaying: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onToggleFavoriteTrack: (Track) -> Unit,
    onOpenQueue: () -> Unit,
    onOpenAddStream: () -> Unit,
    onOpenEqualizer: () -> Unit,
    isInNowPlayingWindow: Boolean = false,
    accentOverride: Color? = null,
    onCollapseNowPlaying: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val context = LocalContext.current
    var menuExpanded by remember { mutableStateOf(false) }

    val activeTrack = playbackState.currentTrack
    val isRadioMode = radioContext != null && !isInNowPlayingWindow

    val currentRadioSpec = remember(activeTrack?.id, activeTrack?.title, activeTrack?.source) {
        if (activeTrack != null && activeTrack.source == TrackSource.DIRECT_STREAM) {
            RadioArchetypeResolver.resolve(activeTrack)
        } else {
            null
        }
    }

    val tokens = LocalSonoraTokens.current
    val glassEnabled = tokens.glassmorphismEnabled
    val fgPrimary = if (glassEnabled) Color.White else MaterialTheme.colorScheme.onSurface
    val fgMuted = if (glassEnabled) Color.White.copy(alpha = 0.68f) else MaterialTheme.colorScheme.onSurfaceVariant
    val accentColor = accentOverride ?: if (glassEnabled) Color.White else MaterialTheme.colorScheme.primary

    val isPlayingForDisplay = if (activeTrack != null) {
        playbackState.isPlaying
    } else {
        radioContext?.isStationPlaying ?: false
    }
    val isBufferingForDisplay = if (activeTrack != null) {
        playbackState.isBuffering
    } else {
        false
    }
    val hasErrorForDisplay = activeTrack != null &&
        (playbackState.streamError != null || playbackState.errorMessage != null)

    val displayTitle = when {
        activeTrack != null -> currentRadioSpec?.stationBrand ?: activeTrack.title
        radioContext != null -> radioContext.spec.stationBrand
        else -> "Mixa"
    }

    val displaySubtitle = when {
        hasErrorForDisplay -> playbackState.streamError?.title
            ?: playbackState.errorMessage
            ?: "Stream error — tap to retry"
        activeTrack != null && currentRadioSpec != null -> {
            val icy = playbackState.audioTelemetry?.liveIcyTitle
                ?.takeIf { it.isNotBlank() && !it.equals(activeTrack.title, ignoreCase = true) }
            icy ?: currentRadioSpec.stationSubtitle
        }
        activeTrack != null -> buildString {
            append(activeTrack.artist)
            if (playbackState.activeStreamInfo.isNotBlank()) {
                append(" · ")
                append(playbackState.activeStreamInfo)
            }
        }
        radioContext != null -> radioContext.spec.stationSubtitle
        else -> "Tap a track or tune Radio"
    }

    val displayArtworkUri = activeTrack?.artworkUri ?: radioContext?.station?.artworkUri
    val displayRadioSpec = currentRadioSpec ?: radioContext?.spec

    val canPrev = when {
        radioContext != null && !isInNowPlayingWindow && (activeTrack == null || activeTrack.source == TrackSource.DIRECT_STREAM) ->
            radioContext.canNavigatePrev || activeTrack != null
        else -> activeTrack != null
    }
    val canNext = when {
        radioContext != null && !isInNowPlayingWindow && (activeTrack == null || activeTrack.source == TrackSource.DIRECT_STREAM) ->
            radioContext.canNavigateNext || activeTrack != null
        else -> activeTrack != null
    }

    val latestActiveTrack by rememberUpdatedState(activeTrack)
    val latestCanPrev by rememberUpdatedState(canPrev)
    val latestCanNext by rememberUpdatedState(canNext)
    val latestOnExpandNowPlaying by rememberUpdatedState(onExpandNowPlaying)
    val latestOnCollapseNowPlaying by rememberUpdatedState(onCollapseNowPlaying)
    val latestOnOpenQueue by rememberUpdatedState(onOpenQueue)

    val handlePrevAction: () -> Unit = {
        if (radioContext != null && !isInNowPlayingWindow && (activeTrack == null || activeTrack.source == TrackSource.DIRECT_STREAM)) {
            radioContext.onPrev()
        } else {
            onSkipPrevious()
        }
    }
    val handlePlayPauseAction: () -> Unit = {
        if (activeTrack != null) {
            onTogglePlayPause()
        } else if (radioContext != null) {
            radioContext.onPlayPause()
        } else {
            onTogglePlayPause()
        }
    }
    val handleNextAction: () -> Unit = {
        if (radioContext != null && !isInNowPlayingWindow && (activeTrack == null || activeTrack.source == TrackSource.DIRECT_STREAM)) {
            radioContext.onNext()
        } else {
            onSkipNext()
        }
    }
    val handleCenterTapAction: () -> Unit = {
        if (isInNowPlayingWindow) {
            onOpenQueue()
        } else {
            when {
                activeTrack != null -> onExpandNowPlaying()
                radioContext != null -> radioContext.onPlayPause()
                else -> onTogglePlayPause()
            }
        }
    }

    val latestHandlePrev by rememberUpdatedState(handlePrevAction)
    val latestHandleNext by rememberUpdatedState(handleNextAction)
    val latestHandleCenterTap by rememberUpdatedState(handleCenterTapAction)

    val dockSpec = if (isAmbientMeshBackdrop || isInNowPlayingWindow) LiquidGlassSpec.AmbientDock else LiquidGlassSpec.Dock
    val dockTag = if (isInNowPlayingWindow) "now_playing_embedded_dock" else "mini_player_bar"
    val centerPillTag = if (isInNowPlayingWindow) "now_playing_dock_center_pill" else "dock_center_pill"

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 560.dp)
            .liquidGlassSurface(
                spec = dockSpec,
                cornerRadius = 999.dp,
                isPressed = false,
                isSelected = false,
                enableLensDistortion = !isInNowPlayingWindow,
                elevation = if (!glassEnabled) 2.dp else if (isAmbientMeshBackdrop || isInNowPlayingWindow) 8.dp else 14.dp
            )
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .testTag(dockTag)
    ) {
        val showVolumeButton = maxWidth >= 370.dp
        val showEqButton = maxWidth >= 336.dp
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            // Left Section: Previous, Play/Pause, Next
            DockIconButton(
                onClick = {
                    MixaHaptics.tap(view)
                    handlePrevAction()
                },
                enabled = canPrev,
                contentDescription = if (isRadioMode) "Previous radio station" else "Previous track",
                modifier = Modifier.testTag(if (isInNowPlayingWindow) "now_playing_dock_prev" else "radio_dock_prev")
            ) {
                Icon(
                    imageVector = Icons.Rounded.FastRewind,
                    contentDescription = null,
                    tint = fgPrimary.copy(alpha = if (canPrev) 0.84f else 0.30f),
                    modifier = Modifier.size(19.dp)
                )
            }

            DockIconButton(
                onClick = {
                    MixaHaptics.confirm(view)
                    handlePlayPauseAction()
                },
                contentDescription = when {
                    hasErrorForDisplay -> "Retry stream"
                    isPlayingForDisplay -> "Pause"
                    else -> "Play"
                },
                modifier = Modifier.testTag(if (isInNowPlayingWindow) "now_playing_dock_play_pause" else "mini_player_play_pause")
            ) {
                when {
                    isBufferingForDisplay -> {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = fgPrimary,
                            strokeWidth = 2.dp
                        )
                    }
                    hasErrorForDisplay -> {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            tint = Color(0xFFFF6B6B),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    else -> {
                        Icon(
                            imageVector = if (isPlayingForDisplay) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = fgPrimary.copy(alpha = 0.96f),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            DockIconButton(
                onClick = {
                    MixaHaptics.tap(view)
                    handleNextAction()
                },
                enabled = canNext,
                contentDescription = if (isRadioMode) "Next radio station" else "Next track",
                modifier = Modifier.testTag(if (isInNowPlayingWindow) "now_playing_dock_next" else "mini_player_next_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.FastForward,
                    contentDescription = null,
                    tint = fgPrimary.copy(alpha = if (canNext) 0.84f else 0.30f),
                    modifier = Modifier.size(19.dp)
                )
            }

            // Center Embedded Darker Mini-Pill with non-competing tap + directional swipe
            val centerPillBg = if (glassEnabled) {
                Color.Black.copy(alpha = if (isAmbientMeshBackdrop || isInNowPlayingWindow) 0.46f else 0.56f)
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            }
            val centerPillBorder = if (glassEnabled) {
                (accentOverride ?: Color.White).copy(alpha = if (accentOverride != null) 0.24f else 0.12f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(centerPillBg)
                    .drawWithContent {
                        drawContent()
                        if (size.width > 1f && size.height > 1f) {
                            drawRoundRect(
                                color = centerPillBorder,
                                cornerRadius = CornerRadius(13.dp.toPx(), 13.dp.toPx()),
                                style = Stroke(width = 0.8.dp.toPx())
                            )
                        }
                    }
                    .pointerInput(isInNowPlayingWindow) {
                        val slop = viewConfiguration.touchSlop.coerceAtLeast(12f)
                        val verticalTriggerPx = 34.dp.toPx()
                        val horizontalTriggerPx = 54.dp.toPx()
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val startPos = down.position
                            var triggered = false
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                    ?: event.changes.firstOrNull()
                                    ?: break
                                if (!change.pressed) break
                                if (triggered) continue

                                val dx = change.position.x - startPos.x
                                val dy = change.position.y - startPos.y
                                val absDx = abs(dx)
                                val absDy = abs(dy)

                                if (absDy > slop && absDy > absDx * 1.2f) {
                                    if (dy < -verticalTriggerPx) {
                                        triggered = true
                                        change.consume()
                                        if (isInNowPlayingWindow) {
                                            MixaHaptics.confirm(view)
                                            latestOnOpenQueue()
                                        } else if (latestActiveTrack != null) {
                                            MixaHaptics.confirm(view)
                                            latestOnExpandNowPlaying()
                                        }
                                    } else if (dy > verticalTriggerPx && isInNowPlayingWindow) {
                                        triggered = true
                                        change.consume()
                                        MixaHaptics.tap(view)
                                        latestOnCollapseNowPlaying?.invoke()
                                    }
                                } else if (absDx > slop && absDx > absDy * 1.2f) {
                                    if (dx < -horizontalTriggerPx && latestCanNext) {
                                        triggered = true
                                        change.consume()
                                        MixaHaptics.confirm(view)
                                        latestHandleNext()
                                    } else if (dx > horizontalTriggerPx && latestCanPrev) {
                                        triggered = true
                                        change.consume()
                                        MixaHaptics.confirm(view)
                                        latestHandlePrev()
                                    }
                                }
                            }
                        }
                    }
                    .clickable {
                        MixaHaptics.confirm(view)
                        latestHandleCenterTap()
                    }
                    .testTag(centerPillTag)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 6.dp, end = 4.dp, top = 5.dp, bottom = 5.dp)
                    ) {
                        when {
                            !displayArtworkUri.isNullOrBlank() -> {
                                TrackArtwork(
                                    artworkUri = displayArtworkUri,
                                    contentDescription = displayTitle,
                                    cornerRadius = 6.dp,
                                    decodeSizePx = 144,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            displayRadioSpec != null -> {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(
                                            Brush.linearGradient(
                                                listOf(
                                                    displayRadioSpec.orbPrimary,
                                                    displayRadioSpec.orbSecondary
                                                )
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Radio,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                            else -> {
                                Image(
                                    painter = painterResource(id = R.drawable.img_mixa_splash_logo),
                                    contentDescription = "Mixa",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = displayTitle,
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.5.sp),
                                fontWeight = FontWeight.SemiBold,
                                color = fgPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = displaySubtitle,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 9.5.sp),
                                color = if (hasErrorForDisplay) {
                                    Color(0xFFFF7A7A)
                                } else {
                                    fgMuted
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        DockWaveformGlyph(
                            isLive = isPlayingForDisplay,
                            accent = accentColor,
                            modifier = Modifier.size(width = 18.dp, height = 14.dp)
                        )

                        Box {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        MixaHaptics.tap(view)
                                        menuExpanded = true
                                    }
                                    .testTag(if (isInNowPlayingWindow) "now_playing_dock_menu" else "radio_dock_menu"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreHoriz,
                                    contentDescription = "Player actions",
                                    tint = fgPrimary.copy(alpha = 0.80f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }

                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false }
                            ) {
                                if (isInNowPlayingWindow && onCollapseNowPlaying != null) {
                                    DropdownMenuItem(
                                        text = { Text("Minimize Player") },
                                        leadingIcon = { Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null) },
                                        onClick = {
                                            menuExpanded = false
                                            onCollapseNowPlaying()
                                        }
                                    )
                                }
                                if (radioContext != null && !isInNowPlayingWindow) {
                                    if (activeTrack != null) {
                                        DropdownMenuItem(
                                            text = { Text("Open Now Playing") },
                                            leadingIcon = { Icon(Icons.Rounded.OpenInFull, contentDescription = null) },
                                            onClick = {
                                                menuExpanded = false
                                                onExpandNowPlaying()
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = {
                                            Text(if (radioContext.isFavorite) "Remove Favorite" else "Favorite Station")
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = if (radioContext.isFavorite) {
                                                    Icons.Rounded.Favorite
                                                } else {
                                                    Icons.Outlined.FavoriteBorder
                                                },
                                                contentDescription = null
                                            )
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            radioContext.onToggleFavorite()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Play Next") },
                                        leadingIcon = {
                                            Icon(Icons.AutoMirrored.Rounded.PlaylistPlay, contentDescription = null)
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            radioContext.onPlayNext()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Add to Queue") },
                                        leadingIcon = {
                                            Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null)
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            radioContext.onAddToQueue()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Add to Playlist") },
                                        leadingIcon = {
                                            Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null)
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            radioContext.onAddToPlaylist()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Up Next Queue") },
                                        leadingIcon = {
                                            Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null)
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            onOpenQueue()
                                        }
                                    )
                                    if (radioContext.onDeleteDirectStream != null) {
                                        DropdownMenuItem(
                                            text = { Text("Delete Custom URL") },
                                            leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null) },
                                            onClick = {
                                                menuExpanded = false
                                                radioContext.onDeleteDirectStream.invoke()
                                            }
                                        )
                                    }
                                } else {
                                    if (activeTrack != null) {
                                        val isFav = activeTrack.id in favoriteIds || activeTrack.isFavorite
                                        if (!isInNowPlayingWindow) {
                                            DropdownMenuItem(
                                                text = { Text("Open Now Playing") },
                                                leadingIcon = { Icon(Icons.Rounded.OpenInFull, contentDescription = null) },
                                                onClick = {
                                                    menuExpanded = false
                                                    onExpandNowPlaying()
                                                }
                                            )
                                        }
                                        DropdownMenuItem(
                                            text = { Text(if (isFav) "Remove Favorite" else "Favorite Track") },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = if (isFav) {
                                                        Icons.Rounded.Favorite
                                                    } else {
                                                        Icons.Outlined.FavoriteBorder
                                                    },
                                                    contentDescription = null
                                                )
                                            },
                                            onClick = {
                                                menuExpanded = false
                                                onToggleFavoriteTrack(activeTrack)
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text("Up Next Queue") },
                                        leadingIcon = {
                                            Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null)
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            onOpenQueue()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Insert Radio URL") },
                                        leadingIcon = { Icon(Icons.Rounded.Podcasts, contentDescription = null) },
                                        onClick = {
                                            menuExpanded = false
                                            onOpenAddStream()
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Bottom progress / live signal strip inside center mini-pill
                    DockMiniProgressBar(
                        isLiveMode = isRadioMode || (activeTrack?.isLiveStream == true),
                        isPlaying = isPlayingForDisplay,
                        hasTrack = isRadioMode || activeTrack != null,
                        fallbackDurationMs = playbackState.durationMs,
                        playbackProgressFlow = playbackProgressFlow,
                        accentColor = accentColor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp, end = 10.dp, bottom = 3.dp)
                            .height(2.dp)
                    )
                }
            }

            // Right Section: Radio URL (on Radio) or Up Next Queue (other screens), Studio EQ, Volume HUD
            if (isRadioMode) {
                DockIconButton(
                    onClick = {
                        MixaHaptics.confirm(view)
                        onOpenAddStream()
                    },
                    contentDescription = "Insert Radio URL",
                    modifier = Modifier.testTag("radio_insert_url_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Podcasts,
                        contentDescription = null,
                        tint = fgPrimary.copy(alpha = 0.82f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else {
                DockIconButton(
                    onClick = {
                        MixaHaptics.tap(view)
                        onOpenQueue()
                    },
                    contentDescription = "Open Up Next queue",
                    modifier = Modifier.testTag(if (isInNowPlayingWindow) "now_playing_dock_queue" else "mini_player_queue_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = null,
                        tint = fgPrimary.copy(alpha = 0.82f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (showEqButton) {
                DockIconButton(
                    onClick = {
                        MixaHaptics.tap(view)
                        onOpenEqualizer()
                    },
                    contentDescription = "Open Studio Equalizer",
                    modifier = Modifier.testTag(if (isInNowPlayingWindow) "now_playing_dock_eq" else "radio_dock_eq")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = fgPrimary.copy(alpha = 0.82f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (showVolumeButton) {
                DockIconButton(
                    onClick = {
                        MixaHaptics.tap(view)
                        runCatching {
                            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                            audioManager?.adjustStreamVolume(
                                AudioManager.STREAM_MUSIC,
                                AudioManager.ADJUST_SAME,
                                AudioManager.FLAG_SHOW_UI
                            )
                        }
                    },
                    contentDescription = "Adjust media volume",
                    modifier = Modifier.testTag(if (isInNowPlayingWindow) "now_playing_dock_volume" else "radio_dock_volume")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = null,
                        tint = fgPrimary.copy(alpha = 0.82f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun DockMiniProgressBar(
    isLiveMode: Boolean,
    isPlaying: Boolean,
    hasTrack: Boolean,
    fallbackDurationMs: Long,
    playbackProgressFlow: StateFlow<PlaybackProgress>,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    // Always collect unconditionally so switching live/track/idle never churns lifecycle observers
    val progressState by playbackProgressFlow.collectAsStateWithLifecycle()

    val fraction = when {
        !hasTrack -> 0f
        isLiveMode -> if (isPlaying) 0.58f else 0.30f
        else -> {
            val duration = progressState.durationMs.takeIf { it > 0L } ?: fallbackDurationMs
            if (duration > 0L) {
                (progressState.positionMs.toFloat() / duration.toFloat()).coerceIn(0.02f, 1f)
            } else {
                0.08f
            }
        }
    }

    Canvas(modifier = modifier) {
        if (size.width <= 1f || size.height <= 0.5f || !size.width.isFinite() || !size.height.isFinite()) {
            return@Canvas
        }
        val y = size.height * 0.5f
        val stroke = size.height.coerceAtLeast(1f)
        drawLine(
            color = Color.White.copy(alpha = 0.14f),
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        if (fraction > 0f && fraction.isFinite()) {
            val fillWidth = (size.width * fraction).coerceIn(stroke.coerceAtMost(size.width), size.width)
            if (fillWidth > 1f) {
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.62f),
                            accentColor.copy(alpha = 0.94f)
                        ),
                        startX = 0f,
                        endX = fillWidth
                    ),
                    start = Offset(0f, y),
                    end = Offset(fillWidth, y),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round
                )
            } else {
                drawLine(
                    color = accentColor.copy(alpha = 0.92f),
                    start = Offset(0f, y),
                    end = Offset(fillWidth, y),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

@Composable
private fun DockIconButton(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .size(width = 34.dp, height = 44.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun DockWaveformGlyph(
    isLive: Boolean,
    accent: Color,
    modifier: Modifier = Modifier
) {
    if (isLive) {
        LiveDockWaveformGlyph(accent = accent, modifier = modifier)
    } else {
        StaticDockWaveformGlyph(modifier = modifier)
    }
}

@Composable
private fun LiveDockWaveformGlyph(
    accent: Color,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "dock_wave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "dock_wave_phase"
    )

    Canvas(modifier = modifier) {
        if (size.width <= 1f || size.height <= 1f || !size.width.isFinite() || !size.height.isFinite()) {
            return@Canvas
        }
        val barCount = 5
        val spacing = size.width / (barCount + 1)
        val midY = size.height * 0.5f
        val strokeW = 1.6.dp.toPx()
        for (i in 0 until barCount) {
            val hFrac = (0.28f + 0.68f * ((sin(phase + i * 1.15f) + 1f) * 0.5f)).coerceIn(0.22f, 1f)
            val halfH = (size.height * hFrac) * 0.5f
            val x = spacing * (i + 1)
            drawLine(
                color = accent,
                start = Offset(x, midY - halfH),
                end = Offset(x, midY + halfH),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun StaticDockWaveformGlyph(
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (size.width <= 1f || size.height <= 1f || !size.width.isFinite() || !size.height.isFinite()) {
            return@Canvas
        }
        val barCount = 5
        val spacing = size.width / (barCount + 1)
        val midY = size.height * 0.5f
        val strokeW = 1.6.dp.toPx()
        val staticHeights = floatArrayOf(0.32f, 0.72f, 1.0f, 0.62f, 0.36f)
        for (i in 0 until barCount) {
            val halfH = (size.height * staticHeights[i]) * 0.5f
            val x = spacing * (i + 1)
            drawLine(
                color = Color.White.copy(alpha = 0.72f),
                start = Offset(x, midY - halfH),
                end = Offset(x, midY + halfH),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
        }
    }
}
