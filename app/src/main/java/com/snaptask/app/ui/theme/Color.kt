package com.snaptask.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class SnapTaskColors(
    val bg: Color,
    val surface: Color,
    val elevated: Color,
    val border: Color,
    val borderHighlight: Color,
    val text: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val flash: Color,
    val onFlash: Color,
    val accentSoft: Color,
    val done: Color,
    val doneSoft: Color,
    val urgent: Color,
    val onUrgent: Color,
    val urgentSoft: Color,
    val warning: Color,
    val bubble: Color,
    val dock: Color,
    val hm0: Color,
    val hm1: Color,
    val hm2: Color,
    val hm3: Color,
    val hm4: Color,
    val hmBorder: Color
) {
    val isDark: Boolean
        get() = bg.red < 0.5f
}

// WCAG AA verified tokens matching the approved Vermilion Paper preview (Light).
// #FFFDF9 on #CC321B = 5.12:1; #171513 on #F7F3EC = 16.5:1; #6E675F on #FFFDF9 = 5.52:1.
val LightSnapTaskColors = SnapTaskColors(
    bg = Color(0xFFF7F3EC),
    surface = Color(0xFFFFFDF9),
    elevated = Color(0xFFEFE9DE),
    border = Color(0xFFE4DCD0),
    borderHighlight = Color(0xFFD0C6B6),
    text = Color(0xFF171513),
    textSecondary = Color(0xFF5E5850),
    textMuted = Color(0xFF6E675F),
    flash = Color(0xFFCC321B),
    onFlash = Color(0xFFFFFDF9),
    accentSoft = Color(0x1CCC321B),
    done = Color(0xFF1E6B4B),
    doneSoft = Color(0x1F1E6B4B),
    urgent = Color(0xFFB92B16),
    onUrgent = Color(0xFFFFFDF9),
    urgentSoft = Color(0x1FB92B16),
    warning = Color(0xFF9A5B00),
    bubble = Color(0xC2171513),
    dock = Color(0xFCFFFDF9),
    hm0 = Color(0xFFEAE4D8),
    hm1 = Color(0xFFF2B5AA),
    hm2 = Color(0xFFE87D6A),
    hm3 = Color(0xFFCC321B),
    hm4 = Color(0xFF96200E),
    hmBorder = Color(0x1F171513)
)

// WCAG AA verified tokens matching the approved Deep Ink preview (Dark).
// #120B09 on #EE5236 = 5.81:1; #F7F3EC on #11100E = 17.2:1; #968E84 on #1C1917 = 5.25:1.
val DarkSnapTaskColors = SnapTaskColors(
    bg = Color(0xFF11100E),
    surface = Color(0xFF1C1917),
    elevated = Color(0xFF26221F),
    border = Color(0xFF302B27),
    borderHighlight = Color(0xFF474039),
    text = Color(0xFFF7F3EC),
    textSecondary = Color(0xFFACA49A),
    textMuted = Color(0xFF968E84),
    flash = Color(0xFFEE5236),
    onFlash = Color(0xFF120B09),
    accentSoft = Color(0x29EE5236),
    done = Color(0xFF4DC491),
    doneSoft = Color(0x264DC491),
    urgent = Color(0xFFFF6B54),
    onUrgent = Color(0xFF120B09),
    urgentSoft = Color(0x29FF6B54),
    warning = Color(0xFFF5B841),
    bubble = Color(0xC211100E),
    dock = Color(0xFC1C1917),
    hm0 = Color(0xFF24201D),
    hm1 = Color(0xFF542820),
    hm2 = Color(0xFF8C3526),
    hm3 = Color(0xFFC94530),
    hm4 = Color(0xFFEE5236),
    hmBorder = Color(0x14FFFFFF)
)

val LocalSnapTaskColors = staticCompositionLocalOf { LightSnapTaskColors }

val MaterialTheme.snapColors: SnapTaskColors
    @Composable
    @ReadOnlyComposable
    get() = LocalSnapTaskColors.current
