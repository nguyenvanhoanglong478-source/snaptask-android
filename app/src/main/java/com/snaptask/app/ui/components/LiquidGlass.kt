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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.snaptask.app.ui.theme.SnapTaskColors
import com.snaptask.app.ui.theme.snapColors
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Optical surface presets for SnapTask's real Liquid Glass controls.
 *
 * - Android 13+ (API 33+): Live sibling backdrop capture via [GraphicsLayer] ->
 *   Hardware Gaussian [AndroidRenderEffect.createBlurEffect] -> Custom AGSL [RuntimeShader]
 *   performing Signed-Distance-Field (SDF) convex bezel refraction, chromatic RGB dispersion,
 *   backdrop vibrancy boost, and Fresnel directional specular highlights.
 * - Android 12 (API 31-32): Live hardware backdrop blur via [AndroidRenderEffect.createBlurEffect]
 *   plus crystal Fresnel rim.
 * - Android 7-11 (API 24-30): Lightweight translucent crystal fallback with crisp Fresnel rim.
 */
enum class GlassTone {
    /** Crystal translucent glass for everyday buttons, chips, and icon controls. */
    Neutral,

    /** Refractive floating glass capsule for the stationary bottom navigation dock. */
    Dock,

    /** Warm Vermilion-tinted refractive glass for active tabs and selected pills. */
    Selected,

    /** Translucent ruby-vermilion crystal glass for primary CTAs and camera shutters. */
    Accent,

    /** Theme-aware optical glass floating directly over live camera viewfinder / photos. */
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
    val specularTopLeft: Color,
    val specularMid: Color,
    val specularBottomRight: Color,
    val blurRadiusDp: Float,
    val refractionPx: Float,
    val dispersionPx: Float,
    val vibrancy: Float,
    val rimStrength: Float
)

/**
 * Holds a live GPU [GraphicsLayer] recorded from the background content layer so floating
 * sibling controls can sample, blur, and refract real pixels behind them at 60/120fps.
 */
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
 * Never place a [liquidGlass] consumer inside its own [liquidGlassBackdropSource] subtree;
 * always place them as siblings inside a shared container (e.g. a `Box`).
 */
fun Modifier.liquidGlassBackdropSource(state: LiquidGlassBackdropState): Modifier =
    this
        .onGloballyPositioned { coords ->
            if (coords.isAttached) {
                state.rootOffset = coords.positionInRoot()
            }
        }
        .drawWithContent {
            // Subscribe to explicit live-video frame ticks (e.g. live Camera TextureView)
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
                    tintColor = Color(0x38201D1A),
                    fallbackFillTop = Color(0x3DFFFFFF),
                    fallbackFillBottom = Color(0x1CFFFFFF),
                    specularTopLeft = Color(0x8CFFFFFF),
                    specularMid = Color(0x1CFFFFFF),
                    specularBottomRight = Color(0x52FFFFFF),
                    blurRadiusDp = 14f,
                    refractionPx = 18f,
                    dispersionPx = 2.6f,
                    vibrancy = 1.26f,
                    rimStrength = 0.85f
                )
            } else {
                LiquidGlassSpec(
                    tintColor = Color(0x66FFFFFF),
                    fallbackFillTop = Color(0xB8FFFFFF),
                    fallbackFillBottom = Color(0x88F6F1E8),
                    specularTopLeft = Color(0xFFFFFFFF),
                    specularMid = Color(0x66C7BEB0),
                    specularBottomRight = Color(0xD9FFFFFF),
                    blurRadiusDp = 14f,
                    refractionPx = 18f,
                    dispersionPx = 2.2f,
                    vibrancy = 1.16f,
                    rimStrength = 0.90f
                )
            }

            GlassTone.Dock -> if (isDark) {
                LiquidGlassSpec(
                    tintColor = Color(0x521C1916),
                    fallbackFillTop = Color(0xBD26221F),
                    fallbackFillBottom = Color(0xAD191614),
                    specularTopLeft = Color(0xA6FFFFFF),
                    specularMid = Color(0x21FFFFFF),
                    specularBottomRight = Color(0x5EFFFFFF),
                    blurRadiusDp = 20f,
                    refractionPx = 24f,
                    dispersionPx = 3.2f,
                    vibrancy = 1.32f,
                    rimStrength = 0.92f
                )
            } else {
                LiquidGlassSpec(
                    tintColor = Color(0x75FFFFFF),
                    fallbackFillTop = Color(0xCCFFFFFF),
                    fallbackFillBottom = Color(0xA8F3EDE3),
                    specularTopLeft = Color(0xFFFFFFFF),
                    specularMid = Color(0x73CBC2B3),
                    specularBottomRight = Color(0xE6FFFFFF),
                    blurRadiusDp = 20f,
                    refractionPx = 24f,
                    dispersionPx = 2.8f,
                    vibrancy = 1.20f,
                    rimStrength = 0.94f
                )
            }

            GlassTone.Selected -> if (isDark) {
                LiquidGlassSpec(
                    tintColor = Color(0x4AF05238),
                    fallbackFillTop = Color(0x5CF05238),
                    fallbackFillBottom = Color(0x36F05238),
                    specularTopLeft = Color(0xCCFF9E8A),
                    specularMid = Color(0x3DF05238),
                    specularBottomRight = Color(0x8CFF826B),
                    blurRadiusDp = 12f,
                    refractionPx = 15f,
                    dispersionPx = 2.2f,
                    vibrancy = 1.24f,
                    rimStrength = 0.88f
                )
            } else {
                LiquidGlassSpec(
                    tintColor = Color(0x38CC321B),
                    fallbackFillTop = Color(0x3DFF6A52),
                    fallbackFillBottom = Color(0x24CC321B),
                    specularTopLeft = Color(0xFFFFFFFF),
                    specularMid = Color(0x66DC4A32),
                    specularBottomRight = Color(0xB3F49A89),
                    blurRadiusDp = 12f,
                    refractionPx = 15f,
                    dispersionPx = 1.9f,
                    vibrancy = 1.15f,
                    rimStrength = 0.86f
                )
            }

            GlassTone.Accent -> if (isDark) {
                LiquidGlassSpec(
                    tintColor = Color(0xE8F55B40),
                    fallbackFillTop = Color(0xF0FF6A52),
                    fallbackFillBottom = Color(0xE0DA3E24),
                    specularTopLeft = Color(0xE0FFFFFF),
                    specularMid = Color(0x47FFD4C9),
                    specularBottomRight = Color(0x99FFA491),
                    blurRadiusDp = 12f,
                    refractionPx = 16f,
                    dispersionPx = 2.4f,
                    vibrancy = 1.20f,
                    rimStrength = 0.96f
                )
            } else {
                LiquidGlassSpec(
                    tintColor = Color(0xE8C42D17),
                    fallbackFillTop = Color(0xF0D83820),
                    fallbackFillBottom = Color(0xE8B42611),
                    specularTopLeft = Color(0xE6FFFFFF),
                    specularMid = Color(0x47FFCABD),
                    specularBottomRight = Color(0x99FF9C87),
                    blurRadiusDp = 12f,
                    refractionPx = 16f,
                    dispersionPx = 2.2f,
                    vibrancy = 1.18f,
                    rimStrength = 0.96f
                )
            }

            GlassTone.CameraOverlay -> if (isDark) {
                LiquidGlassSpec(
                    tintColor = Color(0x52141210),
                    fallbackFillTop = Color(0x7A1E1B18),
                    fallbackFillBottom = Color(0x6612100E),
                    specularTopLeft = Color(0xB3FFFFFF),
                    specularMid = Color(0x29FFFFFF),
                    specularBottomRight = Color(0x6BFFFFFF),
                    blurRadiusDp = 16f,
                    refractionPx = 22f,
                    dispersionPx = 3.2f,
                    vibrancy = 1.30f,
                    rimStrength = 0.95f
                )
            } else {
                LiquidGlassSpec(
                    tintColor = Color(0x88F9F6F0),
                    fallbackFillTop = Color(0xB8FFFFFF),
                    fallbackFillBottom = Color(0x9EF2ECE2),
                    specularTopLeft = Color(0xFFFFFFFF),
                    specularMid = Color(0x59FFFFFF),
                    specularBottomRight = Color(0xCCFFFFFF),
                    blurRadiusDp = 16f,
                    refractionPx = 22f,
                    dispersionPx = 2.6f,
                    vibrancy = 1.18f,
                    rimStrength = 0.96f
                )
            }

            GlassTone.Success -> if (isDark) {
                LiquidGlassSpec(
                    tintColor = Color(0x47286E47),
                    fallbackFillTop = Color(0x5E2E7D52),
                    fallbackFillBottom = Color(0x451D5235),
                    specularTopLeft = Color(0xB37AE3A8),
                    specularMid = Color(0x384DC491),
                    specularBottomRight = Color(0x7A7AE3A8),
                    blurRadiusDp = 12f,
                    refractionPx = 15f,
                    dispersionPx = 2.0f,
                    vibrancy = 1.22f,
                    rimStrength = 0.86f
                )
            } else {
                LiquidGlassSpec(
                    tintColor = Color(0x471E6B4B),
                    fallbackFillTop = Color(0x66E4F7EC),
                    fallbackFillBottom = Color(0x4DCFEBD9),
                    specularTopLeft = Color(0xFFFFFFFF),
                    specularMid = Color(0x663A8F63),
                    specularBottomRight = Color(0xB36EC496),
                    blurRadiusDp = 12f,
                    refractionPx = 15f,
                    dispersionPx = 1.8f,
                    vibrancy = 1.14f,
                    rimStrength = 0.86f
                )
            }

            GlassTone.Urgent -> if (isDark) {
                LiquidGlassSpec(
                    tintColor = Color(0x4D992822),
                    fallbackFillTop = Color(0x66B0312A),
                    fallbackFillBottom = Color(0x4D7A1E19),
                    specularTopLeft = Color(0xB3FF958E),
                    specularMid = Color(0x3DFF6B54),
                    specularBottomRight = Color(0x7AFF8A80),
                    blurRadiusDp = 12f,
                    refractionPx = 15f,
                    dispersionPx = 2.0f,
                    vibrancy = 1.22f,
                    rimStrength = 0.86f
                )
            } else {
                LiquidGlassSpec(
                    tintColor = Color(0x38B92B16),
                    fallbackFillTop = Color(0x66FDE7E5),
                    fallbackFillBottom = Color(0x4DF9D4D0),
                    specularTopLeft = Color(0xFFFFFFFF),
                    specularMid = Color(0x66CF4B3B),
                    specularBottomRight = Color(0xB3EE9085),
                    blurRadiusDp = 12f,
                    refractionPx = 15f,
                    dispersionPx = 1.8f,
                    vibrancy = 1.14f,
                    rimStrength = 0.86f
                )
            }
        }
    }
}

/**
 * AGSL optical Liquid Glass fragment shader (Android 13+ / API 33+).
 * Samples a pre-blurred live backdrop buffer with rounded-box SDF bezel lensing,
 * RGB chromatic dispersion along the curved glass rim, vibrancy amplification,
 * translucent tint mixing, and physical Fresnel directional rim highlights.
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

        // Smooth outward normal via symmetric central differences of the SDF
        float eps = 1.4;
        float gx = sdRoundedBox(p + float2(eps, 0.0), halfBox, r) - sdRoundedBox(p - float2(eps, 0.0), halfBox, r);
        float gy = sdRoundedBox(p + float2(0.0, eps), halfBox, r) - sdRoundedBox(p - float2(0.0, eps), halfBox, r);
        float2 normal = normalize(float2(gx, gy) + float2(1e-5, 0.0));

        // Curved liquid droplet bezel profile (strong lens curvature near edge, gentle dome inside)
        float bezelWidth = min(min(glassSize.x, glassSize.y) * 0.46, max(r * 1.15, 20.0));
        float edgeDepth = clamp(-d / max(bezelWidth, 1.0), 0.0, 1.0);
        float bezelCurve = pow(1.0 - edgeDepth, 2.15);

        // Optical refraction pulling surrounding pixels smoothly around the curved glass bevel
        float2 refractShift = -normal * (refractionPx * bezelCurve);
        // Gentle interior magnification (1.035x) toward center
        float2 domeShift = -p * (0.032 * (1.0 - bezelCurve));
        float2 samplePos = clamp(fragCoord + refractShift + domeShift, float2(0.5), bufferSize - float2(0.5));

        // RGB chromatic dispersion along the curved bezel
        float2 dispVec = normal * (dispersionPx * bezelCurve);
        half rCh = backdrop.eval(clamp(samplePos + dispVec, float2(0.5), bufferSize - float2(0.5))).r;
        half gCh = backdrop.eval(samplePos).g;
        half bCh = backdrop.eval(clamp(samplePos - dispVec, float2(0.5), bufferSize - float2(0.5))).b;
        float3 refracted = float3(rCh, gCh, bCh);

        // Optical vibrancy boost so refracted colors stay vivid instead of muddy gray
        float luma = dot(refracted, float3(0.299, 0.587, 0.114));
        refracted = clamp(mix(float3(luma), refracted, vibrancy), 0.0, 1.0);

        // Mix subtle glass tint over the refracted scene
        float3 glassBody = mix(refracted, tintColor.rgb, tintColor.a);

        // Fresnel directional specular rim (top-left primary sun + bottom-right caustic bounce)
        float topLeftLight = pow(max(dot(normal, normalize(float2(-0.62, -0.78))), 0.0), 2.1);
        float botRightLight = pow(max(dot(normal, normalize(float2(0.58, 0.81))), 0.0), 2.5);
        float crispRim = smoothstep(2.6, 0.0, max(-d, 0.0));
        float innerBevelSheen = pow(1.0 - edgeDepth, 3.8);

        float specular = crispRim * (0.28 + 0.72 * topLeftLight + 0.44 * botRightLight)
            + innerBevelSheen * (0.14 * topLeftLight + 0.08 * botRightLight)
            + pressGlow * (0.12 + 0.18 * innerBevelSheen);

        // Subtle cool-white optical dispersion tint on the razor rim
        float3 rimHighlight = float3(specular * rimStrength);
        float3 finalRgb = clamp(glassBody + rimHighlight, 0.0, 1.0);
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
    density: androidx.compose.ui.unit.Density
): Float {
    val maxR = min(size.width, size.height) * 0.5f
    if (shape === CircleShape) return maxR
    if (shape is CornerBasedShape) {
        return shape.topStart.toPx(size, density).coerceIn(1f, maxR)
    }
    return maxR
}

/**
 * Renders a real optical Liquid Glass surface.
 *
 * When a sibling [LiquidGlassBackdropState] is provided via [LocalLiquidGlassBackdrop] (or [backdrop]),
 * this modifier samples live pixels behind the control and runs hardware blur + AGSL convex lens
 * refraction & chromatic dispersion on Android 13+ (or hardware backdrop blur on Android 12).
 * When no backdrop source is present, it renders a crisp low-opacity crystal lens with Fresnel rim.
 */
fun Modifier.liquidGlass(
    shape: Shape,
    tone: GlassTone = GlassTone.Neutral,
    interactionSource: MutableInteractionSource? = null,
    pressedScale: Float = 0.95f,
    enabled: Boolean = true,
    borderWidth: Dp = 1.dp,
    backdrop: LiquidGlassBackdropState? = null
): Modifier = composed {
    val colors = MaterialTheme.snapColors
    val spec = LiquidGlassTokens.resolve(tone, colors)
    val activeBackdrop = backdrop ?: LocalLiquidGlassBackdrop.current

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

    val localSampleLayer = rememberGraphicsLayer()
    var ownRootOffset by remember { mutableStateOf(Offset.Zero) }
    val agslShader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(LIQUID_GLASS_AGSL_SHADER) }.getOrNull()
        } else {
            null
        }
    }

    this
        .onGloballyPositioned { coords ->
            if (coords.isAttached) {
                ownRootOffset = coords.positionInRoot()
            }
        }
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

            val rimBrush = Brush.linearGradient(
                0.0f to spec.specularTopLeft,
                0.48f to spec.specularMid,
                1.0f to spec.specularBottomRight,
                start = Offset.Zero,
                end = Offset(size.width, size.height)
            )

            val strokePx = borderWidth.toPx().coerceAtLeast(1f)
            val blurPx = (spec.blurRadiusDp * density).coerceIn(4f, 48f)
            val cornerRadiusPx = resolveCornerRadiusPx(shape, size, this)
            val overscanPx = (blurPx * 0.75f + spec.refractionPx).roundToInt().coerceIn(12, 40)

            onDrawBehind {
                @Suppress("UNUSED_VARIABLE")
                val liveTick = activeBackdrop?.frameTick ?: 0L
                val w = size.width.roundToInt()
                val h = size.height.roundToInt()
                val canSampleLiveBackdrop = activeBackdrop != null &&
                    activeBackdrop.isReady &&
                    w > 0 && h > 0 &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

                if (canSampleLiveBackdrop && activeBackdrop != null) {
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
                                drawRect(color = Color.White.copy(alpha = 0.12f * pressGlow))
                            }
                        }
                        drawOutline(
                            outline = outline,
                            brush = rimBrush,
                            style = Stroke(width = strokePx)
                        )
                    }
                } else {
                    // Clean translucent crystal glass fallback when no sibling backdrop source is mounted
                    drawOutline(outline = outline, brush = fallbackBodyBrush)
                    if (pressGlow > 0.01f) {
                        clipPath(clipOutlinePath) {
                            drawRect(color = Color.White.copy(alpha = 0.12f * pressGlow))
                        }
                    }
                    drawOutline(
                        outline = outline,
                        brush = rimBrush,
                        style = Stroke(width = strokePx)
                    )
                }
            }
        }
}
