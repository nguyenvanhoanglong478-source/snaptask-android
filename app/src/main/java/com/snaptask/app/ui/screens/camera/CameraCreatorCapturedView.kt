package com.snaptask.app.ui.screens.camera

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.snaptask.app.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.snaptask.app.data.preferences.RepeatCadence
import com.snaptask.app.domain.model.TaskPriority
import com.snaptask.app.ui.components.GlassTone
import com.snaptask.app.ui.components.liquidGlass
import com.snaptask.app.ui.theme.SnapTaskIcons
import com.snaptask.app.ui.theme.snapColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Captured-photo (CAPTURED state) blocks of CameraCreatorScreen.

@Composable
internal fun BoxScope.CameraCapturedBadge(
    isFromGallery: Boolean
) {
    Box(
        modifier = Modifier
            .align(Alignment.TopStart)
            .padding(14.dp)
            .height(28.dp)
            .liquidGlass(shape = CircleShape, tone = GlassTone.CameraOverlay, useBackdrop = true)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = stringResource(if (isFromGallery) R.string.cam_gallery_tag else R.string.cam_before_tag),
            color = Color(0xFFFFFDF9),
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.4.sp
        )
    }
}

@Composable
internal fun CameraCreatorMetadataChips(
    reminderTime: Long?,
    selectedPriority: TaskPriority,
    repeatCadence: RepeatCadence,
    selectedChipTextColor: Color,
    onOpenReminderPicker: () -> Unit,
    onCyclePriority: () -> Unit,
    onCycleRepeat: () -> Unit
) {
    val colors = MaterialTheme.snapColors
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val hasReminder = reminderTime != null
        val remLabel = reminderTime?.let {
            SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(it))
        } ?: stringResource(R.string.cam_remind_unset)
        val remInteraction = remember { MutableInteractionSource() }

        Row(
            modifier = Modifier
                .weight(1f)
                .height(40.dp)
                .liquidGlass(
                    shape = CircleShape,
                    tone = if (hasReminder) GlassTone.Selected else GlassTone.Neutral,
                    interactionSource = remInteraction,
                    pressedScale = 0.95f,
                    useBackdrop = false
                )
                .clickable(
                    interactionSource = remInteraction,
                    indication = null,
                    role = Role.Button
                ) { onOpenReminderPicker() }
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = SnapTaskIcons.Clock,
                contentDescription = null,
                tint = if (hasReminder) selectedChipTextColor else colors.text,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = remLabel,
                color = if (hasReminder) selectedChipTextColor else colors.text,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        val isHighPrio = selectedPriority == TaskPriority.HIGH
        val prioText = stringResource(selectedPriority.labelRes)
        val prioInteraction = remember { MutableInteractionSource() }

        Row(
            modifier = Modifier
                .weight(1f)
                .height(40.dp)
                .liquidGlass(
                    shape = CircleShape,
                    tone = if (isHighPrio) GlassTone.Urgent else GlassTone.Neutral,
                    interactionSource = prioInteraction,
                    pressedScale = 0.95f,
                    useBackdrop = false
                )
                .clickable(
                    interactionSource = prioInteraction,
                    indication = null,
                    role = Role.Button
                ) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCyclePriority()
                }
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = SnapTaskIcons.FlagPriority,
                contentDescription = null,
                tint = if (isHighPrio) colors.urgent else colors.text,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = prioText,
                color = if (isHighPrio) colors.urgent else colors.text,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }

        val hasRepeat = repeatCadence != RepeatCadence.NONE
        val repInteraction = remember { MutableInteractionSource() }

        Row(
            modifier = Modifier
                .weight(1f)
                .height(40.dp)
                .liquidGlass(
                    shape = CircleShape,
                    tone = if (hasRepeat) GlassTone.Selected else GlassTone.Neutral,
                    interactionSource = repInteraction,
                    pressedScale = 0.95f,
                    useBackdrop = false
                )
                .clickable(
                    interactionSource = repInteraction,
                    indication = null,
                    role = Role.Button
                ) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCycleRepeat()
                }
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = SnapTaskIcons.Repeat,
                contentDescription = null,
                tint = if (hasRepeat) selectedChipTextColor else colors.text,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = stringResource(repeatCadence.chipLabelRes),
                color = if (hasRepeat) selectedChipTextColor else colors.text,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun CameraCreatorCapturedActions(
    isBusy: Boolean,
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
                    onClickLabel = stringResource(R.string.cam_retake_cd)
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
                text = stringResource(R.string.cam_save_task),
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
