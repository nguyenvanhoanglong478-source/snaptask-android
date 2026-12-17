package com.snaptask.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.snaptask.app.data.preferences.FolderPreferencesRepository
import com.snaptask.app.ui.ScreenState
import com.snaptask.app.ui.components.DockTab
import com.snaptask.app.ui.components.GlassTone
import com.snaptask.app.ui.components.LiquidGlassTokens
import com.snaptask.app.ui.components.SnapMotion
import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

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

    private fun alphaComposite(over: Color, under: Color): Color {
        val a = over.alpha
        return Color(
            red = over.red * a + under.red * (1f - a),
            green = over.green * a + under.green * (1f - a),
            blue = over.blue * a + under.blue * (1f - a),
            alpha = 1f
        )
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
    fun liquidGlassOpticalSpecs_provideTrueRefractionAndWcagAaContrast() {
        for (themeColors in listOf(LightSnapTaskColors, DarkSnapTaskColors)) {
            for (tone in GlassTone.entries) {
                val spec = LiquidGlassTokens.resolve(tone, themeColors)
                val isCamera = tone == GlassTone.CameraOverlay
                if (!isCamera) {
                    assertTrue("crisp optical blur 1.8..4.0dp for $tone", spec.blurRadiusDp in 1.8f..4.0f)
                }
                assertTrue("rim-focused refraction 20..36px for $tone", spec.refractionPx in 20f..36f)
                assertTrue("subtle edge dispersion 1.5..3.5px for $tone", spec.dispersionPx in 1.5f..3.5f)
                assertEquals(0.28f, spec.rimRatio, 0.001f)
                assertTrue("vibrancy >= 1.20 for $tone", spec.vibrancy >= 1.20f)
                assertTrue("delicate hairline specular rim for $tone", spec.specularTopLeft.alpha in 0.25f..0.60f)
                if (!isCamera) {
                    assertTrue("balanced iPhone rim highlight for $tone", spec.rimStrength in 0.60f..0.88f)
                }
                assertTrue("subtle hairline rim shadow for $tone", spec.edgeShadowStrength in 0.06f..0.15f)
                assertTrue("subtle outer edge alpha for $tone", spec.fallbackOuterEdge.alpha in 0.05f..0.25f)
            }

            val camSpec = LiquidGlassTokens.resolve(GlassTone.CameraOverlay, themeColors)
            assertEquals("camera HUD is zero-blur", 0.0f, camSpec.blurRadiusDp, 0.0f)
            assertEquals("camera HUD sharper rim", 1.04f, camSpec.rimStrength, 0.001f)

            val dockSpec = LiquidGlassTokens.resolve(GlassTone.Dock, themeColors)
            assertEquals("approved 30px dock rim bend", 30f, dockSpec.refractionPx, 0.01f)
            assertEquals("approved 28% curved rim band", 0.28f, dockSpec.rimRatio, 0.001f)

            val neutralBlended = alphaComposite(
                LiquidGlassTokens.resolve(GlassTone.Neutral, themeColors).tintColor,
                themeColors.bg
            )
            assertTrue(
                "text over Neutral glass (${themeColors.isDark})",
                contrastRatio(themeColors.text, neutralBlended) >= 4.5
            )

            val dockBlended = alphaComposite(
                LiquidGlassTokens.resolve(GlassTone.Dock, themeColors).tintColor,
                themeColors.bg
            )
            assertTrue(
                "text over Dock glass (${themeColors.isDark})",
                contrastRatio(themeColors.text, dockBlended) >= 4.5
            )

            val accentBlended = alphaComposite(
                LiquidGlassTokens.resolve(GlassTone.Accent, themeColors).tintColor,
                themeColors.bg
            )
            assertTrue(
                "onFlash over Accent glass (${themeColors.isDark})",
                contrastRatio(themeColors.onFlash, accentBlended) >= 4.5
            )
        }
    }

    @Test
    fun stationaryDockRouting_mapsMainTabsAndHidesOnFullScreenOverlays() {
        assertEquals(DockTab.TODAY, SnapMotion.dockTabForScreen(ScreenState.HOME))
        assertEquals(DockTab.CALENDAR, SnapMotion.dockTabForScreen(ScreenState.CALENDAR))
        assertEquals(DockTab.CALENDAR, SnapMotion.dockTabForScreen(ScreenState.HEATMAP))
        assertEquals(DockTab.BOARD, SnapMotion.dockTabForScreen(ScreenState.BOARD))
        assertEquals(DockTab.FOLDERS, SnapMotion.dockTabForScreen(ScreenState.FOLDERS))

        assertNull(SnapMotion.dockTabForScreen(ScreenState.CAMERA_CREATOR))
        assertNull(SnapMotion.dockTabForScreen(ScreenState.CAMERA_AFTER_PROOF))
        assertNull(SnapMotion.dockTabForScreen(ScreenState.DETAIL))
        assertNull(SnapMotion.dockTabForScreen(ScreenState.SHARE_CARD))
        assertNull(SnapMotion.dockTabForScreen(ScreenState.WEEKLY_RECAP))
    }

    @Test
    fun updatedBoardAndGalleryIcons_maintainStandard24dpViewport() {
        assertEquals(24.dp, SnapTaskIcons.Board.defaultWidth)
        assertEquals(24.dp, SnapTaskIcons.Board.defaultHeight)
        assertEquals(24.dp, SnapTaskIcons.Gallery.defaultWidth)
        assertEquals(24.dp, SnapTaskIcons.Gallery.defaultHeight)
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
                assertTrue(transform.targetContentZIndex.isFinite())
            }
        }
    }

    @Test
    fun allMaterial3TypographySlots_useBeVietnamProFontFamily() {
        val allStyles = listOf(
            SnapTaskTypography.displayLarge,
            SnapTaskTypography.displayMedium,
            SnapTaskTypography.displaySmall,
            SnapTaskTypography.headlineLarge,
            SnapTaskTypography.headlineMedium,
            SnapTaskTypography.headlineSmall,
            SnapTaskTypography.titleLarge,
            SnapTaskTypography.titleMedium,
            SnapTaskTypography.titleSmall,
            SnapTaskTypography.bodyLarge,
            SnapTaskTypography.bodyMedium,
            SnapTaskTypography.bodySmall,
            SnapTaskTypography.labelLarge,
            SnapTaskTypography.labelMedium,
            SnapTaskTypography.labelSmall
        )
        assertEquals(15, allStyles.size)
        for (style in allStyles) {
            assertEquals(BeVietnamPro, style.fontFamily)
        }
    }
}
