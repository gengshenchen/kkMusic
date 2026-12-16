package com.karl.kkmusic.domain.lyric

import com.karl.kkmusic.domain.model.LyricDocument
import com.karl.kkmusic.domain.model.LyricLine

/**
 * 纯 Kotlin LRC 歌词解析器：
 * - 支持 [mm:ss.xx]、[mm:ss.xxx]、[mm:ss:xx] 多种时间戳；
 * - 支持同行多时间戳（[00:15.20][01:32.40]副歌）；
 * - 支持同时间戳双语翻译合并（误差 <= 50ms 自动合并为 translation）；
 * - 自动清洗增强型逐字标签 (<00:12.34>)；
 * - 优雅兼容无时间戳的纯文本歌词。
 */
object LrcParser {

    private val timeTagRegex = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]""")
    private val enhancedWordTagRegex = Regex("""<\d{1,3}:\d{1,2}(?:[.:]\d{1,3})?>""")
    private val metaTagRegex = Regex("""^\[(ti|ar|al|by|offset|re|ve):.*]$""", RegexOption.IGNORE_CASE)
    private val offsetTagRegex = Regex("""^\[offset:\s*([+-]?\d+)\s*]$""", RegexOption.IGNORE_CASE)

    fun parse(rawContent: String?): LyricDocument {
        if (rawContent.isNullOrBlank()) return LyricDocument.EMPTY

        val rawLines = rawContent.replace("\r\n", "\n").replace("\r", "\n").lines()
        var lrcOffsetMs = 0L
        val timedEntries = mutableListOf<Pair<Long, String>>()
        val plainLines = mutableListOf<String>()

        for (rawLine in rawLines) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue

            val offsetMatch = offsetTagRegex.matchEntire(line)
            if (offsetMatch != null) {
                lrcOffsetMs = offsetMatch.groupValues[1].toLongOrNull() ?: 0L
                continue
            }
            if (metaTagRegex.matches(line)) continue

            val matches = timeTagRegex.findAll(line).toList()
            if (matches.isEmpty()) {
                plainLines.add(line)
                continue
            }

            val strippedText = line
                .replace(timeTagRegex, "")
                .replace(enhancedWordTagRegex, "")
                .trim()

            if (strippedText.isEmpty()) continue

            for (m in matches) {
                val min = m.groupValues[1].toLongOrNull() ?: 0L
                val sec = m.groupValues[2].toLongOrNull() ?: 0L
                val fracRaw = m.groupValues[3]
                val ms = when (fracRaw.length) {
                    0 -> 0L
                    1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                    2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                    else -> fracRaw.take(3).toLongOrNull() ?: 0L
                }
                val timestamp = (min * 60_000L + sec * 1_000L + ms - lrcOffsetMs).coerceAtLeast(0L)
                timedEntries.add(timestamp to strippedText)
            }
        }

        if (timedEntries.isEmpty()) {
            return if (plainLines.isEmpty()) {
                LyricDocument.EMPTY
            } else {
                LyricDocument(
                    lines = plainLines.mapIndexed { idx, txt -> LyricLine(idx * 1000L, txt) },
                    isSynced = false
                )
            }
        }

        // 按时间稳定排序，并合并相同时间戳（±50ms）为双语歌词
        val sorted = timedEntries.sortedBy { it.first }
        val merged = mutableListOf<LyricLine>()
        for ((timeMs, text) in sorted) {
            val prev = merged.lastOrNull()
            if (prev != null && kotlin.math.abs(timeMs - prev.timeMs) <= 50L && prev.translation == null) {
                if (prev.text != text) {
                    merged[merged.lastIndex] = prev.copy(translation = text)
                }
            } else {
                merged.add(LyricLine(timeMs = timeMs, text = text))
            }
        }

        return LyricDocument(lines = merged, isSynced = true)
    }

    /**
     * 二分查找当前播放位置对应的活跃歌词行索引。
     */
    fun findActiveLineIndex(
        document: LyricDocument,
        positionMs: Long,
        userOffsetMs: Long = 0L
    ): Int {
        if (!document.isSynced || document.lines.isEmpty()) return -1
        val adjusted = (positionMs + userOffsetMs).coerceAtLeast(0L)
        var low = 0
        var high = document.lines.lastIndex
        var ans = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (document.lines[mid].timeMs <= adjusted) {
                ans = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return ans
    }
}
