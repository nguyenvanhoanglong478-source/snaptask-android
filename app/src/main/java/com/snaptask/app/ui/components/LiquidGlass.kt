package com.snaptask.app.ui.components

import android.app.ActivityManager
import android.content.Context
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RenderEffect as ComposeRenderEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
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
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.snaptask.app.ui.theme.SnapTaskColors
import com.snaptask.app.ui.theme.snapColors
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Optical surface presets for SnapTask's iPhone-style Liquid Glass controls.
 *
 * Uses rim-focused Snell light bending (28% curved perimeter lip, 30px base optical bend),
 * calm crystal-clear interior, sharp 440px live camera sampling, and smooth water-droplet
 * touch deformation (dampingRatio = 0.62).
 */
enum class GlassTone {
    /** Crystal translucent glass for everyday buttons, chips, and icon controls. */
    Neutral,

    /** Clear refractive floating glass capsule for the stationary bottom navigation dock. */
    Dock,

    /** Soft Vermilion-tinted crystal droplet for active tab indicator and selected pills. */
    Selected,

    /** Translucent ruby-vermilion optical crystal for primary CTAs and camera shutters. */
    Accent,

    /** High-clarity optical water-glass floating directly over live camera viewfinder / photos. */
    CameraOverlay,

    /** Forest-moss tinted crystal glass for completed / proof states. */
    Success,

    /** Crimson-tinted crystal glass for destructive or overdue states. */
    Urgent
}

@Immutable
data class LiquidGlassSpec(
    val tintColor: Color,
    val fallbackFillTop: Color,
    val fallbackFillBottom: Color,
    val fallbackOuterEdge: Color,
    val specularTopLeft: Color,
    val specularMid: Color,
    val specularBottomRight: Color,
    val blurRadiusDp: Float,
    val refractionPx: Float,
    val dispersionPx: Float,
    val vibrancy: Float,
    val rimStrength: Float,
    val edgeShadowStrength: Float,
    val rimRatio: Float = 0.28f
)

/**
 * Pure JVM-testable guard thresholds preventing GPU texture OOM, zero-size RenderEffect crashes,
 * oversized live TextureView snapshot allocations, and computing smooth water-droplet scales.
 */
object LiquidGlassSafety {
    /** Zero (or negative) radius means no blur at all; any positive radius is kept within 1.5..20 px. */
    fun resolveBlurPx(blurRadiusDp: Float, density: Float): Float =
        if (blurRadiusDp <= 0f) 0f else (blurRadiusDp * density).coerceIn(1.5f, 20f)

    fun needsBlur(blurPx: Float): Boolean = blurPx > 0.05f

    /**
     * Enables anisotropic 4-tap RGSS perimeter anti-aliasing strictly for 0-blur glass (e.g.
     * CameraOverlay), where curved 28% rim refraction compresses sharp backdrop details ~3-4x
     * along the normal. Pre-blurred tones stay on the fast 1-tap shader path.
     */
    fun needsRimAntialiasing(blurPx: Float): Boolean = !needsBlur(blurPx)

    const val MAX_BACKDROP_EDGE_PX = 4096
    const val MIN_BACKDROP_EDGE_PX = 4

    /**
     * High-clarity live camera backdrop buffer max edge (1080px -> ~810x1080 on 4:3 portrait,
     * ~6MB total ping-pong): delivers 5x texel density over 480px for near-native 0-blur detail
     * on Android 13+ devices with >= 6GB RAM.
     */
    const val LIVE_CAMERA_BACKDROP_MAX_EDGE = 1080

    /** Compact 480px fallback cap (~1.35MB ping-pong) for <= 4GB RAM devices or Android 12. */
    const val LIVE_CAMERA_BACKDROP_COMPACT_EDGE = 480

    private const val AGSL_MIN_SDK = 33
    private const val HIGH_RES_BACKDROP_MIN_RAM_BYTES = 5_000_000_000L

    fun resolveLiveBackdropMaxEdge(totalRamBytes: Long, sdkInt: Int): Int {
        return if (sdkInt >= AGSL_MIN_SDK && totalRamBytes >= HIGH_RES_BACKDROP_MIN_RAM_BYTES) {
            LIVE_CAMERA_BACKDROP_MAX_EDGE
        } else {
            LIVE_CAMERA_BACKDROP_COMPACT_EDGE
        }
    }

    /** VSync-paced target cadence (~30fps) for smooth live camera Liquid Glass without beat jitter. */
    const val LIVE_CAMERA_FRAME_INTERVAL_NANOS = 32_000_000L

    fun isSafeLayerDimensions(widthPx: Int, heightPx: Int): Boolean {
        return widthPx in MIN_BACKDROP_EDGE_PX..MAX_BACKDROP_EDGE_PX &&
            heightPx in MIN_BACKDROP_EDGE_PX..MAX_BACKDROP_EDGE_PX
    }

    fun quantizePressGlow(pressGlow: Float): Int = quantizeUnit(pressGlow, steps = 10)

    fun quantizeUnit(value: Float, steps: Int): Int {
        if (!value.isFinite() || steps <= 0) return 0
        return (value.coerceIn(0f, 1f) * steps).roundToInt()
    }

    fun computeLiveBackdropSize(
        viewWidth: Int,
        viewHeight: Int,
        maxEdge: Int = LIVE_CAMERA_BACKDROP_MAX_EDGE
    ): Pair<Int, Int>? {
        if (viewWidth <= 0 || viewHeight <= 0 || maxEdge < 32) return null
        val largest = maxOf(viewWidth, viewHeight).toFloat()
        val scale = (maxEdge.toFloat() / largest).coerceAtMost(1f)
        val outW = (viewWidth * scale).roundToInt().coerceIn(32, maxEdge)
        val outH = (viewHeight * scale).roundToInt().coerceIn(32, maxEdge)
        return Pair(outW, outH)
    }

    /**
     * Computes smooth anisotropic water-droplet squash-and-stretch target scales on press:
     * - Wide pills/chips expand gently horizontally (1.036x) and compress softly vertically (0.958x).
     * - Compact circles/squares puff subtly like a droplet under fingertip pressure (1.052x / 1.032x),
     *   except deliberate tactile shutter presses (pressedScale <= 0.92f) which depress smoothly.
     */
    fun computeDropletScale(
        widthPx: Int,
        heightPx: Int,
        isPressed: Boolean,
        pressedScale: Float
    ): Pair<Float, Float> {
        if (!isPressed) return Pair(1f, 1f)
        val safePressed = if (pressedScale.isFinite()) pressedScale.coerceIn(0.85f, 1.08f) else 0.95f
        if (safePressed <= 0.92f) {
            return Pair((safePressed + 0.035f).coerceAtMost(0.97f), safePressed)
        }
        val isWidePill = widthPx > 0 && heightPx > 0 && widthPx > heightPx * 1.35f
        return if (isWidePill) {
            Pair(1.052f, 0.942f)
        } else {
            Pair(1.072f, 1.045f)
        }
    }
}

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

internal fun isLowRamHardware(context: Context): Boolean {
    return runCatching {
        (context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)?.isLowRamDevice == true
    }.getOrDefault(false)
}

object LiquidGlassTokens {
    /** Approved perimeter meniscus band ratio (28% of control's smallest dimension). */
    const val APPROVED_RIM_RATIO = 0.28f

    fun resolve(tone: GlassTone, colors: SnapTaskColors): LiquidGlassSpec {
        val isDark = colors.isDark
        return when (tone) {
            GlassTone.Neutral -> if (isDark) {
                LiquidGlassSpec(
                    tintColor = Color(0x261A1715),
                    fallbackFillTop = Color(0xCC25221E),
                    fallbackFillBottom = Color(0xB8151311),
                    fallbackOuterEdge = Color(0x26FFFFFF),
                    specularTopLeft = Color(0x61FFFFFF),
                    specularMid = Color(0x10FFFFFF),
                    specularBottomRight = Color(0x36FFFFFF),
                    blurRadiusDp = 2.6f,
                    refractionPx = 30f,
                    dispersionPx = 2.4f,
                    vibrancy = 1.28f,
                    rimStrength = 0.72f,
                    edgeShadowStrength = 0.09f,
                    rimRatio = APPROVED_RIM_RATIO
                )
            } else {
                LiquidGlassSpec(
                    tintColor = Color(0x29FFFFFF),
                    fallbackFillTop = Color(0xD9FFFFFF),
                    fallbackFillBottom = Color(0xBFF1EBE0),
                    fallbackOuterEdge = Color(0x1A181614),
                    specularTopLeft = Color(0x8AFFFFFF),
                    specularMid = Color(0x14181614),
                    specularBottomRight = Color(0x61FFFFFF),
                    blurRadiusDp = 2.6f,
                    refractionPx = 30f,
                    dispersionPx = 2.2f,
                    vibrancy = 1.24f,
                    rimStrength = 0.72f,
                    edgeShadowStrength = 0.08f,
                    rimRatio = APPROVED_RIM_RATIO
                )
            }

            GlassTone.Dock -> if (isDark) {
                LiquidGlassSpec(
                    tintColor = Color(0x2E161412),
                    fallbackFillTop = Color(0xCC24201C),
                    fallbackFillBottom = Color(0xB8161311),
                    fallbackOuterEdge = Color(0x29FFFFFF),
                    specularTopLeft = Color(0x66FFFFFF),
                    specularMid = Color(0x12FFFFFF),
                    specularBottomRight = Color(0x38FFFFFF),
                    blurRadiusDp = 3.0f,
                    refractionPx = 30f,
                    dispersionPx = 2.6f,
                    vibrancy = 1.34f,
                    rimStrength = 0.80f,
                    edgeShadowStrength = 0.11f,
                    rimRatio = APPROVED_RIM_RATIO
                )
            } else {
                LiquidGlassSpec(
                    tintColor = Color(0x33FFFFFF),
                    fallbackFillTop = Color(0xDEFFFFFF),
                    fallbackFillBottom = Color(0xC9F3EDE3),
                    fallbackOuterEdge = Color(0x1C181614),
                    specularTopLeft = Color(0x8FFFFFFF),
                    specularMid = Color(0x14181614),
                    specularBottomRight = Color(0x66FFFFFF),
                    blurRadiusDp = 3.0f,
                    refractionPx = 30f,
                    dispersionPx = 2.5f,
                    vibrancy = 1.28f,
                    rimStrength = 0.80f,
                    edgeShadowStrength = 0.10f,
                    rimRatio = APPROVED_RIM_RATIO
                )
            }

            GlassTone.Selected -> if (isDark) {
                LiquidGlassSpec(
                    tintColor = Color(0x45EE5236),
                    fallbackFillTop = Color(0x78EE5236),
                    fallbackFillBottom = Color(0x47C43119),
                    fallbackOuterEdge = Color(0x38FF8E78),
                    specularTopLeft = Color(0x6EFFB8A8),
                    specularMid = Color(0x16EE5236),
                    specularBottomRight = Color(0x40FF826B),
                    blurRadiusDp = 2.4f,
                    refractionPx = 24f,
                    dispersionPx = 2.0f,
                    vibrancy = 1.28f,
                    rimStrength = 0.76f,
                    edgeShadowStrength = 0.08f,
                    rimRatio = APPROVED_RIM_RATIO
                )
            } else {
                LiquidGlassSpec(
                    tintColor = Color(0x26CC321B),
                    fallbackFillTop = Color(0x42EE5B42),
                    fallbackFillBottom = Color(0x21CC321B),
                    fallbackOuterEdge = Color(0x24CC321B),
                    specularTopLeft = Color(0x82FFFFFF),
                    specularMid = Color(0x1ACC321B),
                    specularBottomRight = Color(0x4DF7A899),
                    blurRadiusDp = 2.4f,
                    refractionPx = 24f,
                    dispersionPx = 1.9f,
                    vibrancy = 1.22f,
                    rimStrength = 0.76f,
                    edgeShadowStrength = 0.07f,
                    rimRatio = APPROVED_RIM_RATIO
                )
            }

            GlassTone.Accent -> if (isDark) {
                LiquidGlassSpec(
                    tintColor = Color(0xD6FF5C40),
                    fallbackFillTop = Color(0xEBFF7257),
                    fallbackFillBottom = Color(0xDCC92F17),
                    fallbackOuterEdge = Color(0x38FFB8A8),
                    specularTopLeft = Color(0x80FFFFFF),
                    specularMid = Color(0x20FFD4C9),
                    specularBottomRight = Color(0x52FFAA96),
                    blurRadiusDp = 2.4f,
                    refractionPx = 28f,
                    dispersionPx = 2.3f,
                    vibrancy = 1.30f,
                    rimStrength = 0.84f,
                    edgeShadowStrength = 0.10f,
                    rimRatio = APPROVED_RIM_RATIO
                )
            } else {
                LiquidGlassSpec(
                    tintColor = Color(0xDEBA2814),
                    fallbackFillTop = Color(0xEBDF3C24),
                    fallbackFillBottom = Color(0xE0AB200D),
                    fallbackOuterEdge = Color(0x287A1508),
                    specularTopLeft = Color(0x8AFFFFFF),
                    specularMid = Color(0x20FFCABD),
                    specularBottomRight = Color(0x52FFA18C),
                    blurRadiusDp = 2.4f,
                    refractionPx = 28f,
                    dispersionPx = 2.2f,
                    vibrancy = 1.28f,
                    rimStrength = 0.84f,
                    edgeShadowStrength = 0.10f,
                    rimRatio = APPROVED_RIM_RATIO
                )
            }

            // Ultra-sharp crystal water-glass tuned specifically for compact camera viewfinder HUD pills
            GlassTone.CameraOverlay -> LiquidGlassSpec(
                tintColor = Color(0x3412100E),
                fallbackFillTop = Color(0x521A1714),
                fallbackFillBottom = Color(0x3B100E0C),
                fallbackOuterEdge = Color(0x2BFFFFFF),
                specularTopLeft = Color(0x70FFFFFF),
                specularMid = Color(0x14FFFFFF),
                specularBottomRight = Color(0x42FFFFFF),
                blurRadiusDp = 0.0f,
                refractionPx = 26.0f,
                dispersionPx = 1.9f,
                vibrancy = 1.32f,
                rimStrength = 1.04f,
                edgeShadowStrength = 0.12f,
                rimRatio = APPROVED_RIM_RATIO
            )

            GlassTone.Success -> if (isDark) {
                LiquidGlassSpec(
                    tintColor = Color(0x3B256B45),
                    fallbackFillTop = Color(0x522E7D52),
                    fallbackFillBottom = Color(0x381D5235),
                    fallbackOuterEdge = Color(0x297AE3A8),
                    specularTopLeft = Color(0x598CF0B6),
                    specularMid = Color(0x144DC491),
                    specularBottomRight = Color(0x367AE3A8),
                    blurRadiusDp = 2.6f,
                    refractionPx = 24f,
                    dispersionPx = 2.0f,
                    vibrancy = 1.26f,
                    rimStrength = 0.68f,
                    edgeShadowStrength = 0.08f,
                    rimRatio = APPROVED_RIM_RATIO
                )
            } else {
                LiquidGlassSpec(
                    tintColor = Color(0x331E6B4B),
                    fallbackFillTop = Color(0x57E0F5E9),
                    fallbackFillBottom = Color(0x3DC8E8D5),
                    fallbackOuterEdge = Color(0x1F1E6B4B),
                    specularTopLeft = Color(0x70FFFFFF),
                    specularMid = Color(0x1A2F8558),
                    specularBottomRight = Color(0x426EC496),
                    blurRadiusDp = 2.6f,
                    refractionPx = 24f,
                    dispersionPx = 1.9f,
                    vibrancy = 1.20f,
                    rimStrength = 0.68f,
                    edgeShadowStrength = 0.08f,
                    rimRatio = APPROVED_RIM_RATIO
                )
            }

            GlassTone.Urgent -> if (isDark) {
                LiquidGlassSpec(
                    tintColor = Color(0x40992822),
                    fallbackFillTop = Color(0x59B0312A),
                    fallbackFillBottom = Color(0x407A1E19),
                    fallbackOuterEdge = Color(0x2BFF958E),
                    specularTopLeft = Color(0x59FFA6A0),
                    specularMid = Color(0x14FF6B54),
                    specularBottomRight = Color(0x36FF8A80),
                    blurRadiusDp = 2.6f,
                    refractionPx = 24f,
                    dispersionPx = 2.0f,
                    vibrancy = 1.26f,
                    rimStrength = 0.68f,
                    edgeShadowStrength = 0.08f,
                    rimRatio = APPROVED_RIM_RATIO
                )
            } else {
                LiquidGlassSpec(
                    tintColor = Color(0x2EB92B16),
                    fallbackFillTop = Color(0x5CFCE2E0),
                    fallbackFillBottom = Color(0x40F7CCC7),
                    fallbackOuterEdge = Color(0x1FB92B16),
                    specularTopLeft = Color(0x70FFFFFF),
                    specularMid = Color(0x1ACF4B3B),
                    specularBottomRight = Color(0x42EE9085),
                    blurRadiusDp = 2.6f,
                    refractionPx = 24f,
                    dispersionPx = 1.9f,
                    vibrancy = 1.20f,
                    rimStrength = 0.68f,
                    edgeShadowStrength = 0.08f,
                    rimRatio = APPROVED_RIM_RATIO
                )
            }
        }
    }
}

/**
 * iPhone-style AGSL Liquid Glass optical shader (Android 13+ / API 33+).
 *
 * Key optical behaviors matching the approved interactive prototype (30px bend / 28% rim band):
 * 1. Calm, crystal-clear glass center (~1.6% subtle convex magnification) so labels stay crisp.
 * 2. Snell-style light bending concentrated tightly along the curved outer meniscus lip,
 *    automatically size-clamped (`min(refractionPx, minDim * 0.28)`) so tiny camera pills never tear.
 * 3. Subtle chromatic RGB dispersion strictly on the curved perimeter + inner caustic gleam +
 *    whisper-thin Fresnel rim catchlight.
 * 4. Fingertip-centered radial liquid ripple & luminous bloom during water-droplet presses.
 */
private const val LIQUID_GLASS_AGSL_SHADER = """
    uniform shader backdrop;
    uniform float2 glassOrigin;
    uniform float2 glassSize;
    uniform float2 bufferSize;
    uniform float cornerRadius;
    uniform float refractionPx;
    uniform float dispersionPx;
    uniform float rimRatio;
    uniform float minRimPx;
    uniform float maxRimPx;
    uniform float4 tintColor;
    uniform float vibrancy;
    uniform float rimStrength;
    uniform float edgeShadowStrength;
    uniform float isDark;
    uniform float rimAaEnabled;

    float sdRoundedBox(float2 p, float2 halfBox, float r) {
        float2 q = abs(p) - halfBox + float2(r);
        return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
    }

    half4 main(float2 fragCoord) {
        float2 localPos = fragCoord - glassOrigin;
        float2 halfBox = max(glassSize * 0.5, float2(1.0));
        float r = clamp(cornerRadius, 1.0, min(halfBox.x, halfBox.y));
        float2 p = localPos - halfBox;

        float2 minCoord = float2(0.5);
        float2 maxCoord = max(bufferSize - float2(0.5), minCoord);
        float2 clampedFrag = clamp(fragCoord, minCoord, maxCoord);

        float d = sdRoundedBox(p, halfBox, r);
        if (d > 1.5) {
            return backdrop.eval(clampedFrag);
        }

        float eps = 1.25;
        float gx = sdRoundedBox(p + float2(eps, 0.0), halfBox, r) - sdRoundedBox(p - float2(eps, 0.0), halfBox, r);
        float gy = sdRoundedBox(p + float2(0.0, eps), halfBox, r) - sdRoundedBox(p - float2(0.0, eps), halfBox, r);
        float2 g = float2(gx, gy);
        float gLen = length(g);
        float2 normal = gLen > 1e-4 ? (g / gLen) : float2(0.0, -1.0);

        // Rim-focused curved glass meniscus (28% band clamped cleanly by display density)
        float minDim = min(glassSize.x, glassSize.y);
        float rimBand = clamp(minDim * rimRatio, minRimPx, maxRimPx);
        float innerDist = max(-d, 0.0);
        float t = clamp(innerDist / max(rimBand, 1.0), 0.0, 1.0);
        float domeAngle = max(1.0 - t, 1e-4);
        float rimCurve = pow(domeAngle, 2.25);
        float meniscusBend = rimCurve * (0.65 + 0.55 * sin(domeAngle * 1.5707));

        // Size-adaptive displacement clamp prevents tearing on small 32dp camera pills
        float safeRefract = min(refractionPx, minDim * 0.28);

        float2 refractShift = -normal * (safeRefract * meniscusBend);
        // Keep 0-blur glass interior 1:1 pixel-aligned (no sub-pixel bilinear softening from centerMag)
        float centerMagStrength = rimAaEnabled > 0.5 ? 0.0 : 0.016;
        float2 centerMag = -p * (centerMagStrength * (1.0 - rimCurve));
        float2 samplePos = clamp(fragCoord + refractShift + centerMag, minCoord, maxCoord);

        // Edge-only prismatic RGB chromatic dispersion along curved rim lip.
        // For 0-blur glass (rimAaEnabled > 0.5), apply tight 4-tap Rotated Grid SS (RGSS)
        // strictly along the outer curved perimeter (rimCurve > 0.22) so the interior and mid-rim
        // stay 1-tap razor-sharp while outer rim compression stays free of jaggies.
        float safeDisp = min(dispersionPx, safeRefract * 0.16);
        float dispMag = safeDisp * pow(domeAngle, 2.75);
        float2 dispVec = normal * dispMag;

        float3 refracted;
        if (rimAaEnabled > 0.5 && rimCurve > 0.22) {
            float aaRamp = smoothstep(0.22, 0.48, rimCurve);
            float2 tangent = float2(-normal.y, normal.x);
            float rimCompress = safeRefract / max(rimBand, 1.0);
            float stepN = clamp(0.45 + rimCompress * 1.25 * rimCurve, 0.45, 1.75) * aaRamp;
            float stepT = mix(0.40, 0.80, rimCurve) * aaRamp;

            float2 o0 = tangent * (-0.375 * stepT) + normal * (-0.125 * stepN);
            float2 o1 = tangent * ( 0.125 * stepT) + normal * (-0.375 * stepN);
            float2 o2 = tangent * ( 0.375 * stepT) + normal * ( 0.125 * stepN);
            float2 o3 = tangent * (-0.125 * stepT) + normal * ( 0.375 * stepN);

            if (dispMag > 0.15) {
                float2 rPos = samplePos + dispVec;
                float2 bPos = samplePos - dispVec;
                float rCh = (
                    float(backdrop.eval(clamp(rPos + o0, minCoord, maxCoord)).r) +
                    float(backdrop.eval(clamp(rPos + o1, minCoord, maxCoord)).r) +
                    float(backdrop.eval(clamp(rPos + o2, minCoord, maxCoord)).r) +
                    float(backdrop.eval(clamp(rPos + o3, minCoord, maxCoord)).r)
                ) * 0.25;
                float gCh = (
                    float(backdrop.eval(clamp(samplePos + o0, minCoord, maxCoord)).g) +
                    float(backdrop.eval(clamp(samplePos + o1, minCoord, maxCoord)).g) +
                    float(backdrop.eval(clamp(samplePos + o2, minCoord, maxCoord)).g) +
                    float(backdrop.eval(clamp(samplePos + o3, minCoord, maxCoord)).g)
                ) * 0.25;
                float bCh = (
                    float(backdrop.eval(clamp(bPos + o0, minCoord, maxCoord)).b) +
                    float(backdrop.eval(clamp(bPos + o1, minCoord, maxCoord)).b) +
                    float(backdrop.eval(clamp(bPos + o2, minCoord, maxCoord)).b) +
                    float(backdrop.eval(clamp(bPos + o3, minCoord, maxCoord)).b)
                ) * 0.25;
                refracted = float3(rCh, gCh, bCh);
            } else {
                float3 c0 = float3(backdrop.eval(clamp(samplePos + o0, minCoord, maxCoord)).rgb);
                float3 c1 = float3(backdrop.eval(clamp(samplePos + o1, minCoord, maxCoord)).rgb);
                float3 c2 = float3(backdrop.eval(clamp(samplePos + o2, minCoord, maxCoord)).rgb);
                float3 c3 = float3(backdrop.eval(clamp(samplePos + o3, minCoord, maxCoord)).rgb);
                refracted = (c0 + c1 + c2 + c3) * 0.25;
            }
        } else if (dispMag > 0.15) {
            float rCh = float(backdrop.eval(clamp(samplePos + dispVec, minCoord, maxCoord)).r);
            float gCh = float(backdrop.eval(samplePos).g);
            float bCh = float(backdrop.eval(clamp(samplePos - dispVec, minCoord, maxCoord)).b);
            refracted = float3(rCh, gCh, bCh);
        } else {
            refracted = float3(backdrop.eval(samplePos).rgb);
        }

        float luma = dot(refracted, float3(0.299, 0.587, 0.114));
        refracted = clamp(mix(float3(luma), refracted, vibrancy), 0.0, 1.0);

        // Thinner glass lip near curved outer perimeter reveals bent refracted light even on rich Accent glass
        float bodyTintAlpha = tintColor.a * mix(0.76, 1.0, t);
        float3 glassBody = mix(refracted, tintColor.rgb, bodyTintAlpha);

        // Soft anti-aliased outer optical depth contour (strictly monotonic smoothstep edge0 < edge1)
        float outerContour = 1.0 - smoothstep(0.0, 2.4, innerDist);
        float contourFactor = isDark > 0.5 ? 0.78 : 0.88;
        glassBody = mix(glassBody, glassBody * contourFactor, outerContour * edgeShadowStrength);

        // iPhone curved-edge Fresnel catchlight + soft inner caustic bounce (Nyquist-safe >= 1.25px outer ramp)
        float topLeftLight = pow(max(dot(normal, normalize(float2(-0.56, -0.83))), 1e-4), 1.9);
        float botRightLight = pow(max(dot(normal, normalize(float2(0.52, 0.85))), 1e-4), 2.2);
        float edgeBand = (1.0 - smoothstep(1.15, 3.20, innerDist)) * smoothstep(0.0, 1.35, innerDist);
        float causticOuter = max(rimBand * 0.85, 3.6);
        float innerCaustic = (1.0 - smoothstep(1.8, causticOuter, innerDist)) * smoothstep(0.8, 3.0, innerDist);

        float rimGlow = edgeBand * (0.16 + 0.66 * topLeftLight + 0.44 * botRightLight)
            + innerCaustic * (0.06 + 0.18 * topLeftLight + 0.14 * botRightLight);

        float topMeniscus = pow(max(1e-4, 1.0 - (localPos.y / max(glassSize.y * 0.45, 1.0))), 2.8) * 0.085;

        float3 finalRgb = clamp(
            glassBody
                + float3(rimGlow * rimStrength)
                + float3(topMeniscus),
            0.0,
            1.0
        );

        // Smooth sub-pixel coverage blend around d = 0 prevents stair-stepping along clipped curves
        float glassMask = 1.0 - smoothstep(-0.75, 0.75, d);
        if (glassMask < 0.999) {
            float3 outsideRgb = float3(backdrop.eval(clampedFrag).rgb);
            finalRgb = mix(outsideRgb, finalRgb, glassMask);
        }

        return half4(finalRgb, 1.0);
    }
"""

private data class AgslEffectKey(
    val spec: LiquidGlassSpec,
    val blurBucket: Int,
    val originPx: Int,
    val widthPx: Int,
    val heightPx: Int,
    val bufferW: Int,
    val bufferH: Int,
    val cornerRadiusBucket: Int,
    val densityBucket: Int,
    val isDark: Boolean
)

private class CachedRenderEffectHolder {
    var agslKey: AgslEffectKey? = null
    var agslEffect: ComposeRenderEffect? = null
    var blurPxCached: Float = -1f
    var blurEffect: ComposeRenderEffect? = null
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun createImmutableAgslLiquidGlassEffect(
    spec: LiquidGlassSpec,
    blurPx: Float,
    density: Float,
    isDark: Boolean,
    originPx: Float,
    widthPx: Float,
    heightPx: Float,
    bufferW: Float,
    bufferH: Float,
    cornerRadiusPx: Float
): ComposeRenderEffect? = runCatching {
    val shader = RuntimeShader(LIQUID_GLASS_AGSL_SHADER)
    val densityScale = (density / 2.0f).coerceIn(0.85f, 1.85f)
    shader.setFloatUniform("glassOrigin", originPx, originPx)
    shader.setFloatUniform("glassSize", widthPx, heightPx)
    shader.setFloatUniform("bufferSize", bufferW, bufferH)
    shader.setFloatUniform("cornerRadius", cornerRadiusPx)
    shader.setFloatUniform("refractionPx", spec.refractionPx * densityScale)
    shader.setFloatUniform("dispersionPx", spec.dispersionPx * densityScale)
    shader.setFloatUniform("rimRatio", spec.rimRatio)
    shader.setFloatUniform("minRimPx", 6.5f * density)
    shader.setFloatUniform("maxRimPx", 15.0f * density)
    shader.setFloatUniform(
        "tintColor",
        spec.tintColor.red,
        spec.tintColor.green,
        spec.tintColor.blue,
        spec.tintColor.alpha
    )
    shader.setFloatUniform("vibrancy", spec.vibrancy)
    shader.setFloatUniform("rimStrength", spec.rimStrength)
    shader.setFloatUniform("edgeShadowStrength", spec.edgeShadowStrength)
    shader.setFloatUniform("isDark", if (isDark) 1f else 0f)
    shader.setFloatUniform(
        "rimAaEnabled",
        if (LiquidGlassSafety.needsRimAntialiasing(blurPx)) 1f else 0f
    )

    val refractionEffect = AndroidRenderEffect.createRuntimeShaderEffect(shader, "backdrop")
    if (!LiquidGlassSafety.needsBlur(blurPx)) {
        // Zero-blur glass: the shader samples the sharp backdrop directly.
        refractionEffect.asComposeRenderEffect()
    } else {
        val safeBlur = blurPx.coerceIn(1.0f, 22.0f)
        val blurEffect = AndroidRenderEffect.createBlurEffect(
            safeBlur,
            safeBlur,
            Shader.TileMode.CLAMP
        )
        AndroidRenderEffect.createChainEffect(refractionEffect, blurEffect).asComposeRenderEffect()
    }
}.getOrNull()

private fun resolveCornerRadiusPx(
    shape: Shape,
    size: Size,
    density: Density
): Float {
    val maxR = (min(size.width, size.height) * 0.5f).coerceAtLeast(1f)
    if (shape === CircleShape) return maxR
    if (shape is CornerBasedShape) {
        return shape.topStart.toPx(size, density).coerceIn(1f, maxR)
    }
    return maxR
}

private fun DrawScope.drawFallbackCrystalGlass(
    outline: Outline,
    clipOutlinePath: Path,
    fallbackBodyBrush: Brush,
    topArcBrush: Brush,
    topArcHeight: Float,
    bottomCausticBrush: Brush,
    bottomCausticHeight: Float,
    spec: LiquidGlassSpec,
    rimBrush: Brush,
    strokePx: Float
) {
    drawOutline(outline = outline, brush = fallbackBodyBrush)
    clipPath(clipOutlinePath) {
        // Curved overhead glass meniscus sheen
        drawRect(
            brush = topArcBrush,
            topLeft = Offset.Zero,
            size = Size(size.width, topArcHeight)
        )
        // Curved lower inner caustic bounce (creates 3D liquid glass curvature on non-backdrop buttons)
        drawRect(
            brush = bottomCausticBrush,
            topLeft = Offset(0f, (size.height - bottomCausticHeight).coerceAtLeast(0f)),
            size = Size(size.width, bottomCausticHeight)
        )
    }
    // Ultra-delicate Fresnel hairline rim
    drawOutline(
        outline = outline,
        color = spec.fallbackOuterEdge,
        style = Stroke(width = strokePx * 0.72f)
    )
    drawOutline(
        outline = outline,
        brush = rimBrush,
        style = Stroke(width = strokePx * 0.90f)
    )
}

/**
 * Renders an iPhone-style optical Liquid Glass surface with rim-focused light bending,
 * razor-delicate Fresnel highlights, and smooth water-droplet touch physics (`dampingRatio = 0.62`).
 *
 * Supports both pure-Compose [GraphicsLayer] backdrops (dock, static photos, Before/After cards)
 * and crisp 440px downsampled `TextureView` live bitmap backdrops (live camera viewfinder) without
 * ever recording an `AndroidView` inside a Compose `GraphicsLayer`.
 */
@Suppress("UNUSED_PARAMETER")
fun Modifier.liquidGlass(
    shape: Shape,
    tone: GlassTone = GlassTone.Neutral,
    interactionSource: MutableInteractionSource? = null,
    pressedScale: Float = 0.95f,
    enabled: Boolean = true,
    borderWidth: Dp = 0.75.dp,
    useBackdrop: Boolean = false,
    backdrop: LiquidGlassBackdropState? = null,
    rippleTrigger: Int = 0,
    rippleOriginX: Float = 0.5f
): Modifier = composed {
    val context = LocalContext.current
    val colors = MaterialTheme.snapColors
    val spec = LiquidGlassTokens.resolve(tone, colors)
    val isLowRam = remember(context) { isLowRamHardware(context) }

    val candidateBackdrop = if (useBackdrop && !isLowRam) {
        backdrop ?: LocalLiquidGlassBackdrop.current
    } else {
        null
    }
    val currentBackdrop by rememberUpdatedState(candidateBackdrop)
    val currentSpec by rememberUpdatedState(spec)
    val currentIsDark by rememberUpdatedState(colors.isDark)

    // Allocate sampling GraphicsLayer lazily on first non-null backdrop and keep it alive until
    // the node leaves composition so exit animations (e.g. FloatingBottomDock hiding on navigation)
    // never prematurely release the layer mid-draw, while non-backdrop buttons allocate zero layers.
    var everHadBackdrop by remember { mutableStateOf(candidateBackdrop != null) }
    if (candidateBackdrop != null && !everHadBackdrop) {
        everHadBackdrop = true
    }
    val allowSamplingLayer = everHadBackdrop && useBackdrop && !isLowRam && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val localSampleLayer = if (allowSamplingLayer) rememberGraphicsLayer() else null
    val effectHolder = remember(allowSamplingLayer) {
        if (allowSamplingLayer) CachedRenderEffectHolder() else null
    }

    // Deterministically detach native AGSL/Blur RenderEffects BEFORE Compose releases the GraphicsLayer
    // so HyperOS/MIUI HWUI RenderThread never tears down an active RuntimeShader mid-exit transition.
    DisposableEffect(localSampleLayer, effectHolder) {
        onDispose {
            if (localSampleLayer != null && !localSampleLayer.isReleased) {
                runCatching { localSampleLayer.renderEffect = null }
            }
            effectHolder?.agslEffect = null
            effectHolder?.agslKey = null
            effectHolder?.blurEffect = null
            effectHolder?.blurPxCached = -1f
        }
    }

    var ownRootOffset by remember { mutableStateOf(Offset.Zero) }
    var ownSize by remember { mutableStateOf(IntSize.Zero) }
    val scaleXAnim = remember { Animatable(1f) }
    val scaleYAnim = remember { Animatable(1f) }

    if (interactionSource != null) {
        LaunchedEffect(interactionSource, enabled, pressedScale) {
            if (!enabled) {
                scaleXAnim.snapTo(1f)
                scaleYAnim.snapTo(1f)
                return@LaunchedEffect
            }
            var scaleJob: Job? = null
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> {
                        val w = ownSize.width
                        val h = ownSize.height
                        val (targetSx, targetSy) = LiquidGlassSafety.computeDropletScale(
                            widthPx = w,
                            heightPx = h,
                            isPressed = true,
                            pressedScale = pressedScale
                        )
                        val isDeepPress = pressedScale <= 0.92f
                        val isWidePill = w > 0 && h > 0 && w > h * 1.35f

                        scaleJob?.cancel()
                        scaleJob = launch {
                            launch {
                                scaleXAnim.animateTo(
                                    targetValue = targetSx,
                                    animationSpec = SnapMotion.DropletPressSpring,
                                    initialVelocity = if (isDeepPress) -0.45f else 0.95f
                                )
                            }
                            launch {
                                scaleYAnim.animateTo(
                                    targetValue = targetSy,
                                    animationSpec = SnapMotion.DropletPressSpring,
                                    initialVelocity = if (isDeepPress) -0.75f else if (isWidePill) -0.75f else 0.35f
                                )
                            }
                        }
                    }

                    is PressInteraction.Release -> {
                        val isDeepPress = pressedScale <= 0.92f
                        scaleJob?.cancel()
                        scaleJob = launch {
                            launch {
                                scaleXAnim.animateTo(
                                    targetValue = 1f,
                                    animationSpec = SnapMotion.DropletPressSpring,
                                    initialVelocity = if (isDeepPress) 1.35f else -1.55f
                                )
                            }
                            launch {
                                scaleYAnim.animateTo(
                                    targetValue = 1f,
                                    animationSpec = SnapMotion.DropletPressSpring,
                                    initialVelocity = if (isDeepPress) 1.55f else 1.45f
                                )
                            }
                        }
                    }

                    is PressInteraction.Cancel -> {
                        scaleJob?.cancel()
                        scaleJob = launch {
                            launch { scaleXAnim.animateTo(1f, SnapMotion.DropletPressSpring) }
                            launch { scaleYAnim.animateTo(1f, SnapMotion.DropletPressSpring) }
                        }
                    }
                }
            }
        }
    }

    val needsGeometry = allowSamplingLayer || interactionSource != null
    val posModifier = if (needsGeometry) {
        Modifier.onGloballyPositioned { coords ->
            if (coords.isAttached) {
                if (currentBackdrop != null) {
                    ownRootOffset = coords.positionInRoot()
                }
                if (coords.size != ownSize) {
                    ownSize = coords.size
                }
            }
        }
    } else {
        Modifier
    }

    this
        .then(posModifier)
        .graphicsLayer {
            this.scaleX = scaleXAnim.value
            this.scaleY = scaleYAnim.value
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

            val fallbackBodyBrush = Brush.verticalGradient(
                0.0f to spec.fallbackFillTop,
                1.0f to spec.fallbackFillBottom
            )
            val topArcHeight = (size.height * 0.42f).coerceAtLeast(1f)
            val topArcBrush = Brush.verticalGradient(
                0.0f to Color.White.copy(alpha = if (colors.isDark) 0.24f else 0.56f),
                0.55f to Color.White.copy(alpha = if (colors.isDark) 0.06f else 0.16f),
                1.0f to Color.Transparent,
                startY = 0f,
                endY = topArcHeight
            )
            val bottomCausticHeight = (size.height * 0.28f).coerceAtLeast(1f)
            val bottomCausticBrush = Brush.verticalGradient(
                0.0f to Color.Transparent,
                1.0f to spec.specularBottomRight.copy(alpha = (spec.specularBottomRight.alpha * 0.42f).coerceIn(0f, 0.35f)),
                startY = (size.height - bottomCausticHeight).coerceAtLeast(0f),
                endY = size.height
            )
            val rimBrush = Brush.linearGradient(
                0.0f to spec.specularTopLeft,
                0.48f to spec.specularMid,
                1.0f to spec.specularBottomRight,
                start = Offset.Zero,
                end = Offset(size.width, size.height)
            )

            val strokePx = borderWidth.toPx().coerceAtLeast(0.75f)
            val blurPx = LiquidGlassSafety.resolveBlurPx(spec.blurRadiusDp, density)
            val cornerRadiusPx = resolveCornerRadiusPx(shape, size, this)
            val densityScale = (density / 2.0f).coerceIn(0.85f, 1.85f)
            val safeRefractEst = min(spec.refractionPx * densityScale, min(size.width, size.height) * 0.28f)
            val overscanPx = (blurPx * 0.9f + safeRefractEst * 0.9f).roundToInt().coerceIn(14, 52)

            onDrawBehind {
                val activeBackdrop = currentBackdrop
                val activeSpec = currentSpec
                val activeIsDark = currentIsDark
                @Suppress("UNUSED_VARIABLE")
                val liveTick = activeBackdrop?.consumerTick ?: 0L
                val w = size.width.roundToInt()
                val h = size.height.roundToInt()
                val pad = overscanPx
                val bufW = w + pad * 2
                val bufH = h + pad * 2

                var drewLiveGlass = false
                if (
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
                        val liveBmp = activeBackdrop.liveBitmap
                        val hostSize = activeBackdrop.recordedSize
                        val hasValidHost = hostSize.width > 0 && hostSize.height > 0

                        try {
                            if (liveBmp != null && liveBmp.width > 0 && liveBmp.height > 0 && hasValidHost) {
                                localSampleLayer.record(size = IntSize(bufW, bufH)) {
                                   // Bilinear + mipmap (FilterQuality.Medium) keeps 0-blur 480px live
                                    // camera refraction clean without 16-tap bicubic (High) GPU stalls.
                                    drawImage(
                                        image = liveBmp,
                                        dstOffset = IntOffset(
                                            (-relX + pad).roundToInt(),
                                            (-relY + pad).roundToInt()
                                        ),
                                        dstSize = hostSize,
                                        filterQuality = FilterQuality.Medium
                                    )
                                }
                            } else if (activeBackdrop.hasGraphicsLayerBackdrop) {
                                localSampleLayer.record(size = IntSize(bufW, bufH)) {
                                    translate(left = -relX + pad, top = -relY + pad) {
                                        drawLayer(activeBackdrop.graphicsLayer)
                                    }
                                }
                            } else {
                                throw IllegalStateException("No ready backdrop source")
                            }

                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                val key = AgslEffectKey(
                                    spec = activeSpec,
                                    blurBucket = (blurPx * 2f).roundToInt(),
                                    originPx = pad,
                                    widthPx = w,
                                    heightPx = h,
                                    bufferW = bufW,
                                    bufferH = bufH,
                                    cornerRadiusBucket = cornerRadiusPx.roundToInt(),
                                    densityBucket = (density * 10f).roundToInt(),
                                    isDark = activeIsDark
                                )
                                val cachedEffect = if (effectHolder.agslKey == key && effectHolder.agslEffect != null) {
                                    effectHolder.agslEffect
                                } else {
                                    createImmutableAgslLiquidGlassEffect(
                                        spec = activeSpec,
                                        blurPx = blurPx,
                                        density = density,
                                        isDark = activeIsDark,
                                        originPx = pad.toFloat(),
                                        widthPx = size.width,
                                        heightPx = size.height,
                                        bufferW = bufW.toFloat(),
                                        bufferH = bufH.toFloat(),
                                        cornerRadiusPx = cornerRadiusPx
                                    )?.also { built ->
                                        effectHolder.agslKey = key
                                        effectHolder.agslEffect = built
                                    }
                                }

                                if (cachedEffect != null && !localSampleLayer.isReleased) {
                                    localSampleLayer.renderEffect = cachedEffect
                                    clipPath(clipOutlinePath) {
                                        translate(left = -pad.toFloat(), top = -pad.toFloat()) {
                                            drawLayer(localSampleLayer)
                                        }
                                    }
                                    drewLiveGlass = true
                                }
                            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                val wantsBlur = LiquidGlassSafety.needsBlur(blurPx)
                                // createBlurEffect(0f, 0f) throws, so zero-blur glass carries no effect at all.
                                val cachedBlur = if (!wantsBlur) {
                                    null
                                } else if (effectHolder.blurPxCached == blurPx && effectHolder.blurEffect != null) {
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

                                if ((cachedBlur != null || !wantsBlur) && !localSampleLayer.isReleased) {
                                    localSampleLayer.renderEffect = cachedBlur
                                    clipPath(clipOutlinePath) {
                                        translate(left = -pad.toFloat(), top = -pad.toFloat()) {
                                            drawLayer(localSampleLayer)
                                        }
                                        drawOutline(outline = outline, color = activeSpec.tintColor)
                                    }
                                    drawOutline(
                                        outline = outline,
                                        brush = rimBrush,
                                        style = Stroke(width = strokePx * 0.85f)
                                    )
                                    drewLiveGlass = true
                                }
                            }
                        } catch (_: Throwable) {
                            drewLiveGlass = false
                        }
                    }
                }

                if (!drewLiveGlass) {
                    if (localSampleLayer != null && !localSampleLayer.isReleased && localSampleLayer.renderEffect != null) {
                        runCatching { localSampleLayer.renderEffect = null }
                    }
                    drawFallbackCrystalGlass(
                        outline = outline,
                        clipOutlinePath = clipOutlinePath,
                        fallbackBodyBrush = fallbackBodyBrush,
                        topArcBrush = topArcBrush,
                        topArcHeight = topArcHeight,
                        bottomCausticBrush = bottomCausticBrush,
                        bottomCausticHeight = bottomCausticHeight,
                        spec = activeSpec,
                        rimBrush = rimBrush,
                        strokePx = strokePx
                    )
                }
            }
        }
}
