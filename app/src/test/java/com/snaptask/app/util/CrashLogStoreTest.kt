package com.snaptask.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CrashLogStoreTest {

    @Rule
    @JvmField
    val tempFolder = TemporaryFolder()

    @Test
    fun formatCrashReport_includesMetadataExceptionAndCauseChain() {
        val cause = IllegalArgumentException("bad dimension")
        val root = IllegalStateException("layer failure\nwith newline", cause)

        val report = CrashLogStore.formatCrashReport(
            appVersion = "3.3.2",
            sdkInt = 35,
            deviceModel = "Xiaomi 2311DRK48G",
            threadName = "main",
            throwable = root,
            timestampMillis = 1_760_000_000_000L
        )

        assertTrue(report.contains("SnapTask 3.3.2 | API 35 | Xiaomi 2311DRK48G"))
        assertTrue(report.contains("Thread: main"))
        assertTrue(report.contains("java.lang.IllegalStateException: layer failure with newline"))
        assertTrue(report.contains("Caused by: java.lang.IllegalArgumentException: bad dimension"))
        assertTrue(report.contains("at "))
    }

    @Test
    fun writeReadClear_roundTripsCleanly() {
        val cacheDir = tempFolder.newFolder("cache")
        assertNull(CrashLogStore.readReport(cacheDir))

        CrashLogStore.writeReport(cacheDir, "SnapTask 3.3.2\nError line")
        val loaded = CrashLogStore.readReport(cacheDir)
        assertNotNull(loaded)
        assertEquals("SnapTask 3.3.2\nError line", loaded)

        CrashLogStore.clearReport(cacheDir)
        assertNull(CrashLogStore.readReport(cacheDir))
    }
}
