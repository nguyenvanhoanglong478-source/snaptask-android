package com.snaptask.app.reminder

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.snaptask.app.R
import com.snaptask.app.SnapTaskApplication
import com.snaptask.app.data.local.AppDatabase
import com.snaptask.app.data.preferences.AppSettingsRepository
import com.snaptask.app.widget.SnapTaskWidgetUpdater
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class NotificationActionReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_COMPLETE_TASK = "com.snaptask.app.ACTION_COMPLETE_TASK"
        const val ACTION_SNOOZE_TASK = "com.snaptask.app.ACTION_SNOOZE_TASK"
        const val ACTION_STOP_ALARM = "com.snaptask.app.ACTION_STOP_ALARM"
        const val EXTRA_SNOOZE_MINUTES = "extra_snooze_minutes"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getLongExtra(TaskReminderScheduler.EXTRA_TASK_ID, -1L)
        if (taskId == -1L) return

        val appContext = context.applicationContext
        val notificationManager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager

        when (intent.action) {
            ACTION_STOP_ALARM -> {
                val wasActive = runCatching {
                    notificationManager?.activeNotifications?.any { it.id == taskId.toInt() } ?: true
                }.getOrDefault(true)
                runCatching { notificationManager?.cancel(taskId.toInt()) }
                if (wasActive) {
                    runCatching {
                        Toast.makeText(
                            appContext,
                            appContext.getString(R.string.notif_stopped_alarm),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }

            ACTION_COMPLETE_TASK -> {
                runCatching { notificationManager?.cancel(taskId.toInt()) }
                val pendingResult = goAsync()

                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        withTimeoutOrNull(8_000L) {
                            val db = AppDatabase.getInstance(appContext)
                            val existing = db.taskDao().getTaskById(taskId)
                            val newlyCompleted = existing != null && !existing.isCompleted
                            val repo = (appContext as? SnapTaskApplication)?.taskRepository
                            if (newlyCompleted) {
                                if (repo != null) {
                                    // completeIfOpen: chỉ hoàn thành khi còn mở, không bao giờ mở lại việc đã xong.
                                    repo.completeIfOpen(taskId)
                                } else {
                                    // Dự phòng khi không lấy được repository: chỉ đánh dấu xong, không bật/tắt.
                                    db.taskDao().toggleCompleted(taskId, true, System.currentTimeMillis())
                                    TaskReminderScheduler.cancelReminder(appContext, taskId)
                                    SnapTaskWidgetUpdater.updateAllWidgets(appContext)
                                }
                            } else {
                                TaskReminderScheduler.cancelReminder(appContext, taskId)
                                SnapTaskWidgetUpdater.updateAllWidgets(appContext)
                            }

                            if (newlyCompleted) {
                                Handler(Looper.getMainLooper()).post {
                                    runCatching {
                                        Toast.makeText(
                                            appContext,
                                            appContext.getString(R.string.notif_completed_task),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Throwable) {
                        // Guard background broadcast receiver coroutine
                    } finally {
                        runCatching { pendingResult.finish() }
                    }
                }
            }

            ACTION_SNOOZE_TASK -> {
                runCatching { notificationManager?.cancel(taskId.toInt()) }
                val pendingResult = goAsync()

                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        withTimeoutOrNull(8_000L) {
                            val db = AppDatabase.getInstance(appContext)
                            val taskEntity = db.taskDao().getTaskById(taskId)
                            if (taskEntity == null || taskEntity.isCompleted) {
                                return@withTimeoutOrNull
                            }

                            val defaultSnooze = AppSettingsRepository.readDefaultSnoozeMinutes(appContext)
                            val snoozeMinutes = intent.getIntExtra(EXTRA_SNOOZE_MINUTES, defaultSnooze)
                                .coerceIn(1, 1440)
                            val snoozeTime = System.currentTimeMillis() + snoozeMinutes * 60_000L
                            val fallbackType = intent.getStringExtra(TaskReminderScheduler.EXTRA_REMINDER_TYPE) ?: "NOTIFICATION"
                            val type = if (!taskEntity.reminderType.equals("NONE", ignoreCase = true)) {
                                taskEntity.reminderType
                            } else {
                                fallbackType
                            }

                            db.taskDao().updateTaskReminder(taskId, snoozeTime, type)

                            val updatedTask = taskEntity.copy(reminderTime = snoozeTime, reminderType = type).toDomain()
                            TaskReminderScheduler.scheduleReminder(appContext, updatedTask)
                            SnapTaskWidgetUpdater.updateAllWidgets(appContext)

                            val durationLabel = if (snoozeMinutes % 60 == 0 && snoozeMinutes >= 60) {
                                val hours = snoozeMinutes / 60
                                appContext.resources.getQuantityString(R.plurals.unit_hours, hours, hours)
                            } else {
                                appContext.resources.getQuantityString(R.plurals.unit_minutes, snoozeMinutes, snoozeMinutes)
                            }
                            Handler(Looper.getMainLooper()).post {
                                runCatching {
                                    Toast.makeText(
                                        appContext,
                                        appContext.getString(R.string.notif_snoozed_duration, durationLabel),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Throwable) {
                        // Guard background broadcast receiver coroutine
                    } finally {
                        runCatching { pendingResult.finish() }
                    }
                }
            }
        }
    }
}
