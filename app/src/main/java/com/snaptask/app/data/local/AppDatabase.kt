package com.snaptask.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [TaskEntity::class], version = 4, exportSchema = true)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun taskDao(): TaskDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private fun createTasksIndices(db: SupportSQLiteDatabase) {
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_tasks_isCompleted` ON `tasks` (`isCompleted`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_tasks_folderName` ON `tasks` (`folderName`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_tasks_createdAt` ON `tasks` (`createdAt`)")
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_tasks_isCompleted_reminderTime` ON `tasks` (`isCompleted`, `reminderTime`)"
            )
        }

        private fun rebuildLegacyTasksToV4(db: SupportSQLiteDatabase) {
            val existingColumns = buildSet {
                db.query("PRAGMA table_info(`tasks`)").use { cursor ->
                    val nameIdx = cursor.getColumnIndex("name")
                    while (cursor.moveToNext()) {
                        if (nameIdx >= 0) {
                            add(cursor.getString(nameIdx))
                        }
                    }
                }
            }

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `tasks_v4` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `title` TEXT NOT NULL,
                    `description` TEXT NOT NULL,
                    `beforeImageUri` TEXT NOT NULL,
                    `afterImageUri` TEXT,
                    `completionCaption` TEXT,
                    `isCompleted` INTEGER NOT NULL,
                    `isPinnedToWidget` INTEGER NOT NULL,
                    `isFavorite` INTEGER NOT NULL,
                    `folderName` TEXT NOT NULL,
                    `priority` TEXT NOT NULL,
                    `tag` TEXT NOT NULL,
                    `subTasksJson` TEXT NOT NULL,
                    `createdAt` INTEGER NOT NULL,
                    `dueDate` INTEGER,
                    `completedAt` INTEGER,
                    `reminderTime` INTEGER,
                    `reminderType` TEXT NOT NULL
                )
                """.trimIndent()
            )

            if (existingColumns.isNotEmpty()) {
                fun colOr(col: String, fallbackSql: String): String {
                    return if (col in existingColumns) "COALESCE(`$col`, $fallbackSql)" else fallbackSql
                }

                fun nullableCol(col: String): String {
                    return if (col in existingColumns) "`$col`" else "NULL"
                }

                val beforeExpr = when {
                    "beforeImageUri" in existingColumns -> "COALESCE(`beforeImageUri`, '')"
                    "imagePath" in existingColumns -> "COALESCE(`imagePath`, '')"
                    else -> "''"
                }

                db.execSQL(
                    """
                    INSERT INTO `tasks_v4` (
                        `id`, `title`, `description`, `beforeImageUri`, `afterImageUri`,
                        `completionCaption`, `isCompleted`, `isPinnedToWidget`, `isFavorite`,
                        `folderName`, `priority`, `tag`, `subTasksJson`, `createdAt`,
                        `dueDate`, `completedAt`, `reminderTime`, `reminderType`
                    )
                    SELECT
                        ${if ("id" in existingColumns) "`id`" else "NULL"},
                        ${colOr("title", "''")},
                        ${colOr("description", "''")},
                        $beforeExpr,
                        ${nullableCol("afterImageUri")},
                        ${nullableCol("completionCaption")},
                        ${colOr("isCompleted", "0")},
                        ${colOr("isPinnedToWidget", "0")},
                        ${colOr("isFavorite", "0")},
                        ${colOr("folderName", "'Cá nhân'")},
                        ${colOr("priority", "'MEDIUM'")},
                        ${colOr("tag", "'PERSONAL'")},
                        ${colOr("subTasksJson", "'[]'")},
                        ${colOr("createdAt", "0")},
                        ${nullableCol("dueDate")},
                        ${nullableCol("completedAt")},
                        ${nullableCol("reminderTime")},
                        ${colOr("reminderType", "'NONE'")}
                    FROM `tasks`
                    """.trimIndent()
                )
            }

            db.execSQL("DROP TABLE IF EXISTS `tasks`")
            db.execSQL("ALTER TABLE `tasks_v4` RENAME TO `tasks`")
            createTasksIndices(db)
        }

        val MIGRATION_1_4 = object : Migration(1, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                rebuildLegacyTasksToV4(db)
            }
        }

        val MIGRATION_2_4 = object : Migration(2, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                rebuildLegacyTasksToV4(db)
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                createTasksIndices(db)
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "snaptask.db"
                )
                    .addMigrations(MIGRATION_1_4, MIGRATION_2_4, MIGRATION_3_4)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
