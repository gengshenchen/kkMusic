package com.karl.kkmusic.data.remote

import com.karl.kkmusic.data.remote.catalog.OpenCatalogSource
import com.karl.kkmusic.domain.model.Track
import com.karl.kkmusic.domain.model.TrackSourceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.URLEncoder

@Serializable
private data class OpenverseAudioDto(
    val id: String = "",
    val title: String? = null,
    val creator: String? = null,
    val url: String? = null,
    val thumbnail: String? = null,
    val duration: Long? = null,
    val filetype: String? = null,
    val source: String? = null,
    val license: String? = null,
    val genres: List<String>? = null,
    @SerialName("audio_set") val audioSet: JsonElement? = null,
    val mature: Boolean = false
)

@Serializable
private data class OpenverseSearchResponse(
    val results: List<OpenverseAudioDto> = emptyList()
)

/**
 * Openverse 开放音频搜索（WordPress 基金会维护，api.openverse.org）。
 * 聚合了 Jamendo（大量独立音乐人完整歌曲，带封面）、Wikimedia、ccMixter 等 CC 授权音乐。
 * 不需要注册 Key，匿名额度每分钟 100 次、每天 1000 次，个人使用足够。
 */
class OpenverseClient(private val okHttpClient: OkHttpClient) : OpenCatalogSource {

    override val id: String = "openverse"
    override val displayName: String = "Jamendo"

    private val json = Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true }

    override suspend fun search(query: String): Result<List<Track>> = searchTracks(query)

    suspend fun searchTracks(
        query: String,
        pageSize: Int = 20
    ): Result<List<Track>> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isBlank()) return@withContext Result.success(emptyList())
        runCatching {
            val enc = URLEncoder.encode(clean, "UTF-8")
            val url = "$API_BASE/v1/audio/?q=$enc&page_size=$pageSize&category=music" +
                "&source=jamendo,wikimedia_audio,ccmixter&mature=false"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "KKMusic/1.4 (personal music player)")
                .header("Accept", "application/json")
                .get()
                .build()
            okHttpClient.newCall(req).execute().use { resp ->
                if (resp.code == 429) throw IOException("请求太频繁，请稍后再试")
                if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
                parseSearchResponse(resp.body?.string().orEmpty())
            }
        }
    }

    internal fun parseSearchResponse(body: String): List<Track> {
        val parsed = json.decodeFromString<OpenverseSearchResponse>(body)
        return parsed.results.mapNotNull { dto ->
            val cleanId = dto.id.trim()
            val title = dto.title?.trim().orEmpty()
            val streamUrl = dto.url?.trim().orEmpty()
            if (cleanId.isBlank() || title.isBlank() || !streamUrl.startsWith("http")) return@mapNotNull null
            if (dto.mature) return@mapNotNull null
            // 过滤掉十几秒的音效片段，只留完整歌曲
            val durationMs = dto.duration ?: 0L
            if (durationMs in 1 until MIN_TRACK_MS) return@mapNotNull null

            val sourceName = sourceLabel(dto.source)
            val fileType = dto.filetype?.lowercase().orEmpty()
            val isOgg = fileType.contains("ogg") || fileType.contains("opus") || fileType.contains("oga")
            val formatName = if (isOgg) "OGG" else "MP3"
            val album = extractAlbumTitle(dto.audioSet)
                ?: dto.genres?.firstOrNull()?.replaceFirstChar { it.uppercase() }
                ?: sourceName

            Track(
                id = "ov:$cleanId",
                title = cleanTitle(title),
                artist = dto.creator?.trim().orEmpty().ifBlank { "独立音乐人" },
                album = album,
                durationMs = durationMs.coerceAtLeast(0L),
                mediaUri = streamUrl,
                artworkUri = dto.thumbnail?.trim()?.takeIf { it.startsWith("http") },
                sourceType = TrackSourceType.OPEN_CATALOG,
                mimeType = if (isOgg) "audio/ogg" else "audio/mpeg",
                formatLabel = "$formatName · $sourceName",
                isLiveStream = false,
                isHls = false,
                remoteItemId = ""
            )
        }.distinctBy { it.id }
    }

    companion object {
        private const val API_BASE = "https://api.openverse.org"
        private const val MIN_TRACK_MS = 45_000L

        private fun sourceLabel(source: String?): String = when (source?.lowercase()) {
            "jamendo" -> "Jamendo"
            "wikimedia_audio" -> "Wikimedia"
            "ccmixter" -> "ccMixter"
            null, "" -> "Openverse"
            else -> source
        }

        private fun extractAlbumTitle(el: JsonElement?): String? {
            val obj = el as? JsonObject ?: return null
            val t = (obj["title"] as? JsonPrimitive)?.contentOrNull?.trim()
            return t?.takeIf { it.isNotBlank() }
        }

        /** Wikimedia 的标题常带 "File:" 前缀和扩展名，去掉 */
        internal fun cleanTitle(raw: String): String {
            var t = raw.trim()
            if (t.startsWith("File:", ignoreCase = true)) t = t.substring(5)
            t = t.replace(Regex("""\.(ogg|oga|opus|mp3|flac|wav)$""", RegexOption.IGNORE_CASE), "")
            return t.trim().ifBlank { raw.trim() }
        }
    }
}
