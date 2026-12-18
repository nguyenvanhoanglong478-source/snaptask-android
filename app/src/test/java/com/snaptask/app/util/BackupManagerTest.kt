package com.snaptask.app.util

import com.snaptask.app.data.preferences.CustomFolder
import com.snaptask.app.data.preferences.RepeatCadence
import com.snaptask.app.domain.model.Task
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BackupManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `exportToZipStream and importFromZipStream round-trip tasks photos folders and repeat`() {
        val sourceSnaps = tempFolder.newFolder("source_snaps")
        val targetSnaps = tempFolder.newFolder("target_snaps")

        val beforeFile = File(sourceSnaps, "snap_before.webp").apply {
            writeBytes(byteArrayOf(1, 2, 3, 4, 5, 6))
        }
        val afterFile = File(sourceSnaps, "snap_after.webp").apply {
            writeBytes(byteArrayOf(9, 8, 7, 6, 5))
        }

        val tasks = listOf(
            Task(
                id = 10L,
                title = "Dọn bàn học",
                description = "Xếp lại sách vở",
                beforeImageUri = beforeFile.absolutePath,
                afterImageUri = afterFile.absolutePath,
                completionCaption = "Gọn gàng!",
                isCompleted = true,
                folderName = "Nhà",
                priority = "HIGH",
                tag = RepeatCadence.WEEKLY.toTaskTag(),
                createdAt = 1_700_000_000_000L,
                completedAt = 1_700_000_600_000L
            )
        )
        val folders = listOf(
            CustomFolder(id = "nha", name = "Nhà", iconKey = "home", colorHex = 0xFFCC321B, isDefault = true)
        )

        val zipBytes = ByteArrayOutputStream()
        val exportResult = BackupManager.exportToZipStream(
            tasks = tasks,
            folders = folders,
            repeatByTaskId = mapOf(10L to RepeatCadence.WEEKLY),
            outputStream = zipBytes
        )

        assertEquals(1, exportResult.taskCount)
        assertEquals(2, exportResult.photoCount)
        assertEquals(1, exportResult.folderCount)

        val imported = BackupManager.importFromZipStream(
            inputStream = ByteArrayInputStream(zipBytes.toByteArray()),
            targetSnapsDir = targetSnaps
        )

        assertEquals(1, imported.tasks.size)
        assertEquals(2, imported.photoCount)
        assertEquals(1, imported.folders.size)
        assertEquals(RepeatCadence.WEEKLY, imported.repeatByImportedIndex[0])

        val restored = imported.tasks.single()
        assertEquals("Dọn bàn học", restored.title)
        assertEquals("Xếp lại sách vở", restored.description)
        assertEquals("Gọn gàng!", restored.completionCaption)
        assertTrue(File(restored.beforeImageUri).exists())
        assertTrue(File(restored.afterImageUri!!).exists())
        assertTrue(restored.beforeImageUri.startsWith(targetSnaps.absolutePath))
        assertEquals(6L, File(restored.beforeImageUri).length())
        assertEquals(5L, File(restored.afterImageUri!!).length())
    }

    @Test
    fun `a backup with more than 2000 photos can be restored`() {
        val source = kotlin.io.path.createTempDirectory("snaps_src").toFile()
        val target = kotlin.io.path.createTempDirectory("snaps_dst").toFile()
        val tasks = (1..2100).map { i ->
            val photo = java.io.File(source, "p$i.webp").apply { writeText("x") }
            com.snaptask.app.domain.model.Task(title = "t$i", beforeImageUri = photo.absolutePath, createdAt = i.toLong())
        }
        val out = java.io.ByteArrayOutputStream()
        BackupManager.exportToZipStream(tasks, emptyList(), emptyMap(), out)

        val payload = BackupManager.importFromZipStream(out.toByteArray().inputStream(), target)

        org.junit.Assert.assertEquals(2100, payload.photoCount)
        source.deleteRecursively()
        target.deleteRecursively()
    }

    @Test
    fun `importFromZipStream blocks zip-slip traversal paths`() {
        val targetSnaps = tempFolder.newFolder("target_zip_slip")
        val maliciousZip = ByteArrayOutputStream()
        ZipOutputStream(maliciousZip).use { zos ->
            zos.putNextEntry(ZipEntry("../../evil.txt"))
            zos.write("pwn".toByteArray())
            zos.closeEntry()
        }

        try {
            BackupManager.importFromZipStream(
                inputStream = ByteArrayInputStream(maliciousZip.toByteArray()),
                targetSnapsDir = targetSnaps
            )
            fail("Expected SecurityException for zip-slip entry")
        } catch (_: SecurityException) {
            // Expected
        }
    }

    @Test
    fun `pruneOrphanFilesInDir deletes only stale unreferenced files`() {
        val snapsDir = tempFolder.newFolder("snaps_gc")
        val now = 1_750_000_000_000L

        val referencedOld = File(snapsDir, "ref_old.webp").apply {
            writeText("keep")
            setLastModified(now - 3_600_000L)
        }
        val orphanRecent = File(snapsDir, "orphan_recent.webp").apply {
            writeText("in-flight")
            setLastModified(now - 60_000L)
        }
        val orphanStale = File(snapsDir, "orphan_stale.webp").apply {
            writeText("garbage")
            setLastModified(now - 3_600_000L)
        }

        val deleted = FileUtils.pruneOrphanFilesInDir(
            dir = snapsDir,
            referencedPaths = setOf(referencedOld.absolutePath),
            minAgeMs = 10L * 60L * 1000L,
            nowMillis = now
        )

        assertEquals(1, deleted)
        assertTrue(referencedOld.exists())
        assertTrue(orphanRecent.exists())
        assertFalse(orphanStale.exists())
    }

    private fun zipOf(vararg entries: Pair<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zos ->
            for ((name, bytes) in entries) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(bytes)
                zos.closeEntry()
            }
        }
        return out.toByteArray()
    }

    private val tinyManifest = """{"formatVersion":1,"tasks":[],"folders":[]}""".toByteArray()

    @Test
    fun `import fails and removes freshly extracted photos when total size exceeds the cap`() {
        val snaps = tempFolder.newFolder("snaps_total")
        val oldPhoto = File(snaps, "old_photo.webp").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val zip = zipOf(
            "snaps/a.webp" to ByteArray(600),
            "snaps/b.webp" to ByteArray(600),
            "backup.json" to tinyManifest
        )

        try {
            BackupManager.importFromZipStream(
                ByteArrayInputStream(zip),
                snaps,
                BackupLimits(maxTotalBytes = 1_000L, maxPhotoBytes = 10_000L, maxManifestBytes = 10_000L)
            )
            fail("Expected total size limit to be enforced")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("quá lớn"))
        }

        assertEquals(listOf("old_photo.webp"), snaps.list()!!.toList())
        assertTrue(oldPhoto.exists())
    }

    @Test
    fun `import fails when a single photo exceeds the per photo cap and cleans up`() {
        val snaps = tempFolder.newFolder("snaps_photo")
        val zip = zipOf("snaps/a.webp" to ByteArray(2_000), "backup.json" to tinyManifest)

        try {
            BackupManager.importFromZipStream(
                ByteArrayInputStream(zip),
                snaps,
                BackupLimits(maxTotalBytes = 1_000_000L, maxPhotoBytes = 1_000L, maxManifestBytes = 10_000L)
            )
            fail("Expected photo size limit")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("Ảnh"))
        }
        assertEquals(0, snaps.list()!!.size)
    }

    @Test
    fun `oversized manifest is rejected and earlier photos are removed`() {
        val snaps = tempFolder.newFolder("snaps_manifest")
        val zip = zipOf("snaps/a.webp" to ByteArray(10), "backup.json" to ByteArray(5_000))

        try {
            BackupManager.importFromZipStream(
                ByteArrayInputStream(zip),
                snaps,
                BackupLimits(maxTotalBytes = 1_000_000L, maxPhotoBytes = 1_000L, maxManifestBytes = 1_000L)
            )
            fail("Expected manifest limit")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("vượt quá"))
        }
        assertEquals(0, snaps.list()!!.size)
    }

    @Test
    fun `unknown entries still count toward the total decompressed budget`() {
        val snaps = tempFolder.newFolder("snaps_unknown")
        val zip = zipOf("junk/bomb.bin" to ByteArray(50_000), "backup.json" to tinyManifest)

        try {
            BackupManager.importFromZipStream(
                ByteArrayInputStream(zip),
                snaps,
                BackupLimits(maxTotalBytes = 10_000L, maxPhotoBytes = 10_000L, maxManifestBytes = 10_000L)
            )
            fail("Expected hidden entry to be counted")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("quá lớn"))
        }
    }

    @Test
    fun `corrupt manifest after photos rolls the photos back`() {
        val snaps = tempFolder.newFolder("snaps_corrupt")
        val zip = zipOf("snaps/a.webp" to ByteArray(10), "backup.json" to "not json".toByteArray())

        try {
            BackupManager.importFromZipStream(ByteArrayInputStream(zip), snaps)
            fail("Expected JSON failure")
        } catch (_: Exception) {
            // expected
        }
        assertEquals(0, snaps.list()!!.size)
    }

    @Test
    fun `a valid small backup still imports within default limits`() {
        val snaps = tempFolder.newFolder("snaps_ok")
        val zip = zipOf("snaps/a.webp" to ByteArray(10), "backup.json" to tinyManifest)
        val payload = BackupManager.importFromZipStream(ByteArrayInputStream(zip), snaps)
        assertEquals(1, payload.photoCount)
        assertEquals(1, snaps.list()!!.size)
    }
}
