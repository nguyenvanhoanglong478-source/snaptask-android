package com.snaptask.app.ui.screens.heatmap

import androidx.annotation.StringRes
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.snaptask.app.R
import com.snaptask.app.ui.components.localizedFolderName
import java.util.Locale

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.snaptask.app.data.preferences.CustomFolder
import com.snaptask.app.domain.model.Task
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.snaptask.app.ui.components.GlassTone
import com.snaptask.app.ui.components.LocalBackdropInvalidator
import com.snaptask.app.ui.components.SnapDateHelper
import com.snaptask.app.ui.components.rememberExistingFiles
import com.snaptask.app.ui.components.liquidGlass
import com.snaptask.app.ui.components.SnapSegmentedControl
import com.snaptask.app.ui.components.SnapMotion
import com.snaptask.app.ui.components.rememberLifecycleTickerMillis
import com.snaptask.app.ui.theme.SnapTaskIcons
import com.snaptask.app.ui.theme.snapColors
import java.util.Calendar
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first

private data class TimeSlotBucket(
    @StringRes val labelRes: Int,
    val count: Int,
    val percent: Int
)

@Composable
fun HeatmapScreen(
    tasks: List<Task>,
    isLoading: Boolean,
    folders: List<CustomFolder>,
    onOpenCalendar: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.snapColors
    val context = LocalContext.current
    val nowTickerMillis = rememberLifecycleTickerMillis(intervalMs = 60_000L)
    val todayKey = remember(nowTickerMillis) { SnapDateHelper.dayKey(nowTickerMillis) }
    val appLocale = context.resources.configuration.locales[0] ?: Locale.getDefault()
    val (currentYear, currentMonth) = remember(todayKey) {
        val cal = Calendar.getInstance().apply { timeInMillis = todayKey }
        Pair(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    var rangeIndex by rememberSaveable { mutableIntStateOf(0) }
    var selectedFolderFilter by rememberSaveable { mutableStateOf("ALL") }
    var selectedDayKey by rememberSaveable { mutableLongStateOf(todayKey) }

    val effectiveFolderFilter = remember(selectedFolderFilter, folders) {
        if (selectedFolderFilter == "ALL" || folders.any { it.name.equals(selectedFolderFilter, ignoreCase = true) }) {
            selectedFolderFilter
        } else {
            "ALL"
        }
    }

    val filteredTasks = remember(tasks, effectiveFolderFilter) {
        if (effectiveFolderFilter == "ALL") tasks
        else tasks.filter { it.folderName.equals(effectiveFolderFilter, ignoreCase = true) }
    }

    val completedFiltered = remember(filteredTasks) {
        filteredTasks.filter { it.isCompleted }
    }

    val completedByDay = remember(completedFiltered) {
        completedFiltered.groupBy { SnapDateHelper.dayKey(it.completedAt ?: it.createdAt) }
    }

    val (currentStreak, bestStreak) = remember(completedFiltered) {
        SnapDateHelper.computeStreaks(completedFiltered)
    }

    val rollingGrid = remember(todayKey, appLocale) {
        HeatmapLayout.buildRolling12Weeks(todayKey = todayKey, locale = appLocale)
    }

    val yearMonthBlocks = remember(currentYear, appLocale) {
        HeatmapLayout.buildYearMonthBlocks(year = currentYear, locale = appLocale)
    }

    val periodDayKeys = remember(rangeIndex, rollingGrid, yearMonthBlocks, todayKey) {
        val raw = if (rangeIndex == 0) {
            rollingGrid.columns.flatMap { it.dayKeys }
        } else {
            yearMonthBlocks.flatMap { block -> block.weeks.flatMap { it.dayKeys } }
        }
        raw.filterNotNull().filter { it <= todayKey }
    }

    val totalDoneInPeriod = remember(periodDayKeys, completedByDay) {
        periodDayKeys.sumOf { completedByDay[it]?.size ?: 0 }
    }

    val activeRatePct = remember(periodDayKeys, completedByDay) {
        if (periodDayKeys.isEmpty()) 0
        else {
            val activeDays = periodDayKeys.count { (completedByDay[it]?.size ?: 0) > 0 }
            ((activeDays * 100f) / periodDayKeys.size).toInt()
        }
    }

    val selectedDayDone = remember(completedByDay, selectedDayKey) {
        completedByDay[selectedDayKey] ?: emptyList()
    }

    val timeSlots = remember(completedFiltered) {
        computeTimeSlotBuckets(completedFiltered)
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
            item(key = "heatmap_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Heat map",
                        color = colors.text,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.8).sp
                    )

                    val calBtnInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .width(124.dp)
                            .height(38.dp)
                            .liquidGlass(
                                shape = CircleShape,
                                tone = GlassTone.Neutral,
                                interactionSource = calBtnInteraction,
                                pressedScale = 0.94f,
                                useBackdrop = false
                            )
                            .clickable(
                                interactionSource = calBtnInteraction,
                                indication = null,
                                role = Role.Button
                            ) { onOpenCalendar(selectedDayKey) },
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = SnapTaskIcons.Calendar,
                                contentDescription = null,
                                tint = colors.text,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.heat_calendar_btn),
                                color = colors.text,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                SnapSegmentedControl(
                    options = listOf(
                        stringResource(R.string.heat_range_12w),
                        stringResource(R.string.heat_range_year, currentYear)
                    ),
                    selectedIndex = rangeIndex,
                    onSelect = { rangeIndex = it },
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )

                val selectedChipTextColor = if (colors.isDark) Color(0xFFFFD8CF) else colors.flash
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item(key = "folder_all") {
                        val selected = effectiveFolderFilter == "ALL"
                        val allInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .widthIn(min = 92.dp)
                                .height(36.dp)
                                .liquidGlass(
                                    shape = CircleShape,
                                    tone = if (selected) GlassTone.Selected else GlassTone.Neutral,
                                    interactionSource = allInteraction,
                                    pressedScale = 0.95f,
                                    useBackdrop = false
                                )
                                .clickable(
                                    interactionSource = allInteraction,
                                    indication = null,
                                    role = Role.Tab
                                ) { selectedFolderFilter = "ALL" }
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.heat_all),
                                color = if (selected) selectedChipTextColor else colors.text,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Bold
                            )
                        }
                    }

                    items(folders, key = { it.id }) { folder ->
                        val selected = effectiveFolderFilter.equals(folder.name, ignoreCase = true)
                        val folderInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .widthIn(min = 98.dp)
                                .height(36.dp)
                                .liquidGlass(
                                    shape = CircleShape,
                                    tone = if (selected) GlassTone.Selected else GlassTone.Neutral,
                                    interactionSource = folderInteraction,
                                    pressedScale = 0.95f,
                                    useBackdrop = false
                                )
                                .clickable(
                                    interactionSource = folderInteraction,
                                    indication = null,
                                    role = Role.Tab
                                ) { selectedFolderFilter = folder.name }
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(Color(folder.colorHex))
                                )
                                Text(
                                    text = localizedFolderName(folder.name),
                                    color = if (selected) selectedChipTextColor else colors.text,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            item(key = "rhythm_stats") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, top = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(20.dp))
                            .background(colors.flash)
                            .padding(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = SnapTaskIcons.Flame,
                                contentDescription = null,
                                tint = colors.onFlash,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = stringResource(R.string.heat_stat_streak),
                                color = colors.onFlash,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = pluralStringResource(R.plurals.unit_days, currentStreak, currentStreak),
                            color = colors.onFlash,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = stringResource(R.string.heat_best_streak, bestStreak),
                            color = colors.onFlash.copy(alpha = 0.78f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(20.dp))
                            .background(colors.surface)
                            .border(1.dp, colors.border, RoundedCornerShape(20.dp))
                            .padding(14.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.heat_stat_done),
                            color = colors.textMuted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = totalDoneInPeriod.toString(),
                            color = colors.text,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = if (rangeIndex == 0) {
                                stringResource(R.string.heat_range_label_12w)
                            } else {
                                stringResource(R.string.heat_range_label_year, currentYear)
                            },
                            color = colors.textSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(20.dp))
                            .background(colors.surface)
                            .border(1.dp, colors.border, RoundedCornerShape(20.dp))
                            .padding(14.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.heat_stat_consistency),
                            color = colors.textMuted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "$activeRatePct%",
                            color = colors.text,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = stringResource(R.string.heat_active_days_sub),
                            color = colors.textSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            item(key = "matrix_card") {
                val weekdayLabels = remember(context, appLocale) {
                    listOf(
                        SnapDateHelper.weekdayShort(context, Calendar.MONDAY),
                        "",
                        SnapDateHelper.weekdayShort(context, Calendar.WEDNESDAY),
                        "",
                        SnapDateHelper.weekdayShort(context, Calendar.FRIDAY),
                        "",
                        SnapDateHelper.weekdayShort(context, Calendar.SUNDAY)
                    )
                }

                AnimatedContent(
                    targetState = rangeIndex,
                    transitionSpec = {
                        SnapMotion.directionalOptionTransition(initialState, targetState)
                    },
                    label = "HeatmapRange"
                ) { targetRange ->
                    val monthHeaderHeight = 18.dp
                    val headerToGridGap = 6.dp
                    val axisWidth = 22.dp
                    val axisSpacing = 8.dp
                    val matrixScroll = rememberScrollState()
                    val density = LocalDensity.current

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 14.dp, top = 12.dp)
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
                            Text(
                                text = stringResource(R.string.heat_grid_hint),
                                color = colors.text,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (effectiveFolderFilter == "ALL") {
                                    stringResource(R.string.heat_all_folders)
                                } else {
                                    localizedFolderName(effectiveFolderFilter)
                                },
                                color = colors.textMuted,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        if (targetRange == 0) {
                            val cellGap = 4.dp
                            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                val cellSize = ((maxWidth - axisWidth - axisSpacing - cellGap * 11) / 12f)
                                    .coerceIn(16.dp, 26.dp)
                                val colPitch = cellSize + cellGap
                                val totalGridWidth = cellSize * 12 + cellGap * 11

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    HeatWeekdayAxis(
                                        labels = weekdayLabels,
                                        axisWidth = axisWidth,
                                        axisSpacing = axisSpacing,
                                        headerSpacerHeight = monthHeaderHeight + headerToGridGap,
                                        cellSize = cellSize,
                                        cellGap = cellGap
                                    )

                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .horizontalScroll(matrixScroll)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(totalGridWidth)
                                                .height(monthHeaderHeight)
                                        ) {
                                            rollingGrid.monthLabels.forEach { mLabel ->
                                                Text(
                                                    text = mLabel.label,
                                                    color = colors.textMuted,
                                                    fontSize = 11.sp,
                                                    lineHeight = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    style = TextStyle(
                                                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                                                    ),
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    modifier = Modifier
                                                        .align(Alignment.CenterStart)
                                                        .offset {
                                                            IntOffset(
                                                                (colPitch * mLabel.columnIndex).roundToPx(),
                                                                0
                                                            )
                                                        }
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(headerToGridGap))

                                        Row(
                                            modifier = Modifier.width(totalGridWidth),
                                            horizontalArrangement = Arrangement.spacedBy(cellGap)
                                        ) {
                                            rollingGrid.columns.forEach { col ->
                                                Column(
                                                    modifier = Modifier.width(cellSize),
                                                    verticalArrangement = Arrangement.spacedBy(cellGap)
                                                ) {
                                                    col.dayKeys.forEach { dayKeyOrNull ->
                                                        HeatDayCell(
                                                            dayKey = dayKeyOrNull,
                                                            count = dayKeyOrNull?.let { completedByDay[it]?.size ?: 0 } ?: 0,
                                                            isFuture = dayKeyOrNull != null && dayKeyOrNull > todayKey,
                                                            isSelected = dayKeyOrNull != null && dayKeyOrNull == selectedDayKey,
                                                            cellSize = cellSize,
                                                            cornerRadius = 5.dp,
                                                            onSelect = { selectedDayKey = it }
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            val cellSize = 14.dp
                            val cellGap = 3.dp
                            val monthGap = 10.dp

                            LaunchedEffect(targetRange, currentMonth, yearMonthBlocks) {
                                val maxVal = snapshotFlow { matrixScroll.maxValue }
                                    .first { it < Int.MAX_VALUE }
                                val monthGapPx = with(density) { monthGap.toPx() }
                                val cellPx = with(density) { cellSize.toPx() }
                                val gapPx = with(density) { cellGap.toPx() }
                                var offsetPx = 0f
                                for (block in yearMonthBlocks) {
                                    if (block.month >= currentMonth) break
                                    val w = block.weeks.size
                                    val blockPx = cellPx * w + gapPx * (w - 1)
                                    offsetPx += blockPx + monthGapPx
                                }
                                val targetPx = (offsetPx - cellPx * 2f).roundToInt().coerceIn(0, maxVal)
                                matrixScroll.scrollTo(targetPx)
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top
                            ) {
                                HeatWeekdayAxis(
                                    labels = weekdayLabels,
                                    axisWidth = axisWidth,
                                    axisSpacing = axisSpacing,
                                    headerSpacerHeight = monthHeaderHeight + headerToGridGap,
                                    cellSize = cellSize,
                                    cellGap = cellGap
                                )

                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .horizontalScroll(matrixScroll),
                                    horizontalArrangement = Arrangement.spacedBy(monthGap)
                                ) {
                                    yearMonthBlocks.forEach { monthBlock ->
                                        val weekCount = monthBlock.weeks.size
                                        val blockWidth = cellSize * weekCount + cellGap * (weekCount - 1)
                                        Column(modifier = Modifier.width(blockWidth)) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(monthHeaderHeight),
                                                contentAlignment = Alignment.CenterStart
                                            ) {
                                                Text(
                                                    text = monthBlock.label,
                                                    color = if (monthBlock.month == currentMonth) colors.flash else colors.textMuted,
                                                    fontSize = 11.sp,
                                                    lineHeight = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    style = TextStyle(
                                                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                                                    ),
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }

                                            Spacer(modifier = Modifier.height(headerToGridGap))

                                            Row(horizontalArrangement = Arrangement.spacedBy(cellGap)) {
                                                monthBlock.weeks.forEach { weekCol ->
                                                    Column(
                                                        modifier = Modifier.width(cellSize),
                                                        verticalArrangement = Arrangement.spacedBy(cellGap)
                                                    ) {
                                                        weekCol.dayKeys.forEach { dayKeyOrNull ->
                                                            HeatDayCell(
                                                                dayKey = dayKeyOrNull,
                                                                count = dayKeyOrNull?.let { completedByDay[it]?.size ?: 0 } ?: 0,
                                                                isFuture = dayKeyOrNull != null && dayKeyOrNull > todayKey,
                                                                isSelected = dayKeyOrNull != null && dayKeyOrNull == selectedDayKey,
                                                                cellSize = cellSize,
                                                                cornerRadius = 3.5.dp,
                                                                onSelect = { selectedDayKey = it }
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

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.heat_legend_label),
                                color = colors.textMuted,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = "0",
                                    color = colors.textMuted,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                listOf(colors.hm0, colors.hm1, colors.hm2, colors.hm3, colors.hm4).forEachIndexed { idx, c ->
                                    Box(
                                        modifier = Modifier
                                            .size(13.dp)
                                            .clip(RoundedCornerShape(3.5.dp))
                                            .background(c)
                                            .border(
                                                width = if (idx == 0) 1.dp else 0.dp,
                                                color = if (idx == 0) colors.hmBorder else Color.Transparent,
                                                shape = RoundedCornerShape(3.5.dp)
                                            )
                                    )
                                }
                                Text(
                                    text = "7+",
                                    color = colors.textMuted,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            item(key = "selected_day_detail") {
                val avgMins = remember(selectedDayDone) {
                    if (selectedDayDone.isEmpty()) 0
                    else selectedDayDone.map { SnapDateHelper.durationMinutes(it) }.average().toInt()
                }
                val dayThumbCandidates = remember(selectedDayDone) {
                    selectedDayDone.mapNotNull { t ->
                        val p = if (!t.afterImageUri.isNullOrBlank()) t.afterImageUri else t.beforeImageUri
                        p?.takeIf { it.isNotBlank() }
                    }.take(8)
                }
                val dayThumbs = rememberExistingFiles(dayThumbCandidates, maxCount = 4)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, top = 10.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(colors.surface)
                        .border(1.dp, colors.border, RoundedCornerShape(22.dp))
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = SnapDateHelper.formatLocalizedDate(context, selectedDayKey),
                                color = colors.text,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = when {
                                    isLoading -> stringResource(R.string.heat_loading)
                                    selectedDayDone.isEmpty() -> stringResource(R.string.heat_day_empty)
                                    else -> stringResource(
                                        R.string.heat_day_summary,
                                        pluralStringResource(R.plurals.count_done_tasks, selectedDayDone.size, selectedDayDone.size),
                                        pluralStringResource(R.plurals.unit_minutes, avgMins, avgMins)
                                    )
                                },
                                color = colors.textSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        Box(
                            modifier = Modifier
                                .width(96.dp)
                                .height(36.dp)
                                .clip(CircleShape)
                                .background(colors.elevated)
                                .border(1.dp, colors.border, CircleShape)
                                .clickable(role = Role.Button) { onOpenCalendar(selectedDayKey) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.heat_view_calendar),
                                color = colors.text,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (dayThumbs.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            dayThumbs.forEach { file ->
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(file)
                                        .size(160)
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(10.dp)),
                                    contentScale = ContentScale.Crop
                                )
                            }
                        }
                    }
                }
            }

            item(key = "time_of_day_chart") {
                val peak = timeSlots.maxByOrNull { it.count }
                val hasCompletedAny = completedFiltered.isNotEmpty()

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, top = 10.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(colors.surface)
                        .border(1.dp, colors.border, RoundedCornerShape(22.dp))
                        .padding(16.dp)
                ) {
                    Text(
                        text = stringResource(R.string.heat_peak_title),
                        color = colors.text,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = if (hasCompletedAny && peak != null) {
                            stringResource(R.string.heat_peak_summary, stringResource(peak.labelRes), peak.percent)
                        } else {
                            stringResource(R.string.heat_peak_empty)
                        },
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        timeSlots.forEach { slot ->
                            val isPeak = hasCompletedAny && peak?.labelRes == slot.labelRes && slot.count > 0
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = stringResource(slot.labelRes),
                                    color = if (isPeak) colors.text else colors.textSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = if (isPeak) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.width(88.dp)
                                )

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(10.dp)
                                        .clip(CircleShape)
                                        .background(colors.elevated)
                                ) {
                                    if (slot.percent > 0) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth((slot.percent / 100f).coerceIn(0.06f, 1f))
                                                .fillMaxHeight()
                                                .clip(CircleShape)
                                                .background(if (isPeak) colors.hm4 else colors.hm2)
                                        )
                                    }
                                }

                                Text(
                                    text = "${slot.percent}%",
                                    color = if (isPeak) colors.text else colors.textMuted,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.width(38.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeatWeekdayAxis(
    labels: List<String>,
    axisWidth: Dp,
    axisSpacing: Dp,
    headerSpacerHeight: Dp,
    cellSize: Dp,
    cellGap: Dp
) {
    val colors = MaterialTheme.snapColors
    Column(
        modifier = Modifier.padding(end = axisSpacing),
        verticalArrangement = Arrangement.spacedBy(cellGap)
    ) {
        Spacer(modifier = Modifier.height(headerSpacerHeight))
        labels.forEach { label ->
            Box(
                modifier = Modifier
                    .width(axisWidth)
                    .height(cellSize),
                contentAlignment = Alignment.CenterEnd
            ) {
                if (label.isNotEmpty()) {
                    Text(
                        text = label,
                        color = colors.textMuted,
                        fontSize = 10.sp,
                        lineHeight = 11.sp,
                        fontWeight = FontWeight.Bold,
                        style = TextStyle(
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun HeatDayCell(
    dayKey: Long?,
    count: Int,
    isFuture: Boolean,
    isSelected: Boolean,
    cellSize: Dp,
    cornerRadius: Dp,
    onSelect: (Long) -> Unit
) {
    if (dayKey == null) {
        Spacer(modifier = Modifier.size(cellSize))
        return
    }
    val colors = MaterialTheme.snapColors
    val fill = when {
        count <= 0 -> colors.hm0
        count <= 2 -> colors.hm1
        count <= 4 -> colors.hm2
        count <= 6 -> colors.hm3
        else -> colors.hm4
    }
    val cellShape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = Modifier
            .size(cellSize)
            .alpha(if (isFuture) 0.32f else 1f)
            .clip(cellShape)
            .background(fill)
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = when {
                    isSelected -> colors.text
                    count == 0 -> colors.hmBorder
                    else -> Color.Transparent
                },
                shape = cellShape
            )
            .clickable(enabled = !isFuture) {
                onSelect(dayKey)
            }
    )
}

private fun computeTimeSlotBuckets(completedTasks: List<Task>): List<TimeSlotBucket> {
    var morning = 0
    var afternoon = 0
    var evening = 0
    var lateNight = 0
    val cal = Calendar.getInstance()
    completedTasks.forEach { t ->
        cal.timeInMillis = t.completedAt ?: t.createdAt
        when (cal.get(Calendar.HOUR_OF_DAY)) {
            in 6..11 -> morning++
            in 12..17 -> afternoon++
            in 18..21 -> evening++
            else -> lateNight++
        }
    }
    val total = completedTasks.size.coerceAtLeast(1)
    val hasAny = completedTasks.isNotEmpty()
    return listOf(
        TimeSlotBucket(com.snaptask.app.R.string.heat_slot_morning, morning, if (hasAny) ((morning * 100f) / total).toInt() else 0),
        TimeSlotBucket(com.snaptask.app.R.string.heat_slot_afternoon, afternoon, if (hasAny) ((afternoon * 100f) / total).toInt() else 0),
        TimeSlotBucket(com.snaptask.app.R.string.heat_slot_evening, evening, if (hasAny) ((evening * 100f) / total).toInt() else 0),
        TimeSlotBucket(com.snaptask.app.R.string.heat_slot_night, lateNight, if (hasAny) ((lateNight * 100f) / total).toInt() else 0)
    )
}
