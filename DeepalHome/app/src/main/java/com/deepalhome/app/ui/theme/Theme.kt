package com.deepalhome.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Good = Color(0xFF34C77B)
val Caution = Color(0xFFFFB020)
val Danger = Color(0xFFFF5A5F)
val Charging = Color(0xFF3DA9FC)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF6CC4FF),
    onPrimary = Color(0xFF002A45),
    primaryContainer = Color(0xFF0F3B5C),
    onPrimaryContainer = Color(0xFFCDE8FF),
    secondary = Color(0xFF9DB7CC),
    background = Color(0xFF0B1117),
    onBackground = Color(0xFFE2E8EE),
    surface = Color(0xFF0B1117),
    onSurface = Color(0xFFE2E8EE),
    surfaceVariant = Color(0xFF18222C),
    onSurfaceVariant = Color(0xFFA8B6C3),
    surfaceContainer = Color(0xFF131C25),
    surfaceContainerHigh = Color(0xFF1A2530),
    outline = Color(0xFF3A4856),
    error = Danger,
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF00629B),
    primaryContainer = Color(0xFFCDE5FF),
    onPrimaryContainer = Color(0xFF001D33),
    background = Color(0xFFF6F8FA),
    surface = Color(0xFFF6F8FA),
    surfaceVariant = Color(0xFFE3E9EF),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFEEF2F6),
    error = Color(0xFFC62828),
)

@Composable
fun DeepalTheme(dark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, content = content)
}
