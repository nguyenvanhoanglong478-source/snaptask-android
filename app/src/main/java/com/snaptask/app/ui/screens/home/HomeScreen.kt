package com.snaptask.app.ui.screens.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.snaptask.app.data.preferences.CustomFolder
import com.snaptask.app.data.preferences.RepeatCadence
import com.snaptask.app.domain.model.Task
import com.snaptask.app.domain.model.TaskPriority
import com.snaptask.app.ui.components.GlassTone
import com.snaptask.app.ui.components.LocalBackdropInvalidator
import com.snaptask.app.ui.components.SnapDateHelper
import com.snaptask.app.ui.components.SnapMotion
import com.snaptask.app.ui.components.liquidGlass
import com.snaptask.app.ui.components.rememberLifecycleTickerMillis
import com.snaptask.app.ui.screens.home.components.CompletedBentoTile
import com.snaptask.app.ui.screens.home.components.CompletionProofBottomSheet
import com.snaptask.app.ui.screens.home.components.FeedEmptyCard
import com.snaptask.app.ui.screens.home.components.HomeHeader
import com.snaptask.app.ui.screens.home.components.PhotoFeedTaskCard
import com.snaptask.app.ui.screens.home.components.QuickNoteBottomSheet
import com.snaptask.app.ui.screens.home.components.QuickNoteFeedCard
import com.snaptask.app.ui.screens.home.components.WeekStripRow
import com.snaptask.app.ui.theme.SnapTaskIcons
import com.snaptask.app.ui.theme.snapColors
import com.snaptask.app.util.DateTimeUtils
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.snapColors
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val nowBucketMillis = rememberLifecycleTickerMillis(intervalMs = 30_000L)
    val todayKey = remember(nowBucketMillis / 60_000L) { SnapDateHelper.dayKey(nowBucketMillis) }

    var activeFilter by rememberSaveable { mutableStateOf("all") }
    var proofTargetTask by remember { mutableStateOf<Task?>(null) }
    var showQuickNoteSheet by rememberSaveable { mutableStateOf(false) }

    var stampedTaskId by remember { mutableLongStateOf(-1L) }
    val stampScale = remember { Animatable(0f) }

    val folderByName = remember(folders) {
        folders.associateBy { it.name.lowercase(Locale.getDefault()) }
    }

    val openTasks = remember(tasks, nowBucketMillis) {
        tasks.filter { !it.isCompleted }.sortedWith(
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
    val completedTasks = remember(tasks) {
        tasks.filter { it.isCompleted }.sortedByDescending { it.completedAt ?: it.createdAt }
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
        smartProofEnabled
    ) {
        buildList {
            add(SmartFilterChip("all", "Cần làm (${openTasks.size})"))
            add(SmartFilterChip("done", "Đã xong (${completedTasks.size})"))
            if (smartUrgentEnabled) {
                add(SmartFilterChip("urgent", "Gấp & Trễ (${urgentTasks.size})"))
            }
            if (smartProofEnabled) {
                add(SmartFilterChip("proof", "Trước / Sau (${proofTasks.size})"))
            }
        }
    }

    val folderFilters = remember(folders, openTasks) {
        folders.map { f ->
            val folderOpen = openTasks.count { it.folderName.equals(f.name, ignoreCase = true) }
            val label = if (folderOpen > 0) "${f.name} ($folderOpen)" else f.name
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

    val completedSectionTitle = remember(effectiveFilter, visibleCompletedGrid.size) {
        when {
            effectiveFilter == "done" -> "Tất cả đã xong (${visibleCompletedGrid.size})"
            effectiveFilter == "proof" -> "Album Trước / Sau (${visibleCompletedGrid.size})"
            effectiveFilter.startsWith("folder:") -> "Đã xong trong thư mục (${visibleCompletedGrid.size})"
            else -> "Đã xong hôm nay (${visibleCompletedGrid.size})"
        }
    }

    fun triggerDoneStamp(task: Task) {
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

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = stickyHeaderHeightDp + 6.dp,
                bottom = 112.dp
            )
        ) {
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
                                text = "Đang tải danh sách việc…",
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
                        onClearFilter = { activeFilter = "all" },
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
                                onCardClick = { onTaskClick(task) },
                                onCompleteClick = { triggerDoneStamp(task) }
                            )
                        } else {
                            QuickNoteFeedCard(
                                task = task,
                                folder = folderMatch,
                                nowMillis = nowBucketMillis,
                                onCardClick = { onTaskClick(task) },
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
                                    text = "Nhìn lại tuần",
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
                                onClick = { onTaskClick(rowTasks[0]) },
                                onReopen = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onToggleTaskStatus(rowTasks[0])
                                },
                                modifier = Modifier.weight(1f)
                            )
                            if (rowTasks.size > 1) {
                                CompletedBentoTile(
                                    task = rowTasks[1],
                                    onClick = { onTaskClick(rowTasks[1]) },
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
                .padding(bottom = 10.dp)
        ) {
            HomeHeader(
                nowMillis = nowBucketMillis,
                isDarkTheme = isDarkTheme,
                onOpenCalendar = onOpenCalendar,
                onToggleTheme = onToggleTheme,
                onOpenRecap = onOpenRecap,
                doneTodayCount = completedToday.size,
                totalTodayCount = completedToday.size + openTasks.size,
                currentStreakDays = currentStreakDays
            )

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
                            .height(34.dp)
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
                            .padding(horizontal = 13.dp),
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
                            .height(34.dp)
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
                            .padding(horizontal = 12.dp),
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
                                contentDescription = "Quản lý thư mục",
                                tint = colors.textSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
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
            existingFolders = folders.map { it.name }
        )
    }
}
