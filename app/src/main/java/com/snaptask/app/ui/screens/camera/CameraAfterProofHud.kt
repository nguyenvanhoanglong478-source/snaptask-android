package com.snaptask.app.ui.screens.camera

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.snaptask.app.R
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.snaptask.app.domain.model.Task
import com.snaptask.app.ui.components.GlassTone
import com.snaptask.app.ui.components.liquidGlass
import com.snaptask.app.ui.theme.SnapTaskIcons
import com.snaptask.app.ui.theme.snapColors
import java.io.File

// HUD / overlay blocks of CameraAfterProofScreen (pure UI; all state is hoisted into the screen).

@Composable
internal fun CameraAfterProofHeader(
    task: Task,
    cameraState: CameraState,
    hasCameraPermission: Boolean,
    cameraController: CameraXSessionController,
    captureBeforeOnly: Boolean = false,
    onClose: () -> Unit
) {
    val colors = MaterialTheme.snapColors
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val closeInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .size(42.dp)
                .liquidGlass(
                    shape = CircleShape,
                    tone = GlassTone.Neutral,
                    interactionSource = closeInteraction,
                    pressedScale = 0.92f,
                    useBackdrop = false
                )
                .clickable(
                    interactionSource = closeInteraction,
                    indication = null,
                    role = Role.Button,
                    onClickLabel = stringResource(R.string.proof_close_cd)
                ) { onClose() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = SnapTaskIcons.Close,
                contentDescription = stringResource(R.string.action_close),
                tint = colors.text,
                modifier = Modifier.size(19.dp)
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = task.title,
                color = colors.text,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(
                    if (captureBeforeOnly) R.string.before_header_title else R.string.proof_header_title
                ),
                color = colors.flash,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.4.sp
            )
        }

        val isFlashSupported =
            cameraState == CameraState.PREVIEWING && hasCameraPermission && cameraController.hasFlashUnit
        val isFlashActive = isFlashSupported && cameraController.flashMode != CameraFlashMode.OFF
        val flashInteraction = remember { MutableInteractionSource() }

        Box(
            modifier = Modifier
                .size(42.dp)
                .liquidGlass(
                    shape = CircleShape,
                    tone = if (isFlashActive) GlassTone.Accent else GlassTone.Neutral,
                    interactionSource = flashInteraction,
                    pressedScale = 0.92f,
                    enabled = isFlashSupported,
                    useBackdrop = false
                )
                .clickable(
                    interactionSource = flashInteraction,
                    indication = null,
                    enabled = isFlashSupported,
                    role = Role.Button,
                    onClickLabel = stringResource(R.string.cam_flash_mode_cd)
                ) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    cameraController.cycleFlashMode()
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = when (cameraController.flashMode) {
                    CameraFlashMode.OFF -> SnapTaskIcons.FlashOff
                    CameraFlashMode.AUTO -> SnapTaskIcons.FlashAuto
                    CameraFlashMode.ON, CameraFlashMode.TORCH -> SnapTaskIcons.FlashOn
                },
                contentDescription = stringResource(R.string.cam_flash_cd),
                tint = if (isFlashActive) Color(0xFFFFFDF9) else colors.text,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@Composable
internal fun BoxScope.CameraAfterProofFlashBadge(
    cameraState: CameraState,
    hasCameraPermission: Boolean,
    cameraController: CameraXSessionController
) {
    val haptic = LocalHapticFeedback.current
    if (cameraState == CameraState.PREVIEWING &&
        hasCameraPermission &&
        cameraController.hasFlashUnit &&
        cameraController.flashMode != CameraFlashMode.OFF
    ) {
        val flashBadgeInteraction = remember { MutableInteractionSource() }
        val flashBadgeText = when (cameraController.flashMode) {
            CameraFlashMode.ON -> stringResource(R.string.cam_flash_on)
            CameraFlashMode.AUTO -> stringResource(R.string.cam_flash_auto)
            CameraFlashMode.TORCH -> stringResource(R.string.cam_flash_torch)
            CameraFlashMode.OFF -> ""
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(14.dp)
                .height(28.dp)
                .liquidGlass(
                    shape = CircleShape,
                    tone = GlassTone.CameraOverlay,
                    interactionSource = flashBadgeInteraction,
                    pressedScale = 0.94f,
                    useBackdrop = true
                )
                .clickable(
                    interactionSource = flashBadgeInteraction,
                    indication = null,
                    role = Role.Button,
                    onClickLabel = stringResource(R.string.cam_flash_change_cd)
                ) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    cameraController.cycleFlashMode()
                }
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = flashBadgeText,
                color = Color(0xFFFFFDF9),
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.4.sp
            )
        }
    }
}

@Composable
internal fun BoxScope.CameraGhostBeforeThumbnail(
    beforeFile: File?,
    cameraState: CameraState,
    showGhostBeforeOverlay: Boolean,
    onToggleGhost: () -> Unit
) {
    val colors = MaterialTheme.snapColors
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    if (beforeFile != null) {
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(width = 82.dp, height = 104.dp)
                    .shadow(6.dp, RoundedCornerShape(18.dp))
                    .clip(RoundedCornerShape(18.dp))
                    .border(
                        width = if (showGhostBeforeOverlay) 2.dp else 1.5.dp,
                        color = if (showGhostBeforeOverlay) colors.flash else Color(0xCCFFFFFF),
                        shape = RoundedCornerShape(18.dp)
                    )
                    .clickable(
                        enabled = cameraState == CameraState.PREVIEWING,
                        role = Role.Switch
                    ) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleGhost()
                    }
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(beforeFile)
                        .size(240)
                        .crossfade(true)
                        .build(),
                    contentDescription = stringResource(R.string.proof_ref_before_cd),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 5.dp)
                        .liquidGlass(shape = CircleShape, tone = GlassTone.CameraOverlay)
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = stringResource(
                            if (showGhostBeforeOverlay) R.string.proof_align_on else R.string.label_before_caps
                        ),
                        color = if (showGhostBeforeOverlay) colors.flash else Color(0xFFFFFDF9),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
            if (cameraState == CameraState.PREVIEWING) {
                Box(
                    modifier = Modifier
                        .liquidGlass(shape = CircleShape, tone = GlassTone.CameraOverlay)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = stringResource(R.string.proof_align_hint),
                        color = Color(0xFFFFFDF9),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
internal fun CameraAfterProofPermissionPrompt(
    onRequestCameraPermission: () -> Unit
) {
    val colors = MaterialTheme.snapColors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.proof_perm_title),
            color = colors.text,
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(18.dp))
        val permInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .fillMaxWidth(0.82f)
                .height(48.dp)
                .liquidGlass(
                    shape = CircleShape,
                    tone = GlassTone.Accent,
                    interactionSource = permInteraction,
                    pressedScale = 0.95f,
                    useBackdrop = false
                )
                .clickable(
                    interactionSource = permInteraction,
                    indication = null,
                    role = Role.Button
                ) {
                    onRequestCameraPermission()
                },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.cam_perm_cta),
                color = colors.onFlash,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
internal fun BoxScope.CameraAfterProofDoneBadge(
    captureBeforeOnly: Boolean = false
) {
    val colors = MaterialTheme.snapColors
    Box(
        modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(14.dp)
            .height(28.dp)
            .liquidGlass(shape = CircleShape, tone = GlassTone.Success, useBackdrop = true)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = stringResource(
                if (captureBeforeOnly) R.string.cam_before_tag else R.string.proof_captured_tag
            ),
            color = colors.done,
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

@Composable
internal fun BoxScope.CameraAfterProofCaptionPill(
    completionCaption: String,
    onCaptionChange: (String) -> Unit
) {
    val colors = MaterialTheme.snapColors
    val focusManager = LocalFocusManager.current
    Box(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 14.dp)
            .liquidGlass(
                shape = RoundedCornerShape(22.dp),
                tone = GlassTone.CameraOverlay,
                useBackdrop = true
            )
            .padding(horizontal = 16.dp, vertical = 13.dp)
    ) {
        if (completionCaption.isEmpty()) {
            Text(
                text = stringResource(R.string.proof_note_placeholder),
                color = Color(0xC7FFFDF9),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
        }
        BasicTextField(
            value = completionCaption,
            onValueChange = { if (it.length <= 140) onCaptionChange(it) },
            singleLine = true,
            textStyle = TextStyle(
                color = Color(0xFFFFFDF9),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            ),
            cursorBrush = SolidColor(colors.flash),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(
                onDone = { focusManager.clearFocus() }
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}
