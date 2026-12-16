package com.karl.kkmusic.data.lyric

import com.karl.kkmusic.data.local.MusicDao
import com.karl.kkmusic.data.remote.SubsonicApiClient
import com.karl.kkmusic.domain.lyric.LrcParser
import com.karl.kkmusic.domain.model.LyricDocument
import com.karl.kkmusic.domain.model.Track
import com.karl.kkmusic.domain.model.TrackSourceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.charset.Charset

/**
 * 歌词解析仓库：
 * 1. 本地音轨优先读取同目录同名 .lrc 文件（智能兼容 UTF-8 与 GBK 中文编码）；
 * 2. OpenSubsonic / Navidrome 音轨自动调用服务端歌词接口；
 * 3. 电台/播客直接返回空歌词（展示简介或波形氛围）。
 */
class LyricRepository(
    private val dao: MusicDao,
    private val subsonicClient: SubsonicApiClient
) {

    suspend fun loadLyrics(track: Track): LyricDocument = withContext(Dispatchers.IO) {
        when (track.sourceType) {
            TrackSourceType.LOCAL -> {
                val raw = readSiblingLrcFile(track.localFilePath)
                LrcParser.parse(raw)
            }
            TrackSourceType.SUBSONIC -> {
                val server = dao.getCloudServerById(track.serverId)?.toDomain() ?: return@withContext LyricDocument.EMPTY
                val raw = subsonicClient.fetchLyrics(
                    server = server,
                    songId = track.remoteItemId,
                    artist = track.artist,
                    title = track.title
                )
                LrcParser.parse(raw)
            }
            else -> LyricDocument.EMPTY
        }
    }

    private fun readSiblingLrcFile(audioFilePath: String?): String? {
        if (audioFilePath.isNullOrBlank()) return null
        val audioFile = File(audioFilePath)
        val parent = audioFile.parentFile ?: return null
        val baseName = audioFile.nameWithoutExtension
        val candidates = listOf(
            File(parent, "$baseName.lrc"),
            File(parent, "$baseName.LRC"),
            File(parent, "$baseName.txt")
        )
        val lrcFile = candidates.firstOrNull { it.exists() && it.isFile && it.canRead() } ?: return null
        val bytes = runCatching { lrcFile.readBytes() }.getOrNull() ?: return null
        if (bytes.isEmpty()) return null

        // 智能判定 UTF-8 vs GBK（大量国内收藏的旧 .lrc 为 GBK/GB18030）
        return decodeSmartText(bytes)
    }

    private fun decodeSmartText(bytes: ByteArray): String {
        val utf8 = String(bytes, Charsets.UTF_8)
        if (!utf8.contains('\uFFFD')) return utf8.removePrefix("\uFEFF")
        return runCatching {
            String(bytes, Charset.forName("GB18030"))
        }.getOrDefault(utf8)
    }
}
