package com.snaptask.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    fun resolveBlurPx_clampsPositiveBlurAndHandlesZero() {
        val zeroBlur = LiquidGlassSafety.resolveBlurPx(0f, 3f)
        assertEquals(0f, zeroBlur, 0f)
        assertFalse(LiquidGlassSafety.needsBlur(zeroBlur))

        val negativeBlur = LiquidGlassSafety.resolveBlurPx(-1f, 3f)
        assertEquals(0f, negativeBlur, 0f)
        assertFalse(LiquidGlassSafety.needsBlur(negativeBlur))

        assertEquals(1.5f, LiquidGlassSafety.resolveBlurPx(0.1f, 1f), 0f)
        assertEquals(7.8f, LiquidGlassSafety.resolveBlurPx(2.6f, 3f), 0.001f)
        assertEquals(20f, LiquidGlassSafety.resolveBlurPx(10f, 4f), 0f)
        assertTrue(LiquidGlassSafety.needsBlur(1.5f))
    }

    @Test
    fun computeDropletScale_appliesAnisotropicWaterDeformationOnPress() {
        assertEquals(Pair(1f, 1f), LiquidGlassSafety.computeDropletScale(200, 60, isPressed = false, pressedScale = 0.95f))

        // Wide pill stretches softly horizontally and compresses vertically
        val (wideX, wideY) = LiquidGlassSafety.computeDropletScale(220, 60, isPressed = true, pressedScale = 0.95f)
        assertTrue("wide pill expands horizontally", wideX > 1.02f)
        assertTrue("wide pill squashes vertically", wideY < 0.98f)

        // Compact circle swells softly like a droplet under fingertip pressure
        val (circleX, circleY) = LiquidGlassSafety.computeDropletScale(88, 88, isPressed = true, pressedScale = 0.94f)
        assertTrue("circle swells horizontally", circleX > 1.03f)
        assertTrue("circle swells vertically", circleY > 1.01f)

        // Deliberate deep tactile shutter press depresses smoothly
        val (shutterX, shutterY) = LiquidGlassSafety.computeDropletScale(180, 180, isPressed = true, pressedScale = 0.91f)
        assertTrue("shutter depresses vertically", shutterY <= 0.92f)
        assertTrue("shutter stays anisotropic", shutterX > shutterY)
    }
}
