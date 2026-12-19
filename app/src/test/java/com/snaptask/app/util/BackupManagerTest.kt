package com.snaptask.app.util

import com.snaptask.app.data.preferences.CustomFolder
import com.snaptask.app.data.preferences.RepeatCadence
import com.snaptask.app.domain.model.Task
import org.junit.Assert.assertArrayEquals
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
        } catch (e: BackupException) {
            assertEquals(BackupErrorCode.UNZIP_LIMIT_EXCEEDED, e.errorCode)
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
        } catch (e: BackupException) {
            assertEquals(BackupErrorCode.UNZIP_LIMIT_EXCEEDED, e.errorCode)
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

    // ---- Sao lưu có mật khẩu ----

    private fun sampleTasks(photo: File) = listOf(
        Task(
            id = 1L,
            title = "Việc có ảnh",
            beforeImageUri = photo.absolutePath,
            folderName = "Nhà",
            createdAt = 1_700_000_000_000L
        )
    )

    private val sampleFolders = listOf(
        CustomFolder(id = "nha", name = "Nhà", iconKey = "home", colorHex = 0xFFCC321B, isDefault = true)
    )

    private fun encryptedBackup(photo: File, tempDir: File, password: String): ByteArray {
        val out = ByteArrayOutputStream()
        BackupManager.exportEncrypted(
            tasks = sampleTasks(photo),
            folders = sampleFolders,
            repeatByTaskId = emptyMap(),
            outputStream = out,
            password = password.toCharArray(),
            tempDir = tempDir
        )
        return out.toByteArray()
    }

    @Test
    fun `encrypted export and import round-trip and leave no temp files`() {
        val src = tempFolder.newFolder("enc_src")
        val photo = File(src, "p.webp").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
        val tempDir = tempFolder.newFolder("enc_tmp")
        val snaps = tempFolder.newFolder("enc_snaps")

        val sealed = encryptedBackup(photo, tempDir, "bí-mật-1234")
        assertTrue(BackupCrypto.hasEncryptedHeader(sealed.copyOf(8)))
        assertEquals(0, tempDir.list()!!.size)

        val payload = BackupManager.importAuto(ByteArrayInputStream(sealed), snaps, "bí-mật-1234".toCharArray(), tempDir)
        assertEquals(1, payload.tasks.size)
        assertEquals("Việc có ảnh", payload.tasks[0].title)
        assertEquals(1, payload.photoCount)
        assertArrayEquals(byteArrayOf(1, 2, 3, 4), File(payload.tasks[0].beforeImageUri).readBytes())
        assertEquals(0, tempDir.list()!!.size)
    }

    @Test
    fun `wrong password keeps data untouched and leaves no temp files`() {
        val src = tempFolder.newFolder("wp_src")
        val photo = File(src, "p.webp").apply { writeBytes(byteArrayOf(5, 6, 7)) }
        val tempDir = tempFolder.newFolder("wp_tmp")
        val snaps = tempFolder.newFolder("wp_snaps")
        val existing = File(snaps, "existing.webp").apply { writeBytes(byteArrayOf(9)) }

        val sealed = encryptedBackup(photo, tempDir, "dung-1234")
        try {
            BackupManager.importAuto(ByteArrayInputStream(sealed), snaps, "sai-1234".toCharArray(), tempDir)
            fail("Phải ném BackupAuthException")
        } catch (e: BackupAuthException) {
            // đúng
        }
        assertEquals(listOf("existing.webp"), snaps.list()!!.toList())
        assertTrue(existing.exists())
        assertEquals(0, tempDir.list()!!.size)
    }

    @Test
    fun `encrypted backup without password asks for one`() {
        val src = tempFolder.newFolder("np_src")
        val photo = File(src, "p.webp").apply { writeBytes(byteArrayOf(1)) }
        val tempDir = tempFolder.newFolder("np_tmp")
        val sealed = encryptedBackup(photo, tempDir, "abcd")
        try {
            BackupManager.importAuto(ByteArrayInputStream(sealed), tempFolder.newFolder("np_snaps"), null, tempDir)
            fail("Phải yêu cầu mật khẩu")
        } catch (e: BackupAuthException) {
            // đúng
        }
        assertEquals(0, tempDir.list()!!.size)
    }

    @Test
    fun `legacy plain zip still imports without a password`() {
        val snaps = tempFolder.newFolder("legacy_snaps")
        val tempDir = tempFolder.newFolder("legacy_tmp")
        val zip = zipOf("snaps/a.webp" to ByteArray(10), "backup.json" to tinyManifest)
        val payload = BackupManager.importAuto(ByteArrayInputStream(zip), snaps, null, tempDir)
        assertEquals(1, payload.photoCount)
        // Có mật khẩu thừa cho tệp .zip thường cũng không sao.
        val snaps2 = tempFolder.newFolder("legacy_snaps2")
        val payload2 = BackupManager.importAuto(ByteArrayInputStream(zip), snaps2, "thua".toCharArray(), tempDir)
        assertEquals(1, payload2.photoCount)
    }

    @Test
    fun `orphan temp files are cleaned but other files stay`() {
        val tempDir = tempFolder.newFolder("orphan_tmp")
        val orphan = File(tempDir, "snaptask_backup_123.tmp").apply { writeBytes(byteArrayOf(1)) }
        val other = File(tempDir, "keep.txt").apply { writeBytes(byteArrayOf(1)) }
        BackupManager.cleanupOrphanTempFiles(tempDir)
        assertFalse(orphan.exists())
        assertTrue(other.exists())
    }

    @Test
    fun `active temp file is preserved while orphan temp files are cleaned`() {
        val tempDir = tempFolder.newFolder("active_tmp")
        val active = File(tempDir, "snaptask_backup_active.tmp").apply { writeBytes(byteArrayOf(1, 2)) }
        val orphan = File(tempDir, "snaptask_backup_stale.tmp").apply { writeBytes(byteArrayOf(3, 4)) }
        BackupManager.trackActiveTempFile(active)
        try {
            BackupManager.cleanupOrphanTempFiles(tempDir)
            assertTrue(active.exists())
            assertFalse(orphan.exists())
        } finally {
            BackupManager.untrackActiveTempFile(active)
            active.delete()
        }
        assertFalse(active.exists())
    }
}
