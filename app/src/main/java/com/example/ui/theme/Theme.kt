package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.ThemeMode

@Immutable
data class CadencePalette(
    val isOled: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val glassFill: Color,
    val glassFillStrong: Color,
    val glassBorder: Color,
    val glassBorderStrong: Color,
    val glassBorderAccent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val accent: Color,
    val accentSoft: Color,
    val caution: Color,
    val danger: Color
)

private val ObsidianPalette = CadencePalette(
    isOled = false,
    background = ObsidianBackground,
    surface = ObsidianSurface,
    surfaceElevated = ObsidianSurfaceHigh,
    glassFill = GlassFillSubtle,
    glassFillStrong = GlassFillElevated,
    glassBorder = GlassBorderHairline,
    glassBorderStrong = GlassBorderStrong,
    glassBorderAccent = GlassBorderEmerald,
    textPrimary = IceWhite,
    textSecondary = TitaniumSecondary,
    textTertiary = TitaniumTertiary,
    accent = EmeraldAccent,
    accentSoft = EmeraldDim,
    caution = AmberCaution,
    danger = CoralAlert
)

private val OledPalette = CadencePalette(
    isOled = true,
    background = OledBackground,
    surface = OledSurface,
    surfaceElevated = OledSurfaceHigh,
    glassFill = Color(0x08FFFFFF),
    glassFillStrong = Color(0x10FFFFFF),
    glassBorder = Color(0x14FFFFFF),
    glassBorderStrong = Color(0x26FFFFFF),
    glassBorderAccent = GlassBorderEmerald,
    textPrimary = IceWhite,
    textSecondary = TitaniumSecondary,
    textTertiary = TitaniumTertiary,
    accent = EmeraldAccent,
    accentSoft = Color(0xFF05382B),
    caution = AmberCaution,
    danger = CoralAlert
)

private val LocalCadencePalette = staticCompositionLocalOf { ObsidianPalette }

object CadenceThemeTokens {
    val palette: CadencePalette
        @Composable
        @ReadOnlyComposable
        get() = LocalCadencePalette.current
}

private val CadenceShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

private fun toColorScheme(p: CadencePalette) = darkColorScheme(
    primary = p.accent,
    onPrimary = Color(0xFF04140E),
    primaryContainer = p.accentSoft,
    onPrimaryContainer = p.textPrimary,
    secondary = p.textPrimary,
    onSecondary = p.background,
    secondaryContainer = p.surfaceElevated,
    onSecondaryContainer = p.textPrimary,
    tertiary = EmeraldMuted,
    onTertiary = Color(0xFF04140E),
    background = p.background,
    onBackground = p.textPrimary,
    surface = p.surface,
    onSurface = p.textPrimary,
    surfaceVariant = p.surfaceElevated,
    onSurfaceVariant = p.textSecondary,
    outline = p.glassBorderStrong,
    outlineVariant = p.glassBorder,
    error = p.danger,
    onError = IceWhite
)

@Composable
fun CadenceTheme(
    themeMode: ThemeMode = ThemeMode.OBSIDIAN,
    content: @Composable () -> Unit
) {
    val palette = if (themeMode == ThemeMode.OLED) OledPalette else ObsidianPalette
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = false
                    isAppearanceLightNavigationBars = false
                }
            }
        }
    }

    CompositionLocalProvider(LocalCadencePalette provides palette) {
        MaterialTheme(
            colorScheme = toColorScheme(palette),
            typography = CadenceTypography,
            shapes = CadenceShapes,
            content = content
        )
    }
}
