package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.UserAudioSettings
import com.example.data.streams.HiResStreamCatalog
import com.example.domain.model.AudioQualityTier
import com.example.domain.model.EqBandUi
import com.example.domain.model.EqPreset
import com.example.domain.model.EqualizerState
import com.example.domain.model.LiveAudioFormatTelemetry
import com.example.domain.model.PlaybackProgress
import com.example.domain.model.PlaybackState
import com.example.domain.model.PlayerBackdropStyle
import com.example.domain.model.Playlist
import com.example.domain.model.RepeatModeState
import com.example.domain.model.ThemeAccent
import com.example.domain.model.ThemeCornerStyle
import com.example.domain.model.ThemeMode
import com.example.domain.model.Track
import com.example.domain.model.TrackSource
import com.example.ui.ExploreUiState
import com.example.ui.LibraryTab
import com.example.ui.LibraryUiState
import com.example.ui.MainHubUiState
import com.example.ui.PlatformShowcaseShelf
import com.example.ui.PlaylistPickerUiState
import com.example.ui.components.glass.LiquidGlassBackdropHost
import com.example.ui.components.glass.LiquidGlassMusicAmbientBackground
import com.example.ui.components.glass.ProvideLiquidGlassMotionLight
import com.example.ui.components.nitro.NitroFloatingNavRail
import com.example.ui.components.nitro.NitroFloatingTabBar
import com.example.ui.components.nitro.NitroTabItem
import com.example.ui.components.radio.GlassmorphicNowPlayingDock
import com.example.ui.screens.EqualizerScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.MainScreen
import com.example.ui.screens.NowPlayingSheet
import com.example.ui.screens.PlaylistDetailScreen
import com.example.ui.screens.PlaylistsScreen
import com.example.ui.screens.RadioScreen
import com.example.ui.theme.LocalAppBottomChromePadding
import com.example.ui.theme.LocalHorizontalSplitMode
import com.example.ui.theme.LocalSonoraTokens
import com.example.ui.theme.SonoraTheme
import coil.Coil
import coil.ImageLoader
import coil.transition.Transition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowSystemClock
import java.io.File
import java.io.FileOutputStream
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [30], qualifiers = "w412dp-h915dp-xhdpi")
class UiScreenCaptureTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var outputDir: File
    private lateinit var artAmberUri: String
    private lateinit var artIndigoUri: String
    private lateinit var artEmeraldUri: String
    private lateinit var artCrimsonUri: String

    @Before
    fun setUp() {
        composeTestRule.mainClock.autoAdvance = false
        val workingDir = File(System.getProperty("user.dir") ?: ".")
        val projectRoot = if (workingDir.name == "app") workingDir.parentFile ?: workingDir else workingDir
        outputDir = File(projectRoot, "UI screens").apply { mkdirs() }

        val context = ApplicationProvider.getApplicationContext<Context>()
        Coil.setImageLoader(
            ImageLoader.Builder(context)
                .allowHardware(false)
                .crossfade(false)
                .transitionFactory(Transition.Factory.NONE)
                .dispatcher(Dispatchers.Unconfined)
                .build()
        )
        val cacheDir = context.cacheDir
        artAmberUri = createCoverArtFile(cacheDir, "art_amber.png", 0xFFF2B705.toInt(), 0xFFD9531E.toInt(), 0xFF1A1208.toInt())
        artIndigoUri = createCoverArtFile(cacheDir, "art_indigo.png", 0xFF6366F1.toInt(), 0xFF0EA5E9.toInt(), 0xFF0B1026.toInt())
        artEmeraldUri = createCoverArtFile(cacheDir, "art_emerald.png", 0xFF10B981.toInt(), 0xFF0D9488.toInt(), 0xFF071B17.toInt())
        artCrimsonUri = createCoverArtFile(cacheDir, "art_crimson.png", 0xFFEF4444.toInt(), 0xFF9333EA.toInt(), 0xFF1E0B18.toInt())
    }

    private fun createCoverArtFile(dir: File, name: String, c1: Int, c2: Int, c3: Int): String {
        val file = File(dir, name)
        if (!file.exists()) {
            val bmp = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, 256f, 256f,
                    intArrayOf(c1, c2, c3),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, 256f, 256f, bgPaint)

            val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    128f, 112f, 96f,
                    intArrayOf(0x66FFFFFF, 0x00FFFFFF),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawCircle(128f, 112f, 96f, orbPaint)

            val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 3f
                color = 0x55FFFFFF
            }
            canvas.drawCircle(128f, 128f, 68f, ringPaint)
            canvas.drawCircle(128f, 128f, 24f, ringPaint)

            FileOutputStream(file).use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            bmp.recycle()
        }
        return file.toURI().toString()
    }

    private fun sampleTracks(): List<Track> = listOf(
        Track(
            id = "local_midnight",
            source = TrackSource.LOCAL,
            title = "Midnight Horizon",
            artist = "Tycho & Saint Sinner",
            album = "Weather (Studio Master)",
            durationMs = 248_000L,
            artworkUri = artAmberUri,
            contentUri = "file:///storage/Music/midnight_horizon.flac",
            audioFormatLabel = "FLAC 24/96",
            sampleRateHz = 96_000,
            bitDepth = 24,
            bitrateKbps = 2940,
            folderName = "Studio Masters"
        ),
        Track(
            id = "yt_neon_drift",
            source = TrackSource.YOUTUBE,
            title = "Neon Drift",
            artist = "Fred again..",
            album = "USB 002",
            durationMs = 214_000L,
            artworkUri = artIndigoUri,
            videoId = "yt_neon_01",
            audioFormatLabel = "OPUS",
            bitrateKbps = 160
        ),
        Track(
            id = "local_velvet_rain",
            source = TrackSource.LOCAL,
            title = "Velvet Rain (Acoustic)",
            artist = "Khruangbin",
            album = "A LA SALA",
            durationMs = 197_000L,
            artworkUri = artEmeraldUri,
            contentUri = "file:///storage/Music/velvet_rain.flac",
            audioFormatLabel = "FLAC 16/44",
            sampleRateHz = 44_100,
            bitDepth = 16,
            bitrateKbps = 980,
            folderName = "Studio Masters"
        ),
        Track(
            id = "ext_solaris",
            source = TrackSource.EXTENSION,
            title = "Solaris Echoes",
            artist = "Nils Frahm",
            album = "All Melody",
            durationMs = 286_000L,
            artworkUri = artCrimsonUri,
            contentUri = "sonora://ext/qobuz/402",
            audioFormatLabel = "FLAC 24/192",
            sampleRateHz = 192_000,
            bitDepth = 24,
            extensionId = "qobuz",
            providerTrackId = "402",
            sourceLabel = "Qobuz"
        ),
        Track(
            id = "yt_golden_hour",
            source = TrackSource.YOUTUBE,
            title = "Golden Hour Tape",
            artist = "Bonobo",
            album = "Fragments",
            durationMs = 232_000L,
            artworkUri = artAmberUri,
            videoId = "yt_golden_02",
            audioFormatLabel = "OPUS",
            bitrateKbps = 160
        )
    )

    private fun samplePlaylists(tracks: List<Track>): List<Playlist> = listOf(
        Playlist(
            id = 1L,
            name = "Late Night Hi-Res",
            description = "24-bit studio masters & ambient electronic cuts",
            tracks = tracks
        ),
        Playlist(
            id = 2L,
            name = "Analog Focus",
            description = "Warm instrumental beats for deep work",
            tracks = listOf(tracks[2], tracks[3], tracks[0])
        ),
        Playlist(
            id = 3L,
            name = "Roadtrip Hybrid Mix",
            description = "Local FLAC + YouTube + Live Radio",
            tracks = listOf(tracks[1], tracks[4], HiResStreamCatalog.curatedHiResStations.first())
        )
    )

    private fun samplePlaybackState(tracks: List<Track>): PlaybackState = PlaybackState(
        currentTrack = tracks[0],
        queue = tracks,
        currentIndex = 0,
        isPlaying = true,
        isBuffering = false,
        positionMs = 94_000L,
        durationMs = tracks[0].durationMs,
        bufferedPositionMs = 175_000L,
        shuffleEnabled = false,
        repeatMode = RepeatModeState.ALL,
        isRadioActive = false,
        activeStreamInfo = "FLAC 24-bit / 96 kHz",
        audioTelemetry = LiveAudioFormatTelemetry(
            codecLabel = "FLAC",
            sampleRateHz = 96_000,
            bitDepth = 24,
            bitrateKbps = 2940,
            channelCount = 2,
            isFloatPcmOutput = true,
            isBypassingDsp = false
        ),
        activeQualityTier = AudioQualityTier.HI_RES_LOSSLESS
    )

    private fun sampleProgress(tracks: List<Track>): MutableStateFlow<PlaybackProgress> =
        MutableStateFlow(
            PlaybackProgress(
                positionMs = 94_000L,
                durationMs = tracks[0].durationMs,
                bufferedPositionMs = 175_000L,
                isLiveStream = false
            )
        )

    private fun sampleEqualizerState(): EqualizerState = EqualizerState(
        isAvailable = true,
        isEnabled = true,
        isBypassedForDirectPcm = false,
        activePreset = EqPreset.STUDIO_CLARITY,
        bands = listOf(
            EqBandUi(0, "60 Hz", 0.25f, "+3.8 dB"),
            EqBandUi(1, "230 Hz", -0.10f, "-1.5 dB"),
            EqBandUi(2, "910 Hz", 0.35f, "+5.2 dB"),
            EqBandUi(3, "3.6 kHz", 0.55f, "+8.3 dB"),
            EqBandUi(4, "14 kHz", 0.65f, "+9.8 dB")
        ),
        bassBoostStrength = 350
    )

    private fun sampleUserSettings(): UserAudioSettings = UserAudioSettings(
        autoRadioEnabled = true,
        preferOpusStream = true,
        eqEnabled = true,
        eqPreset = EqPreset.STUDIO_CLARITY,
        bassBoostStrength = 350,
        themeMode = ThemeMode.AMOLED,
        themeAccent = ThemeAccent.MONOCHROME,
        cornerStyle = ThemeCornerStyle.ROUNDED,
        playerBackdropStyle = PlayerBackdropStyle.GRADIENT,
        glassmorphismEnabled = true,
        crossfadeDurationSeconds = 4
    )

    private fun sampleNavTabs(): List<NitroTabItem> = listOf(
        NitroTabItem("nav_main", "Home", Icons.Rounded.Home, Icons.Outlined.Home, "nav_main"),
        NitroTabItem("nav_library", "Library", Icons.Rounded.LibraryMusic, Icons.Outlined.LibraryMusic, "nav_library"),
        NitroTabItem("nav_radio", "Radio", Icons.Rounded.Radio, Icons.Outlined.Radio, "nav_radio"),
        NitroTabItem("nav_playlists", "Playlists", Icons.AutoMirrored.Rounded.QueueMusic, Icons.AutoMirrored.Outlined.QueueMusic, "nav_playlists"),
        NitroTabItem("nav_studio_eq", "Studio", Icons.Rounded.Tune, Icons.Outlined.Tune, "nav_studio_eq")
    )

    @Composable
    private fun PortraitScreenShell(
        selectedTabIndex: Int,
        playbackState: PlaybackState,
        progressFlow: MutableStateFlow<PlaybackProgress>,
        favoriteIds: Set<String>,
        isAmbientMeshBackdrop: Boolean = false,
        content: @Composable () -> Unit
    ) {
        SonoraTheme(
            themeMode = ThemeMode.AMOLED,
            themeAccent = ThemeAccent.MONOCHROME,
            glassmorphismEnabled = true
        ) {
            ProvideLiquidGlassMotionLight(isPlaying = playbackState.isPlaying) {
                CompositionLocalProvider(
                    LocalHorizontalSplitMode provides false,
                    LocalAppBottomChromePadding provides 210.dp
                ) {
                    val tokens = LocalSonoraTokens.current
                    val tabs = sampleNavTabs()
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background)
                    ) {
                        LiquidGlassBackdropHost(
                            modifier = Modifier.fillMaxSize(),
                            backdropContent = {
                                LiquidGlassMusicAmbientBackground(modifier = Modifier.fillMaxSize())
                                content()
                            },
                            overlayContent = {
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
                                                0.48f to scrimBase.copy(alpha = 0.42f),
                                                1.0f to scrimBase.copy(alpha = 0.78f)
                                            )
                                        )
                                        .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    GlassmorphicNowPlayingDock(
                                        playbackState = playbackState,
                                        playbackProgressFlow = progressFlow,
                                        favoriteIds = favoriteIds,
                                        isAmbientMeshBackdrop = isAmbientMeshBackdrop,
                                        radioContext = null,
                                        onExpandNowPlaying = {},
                                        onTogglePlayPause = {},
                                        onSkipPrevious = {},
                                        onSkipNext = {},
                                        onToggleFavoriteTrack = {},
                                        onOpenQueue = {},
                                        onOpenAddStream = {},
                                        onOpenEqualizer = {},
                                        onToggleShuffle = {}
                                    )
                                    NitroFloatingTabBar(
                                        items = tabs,
                                        selectedIndex = selectedTabIndex,
                                        onSelectIndex = {}
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    private fun saveScreenshot(filename: String) {
        // Advance enter transitions, Robolectric uptimeMillis (for Coil CrossfadeDrawable), and palette extraction
        repeat(5) {
            ShadowSystemClock.advanceBy(Duration.ofMillis(350L))
            composeTestRule.mainClock.advanceTimeBy(180L)
            composeTestRule.waitForIdle()
            Thread.sleep(100L)
        }
        ShadowSystemClock.advanceBy(Duration.ofMillis(500L))
        composeTestRule.mainClock.advanceTimeByFrame()
        composeTestRule.waitForIdle()
        var bitmap: Bitmap? = null
        composeTestRule.runOnIdle {
            val rootView = composeTestRule.activity.window.decorView.rootView
            val w = rootView.width.coerceAtLeast(1)
            val h = rootView.height.coerceAtLeast(1)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            // First draw primes Coil CrossfadePainter startTimeMillis; advancing uptimeMillis completes crossfade to 100% alpha
            rootView.draw(canvas)
            ShadowSystemClock.advanceBy(Duration.ofMillis(600L))
            bmp.eraseColor(android.graphics.Color.TRANSPARENT)
            rootView.draw(canvas)
            bitmap = bmp
        }
        val outFile = File(outputDir, filename)
        FileOutputStream(outFile).use { stream ->
            bitmap!!.compress(Bitmap.CompressFormat.PNG, 100, stream)
        }
        bitmap?.recycle()
        assertTrue("Screenshot was not written: ${outFile.absolutePath}", outFile.exists() && outFile.length() > 1_000L)
    }

    @Test
    fun capture_01_main_home_portrait() {
        val tracks = sampleTracks()
        val playlists = samplePlaylists(tracks)
        val playbackState = samplePlaybackState(tracks)
        val progress = sampleProgress(tracks)
        val favorites = setOf(tracks[0].id, tracks[2].id)

        val mainHubState = MainHubUiState(
            shelves = listOf(
                PlatformShowcaseShelf(
                    platformId = "youtube_music",
                    platformName = "YouTube Music",
                    badgeLabel = "Native",
                    subtitle = "Trending & curated picks",
                    tracks = listOf(tracks[1], tracks[4], tracks[0], tracks[2])
                ),
                PlatformShowcaseShelf(
                    platformId = "local_audio",
                    platformName = "Local Lossless Library",
                    badgeLabel = "24-Bit",
                    subtitle = "Indexed FLAC & studio masters",
                    tracks = listOf(tracks[0], tracks[2], tracks[3])
                ),
                PlatformShowcaseShelf(
                    platformId = "radio_lossless",
                    platformName = "Lossless Live Radio",
                    badgeLabel = "FLAC",
                    subtitle = "Direct audiophile streams",
                    tracks = HiResStreamCatalog.curatedHiResStations.take(4)
                )
            ),
            isRefreshing = false,
            hasLoadedOnce = true
        )

        composeTestRule.setContent {
            PortraitScreenShell(
                selectedTabIndex = 0,
                playbackState = playbackState,
                progressFlow = progress,
                favoriteIds = favorites
            ) {
                MainScreen(
                    uiState = mainHubState,
                    exploreState = ExploreUiState(),
                    searchHistory = listOf("Tycho FLAC", "Khruangbin", "Radio Paradise"),
                    playbackState = playbackState,
                    favoriteIds = favorites,
                    playlists = playlists,
                    isYoutubeSignedIn = true,
                    hasInstalledExtensions = true,
                    onQueryChanged = {},
                    onSubmitSearch = {},
                    onSelectFilter = {},
                    onSelectSource = {},
                    onDeleteHistoryItem = {},
                    onClearHistory = {},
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
        saveScreenshot("01_main_home_portrait.png")
    }

    @Test
    fun capture_02_library_portrait() {
        val tracks = sampleTracks()
        val playlists = samplePlaylists(tracks)
        val playbackState = samplePlaybackState(tracks)
        val progress = sampleProgress(tracks)
        val favorites = setOf(tracks[0].id, tracks[2].id)

        val libraryState = LibraryUiState(
            isInitialLibraryReady = true,
            selectedTab = LibraryTab.ALL_LOCAL,
            localTracks = tracks,
            directStreamTracks = HiResStreamCatalog.curatedHiResStations.take(4),
            favoriteTracks = listOf(tracks[0], tracks[2]),
            cachedYoutubeTracks = listOf(tracks[1], tracks[4]),
            folders = mapOf("Studio Masters" to listOf(tracks[0], tracks[2]))
        )

        composeTestRule.setContent {
            PortraitScreenShell(
                selectedTabIndex = 1,
                playbackState = playbackState,
                progressFlow = progress,
                favoriteIds = favorites
            ) {
                LibraryScreen(
                    uiState = libraryState,
                    playbackState = playbackState,
                    favoriteIds = favorites,
                    playlists = playlists,
                    onSelectTab = {},
                    onSelectFolder = {},
                    onScanLocalMedia = {},
                    onImportAudioUri = {},
                    onPlayTrackList = { _, _ -> },
                    onToggleFavorite = {},
                    onPlayNext = {},
                    onAddToQueue = {},
                    onStartRadio = {},
                    onAddTrackToPlaylist = { _, _ -> },
                    onCreatePlaylistAndAdd = { _, _ -> },
                    onClearBanner = {},
                    isYoutubeSignedIn = true,
                    onOpenAccountSheet = {},
                    onOpenAddHiResStream = {},
                    onDeleteDirectStream = {}
                )
            }
        }
        saveScreenshot("02_library_portrait.png")
    }

    @Test
    fun capture_03_radio_portrait() {
        val tracks = sampleTracks()
        val playlists = samplePlaylists(tracks)
        val stations = HiResStreamCatalog.curatedHiResStations
        val radioPlayback = samplePlaybackState(stations).copy(
            currentTrack = stations.first(),
            queue = stations,
            currentIndex = 0,
            isPlaying = true,
            activeStreamInfo = "FLAC Live Stream"
        )
        val progress = MutableStateFlow(PlaybackProgress(isLiveStream = true))
        val favorites = setOf(stations.first().id)

        composeTestRule.setContent {
            PortraitScreenShell(
                selectedTabIndex = 2,
                playbackState = radioPlayback,
                progressFlow = progress,
                favoriteIds = favorites,
                isAmbientMeshBackdrop = true
            ) {
                RadioScreen(
                    stations = stations,
                    playbackState = radioPlayback,
                    favoriteIds = favorites,
                    playlists = playlists,
                    onPlayTrackList = { _, _ -> },
                    onTogglePlayPause = {},
                    onToggleFavorite = {},
                    onPlayNext = {},
                    onAddToQueue = {},
                    onAddTrackToPlaylist = { _, _ -> },
                    onCreatePlaylistAndAdd = { _, _ -> },
                    onOpenAddHiResStream = {},
                    onDeleteDirectStream = {},
                    onUpdateRadioDockContext = {}
                )
            }
        }
        saveScreenshot("03_radio_portrait.png")
    }

    @Test
    fun capture_04_playlists_portrait() {
        val tracks = sampleTracks()
        val playlists = samplePlaylists(tracks)
        val playbackState = samplePlaybackState(tracks)
        val progress = sampleProgress(tracks)
        val favorites = setOf(tracks[0].id)

        composeTestRule.setContent {
            PortraitScreenShell(
                selectedTabIndex = 3,
                playbackState = playbackState,
                progressFlow = progress,
                favoriteIds = favorites
            ) {
                PlaylistsScreen(
                    playlists = playlists,
                    onOpenPlaylist = {},
                    onPlayPlaylist = {},
                    onCreatePlaylist = { _, _ -> },
                    onRenamePlaylist = { _, _, _ -> },
                    onDeletePlaylist = {},
                    onAddPlaylistToQueue = {}
                )
            }
        }
        saveScreenshot("04_playlists_portrait.png")
    }

    @Test
    fun capture_05_playlist_detail_portrait() {
        val tracks = sampleTracks()
        val playlists = samplePlaylists(tracks)
        val playbackState = samplePlaybackState(tracks)
        val progress = sampleProgress(tracks)
        val favorites = setOf(tracks[0].id, tracks[2].id)

        composeTestRule.setContent {
            PortraitScreenShell(
                selectedTabIndex = 3,
                playbackState = playbackState,
                progressFlow = progress,
                favoriteIds = favorites
            ) {
                PlaylistDetailScreen(
                    playlist = playlists.first(),
                    availableTracks = tracks,
                    playbackState = playbackState,
                    favoriteIds = favorites,
                    allPlaylists = playlists,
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
                    onCommitTrackOrder = {},
                    onRenamePlaylist = { _, _, _ -> },
                    onDeletePlaylist = {},
                    onAddTracksToQueue = {},
                    pickerState = PlaylistPickerUiState(),
                    onSelectPickerPlatform = {},
                    onPickerQueryChanged = {},
                    onSubmitPickerSearch = {},
                    onOpenExtensionManager = {}
                )
            }
        }
        saveScreenshot("05_playlist_detail_portrait.png")
    }

    @Test
    fun capture_06_studio_eq_settings_portrait() {
        val tracks = sampleTracks()
        val playbackState = samplePlaybackState(tracks)
        val progress = sampleProgress(tracks)
        val favorites = setOf(tracks[0].id)

        composeTestRule.setContent {
            PortraitScreenShell(
                selectedTabIndex = 4,
                playbackState = playbackState,
                progressFlow = progress,
                favoriteIds = favorites
            ) {
                EqualizerScreen(
                    eqState = sampleEqualizerState(),
                    userSettings = sampleUserSettings(),
                    onToggleEq = {},
                    onSelectPreset = {},
                    onBandLevelChanged = { _, _ -> },
                    onBassBoostChanged = {},
                    onToggleAutoRadio = {},
                    onTogglePreferOpus = {},
                    onToggleAutoSkipBroken = {},
                    onSelectPreferredStreamQuality = {},
                    onToggleDirectFloatPcmBypass = {},
                    onSelectCrossfadeDuration = {},
                    onClearStreamCache = {},
                    onSelectThemeMode = {},
                    onSelectThemeAccent = {},
                    onToggleDynamicColor = {},
                    onSelectCornerStyle = {},
                    onSelectBackdropStyle = {},
                    onToggleGlassmorphism = {},
                    onOpenAccountSheet = {},
                    activeExtensionsSummary = "Qobuz, Spotify Web • 2 active",
                    hasActiveExtensions = true,
                    onOpenExtensionManager = {}
                )
            }
        }
        saveScreenshot("06_studio_eq_settings_portrait.png")
    }

    @Test
    fun capture_11_settings_portrait() {
        val tracks = sampleTracks()
        val playbackState = samplePlaybackState(tracks)
        val progress = sampleProgress(tracks)
        val favorites = setOf(tracks[0].id)

        composeTestRule.setContent {
            PortraitScreenShell(
                selectedTabIndex = 4,
                playbackState = playbackState,
                progressFlow = progress,
                favoriteIds = favorites
            ) {
                EqualizerScreen(
                    eqState = sampleEqualizerState(),
                    userSettings = sampleUserSettings(),
                    onToggleEq = {},
                    onSelectPreset = {},
                    onBandLevelChanged = { _, _ -> },
                    onBassBoostChanged = {},
                    onToggleAutoRadio = {},
                    onTogglePreferOpus = {},
                    onToggleAutoSkipBroken = {},
                    onSelectPreferredStreamQuality = {},
                    onToggleDirectFloatPcmBypass = {},
                    onSelectCrossfadeDuration = {},
                    onClearStreamCache = {},
                    onSelectThemeMode = {},
                    onSelectThemeAccent = {},
                    onToggleDynamicColor = {},
                    onSelectCornerStyle = {},
                    onSelectBackdropStyle = {},
                    onToggleGlassmorphism = {},
                    onOpenAccountSheet = {},
                    activeExtensionsSummary = "Qobuz, Spotify Web • 2 active",
                    hasActiveExtensions = true,
                    onOpenExtensionManager = {}
                )
            }
        }
        composeTestRule.mainClock.advanceTimeBy(300L)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("studio_open_settings_button").performClick()
        composeTestRule.mainClock.advanceTimeBy(600L)
        saveScreenshot("11_settings_portrait.png")
    }

    @Test
    fun capture_07_now_playing_portrait() {
        val tracks = sampleTracks()
        val playlists = samplePlaylists(tracks)
        val playbackState = samplePlaybackState(tracks)
        val progress = sampleProgress(tracks)
        val favorites = setOf(tracks[0].id, tracks[2].id)

        composeTestRule.setContent {
            SonoraTheme(
                themeMode = ThemeMode.AMOLED,
                themeAccent = ThemeAccent.MONOCHROME,
                glassmorphismEnabled = true
            ) {
                ProvideLiquidGlassMotionLight(isPlaying = true) {
                    NowPlayingSheet(
                        playbackState = playbackState,
                        playbackProgressFlow = progress,
                        favoriteIds = favorites,
                        playlists = playlists,
                        equalizerState = sampleEqualizerState(),
                        directFloatPcmBypassEq = false,
                        isYoutubeSignedIn = true,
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
                        isPersistentPane = false
                    )
                }
            }
        }
        saveScreenshot("07_now_playing_portrait.png")
    }

    @Test
    fun capture_08_now_playing_queue_expanded_portrait() {
        val tracks = sampleTracks()
        val playlists = samplePlaylists(tracks)
        val playbackState = samplePlaybackState(tracks)
        val progress = sampleProgress(tracks)
        val favorites = setOf(tracks[0].id, tracks[2].id)

        composeTestRule.setContent {
            SonoraTheme(
                themeMode = ThemeMode.AMOLED,
                themeAccent = ThemeAccent.MONOCHROME,
                glassmorphismEnabled = true
            ) {
                ProvideLiquidGlassMotionLight(isPlaying = true) {
                    NowPlayingSheet(
                        playbackState = playbackState,
                        playbackProgressFlow = progress,
                        favoriteIds = favorites,
                        playlists = playlists,
                        equalizerState = sampleEqualizerState(),
                        directFloatPcmBypassEq = false,
                        isYoutubeSignedIn = true,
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
                        isPersistentPane = false
                    )
                }
            }
        }
        composeTestRule.mainClock.advanceTimeBy(300L)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("now_playing_queue_button").performClick()
        composeTestRule.mainClock.advanceTimeBy(600L)
        saveScreenshot("08_now_playing_queue_expanded_portrait.png")
    }

    @Test
    @Config(sdk = [30], qualifiers = "w915dp-h412dp-land-xhdpi")
    fun capture_09_horizontal_3segment_active() {
        val tracks = sampleTracks()
        val playlists = samplePlaylists(tracks)
        val playbackState = samplePlaybackState(tracks)
        val progress = sampleProgress(tracks)
        val favorites = setOf(tracks[0].id, tracks[2].id)

        val mainHubState = MainHubUiState(
            shelves = listOf(
                PlatformShowcaseShelf(
                    platformId = "youtube_music",
                    platformName = "YouTube Music",
                    badgeLabel = "Native",
                    subtitle = "Trending & curated picks",
                    tracks = listOf(tracks[1], tracks[4], tracks[0], tracks[2])
                ),
                PlatformShowcaseShelf(
                    platformId = "local_audio",
                    platformName = "Local Lossless Library",
                    badgeLabel = "24-Bit",
                    subtitle = "Indexed FLAC & studio masters",
                    tracks = listOf(tracks[0], tracks[2], tracks[3])
                )
            ),
            hasLoadedOnce = true
        )

        composeTestRule.setContent {
            HorizontalThreeSegmentShell(
                selectedTabIndex = 0,
                playbackState = playbackState,
                progressFlow = progress,
                favoriteIds = favorites,
                playlists = playlists
            ) {
                MainScreen(
                    uiState = mainHubState,
                    exploreState = ExploreUiState(),
                    searchHistory = listOf("Tycho FLAC", "Khruangbin"),
                    playbackState = playbackState,
                    favoriteIds = favorites,
                    playlists = playlists,
                    isYoutubeSignedIn = true,
                    hasInstalledExtensions = true,
                    onQueryChanged = {},
                    onSubmitSearch = {},
                    onSelectFilter = {},
                    onSelectSource = {},
                    onDeleteHistoryItem = {},
                    onClearHistory = {},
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
        saveScreenshot("09_horizontal_3segment_active.png")
    }

    @Test
    @Config(sdk = [30], qualifiers = "w915dp-h412dp-land-xhdpi")
    fun capture_10_horizontal_3segment_idle() {
        val tracks = sampleTracks()
        val playlists = samplePlaylists(tracks)
        val idlePlayback = PlaybackState(currentTrack = null, queue = emptyList(), isPlaying = false)
        val progress = MutableStateFlow(PlaybackProgress())
        val favorites = setOf(tracks[0].id)

        val libraryState = LibraryUiState(
            isInitialLibraryReady = true,
            selectedTab = LibraryTab.ALL_LOCAL,
            localTracks = tracks,
            directStreamTracks = HiResStreamCatalog.curatedHiResStations.take(4),
            favoriteTracks = listOf(tracks[0], tracks[2]),
            folders = mapOf("Studio Masters" to listOf(tracks[0], tracks[2]))
        )

        composeTestRule.setContent {
            HorizontalThreeSegmentShell(
                selectedTabIndex = 1,
                playbackState = idlePlayback,
                progressFlow = progress,
                favoriteIds = favorites,
                playlists = playlists
            ) {
                LibraryScreen(
                    uiState = libraryState,
                    playbackState = idlePlayback,
                    favoriteIds = favorites,
                    playlists = playlists,
                    onSelectTab = {},
                    onSelectFolder = {},
                    onScanLocalMedia = {},
                    onImportAudioUri = {},
                    onPlayTrackList = { _, _ -> },
                    onToggleFavorite = {},
                    onPlayNext = {},
                    onAddToQueue = {},
                    onStartRadio = {},
                    onAddTrackToPlaylist = { _, _ -> },
                    onCreatePlaylistAndAdd = { _, _ -> },
                    onClearBanner = {},
                    isYoutubeSignedIn = true,
                    onOpenAccountSheet = {},
                    onOpenAddHiResStream = {},
                    onDeleteDirectStream = {}
                )
            }
        }
        saveScreenshot("10_horizontal_3segment_idle.png")
    }

    @Composable
    private fun HorizontalThreeSegmentShell(
        selectedTabIndex: Int,
        playbackState: PlaybackState,
        progressFlow: MutableStateFlow<PlaybackProgress>,
        favoriteIds: Set<String>,
        playlists: List<Playlist>,
        middleContent: @Composable () -> Unit
    ) {
        SonoraTheme(
            themeMode = ThemeMode.AMOLED,
            themeAccent = ThemeAccent.MONOCHROME,
            glassmorphismEnabled = true
        ) {
            ProvideLiquidGlassMotionLight(isPlaying = playbackState.isPlaying) {
                CompositionLocalProvider(
                    LocalHorizontalSplitMode provides true,
                    LocalAppBottomChromePadding provides 24.dp
                ) {
                    val tokens = LocalSonoraTokens.current
                    val paneShape = RoundedCornerShape(22.dp)
                    val paneBorderColor = if (tokens.glassmorphismEnabled && tokens.isDark) {
                        Color.White.copy(alpha = 0.09f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background)
                            .padding(start = 4.dp, end = 10.dp, top = 6.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        NitroFloatingNavRail(
                            items = sampleNavTabs(),
                            selectedIndex = selectedTabIndex,
                            onSelectIndex = {},
                            modifier = Modifier.fillMaxHeight()
                        )

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(paneShape)
                                .border(width = 1.dp, color = paneBorderColor, shape = paneShape)
                        ) {
                            LiquidGlassMusicAmbientBackground(modifier = Modifier.fillMaxSize())
                            middleContent()
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(paneShape)
                                .border(width = 1.dp, color = paneBorderColor, shape = paneShape)
                        ) {
                            NowPlayingSheet(
                                playbackState = playbackState,
                                playbackProgressFlow = progressFlow,
                                favoriteIds = favoriteIds,
                                playlists = playlists,
                                equalizerState = sampleEqualizerState(),
                                directFloatPcmBypassEq = false,
                                isYoutubeSignedIn = true,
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
                                isPersistentPane = true
                            )
                        }
                    }
                }
            }
        }
    }
}
