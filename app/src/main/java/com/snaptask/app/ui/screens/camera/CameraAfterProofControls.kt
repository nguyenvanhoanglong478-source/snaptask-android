package com.snaptask.app.ui.screens.camera

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.snaptask.app.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.snaptask.app.ui.components.GlassTone
import com.snaptask.app.ui.components.liquidGlass
import com.snaptask.app.ui.theme.SnapTaskIcons
import com.snaptask.app.ui.theme.snapColors

// Bottom shutter / save bar blocks of CameraAfterProofScreen.

@Composable
internal fun CameraAfterProofShutterRow(
    cameraController: CameraXSessionController,
    hasCameraPermission: Boolean,
    isBusy: Boolean,
    filePrefix: String = "proof_raw_",
    captureBeforeOnly: Boolean = false,
    onOpenGalleryPicker: () -> Unit,
    onPhotoCaptured: (String) -> Unit
) {
    val colors = MaterialTheme.snapColors
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.Center
        ) {
            val galleryInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .liquidGlass(
                        shape = CircleShape,
                        tone = GlassTone.Neutral,
                        interactionSource = galleryInteraction,
                        pressedScale = 0.92f,
                        enabled = !isBusy,
                        useBackdrop = false
                    )
                    .clickable(
                        interactionSource = galleryInteraction,
                        indication = null,
                        enabled = !isBusy,
                        role = Role.Button,
                        onClickLabel = stringResource(R.string.proof_pick_gallery_cd)
                    ) { onOpenGalleryPicker() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = SnapTaskIcons.Gallery,
                    contentDescription = stringResource(R.string.proof_pick_gallery_cd),
                    tint = colors.text,
                    modifier = Modifier.size(21.dp)
                )
            }
        }

        val shutterInteraction = remember { MutableInteractionSource() }
        val canShoot = hasCameraPermission && !isBusy
        Box(
            modifier = Modifier
                .size(74.dp)
                .liquidGlass(
                    shape = CircleShape,
                    tone = GlassTone.Neutral,
                    interactionSource = shutterInteraction,
                    pressedScale = 0.91f,
                    enabled = canShoot,
                    borderWidth = 0.9.dp,
                    useBackdrop = false
                )
                .clickable(
                    interactionSource = shutterInteraction,
                    indication = null,
                    enabled = canShoot,
                    role = Role.Button,
                    onClickLabel = stringResource(
                        if (captureBeforeOnly) R.string.cam_shutter_cd else R.string.proof_capture_cd
                    )
                ) {
                    cameraController.capturePhoto(
                        filePrefix = filePrefix,
                        onTriggerHaptic = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        onCaptured = onPhotoCaptured
                    )
                }
                .padding(6.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .shadow(
                        elevation = 6.dp,
                        shape = CircleShape,
                        ambientColor = colors.flash.copy(alpha = 0.45f),
                        spotColor = colors.flash.copy(alpha = 0.45f)
                    )
                    .liquidGlass(
                        shape = CircleShape,
                        tone = GlassTone.Accent,
                        borderWidth = 0.75.dp,
                        useBackdrop = false
                    )
            )
        }

        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.Center
        ) {
            val flipInteraction = remember { MutableInteractionSource() }
            val canFlip = hasCameraPermission && !isBusy
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .liquidGlass(
                        shape = CircleShape,
                        tone = GlassTone.Neutral,
                        interactionSource = flipInteraction,
                        pressedScale = 0.92f,
                        enabled = canFlip,
                        useBackdrop = false
                    )
                    .clickable(
                        interactionSource = flipInteraction,
                        indication = null,
                        enabled = canFlip,
                        role = Role.Button,
                        onClickLabel = stringResource(R.string.cam_flip_cd)
                    ) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        cameraController.flipCamera()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = SnapTaskIcons.CameraFlip,
                    contentDescription = stringResource(R.string.cam_flip_cd),
                    tint = colors.text,
                    modifier = Modifier.size(21.dp)
                )
            }
        }
    }
}

@Composable
internal fun CameraAfterProofCapturedActions(
    isBusy: Boolean,
    captureBeforeOnly: Boolean = false,
    onRetake: () -> Unit,
    onSave: () -> Unit,
    onOpenGalleryPicker: () -> Unit
) {
    val colors = MaterialTheme.snapColors
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val retakeInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .size(52.dp)
                .liquidGlass(
                    shape = CircleShape,
                    tone = GlassTone.Neutral,
                    interactionSource = retakeInteraction,
                    pressedScale = 0.92f,
                    enabled = !isBusy,
                    useBackdrop = false
                )
                .clickable(
                    interactionSource = retakeInteraction,
                    indication = null,
                    enabled = !isBusy,
                    role = Role.Button,
                    onClickLabel = stringResource(R.string.proof_retake_cd)
                ) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onRetake()
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = SnapTaskIcons.Retake,
                contentDescription = stringResource(R.string.cam_retake_cd),
                tint = colors.text,
                modifier = Modifier.size(22.dp)
            )
        }

        val saveInteraction = remember { MutableInteractionSource() }
        Row(
            modifier = Modifier
                .weight(1f)
                .height(54.dp)
                .shadow(
                    elevation = 8.dp,
                    shape = CircleShape,
                    ambientColor = colors.flash.copy(alpha = 0.35f),
                    spotColor = colors.flash.copy(alpha = 0.40f)
                )
                .liquidGlass(
                    shape = CircleShape,
                    tone = GlassTone.Accent,
                    interactionSource = saveInteraction,
                    pressedScale = 0.95f,
                    enabled = !isBusy,
                    useBackdrop = false
                )
                .clickable(
                    interactionSource = saveInteraction,
                    indication = null,
                    enabled = !isBusy,
                    role = Role.Button
                ) {
                    onSave()
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = SnapTaskIcons.Check,
                contentDescription = null,
                tint = colors.onFlash,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(
                    if (captureBeforeOnly) R.string.before_save_btn else R.string.proof_save_complete
                ),
                color = colors.onFlash,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }

        val replaceInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .size(52.dp)
                .liquidGlass(
                    shape = CircleShape,
                    tone = GlassTone.Neutral,
                    interactionSource = replaceInteraction,
                    pressedScale = 0.92f,
                    enabled = !isBusy,
                    useBackdrop = false
                )
                .clickable(
                    interactionSource = replaceInteraction,
                    indication = null,
                    enabled = !isBusy,
                    role = Role.Button,
                    onClickLabel = stringResource(R.string.cam_change_gallery_cd)
                ) { onOpenGalleryPicker() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = SnapTaskIcons.Gallery,
                contentDescription = stringResource(R.string.cam_change_gallery_cd),
                tint = colors.text,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
