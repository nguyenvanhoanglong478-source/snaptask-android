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
    fun quantizePressGlowAndUnit_clampAndHandleNonFiniteValues() {
        assertEquals(0, LiquidGlassSafety.quantizePressGlow(0f))
        assertEquals(5, LiquidGlassSafety.quantizePressGlow(0.52f))
        assertEquals(10, LiquidGlassSafety.quantizePressGlow(1.5f))
        assertEquals(0, LiquidGlassSafety.quantizePressGlow(-0.4f))
        assertEquals(0, LiquidGlassSafety.quantizePressGlow(Float.NaN))
        assertEquals(0, LiquidGlassSafety.quantizePressGlow(Float.POSITIVE_INFINITY))

        assertEquals(0, LiquidGlassSafety.quantizeUnit(0.5f, steps = 0))
        assertEquals(6, LiquidGlassSafety.quantizeUnit(0.5f, steps = 12))
        assertEquals(5, LiquidGlassSafety.quantizeUnit(2.0f, steps = 5))
    }

    @Test
    fun computeLiveBackdropSize_usesSharp1080DefaultAndAdaptiveTiers() {
        assertEquals(1080, LiquidGlassSafety.LIVE_CAMERA_BACKDROP_MAX_EDGE)
        assertEquals(480, LiquidGlassSafety.LIVE_CAMERA_BACKDROP_COMPACT_EDGE)
        assertNull(LiquidGlassSafety.computeLiveBackdropSize(0, 1000))
        assertNull(LiquidGlassSafety.computeLiveBackdropSize(1000, -10))
        assertNull(LiquidGlassSafety.computeLiveBackdropSize(1000, 1000, maxEdge = 16))

        val portraitDefault = LiquidGlassSafety.computeLiveBackdropSize(1080, 1440)
        assertEquals(Pair(810, 1080), portraitDefault)

        val landscapeDefault = LiquidGlassSafety.computeLiveBackdropSize(1600, 800)
        assertEquals(Pair(1080, 540), landscapeDefault)

        val compactCap = LiquidGlassSafety.computeLiveBackdropSize(1600, 800, maxEdge = 480)
        assertEquals(Pair(480, 240), compactCap)

        val smallView = LiquidGlassSafety.computeLiveBackdropSize(120, 160, maxEdge = 1080)
        assertEquals(Pair(120, 160), smallView)

        assertEquals(1080, LiquidGlassSafety.resolveLiveBackdropMaxEdge(totalRamBytes = 6_000_000_000L, sdkInt = 33))
        assertEquals(480, LiquidGlassSafety.resolveLiveBackdropMaxEdge(totalRamBytes = 4_000_000_000L, sdkInt = 33))
        assertEquals(480, LiquidGlassSafety.resolveLiveBackdropMaxEdge(totalRamBytes = 8_000_000_000L, sdkInt = 32))
        assertEquals(480, LiquidGlassSafety.resolveLiveBackdropMaxEdge(totalRamBytes = 0L, sdkInt = 35))
    }

    @Test
    fun resolveBlurPx_keepsZeroBlurAtZeroAndEnablesRimAaOnlyForZeroBlur() {
        val zeroBlur = LiquidGlassSafety.resolveBlurPx(0f, 3f)
        assertEquals(0f, zeroBlur, 0f)
        assertFalse(LiquidGlassSafety.needsBlur(zeroBlur))
        assertTrue(LiquidGlassSafety.needsRimAntialiasing(zeroBlur))

        val negativeBlur = LiquidGlassSafety.resolveBlurPx(-1f, 3f)
        assertEquals(0f, negativeBlur, 0f)
        assertTrue(LiquidGlassSafety.needsRimAntialiasing(negativeBlur))

        assertEquals(1.5f, LiquidGlassSafety.resolveBlurPx(0.1f, 1f), 0f)
        assertEquals(7.8f, LiquidGlassSafety.resolveBlurPx(2.6f, 3f), 0.001f)
        assertEquals(20f, LiquidGlassSafety.resolveBlurPx(10f, 4f), 0f)
        assertTrue(LiquidGlassSafety.needsBlur(1.5f))
        assertFalse(LiquidGlassSafety.needsRimAntialiasing(1.5f))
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
