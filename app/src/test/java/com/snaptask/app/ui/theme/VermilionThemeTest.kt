package com.snaptask.app.ui.theme

import androidx.compose.ui.graphics.Color
import com.snaptask.app.data.preferences.FolderPreferencesRepository
import com.snaptask.app.ui.ScreenState
import com.snaptask.app.ui.components.SnapMotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

class VermilionThemeTest {

    private fun relativeLuminance(color: Color): Double {
        fun linearize(channel: Float): Double =
            if (channel <= 0.03928f) channel / 12.92 else ((channel + 0.055) / 1.055).pow(2.4)
        return 0.2126 * linearize(color.red) +
            0.7152 * linearize(color.green) +
            0.0722 * linearize(color.blue)
    }

    private fun contrastRatio(foreground: Color, background: Color): Double {
        val l1 = relativeLuminance(foreground)
        val l2 = relativeLuminance(background)
        return (maxOf(l1, l2) + 0.05) / (minOf(l1, l2) + 0.05)
    }

    @Test
    fun lightVermilionPaperPalette_meetsWcagAaContrast() {
        val c = LightSnapTaskColors
        assertTrue("text on bg", contrastRatio(c.text, c.bg) >= 4.5)
        assertTrue("text on surface", contrastRatio(c.text, c.surface) >= 4.5)
        assertTrue("textSecondary on surface", contrastRatio(c.textSecondary, c.surface) >= 4.5)
        assertTrue("textMuted on surface", contrastRatio(c.textMuted, c.surface) >= 4.5)
        assertTrue("onFlash on flash", contrastRatio(c.onFlash, c.flash) >= 4.5)
        assertTrue("onUrgent on urgent", contrastRatio(c.onUrgent, c.urgent) >= 4.5)
        assertTrue("done on surface", contrastRatio(c.done, c.surface) >= 4.5)
    }

    @Test
    fun darkVermilionPaperPalette_meetsWcagAaContrast() {
        val c = DarkSnapTaskColors
        assertTrue("text on bg", contrastRatio(c.text, c.bg) >= 4.5)
        assertTrue("text on surface", contrastRatio(c.text, c.surface) >= 4.5)
        assertTrue("textSecondary on surface", contrastRatio(c.textSecondary, c.surface) >= 4.5)
        assertTrue("textMuted on surface", contrastRatio(c.textMuted, c.surface) >= 4.5)
        assertTrue("onFlash on flash", contrastRatio(c.onFlash, c.flash) >= 4.5)
        assertTrue("onUrgent on urgent", contrastRatio(c.onUrgent, c.urgent) >= 4.5)
        assertTrue("done on surface", contrastRatio(c.done, c.surface) >= 4.5)
    }

    @Test
    fun defaultFolderPreset_startsWithVermilionRed() {
        val first = FolderPreferencesRepository.COLOR_PRESETS.first()
        assertEquals(0xFFCC321BL, first.hex)
        assertEquals("Đỏ son", first.label)
    }

    @Test
    fun screenTransitions_buildCleanlyForAllScreenPairs() {
        for (from in ScreenState.entries) {
            for (to in ScreenState.entries) {
                val transform = SnapMotion.screenTransition(from, to)
                assertTrue(transform.targetContentEnter != null)
            }
        }
    }
}
