package com.tether.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val TetherDarkColorScheme = darkColorScheme(
    primary = TetherTeal,
    onPrimary = Color.Black,
    background = TetherBg,
    onBackground = TetherTextPrimary,
    surface = TetherSurface,
    onSurface = TetherTextPrimary,
    secondary = TetherTeal
)

@Composable
fun TetherTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TetherDarkColorScheme,
        content = content
    )
}
