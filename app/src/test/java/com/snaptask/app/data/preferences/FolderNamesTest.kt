package com.snaptask.app.data.preferences

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FolderNamesTest {

    @Test
    fun `vietnamese diacritics compare case-insensitively`() {
        assertTrue(FolderNames.same("Đồ án", "đồ án"))
        assertTrue(FolderNames.same("Ăn sáng", "ăn sáng"))
        assertTrue(FolderNames.same("  Công việc ", "CÔNG VIỆC"))
    }

    @Test
    fun `different diacritics are different folders`() {
        assertFalse(FolderNames.same("Ăn sáng", "An sang"))
    }

    @Test
    fun `composed and decomposed unicode are equal`() {
        val composed = "Nhà"
        val decomposed = "Nha\u0300"
        assertTrue(FolderNames.same(composed, decomposed))
        assertEquals(FolderNames.normalize(composed), FolderNames.normalize(decomposed))
    }
}
