package com.snaptask.app.ui.components

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import com.snaptask.app.ui.ScreenState

/**
 * Lightweight GPU-layer motion tokens tuned for smooth 60fps transitions on 1GB-3GB RAM devices.
 * Every transition animates transform/alpha only so layouts are never re-measured mid-frame.
 */
object SnapMotion {
    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
    val StandardEasing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)

    const val TAB_TRANSITION_MS = 210
    const val OVERLAY_ENTER_MS = 240
    const val OVERLAY_EXIT_MS = 180
    const val CAMERA_ENTER_MS = 220
    const val CAMERA_EXIT_MS = 170

    val PressSpring = spring<Float>(
        dampingRatio = 0.74f,
        stiffness = Spring.StiffnessMedium
    )

    val ToggleSpring = spring<Float>(
        dampingRatio = 0.68f,
        stiffness = Spring.StiffnessMediumLow
    )

    val StampSpring = spring<Float>(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessMediumLow
    )

    private val OVERLAY_SCREENS = setOf(
        ScreenState.DETAIL,
        ScreenState.SHARE_CARD,
        ScreenState.WEEKLY_RECAP
    )

    private val CAMERA_SCREENS = setOf(
        ScreenState.CAMERA_CREATOR,
        ScreenState.CAMERA_AFTER_PROOF
    )

    private fun tabOrder(screen: ScreenState): Int = when (screen) {
        ScreenState.HOME -> 0
        ScreenState.CALENDAR -> 1
        ScreenState.HEATMAP -> 2
        ScreenState.BOARD -> 3
        ScreenState.FOLDERS -> 4
        else -> -1
    }

    fun screenTransition(from: ScreenState, to: ScreenState): ContentTransform {
        // Camera entrance/exit: crisp vertical rise + fade.
        if (to in CAMERA_SCREENS) {
            return (fadeIn(tween(CAMERA_ENTER_MS, easing = EmphasizedDecelerate)) +
                slideInVertically(
                    animationSpec = tween(CAMERA_ENTER_MS, easing = EmphasizedDecelerate),
                    initialOffsetY = { (it * 0.06f).toInt() }
                )) togetherWith fadeOut(tween(CAMERA_EXIT_MS, easing = StandardEasing))
        }
        if (from in CAMERA_SCREENS) {
            return fadeIn(tween(CAMERA_ENTER_MS, easing = EmphasizedDecelerate)) togetherWith
                (fadeOut(tween(CAMERA_EXIT_MS, easing = StandardEasing)) +
                    slideOutVertically(
                        animationSpec = tween(CAMERA_EXIT_MS, easing = StandardEasing),
                        targetOffsetY = { (it * 0.05f).toInt() }
                    ))
        }

        // Detail / Share / Recap overlays: subtle scale-in + lift, scale-out on back.
        if (to in OVERLAY_SCREENS && from !in OVERLAY_SCREENS) {
            return (fadeIn(tween(OVERLAY_ENTER_MS, easing = EmphasizedDecelerate)) +
                scaleIn(
                    initialScale = 0.95f,
                    animationSpec = tween(OVERLAY_ENTER_MS, easing = EmphasizedDecelerate)
                ) +
                slideInVertically(
                    animationSpec = tween(OVERLAY_ENTER_MS, easing = EmphasizedDecelerate),
                    initialOffsetY = { (it * 0.04f).toInt() }
                )) togetherWith (fadeOut(tween(OVERLAY_EXIT_MS, easing = StandardEasing)) +
                scaleOut(
                    targetScale = 0.98f,
                    animationSpec = tween(OVERLAY_EXIT_MS, easing = StandardEasing)
                ))
        }
        if (from in OVERLAY_SCREENS && to !in OVERLAY_SCREENS) {
            return (fadeIn(tween(OVERLAY_ENTER_MS, easing = EmphasizedDecelerate)) +
                scaleIn(
                    initialScale = 0.98f,
                    animationSpec = tween(OVERLAY_ENTER_MS, easing = EmphasizedDecelerate)
                )) togetherWith (fadeOut(tween(OVERLAY_EXIT_MS, easing = StandardEasing)) +
                scaleOut(
                    targetScale = 0.95f,
                    animationSpec = tween(OVERLAY_EXIT_MS, easing = StandardEasing)
                ) +
                slideOutVertically(
                    animationSpec = tween(OVERLAY_EXIT_MS, easing = StandardEasing),
                    targetOffsetY = { (it * 0.03f).toInt() }
                ))
        }

        // Directional horizontal cross-slide between main bottom-rail tabs.
        val fromIdx = tabOrder(from)
        val toIdx = tabOrder(to)
        if (fromIdx >= 0 && toIdx >= 0 && fromIdx != toIdx) {
            val dir = if (toIdx > fromIdx) 1 else -1
            return (fadeIn(tween(TAB_TRANSITION_MS, easing = EmphasizedDecelerate)) +
                slideInHorizontally(
                    animationSpec = tween(TAB_TRANSITION_MS, easing = EmphasizedDecelerate),
                    initialOffsetX = { (it * 0.07f * dir).toInt() }
                )) togetherWith (fadeOut(tween(TAB_TRANSITION_MS - 40, easing = StandardEasing)) +
                slideOutHorizontally(
                    animationSpec = tween(TAB_TRANSITION_MS, easing = StandardEasing),
                    targetOffsetX = { (-it * 0.05f * dir).toInt() }
                ))
        }

        return fadeIn(tween(OVERLAY_EXIT_MS, easing = EmphasizedDecelerate)) togetherWith
            fadeOut(tween(OVERLAY_EXIT_MS, easing = StandardEasing))
    }
}

/**
 * Tactile spring press scale rendered purely in graphicsLayer (no relayout overhead).
 */
fun Modifier.pressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.96f,
    enabled: Boolean = true
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && isPressed) pressedScale else 1f,
        animationSpec = SnapMotion.PressSpring,
        label = "PressScale"
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
