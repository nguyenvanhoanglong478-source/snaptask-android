package com.snaptask.app.ui.screens.share

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SharePosterRendererTest {

    // Mỗi ký tự rộng 10px, riêng "i" rộng 4px để chứng minh đo theo bề rộng chứ không đếm ký tự.
    private val measure: (String) -> Float = { text -> text.fold(0f) { acc, c -> acc + if (c == 'i') 4f else 10f } }

    @Test
    fun `short title is kept as is`() {
        assertEquals("Dọn bàn", ellipsizeToWidth("Dọn bàn", 200f, measure))
    }

    @Test
    fun `long title is cut to fit measured width with ellipsis`() {
        val result = ellipsizeToWidth("AAAAAAAAAAAAAAAAAAAA", 100f, measure)
        assertEquals("AAAAAAAAA…", result)
        assertTrue(measure(result) <= 100f)
    }

    @Test
    fun `narrow glyphs fit more characters than wide ones`() {
        val narrow = ellipsizeToWidth("iiiiiiiiiiiiiiiiiiiiiiiiiiiiiiii", 100f, measure)
        val wide = ellipsizeToWidth("WWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWW", 100f, measure)
        assertTrue(narrow.length > wide.length)
        assertTrue(measure(narrow) <= 100f)
    }

    @Test
    fun `trailing space is dropped before ellipsis`() {
        val result = ellipsizeToWidth("AAAA BBBBBBBBBB", 60f, measure)
        assertTrue(result.endsWith("…"))
        assertTrue(!result.contains(" …"))
    }

    @Test
    fun `returns empty when not even the ellipsis fits`() {
        assertEquals("", ellipsizeToWidth("Hello", 5f, measure))
    }

    @Test
    fun `does not split a surrogate pair`() {
        val result = ellipsizeToWidth("ab😀😀😀😀", 50f) { it.length * 10f }
        assertTrue(result.endsWith("…"))
        assertTrue(!Character.isHighSurrogate(result.dropLast(1).last()))
    }
}
