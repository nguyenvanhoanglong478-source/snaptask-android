package com.snaptask.app.reminder

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import com.snaptask.app.R
import com.snaptask.app.data.local.AppDatabase
import com.snaptask.app.data.local.TaskEntity
import com.snaptask.app.data.preferences.AppSettingsRepository
import com.snaptask.app.ui.MainActivity
import com.snaptask.app.widget.SnapTaskWidgetUpdater
import com.snaptask.app.widget.WidgetBitmapHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class TaskReminderReceiver : BroadcastReceiver() {

    companion object {
        /** Chỉ báo khi việc còn tồn tại, chưa xong và vẫn bật nhắc giờ. */
        internal fun shouldAlert(task: TaskEntity?): Boolean =
            task != null && !task.isCompleted && task.reminderTime != null

        const val CHANNEL_NOTIFICATION = "snaptask_channel_notification"
        const val CHANNEL_ALARM = "snaptask_channel_alarm_v3"
        const val VERMILION_ACCENT = 0xFFCC321B.toInt()

        fun ensureNotificationChannels(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val nm = context.applicationContext
                .getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            createChannelsInternal(context.applicationContext, nm)
        }

        private fun createChannelsInternal(context: Context, notificationManager: NotificationManager) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val notifChannel = NotificationChannel(
                    CHANNEL_NOTIFICATION,
                    context.getString(R.string.notif_channel_reminder_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = context.getString(R.string.notif_channel_reminder_desc)
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0, 250, 150, 250)
                    setShowBadge(true)
                    lockscreenVisibility = Notification.VISIBILITY_PRIVATE
                }
                notificationManager.createNotificationChannel(notifChannel)

                runCatching { notificationManager.deleteNotificationChannel("snaptask_channel_alarm") }
                runCatching { notificationManager.deleteNotificationChannel("snaptask_channel_alarm_v2") }

                val alarmSoundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                val audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()

                val alarmChannel = NotificationChannel(
                    CHANNEL_ALARM,
                    context.getString(R.string.notif_channel_alarm_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = context.getString(R.string.notif_channel_alarm_desc)
                    if (alarmSoundUri != null) {
                        setSound(alarmSoundUri, audioAttributes)
                    }
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0, 800, 400, 800, 400, 1000)
                    setShowBadge(true)
                    lockscreenVisibility = Notification.VISIBILITY_PRIVATE
                    setBypassDnd(true)
                }
                notificationManager.createNotificationChannel(alarmChannel)
            }
        }

        private fun buildSnoozePendingIntent(
            context: Context,
            taskId: Long,
            taskTitle: String,
            taskDesc: String,
            taskImage: String,
            reminderType: String,
            snoozeMinutes: Int,
            requestOffset: Int
        ): PendingIntent {
            val intent = Intent(context, NotificationActionReceiver::class.java).apply {
                action = NotificationActionReceiver.ACTION_SNOOZE_TASK
                putExtra(TaskReminderScheduler.EXTRA_TASK_ID, taskId)
                putExtra(TaskReminderScheduler.EXTRA_TASK_TITLE, taskTitle)
                putExtra(TaskReminderScheduler.EXTRA_TASK_DESC, taskDesc)
                putExtra(TaskReminderScheduler.EXTRA_TASK_IMAGE, taskImage)
                putExtra(TaskReminderScheduler.EXTRA_REMINDER_TYPE, reminderType)
                putExtra(NotificationActionReceiver.EXTRA_SNOOZE_MINUTES, snoozeMinutes)
            }
            return PendingIntent.getBroadcast(
                context,
                (taskId * 100 + requestOffset).toInt(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun formatSnoozeActionLabel(context: Context, minutes: Int): String =
            if (minutes % 60 == 0 && minutes >= 60) {
                context.getString(R.string.notif_action_snooze_hours, minutes / 60)
            } else {
                context.getString(R.string.notif_action_snooze_mins, minutes)
            }
    }

    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getLongExtra(TaskReminderScheduler.EXTRA_TASK_ID, -1L)
        if (taskId == -1L) return

        val appContext = context.applicationContext
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                withTimeoutOrNull(8_000L) {
                    handleReminder(appContext, intent, taskId)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                // Guard background broadcast receiver coroutine against OOM/OEM failures
            } finally {
                runCatching { pendingResult.finish() }
            }
        }
    }

    private suspend fun handleReminder(context: Context, intent: Intent, taskId: Long) {
        // Verify task exists and is not completed before alerting
        val db = AppDatabase.getInstance(context)
        val taskEntity = db.taskDao().getTaskById(taskId)
        // Việc đã xoá / đã xong / đã tắt nhắc giờ: huỷ im lặng, không hiện thông báo ma.
        if (!shouldAlert(taskEntity)) {
            (context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)
                ?.let { runCatching { it.cancel(taskId.toInt()) } }
            return
        }

        // Dữ liệu tươi từ DB được ưu tiên; extras của intent chỉ là dự phòng.
        taskEntity ?: return
        val taskTitle = taskEntity.title.takeIf { it.isNotBlank() }
            ?: intent.getStringExtra(TaskReminderScheduler.EXTRA_TASK_TITLE)?.takeIf { it.isNotBlank() }
            ?: context.getString(R.string.task_default_title)
        val taskDesc = taskEntity.description
        val taskImage = taskEntity.beforeImageUri.takeIf { it.isNotBlank() }
            ?: intent.getStringExtra(TaskReminderScheduler.EXTRA_TASK_IMAGE)?.takeIf { it.isNotBlank() }
            ?: ""
        val reminderType = taskEntity.reminderType.takeIf { it.isNotBlank() && !it.equals("NONE", ignoreCase = true) }
            ?: intent.getStringExtra(TaskReminderScheduler.EXTRA_REMINDER_TYPE)?.takeIf { it.isNotBlank() }
            ?: taskEntity.reminderType

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        createChannelsInternal(context.applicationContext, notificationManager)

        val isAlarmMode = reminderType.equals("ALARM", ignoreCase = true)
        val channelId = if (isAlarmMode) CHANNEL_ALARM else CHANNEL_NOTIFICATION

        // 1. Content Intent: Click notification opens app directly to this task
        val contentIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(TaskReminderScheduler.EXTRA_TASK_ID, taskId)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            (taskId * 100 + 2).toInt(),
            contentIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // 2. Action: Stop Alarm sound (Only for ALARM mode)
        val stopAlarmIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_STOP_ALARM
            putExtra(TaskReminderScheduler.EXTRA_TASK_ID, taskId)
        }
        val stopAlarmPendingIntent = PendingIntent.getBroadcast(
            context,
            (taskId * 100 + 3).toInt(),
            stopAlarmIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // 3. Action: Complete Task Directly
        val completeIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_COMPLETE_TASK
            putExtra(TaskReminderScheduler.EXTRA_TASK_ID, taskId)
        }
        val completePendingIntent = PendingIntent.getBroadcast(
            context,
            (taskId * 100 + 4).toInt(),
            completeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // 4. Action: Flexible Snooze (default from settings + secondary quick preset)
        val primarySnoozeMinutes = AppSettingsRepository.readDefaultSnoozeMinutes(context)
        val secondarySnoozeMinutes = if (primarySnoozeMinutes == 30) 60 else 30
        val snoozePendingIntent = buildSnoozePendingIntent(
            context = context,
            taskId = taskId,
            taskTitle = taskTitle,
            taskDesc = taskDesc,
            taskImage = taskImage,
            reminderType = reminderType,
            snoozeMinutes = primarySnoozeMinutes,
            requestOffset = 5
        )
        val secondarySnoozePendingIntent = buildSnoozePendingIntent(
            context = context,
            taskId = taskId,
            taskTitle = taskTitle,
            taskDesc = taskDesc,
            taskImage = taskImage,
            reminderType = reminderType,
            snoozeMinutes = secondarySnoozeMinutes,
            requestOffset = 6
        )

        // Optional: BigPicture before photo preview (never recycle prematurely while notify() parcels it)
        val photoBitmap = runCatching {
            WidgetBitmapHelper.loadOptimizedBitmap(taskImage, maxSize = 512)
        }.getOrNull()

        // Privacy-safe public placeholder shown on locked screens (no title, notes, or private photo exposed)
        val publicNotification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_snaptask)
            .setColor(VERMILION_ACCENT)
            .setContentTitle("SnapTask")
            .setContentText(
                context.getString(
                    if (isAlarmMode) R.string.notif_ticker_alarm else R.string.notif_ticker_reminder
                )
            )
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_snaptask)
            .setColor(VERMILION_ACCENT)
            .setContentTitle(
                context.getString(
                    if (isAlarmMode) R.string.notif_title_alarm else R.string.notif_title_reminder,
                    taskTitle
                )
            )
            .setContentText(
                if (taskDesc.isNotBlank()) taskDesc else context.getString(R.string.notif_body_tap_proof)
            )
            .setContentIntent(contentPendingIntent)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicNotification)

        if (photoBitmap != null && !photoBitmap.isRecycled) {
            builder.setLargeIcon(photoBitmap)
            builder.setStyle(
                NotificationCompat.BigPictureStyle()
                    .bigPicture(photoBitmap)
                    .setSummaryText(
                        context.getString(
                            if (isAlarmMode) R.string.notif_summary_alarm else R.string.notif_summary_reminder
                        )
                    )
            )
        }

        if (isAlarmMode) {
            builder.priority = NotificationCompat.PRIORITY_MAX
            builder.setCategory(NotificationCompat.CATEGORY_ALARM)
            builder.setOngoing(true)
            builder.setAutoCancel(false)
            builder.setTimeoutAfter(60_000)

            builder.addAction(0, context.getString(R.string.notif_action_stop_alarm), stopAlarmPendingIntent)
            builder.addAction(0, context.getString(R.string.action_complete), completePendingIntent)
            builder.addAction(0, formatSnoozeActionLabel(context, primarySnoozeMinutes), snoozePendingIntent)
        } else {
            builder.priority = NotificationCompat.PRIORITY_HIGH
            builder.setCategory(NotificationCompat.CATEGORY_REMINDER)
            builder.setAutoCancel(true)

            builder.addAction(0, context.getString(R.string.notif_action_complete_quick), completePendingIntent)
            builder.addAction(0, formatSnoozeActionLabel(context, primarySnoozeMinutes), snoozePendingIntent)
            builder.addAction(0, formatSnoozeActionLabel(context, secondarySnoozeMinutes), secondarySnoozePendingIntent)
        }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            if (isAlarmMode) {
                val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                if (alarmUri != null) {
                    builder.setSound(alarmUri, AudioManager.STREAM_ALARM)
                } else {
                    builder.setDefaults(NotificationCompat.DEFAULT_SOUND)
                }
                builder.setVibrate(longArrayOf(0, 800, 400, 800, 400, 1000))
            } else {
                builder.setDefaults(NotificationCompat.DEFAULT_SOUND or NotificationCompat.DEFAULT_VIBRATE)
            }
        }

        val notification = builder.build()
        if (isAlarmMode) {
            notification.flags = notification.flags or Notification.FLAG_INSISTENT
        }
        taskEntity.reminderTime?.let { FiredReminderLog.record(context, taskId, it) }
        try {
            notificationManager.notify(taskId.toInt(), notification)
        } catch (_: SecurityException) {
            // Notification permission may have been revoked after scheduling
        }
        SnapTaskWidgetUpdater.requestUpdate(context)
    }
}
