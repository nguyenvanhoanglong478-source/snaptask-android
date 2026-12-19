package com.snaptask.app.ui.components

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.snaptask.app.ui.theme.SnapTaskColors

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
