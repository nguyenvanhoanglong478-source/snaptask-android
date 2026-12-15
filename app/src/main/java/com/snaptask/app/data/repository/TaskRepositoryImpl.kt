package com.snaptask.app.data.repository

import android.content.Context
import com.snaptask.app.data.local.Converters
import com.snaptask.app.data.local.TaskDao
import com.snaptask.app.data.local.TaskEntity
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

    override suspend fun updateTask(task: Task): Unit = withContext(Dispatchers.IO) {
        val oldPathsToDelete = writeMutex.withLock {
            val existing = taskDao.getTaskById(task.id)
            taskDao.updateTask(TaskEntity.fromDomain(task))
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

    override suspend fun toggleTaskStatus(id: Long): Unit = withContext(Dispatchers.IO) {
        val changed = writeMutex.withLock {
            val task = taskDao.getTaskById(id) ?: return@withLock false
            val next = !task.isCompleted
            val now = clockMillis()
            val completedAt = if (next) now else null
            taskDao.toggleCompleted(id, next, completedAt)
            if (next) {
                cancelReminder(id)
                spawnNextRepeatIfNeeded(task, now)
            } else {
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
            val wasPending = existing != null && !existing.isCompleted
            taskDao.completeTask(taskId, true, afterImageUri, completionCaption, completedAt)
            val oldAfter = existing?.afterImageUri
            if (!oldAfter.isNullOrBlank() && oldAfter != afterImageUri && oldAfter != existing.beforeImageUri) {
                oldAfterToDelete = oldAfter
            }
            cancelReminder(taskId)
            if (wasPending && existing != null) {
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
                taskDao.renameFolderTasks(oldName, newName)
            }
            onTasksChanged()
        }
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

    private suspend fun spawnNextRepeatIfNeeded(completedEntity: TaskEntity, nowMillis: Long) {
        val cadence = getTaskRepeat(completedEntity.id)
            .takeIf { it != RepeatCadence.NONE }
            ?: RepeatCadence.fromKeyOrTag(completedEntity.tag)
        if (cadence == RepeatCadence.NONE) return

        // Avoid spawning duplicate pending occurrence if the user already toggled this recurring item once.
        val allExisting = taskDao.getAllTasksOnce()
        val hasDuplicatePending = allExisting.any { other ->
            !other.isCompleted &&
                other.id != completedEntity.id &&
                other.title.equals(completedEntity.title, ignoreCase = true) &&
                other.folderName.equals(completedEntity.folderName, ignoreCase = true) &&
                RepeatCadence.fromKeyOrTag(other.tag) == cadence
        }
        if (hasDuplicatePending) return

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

        val nextEntity = TaskEntity(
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

        val nextId = taskDao.insertTask(nextEntity)
        onTaskRepeatAssigned(nextId, cadence)
        if (nextReminder != null) {
            scheduleReminder(nextEntity.copy(id = nextId).toDomain())
        }
    }
}
