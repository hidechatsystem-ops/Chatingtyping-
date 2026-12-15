package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val LocalChatPalette = staticCompositionLocalOf { ChatThemePalette.NEON_PURPLE }
val LocalIsDarkMode = staticCompositionLocalOf { true }

@Composable
fun ChatingTypingTheme(
    palette: ChatThemePalette = ChatThemePalette.NEON_PURPLE,
    isDark: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = palette.primaryNeon,
            onPrimary = Color.White,
            primaryContainer = palette.outgoingStart,
            onPrimaryContainer = Color.White,
            secondary = palette.secondaryNeon,
            onSecondary = Color.White,
            tertiary = OnlineGreen,
            background = palette.deepBackground,
            onBackground = TextPrimaryWhite,
            surface = palette.surfaceDark,
            onSurface = TextPrimaryWhite,
            surfaceVariant = BubbleIncomingDark,
            onSurfaceVariant = TextSecondaryLavender,
            outline = palette.incomingBorder,
            error = CallEndRed,
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = palette.primaryNeon,
            onPrimary = Color.White,
            primaryContainer = palette.primaryNeon.copy(alpha = 0.14f),
            onPrimaryContainer = Color(0xFF1F0A3D),
            secondary = palette.outgoingStart,
            onSecondary = Color.White,
            tertiary = OnlineGreen,
            background = Color(0xFFF6F2FF),
            onBackground = Color(0xFF160B2B),
            surface = Color.White,
            onSurface = Color(0xFF160B2B),
            surfaceVariant = Color(0xFFEDE4FF),
            onSurfaceVariant = Color(0xFF534473),
            outline = palette.primaryNeon.copy(alpha = 0.45f),
            error = CallEndRed,
            onError = Color.White
        )
    }

    CompositionLocalProvider(
        LocalChatPalette provides palette,
        LocalIsDarkMode provides isDark
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
