package com.snaptask.app.ui.screens.board

import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.snaptask.app.R
import com.snaptask.app.ui.components.localizedFolderName

import com.snaptask.app.util.FileUtils
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.snaptask.app.data.preferences.CustomFolder
import com.snaptask.app.data.preferences.FolderPreferencesRepository
import com.snaptask.app.domain.model.Task
import com.snaptask.app.domain.model.TaskPriority
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.snaptask.app.ui.components.GlassTone
import com.snaptask.app.ui.components.LocalBackdropInvalidator
import com.snaptask.app.ui.components.SnapCheckbox
import com.snaptask.app.ui.components.rememberFileExists
import com.snaptask.app.ui.components.liquidGlass
import com.snaptask.app.ui.components.pressScale
import com.snaptask.app.ui.components.SnapDateHelper
import com.snaptask.app.ui.components.SnapMotion
import com.snaptask.app.ui.components.SnapSegmentedControl
import com.snaptask.app.ui.components.rememberLifecycleTickerMillis
import com.snaptask.app.ui.theme.SnapTaskIcons
import com.snaptask.app.ui.theme.snapColors
import com.snaptask.app.util.DateTimeUtils
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class KanbanColumnData(
    val key: String,
    val title: String,
    val dotColor: Color,
    val iconKey: String? = null,
    val tasks: List<Task>
)

@Composable
fun BoardScreen(
    tasks: List<Task>,
    isLoading: Boolean,
    folders: List<CustomFolder>,
    onTaskClick: (Task) -> Unit,
    onToggleTaskStatus: (Task) -> Unit,
    onOpenCamera: () -> Unit,
    onOpenFolders: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.snapColors
    val nowMillis = rememberLifecycleTickerMillis(intervalMs = 30_000L)
    var groupMode by rememberSaveable { mutableIntStateOf(0) }
    val rowListState = rememberLazyListState()
    val backdropInvalidator = LocalBackdropInvalidator.current
    LaunchedEffect(rowListState, backdropInvalidator) {
        val invalidate = backdropInvalidator ?: return@LaunchedEffect
        snapshotFlow {
            rowListState.firstVisibleItemIndex to rowListState.firstVisibleItemScrollOffset
        }.collect {
            invalidate()
        }
    }

    val columns = remember(groupMode, tasks, folders, nowMillis, colors.hm4, colors.urgent, colors.textMuted) {
        if (groupMode == 0) {
            val openGeneral = tasks.filter {
                !it.isCompleted &&
                    it.reminderTime == null &&
                    (it.dueDate == null || it.dueDate <= 0L) &&
                    !it.isPinnedToWidget
            }.sortedByDescending { it.createdAt }
            val openScheduled = tasks.filter {
                !it.isCompleted &&
                    (it.reminderTime != null || (it.dueDate != null && it.dueDate > 0L) || it.isPinnedToWidget)
            }.sortedBy { it.dueDate?.takeIf { d -> d > 0L } ?: it.reminderTime ?: it.createdAt }
            val doneList = tasks.filter { it.isCompleted }
                .sortedByDescending { it.completedAt ?: it.createdAt }
            val hasOverdue = openScheduled.any {
                (it.reminderTime != null && it.reminderTime < nowMillis) ||
                    DateTimeUtils.isOverdue(it.dueDate?.takeIf { d -> d > 0L }, it.isCompleted, nowMillis)
            }

            listOf(
                KanbanColumnData(
                    key = "status_todo",
                    title = "",
                    dotColor = colors.textMuted,
                    tasks = openGeneral
                ),
                KanbanColumnData(
                    key = "status_focus",
                    title = "",
                    dotColor = if (hasOverdue) colors.urgent else colors.hm4,
                    tasks = openScheduled
                ),
                KanbanColumnData(
                    key = "status_done",
                    title = "",
                    dotColor = colors.hm4,
                    tasks = doneList
                )
            )
        } else {
            val knownNames = folders.map { it.name.lowercase(Locale.getDefault()) }.toSet()
            val folderColumns = folders.map { folder ->
                val list = tasks.filter { it.folderName.equals(folder.name, ignoreCase = true) }
                    .sortedWith(compareBy<Task> { it.isCompleted }.thenByDescending { it.createdAt })
                KanbanColumnData(
                    key = "folder_${folder.id}",
                    title = folder.name,
                    dotColor = Color(folder.colorHex),
                    iconKey = folder.iconKey,
                    tasks = list
                )
            }
            val unassigned = tasks.filter { it.folderName.lowercase(Locale.getDefault()) !in knownNames }
            if (unassigned.isNotEmpty()) {
                folderColumns + KanbanColumnData(
                    key = "folder_unassigned",
                    title = FolderPreferencesRepository.UNASSIGNED_FOLDER_NAME,
                    dotColor = colors.textMuted,
                    tasks = unassigned
                )
            } else {
                folderColumns
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.dock_board_short),
                    color = colors.text,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.8).sp
                )

                val folderBtnInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .width(124.dp)
                        .height(38.dp)
                        .liquidGlass(
                            shape = CircleShape,
                            tone = GlassTone.Neutral,
                            interactionSource = folderBtnInteraction,
                            pressedScale = 0.94f,
                            useBackdrop = false
                        )
                        .clickable(
                            interactionSource = folderBtnInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = onOpenFolders
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = SnapTaskIcons.Folder,
                            contentDescription = null,
                            tint = colors.text,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.dock_folders),
                            color = colors.text,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            SnapSegmentedControl(
                options = listOf(
                    stringResource(R.string.board_seg_status),
                    stringResource(R.string.board_seg_folder)
                ),
                selectedIndex = groupMode,
                onSelect = { groupMode = it },
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
            )

            AnimatedContent(
                targetState = Pair(groupMode, columns),
                transitionSpec = {
                    SnapMotion.directionalOptionTransition(initialState.first, targetState.first)
                },
                contentKey = { it.first },
                label = "BoardGroupMode",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { (targetGroupMode, targetColumns) ->
                LazyRow(
                    state = rowListState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 112.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(targetColumns, key = { it.key }) { column ->
                        BoardKanbanColumn(
                            column = column,
                            isLoading = isLoading,
                            nowMillis = nowMillis,
                            onTaskClick = onTaskClick,
                            onToggleTaskStatus = onToggleTaskStatus,
                            onOpenCamera = onOpenCamera
                        )
                    }

                    if (targetGroupMode == 1) {
                        item(key = "manage_folders_column") {
                            val dashColor = colors.borderHighlight
                            val addFolderColInteraction = remember { MutableInteractionSource() }
                            Box(
                                modifier = Modifier
                                    .width(220.dp)
                                    .height(180.dp)
                                    .liquidGlass(
                                        shape = RoundedCornerShape(26.dp),
                                        tone = GlassTone.Neutral,
                                        interactionSource = addFolderColInteraction,
                                        pressedScale = 0.96f,
                                        useBackdrop = false
                                    )
                                    .clickable(
                                        interactionSource = addFolderColInteraction,
                                        indication = null,
                                        role = Role.Button,
                                        onClick = onOpenFolders
                                    )
                                    .padding(2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    drawRoundRect(
                                        color = dashColor,
                                        cornerRadius = CornerRadius(26.dp.toPx(), 26.dp.toPx()),
                                        style = Stroke(
                                            width = 1.5.dp.toPx(),
                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 12f), 0f)
                                        )
                                    )
                                }
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(16.dp)
                                ) {
                                    Icon(
                                        imageVector = SnapTaskIcons.Plus,
                                        contentDescription = null,
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.board_manage_folders_cta),
                                        color = colors.textSecondary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BoardKanbanColumn(
    column: KanbanColumnData,
    isLoading: Boolean,
    nowMillis: Long,
    onTaskClick: (Task) -> Unit,
    onToggleTaskStatus: (Task) -> Unit,
    onOpenCamera: () -> Unit
) {
    val colors = MaterialTheme.snapColors

    Column(
        modifier = Modifier
            .width(276.dp)
            .fillMaxHeight()
            .clip(RoundedCornerShape(28.dp))
            .background(colors.surface)
            .border(1.dp, colors.border, RoundedCornerShape(28.dp))
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(column.dotColor)
                )
                if (column.iconKey != null) {
                    Icon(
                        imageVector = SnapTaskIcons.folderIconByKey(column.iconKey),
                        contentDescription = null,
                        tint = colors.text,
                        modifier = Modifier.size(16.dp)
                    )
                }
                val displayTitle = when (column.key) {
                    "status_todo" -> stringResource(R.string.board_col_todo)
                    "status_focus" -> stringResource(R.string.board_col_focus)
                    "status_done" -> stringResource(R.string.board_col_done)
                    "folder_unassigned" -> localizedFolderName(FolderPreferencesRepository.UNASSIGNED_FOLDER_NAME)
                    else -> localizedFolderName(column.title)
                }
                Text(
                    text = displayTitle,
                    color = colors.text,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box(
                modifier = Modifier
                    .height(26.dp)
                    .clip(CircleShape)
                    .background(colors.elevated)
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = column.tasks.size.toString(),
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (isLoading) {
                item(key = "col_loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(colors.elevated)
                            .padding(18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.board_loading),
                            color = colors.textMuted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            } else if (column.tasks.isEmpty()) {
                item(key = "col_empty") {
                    val emptyText = when (column.key) {
                        "status_todo" -> stringResource(R.string.board_empty_todo)
                        "status_focus" -> stringResource(R.string.board_empty_focus)
                        "status_done" -> stringResource(R.string.board_empty_done)
                        else -> stringResource(R.string.board_empty_folder)
                    }
                    val emptyIcon = when (column.key) {
                        "status_focus" -> SnapTaskIcons.Clock
                        "status_done" -> SnapTaskIcons.Check
                        else -> SnapTaskIcons.Today
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(colors.elevated)
                            .border(1.dp, colors.border, RoundedCornerShape(18.dp))
                            .padding(horizontal = 18.dp, vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = emptyIcon,
                            contentDescription = null,
                            tint = colors.textMuted,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = emptyText,
                            color = colors.textMuted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                items(column.tasks, key = { it.id }) { task ->
                    BoardTaskCard(
                        task = task,
                        nowMillis = nowMillis,
                        onClick = { onTaskClick(task) },
                        onToggleStatus = { onToggleTaskStatus(task) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        val addTaskInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .liquidGlass(
                    shape = RoundedCornerShape(14.dp),
                    tone = GlassTone.Neutral,
                    interactionSource = addTaskInteraction,
                    pressedScale = 0.95f,
                    useBackdrop = false
                )
                .clickable(
                    interactionSource = addTaskInteraction,
                    indication = null,
                    role = Role.Button,
                    onClick = onOpenCamera
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.board_snap_more),
                color = colors.text,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun BoardTaskCard(
    task: Task,
    nowMillis: Long,
    onClick: () -> Unit,
    onToggleStatus: () -> Unit
) {
    val colors = MaterialTheme.snapColors
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val beforeFile = remember(task.beforeImageUri) {
        FileUtils.toLocalFile(task.beforeImageUri)
    }
    val afterFile = remember(task.afterImageUri) {
        FileUtils.toLocalFile(task.afterImageUri)
    }
    val hasBefore = rememberFileExists(task.beforeImageUri)
    val hasAfter = rememberFileExists(task.afterImageUri)
    val hasPhoto = hasBefore || hasAfter
    val validReminder = task.reminderTime?.takeIf { it > 0L }
    val validDue = task.dueDate?.takeIf { it > 0L }
    val isHighPriority = !task.isCompleted && task.priorityEnum == TaskPriority.HIGH
    val isReminderOverdue = !task.isCompleted && validReminder != null && validReminder < nowMillis
    val isDueOverdue = DateTimeUtils.isOverdue(validDue, task.isCompleted, nowMillis)
    val isOverdue = isReminderOverdue || isDueOverdue
    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    val doneDurationMins = SnapDateHelper.durationMinutes(task)
    val badgeInfo: Triple<String, Color, Color>? = when {
        task.isCompleted -> Triple(
            pluralStringResource(R.plurals.unit_minutes, doneDurationMins, doneDurationMins),
            colors.flash,
            colors.onFlash
        )
        isOverdue -> Triple(
            stringResource(R.string.status_overdue_short),
            colors.urgent,
            colors.onUrgent
        )
        validReminder != null -> Triple(
            timeFormat.format(Date(validReminder)),
            if (hasPhoto) Color(0xC7181614) else colors.surface,
            if (hasPhoto) Color(0xFFFFFDF9) else colors.text
        )
        validDue != null -> Triple(
            stringResource(
                R.string.status_due_with_date,
                DateTimeUtils.formatDueLabel(context, validDue, nowMillis)
            ),
            if (hasPhoto) Color(0xC7181614) else colors.surface,
            if (hasPhoto) Color(0xFFFFFDF9) else colors.text
        )
        isHighPriority -> Triple(
            stringResource(R.string.priority_high_title),
            colors.urgent,
            colors.onUrgent
        )
        else -> null
    }

    val cardInteraction = remember { MutableInteractionSource() }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(cardInteraction, pressedScale = 0.985f)
            .clip(RoundedCornerShape(20.dp))
            .background(colors.elevated)
            .border(1.dp, colors.border, RoundedCornerShape(20.dp))
            .clickable(
                interactionSource = cardInteraction,
                indication = null,
                onClick = onClick
            )
    ) {
        if (hasPhoto) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp)
            ) {
                if (hasBefore && hasAfter) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(beforeFile)
                                .size(480)
                                .crossfade(true)
                                .build(),
                            contentDescription = stringResource(R.string.label_before),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            contentScale = ContentScale.Crop
                        )
                        Box(
                            modifier = Modifier
                                .width(2.dp)
                                .fillMaxHeight()
                                .background(Color(0xFFFAFAF6))
                        )
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(afterFile)
                                .size(480)
                                .crossfade(true)
                                .build(),
                            contentDescription = stringResource(R.string.label_after),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            contentScale = ContentScale.Crop
                        )
                    }
                } else {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(if (hasAfter) afterFile else beforeFile)
                            .size(480)
                            .crossfade(true)
                            .build(),
                        contentDescription = task.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }

                if (badgeInfo != null) {
                    val (label, bg, fg) = badgeInfo
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                            .height(22.dp)
                            .clip(CircleShape)
                            .background(bg)
                            .padding(horizontal = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = fg,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        } else if (badgeInfo != null) {
            val (label, bg, fg) = badgeInfo
            Box(
                modifier = Modifier
                    .padding(start = 12.dp, top = 10.dp, end = 12.dp)
                    .height(22.dp)
                    .clip(CircleShape)
                    .background(bg)
                    .border(
                        width = if (isOverdue || task.isCompleted || isHighPriority) 0.dp else 1.dp,
                        color = colors.border,
                        shape = CircleShape
                    )
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = fg,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = 12.dp,
                    top = if (!hasPhoto && badgeInfo != null) 6.dp else 10.dp,
                    bottom = 10.dp,
                    end = 6.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isHighPriority) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(colors.urgent)
                        )
                    }
                    Text(
                        text = task.title,
                        color = if (task.isCompleted) colors.textMuted else colors.text,
                        textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                val folderDisplay = localizedFolderName(task.folderName)
                val metaText = if (validDue != null && !task.isCompleted) {
                    "$folderDisplay · ${
                        stringResource(
                            R.string.status_due_with_date,
                            DateTimeUtils.formatDueLabel(context, validDue, nowMillis)
                        )
                    }"
                } else {
                    folderDisplay
                }
                Text(
                    text = metaText,
                    color = if (isDueOverdue) colors.urgent else colors.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(
                        role = Role.Checkbox,
                        onClickLabel = stringResource(R.string.action_toggle_complete),
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onToggleStatus()
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                SnapCheckbox(checked = task.isCompleted)
            }
        }
    }
}
