package com.snaptask.app

import android.app.ActivityManager
import android.app.Application
import coil.Coil
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.snaptask.app.data.local.AppDatabase
import com.snaptask.app.data.preferences.AppSettingsRepository
import com.snaptask.app.data.preferences.FolderPreferencesRepository
import com.snaptask.app.data.repository.TaskRepository
import com.snaptask.app.data.repository.TaskRepositoryImpl
import com.snaptask.app.reminder.TaskReminderReceiver
import com.snaptask.app.util.CrashLogStore
import com.snaptask.app.util.FileUtils
import com.snaptask.app.widget.SnapTaskWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SnapTaskApplication : Application() {

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var database: AppDatabase
        private set

    lateinit var taskRepository: TaskRepository
        private set

    lateinit var folderPreferences: FolderPreferencesRepository
        private set

    lateinit var appSettingsRepository: AppSettingsRepository
        private set

    override fun onCreate() {
        super.onCreate()

        @Suppress("DEPRECATION")
        val appVersion = runCatching {
            packageManager.getPackageInfo(packageName, 0).versionName
        }.getOrNull().orEmpty().ifBlank { "3.9.7" }
        CrashLogStore.install(this, appVersion)

        database = AppDatabase.getInstance(this)
        folderPreferences = FolderPreferencesRepository(this)
        appSettingsRepository = AppSettingsRepository(this)
        taskRepository = TaskRepositoryImpl(
            context = this,
            taskDao = database.taskDao(),
            onTasksChanged = { SnapTaskWidgetUpdater.requestUpdate(this) },
            onTaskDeleted = { id -> folderPreferences.removeTaskRepeat(id) },
            getTaskRepeat = { id -> folderPreferences.getTaskRepeat(id) },
            onTaskRepeatAssigned = { id, cadence -> folderPreferences.setTaskRepeat(id, cadence) }
        )

        // Ensure Notification & Alarm channels exist right at app startup so users can customize them in OS Settings.
        TaskReminderReceiver.ensureNotificationChannels(this)

        val isLowRamDevice = (getSystemService(ACTIVITY_SERVICE) as? ActivityManager)?.isLowRamDevice == true

        // Low-End RAM Tuning for Coil Image Loader:
        // Set maximum memory cache to 15% of total available RAM and prefer RGB_565
        val imageLoader = ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.15)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(50L * 1024 * 1024) // Cap disk cache at 50MB
                    .build()
            }
            .allowRgb565(true)
            .crossfade(!isLowRamDevice)
            .build()
        Coil.setImageLoader(imageLoader)

        // Background cleanup of leftover capture temp files, stale cache, and orphan snap photos on IO thread
        applicationScope.launch {
            FileUtils.clearTempCache(this@SnapTaskApplication)
            FileUtils.clearOldTempFiles(this@SnapTaskApplication)
            runCatching {
                val allTasks = database.taskDao().getAllTasksOnce()
                val referencedPaths = buildSet {
                    for (entity in allTasks) {
                        if (entity.beforeImageUri.isNotBlank()) add(entity.beforeImageUri)
                        entity.afterImageUri?.takeIf { it.isNotBlank() }?.let { add(it) }
                    }
                }
                // One day of grace so an unsaved draft survives the app being killed in the background.
                FileUtils.pruneOrphanSnaps(this@SnapTaskApplication, referencedPaths, minAgeMs = 24L * 60L * 60L * 1000L)
            }
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        // Aggressively free image cache when OS signals low memory or app moves to background
        @Suppress("DEPRECATION")
        if (level >= TRIM_MEMORY_RUNNING_LOW || level >= TRIM_MEMORY_UI_HIDDEN) {
            runCatching { Coil.imageLoader(this).memoryCache?.clear() }
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        runCatching { Coil.imageLoader(this).memoryCache?.clear() }
    }
}
