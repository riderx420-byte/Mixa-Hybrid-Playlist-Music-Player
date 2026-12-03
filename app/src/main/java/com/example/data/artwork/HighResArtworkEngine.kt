package com.example.data.artwork

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import coil.intercept.Interceptor
import coil.request.ErrorResult
import coil.request.ImageResult
import com.example.domain.model.Track
import com.example.domain.model.TrackSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.Locale

/**
 * Pure, synchronous CDN URL rewriter that upgrades low-resolution album artwork URLs from
 * YouTube Music, Google CDN, Apple Music/iTunes, Deezer, Qobuz, Tidal, Spotify, SoundCloud,
 * Last.fm, and Bandcamp to native high-resolution (1000px–1400px) variants, returning an
 * ordered fallback chain so missing high-res variants gracefully step down without broken covers.
 */
object ArtworkUrlUpgrader {

    private val googleWhRegex = Regex("""=w\d+-h\d+[^\s&]*""")
    private val googleSizeRegex = Regex("""=s\d+[^\s&]*""")
    private val ytImgRegex = Regex(
        """^(https?://(?:i\d*|img)\.(?:ytimg|youtube)\.com/vi(?:_webp)?/[^/]+/)(?:default|mqdefault|hqdefault|sddefault|hq720|maxresdefault)\.(jpg|webp)(\?.*)?$""",
        RegexOption.IGNORE_CASE
    )
    private val mzStaticRegex = Regex("""/\d+x\d+(?:bb|sr|cc|bf)?(?:-\d+)?\.(jpg|jpeg|png|webp)(\?.*)?$""", RegexOption.IGNORE_CASE)
    private val mzStaticTemplateRegex = Regex("""/\{w\}x\{h\}(?:bb|sr|cc)?\.(jpg|jpeg|png|webp)(\?.*)?$""", RegexOption.IGNORE_CASE)
    private val deezerRegex = Regex("""/\d+x\d+-\d+-\d+-\d+-\d+\.jpg(\?.*)?$""", RegexOption.IGNORE_CASE)
    private val qobuzRegex = Regex("""_(?:50|150|230|300|600)\.jpg(\?.*)?$""", RegexOption.IGNORE_CASE)
    private val tidalRegex = Regex("""/\d+x\d+\.jpg(\?.*)?$""", RegexOption.IGNORE_CASE)
    private val spotifyRegex = Regex("""ab67616d0000(?:4851|1e02)""", RegexOption.IGNORE_CASE)
    private val soundcloudRegex = Regex("""-(?:mini|tiny|small|badge|t67x67|large|t200x200|t300x300)\.(jpg|jpeg|png)""", RegexOption.IGNORE_CASE)
    private val lastFmRegex = Regex("""/i/u/(?:34s|64s|174s|300x300)/""", RegexOption.IGNORE_CASE)
    private val bandcampRegex = Regex("""_(?:2|3|4|5|7|8|9|16)\.(jpg|jpeg|png)(\?.*)?$""", RegexOption.IGNORE_CASE)

    /**
     * Returns the single best (highest-res) URL immediately for storage/parsing.
     */
    fun bestUrl(rawUrl: String?): String? {
        val trimmed = rawUrl?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val normalized = if (trimmed.startsWith("//")) "https:$trimmed" else trimmed
        return upgradeCandidates(normalized).firstOrNull() ?: normalized
    }

    /**
     * Returns an ordered, deduplicated list of artwork URLs from highest resolution down to the
     * original URL as final guaranteed fallback.
     */
    fun upgradeCandidates(rawUrl: String): List<String> {
        val normalized = if (rawUrl.startsWith("//")) "https:$rawUrl" else rawUrl.trim()
        if (!normalized.startsWith("http://") && !normalized.startsWith("https://")) {
            return listOf(normalized)
        }

        val lower = normalized.lowercase(Locale.US)
        val candidates = LinkedHashSet<String>()

        when {
            // Google / YouTube Music CDN (lh3.googleusercontent.com, yt3.ggpht.com, etc.)
            "googleusercontent.com" in lower || "ggpht.com" in lower -> {
                when {
                    googleWhRegex.containsMatchIn(normalized) -> {
                        candidates += googleWhRegex.replace(normalized, "=w1200-h1200-l95-rj")
                        candidates += googleWhRegex.replace(normalized, "=w800-h800-l90-rj")
                    }
                    googleSizeRegex.containsMatchIn(normalized) -> {
                        candidates += googleSizeRegex.replace(normalized, "=s1200")
                        candidates += googleSizeRegex.replace(normalized, "=s800")
                    }
                }
            }

            // YouTube Video Thumbnails (i.ytimg.com)
            "ytimg.com" in lower || "img.youtube.com" in lower -> {
                val match = ytImgRegex.find(normalized)
                if (match != null) {
                    val prefix = match.groupValues[1].replace("/vi_webp/", "/vi/")
                    candidates += "${prefix}maxresdefault.jpg"
                    candidates += "${prefix}sddefault.jpg"
                    candidates += "${prefix}hqdefault.jpg"
                }
            }

            // Apple Music / iTunes CDN
            "mzstatic.com" in lower -> {
                if (mzStaticRegex.containsMatchIn(normalized)) {
                    candidates += mzStaticRegex.replace(normalized, "/1200x1200bb.jpg")
                    candidates += mzStaticRegex.replace(normalized, "/600x600bb.jpg")
                } else if (mzStaticTemplateRegex.containsMatchIn(normalized)) {
                    candidates += mzStaticTemplateRegex.replace(normalized, "/1200x1200bb.jpg")
                }
            }

            // Deezer CDN
            "dzcdn.net" in lower -> {
                if (deezerRegex.containsMatchIn(normalized)) {
                    candidates += deezerRegex.replace(normalized, "/1000x1000-000000-80-0-0.jpg")
                    candidates += deezerRegex.replace(normalized, "/500x500-000000-80-0-0.jpg")
                }
            }

            // Qobuz CDN
            "qobuz.com" in lower -> {
                if (qobuzRegex.containsMatchIn(normalized)) {
                    candidates += qobuzRegex.replace(normalized, "_max.jpg")
                    candidates += qobuzRegex.replace(normalized, "_600.jpg")
                }
            }

            // Tidal CDN
            "resources.tidal.com" in lower -> {
                if (tidalRegex.containsMatchIn(normalized)) {
                    candidates += tidalRegex.replace(normalized, "/1280x1280.jpg")
                    candidates += tidalRegex.replace(normalized, "/640x640.jpg")
                }
            }

            // Spotify CDN
            "scdn.co" in lower -> {
                if (spotifyRegex.containsMatchIn(normalized)) {
                    candidates += spotifyRegex.replace(normalized, "ab67616d0000b273")
                }
            }

            // SoundCloud CDN
            "sndcdn.com" in lower -> {
                if (soundcloudRegex.containsMatchIn(normalized)) {
                    candidates += soundcloudRegex.replace(normalized, "-t500x500.$1")
                }
            }

            // Last.fm CDN
            "lastfm.freetls.fastly.net" in lower -> {
                if (lastFmRegex.containsMatchIn(normalized)) {
                    candidates += lastFmRegex.replace(normalized, "/i/u/770x0/")
                }
            }

            // Bandcamp CDN
            "bcbits.com" in lower -> {
                if (bandcampRegex.containsMatchIn(normalized)) {
                    candidates += bandcampRegex.replace(normalized, "_10.$1")
                }
            }
        }

        // Always keep original URL last as a guaranteed fallback
        candidates += normalized
        return candidates.toList()
    }

    /**
     * Returns true if the URL is likely low-resolution, letterboxed (16:9 ytimg), or Android's
     * downscaled MediaStore albumart thumbnail — meaning a high-res online/embedded upgrade is worthwhile.
     */
    fun needsHighResUpgrade(artworkUri: String?): Boolean {
        if (artworkUri.isNullOrBlank()) return true
        val lower = artworkUri.lowercase(Locale.US)
        if (lower.startsWith("content://media/external/audio/albumart")) return true
        if ("ytimg.com" in lower || "img.youtube.com" in lower) return true
        if ("=w60-" in lower || "=w120-" in lower || "=w226-" in lower || "=s120" in lower) return true
        return false
    }
}

/**
 * Global Coil Interceptor that transparently upgrades every HTTP(S) artwork URL to its highest
 * resolution CDN variant and automatically steps down the fallback chain on 404/network failure
 * (caching failed high-res URLs so retries never repeat).
 */
class HighResArtworkCoilInterceptor : Interceptor {
    private val failedHighResUrls = LruCache<String, Boolean>(512)

    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val rawData = chain.request.data as? String ?: return chain.proceed(chain.request)
        if (!rawData.startsWith("http://") && !rawData.startsWith("https://")) {
            return chain.proceed(chain.request)
        }

        val candidates = ArtworkUrlUpgrader.upgradeCandidates(rawData)
            .filter { failedHighResUrls.get(it) != true }
            .ifEmpty { listOf(rawData) }

        var lastResult: ImageResult? = null
        for (candidate in candidates) {
            val req = if (candidate == rawData) {
                chain.request
            } else {
                chain.request.newBuilder().data(candidate).build()
            }
            val result = chain.proceed(req)
            if (result !is ErrorResult) {
                return result
            }
            if (candidate != rawData) {
                failedHighResUrls.put(candidate, true)
            }
            lastResult = result
        }
        return lastResult ?: chain.proceed(chain.request)
    }
}

/**
 * Resolves full-resolution (1000px–1400px) album art for tracks when embedded/CDN art is missing
 * or low-resolution:
 * 1. Local audio files: extracts native embedded cover art directly from FLAC/MP3/M4A/OGG tags
 *    via `MediaMetadataRetriever` into disk cache (bypassing Android MediaStore's blurry thumbnail).
 * 2. Online HD artwork lookup (free, zero API key): queries iTunes Search API (upgraded to
 *    `1200x1200bb.jpg`) with MusicBrainz + Cover Art Archive (`front-1200`) fallback.
 */
class HighResArtworkResolver(
    private val context: Context,
    private val okHttpClient: OkHttpClient
) {
    private val cacheDir: File by lazy {
        File(context.cacheDir, "highres_artwork").apply { mkdirs() }
    }
    private val lookupMemoryCache = LruCache<String, String>(256)
    private val negativeCache = LruCache<String, Boolean>(256)

    /**
     * Extracts embedded artwork directly from a local audio URI and caches it if present.
     * Returns a `file://` URI and pixel max dimension, or null if none embedded.
     */
    suspend fun extractEmbeddedArtwork(audioUriString: String): Pair<String, Int>? = withContext(Dispatchers.IO) {
        val uri = runCatching { Uri.parse(audioUriString) }.getOrNull() ?: return@withContext null
        val fileHash = sha256Short(audioUriString)
        val cachedFile = File(cacheDir, "emb_$fileHash.jpg")
        if (cachedFile.exists() && cachedFile.length() > 1024L) {
            val maxDim = measureImageMaxDim(cachedFile.absolutePath)
            if (maxDim > 0) return@withContext Uri.fromFile(cachedFile).toString() to maxDim
        }

        val retriever = MediaMetadataRetriever()
        val bytes = try {
            retriever.setDataSource(context, uri)
            retriever.embeddedPicture
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }

        if (bytes == null || bytes.size < 512) return@withContext null

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
        if (maxDim <= 0) return@withContext null

        runCatching {
            cachedFile.writeBytes(bytes)
            Uri.fromFile(cachedFile).toString() to maxDim
        }.getOrNull()
    }

    /**
     * Resolves the highest-resolution artwork URI available for [track]:
     * - Direct streams (live radio stations) keep their station branding untouched.
     * - CDN URLs are upgraded immediately via [ArtworkUrlUpgrader].
     * - Local tracks extract full native embedded tag cover art first; if missing or < 500px,
     *   falls back to 1200×1200 online lookup.
     * - YouTube / extension tracks with missing art or letterboxed `ytimg` video thumbnails
     *   fetch crisp 1200×1200 square album covers via iTunes Search / Cover Art Archive.
     */
    suspend fun resolveHighResArtwork(track: Track): String? = withContext(Dispatchers.IO) {
        if (track.source == TrackSource.DIRECT_STREAM || track.isLiveStream) {
            return@withContext ArtworkUrlUpgrader.bestUrl(track.artworkUri)
        }

        val currentUri = track.artworkUri?.trim()

        // 1. Immediate CDN upgrade if URL already comes from a high-res square music CDN
        if (!currentUri.isNullOrBlank() &&
            (currentUri.startsWith("http://") || currentUri.startsWith("https://")) &&
            !ArtworkUrlUpgrader.needsHighResUpgrade(currentUri)
        ) {
            val upgraded = ArtworkUrlUpgrader.bestUrl(currentUri)
            return@withContext if (upgraded != currentUri) upgraded else null
        }

        // 2. For local files, inspect native embedded cover art first (often 1000x1000+ in FLAC/MP3)
        var bestLocalEmbedded: Pair<String, Int>? = null
        val localContentUri = track.contentUri
        if (track.source == TrackSource.LOCAL && !localContentUri.isNullOrBlank()) {
            bestLocalEmbedded = extractEmbeddedArtwork(localContentUri)
            val embedded = bestLocalEmbedded
            if (embedded != null && embedded.second >= 500) {
                return@withContext if (embedded.first != currentUri) embedded.first else null
            }
        }

        // 3. Online 1200x1200 square album art lookup (iTunes Search -> Cover Art Archive)
        val onlineHd = fetchOnlineHighResArtwork(
            title = track.title,
            artist = track.artist,
            album = track.album
        )
        if (!onlineHd.isNullOrBlank()) {
            return@withContext if (onlineHd != currentUri) onlineHd else null
        }

        // 4. Fallback to embedded local picture (even if < 500px) or CDN upgraded URL
        val embeddedFallback = bestLocalEmbedded?.first
        if (!embeddedFallback.isNullOrBlank() && embeddedFallback != currentUri) {
            return@withContext embeddedFallback
        }

        val upgradedFallback = ArtworkUrlUpgrader.bestUrl(currentUri)
        return@withContext if (upgradedFallback != null && upgradedFallback != currentUri) upgradedFallback else null
    }

    /**
     * Searches free high-res album art APIs (iTunes Search 1200x1200 + Cover Art Archive 1200px)
     * without requiring any API key.
     */
    suspend fun fetchOnlineHighResArtwork(
        title: String,
        artist: String,
        album: String = ""
    ): String? = withContext(Dispatchers.IO) {
        val cleanTitle = cleanQuerySegment(title)
        val cleanArtist = cleanQuerySegment(artist)
            .takeIf { it.isNotBlank() && !it.equals("Unknown Artist", ignoreCase = true) && !it.equals("Local File", ignoreCase = true) }
            .orEmpty()
        val cleanAlbum = cleanQuerySegment(album)

        if (cleanTitle.isBlank() && cleanAlbum.isBlank()) return@withContext null

        val cacheKey = "${cleanArtist.lowercase(Locale.US)}|${cleanTitle.lowercase(Locale.US)}|${cleanAlbum.lowercase(Locale.US)}"
        lookupMemoryCache.get(cacheKey)?.let { return@withContext it }
        if (negativeCache.get(cacheKey) == true) return@withContext null

        val itunesUrl = queryItunesHighRes(cleanTitle, cleanArtist, cleanAlbum)
        if (!itunesUrl.isNullOrBlank()) {
            lookupMemoryCache.put(cacheKey, itunesUrl)
            return@withContext itunesUrl
        }

        val caaUrl = queryCoverArtArchiveHighRes(cleanTitle, cleanArtist)
        if (!caaUrl.isNullOrBlank()) {
            lookupMemoryCache.put(cacheKey, caaUrl)
            return@withContext caaUrl
        }

        negativeCache.put(cacheKey, true)
        null
    }

    private fun queryItunesHighRes(title: String, artist: String, album: String): String? {
        val term = listOf(artist, title.ifBlank { album })
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .trim()
        if (term.length < 2) return null

        val encoded = URLEncoder.encode(term, "UTF-8")
        val url = "https://itunes.apple.com/search?term=$encoded&media=music&entity=song&limit=6"

        val body = runCatching {
            val req = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("User-Agent", "MixaAudioPlayer/2.6")
                .build()
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                resp.body?.string()
            }
        }.getOrNull() ?: return null

        return runCatching {
            val results = JSONObject(body).optJSONArray("results") ?: return null
            val targetTitleTokens = tokenize(title)
            val targetArtistTokens = tokenize(artist)

            var bestScore = -1
            var bestArtwork: String? = null

            for (i in 0 until results.length()) {
                val item = results.optJSONObject(i) ?: continue
                val art100 = item.optString("artworkUrl100").takeIf { it.isNotBlank() } ?: continue
                val rTrack = item.optString("trackName")
                val rArtist = item.optString("artistName")
                val rAlbum = item.optString("collectionName")

                var score = 0
                if (targetTitleTokens.isNotEmpty()) {
                    val trackTokens = tokenize(rTrack)
                    val overlap = targetTitleTokens.count { it in trackTokens }
                    score += overlap * 3
                    if (overlap == 0) score -= 2
                }
                if (targetArtistTokens.isNotEmpty()) {
                    val artistTokens = tokenize(rArtist)
                    val overlap = targetArtistTokens.count { it in artistTokens }
                    score += overlap * 4
                    if (overlap == 0) score -= 3
                }
                if (album.isNotBlank() && rAlbum.contains(album, ignoreCase = true)) {
                    score += 2
                }

                if (score > bestScore) {
                    bestScore = score
                    bestArtwork = ArtworkUrlUpgrader.bestUrl(art100)
                }
            }

            // Require at least a confident title/artist match so unrelated covers aren't substituted
            if (bestScore >= 2) bestArtwork else null
        }.getOrNull()
    }

    private fun queryCoverArtArchiveHighRes(title: String, artist: String): String? {
        if (title.isBlank() || artist.isBlank()) return null
        val mbQuery = "recording:\"$title\" AND artist:\"$artist\""
        val encoded = URLEncoder.encode(mbQuery, "UTF-8")
        val url = "https://musicbrainz.org/ws/2/recording?query=$encoded&fmt=json&limit=3"

        val body = runCatching {
            val req = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("User-Agent", "MixaAudioPlayer/2.6 (https://mixa.app)")
                .build()
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                resp.body?.string()
            }
        }.getOrNull() ?: return null

        val releaseIds = runCatching {
            val recordings = JSONObject(body).optJSONArray("recordings") ?: return null
            val ids = mutableListOf<String>()
            for (i in 0 until recordings.length()) {
                val rec = recordings.optJSONObject(i) ?: continue
                if (rec.optInt("score", 0) < 75) continue
                val releases = rec.optJSONArray("releases") ?: continue
                for (j in 0 until minOf(releases.length(), 2)) {
                    val rid = releases.optJSONObject(j)?.optString("id")?.takeIf { it.isNotBlank() }
                    if (rid != null) ids += rid
                }
            }
            ids
        }.getOrNull().orEmpty()

        for (rid in releaseIds.take(3)) {
            val caaUrl = "https://coverartarchive.org/release/$rid/front-1200"
            val exists = runCatching {
                val head = Request.Builder()
                    .url(caaUrl)
                    .head()
                    .header("User-Agent", "MixaAudioPlayer/2.6 (https://mixa.app)")
                    .build()
                okHttpClient.newCall(head).execute().use { it.isSuccessful }
            }.getOrDefault(false)
            if (exists) return caaUrl
        }
        return null
    }

    private fun cleanQuerySegment(raw: String): String {
        return raw
            .replace(Regex("""\s*[\[(](?:official\s*(?:music\s*)?video|official\s*audio|lyric\s*video|lyrics|hd|4k|hq|remaster(?:ed)?|visualizer|audio|explicit|clean|feat\.?[^)\]]*)[\])]""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s*-\s*(?:topic|vevo)$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    private fun tokenize(text: String): Set<String> {
        return text.lowercase(Locale.US)
            .replace(Regex("""[^a-z0-9\s]"""), " ")
            .split(Regex("""\s+"""))
            .filter { it.length >= 2 }
            .toSet()
    }

    private fun measureImageMaxDim(path: String): Int {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, opts)
        return maxOf(opts.outWidth, opts.outHeight)
    }

    private fun sha256Short(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray())
        return digest.take(10).joinToString("") { "%02x".format(it) }
    }
}
