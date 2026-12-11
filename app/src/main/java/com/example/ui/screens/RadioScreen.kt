package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.streams.HiResStreamCatalog
import com.example.domain.model.PlaybackState
import com.example.domain.model.Playlist
import com.example.domain.model.Track
import com.example.domain.model.TrackSource
import com.example.ui.components.AddToPlaylistDialog
import com.example.ui.components.FormatBadgePill
import com.example.ui.components.glass.LiquidGlassBackdropHost
import com.example.ui.components.glass.LocalLiquidGlassLight
import com.example.ui.components.radio.CoverFlowRadioGallery
import com.example.ui.components.radio.LiquidGlassDeckContainer
import com.example.ui.components.radio.LiquidGlassPill
import com.example.ui.components.radio.RadioArchetypeResolver
import com.example.ui.components.radio.RadioDockContext
import com.example.ui.components.radio.RadioVisualSpec
import com.example.ui.theme.MixaHapticKind
import com.example.ui.theme.MixaHaptics
import com.example.ui.theme.SonoraMonoBadgeStyle
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

private enum class RadioFilter(val label: String) {
    ALL("All"),
    HI_RES("24-Bit Hi-Res"),
    CD_FLAC("CD FLAC"),
    CUSTOM("My URLs")
}

private val AmbientMeshBase = Color(0xFF0A0A0A)

@Composable
fun RadioScreen(
    stations: List<Track>,
    playbackState: PlaybackState,
    favoriteIds: Set<String>,
    playlists: List<Playlist>,
    onPlayTrackList: (List<Track>, Int) -> Unit,
    onTogglePlayPause: () -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onAddTrackToPlaylist: (Long, Track) -> Unit,
    onCreatePlaylistAndAdd: (String, Track) -> Unit,
    onOpenAddHiResStream: () -> Unit,
    onDeleteDirectStream: (String) -> Unit,
    onUpdateRadioDockContext: (RadioDockContext?) -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var selectedFilter by remember { mutableStateOf(RadioFilter.ALL) }
    var isListCollapsed by rememberSaveable { mutableStateOf(true) }
    var playlistDialogTrack by remember { mutableStateOf<Track?>(null) }

    val customCount = remember(stations) {
        stations.count { !HiResStreamCatalog.isCuratedStation(it.id) }
    }

    val filteredStations = remember(stations, selectedFilter) {
        when (selectedFilter) {
            RadioFilter.ALL -> stations
            RadioFilter.HI_RES -> stations.filter { it.isHiRes }
            RadioFilter.CD_FLAC -> stations.filter { it.isLossless && !it.isHiRes }
            RadioFilter.CUSTOM -> stations.filter { !HiResStreamCatalog.isCuratedStation(it.id) }
        }
    }

    val stationSpecs = remember(filteredStations) {
        filteredStations.map { RadioArchetypeResolver.resolve(it) }
    }

    val initialStationIndex = remember(selectedFilter) {
        val activeId = playbackState.currentTrack?.id
        val idx = if (activeId != null) filteredStations.indexOfFirst { it.id == activeId } else -1
        when {
            idx >= 0 -> idx
            filteredStations.size >= 5 -> 2
            else -> 0
        }
    }

    val pagerState = rememberPagerState(
        initialPage = initialStationIndex.coerceIn(0, (filteredStations.size - 1).coerceAtLeast(0)),
        pageCount = { filteredStations.size }
    )

    // Keep pager synchronized when filters, custom stations, or active playing station change
    LaunchedEffect(selectedFilter, filteredStations.size, playbackState.currentTrack?.id) {
        if (filteredStations.isEmpty()) return@LaunchedEffect
        val activeId = playbackState.currentTrack?.id
        val activeIdx = if (activeId != null) filteredStations.indexOfFirst { it.id == activeId } else -1
        val target = when {
            activeIdx >= 0 -> activeIdx
            pagerState.currentPage >= filteredStations.size -> if (filteredStations.size >= 5) 2 else 0
            else -> pagerState.currentPage
        }
        if (target != pagerState.currentPage) {
            pagerState.animateScrollToPage(target)
        }
    }

    // Scroll cleanly back to top whenever list view collapses so the glass tiles center smoothly
    LaunchedEffect(isListCollapsed) {
        if (isListCollapsed) {
            listState.animateScrollToItem(0)
        }
    }

    // Subtle tactile tick as each Cover Flow card snaps to center
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .drop(1)
            .collect {
                MixaHaptics.tick(view)
            }
    }

    val previewIndex = pagerState.currentPage.coerceIn(0, (stationSpecs.size - 1).coerceAtLeast(0))
    val previewStation = filteredStations.getOrNull(previewIndex)
    val previewSpec = stationSpecs.getOrNull(previewIndex)

    val animatedOrbPrimary by animateColorAsState(
        targetValue = previewSpec?.orbPrimary ?: Color(0xFFD91E2A),
        animationSpec = tween(durationMillis = 520),
        label = "radio_mesh_orb_primary"
    )
    val animatedOrbSecondary by animateColorAsState(
        targetValue = previewSpec?.orbSecondary ?: Color(0xFFE8A317),
        animationSpec = tween(durationMillis = 520),
        label = "radio_mesh_orb_secondary"
    )

    val isPreviewStationCurrent = previewStation != null &&
        playbackState.currentTrack?.id == previewStation.id
    val isPreviewStationPlaying = isPreviewStationCurrent && playbackState.isPlaying
    val isAnyRadioPlaying = playbackState.isPlaying &&
        playbackState.currentTrack?.source == TrackSource.DIRECT_STREAM

    // Synchronize centered Cover Flow station with the app-wide persistent GlassmorphicNowPlayingDock
    LaunchedEffect(
        previewStation?.id,
        previewSpec,
        previewIndex,
        filteredStations.size,
        isPreviewStationCurrent,
        isPreviewStationPlaying,
        isAnyRadioPlaying,
        favoriteIds
    ) {
        if (previewStation != null && previewSpec != null) {
            onUpdateRadioDockContext(
                RadioDockContext(
                    station = previewStation,
                    spec = previewSpec,
                    isStationCurrent = isPreviewStationCurrent,
                    isStationPlaying = isPreviewStationPlaying,
                    isFavorite = previewStation.id in favoriteIds || previewStation.isFavorite,
                    canNavigatePrev = previewIndex > 0,
                    canNavigateNext = previewIndex < filteredStations.lastIndex,
                    onPrev = {
                        val target = (previewIndex - 1).coerceAtLeast(0)
                        scope.launch { pagerState.animateScrollToPage(target) }
                        if (isAnyRadioPlaying) {
                            onPlayTrackList(filteredStations, target)
                        }
                    },
                    onPlayPause = {
                        if (isPreviewStationCurrent) {
                            onTogglePlayPause()
                        } else {
                            onPlayTrackList(filteredStations, previewIndex)
                        }
                    },
                    onNext = {
                        val target = (previewIndex + 1).coerceAtMost(filteredStations.lastIndex)
                        scope.launch { pagerState.animateScrollToPage(target) }
                        if (isAnyRadioPlaying) {
                            onPlayTrackList(filteredStations, target)
                        }
                    },
                    onToggleFavorite = { onToggleFavorite(previewStation) },
                    onPlayNext = { onPlayNext(previewStation) },
                    onAddToQueue = { onAddToQueue(previewStation) },
                    onAddToPlaylist = { playlistDialogTrack = previewStation },
                    onDeleteDirectStream = if (!HiResStreamCatalog.isCuratedStation(previewStation.id)) {
                        { onDeleteDirectStream(previewStation.id) }
                    } else {
                        null
                    }
                )
            )
        } else {
            onUpdateRadioDockContext(null)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            onUpdateRadioDockContext(null)
        }
    }

    val lightState = LocalLiquidGlassLight.current
    val tokens = com.example.ui.theme.LocalSonoraTokens.current
    val simpleBg = MaterialTheme.colorScheme.background

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(if (tokens.glassmorphismEnabled) AmbientMeshBase else simpleBg)
    ) {
        // Compute exact top spacer so Cover Flow glass tiles glide right to the vertical center
        // between the top bar (~64.dp) and persistent bottom glassmorphic dock (~92.dp) when collapsed.
        val topHeaderReserve = 64.dp
        val bottomDockReserve = 96.dp
        val coverFlowStageHeight = 314.dp
        val centeredTopSpacer = ((maxHeight - topHeaderReserve - bottomDockReserve - coverFlowStageHeight) / 2f)
            .coerceAtLeast(14.dp)

        val animatedHeroTopSpacer by animateDpAsState(
            targetValue = if (isListCollapsed) centeredTopSpacer else 10.dp,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "radio_tiles_center_offset"
        )

        LiquidGlassBackdropHost(
            modifier = Modifier.fillMaxSize(),
            backdropContent = {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawBehind {
                            if (!tokens.glassmorphismEnabled) return@drawBehind
                            // Deep #0A0A0A Dark Ambient Mesh subtly reactive to live playing music
                            val maxDim = size.maxDimension
                            val centerBiasY = if (isListCollapsed) 0.44f else 0.30f
                            val mp = lightState.musicPresenceState.floatValue
                            val bass = lightState.musicBassState.floatValue * mp
                            val treble = lightState.musicTrebleState.floatValue * mp
                            val beat = lightState.musicBeatState.floatValue * mp
                            val phase = lightState.musicPhaseState.floatValue
                            val driftX = 0.045f * cos(phase * 0.7f) * mp
                            val driftY = 0.032f * sin(phase * 0.55f) * mp

                            // Center-left primary orb (breathes gently with bass + beat)
                            val primaryScale = 0.54f + 0.09f * bass + 0.04f * beat
                            val primaryBoost = (1f + 0.18f * bass + 0.14f * beat).coerceAtMost(1.30f)
                            drawCircle(
                                brush = Brush.radialGradient(
                                    0.0f to animatedOrbPrimary.copy(alpha = (0.68f * primaryBoost).coerceAtMost(0.88f)),
                                    0.34f to animatedOrbPrimary.copy(alpha = (0.38f * primaryBoost).coerceAtMost(0.54f)),
                                    0.68f to animatedOrbPrimary.copy(alpha = 0.14f),
                                    1.0f to Color.Transparent,
                                    center = Offset(size.width * (0.34f + driftX), size.height * (centerBiasY + driftY)),
                                    radius = maxDim * primaryScale
                                ),
                                radius = maxDim * primaryScale,
                                center = Offset(size.width * (0.34f + driftX), size.height * (centerBiasY + driftY))
                            )
                            // Right-center secondary orb (shimmers gently with treble)
                            val secondaryScale = 0.46f + 0.08f * treble
                            val secondaryBoost = (1f + 0.18f * treble).coerceAtMost(1.25f)
                            drawCircle(
                                brush = Brush.radialGradient(
                                    0.0f to animatedOrbSecondary.copy(alpha = (0.58f * secondaryBoost).coerceAtMost(0.78f)),
                                    0.36f to animatedOrbSecondary.copy(alpha = (0.30f * secondaryBoost).coerceAtMost(0.46f)),
                                    0.70f to animatedOrbSecondary.copy(alpha = 0.10f),
                                    1.0f to Color.Transparent,
                                    center = Offset(size.width * (0.78f - driftX), size.height * (centerBiasY + 0.04f - driftY)),
                                    radius = maxDim * secondaryScale
                                ),
                                radius = maxDim * secondaryScale,
                                center = Offset(size.width * (0.78f - driftX), size.height * (centerBiasY + 0.04f - driftY))
                            )
                            // Lower atmospheric glow pooling softly behind the persistent bottom glassmorphic dock
                            val dockScale = 0.46f + 0.08f * bass + 0.04f * beat
                            drawCircle(
                                brush = Brush.radialGradient(
                                    0.0f to animatedOrbPrimary.copy(alpha = (0.52f + 0.18f * bass + 0.10f * beat).coerceAtMost(0.78f)),
                                    0.42f to animatedOrbPrimary.copy(alpha = 0.22f),
                                    1.0f to Color.Transparent,
                                    center = Offset(size.width * (0.48f + driftX * 0.8f), size.height * 0.80f),
                                    radius = maxDim * dockScale
                                ),
                                radius = maxDim * dockScale,
                                center = Offset(size.width * (0.48f + driftX * 0.8f), size.height * 0.80f)
                            )
                        }
                ) {
                    var radioVerticalDragY by remember { mutableFloatStateOf(0f) }
                    LazyColumn(
                        state = listState,
                        userScrollEnabled = !isListCollapsed,
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(isListCollapsed) {
                                detectVerticalDragGestures(
                                    onDragStart = { radioVerticalDragY = 0f },
                                    onVerticalDrag = { _, dragAmount ->
                                        radioVerticalDragY += dragAmount
                                        if (isListCollapsed && radioVerticalDragY < -54f) {
                                            MixaHaptics.confirm(view)
                                            isListCollapsed = false
                                            radioVerticalDragY = 0f
                                        } else if (
                                            !isListCollapsed &&
                                            listState.firstVisibleItemIndex == 0 &&
                                            listState.firstVisibleItemScrollOffset == 0 &&
                                            radioVerticalDragY > 68f
                                        ) {
                                            MixaHaptics.tap(view)
                                            isListCollapsed = true
                                            radioVerticalDragY = 0f
                                        }
                                    },
                                    onDragEnd = { radioVerticalDragY = 0f },
                                    onDragCancel = { radioVerticalDragY = 0f }
                                )
                            },
                        contentPadding = PaddingValues(
                            top = topHeaderReserve,
                            bottom = com.example.ui.theme.LocalAppBottomChromePadding.current
                        )
                    ) {
            // 1. Cover Flow Glass Tiles Stage (glides to center of screen when list is collapsed)
            item(key = "radio_hero_cover_flow_stage") {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Spacer(modifier = Modifier.height(animatedHeroTopSpacer))

                    if (filteredStations.isNotEmpty() && previewStation != null && previewSpec != null) {
                        CoverFlowRadioGallery(
                            stations = filteredStations,
                            specs = stationSpecs,
                            pagerState = pagerState,
                            currentPlayingTrackId = playbackState.currentTrack?.id,
                            isPlaying = playbackState.isPlaying,
                            onCenterCardTap = { idx ->
                                val tapped = filteredStations.getOrNull(idx) ?: return@CoverFlowRadioGallery
                                if (playbackState.currentTrack?.id == tapped.id) {
                                    onTogglePlayPause()
                                } else {
                                    onPlayTrackList(filteredStations, idx)
                                }
                            }
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Minimal pagination indicator + direct Favorite button for active station
                        val isActiveFavorite = previewStation.id in favoriteIds || previewStation.isFavorite
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(horizontal = 24.dp)
                        ) {
                            Text(
                                text = "${previewIndex + 1} / ${filteredStations.size}",
                                style = SonoraMonoBadgeStyle.copy(fontSize = 11.5.sp),
                                color = Color.White.copy(alpha = 0.62f),
                                modifier = Modifier.testTag("radio_pagination_indicator")
                            )

                            val dotWindowStart = (previewIndex - 2)
                                .coerceAtLeast(0)
                                .coerceAtMost((filteredStations.size - 5).coerceAtLeast(0))
                            val dotWindowEnd = (dotWindowStart + 4).coerceAtMost(filteredStations.lastIndex)
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                for (dotIdx in dotWindowStart..dotWindowEnd) {
                                    val isDotSelected = dotIdx == previewIndex
                                    Box(
                                        modifier = Modifier
                                            .size(
                                                width = if (isDotSelected) 16.dp else 5.dp,
                                                height = 5.dp
                                            )
                                            .clip(CircleShape)
                                            .background(
                                                if (isDotSelected) {
                                                    Color.White.copy(alpha = 0.88f)
                                                } else {
                                                    Color.White.copy(alpha = 0.24f)
                                                }
                                            )
                                    )
                                }
                            }

                            IconButton(
                                onClick = {
                                    MixaHaptics.toggle(view, !isActiveFavorite)
                                    onToggleFavorite(previewStation)
                                },
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("radio_active_favorite_button")
                            ) {
                                Icon(
                                    imageVector = if (isActiveFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                                    contentDescription = if (isActiveFavorite) "Remove favorite station" else "Favorite station",
                                    tint = if (isActiveFavorite) previewSpec.accentPrimary else Color.White.copy(alpha = 0.72f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    } else {
                        EmptyCustomRadioGlassCard(
                            isCustomFilter = selectedFilter == RadioFilter.CUSTOM,
                            onOpenAddHiResStream = onOpenAddHiResStream,
                            onShowAllStations = { selectedFilter = RadioFilter.ALL },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 12.dp)
                        )
                    }
                }
            }

            // 2. Collapsible Filter Pills + Channel Directory List View
            item(key = "radio_glass_filter_bar") {
                AnimatedVisibility(
                    visible = !isListCollapsed,
                    enter = fadeIn(tween(220)) + expandVertically(tween(260)),
                    exit = fadeOut(tween(160)) + shrinkVertically(tween(200))
                ) {
                    LazyRow(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(RadioFilter.entries, key = { it.name }) { filter ->
                            val suffix = if (filter == RadioFilter.CUSTOM && customCount > 0) {
                                " ($customCount)"
                            } else {
                                ""
                            }
                            LiquidGlassPill(
                                onClick = { selectedFilter = filter },
                                selected = selectedFilter == filter,
                                accentTint = previewSpec?.accentPrimary ?: Color(0xFFFF4D6D),
                                hapticKind = MixaHapticKind.TAP,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("radio_filter_${filter.name.lowercase()}")
                            ) {
                                Text(
                                    text = "${filter.label}$suffix",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selectedFilter == filter) FontWeight.Bold else FontWeight.Medium,
                                    color = Color.White.copy(alpha = if (selectedFilter == filter) 1f else 0.78f)
                                )
                            }
                        }

                        item(key = "radio_surprise_pill") {
                            LiquidGlassPill(
                                onClick = {
                                    if (filteredStations.isNotEmpty()) {
                                        val randomIndex = if (filteredStations.size > 1) {
                                            filteredStations.indices.filter { it != pagerState.currentPage }.random()
                                        } else {
                                            0
                                        }
                                        scope.launch { pagerState.animateScrollToPage(randomIndex) }
                                        onPlayTrackList(filteredStations, randomIndex)
                                    }
                                },
                                enabled = filteredStations.isNotEmpty(),
                                accentTint = previewSpec?.accentSecondary ?: Color(0xFFFFB703),
                                hapticKind = MixaHapticKind.CONFIRM,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("radio_tune_random_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shuffle,
                                    contentDescription = "Surprise Station",
                                    tint = Color.White.copy(alpha = 0.88f),
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "Surprise",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White.copy(alpha = 0.88f)
                                )
                            }
                        }
                    }
                }
            }

            if (!isListCollapsed && filteredStations.isNotEmpty()) {
                item(key = "radio_directory_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 16.dp, top = 6.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "CHANNELS (${filteredStations.size})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White.copy(alpha = 0.58f)
                        )
                        LiquidGlassPill(
                            onClick = { isListCollapsed = true },
                            selected = false,
                            accentTint = previewSpec?.accentPrimary ?: Color.White,
                            hapticKind = MixaHapticKind.TAP,
                            contentPadding = PaddingValues(horizontal = 11.dp, vertical = 5.dp),
                            modifier = Modifier.testTag("radio_collapse_list_header_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.UnfoldLess,
                                contentDescription = "Collapse channel list",
                                tint = Color.White.copy(alpha = 0.84f),
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Collapse",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.86f)
                            )
                        }
                    }
                }

                itemsIndexed(
                    items = filteredStations,
                    key = { _, station -> station.id },
                    contentType = { _, _ -> "compact_radio_station" }
                ) { idx, station ->
                    val spec = stationSpecs[idx]
                    val isCurrent = playbackState.currentTrack?.id == station.id
                    val isPreviewed = idx == previewIndex
                    val isCustom = !HiResStreamCatalog.isCuratedStation(station.id)

                    CompactGlassStationRow(
                        station = station,
                        spec = spec,
                        isCurrent = isCurrent,
                        isPlaying = isCurrent && playbackState.isPlaying,
                        isPreviewed = isPreviewed,
                        isFavorite = station.id in favoriteIds || station.isFavorite,
                        onClick = {
                            MixaHaptics.confirm(view)
                            scope.launch { pagerState.animateScrollToPage(idx) }
                            onPlayTrackList(filteredStations, idx)
                        },
                        onToggleFavorite = { onToggleFavorite(station) },
                        onPlayNext = { onPlayNext(station) },
                        onAddToQueue = { onAddToQueue(station) },
                        onAddToPlaylist = { playlistDialogTrack = station },
                        onDeleteDirectStream = if (isCustom) {
                            { onDeleteDirectStream(station.id) }
                        } else {
                            null
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                }
            }
        }
                }
            },
            overlayContent = {
                // Fixed Minimal Floating Top Bar: Centered Mixa Radio mark + Collapse/Expand List toggle
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier.align(Alignment.Center)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Podcasts,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.54f),
                            modifier = Modifier.size(21.dp)
                        )
                        Text(
                            text = "Mixa Radio",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 17.sp,
                                letterSpacing = (-0.2).sp
                            ),
                            fontWeight = FontWeight.Bold,
                            color = Color.White.copy(alpha = 0.54f)
                        )
                    }

                    LiquidGlassPill(
                        onClick = { isListCollapsed = !isListCollapsed },
                        selected = !isListCollapsed,
                        accentTint = previewSpec?.accentPrimary ?: Color(0xFFFF4D6D),
                        hapticKind = MixaHapticKind.TAP,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .testTag("radio_list_collapse_toggle")
                    ) {
                        Icon(
                            imageVector = if (isListCollapsed) Icons.Rounded.UnfoldMore else Icons.Rounded.UnfoldLess,
                            contentDescription = if (isListCollapsed) "Show channel list" else "Collapse channel list",
                            tint = Color.White.copy(alpha = 0.86f),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isListCollapsed) "List" else "Collapse",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White.copy(alpha = 0.88f)
                        )
                    }
                }
            }
        )
    }

    playlistDialogTrack?.let { track ->
        AddToPlaylistDialog(
            track = track,
            playlists = playlists,
            onDismiss = { playlistDialogTrack = null },
            onSelectPlaylist = { playlistId -> onAddTrackToPlaylist(playlistId, track) },
            onCreateAndAdd = { name -> onCreatePlaylistAndAdd(name, track) }
        )
    }
}

@Composable
private fun CompactGlassStationRow(
    station: Track,
    spec: RadioVisualSpec,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isPreviewed: Boolean,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onDeleteDirectStream: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    var menuExpanded by remember { mutableStateOf(false) }

    val rowBg = when {
        isCurrent -> spec.orbPrimary.copy(alpha = 0.24f)
        isPreviewed -> Color.White.copy(alpha = 0.10f)
        else -> Color.White.copy(alpha = 0.055f)
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(rowBg)
            .clickable(onClick = onClick)
            .testTag("radio_compact_row_${station.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                spec.orbPrimary.copy(alpha = 0.55f),
                                spec.orbSecondary.copy(alpha = 0.30f)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.Radio,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(19.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isPlaying) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFFF4D6D))
                        )
                    }
                    Text(
                        text = spec.stationBrand,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (isCurrent || isPreviewed) FontWeight.Bold else FontWeight.Medium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Text(
                        text = spec.stationSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.62f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    FormatBadgePill(label = station.formatBadgeLabel)
                }
            }

            IconButton(
                onClick = {
                    MixaHaptics.toggle(view, !isFavorite)
                    onToggleFavorite()
                },
                modifier = Modifier.size(44.dp)
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = if (isFavorite) "Remove favorite" else "Favorite station",
                    tint = if (isFavorite) spec.accentPrimary else Color.White.copy(alpha = 0.55f),
                    modifier = Modifier.size(19.dp)
                )
            }

            Box {
                IconButton(
                    onClick = {
                        MixaHaptics.tap(view)
                        menuExpanded = true
                    },
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Station options",
                        tint = Color.White.copy(alpha = 0.55f),
                        modifier = Modifier.size(19.dp)
                    )
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Play Next") },
                        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistPlay, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onPlayNext()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Add to Queue") },
                        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onAddToQueue()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Add to Playlist") },
                        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onAddToPlaylist()
                        }
                    )
                    if (onDeleteDirectStream != null) {
                        DropdownMenuItem(
                            text = { Text("Delete Custom URL") },
                            leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onDeleteDirectStream()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyCustomRadioGlassCard(
    isCustomFilter: Boolean,
    onOpenAddHiResStream: () -> Unit,
    onShowAllStations: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fallbackSpec = remember {
        RadioArchetypeResolver.resolve(
            Track(
                id = "empty_preview_dac",
                source = TrackSource.DIRECT_STREAM,
                title = "Reference Tuner",
                artist = "Custom Stream",
                contentUri = ""
            )
        )
    }

    LiquidGlassDeckContainer(
        spec = fallbackSpec,
        isDark = true,
        sheenShift = 0f,
        isActiveOnAir = false,
        cornerRadius = 22.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(fallbackSpec.accentPrimary.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Radio,
                    contentDescription = null,
                    tint = fallbackSpec.accentPrimary,
                    modifier = Modifier.size(30.dp)
                )
            }
            Text(
                text = if (isCustomFilter) "No custom radio links yet" else "No stations match this filter",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                text = "Paste any public FLAC, WAV, ALAC, Ogg, AAC, .pls, or .m3u stream URL to probe bit-depth and auto-match its glass radio faceplate.",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.72f),
                textAlign = TextAlign.Center
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LiquidGlassPill(
                    onClick = onOpenAddHiResStream,
                    selected = true,
                    accentTint = fallbackSpec.accentPrimary,
                    hapticKind = MixaHapticKind.CONFIRM,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    modifier = Modifier.testTag("radio_empty_add_url_button")
                ) {
                    Icon(Icons.Rounded.AddLink, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = "Insert URL",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
                if (isCustomFilter) {
                    LiquidGlassPill(
                        onClick = onShowAllStations,
                        selected = false,
                        accentTint = Color.White,
                        hapticKind = MixaHapticKind.TAP,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = "All Stations",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White.copy(alpha = 0.88f)
                        )
                    }
                }
            }
        }
    }
}
