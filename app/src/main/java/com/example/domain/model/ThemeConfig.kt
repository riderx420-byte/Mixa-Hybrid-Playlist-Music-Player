package com.example.domain.model

enum class ThemeMode(val label: String) {
    DARK("Dark"),
    AMOLED("Full Black"),
    LIGHT("Light"),
    PURE_WHITE("Full White"),
    SYSTEM("System")
}

data class SemanticPaletteSpec(
    val isDark: Boolean,
    val backgroundHex: Long,
    val surfaceHex: Long,
    val surfaceElevatedHex: Long,
    val primaryHex: Long,
    val secondaryHex: Long,
    val primaryTextHex: Long,
    val mutedTextHex: Long,
    val borderHex: Long,
    val recommendedMode: ThemeMode,
    val tagline: String
)

enum class ThemeAccent(
    val label: String,
    val primaryHex: Long,
    val secondaryHex: Long,
    val tertiaryHex: Long,
    val semanticPalette: SemanticPaletteSpec? = null
) {
    OLED_AMBER(
        label = "OLED Amber",
        primaryHex = 0xFFFF9500,
        secondaryHex = 0xFF38BDF8,
        tertiaryHex = 0xFF38BDF8,
        semanticPalette = SemanticPaletteSpec(
            isDark = true,
            backgroundHex = 0xFF000000,
            surfaceHex = 0xFF111215,
            surfaceElevatedHex = 0xFF1A1C22,
            primaryHex = 0xFFFF9500,
            secondaryHex = 0xFF38BDF8,
            primaryTextHex = 0xFFF8FAFC,
            mutedTextHex = 0xFF64748B,
            borderHex = 0xFF1E293B,
            recommendedMode = ThemeMode.AMOLED,
            tagline = "OLED Black • Telemetry Amber"
        )
    ),
    PAPER_INK(
        label = "Paper & Ink",
        primaryHex = 0xFFE11D48,
        secondaryHex = 0xFF0F172A,
        tertiaryHex = 0xFF0F172A,
        semanticPalette = SemanticPaletteSpec(
            isDark = false,
            backgroundHex = 0xFFF7F5F0,
            surfaceHex = 0xFFFFFFFF,
            surfaceElevatedHex = 0xFFF1EFEA,
            primaryHex = 0xFFE11D48,
            secondaryHex = 0xFF0F172A,
            primaryTextHex = 0xFF18181B,
            mutedTextHex = 0xFF52525B,
            borderHex = 0xFFE4E4E7,
            recommendedMode = ThemeMode.LIGHT,
            tagline = "Neo-Brutalist Alabaster • Crimson"
        )
    ),
    CYBER_SLATE(
        label = "Cyber-Slate",
        primaryHex = 0xFF10B981,
        secondaryHex = 0xFF818CF8,
        tertiaryHex = 0xFF818CF8,
        semanticPalette = SemanticPaletteSpec(
            isDark = true,
            backgroundHex = 0xFF0B0E14,
            surfaceHex = 0xFF151A23,
            surfaceElevatedHex = 0xFF1E2533,
            primaryHex = 0xFF10B981,
            secondaryHex = 0xFF818CF8,
            primaryTextHex = 0xFFE2E8F0,
            mutedTextHex = 0xFF94A3B8,
            borderHex = 0xFF232A38,
            recommendedMode = ThemeMode.DARK,
            tagline = "Deep Slate • Mint Emerald"
        )
    ),
    SUNSET_GLASS(
        label = "Sunset Glass",
        primaryHex = 0xFFF43F5E,
        secondaryHex = 0xFFF59E0B,
        tertiaryHex = 0xFFF59E0B,
        semanticPalette = SemanticPaletteSpec(
            isDark = true,
            backgroundHex = 0xFF13091F,
            surfaceHex = 0xFF21182D,
            surfaceElevatedHex = 0xFF2C203B,
            primaryHex = 0xFFF43F5E,
            secondaryHex = 0xFFF59E0B,
            primaryTextHex = 0xFFFFFFFF,
            mutedTextHex = 0xFFCBD5E1,
            borderHex = 0x1FFFFFFF,
            recommendedMode = ThemeMode.DARK,
            tagline = "Plum Glass • Coral & Gold"
        )
    ),
    CORAL_STUDIO("Electric Coral", 0xFFFF4D6D, 0xFFFFB703, 0xFF9D4EDD),
    CYAN_PULSE("Cyber Cyan", 0xFF00D2FF, 0xFF2EC4B6, 0xFF536DFE),
    AMBER_VINYL("Amber Vinyl", 0xFFFFB703, 0xFFFB8500, 0xFFFF5D8F),
    VIOLET_NEON("Velvet Violet", 0xFFA855F7, 0xFFFF4D9D, 0xFF2EC4B6),
    EMERALD_WAVE("Emerald Wave", 0xFF2EC4B6, 0xFF80ED99, 0xFF4EA8DE),
    CRIMSON_STAGE("Crimson Stage", 0xFFFF3355, 0xFFFF9EBB, 0xFFFFCA3A),
    MONOCHROME("Mono B&W", 0xFFF2F2F7, 0xFFB8B8C4, 0xFF7E7E8A);

    val isSemanticPreset: Boolean
        get() = semanticPalette != null
}

enum class ThemeCornerStyle(
    val label: String,
    val smallDp: Int,
    val mediumDp: Int,
    val largeDp: Int
) {
    ROUNDED("Soft Studio", 10, 16, 22),
    PILL("Plush Pill", 16, 24, 28),
    SHARP("Crisp Studio", 4, 8, 12)
}

enum class PlayerBackdropStyle(val label: String) {
    GRADIENT("Accent Gradient"),
    ARTWORK_BLUR("Album Art Glow"),
    MINIMAL("Clean Surface")
}
