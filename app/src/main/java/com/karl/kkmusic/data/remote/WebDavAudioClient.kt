package com.karl.kkmusic.data.remote

import com.karl.kkmusic.domain.model.CloudServerConfig
import com.karl.kkmusic.domain.model.Track
import com.karl.kkmusic.domain.model.TrackSourceType
import com.karl.kkmusic.domain.parser.WebDavEntry
import com.karl.kkmusic.domain.parser.WebDavXmlParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

data class WebDavListing(
    val currentUrl: String,
    val folders: List<WebDavEntry>,
    val tracks: List<Track>
)

/**
 * 轻量 WebDAV 音频目录客户端（支持群晖、飞牛 fnOS、Alist、Nextcloud、坚果云等）。
 */
class WebDavAudioClient(private val okHttpClient: OkHttpClient) {

    private val propfindBodyXml = """
        <?xml version="1.0" encoding="utf-8"?>
        <D:propfind xmlns:D="DAV:">
          <D:prop>
            <D:displayname/>
            <D:resourcetype/>
            <D:getcontentlength/>
            <D:getcontenttype/>
          </D:prop>
        </D:propfind>
    """.trimIndent()

    fun buildAuthHeader(server: CloudServerConfig): String? {
        if (server.username.isBlank() && server.password.isBlank()) return null
        return Credentials.basic(server.username, server.password)
    }

    fun buildRootUrl(server: CloudServerConfig): String {
        val base = server.baseUrl.trim().trimEnd('/')
        val sub = server.subPath.trim()
        val cleanSub = if (sub.isBlank() || sub == "/") "" else "/" + sub.trim('/')
        return "$base$cleanSub/"
    }

    suspend fun listDirectory(
        server: CloudServerConfig,
        directoryUrl: String = buildRootUrl(server),
        favoriteIds: Set<String> = emptySet()
    ): Result<WebDavListing> = withContext(Dispatchers.IO) {
        runCatching {
            val auth = buildAuthHeader(server)
            val normalizedUrl = if (directoryUrl.endsWith("/")) directoryUrl else "$directoryUrl/"
            val reqBuilder = Request.Builder()
                .url(normalizedUrl)
                .method(
                    "PROPFIND",
                    propfindBodyXml.toRequestBody("application/xml; charset=utf-8".toMediaType())
                )
                .header("Depth", "1")
            if (auth != null) {
                reqBuilder.header("Authorization", auth)
            }

            okHttpClient.newCall(reqBuilder.build()).execute().use { resp ->
                if (resp.code != 207 && !resp.isSuccessful) {
                    throw IOException("WebDAV 返回 HTTP ${resp.code}")
                }
                val xml = resp.body?.string().orEmpty()
                val entries = WebDavXmlParser.parsePropfindXml(xml, normalizedUrl)
                val folders = entries.filter { it.isDirectory }
                val tracks = entries
                    .filter { !it.isDirectory && WebDavXmlParser.isSupportedAudioFile(it.name) }
                    .map { entry ->
                        val (artist, title) = WebDavXmlParser.parseArtistAndTitleFromFileName(entry.name)
                        val ext = entry.name.substringAfterLast('.', "").uppercase()
                        val trackId = "webdav:${server.id}:${entry.resolvedUrl.hashCode()}"
                        Track(
                            id = trackId,
                            title = title,
                            artist = artist,
                            album = server.name,
                            durationMs = 0L,
                            mediaUri = entry.resolvedUrl,
                            artworkUri = null,
                            sourceType = TrackSourceType.WEBDAV,
                            folderPath = normalizedUrl,
                            mimeType = entry.contentType,
                            formatLabel = ext.ifBlank { "WebDAV" },
                            authHeader = auth,
                            serverId = server.id,
                            remoteItemId = entry.resolvedUrl,
                            isFavorite = trackId in favoriteIds
                        )
                    }
                WebDavListing(
                    currentUrl = normalizedUrl,
                    folders = folders,
                    tracks = tracks
                )
            }
        }
    }

    suspend fun testConnection(server: CloudServerConfig): Result<String> {
        return listDirectory(server).map { listing ->
            "连接成功（发现 ${listing.folders.size} 个目录、${listing.tracks.size} 首音频）"
        }
    }
}
