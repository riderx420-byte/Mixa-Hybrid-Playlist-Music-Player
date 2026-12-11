package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.model.EqualizerState
import com.example.domain.model.PlaybackProgress
import com.example.domain.model.PlaybackState
import com.example.domain.model.Playlist
import com.example.domain.model.RepeatModeState
import com.example.domain.model.StreamErrorCategory
import com.example.domain.model.StreamErrorInfo
import com.example.domain.model.Track
import com.example.domain.model.TrackSource
import com.example.ui.LyricsUiState
import com.example.ui.components.AddToPlaylistDialog
import com.example.ui.components.AnimatedEqualizerBars
import com.example.ui.components.DragReorderHandleBadge
import com.example.ui.components.StreamQualitySwitcherSheet
import com.example.ui.components.TrackArtwork
import com.example.ui.components.dragReorderItem
import com.example.ui.components.formatDurationMs
import com.example.ui.components.rememberDragReorderState
import com.example.ui.components.safeQueueRowKey
import com.example.ui.theme.LocalSonoraTokens
import com.example.ui.theme.MixaHapticKind
import com.example.ui.theme.MixaHaptics
import com.example.ui.theme.SonoraMonoBadgeStyle
import com.example.ui.theme.SonoraMonoTelemetryStyle
import com.example.ui.theme.hapticClickable
import com.example.ui.theme.rememberArtworkPalette
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

@Composable
fun NowPlayingSheet(
    playbackState: PlaybackState,
    playbackProgressFlow: StateFlow<PlaybackProgress> = remember { MutableStateFlow(PlaybackProgress()) },
    favoriteIds: Set<String>,
    playlists: List<Playlist>,
    equalizerState: EqualizerState = EqualizerState(),
    directFloatPcmBypassEq: Boolean = false,
    isYoutubeSignedIn: Boolean = false,
    onDismiss: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onStartRadio: (Track) -> Unit,
    onOpenQueue: () -> Unit = {},
    onOpenEqualizer: () -> Unit,
    onAddTrackToPlaylist: (Long, Track) -> Unit,
    onCreatePlaylistAndAdd: (String, Track) -> Unit,
    onRetryStream: () -> Unit = {},
    onSwitchStreamFormat: () -> Unit = {},
    onSwitchStreamVariant: (String) -> Unit = {},
    onToggleDirectPcmBypass: (Boolean) -> Unit = {},
    onOpenAccountSheet: () -> Unit = {},
    onJumpToQueueIndex: (Int) -> Unit = {},
    onMoveQueueItem: (Int, Int) -> Unit = { _, _ -> },
    onRemoveQueueItem: (Int) -> Unit = {},
    onToggleAutoRadio: (Boolean) -> Unit = {},
    onSaveQueueAsPlaylist: (String) -> Unit = {},
    lyricsState: LyricsUiState = LyricsUiState(),
    onRefreshLyrics: () -> Unit = {},
    onImportLrcUri: (Uri) -> Unit = {},
    onNudgeLyricsOffsetMs: (Long) -> Unit = {},
    onOpenAddStream: () -> Unit = {},
    isPersistentPane: Boolean = false,
    modifier: Modifier = Modifier
) {
    var showAddToPlaylist by remember { mutableStateOf(false) }
    var showQualitySwitcher by remember { mutableStateOf(false) }
    var showFloatingLyrics by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showSaveQueueDialog by remember { mutableStateOf(false) }
    var saveQueueName by remember { mutableStateOf("Mixa Queue Mix") }
    var isQueueExpanded by remember { mutableStateOf(false) }
    var queueReorderMode by remember { mutableStateOf(false) }

    BackHandler(enabled = isQueueExpanded) {
        isQueueExpanded = false
    }
    BackHandler(
        enabled = !isPersistentPane && !isQueueExpanded && !showQualitySwitcher && !showFloatingLyrics,
        onBack = onDismiss
    )

    val tokens = LocalSonoraTokens.current
    val glassEnabled = tokens.glassmorphismEnabled
    val colorScheme = MaterialTheme.colorScheme
    val view = LocalView.current
    val track = playbackState.currentTrack

    // Dynamic album-art color theming; uses sleek dark obsidian/charcoal gradient when idle (never harsh white)
    val idleTopStart = if (tokens.isDark) Color(0xFF1A1C22) else colorScheme.surfaceContainerHigh
    val idleTopEnd = if (tokens.isDark) Color(0xFF0E1014) else colorScheme.surfaceContainerLow
    val fallbackHeaderDeep = lerp(colorScheme.primary, colorScheme.primaryContainer, 0.24f)
    val artworkPalette = rememberArtworkPalette(
        artworkUri = track?.artworkUri,
        fallbackAccent = colorScheme.primary,
        fallbackHeaderDeep = fallbackHeaderDeep,
        baseBackground = colorScheme.background,
        baseElevated = colorScheme.surfaceContainerLow,
        isDark = tokens.isDark,
        isAmoled = tokens.isAmoled
    )
    val activeAccent by animateColorAsState(
        targetValue = if (track != null) artworkPalette.accent else (if (tokens.isDark) Color(0xFFE5E7EB) else colorScheme.primary),
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "now_playing_organic_accent"
    )
    val topWaveStart by animateColorAsState(
        targetValue = if (track != null) artworkPalette.accent else idleTopStart,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "now_playing_wave_top_start"
    )
    val headerAccentDeep by animateColorAsState(
        targetValue = if (track != null) artworkPalette.headerDeep else idleTopEnd,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "now_playing_header_deep"
    )
    val baseBg by animateColorAsState(
        targetValue = if (track != null) artworkPalette.canvasBackground else colorScheme.background,
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "now_playing_canvas_bg"
    )
    val elevatedWaveColor by animateColorAsState(
        targetValue = if (track != null) artworkPalette.elevatedSurface else colorScheme.surfaceContainerLow,
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "now_playing_wave_bg"
    )
    val onCanvasPrimary = colorScheme.onBackground
    val onCanvasMuted = colorScheme.onSurfaceVariant
    val onAccentInk = if (activeAccent.luminance() > 0.45f) Color(0xFF111214) else colorScheme.onPrimary
    val topBarIconInk = if (track == null) {
        if (tokens.isDark) Color.White.copy(alpha = 0.88f) else colorScheme.onSurface
    } else {
        onAccentInk
    }

    val coroutineScope = rememberCoroutineScope()
    val sheetOffsetY = remember { Animatable(0f) }
    var containerHeightPx by remember { mutableFloatStateOf(1800f) }
    var isDismissing by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { size ->
                if (size.height > 0) containerHeightPx = size.height.toFloat()
            }
            .then(
                if (!isPersistentPane) {
                    Modifier.drawBehind {
                        val fraction = (sheetOffsetY.value / containerHeightPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
                        drawRect(Color.Black.copy(alpha = (1f - fraction) * 0.60f))
                    }
                } else {
                    Modifier
                }
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (!isPersistentPane) {
                        Modifier.graphicsLayer {
                            val offset = sheetOffsetY.value.coerceAtLeast(0f)
                            val fraction = (offset / containerHeightPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
                            translationY = offset
                            val scaleFactor = 1f - (fraction * 0.045f)
                            scaleX = scaleFactor
                            scaleY = scaleFactor
                            val cornerPx = (fraction * 28f).dp.toPx()
                            shape = RoundedCornerShape(topStart = cornerPx, topEnd = cornerPx)
                            clip = offset > 0.5f
                        }
                    } else {
                        Modifier
                    }
                )
                .background(baseBg)
                .pointerInput(isQueueExpanded, showFloatingLyrics, isPersistentPane, track?.id) {
                    if (!showFloatingLyrics) {
                        val velocityTracker = VelocityTracker()
                        var dragAccumY = 0f
                        var handledQueueSwipe = false
                        detectVerticalDragGestures(
                            onDragStart = {
                                velocityTracker.resetTracking()
                                dragAccumY = 0f
                                handledQueueSwipe = false
                            },
                            onVerticalDrag = { change, dragAmount ->
                                if (isDismissing) return@detectVerticalDragGestures
                                dragAccumY += dragAmount
                                if (!isQueueExpanded) {
                                    // Swipe UP -> expand Up-Next Queue inline
                                    if (track != null && dragAccumY < -72f && sheetOffsetY.value <= 2f && !handledQueueSwipe) {
                                        handledQueueSwipe = true
                                        MixaHaptics.confirm(view)
                                        isQueueExpanded = true
                                        return@detectVerticalDragGestures
                                    }
                                    // Swipe DOWN -> dismiss Now Playing sheet (modal mode only)
                                    if (!isPersistentPane) {
                                        val nextOffset = (sheetOffsetY.value + dragAmount).coerceAtLeast(0f)
                                        if (nextOffset > 0f || sheetOffsetY.value > 0f) {
                                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                                            coroutineScope.launch { sheetOffsetY.snapTo(nextOffset) }
                                        }
                                    }
                                } else {
                                    // When queue is expanded, swipe DOWN collapses queue cleanly
                                    if (dragAccumY > 76f && !handledQueueSwipe) {
                                        handledQueueSwipe = true
                                        MixaHaptics.tap(view)
                                        isQueueExpanded = false
                                    }
                                }
                            },
                            onDragEnd = {
                                if (isPersistentPane || isDismissing) return@detectVerticalDragGestures
                                val velocityY = velocityTracker.calculateVelocity().y
                                val currentOffset = sheetOffsetY.value
                                val dismissThreshold = containerHeightPx * 0.22f
                                if (!isQueueExpanded && (currentOffset > dismissThreshold || velocityY > 1100f)) {
                                    isDismissing = true
                                    MixaHaptics.gestureEnd(view)
                                    coroutineScope.launch {
                                        sheetOffsetY.animateTo(
                                            targetValue = containerHeightPx,
                                            animationSpec = tween(durationMillis = 175, easing = FastOutSlowInEasing)
                                        )
                                        onDismiss()
                                    }
                                } else if (currentOffset > 0f) {
                                    coroutineScope.launch {
                                        sheetOffsetY.animateTo(
                                            targetValue = 0f,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                                stiffness = Spring.StiffnessMedium
                                            )
                                        )
                                    }
                                }
                            },
                            onDragCancel = {
                                if (!isPersistentPane && !isDismissing && sheetOffsetY.value > 0f) {
                                    coroutineScope.launch {
                                        sheetOffsetY.animateTo(
                                            targetValue = 0f,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                                stiffness = Spring.StiffnessMedium
                                            )
                                        )
                                    }
                                }
                            }
                        )
                    }
                }
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val screenWidth = maxWidth
                val screenHeight = maxHeight

                // Asymmetric organic top accent block & subtle bottom layered charcoal wave (Image 1 aesthetic)
                val headerSweepFraction by animateFloatAsState(
                    targetValue = if (isQueueExpanded) 0.21f else 0.30f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    label = "organic_header_sweep"
                )

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height

                    // 1. Top asymmetric organic color-blocked accent shape sweeping behind nav icons & arch
                    val leftDropY = h * headerSweepFraction
                    val rightDropY = h * (headerSweepFraction - 0.085f).coerceAtLeast(0.12f)
                    val topOrganicPath = Path().apply {
                        moveTo(0f, 0f)
                        lineTo(w, 0f)
                        lineTo(w, rightDropY)
                        // Fluid S-curve flowing higher on right, sweeping down on left like Image 1
                        cubicTo(
                            w * 0.86f, rightDropY + h * 0.035f,
                            w * 0.66f, rightDropY - h * 0.005f,
                            w * 0.54f, (leftDropY + rightDropY) * 0.52f
                        )
                        cubicTo(
                            w * 0.44f, leftDropY + h * 0.015f,
                            w * 0.22f, leftDropY + h * 0.025f,
                            0f, leftDropY - h * 0.015f
                        )
                        close()
                    }
                    drawPath(
                        path = topOrganicPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                topWaveStart,
                                headerAccentDeep
                            ),
                            startY = 0f,
                            endY = leftDropY + h * 0.05f
                        )
                    )

                    // 2. Subtle bottom organic stepped dark charcoal wave anchoring controls
                    val bottomWaveLeftY = h * 0.875f
                    val bottomWaveRightY = h * 0.835f
                    val bottomWavePath = Path().apply {
                        moveTo(0f, bottomWaveLeftY)
                        cubicTo(
                            w * 0.28f, bottomWaveLeftY - h * 0.01f,
                            w * 0.42f, bottomWaveLeftY - h * 0.015f,
                            w * 0.52f, (bottomWaveLeftY + bottomWaveRightY) * 0.5f
                        )
                        cubicTo(
                            w * 0.62f, bottomWaveRightY - h * 0.008f,
                            w * 0.82f, bottomWaveRightY - h * 0.005f,
                            w, bottomWaveRightY + h * 0.01f
                        )
                        lineTo(w, h)
                        lineTo(0f, h)
                        close()
                    }
                    drawPath(
                        path = bottomWavePath,
                        color = elevatedWaveColor
                    )

                    // 3. Soft ambient halo behind curved scrubber (Glassmorphism mode when active)
                    if (glassEnabled && !isQueueExpanded && track != null) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    activeAccent.copy(alpha = 0.13f),
                                    Color.Transparent
                                ),
                                center = Offset(w * 0.5f, h * 0.58f),
                                radius = w * 0.56f
                            ),
                            radius = w * 0.56f,
                            center = Offset(w * 0.5f, h * 0.58f)
                        )
                    }
                }

                // Responsive arch dimensions adapted for both portrait full-screen and compact landscape square panes
                val isCompactHeight = screenHeight < 520.dp
                val archWidth = if (isCompactHeight) {
                    minOf(screenWidth * 0.56f, screenHeight * 0.44f).coerceIn(132.dp, 224.dp)
                } else {
                    (screenWidth * 0.62f).coerceIn(176.dp, 296.dp)
                }
                val expandedArchHeight = if (isCompactHeight) {
                    (screenHeight * 0.50f).coerceIn(142.dp, 256.dp)
                } else {
                    (screenHeight * 0.49f).coerceIn(190.dp, 420.dp)
                }
                val collapsedArchHeight = if (isCompactHeight) {
                    (screenHeight * 0.24f).coerceIn(82.dp, 138.dp)
                } else {
                    (screenHeight * 0.24f).coerceIn(112.dp, 224.dp)
                }
                val animatedArchHeight by animateDpAsState(
                    targetValue = if (isQueueExpanded) collapsedArchHeight else expandedArchHeight,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    label = "hanging_arch_height"
                )
                val arcRingPadding = if (isCompactHeight) 11.dp else 16.dp
                val scrubberBottomReserve = if (isCompactHeight) 30.dp else 42.dp
                val isFavorite = track != null && (track.id in favoriteIds || track.isFavorite)

                // Main vertical layout: Hero Hanging Arch + Scrubber OR Expanded Queue + Single Glassmorphic Bar
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 580.dp)
                        .align(Alignment.TopCenter),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Hero Hanging-Arch Album Art + Hugging Curved Arc Scrubber
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        // Curved Arc Progress Scrubber hugging the bottom semicircle of the hanging arch
                        val progress by playbackProgressFlow.collectAsStateWithLifecycle()
                        val effectiveDuration = progress.durationMs.takeIf { it > 0L } ?: playbackState.durationMs

                        Box(
                            modifier = Modifier
                                .width(archWidth + arcRingPadding * 2 + 24.dp)
                                .height(
                                    animatedArchHeight + if (isQueueExpanded || track == null) {
                                        if (isCompactHeight) 6.dp else 10.dp
                                    } else {
                                        arcRingPadding + scrubberBottomReserve
                                    }
                                ),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            // 1. Curved Arc Scrubber drawn behind the arch (its ring sits OUTSIDE the arch perimeter)
                            // so touches on the album art go straight to the hanging-arch drag handler!
                            if (!isQueueExpanded && track != null) {
                                CurvedArcProgressScrubber(
                                    positionMs = progress.positionMs,
                                    durationMs = effectiveDuration,
                                    isLiveStream = track.isLiveStream,
                                    archWidth = archWidth,
                                    archHeight = animatedArchHeight,
                                    ringPadding = arcRingPadding,
                                    accentColor = activeAccent,
                                    thumbHoleColor = baseBg,
                                    glassEnabled = glassEnabled,
                                    timestampColor = onCanvasPrimary,
                                    onSeekTo = onSeekTo,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            // 2. Hanging Arch Container (flat top edge, full semicircle bottom)
                            val archShape = RoundedCornerShape(
                                topStartPercent = 0,
                                topEndPercent = 0,
                                bottomStartPercent = 50,
                                bottomEndPercent = 50
                            )

                            Box(
                                modifier = Modifier
                                    .width(archWidth)
                                    .height(animatedArchHeight)
                                    .shadow(
                                        elevation = if (glassEnabled) 26.dp else 8.dp,
                                        shape = archShape,
                                        ambientColor = Color.Black,
                                        spotColor = Color.Black
                                    )
                                    .clip(archShape)
                                    .background(colorScheme.surfaceContainerHigh)
                                    .pointerInput(track?.id, isQueueExpanded, isPersistentPane) {
                                        var totalDragX = 0f
                                        var totalDragY = 0f
                                        var axisLocked: Int = 0 // 0=none, 1=horizontal, 2=vertical
                                        var gestureHandled = false
                                        detectDragGestures(
                                            onDragStart = {
                                                totalDragX = 0f
                                                totalDragY = 0f
                                                axisLocked = 0
                                                gestureHandled = false
                                                MixaHaptics.gestureStart(view)
                                            },
                                            onDrag = { change, dragAmount ->
                                                if (gestureHandled) return@detectDragGestures
                                                totalDragX += dragAmount.x
                                                totalDragY += dragAmount.y

                                                if (axisLocked == 0 && (abs(totalDragX) > 12f || abs(totalDragY) > 12f)) {
                                                    axisLocked = if (abs(totalDragY) >= abs(totalDragX)) 2 else 1
                                                }

                                                if (axisLocked == 1 && track != null) {
                                                    change.consume()
                                                    if (totalDragX < -64f) {
                                                        gestureHandled = true
                                                        MixaHaptics.confirm(view)
                                                        onSkipNext()
                                                    } else if (totalDragX > 64f) {
                                                        gestureHandled = true
                                                        MixaHaptics.confirm(view)
                                                        onSkipPrevious()
                                                    }
                                                } else if (axisLocked == 2) {
                                                    change.consume()
                                                    if (!isQueueExpanded && track != null && totalDragY < -44f) {
                                                        // Drag UP on album art -> slide playlist up from the bottom
                                                        gestureHandled = true
                                                        MixaHaptics.confirm(view)
                                                        isQueueExpanded = true
                                                    } else if (isQueueExpanded && totalDragY > 44f) {
                                                        // Pull DOWN on album art -> slide playlist back down to close
                                                        gestureHandled = true
                                                        MixaHaptics.tap(view)
                                                        isQueueExpanded = false
                                                    } else if (!isPersistentPane && !isQueueExpanded && totalDragY > 0f && !isDismissing) {
                                                        val nextOffset = (sheetOffsetY.value + dragAmount.y).coerceAtLeast(0f)
                                                        coroutineScope.launch { sheetOffsetY.snapTo(nextOffset) }
                                                    }
                                                }
                                            },
                                            onDragEnd = {
                                                if (!isPersistentPane && !isDismissing && !isQueueExpanded && sheetOffsetY.value > 0f) {
                                                    val dismissThreshold = containerHeightPx * 0.20f
                                                    if (sheetOffsetY.value > dismissThreshold) {
                                                        isDismissing = true
                                                        MixaHaptics.gestureEnd(view)
                                                        coroutineScope.launch {
                                                            sheetOffsetY.animateTo(
                                                                targetValue = containerHeightPx,
                                                                animationSpec = tween(175, easing = FastOutSlowInEasing)
                                                            )
                                                            onDismiss()
                                                        }
                                                    } else {
                                                        coroutineScope.launch {
                                                            sheetOffsetY.animateTo(
                                                                targetValue = 0f,
                                                                animationSpec = spring(
                                                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                                                    stiffness = Spring.StiffnessMedium
                                                                )
                                                            )
                                                        }
                                                    }
                                                }
                                            },
                                            onDragCancel = {
                                                if (!isPersistentPane && !isDismissing && sheetOffsetY.value > 0f) {
                                                    coroutineScope.launch {
                                                        sheetOffsetY.animateTo(
                                                            targetValue = 0f,
                                                            animationSpec = spring(
                                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                                                stiffness = Spring.StiffnessMedium
                                                            )
                                                        )
                                                    }
                                                }
                                            }
                                        )
                                    }
                                    .testTag("now_playing_hanging_arch")
                            ) {
                                if (track != null) {
                                    Crossfade(
                                        targetState = showFloatingLyrics && !isQueueExpanded,
                                        animationSpec = tween(220),
                                        label = "arch_artwork_or_lyrics",
                                        modifier = Modifier.fillMaxSize()
                                    ) { showingLyricsInArch ->
                                        if (showingLyricsInArch) {
                                            InlineArchLyricsView(
                                                lyricsState = lyricsState,
                                                positionMs = progress.positionMs,
                                                accentColor = activeAccent,
                                                onSeekTo = onSeekTo,
                                                onRefresh = onRefreshLyrics,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Box(modifier = Modifier.fillMaxSize()) {
                                                TrackArtwork(
                                                    artworkUri = track.artworkUri,
                                                    contentDescription = track.title,
                                                    cornerRadius = 0.dp,
                                                    decodeSizePx = 1440,
                                                    useGenericMusicIconFallback = true,
                                                    iconTint = activeAccent,
                                                    iconSize = if (isQueueExpanded || isCompactHeight) 48.dp else 72.dp,
                                                    modifier = Modifier.fillMaxSize()
                                                )

                                                // Bottom dark gradient scrim inside arch for crisp white title & artist
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .background(
                                                            Brush.verticalGradient(
                                                                0.0f to Color.Black.copy(alpha = 0.16f),
                                                                0.44f to Color.Transparent,
                                                                0.72f to Color(0xBD10100F),
                                                                1.0f to Color(0xF20B0B0A)
                                                            )
                                                        )
                                                )

                                                // Track Title + Artist seated inside the arch curve with generous side padding
                                                Column(
                                                    modifier = Modifier
                                                        .align(Alignment.BottomCenter)
                                                        .fillMaxWidth()
                                                        .padding(
                                                            start = if (isCompactHeight) 22.dp else 26.dp,
                                                            end = if (isCompactHeight) 22.dp else 26.dp,
                                                            bottom = when {
                                                                isQueueExpanded -> 14.dp
                                                                isCompactHeight -> 20.dp
                                                                else -> 30.dp
                                                            }
                                                        ),
                                                    horizontalAlignment = Alignment.CenterHorizontally
                                                ) {
                                                    Text(
                                                        text = track.title,
                                                        style = MaterialTheme.typography.titleLarge.copy(
                                                            fontSize = when {
                                                                isQueueExpanded -> 15.sp
                                                                isCompactHeight -> 16.sp
                                                                else -> 20.sp
                                                            },
                                                            fontWeight = FontWeight.Bold,
                                                            letterSpacing = (-0.3).sp
                                                        ),
                                                        color = Color.White,
                                                        textAlign = TextAlign.Center,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Spacer(modifier = Modifier.height(2.dp))
                                                    Text(
                                                        text = track.artist,
                                                        style = MaterialTheme.typography.bodySmall.copy(
                                                            fontSize = if (isQueueExpanded || isCompactHeight) 11.sp else 13.sp,
                                                            fontWeight = FontWeight.Medium
                                                        ),
                                                        color = Color.White.copy(alpha = 0.78f),
                                                        textAlign = TextAlign.Center,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    // Sleek dark obsidian idle hanging-arch card with generous horizontal padding so text never clips
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.verticalGradient(
                                                    colors = listOf(
                                                        Color(0xFF1C1E25),
                                                        Color(0xFF121318),
                                                        Color(0xFF0A0B0E)
                                                    )
                                                )
                                            )
                                            .testTag("now_playing_idle_card")
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.Center)
                                                .padding(bottom = if (isCompactHeight) 54.dp else 64.dp)
                                                .size(if (isCompactHeight) 50.dp else 72.dp)
                                                .clip(RoundedCornerShape(16.dp))
                                                .border(
                                                    width = 1.dp,
                                                    color = Color.White.copy(alpha = 0.16f),
                                                    shape = RoundedCornerShape(16.dp)
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Image(
                                                painter = painterResource(id = R.drawable.img_mixa_splash_logo),
                                                contentDescription = "Mixa ready to play",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }

                                        Column(
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                .fillMaxWidth()
                                                .padding(
                                                    start = if (isCompactHeight) 28.dp else 32.dp,
                                                    end = if (isCompactHeight) 28.dp else 32.dp,
                                                    bottom = if (isCompactHeight) 32.dp else 40.dp
                                                ),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                text = "Ready to Play",
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontSize = if (isCompactHeight) 15.sp else 19.sp,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = Color.White,
                                                textAlign = TextAlign.Center,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = "Pick a track or press Play",
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    fontSize = if (isCompactHeight) 10.sp else 12.sp
                                                ),
                                                color = Color.White.copy(alpha = 0.66f),
                                                textAlign = TextAlign.Center,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }

                                // Subtle inner rim highlight on arch curve
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .border(
                                            width = 1.dp,
                                            brush = Brush.verticalGradient(
                                                colors = listOf(
                                                    Color.Transparent,
                                                    Color.White.copy(alpha = if (glassEnabled) 0.18f else 0.10f)
                                                )
                                            ),
                                            shape = archShape
                                        )
                                )
                            }
                        }

                        // Top Floating Navigation Row sitting over the asymmetric organic header
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (!isPersistentPane) Modifier.windowInsetsPadding(WindowInsets.statusBars) else Modifier)
                                .padding(horizontal = if (isCompactHeight) 6.dp else 10.dp, vertical = if (isCompactHeight) 4.dp else 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!isPersistentPane || isQueueExpanded) {
                                IconButton(
                                    onClick = {
                                        MixaHaptics.tap(view)
                                        if (isQueueExpanded) {
                                            isQueueExpanded = false
                                        } else {
                                            onDismiss()
                                        }
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("now_playing_collapse_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                        contentDescription = if (isQueueExpanded) "Collapse queue" else "Back",
                                        tint = topBarIconInk,
                                        modifier = Modifier.size(if (isCompactHeight) 26.dp else 30.dp)
                                    )
                                }
                            } else {
                                Spacer(modifier = Modifier.size(40.dp))
                            }

                            Box {
                                IconButton(
                                    onClick = {
                                        MixaHaptics.tap(view)
                                        showOverflowMenu = true
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("now_playing_menu_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Menu,
                                        contentDescription = "More player options",
                                        tint = topBarIconInk,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }

                                DropdownMenu(
                                    expanded = showOverflowMenu,
                                    onDismissRequest = { showOverflowMenu = false }
                                ) {
                                    if (track != null) {
                                        DropdownMenuItem(
                                            text = { Text(if (isFavorite) "Remove Favorite" else "Add to Favorites") },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                                                    contentDescription = null,
                                                    tint = if (isFavorite) activeAccent else MaterialTheme.colorScheme.onSurface
                                                )
                                            },
                                            onClick = {
                                                showOverflowMenu = false
                                                MixaHaptics.toggle(view, !isFavorite)
                                                onToggleFavorite(track)
                                            },
                                            modifier = Modifier.testTag("now_playing_favorite_button")
                                        )
                                        DropdownMenuItem(
                                            text = { Text(if (showFloatingLyrics) "Hide Synced Lyrics" else "Synced Lyrics") },
                                            leadingIcon = { Icon(Icons.Rounded.Lyrics, contentDescription = null) },
                                            onClick = {
                                                showOverflowMenu = false
                                                showFloatingLyrics = !showFloatingLyrics
                                            },
                                            modifier = Modifier.testTag("now_playing_lyrics_button")
                                        )
                                        DropdownMenuItem(
                                            text = {
                                                val spec = playbackState.activeStreamInfo.ifBlank { "Audio Quality & Specs" }
                                                Text(spec, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            },
                                            leadingIcon = { Icon(Icons.Rounded.Tune, contentDescription = null) },
                                            onClick = {
                                                showOverflowMenu = false
                                                showQualitySwitcher = true
                                            },
                                            modifier = Modifier.testTag("now_playing_quality_pill")
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Add to Playlist") },
                                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null) },
                                            onClick = {
                                                showOverflowMenu = false
                                                showAddToPlaylist = true
                                            },
                                            modifier = Modifier.testTag("now_playing_add_playlist_button")
                                        )
                                        DropdownMenuItem(
                                            text = {
                                                val repeatLabel = when (playbackState.repeatMode) {
                                                    RepeatModeState.OFF -> "Repeat: Off"
                                                    RepeatModeState.ALL -> "Repeat: All"
                                                    RepeatModeState.ONE -> "Repeat: One"
                                                }
                                                Text(repeatLabel)
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = if (playbackState.repeatMode == RepeatModeState.ONE) {
                                                        Icons.Rounded.RepeatOne
                                                    } else {
                                                        Icons.Rounded.Repeat
                                                    },
                                                    contentDescription = null
                                                )
                                            },
                                            onClick = {
                                                showOverflowMenu = false
                                                MixaHaptics.confirm(view)
                                                onCycleRepeat()
                                            },
                                            modifier = Modifier.testTag("now_playing_repeat_button")
                                        )
                                        if (track.source == TrackSource.YOUTUBE && !track.videoId.isNullOrBlank()) {
                                            DropdownMenuItem(
                                                text = { Text("Start Track Radio") },
                                                leadingIcon = { Icon(Icons.Rounded.Radio, contentDescription = null) },
                                                onClick = {
                                                    showOverflowMenu = false
                                                    onStartRadio(track)
                                                },
                                                modifier = Modifier.testTag("now_playing_radio_button")
                                            )
                                        }
                                    }
                                    DropdownMenuItem(
                                        text = { Text("Studio Equalizer") },
                                        leadingIcon = { Icon(Icons.Rounded.GraphicEq, contentDescription = null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            onOpenEqualizer()
                                        },
                                        modifier = Modifier.testTag("now_playing_eq_button")
                                    )
                                    if (playbackState.queue.isNotEmpty()) {
                                        DropdownMenuItem(
                                            text = { Text("Save Queue as Playlist") },
                                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null) },
                                            onClick = {
                                                showOverflowMenu = false
                                                showSaveQueueDialog = true
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Stream Error Recovery Banner (if needed)
                    if (track != null && (playbackState.streamError != null || playbackState.errorMessage != null)) {
                        val info = playbackState.streamError ?: StreamErrorInfo(
                            category = StreamErrorCategory.UNKNOWN,
                            title = playbackState.errorMessage ?: "Stream playback interrupted",
                            detail = "Tap Retry or switch audio format to recover playback.",
                            canSwitchFormat = track.source == TrackSource.YOUTUBE
                        )
                        Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
                            StreamErrorRecoveryCard(
                                errorInfo = info,
                                isYoutubeSignedIn = isYoutubeSignedIn,
                                hasNextTrack = playbackState.currentIndex in 0 until playbackState.queue.lastIndex,
                                onRetry = onRetryStream,
                                onSwitchFormat = onSwitchStreamFormat,
                                onSkipNext = onSkipNext,
                                onSignIn = onOpenAccountSheet
                            )
                        }
                    }

                    // Lower Stage: Balanced transport & utility controls (when collapsed)
                    // or Up-Next Queue with compact bottom transport bar (when expanded).
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .then(
                                if (!isPersistentPane) {
                                    Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                                } else {
                                    Modifier
                                }
                            )
                    ) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = !isQueueExpanded,
                            enter = fadeIn(tween(180)),
                            exit = fadeOut(tween(140)),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            val playBtnSize = if (isCompactHeight) 56.dp else 68.dp
                            val skipBtnSize = if (isCompactHeight) 44.dp else 48.dp
                            val auxBtnSize = if (isCompactHeight) 42.dp else 48.dp

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.SpaceEvenly,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(
                                        horizontal = if (isCompactHeight) 14.dp else 22.dp,
                                        vertical = if (isCompactHeight) 4.dp else 10.dp
                                    )
                            ) {
                                if (track == null) {
                                    NowPlayingMiniChip(
                                        icon = Icons.Rounded.MusicNote,
                                        label = "Tap Play to Start",
                                        highlighted = true,
                                        accent = activeAccent,
                                        glassEnabled = glassEnabled,
                                        onCanvasPrimary = onCanvasPrimary,
                                        onCanvasMuted = onCanvasMuted,
                                        onClick = {
                                            MixaHaptics.confirm(view)
                                            onTogglePlayPause()
                                        },
                                        tag = "now_playing_idle_play_chip"
                                    )
                                }

                                // Spacious Primary Transport Controls Row:
                                // Shuffle · Previous · Play/Pause · Next · Queue
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val isIdle = track == null
                                    val controlAlpha = if (isIdle) 0.36f else 1f

                                    IconButton(
                                        onClick = {
                                            if (!isIdle) {
                                                MixaHaptics.toggle(view, !playbackState.shuffleEnabled)
                                                onToggleShuffle()
                                            }
                                        },
                                        enabled = !isIdle,
                                        modifier = Modifier
                                            .size(auxBtnSize)
                                            .testTag("now_playing_shuffle_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Shuffle,
                                            contentDescription = "Shuffle",
                                            tint = if (!isIdle && playbackState.shuffleEnabled) {
                                                activeAccent
                                            } else {
                                                onCanvasMuted.copy(alpha = controlAlpha)
                                            },
                                            modifier = Modifier.size(if (isCompactHeight) 20.dp else 22.dp)
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            if (!isIdle) {
                                                MixaHaptics.tap(view)
                                                onSkipPrevious()
                                            }
                                        },
                                        enabled = !isIdle,
                                        modifier = Modifier
                                            .size(skipBtnSize)
                                            .testTag("now_playing_prev_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.SkipPrevious,
                                            contentDescription = "Previous track",
                                            tint = onCanvasPrimary.copy(alpha = controlAlpha),
                                            modifier = Modifier.size(if (isCompactHeight) 28.dp else 32.dp)
                                        )
                                    }

                                    Surface(
                                        shape = CircleShape,
                                        color = if (isIdle) {
                                            Color.White.copy(alpha = 0.14f)
                                        } else {
                                            activeAccent
                                        },
                                        shadowElevation = if (!isIdle && glassEnabled) 12.dp else 4.dp,
                                        border = if (isIdle) {
                                            BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
                                        } else {
                                            null
                                        },
                                        modifier = Modifier
                                            .size(playBtnSize)
                                            .clip(CircleShape)
                                            .hapticClickable(kind = MixaHapticKind.CONFIRM) {
                                                onTogglePlayPause()
                                            }
                                            .testTag("now_playing_play_pause_button")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = if (playbackState.isPlaying) {
                                                    Icons.Rounded.Pause
                                                } else {
                                                    Icons.Rounded.PlayArrow
                                                },
                                                contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
                                                tint = if (isIdle) Color.White else onAccentInk,
                                                modifier = Modifier.size(if (isCompactHeight) 30.dp else 34.dp)
                                            )
                                        }
                                    }

                                    IconButton(
                                        onClick = {
                                            if (!isIdle) {
                                                MixaHaptics.tap(view)
                                                onSkipNext()
                                            }
                                        },
                                        enabled = !isIdle,
                                        modifier = Modifier
                                            .size(skipBtnSize)
                                            .testTag("now_playing_next_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.SkipNext,
                                            contentDescription = "Next track",
                                            tint = onCanvasPrimary.copy(alpha = controlAlpha),
                                            modifier = Modifier.size(if (isCompactHeight) 28.dp else 32.dp)
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            if (!isIdle || playbackState.queue.isNotEmpty()) {
                                                MixaHaptics.tap(view)
                                                isQueueExpanded = true
                                            }
                                        },
                                        enabled = !isIdle || playbackState.queue.isNotEmpty(),
                                        modifier = Modifier
                                            .size(auxBtnSize)
                                            .testTag("now_playing_queue_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                                            contentDescription = "Up next queue",
                                            tint = onCanvasMuted.copy(alpha = controlAlpha),
                                            modifier = Modifier.size(if (isCompactHeight) 21.dp else 23.dp)
                                        )
                                    }
                                }

                                // Bottom Utility Row: Save · Lyrics (inline arch toggle) · Format Signal Path
                                if (track != null) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(if (isCompactHeight) 8.dp else 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        NowPlayingMiniChip(
                                            icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                                            label = if (isFavorite) "Saved" else "Save",
                                            highlighted = isFavorite,
                                            accent = activeAccent,
                                            glassEnabled = glassEnabled,
                                            onCanvasPrimary = onCanvasPrimary,
                                            onCanvasMuted = onCanvasMuted,
                                            onClick = {
                                                MixaHaptics.toggle(view, !isFavorite)
                                                onToggleFavorite(track)
                                            },
                                            tag = "now_playing_quick_favorite"
                                        )
                                        NowPlayingMiniChip(
                                            icon = Icons.Rounded.Lyrics,
                                            label = "Lyrics",
                                            highlighted = showFloatingLyrics,
                                            accent = activeAccent,
                                            glassEnabled = glassEnabled,
                                            onCanvasPrimary = onCanvasPrimary,
                                            onCanvasMuted = onCanvasMuted,
                                            onClick = {
                                                MixaHaptics.tap(view)
                                                showFloatingLyrics = !showFloatingLyrics
                                            },
                                            tag = "now_playing_quick_lyrics"
                                        )
                                        NowPlayingMiniChip(
                                            icon = Icons.Rounded.Tune,
                                            label = track.formatBadgeLabel,
                                            highlighted = false,
                                            accent = activeAccent,
                                            glassEnabled = glassEnabled,
                                            onCanvasPrimary = onCanvasPrimary,
                                            onCanvasMuted = onCanvasMuted,
                                            isMonospace = true,
                                            onClick = {
                                                MixaHaptics.tap(view)
                                                showQualitySwitcher = true
                                            },
                                            tag = "now_playing_quick_quality"
                                        )
                                    }
                                }
                            }
                        }

                        androidx.compose.animation.AnimatedVisibility(
                            visible = isQueueExpanded,
                            enter = slideInVertically(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                ),
                                initialOffsetY = { it }
                            ) + fadeIn(tween(180)),
                            exit = slideOutVertically(
                                animationSpec = tween(durationMillis = 210, easing = FastOutSlowInEasing),
                                targetOffsetY = { it }
                            ) + fadeOut(tween(140)),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            val dragState = rememberDragReorderState()
                            val queue = playbackState.queue

                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 20.dp)
                                    .testTag("now_playing_expanded_queue_section")
                            ) {
                                // Pull-down handle + Queue Utility Bar
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .pointerInput(Unit) {
                                            var pullDownAccum = 0f
                                            var collapsed = false
                                            detectVerticalDragGestures(
                                                onDragStart = {
                                                    pullDownAccum = 0f
                                                    collapsed = false
                                                },
                                                onVerticalDrag = { _, dragAmount ->
                                                    if (collapsed) return@detectVerticalDragGestures
                                                    pullDownAccum += dragAmount
                                                    if (pullDownAccum > 52f) {
                                                        collapsed = true
                                                        MixaHaptics.tap(view)
                                                        isQueueExpanded = false
                                                    }
                                                }
                                            )
                                        }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 6.dp, bottom = 4.dp)
                                            .width(36.dp)
                                            .height(4.dp)
                                            .clip(CircleShape)
                                            .background(onCanvasMuted.copy(alpha = 0.35f))
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "UP NEXT · ${queue.size}",
                                            style = SonoraMonoBadgeStyle.copy(
                                                letterSpacing = 1.0.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = activeAccent
                                        )

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            if (queue.size > 1) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = if (queueReorderMode) {
                                                        activeAccent
                                                    } else if (glassEnabled && tokens.isDark) {
                                                        Color.White.copy(alpha = 0.08f)
                                                    } else {
                                                        colorScheme.surfaceContainerHigh
                                                    },
                                                    modifier = Modifier
                                                        .clip(CircleShape)
                                                        .hapticClickable(kind = MixaHapticKind.TAP) {
                                                            queueReorderMode = !queueReorderMode
                                                        }
                                                        .testTag("now_playing_queue_drag_toggle")
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.DragHandle,
                                                            contentDescription = "Toggle drag reorder",
                                                            tint = if (queueReorderMode) onAccentInk else onCanvasPrimary,
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                        Text(
                                                            text = if (queueReorderMode) "Done" else "Reorder",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = if (queueReorderMode) onAccentInk else onCanvasPrimary
                                                        )
                                                    }
                                                }
                                            }

                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = "Radio",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = onCanvasMuted
                                                )
                                                Switch(
                                                    checked = playbackState.isRadioActive,
                                                    onCheckedChange = { checked ->
                                                        MixaHaptics.toggle(view, checked)
                                                        onToggleAutoRadio(checked)
                                                    },
                                                    colors = SwitchDefaults.colors(
                                                        checkedThumbColor = onAccentInk,
                                                        checkedTrackColor = activeAccent
                                                    ),
                                                    modifier = Modifier.testTag("up_next_auto_radio_switch")
                                                )
                                            }
                                        }
                                    }
                                }

                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = onCanvasPrimary.copy(alpha = 0.10f)
                                )

                                // Clean queue list with drag handles on the right in Reorder mode
                                LazyColumn(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                    contentPadding = PaddingValues(vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    itemsIndexed(
                                        items = queue,
                                        key = { idx, item -> safeQueueRowKey(queue, idx, item) }
                                    ) { idx, item ->
                                        val isCurrent = idx == playbackState.currentIndex
                                        val rowKey = safeQueueRowKey(queue, idx, item)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .dragReorderItem(key = rowKey, state = dragState)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(
                                                    when {
                                                        dragState.isDragging(rowKey) -> activeAccent.copy(alpha = 0.20f)
                                                        isCurrent -> activeAccent.copy(alpha = 0.14f)
                                                        else -> Color.Transparent
                                                    }
                                                )
                                                .hapticClickable(kind = MixaHapticKind.CONFIRM) {
                                                    onJumpToQueueIndex(idx)
                                                }
                                                .padding(horizontal = 10.dp, vertical = 11.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (isCurrent) {
                                                AnimatedEqualizerBars(
                                                    isPlaying = playbackState.isPlaying,
                                                    barColor = activeAccent,
                                                    modifier = Modifier.padding(end = 10.dp)
                                                )
                                            }

                                            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                                Text(
                                                    text = item.title,
                                                    style = MaterialTheme.typography.bodyMedium.copy(
                                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium
                                                    ),
                                                    color = if (isCurrent) activeAccent else onCanvasPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (item.artist.isNotBlank()) {
                                                    Text(
                                                        text = item.artist,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = onCanvasMuted,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }

                                            Text(
                                                text = if (item.isLiveStream) "LIVE" else formatDurationMs(item.durationMs),
                                                style = SonoraMonoBadgeStyle,
                                                color = if (isCurrent) activeAccent else onCanvasMuted
                                            )

                                            if (queueReorderMode && !isCurrent) {
                                                IconButton(
                                                    onClick = {
                                                        MixaHaptics.reject(view)
                                                        onRemoveQueueItem(idx)
                                                    },
                                                    modifier = Modifier.size(34.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Close,
                                                        contentDescription = "Remove from queue",
                                                        tint = onCanvasMuted,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }

                                            AnimatedVisibility(
                                                visible = queueReorderMode,
                                                enter = fadeIn() + expandHorizontally(),
                                                exit = fadeOut() + shrinkHorizontally()
                                            ) {
                                                DragReorderHandleBadge(
                                                    key = rowKey,
                                                    index = idx,
                                                    itemCount = queue.size,
                                                    state = dragState,
                                                    onMove = onMoveQueueItem,
                                                    tint = if (isCurrent) activeAccent else onCanvasMuted,
                                                    tag = "now_playing_queue_drag_handle_$idx",
                                                    modifier = Modifier.padding(start = 6.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                // Compact bottom transport bar (no duplicated mini-player card)
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = onCanvasPrimary.copy(alpha = 0.10f)
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = {
                                            MixaHaptics.tap(view)
                                            onSkipPrevious()
                                        },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("queue_transport_prev_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.SkipPrevious,
                                            contentDescription = "Previous track",
                                            tint = onCanvasPrimary,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }

                                    Surface(
                                        shape = CircleShape,
                                        color = activeAccent,
                                        modifier = Modifier
                                            .size(50.dp)
                                            .clip(CircleShape)
                                            .hapticClickable(kind = MixaHapticKind.CONFIRM) {
                                                onTogglePlayPause()
                                            }
                                            .testTag("queue_transport_play_pause_button")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = if (playbackState.isPlaying) {
                                                    Icons.Rounded.Pause
                                                } else {
                                                    Icons.Rounded.PlayArrow
                                                },
                                                contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
                                                tint = onAccentInk,
                                                modifier = Modifier.size(26.dp)
                                            )
                                        }
                                    }

                                    IconButton(
                                        onClick = {
                                            MixaHaptics.tap(view)
                                            onSkipNext()
                                        },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("queue_transport_next_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.SkipNext,
                                            contentDescription = "Next track",
                                            tint = onCanvasPrimary,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            MixaHaptics.tap(view)
                                            isQueueExpanded = false
                                        },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("now_playing_queue_collapse_chevron")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.KeyboardArrowDown,
                                            contentDescription = "Close queue",
                                            tint = onCanvasMuted,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddToPlaylist && track != null) {
        AddToPlaylistDialog(
            track = track,
            playlists = playlists,
            onDismiss = { showAddToPlaylist = false },
            onSelectPlaylist = { playlistId -> onAddTrackToPlaylist(playlistId, track) },
            onCreateAndAdd = { name -> onCreatePlaylistAndAdd(name, track) }
        )
    }

    if (showQualitySwitcher && track != null) {
        StreamQualitySwitcherSheet(
            playbackState = playbackState,
            directFloatPcmBypassEq = directFloatPcmBypassEq,
            isEqBypassedNow = equalizerState.isBypassedForDirectPcm,
            onDismiss = { showQualitySwitcher = false },
            onSelectVariant = onSwitchStreamVariant,
            onToggleDirectPcmBypass = onToggleDirectPcmBypass,
            onOpenEqualizer = {
                showQualitySwitcher = false
                onOpenEqualizer()
            }
        )
    }

    if (showSaveQueueDialog) {
        AlertDialog(
            onDismissRequest = { showSaveQueueDialog = false },
            title = { Text("Save Queue as Playlist") },
            text = {
                TextField(
                    value = saveQueueName,
                    onValueChange = { saveQueueName = it },
                    singleLine = true,
                    placeholder = { Text("Playlist name") },
                    colors = TextFieldDefaults.colors(
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = saveQueueName.trim()
                        if (trimmed.isNotEmpty()) {
                            onSaveQueueAsPlaylist(trimmed)
                            showSaveQueueDialog = false
                        }
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveQueueDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

/**
 * Interactive Curved Arc Progress Scrubber hugging the bottom semicircle of the hanging-arch artwork.
 * Sweeps smoothly from lower-left (155°) through bottom-center (90°) to lower-right (25°), with
 * glowing accent elapsed arc, circular draggable thumb with scale feedback, and centered timestamp below.
 */
@Composable
private fun CurvedArcProgressScrubber(
    positionMs: Long,
    durationMs: Long,
    isLiveStream: Boolean,
    archWidth: Dp,
    archHeight: Dp,
    ringPadding: Dp,
    accentColor: Color,
    thumbHoleColor: Color,
    glassEnabled: Boolean,
    timestampColor: Color,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubProgress by remember { mutableFloatStateOf(0f) }

    val safeDuration = durationMs.coerceAtLeast(1L)
    val liveProgress = if (isLiveStream) {
        1f
    } else {
        (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    }
    val displayProgress = if (isScrubbing && !isLiveStream) scrubProgress else liveProgress
    val displayPositionMs = if (isScrubbing && !isLiveStream) {
        (scrubProgress * safeDuration).toLong()
    } else {
        positionMs
    }

    val thumbScale by animateFloatAsState(
        targetValue = if (isScrubbing) 1.38f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "arc_thumb_scale"
    )

    val startAngleDeg = 155f
    val totalSweepDeg = -130f // 155° -> 90° (bottom) -> 25° (right)

    Box(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(isLiveStream, durationMs, archWidth, archHeight, ringPadding) {
                    if (isLiveStream || durationMs <= 0L) return@pointerInput

                    val archW = archWidth.toPx()
                    val archH = archHeight.toPx()
                    val ringPad = ringPadding.toPx()
                    val cx = size.width / 2f
                    val cy = archH - (archW / 2f)
                    val arcRadius = (archW / 2f) + ringPad

                    fun computeProgressForPoint(pos: Offset): Float? {
                        val dx = pos.x - cx
                        val dy = pos.y - cy
                        val dist = hypot(dx, dy)
                        // Accept touches in a generous band around the curved arc
                        if (dy < -18f || dist < arcRadius * 0.52f || dist > arcRadius * 1.48f) {
                            return null
                        }
                        var angleDeg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
                        if (angleDeg < 0f) angleDeg += 360f
                        val clampedDeg = angleDeg.coerceIn(25f, 155f)
                        return ((startAngleDeg - clampedDeg) / 130f).coerceIn(0f, 1f)
                    }

                    detectTapGestures { offset ->
                        val p = computeProgressForPoint(offset) ?: return@detectTapGestures
                        MixaHaptics.tick(view)
                        onSeekTo((p * durationMs).toLong())
                    }
                }
                .pointerInput(isLiveStream, durationMs, archWidth, archHeight, ringPadding) {
                    if (isLiveStream || durationMs <= 0L) return@pointerInput

                    val archW = archWidth.toPx()
                    val archH = archHeight.toPx()
                    val ringPad = ringPadding.toPx()
                    val cx = size.width / 2f
                    val cy = archH - (archW / 2f)
                    val arcRadius = (archW / 2f) + ringPad

                    fun computeProgressUnbounded(pos: Offset): Float {
                        val dx = pos.x - cx
                        val dy = (pos.y - cy).coerceAtLeast(1f)
                        val angleDeg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
                        val clampedDeg = angleDeg.coerceIn(25f, 155f)
                        return ((startAngleDeg - clampedDeg) / 130f).coerceIn(0f, 1f)
                    }

                    detectDragGestures(
                        onDragStart = { startPos ->
                            val dx = startPos.x - cx
                            val dy = startPos.y - cy
                            val dist = hypot(dx, dy)
                            if (dy >= -16f && dist in (arcRadius * 0.56f)..(arcRadius * 1.45f)) {
                                isScrubbing = true
                                scrubProgress = computeProgressUnbounded(startPos)
                                MixaHaptics.gestureStart(view)
                            }
                        },
                        onDrag = { change, _ ->
                            if (!isScrubbing) return@detectDragGestures
                            change.consume()
                            scrubProgress = computeProgressUnbounded(change.position)
                        },
                        onDragEnd = {
                            if (isScrubbing) {
                                isScrubbing = false
                                MixaHaptics.gestureEnd(view)
                                onSeekTo((scrubProgress * durationMs).toLong())
                            }
                        },
                        onDragCancel = {
                            isScrubbing = false
                        }
                    )
                }
                .testTag("now_playing_curved_scrubber")
        ) {
            val archW = archWidth.toPx()
            val archH = archHeight.toPx()
            val ringPad = ringPadding.toPx()
            val cx = size.width / 2f
            val cy = archH - (archW / 2f)
            val arcRadius = (archW / 2f) + ringPad

            val arcTopLeft = Offset(cx - arcRadius, cy - arcRadius)
            val arcSize = Size(arcRadius * 2f, arcRadius * 2f)

            // 1. Background remaining track arc
            drawArc(
                color = timestampColor.copy(alpha = 0.14f),
                startAngle = startAngleDeg,
                sweepAngle = totalSweepDeg,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )

            // 2. Soft glow under active elapsed stroke (Glassmorphism mode)
            val activeSweep = totalSweepDeg * displayProgress
            if (glassEnabled && displayProgress > 0.005f) {
                drawArc(
                    color = accentColor.copy(alpha = 0.28f),
                    startAngle = startAngleDeg,
                    sweepAngle = activeSweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // 3. Active elapsed arc stroke
            if (displayProgress > 0.002f) {
                drawArc(
                    color = accentColor,
                    startAngle = startAngleDeg,
                    sweepAngle = activeSweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = 3.8.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // 4. Draggable circular thumb at the active arc endpoint
            if (!isLiveStream) {
                val thumbAngleDeg = startAngleDeg + activeSweep
                val thumbRad = thumbAngleDeg * (PI / 180.0)
                val tx = cx + (arcRadius * cos(thumbRad)).toFloat()
                val ty = cy + (arcRadius * sin(thumbRad)).toFloat()
                val outerRadius = 7.dp.toPx() * thumbScale
                val innerRadius = 3.5.dp.toPx() * thumbScale

                if (glassEnabled) {
                    drawCircle(
                        color = accentColor.copy(alpha = 0.30f),
                        radius = outerRadius * 1.75f,
                        center = Offset(tx, ty)
                    )
                }
                drawCircle(
                    color = accentColor,
                    radius = outerRadius,
                    center = Offset(tx, ty)
                )
                drawCircle(
                    color = thumbHoleColor,
                    radius = innerRadius,
                    center = Offset(tx, ty)
                )
            }
        }

        // Centered Elapsed Timestamp directly beneath the curved arc (monospace telemetry)
        Text(
            text = if (isLiveStream) {
                "LIVE"
            } else if (isScrubbing) {
                "${formatDurationMs(displayPositionMs)} / ${formatDurationMs(durationMs)}"
            } else {
                formatDurationMs(displayPositionMs)
            },
            style = SonoraMonoTelemetryStyle.copy(
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold
            ),
            color = if (isLiveStream || isScrubbing) accentColor else timestampColor,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 2.dp)
                .testTag("now_playing_elapsed_timestamp")
        )
    }
}



@Composable
private fun NowPlayingMiniChip(
    icon: ImageVector,
    label: String,
    highlighted: Boolean,
    accent: Color,
    glassEnabled: Boolean,
    onCanvasPrimary: Color,
    onCanvasMuted: Color,
    isMonospace: Boolean = false,
    onClick: () -> Unit,
    tag: String
) {
    val isDark = LocalSonoraTokens.current.isDark
    val bg = when {
        highlighted -> accent.copy(alpha = 0.16f)
        glassEnabled && isDark -> Color.White.copy(alpha = 0.06f)
        glassEnabled -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.82f)
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val borderColor = when {
        highlighted -> accent.copy(alpha = 0.45f)
        glassEnabled && isDark -> Color.White.copy(alpha = 0.10f)
        glassEnabled -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    val fg = if (highlighted) accent else onCanvasMuted

    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, borderColor, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (highlighted) accent else onCanvasPrimary.copy(alpha = 0.85f),
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = label,
            style = if (isMonospace) {
                SonoraMonoBadgeStyle.copy(fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
            } else {
                MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
            },
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Scrollable synced-lyrics view rendered directly inside the upper hanging-arch container
 * when the user taps the Lyrics utility pill.
 */
@Composable
private fun InlineArchLyricsView(
    lyricsState: LyricsUiState,
    positionMs: Long,
    accentColor: Color,
    onSeekTo: (Long) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lines = lyricsState.document?.lines.orEmpty()
    val adjustedMs = positionMs + lyricsState.syncOffsetMs
    val activeIdx = remember(lines, adjustedMs) {
        if (lines.isEmpty()) -1
        else lines.indexOfLast { it.timeMs <= adjustedMs }.coerceAtLeast(0)
    }
    val listState = rememberLazyListState()

    LaunchedEffect(activeIdx) {
        if (activeIdx >= 0 && lines.isNotEmpty()) {
            listState.animateScrollToItem((activeIdx - 1).coerceAtLeast(0))
        }
    }

    Box(
        modifier = modifier
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xF0121318),
                        Color(0xF50A0B0E)
                    )
                )
            )
            .testTag("now_playing_inline_lyrics_arch")
    ) {
        when {
            lyricsState.isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = accentColor, strokeWidth = 2.dp)
                }
            }
            lines.isEmpty() -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lyrics,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.45f),
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = lyricsState.errorMessage ?: "No synced lyrics found",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.72f),
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    TextButton(onClick = onRefresh) {
                        Text("Refresh", color = accentColor, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            else -> {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(top = 48.dp, bottom = 52.dp, start = 20.dp, end = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(lines, key = { idx, l -> "${l.timeMs}_$idx" }) { idx, line ->
                        val isActive = idx == activeIdx
                        Text(
                            text = line.text.ifBlank { "♪" },
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = if (isActive) 16.sp else 13.5.sp,
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (isActive) Color.White else Color.White.copy(alpha = 0.42f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onSeekTo(line.timeMs) }
                                .padding(vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StreamErrorRecoveryCard(
    errorInfo: StreamErrorInfo,
    isYoutubeSignedIn: Boolean,
    hasNextTrack: Boolean,
    onRetry: () -> Unit,
    onSwitchFormat: () -> Unit,
    onSkipNext: () -> Unit,
    onSignIn: () -> Unit
) {
    val tokens = LocalSonoraTokens.current
    val errorBg = MaterialTheme.colorScheme.errorContainer
    val onErrorBg = MaterialTheme.colorScheme.onErrorContainer

    val leadIcon = when (errorInfo.category) {
        StreamErrorCategory.NETWORK_UNAVAILABLE -> Icons.Rounded.WifiOff
        StreamErrorCategory.RESTRICTED_OR_LOGIN -> Icons.Rounded.VerifiedUser
        else -> Icons.Rounded.ErrorOutline
    }

    Surface(
        shape = RoundedCornerShape(tokens.cardCornerRadius),
        color = errorBg,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("stream_error_recovery_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = leadIcon,
                    contentDescription = null,
                    tint = onErrorBg,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = errorInfo.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = onErrorBg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = errorInfo.detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = onErrorBg.copy(alpha = 0.88f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                RecoveryActionPill(
                    icon = Icons.Rounded.Refresh,
                    label = "Retry",
                    containerColor = onErrorBg.copy(alpha = 0.16f),
                    contentColor = onErrorBg,
                    onClick = onRetry,
                    tag = "error_retry_button"
                )
                if (errorInfo.canSwitchFormat) {
                    RecoveryActionPill(
                        icon = Icons.Rounded.SwapHoriz,
                        label = "Try AAC / HLS",
                        containerColor = onErrorBg.copy(alpha = 0.12f),
                        contentColor = onErrorBg,
                        onClick = onSwitchFormat,
                        tag = "error_switch_format_button"
                    )
                }
                if (hasNextTrack) {
                    RecoveryActionPill(
                        icon = Icons.Rounded.SkipNext,
                        label = "Skip Track",
                        containerColor = onErrorBg.copy(alpha = 0.12f),
                        contentColor = onErrorBg,
                        onClick = onSkipNext,
                        tag = "error_skip_next_button"
                    )
                }
                if (errorInfo.suggestsSignIn && !isYoutubeSignedIn) {
                    RecoveryActionPill(
                        icon = Icons.Rounded.AccountCircle,
                        label = "Sign In",
                        containerColor = onErrorBg.copy(alpha = 0.16f),
                        contentColor = onErrorBg,
                        onClick = onSignIn,
                        tag = "error_sign_in_button"
                    )
                }
            }
        }
    }
}

@Composable
private fun RecoveryActionPill(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    tag: String
) {
    val tokens = LocalSonoraTokens.current
    Surface(
        shape = RoundedCornerShape(tokens.chipCornerRadius),
        color = containerColor,
        modifier = Modifier
            .clip(RoundedCornerShape(tokens.chipCornerRadius))
            .hapticClickable(kind = MixaHapticKind.CONFIRM, onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
