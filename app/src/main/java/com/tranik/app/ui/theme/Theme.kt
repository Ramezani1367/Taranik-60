package com.tranik.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

// ══════════════════════════════════════════════════════════════
//  Raw palettes
// ══════════════════════════════════════════════════════════════

// --- Dark ---
private val BgDark = Color(0xFF0D0D12)
private val SurfaceDark = Color(0xFF13131A)
private val SurfaceVariantDark = Color(0xFF1A1A24)
private val BorderDark = Color(0xFF22222E)
private val SurfaceElevatedDark = Color(0xFF2A2A38)
private val AccentDark = Color(0xFF7C6FE0)
private val AccentLightDark = Color(0xFF9D92E8)
private val PinkDark = Color(0xFFE054A0)
private val TextPrimaryDark = Color(0xFFFFFFFF)
private val TextSecondaryDark = Color(0xFFC8C8D8)
private val TextTertiaryDark = Color(0xFF8888A0)
private val TextHintDark = Color(0xFF555568)
private val SuccessDark = Color(0xFF1DB954)
private val ErrorDark = Color(0xFFE05555)

// --- Light ---
private val BgLight = Color(0xFFF5F5FA)
private val SurfaceLight = Color(0xFFFFFFFF)
private val SurfaceVariantLight = Color(0xFFE8E8F0)
private val BorderLight = Color(0xFFD5D5E4)
private val SurfaceElevatedLight = Color(0xFFC8C8DA)
private val AccentLight = Color(0xFF5C4FC0)
private val AccentLightAlt = Color(0xFF7D72D8)
private val PinkLight = Color(0xFFC04480)
private val TextPrimaryLight = Color(0xFF1A1A2E)
private val TextSecondaryLight = Color(0xFF44445C)
private val TextTertiaryLight = Color(0xFF666680)
private val TextHintLight = Color(0xFF9999AA)
private val SuccessLight = Color(0xFF1B8A43)
private val ErrorLight = Color(0xFFD04040)

// ══════════════════════════════════════════════════════════════
//  Semantic colour set (theme aware)
// ══════════════════════════════════════════════════════════════

data class AppColors(
    val bg: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val border: Color,
    val surfaceElevated: Color,
    val accent: Color,
    val accentAlt: Color,
    val pink: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val textHint: Color,
    val success: Color,
    val error: Color
)

private val DarkAppColors = AppColors(
    bg = BgDark,
    surface = SurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    border = BorderDark,
    surfaceElevated = SurfaceElevatedDark,
    accent = AccentDark,
    accentAlt = AccentLightDark,
    pink = PinkDark,
    textPrimary = TextPrimaryDark,
    textSecondary = TextSecondaryDark,
    textTertiary = TextTertiaryDark,
    textHint = TextHintDark,
    success = SuccessDark,
    error = ErrorDark
)

private val LightAppColors = AppColors(
    bg = BgLight,
    surface = SurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    border = BorderLight,
    surfaceElevated = SurfaceElevatedLight,
    accent = AccentLight,
    accentAlt = AccentLightAlt,
    pink = PinkLight,
    textPrimary = TextPrimaryLight,
    textSecondary = TextSecondaryLight,
    textTertiary = TextTertiaryLight,
    textHint = TextHintLight,
    success = SuccessLight,
    error = ErrorLight
)

val LocalAppColors = staticCompositionLocalOf { DarkAppColors }

// رنگ‌های معنایی هماهنگ با تم فعلی (تاریک/روشن)
val Bg: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalAppColors.current.bg

val Surface: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalAppColors.current.surface

val SurfaceVariant: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalAppColors.current.surfaceVariant

val Border: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalAppColors.current.border

val SurfaceElevated: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalAppColors.current.surfaceElevated

val Accent: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalAppColors.current.accent

val AccentAlt: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalAppColors.current.accentAlt

val Pink: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalAppColors.current.pink

val TextPrimary: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalAppColors.current.textPrimary

val TextSecondary: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalAppColors.current.textSecondary

val TextTertiary: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalAppColors.current.textTertiary

val TextHint: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalAppColors.current.textHint

val Success: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalAppColors.current.success

val Error: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalAppColors.current.error

// ══════════════════════════════════════════════════════════════
//  Material colour schemes
// ══════════════════════════════════════════════════════════════

private val DarkColorScheme = darkColorScheme(
    primary = AccentDark,
    secondary = AccentLightDark,
    tertiary = PinkDark,
    background = BgDark,
    surface = SurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onPrimary = Color.White,
    onBackground = TextPrimaryDark,
    onSurface = TextPrimaryDark,
    onSurfaceVariant = TextTertiaryDark,
    error = ErrorDark,
    outline = TextHintDark,
    outlineVariant = BorderDark,
)

private val LightColorScheme = lightColorScheme(
    primary = AccentLight,
    secondary = AccentLightAlt,
    tertiary = PinkLight,
    background = BgLight,
    surface = SurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onPrimary = Color.White,
    onBackground = TextPrimaryLight,
    onSurface = TextPrimaryLight,
    onSurfaceVariant = TextTertiaryLight,
    error = ErrorLight,
    outline = TextHintLight,
)

// ══════════════════════════════════════════════════════════════
//  Shapes
// ══════════════════════════════════════════════════════════════

val TarAnikShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp),
)

// تایپوگرافی وزیرمتن در Type.kt تعریف شده است (TarAnikTypography / VazirFontFamily)
// و اینجا تنها مصرف می‌شود تا یک منبع یکتا برای فونت وجود داشته باشد.

// ══════════════════════════════════════════════════════════════
//  Theme
// ══════════════════════════════════════════════════════════════

@Composable
fun TarAnikTheme(
    theme: String = "dark",
    content: @Composable () -> Unit
) {
    val isDark = when (theme) {
        "light" -> false
        "system" -> isSystemInDarkTheme()
        else -> true
    }
    val colorScheme = if (isDark) DarkColorScheme else LightColorScheme
    val appColors = if (isDark) DarkAppColors else LightAppColors

    androidx.compose.runtime.CompositionLocalProvider(LocalAppColors provides appColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = TarAnikTypography,
            shapes = TarAnikShapes,
            content = content
        )
    }
}
