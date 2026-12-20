package com.snaptask.app.ui.components

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import com.snaptask.app.ui.ScreenState
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Lightweight GPU-layer motion tokens tuned for smooth 60fps transitions on 1GB-3GB RAM devices.
 * Bottom-dock tabs switch via pure alpha crossfade while the hoisted Liquid Glass dock stays 100% still.
 */
object SnapMotion {
    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
    val StandardEasing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)

    const val TAB_FADE_IN_MS = 145
    const val TAB_FADE_OUT_MS = 105
    const val OVERLAY_ENTER_MS = 230
    const val OVERLAY_EXIT_MS = 175
    const val CAMERA_ENTER_MS = 210
    const val CAMERA_EXIT_MS = 165

    val PressSpring = spring<Float>(
        dampingRatio = 0.74f,
        stiffness = Spring.StiffnessMedium
    )

    /** Smooth elastic water-droplet press deformation & snap-rebound spring. */
    val DropletPressSpring = spring<Float>(
        dampingRatio = 0.56f,
        stiffness = 340f
    )

    /** Smooth elastic liquid-droplet glide spring for the stationary bottom dock pill. */
    val DropletDockSpring = spring<Float>(
        dampingRatio = 0.60f,
        stiffness = 290f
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
        ScreenState.CAMERA_AFTER_PROOF,
        ScreenState.CAMERA_BEFORE_REPLACE
    )

    /**
     * Maps a primary tab screen to its active [DockTab], or null when full-screen overlays
     * (Camera, Detail, Share Card, Weekly Recap) own the viewport.
     */
    fun dockTabForScreen(screen: ScreenState): DockTab? = when (screen) {
        ScreenState.HOME -> DockTab.TODAY
        ScreenState.CALENDAR, ScreenState.HEATMAP -> DockTab.CALENDAR
        ScreenState.BOARD -> DockTab.BOARD
        ScreenState.FOLDERS -> DockTab.FOLDERS
        else -> null
    }

    fun tabIndexForScreen(screen: ScreenState): Int = when (screen) {
        ScreenState.HOME -> 0
        ScreenState.CALENDAR, ScreenState.HEATMAP -> 1
        ScreenState.BOARD -> 2
        ScreenState.FOLDERS -> 3
        else -> -1
    }

    fun dockTabContentTransition(from: ScreenState, to: ScreenState): ContentTransform {
        val fromIdx = tabIndexForScreen(from)
        val toIdx = tabIndexForScreen(to)
        if (fromIdx >= 0 && toIdx >= 0 && fromIdx != toIdx) {
            return directionalOptionTransition(fromIdx, toIdx)
        }
        return fadeIn(tween(170, easing = EmphasizedDecelerate)) togetherWith
            fadeOut(tween(145, easing = StandardEasing))
    }

    fun directionalOptionTransition(fromIndex: Int, toIndex: Int): ContentTransform {
        if (fromIndex == toIndex) {
            return fadeIn(tween(170, easing = EmphasizedDecelerate)) togetherWith
                fadeOut(tween(145, easing = StandardEasing))
        }
        val forward = toIndex > fromIndex
        val enterOffset: (Int) -> Int = { full ->
            val delta = (full * 0.045f).toInt().coerceAtLeast(1)
            if (forward) delta else -delta
        }
        val exitOffset: (Int) -> Int = { full ->
            val delta = (full * 0.025f).toInt().coerceAtLeast(1)
            if (forward) -delta else delta
        }
        return (fadeIn(tween(170, easing = EmphasizedDecelerate)) +
            slideInHorizontally(
                animationSpec = tween(185, easing = EmphasizedDecelerate),
                initialOffsetX = enterOffset
            )) togetherWith
            (fadeOut(tween(145, easing = StandardEasing)) +
                slideOutHorizontally(
                    animationSpec = tween(140, easing = StandardEasing),
                    targetOffsetX = exitOffset
                ))
    }

    fun screenTransition(from: ScreenState, to: ScreenState): ContentTransform {
        // Camera entrance/exit: crisp vertical rise + fade.
        if (to in CAMERA_SCREENS) {
            return (fadeIn(tween(CAMERA_ENTER_MS, easing = EmphasizedDecelerate)) +
                slideInVertically(
                    animationSpec = tween(CAMERA_ENTER_MS, easing = EmphasizedDecelerate),
                    initialOffsetY = { (it * 0.05f).toInt() }
                )) togetherWith fadeOut(tween(CAMERA_EXIT_MS, easing = StandardEasing))
        }
        if (from in CAMERA_SCREENS) {
            return fadeIn(tween(CAMERA_ENTER_MS, easing = EmphasizedDecelerate)) togetherWith
                (fadeOut(tween(CAMERA_EXIT_MS, easing = StandardEasing)) +
                    slideOutVertically(
                        animationSpec = tween(CAMERA_EXIT_MS, easing = StandardEasing),
                        targetOffsetY = { (it * 0.04f).toInt() }
                    ))
        }

        // Detail / Share / Recap overlays: pure lightweight GPU fade to avoid nested RenderNode
        // scale/transform layers conflicting with scroll & Liquid Glass shaders on HyperOS/MIUI.
        if (to in OVERLAY_SCREENS && from !in OVERLAY_SCREENS) {
            return fadeIn(tween(180, easing = EmphasizedDecelerate)) togetherWith
                fadeOut(tween(130, easing = StandardEasing))
        }
        if (from in OVERLAY_SCREENS && to !in OVERLAY_SCREENS) {
            return fadeIn(tween(170, easing = EmphasizedDecelerate)) togetherWith
                fadeOut(tween(130, easing = StandardEasing))
        }

        // Zero-jitter pure GPU alpha crossfade between main bottom-dock tabs.
        if (dockTabForScreen(from) != null && dockTabForScreen(to) != null) {
            return fadeIn(tween(TAB_FADE_IN_MS, easing = StandardEasing)) togetherWith
                fadeOut(tween(TAB_FADE_OUT_MS, easing = StandardEasing))
        }

        return fadeIn(tween(OVERLAY_EXIT_MS, easing = EmphasizedDecelerate)) togetherWith
            fadeOut(tween(OVERLAY_EXIT_MS, easing = StandardEasing))
    }
}

/**
 * Organic water-droplet press & snap-rebound deformation rendered purely in graphicsLayer
 * (zero relayout overhead, visibly elastic even on quick 40ms finger taps).
 */
fun Modifier.pressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.96f,
    enabled: Boolean = true
): Modifier = composed {
    val scaleXAnim = remember { Animatable(1f) }
    val scaleYAnim = remember { Animatable(1f) }
    val isLargeCard = pressedScale >= 0.97f

    LaunchedEffect(interactionSource, enabled, pressedScale) {
        if (!enabled) {
            scaleXAnim.snapTo(1f)
            scaleYAnim.snapTo(1f)
            return@LaunchedEffect
        }
        var animJob: Job? = null
        interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press -> {
                    animJob?.cancel()
                    animJob = launch {
                        val targetX = if (isLargeCard) pressedScale else (1f + (1f - pressedScale) * 0.72f).coerceAtMost(1.045f)
                        val targetY = if (isLargeCard) pressedScale else pressedScale.coerceAtLeast(0.93f)
                        launch {
                            scaleXAnim.animateTo(
                                targetValue = targetX,
                                animationSpec = SnapMotion.DropletPressSpring,
                                initialVelocity = if (isLargeCard) -0.35f else 0.85f
                            )
                        }
                        launch {
                            scaleYAnim.animateTo(
                                targetValue = targetY,
                                animationSpec = SnapMotion.DropletPressSpring,
                                initialVelocity = if (isLargeCard) -0.35f else -0.65f
                            )
                        }
                    }
                }
                is PressInteraction.Release -> {
                    animJob?.cancel()
                    animJob = launch {
                        launch {
                            scaleXAnim.animateTo(
                                targetValue = 1f,
                                animationSpec = SnapMotion.DropletPressSpring,
                                initialVelocity = if (isLargeCard) 0.55f else -1.25f
                            )
                        }
                        launch {
                            scaleYAnim.animateTo(
                                targetValue = 1f,
                                animationSpec = SnapMotion.DropletPressSpring,
                                initialVelocity = if (isLargeCard) 0.55f else 1.15f
                            )
                        }
                    }
                }
                is PressInteraction.Cancel -> {
                    animJob?.cancel()
                    animJob = launch {
                        launch { scaleXAnim.animateTo(1f, SnapMotion.DropletPressSpring) }
                        launch { scaleYAnim.animateTo(1f, SnapMotion.DropletPressSpring) }
                    }
                }
            }
        }
    }

    graphicsLayer {
        scaleX = scaleXAnim.value
        scaleY = scaleYAnim.value
    }
}
