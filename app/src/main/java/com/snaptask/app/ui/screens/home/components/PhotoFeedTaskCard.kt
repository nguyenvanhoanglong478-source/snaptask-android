package com.snaptask.app.ui.screens.home.components

import android.content.Context
import com.snaptask.app.R
import com.snaptask.app.util.FileUtils
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.snaptask.app.data.preferences.CustomFolder
import com.snaptask.app.data.preferences.RepeatCadence
import com.snaptask.app.domain.model.Task
import com.snaptask.app.domain.model.TaskPriority
import com.snaptask.app.ui.components.GlassTone
import com.snaptask.app.ui.components.localizedFolderName
import com.snaptask.app.ui.components.liquidGlass
import com.snaptask.app.ui.components.pressScale
import com.snaptask.app.ui.components.rememberFileExists
import com.snaptask.app.ui.theme.SnapTaskIcons
import com.snaptask.app.ui.theme.snapColors
import com.snaptask.app.util.DateTimeUtils
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val PHOTO_PILL_BG = Color(0x8A12100E)
private val PHOTO_PILL_TEXT = Color(0xFFFFFDF9)
private val PHOTO_SUBTITLE_TEXT = Color(0xCCFFFDF9)
private val DEFAULT_FOLDER_VERMILION = 0xFFCC321B

/**
 * Full-bleed rounded photo task card matching the approved Vermilion Paper preview:
 * vibrant 196dp editorial frame with subtle bottom scrim, top-left translucent folder pill,
 * top-right urgent/overdue badge, crisp white title + schedule meta, and tactile Liquid Glass check.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PhotoFeedTaskCard(
    task: Task,
    folder: CustomFolder?,
    repeatCadence: RepeatCadence,
    nowMillis: Long,
    isStamped: Boolean,
    stampScaleProvider: () -> Float,
    onCardClick: () -> Unit,
    onCompleteClick: () -> Unit,
    modifier: Modifier = Modifier,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onLongClick: (() -> Unit)? = null
) {
    val colors = MaterialTheme.snapColors
    val context = LocalContext.current
    val cardInteraction = remember { MutableInteractionSource() }
    val checkInteraction = remember { MutableInteractionSource() }
    val imageFile = remember(task.beforeImageUri) {
        FileUtils.toLocalFile(task.beforeImageUri) ?: File("")
    }
    val fileExists = rememberFileExists(task.beforeImageUri)
    val validReminder = task.reminderTime?.takeIf { it > 0L }
    val validDue = task.dueDate?.takeIf { it > 0L }
    val isHighPriority = task.priorityEnum == TaskPriority.HIGH
    val overdueReminderMs = validReminder?.takeIf { it < nowMillis }
    val isDueOverdue = DateTimeUtils.isOverdue(validDue, task.isCompleted, nowMillis)
    val isOverdue = overdueReminderMs != null || isDueOverdue
    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val cardShape = RoundedCornerShape(20.dp)

    val urgentBadgeText = when {
        overdueReminderMs != null -> stringResource(
            R.string.status_late_with_dur,
            formatOverdueDuration(context, nowMillis - overdueReminderMs)
        )
        isDueOverdue -> stringResource(R.string.status_overdue_short)
        isHighPriority -> stringResource(R.string.priority_high_title)
        repeatCadence != RepeatCadence.NONE -> stringResource(repeatCadence.badgeLabelRes)
        else -> null
    }
    val isUrgentBadgeRed = isOverdue || isHighPriority

    val subs = remember(task.id, task.subTasksJson) { task.parsedSubtasks }
    val subtitleText = buildString {
        when {
            validReminder != null -> {
                append(timeFormat.format(Date(validReminder)))
                append(" · ")
                append(DateTimeUtils.formatDueLabel(context, validReminder, nowMillis))
            }
            validDue != null -> {
                append(
                    context.getString(
                        R.string.status_due_with_date,
                        DateTimeUtils.formatDueLabel(context, validDue, nowMillis)
                    )
                )
            }
            else -> {
                append(timeFormat.format(Date(task.createdAt)))
                append(" · ")
                append(DateTimeUtils.formatCreatedLabel(context, task.createdAt, nowMillis))
            }
        }
        if (subs.isNotEmpty()) {
            append(" · ")
            append(
                context.resources.getQuantityString(
                    R.plurals.photo_subtasks_progress,
                    subs.size,
                    subs.count { it.isDone },
                    subs.size
                )
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(194.dp)
            .pressScale(cardInteraction, pressedScale = 0.985f)
            .shadow(
                elevation = 5.dp,
                shape = cardShape,
                ambientColor = Color(0x1F11100E),
                spotColor = Color(0x2611100E)
            )
            .clip(cardShape)
            .background(colors.elevated)
            .border(
                width = if (isSelected) 2.5.dp else 1.dp,
                color = when {
                    isSelected -> colors.flash
                    colors.isDark -> Color(0x1AFFFFFF)
                    else -> Color(0x1614100C)
                },
                shape = cardShape
            )
            .combinedClickable(
                interactionSource = cardInteraction,
                indication = null,
                onClick = onCardClick,
                onLongClick = onLongClick
            )
    ) {
        if (fileExists) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(imageFile)
                    .size(720)
                    .crossfade(true)
                    .build(),
                contentDescription = task.title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.elevated),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = SnapTaskIcons.Camera,
                    contentDescription = null,
                    tint = colors.textMuted,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.photo_missing_local),
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // Smooth bottom legibility scrim matching the preview's gradient (0.42f -> 0.78 alpha)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color(0x1A0E0C0A),
                        0.42f to Color.Transparent,
                        1.0f to Color(0xC70E0C0A)
                    )
                )
        )

        // Top-left folder pill + Top-right urgent/repeat badge
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .height(26.dp)
                    .clip(CircleShape)
                    .background(PHOTO_PILL_BG)
                    .padding(horizontal = 10.dp),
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
                            .background(Color(folder?.colorHex ?: DEFAULT_FOLDER_VERMILION))
                    )
                    Text(
                        text = localizedFolderName(task.folderName),
                        color = PHOTO_PILL_TEXT,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (urgentBadgeText != null) {
                Box(
                    modifier = Modifier
                        .height(26.dp)
                        .clip(CircleShape)
                        .background(if (isUrgentBadgeRed) colors.flash else PHOTO_PILL_BG)
                        .padding(horizontal = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = urgentBadgeText,
                        color = if (isUrgentBadgeRed) colors.onFlash else PHOTO_PILL_TEXT,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Bottom caption & circular Liquid Glass complete trigger
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(start = 14.dp, end = 12.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = task.title,
                    color = PHOTO_PILL_TEXT,
                    fontSize = 16.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitleText,
                    color = PHOTO_SUBTITLE_TEXT,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isSelectionMode) {
                SelectionCheckBadge(
                    isSelected = isSelected,
                    size = 34.dp
                )
            } else {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(
                            interactionSource = checkInteraction,
                            indication = null,
                            role = Role.Button,
                            onClickLabel = stringResource(R.string.action_mark_complete),
                            onClick = onCompleteClick
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .liquidGlass(
                                shape = CircleShape,
                                tone = GlassTone.CameraOverlay,
                                interactionSource = checkInteraction,
                                pressedScale = 0.90f,
                                useBackdrop = false
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = SnapTaskIcons.Check,
                            contentDescription = stringResource(R.string.action_complete),
                            tint = PHOTO_PILL_TEXT,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // Hanko-style Vermilion "ĐÃ XONG" seal stamp on quick completion
        if (isStamped) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x4D181614)),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .graphicsLayer {
                            val s = stampScaleProvider()
                            scaleX = s
                            scaleY = s
                            rotationZ = -6f
                        }
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.flash)
                        .border(3.dp, colors.onFlash, RoundedCornerShape(14.dp))
                        .padding(horizontal = 22.dp, vertical = 9.dp)
                ) {
                    Text(
                        text = stringResource(R.string.status_done_caps),
                        color = colors.onFlash,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp
                    )
                }
            }
        }
    }
}

internal fun formatOverdueDuration(context: Context, diffMs: Long): String {
    val mins = (diffMs / 60_000L).coerceAtLeast(1L)
    val res = context.resources
    return when {
        mins < 60L -> res.getQuantityString(R.plurals.unit_minutes, mins.toInt(), mins.toInt())
        mins < 1440L -> {
            val hrs = (mins / 60L).toInt()
            res.getQuantityString(R.plurals.unit_hours, hrs, hrs)
        }
        else -> {
            val days = (mins / 1440L).toInt()
            res.getQuantityString(R.plurals.unit_days, days, days)
        }
    }
}

@Composable
internal fun SelectionCheckBadge(
    isSelected: Boolean,
    size: androidx.compose.ui.unit.Dp = 28.dp
) {
    val colors = MaterialTheme.snapColors
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(if (isSelected) colors.flash else Color(0x6612100E))
            .border(
                width = 1.5.dp,
                color = if (isSelected) colors.onFlash else Color(0xCCFFFFFF),
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        if (isSelected) {
            Icon(
                imageVector = SnapTaskIcons.Check,
                contentDescription = null,
                tint = colors.onFlash,
                modifier = Modifier.size(size * 0.54f)
            )
        }
    }
}
