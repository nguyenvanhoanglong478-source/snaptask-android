package com.snaptask.app.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.snaptask.app.data.local.AppDatabase
import com.snaptask.app.widget.SnapTaskWidgetUpdater
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class BootReceiver : BroadcastReceiver() {

    companion object {
        private const val ACTION_EXACT_ALARM_STATE_CHANGED =
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED"
    }

    /** Chỉ khởi động lại máy / cập nhật app mới có thể làm lỡ nhắc; đổi giờ chỉ cần đặt lịch lại. */
    private fun mayHaveMissedReminders(action: String): Boolean =
        action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == ACTION_EXACT_ALARM_STATE_CHANGED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED
        ) {
            val appContext = context.applicationContext
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    withTimeoutOrNull(8_000L) {
                        val db = AppDatabase.getInstance(appContext)
                        val now = System.currentTimeMillis()
                        val firedLog = FiredReminderLog.snapshot(appContext)
                        val plan = BootReminderPlanner.classify(
                            tasks = db.taskDao().getPendingTasksWithReminder(),
                            nowMillis = now,
                            alreadyFired = { id, time -> FiredReminderLog.contains(firedLog, id, time) }
                        )
                        for (entity in plan.future) {
                            TaskReminderScheduler.scheduleReminder(appContext, entity.toDomain())
                        }
                        if (mayHaveMissedReminders(action) && plan.missedRecent.isNotEmpty()) {
                            MissedReminderNotifier.notify(appContext, plan.missedRecent)
                            plan.missedRecent.forEach { entity ->
                                entity.reminderTime?.let { FiredReminderLog.record(appContext, entity.id, it) }
                            }
                        }
                        SnapTaskWidgetUpdater.updateAllWidgets(appContext)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Throwable) {
                    // Guard boot receiver against transient storage/alarm failures
                } finally {
                    runCatching { pendingResult.finish() }
                }
            }
        }
    }
}
