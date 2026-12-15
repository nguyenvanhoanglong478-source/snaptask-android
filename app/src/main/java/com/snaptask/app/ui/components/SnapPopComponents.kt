package com.snaptask.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.snaptask.app.domain.model.Task
import com.snaptask.app.ui.theme.SnapTaskIcons
import com.snaptask.app.ui.theme.snapColors
import java.util.Calendar
import kotlin.math.abs
import kotlinx.coroutines.delay

enum class DockTab(val label: String, val shortLabel: String) {
    TODAY("Hôm nay", "Hôm nay"),
    CALENDAR("Lịch & Nhiệt độ", "Lịch"),
    BOARD("Bảng tiến độ", "Bảng"),
    FOLDERS("Thư mục", "Thư mục")
}

/**
 * Stationary Floating Liquid Glass Dock Capsule.
 *
 * Single GPU backdrop pass on the outer capsule + one persistent spring-gliding selection droplet
 * animated purely via `graphicsLayer { translationX }`. Never remounts or compiles a RuntimeShader
 * on tab tap -> locked 60/120fps zero-jitter tab switching.
 */
@Composable
fun FloatingBottomDock(
    activeTab: DockTab,
    onSelectTab: (DockTab) -> Unit,
    onShutterClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.snapColors
    val density = LocalDensity.current
    val shutterInteraction = remember { MutableInteractionSource() }
    val dockShape = RoundedCornerShape(32.dp)
    val shutterSlotWidth = 56.dp

    var dockRippleTrigger by remember { mutableIntStateOf(0) }
    var dockRippleOriginX by remember { mutableFloatStateOf(0.5f) }
    var previousTab by remember { mutableStateOf(activeTab) }

    LaunchedEffect(activeTab) {
        if (activeTab != previousTab) {
            previousTab = activeTab
            dockRippleOriginX = when (activeTab) {
                DockTab.TODAY -> 0.12f
                DockTab.CALENDAR -> 0.31f
                DockTab.BOARD -> 0.69f
                DockTab.FOLDERS -> 0.88f
            }
            dockRippleTrigger++
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .height(64.dp)
                .shadow(
                    elevation = 16.dp,
                    shape = dockShape,
                    ambientColor = Color(0x26000000),
                    spotColor = Color(0x36000000)
                )
                .liquidGlass(
                    shape = dockShape,
                    tone = GlassTone.Dock,
                    borderWidth = 0.75.dp,
                    useBackdrop = true,
                    rippleTrigger = dockRippleTrigger,
                    rippleOriginX = dockRippleOriginX
                )
                .padding(horizontal = 5.dp, vertical = 5.dp)
        ) {
            val tabWidth = ((maxWidth - shutterSlotWidth) / 4f).coerceAtLeast(48.dp)
            val targetOffsetDp = when (activeTab) {
                DockTab.TODAY -> 0.dp
                DockTab.CALENDAR -> tabWidth
                DockTab.BOARD -> tabWidth * 2 + shutterSlotWidth
                DockTab.FOLDERS -> tabWidth * 3 + shutterSlotWidth
            }
            val targetOffsetPx = with(density) { targetOffsetDp.toPx() }
            val indicatorAnim = remember { Animatable(targetOffsetPx) }
            val isFirstDockLayout = remember { mutableStateOf(true) }

            LaunchedEffect(targetOffsetPx) {
                if (isFirstDockLayout.value) {
                    indicatorAnim.snapTo(targetOffsetPx)
                    isFirstDockLayout.value = false
                } else {
                    indicatorAnim.animateTo(
                        targetValue = targetOffsetPx,
                        animationSpec = SnapMotion.DropletDockSpring
                    )
                }
            }

            // Persistent gliding water-droplet selection lens: stretches gently with horizontal glide
            // velocity, flashes spreading liquid light on tab switch, and settles smoothly purely in graphicsLayer.
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(tabWidth)
                    .graphicsLayer {
                        val speedNorm = (abs(indicatorAnim.velocity) / 2800f).coerceIn(0f, 0.28f)
                        translationX = indicatorAnim.value
                        scaleX = 1f + speedNorm * 0.62f
                        scaleY = 1f - speedNorm * 0.26f
                    }
                    .liquidGlass(
                        shape = RoundedCornerShape(26.dp),
                        tone = GlassTone.Selected,
                        useBackdrop = false,
                        rippleTrigger = dockRippleTrigger,
                        rippleOriginX = 0.5f
                    )
            )

            // Foreground tab items + centered Vermilion crystal shutter
            Row(
                modifier = Modifier.fillMaxSize(),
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

                // Symmetrical centered Vermilion Liquid Glass Shutter (zero nested backdrop pass so
                // FloatingBottomDock never nests a second GraphicsLayer/RuntimeShader inside the outer capsule).
                Box(
                    modifier = Modifier
                        .width(shutterSlotWidth)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .shadow(
                                elevation = 8.dp,
                                shape = CircleShape,
                                ambientColor = colors.flash.copy(alpha = 0.45f),
                                spotColor = colors.flash.copy(alpha = 0.48f)
                            )
                            .liquidGlass(
                                shape = CircleShape,
                                tone = GlassTone.Accent,
                                interactionSource = shutterInteraction,
                                pressedScale = 0.91f,
                                borderWidth = 0.85.dp,
                                useBackdrop = false
                            )
                            .clickable(
                                interactionSource = shutterInteraction,
                                indication = null,
                                role = Role.Button,
                                onClickLabel = "Chụp việc mới",
                                onClick = {
                                    dockRippleOriginX = 0.5f
                                    dockRippleTrigger++
                                    onShutterClick()
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = SnapTaskIcons.Camera,
                            contentDescription = "Chụp việc mới",
                            tint = Color(0xFFFFFDF9),
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }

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
    val activeTint = if (colors.isDark) Color(0xFFFFD8CF) else colors.flash
    val inactiveTint = if (colors.isDark) Color(0xD9F7F3EC) else Color(0xFF4F4A43)

    val tintColor by animateColorAsState(
        targetValue = if (selected) activeTint else inactiveTint,
        animationSpec = tween(durationMillis = 150),
        label = "DockRailTint"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.07f else 1f,
        animationSpec = SnapMotion.DropletPressSpring,
        label = "DockRailScale"
    )

    Column(
        modifier = modifier
            .fillMaxHeight()
            .semantics(mergeDescendants = true) { this.selected = selected }
            .pressScale(interaction, pressedScale = 0.93f)
            .clip(RoundedCornerShape(24.dp))
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Tab,
                onClickLabel = contentDesc,
                onClick = onClick
            )
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDesc,
            tint = tintColor,
            modifier = Modifier
                .size(19.dp)
                .graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                }
        )
        Text(
            text = label,
            color = tintColor,
            fontSize = 10.5.sp,
            lineHeight = 12.sp,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}

// Equal-column Liquid Glass segmented control with tactile active pill.
@Composable
fun SnapSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.snapColors
    val outerShape = RoundedCornerShape(16.dp)
    val innerShape = RoundedCornerShape(12.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlass(shape = outerShape, tone = GlassTone.Neutral, useBackdrop = false)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEachIndexed { idx, label ->
            val selected = idx == selectedIndex
            val interaction = remember { MutableInteractionSource() }
            val activeSegTint = if (colors.isDark) Color(0xFFFFD8CF) else colors.flash
            val txtColor by animateColorAsState(
                targetValue = if (selected) activeSegTint else colors.textSecondary,
                animationSpec = tween(150),
                label = "SegTxt"
            )
            val segmentModifier = if (selected) {
                Modifier.liquidGlass(
                    shape = innerShape,
                    tone = GlassTone.Selected,
                    interactionSource = interaction,
                    pressedScale = 0.97f,
                    useBackdrop = false
                )
            } else {
                Modifier
                    .pressScale(interaction, pressedScale = 0.97f)
                    .clip(innerShape)
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 42.dp)
                    .semantics { this.selected = selected }
                    .then(segmentModifier)
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        role = Role.Tab
                    ) { onSelect(idx) }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = txtColor,
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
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
    iconSize: Dp = 21.dp,
    containerColor: Color = Color.Unspecified,
    contentColor: Color = MaterialTheme.snapColors.text,
    tone: GlassTone = GlassTone.Neutral,
    enabled: Boolean = true,
    enforceMinTouchTarget: Boolean = true
) {
    val colors = MaterialTheme.snapColors
    val interaction = remember { MutableInteractionSource() }
    val resolvedTone = when {
        tone != GlassTone.Neutral -> tone
        containerColor == colors.flash -> GlassTone.Accent
        containerColor == colors.urgent || containerColor == colors.urgentSoft -> GlassTone.Urgent
        else -> GlassTone.Neutral
    }

    Box(
        modifier = modifier
            .then(if (enforceMinTouchTarget) Modifier.minimumInteractiveComponentSize() else Modifier)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClickLabel = contentDescription,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .liquidGlass(
                    shape = CircleShape,
                    tone = resolvedTone,
                    interactionSource = interaction,
                    pressedScale = 0.92f,
                    enabled = enabled,
                    useBackdrop = false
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
}

@Composable
fun SquareIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
    iconSize: Dp = 16.dp,
    containerColor: Color = Color.Unspecified,
    contentColor: Color = MaterialTheme.snapColors.text,
    tone: GlassTone = GlassTone.Neutral,
    enabled: Boolean = true,
    enforceMinTouchTarget: Boolean = true
) {
    val colors = MaterialTheme.snapColors
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(12.dp)
    val resolvedTone = when {
        tone != GlassTone.Neutral -> tone
        containerColor == colors.flash -> GlassTone.Accent
        containerColor == colors.urgent || containerColor == colors.urgentSoft -> GlassTone.Urgent
        else -> GlassTone.Neutral
    }

    Box(
        modifier = modifier
            .then(if (enforceMinTouchTarget) Modifier.minimumInteractiveComponentSize() else Modifier)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClickLabel = contentDescription,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .liquidGlass(
                    shape = shape,
                    tone = resolvedTone,
                    interactionSource = interaction,
                    pressedScale = 0.92f,
                    enabled = enabled,
                    useBackdrop = false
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
        targetValue = if (checked) 21.dp else 4.dp,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "SnapSwitchThumb"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) colors.onFlash else colors.textSecondary,
        animationSpec = tween(160),
        label = "SnapSwitchKnob"
    )

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Switch,
                onClickLabel = contentDescription,
                onClick = { onCheckedChange(!checked) }
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(46.dp)
                .height(28.dp)
                .liquidGlass(
                    shape = CircleShape,
                    tone = if (checked) GlassTone.Accent else GlassTone.Neutral,
                    interactionSource = interaction,
                    pressedScale = 0.94f,
                    useBackdrop = false
                ),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .offset { IntOffset(thumbOffset.roundToPx(), 0) }
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(thumbColor)
            )
        }
    }
}

@Composable
fun SnapCheckbox(
    checked: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.snapColors
    val shape = RoundedCornerShape(8.dp)
    val checkScale by animateFloatAsState(
        targetValue = if (checked) 1f else 0.4f,
        animationSpec = SnapMotion.ToggleSpring,
        label = "SnapCheckScale"
    )

    Box(
        modifier = modifier
            .size(24.dp)
            .then(
                if (checked) {
                    Modifier.liquidGlass(shape = shape, tone = GlassTone.Accent, useBackdrop = false)
                } else {
                    Modifier
                        .liquidGlass(shape = shape, tone = GlassTone.Neutral, useBackdrop = false)
                        .border(1.2.dp, colors.borderHighlight, shape)
                }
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
