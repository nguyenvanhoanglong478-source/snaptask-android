package com.snaptask.app.ui.screens.camera

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RenderEffect as ComposeRenderEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.snaptask.app.ui.components.LiquidGlassSafety
import com.snaptask.app.ui.components.SnapMotion
import com.snaptask.app.ui.components.isLowRamHardware
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

@Stable
internal class CameraBlurBackdropState internal constructor(
    val graphicsLayer: GraphicsLayer
) {
    var rootOffset by mutableStateOf(Offset.Zero)
        internal set

    @Volatile
    var recordedSize: IntSize = IntSize.Zero
        internal set

    @Volatile
    internal var hasValidRecording: Boolean = false

    @Volatile
    internal var isRecording: Boolean = false

    @Volatile
    var isSourceAttached: Boolean = false
        internal set

    var sourceTick by mutableLongStateOf(0L)
        internal set

    var consumerTick by mutableLongStateOf(0L)
        internal set

    var isLiveBlurActive by mutableStateOf(false)
        internal set

    var isPhotoModeAttached by mutableStateOf(false)
        internal set

    @Volatile
    var liveBitmapHostSize: IntSize = IntSize.Zero
        internal set

    @Volatile
    var liveBitmap: ImageBitmap? = null
        internal set

    val hasLiveBitmap: Boolean
        get() {
            val bmp = liveBitmap ?: return false
            val curSize = recordedSize
            val bmpHost = liveBitmapHostSize
            return bmp.width > 0 &&
                bmp.height > 0 &&
                LiquidGlassSafety.isSafeLayerDimensions(curSize.width, curSize.height) &&
                CameraCaptureLogic.isLiveBlurSizeCompatible(
                    bmpHost.width,
                    bmpHost.height,
                    curSize.width,
                    curSize.height
                )
        }

    val hasPhotoLayer: Boolean
        get() {
            val size = recordedSize
            return isSourceAttached &&
                hasValidRecording &&
                !isRecording &&
                !graphicsLayer.isReleased &&
                LiquidGlassSafety.isSafeLayerDimensions(size.width, size.height)
        }

    val isReady: Boolean
        get() = hasLiveBitmap || hasPhotoLayer

    fun updateLiveBitmap(bitmap: ImageBitmap?, hostSize: IntSize) {
        if (bitmap == null || bitmap.width <= 0 || bitmap.height <= 0) {
            liveBitmap = null
            liveBitmapHostSize = IntSize.Zero
            isLiveBlurActive = false
            return
        }
        liveBitmapHostSize = hostSize
        if (hostSize.width > 0 && hostSize.height > 0 && recordedSize == IntSize.Zero) {
            recordedSize = hostSize
        }
        liveBitmap = bitmap
        consumerTick++
    }

    fun clearLiveBitmap() {
        val hadContent = liveBitmap != null || liveBitmapHostSize != IntSize.Zero || isLiveBlurActive
        liveBitmap = null
        liveBitmapHostSize = IntSize.Zero
        isLiveBlurActive = false
        if (hadContent) {
            consumerTick++
        }
    }

    fun invalidatePhoto() {
        if (isSourceAttached && !graphicsLayer.isReleased) {
            sourceTick++
        }
        consumerTick++
    }
}

private class CachedBlurEffectHolder {
    var blurPxCached: Float = -1f
    var blurEffect: ComposeRenderEffect? = null
}

@Composable
internal fun rememberCameraBlurBackdropState(): CameraBlurBackdropState {
    val layer = rememberGraphicsLayer()
    return remember(layer) { CameraBlurBackdropState(layer) }
}

internal val LocalCameraBlurBackdrop = compositionLocalOf<CameraBlurBackdropState?> { null }

/**
 * Samples compact 240px live camera frames at ~30fps while previewing so viewfinder HUD pills
 * render standard frosted Gaussian blur over live camera video without Liquid Glass refraction.
 */
@Composable
internal fun BindLiveCameraBlur(
    cameraController: CameraXSessionController,
    backdrop: CameraBlurBackdropState,
    cameraState: CameraState,
    hasCameraPermission: Boolean,
    pauseSampling: Boolean = false
) {
    val context = LocalContext.current
    val isLowRam = remember(context) { isLowRamHardware(context) }
    val isPreviewReady = cameraState == CameraState.PREVIEWING &&
        hasCameraPermission &&
        !pauseSampling &&
        cameraController.isPreviewStreaming &&
        !cameraController.isRebinding

    LaunchedEffect(
        cameraState,
        hasCameraPermission,
        pauseSampling,
        isLowRam,
        cameraController.cameraSelector,
        cameraController.isPreviewStreaming,
        cameraController.isRebinding,
        cameraController.previewLayoutToken
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            !isLowRam &&
            isPreviewReady
        ) {
            backdrop.isLiveBlurActive = false
            delay(CameraCaptureLogic.CAMERA_BLUR_SETTLE_DELAY_MS)
            var lastSampleNanos = 0L
            while (isActive) {
                val frameNanos = withFrameNanos { it }
                if (lastSampleNanos == 0L ||
                    frameNanos - lastSampleNanos >= CameraCaptureLogic.CAMERA_BLUR_FRAME_INTERVAL_NANOS
                ) {
                    val frame = cameraController.captureLiveBlurFrame()
                    if (frame != null) {
                        backdrop.updateLiveBitmap(frame.first, frame.second)
                        backdrop.isLiveBlurActive = true
                        lastSampleNanos = frameNanos
                    }
                }
            }
        } else {
            backdrop.isLiveBlurActive = false
            if (cameraState != CameraState.PREVIEWING || !hasCameraPermission || pauseSampling) {
                backdrop.clearLiveBitmap()
            }
            if (cameraState == CameraState.CAPTURED) {
                backdrop.invalidatePhoto()
            }
        }
    }
}

/**
 * Tracks viewfinder geometry and optionally records static captured photos into [state.graphicsLayer]
 * while keeping live `PreviewView` / `TextureView` hardware surfaces untouched by `GraphicsLayer.record()`.
 */
internal fun Modifier.cameraBlurSource(
    state: CameraBlurBackdropState,
    livePreviewEnabled: Boolean,
    photoLayerEnabled: Boolean
): Modifier = composed {
    val context = LocalContext.current
    val isLowRam = remember(context) { isLowRamHardware(context) }
    val supportsBlur = !isLowRam && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val trackPosition = supportsBlur && (livePreviewEnabled || photoLayerEnabled)
    val activePhoto = supportsBlur && photoLayerEnabled
    val currentTrackPosition by rememberUpdatedState(trackPosition)
    val currentActivePhoto by rememberUpdatedState(activePhoto)
    val currentState by rememberUpdatedState(state)

    DisposableEffect(state, activePhoto) {
        state.isSourceAttached = activePhoto
        state.isPhotoModeAttached = activePhoto
        if (!activePhoto) {
            state.hasValidRecording = false
            if (!state.hasLiveBitmap) {
                state.recordedSize = IntSize.Zero
            }
        }
        onDispose {
            state.isSourceAttached = false
            state.isPhotoModeAttached = false
            state.hasValidRecording = false
            if (!state.hasLiveBitmap) {
                state.recordedSize = IntSize.Zero
            }
        }
    }

    DisposableEffect(state, livePreviewEnabled) {
        if (!livePreviewEnabled) {
            state.clearLiveBitmap()
        }
        onDispose {
            state.clearLiveBitmap()
        }
    }

    if (!supportsBlur) {
        this
    } else {
        this
            .onGloballyPositioned { coords ->
                if (currentTrackPosition && coords.isAttached) {
                    currentState.rootOffset = coords.positionInRoot()
                    val newSize = coords.size
                    if (newSize != currentState.recordedSize &&
                        LiquidGlassSafety.isSafeLayerDimensions(newSize.width, newSize.height)
                    ) {
                        currentState.recordedSize = newSize
                        if (currentActivePhoto) {
                            currentState.consumerTick++
                        }
                    }
                }
            }
            .drawWithContent {
                val st = currentState
                if (!currentActivePhoto) {
                    st.hasValidRecording = false
                    drawContent()
                    return@drawWithContent
                }
                @Suppress("UNUSED_VARIABLE")
                val tick = st.sourceTick
                val w = size.width.roundToInt()
                val h = size.height.roundToInt()
                val canRecord = st.isSourceAttached &&
                    !st.isRecording &&
                    !st.graphicsLayer.isReleased &&
                    LiquidGlassSafety.isSafeLayerDimensions(w, h)

                if (canRecord) {
                    val targetSize = IntSize(w, h)
                    var recordedOk = false
                    st.isRecording = true
                    try {
                        st.graphicsLayer.record(size = targetSize) {
                            this@drawWithContent.drawContent()
                        }
                        recordedOk = true
                    } catch (_: Throwable) {
                        st.hasValidRecording = false
                        st.recordedSize = IntSize.Zero
                    } finally {
                        st.isRecording = false
                    }

                    if (recordedOk && !st.graphicsLayer.isReleased) {
                        st.recordedSize = targetSize
                        st.hasValidRecording = true
                        val drawn = runCatching { drawLayer(st.graphicsLayer) }.isSuccess
                        if (!drawn) {
                            st.hasValidRecording = false
                            st.recordedSize = IntSize.Zero
                            drawContent()
                        }
                    } else {
                        st.hasValidRecording = false
                        drawContent()
                    }
                } else {
                    st.hasValidRecording = false
                    drawContent()
                }
            }
    }
}

/**
 * Standard Gaussian frosted blur overlay for controls inside the camera viewfinder frame
 * (Android 12+ `RenderEffect.createBlurEffect` with clean translucent dark fallback on older or
 * low-RAM hardware; zero Liquid Glass refraction or droplet deformation).
 */
internal fun Modifier.cameraFrostedBlur(
    shape: Shape,
    tintColor: Color = Color(0x4D141210),
    fallbackColor: Color = Color(0x8A141210),
    borderColor: Color = Color(0x36FFFFFF),
    blurRadiusDp: Float = 14f,
    useBackdrop: Boolean = true,
    interactionSource: MutableInteractionSource? = null,
    pressedScale: Float = 0.94f,
    enabled: Boolean = true
): Modifier = composed {
    val context = LocalContext.current
    val isLowRam = remember(context) { isLowRamHardware(context) }

    val candidateBackdrop = if (useBackdrop && !isLowRam) LocalCameraBlurBackdrop.current else null
    val currentBackdrop by rememberUpdatedState(candidateBackdrop)

    var everHadBackdrop by remember { mutableStateOf(candidateBackdrop != null) }
    if (candidateBackdrop != null && !everHadBackdrop) {
        everHadBackdrop = true
    }
    val allowSamplingLayer = everHadBackdrop && useBackdrop && !isLowRam && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val localSampleLayer = if (allowSamplingLayer) rememberGraphicsLayer() else null
    val effectHolder = remember(allowSamplingLayer) {
        if (allowSamplingLayer) CachedBlurEffectHolder() else null
    }

    DisposableEffect(localSampleLayer, effectHolder) {
        onDispose {
            if (localSampleLayer != null && !localSampleLayer.isReleased) {
                runCatching { localSampleLayer.renderEffect = null }
            }
            effectHolder?.blurEffect = null
            effectHolder?.blurPxCached = -1f
        }
    }

    var ownRootOffset by remember { mutableStateOf(Offset.Zero) }
    val isPressed = interactionSource?.collectIsPressedAsState()?.value == true
    val animatedScale by animateFloatAsState(
        targetValue = if (isPressed && enabled) pressedScale else 1f,
        animationSpec = SnapMotion.PressSpring,
        label = "CameraBlurPressScale"
    )
    val wantsLiveBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        useBackdrop &&
        !isLowRam &&
        candidateBackdrop != null &&
        (candidateBackdrop.isPhotoModeAttached || candidateBackdrop.isLiveBlurActive)
    val blurRevealAlpha by animateFloatAsState(
        targetValue = if (wantsLiveBlur) 1f else 0f,
        animationSpec = tween(durationMillis = 160),
        label = "CameraBlurRevealAlpha"
    )

    val posModifier = if (allowSamplingLayer) {
        Modifier.onGloballyPositioned { coords ->
            if (coords.isAttached && currentBackdrop != null) {
                ownRootOffset = coords.positionInRoot()
            }
        }
    } else {
        Modifier
    }

    this
        .then(posModifier)
        .graphicsLayer {
            scaleX = animatedScale
            scaleY = animatedScale
            alpha = if (enabled) 1f else 0.42f
        }
        .clip(shape)
        .drawWithCache {
            val outline = shape.createOutline(size, layoutDirection, this)
            val clipOutlinePath = Path().apply {
                when (outline) {
                    is Outline.Rectangle -> addRect(outline.rect)
                    is Outline.Rounded -> addRoundRect(outline.roundRect)
                    is Outline.Generic -> addPath(outline.path)
                }
            }
            val blurPx = (blurRadiusDp * density).coerceIn(4f, 44f)
            val pad = (blurPx * 0.75f).roundToInt().coerceIn(12, 36)
            val strokePx = 0.75.dp.toPx()

            onDrawBehind {
                val activeBackdrop = currentBackdrop
                @Suppress("UNUSED_VARIABLE")
                val liveTick = activeBackdrop?.consumerTick ?: 0L
                val w = size.width.roundToInt()
                val h = size.height.roundToInt()
                val bufW = w + pad * 2
                val bufH = h + pad * 2

                var drewBlur = false
                if (
                    blurRevealAlpha > 0.01f &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    activeBackdrop != null &&
                    localSampleLayer != null &&
                    effectHolder != null &&
                    activeBackdrop.isReady &&
                    !localSampleLayer.isReleased &&
                    LiquidGlassSafety.isSafeLayerDimensions(w, h) &&
                    LiquidGlassSafety.isSafeLayerDimensions(bufW, bufH)
                ) {
                    val relX = ownRootOffset.x - activeBackdrop.rootOffset.x
                    val relY = ownRootOffset.y - activeBackdrop.rootOffset.y

                    if (relX.isFinite() && relY.isFinite()) {
                        val canDrawLive = activeBackdrop.hasLiveBitmap
                        val canDrawPhoto = activeBackdrop.hasPhotoLayer
                        val liveBmp = activeBackdrop.liveBitmap
                        val hostSize = activeBackdrop.recordedSize
                        val hasValidHost = hostSize.width > 0 && hostSize.height > 0

                        try {
                            if (canDrawLive && liveBmp != null && hasValidHost) {
                                localSampleLayer.record(size = IntSize(bufW, bufH)) {
                                    drawRect(color = Color(0xFF141210))
                                    drawImage(
                                        image = liveBmp,
                                        dstOffset = IntOffset(
                                            (-relX + pad).roundToInt(),
                                            (-relY + pad).roundToInt()
                                        ),
                                        dstSize = hostSize,
                                        filterQuality = FilterQuality.Low
                                    )
                                }
                            } else if (canDrawPhoto) {
                                localSampleLayer.record(size = IntSize(bufW, bufH)) {
                                    drawRect(color = Color(0xFF141210))
                                    translate(left = -relX + pad, top = -relY + pad) {
                                        drawLayer(activeBackdrop.graphicsLayer)
                                    }
                                }
                            } else {
                                throw IllegalStateException("No ready camera blur source")
                            }

                            val cachedBlur = if (effectHolder.blurPxCached == blurPx && effectHolder.blurEffect != null) {
                                effectHolder.blurEffect
                            } else {
                                runCatching {
                                    AndroidRenderEffect.createBlurEffect(
                                        blurPx,
                                        blurPx,
                                        Shader.TileMode.CLAMP
                                    ).asComposeRenderEffect()
                                }.getOrNull()?.also { built ->
                                    effectHolder.blurPxCached = blurPx
                                    effectHolder.blurEffect = built
                                }
                            }

                            if (cachedBlur != null && !localSampleLayer.isReleased) {
                                if (blurRevealAlpha < 0.99f) {
                                    drawOutline(outline = outline, color = fallbackColor)
                                }
                                localSampleLayer.renderEffect = cachedBlur
                                localSampleLayer.alpha = blurRevealAlpha
                                clipPath(clipOutlinePath) {
                                    translate(left = -pad.toFloat(), top = -pad.toFloat()) {
                                        drawLayer(localSampleLayer)
                                    }
                                    drawOutline(
                                        outline = outline,
                                        color = tintColor.copy(alpha = tintColor.alpha * blurRevealAlpha)
                                    )
                                }
                                drawOutline(
                                    outline = outline,
                                    color = borderColor,
                                    style = Stroke(width = strokePx)
                                )
                                drewBlur = true
                            }
                        } catch (_: Throwable) {
                            drewBlur = false
                        }
                    }
                }

                if (!drewBlur) {
                    if (localSampleLayer != null && !localSampleLayer.isReleased) {
                        localSampleLayer.alpha = 1f
                        if (localSampleLayer.renderEffect != null) {
                            runCatching { localSampleLayer.renderEffect = null }
                        }
                    }
                    drawOutline(outline = outline, color = fallbackColor)
                    drawOutline(
                        outline = outline,
                        color = borderColor,
                        style = Stroke(width = strokePx)
                    )
                }
            }
        }
}
