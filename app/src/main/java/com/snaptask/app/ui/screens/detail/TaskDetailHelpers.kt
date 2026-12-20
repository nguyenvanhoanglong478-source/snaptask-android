package com.snaptask.app.ui.screens.detail

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import com.snaptask.app.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.snaptask.app.data.local.Converters
import com.snaptask.app.data.preferences.RepeatCadence
import com.snaptask.app.domain.model.SubTask
import com.snaptask.app.domain.model.Task
import com.snaptask.app.domain.model.TaskPriority
import com.snaptask.app.ui.theme.snapColors
import java.util.Calendar

internal fun buildTaskDetailSnapshot(
    baseTask: Task,
    title: String,
    description: String,
    completionCaption: String,
    completed: Boolean,
    completedAt: Long?,
    pinned: Boolean,
    priority: TaskPriority,
    folder: String,
    dueDate: Long?,
    reminderTime: Long?,
    reminderType: String,
    repeat: RepeatCadence,
    subtasks: List<SubTask>
): Task {
    return baseTask.copy(
        title = title.trim().ifBlank { baseTask.title },
        description = description.trim(),
        completionCaption = completionCaption.trim().ifBlank { null },
        isCompleted = completed,
        completedAt = completedAt,
        isPinnedToWidget = pinned,
        priority = priority.name,
        folderName = folder,
        tag = repeat.toTaskTag(),
        dueDate = dueDate,
        reminderTime = reminderTime,
        reminderType = reminderType,
        subTasksJson = Converters.encodeSubTaskList(subtasks)
    )
}

internal fun openDueDateTimePicker(
    context: Context,
    currentDueDate: Long?,
    onPicked: (Long) -> Unit
) {
    val baseCal = Calendar.getInstance().apply {
        currentDueDate?.let { timeInMillis = it } ?: run {
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }
    DatePickerDialog(
        context,
        { _, year, month, dayOfMonth ->
            TimePickerDialog(
                context,
                { _, hourOfDay, minute ->
                    val picked = Calendar.getInstance().apply {
                        set(Calendar.YEAR, year)
                        set(Calendar.MONTH, month)
                        set(Calendar.DAY_OF_MONTH, dayOfMonth)
                        set(Calendar.HOUR_OF_DAY, hourOfDay)
                        set(Calendar.MINUTE, minute)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }.timeInMillis
                    onPicked(picked)
                },
                baseCal.get(Calendar.HOUR_OF_DAY),
                baseCal.get(Calendar.MINUTE),
                true
            ).show()
        },
        baseCal.get(Calendar.YEAR),
        baseCal.get(Calendar.MONTH),
        baseCal.get(Calendar.DAY_OF_MONTH)
    ).show()
}

@Composable
internal fun TaskDetailTitleAndNote(
    isEditing: Boolean,
    isCompleted: Boolean,
    currentTitle: String,
    subtitleText: String,
    currentDescription: String,
    currentCompletionCaption: String,
    onTitleChange: (String) -> Unit,
    onNoteChange: (String) -> Unit,
    mediaSlot: @Composable () -> Unit
) {
    val colors = MaterialTheme.snapColors

    if (isEditing) {
        OutlinedTextField(
            value = currentTitle,
            onValueChange = onTitleChange,
            placeholder = {
                Text(stringResource(R.string.detail_title_placeholder), color = colors.textMuted, fontSize = 16.sp)
            },
            textStyle = TextStyle(
                color = colors.text,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            ),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = colors.text,
                unfocusedTextColor = colors.text,
                focusedContainerColor = colors.elevated,
                unfocusedContainerColor = colors.elevated,
                focusedBorderColor = colors.text,
                unfocusedBorderColor = colors.border
            ),
            modifier = Modifier.fillMaxWidth()
        )
    } else {
        Text(
            text = currentTitle,
            color = colors.text,
            fontSize = 28.sp,
            lineHeight = 34.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.6).sp
        )
    }

    Spacer(modifier = Modifier.height(4.dp))

    Text(
        text = subtitleText,
        color = colors.textSecondary,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium
    )

    Spacer(modifier = Modifier.height(14.dp))

    mediaSlot()

    if (isEditing) {
        OutlinedTextField(
            value = if (isCompleted) currentCompletionCaption else currentDescription,
            onValueChange = onNoteChange,
            placeholder = {
                Text(
                    text = stringResource(
                        if (isCompleted) R.string.detail_desc_done_placeholder
                        else R.string.detail_desc_placeholder
                    ),
                    color = colors.textMuted,
                    fontSize = 14.sp
                )
            },
            textStyle = TextStyle(color = colors.text, fontSize = 14.sp),
            maxLines = 3,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = colors.text,
                unfocusedTextColor = colors.text,
                focusedContainerColor = colors.elevated,
                unfocusedContainerColor = colors.elevated,
                focusedBorderColor = colors.text,
                unfocusedBorderColor = colors.border
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(14.dp))
    } else {
        val userNote = currentCompletionCaption.ifBlank { currentDescription }
        if (userNote.isNotBlank()) {
            val displayNote = if (currentCompletionCaption.isNotBlank() &&
                !userNote.startsWith("“") && !userNote.startsWith("\"")
            ) {
                "“$userNote”"
            } else {
                userNote
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.border, RoundedCornerShape(22.dp))
                    .padding(16.dp)
            ) {
                Text(
                    text = displayNote,
                    color = colors.text,
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.Normal
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}
