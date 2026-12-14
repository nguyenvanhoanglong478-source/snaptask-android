package com.snaptask.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.snaptask.app.domain.model.Task
import com.snaptask.app.ui.theme.SnapTaskIcons
import com.snaptask.app.ui.theme.snapColors
import java.util.Calendar
import kotlinx.coroutines.delay

enum class DockTab(val label: String, val shortLabel: String) {
    TODAY("Hôm nay", "Hôm nay"),
    CALENDAR("Lịch & Nhiệt độ", "Lịch"),
    BOARD("Bảng tiến độ", "Bảng"),
    FOLDERS("Thư mục", "Thư mục")
}

// Vermilion Paper flat editorial bottom rail with a protruding centered Vermilion shutter button.
@Composable
fun FloatingBottomDock(
    activeTab: DockTab,
    onSelectTab: (DockTab) -> Unit,
    onShutterClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.snapColors
    val shutterInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.BottomCenter
    ) {
        // Flat editorial rail anchored cleanly at the bottom edge.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.dock)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(colors.border)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .height(64.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DockRailTab(
                    icon = SnapTaskIcons.Today,
                    label = DockTab.TODAY.shortLabel,
                    contentDesc = DockTab.TODAY.label,
                    selected = activeTab == DockTab.TODAY,
                    onClick = { onSelectTab(DockTab.TODAY) },
                    modifier = Modifier.weight(1f)
                )
                DockRailTab(
                    icon = SnapTaskIcons.Calendar,
                    label = DockTab.CALENDAR.shortLabel,
                    contentDesc = DockTab.CALENDAR.label,
                    selected = activeTab == DockTab.CALENDAR,
                    onClick = { onSelectTab(DockTab.CALENDAR) },
                    modifier = Modifier.weight(1f)
                )

                // Center slot reserved for the raised shutter circle.
                Spacer(modifier = Modifier.width(72.dp))

                DockRailTab(
                    icon = SnapTaskIcons.Board,
                    label = DockTab.BOARD.shortLabel,
                    contentDesc = DockTab.BOARD.label,
                    selected = activeTab == DockTab.BOARD,
                    onClick = { onSelectTab(DockTab.BOARD) },
                    modifier = Modifier.weight(1f)
                )
                DockRailTab(
                    icon = SnapTaskIcons.Folder,
                    label = DockTab.FOLDERS.shortLabel,
                    contentDesc = DockTab.FOLDERS.label,
                    selected = activeTab == DockTab.FOLDERS,
                    onClick = { onSelectTab(DockTab.FOLDERS) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Raised centered Vermilion Red Shutter Button with warm paper halo ring.
        Box(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(bottom = 22.dp)
                .pressScale(shutterInteraction, pressedScale = 0.92f)
                .size(58.dp)
                .shadow(
                    elevation = 10.dp,
                    shape = CircleShape,
                    ambientColor = colors.flash.copy(alpha = 0.45f),
                    spotColor = colors.flash.copy(alpha = 0.45f)
                )
                .clip(CircleShape)
                .background(colors.bg)
                .padding(4.dp)
                .clip(CircleShape)
                .background(colors.flash)
                .clickable(
                    interactionSource = shutterInteraction,
                    indication = null,
                    role = Role.Button,
                    onClickLabel = "Chụp việc mới",
                    onClick = onShutterClick
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = SnapTaskIcons.Camera,
                contentDescription = "Chụp việc mới",
                tint = colors.onFlash,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
private fun DockRailTab(
    icon: ImageVector,
    label: String,
    contentDesc: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.snapColors
    val interaction = remember { MutableInteractionSource() }
    val tintColor by animateColorAsState(
        targetValue = if (selected) colors.flash else colors.textMuted,
        animationSpec = tween(durationMillis = 180),
        label = "DockRailTint"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.08f else 1f,
        animationSpec = SnapMotion.ToggleSpring,
        label = "DockRailScale"
    )

    Column(
        modifier = modifier
            .pressScale(interaction, pressedScale = 0.94f)
            .clip(RoundedCornerShape(14.dp))
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Tab,
                onClickLabel = contentDesc,
                onClick = onClick
            )
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDesc,
            tint = tintColor,
            modifier = Modifier
                .size(21.dp)
                .graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                }
        )
        Text(
            text = label,
            color = tintColor,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// Equal-column segmented control with smooth animated active selection.
@Composable
fun SnapSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.snapColors

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.elevated)
            .border(1.dp, colors.border, RoundedCornerShape(14.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEachIndexed { idx, label ->
            val selected = idx == selectedIndex
            val interaction = remember { MutableInteractionSource() }
            val bgColor by animateColorAsState(
                targetValue = if (selected) colors.surface else Color.Transparent,
                animationSpec = tween(180),
                label = "SegBg"
            )
            val txtColor by animateColorAsState(
                targetValue = if (selected) colors.text else colors.textSecondary,
                animationSpec = tween(180),
                label = "SegTxt"
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(36.dp)
                    .pressScale(interaction, pressedScale = 0.97f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(bgColor)
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        role = Role.Tab
                    ) { onSelect(idx) }
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = txtColor,
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun RoundIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = 22.dp,
    containerColor: Color = MaterialTheme.snapColors.surface,
    contentColor: Color = MaterialTheme.snapColors.text,
    enabled: Boolean = true
) {
    val colors = MaterialTheme.snapColors
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .pressScale(interaction, pressedScale = 0.92f, enabled = enabled)
            .size(size)
            .alpha(if (enabled) 1f else 0.35f)
            .clip(CircleShape)
            .background(containerColor)
            .border(1.dp, colors.border, CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = contentColor,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun SquareIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
    iconSize: Dp = 16.dp,
    containerColor: Color = MaterialTheme.snapColors.elevated,
    contentColor: Color = MaterialTheme.snapColors.text,
    enabled: Boolean = true
) {
    val colors = MaterialTheme.snapColors
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .pressScale(interaction, pressedScale = 0.92f, enabled = enabled)
            .size(size)
            .alpha(if (enabled) 1f else 0.32f)
            .clip(RoundedCornerShape(11.dp))
            .background(containerColor)
            .border(1.dp, colors.border, RoundedCornerShape(11.dp))
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = contentColor,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun SnapSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.snapColors
    val interaction = remember { MutableInteractionSource() }
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 21.dp else 3.dp,
        animationSpec = androidx.compose.animation.core.spring(
            dampingRatio = 0.72f,
            stiffness = androidx.compose.animation.core.Spring.StiffnessMedium
        ),
        label = "SnapSwitchThumb"
    )
    val trackColor by animateColorAsState(
        targetValue = if (checked) colors.flash else colors.elevated,
        animationSpec = tween(180),
        label = "SnapSwitchTrack"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) colors.onFlash else colors.textSecondary,
        animationSpec = tween(180),
        label = "SnapSwitchKnob"
    )

    Box(
        modifier = modifier
            .pressScale(interaction, pressedScale = 0.94f)
            .width(46.dp)
            .height(28.dp)
            .clip(CircleShape)
            .background(trackColor)
            .border(1.dp, if (checked) Color.Transparent else colors.border, CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Switch,
                onClickLabel = contentDescription,
                onClick = { onCheckedChange(!checked) }
            ),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(20.dp)
                .clip(CircleShape)
                .background(thumbColor)
        )
    }
}

@Composable
fun SnapCheckbox(
    checked: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.snapColors
    val bgColor by animateColorAsState(
        targetValue = if (checked) colors.flash else Color.Transparent,
        animationSpec = tween(170),
        label = "SnapCheckBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) colors.flash else colors.textMuted,
        animationSpec = tween(170),
        label = "SnapCheckBorder"
    )
    val checkScale by animateFloatAsState(
        targetValue = if (checked) 1f else 0.4f,
        animationSpec = SnapMotion.ToggleSpring,
        label = "SnapCheckScale"
    )

    Box(
        modifier = modifier
            .size(22.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(bgColor)
            .border(
                width = 2.dp,
                color = borderColor,
                shape = RoundedCornerShape(7.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        if (checked) {
            Icon(
                imageVector = SnapTaskIcons.Check,
                contentDescription = null,
                tint = colors.onFlash,
                modifier = Modifier
                    .size(14.dp)
                    .graphicsLayer {
                        scaleX = checkScale
                        scaleY = checkScale
                    }
            )
        }
    }
}

object SnapDateHelper {

    fun dayKey(timeMillis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = timeMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun taskAnchorMillis(task: Task): Long {
        return when {
            task.isCompleted && task.completedAt != null -> task.completedAt
            task.reminderTime != null -> task.reminderTime
            task.dueDate != null -> task.dueDate
            else -> task.createdAt
        }
    }

    fun isSameDay(aMillis: Long, bMillis: Long): Boolean {
        val a = Calendar.getInstance().apply { timeInMillis = aMillis }
        val b = Calendar.getInstance().apply { timeInMillis = bMillis }
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
    }

    fun vietnameseWeekdayFull(dayOfWeek: Int): String = when (dayOfWeek) {
        Calendar.MONDAY -> "Thứ Hai"
        Calendar.TUESDAY -> "Thứ Ba"
        Calendar.WEDNESDAY -> "Thứ Tư"
        Calendar.THURSDAY -> "Thứ Năm"
        Calendar.FRIDAY -> "Thứ Sáu"
        Calendar.SATURDAY -> "Thứ Bảy"
        Calendar.SUNDAY -> "Chủ Nhật"
        else -> "Hôm nay"
    }

    fun vietnameseWeekdayShort(dayOfWeek: Int): String = when (dayOfWeek) {
        Calendar.MONDAY -> "T2"
        Calendar.TUESDAY -> "T3"
        Calendar.WEDNESDAY -> "T4"
        Calendar.THURSDAY -> "T5"
        Calendar.FRIDAY -> "T6"
        Calendar.SATURDAY -> "T7"
        Calendar.SUNDAY -> "CN"
        else -> "T2"
    }

    fun formatVietnameseDate(timeMillis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = timeMillis }
        val wd = vietnameseWeekdayFull(cal.get(Calendar.DAY_OF_WEEK))
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val month = cal.get(Calendar.MONTH) + 1
        return "$wd, $day tháng $month"
    }

    fun durationMinutes(task: Task): Int {
        val end = task.completedAt ?: return 1
        return (((end - task.createdAt) / 60000L).toInt()).coerceAtLeast(1)
    }

    // Returns Pair(currentStreakDays, bestStreakDays) from completed tasks.
    fun computeStreaks(tasks: List<Task>): Pair<Int, Int> {
        val completedDays = tasks
            .filter { it.isCompleted }
            .map { dayKey(it.completedAt ?: it.createdAt) }
            .toSortedSet()

        if (completedDays.isEmpty()) return Pair(0, 0)

        val oneDayMs = 86_400_000L
        var best = 1
        var run = 1
        val sorted = completedDays.toList()
        for (i in 1 until sorted.size) {
            val diffDays = Math.round((sorted[i] - sorted[i - 1]).toDouble() / oneDayMs)
            if (diffDays == 1L) {
                run++
                if (run > best) best = run
            } else if (diffDays > 1L) {
                run = 1
            }
        }

        val todayKey = dayKey(System.currentTimeMillis())
        val yesterdayCal = Calendar.getInstance().apply {
            timeInMillis = todayKey
            add(Calendar.DAY_OF_YEAR, -1)
        }
        val yesterdayKey = dayKey(yesterdayCal.timeInMillis)

        var cursor = when {
            todayKey in completedDays -> todayKey
            yesterdayKey in completedDays -> yesterdayKey
            else -> return Pair(0, best)
        }

        var current = 0
        val cal = Calendar.getInstance()
        while (cursor in completedDays) {
            current++
            cal.timeInMillis = cursor
            cal.add(Calendar.DAY_OF_YEAR, -1)
            cursor = dayKey(cal.timeInMillis)
        }

        return Pair(current, maxOf(best, current))
    }
}

/**
 * Emits an updated epoch timestamp immediately when lifecycle enters STARTED
 * and at most once per [intervalMs] while active, avoiding per-frame allocations.
 */
@Composable
fun rememberLifecycleTickerMillis(intervalMs: Long = 30_000L): Long {
    val lifecycleOwner = LocalLifecycleOwner.current
    var nowBucket by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(lifecycleOwner, intervalMs) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            nowBucket = System.currentTimeMillis()
            while (true) {
                delay(intervalMs)
                nowBucket = System.currentTimeMillis()
            }
        }
    }
    return nowBucket
}
