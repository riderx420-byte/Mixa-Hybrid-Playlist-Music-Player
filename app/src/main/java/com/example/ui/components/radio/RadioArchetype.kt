package com.example.ui.components.radio

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.example.domain.model.Track
import java.util.Locale
import kotlin.math.abs

enum class RadioArchetypeKind(
    val shortBadge: String,
    val hardwareTitle: String
) {
    JAZZ_TUBE("TUBE JAZZ", "Warm Tube Receiver"),
    SYNTH_VFD("SYNTH VFD", "80s Fluorescent Deck"),
    CLASSICAL_HALL("CONCERT HI-FI", "Acoustic Crystal Tuner"),
    SPACE_PRISM("ORBITAL PRISM", "Aurora Prism Receiver"),
    ANALOG_FM("ANALOG FM", "Brushed Chrome Console"),
    REFERENCE_DAC("STUDIO DAC", "Audiophile Reference Deck")
}

@Immutable
data class RadioVisualSpec(
    val kind: RadioArchetypeKind,
    val stationBrand: String,
    val stationSubtitle: String,
    val dialFrequency: String,
    val dialFraction: Float,
    val qualityTag: String,
    val darkGlassTop: Color,
    val darkGlassBottom: Color,
    val lightGlassTop: Color,
    val lightGlassBottom: Color,
    val accentPrimary: Color,
    val accentSecondary: Color,
    val ambientAura: Color,
    val orbPrimary: Color,
    val orbSecondary: Color
)

/**
 * Deterministically maps any curated or custom radio station's name and metadata into one of
 * six distinct Apple Liquid Glass radio hardware archetypes with dual ambient mesh orb palettes.
 */
object RadioArchetypeResolver {

    fun resolve(track: Track): RadioVisualSpec {
        val searchable = "${track.title} ${track.artist} ${track.album}".lowercase()
        val kind = classifyKind(searchable, track)

        val splitTitle = track.title.split("•", "—", " - ", limit = 2)
        val stationBrand = splitTitle.firstOrNull()?.trim().orEmpty().ifBlank { track.title }
        val stationSubtitle = splitTitle.getOrNull(1)?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: track.artist.ifBlank { kind.hardwareTitle }

        val hashSeed = abs(track.id.ifBlank { track.title }.hashCode())
        val dialFraction = 0.14f + ((hashSeed % 720) / 1000f)
        val dialFrequency = formatFrequencyLabel(kind, hashSeed, track)
        val qualityTag = buildQualityTag(track)

        return when (kind) {
            RadioArchetypeKind.JAZZ_TUBE -> RadioVisualSpec(
                kind = kind,
                stationBrand = stationBrand,
                stationSubtitle = stationSubtitle,
                dialFrequency = dialFrequency,
                dialFraction = dialFraction,
                qualityTag = qualityTag,
                darkGlassTop = Color(0xFF3A220E),
                darkGlassBottom = Color(0xFF140B06),
                lightGlassTop = Color(0xFFFFF4E0),
                lightGlassBottom = Color(0xFFF3DEC0),
                accentPrimary = Color(0xFFFFB74D),
                accentSecondary = Color(0xFFFF6B35),
                ambientAura = Color(0xFFE88724),
                orbPrimary = Color(0xFFD9641A),
                orbSecondary = Color(0xFFF4B942)
            )
            RadioArchetypeKind.SYNTH_VFD -> RadioVisualSpec(
                kind = kind,
                stationBrand = stationBrand,
                stationSubtitle = stationSubtitle,
                dialFrequency = dialFrequency,
                dialFraction = dialFraction,
                qualityTag = qualityTag,
                darkGlassTop = Color(0xFF2D1040),
                darkGlassBottom = Color(0xFF0D081B),
                lightGlassTop = Color(0xFFF7E8FF),
                lightGlassBottom = Color(0xFFE3D7FA),
                accentPrimary = Color(0xFF38F2FF),
                accentSecondary = Color(0xFFFF3E9D),
                ambientAura = Color(0xFFC02AE8),
                orbPrimary = Color(0xFFD61F86),
                orbSecondary = Color(0xFF22D3EE)
            )
            RadioArchetypeKind.CLASSICAL_HALL -> RadioVisualSpec(
                kind = kind,
                stationBrand = stationBrand,
                stationSubtitle = stationSubtitle,
                dialFrequency = dialFrequency,
                dialFraction = dialFraction,
                qualityTag = qualityTag,
                darkGlassTop = Color(0xFF2E261B),
                darkGlassBottom = Color(0xFF120F0B),
                lightGlassTop = Color(0xFFFFFCF5),
                lightGlassBottom = Color(0xFFEEE6D8),
                accentPrimary = Color(0xFFEBD096),
                accentSecondary = Color(0xFFC99E52),
                ambientAura = Color(0xFFCFA962),
                orbPrimary = Color(0xFFB8883B),
                orbSecondary = Color(0xFF8C5A3C)
            )
            RadioArchetypeKind.SPACE_PRISM -> RadioVisualSpec(
                kind = kind,
                stationBrand = stationBrand,
                stationSubtitle = stationSubtitle,
                dialFrequency = dialFrequency,
                dialFraction = dialFraction,
                qualityTag = qualityTag,
                darkGlassTop = Color(0xFF0D2B3B),
                darkGlassBottom = Color(0xFF080E1E),
                lightGlassTop = Color(0xFFE2FAFF),
                lightGlassBottom = Color(0xFFD6E6FB),
                accentPrimary = Color(0xFF3EF0D4),
                accentSecondary = Color(0xFF7B8BFF),
                ambientAura = Color(0xFF14B8A6),
                orbPrimary = Color(0xFF0E9F9B),
                orbSecondary = Color(0xFF5B5CE6)
            )
            RadioArchetypeKind.ANALOG_FM -> RadioVisualSpec(
                kind = kind,
                stationBrand = stationBrand,
                stationSubtitle = stationSubtitle,
                dialFrequency = dialFrequency,
                dialFraction = dialFraction,
                qualityTag = qualityTag,
                darkGlassTop = Color(0xFF34141C),
                darkGlassBottom = Color(0xFF110B0E),
                lightGlassTop = Color(0xFFF3F5FA),
                lightGlassBottom = Color(0xFFDDE2EE),
                accentPrimary = Color(0xFFFF4D6D),
                accentSecondary = Color(0xFFFFB703),
                ambientAura = Color(0xFFE0283E),
                orbPrimary = Color(0xFFD91E2A),
                orbSecondary = Color(0xFFE8A317)
            )
            RadioArchetypeKind.REFERENCE_DAC -> RadioVisualSpec(
                kind = kind,
                stationBrand = stationBrand,
                stationSubtitle = stationSubtitle,
                dialFrequency = dialFrequency,
                dialFraction = dialFraction,
                qualityTag = qualityTag,
                darkGlassTop = Color(0xFF102438),
                darkGlassBottom = Color(0xFF080F18),
                lightGlassTop = Color(0xFFEBF5FF),
                lightGlassBottom = Color(0xFFD5E6F7),
                accentPrimary = Color(0xFF39D9A9),
                accentSecondary = Color(0xFF4FB3FF),
                ambientAura = Color(0xFF1D8CD8),
                orbPrimary = Color(0xFF1A6ED8),
                orbSecondary = Color(0xFF19B88A)
            )
        }
    }

    private fun classifyKind(searchable: String, track: Track): RadioArchetypeKind {
        return when {
            containsAny(searchable, "jazz", "blues", "soul", "acoustic", "bossa", "swing") ->
                RadioArchetypeKind.JAZZ_TUBE

            containsAny(
                searchable,
                "80s", "synth", "intense", "dance", "club", "electronic",
                "progressive", "techno", "house", "trance", "retro", "edm", "vapor"
            ) -> RadioArchetypeKind.SYNTH_VFD

            containsAny(
                searchable,
                "classical", "nota", "orchestral", "chamber", "symphony", "piano", "opera", "baroque"
            ) -> RadioArchetypeKind.CLASSICAL_HALL

            containsAny(
                searchable,
                "space", "ambient", "chill", "mellow", "lofi", "lo-fi", "lounge", "downtempo", "sleep", "zen"
            ) -> RadioArchetypeKind.SPACE_PRISM

            containsAny(
                searchable,
                "rock", "paradise", "global", "eclectic", "indie", "pop", "hits", "fm", "folk", "country"
            ) -> RadioArchetypeKind.ANALOG_FM

            track.isHiRes || containsAny(
                searchable,
                "hi-res", "192", "96 khz", "24-bit", "calico", "naim", "master", "reference", "audiophile", "jb radio"
            ) -> RadioArchetypeKind.REFERENCE_DAC

            else -> RadioArchetypeKind.REFERENCE_DAC
        }
    }

    private fun containsAny(text: String, vararg keywords: String): Boolean =
        keywords.any { text.contains(it) }

    private fun formatFrequencyLabel(kind: RadioArchetypeKind, hashSeed: Int, track: Track): String {
        val mhzWhole = 88 + (hashSeed % 20)
        val mhzTenth = ((hashSeed / 7) % 5) * 2 + 1
        val sampleRate = track.sampleRateHz ?: 0
        return when (kind) {
            RadioArchetypeKind.REFERENCE_DAC -> {
                val khz = if (sampleRate >= 1000) {
                    val value = sampleRate / 1000f
                    if (value % 1f == 0f) "${value.toInt()} kHz" else String.format(Locale.US, "%.1f kHz", value)
                } else {
                    "48 kHz"
                }
                "DAC • $khz"
            }
            RadioArchetypeKind.SYNTH_VFD -> "CH ${1 + (hashSeed % 12)} • $mhzWhole.$mhzTenth FM"
            RadioArchetypeKind.SPACE_PRISM -> "ORB ${10 + (hashSeed % 89)}.${hashSeed % 10} MHz"
            RadioArchetypeKind.CLASSICAL_HALL -> "HALL $mhzWhole.$mhzTenth MHz"
            RadioArchetypeKind.JAZZ_TUBE -> "TUBE $mhzWhole.$mhzTenth FM"
            RadioArchetypeKind.ANALOG_FM -> "$mhzWhole.$mhzTenth MHz FM"
        }
    }

    private fun buildQualityTag(track: Track): String {
        val codec = track.audioFormatLabel.orEmpty().ifBlank { "LIVE" }.uppercase()
        val sampleRate = track.sampleRateHz ?: 0
        val bitDepth = track.bitDepth ?: 0
        val bitrate = track.bitrateKbps ?: 0
        val khz = if (sampleRate >= 1000) {
            val k = sampleRate / 1000f
            if (k % 1f == 0f) "${k.toInt()}k" else String.format(Locale.US, "%.1fk", k)
        } else {
            null
        }
        return when {
            bitDepth > 0 && khz != null -> "${bitDepth}B/$khz $codec"
            bitrate > 0 -> "$codec ${bitrate}k"
            else -> codec
        }
    }
}
