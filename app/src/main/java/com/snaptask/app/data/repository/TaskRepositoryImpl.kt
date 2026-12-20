package com.snaptask.app.data.repository

import android.content.Context
import com.snaptask.app.data.local.Converters
import com.snaptask.app.data.local.TaskDao
import com.snaptask.app.data.local.TaskEntity
import com.snaptask.app.data.preferences.FolderNames
import com.snaptask.app.data.preferences.RepeatCadence
import com.snaptask.app.domain.model.Task
import com.snaptask.app.reminder.TaskReminderScheduler
import com.snaptask.app.util.DateTimeUtils
import com.snaptask.app.util.FileUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

// Giới hạn biến của SQLite (999) nên chia nhỏ danh sách id khi cập nhật hàng loạt.
private const val RENAME_CHUNK_SIZE = 500

class TaskRepositoryImpl internal constructor(
    private val taskDao: TaskDao,
    private val scheduleReminder: (Task) -> Unit = {},
    private val cancelReminder: (Long) -> Unit = {},
    private val deleteImages: (Array<out String?>) -> Unit = { paths -> FileUtils.deleteTaskImages(*paths) },
    private val onTasksChanged: () -> Unit = {},
    private val onTaskDeleted: (Long) -> Unit = {},
    private val getTaskRepeat: (Long) -> RepeatCadence = { RepeatCadence.NONE },
    private val onTaskRepeatAssigned: (Long, RepeatCadence) -> Unit = { _, _ -> },
    private val clockMillis: () -> Long = { System.currentTimeMillis() }
) : TaskRepository {

    constructor(
        context: Context,
        taskDao: TaskDao,
        onTasksChanged: () -> Unit = {},
        onTaskDeleted: (Long) -> Unit = {},
        getTaskRepeat: (Long) -> RepeatCadence = { RepeatCadence.NONE },
        onTaskRepeatAssigned: (Long, RepeatCadence) -> Unit = { _, _ -> }
    ) : this(
        taskDao = taskDao,
        scheduleReminder = { task -> TaskReminderScheduler.scheduleReminder(context, task) },
        cancelReminder = { taskId -> TaskReminderScheduler.cancelReminder(context, taskId) },
        deleteImages = { paths -> FileUtils.deleteTaskImages(*paths) },
        onTasksChanged = onTasksChanged,
        onTaskDeleted = onTaskDeleted,
        getTaskRepeat = getTaskRepeat,
        onTaskRepeatAssigned = onTaskRepeatAssigned
    )

    private val writeMutex = Mutex()

    override fun getAllTasks(): Flow<List<Task>> {
        return taskDao.getAllTasksFlow().map { list -> list.map { it.toDomain() } }
    }

    override suspend fun getAllTasksOnce(): List<Task> = withContext(Dispatchers.IO) {
        taskDao.getAllTasksOnce().map { it.toDomain() }
    }

    override suspend fun createTask(task: Task): Long = withContext(Dispatchers.IO) {
        val insertedId = writeMutex.withLock {
            val id = taskDao.insertTask(TaskEntity.fromDomain(task))
            if (task.hasReminder && !task.isCompleted) {
                scheduleReminder(task.copy(id = id))
            }
            id
        }
        onTasksChanged()
        insertedId
    }

    override suspend fun createTasks(tasks: List<Task>): List<Long> = withContext(Dispatchers.IO) {
        if (tasks.isEmpty()) return@withContext emptyList()
        val ids = writeMutex.withLock {
            val inserted = taskDao.insertTasks(tasks.map { TaskEntity.fromDomain(it) })
            tasks.forEachIndexed { index, task ->
                val id = inserted.getOrNull(index) ?: return@forEachIndexed
                if (task.hasReminder && !task.isCompleted) {
                    scheduleReminder(task.copy(id = id))
                }
            }
            inserted
        }
        onTasksChanged()
        ids
    }

    override suspend fun updateTask(task: Task): Unit = withContext(Dispatchers.IO) {
        val oldPathsToDelete = writeMutex.withLock {
            val existing = taskDao.getTaskById(task.id)
            val entity = TaskEntity.fromDomain(task).let { incoming ->
                when {
                    !incoming.isCompleted -> incoming
                    // Keep the original completion time: it links a recurring task to its next occurrence.
                    existing?.isCompleted == true -> incoming.copy(completedAt = existing.completedAt ?: incoming.completedAt)
                    else -> incoming.copy(completedAt = incoming.completedAt ?: clockMillis())
                }
            }
            taskDao.updateTask(entity)
            if (existing != null && !existing.isCompleted && entity.isCompleted) {
                spawnNextRepeatIfNeeded(entity, entity.completedAt ?: clockMillis(), RepeatCadence.fromKeyOrTag(entity.tag))
            } else if (existing != null && existing.isCompleted && !entity.isCompleted) {
                removeUntouchedNextRepeat(existing)
            }
            val replaced = if (existing != null) {
                buildList {
                    val oldBefore = existing.beforeImageUri
                    if (oldBefore.isNotBlank() && oldBefore != task.beforeImageUri && oldBefore != task.afterImageUri) {
                        add(oldBefore)
                    }
                    val oldAfter = existing.afterImageUri
                    if (!oldAfter.isNullOrBlank() && oldAfter != task.afterImageUri && oldAfter != task.beforeImageUri) {
                        add(oldAfter)
                    }
                }
            } else {
                emptyList()
            }
            if (task.hasReminder && !task.isCompleted) {
                scheduleReminder(task)
            } else {
                cancelReminder(task.id)
            }
            replaced
        }
        if (oldPathsToDelete.isNotEmpty()) {
            deleteImages(oldPathsToDelete.toTypedArray())
        }
        onTasksChanged()
    }

    override suspend fun toggleTaskStatus(id: Long): Unit = changeCompletion(id, target = null)

    override suspend fun completeIfOpen(id: Long): Unit = changeCompletion(id, target = true)

    override suspend fun reopenTask(id: Long): Unit = changeCompletion(id, target = false)

    /** [target] null flips the current state; otherwise the call is a no-op when already in that state. */
    private suspend fun changeCompletion(id: Long, target: Boolean?): Unit = withContext(Dispatchers.IO) {
        val changed = writeMutex.withLock {
            val task = taskDao.getTaskById(id) ?: return@withLock false
            val next = target ?: !task.isCompleted
            if (next == task.isCompleted) return@withLock false
            val now = clockMillis()
            val completedAt = if (next) now else null
            taskDao.toggleCompleted(id, next, completedAt)
            if (next) {
                cancelReminder(id)
                spawnNextRepeatIfNeeded(task, now)
            } else {
                removeUntouchedNextRepeat(task)
                val reopened = task.toDomain().copy(isCompleted = false, completedAt = null)
                if (reopened.hasReminder) {
                    scheduleReminder(reopened)
                }
            }
            true
        }
        if (changed) {
            onTasksChanged()
        }
    }

    override suspend fun completeTaskWithProof(
        taskId: Long,
        afterImageUri: String?,
        completionCaption: String?,
        completedAt: Long
    ): Unit = withContext(Dispatchers.IO) {
        var oldAfterToDelete: String? = null
        writeMutex.withLock {
            val existing = taskDao.getTaskById(taskId)
            // Completing without a new photo must not wipe the proof captured earlier.
            val newAfter = afterImageUri ?: existing?.afterImageUri
            val newCaption = completionCaption ?: existing?.completionCaption?.takeIf { afterImageUri == null }
            val newCompletedAt = existing?.completedAt?.takeIf { existing.isCompleted } ?: completedAt
            taskDao.completeTask(taskId, true, newAfter, newCaption, newCompletedAt)
            val oldAfter = existing?.afterImageUri
            if (!oldAfter.isNullOrBlank() && oldAfter != newAfter && oldAfter != existing.beforeImageUri) {
                oldAfterToDelete = oldAfter
            }
            cancelReminder(taskId)
            if (existing != null && !existing.isCompleted) {
                spawnNextRepeatIfNeeded(existing, completedAt)
            }
        }
        val toDelete = oldAfterToDelete
        if (toDelete != null) {
            deleteImages(arrayOf(toDelete))
        }
        onTasksChanged()
    }

    override suspend fun renameFolderTasks(oldName: String, newName: String): Unit = withContext(Dispatchers.IO) {
        if (oldName.isNotBlank() && newName.isNotBlank() && oldName != newName) {
            writeMutex.withLock {
                // So khớp tên theo chuẩn tiếng Việt trong Kotlin (SQLite NOCASE chỉ lo A-Z), rồi cập nhật theo id.
                val ids = taskDao.getAllTasksOnce()
                    .filter { FolderNames.same(it.folderName, oldName) && it.folderName != newName }
                    .map { it.id }
                ids.chunked(RENAME_CHUNK_SIZE).forEach { chunk ->
                    taskDao.updateFolderNameForIds(chunk, newName)
                }
            }
            onTasksChanged()
        }
    }

    override suspend fun moveTasksToFolder(taskIds: List<Long>, folderName: String): Unit = withContext(Dispatchers.IO) {
        val uniqueIds = taskIds.distinct()
        if (uniqueIds.isEmpty() || folderName.isBlank()) return@withContext
        writeMutex.withLock {
            uniqueIds.chunked(RENAME_CHUNK_SIZE).forEach { chunk ->
                taskDao.updateFolderNameForIds(chunk, folderName)
            }
        }
        onTasksChanged()
    }

    override suspend fun completeTasks(taskIds: List<Long>): Unit = withContext(Dispatchers.IO) {
        val uniqueIds = taskIds.distinct()
        if (uniqueIds.isEmpty()) return@withContext
        val changed = writeMutex.withLock {
            val now = clockMillis()
            var anyChanged = false
            uniqueIds.forEach { id ->
                val task = taskDao.getTaskById(id) ?: return@forEach
                if (!task.isCompleted) {
                    taskDao.toggleCompleted(id, true, now)
                    cancelReminder(id)
                    spawnNextRepeatIfNeeded(task, now)
                    anyChanged = true
                }
            }
            anyChanged
        }
        if (changed) {
            onTasksChanged()
        }
    }

    override suspend fun deleteTasks(tasks: List<Task>): Unit = withContext(Dispatchers.IO) {
        if (tasks.isEmpty()) return@withContext
        val pathsToDelete = mutableSetOf<String>()
        val deletedIds = mutableListOf<Long>()
        writeMutex.withLock {
            tasks.forEach { task ->
                val existing = taskDao.getTaskById(task.id)
                taskDao.deleteTask(TaskEntity.fromDomain(task))
                cancelReminder(task.id)
                deletedIds.add(task.id)
                listOfNotNull(
                    task.beforeImageUri.takeIf { it.isNotBlank() },
                    task.afterImageUri?.takeIf { it.isNotBlank() },
                    existing?.beforeImageUri?.takeIf { it.isNotBlank() },
                    existing?.afterImageUri?.takeIf { it.isNotBlank() }
                ).forEach { pathsToDelete.add(it) }
            }
        }
        if (pathsToDelete.isNotEmpty()) {
            deleteImages(pathsToDelete.toTypedArray())
        }
        deletedIds.forEach { onTaskDeleted(it) }
        onTasksChanged()
    }

    override suspend fun deleteTask(task: Task, deleteImagesNow: Boolean): Unit = withContext(Dispatchers.IO) {
        val pathsToDelete = writeMutex.withLock {
            val existing = taskDao.getTaskById(task.id)
            taskDao.deleteTask(TaskEntity.fromDomain(task))
            cancelReminder(task.id)
            if (deleteImagesNow) {
                listOfNotNull(
                    task.beforeImageUri.takeIf { it.isNotBlank() },
                    task.afterImageUri?.takeIf { it.isNotBlank() },
                    existing?.beforeImageUri?.takeIf { it.isNotBlank() },
                    existing?.afterImageUri?.takeIf { it.isNotBlank() }
                ).distinct()
            } else {
                emptyList()
            }
        }
        if (pathsToDelete.isNotEmpty()) {
            deleteImages(pathsToDelete.toTypedArray())
        }
        onTaskDeleted(task.id)
        onTasksChanged()
    }

    override suspend fun restoreTask(task: Task): Long = withContext(Dispatchers.IO) {
        val restoredId = writeMutex.withLock {
            val id = taskDao.insertTask(TaskEntity.fromDomain(task))
            val restored = task.copy(id = id)
            if (restored.hasReminder && !restored.isCompleted) {
                scheduleReminder(restored)
            }
            id
        }
        onTasksChanged()
        restoredId
    }

    private fun repeatCadenceOf(entity: TaskEntity): RepeatCadence =
        getTaskRepeat(entity.id)
            .takeIf { it != RepeatCadence.NONE }
            ?: RepeatCadence.fromKeyOrTag(entity.tag)

    private suspend fun spawnNextRepeatIfNeeded(
        completedEntity: TaskEntity,
        nowMillis: Long,
        cadence: RepeatCadence = repeatCadenceOf(completedEntity)
    ) {
        if (cadence == RepeatCadence.NONE) return
        // Avoid spawning duplicate pending occurrence if the user already toggled this recurring item once.
        val allExisting = taskDao.getAllTasksOnce()
        val hasDuplicatePending = allExisting.any { other ->
            !other.isCompleted &&
                other.id != completedEntity.id &&
                other.title.equals(completedEntity.title, ignoreCase = true) &&
                FolderNames.same(other.folderName, completedEntity.folderName) &&
                RepeatCadence.fromKeyOrTag(other.tag) == cadence
        }
        if (hasDuplicatePending) return

        val nextEntity = buildNextOccurrence(completedEntity, cadence, nowMillis)
        val nextId = taskDao.insertTask(nextEntity)
        onTaskRepeatAssigned(nextId, cadence)
        if (nextEntity.reminderTime != null) {
            scheduleReminder(nextEntity.copy(id = nextId).toDomain())
        }
    }

    /** Undo of a completion: drop the occurrence it spawned, but only while the user has not edited it. */
    private suspend fun removeUntouchedNextRepeat(completedEntity: TaskEntity) {
        val completedAt = completedEntity.completedAt ?: return
        val cadence = repeatCadenceOf(completedEntity)
        if (cadence == RepeatCadence.NONE) return
        val expected = buildNextOccurrence(completedEntity, cadence, completedAt)
        val spawned = taskDao.getAllTasksOnce().firstOrNull { other ->
            other.id != completedEntity.id && other.copy(id = 0L) == expected
        } ?: return
        taskDao.deleteTask(spawned)
        cancelReminder(spawned.id)
        onTaskDeleted(spawned.id)
    }

    private fun buildNextOccurrence(
        completedEntity: TaskEntity,
        cadence: RepeatCadence,
        nowMillis: Long
    ): TaskEntity {
        val nextDue = completedEntity.dueDate?.takeIf { it > 0L }?.let { baseDue ->
            DateTimeUtils.computeNextRepeatMillis(baseDue, cadence, nowMillis)
        } ?: DateTimeUtils.computeNextRepeatMillis(nowMillis, cadence, nowMillis)

        val hasActiveReminder = completedEntity.reminderTime != null &&
            completedEntity.reminderTime > 0L &&
            !completedEntity.reminderType.equals("NONE", ignoreCase = true)
        val nextReminder = if (hasActiveReminder) {
            DateTimeUtils.computeNextRepeatMillis(completedEntity.reminderTime!!, cadence, nowMillis)
        } else {
            null
        }

        val resetSubTasks = Converters.decodeSubTaskList(completedEntity.subTasksJson)
            .map { it.copy(isDone = false) }
        val resetSubTasksJson = if (resetSubTasks.isEmpty()) "[]" else Converters.encodeSubTaskList(resetSubTasks)

        return TaskEntity(
            id = 0L,
            title = completedEntity.title,
            description = completedEntity.description,
            beforeImageUri = "",
            afterImageUri = null,
            completionCaption = null,
            isCompleted = false,
            isPinnedToWidget = completedEntity.isPinnedToWidget,
            isFavorite = completedEntity.isFavorite,
            folderName = completedEntity.folderName,
            priority = completedEntity.priority,
            tag = cadence.toTaskTag(),
            subTasksJson = resetSubTasksJson,
            createdAt = nowMillis,
            dueDate = nextDue,
            completedAt = null,
            reminderTime = nextReminder,
            reminderType = if (nextReminder != null) completedEntity.reminderType else "NONE"
        )
    }
}
