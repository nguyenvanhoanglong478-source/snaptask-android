package com.snaptask.app.ui.screens.camera

import androidx.camera.core.ImageCapture
import androidx.camera.view.PreviewView
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Pure JVM-testable CameraX capture, hardware flash, anti-glare EV pullback, mirror, and zoom math.
 */
object CameraCaptureLogic {

    /**
     * Máy RAM thấp tắt mờ nền camera trực tiếp nên không cần `getBitmap()`: dùng SurfaceView
     * (`PERFORMANCE`) để bớt RAM/GPU. Máy thường giữ `TextureView` (`COMPATIBLE`) để lấy mẫu
     * khung hình 240px cho hiệu ứng mờ nền (frosted blur) trong khung ngắm.
     */
    fun previewImplementationMode(isLowRam: Boolean): PreviewView.ImplementationMode =
        if (isLowRam) PreviewView.ImplementationMode.PERFORMANCE else PreviewView.ImplementationMode.COMPATIBLE

    const val CAMERA_BLUR_MAX_EDGE = 240
    const val CAMERA_BLUR_FRAME_INTERVAL_NANOS = 40_000_000L
    const val CAMERA_BLUR_SETTLE_DELAY_MS = 180L

    fun computeCameraBlurFrameSize(
        viewWidth: Int,
        viewHeight: Int,
        maxEdge: Int = CAMERA_BLUR_MAX_EDGE
    ): Pair<Int, Int>? {
        if (viewWidth <= 0 || viewHeight <= 0 || maxEdge < 32) return null
        val largest = maxOf(viewWidth, viewHeight).toFloat()
        val scale = (maxEdge.toFloat() / largest).coerceAtMost(1f)
        val outW = (viewWidth * scale).roundToInt().coerceIn(32, maxEdge)
        val outH = (viewHeight * scale).roundToInt().coerceIn(32, maxEdge)
        return Pair(outW, outH)
    }

    fun isLiveBlurSizeCompatible(
        capturedHostWidth: Int,
        capturedHostHeight: Int,
        currentHostWidth: Int,
        currentHostHeight: Int
    ): Boolean {
        if (capturedHostWidth <= 0 || capturedHostHeight <= 0 ||
            currentHostWidth <= 0 || currentHostHeight <= 0
        ) return false
        return abs(capturedHostWidth - currentHostWidth) <= 2 &&
            abs(capturedHostHeight - currentHostHeight) <= 2
    }

    const val MAX_INTERACTIVE_ZOOM = 6.0f
    const val FLASH_ANTI_GLARE_EV = -0.5f

    /**
     * Forced Flash (ON) uses continuous hardware torch + live AE/AWB convergence during shutter
     * readout instead of OEM Camera2 strobe timing, guaranteeing flash illumination in the saved
     * JPEG on Xiaomi/HyperOS without close-range whiteout glare.
     */
    fun usesTorchSyncedCapture(mode: CameraFlashMode, hasFlashUnit: Boolean): Boolean {
        return hasFlashUnit && mode == CameraFlashMode.ON
    }

    fun toImageCaptureFlashMode(mode: CameraFlashMode, hasFlashUnit: Boolean): Int {
        if (!hasFlashUnit) return ImageCapture.FLASH_MODE_OFF
        return when (mode) {
            CameraFlashMode.OFF -> ImageCapture.FLASH_MODE_OFF
            CameraFlashMode.AUTO -> ImageCapture.FLASH_MODE_AUTO
            // ON and TORCH both illuminate via continuous hardware torch during shutter capture.
            CameraFlashMode.ON, CameraFlashMode.TORCH -> ImageCapture.FLASH_MODE_OFF
        }
    }

    fun shouldEnableTorch(
        mode: CameraFlashMode,
        hasFlashUnit: Boolean,
        isPreviewing: Boolean
    ): Boolean = hasFlashUnit && isPreviewing && mode == CameraFlashMode.TORCH

    fun shouldMirrorHorizontally(isFrontCamera: Boolean): Boolean = isFrontCamera

    fun clampZoomRatio(requested: Float, minZoom: Float, maxZoom: Float): Float {
        val safeMin = if (minZoom.isFinite() && minZoom > 0f) minZoom else 1f
        val rawMax = if (maxZoom.isFinite() && maxZoom >= safeMin) maxZoom else safeMin
        val effectiveMax = rawMax.coerceAtMost(MAX_INTERACTIVE_ZOOM).coerceAtLeast(safeMin)
        if (!requested.isFinite()) return 1f.coerceIn(safeMin, effectiveMax)
        return requested.coerceIn(safeMin, effectiveMax)
    }

    fun nextQuickZoom(currentZoom: Float, minZoom: Float, maxZoom: Float): Float {
        val safeOne = clampZoomRatio(1f, minZoom, maxZoom)
        if (abs(currentZoom - safeOne) > 0.12f) {
            return safeOne
        }
        val twoX = clampZoomRatio(2f, minZoom, maxZoom)
        return if (twoX > safeOne + 0.15f) twoX else safeOne
    }

    fun formatZoomLabel(zoomRatio: Float): String {
        val rounded = (zoomRatio * 10f).roundToInt() / 10f
        return if (abs(rounded - rounded.roundToInt().toFloat()) < 0.05f) {
            "${rounded.roundToInt()}×"
        } else {
            String.format(Locale.US, "%.1f×", rounded)
        }
    }

    /**
     * Applies a gentle highlight-protection pullback ([FLASH_ANTI_GLARE_EV] = -0.5 EV) during
     * torch-synced close-range shots so bright paper/desks do not clip white while dark scenes
     * remain well-lit.
     */
    fun computeFlashEvIndex(
        currentEvIndex: Int,
        lowerBound: Int,
        upperBound: Int,
        evStep: Float
    ): Int {
        if (lowerBound >= upperBound || !evStep.isFinite() || evStep <= 0f) {
            return currentEvIndex.coerceIn(minOf(lowerBound, upperBound), maxOf(lowerBound, upperBound))
        }
        val pullSteps = (FLASH_ANTI_GLARE_EV / evStep).roundToInt().coerceAtMost(-1)
        val antiGlareIndex = pullSteps.coerceIn(lowerBound, upperBound)
        return minOf(currentEvIndex, antiGlareIndex).coerceIn(lowerBound, upperBound)
    }

    /**
     * Cycles user-controlled Exposure Compensation presets: 0 EV -> -1.0 EV -> -2.0 EV -> +1.0 EV -> 0 EV.
     */
    fun nextExposurePresetIndex(
        currentIndex: Int,
        lowerBound: Int,
        upperBound: Int,
        evStep: Float
    ): Int {
        if (lowerBound >= upperBound || !evStep.isFinite() || evStep <= 0f) return 0
        val currentEv = currentIndex * evStep
        val targetEv = when {
            currentEv > 0.4f -> 0f
            currentEv > -0.4f -> -1.0f
            currentEv > -1.4f -> -2.0f
            else -> 1.0f
        }
        return (targetEv / evStep).roundToInt().coerceIn(lowerBound, upperBound)
    }

    fun formatExposureLabel(evIndex: Int, evStep: Float): String {
        if (evIndex == 0 || !evStep.isFinite() || evStep <= 0f) return "EV 0"
        val ev = ((evIndex * evStep) * 10f).roundToInt() / 10f
        val prefix = if (ev > 0f) "+" else ""
        return String.format(Locale.US, "%s%.1f", prefix, ev)
    }
}
