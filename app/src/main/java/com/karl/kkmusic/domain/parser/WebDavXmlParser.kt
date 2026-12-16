package com.karl.kkmusic.domain.parser

import org.w3c.dom.Element
import org.xml.sax.InputSource
import java.io.StringReader
import java.net.URI
import java.net.URLDecoder
import javax.xml.parsers.DocumentBuilderFactory

data class WebDavEntry(
    val name: String,
    val href: String,
    val resolvedUrl: String,
    val isDirectory: Boolean,
    val contentLength: Long,
    val contentType: String
)

/**
 * 纯 Kotlin WebDAV PROPFIND XML 响应解析器（兼容群晖、飞牛 fnOS、Alist、Nextcloud、坚果云等）。
 */
object WebDavXmlParser {

    private val AUDIO_EXTENSIONS = setOf(
        "flac", "mp3", "m4a", "wav", "ogg", "opus", "aac", "alac", "ape", "wma"
    )

    fun isSupportedAudioFile(name: String): Boolean {
        val ext = name.substringAfterLast('.', "").lowercase()
        return ext in AUDIO_EXTENSIONS
    }

    /**
     * 从常见音乐文件名提取 (artist, title)，例如 "周杰伦 - 晴天.flac" -> ("周杰伦", "晴天")。
     */
    fun parseArtistAndTitleFromFileName(fileName: String): Pair<String, String> {
        val base = fileName.substringBeforeLast('.')
            .replace(Regex("""^\d{1,3}[\s._-]+"""), "")
            .trim()
        val parts = base.split(" - ", limit = 2)
        return if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
            parts[0].trim() to parts[1].trim()
        } else {
            "未知歌手" to base.ifBlank { fileName }
        }
    }

    fun parsePropfindXml(
        xml: String,
        requestUrl: String
    ): List<WebDavEntry> {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
        }
        val doc = factory.newDocumentBuilder().parse(InputSource(StringReader(xml)))
        val requestUri = URI(requestUrl)
        val normalizedReqPath = normalizePath(requestUri.rawPath)

        val responses = doc.getElementsByTagNameNS("*", "response")
        val results = mutableListOf<WebDavEntry>()

        for (i in 0 until responses.length) {
            val resp = responses.item(i) as? Element ?: continue
            val href = firstChildText(resp, "href")?.trim() ?: continue
            val resolvedUri = runCatching { requestUri.resolve(href) }.getOrNull() ?: continue
            val normalizedItemPath = normalizePath(resolvedUri.rawPath)

            // 跳过当前请求目录自身
            if (normalizedItemPath == normalizedReqPath) continue

            val isDir = resp.getElementsByTagNameNS("*", "collection").length > 0 || href.endsWith("/")
            val displayName = firstChildText(resp, "displayname")?.trim()?.takeIf { it.isNotBlank() }
                ?: decodeLastSegment(resolvedUri.rawPath)
            if (displayName.isBlank()) continue

            val size = firstChildText(resp, "getcontentlength")?.trim()?.toLongOrNull() ?: 0L
            val contentType = firstChildText(resp, "getcontenttype")?.trim().orEmpty()

            results.add(
                WebDavEntry(
                    name = displayName,
                    href = href,
                    resolvedUrl = resolvedUri.toASCIIString(),
                    isDirectory = isDir,
                    contentLength = size,
                    contentType = contentType
                )
            )
        }

        return results.sortedWith(
            compareByDescending<WebDavEntry> { it.isDirectory }.thenBy { it.name.lowercase() }
        )
    }

    private fun firstChildText(parent: Element, localName: String): String? {
        val nodes = parent.getElementsByTagNameNS("*", localName)
        return if (nodes.length > 0) nodes.item(0)?.textContent else null
    }

    private fun normalizePath(path: String?): String {
        if (path.isNullOrBlank()) return "/"
        return "/" + path.trim('/')
    }

    private fun decodeLastSegment(rawPath: String?): String {
        if (rawPath.isNullOrBlank()) return ""
        val seg = rawPath.trimEnd('/').substringAfterLast('/')
        return runCatching { URLDecoder.decode(seg, "UTF-8") }.getOrDefault(seg)
    }
}
