package com.snaptask.app.ui.components

import android.app.ActivityManager
import android.content.Context

/**
 * Pure JVM-testable guard thresholds preventing GPU texture OOM, zero-size RenderEffect crashes,
 * and computing smooth water-droplet touch scales.
 */
object LiquidGlassSafety {
    /** Zero (or negative) radius means no blur at all; any positive radius is kept within 1.5..20 px. */
    fun resolveBlurPx(blurRadiusDp: Float, density: Float): Float =
        if (blurRadiusDp <= 0f) 0f else (blurRadiusDp * density).coerceIn(1.5f, 20f)

    fun needsBlur(blurPx: Float): Boolean = blurPx > 0.05f

    const val MAX_BACKDROP_EDGE_PX = 4096
    const val MIN_BACKDROP_EDGE_PX = 4

    fun isSafeLayerDimensions(widthPx: Int, heightPx: Int): Boolean {
        return widthPx in MIN_BACKDROP_EDGE_PX..MAX_BACKDROP_EDGE_PX &&
            heightPx in MIN_BACKDROP_EDGE_PX..MAX_BACKDROP_EDGE_PX
    }

    /**
     * Computes smooth anisotropic water-droplet squash-and-stretch target scales on press:
     * - Wide pills/chips expand gently horizontally and compress softly vertically.
     * - Compact circles/squares puff subtly like a droplet under fingertip pressure,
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

internal fun isLowRamHardware(context: Context): Boolean {
    return runCatching {
        (context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)?.isLowRamDevice == true
    }.getOrDefault(false)
}
