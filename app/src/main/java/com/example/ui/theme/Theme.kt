package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

@Immutable
data class DukaanExtendedColors(
    val sidebarContainer: Color,
    val sidebarActiveItem: Color,
    val sidebarContent: Color,
    val sidebarMuted: Color,
    val positive: Color,
    val positiveContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val negative: Color,
    val negativeContainer: Color,
    val info: Color,
    val infoContainer: Color,
    val subtleBorder: Color,
    val mutedText: Color,
    val tealSeries: Color,
    val tealContainer: Color
)

private val LightExtendedColors = DukaanExtendedColors(
    sidebarContainer = LightSidebar,
    sidebarActiveItem = LightSidebarItemActive,
    sidebarContent = Color(0xFFF3F8F5),
    sidebarMuted = Color(0xFF9EC0B3),
    positive = EmeraldPrimary,
    positiveContainer = EmeraldSoft,
    warning = Color(0xFFB47810),
    warningContainer = BrassGoldSoft,
    negative = CrimsonAlert,
    negativeContainer = CrimsonSoft,
    info = SlateBlueInfo,
    infoContainer = SlateBlueSoft,
    subtleBorder = LightOutlineSubtle,
    mutedText = LightOnSurfaceMuted,
    tealSeries = TealAccent,
    tealContainer = TealSoft
)

private val DarkExtendedColors = DukaanExtendedColors(
    sidebarContainer = DarkSidebar,
    sidebarActiveItem = DarkSidebarItemActive,
    sidebarContent = Color(0xFFECF3EF),
    sidebarMuted = Color(0xFF7D9A8E),
    positive = EmeraldMint,
    positiveContainer = EmeraldSoftDark,
    warning = BrassGold,
    warningContainer = BrassGoldSoftDark,
    negative = Color(0xFFF87171),
    negativeContainer = CrimsonSoftDark,
    info = Color(0xFF60A5FA),
    infoContainer = SlateBlueSoftDark,
    subtleBorder = DarkOutlineSubtle,
    mutedText = DarkOnSurfaceMuted,
    tealSeries = Color(0xFF2DD4BF),
    tealContainer = TealSoftDark
)

val LocalDukaanColors = staticCompositionLocalOf { LightExtendedColors }

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = EmeraldSoft,
    onPrimaryContainer = EmeraldDeep,
    secondary = TealAccent,
    onSecondary = Color.White,
    secondaryContainer = TealSoft,
    onSecondaryContainer = Color(0xFF0A4742),
    tertiary = BrassGold,
    onTertiary = Color(0xFF2D1E00),
    tertiaryContainer = BrassGoldSoft,
    onTertiaryContainer = Color(0xFF5A3B00),
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceMuted,
    outline = LightOutline,
    outlineVariant = LightOutlineSubtle,
    error = CrimsonAlert,
    onError = Color.White,
    errorContainer = CrimsonSoft,
    onErrorContainer = Color(0xFF6B1515)
)

private val DarkColorScheme = darkColorScheme(
    primary = EmeraldMint,
    onPrimary = Color(0xFF022C22),
    primaryContainer = EmeraldSoftDark,
    onPrimaryContainer = EmeraldMint,
    secondary = Color(0xFF2DD4BF),
    onSecondary = Color(0xFF042F2E),
    secondaryContainer = TealSoftDark,
    onSecondaryContainer = Color(0xFF99F6E4),
    tertiary = BrassGold,
    onTertiary = Color(0xFF2D1E00),
    tertiaryContainer = BrassGoldSoftDark,
    onTertiaryContainer = Color(0xFFFCD34D),
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceMuted,
    outline = DarkOutline,
    outlineVariant = DarkOutlineSubtle,
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = CrimsonSoftDark,
    onErrorContainer = Color(0xFFFECACA)
)

object DukaanTheme {
    val extendedColors: DukaanExtendedColors
        @Composable get() = LocalDukaanColors.current
}

@Composable
fun Dukaan360Theme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
                WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !darkTheme
                @Suppress("DEPRECATION")
                window.statusBarColor = Color.Transparent.toArgb()
                @Suppress("DEPRECATION")
                window.navigationBarColor = Color.Transparent.toArgb()
            }
        }
    }

    CompositionLocalProvider(LocalDukaanColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = DukaanTypography,
            shapes = DukaanShapes,
            content = content
        )
    }
}
