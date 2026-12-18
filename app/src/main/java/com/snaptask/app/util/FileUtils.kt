package com.snaptask.app.util

import android.content.Context
import java.io.File
import java.util.Locale

object FileUtils {

    private const val ONE_DAY_MILLIS = 86_400_000L
    private const val COIL_CACHE_DIR = "image_cache"
    private const val SHARED_CARDS_DIR = "shared_cards"
    private val CAMERA_TEMP_PREFIXES = listOf("raw_", "temp_", "snap_", "proof_")

    fun getSnapsDirectory(context: Context): File {
        val dir = File(context.filesDir, "snaps")
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    fun createTempImageFile(context: Context, prefix: String = "raw_"): File {
        val safePrefix = if (CAMERA_TEMP_PREFIXES.any { prefix.startsWith(it) }) {
            prefix
        } else {
            "raw_$prefix"
        }
        return File(context.cacheDir, "${safePrefix}${System.currentTimeMillis()}_${System.nanoTime()}.jpg")
    }

    /** Chuẩn hoá đường dẫn ảnh: bỏ khoảng trắng, bỏ tiền tố "file://"; rỗng thì trả null. */
    fun toLocalFile(uriOrPath: String?): File? {
        val clean = uriOrPath?.trim()?.removePrefix("file://")?.trim().orEmpty()
        return if (clean.isEmpty()) null else File(clean)
    }

    fun deleteFile(path: String?) {
        if (path.isNullOrBlank()) return
        try {
            val file = toLocalFile(path) ?: return
            if (file.exists() && file.isFile) {
                file.delete()
            }
        } catch (_: Exception) {
            // Ignore failure on cleanup
        }
    }

    fun deleteTaskImages(vararg paths: String?) {
        paths.asSequence()
            .filterNotNull()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .forEach { deleteFile(it) }
    }

    fun clearTempCache(context: Context) {
        try {
            val cacheDir = context.cacheDir
            cacheDir.listFiles()?.forEach { file ->
                if (file.isFile && isCameraTempFile(file.name)) {
                    file.delete()
                }
            }
        } catch (_: Exception) {
            // Ignore failure on cleanup
        }
    }

    fun clearOldTempFiles(context: Context) {
        try {
            val now = System.currentTimeMillis()
            val cacheDir = context.cacheDir
            cacheDir.listFiles()?.forEach { file ->
                if (file.name == COIL_CACHE_DIR) return@forEach
                if (file.isFile && now - file.lastModified() > ONE_DAY_MILLIS) {
                    file.delete()
                } else if (file.isDirectory) {
                    file.listFiles()?.forEach { child ->
                        if (child.isFile && now - child.lastModified() > ONE_DAY_MILLIS) {
                            child.delete()
                        }
                    }
                }
            }
            val legacyThumbs = File(context.filesDir, "thumbnails")
            if (legacyThumbs.exists()) {
                legacyThumbs.deleteRecursively()
            }
        } catch (_: Exception) {
        }
    }

    fun getStorageUsedBytes(context: Context): Long {
        return directorySizeBytes(getSnapsDirectory(context))
    }

    fun getStorageUsedFormatted(context: Context): String {
        return formatStorageBytes(getStorageUsedBytes(context))
    }

    fun getCacheUsedBytes(context: Context): Long {
        return directorySizeBytes(context.cacheDir)
    }

    fun getCacheUsedFormatted(context: Context): String {
        return formatStorageBytes(getCacheUsedBytes(context))
    }

    fun clearImageAndTempCache(context: Context) {
        try {
            clearTempCache(context)
            val cacheDir = context.cacheDir
            listOf(SHARED_CARDS_DIR, COIL_CACHE_DIR).forEach { dirName ->
                val dir = File(cacheDir, dirName)
                if (dir.exists()) {
                    dir.deleteRecursively()
                }
            }
            val legacyThumbs = File(context.filesDir, "thumbnails")
            if (legacyThumbs.exists()) {
                legacyThumbs.deleteRecursively()
            }
        } catch (_: Exception) {
            // Ignore failure on cleanup
        }
    }

    fun formatStorageBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 KB"
        val kb = 1024L
        val mb = kb * 1024L
        return when {
            bytes < kb -> "$bytes B"
            bytes < mb -> "${bytes / kb} KB"
            else -> String.format(Locale.US, "%.1f MB", bytes.toDouble() / mb.toDouble())
        }
    }

    private fun directorySizeBytes(dir: File): Long {
        return try {
            if (!dir.exists()) return 0L
            dir.walkTopDown()
                .filter { it.isFile }
                .sumOf { it.length() }
        } catch (_: Exception) {
            0L
        }
    }

    private fun isCameraTempFile(fileName: String): Boolean {
        return CAMERA_TEMP_PREFIXES.any { prefix -> fileName.startsWith(prefix) }
    }

    /**
     * Deletes unreferenced image files inside filesDir/snaps/ that are older than [minAgeMs]
     * (prevents orphan files from process kills or interrupted camera sessions while leaving
     * any actively-captured in-flight draft untouched).
     */
    fun pruneOrphanSnaps(
        context: Context,
        referencedPaths: Set<String>,
        minAgeMs: Long = 10L * 60L * 1000L
    ): Int {
        return pruneOrphanFilesInDir(
            dir = getSnapsDirectory(context),
            referencedPaths = referencedPaths,
            minAgeMs = minAgeMs
        )
    }

    fun pruneOrphanFilesInDir(
        dir: File,
        referencedPaths: Set<String>,
        minAgeMs: Long = 10L * 60L * 1000L,
        nowMillis: Long = System.currentTimeMillis()
    ): Int {
        if (!dir.exists() || !dir.isDirectory) return 0
        val normalizedRefs = referencedPaths.mapNotNull { raw ->
            val local = toLocalFile(raw)
            if (local == null) null else runCatching { local.canonicalPath }.getOrElse { local.path }
        }.toSet()

        var deletedCount = 0
        try {
            dir.listFiles()?.forEach { file ->
                if (!file.isFile) return@forEach
                val canonical = runCatching { file.canonicalPath }.getOrElse { file.absolutePath }
                val ageMs = nowMillis - file.lastModified()
                if (canonical !in normalizedRefs && ageMs >= minAgeMs) {
                    if (file.delete()) {
                        deletedCount++
                    }
                }
            }
        } catch (_: Exception) {
            // Best-effort startup hygiene
        }
        return deletedCount
    }
}
