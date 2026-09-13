package com.royorange.foodpiration.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class AppColors(
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val surfacePrimary: Color,
    val surfaceSecondary: Color,
    val surfaceTertiary: Color,
    val expiryExpired: Color,
    val expiryToday: Color,
    val expiryWeek: Color,
    val expiryMonth: Color,
    val expiryLater: Color,
    val expiryInactive: Color,
    val success: Color,
    val warning: Color,
    val glassRegular: Color,
    val glassStrong: Color,
    val glassBorder: Color,
    val glassHighlight: Color,
)

internal val LightAppColors = AppColors(
    textPrimary=Color(0xFF111827),textSecondary=Color(0xFF475569),textTertiary=Color(0xFF64748B),
    surfacePrimary=Color(0xFFFFFFFF),surfaceSecondary=Color(0xFFEDF3FC),surfaceTertiary=Color(0xFFE3EBF7),
    expiryExpired=Color(0xFFC62828),expiryToday=Color(0xFFB42318),expiryWeek=Color(0xFFB45309),expiryMonth=Color(0xFF8A5A00),expiryLater=Color(0xFF2563EB),expiryInactive=Color(0xFF64748B),
    success=Color(0xFF16794A),warning=Color(0xFFA45100),
    glassRegular=Color(0xB8FFFFFF),glassStrong=Color(0xDBFFFFFF),glassBorder=Color(0x94FFFFFF),glassHighlight=Color(0x61FFFFFF),
)

internal val DarkAppColors = AppColors(
    textPrimary=Color(0xFFF7F9FC),textSecondary=Color(0xFFC4CAD4),textTertiary=Color(0xFF9DA5B2),
    surfacePrimary=Color(0xFF171A21),surfaceSecondary=Color(0xFF252A34),surfaceTertiary=Color(0xFF303641),
    expiryExpired=Color(0xFFFFB4AB),expiryToday=Color(0xFFFFB4AB),expiryWeek=Color(0xFFFFB86B),expiryMonth=Color(0xFFE8C36A),expiryLater=Color(0xFFA9C7FF),expiryInactive=Color(0xFF9DA5B2),
    success=Color(0xFF75D7A5),warning=Color(0xFFFFB86B),
    glassRegular=Color(0xC720242C),glassStrong=Color(0xE620242C),glassBorder=Color(0x29FFFFFF),glassHighlight=Color(0x1AFFFFFF),
)

internal val LocalAppColors = staticCompositionLocalOf { LightAppColors }

object AppTheme {
    val colors: AppColors @Composable get() = LocalAppColors.current
}

object AppSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 24.dp
    val section = 32.dp
}

object AppRadii {
    val small = 12.dp
    val medium = 16.dp
    val large = 20.dp
    val xLarge = 24.dp
}

object AppSizes {
    val touch = 48.dp
    val iconSmall = 18.dp
    val icon = 24.dp
    val iconLarge = 32.dp
    val avatar = 56.dp
    val control = 52.dp
    val controlLarge = 56.dp
    val topBar = 56.dp
    val cardMinHeight = 92.dp
}
