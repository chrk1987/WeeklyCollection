package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val WeeklyCollectDarkColorScheme = darkColorScheme(
    primary = DualBlue,
    onPrimary = PureWhite,
    primaryContainer = DualBlueSoft,
    onPrimaryContainer = DualBlueText,
    secondary = DualEmerald,
    onSecondary = PureWhite,
    secondaryContainer = DualEmeraldSoft,
    onSecondaryContainer = DualEmeraldText,
    tertiary = DualBlueText,
    onTertiary = DarkBackground,
    tertiaryContainer = DarkSurfaceElevated,
    onTertiaryContainer = TextPrimary,
    background = DarkBackground,
    onBackground = TextPrimary,
    surface = DarkSurface,
    onSurface = TextPrimary,
    surfaceVariant = DarkSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLow = DarkSurfaceSubtle,
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkSurfaceElevated,
    outline = DarkBorder,
    outlineVariant = DarkBorder,
    error = StatusOverdueText,
    onError = PureWhite,
    errorContainer = StatusOverdueBg,
    onErrorContainer = StatusOverdueText
)

val WeeklyCollectShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun WeeklyCollectTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = WeeklyCollectDarkColorScheme,
        typography = WeeklyCollectTypography,
        shapes = WeeklyCollectShapes,
        content = content
    )
}
