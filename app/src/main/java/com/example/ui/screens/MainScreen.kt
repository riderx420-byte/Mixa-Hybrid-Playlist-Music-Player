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
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueuePlayNext
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.PlaybackState
import com.example.domain.model.Playlist
import com.example.domain.model.Track
import com.example.ui.MainHubUiState
import com.example.ui.PlatformShowcaseShelf
import com.example.ui.components.AddToPlaylistDialog
import com.example.ui.components.AnimatedEqualizerBars
import com.example.ui.components.TrackArtwork
import com.example.ui.components.glass.LiquidGlassSecondaryButton
import com.example.ui.components.nitro.NitroCollapsibleLargeTitleHeader
import com.example.ui.theme.LocalSonoraTokens
import com.example.ui.theme.MixaHapticKind
import com.example.ui.theme.MixaHaptics
import com.example.ui.theme.hapticClickable

/**
 * Main streaming hub displaying distinct songs from every available platform
 * (YouTube Music, enabled .sflx extensions, Live Hi-Res Radio, and Local Device Library).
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
    modifier: Modifier = Modifier
) {
    val tokens = LocalSonoraTokens.current
    val view = LocalView.current
    val listState = rememberLazyListState()
    val isHeaderCollapsed by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 28
        }
    }
    var playlistPickerTrack by remember { mutableStateOf<Track?>(null) }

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

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("main_screen")
    ) {
        NitroCollapsibleLargeTitleHeader(
            title = "Main",
            isCollapsed = isHeaderCollapsed,
            subtitle = "Songs from every available streaming platform",
            actions = {
                IconButton(
                    onClick = {
                        MixaHaptics.tap(view)
                        onOpenExtensionManager()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("main_extensions_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Extension,
                        contentDescription = "Manage streaming platforms",
                        tint = primaryText
                    )
                }
                IconButton(
                    onClick = {
                        MixaHaptics.tap(view)
                        onRefreshAll()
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
            }
        )

        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(top = 8.dp, bottom = 216.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
            modifier = Modifier.fillMaxSize()
        ) {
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
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.40f)),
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
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Add Platform",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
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
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Extension,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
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
                                    text = "Install Qobuz, Deezer, Apple Music, or Spotify .sflx feeds to see their songs here too.",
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
    "live_radio" -> Icons.Rounded.Radio
    "local_device" -> Icons.Rounded.Folder
    else -> Icons.Rounded.Extension
}
