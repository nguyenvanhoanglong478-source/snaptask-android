package com.snaptask.app.ui.screens.detail

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.snaptask.app.R
import com.snaptask.app.ui.components.localizedFolderName
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.snaptask.app.data.preferences.CustomFolder
import com.snaptask.app.data.preferences.RepeatCadence
import com.snaptask.app.domain.model.SubTask
import com.snaptask.app.domain.model.TaskPriority
import com.snaptask.app.ui.components.GlassTone
import com.snaptask.app.ui.components.RoundIconButton
import com.snaptask.app.ui.components.SnapCheckbox
import com.snaptask.app.ui.components.SnapMotion
import com.snaptask.app.ui.components.SnapSegmentedControl
import com.snaptask.app.ui.components.liquidGlass
import com.snaptask.app.ui.components.rememberLifecycleTickerMillis
import com.snaptask.app.ui.theme.SnapTaskIcons
import com.snaptask.app.ui.theme.snapColors
import com.snaptask.app.util.DateTimeUtils
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private class SplitLeftClipShape(private val fraction: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val safeFraction = if (fraction.isFinite()) fraction.coerceIn(0f, 1f) else 0.5f
        val w = if (size.width.isFinite() && size.width > 0f) size.width * safeFraction else 0f
        val h = if (size.height.isFinite() && size.height > 0f) size.height else 0f
        return Outline.Rectangle(Rect(0f, 0f, w, h))
    }
}

private class SplitRightClipShape(private val fraction: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val safeFraction = if (fraction.isFinite()) fraction.coerceIn(0f, 1f) else 0.5f
        val left = if (size.width.isFinite() && size.width > 0f) size.width * safeFraction else 0f
        val right = if (size.width.isFinite() && size.width > 0f) size.width else 0f
        val h = if (size.height.isFinite() && size.height > 0f) size.height else 0f
        return Outline.Rectangle(Rect(left, 0f, right, h))
    }
}

private val ExpandPhotoIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "ExpandPhoto",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).path(
        stroke = SolidColor(Color.White),
        strokeLineWidth = 2.0f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round
    ) {
        moveTo(15f, 4f); lineTo(20f, 4f); lineTo(20f, 9f)
        moveTo(9f, 20f); lineTo(4f, 20f); lineTo(4f, 15f)
        moveTo(20f, 4f); lineTo(14f, 10f)
        moveTo(4f, 20f); lineTo(10f, 14f)
    }.build()
}

@Composable
internal fun TaskDetailTopBar(
    isCompleted: Boolean,
    durationMinutes: Int,
    isPinned: Boolean,
    hasBefore: Boolean = false,
    hasAfter: Boolean,
    showMenu: Boolean,
    onBack: () -> Unit,
    onToggleCompleted: () -> Unit,
    onShowMenuChange: (Boolean) -> Unit,
    onTogglePinned: () -> Unit,
    onOpenReminderPicker: () -> Unit,
    onOpenBeforeCamera: () -> Unit = {},
    onOpenAfterCamera: () -> Unit,
    onOpenShareCard: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val colors = MaterialTheme.snapColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RoundIconButton(
            icon = SnapTaskIcons.ChevronLeft,
            contentDescription = stringResource(R.string.action_back),
            onClick = onBack
        )

        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.Center
        ) {
            val statusInteraction = remember { MutableInteractionSource() }
            if (isCompleted) {
                Box(
                    modifier = Modifier
                        .height(38.dp)
                        .liquidGlass(
                            shape = CircleShape,
                            tone = GlassTone.Accent,
                            interactionSource = statusInteraction,
                            pressedScale = 0.94f,
                            useBackdrop = false
                        )
                        .clickable(
                            interactionSource = statusInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = onToggleCompleted
                        )
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = SnapTaskIcons.Check,
                            contentDescription = null,
                            tint = colors.onFlash,
                            modifier = Modifier.size(15.dp)
                        )
                        val minsText = pluralStringResource(R.plurals.unit_minutes, durationMinutes, durationMinutes)
                        Text(
                            text = stringResource(R.string.detail_done_after, minsText),
                            color = colors.onFlash,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .height(38.dp)
                        .liquidGlass(
                            shape = CircleShape,
                            tone = GlassTone.Neutral,
                            interactionSource = statusInteraction,
                            pressedScale = 0.94f,
                            useBackdrop = false
                        )
                        .clickable(
                            interactionSource = statusInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = onToggleCompleted
                        )
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.detail_mark_done),
                        color = colors.text,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Box {
            RoundIconButton(
                icon = SnapTaskIcons.MoreHorizontal,
                contentDescription = stringResource(R.string.detail_options_cd),
                onClick = { onShowMenuChange(true) }
            )

            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = { onShowMenuChange(false) },
                modifier = Modifier
                    .background(colors.surface)
                    .border(1.dp, colors.border, RoundedCornerShape(14.dp))
            ) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = stringResource(
                                if (isPinned) R.string.detail_unpin_widget else R.string.detail_pin_widget
                            ),
                            color = colors.text,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = SnapTaskIcons.Pin,
                            contentDescription = null,
                            tint = colors.text,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    onClick = {
                        onShowMenuChange(false)
                        onTogglePinned()
                    }
                )
                DropdownMenuItem(
                    text = {
                        Text(
                            text = stringResource(R.string.detail_set_reminder),
                            color = colors.text,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = SnapTaskIcons.AlarmClock,
                            contentDescription = null,
                            tint = colors.text,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    onClick = {
                        onShowMenuChange(false)
                        onOpenReminderPicker()
                    }
                )
                DropdownMenuItem(
                    text = {
                        Text(
                            text = stringResource(
                                if (hasBefore) R.string.detail_retake_before_menu else R.string.detail_add_before_menu
                            ),
                            color = colors.text,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = SnapTaskIcons.Camera,
                            contentDescription = null,
                            tint = colors.text,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    onClick = {
                        onShowMenuChange(false)
                        onOpenBeforeCamera()
                    }
                )
                DropdownMenuItem(
                    text = {
                        Text(
                            text = stringResource(
                                if (hasAfter) R.string.detail_retake_after_menu else R.string.detail_take_after_menu
                            ),
                            color = colors.text,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = SnapTaskIcons.Retake,
                            contentDescription = null,
                            tint = colors.text,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    onClick = {
                        onShowMenuChange(false)
                        onOpenAfterCamera()
                    }
                )
                DropdownMenuItem(
                    text = {
                        Text(
                            text = stringResource(R.string.detail_open_share),
                            color = colors.text,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = SnapTaskIcons.ShareUp,
                            contentDescription = null,
                            tint = colors.text,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    onClick = {
                        onShowMenuChange(false)
                        onOpenShareCard()
                    }
                )
                DropdownMenuItem(
                    text = {
                        Text(
                            text = stringResource(R.string.detail_delete_confirm),
                            color = colors.urgent,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = SnapTaskIcons.Trash,
                            contentDescription = null,
                            tint = colors.urgent,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    onClick = {
                        onShowMenuChange(false)
                        onRequestDelete()
                    }
                )
            }
        }
    }
}

@Composable
internal fun TaskDetailMediaSection(
    hasBefore: Boolean,
    hasAfter: Boolean,
    beforeFile: File?,
    afterFile: File?,
    compareMode: Int,
    onCompareModeChange: (Int) -> Unit,
    splitFraction: Float,
    onSplitChange: (Float) -> Unit,
    isCardFlipped: Boolean,
    onToggleFlip: () -> Unit,
    onOpenBeforeCamera: () -> Unit = {},
    onOpenAfterCamera: () -> Unit,
    onOpenFullscreen: (showingAfter: Boolean) -> Unit
) {
    val colors = MaterialTheme.snapColors
    val context = LocalContext.current

    if (hasBefore && hasAfter && beforeFile != null && afterFile != null) {
        AnimatedContent(
            targetState = compareMode,
            transitionSpec = {
                SnapMotion.directionalOptionTransition(initialState, targetState)
            },
            label = "DetailCompareMode"
        ) { mode ->
            BeforeAfterComparisonBox(
                beforeFile = beforeFile,
                afterFile = afterFile,
                compareMode = mode,
                splitFraction = splitFraction,
                onSplitChange = onSplitChange,
                isCardFlipped = isCardFlipped,
                onToggleFlip = onToggleFlip,
                onRetakeAfter = onOpenAfterCamera,
                onOpenFullscreen = onOpenFullscreen
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        SnapSegmentedControl(
            options = listOf(
                stringResource(R.string.detail_cmp_split),
                stringResource(R.string.detail_cmp_side),
                stringResource(R.string.detail_cmp_flip)
            ),
            selectedIndex = compareMode,
            onSelect = onCompareModeChange
        )
        Spacer(modifier = Modifier.height(14.dp))
    } else if (hasBefore && beforeFile != null) {
        val cardInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(36.dp))
                .background(colors.surface)
                .border(1.dp, colors.border, RoundedCornerShape(36.dp))
                .clickable(
                    interactionSource = cardInteraction,
                    indication = null,
                    onClick = { onOpenFullscreen(false) }
                )
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(beforeFile)
                    .size(900)
                    .crossfade(true)
                    .build(),
                contentDescription = stringResource(R.string.detail_before_photo_cd),
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.55f to Color.Transparent,
                            1.0f to Color(0x990A0A09)
                        )
                    )
            )
            CompareBadgeTag(
                text = stringResource(R.string.label_before_caps),
                isAfter = false,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(14.dp)
            )
            ExpandPhotoButton(
                onClick = { onOpenFullscreen(false) },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(14.dp)
            )
            val captureAfterCardInteraction = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp)
                    .height(46.dp)
                    .liquidGlass(
                        shape = CircleShape,
                        tone = GlassTone.Accent,
                        interactionSource = captureAfterCardInteraction,
                        pressedScale = 0.95f,
                        useBackdrop = false
                    )
                    .clickable(
                        interactionSource = captureAfterCardInteraction,
                        indication = null,
                        role = Role.Button,
                        onClick = onOpenAfterCamera
                    )
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Icon(
                    imageVector = SnapTaskIcons.Camera,
                    contentDescription = null,
                    tint = colors.onFlash,
                    modifier = Modifier.size(17.dp)
                )
                Text(
                    text = stringResource(R.string.detail_take_after_menu),
                    color = colors.onFlash,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
    } else if (hasAfter && afterFile != null) {
        val cardInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(36.dp))
                .background(colors.surface)
                .border(1.dp, colors.border, RoundedCornerShape(36.dp))
                .clickable(
                    interactionSource = cardInteraction,
                    indication = null,
                    onClick = { onOpenFullscreen(true) }
                )
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(afterFile)
                    .size(900)
                    .crossfade(true)
                    .build(),
                contentDescription = stringResource(R.string.detail_after_photo_cd),
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            CompareBadgeTag(
                text = stringResource(R.string.label_after_caps),
                isAfter = true,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(14.dp)
            )
            ExpandPhotoButton(
                onClick = { onOpenFullscreen(true) },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(14.dp)
            )
            RetakeAfterPillButton(
                onClick = onOpenAfterCamera,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(14.dp)
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
    } else {
        val addBeforeInteraction = remember { MutableInteractionSource() }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .liquidGlass(
                    shape = RoundedCornerShape(22.dp),
                    tone = GlassTone.Neutral,
                    interactionSource = addBeforeInteraction,
                    pressedScale = 0.97f,
                    useBackdrop = false
                )
                .clickable(
                    interactionSource = addBeforeInteraction,
                    indication = null,
                    role = Role.Button,
                    onClick = onOpenBeforeCamera
                )
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(colors.flash.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = SnapTaskIcons.Camera,
                    contentDescription = null,
                    tint = colors.flash,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.detail_add_before_cta),
                    color = colors.text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = stringResource(R.string.detail_add_before_subtitle),
                    color = colors.textSecondary,
                    fontSize = 12.sp
                )
            }
            Icon(
                imageVector = SnapTaskIcons.ChevronRight,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(16.dp)
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
    }
}

@Composable
internal fun TaskDetailMetaChipsRow(
    currentPriority: TaskPriority,
    reminderTime: Long?,
    currentFolder: String,
    matchedFolder: CustomFolder?,
    onCyclePriority: () -> Unit,
    onOpenReminderPicker: () -> Unit,
    onFolderClick: () -> Unit
) {
    val colors = MaterialTheme.snapColors
    val selectedChipTint = if (colors.isDark) Color(0xFFFFD8CF) else colors.flash
    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val isUrgentPriority = currentPriority == TaskPriority.HIGH
        val prioInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .weight(1f)
                .height(40.dp)
                .liquidGlass(
                    shape = CircleShape,
                    tone = if (isUrgentPriority) GlassTone.Urgent else GlassTone.Neutral,
                    interactionSource = prioInteraction,
                    pressedScale = 0.94f,
                    useBackdrop = false
                )
                .clickable(
                    interactionSource = prioInteraction,
                    indication = null,
                    role = Role.Button,
                    onClick = onCyclePriority
                )
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = SnapTaskIcons.FlagPriority,
                    contentDescription = null,
                    tint = if (isUrgentPriority) colors.urgent else colors.text,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = stringResource(currentPriority.labelRes),
                    color = if (isUrgentPriority) colors.urgent else colors.text,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        val remUnsetLabel = stringResource(R.string.cam_remind_unset)
        val remShort = remember(reminderTime, remUnsetLabel) {
            reminderTime?.let { timeFormat.format(Date(it)) } ?: remUnsetLabel
        }
        val remInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .weight(1f)
                .height(40.dp)
                .liquidGlass(
                    shape = CircleShape,
                    tone = if (reminderTime != null) GlassTone.Selected else GlassTone.Neutral,
                    interactionSource = remInteraction,
                    pressedScale = 0.94f,
                    useBackdrop = false
                )
                .clickable(
                    interactionSource = remInteraction,
                    indication = null,
                    role = Role.Button,
                    onClick = onOpenReminderPicker
                )
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = SnapTaskIcons.Clock,
                    contentDescription = null,
                    tint = if (reminderTime != null) selectedChipTint else colors.text,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = remShort,
                    color = if (reminderTime != null) selectedChipTint else colors.text,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        val folderChipInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .weight(1f)
                .height(40.dp)
                .liquidGlass(
                    shape = CircleShape,
                    tone = GlassTone.Neutral,
                    interactionSource = folderChipInteraction,
                    pressedScale = 0.94f,
                    useBackdrop = false
                )
                .clickable(
                    interactionSource = folderChipInteraction,
                    indication = null,
                    role = Role.Button,
                    onClick = onFolderClick
                )
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(Color(matchedFolder?.colorHex ?: 0xFFCC321B))
                )
                Text(
                    text = localizedFolderName(currentFolder),
                    color = colors.text,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun TaskDetailScheduleRow(
    currentDueDate: Long?,
    isCompleted: Boolean,
    currentRepeat: RepeatCadence,
    onOpenDuePicker: () -> Unit,
    onClearDueDate: () -> Unit,
    onCycleRepeat: () -> Unit
) {
    val colors = MaterialTheme.snapColors
    val context = LocalContext.current
    val selectedChipTint = if (colors.isDark) Color(0xFFFFD8CF) else colors.flash
    val nowMillis = rememberLifecycleTickerMillis(intervalMs = 30_000L)
    val isTaskOverdue = DateTimeUtils.isOverdue(currentDueDate, isCompleted, nowMillis)
    val dueLabel = currentDueDate?.let { DateTimeUtils.formatDueLabel(context, it, nowMillis) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val dueInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .weight(1f)
                .height(40.dp)
                .liquidGlass(
                    shape = CircleShape,
                    tone = when {
                        isTaskOverdue -> GlassTone.Urgent
                        currentDueDate != null -> GlassTone.Selected
                        else -> GlassTone.Neutral
                    },
                    interactionSource = dueInteraction,
                    pressedScale = 0.95f,
                    useBackdrop = false
                )
                .clickable(
                    interactionSource = dueInteraction,
                    indication = null,
                    role = Role.Button,
                    onClick = onOpenDuePicker
                )
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = SnapTaskIcons.Calendar,
                    contentDescription = null,
                    tint = when {
                        isTaskOverdue -> colors.urgent
                        currentDueDate != null -> selectedChipTint
                        else -> colors.textSecondary
                    },
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = when {
                        isTaskOverdue && dueLabel != null -> stringResource(R.string.detail_due_overdue, dueLabel)
                        dueLabel != null -> stringResource(R.string.detail_due_set, dueLabel)
                        else -> stringResource(R.string.detail_due_unset)
                    },
                    color = when {
                        isTaskOverdue -> colors.urgent
                        currentDueDate != null -> selectedChipTint
                        else -> colors.text
                    },
                    fontSize = 12.sp,
                    fontWeight = if (isTaskOverdue) FontWeight.ExtraBold else FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (currentDueDate != null) {
            val clearDueInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .liquidGlass(
                        shape = CircleShape,
                        tone = GlassTone.Neutral,
                        interactionSource = clearDueInteraction,
                        pressedScale = 0.92f,
                        useBackdrop = false
                    )
                    .clickable(
                        interactionSource = clearDueInteraction,
                        indication = null,
                        role = Role.Button,
                        onClick = onClearDueDate
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = SnapTaskIcons.Close,
                    contentDescription = stringResource(R.string.detail_due_clear_cd),
                    tint = colors.textSecondary,
                    modifier = Modifier.size(14.dp)
                )
            }
        }

        val repeatInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .height(40.dp)
                .liquidGlass(
                    shape = CircleShape,
                    tone = if (currentRepeat != RepeatCadence.NONE) GlassTone.Selected else GlassTone.Neutral,
                    interactionSource = repeatInteraction,
                    pressedScale = 0.94f,
                    useBackdrop = false
                )
                .clickable(
                    interactionSource = repeatInteraction,
                    indication = null,
                    role = Role.Button,
                    onClick = onCycleRepeat
                )
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = SnapTaskIcons.Repeat,
                    contentDescription = null,
                    tint = if (currentRepeat != RepeatCadence.NONE) selectedChipTint else colors.textSecondary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = stringResource(currentRepeat.chipLabelRes),
                    color = if (currentRepeat != RepeatCadence.NONE) selectedChipTint else colors.text,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
internal fun TaskDetailSubtasksCard(
    subtasks: List<SubTask>,
    isEditing: Boolean,
    newSubtaskText: String,
    onNewSubtaskTextChange: (String) -> Unit,
    onToggleSubtask: (Int) -> Unit,
    onRemoveSubtask: (Int) -> Unit,
    onAddSubtask: () -> Unit
) {
    val colors = MaterialTheme.snapColors
    val keyboardController = LocalSoftwareKeyboardController.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(colors.surface)
            .border(1.dp, colors.border, RoundedCornerShape(22.dp))
            .padding(16.dp)
    ) {
        Text(
            text = stringResource(
                R.string.detail_subtasks_header,
                subtasks.count { it.isDone },
                subtasks.size
            ),
            color = colors.textMuted,
            fontSize = 12.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.5.sp
        )

        if (subtasks.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            subtasks.forEachIndexed { idx, st ->
                if (idx > 0) {
                    HorizontalDivider(color = colors.border, thickness = 1.dp)
                }
                val rowInteraction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = rowInteraction,
                            indication = null,
                            onClick = { onToggleSubtask(idx) }
                        )
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SnapCheckbox(checked = st.isDone)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = st.title,
                        color = if (st.isDone) colors.textMuted else colors.text,
                        textDecoration = if (st.isDone) TextDecoration.LineThrough else TextDecoration.None,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    if (isEditing) {
                        val removeInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = removeInteraction,
                                    indication = null,
                                    role = Role.Button,
                                    onClick = { onRemoveSubtask(idx) }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = SnapTaskIcons.Close,
                                contentDescription = stringResource(R.string.detail_subtask_delete_cd),
                                tint = colors.textMuted,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = newSubtaskText,
                onValueChange = onNewSubtaskTextChange,
                placeholder = {
                    Text(stringResource(R.string.detail_subtask_add_placeholder), color = colors.textMuted, fontSize = 13.sp)
                },
                textStyle = TextStyle(color = colors.text, fontSize = 14.sp),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(
                    onDone = {
                        onAddSubtask()
                        keyboardController?.hide()
                    }
                ),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = colors.text,
                    unfocusedTextColor = colors.text,
                    focusedContainerColor = colors.elevated,
                    unfocusedContainerColor = colors.elevated,
                    focusedBorderColor = colors.text,
                    unfocusedBorderColor = colors.border
                ),
                modifier = Modifier.weight(1f)
            )

            val addSubInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .liquidGlass(
                        shape = RoundedCornerShape(14.dp),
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
                        onAddSubtask()
                        keyboardController?.hide()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = SnapTaskIcons.Plus,
                    contentDescription = stringResource(R.string.detail_subtask_add_cd),
                    tint = colors.onFlash,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
internal fun TaskDetailBottomBar(
    isEditing: Boolean,
    hasAfter: Boolean,
    onToggleEdit: () -> Unit,
    onPrimaryAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.snapColors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val editInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .weight(0.40f)
                .height(52.dp)
                .shadow(
                    elevation = 8.dp,
                    shape = CircleShape,
                    ambientColor = Color(0x22000000),
                    spotColor = Color(0x2A000000)
                )
                .liquidGlass(
                    shape = CircleShape,
                    tone = if (isEditing) GlassTone.Selected else GlassTone.Dock,
                    interactionSource = editInteraction,
                    pressedScale = 0.95f,
                    useBackdrop = false
                )
                .clickable(
                    interactionSource = editInteraction,
                    indication = null,
                    role = Role.Button,
                    onClick = onToggleEdit
                ),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = if (isEditing) SnapTaskIcons.Check else SnapTaskIcons.EditPen,
                    contentDescription = null,
                    tint = if (isEditing) colors.flash else colors.text,
                    modifier = Modifier.size(17.dp)
                )
                Text(
                    text = stringResource(if (isEditing) R.string.action_save else R.string.action_edit),
                    color = if (isEditing) colors.flash else colors.text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        val showCaptureAfterPrimary = !hasAfter
        val primaryCtaInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .weight(0.60f)
                .height(52.dp)
                .shadow(
                    elevation = 8.dp,
                    shape = CircleShape,
                    ambientColor = colors.flash.copy(alpha = 0.35f),
                    spotColor = colors.flash.copy(alpha = 0.40f)
                )
                .liquidGlass(
                    shape = CircleShape,
                    tone = GlassTone.Accent,
                    interactionSource = primaryCtaInteraction,
                    pressedScale = 0.95f,
                    useBackdrop = false
                )
                .clickable(
                    interactionSource = primaryCtaInteraction,
                    indication = null,
                    role = Role.Button,
                    onClick = onPrimaryAction
                ),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (showCaptureAfterPrimary) SnapTaskIcons.Camera else SnapTaskIcons.ShareUp,
                    contentDescription = null,
                    tint = colors.onFlash,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(
                        if (showCaptureAfterPrimary) R.string.detail_capture_after_cta else R.string.detail_share_after_cta
                    ),
                    color = colors.onFlash,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun BeforeAfterComparisonBox(
    beforeFile: File,
    afterFile: File,
    compareMode: Int,
    splitFraction: Float,
    onSplitChange: (Float) -> Unit,
    isCardFlipped: Boolean,
    onToggleFlip: () -> Unit,
    onRetakeAfter: () -> Unit,
    onOpenFullscreen: (showingAfter: Boolean) -> Unit
) {
    val colors = MaterialTheme.snapColors
    val context = LocalContext.current
    val shape = RoundedCornerShape(36.dp)
    val latestOnSplitChange by rememberUpdatedState(onSplitChange)

    when (compareMode) {
        0 -> {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(shape)
                    .background(colors.surface)
                    .border(1.dp, colors.border, shape)
                    .pointerInput(Unit) {
                        detectTapGestures { tapOffset ->
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            latestOnSplitChange((tapOffset.x / w).coerceIn(0.06f, 0.94f))
                        }
                    }
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            latestOnSplitChange((change.position.x / w).coerceIn(0.06f, 0.94f))
                        }
                    }
            ) {
                val safeFraction = if (splitFraction.isFinite()) splitFraction.coerceIn(0.06f, 0.94f) else 0.52f
                val splitOffset = maxWidth * safeFraction

                Box(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(SplitLeftClipShape(safeFraction))
                    ) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(beforeFile)
                                .size(900)
                                .crossfade(false)
                                .build(),
                            contentDescription = stringResource(R.string.detail_before_photo_cd),
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(SplitRightClipShape(safeFraction))
                    ) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(afterFile)
                                .size(900)
                                .crossfade(false)
                                .build(),
                            contentDescription = stringResource(R.string.detail_after_photo_cd),
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset { IntOffset((splitOffset - 1.5.dp).roundToPx(), 0) }
                        .width(3.dp)
                        .fillMaxHeight()
                        .background(Color(0xE6FFFDF9))
                )

                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset { IntOffset((splitOffset - 22.dp).roundToPx(), 0) }
                        .size(44.dp)
                        .shadow(8.dp, CircleShape)
                        .liquidGlass(
                            shape = CircleShape,
                            tone = GlassTone.Accent,
                            borderWidth = 0.85.dp,
                            useBackdrop = false
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = SnapTaskIcons.CompareArrows,
                        contentDescription = stringResource(R.string.detail_slider_cd),
                        tint = colors.onFlash,
                        modifier = Modifier.size(20.dp)
                    )
                }

                CompareBadgeTag(
                    text = stringResource(R.string.label_before_caps),
                    isAfter = false,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(14.dp)
                )

                CompareBadgeTag(
                    text = stringResource(R.string.label_after_caps),
                    isAfter = true,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(14.dp)
                )

                RetakeAfterPillButton(
                    onClick = onRetakeAfter,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(14.dp)
                )

                ExpandPhotoButton(
                    onClick = { onOpenFullscreen(safeFraction < 0.5f) },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(14.dp)
                )
            }
        }

        1 -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(shape)
                    .background(colors.surface)
                    .border(1.dp, colors.border, shape)
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    val leftInteraction = remember { MutableInteractionSource() }
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(beforeFile)
                            .size(900)
                            .crossfade(false)
                            .build(),
                        contentDescription = stringResource(R.string.detail_before_photo_cd),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(
                                interactionSource = leftInteraction,
                                indication = null,
                                onClick = { onOpenFullscreen(false) }
                            ),
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .fillMaxHeight()
                            .background(Color(0xE6FFFDF9))
                    )
                    val rightInteraction = remember { MutableInteractionSource() }
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(afterFile)
                            .size(900)
                            .crossfade(false)
                            .build(),
                        contentDescription = stringResource(R.string.detail_after_photo_cd),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(
                                interactionSource = rightInteraction,
                                indication = null,
                                onClick = { onOpenFullscreen(true) }
                            ),
                        contentScale = ContentScale.Crop
                    )
                }

                CompareBadgeTag(
                    text = stringResource(R.string.label_before_caps),
                    isAfter = false,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(14.dp)
                )

                CompareBadgeTag(
                    text = stringResource(R.string.label_after_caps),
                    isAfter = true,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(14.dp)
                )

                RetakeAfterPillButton(
                    onClick = onRetakeAfter,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(14.dp)
                )

                ExpandPhotoButton(
                    onClick = { onOpenFullscreen(true) },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(14.dp)
                )
            }
        }

        else -> {
            val rotation by animateFloatAsState(
                targetValue = if (isCardFlipped) 180f else 0f,
                animationSpec = tween(durationMillis = 420),
                label = "BeforeAfterFlip"
            )
            val showingAfter = rotation > 90f
            val flipInteraction = remember { MutableInteractionSource() }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .graphicsLayer {
                        rotationY = rotation
                        cameraDistance = 14f * density
                    }
                    .clip(shape)
                    .background(colors.surface)
                    .border(1.dp, colors.border, shape)
                    .clickable(
                        interactionSource = flipInteraction,
                        indication = null,
                        role = Role.Button,
                        onClick = onToggleFlip
                    )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            if (showingAfter) rotationY = 180f
                        }
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(beforeFile)
                                .size(900)
                                .crossfade(false)
                                .build(),
                            contentDescription = stringResource(R.string.detail_before_photo_cd),
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { alpha = if (showingAfter) 0f else 1f },
                            contentScale = ContentScale.Crop
                        )
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(afterFile)
                                .size(900)
                                .crossfade(false)
                                .build(),
                            contentDescription = stringResource(R.string.detail_after_photo_cd),
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { alpha = if (showingAfter) 1f else 0f },
                            contentScale = ContentScale.Crop
                        )
                    }

                    CompareBadgeTag(
                        text = stringResource(if (showingAfter) R.string.label_after_caps else R.string.label_before_caps),
                        isAfter = showingAfter,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(14.dp)
                    )

                    ExpandPhotoButton(
                        onClick = { onOpenFullscreen(showingAfter) },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(14.dp)
                    )

                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 14.dp)
                            .height(34.dp)
                            .liquidGlass(
                                shape = CircleShape,
                                tone = GlassTone.CameraOverlay,
                                useBackdrop = false
                            )
                            .padding(horizontal = 15.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(
                                if (showingAfter) R.string.detail_flip_to_before else R.string.detail_flip_to_after
                            ),
                            color = Color(0xFFFFFDF9),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RetakeAfterPillButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .height(36.dp)
            .liquidGlass(
                shape = CircleShape,
                tone = GlassTone.CameraOverlay,
                interactionSource = interaction,
                pressedScale = 0.93f,
                useBackdrop = false
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = stringResource(R.string.detail_retake_after_cd),
                onClick = onClick
            )
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = SnapTaskIcons.Retake,
            contentDescription = null,
            tint = Color(0xFFFFFDF9),
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = stringResource(R.string.detail_retake_after_btn),
            color = Color(0xFFFFFDF9),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun ExpandPhotoButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(38.dp)
            .liquidGlass(
                shape = CircleShape,
                tone = GlassTone.CameraOverlay,
                interactionSource = interaction,
                pressedScale = 0.92f,
                useBackdrop = false
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = ExpandPhotoIcon,
            contentDescription = stringResource(R.string.detail_fullscreen_cd),
            tint = Color(0xFFFFFDF9),
            modifier = Modifier.size(18.dp)
        )
    }
}
