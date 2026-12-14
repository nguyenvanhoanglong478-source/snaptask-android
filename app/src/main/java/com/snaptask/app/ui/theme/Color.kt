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

// WCAG AA verified tokens for Vermilion Paper light theme (default daylight editorial paper).
// #FFFDF9 on #CC321B = 5.12:1; #181614 on #F7F4EE = 16.4:1; #6B655B on #FFFDF9 = 5.6:1.
val LightSnapTaskColors = SnapTaskColors(
    bg = Color(0xFFF7F4EE),
    surface = Color(0xFFFFFDF9),
    elevated = Color(0xFFEFEAE0),
    border = Color(0xFFE2DCD0),
    borderHighlight = Color(0xFFCEC6B7),
    text = Color(0xFF181614),
    textSecondary = Color(0xFF5A554D),
    textMuted = Color(0xFF6B655B),
    flash = Color(0xFFCC321B),
    onFlash = Color(0xFFFFFDF9),
    accentSoft = Color(0x1CCC321B),
    done = Color(0xFF1E6B4B),
    doneSoft = Color(0x1F1E6B4B),
    urgent = Color(0xFFB92B16),
    onUrgent = Color(0xFFFFFDF9),
    urgentSoft = Color(0x1FB92B16),
    warning = Color(0xFF9A5B00),
    bubble = Color(0xC2181614),
    dock = Color(0xFCFFFDF9),
    hm0 = Color(0xFFEAE4D8),
    hm1 = Color(0xFFF2B5AA),
    hm2 = Color(0xFFE87D6A),
    hm3 = Color(0xFFCC321B),
    hm4 = Color(0xFF96200E),
    hmBorder = Color(0x1F181614)
)

// WCAG AA verified tokens for Vermilion Paper dark theme (warm charcoal paper).
// #140D0B on #F05238 = 5.32:1; #F5F1E9 on #151311 = 16.5:1; #999186 on #1F1C19 = 5.4:1.
val DarkSnapTaskColors = SnapTaskColors(
    bg = Color(0xFF151311),
    surface = Color(0xFF1F1C19),
    elevated = Color(0xFF2A2622),
    border = Color(0xFF39342E),
    borderHighlight = Color(0xFF4F4840),
    text = Color(0xFFF5F1E9),
    textSecondary = Color(0xFFB6AFA4),
    textMuted = Color(0xFF999186),
    flash = Color(0xFFF05238),
    onFlash = Color(0xFF140D0B),
    accentSoft = Color(0x29F05238),
    done = Color(0xFF4DC491),
    doneSoft = Color(0x264DC491),
    urgent = Color(0xFFFF6B54),
    onUrgent = Color(0xFF140D0B),
    urgentSoft = Color(0x29FF6B54),
    warning = Color(0xFFF5B841),
    bubble = Color(0xC2151311),
    dock = Color(0xFC1F1C19),
    hm0 = Color(0xFF282420),
    hm1 = Color(0xFF542820),
    hm2 = Color(0xFF8C3526),
    hm3 = Color(0xFFC94530),
    hm4 = Color(0xFFF05238),
    hmBorder = Color(0x14FFFFFF)
)

val LocalSnapTaskColors = staticCompositionLocalOf { LightSnapTaskColors }

val MaterialTheme.snapColors: SnapTaskColors
    @Composable
    @ReadOnlyComposable
    get() = LocalSnapTaskColors.current
