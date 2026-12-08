package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val BountyScopeDarkColors = darkColorScheme(
    primary = CyberEmerald,
    onPrimary = Color(0xFF032219),
    primaryContainer = CyberEmeraldContainer,
    onPrimaryContainer = CyberEmeraldBright,
    secondary = ElectricCyan,
    onSecondary = Color(0xFF041E2B),
    secondaryContainer = ElectricCyanContainer,
    onSecondaryContainer = Color(0xFFBAE6FD),
    tertiary = AmberWarning,
    onTertiary = Color(0xFF281700),
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = Color(0xFFFDE68A),
    error = CrimsonAlert,
    onError = Color.White,
    errorContainer = CrimsonContainer,
    onErrorContainer = Color(0xFFFECACA),
    background = ObsidianBg,
    onBackground = SlateTextPrimary,
    surface = CarbonSurface,
    onSurface = SlateTextPrimary,
    surfaceVariant = CarbonElevated,
    onSurfaceVariant = SlateTextSecondary,
    outline = CarbonBorder,
    outlineVariant = Color(0xFF1E293B)
)

private val BountyScopeLightColors = lightColorScheme(
    primary = LightEmerald,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD1FAE5),
    onPrimaryContainer = Color(0xFF065F46),
    secondary = LightCyan,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF075985),
    tertiary = AmberWarning,
    onTertiary = Color.White,
    error = CrimsonAlert,
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF991B1B),
    background = LightBg,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    outline = Color(0xFFCBD5E1),
    outlineVariant = Color(0xFFE2E8F0)
)

val BountyScopeShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun BountyScopeTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme || isSystemInDarkTheme()) {
        BountyScopeDarkColors
    } else {
        BountyScopeLightColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = BountyScopeTypography,
        shapes = BountyScopeShapes,
        content = content
    )
}
