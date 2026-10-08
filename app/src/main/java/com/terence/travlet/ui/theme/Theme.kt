package com.terence.travlet.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val TravletColors = lightColorScheme(
    primary = Ink,
    onPrimary = Paper,
    background = Mist,
    onBackground = Ink,
    surface = Paper,
    onSurface = Ink,
    onSurfaceVariant = Slate,
    outline = Line,
    outlineVariant = Line,
)

@Composable
fun TravletTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TravletColors,
        typography = Typography,
        content = content,
    )
}
