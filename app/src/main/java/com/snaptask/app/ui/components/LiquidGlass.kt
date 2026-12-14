package com.snaptask.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.snaptask.app.ui.theme.SnapTaskColors
import com.snaptask.app.ui.theme.snapColors

/**
 * Optical surface presets for SnapTask's Liquid Glass controls.
 * Designed for 60/120fps rendering on 1GB-3GB RAM devices using cached vector shaders
 * (no expensive full-screen RenderEffect blur passes).
 */
enum class GlassTone {
    /** Translucent frosted glass for secondary buttons, chips, and icon controls. */
    Neutral,

    /** Denser frosted glass capsule for the stationary floating bottom navigation dock. */
    Dock,

    /** Warm Vermilion-tinted refractive glass for active tabs and selected filter pills. */
    Selected,

    /** Saturated refractive Vermilion Red glass for primary CTAs and camera shutters. */
    Accent,

    /** Smoky dark optical glass for HUD controls floating directly over live camera/photos. */
    CameraOverlay,

    /** Forest-moss tinted glass for completed/verified proof states. */
    Success,

    /** Crimson-tinted glass for destructive or overdue actions. */
    Urgent
}

@Immutable
data class LiquidGlassPalette(
    val topFill: Color,
    val midFill: Color,
    val bottomFill: Color,
    val specularTopLeft: Color,
    val specularMid: Color,
    val specularBottomRight: Color,
    val meniscusHighlight: Color,
    val bottomCaustic: Color
)

object LiquidGlassTokens {
    fun resolve(tone: GlassTone, colors: SnapTaskColors): LiquidGlassPalette {
        val isDark = colors.isDark
        return when (tone) {
            GlassTone.Neutral -> if (isDark) {
                LiquidGlassPalette(
                    topFill = Color(0xD6332E29),
                    midFill = Color(0xBD23201D),
                    bottomFill = Color(0xCC2B2723),
                    specularTopLeft = Color(0x61FFFFFF),
                    specularMid = Color(0x18FFFFFF),
                    specularBottomRight = Color(0x38FFFFFF),
                    meniscusHighlight = Color(0x26FFFFFF),
                    bottomCaustic = Color(0x14FFFFFF)
                )
            } else {
                LiquidGlassPalette(
                    topFill = Color(0xEBFFFFFF),
                    midFill = Color(0xCCFAF6EF),
                    bottomFill = Color(0xDFF2ECE2),
                    specularTopLeft = Color(0xFFFFFFFF),
                    specularMid = Color(0x94D6CEC0),
                    specularBottomRight = Color(0xE6FFFFFF),
                    meniscusHighlight = Color(0xA8FFFFFF),
                    bottomCaustic = Color(0x40FFFFFF)
                )
            }

            GlassTone.Dock -> if (isDark) {
                LiquidGlassPalette(
                    topFill = Color(0xEB2A2622),
                    midFill = Color(0xE31D1A18),
                    bottomFill = Color(0xEB23201D),
                    specularTopLeft = Color(0x6BFFFFFF),
                    specularMid = Color(0x1CFFFFFF),
                    specularBottomRight = Color(0x3DFFFFFF),
                    meniscusHighlight = Color(0x29FFFFFF),
                    bottomCaustic = Color(0x17FFFFFF)
                )
            } else {
                LiquidGlassPalette(
                    topFill = Color(0xF5FFFFFF),
                    midFill = Color(0xEBF8F4EC),
                    bottomFill = Color(0xF0EFE9DF),
                    specularTopLeft = Color(0xFFFFFFFF),
                    specularMid = Color(0xA6D2C9BA),
                    specularBottomRight = Color(0xF2FFFFFF),
                    meniscusHighlight = Color(0xC2FFFFFF),
                    bottomCaustic = Color(0x52FFFFFF)
                )
            }

            GlassTone.Selected -> if (isDark) {
                LiquidGlassPalette(
                    topFill = Color(0xE046261F),
                    midFill = Color(0xCC311B16),
                    bottomFill = Color(0xD93B211B),
                    specularTopLeft = Color(0xB3FF8B73),
                    specularMid = Color(0x45F05238),
                    specularBottomRight = Color(0x80FF7A61),
                    meniscusHighlight = Color(0x33FFD2C7),
                    bottomCaustic = Color(0x1FF05238)
                )
            } else {
                LiquidGlassPalette(
                    topFill = Color(0xF7FFF6F2),
                    midFill = Color(0xE8FDE6DE),
                    bottomFill = Color(0xF0FBDCD2),
                    specularTopLeft = Color(0xFFFFFFFF),
                    specularMid = Color(0x8CE86A52),
                    specularBottomRight = Color(0xCCF59B88),
                    meniscusHighlight = Color(0xB8FFFFFF),
                    bottomCaustic = Color(0x33DE432A)
                )
            }

            GlassTone.Accent -> if (isDark) {
                LiquidGlassPalette(
                    topFill = Color(0xFAFF6F56),
                    midFill = Color(0xF2EB4C32),
                    bottomFill = Color(0xF7D43B22),
                    specularTopLeft = Color(0xBDFFFFFF),
                    specularMid = Color(0x3DFFD0C4),
                    specularBottomRight = Color(0x75FF9E8A),
                    meniscusHighlight = Color(0x57FFFFFF),
                    bottomCaustic = Color(0x2EFFE0D6)
                )
            } else {
                LiquidGlassPalette(
                    topFill = Color(0xFAF35A3E),
                    midFill = Color(0xF5DE4127),
                    bottomFill = Color(0xF7C6321B),
                    specularTopLeft = Color(0xC7FFFFFF),
                    specularMid = Color(0x47FFC7B8),
                    specularBottomRight = Color(0x80FF9882),
                    meniscusHighlight = Color(0x61FFFFFF),
                    bottomCaustic = Color(0x33FFD9CE)
                )
            }

            GlassTone.CameraOverlay -> LiquidGlassPalette(
                topFill = Color(0xB826221F),
                midFill = Color(0x9E171412),
                bottomFill = Color(0xAD1E1B18),
                specularTopLeft = Color(0x75FFFFFF),
                specularMid = Color(0x21FFFFFF),
                specularBottomRight = Color(0x47FFFFFF),
                meniscusHighlight = Color(0x30FFFFFF),
                bottomCaustic = Color(0x1AFFFFFF)
            )

            GlassTone.Success -> if (isDark) {
                LiquidGlassPalette(
                    topFill = Color(0xD91E3A2A),
                    midFill = Color(0xC7172C20),
                    bottomFill = Color(0xD11B3325),
                    specularTopLeft = Color(0x996CD99B),
                    specularMid = Color(0x3347B97B),
                    specularBottomRight = Color(0x666CD99B),
                    meniscusHighlight = Color(0x2EC8F7DC),
                    bottomCaustic = Color(0x1F47B97B)
                )
            } else {
                LiquidGlassPalette(
                    topFill = Color(0xF5F0FAF4),
                    midFill = Color(0xE8DCF2E5),
                    bottomFill = Color(0xF0D2ECDD),
                    specularTopLeft = Color(0xFFFFFFFF),
                    specularMid = Color(0x80439A68),
                    specularBottomRight = Color(0xB362B585),
                    meniscusHighlight = Color(0xB3FFFFFF),
                    bottomCaustic = Color(0x2E2A7A4B)
                )
            }

            GlassTone.Urgent -> if (isDark) {
                LiquidGlassPalette(
                    topFill = Color(0xDB421E1E),
                    midFill = Color(0xC72E1515),
                    bottomFill = Color(0xD4381A1A),
                    specularTopLeft = Color(0x99FF8A85),
                    specularMid = Color(0x38F25555),
                    specularBottomRight = Color(0x6BFF8A85),
                    meniscusHighlight = Color(0x2EFFD1CF),
                    bottomCaustic = Color(0x1FF25555)
                )
            } else {
                LiquidGlassPalette(
                    topFill = Color(0xF7FFF4F3),
                    midFill = Color(0xEBFCE3E1),
                    bottomFill = Color(0xF2F9D7D4),
                    specularTopLeft = Color(0xFFFFFFFF),
                    specularMid = Color(0x8CE05850),
                    specularBottomRight = Color(0xB3EB857F),
                    meniscusHighlight = Color(0xB3FFFFFF),
                    bottomCaustic = Color(0x2EC9352B)
                )
            }
        }
    }
}

/**
 * Applies a multi-layer refractive Liquid Glass finish (translucent gradient body,
 * top optical meniscus sheen, bottom caustic reflection, directional specular rim,
 * and optional spring press physics).
 *
 * All brushes and outlines are cached in [drawWithCache] so scrolling and animations
 * incur zero per-frame heap allocations.
 */
fun Modifier.liquidGlass(
    shape: Shape,
    tone: GlassTone = GlassTone.Neutral,
    interactionSource: MutableInteractionSource? = null,
    pressedScale: Float = 0.95f,
    enabled: Boolean = true,
    borderWidth: Dp = 1.dp
): Modifier = composed {
    val colors = MaterialTheme.snapColors
    val palette = LiquidGlassTokens.resolve(tone, colors)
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
    val pressSheen by animateFloatAsState(
        targetValue = if (isPressed) 1f else 0f,
        animationSpec = SnapMotion.PressSpring,
        label = "LiquidGlassSheen"
    )

    this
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

            val bodyBrush = Brush.verticalGradient(
                0.0f to palette.topFill,
                0.52f to palette.midFill,
                1.0f to palette.bottomFill
            )

            val borderBrush = Brush.linearGradient(
                0.0f to palette.specularTopLeft,
                0.48f to palette.specularMid,
                1.0f to palette.specularBottomRight,
                start = Offset.Zero,
                end = Offset(size.width, size.height)
            )

            val meniscusHeight = (size.height * 0.44f).coerceAtLeast(1f)
            val meniscusBrush = Brush.verticalGradient(
                0.0f to palette.meniscusHighlight,
                1.0f to Color.Transparent,
                startY = 0f,
                endY = meniscusHeight
            )

            val causticStart = (size.height * 0.72f).coerceAtLeast(0f)
            val causticBrush = Brush.verticalGradient(
                0.0f to Color.Transparent,
                1.0f to palette.bottomCaustic,
                startY = causticStart,
                endY = size.height
            )

            val strokePx = borderWidth.toPx().coerceAtLeast(1f)

            onDrawBehind {
                drawOutline(outline = outline, brush = bodyBrush)
                clipPath(clipOutlinePath) {
                    drawRect(
                        brush = meniscusBrush,
                        topLeft = Offset.Zero,
                        size = Size(size.width, meniscusHeight)
                    )
                    drawRect(
                        brush = causticBrush,
                        topLeft = Offset(0f, causticStart),
                        size = Size(size.width, size.height - causticStart)
                    )
                    if (pressSheen > 0.01f) {
                        drawRect(
                            color = Color.White.copy(alpha = 0.10f * pressSheen)
                        )
                    }
                }
                drawOutline(
                    outline = outline,
                    brush = borderBrush,
                    style = Stroke(width = strokePx)
                )
            }
        }
}
