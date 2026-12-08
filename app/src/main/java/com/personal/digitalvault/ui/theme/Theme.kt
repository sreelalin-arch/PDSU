package com.personal.digitalvault.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

enum class Accent(val label: String, val color: Color) {
    Orange("Orange", Color(0xFFF2681C)),
    Blue("Blue", Color(0xFF4C7BD9)),
    Clay("Clay", Color(0xFFC9704F)),
    Plum("Plum", Color(0xFFA06BC0)),
    Forest("Forest", Color(0xFF3E8E6B))
}

enum class ThemeMode { System, Light, Dark }

@Composable
fun VaultTheme(accent: Accent, mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    val scheme = if (dark) {
        darkColorScheme(
            primary = accent.color,
            onPrimary = Color.White,
            secondary = Color(0xFFF2A33C),
            background = Color(0xFF1B1B1B),
            onBackground = Color(0xFFF3F0EA),
            surface = Color(0xFF1B1B1B),
            onSurface = Color(0xFFF3F0EA),
            surfaceVariant = Color(0xFF262626),
            onSurfaceVariant = Color(0xFF9A958C),
            outline = Color(0x33FFFFFF)
        )
    } else {
        lightColorScheme(
            primary = accent.color,
            onPrimary = Color.White,
            secondary = Color(0xFFB89B4A),
            background = Color(0xFFFAF6EC),
            onBackground = Color(0xFF2B2B2B),
            surface = Color(0xFFFAF6EC),
            onSurface = Color(0xFF2B2B2B),
            surfaceVariant = Color(0xFFEFE9DA),
            onSurfaceVariant = Color(0xFF6F675C),
            outline = Color(0x22000000)
        )
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
