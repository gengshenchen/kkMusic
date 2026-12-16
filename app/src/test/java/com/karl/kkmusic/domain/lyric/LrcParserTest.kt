package com.karl.kkmusic.domain.lyric

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LrcParserTest {

    @Test
    fun parseStandardAndMultiTimestampLrc() {
        val raw = """
            [ti:晴天]
            [ar:周杰伦]
            [00:10.50]故事的小黄花
            [00:15.20][01:30.00]从出生那年就飘着
            [00:20.000]童年的荡秋千
        """.trimIndent()

        val doc = LrcParser.parse(raw)
        assertTrue(doc.isSynced)
        assertEquals(4, doc.lines.size)
        assertEquals(10_500L, doc.lines[0].timeMs)
        assertEquals("故事的小黄花", doc.lines[0].text)
        assertEquals(15_200L, doc.lines[1].timeMs)
        assertEquals("从出生那年就飘着", doc.lines[1].text)
        assertEquals(20_000L, doc.lines[2].timeMs)
        assertEquals(90_000L, doc.lines[3].timeMs)
        assertEquals("从出生那年就飘着", doc.lines[3].text)
    }

    @Test
    fun mergeBilingualTranslationWithin50ms() {
        val raw = """
            [00:12.00]Hello from the other side
            [00:12.03]你好，来自彼岸
            [00:18.50]I must have called a thousand times
        """.trimIndent()

        val doc = LrcParser.parse(raw)
        assertTrue(doc.isSynced)
        assertEquals(2, doc.lines.size)
        assertEquals("Hello from the other side", doc.lines[0].text)
        assertEquals("你好，来自彼岸", doc.lines[0].translation)
        assertNull(doc.lines[1].translation)
    }

    @Test
    fun stripEnhancedWordTagsAndApplyOffset() {
        val raw = """
            [offset:500]
            [00:05.00]<00:05.10>Fly <00:05.50>me <00:06.00>to the moon
        """.trimIndent()

        val doc = LrcParser.parse(raw)
        assertTrue(doc.isSynced)
        assertEquals(1, doc.lines.size)
        assertEquals(4_500L, doc.lines[0].timeMs)
        assertEquals("Fly me to the moon", doc.lines[0].text)
    }

    @Test
    fun fallbackToUnsyncedPlainLyrics() {
        val raw = "第一行纯文本歌词\n第二行纯文本歌词"
        val doc = LrcParser.parse(raw)
        assertFalse(doc.isSynced)
        assertEquals(2, doc.lines.size)
        assertEquals("第一行纯文本歌词", doc.lines[0].text)
        assertEquals(-1, LrcParser.findActiveLineIndex(doc, 2_000L))
    }

    @Test
    fun binarySearchFindsActiveLine() {
        val doc = LrcParser.parse(
            """
            [00:05.00]Line 0
            [00:12.00]Line 1
            [00:25.00]Line 2
            """.trimIndent()
        )
        assertEquals(-1, LrcParser.findActiveLineIndex(doc, 4_999L))
        assertEquals(0, LrcParser.findActiveLineIndex(doc, 5_000L))
        assertEquals(0, LrcParser.findActiveLineIndex(doc, 11_999L))
        assertEquals(1, LrcParser.findActiveLineIndex(doc, 12_000L))
        assertEquals(2, LrcParser.findActiveLineIndex(doc, 99_000L))
        assertEquals(1, LrcParser.findActiveLineIndex(doc, 11_600L, userOffsetMs = 500L))
    }
}
