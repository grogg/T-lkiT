package com.joshuaglenlee.toolkit.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val ToolKitDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = ObsidianBg,
    primaryContainer = DeepCyan,
    onPrimaryContainer = FrostWhite,
    secondary = SignalAmber,
    onSecondary = ObsidianBg,
    secondaryContainer = DeepAmber,
    onSecondaryContainer = FrostWhite,
    tertiary = CalibratedEmerald,
    onTertiary = ObsidianBg,
    tertiaryContainer = DeepEmerald,
    onTertiaryContainer = FrostWhite,
    background = ObsidianBg,
    onBackground = FrostWhite,
    surface = GraphiteSurface,
    onSurface = FrostWhite,
    surfaceVariant = SlateSurfaceVariant,
    onSurfaceVariant = SteelMuted,
    outline = TitaniumBorder,
    error = WarningCrimson,
    onError = Color.White
)

private val ToolKitLightColorScheme = lightColorScheme(
    primary = CobaltAccent,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCDEEFF),
    onPrimaryContainer = InkSlate,
    secondary = WorkshopOrange,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE2D6),
    onSecondaryContainer = InkSlate,
    tertiary = ForestTeal,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD2F7E6),
    onTertiaryContainer = InkSlate,
    background = DaylightBg,
    onBackground = InkSlate,
    surface = CeramicSurface,
    onSurface = InkSlate,
    surfaceVariant = SoftSteelVariant,
    onSurfaceVariant = SlateSecondary,
    outline = Color(0xFFCBD5E1),
    error = Color(0xFFDC2626),
    onError = Color.White
)

val ToolKitShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun ToolKitTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> ToolKitDarkColorScheme
        else -> ToolKitLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = ToolKitTypography,
        shapes = ToolKitShapes,
        content = content
    )
}
