package com.snaptask.app.ui.screens.camera

import android.os.Build
import android.view.View
import androidx.camera.view.PreviewView
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.snaptask.app.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.snaptask.app.ui.components.isLowRamHardware
import com.snaptask.app.ui.theme.SnapTaskIcons
import com.snaptask.app.ui.theme.snapColors
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Live hardware CameraX preview + tap-to-focus & pinch-to-zoom gesture surface.
 * Uses hardware `SurfaceView` on Android 13+ / low-RAM devices so live camera video shines directly
 * through translucent HUD pills with zero bitmap sampling and zero frame latency.
 */
@Composable
fun CameraLivePreviewSurface(
    controller: CameraXSessionController,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val previewContext = LocalContext.current
    val isLowRamDevice = remember(previewContext) { isLowRamHardware(previewContext) }

    AndroidView(
        factory = { ctx ->
            val layoutListener = View.OnLayoutChangeListener { _, l, t, r, b, ol, ot, orr, ob ->
                val w = r - l
                val h = b - t
                val ow = orr - ol
                val oh = ob - ot
                if (w > 0 && h > 0 && (w != ow || h != oh || controller.previewLayoutToken == 0)) {
                    controller.previewLayoutToken++
                }
            }
            PreviewView(ctx).apply {
                implementationMode = CameraCaptureLogic.previewImplementationMode(
                    isLowRamDevice,
                    Build.VERSION.SDK_INT
                )
                scaleType = PreviewView.ScaleType.FILL_CENTER
                addOnLayoutChangeListener(layoutListener)
            }.also { pv ->
                controller.previewView = pv
                if (pv.width > 0 && pv.height > 0) {
                    controller.previewLayoutToken++
                }
            }
        },
        update = { pv ->
            if (controller.previewView !== pv) {
                controller.previewView = pv
                if (pv.width > 0 && pv.height > 0) {
                    controller.previewLayoutToken++
                }
            }
        },
        onRelease = { pv ->
            if (controller.previewView === pv) {
                controller.previewView = null
            }
        },
        modifier = modifier
            .fillMaxSize()
            .pointerInput(controller) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val downPos = down.position
                    val downTime = System.currentTimeMillis()
                    var maxPointers = 1
                    var movedBeyondTap = false
                    val tapSlopPx = viewConfiguration.touchSlop * 1.4f

                    do {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.size > maxPointers) {
                            maxPointers = pressed.size
                        }
                        if (pressed.size >= 2) {
                            val zoomFactor = event.calculateZoom()
                            if (zoomFactor.isFinite() && abs(zoomFactor - 1f) > 0.004f) {
                                controller.applyZoomMultiplier(zoomFactor)
                            }
                            event.changes.forEach { change ->
                                if (change.positionChanged()) {
                                    change.consume()
                                }
                            }
                        } else if (pressed.size == 1 && maxPointers == 1) {
                            if ((pressed[0].position - downPos).getDistance() > tapSlopPx) {
                                movedBeyondTap = true
                            }
                        }
                    } while (event.changes.any { it.pressed })

                    val elapsed = System.currentTimeMillis() - downTime
                    if (maxPointers == 1 && !movedBeyondTap && elapsed < 500L) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        controller.focusAt(
                            offset = downPos,
                            showReticle = true,
                            onFocusLockedHaptic = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        )
                    }
                }
            }
    )
}

/**
 * Floating optical corner-bracket focus reticle drawn above the camera preview.
 */
@Composable
fun CameraFocusReticleOverlay(
    controller: CameraXSessionController,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.snapColors
    val density = LocalDensity.current
    val indicator = controller.focusIndicator
    val reticleScale = remember { Animatable(1.28f) }
    val reticleAlpha = remember { Animatable(0f) }

    LaunchedEffect(indicator?.token) {
        if (indicator == null) {
            reticleAlpha.animateTo(0f, tween(140))
            return@LaunchedEffect
        }
        reticleScale.snapTo(1.30f)
        reticleAlpha.snapTo(1f)
        reticleScale.animateTo(1.0f, tween(180))
    }

    LaunchedEffect(indicator?.state) {
        when (indicator?.state) {
            FocusReticleState.LOCKED -> reticleScale.animateTo(0.92f, tween(110))
            FocusReticleState.IDLE, null -> reticleAlpha.animateTo(0f, tween(140))
            else -> Unit
        }
    }

    val reticleColor by animateColorAsState(
        targetValue = when (indicator?.state) {
            FocusReticleState.LOCKED -> colors.flash
            FocusReticleState.FAILED -> colors.warning
            else -> Color(0xFFFFFDF9)
        },
        animationSpec = tween(130),
        label = "FocusReticleColor"
    )

    if (indicator != null && reticleAlpha.value > 0.01f) {
        val boxSize = 58.dp
        val halfPx = with(density) { (boxSize / 2).toPx() }
        Box(modifier = modifier.fillMaxSize()) {
            Canvas(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (indicator.offset.x - halfPx).roundToInt(),
                            (indicator.offset.y - halfPx).roundToInt()
                        )
                    }
                    .size(boxSize)
                    .graphicsLayer {
                        scaleX = reticleScale.value
                        scaleY = reticleScale.value
                        alpha = reticleAlpha.value
                    }
            ) {
                val stroke = 2.2.dp.toPx()
                val arm = size.width * 0.26f
                val w = size.width
                val h = size.height

                drawLine(reticleColor, Offset(0f, arm), Offset(0f, 0f), stroke, StrokeCap.Round)
                drawLine(reticleColor, Offset(0f, 0f), Offset(arm, 0f), stroke, StrokeCap.Round)
                drawLine(reticleColor, Offset(w - arm, 0f), Offset(w, 0f), stroke, StrokeCap.Round)
                drawLine(reticleColor, Offset(w, 0f), Offset(w, arm), stroke, StrokeCap.Round)
                drawLine(reticleColor, Offset(0f, h - arm), Offset(0f, h), stroke, StrokeCap.Round)
                drawLine(reticleColor, Offset(0f, h), Offset(arm, h), stroke, StrokeCap.Round)
                drawLine(reticleColor, Offset(w - arm, h), Offset(w, h), stroke, StrokeCap.Round)
                drawLine(reticleColor, Offset(w, h - arm), Offset(w, h), stroke, StrokeCap.Round)

                drawCircle(
                    color = reticleColor,
                    radius = if (indicator.state == FocusReticleState.LOCKED) 3.2.dp.toPx() else 2.2.dp.toPx(),
                    center = Offset(w / 2f, h / 2f)
                )
            }
        }
    }
}

/**
 * Compact HUD pair for quick Zoom (1× / 2×) and anti-glare Exposure Compensation (EV),
 * rendering directly over the live camera preview with zero bitmap copy overhead.
 */
@Composable
fun CameraLensControlPills(
    controller: CameraXSessionController,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.snapColors
    val haptic = LocalHapticFeedback.current
    val showZoom = controller.maxZoomRatio > 1.05f
    val showEv = controller.isExposureSupported
    if (!showZoom && !showEv) return

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showZoom) {
            val zoomInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .height(32.dp)
                    .cameraFrostedBlur(
                        shape = CircleShape,
                        interactionSource = zoomInteraction,
                        pressedScale = 0.92f
                    )
                    .clickable(
                        interactionSource = zoomInteraction,
                        indication = null,
                        role = Role.Button,
                        onClickLabel = stringResource(R.string.cam_zoom_cd)
                    ) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        controller.toggleQuickZoom()
                    }
                    .padding(horizontal = 13.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = CameraCaptureLogic.formatZoomLabel(controller.zoomRatio),
                    color = Color(0xFFFFFDF9),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        if (showEv) {
            val evActive = controller.exposureIndex != 0
            val evInteraction = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .height(32.dp)
                    .cameraFrostedBlur(
                        shape = CircleShape,
                        tintColor = if (evActive) colors.flash.copy(alpha = 0.72f) else Color(0x4D141210),
                        fallbackColor = if (evActive) colors.flash.copy(alpha = 0.82f) else Color(0x7A141210),
                        borderColor = if (evActive) Color(0x55FFFFFF) else Color(0x42FFFFFF),
                        interactionSource = evInteraction,
                        pressedScale = 0.92f
                    )
                    .clickable(
                        interactionSource = evInteraction,
                        indication = null,
                        role = Role.Button,
                        onClickLabel = stringResource(R.string.cam_ev_cd)
                    ) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        controller.cycleExposurePreset()
                    }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = SnapTaskIcons.Sun,
                    contentDescription = null,
                    tint = Color(0xFFFFFDF9),
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = CameraCaptureLogic.formatExposureLabel(
                        controller.exposureIndex,
                        controller.exposureStep
                    ),
                    color = Color(0xFFFFFDF9),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}
