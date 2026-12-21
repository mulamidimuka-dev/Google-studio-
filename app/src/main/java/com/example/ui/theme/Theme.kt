package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val BgsDarkColorScheme = darkColorScheme(
    primary = BgsIceBlue,
    onPrimary = BgsGraphiteBg,
    primaryContainer = BgsIceContainer,
    onPrimaryContainer = BgsIceBlueBright,
    secondary = BgsGold,
    onSecondary = BgsGraphiteBg,
    secondaryContainer = BgsGoldContainer,
    onSecondaryContainer = BgsGold,
    tertiary = BgsInfo,
    onTertiary = BgsGraphiteBg,
    background = BgsGraphiteBg,
    onBackground = BgsTextPrimary,
    surface = BgsSurface,
    onSurface = BgsTextPrimary,
    surfaceVariant = BgsSurfaceElevated,
    onSurfaceVariant = BgsTextSecondary,
    surfaceContainerLowest = BgsBlack,
    surfaceContainerLow = BgsGraphiteBg,
    surfaceContainer = BgsSurface,
    surfaceContainerHigh = BgsSurfaceElevated,
    surfaceContainerHighest = BgsSurfaceHigh,
    outline = BgsBorder,
    outlineVariant = BgsBorderSubtle,
    error = BgsError,
    onError = BgsGraphiteBg,
    errorContainer = BgsErrorBg,
    onErrorContainer = BgsError
)

private val BgsShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun BgsCommandCoreTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = BgsDarkColorScheme,
        typography = BgsTypography,
        shapes = BgsShapes,
        content = content
    )
}
