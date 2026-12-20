package com.snaptask.app.ui.screens.calendar

import androidx.compose.foundation.layout.widthIn
import androidx.compose.animation.AnimatedContent
import com.snaptask.app.util.FileUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.snaptask.app.ui.components.localizedFolderName
import androidx.compose.ui.semantics.Role
import com.snaptask.app.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.snaptask.app.domain.model.Task
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.snaptask.app.ui.components.GlassTone
import com.snaptask.app.ui.components.LocalBackdropInvalidator
import com.snaptask.app.ui.components.SnapCheckbox
import com.snaptask.app.ui.components.liquidGlass
import com.snaptask.app.ui.components.pressScale
import com.snaptask.app.ui.components.SnapDateHelper
import com.snaptask.app.ui.components.SnapMotion
import com.snaptask.app.ui.components.SnapSegmentedControl
import com.snaptask.app.ui.components.SquareIconButton
import com.snaptask.app.ui.components.rememberExistingFiles
import com.snaptask.app.ui.components.rememberFileExists
import com.snaptask.app.ui.components.rememberLifecycleTickerMillis
import com.snaptask.app.ui.theme.SnapTaskIcons
import com.snaptask.app.ui.theme.snapColors
import com.snaptask.app.util.DateTimeUtils
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun CalendarScreen(
    tasks: List<Task>,
    isLoading: Boolean,
    initialSelectedDateMillis: Long,
    onOpenHeatmap: () -> Unit,
    onOpenCamera: () -> Unit,
    onTaskClick: (Task) -> Unit,
    onToggleTask: (Task) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.snapColors
    val nowTickerMillis = rememberLifecycleTickerMillis(intervalMs = 60_000L)
    val todayKey = remember(nowTickerMillis) { SnapDateHelper.dayKey(nowTickerMillis) }

    val initCal = remember(initialSelectedDateMillis) {
        Calendar.getInstance().apply { timeInMillis = initialSelectedDateMillis }
    }
    var selectedDayKey by rememberSaveable {
        mutableLongStateOf(SnapDateHelper.dayKey(initialSelectedDateMillis))
    }
    var displayYear by rememberSaveable {
        mutableIntStateOf(initCal.get(Calendar.YEAR))
    }
    var displayMonth by rememberSaveable {
        mutableIntStateOf(initCal.get(Calendar.MONTH))
    }
    var viewMode by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(initialSelectedDateMillis) {
        val targetKey = SnapDateHelper.dayKey(initialSelectedDateMillis)
        selectedDayKey = targetKey
        val c = Calendar.getInstance().apply { timeInMillis = targetKey }
        displayYear = c.get(Calendar.YEAR)
        displayMonth = c.get(Calendar.MONTH)
    }

    val shiftMonth: (Int) -> Unit = { delta ->
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, displayYear)
            set(Calendar.MONTH, displayMonth)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, delta)
        }
        displayYear = cal.get(Calendar.YEAR)
        displayMonth = cal.get(Calendar.MONTH)
        val todayCal = Calendar.getInstance().apply { timeInMillis = todayKey }
        val targetDay = if (
            todayCal.get(Calendar.YEAR) == displayYear &&
            todayCal.get(Calendar.MONTH) == displayMonth
        ) {
            todayCal.get(Calendar.DAY_OF_MONTH)
        } else {
            1
        }
        cal.set(Calendar.DAY_OF_MONTH, targetDay)
        selectedDayKey = SnapDateHelper.dayKey(cal.timeInMillis)
    }

    val tasksByDay = remember(tasks) {
        tasks.groupBy { SnapDateHelper.dayKey(SnapDateHelper.taskAnchorMillis(it)) }
    }

    val monthCells = remember(displayYear, displayMonth) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, displayYear)
            set(Calendar.MONTH, displayMonth)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val leadingEmpty = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val totalSlots = ((leadingEmpty + daysInMonth + 6) / 7) * 7
        List(totalSlots) { index ->
            val dayNum = index - leadingEmpty + 1
            if (dayNum in 1..daysInMonth) {
                cal.set(Calendar.DAY_OF_MONTH, dayNum)
                Pair(dayNum, SnapDateHelper.dayKey(cal.timeInMillis))
            } else {
                null
            }
        }
    }

    val selectedDayTasks = remember(tasksByDay, selectedDayKey) {
        (tasksByDay[selectedDayKey] ?: emptyList()).sortedWith(
            compareBy<Task> { it.isCompleted }
                .thenBy { SnapDateHelper.taskAnchorMillis(it) }
        )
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
                .align(Alignment.TopCenter)
                .statusBarsPadding(),
            contentPadding = PaddingValues(bottom = 136.dp)
        ) {
            item(key = "calendar_top") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.calendar_title),
                        color = colors.text,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.8).sp
                    )

                    val hmBtnInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .width(124.dp)
                            .height(38.dp)
                            .liquidGlass(
                                shape = CircleShape,
                                tone = GlassTone.Neutral,
                                interactionSource = hmBtnInteraction,
                                pressedScale = 0.94f,
                                useBackdrop = false
                            )
                            .clickable(
                                interactionSource = hmBtnInteraction,
                                indication = null,
                                role = Role.Button,
                                onClick = onOpenHeatmap
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = SnapTaskIcons.HeatMap,
                                contentDescription = null,
                                tint = colors.text,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Heat map",
                                color = colors.text,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SquareIconButton(
                        icon = SnapTaskIcons.ChevronLeft,
                        contentDescription = stringResource(R.string.calendar_prev_month),
                        onClick = { shiftMonth(-1) },
                        size = 40.dp,
                        iconSize = 18.dp
                    )
                    Text(
                        text = stringResource(R.string.cal_month_year, displayMonth + 1, displayYear),
                        color = colors.text,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                    SquareIconButton(
                        icon = SnapTaskIcons.ChevronRight,
                        contentDescription = stringResource(R.string.calendar_next_month),
                        onClick = { shiftMonth(1) },
                        size = 40.dp,
                        iconSize = 18.dp
                    )
                }

                SnapSegmentedControl(
                    options = listOf(
                        stringResource(R.string.cal_seg_photos),
                        stringResource(R.string.cal_seg_dots)
                    ),
                    selectedIndex = viewMode,
                    onSelect = { viewMode = it },
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 6.dp)
                ) {
                    listOf(
                        stringResource(R.string.day_mon_short),
                        stringResource(R.string.day_tue_short),
                        stringResource(R.string.day_wed_short),
                        stringResource(R.string.day_thu_short),
                        stringResource(R.string.day_fri_short),
                        stringResource(R.string.day_sat_short),
                        stringResource(R.string.day_sun_short)
                    ).forEach { wd ->
                        Text(
                            text = wd,
                            color = colors.textMuted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            item(key = "calendar_grid") {
                val monthOrder = displayYear * 12 + displayMonth
                AnimatedContent(
                    targetState = Triple(monthOrder, viewMode, monthCells),
                    transitionSpec = {
                        val monthCmp = targetState.first.compareTo(initialState.first)
                        if (monthCmp != 0) {
                            SnapMotion.directionalOptionTransition(initialState.first, targetState.first)
                        } else {
                            SnapMotion.directionalOptionTransition(initialState.second, targetState.second)
                        }
                    },
                    contentKey = { Pair(it.first, it.second) },
                    label = "CalendarGridContent"
                ) { (_, targetViewMode, targetCells) ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        targetCells.chunked(7).forEach { weekRow ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                weekRow.forEach { cell ->
                                    if (cell == null) {
                                        Spacer(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1f / 1.08f)
                                        )
                                    } else {
                                        val (dayNum, dayKeyMillis) = cell
                                        val dayTasks = tasksByDay[dayKeyMillis] ?: emptyList()
                                        CalendarDayCell(
                                            dayNumber = dayNum,
                                            dayTasks = dayTasks,
                                            isToday = dayKeyMillis == todayKey,
                                            isSelected = dayKeyMillis == selectedDayKey,
                                            photoMode = targetViewMode == 0,
                                            onClick = { selectedDayKey = dayKeyMillis },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "selected_day_agenda") {
                SelectedDayAgendaCard(
                    selectedDayKey = selectedDayKey,
                    todayKey = todayKey,
                    nowMillis = nowTickerMillis,
                    dayTasks = selectedDayTasks,
                    isLoading = isLoading,
                    onAddTask = onOpenCamera,
                    onTaskClick = onTaskClick,
                    onToggleTask = onToggleTask,
                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 16.dp)
                )
            }
        }
    }
}

@Composable
private fun CalendarDayCell(
    dayNumber: Int,
    dayTasks: List<Task>,
    isToday: Boolean,
    isSelected: Boolean,
    photoMode: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.snapColors
    val context = LocalContext.current
    val doneCount = dayTasks.count { it.isCompleted }
    val openCount = dayTasks.size - doneCount

    val candidatePhotoPaths = remember(dayTasks, photoMode) {
        if (!photoMode) {
            emptyList()
        } else {
            dayTasks.flatMap {
                listOfNotNull(it.afterImageUri, it.beforeImageUri)
            }.filter { it.isNotBlank() }.take(4)
        }
    }
    val existingDayPhotos = rememberExistingFiles(candidatePhotoPaths, maxCount = 1)
    val bestPhotoFile = existingDayPhotos.firstOrNull()

    val shape = RoundedCornerShape(14.dp)
    val borderWidth = when {
        isSelected -> 2.5.dp
        isToday -> 2.dp
        else -> 1.dp
    }
    val borderColor = when {
        isSelected -> colors.text
        isToday -> colors.hm4
        else -> colors.border
    }

    val dayInteraction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .aspectRatio(1f / 1.08f)
            .pressScale(dayInteraction, pressedScale = 0.93f)
            .clip(shape)
            .background(colors.surface)
            .border(borderWidth, borderColor, shape)
            .clickable(
                interactionSource = dayInteraction,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
    ) {
        if (photoMode && bestPhotoFile != null) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(bestPhotoFile)
                    .size(220)
                    .crossfade(true)
                    .build(),
                contentDescription = stringResource(R.string.cal_day_cd, dayNumber),
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color(0x4D0A0A09),
                            1.0f to Color(0xCC0A0A09)
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(4.dp)
                    .size(21.dp)
                    .clip(CircleShape)
                    .background(if (isToday) colors.flash else Color(0xC7181614)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = dayNumber.toString(),
                    color = if (isToday) colors.onFlash else Color(0xFFFFFDF9),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            if (doneCount > 0) {
                Text(
                    text = "$doneCount",
                    color = Color(0xFFFFFDF9),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                )
            } else if (openCount > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(5.dp)
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(colors.flash)
                        .border(1.dp, Color(0xFFFFFDF9), CircleShape)
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 5.dp, horizontal = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .size(23.dp)
                        .clip(CircleShape)
                        .background(if (isToday) colors.flash else Color.Transparent),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = dayNumber.toString(),
                        color = if (isToday) colors.onFlash else colors.text,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                when {
                    doneCount > 0 -> {
                        Box(
                            modifier = Modifier
                                .height(18.dp)
                                .clip(CircleShape)
                                .background(colors.flash)
                                .padding(horizontal = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = doneCount.toString(),
                                color = colors.onFlash,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                    openCount > 0 -> {
                        Box(
                            modifier = Modifier
                                .padding(bottom = 3.dp)
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(colors.urgent)
                        )
                    }
                    else -> Spacer(modifier = Modifier.height(7.dp))
                }
            }
        }
    }
}

@Composable
private fun SelectedDayAgendaCard(
    selectedDayKey: Long,
    todayKey: Long,
    nowMillis: Long,
    dayTasks: List<Task>,
    isLoading: Boolean,
    onAddTask: () -> Unit,
    onTaskClick: (Task) -> Unit,
    onToggleTask: (Task) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.snapColors
    val context = LocalContext.current
    val doneCount = dayTasks.count { it.isCompleted }
    val openCount = dayTasks.size - doneCount
    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    val subtitle = when {
        isLoading -> stringResource(R.string.cal_loading_caps)
        dayTasks.isEmpty() -> stringResource(R.string.cal_empty_caps)
        selectedDayKey == todayKey -> stringResource(
            R.string.cal_summary_today_caps,
            pluralStringResource(R.plurals.count_done_caps, doneCount, doneCount),
            pluralStringResource(R.plurals.count_todo_caps, openCount, openCount)
        )
        else -> stringResource(
            R.string.cal_summary_other_caps,
            pluralStringResource(R.plurals.count_done_caps, doneCount, doneCount),
            pluralStringResource(R.plurals.count_todo_caps, openCount, openCount)
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(colors.surface)
            .border(1.dp, colors.border, RoundedCornerShape(26.dp))
            .padding(18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = subtitle,
                    color = colors.textMuted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.5.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = SnapDateHelper.formatLocalizedDate(context, selectedDayKey),
                    color = colors.text,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            val addTaskInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .width(114.dp)
                    .height(36.dp)
                    .liquidGlass(
                        shape = CircleShape,
                        tone = GlassTone.Accent,
                        interactionSource = addTaskInteraction,
                        pressedScale = 0.94f,
                        useBackdrop = false
                    )
                    .clickable(
                        interactionSource = addTaskInteraction,
                        indication = null,
                        role = Role.Button,
                        onClick = onAddTask
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.cal_add_task_cta),
                    color = colors.onFlash,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (dayTasks.isEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.elevated)
                    .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = SnapTaskIcons.Calendar,
                    contentDescription = null,
                    tint = colors.textMuted,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(R.string.cal_day_empty_hint),
                    color = colors.textSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                dayTasks.forEach { task ->
                    val photoPath = remember(task.beforeImageUri, task.afterImageUri) {
                        if (!task.afterImageUri.isNullOrBlank()) task.afterImageUri else task.beforeImageUri
                    }
                    val photoExists = rememberFileExists(photoPath)
                    val photoFile = remember(photoPath, photoExists) {
                        if (photoExists) FileUtils.toLocalFile(photoPath) else null
                    }
                    val validDue = task.dueDate?.takeIf { it > 0L }
                    val isDueOverdue = DateTimeUtils.isOverdue(validDue, task.isCompleted, nowMillis)
                    val isReminderOverdue = !task.isCompleted && task.reminderTime != null && task.reminderTime < nowMillis
                    val isOverdue = isDueOverdue || isReminderOverdue
                    val anchorTime = timeFormat.format(Date(SnapDateHelper.taskAnchorMillis(task)))
                    val itemContext = LocalContext.current
                    val doneMins = SnapDateHelper.durationMinutes(task)
                    val doneMinsText = pluralStringResource(R.plurals.unit_minutes, doneMins, doneMins)
                    val detailStatus = when {
                        task.isCompleted -> stringResource(R.string.cal_done_meta, anchorTime, doneMinsText)
                        isDueOverdue && validDue != null -> stringResource(
                            R.string.status_overdue_with_date,
                            DateTimeUtils.formatDueLabel(itemContext, validDue, nowMillis)
                        )
                        task.reminderTime != null -> stringResource(R.string.status_remind_with_time, anchorTime)
                        validDue != null -> stringResource(
                            R.string.status_due_with_date,
                            DateTimeUtils.formatDueLabel(itemContext, validDue, nowMillis)
                        )
                        else -> stringResource(R.string.cal_created_meta, anchorTime)
                    }
                    val detailSub = "$detailStatus · ${localizedFolderName(task.folderName)}"

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.elevated)
                            .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                            .clickable { onTaskClick(task) }
                            .padding(start = 10.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (photoFile != null) {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(photoFile)
                                    .size(160)
                                    .crossfade(true)
                                    .build(),
                                contentDescription = null,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(13.dp)),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(colors.surface)
                                    .border(1.dp, colors.border, RoundedCornerShape(13.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = SnapTaskIcons.TextAa,
                                    contentDescription = null,
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = task.title,
                                color = if (task.isCompleted) colors.textMuted else colors.text,
                                textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = detailSub,
                                color = if (isOverdue) colors.urgent else colors.textSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .clickable(
                                    role = Role.Checkbox,
                                    onClickLabel = stringResource(R.string.action_toggle_complete),
                                    onClick = { onToggleTask(task) }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            SnapCheckbox(checked = task.isCompleted)
                        }
                    }
                }
            }
        }
    }
}
