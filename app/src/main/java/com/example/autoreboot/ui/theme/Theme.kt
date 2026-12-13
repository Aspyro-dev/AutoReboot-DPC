package com.example.autoreboot.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import com.example.autoreboot.R

@Composable
fun AutoRebootTheme(content: @Composable () -> Unit) {
    val accent = colorResource(R.color.accent_red)
    val colors = remember(accent) {
        darkColorScheme(
            primary = accent,
            onPrimary = Color.Black,
            primaryContainer = Color(0xFF2D080B),
            onPrimaryContainer = Color(0xFFFFA09F),
            background = Color.Black,
            onBackground = Color.White,
            surface = Color(0xFF101012),
            surfaceTint = accent,
            onSurface = Color(0xFFFAF9FB),
            onSurfaceVariant = Color(0xFFBDBCC0),
            outline = Color(0xFF918B94),
            outlineVariant = Color(0xFF2C2B2F),
            surfaceVariant = Color(0xFF211F24),
            surfaceContainerHighest = Color(0xFF302D33),
            error = Color(0xFFFF947F),
        )
    }
    MaterialTheme(colorScheme = colors, content = content)
}
