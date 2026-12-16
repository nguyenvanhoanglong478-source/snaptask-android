package com.snaptask.app.util

import android.content.Context
import android.net.Uri
import com.snaptask.app.data.preferences.CustomFolder
import com.snaptask.app.data.preferences.RepeatCadence
import com.snaptask.app.domain.model.Task
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class BackupExportResult(
    val taskCount: Int,
    val photoCount: Int,
    val folderCount: Int
)

data class BackupImportPayload(
    val tasks: List<Task>,
    val repeatByImportedIndex: Map<Int, RepeatCadence>,
    val folders: List<CustomFolder>,
    val photoCount: Int
)

object BackupManager {

    private const val BACKUP_FORMAT_VERSION = 1
    private const val MANIFEST_ENTRY = "backup.json"
    private const val SNAPS_PREFIX = "snaps/"
    private const val MAX_ZIP_ENTRIES = 20_000
    private const val MAX_MANIFEST_BYTES = 10 * 1024 * 1024
    private const val MAX_SINGLE_PHOTO_BYTES = 15 * 1024 * 1024

    fun exportToUri(
        context: Context,
        destinationUri: Uri,
        tasks: List<Task>,
        folders: List<CustomFolder>,
        repeatByTaskId: Map<Long, RepeatCadence>
    ): BackupExportResult {
        val output = context.contentResolver.openOutputStream(destinationUri)
            ?: throw IllegalStateException("Không thể mở tệp đích để ghi bản sao lưu.")
        output.use { stream ->
            return exportToZipStream(
                tasks = tasks,
                folders = folders,
                repeatByTaskId = repeatByTaskId,
                outputStream = stream
            )
        }
    }

    fun importFromUri(
        context: Context,
        sourceUri: Uri
    ): BackupImportPayload {
        val input = context.contentResolver.openInputStream(sourceUri)
            ?: throw IllegalStateException("Không thể mở tệp sao lưu đã chọn.")
        input.use { stream ->
            return importFromZipStream(
                inputStream = stream,
                targetSnapsDir = FileUtils.getSnapsDirectory(context)
            )
        }
    }

    fun exportToZipStream(
        tasks: List<Task>,
        folders: List<CustomFolder>,
        repeatByTaskId: Map<Long, RepeatCadence>,
        outputStream: OutputStream
    ): BackupExportResult {
        val writtenEntryNames = mutableSetOf<String>()
        val photoFilesToWrite = linkedMapOf<String, File>()
        val tasksArray = JSONArray()

        fun registerPhoto(rawPath: String?): String {
            if (rawPath.isNullOrBlank()) return ""
            val cleanPath = rawPath.removePrefix("file://").trim()
            val file = File(cleanPath)
            if (!file.exists() || !file.isFile) return ""
            val safeBase = sanitizeEntryFileName(file.name)
            var entryName = "$SNAPS_PREFIX$safeBase"
            var suffix = 1
            while (photoFilesToWrite.containsKey(entryName) && photoFilesToWrite[entryName]?.absolutePath != file.absolutePath) {
                entryName = "${SNAPS_PREFIX}${suffix}_$safeBase"
                suffix++
            }
            photoFilesToWrite[entryName] = file
            return entryName
        }

        for (task in tasks) {
            val beforeEntry = registerPhoto(task.beforeImageUri)
            val afterEntry = registerPhoto(task.afterImageUri)
            val repeatCadence = repeatByTaskId[task.id] ?: RepeatCadence.fromKeyOrTag(task.tag)

            tasksArray.put(
                JSONObject().apply {
                    put("title", task.title)
                    put("description", task.description)
                    put("beforeImageEntry", beforeEntry)
                    put("afterImageEntry", afterEntry)
                    put("completionCaption", task.completionCaption ?: JSONObject.NULL)
                    put("isCompleted", task.isCompleted)
                    put("isPinnedToWidget", task.isPinnedToWidget)
                    put("isFavorite", task.isFavorite)
                    put("folderName", task.folderName)
                    put("priority", task.priority)
                    put("tag", task.tag)
                    put("repeatCadence", repeatCadence.key)
                    put("subTasksJson", task.subTasksJson)
                    put("createdAt", task.createdAt)
                    put("dueDate", task.dueDate ?: JSONObject.NULL)
                    put("completedAt", task.completedAt ?: JSONObject.NULL)
                    put("reminderTime", task.reminderTime ?: JSONObject.NULL)
                    put("reminderType", task.reminderType)
                }
            )
        }

        val foldersArray = JSONArray()
        for (folder in folders) {
            foldersArray.put(
                JSONObject().apply {
                    put("id", folder.id)
                    put("name", folder.name)
                    put("iconKey", folder.iconKey)
                    put("colorHex", folder.colorHex)
                    put("isDefault", folder.isDefault)
                }
            )
        }

        val manifest = JSONObject().apply {
            put("formatVersion", BACKUP_FORMAT_VERSION)
            put("exportedAt", System.currentTimeMillis())
            put("tasks", tasksArray)
            put("folders", foldersArray)
        }

        ZipOutputStream(outputStream.buffered()).use { zos ->
            zos.putNextEntry(ZipEntry(MANIFEST_ENTRY))
            zos.write(manifest.toString(2).toByteArray(Charsets.UTF_8))
            zos.closeEntry()
            writtenEntryNames.add(MANIFEST_ENTRY)

            val buffer = ByteArray(8192)
            for ((entryName, file) in photoFilesToWrite) {
                if (!writtenEntryNames.add(entryName)) continue
                zos.putNextEntry(ZipEntry(entryName))
                FileInputStream(file).use { fis ->
                    while (true) {
                        val read = fis.read(buffer)
                        if (read <= 0) break
                        zos.write(buffer, 0, read)
                    }
                }
                zos.closeEntry()
            }
        }

        return BackupExportResult(
            taskCount = tasks.size,
            photoCount = photoFilesToWrite.size,
            folderCount = folders.size
        )
    }

    fun importFromZipStream(
        inputStream: InputStream,
        targetSnapsDir: File
    ): BackupImportPayload {
        if (!targetSnapsDir.exists()) {
            targetSnapsDir.mkdirs()
        }
        val canonicalSnapsRoot = targetSnapsDir.canonicalPath + File.separator
        val extractedPhotoMap = mutableMapOf<String, String>()
        var manifestJson: String? = null
        val restorePrefix = "restored_${System.currentTimeMillis()}_"

        var entryCount = 0
        ZipInputStream(inputStream.buffered()).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                entryCount++
                if (entryCount > MAX_ZIP_ENTRIES) {
                    throw IllegalArgumentException("Tệp sao lưu vượt quá giới hạn mục cho phép.")
                }
                val entryName = entry.name
                validateZipEntryName(entryName)

                if (!entry.isDirectory) {
                    when {
                        entryName == MANIFEST_ENTRY -> {
                            manifestJson = readBoundedBytes(zis, MAX_MANIFEST_BYTES)
                                .toString(Charsets.UTF_8)
                        }
                        entryName.startsWith(SNAPS_PREFIX) -> {
                            val rawFileName = entryName.removePrefix(SNAPS_PREFIX)
                            val safeName = sanitizeEntryFileName(rawFileName)
                            val destFile = File(targetSnapsDir, "$restorePrefix$safeName")
                            val canonicalDest = destFile.canonicalPath
                            if (!canonicalDest.startsWith(canonicalSnapsRoot)) {
                                throw SecurityException("Đường dẫn tệp không hợp lệ trong bản sao lưu.")
                            }
                            copyBoundedToFile(zis, destFile, MAX_SINGLE_PHOTO_BYTES)
                            extractedPhotoMap[entryName] = destFile.absolutePath
                        }
                    }
                }
                zis.closeEntry()
            }
        }

        val rawManifest = manifestJson
            ?: throw IllegalArgumentException("Tệp sao lưu không hợp lệ (thiếu backup.json).")

        val root = JSONObject(rawManifest)
        val folders = parseFolders(root.optJSONArray("folders"))
        val tasksArr = root.optJSONArray("tasks") ?: JSONArray()
        val tasks = mutableListOf<Task>()
        val repeatMap = mutableMapOf<Int, RepeatCadence>()

        for (i in 0 until tasksArr.length()) {
            val obj = tasksArr.optJSONObject(i) ?: continue
            val beforeEntry = obj.optString("beforeImageEntry", "")
            val afterEntry = obj.optString("afterImageEntry", "")
            val beforePath = extractedPhotoMap[beforeEntry] ?: ""
            val afterPath = extractedPhotoMap[afterEntry]?.takeIf { it.isNotBlank() }

            val repeatCadence = RepeatCadence.fromKeyOrTag(
                obj.optString("repeatCadence", obj.optString("tag", ""))
            )
            if (repeatCadence != RepeatCadence.NONE) {
                repeatMap[tasks.size] = repeatCadence
            }

            tasks.add(
                Task(
                    id = 0L,
                    title = obj.optString("title", "").ifBlank { "Ghi chú khôi phục" },
                    description = obj.optString("description", ""),
                    beforeImageUri = beforePath,
                    afterImageUri = afterPath,
                    completionCaption = if (obj.isNull("completionCaption")) null else obj.optString("completionCaption", "").ifBlank { null },
                    isCompleted = obj.optBoolean("isCompleted", false),
                    isPinnedToWidget = obj.optBoolean("isPinnedToWidget", false),
                    isFavorite = obj.optBoolean("isFavorite", false),
                    folderName = obj.optString("folderName", "Cá nhân").ifBlank { "Cá nhân" },
                    priority = obj.optString("priority", "MEDIUM").ifBlank { "MEDIUM" },
                    tag = obj.optString("tag", "PERSONAL").ifBlank { "PERSONAL" },
                    subTasksJson = obj.optString("subTasksJson", "[]").ifBlank { "[]" },
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    dueDate = if (obj.isNull("dueDate")) null else obj.optLong("dueDate").takeIf { it > 0L },
                    completedAt = if (obj.isNull("completedAt")) null else obj.optLong("completedAt").takeIf { it > 0L },
                    reminderTime = if (obj.isNull("reminderTime")) null else obj.optLong("reminderTime").takeIf { it > 0L },
                    reminderType = obj.optString("reminderType", "NONE").ifBlank { "NONE" }
                )
            )
        }

        return BackupImportPayload(
            tasks = tasks,
            repeatByImportedIndex = repeatMap,
            folders = folders,
            photoCount = extractedPhotoMap.size
        )
    }

    internal fun validateZipEntryName(entryName: String) {
        if (entryName.isBlank() ||
            entryName.startsWith("/") ||
            entryName.startsWith("\\") ||
            entryName.contains("..") ||
            entryName.contains("\\")
        ) {
            throw SecurityException("Phát hiện đường dẫn nguy hiểm trong tệp ZIP: $entryName")
        }
    }

    private fun sanitizeEntryFileName(raw: String): String {
        val base = raw.substringAfterLast('/').substringAfterLast('\\')
        val cleaned = base.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return cleaned.ifBlank { "photo_${System.nanoTime()}.webp" }
    }

    private fun readBoundedBytes(input: InputStream, maxBytes: Int): ByteArray {
        val baos = ByteArrayOutputStream()
        val buf = ByteArray(4096)
        var total = 0
        while (true) {
            val n = input.read(buf)
            if (n <= 0) break
            total += n
            if (total > maxBytes) {
                throw IllegalArgumentException("Dữ liệu sao lưu vượt quá dung lượng an toàn.")
            }
            baos.write(buf, 0, n)
        }
        return baos.toByteArray()
    }

    private fun copyBoundedToFile(input: InputStream, dest: File, maxBytes: Int) {
        val buf = ByteArray(8192)
        var total = 0
        FileOutputStream(dest).use { fos ->
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                total += n
                if (total > maxBytes) {
                    runCatching { dest.delete() }
                    throw IllegalArgumentException("Ảnh trong bản sao lưu vượt quá kích thước an toàn.")
                }
                fos.write(buf, 0, n)
            }
        }
    }

    private fun parseFolders(arr: JSONArray?): List<CustomFolder> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val name = obj.optString("name", "").trim()
                if (name.isBlank()) continue
                add(
                    CustomFolder(
                        id = obj.optString("id", "imp_$i"),
                        name = name,
                        iconKey = obj.optString("iconKey", "home").ifBlank { "home" },
                        colorHex = obj.optLong("colorHex", 0xFFCC321B),
                        isDefault = obj.optBoolean("isDefault", false)
                    )
                )
            }
        }
    }
}
