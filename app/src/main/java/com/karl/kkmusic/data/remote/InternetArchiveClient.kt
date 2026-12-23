package com.karl.kkmusic.data.remote

import com.karl.kkmusic.data.remote.catalog.ChineseVariants
import com.karl.kkmusic.data.remote.catalog.OpenCatalogSource
import com.karl.kkmusic.domain.model.Track
import com.karl.kkmusic.domain.model.TrackSourceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.URLEncoder
import java.nio.charset.Charset

@Serializable
private data class IaSearchDocDto(
    val identifier: String = "",
    val title: JsonElement? = null,
    val creator: JsonElement? = null,
    val downloads: Int = 0
)

@Serializable
private data class IaSearchInnerDto(
    val docs: List<IaSearchDocDto> = emptyList()
)

@Serializable
private data class IaSearchResponseDto(
    val response: IaSearchInnerDto? = null
)

@Serializable
private data class IaFileEntryDto(
    val name: String = "",
    val title: String = "",
    val creator: String = "",
    val album: String = "",
    val length: String = "",
    val format: String = ""
)

@Serializable
private data class IaFilesResponseDto(
    val result: List<IaFileEntryDto> = emptyList()
)

/**
 * 100% 合规、官方公开的 Internet Archive 音频档案馆客户端（archive.org）。
 * 补充 Audius 在华语经典老歌、闽南语金曲、国风古筝/二胡、古典名盘等方面的曲库覆盖。
 */
class InternetArchiveClient(private val okHttpClient: OkHttpClient) : OpenCatalogSource {

    override val id: String = "archive"
    override val displayName: String = "Archive"

    private val json = Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true }

    override suspend fun search(query: String): Result<List<Track>> =
        searchTracks(query = query, maxAlbums = 3, maxTracksPerAlbum = 6)

    suspend fun searchTracks(
        query: String,
        maxAlbums: Int = 3,
        maxTracksPerAlbum: Int = 6,
        favoriteIds: Set<String> = emptySet()
    ): Result<List<Track>> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isBlank()) return@withContext Result.success(emptyList())
        runCatching {
            val queryClause = buildQueryClause(clean)
            val expr = """mediatype:audio AND format:"VBR MP3" AND ($queryClause)"""
            val enc = URLEncoder.encode(expr, "UTF-8")
            val searchUrl = "https://archive.org/advancedsearch.php?q=$enc" +
                "&fl[]=identifier,title,creator,downloads&sort[]=downloads+desc&rows=${maxAlbums * 2}&output=json"
            val docs = parseSearchDocs(requestText(searchUrl))
                .filterNot { isNonMusicBroadcast(it.title, it.identifier) }
                .take(maxAlbums)

            expandAlbumsToTracks(
                albums = docs,
                maxTracksPerAlbum = maxTracksPerAlbum,
                favoriteIds = favoriteIds
            )
        }
    }

    private fun buildQueryClause(raw: String): String {
        // 如果已经是带 OR/引号的高级表达式，原样保留
        if (raw.contains(" OR ") || raw.contains('"')) return raw
        val simp = ChineseVariants.toSimplified(raw)
        val trad = ChineseVariants.toTraditional(raw)
        val variants = linkedSetOf(raw, simp, trad).filter { it.isNotBlank() }
        return if (variants.size > 1) {
            variants.joinToString(" OR ") { "\"$it\"" }
        } else {
            raw
        }
    }

    suspend fun fetchCuratedPreset(
        presetKey: String,
        favoriteIds: Set<String> = emptySet()
    ): Result<List<Track>> = withContext(Dispatchers.IO) {
        val query = when (presetKey) {
            PRESET_CHINESE_CLASSICS -> """("邓丽君" OR "周杰伦" OR "华语" OR "中文经典")"""
            PRESET_MINNAN_OLDIES -> """("闽南语" OR "台语" OR "邓丽君" OR "闽南")"""
            PRESET_GUOFENG -> """("古筝" OR "guzheng" OR "二胡" OR "古琴" OR "中国民乐")"""
            PRESET_CLASSICAL -> """("beethoven" OR "chopin" OR "mozart" OR "piano sonata")"""
            else -> presetKey
        }
        searchTracks(
            query = query,
            maxAlbums = 4,
            maxTracksPerAlbum = 8,
            favoriteIds = favoriteIds
        )
    }

    private suspend fun expandAlbumsToTracks(
        albums: List<ArchiveAlbumSummary>,
        maxTracksPerAlbum: Int,
        favoriteIds: Set<String>
    ): List<Track> = coroutineScope {
        albums.map { album ->
            async(Dispatchers.IO) {
                runCatching {
                    val encId = URLEncoder.encode(album.identifier, "UTF-8")
                    val filesBody = requestText("https://archive.org/metadata/$encId/files")
                    parseAlbumFiles(
                        album = album,
                        body = filesBody,
                        maxTracks = maxTracksPerAlbum,
                        favoriteIds = favoriteIds
                    )
                }.getOrDefault(emptyList())
            }
        }.awaitAll().flatten().distinctBy { it.id }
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

    internal data class ArchiveAlbumSummary(
        val identifier: String,
        val title: String,
        val creator: String
    )

    internal fun parseSearchDocs(body: String): List<ArchiveAlbumSummary> {
        val parsed = json.decodeFromString<IaSearchResponseDto>(body)
        return parsed.response?.docs.orEmpty().mapNotNull { d ->
            val id = d.identifier.trim()
            val title = extractJsonString(d.title).trim()
            if (id.isBlank() || title.isBlank()) return@mapNotNull null
            ArchiveAlbumSummary(
                identifier = id,
                title = title,
                creator = extractJsonString(d.creator).trim()
            )
        }
    }

    internal fun parseAlbumFiles(
        album: ArchiveAlbumSummary,
        body: String,
        maxTracks: Int = 10,
        favoriteIds: Set<String> = emptySet()
    ): List<Track> {
        val parsed = json.decodeFromString<IaFilesResponseDto>(body)
        val mp3Files = parsed.result
            .filter { it.name.endsWith(".mp3", ignoreCase = true) && !it.name.contains("__ia_thumb", true) }
            .sortedBy { it.name }
            .take(maxTracks)

        val coverUrl = "https://archive.org/services/img/${encodePathSegment(album.identifier)}"

        return mp3Files.mapIndexed { idx, file ->
            val rawName = file.name
            val baseName = rawName.substringAfterLast('/').substringBeforeLast('.')
            val rawTagTitle = sanitizeMetadataTitle(file.title)
            val trackTitle = when {
                rawTagTitle.isNotBlank() && !looksNumericOnly(rawTagTitle) -> rawTagTitle
                !looksNumericOnly(baseName) && baseName.length <= 64 -> baseName
                else -> "${album.title} · 第 ${idx + 1} 首"
            }
            val artistName = sanitizeMetadataTitle(file.creator)
                .ifBlank { album.creator }
                .ifBlank { "公开档案馆收录" }
            val durationMs = parseLengthToMs(file.length)
            val encodedFilePath = rawName.split("/").joinToString("/") { encodePathSegment(it) }
            val streamUrl = "https://archive.org/download/${encodePathSegment(album.identifier)}/$encodedFilePath"
            val trackId = "ia:${album.identifier}:${rawName.hashCode()}"

            Track(
                id = trackId,
                title = trackTitle,
                artist = artistName,
                album = album.title,
                durationMs = durationMs,
                mediaUri = streamUrl,
                artworkUri = coverUrl,
                sourceType = TrackSourceType.OPEN_CATALOG,
                mimeType = "audio/mpeg",
                formatLabel = "MP3 · Archive",
                isLiveStream = false,
                isHls = false,
                remoteItemId = "",
                isFavorite = trackId in favoriteIds
            )
        }
    }

    companion object {
        const val PRESET_CHINESE_CLASSICS = "__ia_chinese__"
        const val PRESET_MINNAN_OLDIES = "__ia_minnan__"
        const val PRESET_GUOFENG = "__ia_guofeng__"
        const val PRESET_CLASSICAL = "__ia_classical__"

        private val NUMERIC_TRACK_REGEX = Regex("""^(?:track\s*)?\d{1,3}$""", RegexOption.IGNORE_CASE)

        private fun extractJsonString(el: JsonElement?): String = when (el) {
            is JsonPrimitive -> el.contentOrNull.orEmpty()
            is JsonArray -> el.firstOrNull()?.let { (it as? JsonPrimitive)?.contentOrNull }.orEmpty()
            else -> ""
        }

        private fun encodePathSegment(seg: String): String =
            URLEncoder.encode(seg, "UTF-8").replace("+", "%20")

        private fun looksNumericOnly(text: String): Boolean =
            NUMERIC_TRACK_REGEX.matches(text.trim())

        private fun isNonMusicBroadcast(title: String, identifier: String): Boolean {
            val s = "$title $identifier".lowercase()
            return s.contains("news") ||
                s.contains("新闻") ||
                s.contains("audiobook") ||
                s.contains("有聲書") ||
                s.contains("有声书") ||
                s.contains("lecture") ||
                s.contains("podcast") ||
                s.contains("dragnet")
        }

        /**
         * 识别并修复老旧 MP3 ID3v1 标签常见的 Latin-1 误解码中文（GB18030 乱码），
         * 若无法恢复则丢弃乱码回退到清晰的专辑+曲目名。
         */
        internal fun sanitizeMetadataTitle(raw: String): String {
            val trimmed = raw.trim()
            if (trimmed.isBlank()) return ""
            val hasCjk = trimmed.any { it.code in 0x4E00..0x9FFF }
            if (hasCjk) return trimmed
            val suspiciousCount = trimmed.count { it.code in 0x0080..0x024F || it == '\uFFFD' }
            if (suspiciousCount == 0) return trimmed
            // 尝试将 Latin-1 字节还原为 GB18030 中文
            if (trimmed.all { it.code <= 0xFF }) {
                val recovered = runCatching {
                    val bytes = ByteArray(trimmed.length) { i -> trimmed[i].code.toByte() }
                    String(bytes, Charset.forName("GB18030")).trim()
                }.getOrDefault("")
                if (recovered.isNotBlank() && recovered.any { it.code in 0x4E00..0x9FFF } && !recovered.contains('\uFFFD')) {
                    return recovered
                }
            }
            return if (suspiciousCount * 2 >= trimmed.length) "" else trimmed
        }

        /** 解析 Internet Archive 的 length 字段（支持 "176.17"、"245"、"03:45"、"1:02:10"） */
        internal fun parseLengthToMs(raw: String): Long {
            val clean = raw.trim()
            if (clean.isBlank()) return 0L
            clean.toDoubleOrNull()?.let { sec ->
                return if (sec > 0.0) (sec * 1000.0).toLong() else 0L
            }
            val parts = clean.split(":").mapNotNull { it.trim().toDoubleOrNull() }
            return when (parts.size) {
                2 -> ((parts[0] * 60.0 + parts[1]) * 1000.0).toLong().coerceAtLeast(0L)
                3 -> ((parts[0] * 3600.0 + parts[1] * 60.0 + parts[2]) * 1000.0).toLong().coerceAtLeast(0L)
                else -> 0L
            }
        }
    }
}
