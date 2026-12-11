package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Radio
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.R
import com.example.ui.components.AddHiResStreamSheet
import com.example.ui.components.ExtensionManagerSheet
import com.example.ui.components.MixaSplashOverlay
import com.example.ui.components.YouTubeAccountSheet
import com.example.ui.components.glass.LiquidGlassBackdropHost
import com.example.ui.components.glass.LiquidGlassMusicAmbientBackground
import com.example.ui.components.glass.ProvideLiquidGlassMotionLight
import com.example.ui.components.nitro.NitroFloatingNavRail
import com.example.ui.components.nitro.NitroFloatingTabBar
import com.example.ui.components.nitro.NitroTabItem
import com.example.ui.components.radio.GlassmorphicNowPlayingDock
import com.example.ui.components.radio.RadioDockContext
import com.example.ui.theme.LocalAppBottomChromePadding
import com.example.ui.theme.LocalHorizontalSplitMode
import com.example.ui.theme.LocalSonoraTokens
import com.example.ui.theme.MixaHaptics
import com.example.ui.navigation.EqualizerRoute
import com.example.ui.navigation.ExploreRoute
import com.example.ui.navigation.LibraryRoute
import com.example.ui.navigation.MainRoute
import com.example.ui.navigation.PlaylistDetailRoute
import com.example.ui.navigation.PlaylistsRoute
import com.example.ui.navigation.RadioRoute
import com.example.ui.screens.EqualizerScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.MainScreen
import com.example.ui.screens.NowPlayingSheet
import com.example.ui.screens.PlaylistDetailScreen
import com.example.ui.screens.PlaylistsScreen
import com.example.ui.screens.QueueBottomSheet
import com.example.ui.screens.RadioScreen

private data class TopLevelDestination(
    val route: Any,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

@Composable
fun SonoraApp(viewModel: SonoraViewModel) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val mainHubState by viewModel.mainHubUiState.collectAsStateWithLifecycle()
    val libraryState by viewModel.libraryUiState.collectAsStateWithLifecycle()
    val exploreState by viewModel.exploreUiState.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val equalizerState by viewModel.equalizerState.collectAsStateWithLifecycle()
    val lyricsState by viewModel.lyricsUiState.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()
    val searchHistory by viewModel.searchHistory.collectAsStateWithLifecycle()
    val userSettings by viewModel.userSettings.collectAsStateWithLifecycle()
    val accountStatusMessage by viewModel.accountStatusMessage.collectAsStateWithLifecycle()
    val streamProbeState by viewModel.streamProbeUiState.collectAsStateWithLifecycle()
    val extensionRegistries by viewModel.extensionRegistries.collectAsStateWithLifecycle()
    val installedExtensions by viewModel.installedExtensions.collectAsStateWithLifecycle()
    val extensionUiState by viewModel.extensionUiState.collectAsStateWithLifecycle()
    val playlistPickerState by viewModel.playlistPickerUiState.collectAsStateWithLifecycle()

    val view = LocalView.current
    var showSplash by rememberSaveable { mutableStateOf(true) }
    var showNowPlaying by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showAccountSheet by remember { mutableStateOf(false) }
    var showAddHiResStreamSheet by remember { mutableStateOf(false) }
    var showExtensionManagerSheet by remember { mutableStateOf(false) }
    var radioDockContext by remember { mutableStateOf<RadioDockContext?>(null) }
    val isRadioRoute = currentDestination?.hasRoute<RadioRoute>() == true

    val topDestinations = remember {
        listOf(
            TopLevelDestination(
                route = MainRoute,
                labelRes = R.string.nav_main,
                selectedIcon = Icons.Rounded.Home,
                unselectedIcon = Icons.Outlined.Home,
                tag = "nav_main"
            ),
            TopLevelDestination(
                route = LibraryRoute,
                labelRes = R.string.nav_library,
                selectedIcon = Icons.Rounded.LibraryMusic,
                unselectedIcon = Icons.Outlined.LibraryMusic,
                tag = "nav_library"
            ),
            TopLevelDestination(
                route = RadioRoute,
                labelRes = R.string.nav_radio,
                selectedIcon = Icons.Rounded.Radio,
                unselectedIcon = Icons.Outlined.Radio,
                tag = "nav_radio"
            ),
            TopLevelDestination(
                route = PlaylistsRoute,
                labelRes = R.string.nav_playlists,
                selectedIcon = Icons.AutoMirrored.Rounded.QueueMusic,
                unselectedIcon = Icons.AutoMirrored.Outlined.QueueMusic,
                tag = "nav_playlists"
            ),
            TopLevelDestination(
                route = EqualizerRoute,
                labelRes = R.string.nav_studio_eq,
                selectedIcon = Icons.Rounded.Tune,
                unselectedIcon = Icons.Outlined.Tune,
                tag = "nav_studio_eq"
            )
        )
    }

    fun navigateTopLevel(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val nitroTabs = topDestinations.map { dest ->
        NitroTabItem(
            id = dest.tag,
            label = stringResource(dest.labelRes),
            selectedIcon = dest.selectedIcon,
            unselectedIcon = dest.unselectedIcon,
            testTag = dest.tag
        )
    }
    val selectedTabIndex = topDestinations.indexOfFirst { dest ->
        when (dest.route) {
            is MainRoute -> currentDestination?.hasRoute<MainRoute>() == true ||
                currentDestination?.hasRoute<ExploreRoute>() == true
            is LibraryRoute -> currentDestination?.hasRoute<LibraryRoute>() == true
            is RadioRoute -> currentDestination?.hasRoute<RadioRoute>() == true
            is PlaylistsRoute -> currentDestination?.hasRoute<PlaylistsRoute>() == true ||
                currentDestination?.hasRoute<PlaylistDetailRoute>() == true
            is EqualizerRoute -> currentDestination?.hasRoute<EqualizerRoute>() == true
            else -> false
        }
    }.coerceAtLeast(0)

    fun smartPlayPause() {
        if (playbackState.currentTrack != null) {
            viewModel.playbackController.togglePlayPause()
        } else if (libraryState.localTracks.isNotEmpty()) {
            viewModel.playTrackList(libraryState.localTracks, 0)
        } else if (libraryState.directStreamTracks.isNotEmpty()) {
            viewModel.playTrackList(libraryState.directStreamTracks, 0)
        } else {
            navigateTopLevel(RadioRoute)
        }
    }

    ProvideLiquidGlassMotionLight(isPlaying = playbackState.isPlaying) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isHorizontalSplit = maxWidth > maxHeight && maxWidth >= 600.dp
        val useNavRail = isHorizontalSplit || maxWidth >= 600.dp
        val bottomChromePadding = when {
            isHorizontalSplit -> 24.dp
            useNavRail -> 118.dp
            else -> 210.dp
        }

        // Entering 3-segment horizontal mode transitions seamlessly to the persistent right pane
        LaunchedEffect(isHorizontalSplit) {
            if (isHorizontalSplit && showNowPlaying) {
                showNowPlaying = false
            }
        }

        CompositionLocalProvider(
            LocalHorizontalSplitMode provides isHorizontalSplit,
            LocalAppBottomChromePadding provides bottomChromePadding
        ) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0)
        ) { innerPadding ->
            val horizontalEdgeInsets = WindowInsets.safeDrawing
                .union(WindowInsets.displayCutout)
                .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .then(
                        if (isHorizontalSplit) {
                            Modifier
                                .windowInsetsPadding(horizontalEdgeInsets)
                                .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                                .padding(end = 10.dp, bottom = 8.dp, top = 4.dp)
                                .testTag("horizontal_three_segment_layout")
                        } else {
                            Modifier.windowInsetsPadding(WindowInsets.statusBars)
                        }
                    ),
                horizontalArrangement = Arrangement.spacedBy(if (isHorizontalSplit) 10.dp else 0.dp)
            ) {
                // Segment 1 (Left): Compact Floating Navigation Rail
                if (useNavRail) {
                    NitroFloatingNavRail(
                        items = nitroTabs,
                        selectedIndex = selectedTabIndex,
                        onSelectIndex = { idx -> navigateTopLevel(topDestinations[idx].route) },
                        modifier = Modifier
                            .fillMaxHeight()
                            .then(
                                if (!isHorizontalSplit) {
                                    Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                                } else {
                                    Modifier
                                }
                            )
                    )
                }

                // Segment 2 (Middle Square in horizontal split, or full browsing canvas in portrait)
                val tokens = LocalSonoraTokens.current
                val paneShape = RoundedCornerShape(22.dp)
                val paneBorderColor = if (tokens.glassmorphismEnabled && tokens.isDark) {
                    Color.White.copy(alpha = 0.09f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                }

                LiquidGlassBackdropHost(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .then(
                            if (isHorizontalSplit) {
                                Modifier
                                    .clip(paneShape)
                                    .border(width = 1.dp, color = paneBorderColor, shape = paneShape)
                                    .testTag("horizontal_middle_browsing_pane")
                            } else {
                                Modifier
                            }
                        ),
                    backdropContent = {
                        LiquidGlassMusicAmbientBackground(modifier = Modifier.fillMaxSize())
                        NavHost(
                            navController = navController,
                            startDestination = MainRoute,
                            enterTransition = { fadeIn(animationSpec = tween(180, easing = FastOutSlowInEasing)) },
                            exitTransition = { fadeOut(animationSpec = tween(140, easing = FastOutSlowInEasing)) },
                            modifier = Modifier.fillMaxSize()
                        ) {
                        composable<MainRoute> {
                            LaunchedEffect(Unit) {
                                viewModel.ensureMainShelvesLoaded()
                            }
                            MainScreen(
                                uiState = mainHubState,
                                exploreState = exploreState,
                                searchHistory = searchHistory,
                                playbackState = playbackState,
                                favoriteIds = favoriteIds,
                                playlists = playlists,
                                isYoutubeSignedIn = userSettings.isYoutubeSignedIn,
                                hasInstalledExtensions = installedExtensions.any { it.isEnabled },
                                onQueryChanged = viewModel::onSearchQueryChanged,
                                onSubmitSearch = viewModel::submitSearch,
                                onSelectFilter = viewModel::selectSearchFilter,
                                onSelectSource = viewModel::selectExploreSource,
                                onDeleteHistoryItem = viewModel::deleteSearchHistoryItem,
                                onClearHistory = viewModel::clearSearchHistory,
                                onRefreshAll = { viewModel.loadMainPlatformShelves(forceRefresh = true) },
                                onPlayTrackList = viewModel::playTrackList,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onPlayNext = viewModel::playNext,
                                onAddToQueue = viewModel::addToQueue,
                                onStartRadio = viewModel::startRadioFromTrack,
                                onAddTrackToPlaylist = viewModel::addTrackToPlaylist,
                                onCreatePlaylistAndAdd = { name, track ->
                                    viewModel.createPlaylist(name, initialTracks = listOf(track))
                                },
                                onOpenExtensionManager = { showExtensionManagerSheet = true }
                            )
                        }

                        composable<LibraryRoute> {
                            LibraryScreen(
                                uiState = libraryState,
                                playbackState = playbackState,
                                favoriteIds = favoriteIds,
                                playlists = playlists,
                                onSelectTab = viewModel::selectLibraryTab,
                                onSelectFolder = viewModel::selectFolder,
                                onScanLocalMedia = viewModel::scanLocalMedia,
                                onImportAudioUri = viewModel::importLocalAudioUri,
                                onPlayTrackList = viewModel::playTrackList,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onPlayNext = viewModel::playNext,
                                onAddToQueue = viewModel::addToQueue,
                                onStartRadio = viewModel::startRadioFromTrack,
                                onAddTrackToPlaylist = viewModel::addTrackToPlaylist,
                                onCreatePlaylistAndAdd = { name, track ->
                                    viewModel.createPlaylist(name, initialTracks = listOf(track))
                                },
                                onClearBanner = viewModel::clearLibraryBanner,
                                isYoutubeSignedIn = userSettings.isYoutubeSignedIn,
                                onOpenAccountSheet = { showAccountSheet = true },
                                onOpenAddHiResStream = { showAddHiResStreamSheet = true },
                                onDeleteDirectStream = viewModel::deleteDirectStream
                            )
                        }

                        composable<ExploreRoute> {
                            LaunchedEffect(Unit) {
                                viewModel.ensureExploreFeaturedLoaded()
                            }
                            ExploreScreen(
                                uiState = exploreState,
                                searchHistory = searchHistory,
                                playbackState = playbackState,
                                favoriteIds = favoriteIds,
                                playlists = playlists,
                                isYoutubeSignedIn = userSettings.isYoutubeSignedIn,
                                onQueryChanged = viewModel::onSearchQueryChanged,
                                onSubmitSearch = viewModel::submitSearch,
                                onSelectFilter = viewModel::selectSearchFilter,
                                onSelectSource = viewModel::selectExploreSource,
                                onDeleteHistoryItem = viewModel::deleteSearchHistoryItem,
                                onClearHistory = viewModel::clearSearchHistory,
                                onRefreshFeatured = viewModel::loadExploreFeatured,
                                onPlayTrackList = viewModel::playTrackList,
                                onStartRadio = viewModel::startRadioFromTrack,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onPlayNext = viewModel::playNext,
                                onAddToQueue = viewModel::addToQueue,
                                onAddTrackToPlaylist = viewModel::addTrackToPlaylist,
                                onCreatePlaylistAndAdd = { name, track ->
                                    viewModel.createPlaylist(name, initialTracks = listOf(track))
                                },
                                onOpenExtensionManager = { showExtensionManagerSheet = true }
                            )
                        }

                        composable<RadioRoute> {
                            RadioScreen(
                                stations = libraryState.directStreamTracks,
                                playbackState = playbackState,
                                favoriteIds = favoriteIds,
                                playlists = playlists,
                                onPlayTrackList = viewModel::playTrackList,
                                onTogglePlayPause = { viewModel.playbackController.togglePlayPause() },
                                onToggleFavorite = viewModel::toggleFavorite,
                                onPlayNext = viewModel::playNext,
                                onAddToQueue = viewModel::addToQueue,
                                onAddTrackToPlaylist = viewModel::addTrackToPlaylist,
                                onCreatePlaylistAndAdd = { name, track ->
                                    viewModel.createPlaylist(name, initialTracks = listOf(track))
                                },
                                onOpenAddHiResStream = { showAddHiResStreamSheet = true },
                                onDeleteDirectStream = viewModel::deleteDirectStream,
                                onUpdateRadioDockContext = { radioDockContext = it }
                            )
                        }

                        composable<PlaylistsRoute> {
                            PlaylistsScreen(
                                playlists = playlists,
                                onOpenPlaylist = { id ->
                                    navController.navigate(PlaylistDetailRoute(id))
                                },
                                onPlayPlaylist = { tracks ->
                                    viewModel.playTrackList(tracks, 0, allowAutoRadio = false)
                                },
                                onCreatePlaylist = { name, desc ->
                                    viewModel.createPlaylist(name, desc)
                                },
                                onRenamePlaylist = viewModel::renamePlaylist,
                                onDeletePlaylist = viewModel::deletePlaylist,
                                onAddPlaylistToQueue = viewModel::addTracksToQueue
                            )
                        }

                        composable<PlaylistDetailRoute> { backStackEntry ->
                            val route = backStackEntry.toRoute<PlaylistDetailRoute>()
                            val detailPlaylist by viewModel.observePlaylist(route.playlistId)
                                .collectAsStateWithLifecycle(initialValue = null)
                            val combinedCandidates = remember(
                                libraryState.localTracks,
                                libraryState.directStreamTracks,
                                libraryState.cachedYoutubeTracks,
                                libraryState.cachedExtensionTracks,
                                libraryState.favoriteTracks
                            ) {
                                (libraryState.localTracks +
                                    libraryState.directStreamTracks +
                                    libraryState.cachedYoutubeTracks +
                                    libraryState.cachedExtensionTracks +
                                    libraryState.favoriteTracks)
                                    .distinctBy { it.id }
                            }
                            PlaylistDetailScreen(
                                playlist = detailPlaylist,
                                availableTracks = combinedCandidates,
                                playbackState = playbackState,
                                favoriteIds = favoriteIds,
                                allPlaylists = playlists,
                                onBack = { navController.popBackStack() },
                                onPlayTracks = { tracks, index ->
                                    viewModel.playTrackList(tracks, index, allowAutoRadio = false)
                                },
                                onToggleFavorite = viewModel::toggleFavorite,
                                onPlayNext = viewModel::playNext,
                                onAddToQueue = viewModel::addToQueue,
                                onStartRadio = viewModel::startRadioFromTrack,
                                onAddTrackToThisPlaylist = { track ->
                                    viewModel.addTrackToPlaylist(route.playlistId, track)
                                },
                                onAddTrackToOtherPlaylist = viewModel::addTrackToPlaylist,
                                onCreatePlaylistAndAdd = { name, track ->
                                    viewModel.createPlaylist(name, initialTracks = listOf(track))
                                },
                                onRemoveTrack = { trackId ->
                                    viewModel.removeTrackFromPlaylist(route.playlistId, trackId)
                                },
                                onMoveTrack = { tracks, from, to ->
                                    viewModel.moveTrackInPlaylist(route.playlistId, tracks, from, to)
                                },
                                onCommitTrackOrder = { orderedIds ->
                                    viewModel.reorderPlaylistTrackIds(route.playlistId, orderedIds)
                                },
                                onRenamePlaylist = viewModel::renamePlaylist,
                                onDeletePlaylist = viewModel::deletePlaylist,
                                onAddTracksToQueue = viewModel::addTracksToQueue,
                                pickerState = playlistPickerState,
                                onSelectPickerPlatform = viewModel::selectPlaylistPickerPlatform,
                                onPickerQueryChanged = viewModel::onPlaylistPickerQueryChanged,
                                onSubmitPickerSearch = viewModel::submitPlaylistPickerSearch,
                                onOpenExtensionManager = { showExtensionManagerSheet = true }
                            )
                        }

                        composable<EqualizerRoute> {
                            val enabledNames = installedExtensions.filter { it.isEnabled }.map { it.name }
                            val extSummary = when {
                                enabledNames.isNotEmpty() ->
                                    "${enabledNames.joinToString(", ")} • ${enabledNames.size} active"
                                installedExtensions.isNotEmpty() ->
                                    "${installedExtensions.size} installed (disabled)"
                                extensionRegistries.isNotEmpty() ->
                                    "${extensionRegistries.size} registry feed(s) synced"
                                else -> "Add Mornye .sflx feeds (Qobuz, Deezer, Apple Music)"
                            }
                            EqualizerScreen(
                                eqState = equalizerState,
                                userSettings = userSettings,
                                onToggleEq = viewModel::setEqEnabled,
                                onSelectPreset = viewModel::applyEqPreset,
                                onBandLevelChanged = viewModel::setEqBandLevel,
                                onBassBoostChanged = viewModel::setBassBoost,
                                onToggleAutoRadio = viewModel::setAutoRadioSetting,
                                onTogglePreferOpus = viewModel::setPreferOpusSetting,
                                onToggleAutoSkipBroken = viewModel::setAutoSkipBrokenTracks,
                                onSelectPreferredStreamQuality = viewModel::setPreferredStreamQuality,
                                onToggleDirectFloatPcmBypass = viewModel::setDirectFloatPcmBypassEq,
                                onSelectCrossfadeDuration = viewModel::setCrossfadeDurationSeconds,
                                onClearStreamCache = viewModel::clearStreamCache,
                                onSelectThemeMode = viewModel::setThemeMode,
                                onSelectThemeAccent = viewModel::setThemeAccent,
                                onToggleDynamicColor = viewModel::setUseDynamicColor,
                                onSelectCornerStyle = viewModel::setCornerStyle,
                                onSelectBackdropStyle = viewModel::setPlayerBackdropStyle,
                                onToggleGlassmorphism = viewModel::setGlassmorphismEnabled,
                                onOpenAccountSheet = { showAccountSheet = true },
                                activeExtensionsSummary = extSummary,
                                hasActiveExtensions = enabledNames.isNotEmpty(),
                                onOpenExtensionManager = { showExtensionManagerSheet = true }
                            )
                        }
                    }
                    },
                    overlayContent = {
                        // In horizontal 3-segment mode, the persistent glassmorphism bar lives ONLY
                        // inside the right Now Playing square, leaving the middle browsing square unobstructed.
                        if (!isHorizontalSplit) {
                            val scrimBase = if (tokens.glassmorphismEnabled && tokens.isDark) {
                                Color.Black
                            } else {
                                MaterialTheme.colorScheme.background
                            }
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .background(
                                        Brush.verticalGradient(
                                            0.0f to Color.Transparent,
                                            0.48f to scrimBase.copy(alpha = if (tokens.glassmorphismEnabled) 0.42f else 0.78f),
                                            1.0f to scrimBase.copy(alpha = if (tokens.glassmorphismEnabled) 0.78f else 0.96f)
                                        )
                                    )
                                    .windowInsetsPadding(WindowInsets.navigationBars)
                                    .padding(
                                        start = 12.dp,
                                        end = 12.dp,
                                        top = 10.dp,
                                        bottom = if (useNavRail) 12.dp else 8.dp
                                    ),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                GlassmorphicNowPlayingDock(
                                    playbackState = playbackState,
                                    playbackProgressFlow = viewModel.playbackProgress,
                                    favoriteIds = favoriteIds,
                                    isAmbientMeshBackdrop = isRadioRoute,
                                    radioContext = if (isRadioRoute) radioDockContext else null,
                                    onExpandNowPlaying = {
                                        if (playbackState.currentTrack != null) {
                                            showNowPlaying = true
                                        }
                                    },
                                    onTogglePlayPause = { smartPlayPause() },
                                    onSkipPrevious = { viewModel.playbackController.skipPrevious() },
                                    onSkipNext = { viewModel.playbackController.skipNext() },
                                    onToggleFavoriteTrack = viewModel::toggleFavorite,
                                    onOpenQueue = { showQueueSheet = true },
                                    onOpenAddStream = { showAddHiResStreamSheet = true },
                                    onOpenEqualizer = { navigateTopLevel(EqualizerRoute) },
                                    onToggleShuffle = { viewModel.playbackController.toggleShuffle() }
                                )

                                if (!useNavRail) {
                                    NitroFloatingTabBar(
                                        items = nitroTabs,
                                        selectedIndex = selectedTabIndex,
                                        onSelectIndex = { idx ->
                                            navigateTopLevel(topDestinations[idx].route)
                                        }
                                    )
                                }
                            }
                        }
                    }
                )

                // Segment 3 (Right Square in horizontal 3-segment mode): Persistent Now Playing Pane
                if (isHorizontalSplit) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(paneShape)
                            .border(width = 1.dp, color = paneBorderColor, shape = paneShape)
                            .testTag("horizontal_now_playing_pane")
                    ) {
                        NowPlayingSheet(
                            playbackState = playbackState,
                            playbackProgressFlow = viewModel.playbackProgress,
                            favoriteIds = favoriteIds,
                            playlists = playlists,
                            equalizerState = equalizerState,
                            directFloatPcmBypassEq = userSettings.directFloatPcmBypassEq,
                            isYoutubeSignedIn = userSettings.isYoutubeSignedIn,
                            onDismiss = {},
                            onTogglePlayPause = { smartPlayPause() },
                            onSkipNext = { viewModel.playbackController.skipNext() },
                            onSkipPrevious = { viewModel.playbackController.skipPrevious() },
                            onSeekTo = { viewModel.playbackController.seekTo(it) },
                            onToggleShuffle = { viewModel.playbackController.toggleShuffle() },
                            onCycleRepeat = { viewModel.playbackController.cycleRepeatMode() },
                            onToggleFavorite = viewModel::toggleFavorite,
                            onStartRadio = viewModel::startRadioFromTrack,
                            onOpenQueue = { showQueueSheet = true },
                            onOpenEqualizer = { navigateTopLevel(EqualizerRoute) },
                            onAddTrackToPlaylist = viewModel::addTrackToPlaylist,
                            onCreatePlaylistAndAdd = { name, track ->
                                viewModel.createPlaylist(name, initialTracks = listOf(track))
                            },
                            onRetryStream = { viewModel.retryStream() },
                            onSwitchStreamFormat = { viewModel.retryStreamWithHls() },
                            onSwitchStreamVariant = viewModel::switchActiveStreamVariant,
                            onToggleDirectPcmBypass = viewModel::setDirectFloatPcmBypassEq,
                            onOpenAccountSheet = { showAccountSheet = true },
                            onJumpToQueueIndex = { idx -> viewModel.playbackController.skipToQueueIndex(idx) },
                            onMoveQueueItem = { from, to -> viewModel.playbackController.moveQueueItem(from, to) },
                            onRemoveQueueItem = { idx -> viewModel.playbackController.removeQueueItem(idx) },
                            onToggleAutoRadio = viewModel::setAutoRadioSetting,
                            onSaveQueueAsPlaylist = viewModel::saveCurrentQueueAsPlaylist,
                            lyricsState = lyricsState,
                            onRefreshLyrics = viewModel::refreshCurrentTrackLyrics,
                            onImportLrcUri = viewModel::importLrcForCurrentTrack,
                            onNudgeLyricsOffsetMs = viewModel::nudgeLyricsSyncOffset,
                            onOpenAddStream = { showAddHiResStreamSheet = true },
                            isPersistentPane = true
                        )
                    }
                }
            }
        }
        }

        AnimatedVisibility(
            visible = !isHorizontalSplit && showNowPlaying && playbackState.currentTrack != null,
            enter = slideInVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium
                ),
                initialOffsetY = { it }
            ),
            exit = slideOutVertically(
                animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                targetOffsetY = { it }
            )
        ) {
            NowPlayingSheet(
                playbackState = playbackState,
                playbackProgressFlow = viewModel.playbackProgress,
                favoriteIds = favoriteIds,
                playlists = playlists,
                equalizerState = equalizerState,
                directFloatPcmBypassEq = userSettings.directFloatPcmBypassEq,
                isYoutubeSignedIn = userSettings.isYoutubeSignedIn,
                onDismiss = { showNowPlaying = false },
                onTogglePlayPause = { viewModel.playbackController.togglePlayPause() },
                onSkipNext = { viewModel.playbackController.skipNext() },
                onSkipPrevious = { viewModel.playbackController.skipPrevious() },
                onSeekTo = { viewModel.playbackController.seekTo(it) },
                onToggleShuffle = { viewModel.playbackController.toggleShuffle() },
                onCycleRepeat = { viewModel.playbackController.cycleRepeatMode() },
                onToggleFavorite = viewModel::toggleFavorite,
                onStartRadio = viewModel::startRadioFromTrack,
                onOpenQueue = { showQueueSheet = true },
                onOpenEqualizer = {
                    showNowPlaying = false
                    navigateTopLevel(EqualizerRoute)
                },
                onAddTrackToPlaylist = viewModel::addTrackToPlaylist,
                onCreatePlaylistAndAdd = { name, track ->
                    viewModel.createPlaylist(name, initialTracks = listOf(track))
                },
                onRetryStream = { viewModel.retryStream() },
                onSwitchStreamFormat = { viewModel.retryStreamWithHls() },
                onSwitchStreamVariant = viewModel::switchActiveStreamVariant,
                onToggleDirectPcmBypass = viewModel::setDirectFloatPcmBypassEq,
                onOpenAccountSheet = {
                    showNowPlaying = false
                    showAccountSheet = true
                },
                onJumpToQueueIndex = { idx -> viewModel.playbackController.skipToQueueIndex(idx) },
                onMoveQueueItem = { from, to -> viewModel.playbackController.moveQueueItem(from, to) },
                onRemoveQueueItem = { idx -> viewModel.playbackController.removeQueueItem(idx) },
                onToggleAutoRadio = viewModel::setAutoRadioSetting,
                onSaveQueueAsPlaylist = viewModel::saveCurrentQueueAsPlaylist,
                lyricsState = lyricsState,
                onRefreshLyrics = viewModel::refreshCurrentTrackLyrics,
                onImportLrcUri = viewModel::importLrcForCurrentTrack,
                onNudgeLyricsOffsetMs = viewModel::nudgeLyricsSyncOffset,
                onOpenAddStream = {
                    showNowPlaying = false
                    showAddHiResStreamSheet = true
                }
            )
        }

        if (showQueueSheet) {
            QueueBottomSheet(
                playbackState = playbackState,
                onDismiss = { showQueueSheet = false },
                onJumpToIndex = { idx -> viewModel.playbackController.skipToQueueIndex(idx) },
                onMoveItem = { from, to -> viewModel.playbackController.moveQueueItem(from, to) },
                onRemoveItem = { idx -> viewModel.playbackController.removeQueueItem(idx) },
                onToggleAutoRadio = viewModel::setAutoRadioSetting,
                onSaveQueueAsPlaylist = viewModel::saveCurrentQueueAsPlaylist
            )
        }

        if (showAccountSheet) {
            YouTubeAccountSheet(
                settings = userSettings,
                statusMessage = accountStatusMessage,
                onDismiss = { showAccountSheet = false },
                onSelectPhoneAccount = viewModel::selectDeviceGoogleAccount,
                onSubmitCookie = { cookie, email ->
                    viewModel.saveYouTubeAccountCookie(cookie, email)
                },
                onSignOut = viewModel::signOutYouTubeAccount,
                onClearStatus = viewModel::clearAccountStatus
            )
        }

        if (showAddHiResStreamSheet) {
            AddHiResStreamSheet(
                probeState = streamProbeState,
                onDismiss = { showAddHiResStreamSheet = false },
                onProbeStream = viewModel::probeDirectStreamUrl,
                onSaveTrack = viewModel::saveAndPlayProbedStream,
                onResetProbe = viewModel::resetStreamProbe
            )
        }

        if (showExtensionManagerSheet) {
            ExtensionManagerSheet(
                registries = extensionRegistries,
                installedExtensions = installedExtensions,
                uiState = extensionUiState,
                onDismiss = { showExtensionManagerSheet = false },
                onAddRegistry = viewModel::addAndSyncRegistry,
                onSyncAllRegistries = viewModel::syncAllRegistries,
                onRemoveRegistry = viewModel::removeRegistry,
                onInstallFromRegistry = viewModel::installRegistryExtension,
                onImportLocalSflx = viewModel::installLocalExtensionUri,
                onToggleExtensionEnabled = viewModel::setExtensionEnabled,
                onUninstallExtension = viewModel::uninstallExtension,
                onReadExtensionSettings = viewModel::getExtensionSettings,
                onSaveExtensionSetting = viewModel::saveExtensionSetting,
                onClearMessages = viewModel::clearExtensionUiMessages
            )
        }

        MixaSplashOverlay(
            visible = showSplash,
            isContentReady = libraryState.isInitialLibraryReady,
            onFinished = { showSplash = false }
        )
    }
    }
}
