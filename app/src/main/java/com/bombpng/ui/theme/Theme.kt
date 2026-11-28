package com.bombpng.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Felt = Color(0xFF0B3D2E)
val FeltLight = Color(0xFF1B6148)
val Gold = Color(0xFFFFC107)
val BombRed = Color(0xFFD32F2F)

private val Scheme = darkColorScheme(
    primary = Gold,
    onPrimary = Color.Black,
    secondary = BombRed,
    background = Felt,
    surface = Color(0xFF13503C),
    surfaceVariant = FeltLight,
    onBackground = Color.White,
    onSurface = Color.White
)

@Composable
fun BombPngTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme, content = content)
}
