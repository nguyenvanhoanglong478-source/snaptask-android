package com.snaptask.app.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {

    @Query("SELECT * FROM tasks ORDER BY isPinnedToWidget DESC, createdAt DESC")
    fun getAllTasksFlow(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks ORDER BY createdAt ASC")
    suspend fun getAllTasksOnce(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE id = :id LIMIT 1")
    suspend fun getTaskById(id: Long): TaskEntity?

    @Query(
        """
        SELECT * FROM tasks
        WHERE isCompleted = 0
        ORDER BY
            isPinnedToWidget DESC,
            CASE WHEN priority = 'HIGH' THEN 0 ELSE 1 END ASC,
            CASE
                WHEN (reminderTime IS NOT NULL AND reminderTime > 0 AND reminderType != 'NONE')
                  OR (dueDate IS NOT NULL AND dueDate > 0)
                THEN 0
                ELSE 1
            END ASC,
            CASE
                WHEN (reminderTime IS NOT NULL AND reminderTime > 0 AND reminderType != 'NONE')
                  OR (dueDate IS NOT NULL AND dueDate > 0)
                THEN COALESCE(
                    NULLIF(CASE WHEN reminderType != 'NONE' THEN reminderTime ELSE NULL END, 0),
                    NULLIF(dueDate, 0),
                    createdAt
                )
                ELSE 0
            END ASC,
            CASE priority WHEN 'HIGH' THEN 0 WHEN 'MEDIUM' THEN 1 ELSE 2 END ASC,
            createdAt DESC
        LIMIT 5
        """
    )
    suspend fun getPendingTasksForWidget(): List<TaskEntity>

    @Query(
        """
        SELECT * FROM tasks
        WHERE isCompleted = 0
        ORDER BY
            isPinnedToWidget DESC,
            CASE WHEN priority = 'HIGH' THEN 0 ELSE 1 END ASC,
            CASE
                WHEN (reminderTime IS NOT NULL AND reminderTime > 0 AND reminderType != 'NONE')
                  OR (dueDate IS NOT NULL AND dueDate > 0)
                THEN 0
                ELSE 1
            END ASC,
            CASE
                WHEN (reminderTime IS NOT NULL AND reminderTime > 0 AND reminderType != 'NONE')
                  OR (dueDate IS NOT NULL AND dueDate > 0)
                THEN COALESCE(
                    NULLIF(CASE WHEN reminderType != 'NONE' THEN reminderTime ELSE NULL END, 0),
                    NULLIF(dueDate, 0),
                    createdAt
                )
                ELSE 0
            END ASC,
            CASE priority WHEN 'HIGH' THEN 0 WHEN 'MEDIUM' THEN 1 ELSE 2 END ASC,
            createdAt DESC
        LIMIT 5
        """
    )
    fun getPendingTasksForWidgetFlow(): Flow<List<TaskEntity>>

    @Query("SELECT COUNT(*) FROM tasks WHERE isCompleted = 1")
    fun getCompletedCountFlow(): Flow<Int>

    @Query("SELECT COUNT(*) FROM tasks")
    fun getTotalCountFlow(): Flow<Int>

    @Query("SELECT * FROM tasks WHERE isCompleted = 0 AND reminderTime IS NOT NULL AND reminderTime > :now AND reminderType != 'NONE' ORDER BY reminderTime ASC")
    suspend fun getPendingTasksWithFutureReminder(now: Long): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE isCompleted = 0 AND reminderTime IS NOT NULL AND reminderType != 'NONE' ORDER BY reminderTime ASC")
    suspend fun getPendingTasksWithReminder(): List<TaskEntity>

    @Query("SELECT COUNT(*) FROM tasks WHERE isCompleted = 1")
    suspend fun getCompletedCount(): Int

    @Query("SELECT COUNT(*) FROM tasks")
    suspend fun getTotalCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: TaskEntity): Long

    /** Chèn hàng loạt trong một giao dịch Room (dùng khi khôi phục sao lưu). */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTasks(tasks: List<TaskEntity>): List<Long>

    @Update
    suspend fun updateTask(task: TaskEntity)

    @Query("UPDATE tasks SET isCompleted = :isCompleted, afterImageUri = :afterUri, completionCaption = :caption, completedAt = :completedAt WHERE id = :id")
    suspend fun completeTask(id: Long, isCompleted: Boolean, afterUri: String?, caption: String?, completedAt: Long?)

    @Query("UPDATE tasks SET isCompleted = :isCompleted, completedAt = :completedAt WHERE id = :id")
    suspend fun toggleCompleted(id: Long, isCompleted: Boolean, completedAt: Long?)

    @Query("UPDATE tasks SET reminderTime = :reminderTime, reminderType = :reminderType WHERE id = :id")
    suspend fun updateTaskReminder(id: Long, reminderTime: Long?, reminderType: String)

    @Query("UPDATE tasks SET folderName = :newName WHERE folderName = :oldName")
    suspend fun renameFolderTasks(oldName: String, newName: String)

    @Query("UPDATE tasks SET folderName = :newName WHERE id IN (:ids)")
    suspend fun updateFolderNameForIds(ids: List<Long>, newName: String)

    @Delete
    suspend fun deleteTask(task: TaskEntity)
}
