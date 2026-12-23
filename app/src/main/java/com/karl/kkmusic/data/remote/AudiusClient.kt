package com.karl.kkmusic.data.remote

import com.karl.kkmusic.data.remote.catalog.CatalogRanking
import com.karl.kkmusic.data.remote.catalog.OpenCatalogSource
import com.karl.kkmusic.domain.model.Track
import com.karl.kkmusic.domain.model.TrackCommentItem
import com.karl.kkmusic.domain.model.TrackSourceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.URLEncoder

@Serializable
private data class AudiusDiscoveryDto(
    val data: List<String> = emptyList()
)

@Serializable
private data class AudiusArtworkDto(
    @SerialName("150x150") val x150: String = "",
    @SerialName("480x480") val x480: String = "",
    @SerialName("1000x1000") val x1000: String = ""
) {
    fun bestCover(): String? = x480.ifBlank { x150 }.ifBlank { x1000 }.takeIf { it.startsWith("http") }
    fun bestAvatar(): String? = x150.ifBlank { x480 }.takeIf { it.startsWith("http") }
}

@Serializable
private data class AudiusUserDto(
    val id: String = "",
    val name: String = "",
    val handle: String = "",
    @SerialName("profile_picture") val profilePicture: AudiusArtworkDto? = null
)

@Serializable
private data class AudiusAccessDto(
    val stream: Boolean = true
)

@Serializable
private data class AudiusTrackDto(
    val id: String = "",
    val title: String = "",
    val genre: String = "",
    val mood: String = "",
    val duration: Int = 0,
    @SerialName("play_count") val playCount: Int = 0,
    @SerialName("comment_count") val commentCount: Int = 0,
    @SerialName("is_streamable") val isStreamable: Boolean = true,
    @SerialName("is_delete") val isDelete: Boolean = false,
    @SerialName("is_unlisted") val isUnlisted: Boolean = false,
    val access: AudiusAccessDto? = null,
    val artwork: AudiusArtworkDto? = null,
    val user: AudiusUserDto? = null
)

@Serializable
private data class AudiusTrackListResponse(
    val data: List<AudiusTrackDto> = emptyList()
)

@Serializable
private data class AudiusCommentDto(
    val id: String = "",
    @SerialName("user_id") val userId: String = "",
    val message: String = "",
    @SerialName("react_count") val reactCount: Int = 0,
    @SerialName("is_artist_reacted") val isArtistReacted: Boolean = false,
    @SerialName("track_timestamp_s") val trackTimestampSec: Int? = null,
    @SerialName("is_muted") val isMuted: Boolean = false,
    @SerialName("is_tombstone") val isTombstone: Boolean = false,
    @SerialName("created_at") val createdAt: String = ""
)

@Serializable
private data class AudiusCommentRelatedDto(
    val users: List<AudiusUserDto> = emptyList()
)

@Serializable
private data class AudiusCommentListResponse(
    val data: List<AudiusCommentDto> = emptyList(),
    val related: AudiusCommentRelatedDto? = null
)

/**
 * 100% 合规、官方公开文档支持的免费开放曲库客户端（Audius Open Music API）。
 * - 无需自建服务器、无需注册 API Key、零贴片广告；
 * - 提供高清封面、多流派热门榜、全球中英文检索、Cloudflare CDN 流式播放与官方社区评论。
 */
class AudiusClient(private val okHttpClient: OkHttpClient) : OpenCatalogSource {

    override val id: String = "audius"
    override val displayName: String = "Audius"

    private val json = Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true }

    override suspend fun search(query: String): Result<List<Track>> =
        searchTracks(query = query, limit = 30)

    @Volatile
    private var cachedHost: String = PRIMARY_HOST

    suspend fun fetchTrending(
        genre: String = "",
        time: String = "week",
        limit: Int = 35,
        favoriteIds: Set<String> = emptySet()
    ): Result<List<Track>> = withContext(Dispatchers.IO) {
        val genreParam = if (genre.isNotBlank()) {
            "&genre=${URLEncoder.encode(genre.trim(), "UTF-8")}"
        } else ""
        executeWithFallback(
            path = "/v1/tracks/trending?app_name=$APP_NAME&time=$time&limit=$limit$genreParam"
        ) { host, body ->
            parseTracksResponse(body, host, favoriteIds)
        }
    }

    suspend fun searchTracks(
        query: String,
        limit: Int = 30,
        favoriteIds: Set<String> = emptySet()
    ): Result<List<Track>> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isBlank()) return@withContext fetchTrending(limit = limit, favoriteIds = favoriteIds)
        val enc = URLEncoder.encode(clean, "UTF-8")
        executeWithFallback(
            path = "/v1/tracks/search?app_name=$APP_NAME&query=$enc&limit=$limit"
        ) { host, body ->
            parseTracksResponse(body, host, favoriteIds)
        }
    }

    suspend fun fetchTrackComments(
        trackId: String,
        limit: Int = 30
    ): Result<List<TrackCommentItem>> = withContext(Dispatchers.IO) {
        val cleanId = trackId.trim()
        if (cleanId.isBlank()) return@withContext Result.success(emptyList())
        executeWithFallback(
            path = "/v1/tracks/${URLEncoder.encode(cleanId, "UTF-8")}/comments?app_name=$APP_NAME&limit=$limit"
        ) { _, body ->
            parseCommentsResponse(body)
        }
    }

    private fun <T> executeWithFallback(
        path: String,
        parser: (host: String, body: String) -> T
    ): Result<T> {
        val candidates = buildList {
            add(cachedHost)
            if (PRIMARY_HOST !in this) add(PRIMARY_HOST)
        }
        var lastErr: Throwable = IOException("无法连接开放曲库服务器")
        for (host in candidates) {
            runCatching { requestText("$host$path") }
                .onSuccess { body ->
                    cachedHost = host
                    return runCatching { parser(host, body) }
                }
                .onFailure { lastErr = it }
        }

        // 若主节点异常，尝试通过官方节点发现接口拉取备用节点
        val discovered = runCatching {
            val raw = requestText(PRIMARY_HOST)
            json.decodeFromString<AudiusDiscoveryDto>(raw).data
                .filter { it.startsWith("https://") && it != cachedHost }
                .take(2)
        }.getOrDefault(emptyList())

        for (host in discovered) {
            runCatching { requestText("$host$path") }
                .onSuccess { body ->
                    cachedHost = host
                    return runCatching { parser(host, body) }
                }
                .onFailure { lastErr = it }
        }
        return Result.failure(lastErr)
    }

    private fun requestText(url: String): String {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "KKMusic/1.3")
            .header("Accept", "application/json")
            .get()
            .build()
        okHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
            return resp.body?.string().orEmpty()
        }
    }

    internal fun parseTracksResponse(
        body: String,
        baseHost: String = PRIMARY_HOST,
        favoriteIds: Set<String> = emptySet()
    ): List<Track> {
        val parsed = json.decodeFromString<AudiusTrackListResponse>(body)
        val host = baseHost.trimEnd('/')
        return parsed.data.mapNotNull { dto ->
            val cleanId = dto.id.trim()
            val cleanTitle = dto.title.trim()
            if (cleanId.isBlank() || cleanTitle.isBlank()) return@mapNotNull null
            if (!dto.isStreamable || dto.isDelete || dto.isUnlisted) return@mapNotNull null
            if (dto.access?.stream == false) return@mapNotNull null
            if (dto.duration <= 0) return@mapNotNull null

            val trackId = "audius:$cleanId"
            val artistName = dto.user?.name?.trim().orEmpty()
                .ifBlank { dto.user?.handle?.trim().orEmpty() }
                .ifBlank { "独立音乐人" }
            val genreLabel = dto.genre.trim()
            val albumLabel = buildList {
                if (genreLabel.isNotBlank()) add(genreLabel)
                if (dto.commentCount > 0) add("${dto.commentCount} 条评论")
            }.joinToString(" · ").ifBlank { "Audius 开放曲库" }

            Track(
                id = trackId,
                title = cleanTitle,
                artist = artistName,
                album = albumLabel,
                durationMs = dto.duration * 1000L,
                mediaUri = "$host/v1/tracks/$cleanId/stream?app_name=$APP_NAME",
                artworkUri = dto.artwork?.bestCover(),
                sourceType = TrackSourceType.OPEN_CATALOG,
                mimeType = "audio/mpeg",
                formatLabel = if (genreLabel.isNotBlank()) "MP3 · $genreLabel" else "MP3 · OPEN",
                isLiveStream = false,
                isHls = false,
                remoteItemId = cleanId,
                isFavorite = trackId in favoriteIds
            )
        }.distinctBy { it.id }
    }

    internal fun parseCommentsResponse(body: String): List<TrackCommentItem> {
        val parsed = json.decodeFromString<AudiusCommentListResponse>(body)
        val usersById = parsed.related?.users.orEmpty().associateBy { it.id }
        return parsed.data.mapNotNull { dto ->
            val msg = dto.message.trim()
            if (dto.id.isBlank() || msg.isBlank() || dto.isMuted || dto.isTombstone) return@mapNotNull null
            val user = usersById[dto.userId]
            val authorName = user?.name?.trim().orEmpty()
                .ifBlank { user?.handle?.trim().orEmpty() }
                .ifBlank { "社区听友" }
            val handle = user?.handle?.trim().orEmpty()
            TrackCommentItem(
                id = dto.id,
                authorName = authorName,
                authorHandle = if (handle.isNotBlank()) "@$handle" else "",
                avatarUrl = user?.profilePicture?.bestAvatar(),
                message = msg,
                reactCount = dto.reactCount.coerceAtLeast(0),
                isArtistReacted = dto.isArtistReacted,
                trackTimestampSec = dto.trackTimestampSec?.takeIf { it >= 0 },
                createdAtDisplay = formatIsoDateShort(dto.createdAt)
            )
        }
    }

    companion object {
        const val PRIMARY_HOST = "https://api.audius.co"
        private const val APP_NAME = "KKMusic"

        val CURATED_GENRES: List<Pair<String, String>> = listOf(
            "" to "本周热门",
            InternetArchiveClient.PRESET_CHINESE_CLASSICS to "华语经典",
            InternetArchiveClient.PRESET_MINNAN_OLDIES to "闽南/老歌",
            InternetArchiveClient.PRESET_GUOFENG to "国风器乐",
            "Lo-Fi" to "Lo-Fi",
            "Pop" to "流行",
            "Electronic" to "电子",
            "Jazz" to "爵士",
            "Classical" to "古典",
            "Acoustic" to "原声",
            "Ambient" to "助眠",
            "R&B/Soul" to "R&B",
            "Rock" to "摇滚",
            "Folk" to "民谣"
        )

        /**
         * 统一委托给 CatalogRanking 做繁简归一化与相关度排序。
         */
        fun rankSearchResults(query: String, tracks: List<Track>): List<Track> =
            CatalogRanking.rank(query, tracks)

        internal fun formatIsoDateShort(raw: String): String {
            val clean = raw.trim()
            if (clean.length < 10) return ""
            return clean.substring(0, 10)
        }
    }
}
