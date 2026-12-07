package com.ilactakip.app

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF0E7C86),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD3F0F2),
    onPrimaryContainer = Color(0xFF00363B),
    secondaryContainer = Color(0xFFE3F1F2),
    onSecondaryContainer = Color(0xFF0B3A3E),
    tertiaryContainer = Color(0xFFFFE3D6),
    onTertiaryContainer = Color(0xFF5A1D05),
    background = Color(0xFFF4F9F9),
    onBackground = Color(0xFF111C1D),
    surface = Color.White,
    onSurface = Color(0xFF111C1D),
    surfaceVariant = Color(0xFFE4EDEE),
    onSurfaceVariant = Color(0xFF4A5B5D),
    error = Color(0xFFC62828),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF5FD0D8),
    onPrimary = Color(0xFF00363B),
    primaryContainer = Color(0xFF0B4F55),
    onPrimaryContainer = Color(0xFFD3F0F2),
    secondaryContainer = Color(0xFF1E3A3D),
    onSecondaryContainer = Color(0xFFD3EEF0),
    tertiaryContainer = Color(0xFF6B2A10),
    onTertiaryContainer = Color(0xFFFFDBCB),
    background = Color(0xFF0F1718),
    onBackground = Color(0xFFE0ECED),
    surface = Color(0xFF172325),
    onSurface = Color(0xFFE0ECED),
    surfaceVariant = Color(0xFF253538),
    onSurfaceVariant = Color(0xFFB3C6C8),
    error = Color(0xFFFF8A80),
)

/** 0 = sistem, 1 = açık, 2 = koyu */
object ThemeState {
    var mode by mutableIntStateOf(0)
}

@Composable
fun IlacTheme(content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    remember { ThemeState.mode = Prefs.theme(ctx); true }
    val dark = when (ThemeState.mode) {
        1 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        content = content
    )
}
