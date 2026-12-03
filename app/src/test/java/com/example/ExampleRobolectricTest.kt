package com.example

import android.content.Context
import androidx.media3.common.Player
import androidx.test.core.app.ApplicationProvider
import com.example.data.innertube.GoogleDeviceAccountHelper
import com.example.data.lyrics.LrcParser
import com.example.player.CrossfadeTransitionPolicy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Mixa", appName)
    }

    @Test
    fun `google device account helper builds prefilled youtube music login url`() {
        val url = GoogleDeviceAccountHelper.buildPrefilledLoginUrl("listener@gmail.com")
        assertTrue(url.contains("Email=listener%40gmail.com"))
        assertTrue(url.contains("music.youtube.com"))
    }

    @Test
    fun `crossfade policy controls pauseAtEndOfMediaItems for gapless vs crossfade`() {
        assertFalse(CrossfadeTransitionPolicy.shouldPauseAtEndOfMediaItems(0, Player.REPEAT_MODE_OFF))
        assertFalse(CrossfadeTransitionPolicy.shouldPauseAtEndOfMediaItems(0, Player.REPEAT_MODE_ALL))
        assertTrue(CrossfadeTransitionPolicy.shouldPauseAtEndOfMediaItems(5, Player.REPEAT_MODE_OFF))
        assertTrue(CrossfadeTransitionPolicy.shouldPauseAtEndOfMediaItems(5, Player.REPEAT_MODE_ALL))
        assertFalse(CrossfadeTransitionPolicy.shouldPauseAtEndOfMediaItems(5, Player.REPEAT_MODE_ONE))
    }

    @Test
    fun `crossfade policy computes equal-power volumes and trigger windows`() {
        val start = CrossfadeTransitionPolicy.computeEqualPowerVolumes(0f)
        assertEquals(1f, start.outgoing, 0.001f)
        assertEquals(0f, start.incoming, 0.001f)

        val mid = CrossfadeTransitionPolicy.computeEqualPowerVolumes(0.5f)
        assertEquals(0.7071f, mid.outgoing, 0.01f)
        assertEquals(0.7071f, mid.incoming, 0.01f)

        val end = CrossfadeTransitionPolicy.computeEqualPowerVolumes(1f)
        assertEquals(0f, end.outgoing, 0.001f)
        assertEquals(1f, end.incoming, 0.001f)

        assertTrue(
            CrossfadeTransitionPolicy.shouldPreCueNextDeck(
                remainingMs = 8_000L,
                durationMs = 180_000L,
                crossfadeMs = 5_000L,
                hasNextItem = true,
                isLiveStream = false
            )
        )
        assertFalse(
            CrossfadeTransitionPolicy.shouldStartCrossfade(
                remainingMs = 8_000L,
                durationMs = 180_000L,
                crossfadeMs = 5_000L,
                hasNextItem = true,
                isLiveStream = false
            )
        )
        assertTrue(
            CrossfadeTransitionPolicy.shouldStartCrossfade(
                remainingMs = 4_500L,
                durationMs = 180_000L,
                crossfadeMs = 5_000L,
                hasNextItem = true,
                isLiveStream = false
            )
        )
        assertFalse(
            CrossfadeTransitionPolicy.shouldStartCrossfade(
                remainingMs = 2_000L,
                durationMs = 4_000L,
                crossfadeMs = 5_000L,
                hasNextItem = true,
                isLiveStream = false
            )
        )
    }

    @Test
    fun `lrc parser handles metadata multi timestamps enhanced tokens offset and sync lookup`() {
        val raw = """
            [ti: Midnight Horizon]
            [ar: Mixa Studio]
            [al: Waves]
            [offset:500]
            [00:10.50]First <00:10.90>line here
            [00:20.00][01:05.25]Repeating chorus line
            [00:35.0]Third line
        """.trimIndent()

        val doc = LrcParser.parse(raw, sourceLabel = "Test .lrc")
        assertTrue(doc.isSynced)
        assertEquals("Midnight Horizon", doc.title)
        assertEquals("Mixa Studio", doc.artist)
        assertEquals("Waves", doc.album)
        assertEquals(500L, doc.offsetMs)
        assertEquals(4, doc.lines.size)

        // Offset of 500ms shifts [00:10.50] -> 10_000ms
        assertEquals(10_000L, doc.lines[0].timeMs)
        assertEquals("First line here", doc.lines[0].text)
        assertEquals(19_500L, doc.lines[1].timeMs)
        assertEquals("Repeating chorus line", doc.lines[1].text)
        assertEquals(34_500L, doc.lines[2].timeMs)
        assertEquals("Third line", doc.lines[2].text)
        assertEquals(64_750L, doc.lines[3].timeMs)
        assertEquals("Repeating chorus line", doc.lines[3].text)

        assertEquals(-1, LrcParser.findActiveLineIndex(doc.lines, 5_000L))
        assertEquals(0, LrcParser.findActiveLineIndex(doc.lines, 10_000L))
        assertEquals(0, LrcParser.findActiveLineIndex(doc.lines, 19_499L))
        assertEquals(1, LrcParser.findActiveLineIndex(doc.lines, 25_000L))
        assertEquals(3, LrcParser.findActiveLineIndex(doc.lines, 80_000L))
    }

    @Test
    fun `lrc parser marks plain unsynced lyrics properly`() {
        val plain = LrcParser.parse("Line one\nLine two\nLine three", sourceLabel = "Plain")
        assertFalse(plain.isSynced)
        assertEquals(3, plain.lines.size)
        assertEquals("Line two", plain.lines[1].text)
    }

    @Test
    fun `curated lossless radio catalog contains valid unique stations across hi-res and cd flac`() {
        val stations = com.example.data.streams.HiResStreamCatalog.curatedHiResStations
        assertTrue(stations.size >= 15)
        assertEquals(stations.size, stations.map { it.id }.distinct().size)
        stations.forEach { station ->
            assertEquals(com.example.domain.model.TrackSource.DIRECT_STREAM, station.source)
            assertTrue(station.isLiveStream)
            val uri = station.contentUri.orEmpty()
            assertTrue(
                "Expected http(s) url for ${station.id}",
                uri.startsWith("https://") || uri.startsWith("http://")
            )
            assertTrue(com.example.data.streams.HiResStreamCatalog.isCuratedStation(station.id))
        }
        assertTrue(stations.any { it.isHiRes })
        assertTrue(stations.any { it.isLossless && !it.isHiRes })
    }

    @Test
    fun `playlist computes cross-source counts collage artworks and total duration`() {
        val tracks = listOf(
            com.example.domain.model.Track(
                id = "l1",
                source = com.example.domain.model.TrackSource.LOCAL,
                title = "Local Track",
                artist = "Artist",
                contentUri = "file:///a.flac",
                durationMs = 120_000L
            ),
            com.example.domain.model.Track(
                id = "y1",
                source = com.example.domain.model.TrackSource.YOUTUBE,
                title = "YT Track",
                artist = "Artist",
                artworkUri = "https://img/1.jpg",
                contentUri = "yt",
                durationMs = 180_000L
            ),
            com.example.domain.model.Track(
                id = "e1",
                source = com.example.domain.model.TrackSource.EXTENSION,
                title = "Ext Track",
                artist = "Artist",
                artworkUri = "https://img/2.jpg",
                contentUri = "ext"
            ),
            com.example.domain.model.Track(
                id = "r1",
                source = com.example.domain.model.TrackSource.DIRECT_STREAM,
                title = "Radio",
                artist = "Station",
                contentUri = "https://stream.radioparadise.com/flacm",
                isLiveStream = true
            )
        )
        val playlist = com.example.domain.model.Playlist(id = 1L, name = "Hybrid", tracks = tracks)
        assertEquals(4, playlist.trackCount)
        assertEquals(1, playlist.localCount)
        assertEquals(1, playlist.youtubeCount)
        assertEquals(1, playlist.extensionCount)
        assertEquals(1, playlist.radioCount)
        assertEquals(2, playlist.collageArtworkUris.size)
        assertEquals(300_000L, playlist.totalDurationMs)
    }

    @Test
    fun `cacheTracksMetadata and play mix preserve all multi-platform tracks in mix test playlist`() = kotlinx.coroutines.test.runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(
            context,
            com.example.data.local.db.SonoraDatabase::class.java
        ).allowMainThreadQueries().build()

        try {
            val repo = com.example.data.repository.MusicRepository(
                dao = db.sonoraDao(),
                localScanner = com.example.data.local.LocalMediaScanner(context),
                innerTubeClient = com.example.data.innertube.InnerTubeClient(),
                settingsPreferences = com.example.data.local.SettingsPreferences(context)
            )

            val extVariants = listOf(
                com.example.domain.model.StreamVariant(
                    id = "qobuz_flac",
                    label = "FLAC 24-Bit",
                    url = "https://cdn.example.com/audio.flac?exp=999",
                    codecLabel = "FLAC",
                    sampleRateHz = 96_000,
                    bitDepth = 24,
                    tier = com.example.domain.model.AudioQualityTier.HI_RES_LOSSLESS
                )
            )
            val tracks = listOf(
                com.example.domain.model.Track(
                    id = "local_1",
                    source = com.example.domain.model.TrackSource.LOCAL,
                    title = "Local Lossless",
                    artist = "Artist A",
                    contentUri = "file:///music/a.flac",
                    durationMs = 180_000L
                ),
                com.example.domain.model.Track(
                    id = "yt_abc123",
                    source = com.example.domain.model.TrackSource.YOUTUBE,
                    title = "YouTube Track",
                    artist = "Artist B",
                    videoId = "abc123",
                    artworkUri = "https://i.ytimg.com/vi/abc123/hqdefault.jpg",
                    durationMs = 210_000L
                ),
                com.example.domain.model.Track(
                    id = "ext_apple-music_am_42",
                    source = com.example.domain.model.TrackSource.EXTENSION,
                    title = "Apple Cross-Match Track",
                    artist = "Artist C",
                    contentUri = com.example.domain.model.Track.buildExtensionVirtualUri(
                        extensionId = "apple-music",
                        providerTrackId = "am_42",
                        isrc = "USRC12345678",
                        title = "Apple Cross-Match Track",
                        artist = "Artist C"
                    ),
                    variants = extVariants,
                    activeVariantId = "qobuz_flac",
                    extensionId = "apple-music",
                    providerTrackId = "am_42",
                    isrc = "USRC12345678",
                    isMetadataOnly = true,
                    sourceLabel = "apple-music",
                    durationMs = 195_000L
                ),
                com.example.domain.model.Track(
                    id = "stream_radio_rp",
                    source = com.example.domain.model.TrackSource.DIRECT_STREAM,
                    title = "Radio Paradise FLAC",
                    artist = "Live Stream",
                    contentUri = "https://stream.radioparadise.com/flacm",
                    isLiveStream = true
                )
            )

            val playlistId = repo.createPlaylist("mix test", "Multi-platform test mix", tracks)
            val resolvedForPlayback = tracks.map { track ->
                com.example.data.streams.StreamQualityResolver.applyPolicyToTrack(
                    track = track,
                    isUnmeteredWifi = true,
                    preference = com.example.domain.model.PreferredStreamQuality.AUTO_BEST
                )
            }

            // Simulate Play Mix + playing + favoriting + adding subset to second playlist
            repo.cacheTracksMetadata(resolvedForPlayback)
            resolvedForPlayback.forEach { repo.recordTrackPlayed(it) }
            repo.toggleFavorite(resolvedForPlayback[2])
            val secondId = repo.createPlaylist("mix backup", initialTracks = listOf(resolvedForPlayback[1], resolvedForPlayback[2]))

            val loadedMixTest = repo.observePlaylist(playlistId).first()
            assertEquals(4, loadedMixTest?.tracks?.size)
            assertEquals(listOf("local_1", "yt_abc123", "ext_apple-music_am_42", "stream_radio_rp"), loadedMixTest?.tracks?.map { it.id })
            assertTrue(loadedMixTest?.tracks?.get(2)?.contentUri?.startsWith("sonora://ext/") == true)
            assertEquals("USRC12345678", loadedMixTest?.tracks?.get(2)?.isrc)

            val loadedBackup = repo.observePlaylist(secondId).first()
            assertEquals(2, loadedBackup?.tracks?.size)
        } finally {
            db.close()
        }
    }

    @Test
    fun `extension tracks always route through virtual uri and roundtrip through MediaItem`() {
        val extTrack = com.example.domain.model.Track(
            id = "ext_qobuz_99",
            source = com.example.domain.model.TrackSource.EXTENSION,
            title = "Lossless Cut",
            artist = "Studio Band",
            artworkUri = "https://img.example.com/art.jpg",
            contentUri = com.example.domain.model.Track.buildExtensionVirtualUri(
                extensionId = "qobuz",
                providerTrackId = "99",
                isrc = "GB1234567890",
                title = "Lossless Cut",
                artist = "Studio Band"
            ),
            variants = listOf(
                com.example.domain.model.StreamVariant(
                    id = "flac_hi_res",
                    label = "FLAC 24-Bit",
                    url = "https://cdn.qobuz.example/99.flac",
                    codecLabel = "FLAC",
                    headers = mapOf("Authorization" to "Bearer secret")
                )
            ),
            activeVariantId = "flac_hi_res",
            extensionId = "qobuz",
            providerTrackId = "99",
            isrc = "GB1234567890",
            isMetadataOnly = false,
            sourceLabel = "Qobuz"
        )

        assertTrue(extTrack.playbackUriString.startsWith("sonora://ext/qobuz/99"))
        assertTrue(extTrack.playbackUriString.contains("variant=flac_hi_res"))

        val roundtripped = com.example.domain.model.Track.fromMediaItem(extTrack.toMediaItem())
        assertEquals(extTrack.id, roundtripped?.id)
        assertEquals(extTrack.source, roundtripped?.source)
        assertEquals("qobuz", roundtripped?.extensionId)
        assertEquals("99", roundtripped?.providerTrackId)
        assertEquals("GB1234567890", roundtripped?.isrc)
        assertEquals("flac_hi_res", roundtripped?.activeVariantId)
    }

    @Test
    fun `stream error handler redirects to HLS and retries extension and direct stream tracks`() {
        val handler = com.example.player.StreamErrorHandler(
            innerTubeClient = com.example.data.innertube.InnerTubeClient()
        )
        val extTrack = com.example.domain.model.Track(
            id = "ext_apple_1",
            source = com.example.domain.model.TrackSource.EXTENSION,
            title = "Cross-Matched Song",
            artist = "Artist",
            extensionId = "apple-music",
            providerTrackId = "1",
            isMetadataOnly = true
        )

        val hlsDecision = handler.evaluateAndPlanRecovery(
            track = extTrack,
            error = com.example.player.HlsStreamRedirectException(
                hlsUrl = "https://manifest.googlevideo.com/api/manifest/hls_playlist/index.m3u8",
                headers = mapOf("User-Agent" to "TestAgent"),
                fallbackVideoId = "dQw4w9WgXcQ"
            ),
            defaultPreferOpus = true,
            isYoutubeSignedIn = false,
            autoSkipBrokenTracks = false,
            hasNextTrack = true
        )
        assertTrue(hlsDecision is com.example.player.RecoveryDecision.SwitchToHlsManifest)

        val retry1 = handler.evaluateAndPlanRecovery(
            track = extTrack,
            error = java.io.IOException("Temporary timeout"),
            defaultPreferOpus = true,
            isYoutubeSignedIn = false,
            autoSkipBrokenTracks = false,
            hasNextTrack = true
        )
        assertTrue(retry1 is com.example.player.RecoveryDecision.RetryStream)

        val directTrack = com.example.domain.model.Track(
            id = "stream_1",
            source = com.example.domain.model.TrackSource.DIRECT_STREAM,
            title = "Radio FLAC",
            artist = "Station",
            contentUri = "https://stream.radioparadise.com/flacm",
            isLiveStream = true
        )
        val directRetry = handler.evaluateAndPlanRecovery(
            track = directTrack,
            error = java.io.IOException("Socket reset"),
            defaultPreferOpus = true,
            isYoutubeSignedIn = false,
            autoSkipBrokenTracks = false,
            hasNextTrack = true
        )
        assertTrue(directRetry is com.example.player.RecoveryDecision.RetryStream)
    }

    @Test
    fun `semantic theme palettes expose exact surface accent text and border tokens`() {
        val oled = com.example.domain.model.ThemeAccent.OLED_AMBER.semanticPalette!!
        assertTrue(com.example.domain.model.ThemeAccent.OLED_AMBER.isSemanticPreset)
        assertTrue(oled.isDark)
        assertEquals(0xFF000000L, oled.backgroundHex)
        assertEquals(0xFF111215L, oled.surfaceHex)
        assertEquals(0xFFFF9500L, oled.primaryHex)
        assertEquals(0xFF38BDF8L, oled.secondaryHex)
        assertEquals(0xFFF8FAFCL, oled.primaryTextHex)
        assertEquals(0xFF64748BL, oled.mutedTextHex)
        assertEquals(0xFF1E293BL, oled.borderHex)
        assertEquals(com.example.domain.model.ThemeMode.AMOLED, oled.recommendedMode)

        val paper = com.example.domain.model.ThemeAccent.PAPER_INK.semanticPalette!!
        assertFalse(paper.isDark)
        assertEquals(0xFFF7F5F0L, paper.backgroundHex)
        assertEquals(0xFFFFFFFFL, paper.surfaceHex)
        assertEquals(0xFFE11D48L, paper.primaryHex)
        assertEquals(0xFF0F172AL, paper.secondaryHex)
        assertEquals(0xFF18181BL, paper.primaryTextHex)
        assertEquals(0xFF52525BL, paper.mutedTextHex)
        assertEquals(0xFFE4E4E7L, paper.borderHex)
        assertEquals(com.example.domain.model.ThemeMode.LIGHT, paper.recommendedMode)

        val cyber = com.example.domain.model.ThemeAccent.CYBER_SLATE.semanticPalette!!
        assertTrue(cyber.isDark)
        assertEquals(0xFF0B0E14L, cyber.backgroundHex)
        assertEquals(0xFF151A23L, cyber.surfaceHex)
        assertEquals(0xFF10B981L, cyber.primaryHex)
        assertEquals(0xFF818CF8L, cyber.secondaryHex)
        assertEquals(0xFFE2E8F0L, cyber.primaryTextHex)
        assertEquals(0xFF94A3B8L, cyber.mutedTextHex)
        assertEquals(0xFF232A38L, cyber.borderHex)
        assertEquals(com.example.domain.model.ThemeMode.DARK, cyber.recommendedMode)

        val sunset = com.example.domain.model.ThemeAccent.SUNSET_GLASS.semanticPalette!!
        assertTrue(sunset.isDark)
        assertEquals(0xFF13091FL, sunset.backgroundHex)
        assertEquals(0xFF21182DL, sunset.surfaceHex)
        assertEquals(0xFFF43F5EL, sunset.primaryHex)
        assertEquals(0xFFF59E0BL, sunset.secondaryHex)
        assertEquals(0xFFFFFFFFL, sunset.primaryTextHex)
        assertEquals(0xFFCBD5E1L, sunset.mutedTextHex)
        assertEquals(0x1FFFFFFFL, sunset.borderHex)
        assertEquals(com.example.domain.model.ThemeMode.DARK, sunset.recommendedMode)
    }

    @Test
    fun `playlist picker platforms include native library radio youtube and sflx extensions`() {
        val defaultState = com.example.ui.PlaylistPickerUiState()
        assertEquals(
            listOf("all_library", "local", "radio", "youtube_music"),
            defaultState.availablePlatforms.map { it.id }
        )
        assertEquals(com.example.ui.PlaylistPickerPlatform.AllLibrary, defaultState.selectedPlatform)

        val appleExt = com.example.ui.PlaylistPickerPlatform.Extension(
            extensionId = "apple-music",
            name = "Apple Music",
            isMetadataOnly = true
        )
        val qobuzExt = com.example.ui.PlaylistPickerPlatform.Extension(
            extensionId = "qobuz",
            name = "Qobuz Hi-Res",
            isMetadataOnly = false
        )
        assertEquals("ISRC", appleExt.badgeLabel)
        assertEquals("Direct", qobuzExt.badgeLabel)
        assertEquals("Apple Music", appleExt.displayName)
        assertEquals("qobuz", qobuzExt.id)
    }

    @Test
    fun `mornye extension runtime host matching and hmacSHA1 byte array match spotify and amazon specs`() {
        val allowed = setOf(
            "https://open.spotify.com/*",
            "*.spotify.com",
            "https://na.mesk.skill.music.a2z.com/api/*",
            "*.amazon.com"
        )
        assertTrue(com.example.data.extensions.QuickJsExtensionRuntime.isHostAllowed("open.spotify.com", allowed))
        assertTrue(com.example.data.extensions.QuickJsExtensionRuntime.isHostAllowed("api-partner.spotify.com", allowed))
        assertTrue(com.example.data.extensions.QuickJsExtensionRuntime.isHostAllowed("na.mesk.skill.music.a2z.com", allowed))
        assertTrue(com.example.data.extensions.QuickJsExtensionRuntime.isHostAllowed("music.amazon.com", allowed))
        assertFalse(com.example.data.extensions.QuickJsExtensionRuntime.isHostAllowed("evil.example.com", allowed))
        assertTrue(com.example.data.extensions.QuickJsExtensionRuntime.isHostAllowed("any.host.org", setOf("*")))

        // RFC 4226 Appendix D test vector: HMAC-SHA1("12345678901234567890", 0x0000000000000000)
        val keyBytes = com.example.data.extensions.QuickJsExtensionRuntime.decodeBytesArg("12345678901234567890")
        val msgBytes = com.example.data.extensions.QuickJsExtensionRuntime.decodeBytesArg("[0,0,0,0,0,0,0,0]")
        val hmac = com.example.data.extensions.QuickJsExtensionRuntime.computeHmacBytes("SHA1", keyBytes, msgBytes)
        assertEquals(20, hmac.size)
        val hex = hmac.joinToString("") { "%02x".format(it) }
        assertEquals("cc93cf18508d94934c64b65d8ba7667fb7cde4b0", hex)
    }

    @Test
    fun `mornye extension parser handles spotify web and amazon music manifests and nested search payloads`() {
        val spotifyManifest = com.example.data.extensions.ExtensionManifestParser.parseManifest(
            """
            {
              "id": "spotify-web",
              "name": "spotify-web",
              "displayName": "Spotify Web",
              "version": "1.2.0",
              "type": ["metadata_provider"],
              "permissions": {
                "network": ["open.spotify.com", "*.spotify.com"],
                "storage": true
              }
            }
            """.trimIndent()
        )
        assertEquals("Spotify Web", spotifyManifest.name)
        assertTrue(spotifyManifest.isMetadataOnly)
        assertTrue("open.spotify.com" in spotifyManifest.allowedHosts)
        assertTrue("*.spotify.com" in spotifyManifest.allowedHosts)

        val spotifyExt = com.example.domain.model.InstalledExtension(
            id = "spotify-web",
            name = "Spotify Web",
            version = "1.2.0",
            registryUrl = null,
            manifest = spotifyManifest,
            isEnabled = true,
            installedAt = 0L,
            sha256 = null,
            localDirPath = ""
        )
        val spotifyPayload = """
            {
              "tracks": {
                "items": [
                  {
                    "id": "4cOdK2wGLETKBW3PvgPWqT",
                    "uri": "spotify:track:4cOdK2wGLETKBW3PvgPWqT",
                    "name": "Starboy",
                    "artists": [{"name": "The Weeknd"}, {"name": "Daft Punk"}],
                    "album": {
                      "name": "Starboy",
                      "images": [{"url": "https://i.scdn.co/image/starboy.jpg"}]
                    },
                    "duration_ms": 230453,
                    "external_ids": {"isrc": "USUG11600976"}
                  }
                ]
              }
            }
        """.trimIndent()
        val spTracks = com.example.data.extensions.ExtensionManifestParser.parseTracksFromJsResult(spotifyPayload, spotifyExt)
        assertEquals(1, spTracks.size)
        assertEquals("Starboy", spTracks[0].title)
        assertEquals("The Weeknd, Daft Punk", spTracks[0].artist)
        assertEquals("Starboy", spTracks[0].album)
        assertEquals("https://i.scdn.co/image/starboy.jpg", spTracks[0].artworkUri)
        assertEquals("USUG11600976", spTracks[0].isrc)
        assertEquals(230453L, spTracks[0].durationMs)

        val amazonManifest = com.example.data.extensions.ExtensionManifestParser.parseManifest(
            """
            {
              "id": "amazon",
              "displayName": "Amazon Music",
              "version": "2.0.0",
              "type": ["metadata_provider", "download_provider"],
              "permissions": {
                "network": { "domains": ["music.amazon.com", "*.a2z.com"] }
              }
            }
            """.trimIndent()
        )
        assertFalse(amazonManifest.isMetadataOnly)
        assertTrue("music.amazon.com" in amazonManifest.allowedHosts)
        assertTrue("*.a2z.com" in amazonManifest.allowedHosts)

        val amazonExt = com.example.domain.model.InstalledExtension(
            id = "amazon",
            name = "Amazon Music",
            version = "2.0.0",
            registryUrl = null,
            manifest = amazonManifest,
            isEnabled = true,
            installedAt = 0L,
            sha256 = null,
            localDirPath = ""
        )
        val amazonPayload = """
            {
              "results": [
                {
                  "asin": "B08N5WRWNW",
                  "name": "Blinding Lights",
                  "artists": "The Weeknd",
                  "album_name": "After Hours",
                  "duration_sec": 200,
                  "images": "https://m.media-amazon.com/images/I/cover.jpg",
                  "isrc": "USUG11904206"
                }
              ]
            }
        """.trimIndent()
        val amzTracks = com.example.data.extensions.ExtensionManifestParser.parseTracksFromJsResult(amazonPayload, amazonExt)
        assertEquals(1, amzTracks.size)
        assertEquals("ext_amazon_B08N5WRWNW", amzTracks[0].id)
        assertEquals("Blinding Lights", amzTracks[0].title)
        assertEquals("The Weeknd", amzTracks[0].artist)
        assertEquals("After Hours", amzTracks[0].album)
        assertEquals(200_000L, amzTracks[0].durationMs)
        assertEquals("https://m.media-amazon.com/images/I/cover.jpg", amzTracks[0].artworkUri)
    }

    @Test
    fun `extension http helper preserves exact content type and strips transport headers`() {
        val body = com.example.data.extensions.QuickJsExtensionRuntime.buildExactRequestBody(
            """{"client_data":{"client_id":"abc"}}""",
            "application/json"
        )
        // Must NOT contain `; charset=utf-8` (Spotify clienttoken rejects charset suffix with HTTP 400)
        assertEquals("application/json", body.contentType()?.toString())

        assertTrue(com.example.data.extensions.QuickJsExtensionRuntime.shouldStripCallerHeader("Accept-Encoding"))
        assertTrue(com.example.data.extensions.QuickJsExtensionRuntime.shouldStripCallerHeader("accept-encoding"))
        assertTrue(com.example.data.extensions.QuickJsExtensionRuntime.shouldStripCallerHeader("Content-Length"))
        assertTrue(com.example.data.extensions.QuickJsExtensionRuntime.shouldStripCallerHeader("Host"))
        assertFalse(com.example.data.extensions.QuickJsExtensionRuntime.shouldStripCallerHeader("x-tidal-token"))
        assertFalse(com.example.data.extensions.QuickJsExtensionRuntime.shouldStripCallerHeader("Authorization"))
    }

    @Test
    fun `quickjs warm session reuses initialized VM state and resets after eviction`() = kotlinx.coroutines.test.runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val runtime = com.example.data.extensions.QuickJsExtensionRuntime(
            okHttpClient = okhttp3.OkHttpClient(),
            secretsStore = com.example.data.extensions.ExtensionSecretsStore(context)
        )
        val manifest = com.example.data.extensions.ExtensionManifestParser.parseManifest(
            """
            {
              "id": "warm-test-ext",
              "name": "Warm Test Ext",
              "version": "1.0.0",
              "description": "Warm session test",
              "author": "Test",
              "entry": "main.js",
              "capabilities": ["search"]
            }
            """.trimIndent()
        )
        val ext = com.example.domain.model.InstalledExtension(
            id = "warm-test-ext",
            name = "Warm Test Ext",
            version = "1.0.0",
            registryUrl = null,
            manifest = manifest,
            isEnabled = true,
            installedAt = 0L,
            sha256 = null,
            localDirPath = ""
        )
        // Intentionally declares `const config` to also verify zero top-level lexical collision
        val script = """
            const config = { mode: "warm" };
            let initCount = 0;
            let callCount = 0;
            registerExtension({
                initialize() { initCount += 1; },
                searchTracks(q) {
                    callCount += 1;
                    return { initCount, callCount, q, mode: config.mode };
                }
            });
        """.trimIndent()

        try {
            val first = org.json.JSONObject(
                runtime.invokeHook(ext, script, listOf("searchTracks"), """["hello"]""")
            )
            assertEquals(1, first.getInt("initCount"))
            assertEquals(1, first.getInt("callCount"))
            assertEquals("hello", first.getString("q"))

            val second = org.json.JSONObject(
                runtime.invokeHook(ext, script, listOf("searchTracks"), """["world"]""")
            )
            // Warm VM must NOT re-run initialize() and must keep in-memory state (callCount == 2)
            assertEquals(1, second.getInt("initCount"))
            assertEquals(2, second.getInt("callCount"))
            assertEquals("world", second.getString("q"))

            // Evicting must tear down the warm VM so the next call starts fresh
            runtime.evictExtension("warm-test-ext")
            val afterEvict = org.json.JSONObject(
                runtime.invokeHook(ext, script, listOf("searchTracks"), """["fresh"]""")
            )
            assertEquals(1, afterEvict.getInt("initCount"))
            assertEquals(1, afterEvict.getInt("callCount"))
            assertEquals("fresh", afterEvict.getString("q"))
        } finally {
            runtime.evictAll()
        }
    }
}
