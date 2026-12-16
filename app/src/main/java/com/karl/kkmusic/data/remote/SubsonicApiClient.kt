package com.karl.kkmusic.data.remote

import com.karl.kkmusic.domain.model.CloudServerConfig
import com.karl.kkmusic.domain.model.Track
import com.karl.kkmusic.domain.model.TrackSourceType
import com.karl.kkmusic.domain.parser.SubsonicAuthHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

/**
 * OpenSubsonic / Navidrome 原生 API 客户端（支持连接验证、曲库拉取、搜索、无损流直出与歌词获取）。
 */
class SubsonicApiClient(private val okHttpClient: OkHttpClient) {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    suspend fun ping(server: CloudServerConfig): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val url = SubsonicAuthHelper.buildEndpointUrl(
                baseUrl = server.baseUrl,
                endpoint = "ping.view",
                username = server.username,
                password = server.password
            )
            val root = executeJson(url)
            val version = root["version"]?.jsonPrimitive?.content.orEmpty()
            val type = root["type"]?.jsonPrimitive?.content ?: "Subsonic"
            "连接成功（$type API $version）"
        }
    }

    suspend fun fetchLibrarySongs(
        server: CloudServerConfig,
        size: Int = 100,
        favoriteIds: Set<String> = emptySet()
    ): Result<List<Track>> = withContext(Dispatchers.IO) {
        runCatching {
            // 优先尝试 search3 空查询（Navidrome 支持按最新/全量返回），若为空则回退 getRandomSongs
            val searchUrl = SubsonicAuthHelper.buildEndpointUrl(
                baseUrl = server.baseUrl,
                endpoint = "search3.view",
                username = server.username,
                password = server.password,
                extraParams = mapOf(
                    "query" to "",
                    "songCount" to size.toString(),
                    "albumCount" to "0",
                    "artistCount" to "0"
                )
            )
            val searchSongs = runCatching {
                val resp = executeJson(searchUrl)
                resp["searchResult3"]?.jsonObject?.get("song")?.jsonArray
            }.getOrNull()

            val songArray = if (searchSongs != null && searchSongs.isNotEmpty()) {
                searchSongs
            } else {
                val randUrl = SubsonicAuthHelper.buildEndpointUrl(
                    baseUrl = server.baseUrl,
                    endpoint = "getRandomSongs.view",
                    username = server.username,
                    password = server.password,
                    extraParams = mapOf("size" to size.toString())
                )
                val resp = executeJson(randUrl)
                resp["randomSongs"]?.jsonObject?.get("song")?.jsonArray ?: JsonArray(emptyList())
            }

            parseSongs(server, songArray, favoriteIds)
        }
    }

    suspend fun searchSongs(
        server: CloudServerConfig,
        query: String,
        favoriteIds: Set<String> = emptySet()
    ): Result<List<Track>> = withContext(Dispatchers.IO) {
        runCatching {
            val url = SubsonicAuthHelper.buildEndpointUrl(
                baseUrl = server.baseUrl,
                endpoint = "search3.view",
                username = server.username,
                password = server.password,
                extraParams = mapOf(
                    "query" to query,
                    "songCount" to "60",
                    "albumCount" to "0",
                    "artistCount" to "0"
                )
            )
            val resp = executeJson(url)
            val arr = resp["searchResult3"]?.jsonObject?.get("song")?.jsonArray ?: JsonArray(emptyList())
            parseSongs(server, arr, favoriteIds)
        }
    }

    suspend fun fetchLyrics(
        server: CloudServerConfig,
        songId: String,
        artist: String,
        title: String
    ): String? = withContext(Dispatchers.IO) {
        // 1. 尝试 OpenSubsonic getLyricsBySongId
        runCatching {
            val url = SubsonicAuthHelper.buildEndpointUrl(
                baseUrl = server.baseUrl,
                endpoint = "getLyricsBySongId.view",
                username = server.username,
                password = server.password,
                extraParams = mapOf("id" to songId)
            )
            val resp = executeJson(url)
            val list = resp["lyricsList"]?.jsonObject?.get("structuredLyrics")?.jsonArray
            val first = list?.firstOrNull()?.jsonObject
            val lines = first?.get("line")?.jsonArray
            if (lines != null && lines.isNotEmpty()) {
                val sb = StringBuilder()
                for (item in lines) {
                    val obj = item.jsonObject
                    val startMs = obj["start"]?.jsonPrimitive?.content?.toLongOrNull()
                    val value = obj["value"]?.jsonPrimitive?.content.orEmpty()
                    if (startMs != null) {
                        val m = startMs / 60_000L
                        val s = (startMs % 60_000L) / 1000L
                        val ms = startMs % 1000L
                        sb.append("[%02d:%02d.%03d]%s\n".format(m, s, ms, value))
                    } else {
                        sb.append(value).append('\n')
                    }
                }
                val text = sb.toString().trim()
                if (text.isNotBlank()) return@withContext text
            }
        }

        // 2. 回退经典 getLyrics.view
        runCatching {
            val url = SubsonicAuthHelper.buildEndpointUrl(
                baseUrl = server.baseUrl,
                endpoint = "getLyrics.view",
                username = server.username,
                password = server.password,
                extraParams = mapOf("artist" to artist, "title" to title)
            )
            val resp = executeJson(url)
            resp["lyrics"]?.jsonObject?.get("value")?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    private fun parseSongs(
        server: CloudServerConfig,
        songArray: JsonArray,
        favoriteIds: Set<String>
    ): List<Track> {
        return songArray.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val songId = obj["id"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val title = obj["title"]?.jsonPrimitive?.content ?: "未知曲目"
            val artist = obj["artist"]?.jsonPrimitive?.content ?: "未知歌手"
            val album = obj["album"]?.jsonPrimitive?.content ?: "未知专辑"
            val albumId = obj["albumId"]?.jsonPrimitive?.content.orEmpty()
            val durationSec = obj["duration"]?.jsonPrimitive?.intOrNull ?: 0
            val suffix = obj["suffix"]?.jsonPrimitive?.content.orEmpty().uppercase()
            val bitRate = obj["bitRate"]?.jsonPrimitive?.intOrNull ?: 0
            val samplingRate = obj["samplingRate"]?.jsonPrimitive?.intOrNull ?: 0
            val bitDepth = obj["bitDepth"]?.jsonPrimitive?.intOrNull ?: 0
            val contentType = obj["contentType"]?.jsonPrimitive?.content.orEmpty()
            val coverArtId = obj["coverArt"]?.jsonPrimitive?.content

            val streamUrl = SubsonicAuthHelper.buildEndpointUrl(
                baseUrl = server.baseUrl,
                endpoint = "stream.view",
                username = server.username,
                password = server.password,
                extraParams = mapOf("id" to songId, "format" to "raw")
            )
            val coverUrl = coverArtId?.takeIf { it.isNotBlank() }?.let { cid ->
                SubsonicAuthHelper.buildEndpointUrl(
                    baseUrl = server.baseUrl,
                    endpoint = "getCoverArt.view",
                    username = server.username,
                    password = server.password,
                    extraParams = mapOf("id" to cid, "size" to "512")
                )
            }

            val id = "subsonic:${server.id}:$songId"
            Track(
                id = id,
                title = title,
                artist = artist,
                album = album,
                albumId = albumId,
                durationMs = durationSec * 1000L,
                mediaUri = streamUrl,
                artworkUri = coverUrl,
                sourceType = TrackSourceType.SUBSONIC,
                mimeType = contentType,
                bitrateKbps = bitRate,
                sampleRateHz = samplingRate,
                bitDepth = bitDepth,
                formatLabel = if (suffix.isNotBlank() && samplingRate <= 0) {
                    if (bitRate > 0 && suffix != "FLAC") "$suffix · ${bitRate}k" else suffix
                } else "",
                serverId = server.id,
                remoteItemId = songId,
                isFavorite = id in favoriteIds
            )
        }
    }

    private fun executeJson(url: String): JsonObject {
        val req = Request.Builder().url(url).get().build()
        okHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("服务器返回 HTTP ${resp.code}")
            val body = resp.body?.string().orEmpty()
            val parsed = json.parseToJsonElement(body).jsonObject
            val subResp = parsed["subsonic-response"]?.jsonObject
                ?: throw IOException("响应不是标准的 OpenSubsonic 格式")
            val status = subResp["status"]?.jsonPrimitive?.content
            if (status != "ok") {
                val errMsg = subResp["error"]?.jsonObject?.get("message")?.jsonPrimitive?.content
                    ?: "认证失败或服务端错误"
                throw IOException(errMsg)
            }
            return subResp
        }
    }
}
