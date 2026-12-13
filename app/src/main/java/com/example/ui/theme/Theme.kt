package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class VerdantUiPrefs(
    val compactLayout: Boolean = false,
    val reducedMotion: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val languageCode: String = "en",
    val accentTheme: String = "EMERALD",
    val fontScaleMode: String = "DEFAULT"
) {
    val cardPadding: Dp get() = if (compactLayout) 12.dp else 16.dp
    val sectionSpacing: Dp get() = if (compactLayout) 10.dp else 14.dp
}

val LocalVerdantPrefs = staticCompositionLocalOf { VerdantUiPrefs() }

@Immutable
data class VerdantExtendedColors(
    val surfaceCanvas: Color,
    val surfaceElevated: Color,
    val surfaceTint: Color,
    val surfaceEmerald: Color,
    val outlineSubtle: Color,
    val outlineStrong: Color,
    val onSurface: Color,
    val onSurfaceMuted: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryText: Color,
    val primarySoft: Color,
    val secondary: Color,
    val onSecondary: Color,
    val secondaryText: Color,
    val secondarySoft: Color,
    val tertiary: Color,
    val onTertiary: Color,
    val tertiaryText: Color,
    val tertiarySoft: Color,
    val error: Color,
    val onError: Color,
    val errorSoft: Color,
)

private val LightExtendedColors = VerdantExtendedColors(
    surfaceCanvas = VerdantSurface,
    surfaceElevated = VerdantSurfaceElevated,
    surfaceTint = VerdantSurfaceTint,
    surfaceEmerald = VerdantSurfaceEmerald,
    outlineSubtle = VerdantOutlineSubtle,
    outlineStrong = VerdantOutline,
    onSurface = VerdantOnSurface,
    onSurfaceMuted = VerdantOnSurfaceMuted,
    primary = VerdantPrimary,
    onPrimary = VerdantOnPrimary,
    primaryText = VerdantPrimaryText,
    primarySoft = VerdantPrimarySoft,
    secondary = VerdantSecondary,
    onSecondary = VerdantOnSecondary,
    secondaryText = VerdantSecondaryText,
    secondarySoft = VerdantSecondarySoft,
    tertiary = VerdantTertiary,
    onTertiary = VerdantOnTertiary,
    tertiaryText = VerdantTertiaryText,
    tertiarySoft = VerdantTertiarySoft,
    error = VerdantError,
    onError = VerdantOnError,
    errorSoft = VerdantErrorSoft,
)

private val DarkExtendedColors = VerdantExtendedColors(
    surfaceCanvas = VerdantDarkSurface,
    surfaceElevated = VerdantDarkSurfaceElevated,
    surfaceTint = VerdantDarkSurfaceTint,
    surfaceEmerald = VerdantDarkPrimarySoft,
    outlineSubtle = VerdantDarkOutlineSubtle,
    outlineStrong = VerdantDarkOutline,
    onSurface = VerdantDarkOnSurface,
    onSurfaceMuted = VerdantDarkOnSurfaceMuted,
    primary = VerdantPrimary,
    onPrimary = VerdantOnPrimary,
    primaryText = VerdantLeafLight,
    primarySoft = VerdantDarkPrimarySoft,
    secondary = VerdantSecondary,
    onSecondary = Color.White,
    secondaryText = Color(0xFF93C5FD),
    secondarySoft = VerdantDarkSecondarySoft,
    tertiary = VerdantTertiary,
    onTertiary = VerdantOnTertiary,
    tertiaryText = Color(0xFFFCD34D),
    tertiarySoft = VerdantDarkTertiarySoft,
    error = Color(0xFFF87171),
    onError = Color(0xFF2A0909),
    errorSoft = VerdantDarkErrorSoft,
)

private fun applyAccent(base: VerdantExtendedColors, accent: String, darkTheme: Boolean): VerdantExtendedColors {
    return when (accent) {
        "SKY" -> base.copy(
            primary = Color(0xFF2563EB),
            onPrimary = Color.White,
            primaryText = if (darkTheme) Color(0xFF93C5FD) else Color(0xFF1D4ED8),
            primarySoft = if (darkTheme) Color(0xFF152544) else Color(0xFFEFF6FF),
            surfaceTint = if (darkTheme) Color(0xFF142038) else Color(0xFFF4F8FF)
        )
        "AMBER" -> base.copy(
            primary = Color(0xFFD97706),
            onPrimary = Color.White,
            primaryText = if (darkTheme) Color(0xFFFCD34D) else Color(0xFF92400E),
            primarySoft = if (darkTheme) Color(0xFF33230C) else Color(0xFFFEF3C7),
            surfaceTint = if (darkTheme) Color(0xFF241B0D) else Color(0xFFFFFBF0)
        )
        "SAGE" -> base.copy(
            primary = Color(0xFF059669),
            onPrimary = Color.White,
            primaryText = if (darkTheme) Color(0xFF6EE7B7) else Color(0xFF065F46),
            primarySoft = if (darkTheme) Color(0xFF0E2F24) else Color(0xFFD1FAE5),
            surfaceTint = if (darkTheme) Color(0xFF122720) else Color(0xFFECFDF5)
        )
        else -> base // EMERALD default Botanical Light
    }
}

private fun scaleTypography(base: Typography, scale: Float): Typography {
    if (scale == 1f) return base
    return Typography(
        displayLarge = base.displayLarge.copy(fontSize = base.displayLarge.fontSize * scale, lineHeight = base.displayLarge.lineHeight * scale),
        displayMedium = base.displayMedium.copy(fontSize = base.displayMedium.fontSize * scale, lineHeight = base.displayMedium.lineHeight * scale),
        headlineLarge = base.headlineLarge.copy(fontSize = base.headlineLarge.fontSize * scale, lineHeight = base.headlineLarge.lineHeight * scale),
        headlineMedium = base.headlineMedium.copy(fontSize = base.headlineMedium.fontSize * scale, lineHeight = base.headlineMedium.lineHeight * scale),
        titleLarge = base.titleLarge.copy(fontSize = base.titleLarge.fontSize * scale, lineHeight = base.titleLarge.lineHeight * scale),
        titleMedium = base.titleMedium.copy(fontSize = base.titleMedium.fontSize * scale, lineHeight = base.titleMedium.lineHeight * scale),
        titleSmall = base.titleSmall.copy(fontSize = base.titleSmall.fontSize * scale, lineHeight = base.titleSmall.lineHeight * scale),
        bodyLarge = base.bodyLarge.copy(fontSize = base.bodyLarge.fontSize * scale, lineHeight = base.bodyLarge.lineHeight * scale),
        bodyMedium = base.bodyMedium.copy(fontSize = base.bodyMedium.fontSize * scale, lineHeight = base.bodyMedium.lineHeight * scale),
        bodySmall = base.bodySmall.copy(fontSize = base.bodySmall.fontSize * scale, lineHeight = base.bodySmall.lineHeight * scale),
        labelLarge = base.labelLarge.copy(fontSize = base.labelLarge.fontSize * scale, lineHeight = base.labelLarge.lineHeight * scale),
        labelMedium = base.labelMedium.copy(fontSize = base.labelMedium.fontSize * scale, lineHeight = base.labelMedium.lineHeight * scale),
        labelSmall = base.labelSmall.copy(fontSize = base.labelSmall.fontSize * scale, lineHeight = base.labelSmall.lineHeight * scale),
    )
}

val LocalVerdantColors = staticCompositionLocalOf { LightExtendedColors }

val VerdantShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

object VerdantTheme {
    val colors: VerdantExtendedColors
        @Composable get() = LocalVerdantColors.current

    val prefs: VerdantUiPrefs
        @Composable get() = LocalVerdantPrefs.current

    val strings: VerdantStrings
        @Composable get() = LocalVerdantStrings.current
}

@Composable
fun VerdantTheme(
    darkTheme: Boolean = false,
    accentTheme: String = "EMERALD",
    fontScaleMode: String = "DEFAULT",
    compactLayout: Boolean = false,
    reducedMotion: Boolean = false,
    hapticsEnabled: Boolean = true,
    languageCode: String = "en",
    content: @Composable () -> Unit
) {
    val baseExtended = if (darkTheme) DarkExtendedColors else LightExtendedColors
    val extendedColors = applyAccent(baseExtended, accentTheme, darkTheme)
    val fontScale = when (fontScaleMode) {
        "SMALL" -> 0.90f
        "LARGE" -> 1.14f
        else -> 1.0f
    }
    val typography = scaleTypography(VerdantTypography, fontScale)
    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = extendedColors.primary,
            onPrimary = extendedColors.onPrimary,
            primaryContainer = extendedColors.primarySoft,
            onPrimaryContainer = extendedColors.primaryText,
            secondary = extendedColors.secondary,
            onSecondary = extendedColors.onSecondary,
            secondaryContainer = extendedColors.secondarySoft,
            onSecondaryContainer = extendedColors.secondaryText,
            tertiary = extendedColors.tertiary,
            onTertiary = extendedColors.onTertiary,
            tertiaryContainer = extendedColors.tertiarySoft,
            onTertiaryContainer = extendedColors.tertiaryText,
            background = extendedColors.surfaceCanvas,
            onBackground = extendedColors.onSurface,
            surface = extendedColors.surfaceElevated,
            onSurface = extendedColors.onSurface,
            surfaceVariant = extendedColors.surfaceTint,
            onSurfaceVariant = extendedColors.onSurfaceMuted,
            outline = extendedColors.outlineStrong,
            outlineVariant = extendedColors.outlineSubtle,
            error = extendedColors.error,
            onError = extendedColors.onError,
            errorContainer = extendedColors.errorSoft,
            onErrorContainer = Color(0xFFFCA5A5),
        )
    } else {
        lightColorScheme(
            primary = extendedColors.primary,
            onPrimary = extendedColors.onPrimary,
            primaryContainer = extendedColors.primarySoft,
            onPrimaryContainer = extendedColors.primaryText,
            secondary = extendedColors.secondary,
            onSecondary = extendedColors.onSecondary,
            secondaryContainer = extendedColors.secondarySoft,
            onSecondaryContainer = extendedColors.secondaryText,
            tertiary = extendedColors.tertiary,
            onTertiary = extendedColors.onTertiary,
            tertiaryContainer = extendedColors.tertiarySoft,
            onTertiaryContainer = extendedColors.tertiaryText,
            background = extendedColors.surfaceCanvas,
            onBackground = extendedColors.onSurface,
            surface = extendedColors.surfaceElevated,
            onSurface = extendedColors.onSurface,
            surfaceVariant = extendedColors.surfaceTint,
            onSurfaceVariant = extendedColors.onSurfaceMuted,
            outline = extendedColors.outlineStrong,
            outlineVariant = extendedColors.outlineSubtle,
            error = extendedColors.error,
            onError = extendedColors.onError,
            errorContainer = extendedColors.errorSoft,
            onErrorContainer = extendedColors.error,
        )
    }

    val prefs = VerdantUiPrefs(
        compactLayout = compactLayout,
        reducedMotion = reducedMotion,
        hapticsEnabled = hapticsEnabled,
        languageCode = languageCode,
        accentTheme = accentTheme,
        fontScaleMode = fontScaleMode
    )

    CompositionLocalProvider(
        LocalVerdantColors provides extendedColors,
        LocalVerdantPrefs provides prefs,
        LocalVerdantStrings provides stringsForLanguage(languageCode)
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = VerdantShapes,
            content = content
        )
    }
}
