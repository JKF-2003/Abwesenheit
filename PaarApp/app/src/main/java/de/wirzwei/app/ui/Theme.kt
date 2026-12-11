package de.wirzwei.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Rose = Color(0xFFE0245E)
val RoseLight = Color(0xFFFF8FA8)

private val Light = lightColorScheme(
    primary = Rose,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFD9DF),
    onPrimaryContainer = Color(0xFF3F0017),
    secondary = Color(0xFF8E4A5A),
    secondaryContainer = Color(0xFFFFE4E9),
    background = Color(0xFFFFF8F7),
    surface = Color(0xFFFFF8F7),
    surfaceVariant = Color(0xFFF7E1E4),
)

private val Dark = darkColorScheme(
    primary = RoseLight,
    onPrimary = Color(0xFF5E0B26),
    primaryContainer = Color(0xFF8A1B3E),
    onPrimaryContainer = Color(0xFFFFD9DF),
    secondary = Color(0xFFE3BDC5),
    secondaryContainer = Color(0xFF5B3540),
)

@Composable
fun WirZweiTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
}
