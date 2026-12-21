package com.snaptask.app.ui.screens.camera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Matrix
import android.graphics.Paint
import android.util.Size as AndroidSize
import android.view.Surface
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.unit.IntSize
import androidx.core.content.ContextCompat
import com.google.common.util.concurrent.ListenableFuture
import com.snaptask.app.R
import com.snaptask.app.util.FileUtils
import com.snaptask.app.util.ImageCompressor
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.math.abs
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
    var previewUseCase by mutableStateOf<Preview?>(null)
        internal set
    var imageCapture by mutableStateOf<ImageCapture?>(null)
        internal set
    var isPreviewStreaming by mutableStateOf(false)
        internal set
    var isRebinding by mutableStateOf(false)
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

    @Volatile
    internal var isDisposed: Boolean = false

    private var cachedPreviewViewRef: PreviewView? = null
    internal var cachedTextureView: TextureView? = null
    private var rawBlurBuffer: Bitmap? = null
    private var liveBackdropBufferA: Bitmap? = null
    private var liveBackdropBufferB: Bitmap? = null
    private var liveImageBitmapA: ImageBitmap? = null
    private var liveImageBitmapB: ImageBitmap? = null
    private var liveCanvasA: Canvas? = null
    private var liveCanvasB: Canvas? = null
    private var liveBackdropUseA: Boolean = true
    private val blurDrawMatrix = Matrix()
    private val blurSamplePaint = Paint(Paint.FILTER_BITMAP_FLAG)

    val isFrontCamera: Boolean
        get() = cameraSelector == CameraSelector.DEFAULT_FRONT_CAMERA

    /**
     * Captures a transform-exact 240px live preview frame aligned to [PreviewView] bounds (respecting
     * aspect crop, rotation, and sensor mirror via `TextureView` View matrix) using preallocated
     * ping-pong buffers without touching full-resolution bitmaps on the Main Thread.
     */
    fun captureLiveBlurFrame(): Pair<ImageBitmap, IntSize>? {
        if (isDisposed || isCapturing || isRebinding || !isPreviewStreaming) return null
        val pv = previewView ?: return null
        if (!pv.isAttachedToWindow || !pv.isShown) return null
        val vw = pv.width
        val vh = pv.height
        val outDims = CameraCaptureLogic.computeCameraBlurFrameSize(vw, vh) ?: return null
        val (outW, outH) = outDims

        return runCatching {
            if (cachedPreviewViewRef !== pv || cachedTextureView?.isAttachedToWindow != true) {
                cachedPreviewViewRef = pv
                cachedTextureView = findTextureView(pv)
            }
            val texView = cachedTextureView
            if (texView == null || !texView.isAvailable || texView.width <= 0 || texView.height <= 0) {
                return@runCatching null
            }
            val rawDims = CameraCaptureLogic.computeCameraBlurFrameSize(texView.width, texView.height)
                ?: return@runCatching null
            val (rawW, rawH) = rawDims
            var rawReuse = rawBlurBuffer
            if (rawReuse == null || rawReuse.isRecycled || rawReuse.width != rawW || rawReuse.height != rawH) {
                rawReuse = Bitmap.createBitmap(rawW, rawH, Bitmap.Config.ARGB_8888)
                rawBlurBuffer = rawReuse
            }
            val grabbed = texView.getBitmap(rawReuse) ?: return@runCatching null

            val useA = liveBackdropUseA
            liveBackdropUseA = !useA
            var reuse = if (useA) liveBackdropBufferA else liveBackdropBufferB
            var imageWrapper = if (useA) liveImageBitmapA else liveImageBitmapB
            var canvas = if (useA) liveCanvasA else liveCanvasB
            if (reuse == null || reuse.isRecycled || reuse.width != outW || reuse.height != outH ||
                imageWrapper == null || canvas == null
            ) {
                reuse = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
                imageWrapper = reuse.asImageBitmap()
                canvas = Canvas(reuse)
                if (useA) {
                    liveBackdropBufferA = reuse
                    liveImageBitmapA = imageWrapper
                    liveCanvasA = canvas
                } else {
                    liveBackdropBufferB = reuse
                    liveImageBitmapB = imageWrapper
                    liveCanvasB = canvas
                }
            }

            blurDrawMatrix.reset()
            blurDrawMatrix.postScale(
                texView.width.toFloat() / grabbed.width.toFloat(),
                texView.height.toFloat() / grabbed.height.toFloat()
            )
            var current: View = texView
            var depth = 0
            while (current !== pv && depth < 6) {
                blurDrawMatrix.postConcat(current.matrix)
                blurDrawMatrix.postTranslate(current.left.toFloat(), current.top.toFloat())
                val parent = current.parent as? View ?: break
                current = parent
                depth++
            }
            blurDrawMatrix.postScale(
                outW.toFloat() / vw.toFloat(),
                outH.toFloat() / vh.toFloat()
            )
            canvas.drawColor(AndroidColor.rgb(0x14, 0x12, 0x10))
            canvas.drawBitmap(grabbed, blurDrawMatrix, blurSamplePaint)
            Pair(imageWrapper, IntSize(vw, vh))
        }.getOrNull()
    }

    private fun findTextureView(view: View): TextureView? {
        if (view is TextureView) return view
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                val found = findTextureView(view.getChildAt(i))
                if (found != null) return found
            }
        }
        return null
    }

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
        isRebinding = true
        isPreviewStreaming = false
        cachedTextureView = null
        cameraSelector = if (cameraSelector == CameraSelector.DEFAULT_BACK_CAMERA) {
            CameraSelector.DEFAULT_FRONT_CAMERA
        } else {
            CameraSelector.DEFAULT_BACK_CAMERA
        }
    }

    internal fun syncTargetRotation() {
        val rot = runCatching { previewView?.display?.rotation }.getOrNull() ?: Surface.ROTATION_0
        previewUseCase?.targetRotation = rot
        imageCapture?.targetRotation = rot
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

    private suspend fun convergeTorchExposure(cam: Camera) {
        val pv = previewView
        if (pv != null && pv.width > 0 && pv.height > 0) {
            val centerX = pv.width * 0.5f
            val centerY = pv.height * 0.5f
            val meteringPoint = runCatching {
                pv.meteringPointFactory.createPoint(centerX, centerY, 0.42f)
            }.getOrNull()
            if (meteringPoint != null) {
                val action = FocusMeteringAction.Builder(
                    meteringPoint,
                    FocusMeteringAction.FLAG_AE or FocusMeteringAction.FLAG_AWB or FocusMeteringAction.FLAG_AF
                )
                    .setAutoCancelDuration(3, TimeUnit.SECONDS)
                    .build()
                val fallbackAction = FocusMeteringAction.Builder(
                    meteringPoint,
                    FocusMeteringAction.FLAG_AE or FocusMeteringAction.FLAG_AWB
                )
                    .setAutoCancelDuration(3, TimeUnit.SECONDS)
                    .build()
                val chosen = when {
                    runCatching { cam.cameraInfo.isFocusMeteringSupported(action) }.getOrDefault(false) -> action
                    runCatching { cam.cameraInfo.isFocusMeteringSupported(fallbackAction) }.getOrDefault(false) -> fallbackAction
                    else -> null
                }
                if (chosen != null) {
                    runCatching {
                        cam.cameraControl.startFocusAndMetering(chosen).awaitSafely(460L)
                    }
                }
            }
        }
        // Give the ISP pipeline a short window to push the torch-converged AE frame before capture.
        delay(140L)
    }

    fun capturePhoto(
        filePrefix: String = "raw_",
        onTriggerHaptic: () -> Unit,
        onCaptured: (compressedPath: String) -> Unit
    ) {
        if (isCapturing || isDisposed) return
        val capture = imageCapture
        if (capture == null) {
            onError(context.getString(R.string.cam_err_initializing))
            return
        }

        isCapturing = true
        onTriggerHaptic()

        scope.launch {
            var rawFile: File? = null
            var submitted = false
            val cam = boundCamera
            val capturedFlashMode = flashMode
            val savedUserEv = exposureIndex
            val useTorchSync = cam != null &&
                CameraCaptureLogic.usesTorchSyncedCapture(capturedFlashMode, hasFlashUnit)
            var temporaryTorchEnabled = false
            var temporaryEvAdjusted = false

            fun restoreAfterCapture() {
                if (temporaryTorchEnabled && cam != null && flashMode != CameraFlashMode.TORCH) {
                    runCatching { cam.cameraControl.enableTorch(false) }
                    temporaryTorchEnabled = false
                }
                if (temporaryEvAdjusted && isExposureSupported && cam != null) {
                    runCatching { cam.cameraControl.setExposureCompensationIndex(savedUserEv) }
                    temporaryEvAdjusted = false
                }
            }

            try {
                var effectiveCaptureFlashMode = CameraCaptureLogic.toImageCaptureFlashMode(
                    capturedFlashMode,
                    hasFlashUnit
                )

                // Torch-Synced AE-Converged Flash (CameraFlashMode.ON):
                // Keeps LED steadily lit across the full shutter exposure so Xiaomi/OEM HAL strobe
                // desync can never produce a dark photo, while converging AE after LED turn-on to
                // prevent close-range whiteout glare.
                val torchCam = if (useTorchSync) cam else null
                if (torchCam != null) {
                    val torchTurnedOn = try {
                        val future = torchCam.cameraControl.enableTorch(true)
                        withTimeoutOrNull(350L) {
                            suspendCancellableCoroutine<Boolean> { cont ->
                                future.addListener(
                                    {
                                        val ok = runCatching { future.get(); true }.getOrDefault(false)
                                        if (cont.isActive) cont.resume(ok)
                                    },
                                    ContextCompat.getMainExecutor(context)
                                )
                            }
                        } == true
                    } catch (_: Throwable) {
                        false
                    }

                    if (torchTurnedOn) {
                        temporaryTorchEnabled = true
                        effectiveCaptureFlashMode = ImageCapture.FLASH_MODE_OFF

                        if (isExposureSupported) {
                            val antiGlareEv = CameraCaptureLogic.computeFlashEvIndex(
                                currentEvIndex = savedUserEv,
                                lowerBound = minExposureIndex,
                                upperBound = maxExposureIndex,
                                evStep = exposureStep
                            )
                            if (antiGlareEv != savedUserEv) {
                                runCatching {
                                    torchCam.cameraControl.setExposureCompensationIndex(antiGlareEv).awaitSafely(200L)
                                    temporaryEvAdjusted = true
                                }
                            }
                        }
                        // Allow LED brightness to ramp up, then meter AE/AWB/AF on the torch-lit scene.
                        delay(140L)
                        convergeTorchExposure(torchCam)
                    } else {
                        // Hardware rejected torch mode; fall back cleanly to CameraX native FLASH_MODE_ON.
                        effectiveCaptureFlashMode = ImageCapture.FLASH_MODE_ON
                    }
                }

                if (isDisposed) {
                    restoreAfterCapture()
                    isCapturing = false
                    return@launch
                }

                val pv = previewView
                capture.targetRotation = runCatching { pv?.display?.rotation }.getOrNull() ?: Surface.ROTATION_0
                capture.flashMode = effectiveCaptureFlashMode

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
                            restoreAfterCapture()
                            if (isDisposed) {
                                FileUtils.deleteTaskImages(createdRaw.absolutePath)
                                isCapturing = false
                                return
                            }
                            scope.launch {
                                try {
                                    val compressedPath = ImageCompressor.compressPhoto(
                                        context,
                                        createdRaw
                                    )
                                    focusIndicator = null
                                    if (!isDisposed) {
                                        onCaptured(compressedPath)
                                    } else {
                                        FileUtils.deleteTaskImages(compressedPath)
                                    }
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (_: Throwable) {
                                    if (!isDisposed) {
                                        onError(context.getString(R.string.cam_err_process_failed))
                                    }
                                } finally {
                                    FileUtils.deleteTaskImages(createdRaw.absolutePath)
                                    isCapturing = false
                                }
                            }
                        }

                        override fun onError(exception: ImageCaptureException) {
                            restoreAfterCapture()
                            FileUtils.deleteTaskImages(createdRaw.absolutePath)
                            isCapturing = false
                            if (!isDisposed) {
                                onError(context.getString(R.string.cam_err_capture_steady))
                            }
                        }
                    }
                )
            } catch (e: CancellationException) {
                submitted = false
                restoreAfterCapture()
                FileUtils.deleteTaskImages(rawFile?.absolutePath)
                isCapturing = false
                throw e
            } catch (_: Throwable) {
                submitted = false
                restoreAfterCapture()
                FileUtils.deleteTaskImages(rawFile?.absolutePath)
                isCapturing = false
                if (!isDisposed) {
                    onError(context.getString(R.string.cam_err_capture_failed))
                }
            } finally {
                if (!submitted) {
                    restoreAfterCapture()
                    isCapturing = false
                }
            }
        }
    }

    internal fun releaseAll() {
        runCatching { boundCamera?.cameraControl?.enableTorch(false) }
        runCatching { cameraProvider?.unbindAll() }
        boundCamera = null
        previewUseCase = null
        imageCapture = null
        isPreviewStreaming = false
        isRebinding = false
        focusIndicator = null
        cachedPreviewViewRef = null
        cachedTextureView = null
        rawBlurBuffer = null
        liveBackdropBufferA = null
        liveBackdropBufferB = null
        liveImageBitmapA = null
        liveImageBitmapB = null
        liveCanvasA = null
        liveCanvasB = null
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
            if (controller.isDisposed) return@addListener
            try {
                controller.cameraProvider = providerFuture.get()
            } catch (_: Throwable) {
                if (!controller.isDisposed) {
                    currentOnError(context.getString(R.string.cam_err_init_service))
                }
            }
        }, ContextCompat.getMainExecutor(context))
    }

    // Re-bind cleanly whenever preview enters view, layout settles (width > 0), or lens flips.
    val pv = controller.previewView
    val layoutReady = pv != null && pv.width > 0 && pv.height > 0 && controller.previewLayoutToken > 0

    DisposableEffect(pv) {
        if (pv == null) {
            controller.isPreviewStreaming = false
            onDispose {}
        } else {
            val streamObserver = Observer<PreviewView.StreamState> { state ->
                controller.isPreviewStreaming = (state == PreviewView.StreamState.STREAMING)
            }
            pv.previewStreamState.observeForever(streamObserver)
            onDispose {
                pv.previewStreamState.removeObserver(streamObserver)
                controller.isPreviewStreaming = false
            }
        }
    }

    LaunchedEffect(controller.previewLayoutToken, pv) {
        if (pv != null) {
            controller.syncTargetRotation()
        }
    }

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

        controller.isRebinding = true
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

            val rotation = runCatching { activeView.display?.rotation }.getOrNull() ?: Surface.ROTATION_0
            val previewUseCase = Preview.Builder()
                .setResolutionSelector(resolutionSelector)
                .setTargetRotation(rotation)
                .build()
                .also { it.setSurfaceProvider(activeView.surfaceProvider) }

            val captureUseCase = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .setResolutionSelector(resolutionSelector)
                .setTargetRotation(rotation)
                .build()

            val useCaseGroupBuilder = UseCaseGroup.Builder()
                .addUseCase(previewUseCase)
                .addUseCase(captureUseCase)
            runCatching { activeView.viewPort }.getOrNull()?.let { useCaseGroupBuilder.setViewPort(it) }

            provider.unbindAll()
            controller.cachedTextureView = null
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
            controller.previewUseCase = previewUseCase
            controller.boundCamera = cam
            controller.imageCapture = captureUseCase
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            if (!controller.isDisposed) {
                currentOnError(context.getString(R.string.cam_err_bind_lens))
            }
        } finally {
            controller.isRebinding = false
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

    DisposableEffect(controller) {
        controller.isDisposed = false
        onDispose {
            controller.isDisposed = true
            controller.releaseAll()
            controller.previewView = null
        }
    }

    return controller
}
