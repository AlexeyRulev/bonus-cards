package ru.alexeyrulev.bonuscards.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Цветовая палитра приложения: тёмная (по умолчанию) и светлая. */
data class AppPalette(
    val dark: Boolean,
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val border: Color,
    val borderStrong: Color,
    val text: Color,
    val muted: Color,
    val secondary: Color,
    val faint: Color,
    val placeholder: Color,
    val accent: Color,
    val accent2: Color,
    val danger: Color,
    val gradientStart: Color,
    val gradientEnd: Color,
    val iconTint: Color,
    val ghostBg: Color,
    val ghostText: Color,
    val pillText: Color,
    val pillActiveBg: Color,
    val pillActiveBorder: Color,
    val pillActiveText: Color,
    val disabled: Color,
)

val DarkPalette = AppPalette(
    dark = true,
    bg = Color(0xFF0B0D12),
    surface = Color(0xFF141824),
    surface2 = Color(0xFF0E121C),
    border = Color(0x14FFFFFF),
    borderStrong = Color(0x24FFFFFF),
    text = Color(0xFFF2F5FB),
    muted = Color(0xFF8B93A7),
    secondary = Color(0xFFC3CADB),
    faint = Color(0xFF6C7488),
    placeholder = Color(0xFF5F677B),
    accent = Color(0xFF7C6CFF),
    accent2 = Color(0xFFA78BFA),
    danger = Color(0xFFFF6B6B),
    gradientStart = Color(0xFF6366F1),
    gradientEnd = Color(0xFFA855F7),
    iconTint = Color(0xFFDFE4F2),
    ghostBg = Color(0x0FFFFFFF),
    ghostText = Color(0xFFDFE4F2),
    pillText = Color(0xFFB7BFD3),
    pillActiveBg = Color(0x387C6CFF),
    pillActiveBorder = Color(0xB37C6CFF),
    pillActiveText = Color.White,
    disabled = Color(0xFF3A3F55),
)

val LightPalette = AppPalette(
    dark = false,
    bg = Color(0xFFF3F5FA),
    surface = Color(0xFFFFFFFF),
    surface2 = Color(0xFFEDF0F7),
    border = Color(0x1A0B0D12),
    borderStrong = Color(0x330B0D12),
    text = Color(0xFF0F1420),
    muted = Color(0xFF5F6B82),
    secondary = Color(0xFF39445A),
    faint = Color(0xFF7A8398),
    placeholder = Color(0xFF8A93A6),
    accent = Color(0xFF6D5EFC),
    accent2 = Color(0xFF5B4BE0),
    danger = Color(0xFFD23C3C),
    gradientStart = Color(0xFF6366F1),
    gradientEnd = Color(0xFFA855F7),
    iconTint = Color(0xFF1B2233),
    ghostBg = Color(0x0F0B0D12),
    ghostText = Color(0xFF232A3A),
    pillText = Color(0xFF3A4357),
    pillActiveBg = Color(0x296D5EFC),
    pillActiveBorder = Color(0x996D5EFC),
    pillActiveText = Color(0xFF3A2BC9),
    disabled = Color(0xFFC9CFDD),
)

val LocalPalette = staticCompositionLocalOf { DarkPalette }

val BgColor: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.bg
val SurfaceColor: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.surface
val Surface2Color: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.surface2
val BorderColor: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.border
val BorderStrongColor: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.borderStrong
val TextColor: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.text
val MutedColor: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.muted
val SecondaryTextColor: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.secondary
val FaintColor: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.faint
val PlaceholderColor: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.placeholder
val AccentColor: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.accent
val Accent2Color: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.accent2
val DangerColor: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.danger
val GradientStart: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.gradientStart
val GradientEnd: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.gradientEnd
val IconTintColor: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.iconTint
val GhostBgColor: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.ghostBg
val GhostTextColor: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.ghostText
val PillTextColor: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.pillText
val PillActiveBgColor: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.pillActiveBg
val PillActiveBorderColor: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.pillActiveBorder
val PillActiveTextColor: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.pillActiveText
val DisabledColor: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.disabled

@Composable
fun BonusCardsTheme(darkTheme: Boolean = true, content: @Composable () -> Unit) {
    val palette = if (darkTheme) DarkPalette else LightPalette
    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = Color.White,
            primaryContainer = palette.accent,
            onPrimaryContainer = Color.White,
            secondary = palette.accent2,
            onSecondary = palette.bg,
            background = palette.bg,
            onBackground = palette.text,
            surface = palette.surface,
            onSurface = palette.text,
            surfaceVariant = palette.surface2,
            onSurfaceVariant = palette.muted,
            outline = palette.borderStrong,
            error = palette.danger,
            onError = Color.White,
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = Color.White,
            primaryContainer = palette.accent,
            onPrimaryContainer = Color.White,
            secondary = palette.accent2,
            onSecondary = Color.White,
            background = palette.bg,
            onBackground = palette.text,
            surface = palette.surface,
            onSurface = palette.text,
            surfaceVariant = palette.surface2,
            onSurfaceVariant = palette.muted,
            outline = palette.borderStrong,
            error = palette.danger,
            onError = Color.White,
        )
    }
    CompositionLocalProvider(LocalPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content,
        )
    }
}
