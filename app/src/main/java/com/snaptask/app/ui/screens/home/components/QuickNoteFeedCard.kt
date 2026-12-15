package com.snaptask.app.ui.screens.home.components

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.snaptask.app.data.preferences.CustomFolder
import com.snaptask.app.domain.model.Task
import com.snaptask.app.domain.model.TaskPriority
import com.snaptask.app.ui.components.GlassTone
import com.snaptask.app.ui.components.liquidGlass
import com.snaptask.app.ui.components.pressScale
import com.snaptask.app.ui.theme.SnapTaskIcons
import com.snaptask.app.ui.theme.snapColors
import com.snaptask.app.util.DateTimeUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun QuickNoteFeedCard(
    task: Task,
    folder: CustomFolder?,
    nowMillis: Long,
    onCardClick: () -> Unit,
    onFolderClick: () -> Unit,
    onCompleteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.snapColors
    val cardInteraction = remember { MutableInteractionSource() }
    val checkInteraction = remember { MutableInteractionSource() }
    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val validReminder = task.reminderTime?.takeIf { it > 0L }
    val validDue = task.dueDate?.takeIf { it > 0L }
    val isHighPriority = task.priorityEnum == TaskPriority.HIGH
    val overdueReminderMs = validReminder?.takeIf { it < nowMillis }
    val overdueDueMs = validDue?.takeIf { DateTimeUtils.isOverdue(it, task.isCompleted, nowMillis) }
    val isDueOverdue = overdueDueMs != null
    val isOverdue = overdueReminderMs != null || isDueOverdue

    val statusChipLabel = when {
        overdueReminderMs != null -> "Trễ ${formatOverdueDuration(nowMillis - overdueReminderMs)}"
        overdueDueMs != null -> "Quá hạn ${DateTimeUtils.formatDueLabel(overdueDueMs, nowMillis)}"
        validReminder != null -> "Nhắc ${timeFormat.format(Date(validReminder))}"
        validDue != null -> "Hạn ${DateTimeUtils.formatDueLabel(validDue, nowMillis)}"
        isHighPriority -> "Gấp"
        else -> null
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .pressScale(cardInteraction, pressedScale = 0.985f)
            .clip(RoundedCornerShape(20.dp))
            .background(colors.surface)
            .border(1.dp, colors.border, RoundedCornerShape(20.dp))
            .clickable(
                interactionSource = cardInteraction,
                indication = null,
                onClick = onCardClick
            )
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = SnapTaskIcons.TextAa,
                    contentDescription = null,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "Ghi chú nhanh",
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (statusChipLabel != null) {
                val isUrgentBadge = isOverdue || isHighPriority
                Box(
                    modifier = Modifier
                        .height(26.dp)
                        .clip(CircleShape)
                        .background(if (isUrgentBadge) colors.urgentSoft else colors.elevated)
                        .border(
                            1.dp,
                            if (isUrgentBadge) colors.urgent.copy(alpha = 0.35f) else colors.border,
                            CircleShape
                        )
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = statusChipLabel,
                        color = if (isUrgentBadge) colors.urgent else colors.text,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = task.title,
            color = colors.text,
            fontSize = 18.sp,
            lineHeight = 24.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.2).sp,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )

        if (task.description.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = task.description,
                color = colors.textSecondary,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (validDue != null && validReminder != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Hạn chót: ${DateTimeUtils.formatDueLabel(validDue, nowMillis)}",
                color = if (isDueOverdue) colors.urgent else colors.textSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        val subs = task.parsedSubtasks
        if (subs.isNotEmpty()) {
            val doneCount = subs.count { it.isDone }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Các bước nhỏ: $doneCount/${subs.size}",
                color = colors.textSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val folderInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .widthIn(min = 90.dp)
                    .height(32.dp)
                    .liquidGlass(
                        shape = CircleShape,
                        tone = GlassTone.Neutral,
                        interactionSource = folderInteraction,
                        pressedScale = 0.94f,
                        useBackdrop = false
                    )
                    .clickable(
                        interactionSource = folderInteraction,
                        indication = null,
                        role = Role.Button,
                        onClick = onFolderClick
                    )
                    .padding(horizontal = 12.dp),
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
                            .background(Color(folder?.colorHex ?: 0xFFCC321B))
                    )
                    Text(
                        text = task.folderName,
                        color = colors.text,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable(
                        interactionSource = checkInteraction,
                        indication = null,
                        role = Role.Button,
                        onClickLabel = "Hoàn thành ghi chú",
                        onClick = onCompleteClick
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .liquidGlass(
                            shape = CircleShape,
                            tone = GlassTone.Neutral,
                            interactionSource = checkInteraction,
                            pressedScale = 0.88f,
                            useBackdrop = false
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = SnapTaskIcons.Check,
                        contentDescription = "Hoàn thành",
                        tint = colors.text,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}
