package com.snaptask.app.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
    private var pendingJob: Job? = null

    @Volatile
    private var offsetInitialized = false
    private val _locketOffsetFlow = MutableStateFlow(0)

    fun locketOffsetFlow(context: Context): StateFlow<Int> {
        if (!offsetInitialized) {
            synchronized(this) {
                if (!offsetInitialized) {
                    val saved = readStoredOffset(context)
                    _locketOffsetFlow.value = saved
                    offsetInitialized = true
                }
            }
        }
        return _locketOffsetFlow.asStateFlow()
    }

    fun readStoredOffset(context: Context): Int {
        return runCatching {
            context.applicationContext
                .getSharedPreferences(WIDGET_PREFS_NAME, Context.MODE_PRIVATE)
                .getInt(KEY_LOCKET_OFFSET, 0)
        }.getOrDefault(0)
    }

    fun advanceLocketOffset(context: Context, pendingCount: Int): Int {
        val current = locketOffsetFlow(context).value
        val next = WidgetTaskSelector.nextWrappedOffset(current, pendingCount)
        runCatching {
            context.applicationContext
                .getSharedPreferences(WIDGET_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putInt(KEY_LOCKET_OFFSET, next)
                .apply()
        }
        _locketOffsetFlow.value = next
        return next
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
                updateAllWidgets(appContext)
            }
        }
    }

    suspend fun updateAllWidgets(context: Context) {
        val appContext = context.applicationContext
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
