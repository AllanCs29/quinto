package com.example.routineapp.ui.theme

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color

private val LightScheme = lightColorScheme(
    primary = Olive,
    onPrimary = Color.White,
    secondary = Sage,
    background = Cloud,
    surface = Mist,
    onBackground = Color(0xFF111111),
    onSurface = Color(0xFF111111)
)

private val DarkScheme = darkColorScheme(
    primary = Olive,
    onPrimary = Color.White,
    secondary = Sage,
    background = Graphite,
    surface = Smoke,
    onBackground = Color(0xFFECECEC),
    onSurface = Color(0xFFECECEC)
)

@Composable
fun RoutineTheme(dark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) DarkScheme else LightScheme, content = content)
}
