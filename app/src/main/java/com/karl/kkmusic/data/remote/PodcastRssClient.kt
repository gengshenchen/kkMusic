package com.karl.kkmusic.data.remote

import com.karl.kkmusic.domain.parser.ParsedPodcastFeed
import com.karl.kkmusic.domain.parser.PodcastRssParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

/**
 * 开源无广告播客 RSS 客户端：直接拉取并解析标准 RSS 2.0 播客源。
 */
class PodcastRssClient(private val okHttpClient: OkHttpClient) {

    suspend fun fetchFeed(feedUrl: String, feedId: Long = 0L): Result<ParsedPodcastFeed> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url(feedUrl.trim())
                    .header("User-Agent", "KKMusic/1.0")
                    .get()
                    .build()
                okHttpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IOException("拉取 RSS 失败 (HTTP ${resp.code})")
                    val xml = resp.body?.string().orEmpty()
                    if (xml.isBlank()) throw IOException("RSS 返回内容为空")
                    PodcastRssParser.parse(xml, feedUrl, feedId)
                }
            }
        }

    companion object {
        /**
         * 优质开源公开 RSS 播客示例（用户可一键订阅，也可粘贴任意自定义 RSS 地址）
         */
        val STARTER_FEEDS = listOf(
            Triple("核电台 · 机核播客", "游戏文化 / 音乐艺术", "https://www.gcores.com/rss"),
            Triple("开源面对面", "中文开源与软件工程访谈", "https://feeds.fireside.fm/opensource/rss"),
            Triple("Syntax.fm", "Web & Full-Stack Tech", "https://feed.syntax.fm/rss")
        )
    }
}
