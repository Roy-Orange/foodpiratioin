package com.royorange.foodpiration.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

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
    onSurface = Color(0xFF111827),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFCBD5E1),
    error = Color(0xFFC62828), onError = Color.White,
    scrim = Color(0x520F172A),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFA9C7FF), onPrimary = Color(0xFF003062),
    primaryContainer = Color(0xFF16477F), onPrimaryContainer = Color(0xFFD7E3FF),
    secondary = Color(0xFFB8C8E8), secondaryContainer = Color(0xFF34445F),
    tertiary = Color(0xFFBBC8E3), background = Color(0xFF10131A),
    surface = Color(0xFF171A21), surfaceVariant = Color(0xFF252A34),
    onSurface = Color(0xFFF7F9FC), onSurfaceVariant = Color(0xFFC4CAD4),
    outline = Color(0xFF8D9199), error = Color(0xFFFFB4AB), onError = Color(0xFF68000A),
    scrim = Color(0x7A000000),
)

private val AppTypography=Typography(
    displaySmall=Typography().displaySmall.copy(fontSize=34.sp,lineHeight=41.sp,fontWeight=FontWeight.Bold),
    headlineMedium=Typography().headlineMedium.copy(fontSize=28.sp,lineHeight=34.sp,fontWeight=FontWeight.Bold),
    headlineSmall=Typography().headlineSmall.copy(fontSize=22.sp,lineHeight=28.sp,fontWeight=FontWeight.Bold),
    titleLarge=Typography().titleLarge.copy(fontSize=20.sp,lineHeight=25.sp,fontWeight=FontWeight.SemiBold),
    titleMedium=Typography().titleMedium.copy(fontSize=17.sp,lineHeight=22.sp,fontWeight=FontWeight.SemiBold),
    titleSmall=Typography().titleSmall.copy(fontSize=16.sp,lineHeight=22.sp,fontWeight=FontWeight.Medium),
    bodyLarge=Typography().bodyLarge.copy(fontSize=17.sp,lineHeight=24.sp,fontWeight=FontWeight.Normal),
    bodyMedium=Typography().bodyMedium.copy(fontSize=15.sp,lineHeight=20.sp,fontWeight=FontWeight.Normal),
    bodySmall=Typography().bodySmall.copy(fontSize=13.sp,lineHeight=18.sp,fontWeight=FontWeight.Normal),
    labelLarge=Typography().labelLarge.copy(fontSize=16.sp,lineHeight=22.sp,fontWeight=FontWeight.Medium),
    labelMedium=Typography().labelMedium.copy(fontSize=13.sp,lineHeight=18.sp,fontWeight=FontWeight.Normal),
    labelSmall=Typography().labelSmall.copy(fontSize=12.sp,lineHeight=16.sp,fontWeight=FontWeight.Medium),
)

@Composable
fun FoodpirationTheme(mode: AppThemeMode = AppThemeMode.SYSTEM, content: @Composable () -> Unit) {
    val dark = when (mode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }
    CompositionLocalProvider(LocalAppColors provides if(dark)DarkAppColors else LightAppColors){MaterialTheme(colorScheme=if(dark)DarkColors else LightColors,typography=AppTypography,content=content)}
}
