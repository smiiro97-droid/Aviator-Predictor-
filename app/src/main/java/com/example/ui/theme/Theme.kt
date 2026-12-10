package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class CockpitSemanticColors(
    val radarVoid: Color,
    val radarGrid: Color,
    val flightTrail: Color,
    val flightTrailGlow: Color,
    val telemetryCyan: Color,
    val telemetryCyanSoft: Color,
    val lowTier: Color,
    val lowTierSoft: Color,
    val midTier: Color,
    val midTierSoft: Color,
    val highTier: Color,
    val highTierSoft: Color,
    val hitPositive: Color,
    val hitPositiveSoft: Color,
    val cardElevated: Color
)

private val DarkCockpitSemanticColors = CockpitSemanticColors(
    radarVoid = CockpitVoid,
    radarGrid = CockpitOutline,
    flightTrail = CrimsonPulse,
    flightTrailGlow = CrimsonPulseSoft,
    telemetryCyan = CyanTelemetry,
    telemetryCyanSoft = CyanTelemetrySoft,
    lowTier = LowBlue,
    lowTierSoft = LowBlueSoft,
    midTier = VioletMid,
    midTierSoft = VioletMidSoft,
    highTier = GoldAltitude,
    highTierSoft = GoldAltitudeSoft,
    hitPositive = EmeraldHit,
    hitPositiveSoft = EmeraldHitSoft,
    cardElevated = CockpitElevated
)

private val LightCockpitSemanticColors = CockpitSemanticColors(
    radarVoid = DaylightSky,
    radarGrid = DaylightOutline,
    flightTrail = CrimsonDeep,
    flightTrailGlow = CrimsonPulseSoft,
    telemetryCyan = CyanDeep,
    telemetryCyanSoft = CyanTelemetrySoft,
    lowTier = LowBlue,
    lowTierSoft = LowBlueSoft,
    midTier = VioletMid,
    midTierSoft = VioletMidSoft,
    highTier = GoldDeep,
    highTierSoft = GoldAltitudeSoft,
    hitPositive = EmeraldHit,
    hitPositiveSoft = EmeraldHitSoft,
    cardElevated = DaylightCard
)

val LocalCockpitColors = staticCompositionLocalOf { DarkCockpitSemanticColors }

private val CockpitDarkColorScheme = darkColorScheme(
    primary = CrimsonPulse,
    onPrimary = Color.White,
    primaryContainer = CrimsonPulseSoft,
    onPrimaryContainer = CockpitTextPrimary,
    secondary = CyanTelemetry,
    onSecondary = CockpitVoid,
    secondaryContainer = CyanTelemetrySoft,
    onSecondaryContainer = CyanTelemetry,
    tertiary = GoldAltitude,
    onTertiary = CockpitVoid,
    tertiaryContainer = GoldAltitudeSoft,
    onTertiaryContainer = GoldAltitude,
    background = CockpitVoid,
    onBackground = CockpitTextPrimary,
    surface = CockpitSurface,
    onSurface = CockpitTextPrimary,
    surfaceVariant = CockpitCard,
    onSurfaceVariant = CockpitTextSecondary,
    outline = CockpitOutline,
    outlineVariant = CockpitElevated,
    error = CrimsonPulse,
    onError = Color.White
)

private val CockpitLightColorScheme = lightColorScheme(
    primary = CrimsonDeep,
    onPrimary = Color.White,
    primaryContainer = CrimsonPulseSoft,
    onPrimaryContainer = DaylightTextPrimary,
    secondary = CyanDeep,
    onSecondary = Color.White,
    secondaryContainer = CyanTelemetrySoft,
    onSecondaryContainer = CyanDeep,
    tertiary = GoldDeep,
    onTertiary = Color.White,
    tertiaryContainer = GoldAltitudeSoft,
    onTertiaryContainer = GoldDeep,
    background = DaylightSky,
    onBackground = DaylightTextPrimary,
    surface = DaylightSurface,
    onSurface = DaylightTextPrimary,
    surfaceVariant = DaylightCard,
    onSurfaceVariant = DaylightTextSecondary,
    outline = DaylightOutline,
    error = CrimsonDeep,
    onError = Color.White
)

val AviatorShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AviatorPulseTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) CockpitDarkColorScheme else CockpitLightColorScheme
    val semanticColors = if (darkTheme) DarkCockpitSemanticColors else LightCockpitSemanticColors

    CompositionLocalProvider(LocalCockpitColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AviatorTypography,
            shapes = AviatorShapes,
            content = content
        )
    }
}
