package com.snaptask.app.data.local

import android.app.Application
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Builds each historical schema by hand, then lets Room migrate and validate it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class AppDatabaseMigrationTest {

    private val context = ApplicationProvider.getApplicationContext<Application>()

    private fun migrate(version: Int, createSql: String, insertSql: String): TaskEntity {
        val name = "migration_v$version.db"
        context.deleteDatabase(name)
        val path = context.getDatabasePath(name)
        path.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(path, null).use { db ->
            db.execSQL(createSql)
            db.execSQL(insertSql)
            db.version = version
        }
        val room = Room.databaseBuilder(context, AppDatabase::class.java, name)
            .addMigrations(AppDatabase.MIGRATION_1_4, AppDatabase.MIGRATION_2_4, AppDatabase.MIGRATION_3_4)
            .allowMainThreadQueries()
            .build()
        return try {
            runBlocking { room.taskDao().getAllTasksOnce().single() }
        } finally {
            room.close()
        }
    }

    @Test
    fun `v1 keeps photo status priority and subtasks`() {
        val task = migrate(
            version = 1,
            createSql = """CREATE TABLE tasks (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, title TEXT NOT NULL,
                imagePath TEXT NOT NULL, thumbnailPath TEXT NOT NULL, status TEXT NOT NULL, priority INTEGER NOT NULL,
                tag TEXT NOT NULL, subtasksJson TEXT NOT NULL, dueDate INTEGER, createdAt INTEGER NOT NULL,
                isSynced INTEGER NOT NULL)""",
            insertSql = """INSERT INTO tasks VALUES (7, 'Cũ', '/a.webp', '/t.webp', 'DONE', 3, 'WORK',
                '[{"id":"1","title":"b","isDone":true}]', NULL, 1000, 0)"""
        )

        assertEquals(7L, task.id)
        assertEquals("/a.webp", task.beforeImageUri)
        assertTrue(task.isCompleted)
        assertEquals("HIGH", task.priority)
        assertEquals(1, Converters.decodeSubTaskList(task.subTasksJson).size)
    }

    @Test
    fun `v2 keeps user data`() {
        val task = migrate(
            version = 2,
            createSql = """CREATE TABLE tasks (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, title TEXT NOT NULL,
                description TEXT NOT NULL, beforeImageUri TEXT NOT NULL, afterImageUri TEXT, completionCaption TEXT,
                isCompleted INTEGER NOT NULL, isPinnedToWidget INTEGER NOT NULL, priority TEXT NOT NULL,
                tag TEXT NOT NULL, subTasksJson TEXT NOT NULL, createdAt INTEGER NOT NULL, dueDate INTEGER,
                completedAt INTEGER, reminderTime INTEGER, reminderType TEXT NOT NULL)""",
            insertSql = """INSERT INTO tasks VALUES (3, 'Hai', 'ghi chú', '/a.webp', '/b.webp', 'ok', 1, 1, 'LOW',
                'PERSONAL', '[]', 1000, NULL, 2000, NULL, 'NONE')"""
        )

        assertEquals("/b.webp", task.afterImageUri)
        assertTrue(task.isCompleted)
        assertEquals("LOW", task.priority)
        assertEquals(2000L, task.completedAt)
    }

    @Test
    fun `v3 keeps user data`() {
        val task = migrate(
            version = 3,
            createSql = """CREATE TABLE tasks (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL,
                `description` TEXT NOT NULL, `beforeImageUri` TEXT NOT NULL, `afterImageUri` TEXT,
                `completionCaption` TEXT, `isCompleted` INTEGER NOT NULL, `isPinnedToWidget` INTEGER NOT NULL,
                `isFavorite` INTEGER NOT NULL, `folderName` TEXT NOT NULL, `priority` TEXT NOT NULL,
                `tag` TEXT NOT NULL, `subTasksJson` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `dueDate` INTEGER,
                `completedAt` INTEGER, `reminderTime` INTEGER, `reminderType` TEXT NOT NULL)""",
            insertSql = """INSERT INTO tasks VALUES (5, 'Ba', '', '/a.webp', NULL, NULL, 0, 0, 1, 'Nhà', 'HIGH',
                'PERSONAL', '[]', 1000, 9000, NULL, NULL, 'NONE')"""
        )

        assertEquals("Nhà", task.folderName)
        assertTrue(task.isFavorite)
        assertEquals(9000L, task.dueDate)
    }
}
