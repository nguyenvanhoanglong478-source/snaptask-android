package com.snaptask.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
    var exists by remember(cleanPath) { mutableStateOf(false) }
    LaunchedEffect(cleanPath) {
        exists = if (cleanPath.isEmpty()) {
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
    var files by remember(paths, maxCount) { mutableStateOf<List<File>>(emptyList()) }
    LaunchedEffect(paths, maxCount) {
        files = if (paths.isEmpty()) {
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
