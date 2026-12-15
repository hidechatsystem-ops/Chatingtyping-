package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Core Obsidian & Neon-Purple 3D Palette
val ObsidianBlack = Color(0xFF05020A)
val DeepCosmicPurple = Color(0xFF0E051E)
val CardSurfaceDark = Color(0xFF170B2E)
val BubbleIncomingDark = Color(0xFF1B1032)

val NeonPurpleCore = Color(0xFF9D2BFF)
val NeonVioletBright = Color(0xFFC04DFF)
val ElectricMagenta = Color(0xFFE040FB)
val NeonPurpleGlow = Color(0xFFB366FF)
val DeepRoyalPurple = Color(0xFF5E17EB)

val OnlineGreen = Color(0xFF34E84A)
val ReadTickCyan = Color(0xFF38E8FF)
val CallEndRed = Color(0xFFFF1744)
val CallEndRedGlow = Color(0xFFFF4569)
val CrownGold = Color(0xFFFFD54F)
val CrownGoldDeep = Color(0xFFFFA000)

val TextPrimaryWhite = Color(0xFFFFFFFF)
val TextSecondaryLavender = Color(0xFFD5C4F2)
val TextMutedPlum = Color(0xFF9A84C4)

enum class ChatThemePalette(
    val key: String,
    val displayName: String,
    val primaryNeon: Color,
    val secondaryNeon: Color,
    val deepBackground: Color,
    val surfaceDark: Color,
    val outgoingStart: Color,
    val outgoingEnd: Color,
    val incomingBorder: Color
) {
    NEON_PURPLE(
        key = "NEON_PURPLE",
        displayName = "Neon Purple 3D",
        primaryNeon = Color(0xFF9D2BFF),
        secondaryNeon = Color(0xFFD54DFF),
        deepBackground = Color(0xFF07020F),
        surfaceDark = Color(0xFF170B2E),
        outgoingStart = Color(0xFF7B1FA2),
        outgoingEnd = Color(0xFFB026FF),
        incomingBorder = Color(0xFF6E25B8)
    ),
    CYBER_PINK(
        key = "CYBER_PINK",
        displayName = "Cyber Rose",
        primaryNeon = Color(0xFFFF2E93),
        secondaryNeon = Color(0xFFFF6EC7),
        deepBackground = Color(0xFF0D020B),
        surfaceDark = Color(0xFF260921),
        outgoingStart = Color(0xFFB81466),
        outgoingEnd = Color(0xFFFF2E93),
        incomingBorder = Color(0xFF9E1F63)
    ),
    MIDNIGHT_EMERALD(
        key = "MIDNIGHT_EMERALD",
        displayName = "Midnight Emerald",
        primaryNeon = Color(0xFF00E676),
        secondaryNeon = Color(0xFF1DE9B6),
        deepBackground = Color(0xFF020C08),
        surfaceDark = Color(0xFF082419),
        outgoingStart = Color(0xFF00794D),
        outgoingEnd = Color(0xFF00C875),
        incomingBorder = Color(0xFF0D6E49)
    ),
    ROYAL_GOLD(
        key = "ROYAL_GOLD",
        displayName = "Royal Gold",
        primaryNeon = Color(0xFFFFC107),
        secondaryNeon = Color(0xFFFF9100),
        deepBackground = Color(0xFF0B0802),
        surfaceDark = Color(0xFF221906),
        outgoingStart = Color(0xFF9E6B00),
        outgoingEnd = Color(0xFFE09F1F),
        incomingBorder = Color(0xFF8C6209)
    );

    companion object {
        fun fromKey(raw: String?): ChatThemePalette =
            entries.firstOrNull { it.key == raw } ?: NEON_PURPLE
    }
}
