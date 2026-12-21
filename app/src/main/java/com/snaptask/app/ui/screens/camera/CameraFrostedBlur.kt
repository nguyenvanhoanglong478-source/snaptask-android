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
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.snaptask.app.ui.components.LiquidGlassSafety
import com.snaptask.app.ui.components.SnapMotion
import com.snaptask.app.ui.components.isLowRamHardware
import kotlin.math.roundToInt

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

    var isPhotoModeAttached by mutableStateOf(false)
        internal set

    var sourceTick by mutableLongStateOf(0L)
        internal set

    var consumerTick by mutableLongStateOf(0L)
        internal set

    val hasPhotoLayer: Boolean
        get() {
            val size = recordedSize
            return isSourceAttached &&
                hasValidRecording &&
                !isRecording &&
                !graphicsLayer.isReleased &&
                LiquidGlassSafety.isSafeLayerDimensions(size.width, size.height)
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
 * Records static captured photos into [state.graphicsLayer] on Android 12+ non-low-RAM devices so
 * HUD badges and caption pills render real frosted Gaussian blur over captured photos with zero
 * `Bitmap` copies, while staying inactive during live camera preview.
 */
internal fun Modifier.cameraBlurSource(
    state: CameraBlurBackdropState,
    enabled: Boolean
): Modifier = composed {
    val context = LocalContext.current
    val isLowRam = remember(context) { isLowRamHardware(context) }
    val supportsBlur = !isLowRam && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val active = supportsBlur && enabled
    val currentActive by rememberUpdatedState(active)
    val currentState by rememberUpdatedState(state)

    DisposableEffect(state, active) {
        state.isSourceAttached = active
        state.isPhotoModeAttached = active
        if (!active) {
            state.hasValidRecording = false
            state.recordedSize = IntSize.Zero
        }
        onDispose {
            state.isSourceAttached = false
            state.isPhotoModeAttached = false
            state.hasValidRecording = false
            state.recordedSize = IntSize.Zero
        }
    }

    if (!supportsBlur) {
        this
    } else {
        this
            .onGloballyPositioned { coords ->
                if (currentActive && coords.isAttached) {
                    currentState.rootOffset = coords.positionInRoot()
                    val newSize = coords.size
                    if (newSize != currentState.recordedSize &&
                        LiquidGlassSafety.isSafeLayerDimensions(newSize.width, newSize.height)
                    ) {
                        currentState.recordedSize = newSize
                        currentState.consumerTick++
                    }
                }
            }
            .drawWithContent {
                val st = currentState
                if (!currentActive) {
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
 * Viewfinder HUD surface modifier:
 * - Over live camera preview (`LocalCameraBlurBackdrop.current == null`), draws a clean
 *   hardware-translucent scrim + crisp border with zero bitmap sampling and 0ms latency.
 * - Over static captured photos (Android 12+ non-low-RAM), applies real `RenderEffect` Gaussian
 *   blur via Compose `GraphicsLayer` with a smooth 160ms fade-in.
 */
internal fun Modifier.cameraFrostedBlur(
    shape: Shape,
    tintColor: Color = Color(0x4D141210),
    fallbackColor: Color = Color(0x7A141210),
    borderColor: Color = Color(0x42FFFFFF),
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
    val wantsPhotoBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        useBackdrop &&
        !isLowRam &&
        candidateBackdrop != null &&
        candidateBackdrop.isPhotoModeAttached
    val blurRevealAlpha by animateFloatAsState(
        targetValue = if (wantsPhotoBlur) 1f else 0f,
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
                    activeBackdrop.hasPhotoLayer &&
                    !localSampleLayer.isReleased &&
                    LiquidGlassSafety.isSafeLayerDimensions(w, h) &&
                    LiquidGlassSafety.isSafeLayerDimensions(bufW, bufH)
                ) {
                    val relX = ownRootOffset.x - activeBackdrop.rootOffset.x
                    val relY = ownRootOffset.y - activeBackdrop.rootOffset.y

                    if (relX.isFinite() && relY.isFinite()) {
                        try {
                            localSampleLayer.record(size = IntSize(bufW, bufH)) {
                                drawRect(color = Color(0xFF141210))
                                translate(left = -relX + pad, top = -relY + pad) {
                                    drawLayer(activeBackdrop.graphicsLayer)
                                }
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
