package com.snaptask.app.ui.screens.camera

import androidx.camera.core.ImageCapture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CameraCaptureLogicTest {

    @Test
    fun flashModeCycle_startsWithAutoBeforeForcedOn() {
        var mode = CameraFlashMode.OFF
        mode = mode.next()
        assertEquals(CameraFlashMode.AUTO, mode)
        mode = mode.next()
        assertEquals(CameraFlashMode.ON, mode)
        mode = mode.next()
        assertEquals(CameraFlashMode.TORCH, mode)
        mode = mode.next()
        assertEquals(CameraFlashMode.OFF, mode)
    }

    @Test
    fun toImageCaptureFlashMode_mapsHardwareFlashAndDisablesWhenNoFlashUnit() {
        assertEquals(
            ImageCapture.FLASH_MODE_OFF,
            CameraCaptureLogic.toImageCaptureFlashMode(CameraFlashMode.OFF, hasFlashUnit = true)
        )
        assertEquals(
            ImageCapture.FLASH_MODE_AUTO,
            CameraCaptureLogic.toImageCaptureFlashMode(CameraFlashMode.AUTO, hasFlashUnit = true)
        )
        assertEquals(
            ImageCapture.FLASH_MODE_ON,
            CameraCaptureLogic.toImageCaptureFlashMode(CameraFlashMode.ON, hasFlashUnit = true)
        )
        assertEquals(
            ImageCapture.FLASH_MODE_OFF,
            CameraCaptureLogic.toImageCaptureFlashMode(CameraFlashMode.TORCH, hasFlashUnit = true)
        )

        for (mode in CameraFlashMode.entries) {
            assertEquals(
                ImageCapture.FLASH_MODE_OFF,
                CameraCaptureLogic.toImageCaptureFlashMode(mode, hasFlashUnit = false)
            )
        }
    }

    @Test
    fun shouldEnableTorch_requiresTorchModeFlashHardwareAndActivePreview() {
        assertTrue(
            CameraCaptureLogic.shouldEnableTorch(
                mode = CameraFlashMode.TORCH,
                hasFlashUnit = true,
                isPreviewing = true
            )
        )
        assertFalse(
            CameraCaptureLogic.shouldEnableTorch(
                mode = CameraFlashMode.TORCH,
                hasFlashUnit = true,
                isPreviewing = false
            )
        )
        assertFalse(
            CameraCaptureLogic.shouldEnableTorch(
                mode = CameraFlashMode.TORCH,
                hasFlashUnit = false,
                isPreviewing = true
            )
        )
        assertFalse(
            CameraCaptureLogic.shouldEnableTorch(
                mode = CameraFlashMode.ON,
                hasFlashUnit = true,
                isPreviewing = true
            )
        )
    }

    @Test
    fun computeFlashEvIndex_pullsExposureDownToPreventCloseRangeGlare() {
        // 1/3 EV step: -1.0 EV = -3 index
        assertEquals(
            -3,
            CameraCaptureLogic.computeFlashEvIndex(
                currentEvIndex = 0,
                lowerBound = -12,
                upperBound = 12,
                evStep = 1f / 3f
            )
        )
        // 1/2 EV step: -1.0 EV = -2 index
        assertEquals(
            -2,
            CameraCaptureLogic.computeFlashEvIndex(
                currentEvIndex = 2,
                lowerBound = -6,
                upperBound = 6,
                evStep = 0.5f
            )
        )
        // Preserves user's darker EV choice when already darker than -1.0 EV
        assertEquals(
            -6,
            CameraCaptureLogic.computeFlashEvIndex(
                currentEvIndex = -6,
                lowerBound = -12,
                upperBound = 12,
                evStep = 1f / 3f
            )
        )
    }

    @Test
    fun exposurePresets_cycleAndFormatCleanly() {
        val step = 0.5f
        val p1 = CameraCaptureLogic.nextExposurePresetIndex(0, -6, 6, step)
        assertEquals(-2, p1)
        assertEquals("-1.0", CameraCaptureLogic.formatExposureLabel(p1, step))

        val p2 = CameraCaptureLogic.nextExposurePresetIndex(p1, -6, 6, step)
        assertEquals(-4, p2)
        assertEquals("-2.0", CameraCaptureLogic.formatExposureLabel(p2, step))

        val p3 = CameraCaptureLogic.nextExposurePresetIndex(p2, -6, 6, step)
        assertEquals(2, p3)
        assertEquals("+1.0", CameraCaptureLogic.formatExposureLabel(p3, step))

        val p4 = CameraCaptureLogic.nextExposurePresetIndex(p3, -6, 6, step)
        assertEquals(0, p4)
        assertEquals("EV 0", CameraCaptureLogic.formatExposureLabel(p4, step))
    }

    @Test
    fun shouldMirrorHorizontally_onlyMirrorsFrontCamera() {
        assertTrue(CameraCaptureLogic.shouldMirrorHorizontally(isFrontCamera = true))
        assertFalse(CameraCaptureLogic.shouldMirrorHorizontally(isFrontCamera = false))
    }

    @Test
    fun clampZoomRatio_clampsWithinHardwareAndInteractiveBounds() {
        assertEquals(0.6f, CameraCaptureLogic.clampZoomRatio(0.4f, 0.6f, 8.0f), 0.001f)
        assertEquals(2.5f, CameraCaptureLogic.clampZoomRatio(2.5f, 1.0f, 8.0f), 0.001f)
        assertEquals(
            CameraCaptureLogic.MAX_INTERACTIVE_ZOOM,
            CameraCaptureLogic.clampZoomRatio(10.0f, 1.0f, 10.0f),
            0.001f
        )
        assertEquals(1.0f, CameraCaptureLogic.clampZoomRatio(Float.NaN, 1.0f, 4.0f), 0.001f)
    }

    @Test
    fun nextQuickZoom_togglesOneXAndTwoXAndResetsFromPinchedZoom() {
        assertEquals(2.0f, CameraCaptureLogic.nextQuickZoom(1.0f, 1.0f, 5.0f), 0.001f)
        assertEquals(1.0f, CameraCaptureLogic.nextQuickZoom(2.0f, 1.0f, 5.0f), 0.001f)
        assertEquals(1.0f, CameraCaptureLogic.nextQuickZoom(3.4f, 1.0f, 5.0f), 0.001f)
        assertEquals(1.0f, CameraCaptureLogic.nextQuickZoom(1.0f, 1.0f, 1.0f), 0.001f)
    }

    @Test
    fun formatZoomLabel_formatsCleanWholeAndFractionalMagnifications() {
        assertEquals("1×", CameraCaptureLogic.formatZoomLabel(1.0f))
        assertEquals("2×", CameraCaptureLogic.formatZoomLabel(2.02f))
        assertEquals("1.5×", CameraCaptureLogic.formatZoomLabel(1.49f))
    }
}
