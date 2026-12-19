package com.snaptask.app.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.snaptask.app.R
import com.snaptask.app.SnapTaskApplication
import com.snaptask.app.data.preferences.FolderNames
import com.snaptask.app.data.preferences.FolderConfig
import com.snaptask.app.data.preferences.FolderPreferencesRepository
import com.snaptask.app.data.preferences.RepeatCadence
import com.snaptask.app.data.repository.TaskRepository
import com.snaptask.app.domain.model.Task
import com.snaptask.app.util.BackupAuthException
import com.snaptask.app.util.BackupErrorCode
import com.snaptask.app.util.BackupException
import com.snaptask.app.util.BackupManager
import com.snaptask.app.util.OneShotSecret
import com.snaptask.app.util.DateTimeUtils
import com.snaptask.app.util.FileUtils
import com.snaptask.app.widget.SnapTaskWidgetUpdater
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SnapTaskFeedback(
    val id: Long = System.nanoTime(),
    val message: String,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null,
    val onDismissWithoutAction: (() -> Unit)? = null
)

/** Trạng thái hộp thoại nhập mật khẩu khi khôi phục tệp mã hóa. */
data class RestorePrompt(
    val uri: Uri,
    val wrongPassword: Boolean,
    val isWorking: Boolean = false
)

class SnapTaskViewModel(
    private val appContext: Context,
    private val repository: TaskRepository,
    private val folderPrefs: FolderPreferencesRepository
) : ViewModel() {

    private val themePrefs = appContext.getSharedPreferences(THEME_PREFS_NAME, Context.MODE_PRIVATE)

    val tasksState: StateFlow<List<Task>?> = repository.getAllTasks()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = null
        )

    val folderConfig: StateFlow<FolderConfig> = folderPrefs.configFlow

    private val _restorePrompt = MutableStateFlow<RestorePrompt?>(null)
    /** Khác null khi tệp khôi phục được mã hóa và cần (hoặc nhập lại) mật khẩu. */
    val restorePrompt: StateFlow<RestorePrompt?> = _restorePrompt.asStateFlow()

    private val _themeMode = MutableStateFlow(
        themePrefs.getString(KEY_THEME_MODE, THEME_SYSTEM) ?: THEME_SYSTEM
    )
    val themeMode: StateFlow<String> = _themeMode.asStateFlow()

    private val _feedback = MutableSharedFlow<SnapTaskFeedback>(extraBufferCapacity = 64)
    val feedback: SharedFlow<SnapTaskFeedback> = _feedback.asSharedFlow()

    fun cycleThemeMode() {
        val nextMode = when (_themeMode.value) {
            THEME_SYSTEM -> THEME_LIGHT
            THEME_LIGHT -> THEME_DARK
            else -> THEME_SYSTEM
        }
        _themeMode.value = nextMode
        themePrefs.edit().putString(KEY_THEME_MODE, nextMode).apply()
        val label = when (nextMode) {
            THEME_LIGHT -> "Sáng (Vermilion Paper)"
            THEME_DARK -> "Tối (Vermilion Paper)"
            else -> "Theo hệ thống"
        }
        emitFeedback("Giao diện: $label")
    }

    fun syncDiscoveredFolders(tasks: List<Task>) {
        if (tasks.isNotEmpty()) {
            folderPrefs.syncDiscoveredFolders(tasks.map { it.folderName })
        }
    }

    fun syncDiscoveredFolderNames(folderNames: Collection<String>) {
        if (folderNames.isNotEmpty()) {
            folderPrefs.syncDiscoveredFolders(folderNames.toList())
        }
    }

    fun saveCameraTask(
        newTask: Task,
        cadence: RepeatCadence,
        onSaved: () -> Unit
    ) {
        launchSafely("Không thể lưu việc. Vui lòng kiểm tra dung lượng bộ nhớ trống.") {
            val createdId = repository.createTask(newTask)
            if (cadence != RepeatCadence.NONE) {
                folderPrefs.setTaskRepeat(createdId, cadence)
                SnapTaskWidgetUpdater.requestUpdate(appContext)
            }
            onSaved()
            val reminderNotice = buildReminderNotice(newTask)
            emitFeedback("Đã lưu việc cần làm!$reminderNotice")
        }
    }

    fun saveQuickNote(
        noteTask: Task,
        onSaved: () -> Unit
    ) {
        launchSafely("Không thể lưu ghi chú. Vui lòng kiểm tra dung lượng bộ nhớ trống.") {
            repository.createTask(noteTask)
            onSaved()
            val reminderNotice = buildReminderNotice(noteTask)
            emitFeedback("Đã lưu ghi chú!$reminderNotice")
        }
    }

    fun quickCompleteTask(task: Task) {
        launchSafely("Không thể cập nhật trạng thái công việc.") {
            repository.completeTaskWithProof(
                taskId = task.id,
                afterImageUri = null,
                completionCaption = null,
                completedAt = System.currentTimeMillis()
            )
            val titlePreview = task.title.take(28)
            _feedback.tryEmit(
                SnapTaskFeedback(
                    message = "Đã hoàn thành \"$titlePreview\"",
                    actionLabel = "Hoàn tác",
                    onAction = {
                        launchSafely("Không thể cập nhật trạng thái công việc.") {
                            repository.reopenTask(task.id)
                        }
                    }
                )
            )
        }
    }

    fun toggleTaskStatus(task: Task) {
        launchSafely("Không thể cập nhật trạng thái công việc.") {
            repository.toggleTaskStatus(task.id)
        }
    }

    fun saveTaskDetail(updated: Task, repeatCadence: RepeatCadence? = null) {
        launchSafely("Không thể lưu chỉnh sửa công việc.") {
            val taskToSave = if (repeatCadence != null) {
                updated.copy(tag = repeatCadence.toTaskTag())
            } else {
                updated
            }
            repository.updateTask(taskToSave)
            if (repeatCadence != null) {
                folderPrefs.setTaskRepeat(taskToSave.id, repeatCadence)
                SnapTaskWidgetUpdater.requestUpdate(appContext)
            }
            val reminderNotice = buildReminderNotice(taskToSave)
            emitFeedback("Đã cập nhật việc cần làm!$reminderNotice")
        }
    }

    fun deleteTaskWithUndo(
        toDelete: Task,
        onDeleted: () -> Unit
    ) {
        launchSafely("Không thể xóa công việc lúc này.") {
            val savedRepeat = folderPrefs.getTaskRepeat(toDelete.id)
                .takeIf { it != RepeatCadence.NONE }
                ?: RepeatCadence.fromKeyOrTag(toDelete.tag)

            // Defer image file deletion until the Undo snackbar closes without Undo so photos restore 100% intact.
            repository.deleteTask(toDelete, deleteImagesNow = false)
            onDeleted()
            val titlePreview = toDelete.title.take(26)
            _feedback.tryEmit(
                SnapTaskFeedback(
                    message = "Đã xóa \"$titlePreview\"",
                    actionLabel = "Hoàn tác",
                    onAction = {
                        launchSafely("Không thể khôi phục công việc vừa xóa.") {
                            val restoredId = repository.restoreTask(toDelete)
                            if (savedRepeat != RepeatCadence.NONE) {
                                folderPrefs.setTaskRepeat(restoredId, savedRepeat)
                                SnapTaskWidgetUpdater.requestUpdate(appContext)
                            }
                            emitFeedback("Đã khôi phục công việc!")
                        }
                    },
                    onDismissWithoutAction = {
                        viewModelScope.launch(Dispatchers.IO) {
                            FileUtils.deleteTaskImages(toDelete.beforeImageUri, toDelete.afterImageUri)
                        }
                    }
                )
            )
        }
    }

    fun saveAfterProof(
        targetTask: Task,
        afterUri: String,
        caption: String,
        onSaved: () -> Unit
    ) {
        launchSafely("Không thể lưu ảnh kết quả. Vui lòng thử lại.") {
            repository.completeTaskWithProof(
                taskId = targetTask.id,
                afterImageUri = afterUri,
                completionCaption = caption.ifBlank { null },
                completedAt = System.currentTimeMillis()
            )
            onSaved()
            emitFeedback("Đã lưu ảnh kết quả Trước / Sau!")
        }
    }

    fun prepareShareCard(
        latestSnapshot: Task,
        currentSelected: Task?,
        onReady: (Long) -> Unit
    ) {
        launchSafely("Không thể mở thẻ chia sẻ lúc này.") {
            if (latestSnapshot != currentSelected) {
                repository.updateTask(latestSnapshot)
            }
            onReady(latestSnapshot.id)
        }
    }

    fun toggleSmartUrgent(enabled: Boolean) {
        folderPrefs.setSmartUrgentEnabled(enabled)
        SnapTaskWidgetUpdater.requestUpdate(appContext)
    }

    fun toggleSmartProof(enabled: Boolean) {
        folderPrefs.setSmartProofEnabled(enabled)
        SnapTaskWidgetUpdater.requestUpdate(appContext)
    }

    fun moveFolder(index: Int, delta: Int) {
        folderPrefs.moveFolder(index, delta)
        SnapTaskWidgetUpdater.requestUpdate(appContext)
    }

    fun saveFolder(
        editingId: String?,
        name: String,
        iconKey: String,
        colorHex: Long,
        makeDefault: Boolean
    ) {
        val result = folderPrefs.saveFolder(
            editingId = editingId,
            rawName = name,
            iconKey = iconKey,
            colorHex = colorHex,
            makeDefault = makeDefault
        )
        if (result.rejectedDuplicate) {
            emitFeedback("Đã có thư mục tên \"${result.newName}\". Bạn chọn một tên khác nhé.")
            return
        }
        val oldName = result.oldNameIfRenamed
        val newName = result.newName
        if (oldName != null) {
            launchSafely("Không thể đổi tên thư mục cho các công việc.") {
                repository.renameFolderTasks(oldName, newName)
            }
        } else {
            SnapTaskWidgetUpdater.requestUpdate(appContext)
        }
    }

    fun deleteFolder(id: String) {
        val removedName = folderPrefs.deleteFolder(id)
        if (removedName != null) {
            launchSafely("Không thể cập nhật thư mục cho công việc.") {
                repository.renameFolderTasks(
                    removedName,
                    FolderPreferencesRepository.UNASSIGNED_FOLDER_NAME
                )
            }
        } else {
            SnapTaskWidgetUpdater.requestUpdate(appContext)
        }
    }

    fun exportBackup(destinationUri: Uri, password: String? = null) {
        launchSafely(appContext.getString(R.string.backup_error_export_failed)) {
            val passwordChars = password?.takeIf { it.isNotEmpty() }?.toCharArray()
            val result = try {
                withContext(Dispatchers.IO) {
                    val allTasks = repository.getAllTasksOnce()
                    val config = folderPrefs.configFlow.value
                    BackupManager.exportToUri(
                        context = appContext,
                        destinationUri = destinationUri,
                        tasks = allTasks,
                        folders = config.folders,
                        repeatByTaskId = config.repeatByTaskId,
                        password = passwordChars
                    )
                }
            } finally {
                passwordChars?.fill('\u0000')
            }
            folderPrefs.recordBackupSuccess(System.currentTimeMillis())
            val msgRes = if (passwordChars != null) {
                R.string.backup_export_success_protected
            } else {
                R.string.backup_export_success
            }
            emitFeedback(appContext.getString(msgRes, result.taskCount, result.photoCount))
        }
    }

    fun dismissBackupReminder() {
        folderPrefs.dismissBackupReminder(System.currentTimeMillis())
    }

    // Mật khẩu xuất sao lưu chỉ sống trong RAM của ViewModel (qua xoay màn hình lúc SAF mở), dùng 1 lần.
    private val pendingExportPassword = OneShotSecret()

    fun stageExportPassword(password: String?) = pendingExportPassword.stage(password)

    fun consumeExportPassword(): String? = pendingExportPassword.consume()

    /**
     * Kết quả SAF của luồng xuất có mật khẩu. Nếu phiên mật khẩu đã mất (vd. tiến trình bị kill lúc SAF mở)
     * thì tuyệt đối không ghi tệp không mã hóa: xóa tệp rỗng vừa tạo và báo người dùng.
     */
    fun exportProtectedBackup(destinationUri: Uri) {
        val password = consumeExportPassword()
        if (password.isNullOrEmpty()) {
            viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    android.provider.DocumentsContract.deleteDocument(appContext.contentResolver, destinationUri)
                }
            }
            emitFeedback(appContext.getString(R.string.backup_error_session_expired))
            return
        }
        exportBackup(destinationUri, password)
    }

    fun cancelRestorePrompt() {
        _restorePrompt.value = null
    }

    fun importBackup(sourceUri: Uri, password: String? = null) {
        viewModelScope.launch {
            val passwordChars = password?.takeIf { it.isNotEmpty() }?.toCharArray()
            try {
                importBackupInternal(sourceUri, passwordChars)
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                if (t is BackupAuthException && passwordChars != null) {
                    // Sai mật khẩu: giữ hộp thoại, báo lỗi để nhập lại mà không phải chọn lại tệp.
                    _restorePrompt.value = RestorePrompt(sourceUri, wrongPassword = true)
                    return@launch
                }
                _restorePrompt.value = null
                emitFeedback(resolveBackupErrorMessage(appContext, t))
            } finally {
                passwordChars?.fill('\u0000')
            }
        }
    }

    private suspend fun importBackupInternal(sourceUri: Uri, passwordChars: CharArray?) {
        run {
            if (passwordChars == null) {
                val encrypted = withContext(Dispatchers.IO) { BackupManager.isEncryptedBackup(appContext, sourceUri) }
                if (encrypted) {
                    _restorePrompt.value = RestorePrompt(sourceUri, wrongPassword = false)
                    return
                }
            } else {
                _restorePrompt.value = RestorePrompt(sourceUri, wrongPassword = false, isWorking = true)
            }
            val summary = withContext(Dispatchers.IO) {
                val payload = BackupManager.importFromUri(appContext, sourceUri, passwordChars)
                folderPrefs.mergeImportedFolders(payload.folders)
                val existing = repository.getAllTasksOnce()
                val existingKeys = existing.map { Triple(it.title.trim().lowercase(), it.createdAt, FolderNames.normalize(it.folderName)) }.toHashSet()

                val toInsert = mutableListOf<Task>()
                val repeatByInsertPosition = mutableMapOf<Int, RepeatCadence>()
                var skippedCount = 0
                payload.tasks.forEachIndexed { idx, task ->
                    val key = Triple(task.title.trim().lowercase(), task.createdAt, FolderNames.normalize(task.folderName))
                    if (existingKeys.add(key)) {
                        payload.repeatByImportedIndex[idx]
                            ?.takeIf { it != RepeatCadence.NONE }
                            ?.let { repeatByInsertPosition[toInsert.size] = it }
                        toInsert.add(task)
                    } else {
                        // Clean up extracted duplicate photos so they don't linger until next startup GC
                        FileUtils.deleteTaskImages(task.beforeImageUri, task.afterImageUri)
                        skippedCount++
                    }
                }

                val createdIds = try {
                    repository.createTasks(toInsert)
                } catch (t: Throwable) {
                    // Chèn lỗi: bỏ ảnh vừa bung của phiên này, dữ liệu cũ không bị đụng tới.
                    toInsert.forEach { FileUtils.deleteTaskImages(it.beforeImageUri, it.afterImageUri) }
                    throw t
                }
                // Một lần ghi SharedPreferences cho toàn bộ chu kỳ lặp.
                val repeatsById = repeatByInsertPosition.mapNotNull { (position, cadence) ->
                    createdIds.getOrNull(position)?.let { it to cadence }
                }.toMap()
                folderPrefs.setTaskRepeats(repeatsById)
                val importedCount = createdIds.size
                val importedPhotos = if (importedCount == 0) 0 else countUniqueTaskPhotos(toInsert)
                Triple(importedCount, skippedCount, importedPhotos)
            }
            _restorePrompt.value = null
            SnapTaskWidgetUpdater.requestUpdate(appContext)
            val (imported, skipped, photos) = summary
            emitFeedback(formatImportSummary(appContext, imported, skipped, photos))
        }
    }

    private fun buildReminderNotice(task: Task): String {
        val offset = DateTimeUtils.formatReminderOffsetLabel(task.reminderTime, task.hasReminder)
        return if (offset.isNotEmpty()) " · Nhắc $offset" else ""
    }

    private fun emitFeedback(message: String) {
        _feedback.tryEmit(SnapTaskFeedback(message = message))
    }

    private fun launchSafely(
        errorMessage: String,
        block: suspend () -> Unit
    ) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                emitFeedback(errorMessage)
            }
        }
    }

    companion object {
        const val THEME_PREFS_NAME = "snaptask_theme_prefs"
        const val KEY_THEME_MODE = "theme_mode"
        const val THEME_SYSTEM = "SYSTEM"
        const val THEME_LIGHT = "LIGHT"
        const val THEME_DARK = "DARK"

        fun factory(application: SnapTaskApplication): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return SnapTaskViewModel(
                        appContext = application.applicationContext,
                        repository = application.taskRepository,
                        folderPrefs = application.folderPreferences
                    ) as T
                }
            }
    }
}

internal fun countUniqueTaskPhotos(tasks: List<Task>): Int {
    val uniqueUris = HashSet<String>()
    tasks.forEach { task ->
        task.beforeImageUri.trim().takeIf { it.isNotEmpty() }?.let(uniqueUris::add)
        task.afterImageUri?.trim()?.takeIf { it.isNotEmpty() }?.let(uniqueUris::add)
    }
    return uniqueUris.size
}

internal fun formatImportSummary(imported: Int, skipped: Int, photos: Int): String =
    when {
        imported == 0 && skipped > 0 ->
            "Không có việc mới nào được thêm (đã bỏ qua $skipped việc trùng)."
        skipped > 0 ->
            "Đã khôi phục $imported việc ($photos ảnh), bỏ qua $skipped việc trùng."
        else ->
            "Đã khôi phục $imported việc và $photos ảnh!"
    }

internal fun formatImportSummary(
    context: Context,
    imported: Int,
    skipped: Int,
    photos: Int
): String = when {
    imported == 0 && skipped > 0 ->
        context.getString(R.string.backup_import_all_skipped, skipped)
    skipped > 0 ->
        context.getString(R.string.backup_import_partial, imported, photos, skipped)
    else ->
        context.getString(R.string.backup_import_success, imported, photos)
}

internal fun resolveBackupErrorMessage(context: Context, error: Throwable): String =
    when {
        error is BackupAuthException ->
            context.getString(R.string.backup_error_wrong_password)
        error is BackupException && error.errorCode == BackupErrorCode.UNZIP_LIMIT_EXCEEDED ->
            context.getString(R.string.backup_error_unzip_limit)
        else ->
            context.getString(R.string.backup_error_import_failed)
    }
