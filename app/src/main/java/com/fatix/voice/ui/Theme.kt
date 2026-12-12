package com.fatix.voice.ui

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

val Navy = Color(0xFF0B1020)
val Blue = Color(0xFF2F6BFF)
val Cyan = Color(0xFF22D3EE)
val Purple = Color(0xFF8B5CF6)
val BrandBrush = Brush.horizontalGradient(listOf(Blue, Purple))

private val Dark = darkColorScheme(
    primary = Blue, onPrimary = Color.White, secondary = Cyan, onSecondary = Navy,
    tertiary = Purple, background = Navy, onBackground = Color(0xFFE8ECFF),
    surface = Color(0xFF121A33), onSurface = Color(0xFFE8ECFF),
    surfaceVariant = Color(0xFF1B2547), onSurfaceVariant = Color(0xFF9AA6CF),
    outline = Color(0xFF34406B), primaryContainer = Color(0xFF1E3A8A), onPrimaryContainer = Color.White,
    secondaryContainer = Color(0xFF22305F), onSecondaryContainer = Color(0xFFD6E0FF),
    error = Color(0xFFFF6B7A), errorContainer = Color(0xFF4A1620), onErrorContainer = Color(0xFFFFD9DD)
)

private val Light = lightColorScheme(
    primary = Color(0xFF1F54E0), secondary = Color(0xFF0891B2), tertiary = Color(0xFF7C3AED),
    background = Color(0xFFF4F6FF), surface = Color.White, surfaceVariant = Color(0xFFE6EBFF),
    onSurfaceVariant = Color(0xFF45507A), secondaryContainer = Color(0xFFD6E0FF)
)

@Composable
fun FatiTheme(dark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) Dark else Light, content = content)
}
