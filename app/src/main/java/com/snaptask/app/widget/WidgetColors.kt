package com.snaptask.app.widget

import androidx.compose.ui.graphics.Color
import androidx.glance.color.ColorProvider as DayNightColorProvider
import androidx.glance.unit.ColorProvider

// Adaptive Vermilion Paper widget palette supporting both Light and Dark Android launchers.
object WidgetColors {
    val bgLight = Color(0xFFFFFDF9)
    val bgDark = Color(0xFF1F1C19)
    val elevatedLight = Color(0xFFEFEAE0)
    val elevatedDark = Color(0xFF2A2622)
    val textLight = Color(0xFF181614)
    val textDark = Color(0xFFF5F1E9)
    val textSecondaryLight = Color(0xFF5A554D)
    val textSecondaryDark = Color(0xFFB6AFA4)
    val textMutedLight = Color(0xFF6B655B)
    val textMutedDark = Color(0xFF999186)
    val accentLight = Color(0xFFCC321B)
    val accentDark = Color(0xFFF05238)
    val onAccentLight = Color(0xFFFFFDF9)
    val onAccentDark = Color(0xFF140D0B)
    val urgentLight = Color(0xFFB92B16)
    val urgentDark = Color(0xFFFF6B54)

    val bgProvider = DayNightColorProvider(day = bgLight, night = bgDark)
    val elevatedProvider = DayNightColorProvider(day = elevatedLight, night = elevatedDark)
    val textProvider = DayNightColorProvider(day = textLight, night = textDark)
    val textSecondaryProvider = DayNightColorProvider(day = textSecondaryLight, night = textSecondaryDark)
    val textMutedProvider = DayNightColorProvider(day = textMutedLight, night = textMutedDark)
    val accentProvider = DayNightColorProvider(day = accentLight, night = accentDark)
    val onAccentProvider = DayNightColorProvider(day = onAccentLight, night = onAccentDark)
    val urgentProvider = DayNightColorProvider(day = urgentLight, night = urgentDark)
    val onUrgentProvider = DayNightColorProvider(day = onAccentLight, night = onAccentDark)

    // Always-light text and warm ink pill over photo scrims regardless of launcher theme.
    val photoTextProvider = ColorProvider(Color(0xFFFFFDF9))
    val photoSubtleTextProvider = ColorProvider(Color(0xFFE4DED3))
    val photoUrgentTextProvider = ColorProvider(Color(0xFFFF8F7D))
    val photoBubbleProvider = ColorProvider(Color(0xC7181614))
}
