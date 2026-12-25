package ru.alexeyrulev.bonuscards.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BgColor = Color(0xFF0B0D12)
val SurfaceColor = Color(0xFF141824)
val Surface2Color = Color(0xFF0E121C)
val BorderColor = Color(0x14FFFFFF)
val BorderStrongColor = Color(0x24FFFFFF)
val TextColor = Color(0xFFF2F5FB)
val MutedColor = Color(0xFF8B93A7)
val AccentColor = Color(0xFF7C6CFF)
val Accent2Color = Color(0xFFA78BFA)
val DangerColor = Color(0xFFFF6B6B)
val GradientStart = Color(0xFF6366F1)
val GradientEnd = Color(0xFFA855F7)

@Composable
fun BonusCardsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = AccentColor,
            onPrimary = Color.White,
            primaryContainer = AccentColor,
            onPrimaryContainer = Color.White,
            secondary = Accent2Color,
            onSecondary = BgColor,
            background = BgColor,
            onBackground = TextColor,
            surface = SurfaceColor,
            onSurface = TextColor,
            surfaceVariant = Surface2Color,
            onSurfaceVariant = MutedColor,
            outline = BorderStrongColor,
            error = DangerColor,
            onError = Color.White,
        ),
        content = content,
    )
}
