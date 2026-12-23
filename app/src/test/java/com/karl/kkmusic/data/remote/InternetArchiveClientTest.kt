package com.karl.kkmusic.data.remote

import com.karl.kkmusic.domain.model.Track
import com.karl.kkmusic.domain.model.TrackSourceType
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InternetArchiveClientTest {

    private val client = InternetArchiveClient(OkHttpClient())

    @Test
    fun parseLengthToMs_handlesSecondsAndColonFormats() {
        assertEquals(176_170L, InternetArchiveClient.parseLengthToMs("176.17"))
        assertEquals(245_000L, InternetArchiveClient.parseLengthToMs("245"))
        assertEquals(225_000L, InternetArchiveClient.parseLengthToMs("03:45"))
        assertEquals(3_730_000L, InternetArchiveClient.parseLengthToMs("1:02:10"))
        assertEquals(0L, InternetArchiveClient.parseLengthToMs(""))
    }

    @Test
    fun sanitizeMetadataTitle_dropsGarbledLatinMojibakeAndPreservesValidTitles() {
        assertEquals("望春风", InternetArchiveClient.sanitizeMetadataTitle("望春风"))
        assertEquals("Beethoven Sonata", InternetArchiveClient.sanitizeMetadataTitle("Beethoven Sonata"))
        // 含非 Latin-1 扩展字符的严重乱码直接丢弃以回退专辑名
        assertEquals("", InternetArchiveClient.sanitizeMetadataTitle("ŲuČâôÕ"))
    }

    @Test
    fun parseAlbumFiles_expandsMp3sAndEncodesDownloadUrls() {
        val album = InternetArchiveClient.ArchiveAlbumSummary(
            identifier = "teresa_17",
            title = "闽南语金曲集(1980)",
            creator = "经典金曲"
        )
        val filesJson = """
            {
              "result": [
                { "name": "01.mp3", "title": "ŲuČâôÕ", "length": "245" },
                { "name": "02 望春风.mp3", "title": "望春风", "length": "03:02" },
                { "name": "cover.jpg", "title": "", "length": "" }
              ]
            }
        """.trimIndent()

        val tracks = client.parseAlbumFiles(album, filesJson, maxTracks = 8)
        assertEquals(2, tracks.size)
        // 第一首乱码标签 + 纯数字文件名，应优雅回退到「专辑 · 第 1 首」
        assertEquals("闽南语金曲集(1980) · 第 1 首", tracks[0].title)
        assertEquals(245_000L, tracks[0].durationMs)
        assertEquals("https://archive.org/download/teresa_17/01.mp3", tracks[0].mediaUri)
        assertEquals("https://archive.org/services/img/teresa_17", tracks[0].artworkUri)

        // 第二首保留干净中文标题并编码空格/中文路径
        assertEquals("望春风", tracks[1].title)
        assertEquals(182_000L, tracks[1].durationMs)
        assertTrue(tracks[1].mediaUri.startsWith("https://archive.org/download/teresa_17/02%20"))
        assertEquals(TrackSourceType.OPEN_CATALOG, tracks[1].sourceType)
    }

    @Test
    fun rankSearchResults_prioritizesExactMatchesAndFiltersSingleCharNoise() {
        val tracks = listOf(
            Track(id = "n1", title = "七月の冒険", artist = "JP", album = "A", mediaUri = "https://a/1"),
            Track(id = "n2", title = "Heavenly Notes", artist = "EN", album = "B", mediaUri = "https://a/2"),
            Track(id = "hit1", title = "五月天 - 倔强 (Live)", artist = "五月天", album = "C", mediaUri = "https://a/3"),
            Track(id = "hit2", title = "温柔", artist = "五月天", album = "D", mediaUri = "https://a/4"),
            Track(id = "hit3", title = "知足", artist = "Cover", album = "五月天精选", mediaUri = "https://a/5")
        )
        val ranked = AudiusClient.rankSearchResults("五月天", tracks)
        assertEquals(listOf("hit1", "hit2", "hit3"), ranked.map { it.id })
    }
}
