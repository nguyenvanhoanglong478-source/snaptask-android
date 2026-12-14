package com.snaptask.app.ui.screens.camera

import androidx.camera.core.ImageCapture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CameraCaptureLogicTest {

    @Test
    fun flashModeCycle_rotatesThroughAllFourHardwareModes() {
        var mode = CameraFlashMode.OFF
        mode = mode.next()
        assertEquals(CameraFlashMode.ON, mode)
        mode = mode.next()
        assertEquals(CameraFlashMode.AUTO, mode)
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
            ImageCapture.FLASH_MODE_ON,
            CameraCaptureLogic.toImageCaptureFlashMode(CameraFlashMode.ON, hasFlashUnit = true)
        )
        assertEquals(
            ImageCapture.FLASH_MODE_AUTO,
            CameraCaptureLogic.toImageCaptureFlashMode(CameraFlashMode.AUTO, hasFlashUnit = true)
        )
        // Continuous torch uses cameraControl.enableTorch(true), keeping single-shot flash OFF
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
