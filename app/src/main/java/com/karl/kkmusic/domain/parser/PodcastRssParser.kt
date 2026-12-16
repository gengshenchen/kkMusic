package com.karl.kkmusic.domain.parser

import com.karl.kkmusic.domain.model.PodcastEpisodeItem
import com.karl.kkmusic.domain.model.PodcastFeedItem
import org.w3c.dom.Element
import org.xml.sax.InputSource
import java.io.StringReader
import javax.xml.parsers.DocumentBuilderFactory

data class ParsedPodcastFeed(
    val feed: PodcastFeedItem,
    val episodes: List<PodcastEpisodeItem>
)

/**
 * 纯 Kotlin 标准播客 RSS 2.0 解析器（零第三方广告、直接订阅任意开源 RSS 播客源）。
 */
object PodcastRssParser {

    fun parse(xml: String, feedUrl: String, feedId: Long = 0L): ParsedPodcastFeed {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
        }
        val doc = factory.newDocumentBuilder().parse(InputSource(StringReader(xml)))
        val channel = doc.getElementsByTagName("channel").item(0) as? Element
            ?: throw IllegalArgumentException("无效的 RSS 播客格式（缺少 channel）")

        val feedTitle = directChildText(channel, "title").orEmpty().ifBlank { "未命名播客" }
        val feedDesc = stripHtml(directChildText(channel, "description").orEmpty())
        val author = directChildTextNS(channel, "author")
            ?: directChildText(channel, "managingEditor")
            ?: ""
        val feedArtwork = extractArtwork(channel)

        val feed = PodcastFeedItem(
            id = feedId,
            title = feedTitle,
            author = author.trim(),
            feedUrl = feedUrl.trim(),
            artworkUrl = feedArtwork,
            description = feedDesc
        )

        val itemNodes = channel.getElementsByTagName("item")
        val episodes = mutableListOf<PodcastEpisodeItem>()

        for (i in 0 until itemNodes.length) {
            val itemEl = itemNodes.item(i) as? Element ?: continue
            val enclosure = itemEl.getElementsByTagName("enclosure").item(0) as? Element ?: continue
            val audioUrl = enclosure.getAttribute("url").trim()
            if (audioUrl.isBlank()) continue

            val epTitle = directChildText(itemEl, "title").orEmpty().ifBlank { "第 ${i + 1} 期" }
            val guid = directChildText(itemEl, "guid").orEmpty().ifBlank { audioUrl }
            val pubDate = directChildText(itemEl, "pubDate").orEmpty().take(16)
            val epDesc = stripHtml(directChildText(itemEl, "description").orEmpty()).take(240)
            val durRaw = directChildTextNS(itemEl, "duration").orEmpty()
            val durationMs = parseDurationMs(durRaw)
            val epArtwork = extractArtwork(itemEl) ?: feedArtwork

            episodes.add(
                PodcastEpisodeItem(
                    guid = guid,
                    feedId = feedId,
                    feedTitle = feedTitle,
                    title = epTitle,
                    audioUrl = audioUrl,
                    artworkUrl = epArtwork,
                    durationMs = durationMs,
                    pubDateText = pubDate,
                    description = epDesc
                )
            )
        }

        return ParsedPodcastFeed(feed = feed, episodes = episodes)
    }

    fun parseDurationMs(raw: String): Long {
        val clean = raw.trim()
        if (clean.isEmpty()) return 0L
        clean.toLongOrNull()?.let { seconds ->
            return (seconds * 1000L).coerceAtLeast(0L)
        }
        val parts = clean.split(":").mapNotNull { it.trim().toLongOrNull() }
        return when (parts.size) {
            2 -> (parts[0] * 60L + parts[1]) * 1000L
            3 -> (parts[0] * 3600L + parts[1] * 60L + parts[2]) * 1000L
            else -> 0L
        }.coerceAtLeast(0L)
    }

    private fun extractArtwork(parent: Element): String? {
        // 优先匹配 itunes:image href="..."
        val children = parent.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i) as? Element ?: continue
            if (node.localName == "image") {
                val href = node.getAttribute("href").trim()
                if (href.startsWith("http")) return href
                val urlText = directChildText(node, "url")?.trim()
                if (!urlText.isNullOrBlank() && urlText.startsWith("http")) return urlText
            }
        }
        return null
    }

    private fun directChildText(parent: Element, tagName: String): String? {
        val children = parent.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i) as? Element ?: continue
            if (node.tagName == tagName || node.localName == tagName) {
                return node.textContent?.trim()
            }
        }
        return null
    }

    private fun directChildTextNS(parent: Element, localName: String): String? {
        val children = parent.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i) as? Element ?: continue
            if (node.localName == localName) {
                return node.textContent?.trim()
            }
        }
        return null
    }

    private fun stripHtml(raw: String): String {
        return raw.replace(Regex("<[^>]*>"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
