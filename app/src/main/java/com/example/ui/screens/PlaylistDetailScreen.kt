package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.PlaybackState
import com.example.domain.model.Playlist
import com.example.domain.model.Track
import com.example.domain.model.TrackSource
import com.example.ui.PlaylistPickerPlatform
import com.example.ui.PlaylistPickerUiState
import com.example.ui.components.DragReorderHandleBadge
import com.example.ui.components.PlaylistCoverArt
import com.example.ui.components.TrackArtwork
import com.example.ui.components.TrackRowItem
import com.example.ui.components.dragReorderItem
import com.example.ui.components.formatDurationMs
import com.example.ui.components.rememberDragReorderState
import com.example.ui.components.safeQueueRowKey
import com.example.ui.components.glass.LiquidGlassPrimaryButton
import com.example.ui.components.glass.LiquidGlassSecondaryButton
import com.example.ui.components.glass.LiquidGlassSpec
import com.example.ui.components.glass.liquidGlassSurface
import com.example.ui.theme.LocalSonoraTokens
import com.example.ui.theme.MixaHapticKind
import com.example.ui.theme.MixaHaptics
import com.example.ui.theme.hapticClickable

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun PlaylistDetailScreen(
    playlist: Playlist?,
    availableTracks: List<Track>,
    playbackState: PlaybackState,
    favoriteIds: Set<String>,
    allPlaylists: List<Playlist>,
    onBack: () -> Unit,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onStartRadio: (Track) -> Unit,
    onAddTrackToThisPlaylist: (Track) -> Unit,
    onAddTrackToOtherPlaylist: (Long, Track) -> Unit,
    onCreatePlaylistAndAdd: (String, Track) -> Unit,
    onRemoveTrack: (String) -> Unit,
    onMoveTrack: (List<Track>, Int, Int) -> Unit,
    onCommitTrackOrder: ((List<String>) -> Unit)? = null,
    onRenamePlaylist: (Long, String, String) -> Unit = { _, _, _ -> },
    onDeletePlaylist: (Long) -> Unit = {},
    onAddTracksToQueue: (List<Track>) -> Unit = {},
    pickerState: PlaylistPickerUiState = PlaylistPickerUiState(),
    onSelectPickerPlatform: (PlaylistPickerPlatform) -> Unit = {},
    onPickerQueryChanged: (String) -> Unit = {},
    onSubmitPickerSearch: (String?) -> Unit = {},
    onOpenExtensionManager: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val tokens = LocalSonoraTokens.current
    val view = LocalView.current
    val focusManager = LocalFocusManager.current
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val cardBorder = if (tokens.subtleBorder != Color.Transparent) {
        BorderStroke(1.dp, tokens.subtleBorder)
    } else null

    var showTrackPicker by remember { mutableStateOf(false) }
    var reorderMode by remember { mutableStateOf(false) }
    val dragReorderState = rememberDragReorderState()
    var displayedTracks by remember(playlist?.id) { mutableStateOf(playlist?.tracks.orEmpty()) }
    var pendingDragCommit by remember(playlist?.id) { mutableStateOf(false) }
    LaunchedEffect(playlist?.tracks, dragReorderState.isActivelyDragging) {
        if (!dragReorderState.isActivelyDragging && !pendingDragCommit) {
            displayedTracks = playlist?.tracks.orEmpty()
        }
    }
    LaunchedEffect(playlist?.tracks) {
        if (pendingDragCommit && playlist != null &&
            playlist.tracks.map { it.id } == displayedTracks.map { it.id }
        ) {
            pendingDragCommit = false
        }
    }
    var showOptionsSheet by remember { mutableStateOf(false) }
    var showEditSheet by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    BackHandler(onBack = onBack)

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        // Top Navigation Bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            IconButton(
                onClick = {
                    MixaHaptics.tap(view)
                    onBack()
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("playlist_detail_back")
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = playlist?.name ?: "Playlist",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (playlist != null) {
                LiquidGlassSecondaryButton(
                    onClick = { showTrackPicker = true },
                    modifier = Modifier.testTag("add_tracks_to_playlist_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("Add", fontWeight = FontWeight.SemiBold)
                }
                IconButton(
                    onClick = {
                        MixaHaptics.tap(view)
                        showOptionsSheet = true
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("playlist_detail_options_button")
                ) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "Playlist options")
                }
            }
        }

        if (playlist == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "Playlist not found",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return@Column
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Hero Playlist Summary Card
        Surface(
            shape = RoundedCornerShape(tokens.heroCornerRadius),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = cardBorder,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.06f),
                                Color.White.copy(alpha = 0.02f),
                                Color.Transparent
                            )
                        )
                    )
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    PlaylistCoverArt(
                        playlist = playlist,
                        modifier = Modifier.size(84.dp),
                        cornerRadius = tokens.cardCornerRadius
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = "${playlist.trackCount} ${if (playlist.trackCount == 1) "Unified Track" else "Unified Tracks"}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        val detailMetaLine = remember(
                            playlist.localCount,
                            playlist.youtubeCount,
                            playlist.extensionCount,
                            playlist.radioCount,
                            playlist.totalDurationMs
                        ) {
                            buildList {
                                if (playlist.localCount > 0) add("${playlist.localCount} Local")
                                if (playlist.youtubeCount > 0) add("${playlist.youtubeCount} YouTube")
                                if (playlist.extensionCount > 0) add("${playlist.extensionCount} Extension")
                                if (playlist.radioCount > 0) add("${playlist.radioCount} Radio")
                                if (playlist.totalDurationMs > 0L) add(formatDurationMs(playlist.totalDurationMs))
                            }.joinToString(" · ")
                        }
                        if (detailMetaLine.isNotEmpty()) {
                            Text(
                                text = detailMetaLine,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (playlist.description.isNotBlank()) {
                            Text(
                                text = playlist.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (playlist.tracks.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        LiquidGlassPrimaryButton(
                            onClick = { onPlayTracks(playlist.tracks, 0) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("playlist_play_mix_button")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text("Play Mix", fontWeight = FontWeight.SemiBold)
                        }
                        LiquidGlassSecondaryButton(
                            onClick = { onPlayTracks(playlist.tracks.shuffled(), 0) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("playlist_shuffle_mix_button")
                        ) {
                            Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text("Shuffle", fontWeight = FontWeight.SemiBold)
                        }
                        if (playlist.tracks.size > 1) {
                            if (reorderMode) {
                                LiquidGlassPrimaryButton(
                                    onClick = { reorderMode = false },
                                    modifier = Modifier.testTag("playlist_reorder_toggle_button")
                                ) {
                                    Icon(Icons.Rounded.SwapVert, contentDescription = "Toggle reorder controls", modifier = Modifier.size(18.dp))
                                }
                            } else {
                                LiquidGlassSecondaryButton(
                                    onClick = { reorderMode = true },
                                    modifier = Modifier.testTag("playlist_reorder_toggle_button")
                                ) {
                                    Icon(Icons.Rounded.SwapVert, contentDescription = "Toggle reorder controls", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (displayedTracks.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Your hybrid mix is empty",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Add local FLAC/MP3 tracks, YouTube Music songs, or lossless radio streams to build this playlist.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LiquidGlassPrimaryButton(onClick = { showTrackPicker = true }) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("Add Tracks", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 210.dp)
            ) {
                itemsIndexed(
                    items = displayedTracks,
                    key = { idx, t -> safeQueueRowKey(displayedTracks, idx, t) },
                    contentType = { _, _ -> "playlist_track" }
                ) { index, track ->
                    val rowKey = safeQueueRowKey(displayedTracks, index, track)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .dragReorderItem(key = rowKey, state = dragReorderState)
                    ) {
                        AnimatedVisibility(
                            visible = reorderMode,
                            enter = fadeIn() + expandHorizontally(),
                            exit = fadeOut() + shrinkHorizontally()
                        ) {
                            DragReorderHandleBadge(
                                key = rowKey,
                                index = index,
                                itemCount = displayedTracks.size,
                                state = dragReorderState,
                                onMove = { from, to ->
                                    if (from in displayedTracks.indices && to in displayedTracks.indices && from != to) {
                                        val updated = displayedTracks.toMutableList()
                                        val moved = updated.removeAt(from)
                                        updated.add(to, moved)
                                        displayedTracks = updated
                                        pendingDragCommit = true
                                    }
                                },
                                onDragFinished = {
                                    if (pendingDragCommit) {
                                        val orderedIds = displayedTracks.map { it.id }
                                        if (onCommitTrackOrder != null) {
                                            onCommitTrackOrder(orderedIds)
                                        } else if (displayedTracks.size >= 2) {
                                            onMoveTrack(displayedTracks, 0, 0)
                                        }
                                        pendingDragCommit = false
                                    }
                                },
                                tag = "playlist_drag_handle_$index",
                                modifier = Modifier.padding(end = 8.dp)
                            )
                        }

                        TrackRowItem(
                            track = track,
                            isCurrent = playbackState.currentTrack?.id == track.id,
                            isPlaying = playbackState.isPlaying,
                            isFavorite = track.id in favoriteIds || track.isFavorite,
                            onClick = { onPlayTracks(displayedTracks, index) },
                            onToggleFavorite = { onToggleFavorite(track) },
                            onPlayNext = { onPlayNext(track) },
                            onAddToQueue = { onAddToQueue(track) },
                            onAddToPlaylist = { onAddTrackToOtherPlaylist(playlist.id, track) },
                            onStartRadio = { onStartRadio(track) },
                            onRemoveFromPlaylist = { onRemoveTrack(track.id) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }

    val activePlaylist = playlist
    if (showTrackPicker && activePlaylist != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var platformDropdownExpanded by remember { mutableStateOf(false) }
        val existingIds = remember(activePlaylist.tracks) { activePlaylist.tracks.map { it.id }.toSet() }
        val activePlatform = pickerState.selectedPlatform
        val isRemotePlatform = activePlatform is PlaylistPickerPlatform.YouTubeMusic ||
            activePlatform is PlaylistPickerPlatform.Extension

        val candidates = remember(
            availableTracks,
            pickerState.selectedPlatform,
            pickerState.query,
            pickerState.remoteTracks,
            pickerState.isLoading
        ) {
            val q = pickerState.query.trim()
            when (val platform = pickerState.selectedPlatform) {
                PlaylistPickerPlatform.YouTubeMusic -> {
                    if (pickerState.remoteTracks.isNotEmpty() || q.isNotEmpty() || pickerState.isLoading) {
                        pickerState.remoteTracks
                    } else {
                        availableTracks.filter { it.source == TrackSource.YOUTUBE }
                    }
                }
                is PlaylistPickerPlatform.Extension -> {
                    if (pickerState.remoteTracks.isNotEmpty() || q.isNotEmpty() || pickerState.isLoading) {
                        pickerState.remoteTracks
                    } else {
                        availableTracks.filter {
                            it.source == TrackSource.EXTENSION && it.extensionId == platform.extensionId
                        }
                    }
                }
                PlaylistPickerPlatform.AllLibrary -> {
                    availableTracks.filter { track ->
                        q.isEmpty() ||
                            track.title.contains(q, ignoreCase = true) ||
                            track.artist.contains(q, ignoreCase = true) ||
                            track.album.contains(q, ignoreCase = true)
                    }
                }
                PlaylistPickerPlatform.LocalFiles -> {
                    availableTracks.filter { track ->
                        track.source == TrackSource.LOCAL && (
                            q.isEmpty() ||
                                track.title.contains(q, ignoreCase = true) ||
                                track.artist.contains(q, ignoreCase = true) ||
                                track.album.contains(q, ignoreCase = true)
                            )
                    }
                }
                PlaylistPickerPlatform.LiveRadio -> {
                    availableTracks.filter { track ->
                        track.source == TrackSource.DIRECT_STREAM && (
                            q.isEmpty() ||
                                track.title.contains(q, ignoreCase = true) ||
                                track.artist.contains(q, ignoreCase = true) ||
                                track.album.contains(q, ignoreCase = true)
                            )
                    }
                }
            }
        }

        val platformIcon: (PlaylistPickerPlatform) -> ImageVector = { platform ->
            when (platform) {
                PlaylistPickerPlatform.AllLibrary -> Icons.Rounded.LibraryMusic
                PlaylistPickerPlatform.LocalFiles -> Icons.Rounded.Folder
                PlaylistPickerPlatform.LiveRadio -> Icons.Rounded.Radio
                PlaylistPickerPlatform.YouTubeMusic -> Icons.Rounded.MusicNote
                is PlaylistPickerPlatform.Extension -> Icons.Rounded.Extension
            }
        }

        ModalBottomSheet(
            onDismissRequest = { showTrackPicker = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            dragHandle = null
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.86f)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 20.dp, vertical = 16.dp)
                    .testTag("playlist_add_tracks_sheet"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(tokens.chipCornerRadius))
                                .background(primary.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                                contentDescription = null,
                                tint = primary
                            )
                        }
                        Column {
                            Text(
                                text = "Add Tracks",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "To ${activePlaylist.name}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    LiquidGlassSecondaryButton(
                        onClick = { showTrackPicker = false },
                        modifier = Modifier.testTag("playlist_picker_done_button")
                    ) {
                        Text("Done", fontWeight = FontWeight.SemiBold)
                    }
                }

                // Multi-Platform Dropdown Selector (Local, Radio, YouTube Music, & all .sflx Extensions)
                Box(modifier = Modifier.fillMaxWidth()) {
                    Surface(
                        shape = RoundedCornerShape(tokens.cardCornerRadius),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = cardBorder,
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(tokens.cardCornerRadius))
                            .hapticClickable(kind = MixaHapticKind.TAP) {
                                platformDropdownExpanded = true
                            }
                            .testTag("playlist_picker_platform_dropdown")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color.White.copy(alpha = 0.08f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = platformIcon(activePlatform),
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "PLATFORM · ${activePlatform.badgeLabel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = activePlatform.displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Icon(
                                imageVector = if (platformDropdownExpanded) {
                                    Icons.Rounded.KeyboardArrowUp
                                } else {
                                    Icons.Rounded.KeyboardArrowDown
                                },
                                contentDescription = "Select track platform",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = platformDropdownExpanded,
                        onDismissRequest = { platformDropdownExpanded = false },
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(0.88f)
                    ) {
                        pickerState.availablePlatforms.forEach { platform ->
                            val isSelected = platform.id == activePlatform.id
                            DropdownMenuItem(
                                text = {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Text(
                                            text = platform.displayName,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = platform.badgeLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = platformIcon(platform),
                                        contentDescription = null,
                                        tint = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                trailingIcon = if (isSelected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Selected platform",
                                            tint = Color.White
                                        )
                                    }
                                } else {
                                    null
                                },
                                onClick = {
                                    MixaHaptics.confirm(view)
                                    platformDropdownExpanded = false
                                    onSelectPickerPlatform(platform)
                                },
                                modifier = Modifier.testTag("playlist_picker_platform_${platform.id}")
                            )
                        }

                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                            modifier = Modifier.padding(vertical = 4.dp)
                        )

                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "Manage .sflx Extensions",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Extension,
                                    contentDescription = null,
                                    tint = Color.White
                                )
                            },
                            onClick = {
                                MixaHaptics.tap(view)
                                platformDropdownExpanded = false
                                showTrackPicker = false
                                onOpenExtensionManager()
                            },
                            modifier = Modifier.testTag("playlist_picker_manage_extensions")
                        )
                    }
                }

                val searchPlaceholder = when (activePlatform) {
                    PlaylistPickerPlatform.YouTubeMusic -> "Search YouTube Music songs…"
                    is PlaylistPickerPlatform.Extension -> "Search ${activePlatform.displayName} catalog…"
                    PlaylistPickerPlatform.LocalFiles -> "Filter local FLAC/MP3 tracks…"
                    PlaylistPickerPlatform.LiveRadio -> "Filter lossless live radio stations…"
                    PlaylistPickerPlatform.AllLibrary -> "Filter indexed library tracks…"
                }

                TextField(
                    value = pickerState.query,
                    onValueChange = onPickerQueryChanged,
                    placeholder = { Text(searchPlaceholder) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (pickerState.query.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    MixaHaptics.tap(view)
                                    onPickerQueryChanged("")
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            focusManager.clearFocus()
                            if (isRemotePlatform) {
                                onSubmitPickerSearch(null)
                            }
                        }
                    ),
                    shape = RoundedCornerShape(tokens.cardCornerRadius),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        disabledIndicatorColor = Color.Transparent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (tokens.subtleBorder != Color.Transparent) {
                                Modifier.border(
                                    width = 1.dp,
                                    color = tokens.subtleBorder,
                                    shape = RoundedCornerShape(tokens.cardCornerRadius)
                                )
                            } else {
                                Modifier
                            }
                        )
                        .testTag("playlist_picker_search_input")
                )

                when {
                    pickerState.isLoading -> {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(color = primary)
                                Text(
                                    text = if (pickerState.query.isBlank()) {
                                        "Loading ${activePlatform.displayName}…"
                                    } else {
                                        "Searching ${activePlatform.displayName}…"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    pickerState.errorMessage != null -> {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = pickerState.errorMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    textAlign = TextAlign.Center
                                )
                                LiquidGlassSecondaryButton(
                                    onClick = { onSubmitPickerSearch(pickerState.query) },
                                    modifier = Modifier.testTag("playlist_picker_retry_button")
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text("Retry", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }

                    candidates.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = when {
                                    isRemotePlatform && pickerState.query.isBlank() ->
                                        "Type a song or artist to search ${activePlatform.displayName}."
                                    isRemotePlatform ->
                                        "No ${activePlatform.displayName} tracks found for \"${pickerState.query.trim()}\"."
                                    else ->
                                        "No matching tracks indexed yet. Switch the platform dropdown above to search YouTube Music or .sflx extensions."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(candidates, key = { it.id }) { track ->
                                val alreadyAdded = track.id in existingIds
                                Surface(
                                    shape = RoundedCornerShape(tokens.cardCornerRadius),
                                    color = if (alreadyAdded) {
                                        Color.White.copy(alpha = 0.08f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLow
                                    },
                                    border = cardBorder,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(tokens.cardCornerRadius))
                                        .hapticClickable(
                                            kind = MixaHapticKind.CONFIRM,
                                            enabled = !alreadyAdded
                                        ) {
                                            onAddTrackToThisPlaylist(track)
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TrackArtwork(
                                            artworkUri = track.artworkUri,
                                            contentDescription = track.title,
                                            modifier = Modifier.size(44.dp),
                                            cornerRadius = 10.dp
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = track.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = track.artist,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = track.compactTechnicalLine,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White.copy(alpha = 0.56f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .liquidGlassSurface(
                                                    spec = if (alreadyAdded) LiquidGlassSpec.PrimaryButton else LiquidGlassSpec.SecondaryButton,
                                                    cornerRadius = 10.dp
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = if (alreadyAdded) Icons.Rounded.Check else Icons.Rounded.Add,
                                                contentDescription = if (alreadyAdded) "Added" else "Add track",
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp)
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
    }

    if (showOptionsSheet && activePlaylist != null) {
        PlaylistOptionsSheet(
            playlist = activePlaylist,
            onDismiss = { showOptionsSheet = false },
            onOpen = null,
            onPlayAll = {
                if (activePlaylist.tracks.isNotEmpty()) onPlayTracks(activePlaylist.tracks, 0)
            },
            onShuffle = {
                if (activePlaylist.tracks.isNotEmpty()) onPlayTracks(activePlaylist.tracks.shuffled(), 0)
            },
            onAddToQueue = {
                if (activePlaylist.tracks.isNotEmpty()) onAddTracksToQueue(activePlaylist.tracks)
            },
            onEdit = { showEditSheet = true },
            onRequestDelete = { showDeleteConfirm = true }
        )
    }

    if (showEditSheet && activePlaylist != null) {
        PlaylistEditorSheet(
            title = "Edit Playlist",
            subtitle = "Update collection title & notes",
            initialName = activePlaylist.name,
            initialDescription = activePlaylist.description,
            isEdit = true,
            onDismiss = { showEditSheet = false },
            onSave = { name, desc ->
                onRenamePlaylist(activePlaylist.id, name, desc)
                showEditSheet = false
            }
        )
    }

    if (showDeleteConfirm && activePlaylist != null) {
        PlaylistDeleteConfirmDialog(
            playlistName = activePlaylist.name,
            onDismiss = { showDeleteConfirm = false },
            onConfirmDelete = {
                showDeleteConfirm = false
                onDeletePlaylist(activePlaylist.id)
                onBack()
            }
        )
    }
}
