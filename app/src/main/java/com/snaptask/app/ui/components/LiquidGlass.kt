package com.snaptask.app.ui.components

import android.app.ActivityManager
import android.content.Context
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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

/**
 * Optical surface presets for SnapTask's crystal-clear Liquid Glass controls.
 *
 * Uses low-blur optical softening (3.5-5.0dp) + high-curvature Snell bezel refraction (34-52px)
 * + prismatic chromatic RGB dispersion + bold dual dark/bright Fresnel rims so underlying photos,
 * cards, and live camera video visibly bend through sculpted crystal glass.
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

    /** Crystal-clear optical glass floating directly over live camera viewfinder / photos. */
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
    val edgeShadowStrength: Float
)

/**
 * Pure JVM-testable guard thresholds preventing GPU texture OOM, zero-size RenderEffect crashes,
 * and oversized live TextureView snapshot allocations across Android 12-15 OEM HWUI drivers.
 */
object LiquidGlassSafety {
    const val MAX_BACKDROP_EDGE_PX = 4096
    const val MIN_BACKDROP_EDGE_PX = 4
    const val LIVE_CAMERA_BACKDROP_MAX_EDGE = 220

    fun isSafeLayerDimensions(widthPx: Int, heightPx: Int): Boolean {
        return widthPx in MIN_BACKDROP_EDGE_PX..MAX_BACKDROP_EDGE_PX &&
            heightPx in MIN_BACKDROP_EDGE_PX..MAX_BACKDROP_EDGE_PX
    }

    fun quantizePressGlow(pressGlow: Float): Int {
        if (!pressGlow.isFinite()) return 0
        return (pressGlow.coerceIn(0f, 1f) * 10f).roundToInt()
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
}

@Stable
class LiquidGlassBackdropState internal constructor(
    val graphicsLayer: GraphicsLayer
) {
    var rootOffset by mutableStateOf(Offset.Zero)
        internal set
    var recordedSize by mutableStateOf(IntSize.Zero)
        internal set

    /** Incremented when an external caller explicitly requests source re-recording. */
    var sourceTick by mutableLongStateOf(0L)
        internal set

    /**
     * Incremented whenever a new source frame (GraphicsLayer or live TextureView bitmap) is ready.
     * Read ONLY by sibling [liquidGlass] consumers so source drawing never self-invalidates.
     */
    var consumerTick by mutableLongStateOf(0L)
        internal set

    var isSourceAttached by mutableStateOf(false)
        internal set

    /**
     * Optional crash-proof live camera frame snapshot sampled via TextureView.getBitmap(),
     * allowing real-time AGSL refraction over live camera video without recording AndroidView
     * into a Compose GraphicsLayer.
     */
    var liveBitmap by mutableStateOf<ImageBitmap?>(null)
        internal set

    @Volatile
    internal var isRecording: Boolean = false

    val hasLiveBitmap: Boolean
        get() {
            val bmp = liveBitmap ?: return false
            return bmp.width > 0 &&
                bmp.height > 0 &&
                LiquidGlassSafety.isSafeLayerDimensions(recordedSize.width, recordedSize.height)
        }

    val hasGraphicsLayerBackdrop: Boolean
        get() = isSourceAttached &&
            !isRecording &&
            !graphicsLayer.isReleased &&
            LiquidGlassSafety.isSafeLayerDimensions(recordedSize.width, recordedSize.height)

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
    val active = enabled && !isLowRam && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    DisposableEffect(state, active) {
        state.isSourceAttached = active
        if (!active && !state.hasLiveBitmap) {
            state.recordedSize = IntSize.Zero
        }
        onDispose {
            state.isSourceAttached = false
            if (!state.hasLiveBitmap) {
                state.recordedSize = IntSize.Zero
            }
        }
    }

    if (!active) {
        this
    } else {
        this
            .onGloballyPositioned { coords ->
                if (coords.isAttached) {
                    state.rootOffset = coords.positionInRoot()
                }
            }
            .drawWithContent {
                @Suppress("UNUSED_VARIABLE")
                val tick = state.sourceTick
                val w = size.width.roundToInt()
                val h = size.height.roundToInt()
                val canRecord = state.isSourceAttached &&
                    !state.isRecording &&
                    !state.graphicsLayer.isReleased &&
                    LiquidGlassSafety.isSafeLayerDimensions(w, h)

                if (canRecord) {
                    val targetSize = IntSize(w, h)
                    var recordedOk = false
                    state.isRecording = true
                    try {
                        state.graphicsLayer.record(size = targetSize) {
                            this@drawWithContent.drawContent()
                        }
                        recordedOk = true
                    } catch (_: Throwable) {
                        state.recordedSize = IntSize.Zero
                    } finally {
                        state.isRecording = false
                    }

                    if (recordedOk && !state.graphicsLayer.isReleased) {
                        if (state.recordedSize != targetSize) {
                            state.recordedSize = targetSize
                        }
                        val drawn = runCatching { drawLayer(state.graphicsLayer) }.isSuccess
                        if (!drawn) {
                            state.recordedSize = IntSize.Zero
                            drawContent()
                        }
                    } else {
                        drawContent()
                    }
                } else {
                    drawContent()
                }
            }
    }
}

private fun isLowRamHardware(context: Context): Boolean {
    return runCatching {
        (context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)?.isLowRamDevice == true
    }.getOrDefault(false)
}

object LiquidGlassTokens {
    fun resolve(tone: GlassTone, colors: SnapTaskColors): LiquidGlassSpec {
        val isDark = colors.isDark
        return when (tone) {
            GlassTone.Neutral -> if (isDark) {
                LiquidGlassSpec(
                    tintColor = Color(0x261B1917),
                    fallbackFillTop = Color(0x38FFFFFF),
                    fallbackFillBottom = Color(0x18FFFFFF),
                    fallbackOuterEdge = Color(0x5CFFFFFF),
                    specularTopLeft = Color(0xDEFFFFFF),
                    specularMid = Color(0x38FFFFFF),
                    specularBottomRight = Color(0x8FFFFFFF),
                    blurRadiusDp = 3.8f,
                    refractionPx = 42f,
                    dispersionPx = 5.8f,
                    vibrancy = 1.36f,
                    rimStrength = 1.12f,
                    edgeShadowStrength = 0.24f
                )
            } else {
                LiquidGlassSpec(
                    tintColor = Color(0x2BFFFFFF),
                    fallbackFillTop = Color(0xE0FFFFFF),
                    fallbackFillBottom = Color(0xBFF1EBE0),
                    fallbackOuterEdge = Color(0x4A181614),
                    specularTopLeft = Color(0xFFFFFFFF),
                    specularMid = Color(0x52181614),
                    specularBottomRight = Color(0xF5FFFFFF),
                    blurRadiusDp = 3.8f,
                    refractionPx = 42f,
                    dispersionPx = 5.0f,
                    vibrancy = 1.28f,
                    rimStrength = 1.15f,
                    edgeShadowStrength = 0.22f
                )
            }

            GlassTone.Dock -> if (isDark) {
                LiquidGlassSpec(
                    tintColor = Color(0x30161412),
                    fallbackFillTop = Color(0xD626221E),
                    fallbackFillBottom = Color(0xBF181513),
                    fallbackOuterEdge = Color(0x61FFFFFF),
                    specularTopLeft = Color(0xEBFFFFFF),
                    specularMid = Color(0x3DFFFFFF),
                    specularBottomRight = Color(0x9CFFFFFF),
                    blurRadiusDp = 4.6f,
                    refractionPx = 48f,
                    dispersionPx = 6.5f,
                    vibrancy = 1.40f,
                    rimStrength = 1.15f,
                    edgeShadowStrength = 0.30f
                )
            } else {
                LiquidGlassSpec(
                    tintColor = Color(0x36FFFFFF),
                    fallbackFillTop = Color(0xE8FFFFFF),
                    fallbackFillBottom = Color(0xD4F3EDE3),
                    fallbackOuterEdge = Color(0x4D181614),
                    specularTopLeft = Color(0xFFFFFFFF),
                    specularMid = Color(0x52181614),
                    specularBottomRight = Color(0xFAFFFFFF),
                    blurRadiusDp = 4.6f,
                    refractionPx = 48f,
                    dispersionPx = 5.8f,
                    vibrancy = 1.30f,
                    rimStrength = 1.16f,
                    edgeShadowStrength = 0.24f
                )
            }

            GlassTone.Selected -> if (isDark) {
                LiquidGlassSpec(
                    tintColor = Color(0x42F05238),
                    fallbackFillTop = Color(0x5CF05238),
                    fallbackFillBottom = Color(0x33F05238),
                    fallbackOuterEdge = Color(0x8CFF8E78),
                    specularTopLeft = Color(0xF0FFB9AA),
                    specularMid = Color(0x4DF05238),
                    specularBottomRight = Color(0xB3FF8A73),
                    blurRadiusDp = 3.8f,
                    refractionPx = 34f,
                    dispersionPx = 4.6f,
                    vibrancy = 1.32f,
                    rimStrength = 1.10f,
                    edgeShadowStrength = 0.20f
                )
            } else {
                LiquidGlassSpec(
                    tintColor = Color(0x28CC321B),
                    fallbackFillTop = Color(0x45EE5E45),
                    fallbackFillBottom = Color(0x24CC321B),
                    fallbackOuterEdge = Color(0x6BCC321B),
                    specularTopLeft = Color(0xFFFFFFFF),
                    specularMid = Color(0x61CC321B),
                    specularBottomRight = Color(0xE0F7A899),
                    blurRadiusDp = 3.8f,
                    refractionPx = 34f,
                    dispersionPx = 4.2f,
                    vibrancy = 1.24f,
                    rimStrength = 1.10f,
                    edgeShadowStrength = 0.18f
                )
            }

            GlassTone.Accent -> if (isDark) {
                LiquidGlassSpec(
                    tintColor = Color(0xE8F55B40),
                    fallbackFillTop = Color(0xF5FF7058),
                    fallbackFillBottom = Color(0xEAD83B22),
                    fallbackOuterEdge = Color(0xA6FFB5A6),
                    specularTopLeft = Color(0xF5FFFFFF),
                    specularMid = Color(0x5CFFD4C9),
                    specularBottomRight = Color(0xC7FFA491),
                    blurRadiusDp = 4.2f,
                    refractionPx = 36f,
                    dispersionPx = 4.6f,
                    vibrancy = 1.26f,
                    rimStrength = 1.14f,
                    edgeShadowStrength = 0.22f
                )
            } else {
                LiquidGlassSpec(
                    tintColor = Color(0xE8C42D17),
                    fallbackFillTop = Color(0xF5DD3B22),
                    fallbackFillBottom = Color(0xEEB02410),
                    fallbackOuterEdge = Color(0x7A7A1508),
                    specularTopLeft = Color(0xFAFFFFFF),
                    specularMid = Color(0x61FFCABD),
                    specularBottomRight = Color(0xC7FF9C87),
                    blurRadiusDp = 4.2f,
                    refractionPx = 36f,
                    dispersionPx = 4.4f,
                    vibrancy = 1.24f,
                    rimStrength = 1.14f,
                    edgeShadowStrength = 0.22f
                )
            }

            // Sculpted high-refraction optical crystal glass floating directly over live camera & photos
            GlassTone.CameraOverlay -> LiquidGlassSpec(
                tintColor = Color(0x3612100E),
                fallbackFillTop = Color(0x6B1C1816),
                fallbackFillBottom = Color(0x4F100E0C),
                fallbackOuterEdge = Color(0x8CFFFFFF),
                specularTopLeft = Color(0xFAFFFFFF),
                specularMid = Color(0x52FFFFFF),
                specularBottomRight = Color(0xCCFFFFFF),
                blurRadiusDp = 3.5f,
                refractionPx = 52f,
                dispersionPx = 7.2f,
                vibrancy = 1.44f,
                rimStrength = 1.22f,
                edgeShadowStrength = 0.34f
            )

            GlassTone.Success -> if (isDark) {
                LiquidGlassSpec(
                    tintColor = Color(0x40256B45),
                    fallbackFillTop = Color(0x612E7D52),
                    fallbackFillBottom = Color(0x451D5235),
                    fallbackOuterEdge = Color(0x807AE3A8),
                    specularTopLeft = Color(0xE68CF0B6),
                    specularMid = Color(0x474DC491),
                    specularBottomRight = Color(0xA67AE3A8),
                    blurRadiusDp = 3.8f,
                    refractionPx = 34f,
                    dispersionPx = 4.4f,
                    vibrancy = 1.30f,
                    rimStrength = 1.10f,
                    edgeShadowStrength = 0.22f
                )
            } else {
                LiquidGlassSpec(
                    tintColor = Color(0x381E6B4B),
                    fallbackFillTop = Color(0x66E0F5E9),
                    fallbackFillBottom = Color(0x4DC8E8D5),
                    fallbackOuterEdge = Color(0x661E6B4B),
                    specularTopLeft = Color(0xFFFFFFFF),
                    specularMid = Color(0x662F8558),
                    specularBottomRight = Color(0xCC6EC496),
                    blurRadiusDp = 3.8f,
                    refractionPx = 34f,
                    dispersionPx = 4.0f,
                    vibrancy = 1.22f,
                    rimStrength = 1.10f,
                    edgeShadowStrength = 0.18f
                )
            }

            GlassTone.Urgent -> if (isDark) {
                LiquidGlassSpec(
                    tintColor = Color(0x45992822),
                    fallbackFillTop = Color(0x66B0312A),
                    fallbackFillBottom = Color(0x4D7A1E19),
                    fallbackOuterEdge = Color(0x85FF958E),
                    specularTopLeft = Color(0xE6FFA6A0),
                    specularMid = Color(0x4DFF6B54),
                    specularBottomRight = Color(0xA6FF8A80),
                    blurRadiusDp = 3.8f,
                    refractionPx = 34f,
                    dispersionPx = 4.4f,
                    vibrancy = 1.30f,
                    rimStrength = 1.10f,
                    edgeShadowStrength = 0.22f
                )
            } else {
                LiquidGlassSpec(
                    tintColor = Color(0x33B92B16),
                    fallbackFillTop = Color(0x6BFCE2E0),
                    fallbackFillBottom = Color(0x4DF7CCC7),
                    fallbackOuterEdge = Color(0x6BB92B16),
                    specularTopLeft = Color(0xFFFFFFFF),
                    specularMid = Color(0x6BCF4B3B),
                    specularBottomRight = Color(0xCCEE9085),
                    blurRadiusDp = 3.8f,
                    refractionPx = 34f,
                    dispersionPx = 4.0f,
                    vibrancy = 1.22f,
                    rimStrength = 1.10f,
                    edgeShadowStrength = 0.18f
                )
            }
        }
    }
}

/**
 * High-refraction sculpted AGSL Liquid Glass optical shader (Android 13+ / API 33+).
 * Implements a convex curved-bezel glass droplet via rounded-box SDF, strong Snell-style barrel
 * refraction along a wide glass bezel, prismatic RGB chromatic dispersion, crisp thick dark/bright
 * dual Fresnel glass rims, and an overhead meniscus specular highlight.
 */
private const val LIQUID_GLASS_AGSL_SHADER = """
    uniform shader backdrop;
    uniform float2 glassOrigin;
    uniform float2 glassSize;
    uniform float2 bufferSize;
    uniform float cornerRadius;
    uniform float refractionPx;
    uniform float dispersionPx;
    uniform float4 tintColor;
    uniform float vibrancy;
    uniform float rimStrength;
    uniform float edgeShadowStrength;
    uniform float pressGlow;

    float sdRoundedBox(float2 p, float2 halfBox, float r) {
        float2 q = abs(p) - halfBox + float2(r);
        return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
    }

    half4 main(float2 fragCoord) {
        float2 localPos = fragCoord - glassOrigin;
        float2 halfBox = max(glassSize * 0.5, float2(1.0));
        float r = clamp(cornerRadius, 1.0, min(halfBox.x, halfBox.y));
        float2 p = localPos - halfBox;

        float d = sdRoundedBox(p, halfBox, r);
        if (d > 1.0) {
            return backdrop.eval(clamp(fragCoord, float2(0.5), bufferSize - float2(0.5)));
        }

        float eps = 1.35;
        float gx = sdRoundedBox(p + float2(eps, 0.0), halfBox, r) - sdRoundedBox(p - float2(eps, 0.0), halfBox, r);
        float gy = sdRoundedBox(p + float2(0.0, eps), halfBox, r) - sdRoundedBox(p - float2(0.0, eps), halfBox, r);
        float2 normal = normalize(float2(gx, gy) + float2(1e-5, 0.0));

        // Wide curved glass bezel for strongly visible optical edge distortion
        float bezelWidth = min(min(glassSize.x, glassSize.y) * 0.52, max(r * 1.25, 28.0));
        float edgeDepth = clamp(-d / max(bezelWidth, 1.0), 0.0, 1.0);
        float domeAngle = 1.0 - edgeDepth;
        float lensSlope = pow(domeAngle, 1.55) * sin(domeAngle * 1.55);

        // Strong curved-rim Snell refraction + gentle convex center lens magnification
        float2 refractShift = -normal * (refractionPx * lensSlope);
        float2 centerMag = -p * (0.075 * (1.0 - domeAngle));
        float2 samplePos = clamp(fragCoord + refractShift + centerMag, float2(0.5), bufferSize - float2(0.5));

        // Prismatic RGB chromatic dispersion concentrated along the curved bezel
        float2 dispVec = normal * (dispersionPx * lensSlope);
        half rCh = backdrop.eval(clamp(samplePos + dispVec, float2(0.5), bufferSize - float2(0.5))).r;
        half gCh = backdrop.eval(samplePos).g;
        half bCh = backdrop.eval(clamp(samplePos - dispVec, float2(0.5), bufferSize - float2(0.5))).b;
        float3 refracted = float3(rCh, gCh, bCh);

        float luma = dot(refracted, float3(0.299, 0.587, 0.114));
        refracted = clamp(mix(float3(luma), refracted, vibrancy), 0.0, 1.0);

        float3 glassBody = mix(refracted, tintColor.rgb, tintColor.a);

        // Bold dual-rim optical depth contour (darkened total-internal-reflection edge)
        float outerContour = smoothstep(4.2, 0.0, max(-d, 0.0));
        float innerDepthBand = smoothstep(bezelWidth * 0.72, 0.0, max(-d, 0.0)) * (1.0 - outerContour);
        glassBody = mix(glassBody, glassBody * 0.62, outerContour * edgeShadowStrength);
        glassBody = mix(glassBody, glassBody * 0.86, innerDepthBand * edgeShadowStrength * 0.50);

        // Bold directional Fresnel glass rim (top-left primary catchlight + bottom-right caustic bounce)
        float topLeftLight = pow(max(dot(normal, normalize(float2(-0.58, -0.81))), 0.0), 1.85);
        float botRightLight = pow(max(dot(normal, normalize(float2(0.55, 0.83))), 0.0), 2.15);
        float razorRim = smoothstep(3.6, 0.4, max(-d, 0.0)) * smoothstep(0.0, 0.5, max(-d, 0.0));
        float topArcGlow = pow(domeAngle, 3.6) * topLeftLight;

        float specular = razorRim * (0.38 + 0.92 * topLeftLight + 0.64 * botRightLight)
            + topArcGlow * 0.34
            + pressGlow * (0.16 + 0.22 * pow(domeAngle, 2.3));

        float3 finalRgb = clamp(glassBody + float3(specular * rimStrength), 0.0, 1.0);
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
    val pressBucket: Int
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
    originPx: Float,
    widthPx: Float,
    heightPx: Float,
    bufferW: Float,
    bufferH: Float,
    cornerRadiusPx: Float,
    pressGlow: Float
): ComposeRenderEffect? = runCatching {
    val shader = RuntimeShader(LIQUID_GLASS_AGSL_SHADER)
    shader.setFloatUniform("glassOrigin", originPx, originPx)
    shader.setFloatUniform("glassSize", widthPx, heightPx)
    shader.setFloatUniform("bufferSize", bufferW, bufferH)
    shader.setFloatUniform("cornerRadius", cornerRadiusPx)
    shader.setFloatUniform("refractionPx", spec.refractionPx)
    shader.setFloatUniform("dispersionPx", spec.dispersionPx)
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
    shader.setFloatUniform("pressGlow", pressGlow)

    val safeBlur = blurPx.coerceIn(1.0f, 24.0f)
    val blurEffect = AndroidRenderEffect.createBlurEffect(
        safeBlur,
        safeBlur,
        Shader.TileMode.CLAMP
    )
    val refractionEffect = AndroidRenderEffect.createRuntimeShaderEffect(shader, "backdrop")
    AndroidRenderEffect.createChainEffect(refractionEffect, blurEffect).asComposeRenderEffect()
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
    spec: LiquidGlassSpec,
    rimBrush: Brush,
    strokePx: Float,
    pressGlow: Float
) {
    drawOutline(outline = outline, brush = fallbackBodyBrush)
    clipPath(clipOutlinePath) {
        drawRect(
            brush = topArcBrush,
            topLeft = Offset.Zero,
            size = Size(size.width, topArcHeight)
        )
        if (pressGlow > 0.01f) {
            drawRect(color = Color.White.copy(alpha = 0.16f * pressGlow))
        }
    }
    // Bold dual-layer sculpted glass rim (outer depth ring + crisp specular catchlight)
    drawOutline(
        outline = outline,
        color = spec.fallbackOuterEdge,
        style = Stroke(width = strokePx * 1.45f)
    )
    drawOutline(
        outline = outline,
        brush = rimBrush,
        style = Stroke(width = strokePx * 1.10f)
    )
}

/**
 * Renders a high-refraction optical Liquid Glass surface with bold Fresnel glass rims.
 *
 * Supports both pure-Compose [GraphicsLayer] backdrops (dock, static photos, Before/After cards)
 * and safe downsampled `TextureView` live bitmap backdrops (live camera viewfinder) without ever
 * recording an `AndroidView` inside a Compose `GraphicsLayer`.
 */
fun Modifier.liquidGlass(
    shape: Shape,
    tone: GlassTone = GlassTone.Neutral,
    interactionSource: MutableInteractionSource? = null,
    pressedScale: Float = 0.95f,
    enabled: Boolean = true,
    borderWidth: Dp = 1.35.dp,
    useBackdrop: Boolean = true,
    backdrop: LiquidGlassBackdropState? = null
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
    val needsSamplingLayer = candidateBackdrop != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val isPressed = if (interactionSource != null) {
        val pressedState by interactionSource.collectIsPressedAsState()
        enabled && pressedState
    } else {
        false
    }

    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = SnapMotion.PressSpring,
        label = "LiquidGlassScale"
    )
    val pressGlow by animateFloatAsState(
        targetValue = if (isPressed) 1f else 0f,
        animationSpec = SnapMotion.PressSpring,
        label = "LiquidGlassGlow"
    )

    val localSampleLayer = if (needsSamplingLayer) rememberGraphicsLayer() else null
    val effectHolder = remember(needsSamplingLayer) {
        if (needsSamplingLayer) CachedRenderEffectHolder() else null
    }
    var ownRootOffset by remember { mutableStateOf(Offset.Zero) }

    val posModifier = if (needsSamplingLayer) {
        Modifier.onGloballyPositioned { coords ->
            if (coords.isAttached) {
                ownRootOffset = coords.positionInRoot()
            }
        }
    } else {
        Modifier
    }

    this
        .then(posModifier)
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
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
            val topArcHeight = (size.height * 0.38f).coerceAtLeast(1f)
            val topArcBrush = Brush.verticalGradient(
                0.0f to Color.White.copy(alpha = if (colors.isDark) 0.24f else 0.72f),
                1.0f to Color.Transparent,
                startY = 0f,
                endY = topArcHeight
            )
            val rimBrush = Brush.linearGradient(
                0.0f to spec.specularTopLeft,
                0.48f to spec.specularMid,
                1.0f to spec.specularBottomRight,
                start = Offset.Zero,
                end = Offset(size.width, size.height)
            )

            val strokePx = borderWidth.toPx().coerceAtLeast(1.25f)
            val blurPx = (spec.blurRadiusDp * density).coerceIn(2f, 22f)
            val cornerRadiusPx = resolveCornerRadiusPx(shape, size, this)
            val overscanPx = (blurPx * 0.9f + spec.refractionPx * 0.9f).roundToInt().coerceIn(18, 60)

            onDrawBehind {
                @Suppress("UNUSED_VARIABLE")
                val liveTick = candidateBackdrop?.consumerTick ?: 0L
                val w = size.width.roundToInt()
                val h = size.height.roundToInt()
                val pad = overscanPx
                val bufW = w + pad * 2
                val bufH = h + pad * 2

                val canSampleLiveBackdrop = localSampleLayer != null &&
                    effectHolder != null &&
                    candidateBackdrop != null &&
                    candidateBackdrop.isReady &&
                    !localSampleLayer.isReleased &&
                    LiquidGlassSafety.isSafeLayerDimensions(w, h) &&
                    LiquidGlassSafety.isSafeLayerDimensions(bufW, bufH) &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

                var drewLiveGlass = false
                if (canSampleLiveBackdrop && candidateBackdrop != null && localSampleLayer != null && effectHolder != null) {
                    val relX = ownRootOffset.x - candidateBackdrop.rootOffset.x
                    val relY = ownRootOffset.y - candidateBackdrop.rootOffset.y

                    if (relX.isFinite() && relY.isFinite()) {
                        val liveBmp = candidateBackdrop.liveBitmap
                        val hostSize = candidateBackdrop.recordedSize
                        val hasBmpSource = liveBmp != null &&
                            liveBmp.width > 0 &&
                            liveBmp.height > 0 &&
                            hostSize.width > 0 &&
                            hostSize.height > 0

                        try {
                            if (hasBmpSource && liveBmp != null) {
                                localSampleLayer.record(size = IntSize(bufW, bufH)) {
                                    drawImage(
                                        image = liveBmp,
                                        dstOffset = IntOffset(
                                            (-relX + pad).roundToInt(),
                                            (-relY + pad).roundToInt()
                                        ),
                                        dstSize = hostSize
                                    )
                                }
                            } else if (candidateBackdrop.hasGraphicsLayerBackdrop) {
                                localSampleLayer.record(size = IntSize(bufW, bufH)) {
                                    translate(left = -relX + pad, top = -relY + pad) {
                                        drawLayer(candidateBackdrop.graphicsLayer)
                                    }
                                }
                            } else {
                                throw IllegalStateException("No ready backdrop source")
                            }

                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                val pressBucket = LiquidGlassSafety.quantizePressGlow(pressGlow)
                                val key = AgslEffectKey(
                                    spec = spec,
                                    blurBucket = (blurPx * 2f).roundToInt(),
                                    originPx = pad,
                                    widthPx = w,
                                    heightPx = h,
                                    bufferW = bufW,
                                    bufferH = bufH,
                                    cornerRadiusBucket = cornerRadiusPx.roundToInt(),
                                    pressBucket = pressBucket
                                )
                                val cachedEffect = if (effectHolder.agslKey == key && effectHolder.agslEffect != null) {
                                    effectHolder.agslEffect
                                } else {
                                    createImmutableAgslLiquidGlassEffect(
                                        spec = spec,
                                        blurPx = blurPx,
                                        originPx = pad.toFloat(),
                                        widthPx = size.width,
                                        heightPx = size.height,
                                        bufferW = bufW.toFloat(),
                                        bufferH = bufH.toFloat(),
                                        cornerRadiusPx = cornerRadiusPx,
                                        pressGlow = pressBucket / 10f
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
                                    // Crisp extra sculpted glass rim pass so bezel thickness reads clearly at a glance
                                    drawOutline(
                                        outline = outline,
                                        color = spec.fallbackOuterEdge,
                                        style = Stroke(width = strokePx * 1.15f)
                                    )
                                    drawOutline(
                                        outline = outline,
                                        brush = rimBrush,
                                        style = Stroke(width = strokePx * 0.90f)
                                    )
                                    drewLiveGlass = true
                                }
                            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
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
                                    localSampleLayer.renderEffect = cachedBlur
                                    clipPath(clipOutlinePath) {
                                        translate(left = -pad.toFloat(), top = -pad.toFloat()) {
                                            drawLayer(localSampleLayer)
                                        }
                                        drawOutline(outline = outline, color = spec.tintColor)
                                        if (pressGlow > 0.01f) {
                                            drawRect(color = Color.White.copy(alpha = 0.16f * pressGlow))
                                        }
                                    }
                                    drawOutline(
                                        outline = outline,
                                        color = spec.fallbackOuterEdge,
                                        style = Stroke(width = strokePx * 1.25f)
                                    )
                                    drawOutline(
                                        outline = outline,
                                        brush = rimBrush,
                                        style = Stroke(width = strokePx * 0.95f)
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
                    drawFallbackCrystalGlass(
                        outline = outline,
                        clipOutlinePath = clipOutlinePath,
                        fallbackBodyBrush = fallbackBodyBrush,
                        topArcBrush = topArcBrush,
                        topArcHeight = topArcHeight,
                        spec = spec,
                        rimBrush = rimBrush,
                        strokePx = strokePx,
                        pressGlow = pressGlow
                    )
                }
            }
        }
}
