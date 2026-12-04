package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueuePlayNext
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.ExploreSource
import com.example.domain.model.PlaybackState
import com.example.domain.model.Playlist
import com.example.domain.model.SearchFilter
import com.example.domain.model.Track
import com.example.ui.ExploreUiState
import com.example.ui.MainHubUiState
import com.example.ui.PlatformShowcaseShelf
import com.example.ui.components.AddToPlaylistDialog
import com.example.ui.components.AnimatedEqualizerBars
import com.example.ui.components.TrackArtwork
import com.example.ui.components.TrackRowItem
import com.example.ui.components.glass.LiquidGlassFilterChip
import com.example.ui.components.glass.LiquidGlassSecondaryButton
import com.example.ui.components.nitro.NitroCollapsibleLargeTitleHeader
import com.example.ui.components.nitro.NitroSearchCapsule
import com.example.ui.theme.LocalSonoraTokens
import com.example.ui.theme.MixaHapticKind
import com.example.ui.theme.MixaHaptics
import com.example.ui.theme.hapticClickable

/**
 * Unified Main & Explore streaming hub:
 * Combines live search + autocomplete suggestions, platform selector, recent search history,
 * YouTube account picks, and multi-platform song showcase shelves on one cohesive screen.
 */
@Composable
fun MainScreen(
    uiState: MainHubUiState,
    playbackState: PlaybackState,
    favoriteIds: Set<String>,
    playlists: List<Playlist>,
    hasInstalledExtensions: Boolean,
    onRefreshAll: () -> Unit,
    onPlayTrackList: (List<Track>, Int) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onStartRadio: (Track) -> Unit,
    onAddTrackToPlaylist: (Long, Track) -> Unit,
    onCreatePlaylistAndAdd: (String, Track) -> Unit,
    onOpenExtensionManager: () -> Unit,
    exploreState: ExploreUiState = ExploreUiState(),
    searchHistory: List<String> = emptyList(),
    isYoutubeSignedIn: Boolean = false,
    onQueryChanged: (String) -> Unit = {},
    onSubmitSearch: (String?) -> Unit = {},
    onSelectFilter: (SearchFilter) -> Unit = {},
    onSelectSource: (ExploreSource) -> Unit = {},
    onDeleteHistoryItem: (String) -> Unit = {},
    onClearHistory: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val tokens = LocalSonoraTokens.current
    val view = LocalView.current
    val focusManager = LocalFocusManager.current
    val primary = MaterialTheme.colorScheme.primary
    val listState = rememberLazyListState()
    val isHeaderCollapsed by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 28
        }
    }
    var playlistPickerTrack by remember { mutableStateOf<Track?>(null) }
    var platformMenuExpanded by remember { mutableStateOf(false) }

    val primaryText = if (tokens.glassmorphismEnabled && tokens.isDark) {
        Color.White
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val secondaryText = if (tokens.glassmorphismEnabled && tokens.isDark) {
        Color.White.copy(alpha = 0.68f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    val activeSource = exploreState.selectedSource
    val isExtensionActive = activeSource is ExploreSource.ExtensionProvider
    val showFilterChips = exploreState.query.isNotBlank() || exploreState.hasSearched
    val headerSubtitle = if (exploreState.hasSearched) {
        "Searching ${activeSource.displayName}"
    } else {
        "${activeSource.displayName} · Songs across every platform"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("main_screen")
    ) {
        NitroCollapsibleLargeTitleHeader(
            title = "Main",
            isCollapsed = isHeaderCollapsed,
            subtitle = headerSubtitle,
            actions = {
                Box {
                    LiquidGlassSecondaryButton(
                        onClick = { platformMenuExpanded = true },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("explore_platform_dropdown")
                    ) {
                        Icon(
                            imageVector = if (isExtensionActive) Icons.Rounded.Extension else Icons.Rounded.MusicNote,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = activeSource.displayName,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = if (platformMenuExpanded) {
                                Icons.Rounded.KeyboardArrowUp
                            } else {
                                Icons.Rounded.KeyboardArrowDown
                            },
                            contentDescription = "Select search platform",
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = platformMenuExpanded,
                        onDismissRequest = { platformMenuExpanded = false },
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        exploreState.availableSources.forEach { source ->
                            val isSelected = source.id == activeSource.id
                            val isExt = source is ExploreSource.ExtensionProvider
                            val badge = when (source) {
                                ExploreSource.YouTubeMusic -> "Native"
                                is ExploreSource.ExtensionProvider -> if (source.isMetadataOnly) "ISRC" else "Direct"
                            }
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = source.displayName,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = badge,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(start = 8.dp)
                                        )
                                    }
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (isExt) Icons.Rounded.Extension else Icons.Rounded.MusicNote,
                                        contentDescription = null,
                                        tint = if (isSelected) primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                trailingIcon = if (isSelected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Active platform",
                                            tint = primary
                                        )
                                    }
                                } else {
                                    null
                                },
                                onClick = {
                                    MixaHaptics.confirm(view)
                                    platformMenuExpanded = false
                                    onSelectSource(source)
                                },
                                modifier = Modifier.testTag("explore_source_${source.id}")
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
                                    color = primary
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Extension,
                                    contentDescription = null,
                                    tint = primary
                                )
                            },
                            onClick = {
                                MixaHaptics.tap(view)
                                platformMenuExpanded = false
                                onOpenExtensionManager()
                            },
                            modifier = Modifier.testTag("explore_dropdown_manage_extensions")
                        )
                    }
                }

                IconButton(
                    onClick = {
                        MixaHaptics.tap(view)
                        if (exploreState.hasSearched && exploreState.query.isNotBlank()) {
                            onSubmitSearch(exploreState.query)
                        } else {
                            onRefreshAll()
                        }
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("main_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh all streaming platforms",
                        tint = primaryText
                    )
                }
            },
            bottomContent = {
                NitroSearchCapsule(
                    value = exploreState.query,
                    onValueChange = onQueryChanged,
                    placeholder = stringResource(R.string.label_search_hint),
                    onSearch = {
                        focusManager.clearFocus()
                        onSubmitSearch(null)
                    },
                    onClear = {
                        focusManager.clearFocus()
                        onQueryChanged("")
                    },
                    inputTestTag = "explore_search_input",
                    clearTestTag = "clear_search_button"
                )

                if (showFilterChips) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SearchFilter.entries.forEach { filter ->
                            val selected = exploreState.selectedFilter == filter
                            LiquidGlassFilterChip(
                                selected = selected,
                                onClick = { onSelectFilter(filter) },
                                modifier = Modifier.testTag("search_filter_${filter.name.lowercase()}")
                            ) {
                                Text(
                                    text = filter.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                // Live autocomplete suggestions dropdown
                if (exploreState.suggestions.isNotEmpty() && !exploreState.hasSearched) {
                    val suggestionBg = if (tokens.glassmorphismEnabled) {
                        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    }
                    Surface(
                        shape = RoundedCornerShape(tokens.cardCornerRadius),
                        color = suggestionBg,
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .testTag("main_suggestions_card")
                    ) {
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            exploreState.suggestions.take(6).forEachIndexed { idx, suggestion ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .hapticClickable(kind = MixaHapticKind.CONFIRM) {
                                            focusManager.clearFocus()
                                            onSubmitSearch(suggestion)
                                        }
                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                        .testTag("main_suggestion_item_$idx"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = suggestion,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
            }
        )

        if (exploreState.hasSearched) {
            // Active Search Results View
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 216.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item(key = "search_results_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Results on ${activeSource.displayName}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = primaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "\"${exploreState.query}\" · ${exploreState.selectedFilter.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = secondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(
                            onClick = {
                                MixaHaptics.tap(view)
                                focusManager.clearFocus()
                                onQueryChanged("")
                            },
                            modifier = Modifier.testTag("main_clear_search_results_button")
                        ) {
                            Text("Back to Main", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                when {
                    exploreState.isSearching -> {
                        item(key = "search_loading") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(40.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = primary)
                            }
                        }
                    }

                    exploreState.errorMessage != null && exploreState.searchResults.isEmpty() -> {
                        item(key = "search_error") {
                            Surface(
                                shape = RoundedCornerShape(tokens.cardCornerRadius),
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = exploreState.errorMessage,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    LiquidGlassSecondaryButton(onClick = { onSubmitSearch(exploreState.query) }) {
                                        Text("Retry", fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        itemsIndexed(
                            items = exploreState.searchResults,
                            key = { idx, t -> "res_${t.id}_$idx" },
                            contentType = { _, _ -> "search_track" }
                        ) { idx, track ->
                            TrackRowItem(
                                track = track,
                                isCurrent = playbackState.currentTrack?.id == track.id,
                                isPlaying = playbackState.isPlaying,
                                isFavorite = track.id in favoriteIds || track.isFavorite,
                                onClick = { onPlayTrackList(exploreState.searchResults, idx) },
                                onToggleFavorite = { onToggleFavorite(track) },
                                onPlayNext = { onPlayNext(track) },
                                onAddToQueue = { onAddToQueue(track) },
                                onAddToPlaylist = { playlistPickerTrack = track },
                                onStartRadio = { onStartRadio(track) },
                                showRadioIconButton = true
                            )
                        }
                    }
                }
            }
        } else {
            // Unified Main Discovery & Multi-Platform Showcase View
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(top = 8.dp, bottom = 216.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                // Recent Search History (integrated from Explore)
                if (searchHistory.isNotEmpty()) {
                    item(key = "recent_searches_block") {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Recent Searches",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = primaryText
                                )
                                TextButton(onClick = {
                                    MixaHaptics.reject(view)
                                    onClearHistory()
                                }) {
                                    Text("Clear")
                                }
                            }
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(searchHistory, key = { "hist_$it" }, contentType = { "history_chip" }) { query ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .hapticClickable(kind = MixaHapticKind.CONFIRM) {
                                                focusManager.clearFocus()
                                                onSubmitSearch(query)
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.History,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = query,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            IconButton(
                                                onClick = {
                                                    MixaHaptics.reject(view)
                                                    onDeleteHistoryItem(query)
                                                },
                                                modifier = Modifier.size(26.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Close,
                                                    contentDescription = "Remove search history",
                                                    modifier = Modifier.size(14.dp),
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Platform overview pills strip
                item(key = "platform_strip") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(uiState.shelves, key = { "pill_${it.platformId}" }) { shelf ->
                            PlatformQuickPill(
                                icon = platformShelfIcon(shelf.platformId),
                                label = shelf.platformName,
                                count = shelf.tracks.size,
                                isLoading = shelf.isLoading
                            )
                        }
                        item(key = "add_platform_pill") {
                            Surface(
                                shape = CircleShape,
                                color = primary.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, primary.copy(alpha = 0.40f)),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .hapticClickable(kind = MixaHapticKind.TAP) { onOpenExtensionManager() }
                                    .testTag("main_add_platform_pill")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        tint = primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Add Platform",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = primary
                                    )
                                }
                            }
                        }
                    }
                }

                // Personalized YouTube account shelf if signed in
                if (isYoutubeSignedIn && exploreState.accountTracks.isNotEmpty()) {
                    item(key = "youtube_account_shelf") {
                        val accountShelf = remember(exploreState.accountTracks) {
                            PlatformShowcaseShelf(
                                platformId = "youtube_account",
                                platformName = "Your YouTube Mixes",
                                badgeLabel = "Signed In",
                                subtitle = "${exploreState.accountTracks.size} personalized songs from your account",
                                tracks = exploreState.accountTracks,
                                isLoading = false
                            )
                        }
                        PlatformShowcaseSection(
                            shelf = accountShelf,
                            playbackState = playbackState,
                            favoriteIds = favoriteIds,
                            primaryText = primaryText,
                            secondaryText = secondaryText,
                            onPlayTrackAt = { idx -> onPlayTrackList(accountShelf.tracks, idx) },
                            onPlayAll = {
                                if (accountShelf.tracks.isNotEmpty()) {
                                    onPlayTrackList(accountShelf.tracks, 0)
                                }
                            },
                            onToggleFavorite = onToggleFavorite,
                            onPlayNext = onPlayNext,
                            onAddToQueue = onAddToQueue,
                            onStartRadio = onStartRadio,
                            onOpenPlaylistPicker = { playlistPickerTrack = it },
                            onRetry = onRefreshAll
                        )
                    }
                }

                // One distinct shelf per available streaming platform
                items(
                    items = uiState.shelves,
                    key = { it.platformId },
                    contentType = { "platform_shelf" }
                ) { shelf ->
                    PlatformShowcaseSection(
                        shelf = shelf,
                        playbackState = playbackState,
                        favoriteIds = favoriteIds,
                        primaryText = primaryText,
                        secondaryText = secondaryText,
                        onPlayTrackAt = { idx ->
                            onPlayTrackList(shelf.tracks, idx)
                        },
                        onPlayAll = {
                            if (shelf.tracks.isNotEmpty()) {
                                onPlayTrackList(shelf.tracks, 0)
                            }
                        },
                        onToggleFavorite = onToggleFavorite,
                        onPlayNext = onPlayNext,
                        onAddToQueue = onAddToQueue,
                        onStartRadio = onStartRadio,
                        onOpenPlaylistPicker = { playlistPickerTrack = it },
                        onRetry = onRefreshAll
                    )
                }

                // Callout card to add more streaming providers (.sflx) if none are active yet
                if (!hasInstalledExtensions) {
                    item(key = "connect_platforms_card") {
                        val surfaceColor = if (tokens.glassmorphismEnabled && tokens.isDark) {
                            Color.White.copy(alpha = 0.06f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        }
                        val borderStroke = if (tokens.subtleBorder != Color.Transparent) {
                            BorderStroke(1.dp, tokens.subtleBorder)
                        } else null

                        Surface(
                            shape = RoundedCornerShape(tokens.cardCornerRadius),
                            color = surfaceColor,
                            border = borderStroke,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .testTag("main_connect_platforms_card")
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(primary.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Extension,
                                        contentDescription = null,
                                        tint = primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = "Add More Streaming Platforms",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = primaryText
                                    )
                                    Text(
                                        text = "Install Qobuz, Deezer, Apple Music, or Spotify .sflx feeds to search and stream their songs here.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = secondaryText
                                    )
                                }
                                LiquidGlassSecondaryButton(
                                    onClick = onOpenExtensionManager,
                                    modifier = Modifier.testTag("main_open_extensions_cta")
                                ) {
                                    Text("Add", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val pendingTrack = playlistPickerTrack
    if (pendingTrack != null) {
        AddToPlaylistDialog(
            track = pendingTrack,
            playlists = playlists,
            onDismiss = { playlistPickerTrack = null },
            onSelectPlaylist = { playlistId ->
                onAddTrackToPlaylist(playlistId, pendingTrack)
                playlistPickerTrack = null
            },
            onCreateAndAdd = { name ->
                onCreatePlaylistAndAdd(name, pendingTrack)
                playlistPickerTrack = null
            }
        )
    }
}

@Composable
private fun PlatformQuickPill(
    icon: ImageVector,
    label: String,
    count: Int,
    isLoading: Boolean
) {
    val tokens = LocalSonoraTokens.current
    val bg = if (tokens.glassmorphismEnabled && tokens.isDark) {
        Color.White.copy(alpha = 0.08f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val border = if (tokens.subtleBorder != Color.Transparent) {
        BorderStroke(1.dp, tokens.subtleBorder)
    } else null
    val textColor = if (tokens.glassmorphismEnabled && tokens.isDark) {
        Color.White
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Surface(
        shape = CircleShape,
        color = bg,
        border = border
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = textColor,
                maxLines = 1
            )
            if (isLoading) {
                CircularProgressIndicator(
                    strokeWidth = 1.6.dp,
                    modifier = Modifier.size(12.dp),
                    color = MaterialTheme.colorScheme.primary
                )
            } else if (count > 0) {
                Text(
                    text = "$count",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (tokens.glassmorphismEnabled && tokens.isDark) {
                        Color.White.copy(alpha = 0.60f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
    }
}

@Composable
private fun PlatformShowcaseSection(
    shelf: PlatformShowcaseShelf,
    playbackState: PlaybackState,
    favoriteIds: Set<String>,
    primaryText: Color,
    secondaryText: Color,
    onPlayTrackAt: (Int) -> Unit,
    onPlayAll: () -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onStartRadio: (Track) -> Unit,
    onOpenPlaylistPicker: (Track) -> Unit,
    onRetry: () -> Unit
) {
    val tokens = LocalSonoraTokens.current
    val border = if (tokens.subtleBorder != Color.Transparent) {
        BorderStroke(1.dp, tokens.subtleBorder)
    } else null
    val cardBg = if (tokens.glassmorphismEnabled && tokens.isDark) {
        Color.White.copy(alpha = 0.06f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("main_platform_shelf_${shelf.platformId}"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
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
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = platformShelfIcon(shelf.platformId),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = shelf.platformName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = shelf.badgeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = shelf.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (shelf.tracks.isNotEmpty()) {
                Surface(
                    shape = CircleShape,
                    color = cardBg,
                    border = border,
                    modifier = Modifier
                        .clip(CircleShape)
                        .hapticClickable(kind = MixaHapticKind.CONFIRM) { onPlayAll() }
                        .testTag("main_play_all_${shelf.platformId}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Play all from ${shelf.platformName}",
                            tint = primaryText,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Play All",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = primaryText
                        )
                    }
                }
            }
        }

        when {
            shelf.isLoading && shelf.tracks.isEmpty() -> {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(4) {
                        Surface(
                            shape = RoundedCornerShape(tokens.cardCornerRadius),
                            color = cardBg,
                            border = border,
                            modifier = Modifier
                                .width(156.dp)
                                .height(206.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }

            shelf.tracks.isEmpty() -> {
                Surface(
                    shape = RoundedCornerShape(tokens.cardCornerRadius),
                    color = cardBg,
                    border = border,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = shelf.errorMessage ?: "No tracks loaded yet for ${shelf.platformName}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = secondaryText,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        LiquidGlassSecondaryButton(onClick = onRetry) {
                            Text("Retry", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            else -> {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    itemsIndexed(
                        items = shelf.tracks,
                        key = { idx, t -> "${shelf.platformId}_${t.id}_$idx" }
                    ) { index, track ->
                        val isCurrent = playbackState.currentTrack?.id == track.id
                        val isFav = track.id in favoriteIds || track.isFavorite
                        PlatformSongCard(
                            track = track,
                            isCurrent = isCurrent,
                            isPlaying = playbackState.isPlaying,
                            isFavorite = isFav,
                            cardBg = cardBg,
                            border = border,
                            primaryText = primaryText,
                            secondaryText = secondaryText,
                            onClick = { onPlayTrackAt(index) },
                            onToggleFavorite = { onToggleFavorite(track) },
                            onPlayNext = { onPlayNext(track) },
                            onAddToQueue = { onAddToQueue(track) },
                            onAddToPlaylist = { onOpenPlaylistPicker(track) },
                            onStartRadio = { onStartRadio(track) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlatformSongCard(
    track: Track,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isFavorite: Boolean,
    cardBg: Color,
    border: BorderStroke?,
    primaryText: Color,
    secondaryText: Color,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onStartRadio: () -> Unit
) {
    val tokens = LocalSonoraTokens.current
    val view = LocalView.current
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(tokens.cardCornerRadius),
        color = if (isCurrent) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
        } else {
            cardBg
        },
        border = if (isCurrent) {
            BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f))
        } else {
            border
        },
        modifier = Modifier
            .width(158.dp)
            .clip(RoundedCornerShape(tokens.cardCornerRadius))
            .hapticClickable(kind = MixaHapticKind.CONFIRM, onClick = onClick)
            .testTag("main_song_card_${track.id}")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(136.dp)
            ) {
                TrackArtwork(
                    artworkUri = track.artworkUri,
                    contentDescription = track.title,
                    modifier = Modifier.fillMaxSize(),
                    cornerRadius = (tokens.cardCornerRadius - 4.dp).coerceAtLeast(8.dp),
                    useGenericMusicIconFallback = true,
                    iconSize = 42.dp
                )

                if (isCurrent) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(6.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.68f))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        AnimatedEqualizerBars(isPlaying = isPlaying)
                    }
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.48f),
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .hapticClickable(kind = MixaHapticKind.TAP) {
                                menuExpanded = true
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "Song options",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        DropdownMenuItem(
                            text = { Text(if (isFavorite) "Remove Favorite" else "Favorite") },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = null
                                )
                            },
                            onClick = {
                                MixaHaptics.toggle(view, !isFavorite)
                                menuExpanded = false
                                onToggleFavorite()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Play Next") },
                            leadingIcon = { Icon(Icons.Rounded.QueuePlayNext, contentDescription = null) },
                            onClick = {
                                MixaHaptics.tap(view)
                                menuExpanded = false
                                onPlayNext()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Add to Queue") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null) },
                            onClick = {
                                MixaHaptics.tap(view)
                                menuExpanded = false
                                onAddToQueue()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Add to Playlist") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null) },
                            onClick = {
                                MixaHaptics.tap(view)
                                menuExpanded = false
                                onAddToPlaylist()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Start Radio") },
                            leadingIcon = { Icon(Icons.Rounded.Radio, contentDescription = null) },
                            onClick = {
                                MixaHaptics.tap(view)
                                menuExpanded = false
                                onStartRadio()
                            }
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isCurrent) MaterialTheme.colorScheme.primary else primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = track.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun platformShelfIcon(platformId: String): ImageVector = when (platformId) {
    "youtube_music" -> Icons.Rounded.MusicNote
    "youtube_account" -> Icons.Rounded.VerifiedUser
    "live_radio" -> Icons.Rounded.Radio
    "local_device" -> Icons.Rounded.Folder
    else -> Icons.Rounded.Extension
}
