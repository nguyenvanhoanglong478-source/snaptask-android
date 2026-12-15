package com.snaptask.app.ui.screens.camera

import android.content.Context
import android.util.Size as AndroidSize
import android.view.Surface
import android.view.View
import androidx.camera.core.Camera
import androidx.camera.core.CameraControl
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.common.util.concurrent.ListenableFuture
import com.snaptask.app.ui.components.GlassTone
import com.snaptask.app.ui.components.liquidGlass
import com.snaptask.app.ui.theme.SnapTaskIcons
import com.snaptask.app.ui.theme.snapColors
import com.snaptask.app.util.FileUtils
import com.snaptask.app.util.ImageCompressor
import java.io.File
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

enum class FocusReticleState {
    IDLE,
    FOCUSING,
    LOCKED,
    FAILED
}

data class FocusIndicator(
    val offset: Offset,
    val state: FocusReticleState,
    val token: Int
)

/**
 * Pure JVM-testable CameraX capture, hardware flash, anti-glare EV pullback, mirror, and zoom math.
 */
object CameraCaptureLogic {
    const val MAX_INTERACTIVE_ZOOM = 6.0f
    const val FLASH_ANTI_GLARE_EV = -1.0f

    fun toImageCaptureFlashMode(mode: CameraFlashMode, hasFlashUnit: Boolean): Int {
        if (!hasFlashUnit) return ImageCapture.FLASH_MODE_OFF
        return when (mode) {
            CameraFlashMode.OFF -> ImageCapture.FLASH_MODE_OFF
            CameraFlashMode.AUTO -> ImageCapture.FLASH_MODE_AUTO
            CameraFlashMode.ON -> ImageCapture.FLASH_MODE_ON
            // Continuous torch illuminates via cameraControl.enableTorch(true), keeping single-shot flash OFF.
            CameraFlashMode.TORCH -> ImageCapture.FLASH_MODE_OFF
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
     * Pulls exposure down by [FLASH_ANTI_GLARE_EV] (-1.0 EV) during close-range hardware flash
     * shots so bright surfaces (desks, paper, screens) do not blow out to solid white on OEM HALs.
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

@Stable
class CameraXSessionController internal constructor(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onError: (String) -> Unit
) {
    var cameraProvider by mutableStateOf<ProcessCameraProvider?>(null)
        internal set
    var previewView by mutableStateOf<PreviewView?>(null)
        internal set
    var previewLayoutToken by mutableIntStateOf(0)
        internal set

    var boundCamera by mutableStateOf<Camera?>(null)
        internal set
    var imageCapture by mutableStateOf<ImageCapture?>(null)
        internal set

    var cameraSelector by mutableStateOf(CameraSelector.DEFAULT_BACK_CAMERA)
        internal set
    var flashMode by mutableStateOf(CameraFlashMode.OFF)
        internal set
    var hasFlashUnit by mutableStateOf(false)
        internal set
    var isCapturing by mutableStateOf(false)
        internal set
    var showShutterFlash by mutableStateOf(false)
        internal set

    var zoomRatio by mutableFloatStateOf(1f)
        internal set
    var minZoomRatio by mutableFloatStateOf(1f)
        internal set
    var maxZoomRatio by mutableFloatStateOf(1f)
        internal set

    var isExposureSupported by mutableStateOf(false)
        internal set
    var exposureIndex by mutableIntStateOf(0)
        internal set
    var minExposureIndex by mutableIntStateOf(0)
        internal set
    var maxExposureIndex by mutableIntStateOf(0)
        internal set
    var exposureStep by mutableFloatStateOf(0.333f)
        internal set

    var focusIndicator by mutableStateOf<FocusIndicator?>(null)
        private set
    private var focusSeq = 0

    val isFrontCamera: Boolean
        get() = cameraSelector == CameraSelector.DEFAULT_FRONT_CAMERA

    fun cycleFlashMode() {
        if (!hasFlashUnit) {
            flashMode = CameraFlashMode.OFF
            return
        }
        flashMode = flashMode.next()
    }

    fun flipCamera() {
        if (isCapturing) return
        runCatching { boundCamera?.cameraControl?.enableTorch(false) }
        focusIndicator = null
        exposureIndex = 0
        cameraSelector = if (cameraSelector == CameraSelector.DEFAULT_BACK_CAMERA) {
            CameraSelector.DEFAULT_FRONT_CAMERA
        } else {
            CameraSelector.DEFAULT_BACK_CAMERA
        }
    }

    fun applyZoomMultiplier(multiplier: Float) {
        val cam = boundCamera ?: return
        val next = CameraCaptureLogic.clampZoomRatio(
            requested = zoomRatio * multiplier,
            minZoom = minZoomRatio,
            maxZoom = maxZoomRatio
        )
        if (abs(next - zoomRatio) >= 0.005f) {
            zoomRatio = next
            runCatching { cam.cameraControl.setZoomRatio(next) }
        }
    }

    fun toggleQuickZoom() {
        val cam = boundCamera ?: return
        val target = CameraCaptureLogic.nextQuickZoom(zoomRatio, minZoomRatio, maxZoomRatio)
        zoomRatio = target
        runCatching { cam.cameraControl.setZoomRatio(target) }
    }

    fun cycleExposurePreset() {
        val cam = boundCamera ?: return
        if (!isExposureSupported) return
        val nextIdx = CameraCaptureLogic.nextExposurePresetIndex(
            currentIndex = exposureIndex,
            lowerBound = minExposureIndex,
            upperBound = maxExposureIndex,
            evStep = exposureStep
        )
        exposureIndex = nextIdx
        runCatching { cam.cameraControl.setExposureCompensationIndex(nextIdx) }
    }

    fun focusAt(
        offset: Offset,
        showReticle: Boolean,
        onFocusLockedHaptic: (() -> Unit)? = null
    ) {
        val pv = previewView ?: return
        val cam = boundCamera ?: return
        if (pv.width <= 0 || pv.height <= 0) return

        val clampedX = offset.x.coerceIn(0f, pv.width.toFloat())
        val clampedY = offset.y.coerceIn(0f, pv.height.toFloat())
        val factory = pv.meteringPointFactory
        // Tight 15% spot for AF precision + balanced 30% zone for smooth AE/AWB metering without glare spikes.
        val afPoint = factory.createPoint(clampedX, clampedY, 0.15f)
        val aeAwbPoint = factory.createPoint(clampedX, clampedY, 0.30f)

        val fullAction = FocusMeteringAction.Builder(afPoint, FocusMeteringAction.FLAG_AF)
            .addPoint(
                aeAwbPoint,
                FocusMeteringAction.FLAG_AE or FocusMeteringAction.FLAG_AWB
            )
            .setAutoCancelDuration(3, TimeUnit.SECONDS)
            .build()

        val aeAwbOnlyAction = FocusMeteringAction.Builder(
            aeAwbPoint,
            FocusMeteringAction.FLAG_AE or FocusMeteringAction.FLAG_AWB
        )
            .setAutoCancelDuration(3, TimeUnit.SECONDS)
            .build()

        val supportsFullAf = runCatching {
            cam.cameraInfo.isFocusMeteringSupported(fullAction)
        }.getOrDefault(false)

        val chosenAction = when {
            supportsFullAf -> fullAction
            runCatching { cam.cameraInfo.isFocusMeteringSupported(aeAwbOnlyAction) }.getOrDefault(false) -> aeAwbOnlyAction
            else -> null
        }

        val token = ++focusSeq
        if (showReticle) {
            focusIndicator = FocusIndicator(
                offset = Offset(clampedX, clampedY),
                state = FocusReticleState.FOCUSING,
                token = token
            )
        }

        if (chosenAction == null) {
            if (showReticle) {
                focusIndicator = FocusIndicator(
                    offset = Offset(clampedX, clampedY),
                    state = FocusReticleState.LOCKED,
                    token = token
                )
                scheduleReticleClear(token, 750L)
            }
            return
        }

        try {
            val future = cam.cameraControl.startFocusAndMetering(chosenAction)
            future.addListener({
                try {
                    val result = future.get()
                    if (showReticle && focusIndicator?.token == token) {
                        val locked = if (supportsFullAf) result.isFocusSuccessful else true
                        focusIndicator = FocusIndicator(
                            offset = Offset(clampedX, clampedY),
                            state = if (locked) FocusReticleState.LOCKED else FocusReticleState.FAILED,
                            token = token
                        )
                        if (locked) {
                            onFocusLockedHaptic?.invoke()
                        }
                        scheduleReticleClear(token, if (locked) 900L else 650L)
                    }
                } catch (_: CameraControl.OperationCanceledException) {
                    // Superseded by a newer tap or camera rebind; ignore quietly.
                } catch (_: Exception) {
                    if (showReticle && focusIndicator?.token == token) {
                        focusIndicator = FocusIndicator(
                            offset = Offset(clampedX, clampedY),
                            state = FocusReticleState.FAILED,
                            token = token
                        )
                        scheduleReticleClear(token, 650L)
                    }
                }
            }, ContextCompat.getMainExecutor(context))
        } catch (_: Exception) {
            if (showReticle && focusIndicator?.token == token) {
                scheduleReticleClear(token, 650L)
            }
        }
    }

    private fun scheduleReticleClear(token: Int, delayMs: Long) {
        scope.launch {
            delay(delayMs)
            if (focusIndicator?.token == token) {
                focusIndicator = null
            }
        }
    }

    private suspend fun <T> ListenableFuture<T>.awaitSafely(timeoutMs: Long): T? {
        return withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine { cont ->
                addListener(
                    {
                        val result = runCatching { get() }.getOrNull()
                        if (cont.isActive) cont.resume(result)
                    },
                    ContextCompat.getMainExecutor(context)
                )
            }
        }
    }

    fun capturePhoto(
        filePrefix: String = "raw_",
        onTriggerHaptic: () -> Unit,
        onCaptured: (compressedPath: String) -> Unit
    ) {
        if (isCapturing) return
        val capture = imageCapture
        if (capture == null) {
            onError("Máy ảnh đang khởi tạo. Vui lòng đợi giây lát rồi thử lại.")
            return
        }

        isCapturing = true
        onTriggerHaptic()

        scope.launch {
            var rawFile: File? = null
            var submitted = false
            val cam = boundCamera
            val savedUserEv = exposureIndex
            val needsAntiGlareFlashPullback =
                cam != null && hasFlashUnit && (flashMode == CameraFlashMode.ON || flashMode == CameraFlashMode.AUTO)

            fun restoreExposureIfNeeded() {
                if (needsAntiGlareFlashPullback && isExposureSupported && cam != null) {
                    runCatching { cam.cameraControl.setExposureCompensationIndex(savedUserEv) }
                }
            }

            try {
                // Prevent Xiaomi/OEM close-range flash blowout by resetting stale spot-AE lock
                // and pulling flash exposure down by -1.0 EV before firing the shutter.
                if (needsAntiGlareFlashPullback && cam != null) {
                    runCatching { cam.cameraControl.cancelFocusAndMetering() }
                    if (isExposureSupported) {
                        val antiGlareEv = CameraCaptureLogic.computeFlashEvIndex(
                            currentEvIndex = savedUserEv,
                            lowerBound = minExposureIndex,
                            upperBound = maxExposureIndex,
                            evStep = exposureStep
                        )
                        if (antiGlareEv != savedUserEv) {
                            runCatching {
                                cam.cameraControl.setExposureCompensationIndex(antiGlareEv).awaitSafely(220L)
                            }
                            delay(80L)
                        }
                    }
                }

                val pv = previewView
                capture.targetRotation = pv?.display?.rotation ?: Surface.ROTATION_0
                capture.flashMode = CameraCaptureLogic.toImageCaptureFlashMode(flashMode, hasFlashUnit)

                showShutterFlash = true
                scope.launch {
                    delay(85L)
                    showShutterFlash = false
                }

                val createdRaw = FileUtils.createTempImageFile(context, filePrefix)
                rawFile = createdRaw

                val metadata = ImageCapture.Metadata().apply {
                    isReversedHorizontal = CameraCaptureLogic.shouldMirrorHorizontally(isFrontCamera)
                }
                val outputOptions = ImageCapture.OutputFileOptions.Builder(createdRaw)
                    .setMetadata(metadata)
                    .build()

                val mainExecutor = ContextCompat.getMainExecutor(context)
                submitted = true
                capture.takePicture(
                    outputOptions,
                    mainExecutor,
                    object : ImageCapture.OnImageSavedCallback {
                        override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                            restoreExposureIfNeeded()
                            scope.launch {
                                try {
                                    val compressedPath = ImageCompressor.compressPhoto(
                                        context,
                                        createdRaw
                                    )
                                    focusIndicator = null
                                    onCaptured(compressedPath)
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (_: Exception) {
                                    onError("Không thể xử lý ảnh vừa chụp. Vui lòng thử lại.")
                                } finally {
                                    FileUtils.deleteTaskImages(createdRaw.absolutePath)
                                    isCapturing = false
                                }
                            }
                        }

                        override fun onError(exception: ImageCaptureException) {
                            restoreExposureIfNeeded()
                            FileUtils.deleteTaskImages(createdRaw.absolutePath)
                            isCapturing = false
                            onError("Chụp ảnh không thành công. Vui lòng giữ chắc máy và thử lại.")
                        }
                    }
                )
            } catch (e: CancellationException) {
                submitted = false
                restoreExposureIfNeeded()
                FileUtils.deleteTaskImages(rawFile?.absolutePath)
                isCapturing = false
                throw e
            } catch (_: Exception) {
                submitted = false
                restoreExposureIfNeeded()
                FileUtils.deleteTaskImages(rawFile?.absolutePath)
                isCapturing = false
                onError("Không thể chụp ảnh. Vui lòng thử lại.")
            } finally {
                if (!submitted) {
                    restoreExposureIfNeeded()
                    isCapturing = false
                }
            }
        }
    }

    internal fun releaseAll() {
        runCatching { boundCamera?.cameraControl?.enableTorch(false) }
        runCatching { cameraProvider?.unbindAll() }
        boundCamera = null
        imageCapture = null
        focusIndicator = null
    }
}

@Composable
fun rememberCameraXSessionController(
    hasCameraPermission: Boolean,
    isPreviewing: Boolean,
    onError: (String) -> Unit
): CameraXSessionController {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val currentOnError by rememberUpdatedState(onError)

    val controller = remember(context) {
        CameraXSessionController(
            context = context,
            scope = scope,
            onError = { msg -> currentOnError(msg) }
        )
    }

    // Acquire ProcessCameraProvider asynchronously as soon as permission is granted.
    LaunchedEffect(hasCameraPermission) {
        if (!hasCameraPermission) {
            controller.releaseAll()
            return@LaunchedEffect
        }
        if (controller.cameraProvider != null) return@LaunchedEffect

        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            try {
                controller.cameraProvider = providerFuture.get()
            } catch (_: Exception) {
                currentOnError("Không thể khởi tạo dịch vụ máy ảnh trên thiết bị.")
            }
        }, ContextCompat.getMainExecutor(context))
    }

    // Re-bind cleanly whenever preview enters view, layout settles (width > 0), or lens flips.
    val pv = controller.previewView
    val layoutReady = pv != null && pv.width > 0 && pv.height > 0 && controller.previewLayoutToken > 0

    LaunchedEffect(
        hasCameraPermission,
        isPreviewing,
        controller.cameraProvider,
        controller.cameraSelector,
        pv,
        layoutReady
    ) {
        val provider = controller.cameraProvider ?: return@LaunchedEffect
        if (!hasCameraPermission || !isPreviewing) {
            controller.releaseAll()
            return@LaunchedEffect
        }
        val activeView = pv ?: return@LaunchedEffect
        if (activeView.width <= 0 || activeView.height <= 0) return@LaunchedEffect

        try {
            val requestedSelector = controller.cameraSelector
            val resolvedSelector = when {
                runCatching { provider.hasCamera(requestedSelector) }.getOrDefault(false) -> requestedSelector
                runCatching { provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) }.getOrDefault(false) ->
                    CameraSelector.DEFAULT_BACK_CAMERA
                runCatching { provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) }.getOrDefault(false) ->
                    CameraSelector.DEFAULT_FRONT_CAMERA
                else -> requestedSelector
            }
            if (resolvedSelector != requestedSelector) {
                controller.cameraSelector = resolvedSelector
            }

            val resolutionSelector = ResolutionSelector.Builder()
                .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                .setResolutionStrategy(
                    ResolutionStrategy(
                        AndroidSize(1600, 1200),
                        ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                    )
                )
                .build()

            val rotation = activeView.display?.rotation ?: Surface.ROTATION_0
            val previewUseCase = Preview.Builder()
                .setResolutionSelector(resolutionSelector)
                .setTargetRotation(rotation)
                .build()
                .also { it.setSurfaceProvider(activeView.surfaceProvider) }

            // Minimize latency avoids OEM multi-frame HDR+Flash white-out glitches while keeping continuous 3A active.
            val captureUseCase = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .setResolutionSelector(resolutionSelector)
                .setTargetRotation(rotation)
                .build()

            val useCaseGroupBuilder = UseCaseGroup.Builder()
                .addUseCase(previewUseCase)
                .addUseCase(captureUseCase)
            activeView.viewPort?.let { useCaseGroupBuilder.setViewPort(it) }

            provider.unbindAll()
            val cam = provider.bindToLifecycle(
                lifecycleOwner,
                resolvedSelector,
                useCaseGroupBuilder.build()
            )

            val flashAvailable = runCatching { cam.cameraInfo.hasFlashUnit() }.getOrDefault(false)
            controller.hasFlashUnit = flashAvailable
            if (!flashAvailable) {
                controller.flashMode = CameraFlashMode.OFF
            }

            captureUseCase.flashMode = CameraCaptureLogic.toImageCaptureFlashMode(
                controller.flashMode,
                flashAvailable
            )
            runCatching {
                cam.cameraControl.enableTorch(
                    CameraCaptureLogic.shouldEnableTorch(
                        controller.flashMode,
                        flashAvailable,
                        isPreviewing = true
                    )
                )
            }

            val zoomState = cam.cameraInfo.zoomState.value
            controller.minZoomRatio = zoomState?.minZoomRatio ?: 1f
            controller.maxZoomRatio = zoomState?.maxZoomRatio ?: 1f
            controller.zoomRatio = CameraCaptureLogic.clampZoomRatio(
                zoomState?.zoomRatio ?: 1f,
                controller.minZoomRatio,
                controller.maxZoomRatio
            )

            val expState = cam.cameraInfo.exposureState
            controller.isExposureSupported = expState.isExposureCompensationSupported
            if (expState.isExposureCompensationSupported) {
                controller.minExposureIndex = expState.exposureCompensationRange.lower
                controller.maxExposureIndex = expState.exposureCompensationRange.upper
                controller.exposureStep = expState.exposureCompensationStep.toFloat().let {
                    if (it.isFinite() && it > 0f) it else 0.333f
                }
                val clampedEv = controller.exposureIndex.coerceIn(
                    controller.minExposureIndex,
                    controller.maxExposureIndex
                )
                controller.exposureIndex = clampedEv
                runCatching { cam.cameraControl.setExposureCompensationIndex(clampedEv) }
            } else {
                controller.minExposureIndex = 0
                controller.maxExposureIndex = 0
                controller.exposureIndex = 0
            }

            // Let CameraX native continuous multi-zone 3A meter freely on bind (never lock spot-AE to early dark frames).
            controller.boundCamera = cam
            controller.imageCapture = captureUseCase
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            currentOnError("Không thể kết nối ống kính máy ảnh. Vui lòng thử lại.")
        }
    }

    // Live hardware flash & continuous torch synchronization whenever user toggles flash mode.
    LaunchedEffect(
        controller.flashMode,
        controller.hasFlashUnit,
        controller.boundCamera,
        controller.imageCapture,
        isPreviewing
    ) {
        val hwFlash = CameraCaptureLogic.toImageCaptureFlashMode(
            controller.flashMode,
            controller.hasFlashUnit
        )
        controller.imageCapture?.flashMode = hwFlash
        val enableTorch = CameraCaptureLogic.shouldEnableTorch(
            controller.flashMode,
            controller.hasFlashUnit,
            isPreviewing
        )
        runCatching { controller.boundCamera?.cameraControl?.enableTorch(enableTorch) }
    }

    DisposableEffect(Unit) {
        onDispose {
            controller.releaseAll()
            controller.previewView = null
        }
    }

    return controller
}

/**
 * Raw live CameraX TextureView + tap-to-focus & pinch-to-zoom gesture surface.
 * Designed to live inside [liquidGlassBackdropSource] so floating sibling Liquid Glass
 * HUD controls blur and refract the live camera stream in real time.
 */
@Composable
fun CameraLivePreviewSurface(
    controller: CameraXSessionController,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current

    AndroidView(
        factory = { ctx ->
            val layoutListener = View.OnLayoutChangeListener { _, l, t, r, b, ol, ot, orr, ob ->
                val w = r - l
                val h = b - t
                val ow = orr - ol
                val oh = ob - ot
                if (w > 0 && h > 0 && (w != ow || h != oh || controller.previewLayoutToken == 0)) {
                    controller.previewLayoutToken++
                }
            }
            PreviewView(ctx).apply {
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                scaleType = PreviewView.ScaleType.FILL_CENTER
                addOnLayoutChangeListener(layoutListener)
            }.also { pv ->
                controller.previewView = pv
                if (pv.width > 0 && pv.height > 0) {
                    controller.previewLayoutToken++
                }
            }
        },
        update = { pv ->
            if (controller.previewView !== pv) {
                controller.previewView = pv
                if (pv.width > 0 && pv.height > 0) {
                    controller.previewLayoutToken++
                }
            }
        },
        modifier = modifier
            .fillMaxSize()
            .pointerInput(controller) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val downPos = down.position
                    val downTime = System.currentTimeMillis()
                    var maxPointers = 1
                    var movedBeyondTap = false
                    val tapSlopPx = viewConfiguration.touchSlop * 1.4f

                    do {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.size > maxPointers) {
                            maxPointers = pressed.size
                        }
                        if (pressed.size >= 2) {
                            val zoomFactor = event.calculateZoom()
                            if (zoomFactor.isFinite() && abs(zoomFactor - 1f) > 0.004f) {
                                controller.applyZoomMultiplier(zoomFactor)
                            }
                            event.changes.forEach { change ->
                                if (change.positionChanged()) {
                                    change.consume()
                                }
                            }
                        } else if (pressed.size == 1 && maxPointers == 1) {
                            if ((pressed[0].position - downPos).getDistance() > tapSlopPx) {
                                movedBeyondTap = true
                            }
                        }
                    } while (event.changes.any { it.pressed })

                    val elapsed = System.currentTimeMillis() - downTime
                    if (maxPointers == 1 && !movedBeyondTap && elapsed < 500L) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        controller.focusAt(
                            offset = downPos,
                            showReticle = true,
                            onFocusLockedHaptic = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        )
                    }
                }
            }
    )
}

/**
 * Floating optical corner-bracket focus reticle drawn above the camera preview.
 */
@Composable
fun CameraFocusReticleOverlay(
    controller: CameraXSessionController,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.snapColors
    val density = LocalDensity.current
    val indicator = controller.focusIndicator
    val reticleScale = remember { Animatable(1.28f) }
    val reticleAlpha = remember { Animatable(0f) }

    LaunchedEffect(indicator?.token) {
        if (indicator == null) {
            reticleAlpha.animateTo(0f, tween(140))
            return@LaunchedEffect
        }
        reticleScale.snapTo(1.30f)
        reticleAlpha.snapTo(1f)
        reticleScale.animateTo(1.0f, tween(180))
    }

    LaunchedEffect(indicator?.state) {
        when (indicator?.state) {
            FocusReticleState.LOCKED -> reticleScale.animateTo(0.92f, tween(110))
            FocusReticleState.IDLE, null -> reticleAlpha.animateTo(0f, tween(140))
            else -> Unit
        }
    }

    val reticleColor by animateColorAsState(
        targetValue = when (indicator?.state) {
            FocusReticleState.LOCKED -> colors.flash
            FocusReticleState.FAILED -> colors.warning
            else -> Color(0xFFFFFDF9)
        },
        animationSpec = tween(130),
        label = "FocusReticleColor"
    )

    if (indicator != null && reticleAlpha.value > 0.01f) {
        val boxSize = 58.dp
        val halfPx = with(density) { (boxSize / 2).toPx() }
        Box(modifier = modifier.fillMaxSize()) {
            Canvas(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (indicator.offset.x - halfPx).roundToInt(),
                            (indicator.offset.y - halfPx).roundToInt()
                        )
                    }
                    .size(boxSize)
                    .graphicsLayer {
                        scaleX = reticleScale.value
                        scaleY = reticleScale.value
                        alpha = reticleAlpha.value
                    }
            ) {
                val stroke = 2.2.dp.toPx()
                val arm = size.width * 0.26f
                val w = size.width
                val h = size.height

                drawLine(reticleColor, Offset(0f, arm), Offset(0f, 0f), stroke, StrokeCap.Round)
                drawLine(reticleColor, Offset(0f, 0f), Offset(arm, 0f), stroke, StrokeCap.Round)
                drawLine(reticleColor, Offset(w - arm, 0f), Offset(w, 0f), stroke, StrokeCap.Round)
                drawLine(reticleColor, Offset(w, 0f), Offset(w, arm), stroke, StrokeCap.Round)
                drawLine(reticleColor, Offset(0f, h - arm), Offset(0f, h), stroke, StrokeCap.Round)
                drawLine(reticleColor, Offset(0f, h), Offset(arm, h), stroke, StrokeCap.Round)
                drawLine(reticleColor, Offset(w - arm, h), Offset(w, h), stroke, StrokeCap.Round)
                drawLine(reticleColor, Offset(w, h - arm), Offset(w, h), stroke, StrokeCap.Round)

                drawCircle(
                    color = reticleColor,
                    radius = if (indicator.state == FocusReticleState.LOCKED) 3.2.dp.toPx() else 2.2.dp.toPx(),
                    center = Offset(w / 2f, h / 2f)
                )
            }
        }
    }
}

/**
 * Compact Liquid Glass HUD pair for quick Zoom (1× / 2×) and anti-glare Exposure Compensation (EV).
 */
@Composable
fun CameraLensControlPills(
    controller: CameraXSessionController,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.snapColors
    val haptic = LocalHapticFeedback.current
    val showZoom = controller.maxZoomRatio > 1.05f
    val showEv = controller.isExposureSupported
    if (!showZoom && !showEv) return

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showZoom) {
            val zoomInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .height(32.dp)
                    .liquidGlass(
                        shape = CircleShape,
                        tone = GlassTone.CameraOverlay,
                        interactionSource = zoomInteraction,
                        pressedScale = 0.92f
                    )
                    .clickable(
                        interactionSource = zoomInteraction,
                        indication = null,
                        role = Role.Button,
                        onClickLabel = "Đổi mức thu phóng"
                    ) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        controller.toggleQuickZoom()
                    }
                    .padding(horizontal = 13.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = CameraCaptureLogic.formatZoomLabel(controller.zoomRatio),
                    color = Color(0xFFFFFDF9),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        if (showEv) {
            val evActive = controller.exposureIndex != 0
            val evInteraction = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .height(32.dp)
                    .liquidGlass(
                        shape = CircleShape,
                        tone = if (evActive) GlassTone.Accent else GlassTone.CameraOverlay,
                        interactionSource = evInteraction,
                        pressedScale = 0.92f
                    )
                    .clickable(
                        interactionSource = evInteraction,
                        indication = null,
                        role = Role.Button,
                        onClickLabel = "Chỉnh độ sáng EV"
                    ) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        controller.cycleExposurePreset()
                    }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = SnapTaskIcons.Sun,
                    contentDescription = null,
                    tint = if (evActive) colors.onFlash else Color(0xFFFFFDF9),
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = CameraCaptureLogic.formatExposureLabel(
                        controller.exposureIndex,
                        controller.exposureStep
                    ),
                    color = if (evActive) colors.onFlash else Color(0xFFFFFDF9),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}
