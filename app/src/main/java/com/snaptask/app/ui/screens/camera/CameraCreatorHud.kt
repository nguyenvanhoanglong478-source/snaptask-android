package com.snaptask.app.ui.screens.camera

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.snaptask.app.R
import com.snaptask.app.ui.components.localizedFolderName
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.snaptask.app.data.preferences.CustomFolder
import com.snaptask.app.ui.components.GlassTone
import com.snaptask.app.ui.components.liquidGlass
import com.snaptask.app.ui.theme.SnapTaskIcons
import com.snaptask.app.ui.theme.snapColors

@Composable
internal fun CameraCreatorTopBar(
    doneToday: Int,
    totalToday: Int,
    activeFolder: CustomFolder?,
    cameraState: CameraState,
    hasCameraPermission: Boolean,
    cameraController: CameraXSessionController,
    onGoHome: () -> Unit,
    onCycleFolder: () -> Unit,
    onOpenFolders: () -> Unit
) {
    val colors = MaterialTheme.snapColors
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart
        ) {
            val progressInteraction = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .height(38.dp)
                    .liquidGlass(
                        shape = CircleShape,
                        tone = GlassTone.Neutral,
                        interactionSource = progressInteraction,
                        pressedScale = 0.94f,
                        useBackdrop = false
                    )
                    .clickable(
                        interactionSource = progressInteraction,
                        indication = null,
                        role = Role.Button,
                        onClickLabel = stringResource(R.string.cam_go_home_cd)
                    ) { onGoHome() }
                    .padding(horizontal = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                val progressFraction =
                    if (totalToday <= 0) 0f else (doneToday.toFloat() / totalToday).coerceIn(0f, 1f)
                Canvas(modifier = Modifier.size(15.dp)) {
                    val stroke = 2.2.dp.toPx()
                    drawCircle(color = colors.borderHighlight, style = Stroke(width = stroke))
                    if (progressFraction > 0f) {
                        drawArc(
                            color = colors.flash,
                            startAngle = -90f,
                            sweepAngle = 360f * progressFraction,
                            useCenter = false,
                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "$doneToday/$totalToday",
                    color = colors.text,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
            }
        }

        val folderColor = Color(activeFolder?.colorHex ?: 0xFFB0AFA7)
        val folderIcon = SnapTaskIcons.folderIconByKey(activeFolder?.iconKey ?: "folder")
        val folderLabel = activeFolder?.let { localizedFolderName(it.name) } ?: stringResource(R.string.folder_generic_name)
        val folderInteraction = remember { MutableInteractionSource() }

        Row(
            modifier = Modifier
                .widthIn(min = 100.dp, max = 148.dp)
                .height(38.dp)
                .liquidGlass(
                    shape = CircleShape,
                    tone = GlassTone.Neutral,
                    interactionSource = folderInteraction,
                    pressedScale = 0.95f,
                    useBackdrop = false
                )
                .clickable(
                    interactionSource = folderInteraction,
                    indication = null,
                    role = Role.Button,
                    onClickLabel = stringResource(R.string.cam_change_folder_cd)
                ) { onCycleFolder() }
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(folderColor)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = folderIcon,
                contentDescription = null,
                tint = colors.text,
                modifier = Modifier.size(13.5.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = folderLabel,
                color = colors.text,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val isFlashSupported =
                cameraState == CameraState.PREVIEWING && hasCameraPermission && cameraController.hasFlashUnit
            val isFlashActive = isFlashSupported && cameraController.flashMode != CameraFlashMode.OFF
            val flashInteraction = remember { MutableInteractionSource() }

            Box(
                modifier = Modifier
                    .size(38.dp)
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
                    modifier = Modifier.size(18.dp)
                )
            }

            val manageFolderInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .liquidGlass(
                        shape = CircleShape,
                        tone = GlassTone.Neutral,
                        interactionSource = manageFolderInteraction,
                        pressedScale = 0.92f,
                        useBackdrop = false
                    )
                    .clickable(
                        interactionSource = manageFolderInteraction,
                        indication = null,
                        role = Role.Button,
                        onClickLabel = stringResource(R.string.picker_manage_folders)
                    ) { onOpenFolders() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = SnapTaskIcons.Folder,
                    contentDescription = stringResource(R.string.picker_manage_folders),
                    tint = colors.text,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
internal fun BoxScope.CameraFlashBadge(
    cameraController: CameraXSessionController
) {
    val haptic = LocalHapticFeedback.current
    if (cameraController.hasFlashUnit && cameraController.flashMode != CameraFlashMode.OFF) {
        val flashBadgeInteraction = remember { MutableInteractionSource() }
        val flashBadgeText = when (cameraController.flashMode) {
            CameraFlashMode.ON -> stringResource(R.string.cam_flash_on)
            CameraFlashMode.AUTO -> stringResource(R.string.cam_flash_auto)
            CameraFlashMode.TORCH -> stringResource(R.string.cam_flash_torch)
            CameraFlashMode.OFF -> ""
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 12.dp)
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
                .padding(horizontal = 13.dp),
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
internal fun BoxScope.CameraCaptionPill(
    title: String,
    onTitleChange: (String) -> Unit
) {
    val colors = MaterialTheme.snapColors
    val focusManager = LocalFocusManager.current
    Box(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 12.dp)
            .liquidGlass(
                shape = RoundedCornerShape(22.dp),
                tone = GlassTone.CameraOverlay,
                useBackdrop = true
            )
            .padding(horizontal = 15.dp, vertical = 12.dp)
    ) {
        if (title.isEmpty()) {
            Text(
                text = stringResource(R.string.cam_task_title_placeholder),
                color = Color(0xD6FFFDF9),
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        BasicTextField(
            value = title,
            onValueChange = { if (it.length <= 120) onTitleChange(it) },
            singleLine = true,
            textStyle = TextStyle(
                color = Color(0xFFFFFDF9),
                fontSize = 14.5.sp,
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

@Composable
internal fun CameraPermissionPrompt(
    onRequestCameraPermission: () -> Unit,
    onOpenGalleryPicker: () -> Unit
) {
    val colors = MaterialTheme.snapColors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(62.dp)
                .liquidGlass(
                    shape = CircleShape,
                    tone = GlassTone.Selected,
                    useBackdrop = false
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = SnapTaskIcons.Camera,
                contentDescription = null,
                tint = colors.flash,
                modifier = Modifier.size(27.dp)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.cam_perm_title),
            color = colors.text,
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.cam_perm_body),
            color = colors.textSecondary,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(22.dp))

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
                ) { onRequestCameraPermission() },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.cam_perm_cta),
                color = colors.onFlash,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        val pickAltInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .fillMaxWidth(0.82f)
                .height(44.dp)
                .liquidGlass(
                    shape = CircleShape,
                    tone = GlassTone.Neutral,
                    interactionSource = pickAltInteraction,
                    pressedScale = 0.95f,
                    useBackdrop = false
                )
                .clickable(
                    interactionSource = pickAltInteraction,
                    indication = null,
                    role = Role.Button
                ) { onOpenGalleryPicker() },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.cam_pick_gallery_cd),
                color = colors.text,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
