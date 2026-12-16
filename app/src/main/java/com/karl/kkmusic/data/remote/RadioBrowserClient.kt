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
    val state: String = "",
    val language: String = "",
    val tags: String = "",
    val bitrate: Int = 0,
    val codec: String = "",
    val hls: Int = 0,
    val lastcheckok: Int = 1
)

/**
 * 100% 开源免费的全球网络收音机客户端（Radio Browser 社区公益 API + 实测可用闽南语/福建/台湾精选兜底，零广告）。
 */
class RadioBrowserClient(private val okHttpClient: OkHttpClient) {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private val apiMirrors = listOf(
        "https://de1.api.radio-browser.info",
        "https://fi1.api.radio-browser.info",
        "https://nl1.api.radio-browser.info"
    )

    suspend fun loadCuratedCategory(
        tag: String,
        favoriteUuids: Set<String> = emptySet()
    ): Result<List<RadioStationItem>> = withContext(Dispatchers.IO) {
        when (tag) {
            TAG_HOKKIEN_FEATURED -> {
                val curated = applyFavorites(CURATED_HOKKIEN, favoriteUuids)
                val remote = fetchList(
                    path = "/json/stations/bylanguage/hokkien?limit=45&order=clickcount&reverse=true&hidebroken=true",
                    favoriteUuids = favoriteUuids
                ).getOrDefault(emptyList())
                Result.success(mergeAndDeduplicate(curated, remote))
            }
            TAG_FUJIAN_FEATURED -> {
                val curated = applyFavorites(CURATED_FUJIAN, favoriteUuids)
                val remote = fetchList(
                    path = "/json/stations/search?state=Fujian&limit=55&order=clickcount&reverse=true&hidebroken=true",
                    favoriteUuids = favoriteUuids
                ).getOrDefault(emptyList())
                Result.success(mergeAndDeduplicate(curated, remote))
            }
            TAG_TAIWAN_FEATURED -> {
                val curated = applyFavorites(CURATED_TAIWAN, favoriteUuids)
                val remote = fetchList(
                    path = "/json/stations/bycountrycodeexact/TW?limit=60&order=clickcount&reverse=true&hidebroken=true",
                    favoriteUuids = favoriteUuids
                ).getOrDefault(emptyList())
                Result.success(mergeAndDeduplicate(curated, remote))
            }
            TAG_CHINA_FEATURED -> fetchChinaStations(favoriteUuids = favoriteUuids)
            else -> searchByTag(tag, favoriteUuids = favoriteUuids)
        }
    }

    suspend fun fetchChinaStations(
        limit: Int = 40,
        favoriteUuids: Set<String> = emptySet()
    ): Result<List<RadioStationItem>> = withContext(Dispatchers.IO) {
        fetchList(
            path = "/json/stations/bycountrycodeexact/CN?limit=$limit&order=clickcount&reverse=true&hidebroken=true",
            favoriteUuids = favoriteUuids
        ).map { mergeAndDeduplicate(emptyList(), it) }
    }

    suspend fun searchByTag(
        tag: String,
        limit: Int = 35,
        favoriteUuids: Set<String> = emptySet()
    ): Result<List<RadioStationItem>> = withContext(Dispatchers.IO) {
        val enc = URLEncoder.encode(tag.trim(), "UTF-8")
        fetchList(
            path = "/json/stations/bytag/$enc?limit=$limit&order=clickcount&reverse=true&hidebroken=true",
            favoriteUuids = favoriteUuids
        ).map { mergeAndDeduplicate(emptyList(), it) }
    }

    suspend fun searchByName(
        query: String,
        limit: Int = 40,
        favoriteUuids: Set<String> = emptySet()
    ): Result<List<RadioStationItem>> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        // 先匹配本地精选，再合并远端实时检索，保证闽南/福建/台湾简体或繁体都能秒出结果
        val localMatches = applyFavorites(
            (CURATED_HOKKIEN + CURATED_FUJIAN + CURATED_TAIWAN).filter { st ->
                st.name.contains(clean, ignoreCase = true) ||
                    st.country.contains(clean, ignoreCase = true) ||
                    st.tags.contains(clean, ignoreCase = true)
            },
            favoriteUuids
        )
        val enc = URLEncoder.encode(clean, "UTF-8")
        val remoteRes = fetchList(
            path = "/json/stations/byname/$enc?limit=$limit&order=clickcount&reverse=true&hidebroken=true",
            favoriteUuids = favoriteUuids
        )
        val remote = remoteRes.getOrDefault(emptyList())
        if (localMatches.isEmpty() && remoteRes.isFailure) {
            remoteRes
        } else {
            Result.success(mergeAndDeduplicate(localMatches, remote))
        }
    }

    private fun applyFavorites(
        list: List<RadioStationItem>,
        favoriteUuids: Set<String>
    ): List<RadioStationItem> = list.map { it.copy(isFavorite = it.uuid in favoriteUuids) }

    private fun fetchList(
        path: String,
        favoriteUuids: Set<String>
    ): Result<List<RadioStationItem>> {
        var lastErr: Throwable = IOException("无法连接电台服务器")
        for (mirror in apiMirrors) {
            try {
                val req = Request.Builder()
                    .url("$mirror$path")
                    .header("User-Agent", "KKMusic/1.2")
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
                        val rawStream = d.url_resolved.ifBlank { d.url }.trim()
                        val rawName = d.name.trim()
                        if (rawStream.isBlank() || rawName.isBlank() || d.lastcheckok == 0) return@mapNotNull null
                        if (isJunkStationName(rawName)) return@mapNotNull null
                        val stream = normalizeStreamUrl(rawStream)
                        val isHls = d.hls == 1 || stream.contains(".m3u8", ignoreCase = true)
                        val regionText = buildRegionLabel(d.country, d.state, d.language)
                        RadioStationItem(
                            uuid = d.stationuuid.ifBlank { stream.hashCode().toString() },
                            name = rawName,
                            streamUrl = stream,
                            faviconUrl = d.favicon.trim().takeIf { it.startsWith("http") },
                            country = regionText,
                            tags = d.tags.trim(),
                            bitrate = d.bitrate,
                            codec = d.codec.trim().uppercase(),
                            isHls = isHls,
                            isFavorite = d.stationuuid in favoriteUuids
                        )
                    }
                    return Result.success(items)
                }
            } catch (t: Throwable) {
                lastErr = t
            }
        }
        return Result.failure(lastErr)
    }

    private fun buildRegionLabel(country: String, state: String, language: String): String {
        val base = when {
            country.equals("China", ignoreCase = true) -> {
                if (state.contains("Fujian", ignoreCase = true)) "福建" else "中国"
            }
            country.startsWith("Taiwan", ignoreCase = true) -> {
                val city = when {
                    state.contains("Taipei", true) -> "台北"
                    state.contains("Taichung", true) -> "台中"
                    state.contains("Tainan", true) -> "台南"
                    state.contains("Kaohsiung", true) -> "高雄"
                    state.contains("Pingtung", true) -> "屏东"
                    state.contains("Hsinchu", true) -> "新竹"
                    state.contains("Yilan", true) -> "宜兰"
                    state.contains("Hualien", true) -> "花莲"
                    state.contains("Taitung", true) -> "台东"
                    else -> ""
                }
                if (city.isNotBlank()) "台湾$city" else "台湾"
            }
            else -> country.trim()
        }
        val hasHokkien = language.contains("hokkien", ignoreCase = true)
        return when {
            base.isNotBlank() && hasHokkien -> "$base · 闽南语"
            base.isNotBlank() -> base
            hasHokkien -> "闽南语"
            else -> ""
        }
    }

    companion object {
        const val TAG_HOKKIEN_FEATURED = "hokkien_featured"
        const val TAG_FUJIAN_FEATURED = "fujian_featured"
        const val TAG_TAIWAN_FEATURED = "taiwan_featured"
        const val TAG_CHINA_FEATURED = "cn_featured"

        val CURATED_TAGS = listOf(
            TAG_HOKKIEN_FEATURED to "闽南语",
            TAG_FUJIAN_FEATURED to "福建本地",
            TAG_TAIWAN_FEATURED to "台湾电台",
            TAG_CHINA_FEATURED to "国内综合",
            "chinese" to "全球华语",
            "lofi" to "Lo-Fi",
            "classical" to "古典",
            "jazz" to "爵士"
        )

        private val QINGTING_HTTPS_REGEX = Regex(
            """^https://lhttp(?:-hw)?\.(?:qtfm\.cn|qingting\.fm)(/.*)$""",
            RegexOption.IGNORE_CASE
        )

        private val DUP_NAME_SUFFIX_REGEX = Regex("""(?i)[\s（(]*(?:HLS|MP3|AAC|FM\s*\d+(?:\.\d+)?|AM\s*\d+)[\s）)]*""")

        /**
         * 修复 Radio Browser 中中国各地市台常见的蜻蜓 HTTPS 443 握手超时问题：
         * 实测 `https://lhttp*.qtfm.cn` / `https://lhttp.qingting.fm` 易超时，
         * 自动转为 `http://lhttp.qingting.fm` 即可稳定秒连。
         */
        fun normalizeStreamUrl(rawUrl: String): String {
            val trimmed = rawUrl.trim()
            val m = QINGTING_HTTPS_REGEX.matchEntire(trimmed) ?: return trimmed
            return "http://lhttp.qingting.fm${m.groupValues[1]}"
        }

        internal fun isJunkStationName(name: String): Boolean {
            val lower = name.trim().lowercase()
            return lower.startsWith("http://") ||
                lower.startsWith("https://") ||
                lower.contains("電台測試") ||
                lower.contains("电台测试") ||
                lower == "wild fm station"
        }

        internal fun canonicalStationKey(name: String): String {
            return DUP_NAME_SUFFIX_REGEX.replace(name.trim(), "")
                .replace("广播电视台", "广播")
                .replace("廣播電臺", "广播")
                .replace("廣播電台", "广播")
                .replace("電台", "电台")
                .replace("臺", "台")
                .replace("廣", "广")
                .replace("聲", "声")
                .replace("網", "网")
                .replace("寶", "宝")
                .replace("島", "岛")
                .replace("聯", "联")
                .replace("飛", "飞")
                .replace("揚", "扬")
                .replace("鄉", "乡")
                .replace("親", "亲")
                .replace("樂", "乐")
                .replace("聞", "闻")
                .replace("調", "调")
                .replace("頻", "频")
                .replace("華", "华")
                .replace("門", "门")
                .replace("東", "东")
                .replace("國", "国")
                .replace("領", "领")
                .replace("總", "总")
                .replace("經", "经")
                .replace("濟", "济")
                .replace("綜", "综")
                .replace("遊", "游")
                .replace("輕", "轻")
                .replace("鬆", "松")
                .replace("·", "")
                .replace("-", "")
                .replace(" ", "")
                .lowercase()
        }

        /**
         * 优先保留精选实测可用源，再合并远端拉取频道并按流地址与规范台名去重。
         */
        fun mergeAndDeduplicate(
            curated: List<RadioStationItem>,
            remote: List<RadioStationItem>
        ): List<RadioStationItem> {
            val result = mutableListOf<RadioStationItem>()
            val seenUrls = hashSetOf<String>()
            val seenNames = hashSetOf<String>()

            fun tryAdd(item: RadioStationItem) {
                val urlKey = item.streamUrl.substringBefore("?").trimEnd('/').lowercase()
                val nameKey = canonicalStationKey(item.name)
                if (urlKey in seenUrls) return
                if (nameKey.isNotBlank() && nameKey in seenNames) return
                seenUrls += urlKey
                if (nameKey.isNotBlank()) seenNames += nameKey
                result += item
            }

            curated.forEach(::tryAdd)
            remote.forEach(::tryAdd)
            return result
        }

        /** 实测可稳定直连的闽南语 / 台语代表频道 */
        val CURATED_HOKKIEN: List<RadioStationItem> = listOf(
            RadioStationItem(
                uuid = "curated_tw_baodao_985",
                name = "宝岛联播网 FM98.5",
                streamUrl = "http://125.227.87.206:8000/FM98.5",
                faviconUrl = null,
                country = "台湾 · 闽南语/华语",
                tags = "FM 98.5,台语经典,乡土娱乐",
                bitrate = 64,
                codec = "MP3",
                isHls = false
            ),
            RadioStationItem(
                uuid = "curated_cn_taihai",
                name = "台海之声",
                streamUrl = "https://satellitepull.cnr.cn/live/wxzhzs/playlist.m3u8?wsSession=c650605f64c6488d38b66982-174761774475052&wsIPSercert=270c8446fe14303f2433a2f164ccd9e5",
                faviconUrl = null,
                country = "海峡两岸 · 闽南/客/国",
                tags = "两岸综合,闽南语节目",
                bitrate = 0,
                codec = "AAC",
                isHls = true
            ),
            RadioStationItem(
                uuid = "curated_cn_shenzhou",
                name = "神州之声",
                streamUrl = "https://satellitepull.cnr.cn/live/wxszzs/playlist.m3u8?wsSession=d966c1f28016a758d88ba0c2-174761731342853&wsIPSercert=270c8446fe14303f2433a2f164ccd9e5",
                faviconUrl = null,
                country = "海峡两岸 · 闽南/客/国",
                tags = "方言文化,闽南语",
                bitrate = 0,
                codec = "AAC",
                isHls = true
            ),
            RadioStationItem(
                uuid = "curated_tw_bcc_xiangqin",
                name = "中广乡亲网",
                streamUrl = "https://n03.rcs.revma.com/p2e3rfg3qtzuv",
                faviconUrl = null,
                country = "台湾 · 闽南语",
                tags = "闽南语,乡土文化",
                bitrate = 0,
                codec = "AAC",
                isHls = false
            ),
            RadioStationItem(
                uuid = "curated_tw_feiyang_895",
                name = "飞扬调频 FM89.5",
                streamUrl = "https://n13.rcs.revma.com/e0tdah74hv8uv",
                faviconUrl = null,
                country = "台湾 · 国台语老歌",
                tags = "FM 89.5,经典老歌,闽南语",
                bitrate = 0,
                codec = "AAC",
                isHls = false
            ),
            RadioStationItem(
                uuid = "curated_tw_dajin",
                name = "泉州金门 · 大金广播电台",
                streamUrl = "http://61.220.75.207:8106/",
                faviconUrl = null,
                country = "金门/泉州 · 闽南语",
                tags = "闽南语音乐,两岸乡音",
                bitrate = 0,
                codec = "MP3",
                isHls = false
            ),
            RadioStationItem(
                uuid = "curated_tw_bcc_igo",
                name = "中广 I GO",
                streamUrl = "https://n03.rcs.revma.com/1qxn2vg3qtzuv",
                faviconUrl = null,
                country = "台湾 · 闽南语",
                tags = "闽南语,文化生活",
                bitrate = 0,
                codec = "AAC",
                isHls = false
            ),
            RadioStationItem(
                uuid = "curated_tw_xiagang_905",
                name = "下港之声 FM90.5",
                streamUrl = "http://59.120.255.155:8081/",
                faviconUrl = null,
                country = "台湾高雄 · 闽南语",
                tags = "FM 90.5,南部台语,谈话",
                bitrate = 0,
                codec = "MP3",
                isHls = false
            ),
            RadioStationItem(
                uuid = "curated_tw_pingdong_925",
                name = "屏东之声 FM92.5",
                streamUrl = "http://59.120.255.169:8081/",
                faviconUrl = null,
                country = "台湾屏东 · 闽南语",
                tags = "FM 92.5,台语节目",
                bitrate = 0,
                codec = "MP3",
                isHls = false
            ),
            RadioStationItem(
                uuid = "curated_tw_lingxiu",
                name = "领袖广播电台",
                streamUrl = "https://n14.rcs.revma.com/hpeqh9mkc6hvv",
                faviconUrl = null,
                country = "台湾台南 · 闽南语",
                tags = "台南台语,综合",
                bitrate = 0,
                codec = "AAC",
                isHls = false
            ),
            RadioStationItem(
                uuid = "curated_tw_jinsheng",
                name = "金声广播电台",
                streamUrl = "http://60.249.186.105:9000/;",
                faviconUrl = null,
                country = "台湾 · 闽南语",
                tags = "闽南语音乐,新闻",
                bitrate = 0,
                codec = "MP3",
                isHls = false
            ),
            RadioStationItem(
                uuid = "curated_fj_zuohai_901",
                name = "福州左海之声 FM90.1",
                streamUrl = "http://live.zohi.tv/audio/s10001-FM901/index.m3u8",
                faviconUrl = null,
                country = "福建福州 · 方言文化",
                tags = "FM 90.1,福建方言,文化",
                bitrate = 0,
                codec = "AAC",
                isHls = true
            )
        )

        /** 实测可稳定直连的福建全省及各地市广播 */
        val CURATED_FUJIAN: List<RadioStationItem> = listOf(
            RadioStationItem(
                uuid = "curated_fj_news_1036",
                name = "福建新闻综合广播 FM103.6",
                streamUrl = "http://lhttp.qingting.fm/live/1731/64k.mp3",
                faviconUrl = null,
                country = "福建省级",
                tags = "FM 103.6,新闻综合",
                bitrate = 64,
                codec = "MP3"
            ),
            RadioStationItem(
                uuid = "curated_fj_traffic_1007",
                name = "福建交通广播 FM100.7",
                streamUrl = "http://lhttp.qingting.fm/live/1733/64k.mp3",
                faviconUrl = null,
                country = "福建省级",
                tags = "FM 100.7,交通音乐",
                bitrate = 64,
                codec = "MP3"
            ),
            RadioStationItem(
                uuid = "curated_fj_econ_961",
                name = "福建经济广播 FM96.1",
                streamUrl = "http://lhttp.qingting.fm/live/1732/64k.mp3",
                faviconUrl = null,
                country = "福建省级",
                tags = "FM 96.1,经济生活",
                bitrate = 64,
                codec = "MP3"
            ),
            RadioStationItem(
                uuid = "curated_fj_city_987",
                name = "福建都市生活广播 FM98.7",
                streamUrl = "http://lhttp.qingting.fm/live/1736/64k.mp3",
                faviconUrl = null,
                country = "福建省级",
                tags = "FM 98.7,都市生活",
                bitrate = 64,
                codec = "MP3"
            ),
            RadioStationItem(
                uuid = "curated_fj_haixia",
                name = "福建海峡之声",
                streamUrl = "http://lhttp.qingting.fm/live/1744/64k.mp3",
                faviconUrl = null,
                country = "福建省级",
                tags = "海峡资讯,音乐",
                bitrate = 64,
                codec = "MP3"
            ),
            RadioStationItem(
                uuid = "curated_fj_xm_news",
                name = "厦门综合广播 FM99.6",
                streamUrl = "http://lhttp.qingting.fm/live/1737/64k.mp3",
                faviconUrl = null,
                country = "福建厦门",
                tags = "FM 99.6,新闻综合",
                bitrate = 64,
                codec = "MP3"
            ),
            RadioStationItem(
                uuid = "curated_fj_xm_music",
                name = "厦门音乐广播 FM90.9",
                streamUrl = "https://rscdn.ajmide.com/r_1275/nglive_1275.m3u8",
                faviconUrl = null,
                country = "福建厦门",
                tags = "FM 90.9,音乐",
                bitrate = 0,
                codec = "AAC",
                isHls = true
            ),
            RadioStationItem(
                uuid = "curated_fj_xm_traffic",
                name = "厦门交通旅游广播 FM107.0",
                streamUrl = "https://rscdn.ajmide.com/r_1152/nglive_1152.m3u8",
                faviconUrl = null,
                country = "福建厦门",
                tags = "FM 107.0,交通旅游",
                bitrate = 0,
                codec = "AAC",
                isHls = true
            ),
            RadioStationItem(
                uuid = "curated_fj_qz_news",
                name = "泉州新闻综合广播 FM88.9",
                streamUrl = "http://lhttp.qingting.fm/live/15318346/64k.mp3",
                faviconUrl = null,
                country = "福建泉州",
                tags = "FM 88.9,新闻综合",
                bitrate = 64,
                codec = "MP3"
            ),
            RadioStationItem(
                uuid = "curated_fj_qz_traffic",
                name = "泉州交通广播 FM90.4",
                streamUrl = "http://lhttp.qingting.fm/live/15318189/64k.mp3",
                faviconUrl = null,
                country = "福建泉州",
                tags = "FM 90.4,交通音乐",
                bitrate = 64,
                codec = "MP3"
            ),
            RadioStationItem(
                uuid = "curated_fj_jj_news",
                name = "晋江综合广播 FM91.4",
                streamUrl = "https://live.ijjnews.com/jjrd/sd/live.m3u8",
                faviconUrl = null,
                country = "福建晋江",
                tags = "FM 91.4,本地综合",
                bitrate = 0,
                codec = "AAC",
                isHls = true
            ),
            RadioStationItem(
                uuid = "curated_fj_ax_946",
                name = "安溪 FM94.6 茶频率",
                streamUrl = "http://lhttp.qingting.fm/live/5022135/64k.mp3",
                faviconUrl = null,
                country = "福建安溪",
                tags = "FM 94.6,茶乡音乐",
                bitrate = 64,
                codec = "MP3"
            ),
            RadioStationItem(
                uuid = "curated_fj_na_news",
                name = "南安综合广播 FM103.9",
                streamUrl = "http://lhttp.qingting.fm/live/5021731/64k.mp3",
                faviconUrl = null,
                country = "福建南安",
                tags = "FM 103.9,本地广播",
                bitrate = 64,
                codec = "MP3"
            ),
            RadioStationItem(
                uuid = "curated_fj_zz_news",
                name = "漳州综合广播 FM92.7",
                streamUrl = "http://lhttp.qingting.fm/live/1742/64k.mp3",
                faviconUrl = null,
                country = "福建漳州",
                tags = "FM 92.7,新闻综合",
                bitrate = 64,
                codec = "MP3"
            ),
            RadioStationItem(
                uuid = "curated_fj_zz_traffic",
                name = "漳州交通广播 FM102.3",
                streamUrl = "http://lhttp.qingting.fm/live/1743/64k.mp3",
                faviconUrl = null,
                country = "福建漳州",
                tags = "FM 102.3,交通音乐",
                bitrate = 64,
                codec = "MP3"
            ),
            RadioStationItem(
                uuid = "curated_fj_fz_news",
                name = "福州新闻广播 FM94.4",
                streamUrl = "http://lhttp.qingting.fm/live/5025/64k.mp3",
                faviconUrl = null,
                country = "福建福州",
                tags = "FM 94.4,新闻广播",
                bitrate = 64,
                codec = "MP3"
            ),
            RadioStationItem(
                uuid = "curated_fj_fz_music",
                name = "福州音乐广播 FM89.3",
                streamUrl = "http://live.zohi.tv/audio/s10001-FM893/index.m3u8",
                faviconUrl = null,
                country = "福建福州",
                tags = "FM 89.3,音乐",
                bitrate = 0,
                codec = "AAC",
                isHls = true
            ),
            RadioStationItem(
                uuid = "curated_fj_fz_traffic",
                name = "福州交通之声 FM87.6",
                streamUrl = "http://lhttp.qingting.fm/live/5026/64k.mp3",
                faviconUrl = null,
                country = "福建福州",
                tags = "FM 87.6,交通广播",
                bitrate = 64,
                codec = "MP3"
            ),
            RadioStationItem(
                uuid = "curated_fj_zuohai_901",
                name = "福州左海之声 FM90.1",
                streamUrl = "http://live.zohi.tv/audio/s10001-FM901/index.m3u8",
                faviconUrl = null,
                country = "福建福州",
                tags = "FM 90.1,方言文化",
                bitrate = 0,
                codec = "AAC",
                isHls = true
            ),
            RadioStationItem(
                uuid = "curated_fj_sm_news",
                name = "三明综合广播",
                streamUrl = "http://lhttp.qingting.fm/live/5022100/64k.mp3",
                faviconUrl = null,
                country = "福建三明",
                tags = "新闻综合",
                bitrate = 64,
                codec = "MP3"
            ),
            RadioStationItem(
                uuid = "curated_fj_ly_news",
                name = "龙岩综合广播",
                streamUrl = "http://lhttp.qingting.fm/live/20709/64k.mp3",
                faviconUrl = null,
                country = "福建龙岩",
                tags = "新闻资讯",
                bitrate = 64,
                codec = "MP3"
            )
        )

        /** 实测可稳定直连的台湾热门频道 */
        val CURATED_TAIWAN: List<RadioStationItem> = listOf(
            RadioStationItem(
                uuid = "curated_tw_bcc_pop",
                name = "中广流行网 FM103.3",
                streamUrl = "https://n03.rcs.revma.com/aw9uqyxy2tzuv",
                faviconUrl = null,
                country = "台湾台北",
                tags = "FM 103.3,流行音乐,招牌节目",
                bitrate = 0,
                codec = "AAC"
            ),
            RadioStationItem(
                uuid = "curated_tw_bcc_music",
                name = "中广音乐网 iRadio",
                streamUrl = "https://n03.rcs.revma.com/ndk05tyy2tzuv",
                faviconUrl = null,
                country = "台湾台北",
                tags = "FM 96.3,华语金曲",
                bitrate = 0,
                codec = "AAC"
            ),
            RadioStationItem(
                uuid = "curated_tw_ufo_921",
                name = "飞碟联播网 FM92.1",
                streamUrl = "https://n10.rcs.revma.com/em90w4aeewzuv",
                faviconUrl = null,
                country = "台湾台北",
                tags = "FM 92.1,娱乐谈话,音乐",
                bitrate = 0,
                codec = "AAC"
            ),
            RadioStationItem(
                uuid = "curated_tw_baodao_985",
                name = "宝岛联播网 FM98.5",
                streamUrl = "http://125.227.87.206:8000/FM98.5",
                faviconUrl = null,
                country = "台湾 · 闽南语/华语",
                tags = "FM 98.5,台语经典",
                bitrate = 64,
                codec = "MP3"
            ),
            RadioStationItem(
                uuid = "curated_tw_feiyang_895",
                name = "飞扬调频 FM89.5",
                streamUrl = "https://n13.rcs.revma.com/e0tdah74hv8uv",
                faviconUrl = null,
                country = "台湾 · 国台语老歌",
                tags = "FM 89.5,经典老歌",
                bitrate = 0,
                codec = "AAC"
            ),
            RadioStationItem(
                uuid = "curated_tw_bcc_news",
                name = "中广新闻网",
                streamUrl = "https://n03.rcs.revma.com/78fm9wyy2tzuv",
                faviconUrl = null,
                country = "台湾台北",
                tags = "实时新闻,财经",
                bitrate = 0,
                codec = "AAC"
            ),
            RadioStationItem(
                uuid = "curated_tw_bcc_xiangqin",
                name = "中广乡亲网",
                streamUrl = "https://n03.rcs.revma.com/p2e3rfg3qtzuv",
                faviconUrl = null,
                country = "台湾 · 闽南语",
                tags = "闽南语,乡土文化",
                bitrate = 0,
                codec = "AAC"
            ),
            RadioStationItem(
                uuid = "curated_tw_best_989",
                name = "好事联播网 FM98.9",
                streamUrl = "http://202.39.43.67:1935/live/RA000013/chunklist.m3u8",
                faviconUrl = null,
                country = "台湾台北",
                tags = "FM 98.9,流行金曲",
                bitrate = 0,
                codec = "AAC",
                isHls = true
            ),
            RadioStationItem(
                uuid = "curated_tw_kaohsiung_983",
                name = "高雄港都电台 FM98.3",
                streamUrl = "https://n10.rcs.revma.com/q2m07dc59duvv",
                faviconUrl = null,
                country = "台湾高雄",
                tags = "FM 98.3,南部流行音乐",
                bitrate = 0,
                codec = "AAC"
            ),
            RadioStationItem(
                uuid = "curated_tw_csbc_1041",
                name = "正声广播电台 FM104.1",
                streamUrl = "https://flv.ccdntech.com/live/_definst_/mp4:vod117_Live/live1/playlist.m3u8",
                faviconUrl = null,
                country = "台湾台北",
                tags = "FM 104.1,综合音乐",
                bitrate = 0,
                codec = "AAC",
                isHls = true
            ),
            RadioStationItem(
                uuid = "curated_tw_pbs_1049",
                name = "警察广播电台 · 全国网 FM104.9",
                streamUrl = "https://stream.pbs.gov.tw/live/PBS/playlist.m3u8",
                faviconUrl = null,
                country = "台湾全岛",
                tags = "FM 104.9,交通路况,经典音乐",
                bitrate = 0,
                codec = "AAC",
                isHls = true
            ),
            RadioStationItem(
                uuid = "curated_tw_xiagang_905",
                name = "下港之声 FM90.5",
                streamUrl = "http://59.120.255.155:8081/",
                faviconUrl = null,
                country = "台湾高雄 · 闽南语",
                tags = "FM 90.5,南部台语",
                bitrate = 0,
                codec = "MP3"
            ),
            RadioStationItem(
                uuid = "curated_tw_dajin",
                name = "泉州金门 · 大金广播电台",
                streamUrl = "http://61.220.75.207:8106/",
                faviconUrl = null,
                country = "金门/泉州 · 闽南语",
                tags = "闽南语音乐",
                bitrate = 0,
                codec = "MP3"
            )
        )
    }
}
