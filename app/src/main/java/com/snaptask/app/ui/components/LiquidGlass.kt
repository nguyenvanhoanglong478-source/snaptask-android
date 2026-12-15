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
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.snaptask.app.ui.theme.SnapTaskColors
import com.snaptask.app.ui.theme.snapColors
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Optical surface presets for SnapTask's crystal-clear Liquid Glass controls.
 *
 * Uses low-blur optical softening (3.5-5.5dp) + strong Snell's-law curved-bezel refraction
 * (26-36px) + prismatic chromatic RGB dispersion + dual dark/bright Fresnel glass rims so
 * underlying photos and cards visibly bend and refract through transparent crystal glass.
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
 * and re-entrant RenderNode recording crashes across Android 12-15 OEM HWUI drivers.
 */
object LiquidGlassSafety {
    const val MAX_BACKDROP_EDGE_PX = 4096
    const val MIN_BACKDROP_EDGE_PX = 4

    fun isSafeLayerDimensions(widthPx: Int, heightPx: Int): Boolean {
        return widthPx in MIN_BACKDROP_EDGE_PX..MAX_BACKDROP_EDGE_PX &&
            heightPx in MIN_BACKDROP_EDGE_PX..MAX_BACKDROP_EDGE_PX
    }

    fun quantizePressGlow(pressGlow: Float): Int {
        if (!pressGlow.isFinite()) return 0
        return (pressGlow.coerceIn(0f, 1f) * 10f).roundToInt()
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
    var frameTick by mutableLongStateOf(0L)
        internal set
    var isSourceAttached by mutableStateOf(false)
        internal set

    @Volatile
    internal var isRecording: Boolean = false

    val isReady: Boolean
        get() = isSourceAttached &&
            !isRecording &&
            !graphicsLayer.isReleased &&
            LiquidGlassSafety.isSafeLayerDimensions(recordedSize.width, recordedSize.height)

    fun invalidateFrame() {
        if (isSourceAttached && !graphicsLayer.isReleased) {
            frameTick++
        }
    }
}

@Composable
fun rememberLiquidGlassBackdropState(): LiquidGlassBackdropState {
    val layer = rememberGraphicsLayer()
    return remember(layer) { LiquidGlassBackdropState(layer) }
}

val LocalLiquidGlassBackdrop = compositionLocalOf<LiquidGlassBackdropState?> { null }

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
        if (!active) {
            state.recordedSize = IntSize.Zero
        }
        onDispose {
            state.isSourceAttached = false
            state.recordedSize = IntSize.Zero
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
                val tick = state.frameTick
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
                    tintColor = Color(0x241B1917),
                    fallbackFillTop = Color(0x2BFFFFFF),
                    fallbackFillBottom = Color(0x12FFFFFF),
                    fallbackOuterEdge = Color(0x38FFFFFF),
                    specularTopLeft = Color(0xADFFFFFF),
                    specularMid = Color(0x18FFFFFF),
                    specularBottomRight = Color(0x5EFFFFFF),
                    blurRadiusDp = 4.0f,
                    refractionPx = 28f,
                    dispersionPx = 4.2f,
                    vibrancy = 1.32f,
                    rimStrength = 0.92f,
                    edgeShadowStrength = 0.16f
                )
            } else {
                LiquidGlassSpec(
                    tintColor = Color(0x29FFFFFF),
                    fallbackFillTop = Color(0xD9FFFFFF),
                    fallbackFillBottom = Color(0xB8F1EBE0),
                    fallbackOuterEdge = Color(0x29181614),
                    specularTopLeft = Color(0xFFFFFFFF),
                    specularMid = Color(0x3B181614),
                    specularBottomRight = Color(0xE6FFFFFF),
                    blurRadiusDp = 4.0f,
                    refractionPx = 28f,
                    dispersionPx = 3.6f,
                    vibrancy = 1.24f,
                    rimStrength = 0.96f,
                    edgeShadowStrength = 0.14f
                )
            }

            GlassTone.Dock -> if (isDark) {
                LiquidGlassSpec(
                    tintColor = Color(0x30161412),
                    fallbackFillTop = Color(0xCC24201C),
                    fallbackFillBottom = Color(0xB8181513),
                    fallbackOuterEdge = Color(0x40FFFFFF),
                    specularTopLeft = Color(0xBDFFFFFF),
                    specularMid = Color(0x1EFFFFFF),
                    specularBottomRight = Color(0x6BFFFFFF),
                    blurRadiusDp = 5.0f,
                    refractionPx = 34f,
                    dispersionPx = 4.8f,
                    vibrancy = 1.36f,
                    rimStrength = 0.95f,
                    edgeShadowStrength = 0.22f
                )
            } else {
                LiquidGlassSpec(
                    tintColor = Color(0x36FFFFFF),
                    fallbackFillTop = Color(0xE0FFFFFF),
                    fallbackFillBottom = Color(0xCCF3EDE3),
                    fallbackOuterEdge = Color(0x2B181614),
                    specularTopLeft = Color(0xFFFFFFFF),
                    specularMid = Color(0x36181614),
                    specularBottomRight = Color(0xF0FFFFFF),
                    blurRadiusDp = 5.0f,
                    refractionPx = 34f,
                    dispersionPx = 4.2f,
                    vibrancy = 1.26f,
                    rimStrength = 0.98f,
                    edgeShadowStrength = 0.15f
                )
            }

            GlassTone.Selected -> if (isDark) {
                LiquidGlassSpec(
                    tintColor = Color(0x3DF05238),
                    fallbackFillTop = Color(0x4FF05238),
                    fallbackFillBottom = Color(0x29F05238),
                    fallbackOuterEdge = Color(0x66FF8E78),
                    specularTopLeft = Color(0xD9FFB1A1),
                    specularMid = Color(0x33F05238),
                    specularBottomRight = Color(0x8CFF826B),
                    blurRadiusDp = 4.0f,
                    refractionPx = 24f,
                    dispersionPx = 3.4f,
                    vibrancy = 1.28f,
                    rimStrength = 0.92f,
                    edgeShadowStrength = 0.14f
                )
            } else {
                LiquidGlassSpec(
                    tintColor = Color(0x24CC321B),
                    fallbackFillTop = Color(0x38EE5E45),
                    fallbackFillBottom = Color(0x1CCC321B),
                    fallbackOuterEdge = Color(0x47CC321B),
                    specularTopLeft = Color(0xFFFFFFFF),
                    specularMid = Color(0x47CC321B),
                    specularBottomRight = Color(0xCCF7A899),
                    blurRadiusDp = 4.0f,
                    refractionPx = 24f,
                    dispersionPx = 3.0f,
                    vibrancy = 1.20f,
                    rimStrength = 0.92f,
                    edgeShadowStrength = 0.11f
                )
            }

            GlassTone.Accent -> if (isDark) {
                LiquidGlassSpec(
                    tintColor = Color(0xE8F55B40),
                    fallbackFillTop = Color(0xF2FF7058),
                    fallbackFillBottom = Color(0xE6D83B22),
                    fallbackOuterEdge = Color(0x80FFB5A6),
                    specularTopLeft = Color(0xEBFFFFFF),
                    specularMid = Color(0x42FFD4C9),
                    specularBottomRight = Color(0xA6FFA491),
                    blurRadiusDp = 4.5f,
                    refractionPx = 26f,
                    dispersionPx = 3.5f,
                    vibrancy = 1.24f,
                    rimStrength = 0.96f,
                    edgeShadowStrength = 0.14f
                )
            } else {
                LiquidGlassSpec(
                    tintColor = Color(0xE8C42D17),
                    fallbackFillTop = Color(0xF2DD3B22),
                    fallbackFillBottom = Color(0xEBB02410),
                    fallbackOuterEdge = Color(0x527A1508),
                    specularTopLeft = Color(0xF0FFFFFF),
                    specularMid = Color(0x47FFCABD),
                    specularBottomRight = Color(0xA6FF9C87),
                    blurRadiusDp = 4.5f,
                    refractionPx = 26f,
                    dispersionPx = 3.2f,
                    vibrancy = 1.22f,
                    rimStrength = 0.96f,
                    edgeShadowStrength = 0.14f
                )
            }

            // Ultra-clear optical water-glass floating directly over live camera viewfinder & photos
            GlassTone.CameraOverlay -> LiquidGlassSpec(
                tintColor = Color(0x3812100E),
                fallbackFillTop = Color(0x661C1816),
                fallbackFillBottom = Color(0x4D100E0C),
                fallbackOuterEdge = Color(0x66FFFFFF),
                specularTopLeft = Color(0xEBFFFFFF),
                specularMid = Color(0x33FFFFFF),
                specularBottomRight = Color(0xA6FFFFFF),
                blurRadiusDp = 4.0f,
                refractionPx = 34f,
                dispersionPx = 5.0f,
                vibrancy = 1.38f,
                rimStrength = 0.98f,
                edgeShadowStrength = 0.24f
            )

            GlassTone.Success -> if (isDark) {
                LiquidGlassSpec(
                    tintColor = Color(0x3B256B45),
                    fallbackFillTop = Color(0x572E7D52),
                    fallbackFillBottom = Color(0x3D1D5235),
                    fallbackOuterEdge = Color(0x597AE3A8),
                    specularTopLeft = Color(0xCC8CF0B6),
                    specularMid = Color(0x334DC491),
                    specularBottomRight = Color(0x807AE3A8),
                    blurRadiusDp = 4.0f,
                    refractionPx = 24f,
                    dispersionPx = 3.2f,
                    vibrancy = 1.26f,
                    rimStrength = 0.90f,
                    edgeShadowStrength = 0.14f
                )
            } else {
                LiquidGlassSpec(
                    tintColor = Color(0x331E6B4B),
                    fallbackFillTop = Color(0x5CE0F5E9),
                    fallbackFillBottom = Color(0x42C8E8D5),
                    fallbackOuterEdge = Color(0x401E6B4B),
                    specularTopLeft = Color(0xFFFFFFFF),
                    specularMid = Color(0x4D2F8558),
                    specularBottomRight = Color(0xB36EC496),
                    blurRadiusDp = 4.0f,
                    refractionPx = 24f,
                    dispersionPx = 2.8f,
                    vibrancy = 1.18f,
                    rimStrength = 0.90f,
                    edgeShadowStrength = 0.12f
                )
            }

            GlassTone.Urgent -> if (isDark) {
                LiquidGlassSpec(
                    tintColor = Color(0x40992822),
                    fallbackFillTop = Color(0x5EB0312A),
                    fallbackFillBottom = Color(0x457A1E19),
                    fallbackOuterEdge = Color(0x5CFF958E),
                    specularTopLeft = Color(0xCCFFA6A0),
                    specularMid = Color(0x38FF6B54),
                    specularBottomRight = Color(0x80FF8A80),
                    blurRadiusDp = 4.0f,
                    refractionPx = 24f,
                    dispersionPx = 3.2f,
                    vibrancy = 1.26f,
                    rimStrength = 0.90f,
                    edgeShadowStrength = 0.14f
                )
            } else {
                LiquidGlassSpec(
                    tintColor = Color(0x2EB92B16),
                    fallbackFillTop = Color(0x61FCE2E0),
                    fallbackFillBottom = Color(0x45F7CCC7),
                    fallbackOuterEdge = Color(0x47B92B16),
                    specularTopLeft = Color(0xFFFFFFFF),
                    specularMid = Color(0x52CF4B3B),
                    specularBottomRight = Color(0xB3EE9085),
                    blurRadiusDp = 4.0f,
                    refractionPx = 24f,
                    dispersionPx = 2.8f,
                    vibrancy = 1.18f,
                    rimStrength = 0.90f,
                    edgeShadowStrength = 0.12f
                )
            }
        }
    }
}

/**
 * Crystal-clear AGSL Liquid Glass optical shader (Android 13+ / API 33+).
 * Implements a convex curved-bezel glass droplet via rounded-box SDF, Snell-style barrel
 * refraction along the rim, prismatic RGB chromatic dispersion, dual dark/bright Fresnel rim
 * contrast, and an overhead meniscus specular arc.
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

        float bezelWidth = min(min(glassSize.x, glassSize.y) * 0.48, max(r * 1.1, 24.0));
        float edgeDepth = clamp(-d / max(bezelWidth, 1.0), 0.0, 1.0);
        float domeAngle = 1.0 - edgeDepth;
        float lensSlope = pow(domeAngle, 1.85) * sin(domeAngle * 1.52);

        float2 refractShift = -normal * (refractionPx * lensSlope);
        float2 centerMag = -p * (0.045 * (1.0 - domeAngle));
        float2 samplePos = clamp(fragCoord + refractShift + centerMag, float2(0.5), bufferSize - float2(0.5));

        float2 dispVec = normal * (dispersionPx * lensSlope);
        half rCh = backdrop.eval(clamp(samplePos + dispVec, float2(0.5), bufferSize - float2(0.5))).r;
        half gCh = backdrop.eval(samplePos).g;
        half bCh = backdrop.eval(clamp(samplePos - dispVec, float2(0.5), bufferSize - float2(0.5))).b;
        float3 refracted = float3(rCh, gCh, bCh);

        float luma = dot(refracted, float3(0.299, 0.587, 0.114));
        refracted = clamp(mix(float3(luma), refracted, vibrancy), 0.0, 1.0);

        float3 glassBody = mix(refracted, tintColor.rgb, tintColor.a);

        float outerContour = smoothstep(3.2, 0.0, max(-d, 0.0));
        float innerDepthBand = smoothstep(bezelWidth * 0.65, 0.0, max(-d, 0.0)) * (1.0 - outerContour);
        glassBody = mix(glassBody, glassBody * 0.72, outerContour * edgeShadowStrength);
        glassBody = mix(glassBody, glassBody * 0.90, innerDepthBand * edgeShadowStrength * 0.45);

        float topLeftLight = pow(max(dot(normal, normalize(float2(-0.58, -0.81))), 0.0), 2.0);
        float botRightLight = pow(max(dot(normal, normalize(float2(0.55, 0.83))), 0.0), 2.4);
        float razorRim = smoothstep(2.4, 0.3, max(-d, 0.0)) * smoothstep(0.0, 0.6, max(-d, 0.0));
        float topArcGlow = pow(domeAngle, 4.2) * topLeftLight;

        float specular = razorRim * (0.24 + 0.82 * topLeftLight + 0.52 * botRightLight)
            + topArcGlow * 0.28
            + pressGlow * (0.14 + 0.20 * pow(domeAngle, 2.5));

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
    // Allocate a dedicated immutable RuntimeShader snapshot per cached key so HWUI RenderThread
    // never races with UI-thread uniform mutations across in-flight frames.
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
            drawRect(color = Color.White.copy(alpha = 0.14f * pressGlow))
        }
    }
    drawOutline(
        outline = outline,
        color = spec.fallbackOuterEdge,
        style = Stroke(width = strokePx * 1.15f)
    )
    drawOutline(
        outline = outline,
        brush = rimBrush,
        style = Stroke(width = strokePx * 0.85f)
    )
}

/**
 * Renders a crystal-clear optical Liquid Glass surface.
 *
 * Allocates GPU [GraphicsLayer] and AGSL [RuntimeShader] ONLY when an active [LiquidGlassBackdropState]
 * is actually present and the device is not low-RAM; every other control renders cleanly in vector
 * DrawScope with zero offscreen RenderNode allocations.
 */
fun Modifier.liquidGlass(
    shape: Shape,
    tone: GlassTone = GlassTone.Neutral,
    interactionSource: MutableInteractionSource? = null,
    pressedScale: Float = 0.95f,
    enabled: Boolean = true,
    borderWidth: Dp = 1.dp,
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

    // Strictly allocate offscreen GraphicsLayer ONLY when a live backdrop actually exists.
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
            val topArcHeight = (size.height * 0.36f).coerceAtLeast(1f)
            val topArcBrush = Brush.verticalGradient(
                0.0f to Color.White.copy(alpha = if (colors.isDark) 0.18f else 0.65f),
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

            val strokePx = borderWidth.toPx().coerceAtLeast(1f)
            val blurPx = (spec.blurRadiusDp * density).coerceIn(2f, 22f)
            val cornerRadiusPx = resolveCornerRadiusPx(shape, size, this)
            val overscanPx = (blurPx * 0.9f + spec.refractionPx * 0.85f).roundToInt().coerceIn(14, 44)

            onDrawBehind {
                @Suppress("UNUSED_VARIABLE")
                val liveTick = candidateBackdrop?.frameTick ?: 0L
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
                        try {
                            localSampleLayer.record(size = IntSize(bufW, bufH)) {
                                translate(left = -relX + pad, top = -relY + pad) {
                                    drawLayer(candidateBackdrop.graphicsLayer)
                                }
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
                                            drawRect(color = Color.White.copy(alpha = 0.14f * pressGlow))
                                        }
                                    }
                                    drawOutline(
                                        outline = outline,
                                        brush = rimBrush,
                                        style = Stroke(width = strokePx)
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
