package com.snaptask.app.ui.screens.home.components

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.snaptask.app.R
import com.snaptask.app.data.local.Converters
import com.snaptask.app.data.preferences.CustomFolder
import com.snaptask.app.ui.screens.detail.mergePendingSubtask
import com.snaptask.app.domain.model.SubTask
import com.snaptask.app.domain.model.Task
import com.snaptask.app.domain.model.TaskPriority
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.semantics.Role
import com.snaptask.app.ui.components.GlassTone
import com.snaptask.app.ui.components.RoundIconButton
import com.snaptask.app.ui.components.SnapSwitch
import com.snaptask.app.ui.components.TaskFolderPickerDialog
import com.snaptask.app.ui.components.TaskPriorityPickerDialog
import com.snaptask.app.ui.components.liquidGlass
import com.snaptask.app.ui.components.localizedFolderName
import com.snaptask.app.ui.screens.editor.ReminderPickerDialog
import com.snaptask.app.ui.theme.SnapTaskIcons
import com.snaptask.app.ui.theme.snapColors
import com.snaptask.app.util.DateTimeUtils

private const val FALLBACK_FOLDER_NAME = "Cá nhân"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickNoteBottomSheet(
    onDismissRequest: () -> Unit,
    onSave: (Task) -> Unit,
    folders: List<CustomFolder>
) {
    val colors = MaterialTheme.snapColors
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var title by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    // Danh sách bước lưu dạng JSON để sống sót qua xoay màn hình / thu hồi bộ nhớ.
    var subtasksJson by rememberSaveable { mutableStateOf(Converters.encodeSubTaskList(emptyList())) }
    val subtasks = remember(subtasksJson) { Converters.decodeSubTaskList(subtasksJson) }
    val setSubtasks: (List<SubTask>) -> Unit = { subtasksJson = Converters.encodeSubTaskList(it) }
    var newSubtaskText by rememberSaveable { mutableStateOf("") }

    val folderNames = remember(folders) { folders.map { it.name } }
    val defaultFolderName = remember(folders) {
        (folders.firstOrNull { it.isDefault } ?: folders.firstOrNull())?.name ?: FALLBACK_FOLDER_NAME
    }
    var selectedFolder by rememberSaveable { mutableStateOf(defaultFolderName) }
    var priorityName by rememberSaveable { mutableStateOf(TaskPriority.MEDIUM.name) }
    val priority = TaskPriority.entries.firstOrNull { it.name == priorityName } ?: TaskPriority.MEDIUM
    var isPinned by rememberSaveable { mutableStateOf(true) }

    var reminderTime by rememberSaveable { mutableStateOf<Long?>(null) }
    var reminderType by rememberSaveable { mutableStateOf("NONE") }
    var showReminderDialog by rememberSaveable { mutableStateOf(false) }
    var showFolderPicker by rememberSaveable { mutableStateOf(false) }
    var showPriorityPicker by rememberSaveable { mutableStateOf(false) }

    val defaultFolderOptions = folderNames.ifEmpty { listOf(FALLBACK_FOLDER_NAME) }
    // Thư mục đã chọn luôn hợp lệ: danh sách nạp muộn hoặc thư mục bị xoá/đổi tên thì quay về mặc định.
    val effectiveFolder = if (selectedFolder in defaultFolderOptions) selectedFolder else defaultFolderName
    val matchedFolder = folders.firstOrNull { it.name == effectiveFolder }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = colors.bg,
        contentColor = colors.text,
        tonalElevation = 0.dp,
        scrimColor = Color(0x99000000),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 10.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .background(colors.borderHighlight, CircleShape)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp)
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
        ) {
            // Header Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .background(colors.flash, RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = SnapTaskIcons.EditPen,
                            contentDescription = null,
                            tint = colors.onFlash,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.qnote_title),
                        color = colors.text,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                RoundIconButton(
                    icon = SnapTaskIcons.Close,
                    contentDescription = stringResource(R.string.action_close),
                    onClick = onDismissRequest,
                    size = 34.dp,
                    iconSize = 16.dp
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Task Title Input
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                placeholder = {
                    Text(stringResource(R.string.qnote_title_placeholder), color = colors.textMuted, fontSize = 16.sp)
                },
                modifier = Modifier.fillMaxWidth(),
                textStyle = androidx.compose.ui.text.TextStyle(
                    color = colors.text,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = colors.text,
                    unfocusedTextColor = colors.text,
                    focusedContainerColor = colors.surface,
                    unfocusedContainerColor = colors.surface,
                    focusedBorderColor = colors.flash,
                    unfocusedBorderColor = colors.border
                ),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Description / Note Input
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                placeholder = {
                    Text(stringResource(R.string.qnote_desc_placeholder), color = colors.textMuted, fontSize = 13.sp)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(88.dp),
                textStyle = androidx.compose.ui.text.TextStyle(
                    color = colors.textSecondary,
                    fontSize = 13.sp
                ),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = colors.text,
                    unfocusedTextColor = colors.text,
                    focusedContainerColor = colors.surface,
                    unfocusedContainerColor = colors.surface,
                    focusedBorderColor = colors.flash,
                    unfocusedBorderColor = colors.border
                ),
                maxLines = 3
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Checklist / Sub-tasks Section
            Text(
                text = stringResource(R.string.qnote_checklist_label),
                color = colors.textSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(6.dp))

            // Subtasks list
            subtasks.forEachIndexed { index, subtask ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surface)
                        .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (subtask.isDone) SnapTaskIcons.Check else SnapTaskIcons.CircleOutline,
                        contentDescription = null,
                        tint = if (subtask.isDone) colors.done else colors.textMuted,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable {
                                setSubtasks(subtasks.toMutableList().also {
                                    it[index] = subtask.copy(isDone = !subtask.isDone)
                                })
                            }
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = subtask.title,
                        color = if (subtask.isDone) colors.textMuted else colors.text,
                        fontSize = 13.sp,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            setSubtasks(subtasks.toMutableList().also { it.removeAt(index) })
                        },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            SnapTaskIcons.Trash,
                            contentDescription = stringResource(R.string.action_delete),
                            tint = colors.textMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Add Subtask Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newSubtaskText,
                    onValueChange = { newSubtaskText = it },
                    placeholder = { Text(stringResource(R.string.qnote_add_step_placeholder), color = colors.textMuted, fontSize = 12.sp) },
                    modifier = Modifier.weight(1f),
                    textStyle = androidx.compose.ui.text.TextStyle(color = colors.text, fontSize = 13.sp),
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = colors.text,
                        unfocusedTextColor = colors.text,
                        focusedContainerColor = colors.surface,
                        unfocusedContainerColor = colors.surface,
                        focusedBorderColor = colors.flash,
                        unfocusedBorderColor = colors.border
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (newSubtaskText.isNotBlank()) {
                                setSubtasks(mergePendingSubtask(subtasks, newSubtaskText))
                                newSubtaskText = ""
                            }
                        }
                    ),
                    singleLine = true
                )
                Spacer(modifier = Modifier.width(8.dp))
                val addSubInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .liquidGlass(
                            shape = RoundedCornerShape(12.dp),
                            tone = GlassTone.Accent,
                            interactionSource = addSubInteraction,
                            pressedScale = 0.92f,
                            useBackdrop = false
                        )
                        .clickable(
                            interactionSource = addSubInteraction,
                            indication = null,
                            role = Role.Button
                        ) {
                            if (newSubtaskText.isNotBlank()) {
                                setSubtasks(mergePendingSubtask(subtasks, newSubtaskText))
                                newSubtaskText = ""
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(SnapTaskIcons.Plus, contentDescription = stringResource(R.string.action_add), tint = colors.onFlash, modifier = Modifier.size(18.dp))
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Folder & Priority Popup Selectors
            val selectedChipTint = if (colors.isDark) Color(0xFFFFD8CF) else colors.flash
            val folderDotColor = Color(matchedFolder?.colorHex ?: 0xFFCC321B)
            val folderIcon = SnapTaskIcons.folderIconByKey(matchedFolder?.iconKey ?: "folder")
            val isHighPrio = priority == TaskPriority.HIGH
            val priorityTitleRes = when (priority) {
                TaskPriority.LOW -> R.string.priority_low_title
                TaskPriority.MEDIUM -> R.string.priority_medium_title
                TaskPriority.HIGH -> R.string.priority_high_title
            }
            val folderPickerInteraction = remember { MutableInteractionSource() }
            val priorityPickerInteraction = remember { MutableInteractionSource() }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 54.dp)
                        .liquidGlass(
                            shape = RoundedCornerShape(16.dp),
                            tone = GlassTone.Neutral,
                            interactionSource = folderPickerInteraction,
                            pressedScale = 0.96f,
                            useBackdrop = false
                        )
                        .clickable(
                            interactionSource = folderPickerInteraction,
                            indication = null,
                            role = Role.Button
                        ) { showFolderPicker = true }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = stringResource(R.string.picker_field_folder),
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(folderDotColor)
                        )
                        Icon(
                            imageVector = folderIcon,
                            contentDescription = null,
                            tint = colors.text,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = localizedFolderName(effectiveFolder),
                            color = colors.text,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = SnapTaskIcons.ChevronRight,
                            contentDescription = null,
                            tint = colors.textMuted,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 54.dp)
                        .liquidGlass(
                            shape = RoundedCornerShape(16.dp),
                            tone = if (isHighPrio) GlassTone.Urgent else GlassTone.Neutral,
                            interactionSource = priorityPickerInteraction,
                            pressedScale = 0.96f,
                            useBackdrop = false
                        )
                        .clickable(
                            interactionSource = priorityPickerInteraction,
                            indication = null,
                            role = Role.Button
                        ) { showPriorityPicker = true }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = stringResource(R.string.picker_field_priority),
                        color = if (isHighPrio) colors.urgent else colors.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = SnapTaskIcons.FlagPriority,
                            contentDescription = null,
                            tint = if (isHighPrio) colors.urgent else colors.text,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = stringResource(priorityTitleRes),
                            color = if (isHighPrio) colors.urgent else colors.text,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = SnapTaskIcons.ChevronRight,
                            contentDescription = null,
                            tint = if (isHighPrio) colors.urgent else colors.textMuted,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Reminder & Widget Options
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Reminder Trigger Chip
                val remChipInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .liquidGlass(
                            shape = CircleShape,
                            tone = if (reminderTime != null) GlassTone.Selected else GlassTone.Neutral,
                            interactionSource = remChipInteraction,
                            pressedScale = 0.95f,
                            useBackdrop = false
                        )
                        .clickable(
                            interactionSource = remChipInteraction,
                            indication = null,
                            role = Role.Button
                        ) { showReminderDialog = true }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (reminderType == "ALARM") SnapTaskIcons.AlarmClock else SnapTaskIcons.Bell,
                            contentDescription = null,
                            tint = if (reminderTime != null) selectedChipTint else colors.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = reminderTime?.let { DateTimeUtils.formatDateTime(it) }
                                ?: stringResource(R.string.qnote_remind_unset),
                            color = if (reminderTime != null) selectedChipTint else colors.text,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Pin To Widget Switch
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = SnapTaskIcons.Pin,
                        contentDescription = null,
                        tint = if (isPinned) colors.text else colors.textMuted,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.qnote_pin_widget),
                        color = if (isPinned) colors.text else colors.textMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    SnapSwitch(
                        checked = isPinned,
                        onCheckedChange = { isPinned = it },
                        contentDescription = stringResource(R.string.qnote_pin_widget)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Submit Button
            val submitInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .liquidGlass(
                        shape = RoundedCornerShape(16.dp),
                        tone = GlassTone.Accent,
                        interactionSource = submitInteraction,
                        pressedScale = 0.96f,
                        useBackdrop = false
                    )
                    .clickable(
                        interactionSource = submitInteraction,
                        indication = null,
                        role = Role.Button
                    ) {
                        if (title.isBlank()) {
                            Toast.makeText(
                                context,
                                context.getString(R.string.qnote_empty_title_toast),
                                Toast.LENGTH_SHORT
                            ).show()
                            return@clickable
                        }
                        val newTask = Task(
                            title = title.trim(),
                            description = description.trim(),
                            beforeImageUri = "",
                            isCompleted = false,
                            isPinnedToWidget = isPinned,
                            isFavorite = false,
                            folderName = effectiveFolder,
                            priority = priority.name,
                            subTasksJson = Converters.encodeSubTaskList(
                                mergePendingSubtask(subtasks, newSubtaskText)
                            ),
                            reminderTime = reminderTime,
                            reminderType = reminderType
                        )
                        onSave(newTask)
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.qnote_save_button),
                    color = colors.onFlash,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(28.dp))
        }
    }

    if (showReminderDialog) {
        ReminderPickerDialog(
            initialReminderTime = reminderTime,
            initialReminderType = reminderType,
            onConfirm = { time, type ->
                reminderTime = time
                reminderType = type
                showReminderDialog = false
            },
            onDismiss = {
                showReminderDialog = false
            }
        )
    }

    if (showFolderPicker) {
        TaskFolderPickerDialog(
            folders = folders,
            selectedFolderName = effectiveFolder,
            onSelectFolder = { chosen -> selectedFolder = chosen.name },
            onDismiss = { showFolderPicker = false }
        )
    }

    if (showPriorityPicker) {
        TaskPriorityPickerDialog(
            selectedPriority = priority,
            onSelectPriority = { chosen -> priorityName = chosen.name },
            onDismiss = { showPriorityPicker = false }
        )
    }
}
