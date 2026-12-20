package com.snaptask.app.ui.screens.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.annotation.StringRes
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.snaptask.app.R
import com.snaptask.app.data.preferences.CustomFolder
import com.snaptask.app.data.preferences.FolderNames
import com.snaptask.app.data.preferences.RepeatCadence
import com.snaptask.app.domain.model.Task
import com.snaptask.app.domain.model.TaskPriority
import com.snaptask.app.ui.components.GlassTone
import com.snaptask.app.ui.components.LocalBackdropInvalidator
import com.snaptask.app.ui.components.SnapDateHelper
import com.snaptask.app.ui.components.SnapMotion
import com.snaptask.app.ui.components.TaskFolderPickerDialog
import com.snaptask.app.ui.components.liquidGlass
import com.snaptask.app.ui.components.rememberLifecycleTickerMillis
import com.snaptask.app.ui.screens.home.components.BackupReminderBanner
import com.snaptask.app.ui.screens.home.components.CompletedBentoTile
import com.snaptask.app.ui.screens.home.components.CompletionProofBottomSheet
import com.snaptask.app.ui.screens.home.components.FeedEmptyCard
import com.snaptask.app.ui.screens.home.components.HomeBulkActionBar
import com.snaptask.app.ui.screens.home.components.HomeBulkDeleteDialog
import com.snaptask.app.ui.screens.home.components.HomeHeader
import com.snaptask.app.ui.screens.home.components.HomeSelectionTopBar
import com.snaptask.app.ui.screens.home.components.PhotoFeedTaskCard
import com.snaptask.app.ui.screens.home.components.QuickNoteBottomSheet
import com.snaptask.app.ui.screens.home.components.QuickNoteFeedCard
import com.snaptask.app.ui.screens.home.components.WeekStripRow
import com.snaptask.app.ui.theme.SnapTaskIcons
import com.snaptask.app.ui.theme.snapColors
import com.snaptask.app.util.BackupReminderPolicy
import com.snaptask.app.util.DateTimeUtils
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class HomeSortOrder(@StringRes val labelRes: Int) {
    PRIORITY(R.string.home_sort_priority),
    NEWEST(R.string.home_sort_newest),
    DUE_DATE(R.string.home_sort_due);

    fun next(): HomeSortOrder = when (this) {
        PRIORITY -> NEWEST
        NEWEST -> DUE_DATE
        DUE_DATE -> PRIORITY
    }
}

private data class SmartFilterChip(
    val key: String,
    val label: String
)

private data class FolderFilterChip(
    val key: String,
    val label: String,
    val colorHex: Long,
    val iconKey: String
)

@Composable
fun HomeScreen(
    tasks: List<Task>,
    isLoading: Boolean,
    folders: List<CustomFolder>,
    smartUrgentEnabled: Boolean,
    smartProofEnabled: Boolean,
    repeatByTaskId: Map<Long, RepeatCadence>,
    lastBackupAtMillis: Long,
    backupReminderDismissedAtMillis: Long,
    onDismissBackupReminder: () -> Unit,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onOpenCamera: () -> Unit,
    onOpenProofCamera: (Task) -> Unit,
    onQuickComplete: (Task) -> Unit,
    onToggleTaskStatus: (Task) -> Unit,
    onTaskClick: (Task) -> Unit,
    onSaveQuickNote: (Task) -> Unit,
    onOpenCalendar: (Long) -> Unit,
    onOpenRecap: () -> Unit,
    onOpenFolders: () -> Unit,
    modifier: Modifier = Modifier,
    openQuickNoteSignal: Int = 0,
    onConsumeQuickNoteSignal: () -> Unit = {},
    onBulkComplete: (List<Task>) -> Unit = {},
    onBulkMoveFolder: (List<Task>, String) -> Unit = { _, _ -> },
    onBulkDelete: (List<Task>) -> Unit = {}
) {
    val colors = MaterialTheme.snapColors
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val nowBucketMillis = rememberLifecycleTickerMillis(intervalMs = 30_000L)
    val todayKey = remember(nowBucketMillis / 60_000L) { SnapDateHelper.dayKey(nowBucketMillis) }

    var activeFilter by rememberSaveable { mutableStateOf("all") }
    var isSearchOpen by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var sortOrderName by rememberSaveable { mutableStateOf(HomeSortOrder.PRIORITY.name) }
    val sortOrder = remember(sortOrderName) {
        runCatching { HomeSortOrder.valueOf(sortOrderName) }.getOrDefault(HomeSortOrder.PRIORITY)
    }
    var proofTargetTask by remember { mutableStateOf<Task?>(null) }
    var showQuickNoteSheet by rememberSaveable { mutableStateOf(false) }
    var selectedTaskIdsArray by rememberSaveable { mutableStateOf(LongArray(0)) }
    val selectedIdSet = remember(selectedTaskIdsArray) { selectedTaskIdsArray.toSet() }
    val isSelectionMode = selectedIdSet.isNotEmpty()
    var showBulkMoveDialog by rememberSaveable { mutableStateOf(false) }
    var showBulkDeleteConfirm by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(openQuickNoteSignal) {
        if (openQuickNoteSignal > 0) {
            showQuickNoteSheet = true
            onConsumeQuickNoteSignal()
        }
    }

    LaunchedEffect(tasks) {
        if (selectedTaskIdsArray.isNotEmpty()) {
            val validIds = tasks.map { it.id }.toSet()
            val pruned = selectedTaskIdsArray.filter { it in validIds }.toLongArray()
            if (pruned.size != selectedTaskIdsArray.size) {
                selectedTaskIdsArray = pruned
            }
        }
    }

    BackHandler(enabled = isSelectionMode) {
        selectedTaskIdsArray = LongArray(0)
    }

    val toggleSelection: (Long) -> Unit = { id ->
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        selectedTaskIdsArray = if (id in selectedIdSet) {
            selectedTaskIdsArray.filter { it != id }.toLongArray()
        } else {
            selectedTaskIdsArray + id
        }
    }

    var stampedTaskId by remember { mutableLongStateOf(-1L) }
    val stampScale = remember { Animatable(0f) }

    val oldestTaskCreatedAt = remember(tasks) { tasks.minOfOrNull { it.createdAt } }
    val showBackupReminder = remember(
        tasks.size,
        oldestTaskCreatedAt,
        lastBackupAtMillis,
        backupReminderDismissedAtMillis,
        nowBucketMillis / 3_600_000L
    ) {
        BackupReminderPolicy.shouldRemindBackup(
            taskCount = tasks.size,
            oldestTaskCreatedAt = oldestTaskCreatedAt,
            lastBackupAt = lastBackupAtMillis,
            dismissedAt = backupReminderDismissedAtMillis,
            nowMillis = nowBucketMillis
        )
    }

    val folderByName = remember(folders) {
        folders.associateBy { it.name.lowercase(Locale.getDefault()) }
    }

    val normalizedQuery = remember(searchQuery) { searchQuery.trim().lowercase(Locale.getDefault()) }

    val matchingTasks = remember(tasks, normalizedQuery) {
        if (normalizedQuery.isEmpty()) {
            tasks
        } else {
            tasks.filter { task ->
                task.title.lowercase(Locale.getDefault()).contains(normalizedQuery) ||
                    task.description.lowercase(Locale.getDefault()).contains(normalizedQuery) ||
                    task.folderName.lowercase(Locale.getDefault()).contains(normalizedQuery) ||
                    (task.completionCaption?.lowercase(Locale.getDefault())?.contains(normalizedQuery) == true) ||
                    task.subTasksJson.lowercase(Locale.getDefault()).contains(normalizedQuery)
            }
        }
    }

    val openTasks = remember(matchingTasks, nowBucketMillis, sortOrder) {
        val base = matchingTasks.filter { !it.isCompleted }
        when (sortOrder) {
            HomeSortOrder.NEWEST -> base.sortedByDescending { it.createdAt }
            HomeSortOrder.DUE_DATE -> base.sortedWith(
                compareBy<Task> {
                    it.dueDate?.takeIf { d -> d > 0L } ?: it.reminderTime ?: Long.MAX_VALUE
                }.thenByDescending { it.createdAt }
            )
            HomeSortOrder.PRIORITY -> base.sortedWith(
                compareByDescending<Task> {
                    (it.reminderTime != null && it.reminderTime < nowBucketMillis) ||
                        DateTimeUtils.isOverdue(it.dueDate?.takeIf { d -> d > 0L }, it.isCompleted, nowBucketMillis)
                }
                    .thenByDescending { it.priorityEnum == TaskPriority.HIGH }
                    .thenBy { it.dueDate?.takeIf { d -> d > 0L } ?: it.reminderTime ?: Long.MAX_VALUE }
                    .thenBy { it.reminderTime ?: Long.MAX_VALUE }
                    .thenByDescending { it.createdAt }
            )
        }
    }
    val completedTasks = remember(matchingTasks) {
        matchingTasks.filter { it.isCompleted }.sortedByDescending { it.completedAt ?: it.createdAt }
    }
    val urgentTasks = remember(openTasks, nowBucketMillis) {
        openTasks.filter {
            it.priorityEnum == TaskPriority.HIGH ||
                (it.reminderTime != null && it.reminderTime < nowBucketMillis) ||
                DateTimeUtils.isOverdue(it.dueDate?.takeIf { d -> d > 0L }, it.isCompleted, nowBucketMillis)
        }
    }
    val proofTasks = remember(completedTasks) {
        completedTasks.filter { it.hasProof }
    }
    val completedToday = remember(completedTasks, todayKey) {
        completedTasks.filter {
            SnapDateHelper.dayKey(it.completedAt ?: it.createdAt) == todayKey
        }
    }
    val currentStreakDays = remember(completedTasks, todayKey) {
        SnapDateHelper.computeStreaks(completedTasks).first
    }

    val smartFilters = remember(
        openTasks.size,
        completedTasks.size,
        urgentTasks.size,
        proofTasks.size,
        smartUrgentEnabled,
        smartProofEnabled,
        context.resources.configuration.locales[0]
    ) {
        buildList {
            add(SmartFilterChip("all", context.getString(R.string.home_filter_all, openTasks.size)))
            add(SmartFilterChip("done", context.getString(R.string.home_filter_done, completedTasks.size)))
            if (smartUrgentEnabled) {
                add(SmartFilterChip("urgent", context.getString(R.string.home_filter_urgent, urgentTasks.size)))
            }
            if (smartProofEnabled) {
                add(SmartFilterChip("proof", context.getString(R.string.home_filter_proof, proofTasks.size)))
            }
        }
    }

    val folderFilters = remember(folders, openTasks, context.resources.configuration.locales[0]) {
        folders.map { f ->
            val folderOpen = openTasks.count { it.folderName.equals(f.name, ignoreCase = true) }
            val display = FolderNames.displayName(f.name, context)
            val label = if (folderOpen > 0) "$display ($folderOpen)" else display
            FolderFilterChip(
                key = "folder:${f.name}",
                label = label,
                colorHex = f.colorHex,
                iconKey = f.iconKey
            )
        }
    }

    val effectiveFilter = remember(activeFilter, smartFilters, folderFilters) {
        val valid = smartFilters.any { it.key == activeFilter } || folderFilters.any { it.key == activeFilter }
        if (valid) activeFilter else "all"
    }

    val visibleOpenTasks = remember(effectiveFilter, openTasks, urgentTasks) {
        when {
            effectiveFilter == "all" -> openTasks
            effectiveFilter == "urgent" -> urgentTasks
            effectiveFilter == "done" || effectiveFilter == "proof" -> emptyList()
            effectiveFilter.startsWith("folder:") -> {
                val targetFolder = effectiveFilter.removePrefix("folder:")
                openTasks.filter { it.folderName.equals(targetFolder, ignoreCase = true) }
            }
            else -> openTasks
        }
    }

    val visibleCompletedGrid = remember(effectiveFilter, completedToday, completedTasks, proofTasks) {
        when {
            effectiveFilter == "all" -> completedToday
            effectiveFilter == "done" -> completedTasks
            effectiveFilter == "proof" -> proofTasks
            effectiveFilter.startsWith("folder:") -> {
                val targetFolder = effectiveFilter.removePrefix("folder:")
                completedTasks.filter { it.folderName.equals(targetFolder, ignoreCase = true) }
            }
            else -> emptyList()
        }
    }

    val completedSectionTitle = remember(
        effectiveFilter,
        visibleCompletedGrid.size,
        context.resources.configuration.locales[0]
    ) {
        val count = visibleCompletedGrid.size
        when {
            effectiveFilter == "done" -> context.getString(R.string.home_done_all_section, count)
            effectiveFilter == "proof" -> context.getString(R.string.home_done_proof_section, count)
            effectiveFilter.startsWith("folder:") -> context.getString(R.string.home_done_folder_section, count)
            else -> context.getString(R.string.home_done_today_section, count)
        }
    }

    val triggerDoneStamp: (Task) -> Unit = { task ->
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        scope.launch {
            stampedTaskId = task.id
            stampScale.snapTo(0.45f)
            stampScale.animateTo(
                targetValue = 1f,
                animationSpec = SnapMotion.StampSpring
            )
            delay(210)
            stampedTaskId = -1L
            if (task.hasImage) {
                proofTargetTask = task
            } else {
                onQuickComplete(task)
            }
        }
    }

    val listState = rememberLazyListState()
    val backdropInvalidator = LocalBackdropInvalidator.current
    LaunchedEffect(listState, backdropInvalidator) {
        val invalidate = backdropInvalidator ?: return@LaunchedEffect
        snapshotFlow {
            listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
        }.collect {
            invalidate()
        }
    }

    val density = LocalDensity.current
    val defaultHeaderHeightDp = 186.dp
    var stickyHeaderHeightPx by remember { mutableIntStateOf(0) }
    val stickyHeaderHeightDp = if (stickyHeaderHeightPx > 0) {
        with(density) { stickyHeaderHeightPx.toDp() }
    } else {
        defaultHeaderHeightDp
    }
    val selectedChipTextColor = if (colors.isDark) Color(0xFFFFD8CF) else colors.flash
    val selectedTasksList = remember(tasks, selectedIdSet) {
        tasks.filter { it.id in selectedIdSet }
    }
    val visibleSelectableTasks = remember(visibleOpenTasks, visibleCompletedGrid) {
        visibleOpenTasks + visibleCompletedGrid
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(
                top = stickyHeaderHeightDp + 6.dp,
                bottom = if (isSelectionMode) 172.dp else 112.dp
            )
        ) {
            if (showBackupReminder && !isLoading) {
                item(key = "backup_reminder", contentType = "backup_reminder") {
                    BackupReminderBanner(
                        onBackupNow = onOpenFolders,
                        onLater = onDismissBackupReminder,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
            }
            if (isLoading) {
                item(key = "loading_state", contentType = "loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 20.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(colors.surface)
                            .border(1.dp, colors.border, RoundedCornerShape(22.dp))
                            .padding(vertical = 44.dp, horizontal = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                color = colors.flash,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = stringResource(R.string.home_loading_tasks),
                                color = colors.textSecondary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            } else if (visibleOpenTasks.isEmpty() && visibleCompletedGrid.isEmpty()) {
                item(key = "empty_state", contentType = "empty") {
                    FeedEmptyCard(
                        isFirstRun = tasks.isEmpty(),
                        filterKey = effectiveFilter,
                        searchQuery = searchQuery,
                        onClearFilter = {
                            activeFilter = "all"
                            searchQuery = ""
                            isSearchOpen = false
                        },
                        onOpenCamera = onOpenCamera,
                        onOpenQuickNote = { showQuickNoteSheet = true }
                    )
                }
            } else {
                items(
                    items = visibleOpenTasks,
                    key = { "open_${it.id}" },
                    contentType = { if (it.hasImage) "photo_card" else "note_card" }
                ) { task ->
                    val folderMatch = folderByName[task.folderName.lowercase(Locale.getDefault())]
                    val cadence = repeatByTaskId[task.id] ?: RepeatCadence.fromKeyOrTag(task.tag)
                    Box(
                        modifier = Modifier
                            .animateItem()
                            .padding(horizontal = 16.dp, vertical = 7.dp)
                    ) {
                        if (task.hasImage) {
                            PhotoFeedTaskCard(
                                task = task,
                                folder = folderMatch,
                                repeatCadence = cadence,
                                nowMillis = nowBucketMillis,
                                isStamped = stampedTaskId == task.id,
                                stampScaleProvider = { if (stampedTaskId == task.id) stampScale.value else 0f },
                                isSelectionMode = isSelectionMode,
                                isSelected = task.id in selectedIdSet,
                                onCardClick = {
                                    if (isSelectionMode) toggleSelection(task.id) else onTaskClick(task)
                                },
                                onLongClick = { toggleSelection(task.id) },
                                onCompleteClick = { triggerDoneStamp(task) }
                            )
                        } else {
                            QuickNoteFeedCard(
                                task = task,
                                folder = folderMatch,
                                nowMillis = nowBucketMillis,
                                isSelectionMode = isSelectionMode,
                                isSelected = task.id in selectedIdSet,
                                onCardClick = {
                                    if (isSelectionMode) toggleSelection(task.id) else onTaskClick(task)
                                },
                                onLongClick = { toggleSelection(task.id) },
                                onFolderClick = onOpenFolders,
                                onCompleteClick = { triggerDoneStamp(task) }
                            )
                        }
                    }
                }

                if (visibleCompletedGrid.isNotEmpty()) {
                    item(key = "completed_header", contentType = "section_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = completedSectionTitle,
                                color = colors.textSecondary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            val recapInteraction = remember { MutableInteractionSource() }
                            Row(
                                modifier = Modifier
                                    .liquidGlass(
                                        shape = CircleShape,
                                        tone = GlassTone.Selected,
                                        interactionSource = recapInteraction,
                                        pressedScale = 0.94f,
                                        useBackdrop = false
                                    )
                                    .clickable(
                                        interactionSource = recapInteraction,
                                        indication = null,
                                        role = Role.Button,
                                        onClick = onOpenRecap
                                    )
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.home_weekly_recap),
                                    color = selectedChipTextColor,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Icon(
                                    imageVector = SnapTaskIcons.ChevronRight,
                                    contentDescription = null,
                                    tint = selectedChipTextColor,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }

                    val rows = visibleCompletedGrid.chunked(2)
                    items(
                        items = rows,
                        key = { row -> "done_row_${row.first().id}" },
                        contentType = { "done_row" }
                    ) { rowTasks ->
                        Row(
                            modifier = Modifier
                                .animateItem()
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CompletedBentoTile(
                                task = rowTasks[0],
                                isSelectionMode = isSelectionMode,
                                isSelected = rowTasks[0].id in selectedIdSet,
                                onClick = {
                                    if (isSelectionMode) toggleSelection(rowTasks[0].id) else onTaskClick(rowTasks[0])
                                },
                                onLongClick = { toggleSelection(rowTasks[0].id) },
                                onReopen = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onToggleTaskStatus(rowTasks[0])
                                },
                                modifier = Modifier.weight(1f)
                            )
                            if (rowTasks.size > 1) {
                                CompletedBentoTile(
                                    task = rowTasks[1],
                                    isSelectionMode = isSelectionMode,
                                    isSelected = rowTasks[1].id in selectedIdSet,
                                    onClick = {
                                        if (isSelectionMode) toggleSelection(rowTasks[1].id) else onTaskClick(rowTasks[1])
                                    },
                                    onLongClick = { toggleSelection(rowTasks[1].id) },
                                    onReopen = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onToggleTaskStatus(rowTasks[1])
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // Sticky floating top header with translucent bottom fade so full-bleed cards glide underneath
        // exactly like the approved Liquid Glass preview (uses useBackdrop = false to never nest layers).
        // IMPORTANT: onSizeChanged sits BEFORE statusBarsPadding so measured.height includes the status bar,
        // guaranteeing LazyColumn content NEVER overlaps underneath the header on any device!
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .onSizeChanged { measured ->
                    if (measured.height > 0 && measured.height != stickyHeaderHeightPx) {
                        stickyHeaderHeightPx = measured.height
                    }
                }
                .background(
                    Brush.verticalGradient(
                        0.0f to colors.bg,
                        0.82f to colors.bg.copy(alpha = 0.95f),
                        0.95f to colors.bg.copy(alpha = 0.72f),
                        1.0f to Color.Transparent
                    )
                )
                .statusBarsPadding()
                .padding(bottom = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
            ) {
            if (isSelectionMode) {
                val allVisibleSelected = visibleSelectableTasks.isNotEmpty() &&
                    visibleSelectableTasks.all { it.id in selectedIdSet }
                HomeSelectionTopBar(
                    selectedCount = selectedIdSet.size,
                    allSelected = allVisibleSelected,
                    onToggleSelectAll = {
                        selectedTaskIdsArray = if (allVisibleSelected) {
                            LongArray(0)
                        } else {
                            visibleSelectableTasks.map { it.id }.toLongArray()
                        }
                    },
                    onExitSelection = { selectedTaskIdsArray = LongArray(0) }
                )
            } else {
                HomeHeader(
                    nowMillis = nowBucketMillis,
                    isDarkTheme = isDarkTheme,
                    isSearchOpen = isSearchOpen,
                    onToggleSearch = {
                        if (isSearchOpen) {
                            searchQuery = ""
                            isSearchOpen = false
                        } else {
                            isSearchOpen = true
                        }
                    },
                    onOpenCalendar = onOpenCalendar,
                    onToggleTheme = onToggleTheme,
                    onOpenRecap = onOpenRecap,
                    doneTodayCount = completedToday.size,
                    totalTodayCount = completedToday.size + openTasks.size,
                    currentStreakDays = currentStreakDays
                )
            }

            AnimatedVisibility(
                visible = isSearchOpen,
                enter = fadeIn(tween(150)) + expandVertically(tween(180)),
                exit = fadeOut(tween(120)) + shrinkVertically(tween(150))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .heightIn(min = 42.dp)
                        .liquidGlass(
                            shape = CircleShape,
                            tone = GlassTone.Neutral,
                            useBackdrop = false
                        )
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = SnapTaskIcons.Search,
                        contentDescription = null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = stringResource(R.string.home_search_placeholder),
                                color = colors.textMuted,
                                fontSize = 14.sp,
                                maxLines = 1
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = colors.text,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            cursorBrush = SolidColor(colors.flash),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .clickable(role = Role.Button) { searchQuery = "" },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = SnapTaskIcons.Close,
                                contentDescription = stringResource(R.string.home_search_clear),
                                tint = colors.textSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            WeekStripRow(
                tasks = tasks,
                todayKey = todayKey,
                onSelectDay = onOpenCalendar
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Single unified compact Liquid Glass filter row matching the preview (smart filters first,
            // custom folder filters + manage shortcut seamlessly accessible by horizontal scroll).
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item(key = "sort_cycle") {
                    val sortInteraction = remember { MutableInteractionSource() }
                    val isCustomSort = sortOrder != HomeSortOrder.PRIORITY
                    Row(
                        modifier = Modifier
                            .heightIn(min = 38.dp)
                            .liquidGlass(
                                shape = CircleShape,
                                tone = if (isCustomSort) GlassTone.Selected else GlassTone.Neutral,
                                interactionSource = sortInteraction,
                                pressedScale = 0.94f,
                                useBackdrop = false
                            )
                            .clickable(
                                interactionSource = sortInteraction,
                                indication = null,
                                role = Role.Button
                            ) { sortOrderName = sortOrder.next().name }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = SnapTaskIcons.Sort,
                            contentDescription = stringResource(R.string.home_sort_cd),
                            tint = if (isCustomSort) selectedChipTextColor else colors.textSecondary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = stringResource(sortOrder.labelRes),
                            color = if (isCustomSort) selectedChipTextColor else colors.text,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }

                items(smartFilters, key = { it.key }) { chip ->
                    val selected = chip.key == effectiveFilter
                    val interaction = remember { MutableInteractionSource() }
                    val fg by animateColorAsState(
                        targetValue = if (selected) selectedChipTextColor else colors.text,
                        animationSpec = tween(160),
                        label = "FilterFg"
                    )
                    Box(
                        modifier = Modifier
                            .widthIn(min = 84.dp)
                            .heightIn(min = 38.dp)
                            .semantics { this.selected = selected }
                            .liquidGlass(
                                shape = CircleShape,
                                tone = if (selected) GlassTone.Selected else GlassTone.Neutral,
                                interactionSource = interaction,
                                pressedScale = 0.95f,
                                useBackdrop = false
                            )
                            .clickable(
                                interactionSource = interaction,
                                indication = null,
                                role = Role.Tab
                            ) { activeFilter = chip.key }
                            .padding(horizontal = 13.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = chip.label,
                            color = fg,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }

                items(folderFilters, key = { it.key }) { chip ->
                    val selected = chip.key == effectiveFilter
                    val interaction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .heightIn(min = 38.dp)
                            .semantics { this.selected = selected }
                            .liquidGlass(
                                shape = CircleShape,
                                tone = if (selected) GlassTone.Selected else GlassTone.Neutral,
                                interactionSource = interaction,
                                pressedScale = 0.95f,
                                useBackdrop = false
                            )
                            .clickable(
                                interactionSource = interaction,
                                indication = null,
                                role = Role.Tab
                            ) {
                                activeFilter = if (selected) "all" else chip.key
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.5.dp)
                                    .clip(CircleShape)
                                    .background(Color(chip.colorHex))
                            )
                            Icon(
                                imageVector = SnapTaskIcons.folderIconByKey(chip.iconKey),
                                contentDescription = null,
                                tint = if (selected) selectedChipTextColor else colors.textSecondary,
                                modifier = Modifier.size(12.5.dp)
                            )
                            Text(
                                text = chip.label,
                                color = if (selected) selectedChipTextColor else colors.text,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }

                if (folderFilters.isNotEmpty()) {
                    item(key = "folders_shortcut") {
                        val folderShortcutInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .liquidGlass(
                                    shape = CircleShape,
                                    tone = GlassTone.Neutral,
                                    interactionSource = folderShortcutInteraction,
                                    pressedScale = 0.93f,
                                    useBackdrop = false
                                )
                                .clickable(
                                    interactionSource = folderShortcutInteraction,
                                    indication = null,
                                    role = Role.Button,
                                    onClick = onOpenFolders
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = SnapTaskIcons.Folder,
                                contentDescription = stringResource(R.string.picker_manage_folders),
                                tint = colors.textSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
            }
        }

        AnimatedVisibility(
            visible = isSelectionMode,
            enter = fadeIn(tween(150)) + slideInVertically(tween(180)) { it / 2 },
            exit = fadeOut(tween(110)) + slideOutVertically(tween(140)) { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 104.dp)
        ) {
            HomeBulkActionBar(
                hasOpenSelected = selectedTasksList.any { !it.isCompleted },
                onBulkComplete = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onBulkComplete(selectedTasksList)
                    selectedTaskIdsArray = LongArray(0)
                },
                onOpenMoveFolder = { showBulkMoveDialog = true },
                onRequestDelete = { showBulkDeleteConfirm = true }
            )
        }
    }

    val targetForProof = proofTargetTask
    if (targetForProof != null) {
        CompletionProofBottomSheet(
            task = targetForProof,
            onDismissRequest = { proofTargetTask = null },
            onCaptureProof = {
                val chosen = targetForProof
                proofTargetTask = null
                onOpenProofCamera(chosen)
            },
            onQuickComplete = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                val chosen = targetForProof
                proofTargetTask = null
                onQuickComplete(chosen)
            }
        )
    }

    if (showQuickNoteSheet) {
        QuickNoteBottomSheet(
            onDismissRequest = { showQuickNoteSheet = false },
            onSave = { created ->
                showQuickNoteSheet = false
                onSaveQuickNote(created)
            },
            folders = folders
        )
    }

    if (showBulkMoveDialog && isSelectionMode) {
        TaskFolderPickerDialog(
            folders = folders,
            selectedFolderName = "",
            onSelectFolder = { chosen ->
                onBulkMoveFolder(selectedTasksList, chosen.name)
                selectedTaskIdsArray = LongArray(0)
                showBulkMoveDialog = false
            },
            onManageFolders = {
                showBulkMoveDialog = false
                selectedTaskIdsArray = LongArray(0)
                onOpenFolders()
            },
            onDismiss = { showBulkMoveDialog = false }
        )
    }

    if (showBulkDeleteConfirm && isSelectionMode) {
        HomeBulkDeleteDialog(
            selectedCount = selectedTasksList.size,
            onConfirmDelete = {
                onBulkDelete(selectedTasksList)
                selectedTaskIdsArray = LongArray(0)
                showBulkDeleteConfirm = false
            },
            onDismiss = { showBulkDeleteConfirm = false }
        )
    }
}
