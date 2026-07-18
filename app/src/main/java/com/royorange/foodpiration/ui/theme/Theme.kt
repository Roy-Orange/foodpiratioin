package com.royorange.foodpiration.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

enum class AppThemeMode { SYSTEM, LIGHT, DARK }

private val LightColors = lightColorScheme(
    primary = Color(0xFFAD5638),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDBCC),
    onPrimaryContainer = Color(0xFF5B1A08),
    secondary = Color(0xFF7D5D4E),
    secondaryContainer = Color(0xFFFFDBCA),
    tertiary = Color(0xFF6D6542),
    background = Color(0xFFFFF8F3),
    surface = Color(0xFFFFFBF8),
    surfaceVariant = Color(0xFFF5E7DF),
    outline = Color(0xFFB7A298),
    error = Color(0xFFBA1A1A),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFFB59A), onPrimary = Color(0xFF63210B),
    primaryContainer = Color(0xFF87391F), onPrimaryContainer = Color(0xFFFFDBCC),
    secondary = Color(0xFFE9BFAE), secondaryContainer = Color(0xFF5C4035),
    tertiary = Color(0xFFD7CB91), background = Color(0xFF1E1714),
    surface = Color(0xFF261D19), surfaceVariant = Color(0xFF3A2E29),
    outline = Color(0xFFA99186), error = Color(0xFFFFB4AB),
)

@Composable
fun FoodpirationTheme(mode: AppThemeMode = AppThemeMode.SYSTEM, content: @Composable () -> Unit) {
    val dark = when (mode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        typography = Typography(), content = content,
    )
}
