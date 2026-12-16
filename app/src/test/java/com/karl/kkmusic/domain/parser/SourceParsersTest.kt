package com.karl.kkmusic.domain.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SourceParsersTest {

    @Test
    fun subsonicAuthGeneratesDeterministicMd5Token() {
        // 标准 Subsonic 示例：md5("sesame" + "c19b2d") = 26719a1196d2a940705a59634eb18eab
        val url = SubsonicAuthHelper.buildEndpointUrl(
            baseUrl = "http://192.168.1.10:4533/",
            endpoint = "ping",
            username = "karl",
            password = "sesame",
            extraParams = mapOf("id" to "song-1"),
            saltOverride = "c19b2d"
        )
        assertTrue(url.startsWith("http://192.168.1.10:4533/rest/ping?"))
        assertTrue(url.contains("u=karl"))
        assertTrue(url.contains("s=c19b2d"))
        assertTrue(url.contains("t=26719a1196d2a940705a59634eb18eab"))
        assertTrue(url.contains("v=1.16.1"))
        assertTrue(url.contains("c=KKMusic"))
        assertTrue(url.contains("id=song-1"))
    }

    @Test
    fun webDavParserExtractsDirectoriesAndAudioTracks() {
        val xml = """
            <?xml version="1.0" encoding="utf-8"?>
            <D:multistatus xmlns:D="DAV:">
              <D:response>
                <D:href>/dav/Music/</D:href>
                <D:propstat><D:prop><D:resourcetype><D:collection/></D:resourcetype></D:prop></D:propstat>
              </D:response>
              <D:response>
                <D:href>/dav/Music/Jazz/</D:href>
                <D:propstat><D:prop>
                  <D:displayname>Jazz</D:displayname>
                  <D:resourcetype><D:collection/></D:resourcetype>
                </D:prop></D:propstat>
              </D:response>
              <D:response>
                <D:href>/dav/Music/01.%20Bill%20Evans%20-%20Waltz%20for%20Debby.flac</D:href>
                <D:propstat><D:prop>
                  <D:getcontentlength>34567890</D:getcontentlength>
                  <D:getcontenttype>audio/flac</D:getcontenttype>
                </D:prop></D:propstat>
              </D:response>
              <D:response>
                <D:href>/dav/Music/cover.jpg</D:href>
                <D:propstat><D:prop><D:getcontenttype>image/jpeg</D:getcontenttype></D:prop></D:propstat>
              </D:response>
            </D:multistatus>
        """.trimIndent()

        val entries = WebDavXmlParser.parsePropfindXml(xml, "http://192.168.1.10:5244/dav/Music/")
        assertEquals(3, entries.size)
        // 目录排在最前面
        assertTrue(entries[0].isDirectory)
        assertEquals("Jazz", entries[0].name)
        assertEquals("http://192.168.1.10:5244/dav/Music/Jazz/", entries[0].resolvedUrl)

        val flac = entries.first { it.name.endsWith(".flac") }
        assertTrue(WebDavXmlParser.isSupportedAudioFile(flac.name))
        assertFalse(WebDavXmlParser.isSupportedAudioFile("cover.jpg"))
        val (artist, title) = WebDavXmlParser.parseArtistAndTitleFromFileName(flac.name)
        assertEquals("Bill Evans", artist)
        assertEquals("Waltz for Debby", title)
    }

    @Test
    fun podcastRssParserParsesFeedAndEpisodesAndDurations() {
        val rss = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0" xmlns:itunes="http://www.itunes.com/dtds/podcast-1.0.dtd">
              <channel>
                <title>开源面对面</title>
                <description><![CDATA[<p>纯粹的<b>中文技术</b>播客</p>]]></description>
                <itunes:author>开源社区</itunes:author>
                <itunes:image href="https://example.com/cover.jpg"/>
                <item>
                  <title>EP01 音频引擎设计</title>
                  <guid>ep-01</guid>
                  <pubDate>Mon, 15 Dec 2025 10:00:00 GMT</pubDate>
                  <itunes:duration>01:05:30</itunes:duration>
                  <enclosure url="https://example.com/ep01.mp3" type="audio/mpeg" length="123456"/>
                </item>
                <item>
                  <title>EP02 极简美学</title>
                  <guid>ep-02</guid>
                  <itunes:duration>42:10</itunes:duration>
                  <enclosure url="https://example.com/ep02.m4a" type="audio/mp4" length="98765"/>
                </item>
              </channel>
            </rss>
        """.trimIndent()

        val parsed = PodcastRssParser.parse(rss, "https://example.com/rss")
        assertEquals("开源面对面", parsed.feed.title)
        assertEquals("开源社区", parsed.feed.author)
        assertEquals("https://example.com/cover.jpg", parsed.feed.artworkUrl)
        assertEquals("纯粹的 中文技术 播客", parsed.feed.description)
        assertEquals(2, parsed.episodes.size)
        assertEquals(3_930_000L, parsed.episodes[0].durationMs)
        assertEquals(2_530_000L, parsed.episodes[1].durationMs)
        assertEquals(125_000L, PodcastRssParser.parseDurationMs("125"))
    }
}
