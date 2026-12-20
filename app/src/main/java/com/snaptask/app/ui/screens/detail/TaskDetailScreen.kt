package com.snaptask.app.ui.screens.detail

import androidx.compose.foundation.layout.widthIn
import com.snaptask.app.util.FileUtils
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.snaptask.app.R
import com.snaptask.app.ui.components.localizedFolderName
import com.snaptask.app.data.local.Converters
import com.snaptask.app.data.preferences.CustomFolder
import com.snaptask.app.data.preferences.RepeatCadence
import com.snaptask.app.domain.model.SubTask
import com.snaptask.app.domain.model.Task
import com.snaptask.app.domain.model.TaskPriority
import com.snaptask.app.ui.components.SnapDateHelper
import com.snaptask.app.ui.components.TaskFolderPickerDialog
import com.snaptask.app.ui.components.TaskPriorityPickerDialog
import com.snaptask.app.ui.components.TaskRepeatPickerDialog
import com.snaptask.app.ui.components.rememberFileExists
import com.snaptask.app.ui.screens.editor.ReminderPickerDialog
import com.snaptask.app.ui.theme.snapColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@Composable
fun TaskDetailScreen(
    task: Task,
    folders: List<CustomFolder>,
    onBack: () -> Unit,
    onSaveTask: (Task, RepeatCadence?) -> Unit,
    onDeleteTask: (Task) -> Unit,
    onOpenAfterCamera: (Task) -> Unit,
    onOpenFolders: () -> Unit,
    onOpenShareCard: (Task) -> Unit,
    modifier: Modifier = Modifier,
    repeatCadence: RepeatCadence = RepeatCadence.fromKeyOrTag(task.tag),
    onOpenBeforeCamera: (Task) -> Unit = {}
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
    var showReminderPicker by rememberSaveable { mutableStateOf(false) }
    var showUnsavedDialog by rememberSaveable { mutableStateOf(false) }
    var showDeleteConfirmDialog by rememberSaveable { mutableStateOf(false) }
    var showFolderPicker by rememberSaveable { mutableStateOf(false) }
    var showPriorityPicker by rememberSaveable { mutableStateOf(false) }
    var showRepeatPicker by rememberSaveable { mutableStateOf(false) }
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
    val navigateCameraKeepingDraft: ((Task) -> Unit) -> Unit = { navigate ->
        if (hasUnsavedChanges) {
            val draft = saveDraftSnapshot()
            onSaveTask(draft, currentRepeat)
            navigate(draft)
        } else {
            navigate(task)
        }
    }
    val openAfterCameraKeepingDraft: () -> Unit = { navigateCameraKeepingDraft(onOpenAfterCamera) }
    val openBeforeCameraKeepingDraft: () -> Unit = { navigateCameraKeepingDraft(onOpenBeforeCamera) }

    BackHandler(enabled = hasUnsavedChanges && !showUnsavedDialog && fullscreenShowingAfter == null) {
        showUnsavedDialog = true
    }

    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val dateTimeShortFormat = remember { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()) }
    val createdStr = remember(task.createdAt) { timeFormat.format(Date(task.createdAt)) }
    val folderDisplay = localizedFolderName(currentFolder)
    val completedAtVal = task.completedAt
    val remVal = reminderTime
    val subtitleText = when {
        isCompleted && completedAtVal != null -> stringResource(
            R.string.detail_meta_completed,
            createdStr,
            timeFormat.format(Date(completedAtVal)),
            folderDisplay
        )
        remVal != null -> stringResource(
            R.string.detail_meta_reminder,
            dateTimeShortFormat.format(Date(remVal)),
            folderDisplay
        )
        else -> stringResource(
            R.string.detail_meta_created,
            createdStr,
            folderDisplay
        )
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
                hasBefore = hasBefore,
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
                onOpenBeforeCamera = openBeforeCameraKeepingDraft,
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
                            onOpenBeforeCamera = openBeforeCameraKeepingDraft,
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
                    onCyclePriority = { showPriorityPicker = true },
                    onOpenReminderPicker = { showReminderPicker = true },
                    onFolderClick = {
                        if (folders.isEmpty()) {
                            onOpenFolders()
                        } else {
                            showFolderPicker = true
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
                        showRepeatPicker = true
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

    if (showFolderPicker) {
        TaskFolderPickerDialog(
            folders = folders,
            selectedFolderName = currentFolder,
            onSelectFolder = { chosen ->
                currentFolder = chosen.name
                if (!isEditing) {
                    onSaveTask(currentSnapshot.copy(folderName = chosen.name), currentRepeat)
                }
            },
            onManageFolders = {
                showFolderPicker = false
                onOpenFolders()
            },
            onDismiss = { showFolderPicker = false }
        )
    }

    if (showPriorityPicker) {
        TaskPriorityPickerDialog(
            selectedPriority = currentPriority,
            onSelectPriority = { chosen ->
                currentPriority = chosen
                if (!isEditing) {
                    onSaveTask(currentSnapshot.copy(priority = chosen.name), currentRepeat)
                }
            },
            onDismiss = { showPriorityPicker = false }
        )
    }

    if (showRepeatPicker) {
        TaskRepeatPickerDialog(
            selectedRepeat = currentRepeat,
            onSelectRepeat = { chosen ->
                currentRepeat = chosen
                if (!isEditing) {
                    onSaveTask(currentSnapshot.copy(tag = chosen.toTaskTag()), chosen)
                }
            },
            onDismiss = { showRepeatPicker = false }
        )
    }
}
