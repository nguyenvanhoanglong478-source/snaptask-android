package com.snaptask.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

class FileUtilsTest {

    @Test
    fun `toLocalFile returns null for null empty or blank input`() {
        assertNull(FileUtils.toLocalFile(null))
        assertNull(FileUtils.toLocalFile(""))
        assertNull(FileUtils.toLocalFile("   "))
        assertNull(FileUtils.toLocalFile("file://"))
        assertNull(FileUtils.toLocalFile("  file://  "))
    }

    @Test
    fun `toLocalFile keeps plain paths`() {
        assertEquals(File("/data/snaps/a.webp"), FileUtils.toLocalFile("/data/snaps/a.webp"))
    }

    @Test
    fun `toLocalFile strips file scheme and surrounding whitespace`() {
        assertEquals(File("/data/snaps/a.webp"), FileUtils.toLocalFile("file:///data/snaps/a.webp"))
        assertEquals(File("/data/snaps/a.webp"), FileUtils.toLocalFile("  /data/snaps/a.webp \n"))
        assertEquals(File("/data/snaps/a.webp"), FileUtils.toLocalFile("  file:///data/snaps/a.webp  "))
    }
}
