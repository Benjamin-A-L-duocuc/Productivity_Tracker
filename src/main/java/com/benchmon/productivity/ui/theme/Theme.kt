package com.benchmon.productivity.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val ForestGreen = Color(0xFF2F6B4F)
private val DeepForest = Color(0xFF143A26)
private val LeafMist = Color(0xFFD8ECDE)
private val Moss = Color(0xFF5B7F63)
private val PaleSage = Color(0xFFE5F0E3)
private val HarvestOrange = Color(0xFFF29720)
private val Sunwash = Color(0xFFFFE7C2)
private val ToastedBrown = Color(0xFF4A2A00)
private val Cream = Color(0xFFF7F4E9)
private val Paper = Color(0xFFFFFDF6)
private val Ink = Color(0xFF1E2A1F)
private val Bark = Color(0xFF565B4E)
private val Sand = Color(0xFFE9E5D6)
private val Pebble = Color(0xFF8D9284)
private val SoftStone = Color(0xFFD6D2C2)

private val ForestColors = lightColorScheme(
    primary = ForestGreen,
    onPrimary = Color.White,
    primaryContainer = LeafMist,
    onPrimaryContainer = DeepForest,
    secondary = Moss,
    onSecondary = Color.White,
    secondaryContainer = PaleSage,
    onSecondaryContainer = DeepForest,
    tertiary = HarvestOrange,
    onTertiary = ToastedBrown,
    tertiaryContainer = Sunwash,
    onTertiaryContainer = ToastedBrown,
    background = Cream,
    onBackground = Ink,
    surface = Paper,
    onSurface = Ink,
    surfaceVariant = Sand,
    onSurfaceVariant = Bark,
    surfaceDim = Color(0xFFE3DFCE),
    surfaceBright = Paper,
    surfaceContainerLowest = Color(0xFFFFFEF9),
    surfaceContainerLow = Color(0xFFFBF8EE),
    surfaceContainer = Color(0xFFF3EFE2),
    surfaceContainerHigh = Color(0xFFEDE8D9),
    surfaceContainerHighest = Color(0xFFE7E2D1),
    surfaceTint = ForestGreen,
    outline = Pebble,
    outlineVariant = SoftStone,
)

private val ForestShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(26.dp),
)

@Composable
fun ProductivityTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ForestColors,
        shapes = ForestShapes,
        content = content,
    )
}
