package com.snaptask.app.ui.components

import android.os.Build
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt

@Stable
class LiquidGlassBackdropState internal constructor(
    val graphicsLayer: GraphicsLayer
) {
    var rootOffset by mutableStateOf(Offset.Zero)
        internal set

    /**
     * Latest recorded backdrop dimensions in pixels.
     * Kept as a plain volatile field (not Compose MutableState) so drawWithContent never mutates
     * snapshot state during the draw phase.
     */
    @Volatile
    var recordedSize: IntSize = IntSize.Zero
        internal set

    @Volatile
    internal var hasValidRecording: Boolean = false

    /** Incremented when an external caller explicitly requests source re-recording. */
    var sourceTick by mutableLongStateOf(0L)
        internal set

    /**
     * Incremented whenever a new source frame (GraphicsLayer or live TextureView bitmap) is ready.
     * Read ONLY by sibling [liquidGlass] consumers so source drawing never self-invalidates.
     */
    var consumerTick by mutableLongStateOf(0L)
        internal set

    @Volatile
    var isSourceAttached: Boolean = false
        internal set

    /**
     * Crash-proof high-clarity live camera frame snapshot sampled via TextureView.getBitmap(),
     * allowing real-time AGSL rim refraction over live camera video without recording AndroidView
     * into a Compose GraphicsLayer.
     */
    var liveBitmap by mutableStateOf<ImageBitmap?>(null)
        internal set

    @Volatile
    internal var isRecording: Boolean = false

    val hasLiveBitmap: Boolean
        get() {
            val bmp = liveBitmap ?: return false
            val size = recordedSize
            return bmp.width > 0 &&
                bmp.height > 0 &&
                LiquidGlassSafety.isSafeLayerDimensions(size.width, size.height)
        }

    val hasGraphicsLayerBackdrop: Boolean
        get() {
            val size = recordedSize
            return isSourceAttached &&
                hasValidRecording &&
                !isRecording &&
                !graphicsLayer.isReleased &&
                LiquidGlassSafety.isSafeLayerDimensions(size.width, size.height)
        }

    val isReady: Boolean
        get() = hasLiveBitmap || hasGraphicsLayerBackdrop

    fun invalidateFrame() {
        if (isSourceAttached && !graphicsLayer.isReleased) {
            sourceTick++
        }
        consumerTick++
    }

    fun updateLiveBitmap(bitmap: ImageBitmap?, hostSize: IntSize) {
        if (bitmap == null || bitmap.width <= 0 || bitmap.height <= 0) {
            liveBitmap = null
            return
        }
        if (hostSize.width > 0 && hostSize.height > 0 && recordedSize != hostSize) {
            recordedSize = hostSize
        }
        liveBitmap = bitmap
        consumerTick++
    }

    fun clearLiveBitmap() {
        if (liveBitmap != null) {
            liveBitmap = null
            consumerTick++
        }
    }
}

@Composable
fun rememberLiquidGlassBackdropState(): LiquidGlassBackdropState {
    val layer = rememberGraphicsLayer()
    return remember(layer) { LiquidGlassBackdropState(layer) }
}

val LocalLiquidGlassBackdrop = compositionLocalOf<LiquidGlassBackdropState?> { null }
val LocalBackdropInvalidator = compositionLocalOf<(() -> Unit)?> { null }

/**
 * Tracks root coordinates and size of a live camera viewfinder host WITHOUT wrapping the child
 * AndroidView/TextureView in GraphicsLayer.record(). Pair with [LiquidGlassBackdropState.updateLiveBitmap].
 */
fun Modifier.liquidGlassLiveBitmapHost(
    state: LiquidGlassBackdropState,
    enabled: Boolean = true
): Modifier = composed {
    val context = LocalContext.current
    val isLowRam = remember(context) { isLowRamHardware(context) }
    val active = enabled && !isLowRam && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    DisposableEffect(state, active) {
        if (!active) {
            state.clearLiveBitmap()
        }
        onDispose {
            state.clearLiveBitmap()
        }
    }

    if (!active) {
        this
    } else {
        this.onGloballyPositioned { coords ->
            if (coords.isAttached) {
                state.rootOffset = coords.positionInRoot()
                if (coords.size.width > 0 && coords.size.height > 0 && state.recordedSize != coords.size) {
                    state.recordedSize = coords.size
                }
            }
        }
    }
}

/**
 * Marks a pure-Compose background layer as the live optical source for sibling [liquidGlass]
 * overlays. Never attach to an AndroidView/TextureView or nest inside another backdrop source.
 */
fun Modifier.liquidGlassBackdropSource(
    state: LiquidGlassBackdropState,
    enabled: Boolean = true
): Modifier = composed {
    val context = LocalContext.current
    val isLowRam = remember(context) { isLowRamHardware(context) }
    val supportsBackdrop = !isLowRam && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val active = enabled && supportsBackdrop
    val currentActive by rememberUpdatedState(active)
    val currentState by rememberUpdatedState(state)

    DisposableEffect(state, active) {
        state.isSourceAttached = active
        if (!active) {
            state.hasValidRecording = false
            if (!state.hasLiveBitmap) {
                state.recordedSize = IntSize.Zero
            }
        }
        onDispose {
            state.isSourceAttached = false
            state.hasValidRecording = false
            if (!state.hasLiveBitmap) {
                state.recordedSize = IntSize.Zero
            }
        }
    }

    if (!supportsBackdrop) {
        this
    } else {
        // Keep the modifier chain structurally stable when `enabled` toggles so AnimatedContent
        // never detaches/rebuilds draw nodes mid-transition.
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
