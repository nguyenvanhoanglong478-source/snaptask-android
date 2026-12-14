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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
import com.snaptask.app.ui.components.liquidGlass
import com.snaptask.app.ui.components.pressScale
import com.snaptask.app.ui.theme.SnapTaskIcons
import com.snaptask.app.ui.theme.snapColors
import com.snaptask.app.util.DateTimeUtils
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val PHOTO_PILL_BG = Color(0xC7181614)
private val PHOTO_PILL_TEXT = Color(0xFFFFFDF9)
private val DEFAULT_FOLDER_VERMILION = 0xFFCC321B

// Vermilion Paper Polaroid editorial card: photo rests inside a warm paper border with
// the title and completion control cleanly anchored below the image so text never fights bright photos.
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
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.snapColors
    val context = LocalContext.current
    val cardInteraction = remember { MutableInteractionSource() }
    val checkInteraction = remember { MutableInteractionSource() }
    val imageFile = remember(task.beforeImageUri) { File(task.beforeImageUri) }
    val validReminder = task.reminderTime?.takeIf { it > 0L }
    val validDue = task.dueDate?.takeIf { it > 0L }
    val isHighPriority = task.priorityEnum == TaskPriority.HIGH
    val isReminderOverdue = validReminder != null && validReminder < nowMillis
    val isDueOverdue = DateTimeUtils.isOverdue(validDue, task.isCompleted, nowMillis)
    val isOverdue = isReminderOverdue || isDueOverdue
    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    val statusPillText = when {
        isReminderOverdue && validReminder != null -> "Trễ ${formatOverdueDuration(nowMillis - validReminder)}"
        isDueOverdue && validDue != null -> "Quá hạn ${DateTimeUtils.formatDueLabel(validDue, nowMillis)}"
        validReminder != null -> timeFormat.format(Date(validReminder))
        validDue != null -> "Hạn ${DateTimeUtils.formatDueLabel(validDue, nowMillis)}"
        isHighPriority -> "Ưu tiên gấp"
        else -> null
    }
    val isUrgentPill = isOverdue || statusPillText == "Ưu tiên gấp"

    val subs = task.parsedSubtasks
    val secondaryMeta = when {
        validDue != null && validReminder != null -> "Hạn ${DateTimeUtils.formatDueLabel(validDue, nowMillis)}"
        subs.isNotEmpty() -> "${subs.count { it.isDone }}/${subs.size} bước nhỏ"
        validReminder != null -> timeFormat.format(Date(validReminder))
        else -> null
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .pressScale(cardInteraction, pressedScale = 0.985f)
            .shadow(
                elevation = 3.dp,
                shape = RoundedCornerShape(22.dp),
                ambientColor = Color(0x16181614),
                spotColor = Color(0x16181614)
            )
            .clip(RoundedCornerShape(22.dp))
            .background(colors.surface)
            .border(1.dp, colors.border, RoundedCornerShape(22.dp))
            .clickable(
                interactionSource = cardInteraction,
                indication = null,
                onClick = onCardClick
            )
            .padding(8.dp)
    ) {
        // Framed 4:3 Polaroid print window
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 3f)
                .clip(RoundedCornerShape(15.dp))
                .background(colors.elevated)
        ) {
            if (imageFile.exists()) {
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
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Ảnh gốc không còn trên thiết bị",
                        color = colors.textSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Compact top pills keeping the photo subject open and unobstructed.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (statusPillText != null) {
                    Box(
                        modifier = Modifier
                            .height(28.dp)
                            .clip(CircleShape)
                            .background(if (isUrgentPill) colors.flash else PHOTO_PILL_BG)
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = SnapTaskIcons.Clock,
                                contentDescription = null,
                                tint = if (isUrgentPill) colors.onFlash else PHOTO_PILL_TEXT,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = statusPillText,
                                color = if (isUrgentPill) colors.onFlash else PHOTO_PILL_TEXT,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.size(1.dp))
                }

                if (repeatCadence != RepeatCadence.NONE) {
                    Box(
                        modifier = Modifier
                            .height(28.dp)
                            .clip(CircleShape)
                            .background(PHOTO_PILL_BG)
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = SnapTaskIcons.Repeat,
                                contentDescription = null,
                                tint = PHOTO_PILL_TEXT,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = repeatCadence.badgeLabel,
                                color = PHOTO_PILL_TEXT,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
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
                            text = "ĐÃ XONG",
                            color = colors.onFlash,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.sp
                        )
                    }
                }
            }
        }

        // Editorial paper caption & tactile square completion control below the photo
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 6.dp, top = 11.dp, bottom = 5.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = task.title,
                    color = colors.text,
                    fontSize = 16.sp,
                    lineHeight = 21.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(Color(folder?.colorHex ?: DEFAULT_FOLDER_VERMILION))
                        )
                        Text(
                            text = task.folderName,
                            color = colors.textSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (secondaryMeta != null) {
                        Text(
                            text = secondaryMeta,
                            color = if (isOverdue) colors.flash else colors.textMuted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .size(42.dp)
                    .liquidGlass(
                        shape = RoundedCornerShape(13.dp),
                        tone = GlassTone.Neutral,
                        interactionSource = checkInteraction,
                        pressedScale = 0.88f
                    )
                    .clickable(
                        interactionSource = checkInteraction,
                        indication = null,
                        role = Role.Button,
                        onClickLabel = "Đánh dấu hoàn thành",
                        onClick = onCompleteClick
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = SnapTaskIcons.Check,
                    contentDescription = "Hoàn thành",
                    tint = colors.text,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

internal fun formatOverdueDuration(diffMs: Long): String {
    val mins = (diffMs / 60_000L).coerceAtLeast(1L)
    return when {
        mins < 60L -> "$mins phút"
        mins < 1440L -> "${mins / 60L} giờ"
        else -> "${mins / 1440L} ngày"
    }
}
