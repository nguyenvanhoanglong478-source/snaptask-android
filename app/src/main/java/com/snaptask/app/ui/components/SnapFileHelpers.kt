package com.snaptask.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Checks whether a local file exists on [Dispatchers.IO] so Compose UI frames
 * never block the Main Thread with synchronous filesystem stat() calls.
 */
@Composable
fun rememberFileExists(path: String?): Boolean {
    val cleanPath = path?.trim().orEmpty()
    val exists by produceState(initialValue = false, key1 = cleanPath) {
        value = if (cleanPath.isEmpty()) {
            false
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    val file = File(cleanPath.removePrefix("file://"))
                    file.exists() && file.isFile
                }.getOrDefault(false)
            }
        }
    }
    return exists
}

/**
 * Resolves up to [maxCount] existing local [File]s off the Main Thread.
 */
@Composable
fun rememberExistingFiles(paths: List<String>, maxCount: Int = 4): List<File> {
    val files by produceState(initialValue = emptyList<File>(), key1 = paths, key2 = maxCount) {
        value = if (paths.isEmpty()) {
            emptyList()
        } else {
            withContext(Dispatchers.IO) {
                paths.asSequence()
                    .map { it.trim().removePrefix("file://") }
                    .filter { it.isNotEmpty() }
                    .map { File(it) }
                    .filter { runCatching { it.exists() && it.isFile }.getOrDefault(false) }
                    .take(maxCount)
                    .toList()
            }
        }
    }
    return files
}
