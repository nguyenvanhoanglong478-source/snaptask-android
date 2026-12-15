package com.snaptask.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiquidGlassSafetyTest {

    @Test
    fun isSafeLayerDimensions_acceptsPhoneViewportsAndRejectsZeroOrOversized() {
        assertTrue(LiquidGlassSafety.isSafeLayerDimensions(1080, 2400))
        assertTrue(LiquidGlassSafety.isSafeLayerDimensions(1440, 3200))
        assertTrue(LiquidGlassSafety.isSafeLayerDimensions(4, 4))
        assertTrue(LiquidGlassSafety.isSafeLayerDimensions(4096, 4096))

        assertFalse(LiquidGlassSafety.isSafeLayerDimensions(0, 100))
        assertFalse(LiquidGlassSafety.isSafeLayerDimensions(100, 0))
        assertFalse(LiquidGlassSafety.isSafeLayerDimensions(-5, 100))
        assertFalse(LiquidGlassSafety.isSafeLayerDimensions(3, 100))
        assertFalse(LiquidGlassSafety.isSafeLayerDimensions(4097, 100))
        assertFalse(LiquidGlassSafety.isSafeLayerDimensions(100, 5000))
    }

    @Test
    fun quantizePressGlow_clampsAndHandlesNonFiniteValues() {
        assertEquals(0, LiquidGlassSafety.quantizePressGlow(0f))
        assertEquals(5, LiquidGlassSafety.quantizePressGlow(0.52f))
        assertEquals(10, LiquidGlassSafety.quantizePressGlow(1.5f))
        assertEquals(0, LiquidGlassSafety.quantizePressGlow(-0.4f))
        assertEquals(0, LiquidGlassSafety.quantizePressGlow(Float.NaN))
        assertEquals(0, LiquidGlassSafety.quantizePressGlow(Float.POSITIVE_INFINITY))
    }

    @Test
    fun computeLiveBackdropSize_downsamplesPortraitAndLandscapeWithinSafeBounds() {
        assertNull(LiquidGlassSafety.computeLiveBackdropSize(0, 1000))
        assertNull(LiquidGlassSafety.computeLiveBackdropSize(1000, -10))
        assertNull(LiquidGlassSafety.computeLiveBackdropSize(1000, 1000, maxEdge = 16))

        val portrait = LiquidGlassSafety.computeLiveBackdropSize(1080, 1440, maxEdge = 220)
        assertEquals(Pair(165, 220), portrait)

        val landscape = LiquidGlassSafety.computeLiveBackdropSize(1600, 800, maxEdge = 220)
        assertEquals(Pair(220, 110), landscape)

        val smallView = LiquidGlassSafety.computeLiveBackdropSize(120, 160, maxEdge = 220)
        assertEquals(Pair(120, 160), smallView)
    }
}
