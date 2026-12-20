package com.snaptask.app.data.repository

import com.snaptask.app.domain.model.Task
import kotlinx.coroutines.flow.Flow

interface TaskRepository {
    fun getAllTasks(): Flow<List<Task>>
    suspend fun getAllTasksOnce(): List<Task>
    suspend fun createTask(task: Task): Long
    suspend fun createTasks(tasks: List<Task>): List<Long>
    suspend fun updateTask(task: Task)
    suspend fun toggleTaskStatus(id: Long)
    /** Completes the task only if it is still open, so repeated taps cannot reopen it. */
    suspend fun completeIfOpen(id: Long)
    /** Reopens the task only if it is completed (used by Undo). */
    suspend fun reopenTask(id: Long)
    suspend fun completeTaskWithProof(taskId: Long, afterImageUri: String?, completionCaption: String?, completedAt: Long = System.currentTimeMillis())
    suspend fun renameFolderTasks(oldName: String, newName: String)
    suspend fun moveTasksToFolder(taskIds: List<Long>, folderName: String)
    suspend fun completeTasks(taskIds: List<Long>)
    suspend fun deleteTasks(tasks: List<Task>)
    suspend fun deleteTask(task: Task, deleteImagesNow: Boolean = true)
    suspend fun restoreTask(task: Task): Long
}
