package com.snaptask.app.ui.screens.detail

import androidx.compose.foundation.layout.widthIn
import com.snaptask.app.util.FileUtils
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.snaptask.app.data.local.Converters
import com.snaptask.app.data.preferences.CustomFolder
import com.snaptask.app.data.preferences.RepeatCadence
import com.snaptask.app.domain.model.SubTask
import com.snaptask.app.domain.model.Task
import com.snaptask.app.domain.model.TaskPriority
import com.snaptask.app.ui.components.SnapDateHelper
import com.snaptask.app.ui.components.rememberFileExists
import com.snaptask.app.ui.screens.editor.ReminderPickerDialog
import com.snaptask.app.ui.theme.snapColors
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

private fun buildTaskDetailSnapshot(
    baseTask: Task,
    title: String,
    description: String,
    completionCaption: String,
    completed: Boolean,
    completedAt: Long?,
    pinned: Boolean,
    priority: TaskPriority,
    folder: String,
    dueDate: Long?,
    reminderTime: Long?,
    reminderType: String,
    repeat: RepeatCadence,
    subtasks: List<SubTask>
): Task {
    return baseTask.copy(
        title = title.trim().ifBlank { baseTask.title },
        description = description.trim(),
        completionCaption = completionCaption.trim().ifBlank { null },
        isCompleted = completed,
        completedAt = completedAt,
        isPinnedToWidget = pinned,
        priority = priority.name,
        folderName = folder,
        tag = repeat.toTaskTag(),
        dueDate = dueDate,
        reminderTime = reminderTime,
        reminderType = reminderType,
        subTasksJson = Converters.encodeSubTaskList(subtasks)
    )
}

private fun openDueDateTimePicker(
    context: Context,
    currentDueDate: Long?,
    onPicked: (Long) -> Unit
) {
    val baseCal = Calendar.getInstance().apply {
        currentDueDate?.let { timeInMillis = it } ?: run {
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }
    DatePickerDialog(
        context,
        { _, year, month, dayOfMonth ->
            TimePickerDialog(
                context,
                { _, hourOfDay, minute ->
                    val picked = Calendar.getInstance().apply {
                        set(Calendar.YEAR, year)
                        set(Calendar.MONTH, month)
                        set(Calendar.DAY_OF_MONTH, dayOfMonth)
                        set(Calendar.HOUR_OF_DAY, hourOfDay)
                        set(Calendar.MINUTE, minute)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }.timeInMillis
                    onPicked(picked)
                },
                baseCal.get(Calendar.HOUR_OF_DAY),
                baseCal.get(Calendar.MINUTE),
                true
            ).show()
        },
        baseCal.get(Calendar.YEAR),
        baseCal.get(Calendar.MONTH),
        baseCal.get(Calendar.DAY_OF_MONTH)
    ).show()
}

@Composable
fun TaskDetailScreen(
    task: Task,
    folders: List<CustomFolder>,
    repeatCadence: RepeatCadence = RepeatCadence.fromKeyOrTag(task.tag),
    onBack: () -> Unit,
    onSaveTask: (Task, RepeatCadence?) -> Unit,
    onDeleteTask: (Task) -> Unit,
    onOpenAfterCamera: (Task) -> Unit,
    onOpenFolders: () -> Unit,
    onOpenShareCard: (Task) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.snapColors
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    val originalSubtasks = remember(task.id, task.subTasksJson) { task.parsedSubtasks }

    var currentTitle by remember(task.id, task.title) { mutableStateOf(task.title) }
    var currentDescription by remember(task.id, task.description) { mutableStateOf(task.description) }
    var currentCompletionCaption by remember(task.id, task.completionCaption) { mutableStateOf(task.completionCaption ?: "") }
    var currentPriority by remember(task.id, task.priority) { mutableStateOf(task.priorityEnum) }
    var currentFolder by remember(task.id, task.folderName) { mutableStateOf(task.folderName) }
    var currentDueDate by remember(task.id, task.dueDate) { mutableStateOf(task.dueDate) }
    var isCompleted by remember(task.id, task.isCompleted) { mutableStateOf(task.isCompleted) }
    var isPinned by remember(task.id, task.isPinnedToWidget) { mutableStateOf(task.isPinnedToWidget) }
    var reminderTime by remember(task.id, task.reminderTime) { mutableStateOf(task.reminderTime) }
    var reminderType by remember(task.id, task.reminderType) { mutableStateOf(task.reminderType) }
    var currentRepeat by remember(task.id, repeatCadence) { mutableStateOf(repeatCadence) }
    var subtasks by remember(task.id, task.subTasksJson) { mutableStateOf(originalSubtasks) }

    var newSubtaskText by remember { mutableStateOf("") }
    var showMenu by remember { mutableStateOf(false) }
    var showReminderPicker by remember { mutableStateOf(false) }
    var showUnsavedDialog by remember { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var fullscreenShowingAfter by remember { mutableStateOf<Boolean?>(null) }
    var isEditing by rememberSaveable { mutableStateOf(false) }
    var compareMode by rememberSaveable { mutableIntStateOf(0) }
    var isCardFlipped by rememberSaveable { mutableStateOf(false) }
    var splitFraction by rememberSaveable { mutableFloatStateOf(0.52f) }

    val beforeFile = remember(task.beforeImageUri) {
        FileUtils.toLocalFile(task.beforeImageUri)
    }
    val afterFile = remember(task.afterImageUri) {
        FileUtils.toLocalFile(task.afterImageUri)
    }
    val hasBefore = rememberFileExists(task.beforeImageUri)
    val hasAfter = rememberFileExists(task.afterImageUri)

    val matchedFolder = remember(folders, currentFolder) {
        folders.firstOrNull { it.name.equals(currentFolder, ignoreCase = true) }
    }

    val hasUnsavedChanges = remember(
        currentTitle,
        currentDescription,
        currentCompletionCaption,
        currentPriority,
        currentFolder,
        currentDueDate,
        reminderTime,
        reminderType,
        currentRepeat,
        repeatCadence,
        subtasks,
        originalSubtasks,
        newSubtaskText,
        task
    ) {
        currentTitle.trim() != task.title.trim() ||
            currentDescription.trim() != task.description.trim() ||
            currentCompletionCaption.trim() != (task.completionCaption?.trim() ?: "") ||
            currentPriority != task.priorityEnum ||
            currentFolder != task.folderName ||
            currentDueDate != task.dueDate ||
            reminderTime != task.reminderTime ||
            reminderType != task.reminderType ||
            currentRepeat != repeatCadence ||
            subtasks != originalSubtasks ||
            newSubtaskText.isNotBlank()
    }

    val currentSnapshot = buildTaskDetailSnapshot(
        baseTask = task,
        title = currentTitle,
        description = currentDescription,
        completionCaption = currentCompletionCaption,
        completed = isCompleted,
        completedAt = if (isCompleted) (task.completedAt ?: System.currentTimeMillis()) else null,
        pinned = isPinned,
        priority = currentPriority,
        folder = currentFolder,
        dueDate = currentDueDate,
        reminderTime = reminderTime,
        reminderType = reminderType,
        repeat = currentRepeat,
        subtasks = subtasks
    )

    // Bản lưu gồm cả bước đang gõ dở (nếu có). Không đụng tới isCompleted/completedAt của việc đã xong.
    val saveDraftSnapshot: () -> Task = {
        val merged = mergePendingSubtask(subtasks, newSubtaskText)
        if (merged.size != subtasks.size) {
            subtasks = merged
            newSubtaskText = ""
        }
        currentSnapshot.copy(
            isCompleted = task.isCompleted,
            completedAt = task.completedAt,
            subTasksJson = Converters.encodeSubTaskList(merged)
        )
    }
    val openAfterCameraKeepingDraft: () -> Unit = {
        if (hasUnsavedChanges) {
            val draft = saveDraftSnapshot()
            onSaveTask(draft, currentRepeat)
            onOpenAfterCamera(draft)
        } else {
            onOpenAfterCamera(task)
        }
    }

    BackHandler(enabled = hasUnsavedChanges && !showUnsavedDialog && fullscreenShowingAfter == null) {
        showUnsavedDialog = true
    }

    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val dateTimeShortFormat = remember { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()) }
    val subtitleText = remember(isCompleted, task.createdAt, task.completedAt, reminderTime, currentFolder) {
        val createdStr = timeFormat.format(Date(task.createdAt))
        val completedAt = task.completedAt
        val rem = reminderTime
        when {
            isCompleted && completedAt != null -> {
                val doneStr = timeFormat.format(Date(completedAt))
                "Chụp $createdStr · Xong $doneStr · $currentFolder"
            }
            rem != null -> "Nhắc ${dateTimeShortFormat.format(Date(rem))} · $currentFolder"
            else -> "Tạo $createdStr · $currentFolder"
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .align(Alignment.TopCenter)
                .verticalScroll(scrollState)
                .statusBarsPadding()
                .imePadding()
                .padding(bottom = 112.dp)
        ) {
            TaskDetailTopBar(
                isCompleted = isCompleted,
                durationMinutes = SnapDateHelper.durationMinutes(task),
                isPinned = isPinned,
                hasAfter = hasAfter,
                showMenu = showMenu,
                onBack = {
                    if (hasUnsavedChanges) showUnsavedDialog = true else onBack()
                },
                onToggleCompleted = {
                    val nextCompleted = !isCompleted
                    val nextCompletedAt = if (nextCompleted) System.currentTimeMillis() else null
                    isCompleted = nextCompleted
                    onSaveTask(
                        currentSnapshot.copy(
                            isCompleted = nextCompleted,
                            completedAt = nextCompletedAt
                        ),
                        currentRepeat
                    )
                },
                onShowMenuChange = { showMenu = it },
                onTogglePinned = {
                    val nextPinned = !isPinned
                    isPinned = nextPinned
                    onSaveTask(currentSnapshot.copy(isPinnedToWidget = nextPinned), currentRepeat)
                },
                onOpenReminderPicker = { showReminderPicker = true },
                onOpenAfterCamera = openAfterCameraKeepingDraft,
                onOpenShareCard = { onOpenShareCard(if (hasUnsavedChanges) currentSnapshot else task) },
                onRequestDelete = { showDeleteConfirmDialog = true }
            )

            Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp)) {
                TaskDetailTitleAndNote(
                    isEditing = isEditing,
                    isCompleted = isCompleted,
                    currentTitle = currentTitle,
                    subtitleText = subtitleText,
                    currentDescription = currentDescription,
                    currentCompletionCaption = currentCompletionCaption,
                    onTitleChange = { currentTitle = it },
                    onNoteChange = { text ->
                        if (isCompleted) currentCompletionCaption = text else currentDescription = text
                    },
                    mediaSlot = {
                        TaskDetailMediaSection(
                            hasBefore = hasBefore,
                            hasAfter = hasAfter,
                            beforeFile = beforeFile,
                            afterFile = afterFile,
                            compareMode = compareMode,
                            onCompareModeChange = { compareMode = it },
                            splitFraction = splitFraction,
                            onSplitChange = { splitFraction = it },
                            isCardFlipped = isCardFlipped,
                            onToggleFlip = { isCardFlipped = !isCardFlipped },
                            onOpenAfterCamera = openAfterCameraKeepingDraft,
                            onOpenFullscreen = { showAfter -> fullscreenShowingAfter = showAfter }
                        )
                    }
                )

                TaskDetailMetaChipsRow(
                    currentPriority = currentPriority,
                    reminderTime = reminderTime,
                    currentFolder = currentFolder,
                    matchedFolder = matchedFolder,
                    onCyclePriority = {
                        val next = when (currentPriority) {
                            TaskPriority.LOW -> TaskPriority.MEDIUM
                            TaskPriority.MEDIUM -> TaskPriority.HIGH
                            TaskPriority.HIGH -> TaskPriority.LOW
                        }
                        currentPriority = next
                        if (!isEditing) {
                            onSaveTask(currentSnapshot.copy(priority = next.name), currentRepeat)
                        }
                    },
                    onOpenReminderPicker = { showReminderPicker = true },
                    onFolderClick = {
                        if (isEditing && folders.isNotEmpty()) {
                            val curIdx = folders.indexOfFirst { it.name.equals(currentFolder, ignoreCase = true) }
                            currentFolder = folders[(curIdx + 1) % folders.size].name
                        } else {
                            onOpenFolders()
                        }
                    }
                )

                Spacer(modifier = Modifier.height(12.dp))

                TaskDetailScheduleRow(
                    currentDueDate = currentDueDate,
                    isCompleted = isCompleted,
                    currentRepeat = currentRepeat,
                    onOpenDuePicker = {
                        openDueDateTimePicker(context, currentDueDate) { picked ->
                            currentDueDate = picked
                            if (!isEditing) {
                                onSaveTask(currentSnapshot.copy(dueDate = picked), currentRepeat)
                            }
                        }
                    },
                    onClearDueDate = {
                        currentDueDate = null
                        if (!isEditing) {
                            onSaveTask(currentSnapshot.copy(dueDate = null), currentRepeat)
                        }
                    },
                    onCycleRepeat = {
                        val nextRepeat = currentRepeat.next()
                        currentRepeat = nextRepeat
                        if (!isEditing) {
                            onSaveTask(currentSnapshot.copy(tag = nextRepeat.toTaskTag()), nextRepeat)
                        }
                    }
                )

                Spacer(modifier = Modifier.height(16.dp))

                TaskDetailSubtasksCard(
                    subtasks = subtasks,
                    isEditing = isEditing,
                    newSubtaskText = newSubtaskText,
                    onNewSubtaskTextChange = { newSubtaskText = it },
                    onToggleSubtask = { idx ->
                        if (idx in subtasks.indices) {
                            val updated = subtasks.toMutableList()
                            updated[idx] = updated[idx].copy(isDone = !updated[idx].isDone)
                            subtasks = updated
                            if (!isEditing) {
                                onSaveTask(
                                    currentSnapshot.copy(subTasksJson = Converters.encodeSubTaskList(updated)),
                                    currentRepeat
                                )
                            }
                        }
                    },
                    onRemoveSubtask = { idx ->
                        if (idx in subtasks.indices) {
                            subtasks = subtasks.toMutableList().also { it.removeAt(idx) }
                        }
                    },
                    onAddSubtask = {
                        val trimmed = newSubtaskText.trim()
                        if (trimmed.isNotEmpty()) {
                            val updated = subtasks + SubTask(
                                id = UUID.randomUUID().toString(),
                                title = trimmed,
                                isDone = false
                            )
                            subtasks = updated
                            newSubtaskText = ""
                            if (!isEditing) {
                                onSaveTask(
                                    currentSnapshot.copy(subTasksJson = Converters.encodeSubTaskList(updated)),
                                    currentRepeat
                                )
                            }
                        }
                    }
                )
            }
        }

        TaskDetailBottomBar(
            isEditing = isEditing,
            hasAfter = hasAfter,
            onToggleEdit = {
                if (isEditing) {
                    isEditing = false
                    onSaveTask(saveDraftSnapshot(), currentRepeat)
                } else {
                    isEditing = true
                }
            },
            onPrimaryAction = {
                if (!hasAfter) {
                    openAfterCameraKeepingDraft()
                } else {
                    onOpenShareCard(if (hasUnsavedChanges) currentSnapshot else task)
                }
            },
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }

    if (showReminderPicker) {
        ReminderPickerDialog(
            initialReminderTime = reminderTime,
            initialReminderType = reminderType,
            onConfirm = { newTime, newType ->
                reminderTime = newTime
                reminderType = newType
                showReminderPicker = false
                if (!isEditing) {
                    onSaveTask(
                        currentSnapshot.copy(reminderTime = newTime, reminderType = newType),
                        currentRepeat
                    )
                }
            },
            onDismiss = { showReminderPicker = false }
        )
    }

    if (showUnsavedDialog) {
        UnsavedChangesDialog(
            onSave = {
                showUnsavedDialog = false
                isEditing = false
                onSaveTask(saveDraftSnapshot(), currentRepeat)
                onBack()
            },
            onDiscard = {
                showUnsavedDialog = false
                isEditing = false
                onBack()
            },
            onCancel = { showUnsavedDialog = false }
        )
    }

    if (showDeleteConfirmDialog) {
        DeleteTaskConfirmDialog(
            taskTitle = currentTitle.ifBlank { task.title },
            onConfirmDelete = {
                showDeleteConfirmDialog = false
                onDeleteTask(task)
            },
            onCancel = { showDeleteConfirmDialog = false }
        )
    }

    fullscreenShowingAfter?.let { initialAfter ->
        FullscreenPhotoDialog(
            beforeFile = if (hasBefore) beforeFile else null,
            afterFile = if (hasAfter) afterFile else null,
            initialShowingAfter = initialAfter,
            completionCaption = currentCompletionCaption.trim(),
            onDismiss = { fullscreenShowingAfter = null }
        )
    }
}

@Composable
private fun TaskDetailTitleAndNote(
    isEditing: Boolean,
    isCompleted: Boolean,
    currentTitle: String,
    subtitleText: String,
    currentDescription: String,
    currentCompletionCaption: String,
    onTitleChange: (String) -> Unit,
    onNoteChange: (String) -> Unit,
    mediaSlot: @Composable () -> Unit
) {
    val colors = MaterialTheme.snapColors

    if (isEditing) {
        OutlinedTextField(
            value = currentTitle,
            onValueChange = onTitleChange,
            placeholder = {
                Text("Tiêu đề công việc", color = colors.textMuted, fontSize = 16.sp)
            },
            textStyle = TextStyle(
                color = colors.text,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            ),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = colors.text,
                unfocusedTextColor = colors.text,
                focusedContainerColor = colors.elevated,
                unfocusedContainerColor = colors.elevated,
                focusedBorderColor = colors.text,
                unfocusedBorderColor = colors.border
            ),
            modifier = Modifier.fillMaxWidth()
        )
    } else {
        Text(
            text = currentTitle,
            color = colors.text,
            fontSize = 28.sp,
            lineHeight = 34.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.6).sp
        )
    }

    Spacer(modifier = Modifier.height(4.dp))

    Text(
        text = subtitleText,
        color = colors.textSecondary,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium
    )

    Spacer(modifier = Modifier.height(14.dp))

    mediaSlot()

    if (isEditing) {
        OutlinedTextField(
            value = if (isCompleted) currentCompletionCaption else currentDescription,
            onValueChange = onNoteChange,
            placeholder = {
                Text(
                    text = if (isCompleted) "Ghi chú sau khi hoàn thành…" else "Ghi chú chi tiết…",
                    color = colors.textMuted,
                    fontSize = 14.sp
                )
            },
            textStyle = TextStyle(color = colors.text, fontSize = 14.sp),
            maxLines = 3,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = colors.text,
                unfocusedTextColor = colors.text,
                focusedContainerColor = colors.elevated,
                unfocusedContainerColor = colors.elevated,
                focusedBorderColor = colors.text,
                unfocusedBorderColor = colors.border
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(14.dp))
    } else {
        val userNote = currentCompletionCaption.ifBlank { currentDescription }
        if (userNote.isNotBlank()) {
            val displayNote = if (currentCompletionCaption.isNotBlank() &&
                !userNote.startsWith("“") && !userNote.startsWith("\"")
            ) {
                "“$userNote”"
            } else {
                userNote
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.border, RoundedCornerShape(22.dp))
                    .padding(16.dp)
            ) {
                Text(
                    text = displayNote,
                    color = colors.text,
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.Normal
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}
