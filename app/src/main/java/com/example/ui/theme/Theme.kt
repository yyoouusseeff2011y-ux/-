package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val BobiLightColorScheme = lightColorScheme(
    primary = BobiYellow,
    onPrimary = BobiEspresso,
    primaryContainer = BobiBeige,
    onPrimaryContainer = BobiEspresso,
    secondary = BobiLatte,
    onSecondary = BobiWhite,
    secondaryContainer = BobiBeigeSoft,
    onSecondaryContainer = BobiEspresso,
    tertiary = BobiBlush,
    onTertiary = BobiEspresso,
    background = BobiWhite,
    onBackground = BobiEspresso,
    surface = BobiWhite,
    onSurface = BobiEspresso,
    surfaceVariant = BobiBeige,
    onSurfaceVariant = BobiEspressoSoft,
    outline = BobiLatte,
    outlineVariant = BobiBeige,
    error = BobiEspresso,
    onError = BobiWhite,
    errorContainer = BobiBlush,
    onErrorContainer = BobiEspresso
)

private val BobiDarkColorScheme = darkColorScheme(
    primary = BobiYellow,
    onPrimary = BobiEspresso,
    primaryContainer = BobiDarkCard,
    onPrimaryContainer = BobiDarkText,
    secondary = BobiLatte,
    onSecondary = BobiEspresso,
    secondaryContainer = BobiDarkCard,
    onSecondaryContainer = BobiDarkText,
    tertiary = BobiBlush,
    onTertiary = BobiEspresso,
    background = BobiDarkBackground,
    onBackground = BobiDarkText,
    surface = BobiDarkSurface,
    onSurface = BobiDarkText,
    surfaceVariant = BobiDarkCard,
    onSurfaceVariant = BobiDarkMuted,
    outline = BobiLatte,
    outlineVariant = BobiDarkCard,
    error = BobiLatte,
    onError = BobiEspresso,
    errorContainer = BobiDarkCard,
    onErrorContainer = BobiBlush
)

val BobiShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp)
)

@Composable
fun BobiTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) BobiDarkColorScheme else BobiLightColorScheme,
        typography = BobiTypography,
        shapes = BobiShapes,
        content = content
    )
}
