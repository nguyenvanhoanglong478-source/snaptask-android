package com.snaptask.app.ui.components

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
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
import com.snaptask.app.ui.theme.snapColors
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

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
fun Modifier.liquidGlass(
    shape: Shape,
    tone: GlassTone = GlassTone.Neutral,
    interactionSource: MutableInteractionSource? = null,
    pressedScale: Float = 0.95f,
    enabled: Boolean = true,
    borderWidth: Dp = 0.75.dp,
    useBackdrop: Boolean = false,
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
    val currentBackdrop by rememberUpdatedState(candidateBackdrop)
    val currentSpec by rememberUpdatedState(spec)
    val currentIsDark by rememberUpdatedState(colors.isDark)
    val currentBackdropBg by rememberUpdatedState(colors.bg)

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
                val activeBackdropBg = currentBackdropBg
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
                                    drawRect(color = activeBackdropBg)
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
