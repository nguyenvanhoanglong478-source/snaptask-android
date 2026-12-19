package com.snaptask.app.ui.components

import android.app.ActivityManager
import android.content.Context
import kotlin.math.roundToInt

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

internal fun isLowRamHardware(context: Context): Boolean {
    return runCatching {
        (context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)?.isLowRamDevice == true
    }.getOrDefault(false)
}
