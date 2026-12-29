package com.karl.kkmusic.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.karl.kkmusic.domain.model.MusicThemeMode

/**
 * KK Music 「黑胶暗房 · Vinyl Amber」色彩系统（遵循 Google Material Design 3 Tonal Elevation 与 WCAG AA/AAA 对比度规范）：
 * - 亮色：复古象牙纸 (#F6F2E9) / 暖白表面 (#FCF9F2) / 深焙咖啡墨 (#1C1815) / 次要文字 (#61574D, >6:1) / 琥珀铜金 (#B57630)
 * - 暗夜：抬升暖炭灰底 (#181614) / 色调层级卡片 (#24201C) / 控件容器 (#302B25) / 暖象牙主字 (#F7F3EC, >15:1) /
 *         高可读暖石次字 (#C4B9AC, >7:1) / 亮琥珀暖金 (#E5AE65, >8.5:1)
 */
@Immutable
data class MusicSemanticColors(
    val isDark: Boolean,
    val hairline: Color,
    val subtleSurface: Color,
    val elevatedSurface: Color,
    val cardBorder: Color,
    val navBg: Color,
    val amberAccent: Color,
    val amberGlow: Color,
    val heartActive: Color,
    val badgeBg: Color,
    val badgeText: Color,
    val monoLabel: TextStyle
)

internal val VinylAmberLightScheme = lightColorScheme(
    primary = Color(0xFFB57630),
    onPrimary = Color(0xFFFFFCF7),
    primaryContainer = Color(0xFFF3E5CF),
    onPrimaryContainer = Color(0xFF472C0E),
    secondary = Color(0xFF8C6239),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFECE1CE),
    onSecondaryContainer = Color(0xFF3A2612),
    tertiary = Color(0xFF7D6B4F),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFEBE2D1),
    onTertiaryContainer = Color(0xFF332919),
    background = Color(0xFFF6F2E9),
    onBackground = Color(0xFF1C1815),
    surface = Color(0xFFFCF9F2),
    onSurface = Color(0xFF1C1815),
    surfaceVariant = Color(0xFFEBE4D7),
    onSurfaceVariant = Color(0xFF61574D),
    outline = Color(0xFFC8BEAC),
    outlineVariant = Color(0xFFE3DAC9),
    error = Color(0xFFC45541),
    onError = Color.White,
    errorContainer = Color(0xFFF7E4DF),
    onErrorContainer = Color(0xFF5E2014)
)

internal val VinylAmberDarkScheme = darkColorScheme(
    primary = Color(0xFFE5AE65),
    onPrimary = Color(0xFF1F160A),
    primaryContainer = Color(0xFF3E2E1A),
    onPrimaryContainer = Color(0xFFFBE5C6),
    secondary = Color(0xFFD1A46E),
    onSecondary = Color(0xFF1F160A),
    secondaryContainer = Color(0xFF33291E),
    onSecondaryContainer = Color(0xFFF0DFC8),
    tertiary = Color(0xFFC9B491),
    onTertiary = Color(0xFF211A0E),
    tertiaryContainer = Color(0xFF3A3022),
    onTertiaryContainer = Color(0xFFECE0CC),
    background = Color(0xFF181614),
    onBackground = Color(0xFFF7F3EC),
    surface = Color(0xFF24201C),
    onSurface = Color(0xFFF7F3EC),
    surfaceVariant = Color(0xFF302B25),
    onSurfaceVariant = Color(0xFFC4B9AC),
    outline = Color(0xFF635A50),
    outlineVariant = Color(0xFF3B352E),
    error = Color(0xFFEA7D68),
    onError = Color(0xFF2B0E08),
    errorContainer = Color(0xFF4A251E),
    onErrorContainer = Color(0xFFFCDCD5)
)

private val MonoSpecStyle = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontSize = 10.5.sp,
    fontWeight = FontWeight.Medium,
    letterSpacing = 0.45.sp
)

private val LightSemantics = MusicSemanticColors(
    isDark = false,
    hairline = Color(0xFFE3DAC9),
    subtleSurface = Color(0xFFEDE6DA),
    elevatedSurface = Color(0xFFFCF9F2),
    cardBorder = Color(0x1C1C1815),
    navBg = Color(0xFFF8F4EC),
    amberAccent = Color(0xFFB57630),
    amberGlow = Color(0x2AB57630),
    heartActive = Color(0xFFC45541),
    badgeBg = Color(0x1EB57630),
    badgeText = Color(0xFF8C581E),
    monoLabel = MonoSpecStyle
)

private val DarkSemantics = MusicSemanticColors(
    isDark = true,
    hairline = Color(0xFF3A342D),
    subtleSurface = Color(0xFF2F2A24),
    elevatedSurface = Color(0xFF24201C),
    cardBorder = Color(0x24F7F3EC),
    navBg = Color(0xFF1E1B18),
    amberAccent = Color(0xFFE5AE65),
    amberGlow = Color(0x3DE5AE65),
    heartActive = Color(0xFFEA7D68),
    badgeBg = Color(0x2BE5AE65),
    badgeText = Color(0xFFF0C281),
    monoLabel = MonoSpecStyle
)

val LocalMusicColors = staticCompositionLocalOf { LightSemantics }

private val VinylEditorialTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontSize = 23.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 30.sp,
        letterSpacing = 0.5.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontSize = 21.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 28.sp,
        letterSpacing = 0.4.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontSize = 16.5.sp,
        fontWeight = FontWeight.Medium,
        lineHeight = 23.sp,
        letterSpacing = 0.3.sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 14.5.sp,
        fontWeight = FontWeight.Medium,
        lineHeight = 20.sp,
        letterSpacing = 0.15.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 15.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 22.sp,
        letterSpacing = 0.15.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 13.5.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 19.5.sp,
        letterSpacing = 0.15.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 12.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 17.sp,
        letterSpacing = 0.2.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        lineHeight = 18.sp,
        letterSpacing = 0.3.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 12.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 16.sp,
        letterSpacing = 0.25.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontSize = 10.5.sp,
        fontWeight = FontWeight.Medium,
        lineHeight = 14.sp,
        letterSpacing = 0.4.sp
    )
)

private fun dynamicSemanticsFrom(
    scheme: ColorScheme,
    isDark: Boolean
): MusicSemanticColors = MusicSemanticColors(
    isDark = isDark,
    hairline = scheme.outlineVariant,
    subtleSurface = scheme.surfaceContainerHigh,
    elevatedSurface = scheme.surface,
    cardBorder = scheme.outlineVariant,
    navBg = scheme.surfaceContainer,
    amberAccent = scheme.primary,
    amberGlow = scheme.primary.copy(alpha = if (isDark) 0.28f else 0.18f),
    heartActive = scheme.error,
    badgeBg = scheme.primaryContainer,
    badgeText = scheme.onPrimaryContainer,
    monoLabel = MonoSpecStyle
)

@Composable
fun KkMusicTheme(
    themeMode: MusicThemeMode = MusicThemeMode.SYSTEM,
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        MusicThemeMode.SYSTEM -> isSystemInDarkTheme()
        MusicThemeMode.LIGHT -> false
        MusicThemeMode.DARK -> true
    }

    val useDynamic = dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val scheme: ColorScheme
    val semantics: MusicSemanticColors
    if (useDynamic) {
        val context = LocalContext.current
        val raw = if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        scheme = if (isDark) {
            raw.copy(
                background = raw.surface,
                surface = raw.surfaceContainer,
                surfaceVariant = raw.surfaceContainerHigh
            )
        } else {
            raw.copy(
                background = raw.surfaceContainerLow,
                surface = raw.surfaceContainerLowest,
                surfaceVariant = raw.surfaceContainerHigh
            )
        }
        semantics = dynamicSemanticsFrom(scheme, isDark)
    } else {
        scheme = if (isDark) VinylAmberDarkScheme else VinylAmberLightScheme
        semantics = if (isDark) DarkSemantics else LightSemantics
    }

    CompositionLocalProvider(LocalMusicColors provides semantics) {
        MaterialTheme(
            colorScheme = scheme,
            typography = VinylEditorialTypography,
            content = content
        )
    }
}
