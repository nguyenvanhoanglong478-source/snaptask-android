package com.snaptask.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.snaptask.app.R
import com.snaptask.app.data.preferences.CustomFolder
import com.snaptask.app.data.preferences.FolderNames
import com.snaptask.app.data.preferences.RepeatCadence
import com.snaptask.app.domain.model.TaskPriority
import com.snaptask.app.ui.theme.SnapTaskIcons
import com.snaptask.app.ui.theme.snapColors

@Composable
fun localizedFolderName(canonicalName: String): String {
    val context = LocalContext.current
    return FolderNames.displayName(canonicalName, context)
}

@Composable
fun TaskFolderPickerDialog(
    folders: List<CustomFolder>,
    selectedFolderName: String,
    onSelectFolder: (CustomFolder) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    onManageFolders: (() -> Unit)? = null
) {
    val colors = MaterialTheme.snapColors
    val displayFolders = remember(folders) {
        folders.ifEmpty {
            listOf(CustomFolder("personal", "Cá nhân", "home", 0xFFCC321B, true))
        }
    }
    val selectedColor = if (colors.isDark) Color(0xFFFFD8CF) else colors.flash

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(colors.bg)
                .border(1.dp, colors.border, RoundedCornerShape(26.dp))
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.picker_folder_title),
                        color = colors.text,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.picker_folder_subtitle),
                        color = colors.textSecondary,
                        fontSize = 12.sp
                    )
                }
                RoundIconButton(
                    icon = SnapTaskIcons.Close,
                    contentDescription = stringResource(R.string.action_cancel),
                    onClick = onDismiss,
                    size = 34.dp,
                    iconSize = 16.dp
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                displayFolders.forEach { folder ->
                    val isSelected = FolderNames.same(folder.name, selectedFolderName)
                    val rowInteraction = remember { MutableInteractionSource() }
                    val labelColor by animateColorAsState(
                        targetValue = if (isSelected) selectedColor else colors.text,
                        animationSpec = tween(150),
                        label = "FolderPickerTxt"
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .semantics { this.selected = isSelected }
                            .liquidGlass(
                                shape = RoundedCornerShape(16.dp),
                                tone = if (isSelected) GlassTone.Selected else GlassTone.Neutral,
                                interactionSource = rowInteraction,
                                pressedScale = 0.96f,
                                useBackdrop = false
                            )
                            .clickable(
                                interactionSource = rowInteraction,
                                indication = null,
                                role = Role.RadioButton
                            ) {
                                onSelectFolder(folder)
                                onDismiss()
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(Color(folder.colorHex))
                        )
                        Icon(
                            imageVector = SnapTaskIcons.folderIconByKey(folder.iconKey),
                            contentDescription = null,
                            tint = if (isSelected) selectedColor else colors.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = localizedFolderName(folder.name),
                            color = labelColor,
                            fontSize = 14.sp,
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (isSelected) {
                            Icon(
                                imageVector = SnapTaskIcons.Check,
                                contentDescription = null,
                                tint = selectedColor,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (onManageFolders != null) {
                    val manageInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .liquidGlass(
                                shape = CircleShape,
                                tone = GlassTone.Neutral,
                                interactionSource = manageInteraction,
                                pressedScale = 0.95f,
                                useBackdrop = false
                            )
                            .clickable(
                                interactionSource = manageInteraction,
                                indication = null,
                                role = Role.Button
                            ) {
                                onDismiss()
                                onManageFolders()
                            }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.picker_manage_folders),
                            color = colors.text,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                val closeInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .liquidGlass(
                            shape = CircleShape,
                            tone = GlassTone.Accent,
                            interactionSource = closeInteraction,
                            pressedScale = 0.95f,
                            useBackdrop = false
                        )
                        .clickable(
                            interactionSource = closeInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = onDismiss
                        )
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        color = colors.onFlash,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun TaskPriorityPickerDialog(
    selectedPriority: TaskPriority,
    onSelectPriority: (TaskPriority) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.snapColors
    val selectedColor = if (colors.isDark) Color(0xFFFFD8CF) else colors.flash

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(colors.bg)
                .border(1.dp, colors.border, RoundedCornerShape(26.dp))
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.picker_priority_title),
                        color = colors.text,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.picker_priority_subtitle),
                        color = colors.textSecondary,
                        fontSize = 12.sp
                    )
                }
                RoundIconButton(
                    icon = SnapTaskIcons.Close,
                    contentDescription = stringResource(R.string.action_cancel),
                    onClick = onDismiss,
                    size = 34.dp,
                    iconSize = 16.dp
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TaskPriority.entries.forEach { priority ->
                    val isSelected = priority == selectedPriority
                    val isHigh = priority == TaskPriority.HIGH
                    val rowInteraction = remember { MutableInteractionSource() }
                    val tone = when {
                        !isSelected -> GlassTone.Neutral
                        isHigh -> GlassTone.Urgent
                        else -> GlassTone.Selected
                    }
                    val accent = when {
                        isHigh -> colors.urgent
                        isSelected -> selectedColor
                        else -> colors.textSecondary
                    }
                    val titleRes = when (priority) {
                        TaskPriority.LOW -> R.string.priority_low_title
                        TaskPriority.MEDIUM -> R.string.priority_medium_title
                        TaskPriority.HIGH -> R.string.priority_high_title
                    }
                    val descRes = when (priority) {
                        TaskPriority.LOW -> R.string.priority_low_desc
                        TaskPriority.MEDIUM -> R.string.priority_medium_desc
                        TaskPriority.HIGH -> R.string.priority_high_desc
                    }
                    val titleColor by animateColorAsState(
                        targetValue = when {
                            isSelected && isHigh -> colors.urgent
                            isSelected -> selectedColor
                            else -> colors.text
                        },
                        animationSpec = tween(150),
                        label = "PriorityPickerTxt"
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 58.dp)
                            .semantics { this.selected = isSelected }
                            .liquidGlass(
                                shape = RoundedCornerShape(16.dp),
                                tone = tone,
                                interactionSource = rowInteraction,
                                pressedScale = 0.96f,
                                useBackdrop = false
                            )
                            .clickable(
                                interactionSource = rowInteraction,
                                indication = null,
                                role = Role.RadioButton
                            ) {
                                onSelectPriority(priority)
                                onDismiss()
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = SnapTaskIcons.FlagPriority,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(titleRes),
                                color = titleColor,
                                fontSize = 14.sp,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Bold
                            )
                            Text(
                                text = stringResource(descRes),
                                color = colors.textSecondary,
                                fontSize = 12.sp,
                                lineHeight = 16.sp
                            )
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = SnapTaskIcons.Check,
                                contentDescription = null,
                                tint = if (isHigh) colors.urgent else selectedColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TaskRepeatPickerDialog(
    selectedRepeat: RepeatCadence,
    onSelectRepeat: (RepeatCadence) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.snapColors
    val selectedColor = if (colors.isDark) Color(0xFFFFD8CF) else colors.flash

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(colors.bg)
                .border(1.dp, colors.border, RoundedCornerShape(26.dp))
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.picker_repeat_title),
                        color = colors.text,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.picker_repeat_subtitle),
                        color = colors.textSecondary,
                        fontSize = 12.sp
                    )
                }
                RoundIconButton(
                    icon = SnapTaskIcons.Close,
                    contentDescription = stringResource(R.string.action_cancel),
                    onClick = onDismiss,
                    size = 34.dp,
                    iconSize = 16.dp
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 390.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RepeatCadence.entries.forEach { cadence ->
                    val isSelected = cadence == selectedRepeat
                    val rowInteraction = remember { MutableInteractionSource() }
                    val tone = if (isSelected) GlassTone.Selected else GlassTone.Neutral
                    val accent = if (isSelected) selectedColor else colors.textSecondary
                    val titleRes = when (cadence) {
                        RepeatCadence.NONE -> R.string.repeat_none_option
                        RepeatCadence.DAILY -> R.string.repeat_daily
                        RepeatCadence.WEEKDAYS -> R.string.repeat_weekdays_badge
                        RepeatCadence.EVERY_3_DAYS -> R.string.repeat_every_3_days_badge
                        RepeatCadence.WEEKLY -> R.string.repeat_weekly
                        RepeatCadence.MONTHLY -> R.string.repeat_monthly
                    }
                    val descRes = when (cadence) {
                        RepeatCadence.NONE -> R.string.repeat_none_desc
                        RepeatCadence.DAILY -> R.string.repeat_daily_desc
                        RepeatCadence.WEEKDAYS -> R.string.repeat_weekdays_desc
                        RepeatCadence.EVERY_3_DAYS -> R.string.repeat_every_3_days_desc
                        RepeatCadence.WEEKLY -> R.string.repeat_weekly_desc
                        RepeatCadence.MONTHLY -> R.string.repeat_monthly_desc
                    }
                    val titleColor by animateColorAsState(
                        targetValue = if (isSelected) selectedColor else colors.text,
                        animationSpec = tween(150),
                        label = "RepeatPickerTxt"
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .semantics { this.selected = isSelected }
                            .liquidGlass(
                                shape = RoundedCornerShape(16.dp),
                                tone = tone,
                                interactionSource = rowInteraction,
                                pressedScale = 0.96f,
                                useBackdrop = false
                            )
                            .clickable(
                                interactionSource = rowInteraction,
                                indication = null,
                                role = Role.RadioButton
                            ) {
                                onSelectRepeat(cadence)
                                onDismiss()
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = SnapTaskIcons.Repeat,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(titleRes),
                                color = titleColor,
                                fontSize = 14.sp,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Bold
                            )
                            Text(
                                text = stringResource(descRes),
                                color = colors.textSecondary,
                                fontSize = 12.sp,
                                lineHeight = 16.sp
                            )
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = SnapTaskIcons.Check,
                                contentDescription = null,
                                tint = selectedColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
