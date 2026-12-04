package com.xupertv.androidtv.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

enum class AppThemePreset(
    val id: String,
    val label: String,
    val primary: Color,
    val warm: Color,
    val deep: Color,
    val dark: Color,
    val highlight: Color,
    val badgeBg: Color
) {
    CRIMSON(
        id = "CRIMSON",
        label = "Carmesí DEATH",
        primary = Color(0xFFE50914),
        warm = Color(0xFFFF2A36),
        deep = Color(0xFFB20710),
        dark = Color(0xFF7A040B),
        highlight = Color(0xFFFF5C66),
        badgeBg = Color(0xFF330A0D)
    ),
    GOLD(
        id = "GOLD",
        label = "Dorado Cine",
        primary = Color(0xFFE4A434),
        warm = Color(0xFFF0B954),
        deep = Color(0xFFC8912F),
        dark = Color(0xFF8C6318),
        highlight = Color(0xFFF5D08A),
        badgeBg = Color(0xFF33250B)
    ),
    CYBER(
        id = "CYBER",
        label = "Cyber Neón",
        primary = Color(0xFF06B6D4),
        warm = Color(0xFF22D3EE),
        deep = Color(0xFF0891B2),
        dark = Color(0xFF155E75),
        highlight = Color(0xFF67E8F9),
        badgeBg = Color(0xFF082F3A)
    ),
    PURPLE(
        id = "PURPLE",
        label = "Púrpura OLED",
        primary = Color(0xFF9333EA),
        warm = Color(0xFFA855F7),
        deep = Color(0xFF7E22CE),
        dark = Color(0xFF581C87),
        highlight = Color(0xFFD8B4FE),
        badgeBg = Color(0xFF2A0D45)
    );

    companion object {
        fun fromId(id: String?): AppThemePreset =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: CRIMSON
    }
}

object XuperColors {
    val BgBlack = Color(0xFF060608)
    val BgCanvas = Color(0xFF0B0B0E)
    val SurfaceRail = Color(0xFF101014)
    val SurfaceCard = Color(0xFF17171D)
    val SurfaceElevated = Color(0xFF23232C)
    val BorderSubtle = Color(0xFF2B2B35)

    // Reactive theme accent tokens (automatically recompose entire UI on preset change)
    var currentPreset by mutableStateOf(AppThemePreset.CRIMSON)
        private set

    var GoldPrimary by mutableStateOf(AppThemePreset.CRIMSON.primary)
        private set
    var GoldWarm by mutableStateOf(AppThemePreset.CRIMSON.warm)
        private set
    var GoldDeep by mutableStateOf(AppThemePreset.CRIMSON.deep)
        private set
    var GoldDark by mutableStateOf(AppThemePreset.CRIMSON.dark)
        private set
    var GoldHighlight by mutableStateOf(AppThemePreset.CRIMSON.highlight)
        private set
    var GoldBadgeBg by mutableStateOf(AppThemePreset.CRIMSON.badgeBg)
        private set

    fun applyPreset(preset: AppThemePreset) {
        currentPreset = preset
        GoldPrimary = preset.primary
        GoldWarm = preset.warm
        GoldDeep = preset.deep
        GoldDark = preset.dark
        GoldHighlight = preset.highlight
        GoldBadgeBg = preset.badgeBg
    }

    val StarGold = Color(0xFFFACC15)
    val LiveRed = Color(0xFFFF1744)
    val FocusWhite = Color(0xFFFFFFFF)

    val TextPrimary = Color(0xFFF8F8FA)
    val TextWarm = Color(0xFFD4D4DC)
    val TextSecondary = Color(0xFFA1A1AA)
    val TextMuted = Color(0xFF71717A)
}

val XuperDarkColorScheme = darkColorScheme(
    primary = AppThemePreset.CRIMSON.primary,
    onPrimary = Color.White,
    secondary = AppThemePreset.CRIMSON.warm,
    onSecondary = Color.White,
    tertiary = AppThemePreset.CRIMSON.highlight,
    background = XuperColors.BgCanvas,
    onBackground = XuperColors.TextPrimary,
    surface = XuperColors.SurfaceCard,
    onSurface = XuperColors.TextPrimary,
    surfaceVariant = XuperColors.SurfaceElevated,
    onSurfaceVariant = XuperColors.TextSecondary,
    outline = XuperColors.BorderSubtle
)
