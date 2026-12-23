package com.snaptask.app.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

object SnapTaskWidgetUpdater {
    private const val WIDGET_PREFS_NAME = "snaptask_widget_prefs"
    private const val KEY_LOCKET_OFFSET = "locket_offset"
    private const val COALESCE_DELAY_MS = 120L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val updateMutex = Mutex()
    private val debounceLock = Any()
    private val offsetLock = Any()
    private var pendingJob: Job? = null

    private val _widgetOffsetsFlow = MutableStateFlow<Map<Int, Int>>(emptyMap())

    private fun offsetPrefKey(widgetId: Int): String = "${KEY_LOCKET_OFFSET}_$widgetId"

    fun resolveWidgetId(context: Context, glanceId: GlanceId): Int {
        return runCatching {
            GlanceAppWidgetManager(context.applicationContext).getAppWidgetId(glanceId)
        }.getOrElse {
            glanceId.hashCode()
        }
    }

    fun readStoredOffset(context: Context, widgetId: Int = 0): Int {
        return runCatching {
            val prefs = context.applicationContext
                .getSharedPreferences(WIDGET_PREFS_NAME, Context.MODE_PRIVATE)
            val key = offsetPrefKey(widgetId)
            if (prefs.contains(key)) {
                prefs.getInt(key, 0)
            } else {
                prefs.getInt(KEY_LOCKET_OFFSET, 0)
            }
        }.getOrDefault(0)
    }

    fun offsetFlow(context: Context, widgetId: Int): Flow<Int> {
        val appContext = context.applicationContext
        synchronized(offsetLock) {
            if (!_widgetOffsetsFlow.value.containsKey(widgetId)) {
                val saved = readStoredOffset(appContext, widgetId)
                _widgetOffsetsFlow.update { it + (widgetId to saved) }
            }
        }
        return _widgetOffsetsFlow
            .map { it[widgetId] ?: 0 }
            .distinctUntilChanged()
    }

    fun advanceWidgetOffset(context: Context, widgetId: Int, pendingCount: Int): Int {
        val appContext = context.applicationContext
        val next = synchronized(offsetLock) {
            val current = _widgetOffsetsFlow.value[widgetId] ?: readStoredOffset(appContext, widgetId)
            val computed = WidgetTaskSelector.nextWrappedOffset(current, pendingCount)
            runCatching {
                appContext
                    .getSharedPreferences(WIDGET_PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putInt(offsetPrefKey(widgetId), computed)
                    .apply()
            }
            _widgetOffsetsFlow.update { it + (widgetId to computed) }
            computed
        }
        return next
    }

    fun clearWidgetOffsets(context: Context, appWidgetIds: IntArray) {
        if (appWidgetIds.isEmpty()) return
        val appContext = context.applicationContext
        synchronized(offsetLock) {
            runCatching {
                val editor = appContext
                    .getSharedPreferences(WIDGET_PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                appWidgetIds.forEach { editor.remove(offsetPrefKey(it)) }
                editor.apply()
            }
            _widgetOffsetsFlow.update { it - appWidgetIds.toSet() }
        }
    }

    /**
     * Coalesces rapid DB write notifications so Glance 1.1.1's SessionWorker never gets hit by
     * overlapping concurrent updateAll() CancellationException storms.
     */
    fun requestUpdate(context: Context) {
        val appContext = context.applicationContext
        synchronized(debounceLock) {
            pendingJob?.cancel()
            pendingJob = scope.launch {
                delay(COALESCE_DELAY_MS)
                performUpdateAll(appContext)
            }
        }
    }

    suspend fun updateAllWidgets(context: Context) {
        val appContext = context.applicationContext
        // Cancel any coalesced DB-write refresh queued moments earlier to prevent a double refresh.
        synchronized(debounceLock) {
            pendingJob?.cancel()
            pendingJob = null
        }
        performUpdateAll(appContext)
    }

    suspend fun updateFocusWidget(context: Context, glanceId: GlanceId) {
        val appContext = context.applicationContext
        val appWidgetId = runCatching {
            GlanceAppWidgetManager(appContext).getAppWidgetId(glanceId)
        }.getOrNull()
        val providerClass = appWidgetId?.let { id ->
            runCatching {
                AppWidgetManager.getInstance(appContext).getAppWidgetInfo(id)?.provider?.className
            }.getOrNull()
        }
        updateMutex.withLock {
            when (providerClass) {
                LocketFocusWidgetReceiver::class.java.name ->
                    safeUpdateWidget { LocketFocusWidget().update(appContext, glanceId) }
                SnapTaskWidgetReceiver::class.java.name ->
                    safeUpdateWidget { SnapTaskWidget().update(appContext, glanceId) }
                else -> {
                    safeUpdateWidget { SnapTaskWidget().update(appContext, glanceId) }
                    safeUpdateWidget { LocketFocusWidget().update(appContext, glanceId) }
                }
            }
        }
    }

    private suspend fun performUpdateAll(appContext: Context) {
        updateMutex.withLock {
            safeUpdateWidget { SnapTaskWidget().updateAll(appContext) }
            safeUpdateWidget { LocketFocusWidget().updateAll(appContext) }
            safeUpdateWidget { NotionStackWidget().updateAll(appContext) }
        }
    }

    private suspend inline fun safeUpdateWidget(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            // Isolate individual widget failures so other placed widgets still update cleanly.
        }
    }
}
