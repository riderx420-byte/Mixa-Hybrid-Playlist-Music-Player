package com.example.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import coil.imageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.size.Scale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs

@Immutable
data class ArtworkPaletteColors(
    val accent: Color,
    val headerDeep: Color,
    val canvasBackground: Color,
    val elevatedSurface: Color,
    val isFromArtwork: Boolean
)

/**
 * Fast, crash-safe album-art dominant/vibrant color extractor backed by Coil's image cache
 * and an in-memory 128-entry LRU cache. Extracts vibrant hues from a tiny 48x48 downsampled
 * bitmap on [Dispatchers.Default] (<2ms) and tunes saturation/value for Light, Dark, and AMOLED
 * modes so text and controls always stay crisp and legible.
 */
object ArtworkPaletteExtractor {

    internal data class RawArtworkColors(
        val vibrantArgb: Int,
        val mutedArgb: Int
    )

    private val paletteCache = object : LruCache<String, RawArtworkColors>(128) {}

    fun getCachedPalette(
        artworkUri: String?,
        fallbackAccent: Color,
        fallbackHeaderDeep: Color,
        baseBackground: Color,
        baseElevated: Color,
        isDark: Boolean,
        isAmoled: Boolean
    ): ArtworkPaletteColors? {
        val key = artworkUri?.trim().takeIf { !it.isNullOrBlank() } ?: return null
        val cached = paletteCache.get(key) ?: return null
        return adaptToTheme(
            raw = cached,
            baseBackground = baseBackground,
            baseElevated = baseElevated,
            isDark = isDark,
            isAmoled = isAmoled
        )
    }

    suspend fun extractForUri(
        context: Context,
        artworkUri: String?,
        fallbackAccent: Color,
        fallbackHeaderDeep: Color,
        baseBackground: Color,
        baseElevated: Color,
        isDark: Boolean,
        isAmoled: Boolean
    ): ArtworkPaletteColors {
        val key = artworkUri?.trim().takeIf { !it.isNullOrBlank() }
            ?: return fallbackPalette(fallbackAccent, fallbackHeaderDeep, baseBackground, baseElevated)

        paletteCache.get(key)?.let { cached ->
            return adaptToTheme(cached, baseBackground, baseElevated, isDark, isAmoled)
        }

        val raw = withContext(Dispatchers.IO) {
            runCatching {
                val request = ImageRequest.Builder(context)
                    .data(key)
                    .size(48, 48)
                    .scale(Scale.FILL)
                    .allowHardware(false)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .build()
                val result = context.imageLoader.execute(request)
                val bitmap = (result as? SuccessResult)?.drawable
                    ?.let { (it as? BitmapDrawable)?.bitmap }
                if (bitmap != null && !bitmap.isRecycled && bitmap.width > 0 && bitmap.height > 0) {
                    withContext(Dispatchers.Default) {
                        extractRawColorsFromBitmap(bitmap)
                    }
                } else {
                    null
                }
            }.getOrNull()
        } ?: return fallbackPalette(fallbackAccent, fallbackHeaderDeep, baseBackground, baseElevated)

        paletteCache.put(key, raw)
        return adaptToTheme(raw, baseBackground, baseElevated, isDark, isAmoled)
    }

    internal fun extractRawColorsFromBitmap(bitmap: Bitmap): RawArtworkColors? {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= 0 || height <= 0) return null

        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

        // 24 hue buckets (15 degrees each) to find dominant vibrant & ambient hues cleanly
        val bucketCount = 24
        val vibrantScore = FloatArray(bucketCount)
        val vibrantR = FloatArray(bucketCount)
        val vibrantG = FloatArray(bucketCount)
        val vibrantB = FloatArray(bucketCount)
        val vibrantWeight = FloatArray(bucketCount)

        val mutedR = FloatArray(bucketCount)
        val mutedG = FloatArray(bucketCount)
        val mutedB = FloatArray(bucketCount)
        val mutedWeight = FloatArray(bucketCount)

        var totalR = 0f
        var totalG = 0f
        var totalB = 0f
        var totalCount = 0

        val hsv = FloatArray(3)
        val stride = ((pixels.size) / 600).coerceAtLeast(1)

        var idx = 0
        while (idx < pixels.size) {
            val argb = pixels[idx]
            idx += stride
            val alpha = (argb ushr 24) and 0xFF
            if (alpha < 180) continue

            val r = (argb ushr 16) and 0xFF
            val g = (argb ushr 8) and 0xFF
            val b = argb and 0xFF
            totalR += r
            totalG += g
            totalB += b
            totalCount++

            android.graphics.Color.RGBToHSV(r, g, b, hsv)
            val hue = hsv[0]
            val sat = hsv[1]
            val value = hsv[2]

            // Skip near-black and blown-out white pixels for vibrant accent scoring
            if (value < 0.14f || (sat < 0.10f && value > 0.92f)) continue

            val bucket = ((hue / 360f) * bucketCount).toInt().coerceIn(0, bucketCount - 1)
            val valueBalance = 1f - abs(value - 0.62f).coerceIn(0f, 0.85f)
            val vibWeight = (sat * sat * 2.4f + sat * 0.45f) * (0.35f + 0.65f * valueBalance)

            if (sat >= 0.18f) {
                vibrantScore[bucket] += vibWeight
                vibrantWeight[bucket] += vibWeight
                vibrantR[bucket] += r * vibWeight
                vibrantG[bucket] += g * vibWeight
                vibrantB[bucket] += b * vibWeight
            }

            val ambWeight = 0.4f + sat * 0.8f
            mutedWeight[bucket] += ambWeight
            mutedR[bucket] += r * ambWeight
            mutedG[bucket] += g * ambWeight
            mutedB[bucket] += b * ambWeight
        }

        if (totalCount == 0) return null

        var bestVibBucket = -1
        var bestVibScore = 0f
        for (i in 0 until bucketCount) {
            if (vibrantScore[i] > bestVibScore) {
                bestVibScore = vibrantScore[i]
                bestVibBucket = i
            }
        }

        val vibrantArgb = if (bestVibBucket >= 0 && vibrantWeight[bestVibBucket] > 0.01f) {
            val w = vibrantWeight[bestVibBucket]
            android.graphics.Color.rgb(
                (vibrantR[bestVibBucket] / w).toInt().coerceIn(0, 255),
                (vibrantG[bestVibBucket] / w).toInt().coerceIn(0, 255),
                (vibrantB[bestVibBucket] / w).toInt().coerceIn(0, 255)
            )
        } else {
            // Monochrome or very low-saturation artwork: build a clean average tint
            android.graphics.Color.rgb(
                (totalR / totalCount).toInt().coerceIn(0, 255),
                (totalG / totalCount).toInt().coerceIn(0, 255),
                (totalB / totalCount).toInt().coerceIn(0, 255)
            )
        }

        var bestMutedBucket = -1
        var bestMutedWeight = 0f
        for (i in 0 until bucketCount) {
            if (mutedWeight[i] > bestMutedWeight) {
                bestMutedWeight = mutedWeight[i]
                bestMutedBucket = i
            }
        }

        val mutedArgb = if (bestMutedBucket >= 0 && bestMutedWeight > 0.01f) {
            android.graphics.Color.rgb(
                (mutedR[bestMutedBucket] / bestMutedWeight).toInt().coerceIn(0, 255),
                (mutedG[bestMutedBucket] / bestMutedWeight).toInt().coerceIn(0, 255),
                (mutedB[bestMutedBucket] / bestMutedWeight).toInt().coerceIn(0, 255)
            )
        } else {
            vibrantArgb
        }

        return RawArtworkColors(vibrantArgb = vibrantArgb, mutedArgb = mutedArgb)
    }

    internal fun adaptToTheme(
        raw: RawArtworkColors,
        baseBackground: Color,
        baseElevated: Color,
        isDark: Boolean,
        isAmoled: Boolean
    ): ArtworkPaletteColors {
        val accentHsv = FloatArray(3)
        android.graphics.Color.colorToHSV(raw.vibrantArgb, accentHsv)

        // Ensure vivid yet balanced accent for both Dark/AMOLED and Light modes
        val tunedSat = if (accentHsv[1] < 0.14f) {
            accentHsv[1].coerceIn(0.08f, 0.20f)
        } else {
            accentHsv[1].coerceIn(0.46f, 0.88f)
        }
        val tunedVal = if (isDark) {
            accentHsv[2].coerceIn(0.68f, 0.94f)
        } else {
            accentHsv[2].coerceIn(0.42f, 0.68f)
        }
        val accentColor = Color(android.graphics.Color.HSVToColor(floatArrayOf(accentHsv[0], tunedSat, tunedVal)))

        // Deep organic wave shade
        val deepHsv = floatArrayOf(
            accentHsv[0],
            (tunedSat * 0.92f).coerceIn(0.10f, 0.90f),
            if (isDark) (tunedVal * 0.62f).coerceIn(0.32f, 0.64f) else (tunedVal * 0.78f).coerceIn(0.28f, 0.56f)
        )
        val headerDeep = Color(android.graphics.Color.HSVToColor(deepHsv))

        // Subtle atmospheric canvas tint derived from muted cover color
        val bgHsv = FloatArray(3)
        android.graphics.Color.colorToHSV(raw.mutedArgb, bgHsv)
        val tintedCanvasTarget = if (isDark) {
            Color(
                android.graphics.Color.HSVToColor(
                    floatArrayOf(
                        bgHsv[0],
                        bgHsv[1].coerceIn(0.16f, 0.52f),
                        if (isAmoled) 0.10f else 0.18f
                    )
                )
            )
        } else {
            Color(
                android.graphics.Color.HSVToColor(
                    floatArrayOf(
                        bgHsv[0],
                        bgHsv[1].coerceIn(0.08f, 0.24f),
                        0.96f
                    )
                )
            )
        }

        val bgBlend = when {
            isAmoled -> 0.42f
            isDark -> 0.58f
            else -> 0.45f
        }
        val canvasBackground = lerp(baseBackground, tintedCanvasTarget, bgBlend)
        val elevatedSurface = lerp(baseElevated, headerDeep, if (isDark) 0.22f else 0.12f)

        return ArtworkPaletteColors(
            accent = accentColor,
            headerDeep = headerDeep,
            canvasBackground = canvasBackground,
            elevatedSurface = elevatedSurface,
            isFromArtwork = true
        )
    }

    private fun fallbackPalette(
        fallbackAccent: Color,
        fallbackHeaderDeep: Color,
        baseBackground: Color,
        baseElevated: Color
    ): ArtworkPaletteColors {
        return ArtworkPaletteColors(
            accent = fallbackAccent,
            headerDeep = fallbackHeaderDeep,
            canvasBackground = baseBackground,
            elevatedSurface = baseElevated,
            isFromArtwork = false
        )
    }
}

@Composable
fun rememberArtworkPalette(
    artworkUri: String?,
    fallbackAccent: Color,
    fallbackHeaderDeep: Color,
    baseBackground: Color,
    baseElevated: Color,
    isDark: Boolean,
    isAmoled: Boolean
): ArtworkPaletteColors {
    val context = LocalContext.current
    val fallback = remember(fallbackAccent, fallbackHeaderDeep, baseBackground, baseElevated) {
        ArtworkPaletteColors(
            accent = fallbackAccent,
            headerDeep = fallbackHeaderDeep,
            canvasBackground = baseBackground,
            elevatedSurface = baseElevated,
            isFromArtwork = false
        )
    }
    val initialCached = remember(artworkUri, baseBackground, baseElevated, isDark, isAmoled, fallbackAccent) {
        ArtworkPaletteExtractor.getCachedPalette(
            artworkUri = artworkUri,
            fallbackAccent = fallbackAccent,
            fallbackHeaderDeep = fallbackHeaderDeep,
            baseBackground = baseBackground,
            baseElevated = baseElevated,
            isDark = isDark,
            isAmoled = isAmoled
        ) ?: fallback
    }
    var palette by remember(artworkUri, isDark, isAmoled) { mutableStateOf(initialCached) }

    LaunchedEffect(artworkUri, fallbackAccent.toArgb(), baseBackground.toArgb(), isDark, isAmoled) {
        palette = ArtworkPaletteExtractor.extractForUri(
            context = context,
            artworkUri = artworkUri,
            fallbackAccent = fallbackAccent,
            fallbackHeaderDeep = fallbackHeaderDeep,
            baseBackground = baseBackground,
            baseElevated = baseElevated,
            isDark = isDark,
            isAmoled = isAmoled
        )
    }
    return palette
}
