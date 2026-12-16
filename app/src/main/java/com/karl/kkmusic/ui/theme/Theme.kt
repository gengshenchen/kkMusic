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
import com.karl.kkmusic.domain.model.MusicArtistPreset
import com.karl.kkmusic.domain.model.MusicThemeMode

@Immutable
data class MusicSemanticColors(
    val hairline: Color,
    val cardBorder: Color,
    val navBg: Color,
    val warmAccent: Color,
    val badgeBg: Color,
    val badgeText: Color,
    val useSerifTitle: Boolean
)

private data class PaletteBundle(
    val scheme: ColorScheme,
    val semantics: MusicSemanticColors
)

private fun buildPalette(preset: MusicArtistPreset, isDark: Boolean): PaletteBundle {
    return when (preset) {
        MusicArtistPreset.MORANDI, MusicArtistPreset.DYNAMIC -> if (!isDark) {
            val sage = Color(0xFF6D8276)
            val terracotta = Color(0xFFB57367)
            PaletteBundle(
                scheme = lightColorScheme(
                    primary = sage,
                    onPrimary = Color.White,
                    primaryContainer = Color(0xFFE5ECE7),
                    onPrimaryContainer = Color(0xFF2D3C34),
                    secondary = terracotta,
                    onSecondary = Color.White,
                    secondaryContainer = Color(0xFFF3E6E3),
                    onSecondaryContainer = Color(0xFF5E3129),
                    background = Color(0xFFF5F1EB),
                    onBackground = Color(0xFF3A3531),
                    surface = Color(0xFFFBF9F5),
                    onSurface = Color(0xFF3A3531),
                    surfaceVariant = Color(0xFFEDE8E0),
                    onSurfaceVariant = Color(0xFF958D84),
                    outline = Color(0xFFD9D2C8),
                    outlineVariant = Color(0xFFE8E2D9)
                ),
                semantics = MusicSemanticColors(
                    hairline = Color(0xFFE8E2D9),
                    cardBorder = Color(0x0D3A3531),
                    navBg = Color(0xFFF8F5F0),
                    warmAccent = terracotta,
                    badgeBg = Color(0x1A6D8276),
                    badgeText = sage,
                    useSerifTitle = true
                )
            )
        } else {
            val sage = Color(0xFF93AE9E)
            val terracotta = Color(0xFFCF8D81)
            PaletteBundle(
                scheme = darkColorScheme(
                    primary = sage,
                    onPrimary = Color(0xFF161D19),
                    primaryContainer = Color(0xFF25302A),
                    onPrimaryContainer = Color(0xFFD5E6DC),
                    secondary = terracotta,
                    onSecondary = Color(0xFF261714),
                    secondaryContainer = Color(0xFF352421),
                    onSecondaryContainer = Color(0xFFF4D4CE),
                    background = Color(0xFF171513),
                    onBackground = Color(0xFFEDE7DF),
                    surface = Color(0xFF201D1A),
                    onSurface = Color(0xFFEDE7DF),
                    surfaceVariant = Color(0xFF292521),
                    onSurfaceVariant = Color(0xFF8D857C),
                    outline = Color(0xFF453F39),
                    outlineVariant = Color(0xFF2C2824)
                ),
                semantics = MusicSemanticColors(
                    hairline = Color(0xFF2C2824),
                    cardBorder = Color(0x10EDE7DF),
                    navBg = Color(0xFF1B1816),
                    warmAccent = terracotta,
                    badgeBg = Color(0x2293AE9E),
                    badgeText = sage,
                    useSerifTitle = true
                )
            )
        }

        MusicArtistPreset.WU_GUANZHONG -> if (!isDark) {
            val vermilion = Color(0xFFC2493A)
            val bamboo = Color(0xFF467969)
            PaletteBundle(
                scheme = lightColorScheme(
                    primary = vermilion,
                    onPrimary = Color.White,
                    primaryContainer = Color(0xFFF8E7E4),
                    onPrimaryContainer = Color(0xFF6B2219),
                    secondary = bamboo,
                    onSecondary = Color.White,
                    background = Color(0xFFF9F7F3),
                    onBackground = Color(0xFF282A2C),
                    surface = Color(0xFFFFFFFF),
                    onSurface = Color(0xFF282A2C),
                    surfaceVariant = Color(0xFFF1EDE6),
                    onSurfaceVariant = Color(0xFF8B8F8C),
                    outlineVariant = Color(0xFFECE8E0)
                ),
                semantics = MusicSemanticColors(
                    hairline = Color(0xFFECE8E0),
                    cardBorder = Color(0x0A282A2C),
                    navBg = Color(0xFFFAF8F5),
                    warmAccent = vermilion,
                    badgeBg = Color(0x18467969),
                    badgeText = bamboo,
                    useSerifTitle = true
                )
            )
        } else {
            val vermilion = Color(0xFFDE6E5E)
            val bamboo = Color(0xFF75AE9B)
            PaletteBundle(
                scheme = darkColorScheme(
                    primary = vermilion,
                    onPrimary = Color(0xFF1E1210),
                    primaryContainer = Color(0xFF3A211E),
                    onPrimaryContainer = Color(0xFFFAD8D2),
                    secondary = bamboo,
                    onSecondary = Color(0xFF11201B),
                    background = Color(0xFF121314),
                    onBackground = Color(0xFFEAE7E0),
                    surface = Color(0xFF1A1B1D),
                    onSurface = Color(0xFFEAE7E0),
                    surfaceVariant = Color(0xFF242628),
                    onSurfaceVariant = Color(0xFF838886),
                    outlineVariant = Color(0xFF26282A)
                ),
                semantics = MusicSemanticColors(
                    hairline = Color(0xFF26282A),
                    cardBorder = Color(0x0DFFFFFF),
                    navBg = Color(0xFF151618),
                    warmAccent = vermilion,
                    badgeBg = Color(0x2275AE9B),
                    badgeText = bamboo,
                    useSerifTitle = true
                )
            )
        }

        MusicArtistPreset.SONG_RUYAO -> if (!isDark) {
            val celadon = Color(0xFF557D82)
            val seal = Color(0xFFB55D50)
            PaletteBundle(
                scheme = lightColorScheme(
                    primary = celadon,
                    onPrimary = Color.White,
                    primaryContainer = Color(0xFFE1ECEE),
                    onPrimaryContainer = Color(0xFF1E373A),
                    secondary = seal,
                    onSecondary = Color.White,
                    background = Color(0xFFF5F3EC),
                    onBackground = Color(0xFF2D3838),
                    surface = Color(0xFFFCFBF7),
                    onSurface = Color(0xFF2D3838),
                    surfaceVariant = Color(0xFFEBE8DF),
                    onSurfaceVariant = Color(0xFF828E8D),
                    outlineVariant = Color(0xFFE5E2D9)
                ),
                semantics = MusicSemanticColors(
                    hairline = Color(0xFFE5E2D9),
                    cardBorder = Color(0x14557D82),
                    navBg = Color(0xFFF8F6F0),
                    warmAccent = seal,
                    badgeBg = Color(0x18557D82),
                    badgeText = celadon,
                    useSerifTitle = true
                )
            )
        } else {
            val celadon = Color(0xFF80AEB3)
            val seal = Color(0xFFD48073)
            PaletteBundle(
                scheme = darkColorScheme(
                    primary = celadon,
                    onPrimary = Color(0xFF0F1C1E),
                    primaryContainer = Color(0xFF1F3033),
                    onPrimaryContainer = Color(0xFFD0E6E8),
                    secondary = seal,
                    onSecondary = Color(0xFF261614),
                    background = Color(0xFF111617),
                    onBackground = Color(0xFFE7ECEB),
                    surface = Color(0xFF182022),
                    onSurface = Color(0xFFE7ECEB),
                    surfaceVariant = Color(0xFF212B2D),
                    onSurfaceVariant = Color(0xFF7E8F90),
                    outlineVariant = Color(0xFF232E30)
                ),
                semantics = MusicSemanticColors(
                    hairline = Color(0xFF232E30),
                    cardBorder = Color(0x1780AEB3),
                    navBg = Color(0xFF141A1C),
                    warmAccent = seal,
                    badgeBg = Color(0x2280AEB3),
                    badgeText = celadon,
                    useSerifTitle = true
                )
            )
        }

        MusicArtistPreset.KENYA_HARA -> if (!isDark) {
            val red = Color(0xFFB84A3E)
            PaletteBundle(
                scheme = lightColorScheme(
                    primary = red,
                    onPrimary = Color.White,
                    primaryContainer = Color(0xFFF6EBE9),
                    onPrimaryContainer = Color(0xFF69231C),
                    background = Color(0xFFFAFAFA),
                    onBackground = Color(0xFF1F1F1F),
                    surface = Color(0xFFFFFFFF),
                    onSurface = Color(0xFF1F1F1F),
                    surfaceVariant = Color(0xFFF2F2EE),
                    onSurfaceVariant = Color(0xFF959590),
                    outlineVariant = Color(0xFFECECE8)
                ),
                semantics = MusicSemanticColors(
                    hairline = Color(0xFFECECE8),
                    cardBorder = Color(0xFFEFEFEB),
                    navBg = Color(0xFFFFFFFF),
                    warmAccent = red,
                    badgeBg = Color(0x14B84A3E),
                    badgeText = red,
                    useSerifTitle = false
                )
            )
        } else {
            val red = Color(0xFFDA6C5F)
            PaletteBundle(
                scheme = darkColorScheme(
                    primary = red,
                    onPrimary = Color(0xFF1A100F),
                    primaryContainer = Color(0xFF331E1C),
                    onPrimaryContainer = Color(0xFFF5D5D0),
                    background = Color(0xFF0F0F0F),
                    onBackground = Color(0xFFECECE8),
                    surface = Color(0xFF161616),
                    onSurface = Color(0xFFECECE8),
                    surfaceVariant = Color(0xFF20201E),
                    onSurfaceVariant = Color(0xFF777772),
                    outlineVariant = Color(0xFF242422)
                ),
                semantics = MusicSemanticColors(
                    hairline = Color(0xFF242422),
                    cardBorder = Color(0xFF232321),
                    navBg = Color(0xFF121212),
                    warmAccent = red,
                    badgeBg = Color(0x1ADA6C5F),
                    badgeText = red,
                    useSerifTitle = false
                )
            )
        }
    }
}

val LocalMusicColors = staticCompositionLocalOf {
    buildPalette(MusicArtistPreset.MORANDI, isDark = false).semantics
}

private fun buildTypography(useSerifTitle: Boolean): Typography {
    val titleFamily = if (useSerifTitle) FontFamily.Serif else FontFamily.SansSerif
    return Typography(
        headlineSmall = TextStyle(fontFamily = titleFamily, fontSize = 22.sp, fontWeight = FontWeight.Medium, lineHeight = 28.sp, letterSpacing = 0.8.sp),
        titleLarge = TextStyle(fontFamily = titleFamily, fontSize = 19.sp, fontWeight = FontWeight.Medium, lineHeight = 25.sp, letterSpacing = 0.5.sp),
        titleMedium = TextStyle(fontFamily = titleFamily, fontSize = 15.5.sp, fontWeight = FontWeight.Medium, lineHeight = 22.sp, letterSpacing = 0.35.sp),
        titleSmall = TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.Medium, lineHeight = 19.sp, letterSpacing = 0.25.sp),
        bodyLarge = TextStyle(fontSize = 14.5.sp, fontWeight = FontWeight.Normal, lineHeight = 22.sp, letterSpacing = 0.25.sp),
        bodyMedium = TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.Normal, lineHeight = 20.sp, letterSpacing = 0.2.sp),
        bodySmall = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.Normal, lineHeight = 16.sp, letterSpacing = 0.2.sp),
        labelLarge = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, lineHeight = 18.sp, letterSpacing = 0.35.sp),
        labelMedium = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.Normal, lineHeight = 15.sp, letterSpacing = 0.25.sp),
        labelSmall = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Normal, lineHeight = 13.sp, letterSpacing = 0.2.sp)
    )
}

@Composable
fun KkMusicTheme(
    themeMode: MusicThemeMode = MusicThemeMode.SYSTEM,
    artistPreset: MusicArtistPreset = MusicArtistPreset.MORANDI,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        MusicThemeMode.SYSTEM -> isSystemInDarkTheme()
        MusicThemeMode.LIGHT -> false
        MusicThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val bundle = buildPalette(artistPreset, isDark)
    val scheme = if (artistPreset == MusicArtistPreset.DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        bundle.scheme
    }

    CompositionLocalProvider(LocalMusicColors provides bundle.semantics) {
        MaterialTheme(
            colorScheme = scheme,
            typography = buildTypography(bundle.semantics.useSerifTitle),
            content = content
        )
    }
}
