package com.example

import android.content.ComponentName
import android.content.Context
import android.os.Binder
import android.os.Build
import android.view.View
import org.robolectric.Shadows.shadowOf
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.test.core.app.ApplicationProvider
import com.example.domain.model.PlaybackProgress
import com.example.domain.model.PlaybackState
import com.example.domain.model.Track
import com.example.domain.model.TrackSource
import com.example.player.AudioReactiveTelemetry
import com.example.ui.components.EqSnapHelper
import com.example.ui.components.glass.LiquidGlassBackdropHost
import com.example.ui.components.glass.LiquidGlassFilterChip
import com.example.ui.components.glass.LiquidGlassIconButton
import com.example.ui.components.glass.LiquidGlassMusicAmbientBackground
import com.example.ui.components.glass.LiquidGlassPrimaryButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.LibraryMusic
import com.example.ui.components.glass.LiquidGlassSecondaryButton
import com.example.ui.components.glass.ProvideLiquidGlassMotionLight
import com.example.ui.components.nitro.NitroCollapsibleLargeTitleHeader
import com.example.ui.components.nitro.NitroFloatingTabBar
import com.example.ui.components.nitro.NitroGlassEffect
import com.example.ui.components.nitro.NitroGlassView
import com.example.ui.components.nitro.NitroSearchCapsule
import com.example.ui.components.nitro.NitroTabItem
import com.example.domain.model.Playlist
import com.example.domain.model.ThemeAccent
import com.example.domain.model.ThemeMode
import com.example.ui.ExploreUiState
import com.example.ui.MainHubUiState
import com.example.ui.PlatformShowcaseShelf
import com.example.ui.components.radio.GlassmorphicNowPlayingDock
import com.example.ui.components.radio.RadioDockContext
import com.example.ui.screens.MainScreen
import com.example.ui.screens.NowPlayingSheet
import com.example.ui.screens.PlaylistDetailScreen
import com.example.ui.theme.SonoraTheme
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.nio.ByteBuffer
import java.nio.ByteOrder

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class Android10CompatibilityTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `running on Android 10 API 29 initializes MainActivity without RuntimeShader or RenderNode crash`() {
        assertEquals(Build.VERSION_CODES.Q, Build.VERSION.SDK_INT)

        val app = ApplicationProvider.getApplicationContext<SonoraApplication>()
        shadowOf(app).setComponentNameAndServiceForBindService(
            ComponentName(app, com.example.player.SonoraPlaybackService::class.java),
            Binder()
        )

        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        try {
            val activity = controller.get()
            assertTrue(activity != null && !activity.isFinishing)
            composeTestRule.waitForIdle()
        } finally {
            controller.pause().stop().destroy()
        }
    }

    @Test
    fun `nested LiquidGlassBackdropHost buttons chips and dock render and interact cleanly on Android 10`() {
        assertEquals(Build.VERSION_CODES.Q, Build.VERSION.SDK_INT)

        val sampleTrack = Track(
            id = "api29_track",
            source = TrackSource.LOCAL,
            title = "Midnight Glass",
            artist = "Mixa Studio",
            contentUri = "file:///music/midnight.flac",
            durationMs = 210_000L
        )
        val playbackState = PlaybackState(
            currentTrack = sampleTrack,
            isPlaying = true
        )
        val progressFlow = MutableStateFlow(PlaybackProgress(positionMs = 45_000L, durationMs = 210_000L))

        composeTestRule.setContent {
            var chipSelected by remember { mutableStateOf(false) }
            var primaryClicks by remember { mutableStateOf(0) }

            SonoraTheme {
                ProvideLiquidGlassMotionLight(isPlaying = true) {
                    LiquidGlassBackdropHost(
                        modifier = Modifier.fillMaxSize(),
                        backdropContent = {
                            LiquidGlassMusicAmbientBackground()
                            // Nested host mirrors SonoraApp -> LibraryScreen/RadioScreen structure
                            LiquidGlassBackdropHost(
                                modifier = Modifier.fillMaxSize(),
                                backdropContent = {
                                    Text("Scrolling backdrop content")
                                },
                                overlayContent = {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        LiquidGlassPrimaryButton(
                                            onClick = { primaryClicks++ },
                                            selected = primaryClicks > 0,
                                            modifier = Modifier.testTag("api29_primary_btn")
                                        ) {
                                            Text("Play All ($primaryClicks)")
                                        }
                                        LiquidGlassSecondaryButton(
                                            onClick = {},
                                            modifier = Modifier.testTag("api29_secondary_btn")
                                        ) {
                                            Text("Shuffle")
                                        }
                                        LiquidGlassIconButton(
                                            onClick = {},
                                            selected = chipSelected,
                                            modifier = Modifier.testTag("api29_icon_btn")
                                        ) {
                                            Text("EQ")
                                        }
                                        LiquidGlassFilterChip(
                                            selected = chipSelected,
                                            onClick = { chipSelected = !chipSelected },
                                            modifier = Modifier.testTag("api29_filter_chip")
                                        ) {
                                            Text(if (chipSelected) "Selected" else "Resting")
                                        }
                                    }
                                }
                            )
                        },
                        overlayContent = {
                            GlassmorphicNowPlayingDock(
                                playbackState = playbackState,
                                playbackProgressFlow = progressFlow,
                                favoriteIds = setOf(sampleTrack.id),
                                isAmbientMeshBackdrop = true,
                                radioContext = null,
                                onExpandNowPlaying = {},
                                onTogglePlayPause = {},
                                onSkipPrevious = {},
                                onSkipNext = {},
                                onToggleFavoriteTrack = {},
                                onOpenQueue = {},
                                onOpenAddStream = {},
                                onOpenEqualizer = {},
                                modifier = Modifier.testTag("api29_now_playing_dock")
                            )
                        }
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("api29_primary_btn").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("api29_filter_chip").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("api29_secondary_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("api29_icon_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("api29_now_playing_dock").assertIsDisplayed()
        composeTestRule.waitForIdle()
    }

    @Test
    fun `EqSnapHelper haptics and AudioReactiveTelemetry handle Android 10 and NaN float buffers safely`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val view = View(context)
        val spec = EqSnapHelper.evaluateBassHaptic(previousStrength = 0, newStrength = 500)
        assertTrue(spec.shouldTrigger)
        // Must not attempt to class-load VibratorManager (API 31) on API 29
        EqSnapHelper.dispatchBassHaptic(context, view, spec)

        AudioReactiveTelemetry.reset()
        val floatBuf = ByteBuffer.allocate(64).order(ByteOrder.LITTLE_ENDIAN)
        floatBuf.putFloat(Float.NaN)
        floatBuf.putFloat(Float.POSITIVE_INFINITY)
        floatBuf.putFloat(0.45f)
        floatBuf.putFloat(-0.45f)
        while (floatBuf.hasRemaining()) {
            floatBuf.putFloat(0.25f)
        }
        floatBuf.flip()

        AudioReactiveTelemetry.pushPcmBuffer(
            buffer = floatBuf,
            encoding = C.ENCODING_PCM_FLOAT,
            channelCount = 2,
            sampleRateHz = 48_000
        )
        assertTrue(AudioReactiveTelemetry.rmsLevel.isFinite())
        assertTrue(AudioReactiveTelemetry.bassEnergy.isFinite())
        assertTrue(AudioReactiveTelemetry.trebleEnergy.isFinite())
        assertTrue(AudioReactiveTelemetry.beatPulse.isFinite())
        assertTrue(AudioReactiveTelemetry.rmsLevel > 0f)
        AudioReactiveTelemetry.reset()
    }

    @Test
    fun `NitroUI floating glass tab bar, collapsible header, and search capsule work cleanly on Android 10`() {
        assertEquals(Build.VERSION_CODES.Q, Build.VERSION.SDK_INT)
        val tabs = listOf(
            NitroTabItem("lib", "Library", Icons.Rounded.LibraryMusic, Icons.Outlined.LibraryMusic, "test_nitro_tab_lib"),
            NitroTabItem("exp", "Explore", Icons.Rounded.Explore, Icons.Outlined.Explore, "test_nitro_tab_exp")
        )

        composeTestRule.setContent {
            var selectedTab by remember { mutableStateOf(0) }
            var query by remember { mutableStateOf("") }
            var collapsed by remember { mutableStateOf(false) }

            SonoraTheme {
                ProvideLiquidGlassMotionLight(isPlaying = false) {
                    LiquidGlassBackdropHost(
                        modifier = Modifier.fillMaxSize(),
                        backdropContent = {
                            Column(modifier = Modifier.padding(16.dp)) {
                                NitroGlassView(
                                    effect = NitroGlassEffect.Interactive,
                                    interactive = true,
                                    modifier = Modifier.testTag("test_nitro_glass_card")
                                ) {
                                    Text("Nitro Glass Content")
                                }
                            }
                        },
                        overlayContent = {
                            Column(modifier = Modifier.fillMaxSize()) {
                                NitroCollapsibleLargeTitleHeader(
                                    overline = "NITRO UI",
                                    title = if (selectedTab == 0) "Library" else "Explore",
                                    subtitle = "Native glass chrome",
                                    isCollapsed = collapsed,
                                    bottomContent = {
                                        NitroSearchCapsule(
                                            value = query,
                                            onValueChange = { query = it },
                                            placeholder = "Search...",
                                            onSearch = { collapsed = !collapsed },
                                            onClear = { query = "" },
                                            inputTestTag = "test_nitro_search",
                                            clearTestTag = "test_nitro_clear"
                                        )
                                    }
                                )
                                NitroFloatingTabBar(
                                    items = tabs,
                                    selectedIndex = selectedTab,
                                    onSelectIndex = {
                                        selectedTab = it
                                        collapsed = it == 1
                                    }
                                )
                            }
                        }
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("nitro_floating_tab_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("test_nitro_glass_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("test_nitro_search").assertIsDisplayed()
        composeTestRule.onNodeWithTag("test_nitro_tab_exp").performClick()
        composeTestRule.waitForIdle()
    }

    @Test
    fun `radio mode dock shows pause state and opens Now Playing even when pager differs`() {
        val radioTrack = Track(
            id = "radio_station_1",
            source = TrackSource.DIRECT_STREAM,
            title = "Radio Paradise FLAC",
            artist = "Eclectic Mix",
            contentUri = "https://stream.radioparadise.com/flac",
            isLiveStream = true
        )
        val otherStation = Track(
            id = "radio_station_2",
            source = TrackSource.DIRECT_STREAM,
            title = "FIP Radio",
            artist = "Paris",
            contentUri = "https://icecast.radiofrance.fr/fip-hifi.aac",
            isLiveStream = true
        )
        val playbackState = PlaybackState(
            currentTrack = radioTrack,
            isPlaying = true,
            queue = listOf(radioTrack, otherStation),
            currentIndex = 0
        )
        val progressFlow = MutableStateFlow(PlaybackProgress())
        var nowPlayingOpened = false
        var playPauseToggled = false

        composeTestRule.setContent {
            SonoraTheme(glassmorphismEnabled = false) {
                GlassmorphicNowPlayingDock(
                    playbackState = playbackState,
                    playbackProgressFlow = progressFlow,
                    favoriteIds = emptySet(),
                    isAmbientMeshBackdrop = true,
                    radioContext = RadioDockContext(
                        station = otherStation,
                        spec = com.example.ui.components.radio.RadioArchetypeResolver.resolve(otherStation),
                        isStationCurrent = false,
                        isStationPlaying = false,
                        isFavorite = false,
                        canNavigatePrev = true,
                        canNavigateNext = true,
                        onPrev = {},
                        onPlayPause = {},
                        onNext = {},
                        onToggleFavorite = {},
                        onPlayNext = {},
                        onAddToQueue = {},
                        onAddToPlaylist = {},
                        onDeleteDirectStream = null
                    ),
                    onExpandNowPlaying = { nowPlayingOpened = true },
                    onTogglePlayPause = { playPauseToggled = true },
                    onSkipPrevious = {},
                    onSkipNext = {},
                    onToggleFavoriteTrack = {},
                    onOpenQueue = {},
                    onOpenAddStream = {},
                    onOpenEqualizer = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("mini_player_play_pause").assertIsDisplayed().performClick()
        assertTrue("Play/Pause button in radio mode must control active playback", playPauseToggled)
        composeTestRule.onNodeWithTag("mini_player_bar").performClick()
        assertTrue("Tapping radio Now Playing bar must open Now Playing sheet", nowPlayingOpened)
    }

    @Test
    fun `redesigned NowPlayingSheet and MainScreen render cleanly in Glass and Simple Palette modes on Android 10`() {
        val trackNoArt = Track(
            id = "track_no_art",
            source = TrackSource.YOUTUBE,
            title = "Bad Guy",
            artist = "Billie Eilish",
            artworkUri = null,
            contentUri = "yt:abc",
            durationMs = 194_000L
        )
        val trackNext = Track(
            id = "track_next",
            source = TrackSource.LOCAL,
            title = "Small Talk",
            artist = "Mixa Artist",
            contentUri = "file:///small_talk.flac",
            durationMs = 269_000L
        )
        val playbackState = PlaybackState(
            currentTrack = trackNoArt,
            isPlaying = true,
            queue = listOf(trackNoArt, trackNext),
            currentIndex = 0,
            durationMs = 194_000L
        )
        val progressFlow = MutableStateFlow(PlaybackProgress(positionMs = 64_000L, durationMs = 194_000L))
        val mainHubState = MainHubUiState(
            shelves = listOf(
                PlatformShowcaseShelf(
                    platformId = "youtube_music",
                    platformName = "YouTube Music",
                    badgeLabel = "Native",
                    subtitle = "Trending picks",
                    tracks = listOf(trackNoArt)
                ),
                PlatformShowcaseShelf(
                    platformId = "local_device",
                    platformName = "Local Device Library",
                    badgeLabel = "Offline",
                    subtitle = "On-device audio",
                    tracks = listOf(trackNext)
                )
            ),
            hasLoadedOnce = true
        )

        composeTestRule.setContent {
            var showNowPlaying by remember { mutableStateOf(false) }
            SonoraTheme(glassmorphismEnabled = true) {
                if (!showNowPlaying) {
                    MainScreen(
                        uiState = mainHubState,
                        playbackState = playbackState,
                        favoriteIds = emptySet(),
                        playlists = emptyList(),
                        hasInstalledExtensions = false,
                        onRefreshAll = {},
                        onPlayTrackList = { _, _ -> showNowPlaying = true },
                        onToggleFavorite = {},
                        onPlayNext = {},
                        onAddToQueue = {},
                        onStartRadio = {},
                        onAddTrackToPlaylist = { _, _ -> },
                        onCreatePlaylistAndAdd = { _, _ -> },
                        onOpenExtensionManager = {}
                    )
                } else {
                    NowPlayingSheet(
                        playbackState = playbackState,
                        playbackProgressFlow = progressFlow,
                        favoriteIds = emptySet(),
                        playlists = emptyList(),
                        equalizerState = com.example.domain.model.EqualizerState(),
                        directFloatPcmBypassEq = false,
                        isYoutubeSignedIn = false,
                        onDismiss = { showNowPlaying = false },
                        onTogglePlayPause = {},
                        onSkipNext = {},
                        onSkipPrevious = {},
                        onSeekTo = {},
                        onToggleShuffle = {},
                        onCycleRepeat = {},
                        onToggleFavorite = {},
                        onStartRadio = {},
                        onOpenQueue = {},
                        onOpenEqualizer = {},
                        onAddTrackToPlaylist = { _, _ -> },
                        onCreatePlaylistAndAdd = { _, _ -> },
                        onRetryStream = {},
                        onSwitchStreamFormat = {},
                        onSwitchStreamVariant = {},
                        onToggleDirectPcmBypass = {},
                        onOpenAccountSheet = {},
                        onJumpToQueueIndex = {},
                        onMoveQueueItem = { _, _ -> },
                        onRemoveQueueItem = {},
                        onToggleAutoRadio = {},
                        onSaveQueueAsPlaylist = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("main_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("main_song_card_track_no_art").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("now_playing_hanging_arch").assertIsDisplayed()
        composeTestRule.onNodeWithTag("now_playing_curved_scrubber").assertIsDisplayed()
        composeTestRule.onNodeWithTag("now_playing_floating_dock").assertDoesNotExist()
        composeTestRule.onNodeWithTag("now_playing_embedded_dock").assertIsDisplayed()
        composeTestRule.onNodeWithTag("now_playing_shuffle_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("now_playing_dock_queue").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("now_playing_expanded_queue_section").assertIsDisplayed()
        composeTestRule.onNodeWithTag("now_playing_queue_drag_toggle").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
    }

    @Test
    fun `unified MainScreen displays search capsule, live suggestions, and switches cleanly to results`() {
        var submittedQuery: String? = null
        val sampleTrack = Track(
            id = "yt_search_1",
            source = TrackSource.YOUTUBE,
            title = "Midnight City",
            artist = "M83",
            contentUri = "yt:m83",
            durationMs = 243_000L
        )
        composeTestRule.setContent {
            var exploreState by remember {
                mutableStateOf(
                    ExploreUiState(
                        query = "mid",
                        suggestions = listOf("midnight city", "midnight jazz")
                    )
                )
            }
            SonoraTheme(themeMode = ThemeMode.LIGHT, themeAccent = ThemeAccent.OLED_AMBER) {
                MainScreen(
                    uiState = MainHubUiState(hasLoadedOnce = true),
                    exploreState = exploreState,
                    searchHistory = listOf("daft punk"),
                    playbackState = PlaybackState(),
                    favoriteIds = emptySet(),
                    playlists = emptyList(),
                    hasInstalledExtensions = false,
                    onQueryChanged = { q ->
                        exploreState = exploreState.copy(query = q, hasSearched = false)
                    },
                    onSubmitSearch = { q ->
                        val resolved = q ?: exploreState.query
                        submittedQuery = resolved
                        exploreState = exploreState.copy(
                            query = resolved,
                            suggestions = emptyList(),
                            hasSearched = true,
                            searchResults = listOf(sampleTrack)
                        )
                    },
                    onRefreshAll = {},
                    onPlayTrackList = { _, _ -> },
                    onToggleFavorite = {},
                    onPlayNext = {},
                    onAddToQueue = {},
                    onStartRadio = {},
                    onAddTrackToPlaylist = { _, _ -> },
                    onCreatePlaylistAndAdd = { _, _ -> },
                    onOpenExtensionManager = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("explore_search_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("main_suggestions_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("main_suggestion_item_0").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertEquals("midnight city", submittedQuery)
        composeTestRule.onNodeWithTag("main_clear_search_results_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
    }

    @Test
    fun `NowPlayingSheet matches Light theme and slides Up-Next playlist up and down via album art drag`() {
        val trackA = Track(
            id = "theme_track_a",
            source = TrackSource.LOCAL,
            title = "Daylight Pulse",
            artist = "Mixa",
            contentUri = "file:///daylight.flac",
            durationMs = 200_000L
        )
        val trackB = Track(
            id = "theme_track_b",
            source = TrackSource.LOCAL,
            title = "Evening Drift",
            artist = "Mixa",
            contentUri = "file:///evening.flac",
            durationMs = 215_000L
        )
        val playbackState = PlaybackState(
            currentTrack = trackA,
            isPlaying = true,
            queue = listOf(trackA, trackB),
            currentIndex = 0,
            durationMs = 200_000L
        )
        val progressFlow = MutableStateFlow(PlaybackProgress(positionMs = 42_000L, durationMs = 200_000L))

        composeTestRule.setContent {
            SonoraTheme(
                themeMode = ThemeMode.LIGHT,
                themeAccent = ThemeAccent.OLED_AMBER,
                glassmorphismEnabled = true
            ) {
                NowPlayingSheet(
                    playbackState = playbackState,
                    playbackProgressFlow = progressFlow,
                    favoriteIds = emptySet(),
                    playlists = emptyList(),
                    equalizerState = com.example.domain.model.EqualizerState(),
                    directFloatPcmBypassEq = false,
                    isYoutubeSignedIn = false,
                    onDismiss = {},
                    onTogglePlayPause = {},
                    onSkipNext = {},
                    onSkipPrevious = {},
                    onSeekTo = {},
                    onToggleShuffle = {},
                    onCycleRepeat = {},
                    onToggleFavorite = {},
                    onStartRadio = {},
                    onOpenQueue = {},
                    onOpenEqualizer = {},
                    onAddTrackToPlaylist = { _, _ -> },
                    onCreatePlaylistAndAdd = { _, _ -> },
                    onRetryStream = {},
                    onSwitchStreamFormat = {},
                    onSwitchStreamVariant = {},
                    onToggleDirectPcmBypass = {},
                    onOpenAccountSheet = {},
                    onJumpToQueueIndex = {},
                    onMoveQueueItem = { _, _ -> },
                    onRemoveQueueItem = {},
                    onToggleAutoRadio = {},
                    onSaveQueueAsPlaylist = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("now_playing_hanging_arch").assertIsDisplayed()
        composeTestRule.onNodeWithTag("now_playing_hanging_arch").performTouchInput {
            swipeUp()
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("now_playing_expanded_queue_section").assertIsDisplayed()

        composeTestRule.onNodeWithTag("now_playing_hanging_arch").performTouchInput {
            swipeDown()
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("now_playing_curved_scrubber").assertIsDisplayed()
    }

    @Test
    fun `PlaylistDetailScreen drag reorder toggle and dragging tracks completes without crashing`() {
        val tracks = listOf(
            Track(id = "pl_t1", source = TrackSource.LOCAL, title = "Track One", artist = "Artist A", contentUri = "file:///1.flac"),
            Track(id = "pl_t2", source = TrackSource.LOCAL, title = "Track Two", artist = "Artist B", contentUri = "file:///2.flac"),
            Track(id = "pl_t3", source = TrackSource.LOCAL, title = "Track Three", artist = "Artist C", contentUri = "file:///3.flac")
        )
        val playlist = Playlist(id = 42L, name = "Road Trip", description = "Test mix", tracks = tracks)
        var committedOrder: List<String>? = null

        composeTestRule.setContent {
            SonoraTheme {
                PlaylistDetailScreen(
                    playlist = playlist,
                    availableTracks = tracks,
                    playbackState = PlaybackState(),
                    favoriteIds = emptySet(),
                    allPlaylists = listOf(playlist),
                    onBack = {},
                    onPlayTracks = { _, _ -> },
                    onToggleFavorite = {},
                    onPlayNext = {},
                    onAddToQueue = {},
                    onStartRadio = {},
                    onAddTrackToThisPlaylist = {},
                    onAddTrackToOtherPlaylist = { _, _ -> },
                    onCreatePlaylistAndAdd = { _, _ -> },
                    onRemoveTrack = {},
                    onMoveTrack = { _, _, _ -> },
                    onCommitTrackOrder = { committedOrder = it },
                    onRenamePlaylist = { _, _, _ -> },
                    onDeletePlaylist = {},
                    onAddTracksToQueue = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("playlist_reorder_toggle_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("playlist_drag_handle_0").assertIsDisplayed().performTouchInput {
            swipeDown()
        }
        composeTestRule.waitForIdle()
        assertTrue(committedOrder == null || committedOrder!!.size == 3)
    }

    @Test
    fun `NowPlayingSheet displays embedded GlassmorphicNowPlayingDock and extracts vibrant album-art palette cleanly`() {
        val sampleBitmap = android.graphics.Bitmap.createBitmap(16, 16, android.graphics.Bitmap.Config.ARGB_8888)
        sampleBitmap.eraseColor(android.graphics.Color.rgb(220, 60, 45))
        val raw = com.example.ui.theme.ArtworkPaletteExtractor.extractRawColorsFromBitmap(sampleBitmap)
        assertTrue("Expected vibrant artwork colors extracted from red cover bitmap", raw != null)
        val adaptedDark = com.example.ui.theme.ArtworkPaletteExtractor.adaptToTheme(
            raw = raw!!,
            baseBackground = androidx.compose.ui.graphics.Color(0xFF141413),
            baseElevated = androidx.compose.ui.graphics.Color(0xFF1E1D1A),
            isDark = true,
            isAmoled = false
        )
        assertTrue("Expected adapted palette to mark isFromArtwork", adaptedDark.isFromArtwork)
        sampleBitmap.recycle()

        val track = Track(
            id = "np_embedded_dock_track",
            source = TrackSource.YOUTUBE,
            title = "Crimson Horizon",
            artist = "Mixa Studio",
            contentUri = "yt:crimson",
            durationMs = 215_000L
        )
        val playbackState = PlaybackState(
            currentTrack = track,
            isPlaying = true,
            queue = listOf(track),
            currentIndex = 0,
            durationMs = 215_000L
        )
        val progressFlow = MutableStateFlow(PlaybackProgress(positionMs = 50_000L, durationMs = 215_000L))

        var shuffleToggled = false
        composeTestRule.setContent {
            SonoraTheme(glassmorphismEnabled = true) {
                NowPlayingSheet(
                    playbackState = playbackState,
                    playbackProgressFlow = progressFlow,
                    favoriteIds = setOf(track.id),
                    playlists = emptyList(),
                    onDismiss = {},
                    onTogglePlayPause = {},
                    onSkipNext = {},
                    onSkipPrevious = {},
                    onSeekTo = {},
                    onToggleShuffle = { shuffleToggled = true },
                    onCycleRepeat = {},
                    onToggleFavorite = {},
                    onStartRadio = {},
                    onOpenQueue = {},
                    onOpenEqualizer = {},
                    onAddTrackToPlaylist = { _, _ -> },
                    onCreatePlaylistAndAdd = { _, _ -> }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("now_playing_hanging_arch").assertIsDisplayed()
        composeTestRule.onNodeWithTag("now_playing_floating_dock").assertDoesNotExist()
        composeTestRule.onNodeWithTag("now_playing_embedded_dock").assertIsDisplayed()
        composeTestRule.onNodeWithTag("now_playing_shuffle_button").assertIsDisplayed().performClick()
        assertTrue("Expected shuffle toggle inside persistent glassmorphism bar", shuffleToggled)
        composeTestRule.onNodeWithTag("now_playing_dock_center_pill").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("now_playing_expanded_queue_section").assertIsDisplayed()
    }

    @Test
    fun `GlassmorphicNowPlayingDock survives rapid live-to-track-to-idle transitions and localized glass button presses`() {
        val liveTrack = Track(
            id = "live_1",
            source = TrackSource.DIRECT_STREAM,
            title = "Live Jazz FLAC",
            artist = "Radio",
            contentUri = "https://example.com/live.flac",
            isLiveStream = true
        )
        val normalTrack = Track(
            id = "song_1",
            source = TrackSource.LOCAL,
            title = "Studio Cut",
            artist = "Artist",
            contentUri = "file:///studio.flac",
            durationMs = 180_000L
        )
        val stateHolder = mutableStateOf(PlaybackState(currentTrack = liveTrack, isPlaying = true))
        val progressFlow = MutableStateFlow(PlaybackProgress(positionMs = 12_000L, durationMs = 180_000L))
        var openedCount = 0

        composeTestRule.setContent {
            SonoraTheme(glassmorphismEnabled = true) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassmorphicNowPlayingDock(
                        playbackState = stateHolder.value,
                        playbackProgressFlow = progressFlow,
                        favoriteIds = emptySet(),
                        isAmbientMeshBackdrop = false,
                        radioContext = null,
                        onExpandNowPlaying = { openedCount++ },
                        onTogglePlayPause = {},
                        onSkipPrevious = {},
                        onSkipNext = {},
                        onToggleFavoriteTrack = {},
                        onOpenQueue = {},
                        onOpenAddStream = {},
                        onOpenEqualizer = {}
                    )
                    LiquidGlassPrimaryButton(
                        onClick = {},
                        modifier = Modifier.testTag("localized_hit_glass_btn")
                    ) {
                        Text("Tap Hit Area")
                    }
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("dock_center_pill").performClick()
        assertEquals(1, openedCount)

        // Rapidly transition live -> normal song -> idle -> normal song
        composeTestRule.runOnIdle { stateHolder.value = PlaybackState(currentTrack = normalTrack, isPlaying = false, durationMs = 180_000L) }
        composeTestRule.waitForIdle()
        composeTestRule.runOnIdle { stateHolder.value = PlaybackState(currentTrack = null, isPlaying = false) }
        composeTestRule.waitForIdle()
        composeTestRule.runOnIdle { stateHolder.value = PlaybackState(currentTrack = normalTrack, isPlaying = true, durationMs = 180_000L) }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("dock_center_pill").performTouchInput { swipeUp() }
        composeTestRule.waitForIdle()
        assertTrue("Swiping up on center pill must open Now Playing", openedCount >= 2)

        composeTestRule.onNodeWithTag("localized_hit_glass_btn").performClick()
        composeTestRule.waitForIdle()
    }

    @Test
    fun `horizontal persistent NowPlaying square displays idle card, removes flat bar, and scales cleanly`() {
        val playbackHolder = mutableStateOf(PlaybackState(currentTrack = null, isPlaying = false))
        val progressFlow = MutableStateFlow(PlaybackProgress(positionMs = 30_000L, durationMs = 190_000L))
        var playClicks = 0
        var shuffleClicks = 0

        composeTestRule.setContent {
            SonoraTheme(glassmorphismEnabled = true) {
                Box(modifier = Modifier.size(width = 370.dp, height = 360.dp)) {
                    NowPlayingSheet(
                        playbackState = playbackHolder.value,
                        playbackProgressFlow = progressFlow,
                        favoriteIds = emptySet(),
                        playlists = emptyList(),
                        onDismiss = {},
                        onTogglePlayPause = { playClicks++ },
                        onSkipNext = {},
                        onSkipPrevious = {},
                        onSeekTo = {},
                        onToggleShuffle = { shuffleClicks++ },
                        onCycleRepeat = {},
                        onToggleFavorite = {},
                        onStartRadio = {},
                        onOpenQueue = {},
                        onOpenEqualizer = {},
                        onAddTrackToPlaylist = { _, _ -> },
                        onCreatePlaylistAndAdd = { _, _ -> },
                        isPersistentPane = true
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        // Idle state inside compact landscape square
        composeTestRule.onNodeWithTag("now_playing_idle_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("now_playing_collapse_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("now_playing_floating_dock").assertDoesNotExist()
        composeTestRule.onNodeWithTag("now_playing_embedded_dock").assertIsDisplayed()
        composeTestRule.onNodeWithTag("now_playing_dock_play_pause").assertIsDisplayed().performClick()
        assertEquals(1, playClicks)

        // Transition to active playback in persistent right square
        val track = Track(
            id = "landscape_track_1",
            source = TrackSource.LOCAL,
            title = "Neon Skyline",
            artist = "Mixa",
            contentUri = "file:///neon.flac",
            durationMs = 190_000L
        )
        composeTestRule.runOnIdle {
            playbackHolder.value = PlaybackState(
                currentTrack = track,
                isPlaying = true,
                queue = listOf(track),
                currentIndex = 0,
                durationMs = 190_000L
            )
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("now_playing_hanging_arch").assertIsDisplayed()
        composeTestRule.onNodeWithTag("now_playing_curved_scrubber").assertIsDisplayed()
        composeTestRule.onNodeWithTag("now_playing_shuffle_button").assertIsDisplayed().performClick()
        assertEquals(1, shuffleClicks)
        composeTestRule.onNodeWithTag("now_playing_dock_queue").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("now_playing_expanded_queue_section").assertIsDisplayed()
        composeTestRule.onNodeWithTag("now_playing_collapse_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
    }
}
