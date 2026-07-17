package fr.pathfinder.companion.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF7A2E2E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDAD6),
    secondary = Color(0xFF745B2F),
    secondaryContainer = Color(0xFFFFDEA5),
    tertiary = Color(0xFF3E6654),
    background = Color(0xFFFFF8F5),
    surface = Color(0xFFFFF8F5),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFFB4AB),
    primaryContainer = Color(0xFF5F1518),
    secondary = Color(0xFFE4C18D),
    tertiary = Color(0xFFA5D0B8),
)

@Composable
fun PathfinderTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors, typography = Typography(), content = content)
}

