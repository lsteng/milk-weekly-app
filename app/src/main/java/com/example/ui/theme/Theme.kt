package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val MilkLightColorScheme = lightColorScheme(
    primary = DairyBlue,
    onPrimary = MilkWhite,
    primaryContainer = DairyBlueSoft,
    onPrimaryContainer = DairyBlueInk,
    secondary = ButterYellow,
    onSecondary = MilkWhite,
    secondaryContainer = ButterYellowSoft,
    onSecondaryContainer = ButterYellowDeep,
    tertiary = PastureMint,
    onTertiary = MilkWhite,
    tertiaryContainer = PastureMintSoft,
    onTertiaryContainer = PastureMintInk,
    background = MilkCanvas,
    onBackground = InkPrimary,
    surface = MilkWhite,
    onSurface = InkPrimary,
    surfaceVariant = MilkSurfaceLow,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = MilkWhite,
    surfaceContainerLow = MilkSurfaceLow,
    surfaceContainer = MilkSurfaceContainer,
    outline = OutlineMist,
    outlineVariant = OutlineSoft,
    error = ErrorCoral,
    onError = MilkWhite,
    errorContainer = ErrorCoralSoft,
    onErrorContainer = ErrorCoral,
)

val MilkShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun MilkWeeklyTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = MilkLightColorScheme,
        typography = MilkTypography,
        shapes = MilkShapes,
        content = content,
    )
}
