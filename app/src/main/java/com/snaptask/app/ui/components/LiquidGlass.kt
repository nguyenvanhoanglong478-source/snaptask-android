package com.snaptask.app.ui.components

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
 * underlying photos, cards, and live video visibly bend and refract through transparent crystal
 * glass instead of turning into opaque milky frosted stickers.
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

    val isReady: Boolean
        get() = recordedSize.width > 0 && recordedSize.height > 0

    fun invalidateFrame() {
        frameTick++
    }
}

@Composable
fun rememberLiquidGlassBackdropState(): LiquidGlassBackdropState {
    val layer = rememberGraphicsLayer()
    return remember(layer) { LiquidGlassBackdropState(layer) }
}

val LocalLiquidGlassBackdrop = compositionLocalOf<LiquidGlassBackdropState?> { null }

/**
 * Marks a background layer as the live optical source for sibling [liquidGlass] overlays.
 * Always place [liquidGlass] consumers as siblings of this layer (never inside it).
 */
fun Modifier.liquidGlassBackdropSource(state: LiquidGlassBackdropState): Modifier =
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
            if (w > 0 && h > 0) {
                val targetSize = IntSize(w, h)
                state.graphicsLayer.record(size = targetSize) {
                    this@drawWithContent.drawContent()
                }
                if (state.recordedSize != targetSize) {
                    state.recordedSize = targetSize
                }
                drawLayer(state.graphicsLayer)
            } else {
                drawContent()
            }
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
                fallbackFillTop = Color(0x52181513),
                fallbackFillBottom = Color(0x3B100E0C),
                fallbackOuterEdge = Color(0x59FFFFFF),
                specularTopLeft = Color(0xE6FFFFFF),
                specularMid = Color(0x2EFFFFFF),
                specularBottomRight = Color(0x99FFFFFF),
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
 * contrast (visible on both light paper and dark scenes), and an overhead meniscus specular arc.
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

        // Smooth outward surface normal via central SDF differences
        float eps = 1.35;
        float gx = sdRoundedBox(p + float2(eps, 0.0), halfBox, r) - sdRoundedBox(p - float2(eps, 0.0), halfBox, r);
        float gy = sdRoundedBox(p + float2(0.0, eps), halfBox, r) - sdRoundedBox(p - float2(0.0, eps), halfBox, r);
        float2 normal = normalize(float2(gx, gy) + float2(1e-5, 0.0));

        // Spherical convex glass bezel slope (sharp optical bend right along the curved rim)
        float bezelWidth = min(min(glassSize.x, glassSize.y) * 0.48, max(r * 1.1, 24.0));
        float edgeDepth = clamp(-d / max(bezelWidth, 1.0), 0.0, 1.0);
        float domeAngle = 1.0 - edgeDepth;
        float lensSlope = pow(domeAngle, 1.85) * sin(domeAngle * 1.52);

        // Strong rim barrel refraction + subtle convex interior magnification
        float2 refractShift = -normal * (refractionPx * lensSlope);
        float2 centerMag = -p * (0.045 * (1.0 - domeAngle));
        float2 samplePos = clamp(fragCoord + refractShift + centerMag, float2(0.5), bufferSize - float2(0.5));

        // Prismatic RGB chromatic dispersion at the curved bezel
        float2 dispVec = normal * (dispersionPx * lensSlope);
        half rCh = backdrop.eval(clamp(samplePos + dispVec, float2(0.5), bufferSize - float2(0.5))).r;
        half gCh = backdrop.eval(samplePos).g;
        half bCh = backdrop.eval(clamp(samplePos - dispVec, float2(0.5), bufferSize - float2(0.5))).b;
        float3 refracted = float3(rCh, gCh, bCh);

        // Optical vibrancy lift so glass looks crystalline rather than dull gray
        float luma = dot(refracted, float3(0.299, 0.587, 0.114));
        refracted = clamp(mix(float3(luma), refracted, vibrancy), 0.0, 1.0);

        // Mix subtle glass tint
        float3 glassBody = mix(refracted, tintColor.rgb, tintColor.a);

        // Dual-rim optical depth: subtle darkened total-internal-reflection edge so clear glass pops on light backgrounds
        float outerContour = smoothstep(3.2, 0.0, max(-d, 0.0));
        float innerDepthBand = smoothstep(bezelWidth * 0.65, 0.0, max(-d, 0.0)) * (1.0 - outerContour);
        glassBody = mix(glassBody, glassBody * 0.72, outerContour * edgeShadowStrength);
        glassBody = mix(glassBody, glassBody * 0.90, innerDepthBand * edgeShadowStrength * 0.45);

        // Directional Fresnel specular highlights (top-left primary + bottom-right caustic bounce)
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

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun buildAgslLiquidGlassEffect(
    shader: RuntimeShader,
    spec: LiquidGlassSpec,
    blurPx: Float,
    originPx: Float,
    widthPx: Float,
    heightPx: Float,
    bufferW: Float,
    bufferH: Float,
    cornerRadiusPx: Float,
    pressGlow: Float
): AndroidRenderEffect {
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

    val safeBlur = blurPx.coerceAtLeast(1f)
    val blurEffect = AndroidRenderEffect.createBlurEffect(
        safeBlur,
        safeBlur,
        Shader.TileMode.CLAMP
    )
    val refractionEffect = AndroidRenderEffect.createRuntimeShaderEffect(shader, "backdrop")
    return AndroidRenderEffect.createChainEffect(refractionEffect, blurEffect)
}

private fun resolveCornerRadiusPx(
    shape: Shape,
    size: Size,
    density: Density
): Float {
    val maxR = min(size.width, size.height) * 0.5f
    if (shape === CircleShape) return maxR
    if (shape is CornerBasedShape) {
        return shape.topStart.toPx(size, density).coerceIn(1f, maxR)
    }
    return maxR
}

/**
 * Renders a crystal-clear optical Liquid Glass surface.
 *
 * Set [useBackdrop] = `false` for child lenses inside an already-refracting container
 * (such as the gliding indicator pill inside `FloatingBottomDock`) to avoid redundant GPU passes.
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
    val colors = MaterialTheme.snapColors
    val spec = LiquidGlassTokens.resolve(tone, colors)
    val activeBackdrop = if (useBackdrop) (backdrop ?: LocalLiquidGlassBackdrop.current) else null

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

    val localSampleLayer = if (useBackdrop) rememberGraphicsLayer() else null
    var ownRootOffset by remember { mutableStateOf(Offset.Zero) }
    val agslShader = remember(useBackdrop) {
        if (useBackdrop && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(LIQUID_GLASS_AGSL_SHADER) }.getOrNull()
        } else {
            null
        }
    }

    val posModifier = if (useBackdrop) {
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
                val liveTick = activeBackdrop?.frameTick ?: 0L
                val w = size.width.roundToInt()
                val h = size.height.roundToInt()
                val canSampleLiveBackdrop = localSampleLayer != null &&
                    activeBackdrop != null &&
                    activeBackdrop.isReady &&
                    w > 0 && h > 0 &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

                if (canSampleLiveBackdrop && activeBackdrop != null && localSampleLayer != null) {
                    val pad = overscanPx
                    val bufW = w + pad * 2
                    val bufH = h + pad * 2
                    val relX = ownRootOffset.x - activeBackdrop.rootOffset.x
                    val relY = ownRootOffset.y - activeBackdrop.rootOffset.y

                    localSampleLayer.record(size = IntSize(bufW, bufH)) {
                        translate(left = -relX + pad, top = -relY + pad) {
                            drawLayer(activeBackdrop.graphicsLayer)
                        }
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && agslShader != null) {
                        localSampleLayer.renderEffect = buildAgslLiquidGlassEffect(
                            shader = agslShader,
                            spec = spec,
                            blurPx = blurPx,
                            originPx = pad.toFloat(),
                            widthPx = size.width,
                            heightPx = size.height,
                            bufferW = bufW.toFloat(),
                            bufferH = bufH.toFloat(),
                            cornerRadiusPx = cornerRadiusPx,
                            pressGlow = pressGlow
                        ).asComposeRenderEffect()

                        clipPath(clipOutlinePath) {
                            translate(left = -pad.toFloat(), top = -pad.toFloat()) {
                                drawLayer(localSampleLayer)
                            }
                        }
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        localSampleLayer.renderEffect = AndroidRenderEffect.createBlurEffect(
                            blurPx,
                            blurPx,
                            Shader.TileMode.CLAMP
                        ).asComposeRenderEffect()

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
                    }
                } else {
                    // Crisp carved crystal lens without backdrop capture (zero redundant GPU passes)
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
                    // Dual rim: subtle depth contour + specular top-left/bottom-right glass edge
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
            }
        }
}
