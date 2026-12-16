package com.karl.kkmusic.data.remote

import com.karl.kkmusic.domain.model.RadioStationItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RadioBrowserClientTest {

    @Test
    fun normalizeStreamUrl_downgradesHangingQingtingHttpsToHttp() {
        assertEquals(
            "http://lhttp.qingting.fm/live/1731/64k.mp3",
            RadioBrowserClient.normalizeStreamUrl("https://lhttp.qtfm.cn/live/1731/64k.mp3")
        )
        assertEquals(
            "http://lhttp.qingting.fm/live/1744/64k.mp3",
            RadioBrowserClient.normalizeStreamUrl("https://lhttp-hw.qtfm.cn/live/1744/64k.mp3")
        )
        assertEquals(
            "http://lhttp.qingting.fm/live/5022360/64k.mp3",
            RadioBrowserClient.normalizeStreamUrl("https://lhttp.qingting.fm/live/5022360/64k.mp3")
        )
        // 非蜻蜓域名保持 HTTPS 不变
        assertEquals(
            "https://n03.rcs.revma.com/aw9uqyxy2tzuv",
            RadioBrowserClient.normalizeStreamUrl("https://n03.rcs.revma.com/aw9uqyxy2tzuv")
        )
    }

    @Test
    fun frequencyLabel_extractsFmAmAndFallbackCleanly() {
        val baodao = RadioBrowserClient.CURATED_HOKKIEN.first { it.uuid == "curated_tw_baodao_985" }
        assertEquals("FM 98.5", baodao.frequencyLabel())

        val anxi = RadioStationItem(
            uuid = "anxi",
            name = "安溪FM946茶频率",
            streamUrl = "http://lhttp.qingting.fm/live/5022135/64k.mp3",
            faviconUrl = null,
            country = "福建安溪",
            tags = "",
            bitrate = 64,
            codec = "MP3"
        )
        assertEquals("FM 94.6", anxi.frequencyLabel())

        val amStation = RadioStationItem(
            uuid = "am",
            name = "華聲2台 AM1224",
            streamUrl = "http://43.254.16.40:8000/TP.AM1224",
            faviconUrl = null,
            country = "台湾",
            tags = "",
            bitrate = 64,
            codec = "MP3"
        )
        assertEquals("AM 1224", amStation.frequencyLabel())

        val hlsOnly = RadioStationItem(
            uuid = "th",
            name = "台海之声",
            streamUrl = "https://example.com/live/playlist.m3u8",
            faviconUrl = null,
            country = "海峡两岸",
            tags = "综合广播",
            bitrate = 0,
            codec = "AAC",
            isHls = true
        )
        assertEquals("NET · HLS", hlsOnly.frequencyLabel())
    }

    @Test
    fun mergeAndDeduplicate_prefersCuratedAndDropsDuplicateNameAndUrlVariants() {
        val curated = listOf(
            RadioStationItem(
                uuid = "curated_fj_traffic_1007",
                name = "福建交通广播 FM100.7",
                streamUrl = "http://lhttp.qingting.fm/live/1733/64k.mp3",
                faviconUrl = null,
                country = "福建省级",
                tags = "FM 100.7",
                bitrate = 64,
                codec = "MP3"
            )
        )
        val remote = listOf(
            RadioStationItem(
                uuid = "remote_dup_hls",
                name = "福建交通广播（HLS）",
                streamUrl = "https://ls-hw.qtfm.cn/live/1733/64k.m3u8?format=aac",
                faviconUrl = null,
                country = "福建",
                tags = "100.7",
                bitrate = 0,
                codec = "AAC",
                isHls = true
            ),
            RadioStationItem(
                uuid = "remote_unique",
                name = "宁德综合广播",
                streamUrl = "https://live.0593tv.cn/live/grhg5jjxnev6.m3u8",
                faviconUrl = null,
                country = "福建",
                tags = "full service",
                bitrate = 0,
                codec = "AAC",
                isHls = true
            )
        )
        val merged = RadioBrowserClient.mergeAndDeduplicate(curated, remote)
        assertEquals(2, merged.size)
        assertEquals("curated_fj_traffic_1007", merged[0].uuid)
        assertEquals("remote_unique", merged[1].uuid)
    }

    @Test
    fun curatedCollections_areNonEmptyValidAndUniqueWithinEachBand() {
        listOf(
            RadioBrowserClient.CURATED_HOKKIEN,
            RadioBrowserClient.CURATED_FUJIAN,
            RadioBrowserClient.CURATED_TAIWAN
        ).forEach { band ->
            assertTrue(band.size >= 10)
            assertEquals(band.size, band.map { it.uuid }.distinct().size)
            band.forEach { st ->
                assertTrue("Invalid URL: ${st.streamUrl}", st.streamUrl.startsWith("http://") || st.streamUrl.startsWith("https://"))
                assertFalse("Should not contain hanging qtfm HTTPS: ${st.streamUrl}", st.streamUrl.startsWith("https://lhttp"))
            }
        }
    }
}
