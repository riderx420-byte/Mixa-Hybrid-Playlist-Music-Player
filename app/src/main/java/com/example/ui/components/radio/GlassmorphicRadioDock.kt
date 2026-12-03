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
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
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
 * ALL screens in Mixa (Radio, Library, Explore, Playlists, and Settings).
 *
 * - Left: Previous, Play/Pause (or Buffering / Retry), Next.
 * - Center: Embedded dark mini-pill with thumbnail, title, subtitle, live waveform,
 *   real-time progress line, swipe-to-skip gesture, tap-to-expand, and overflow actions.
 * - Right: Insert Radio URL (on Radio) or Up Next Queue (other screens), Studio EQ, and Volume HUD.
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
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val context = LocalContext.current
    var menuExpanded by remember { mutableStateOf(false) }

    val activeTrack = playbackState.currentTrack
    val isRadioMode = radioContext != null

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
    val fgMuted = if (glassEnabled) Color.White.copy(alpha = 0.66f) else MaterialTheme.colorScheme.onSurfaceVariant
    val accentColor = if (glassEnabled) Color.White else MaterialTheme.colorScheme.primary

    // Always reflect actual playback state whenever any track or radio station is active.
    // Only fall back to preview radioContext metadata when nothing is loaded yet.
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
        radioContext != null && (activeTrack == null || activeTrack.source == TrackSource.DIRECT_STREAM) ->
            radioContext.canNavigatePrev || activeTrack != null
        else -> activeTrack != null
    }
    val canNext = when {
        radioContext != null && (activeTrack == null || activeTrack.source == TrackSource.DIRECT_STREAM) ->
            radioContext.canNavigateNext || activeTrack != null
        else -> activeTrack != null
    }

    val handlePrev = {
        if (radioContext != null && (activeTrack == null || activeTrack.source == TrackSource.DIRECT_STREAM)) {
            radioContext.onPrev()
        } else {
            onSkipPrevious()
        }
    }
    val handlePlayPause = {
        if (activeTrack != null) {
            onTogglePlayPause()
        } else if (radioContext != null) {
            radioContext.onPlayPause()
        } else {
            onTogglePlayPause()
        }
    }
    val handleNext = {
        if (radioContext != null && (activeTrack == null || activeTrack.source == TrackSource.DIRECT_STREAM)) {
            radioContext.onNext()
        } else {
            onSkipNext()
        }
    }

    // Center tap always opens Now Playing whenever a track/station is active (including Radio mode!)
    val handleCenterTap = {
        when {
            activeTrack != null -> onExpandNowPlaying()
            radioContext != null -> radioContext.onPlayPause()
            else -> onTogglePlayPause()
        }
    }

    val dockSpec = if (isAmbientMeshBackdrop) LiquidGlassSpec.AmbientDock else LiquidGlassSpec.Dock

    var dragDeltaX by remember { mutableFloatStateOf(0f) }
    var dragDeltaY by remember { mutableFloatStateOf(0f) }
    var dragTriggered by remember { mutableStateOf(false) }
    var verticalExpandTriggered by remember { mutableStateOf(false) }
    var isDockTouched by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 560.dp)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                        isDockTouched = event.changes.any { it.pressed }
                    }
                }
            }
            .pointerInput(activeTrack?.id) {
                detectVerticalDragGestures(
                    onDragStart = {
                        dragDeltaY = 0f
                        verticalExpandTriggered = false
                    },
                    onVerticalDrag = { _, dragAmount ->
                        if (verticalExpandTriggered) return@detectVerticalDragGestures
                        dragDeltaY += dragAmount
                        if (dragDeltaY < -36f && activeTrack != null) {
                            verticalExpandTriggered = true
                            MixaHaptics.confirm(view)
                            onExpandNowPlaying()
                        }
                    },
                    onDragEnd = {
                        dragDeltaY = 0f
                        verticalExpandTriggered = false
                    },
                    onDragCancel = {
                        dragDeltaY = 0f
                        verticalExpandTriggered = false
                    }
                )
            }
            .liquidGlassSurface(
                spec = dockSpec,
                cornerRadius = 999.dp,
                isPressed = isDockTouched,
                isSelected = false,
                elevation = if (!glassEnabled) 2.dp else if (isAmbientMeshBackdrop) 10.dp else 14.dp
            )
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag("mini_player_bar")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            // Left Section: Previous, Play/Pause, Next
            DockIconButton(
                onClick = {
                    MixaHaptics.tap(view)
                    handlePrev()
                },
                enabled = canPrev,
                contentDescription = if (isRadioMode) "Previous radio station" else "Previous track",
                modifier = Modifier.testTag("radio_dock_prev")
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
                    handlePlayPause()
                },
                contentDescription = when {
                    hasErrorForDisplay -> "Retry stream"
                    isPlayingForDisplay -> "Pause"
                    else -> "Play"
                },
                modifier = Modifier.testTag("mini_player_play_pause")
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
                    handleNext()
                },
                enabled = canNext,
                contentDescription = if (isRadioMode) "Next radio station" else "Next track",
                modifier = Modifier.testTag("mini_player_next_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.FastForward,
                    contentDescription = null,
                    tint = fgPrimary.copy(alpha = if (canNext) 0.84f else 0.30f),
                    modifier = Modifier.size(19.dp)
                )
            }

            // Center Embedded Darker Mini-Pill
            val swipeKey = activeTrack?.id ?: radioContext?.station?.id ?: "idle"
            val centerPillBg = if (glassEnabled) {
                Color.Black.copy(alpha = if (isAmbientMeshBackdrop) 0.50f else 0.58f)
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            }
            val centerPillBorder = if (glassEnabled) {
                Color.White.copy(alpha = 0.11f)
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
                        drawRoundRect(
                            color = centerPillBorder,
                            cornerRadius = CornerRadius(13.dp.toPx(), 13.dp.toPx()),
                            style = Stroke(width = 0.8.dp.toPx())
                        )
                    }
                    .pointerInput(swipeKey, canPrev, canNext) {
                        detectHorizontalDragGestures(
                            onDragStart = {
                                dragDeltaX = 0f
                                dragTriggered = false
                                MixaHaptics.gestureStart(view)
                            },
                            onHorizontalDrag = { _, dragAmount ->
                                if (dragTriggered) return@detectHorizontalDragGestures
                                dragDeltaX += dragAmount
                                if (dragDeltaX < -58f && canNext) {
                                    dragTriggered = true
                                    MixaHaptics.confirm(view)
                                    handleNext()
                                } else if (dragDeltaX > 58f && canPrev) {
                                    dragTriggered = true
                                    MixaHaptics.confirm(view)
                                    handlePrev()
                                }
                            },
                            onDragEnd = {
                                dragDeltaX = 0f
                                dragTriggered = false
                            },
                            onDragCancel = {
                                dragDeltaX = 0f
                                dragTriggered = false
                            }
                        )
                    }
                    .clickable {
                        MixaHaptics.confirm(view)
                        handleCenterTap()
                    }
                    .testTag("dock_center_pill")
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 6.dp, end = 4.dp, top = 5.dp, bottom = 5.dp)
                    ) {
                        // Thumbnail: Track Artwork -> Radio Archetype Gradient -> Mixa Emblem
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
                                    .testTag("radio_dock_menu"),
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
                                if (radioContext != null) {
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
                                        DropdownMenuItem(
                                            text = { Text("Open Now Playing") },
                                            leadingIcon = { Icon(Icons.Rounded.OpenInFull, contentDescription = null) },
                                            onClick = {
                                                menuExpanded = false
                                                onExpandNowPlaying()
                                            }
                                        )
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
                    modifier = Modifier.testTag("mini_player_queue_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = null,
                        tint = fgPrimary.copy(alpha = 0.82f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            DockIconButton(
                onClick = {
                    MixaHaptics.tap(view)
                    onOpenEqualizer()
                },
                contentDescription = "Open Studio Equalizer",
                modifier = Modifier.testTag("radio_dock_eq")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = null,
                    tint = fgPrimary.copy(alpha = 0.82f),
                    modifier = Modifier.size(18.dp)
                )
            }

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
                modifier = Modifier.testTag("radio_dock_volume")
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
    val fraction = if (!hasTrack) {
        0f
    } else if (isLiveMode) {
        if (isPlaying) 0.58f else 0.30f
    } else {
        val progressState by playbackProgressFlow.collectAsStateWithLifecycle()
        val duration = progressState.durationMs.takeIf { it > 0L } ?: fallbackDurationMs
        if (duration > 0L) {
            (progressState.positionMs.toFloat() / duration.toFloat()).coerceIn(0.02f, 1f)
        } else {
            0.08f
        }
    }

    Canvas(modifier = modifier) {
        val y = size.height / 2f
        val stroke = size.height
        // Track rail
        drawLine(
            color = Color.White.copy(alpha = 0.14f),
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        if (fraction > 0f) {
            val fillWidth = (size.width * fraction).coerceAtLeast(stroke)
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.60f),
                        accentColor.copy(alpha = 0.92f)
                    ),
                    startX = 0f,
                    endX = fillWidth
                ),
                start = Offset(0f, y),
                end = Offset(fillWidth, y),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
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
            .size(34.dp)
            .minimumInteractiveComponentSize()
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
    val phase = if (isLive) {
        val transition = rememberInfiniteTransition(label = "dock_wave")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "dock_wave_phase"
        )
        value
    } else {
        0f
    }

    Canvas(modifier = modifier) {
        val barCount = 5
        val spacing = size.width / (barCount + 1)
        val midY = size.height / 2f
        val staticHeights = floatArrayOf(0.32f, 0.72f, 1.0f, 0.62f, 0.36f)
        for (i in 0 until barCount) {
            val hFrac = if (isLive) {
                (0.28f + 0.68f * ((sin(phase + i * 1.15f) + 1f) * 0.5f)).coerceIn(0.22f, 1f)
            } else {
                staticHeights[i]
            }
            val halfH = (size.height * hFrac) * 0.5f
            val x = spacing * (i + 1)
            drawLine(
                color = if (isLive) accent else Color.White.copy(alpha = 0.72f),
                start = Offset(x, midY - halfH),
                end = Offset(x, midY + halfH),
                strokeWidth = 1.6.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}
