package com.snaptask.app.ui.screens.camera

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.snaptask.app.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.snaptask.app.ui.components.GlassTone
import com.snaptask.app.ui.components.liquidGlass
import com.snaptask.app.ui.theme.SnapTaskIcons
import com.snaptask.app.ui.theme.snapColors
import java.io.File

@Composable
internal fun CameraCreatorShutterRow(
    cameraController: CameraXSessionController,
    hasCameraPermission: Boolean,
    isBusy: Boolean,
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
                        onClickLabel = stringResource(R.string.cam_pick_gallery_cd)
                    ) { onOpenGalleryPicker() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = SnapTaskIcons.Gallery,
                    contentDescription = stringResource(R.string.cam_pick_gallery_cd),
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
                    onClickLabel = stringResource(R.string.cam_snap_task_cd)
                ) {
                    cameraController.capturePhoto(
                        filePrefix = "raw_",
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
                        onClickLabel = stringResource(R.string.cam_flip_front_back_cd)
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
internal fun CameraCreatorBottomPills(
    openCount: Int,
    pendingThumbFiles: List<File>,
    onGoHome: () -> Unit,
    onOpenQuickNote: () -> Unit
) {
    val colors = MaterialTheme.snapColors
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val homePillInteraction = remember { MutableInteractionSource() }
        Row(
            modifier = Modifier
                .weight(1f)
                .height(46.dp)
                .liquidGlass(
                    shape = CircleShape,
                    tone = GlassTone.Neutral,
                    interactionSource = homePillInteraction,
                    pressedScale = 0.95f,
                    useBackdrop = false
                )
                .clickable(
                    interactionSource = homePillInteraction,
                    indication = null,
                    role = Role.Button
                ) { onGoHome() }
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (pendingThumbFiles.isNotEmpty()) {
                val stackWidth = (24 + (pendingThumbFiles.size - 1) * 13).dp
                Box(
                    modifier = Modifier
                        .width(stackWidth)
                        .height(24.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    pendingThumbFiles.forEachIndexed { idx, file ->
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(file)
                                .size(100)
                                .crossfade(true)
                                .build(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .offset(x = (idx * 13).dp)
                                .size(24.dp)
                                .clip(CircleShape)
                                .border(1.5.dp, colors.surface, CircleShape)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(7.dp))
            } else {
                Icon(
                    imageVector = SnapTaskIcons.Today,
                    contentDescription = null,
                    tint = colors.text,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }

            Text(
                text = stringResource(R.string.cam_my_tasks, openCount),
                color = colors.text,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        val notePillInteraction = remember { MutableInteractionSource() }
        Row(
            modifier = Modifier
                .weight(1f)
                .height(46.dp)
                .liquidGlass(
                    shape = CircleShape,
                    tone = GlassTone.Neutral,
                    interactionSource = notePillInteraction,
                    pressedScale = 0.95f,
                    useBackdrop = false
                )
                .clickable(
                    interactionSource = notePillInteraction,
                    indication = null,
                    role = Role.Button
                ) { onOpenQuickNote() }
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = SnapTaskIcons.TextAa,
                contentDescription = null,
                tint = colors.text,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.qnote_title),
                color = colors.text,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
