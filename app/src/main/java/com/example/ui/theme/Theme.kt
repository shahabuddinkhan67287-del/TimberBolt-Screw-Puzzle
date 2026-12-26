package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val TimberBoltColorScheme = darkColorScheme(
    primary = WorkshopBrass,
    onPrimary = WorkshopEspresso,
    primaryContainer = WorkshopWalnut,
    onPrimaryContainer = WorkshopBrassBright,
    secondary = WorkshopCopper,
    onSecondary = WorkshopCream,
    secondaryContainer = WorkshopWalnutDark,
    onSecondaryContainer = WorkshopOakLight,
    tertiary = WorkshopSage,
    onTertiary = WorkshopCream,
    background = WorkshopEspresso,
    onBackground = WorkshopCream,
    surface = WorkshopWalnutDark,
    onSurface = WorkshopCream,
    surfaceVariant = WorkshopWalnut,
    onSurfaceVariant = WorkshopMutedText,
    outline = WorkshopCardBorder,
    error = WorkshopCrimson,
    onError = WorkshopCream
)

val TimberBoltShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun TimberBoltTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = TimberBoltColorScheme,
        typography = Typography,
        shapes = TimberBoltShapes,
        content = content
    )
}
