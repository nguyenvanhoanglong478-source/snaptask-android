package com.snaptask.app.ui

import com.snaptask.app.domain.model.Task
import org.junit.Assert.assertEquals
import org.junit.Test

class ImportSummaryTest {

    @Test
    fun `countUniqueTaskPhotos ignores blank uris and deduplicates shared photos`() {
        val tasks = listOf(
            Task(id = 1L, title = "Ảnh đôi", beforeImageUri = "/snaps/a.webp", afterImageUri = "/snaps/b.webp"),
            Task(id = 2L, title = "Ghi chú chữ", beforeImageUri = "   ", afterImageUri = null),
            Task(id = 3L, title = "Dùng lại ảnh", beforeImageUri = "/snaps/a.webp", afterImageUri = " /snaps/c.webp ")
        )

        assertEquals(3, countUniqueTaskPhotos(tasks))
    }

    @Test
    fun `formatImportSummary handles clean partial and all-duplicate cases`() {
        assertEquals(
            "Đã khôi phục 4 việc và 6 ảnh!",
            formatImportSummary(imported = 4, skipped = 0, photos = 6)
        )
        assertEquals(
            "Đã khôi phục 2 việc (3 ảnh), bỏ qua 5 việc trùng.",
            formatImportSummary(imported = 2, skipped = 5, photos = 3)
        )
        assertEquals(
            "Không có việc mới nào được thêm (đã bỏ qua 7 việc trùng).",
            formatImportSummary(imported = 0, skipped = 7, photos = 0)
        )
    }
}
