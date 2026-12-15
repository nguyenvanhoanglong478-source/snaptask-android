package com.snaptask.app.util

import android.content.Context
import android.os.Build
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Lightweight 100% offline crash logger storing only sanitized exception diagnostics
 * (app version, OS/device model, exception class, and top stack frames — never task text or images)
 * in `cacheDir` so users can inspect or copy a crash summary if an uncaught JVM error occurs.
 */
object CrashLogStore {

    private const val FILE_NAME = "last_crash_report.txt"
    private const val MAX_STACK_FRAMES = 18
    private const val MAX_REPORT_CHARS = 3500

    fun install(context: Context, appVersion: String) {
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val report = formatCrashReport(
                    appVersion = appVersion,
                    sdkInt = Build.VERSION.SDK_INT,
                    deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
                    threadName = thread.name,
                    throwable = throwable
                )
                writeReport(appContext.cacheDir, report)
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    fun readLastReport(context: Context): String? = readReport(context.cacheDir)

    fun clearLastReport(context: Context) {
        clearReport(context.cacheDir)
    }

    internal fun writeReport(cacheDir: File, report: String) {
        runCatching {
            if (!cacheDir.exists()) cacheDir.mkdirs()
            File(cacheDir, FILE_NAME).writeText(report.take(MAX_REPORT_CHARS), Charsets.UTF_8)
        }
    }

    internal fun readReport(cacheDir: File): String? {
        return runCatching {
            val file = File(cacheDir, FILE_NAME)
            if (file.exists() && file.isFile) {
                file.readText(Charsets.UTF_8).trim().ifEmpty { null }
            } else {
                null
            }
        }.getOrNull()
    }

    internal fun clearReport(cacheDir: File) {
        runCatching {
            val file = File(cacheDir, FILE_NAME)
            if (file.exists()) file.delete()
        }
    }

    internal fun formatCrashReport(
        appVersion: String,
        sdkInt: Int,
        deviceModel: String,
        threadName: String,
        throwable: Throwable,
        timestampMillis: Long = System.currentTimeMillis()
    ): String {
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(timestampMillis))
        val sb = StringBuilder()
        sb.appendLine("SnapTask $appVersion | API $sdkInt | $deviceModel")
        sb.appendLine("Time: $timestamp | Thread: $threadName")

        var current: Throwable? = throwable
        var depth = 0
        while (current != null && depth < 3) {
            if (depth > 0) sb.append("Caused by: ")
            val safeMsg = current.message
                ?.replace(Regex("[\r\n]+"), " ")
                ?.take(1200)
                .orEmpty()
            sb.append(current::class.java.name)
            if (safeMsg.isNotBlank()) {
                sb.append(": ").append(safeMsg)
            }
            sb.appendLine()
            current.stackTrace.take(MAX_STACK_FRAMES).forEach { frame ->
                sb.append("  at ").append(frame.toString()).appendLine()
            }
            current = current.cause
            depth++
        }
        return sb.toString().trim().take(MAX_REPORT_CHARS)
    }
}
