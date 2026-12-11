package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.streams.HiResStreamCatalog
import com.example.domain.model.PlaybackState
import com.example.domain.model.Playlist
import com.example.domain.model.Track
import com.example.ui.LibraryTab
import com.example.ui.LibraryUiState
import com.example.ui.components.AddToPlaylistDialog
import com.example.ui.components.TrackRowItem
import com.example.ui.components.glass.LiquidGlassBackdropHost
import com.example.ui.components.glass.LiquidGlassFilterChip
import com.example.ui.components.glass.LiquidGlassIconButton
import com.example.ui.components.glass.LiquidGlassPrimaryButton
import com.example.ui.components.glass.LiquidGlassSecondaryButton
import com.example.ui.components.glass.LiquidGlassSpec
import com.example.ui.components.nitro.NitroCollapsibleLargeTitleHeader
import com.example.ui.theme.LocalSonoraTokens
import com.example.ui.theme.MixaHapticKind
import com.example.ui.theme.MixaHaptics
import com.example.ui.theme.hapticClickable

@Composable
fun LibraryScreen(
    uiState: LibraryUiState,
    playbackState: PlaybackState,
    favoriteIds: Set<String>,
    playlists: List<Playlist>,
    onSelectTab: (LibraryTab) -> Unit,
    onSelectFolder: (String?) -> Unit,
    onScanLocalMedia: () -> Unit,
    onImportAudioUri: (android.net.Uri) -> Unit,
    onPlayTrackList: (List<Track>, Int) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onStartRadio: (Track) -> Unit,
    onAddTrackToPlaylist: (Long, Track) -> Unit,
    onCreatePlaylistAndAdd: (String, Track) -> Unit,
    onClearBanner: () -> Unit,
    isYoutubeSignedIn: Boolean = false,
    onOpenAccountSheet: () -> Unit = {},
    onOpenAddHiResStream: () -> Unit = {},
    onDeleteDirectStream: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val tokens = LocalSonoraTokens.current
    val view = LocalView.current
    val context = LocalContext.current
    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAudioPermission = granted
        if (granted) {
            onScanLocalMedia()
        }
    }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let(onImportAudioUri)
    }

    var playlistDialogTrack by remember { mutableStateOf<Track?>(null) }
    var showLibraryActionsMenu by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var sortOption by remember { mutableStateOf(LibrarySortOption.DEFAULT) }

    LaunchedEffect(hasAudioPermission) {
        if (hasAudioPermission && uiState.localTracks.isEmpty()) {
            onScanLocalMedia()
        }
    }

    val rawDisplayedTracks: List<Track> = when (uiState.selectedTab) {
        LibraryTab.ALL_LOCAL -> uiState.localTracks
        LibraryTab.DIRECT_STREAMS -> uiState.directStreamTracks
        LibraryTab.FAVORITES -> uiState.favoriteTracks
        LibraryTab.CACHED_YT -> uiState.cachedYoutubeTracks
        LibraryTab.FOLDERS -> {
            val selected = uiState.selectedFolder
            if (selected != null) uiState.folders[selected].orEmpty() else emptyList()
        }
    }
    val displayedTracks = remember(rawDisplayedTracks, sortOption) {
        when (sortOption) {
            LibrarySortOption.DEFAULT -> rawDisplayedTracks
            LibrarySortOption.TITLE -> rawDisplayedTracks.sortedBy { it.title.lowercase() }
            LibrarySortOption.ARTIST -> rawDisplayedTracks.sortedBy { it.artist.lowercase() }
            LibrarySortOption.HI_RES -> rawDisplayedTracks.sortedByDescending {
                (if (it.isHiRes) 2 else if (it.isLossless) 1 else 0) * 1_000_000 + (it.sampleRateHz ?: 0)
            }
            LibrarySortOption.DURATION -> rawDisplayedTracks.sortedByDescending { it.durationMs }
        }
    }

    val density = LocalDensity.current
    var floatingHeaderHeightPx by remember { mutableIntStateOf(0) }
    val floatingHeaderTopPadding = with(density) {
        if (floatingHeaderHeightPx > 0) floatingHeaderHeightPx.toDp() + 6.dp else 132.dp
    }
    val foldersListState = rememberLazyListState()
    val tracksListState = rememberLazyListState()
    val isFoldersGrid = uiState.selectedTab == LibraryTab.FOLDERS && uiState.selectedFolder == null
    val isHeaderCollapsed by remember(isFoldersGrid) {
        derivedStateOf {
            val activeState = if (isFoldersGrid) foldersListState else tracksListState
            activeState.firstVisibleItemIndex > 0 || activeState.firstVisibleItemScrollOffset > 16
        }
    }

    LiquidGlassBackdropHost(
        modifier = modifier.fillMaxSize(),
        backdropContent = {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
            ) {
                if (isFoldersGrid) {
                    if (uiState.folders.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = floatingHeaderTopPadding)
                        ) {
                            EmptyLibraryState(
                                hasPermission = hasAudioPermission,
                                onRequestPermission = { permissionLauncher.launch(audioPermission) },
                                onImportFile = { documentPickerLauncher.launch(arrayOf("audio/*")) }
                            )
                        }
                    } else {
                        val folderEntries = remember(uiState.folders) { uiState.folders.entries.toList() }
                        LazyColumn(
                            state = foldersListState,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(
                                top = floatingHeaderTopPadding,
                                bottom = com.example.ui.theme.LocalAppBottomChromePadding.current
                            ),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(folderEntries, key = { it.key }, contentType = { "folder_row" }) { (folderName, tracks) ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .hapticClickable(kind = MixaHapticKind.TAP) { onSelectFolder(folderName) }
                                        .testTag("folder_item_$folderName")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(RoundedCornerShape(tokens.chipCornerRadius))
                                                .background(Color.White.copy(alpha = 0.08f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Folder,
                                                contentDescription = null,
                                                tint = Color.White
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = folderName,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = Color.White
                                            )
                                            Text(
                                                text = "${tracks.size} audio tracks",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    if (displayedTracks.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = floatingHeaderTopPadding)
                        ) {
                            EmptyLibraryState(
                                hasPermission = hasAudioPermission,
                                onRequestPermission = { permissionLauncher.launch(audioPermission) },
                                onImportFile = { documentPickerLauncher.launch(arrayOf("audio/*")) }
                            )
                        }
                    } else {
                        LazyColumn(
                            state = tracksListState,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(
                                top = floatingHeaderTopPadding,
                                bottom = com.example.ui.theme.LocalAppBottomChromePadding.current
                            ),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            if (uiState.selectedTab == LibraryTab.FOLDERS && uiState.selectedFolder != null) {
                                item(key = "selected_folder_back_row") {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(bottom = 2.dp)
                                    ) {
                                        IconButton(onClick = {
                                            MixaHaptics.tap(view)
                                            onSelectFolder(null)
                                        }) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                                contentDescription = "Back to folders",
                                                tint = Color.White
                                            )
                                        }
                                        Text(
                                            text = uiState.selectedFolder,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                            itemsIndexed(
                                items = displayedTracks,
                                key = { _, t -> t.id },
                                contentType = { _, _ -> "track_row" }
                            ) { index, track ->
                                val canDeleteStream = uiState.selectedTab == LibraryTab.DIRECT_STREAMS &&
                                    !HiResStreamCatalog.isCuratedStation(track.id)
                                TrackRowItem(
                                    track = track,
                                    isCurrent = playbackState.currentTrack?.id == track.id,
                                    isPlaying = playbackState.isPlaying,
                                    isFavorite = track.id in favoriteIds || track.isFavorite,
                                    onClick = { onPlayTrackList(displayedTracks, index) },
                                    onToggleFavorite = { onToggleFavorite(track) },
                                    onPlayNext = { onPlayNext(track) },
                                    onAddToQueue = { onAddToQueue(track) },
                                    onAddToPlaylist = { playlistDialogTrack = track },
                                    onStartRadio = { onStartRadio(track) },
                                    onDeleteDirectStream = if (canDeleteStream) {
                                        { onDeleteDirectStream(track.id) }
                                    } else {
                                        null
                                    }
                                )
                            }
                        }
                    }
                }
            }
        },
        overlayContent = {
            NitroCollapsibleLargeTitleHeader(
                title = "Library",
                subtitle = null,
                isCollapsed = isHeaderCollapsed,
                onMeasuredHeightPx = { floatingHeaderHeightPx = it },
                modifier = Modifier.align(Alignment.TopCenter),
                actions = {
                    if (displayedTracks.isNotEmpty() && !isFoldersGrid) {
                        LiquidGlassPrimaryButton(
                            onClick = { onPlayTrackList(displayedTracks, 0) },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier.testTag("play_all_library_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Play",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Box {
                        LiquidGlassIconButton(
                            onClick = { showSortMenu = true },
                            spec = LiquidGlassSpec.SecondaryButton,
                            modifier = Modifier.testTag("library_sort_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Sort,
                                contentDescription = "Sort tracks",
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false },
                            containerColor = Color(0xFF111114)
                        ) {
                            LibrarySortOption.entries.forEach { option ->
                                val isSelected = sortOption == option
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = option.label,
                                            color = Color.White,
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                        )
                                    },
                                    trailingIcon = if (isSelected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = "Selected sort",
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    } else null,
                                    onClick = {
                                        MixaHaptics.tap(view)
                                        sortOption = option
                                        showSortMenu = false
                                    },
                                    modifier = Modifier.testTag("library_sort_${option.name.lowercase()}")
                                )
                            }
                        }
                    }

                    Box {
                        LiquidGlassIconButton(
                            onClick = { showLibraryActionsMenu = true },
                            spec = LiquidGlassSpec.SecondaryButton,
                            modifier = Modifier.testTag("library_actions_menu_button")
                        ) {
                            if (uiState.isScanning) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Library actions",
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = showLibraryActionsMenu,
                            onDismissRequest = { showLibraryActionsMenu = false },
                            containerColor = Color(0xFF111114)
                        ) {
                            if (displayedTracks.isNotEmpty() && !isFoldersGrid) {
                                DropdownMenuItem(
                                    text = { Text("Shuffle All", color = Color.White) },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = Color.White)
                                    },
                                    onClick = {
                                        MixaHaptics.confirm(view)
                                        showLibraryActionsMenu = false
                                        onPlayTrackList(displayedTracks.shuffled(), 0)
                                    },
                                    modifier = Modifier.testTag("shuffle_library_button")
                                )
                                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                            }
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (hasAudioPermission) stringResource(R.string.action_scan_library) else "Grant & Scan Device",
                                        color = Color.White
                                    )
                                },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, tint = Color.White)
                                },
                                onClick = {
                                    MixaHaptics.tap(view)
                                    showLibraryActionsMenu = false
                                    if (hasAudioPermission) {
                                        onScanLocalMedia()
                                    } else {
                                        permissionLauncher.launch(audioPermission)
                                    }
                                },
                                modifier = Modifier.testTag("scan_device_button")
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_import_audio), color = Color.White) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.AudioFile, contentDescription = null, tint = Color.White)
                                },
                                onClick = {
                                    MixaHaptics.tap(view)
                                    showLibraryActionsMenu = false
                                    documentPickerLauncher.launch(arrayOf("audio/*"))
                                },
                                modifier = Modifier.testTag("import_audio_button")
                            )
                            DropdownMenuItem(
                                text = { Text("Add Lossless Stream URL", color = Color.White) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.AddLink, contentDescription = null, tint = Color.White)
                                },
                                onClick = {
                                    MixaHaptics.tap(view)
                                    showLibraryActionsMenu = false
                                    onOpenAddHiResStream()
                                },
                                modifier = Modifier.testTag("library_add_hires_stream_button")
                            )
                            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (isYoutubeSignedIn) "YouTube Music Account (Connected)" else "YouTube Music Account",
                                        color = Color.White
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (isYoutubeSignedIn) Icons.Rounded.VerifiedUser else Icons.Rounded.AccountCircle,
                                        contentDescription = null,
                                        tint = Color.White
                                    )
                                },
                                onClick = {
                                    MixaHaptics.tap(view)
                                    showLibraryActionsMenu = false
                                    onOpenAccountSheet()
                                },
                                modifier = Modifier.testTag("open_account_sheet_button")
                            )
                        }
                    }
                },
                bottomContent = {
                    AnimatedVisibility(
                        visible = uiState.statusBanner != null,
                        enter = fadeIn(tween(180)) + expandVertically(tween(220)),
                        exit = fadeOut(tween(180)) + shrinkVertically(tween(220))
                    ) {
                        uiState.statusBanner?.let { msg ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = msg,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = {
                                        MixaHaptics.tap(view)
                                        onClearBanner()
                                    }) {
                                        Text("OK", color = Color.White)
                                    }
                                }
                            }
                        }
                    }

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(LibraryTab.entries, key = { it.name }, contentType = { "library_tab" }) { tab ->
                            val selected = uiState.selectedTab == tab
                            LiquidGlassFilterChip(
                                selected = selected,
                                onClick = { onSelectTab(tab) },
                                modifier = Modifier.testTag("library_tab_${tab.name.lowercase()}")
                            ) {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                }
            )
        }
    )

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
private fun EmptyLibraryState(
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
    onImportFile: () -> Unit
) {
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
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.White.copy(alpha = 0.08f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.LibraryMusic,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(36.dp)
                )
            }
            Text(
                text = stringResource(R.string.label_empty_library_title),
                style = MaterialTheme.typography.titleMedium,
                color = Color.White
            )
            Text(
                text = stringResource(R.string.label_empty_library_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!hasPermission) {
                LiquidGlassPrimaryButton(onClick = onRequestPermission) {
                    Text("Allow Audio Access", fontWeight = FontWeight.SemiBold)
                }
            } else {
                LiquidGlassSecondaryButton(onClick = onImportFile) {
                    Text("Import Audio File", fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}
private enum class LibrarySortOption(val label: String) {
    DEFAULT("Default"),
    TITLE("Title A–Z"),
    ARTIST("Artist A–Z"),
    HI_RES("Hi-Res First"),
    DURATION("Duration")
}
