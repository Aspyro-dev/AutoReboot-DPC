package com.example.autoreboot.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val light = lightColorScheme(
    primary = Color(0xFF006A57),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC1F7E4),
    onPrimaryContainer = Color(0xFF005340),
    background = Color(0xFFF0F4F4),
    surface = Color.White,
    onSurface = Color(0xFF142529),
    onSurfaceVariant = Color(0xFF4F6266),
    outline = Color(0xFF647878),
    outlineVariant = Color(0xFFD8E1E0),
    surfaceVariant = Color(0xFFE0E9E8),
    surfaceContainerHighest = Color(0xFFE0E9E8),
)

private val dark = darkColorScheme(
    primary = Color(0xFF75E5C5),
    onPrimary = Color(0xFF00382D),
    primaryContainer = Color(0xFF124C41),
    onPrimaryContainer = Color(0xFFACF7DB),
    background = Color(0xFF0C1317),
    surface = Color(0xFF182327),
    onSurface = Color(0xFFEDF6F4),
    onSurfaceVariant = Color(0xFFABC0C1),
    outline = Color(0xFF829699),
    outlineVariant = Color(0xFF354548),
    surfaceVariant = Color(0xFF28373B),
    surfaceContainerHighest = Color(0xFF34464A),
)

@Composable
fun AutoRebootTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (darkTheme) dark else light, content = content)
}
