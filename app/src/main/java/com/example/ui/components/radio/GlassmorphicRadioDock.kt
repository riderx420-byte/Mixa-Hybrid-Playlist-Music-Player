package com.example.ui.components.radio

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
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
import kotlin.math.abs

/**
 * Bridge connecting the centered Cover Flow radio station on RadioScreen
 * to the floating browsing mini-player bar.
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
 * Streamlined floating glassmorphic mini-player pill for browsing views (Home, Library, Radio,
 * Playlists, Studio). Shows ONLY:
 *   [Artwork] [Track Title + Artist (generous width)] [Play/Pause] [Next]
 * with a clean thin progress bar along the bottom edge. Tapping expands to Now Playing.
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
    onToggleShuffle: (() -> Unit)? = null,
    isQueueExpanded: Boolean = false,
    isInNowPlayingWindow: Boolean = false,
    accentOverride: Color? = null,
    onCollapseNowPlaying: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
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
    val fgMuted = if (glassEnabled) Color.White.copy(alpha = 0.64f) else MaterialTheme.colorScheme.onSurfaceVariant
    val accentColor = accentOverride ?: if (glassEnabled) Color.White else MaterialTheme.colorScheme.primary

    val isPlayingForDisplay = if (activeTrack != null) {
        playbackState.isPlaying
    } else {
        radioContext?.isStationPlaying ?: false
    }
    val isBufferingForDisplay = if (activeTrack != null) playbackState.isBuffering else false
    val hasErrorForDisplay = activeTrack != null &&
        (playbackState.streamError != null || playbackState.errorMessage != null)

    val displayTitle = when {
        activeTrack != null -> currentRadioSpec?.stationBrand ?: activeTrack.title
        radioContext != null -> radioContext.spec.stationBrand
        else -> "Mixa"
    }

    val displayArtist = when {
        hasErrorForDisplay -> playbackState.streamError?.title
            ?: playbackState.errorMessage
            ?: "Tap to retry"
        activeTrack != null && currentRadioSpec != null -> {
            val icy = playbackState.audioTelemetry?.liveIcyTitle
                ?.takeIf { it.isNotBlank() && !it.equals(activeTrack.title, ignoreCase = true) }
            icy ?: currentRadioSpec.stationSubtitle
        }
        activeTrack != null -> activeTrack.artist
        radioContext != null -> radioContext.spec.stationSubtitle
        else -> "Select a track to play"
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

    val handlePrevAction: () -> Unit = {
        if (radioContext != null && (activeTrack == null || activeTrack.source == TrackSource.DIRECT_STREAM)) {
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
        if (radioContext != null && (activeTrack == null || activeTrack.source == TrackSource.DIRECT_STREAM)) {
            radioContext.onNext()
        } else {
            onSkipNext()
        }
    }
    val handlePillTapAction: () -> Unit = {
        when {
            activeTrack != null -> onExpandNowPlaying()
            radioContext != null -> radioContext.onPlayPause()
            else -> onTogglePlayPause()
        }
    }

    val latestActiveTrack by rememberUpdatedState(activeTrack)
    val latestCanPrev by rememberUpdatedState(canPrev)
    val latestCanNext by rememberUpdatedState(canNext)
    val latestHandlePrev by rememberUpdatedState(handlePrevAction)
    val latestHandleNext by rememberUpdatedState(handleNextAction)
    val latestHandleTap by rememberUpdatedState(handlePillTapAction)
    val latestOnExpand by rememberUpdatedState(onExpandNowPlaying)

    val dockSpec = if (isAmbientMeshBackdrop) LiquidGlassSpec.AmbientDock else LiquidGlassSpec.Dock

    Box(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 540.dp)
            .liquidGlassSurface(
                spec = dockSpec,
                cornerRadius = 22.dp,
                isPressed = false,
                isSelected = false,
                enableLensDistortion = true,
                elevation = if (!glassEnabled) 3.dp else if (isAmbientMeshBackdrop) 8.dp else 14.dp
            )
            .clip(RoundedCornerShape(22.dp))
            .testTag("mini_player_bar")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Tappable + swipeable Artwork + Title/Artist region with generous horizontal space
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .pointerInput(Unit) {
                            val slop = viewConfiguration.touchSlop.coerceAtLeast(12f)
                            val verticalTriggerPx = 32.dp.toPx()
                            val horizontalTriggerPx = 52.dp.toPx()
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

                                    if (absDy > slop && absDy > absDx * 1.2f && dy < -verticalTriggerPx) {
                                        if (latestActiveTrack != null) {
                                            triggered = true
                                            change.consume()
                                            MixaHaptics.confirm(view)
                                            latestOnExpand()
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
                            latestHandleTap()
                        }
                        .padding(vertical = 2.dp, horizontal = 2.dp)
                        .testTag("dock_center_pill"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(11.dp)
                ) {
                    when {
                        !displayArtworkUri.isNullOrBlank() -> {
                            TrackArtwork(
                                artworkUri = displayArtworkUri,
                                contentDescription = displayTitle,
                                cornerRadius = 9.dp,
                                decodeSizePx = 160,
                                modifier = Modifier.size(40.dp)
                            )
                        }
                        displayRadioSpec != null -> {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(9.dp))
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
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                        else -> {
                            Image(
                                painter = painterResource(id = R.drawable.img_mixa_splash_logo),
                                contentDescription = "Mixa",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(9.dp))
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Text(
                            text = displayTitle,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = fgPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = displayArtist,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = if (hasErrorForDisplay) Color(0xFFFF7A7A) else fgMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Right actions: Play/Pause + Next only
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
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
                        modifier = Modifier.testTag("mini_player_play_pause")
                    ) {
                        when {
                            isBufferingForDisplay -> {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(19.dp),
                                    color = fgPrimary,
                                    strokeWidth = 2.dp
                                )
                            }
                            hasErrorForDisplay -> {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Retry stream",
                                    tint = Color(0xFFFF6B6B),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            else -> {
                                Icon(
                                    imageVector = if (isPlayingForDisplay) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isPlayingForDisplay) "Pause" else "Play",
                                    tint = fgPrimary,
                                    modifier = Modifier.size(25.dp)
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
                        contentDescription = if (isRadioMode) "Next station" else "Next track",
                        modifier = Modifier.testTag("mini_player_next_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = if (isRadioMode) "Next station" else "Next track",
                            tint = fgPrimary.copy(alpha = if (canNext) 0.90f else 0.30f),
                            modifier = Modifier.size(23.dp)
                        )
                    }
                }
            }

            // Thin progress bar along the bottom edge of the floating mini-player pill
            DockMiniProgressBar(
                isLiveMode = isRadioMode || (activeTrack?.isLiveStream == true),
                isPlaying = isPlayingForDisplay,
                hasTrack = isRadioMode || activeTrack != null,
                fallbackDurationMs = playbackState.durationMs,
                playbackProgressFlow = playbackProgressFlow,
                accentColor = accentColor,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(2.5.dp)
            )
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
    val progressState by playbackProgressFlow.collectAsStateWithLifecycle()

    val fraction = when {
        !hasTrack -> 0f
        isLiveMode -> if (isPlaying) 0.58f else 0.24f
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
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.65f),
                        accentColor.copy(alpha = 0.96f)
                    ),
                    startX = 0f,
                    endX = fillWidth.coerceAtLeast(2f)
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
    val glassEnabled = LocalSonoraTokens.current.glassmorphismEnabled
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = if (glassEnabled) ripple(bounded = true, color = Color.White) else ripple(bounded = true),
                enabled = enabled,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}
