package com.karl.kkmusic.data.remote

import com.karl.kkmusic.domain.model.RadioStationItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.URLEncoder

@Serializable
private data class RadioBrowserDto(
    val stationuuid: String = "",
    val name: String = "",
    val url_resolved: String = "",
    val url: String = "",
    val favicon: String = "",
    val country: String = "",
    val tags: String = "",
    val bitrate: Int = 0,
    val codec: String = "",
    val hls: Int = 0,
    val lastcheckok: Int = 1
)

/**
 * 100% 开源免费的全球网络电台客户端（Radio Browser 社区公益 API，零广告）。
 */
class RadioBrowserClient(private val okHttpClient: OkHttpClient) {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private val apiMirrors = listOf(
        "https://de1.api.radio-browser.info",
        "https://fi1.api.radio-browser.info",
        "https://nl1.api.radio-browser.info"
    )

    suspend fun fetchChinaStations(
        limit: Int = 35,
        favoriteUuids: Set<String> = emptySet()
    ): Result<List<RadioStationItem>> = withContext(Dispatchers.IO) {
        fetchList(
            path = "/json/stations/bycountrycodeexact/CN?limit=$limit&order=clickcount&reverse=true&hidebroken=true",
            favoriteUuids = favoriteUuids
        )
    }

    suspend fun searchByTag(
        tag: String,
        limit: Int = 30,
        favoriteUuids: Set<String> = emptySet()
    ): Result<List<RadioStationItem>> = withContext(Dispatchers.IO) {
        val enc = URLEncoder.encode(tag.trim(), "UTF-8")
        fetchList(
            path = "/json/stations/bytag/$enc?limit=$limit&order=clickcount&reverse=true&hidebroken=true",
            favoriteUuids = favoriteUuids
        )
    }

    suspend fun searchByName(
        query: String,
        limit: Int = 30,
        favoriteUuids: Set<String> = emptySet()
    ): Result<List<RadioStationItem>> = withContext(Dispatchers.IO) {
        val enc = URLEncoder.encode(query.trim(), "UTF-8")
        fetchList(
            path = "/json/stations/byname/$enc?limit=$limit&order=clickcount&reverse=true&hidebroken=true",
            favoriteUuids = favoriteUuids
        )
    }

    private fun fetchList(
        path: String,
        favoriteUuids: Set<String>
    ): Result<List<RadioStationItem>> {
        var lastErr: Throwable = IOException("无法连接电台服务器")
        for (mirror in apiMirrors) {
            try {
                val req = Request.Builder()
                    .url("$mirror$path")
                    .header("User-Agent", "KKMusic/1.0")
                    .get()
                    .build()
                okHttpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        lastErr = IOException("HTTP ${resp.code}")
                        return@use
                    }
                    val body = resp.body?.string().orEmpty()
                    val dtos = json.decodeFromString<List<RadioBrowserDto>>(body)
                    val items = dtos.mapNotNull { d ->
                        val stream = d.url_resolved.ifBlank { d.url }.trim()
                        if (stream.isBlank() || d.name.isBlank() || d.lastcheckok == 0) return@mapNotNull null
                        val isHls = d.hls == 1 || stream.contains(".m3u8", ignoreCase = true)
                        RadioStationItem(
                            uuid = d.stationuuid.ifBlank { stream.hashCode().toString() },
                            name = d.name.trim(),
                            streamUrl = stream,
                            faviconUrl = d.favicon.trim().takeIf { it.startsWith("http") },
                            country = d.country.trim(),
                            tags = d.tags.trim(),
                            bitrate = d.bitrate,
                            codec = d.codec.trim().uppercase(),
                            isHls = isHls,
                            isFavorite = d.stationuuid in favoriteUuids
                        )
                    }.distinctBy { it.streamUrl }
                    return Result.success(items)
                }
            } catch (t: Throwable) {
                lastErr = t
            }
        }
        return Result.failure(lastErr)
    }

    companion object {
        const val TAG_CHINA_FEATURED = "cn_featured"

        val CURATED_TAGS = listOf(
            TAG_CHINA_FEATURED to "国内电台",
            "lofi" to "Lo-Fi 专注",
            "classical" to "古典音乐",
            "jazz" to "爵士微醺",
            "piano" to "纯钢琴",
            "ambient" to "氛围助眠",
            "chinese" to "全球华语",
            "chillout" to "松弛轻音乐"
        )
    }
}
