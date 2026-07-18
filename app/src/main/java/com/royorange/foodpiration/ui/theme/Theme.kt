package com.royorange.foodpiration.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

enum class AppThemeMode { SYSTEM, LIGHT, DARK }

private val LightColors = lightColorScheme(
    primary = Color(0xFF2563EB),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF163B7A),
    secondary = Color(0xFF4F6B94),
    secondaryContainer = Color(0xFFDCE8FA),
    tertiary = Color(0xFF506789),
    background = Color(0xFFF6F9FF),
    surface = Color.White,
    surfaceVariant = Color(0xFFEDF3FC),
    outline = Color(0xFFCBD5E1),
    error = Color(0xFFDC2626),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFA9C7FF), onPrimary = Color(0xFF003062),
    primaryContainer = Color(0xFF16477F), onPrimaryContainer = Color(0xFFD7E3FF),
    secondary = Color(0xFFB8C8E8), secondaryContainer = Color(0xFF34445F),
    tertiary = Color(0xFFBBC8E3), background = Color(0xFF10131A),
    surface = Color(0xFF171A21), surfaceVariant = Color(0xFF252A34),
    outline = Color(0xFF8D9199), error = Color(0xFFFFB4AB),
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
