package com.snaptask.app.data.preferences

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class FolderDeleteTest {

    private fun repositoryWithDuplicateNames(): FolderPreferencesRepository {
        val context = ApplicationProvider.getApplicationContext<Application>()
        // Dữ liệu cũ (trước khi chặn trùng tên) có thể đã chứa hai thư mục cùng tên.
        context.getSharedPreferences("snaptask_snappop_prefs", android.content.Context.MODE_PRIVATE)
            .edit()
            .putString(
                "custom_folders_json",
                """[{"id":"nha","name":"Nhà","iconKey":"home","colorHex":4291375643,"isDefault":true},
                    {"id":"congviec","name":"Nhà","iconKey":"brief","colorHex":4281032360,"isDefault":false}]"""
            )
            .commit()
        return FolderPreferencesRepository(context)
    }

    @Test
    fun `deleting one of two same-named folders does not move tasks`() {
        val repository = repositoryWithDuplicateNames()

        assertNull(repository.deleteFolder("congviec"))
        assertEquals("Nhà", repository.deleteFolder("nha"))
    }

    @Test
    fun `renaming onto an existing name is rejected including Vietnamese case differences`() {
        val repository = FolderPreferencesRepository(ApplicationProvider.getApplicationContext<Application>())
        repository.saveFolder(null, "Đồ án", "book", 0xFF2E5EA8, false)
        repository.saveFolder(null, "Ăn sáng", "leaf", 0xFF1E6B4B, false)
        val doAnId = repository.configFlow.value.folders.first { it.name == "Đồ án" }.id

        val sameCase = repository.saveFolder("congviec", "Nhà", "brief", 0xFF2E5EA8, false)
        val viCase = repository.saveFolder("congviec", "đồ án", "brief", 0xFF2E5EA8, false)
        val viCase2 = repository.saveFolder(doAnId, "ĂN SÁNG", "book", 0xFF2E5EA8, false)

        assertTrue(sameCase.rejectedDuplicate)
        assertTrue(viCase.rejectedDuplicate)
        assertTrue(viCase2.rejectedDuplicate)
        assertEquals("Công việc", repository.configFlow.value.folders.first { it.id == "congviec" }.name)
        assertEquals("Đồ án", repository.configFlow.value.folders.first { it.id == doAnId }.name)
    }

    @Test
    fun `renaming a folder to a new name or only changing its case is allowed`() {
        val repository = FolderPreferencesRepository(ApplicationProvider.getApplicationContext<Application>())

        val renamed = repository.saveFolder("congviec", "Dự án", "brief", 0xFF2E5EA8, false)
        assertFalse(renamed.rejectedDuplicate)
        assertEquals("Công việc", renamed.oldNameIfRenamed)

        val caseOnly = repository.saveFolder("nha", "NHÀ", "home", 0xFFCC321B, true)
        assertFalse(caseOnly.rejectedDuplicate)
        assertEquals("Nhà", caseOnly.oldNameIfRenamed)
    }

    @Test
    fun `creating a folder with an existing Vietnamese name reuses the folder`() {
        val repository = FolderPreferencesRepository(ApplicationProvider.getApplicationContext<Application>())
        repository.saveFolder(null, "Đồ án", "book", 0xFF2E5EA8, false)
        val before = repository.configFlow.value.folders.size

        repository.saveFolder(null, "đồ án", "book", 0xFF2E5EA8, false)

        assertEquals(before, repository.configFlow.value.folders.size)
    }

    @Test
    fun `setTaskRepeats stores several cadences at once and ignores NONE`() {
        val repository = FolderPreferencesRepository(ApplicationProvider.getApplicationContext<Application>())
        repository.setTaskRepeats(
            mapOf(1L to RepeatCadence.DAILY, 2L to RepeatCadence.WEEKLY, 3L to RepeatCadence.NONE, 0L to RepeatCadence.DAILY)
        )
        assertEquals(RepeatCadence.DAILY, repository.getTaskRepeat(1L))
        assertEquals(RepeatCadence.WEEKLY, repository.getTaskRepeat(2L))
        assertEquals(RepeatCadence.NONE, repository.getTaskRepeat(3L))
    }
}
