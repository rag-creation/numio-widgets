package com.rr.numio.widgets.ui

import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** The official Numio palette. */
@Composable
fun WidgetsTheme(content: @Composable () -> Unit) {
    val colors = if (isSystemInDarkTheme()) darkColorScheme(
        primary = Color(0xFFFFC21A), onPrimary = Color(0xFF1A1400),
        secondaryContainer = Color(0xFFFFC21A), onSecondaryContainer = Color(0xFF1A1400),
        background = Color(0xFF0F0F0E), onBackground = Color(0xFFF1EEE6),
        surface = Color(0xFF0F0F0E), onSurface = Color(0xFFF1EEE6),
        surfaceVariant = Color(0xFF1D1C1A), onSurfaceVariant = Color(0xFFB3AEA2),
        surfaceContainerHigh = Color(0xFF1D1C1A),
        tertiary = Color(0xFFFFC21A), outline = Color(0xFF3A3833)
    ) else lightColorScheme(
        primary = Color(0xFFE9A800), onPrimary = Color(0xFF1A1400),
        secondaryContainer = Color(0xFFE9A800), onSecondaryContainer = Color(0xFF1A1400),
        background = Color(0xFFF6F4EE), onBackground = Color(0xFF191815),
        surface = Color(0xFFF6F4EE), onSurface = Color(0xFF191815),
        surfaceVariant = Color(0xFFEAE6DB), onSurfaceVariant = Color(0xFF5F5B51),
        surfaceContainerHigh = Color(0xFFF6F4EE),
        tertiary = Color(0xFF7A5600), outline = Color(0xFFCBC5B6)
    )
    MaterialTheme(colorScheme = colors, shapes = Shapes(extraSmall = RoundedCornerShape(18.dp)), content = content)
}
