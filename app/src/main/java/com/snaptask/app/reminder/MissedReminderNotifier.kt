package com.snaptask.app.reminder

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.snaptask.app.R
import com.snaptask.app.data.local.TaskEntity
import com.snaptask.app.ui.MainActivity

/** Ghi nhớ các nhắc đã hiện, để lần khởi động sau không nhắc bù trùng. */
object FiredReminderLog {
    private const val PREFS = "snaptask_fired_reminders"
    private const val KEY = "fired"
    private const val MAX_ENTRIES = 200

    fun record(context: Context, taskId: Long, reminderTime: Long) {
        runCatching {
            val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val next = pruneEntries(prefs.getStringSet(KEY, emptySet()).orEmpty() + "$taskId:$reminderTime")
            prefs.edit().putStringSet(KEY, next).apply()
        }
    }

    /** Giữ đúng [maxEntries] nhắc mới nhất (theo mốc giờ), bất kể thứ tự đầu vào. */
    internal fun pruneEntries(entries: Collection<String>, maxEntries: Int = MAX_ENTRIES): Set<String> =
        entries
            .sortedBy { it.substringAfter(':').toLongOrNull() ?: 0L }
            .takeLast(maxEntries)
            .toSet()

    fun snapshot(context: Context): Set<String> = runCatching {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet(KEY, emptySet()).orEmpty().toSet()
    }.getOrDefault(emptySet())

    fun contains(snapshot: Set<String>, taskId: Long, reminderTime: Long): Boolean =
        "$taskId:$reminderTime" in snapshot
}

/** Nhắc bù nhẹ nhàng (kênh thông báo thường, không chuông báo thức) cho các nhắc bị lỡ lúc máy tắt. */
object MissedReminderNotifier {

    private const val SUMMARY_NOTIFICATION_ID = 0x4D1553
    private const val MAX_LISTED = 5

    fun titleFor(count: Int): String = "Bạn đã lỡ $count nhắc việc lúc máy tắt"

    fun notify(context: Context, missed: List<TaskEntity>) {
        if (missed.isEmpty()) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        TaskReminderReceiver.ensureNotificationChannels(context)

        val publicText = if (missed.size == 1) {
            context.getString(R.string.missed_reminder_public_single)
        } else {
            context.resources.getQuantityString(R.plurals.missed_reminder_public_many, missed.size, missed.size)
        }
        val publicNotification = NotificationCompat.Builder(context, TaskReminderReceiver.CHANNEL_NOTIFICATION)
            .setSmallIcon(R.drawable.ic_stat_snaptask)
            .setColor(TaskReminderReceiver.VERMILION_ACCENT)
            .setContentTitle("SnapTask")
            .setContentText(publicText)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()

        val builder = NotificationCompat.Builder(context, TaskReminderReceiver.CHANNEL_NOTIFICATION)
            .setSmallIcon(R.drawable.ic_stat_snaptask)
            .setColor(TaskReminderReceiver.VERMILION_ACCENT)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicNotification)

        val notificationId: Int
        if (missed.size == 1) {
            val task = missed.first()
            notificationId = task.id.toInt()
            val open = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(TaskReminderScheduler.EXTRA_TASK_ID, task.id)
            }
            val defaultTitle = context.getString(R.string.task_default_title)
            builder
                .setContentTitle(
                    context.getString(R.string.missed_reminder_title_single, task.title.ifBlank { defaultTitle })
                )
                .setContentText(context.getString(R.string.missed_reminder_body_single))
                .setContentIntent(
                    PendingIntent.getActivity(
                        context,
                        (task.id * 100 + 6).toInt(),
                        open,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                )
        } else {
            notificationId = SUMMARY_NOTIFICATION_ID
            val open = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val defaultTitle = context.getString(R.string.task_default_title)
            val inbox = NotificationCompat.InboxStyle()
            missed.take(MAX_LISTED).forEach { inbox.addLine(it.title.ifBlank { defaultTitle }) }
            if (missed.size > MAX_LISTED) {
                val extra = missed.size - MAX_LISTED
                inbox.setSummaryText(
                    context.resources.getQuantityString(R.plurals.missed_reminder_summary_more, extra, extra)
                )
            }
            builder
                .setContentTitle(
                    context.resources.getQuantityString(R.plurals.missed_reminder_title_many, missed.size, missed.size)
                )
                .setContentText(missed.take(MAX_LISTED).joinToString(", ") { it.title.ifBlank { defaultTitle } })
                .setStyle(inbox)
                .setContentIntent(
                    PendingIntent.getActivity(
                        context,
                        SUMMARY_NOTIFICATION_ID,
                        open,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                )
        }

        try {
            nm.notify(notificationId, builder.build())
        } catch (_: SecurityException) {
            // Quyền thông báo có thể đã bị thu hồi
        }
    }
}
