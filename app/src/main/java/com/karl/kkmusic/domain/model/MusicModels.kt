package com.karl.kkmusic.domain.model

import androidx.compose.runtime.Immutable

enum class TrackSourceType(val displayName: String) {
    LOCAL("本机"),
    SUBSONIC("私有云"),
    WEBDAV("WebDAV"),
    RADIO("电台"),
    PODCAST("播客")
}

@Immutable
data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: String = "",
    val durationMs: Long = 0L,
    val mediaUri: String,
    val artworkUri: String? = null,
    val sourceType: TrackSourceType = TrackSourceType.LOCAL,
    val folderPath: String = "",
    val mimeType: String = "",
    val bitrateKbps: Int = 0,
    val sampleRateHz: Int = 0,
    val bitDepth: Int = 0,
    val formatLabel: String = "",
    val authHeader: String? = null,
    val localFilePath: String? = null,
    val isLiveStream: Boolean = false,
    val isHls: Boolean = false,
    val serverId: Long = 0L,
    val remoteItemId: String = "",
    val isFavorite: Boolean = false
) {
    fun qualityBadge(): String {
        if (formatLabel.isNotBlank()) return formatLabel
        val ext = when {
            mimeType.contains("flac", true) -> "FLAC"
            mimeType.contains("alac", true) -> "ALAC"
            mimeType.contains("wav", true) -> "WAV"
            mimeType.contains("opus", true) -> "OPUS"
            mimeType.contains("ogg", true) -> "OGG"
            mimeType.contains("mp4", true) || mimeType.contains("aac", true) -> "AAC"
            mimeType.contains("mpeg", true) -> "MP3"
            isLiveStream -> "LIVE"
            else -> ""
        }
        val details = buildList {
            if (ext.isNotBlank()) add(ext)
            if (sampleRateHz > 0) {
                val khz = if (sampleRateHz % 1000 == 0) "${sampleRateHz / 1000}kHz"
                else "%.1fkHz".format(sampleRateHz / 1000.0)
                add(khz)
            }
            if (bitDepth > 0) add("${bitDepth}bit")
            else if (bitrateKbps > 0 && ext != "FLAC") add("${bitrateKbps}k")
        }
        return details.joinToString(" · ")
    }
}

@Immutable
data class AlbumGroup(
    val name: String,
    val artist: String,
    val artworkUri: String?,
    val trackCount: Int,
    val tracks: List<Track>
)

@Immutable
data class ArtistGroup(
    val name: String,
    val artworkUri: String?,
    val trackCount: Int,
    val tracks: List<Track>
)

@Immutable
data class FolderGroup(
    val folderName: String,
    val fullPath: String,
    val trackCount: Int,
    val tracks: List<Track>
)

@Immutable
data class PlaylistModel(
    val id: Long,
    val name: String,
    val trackCount: Int,
    val coverUri: String?
)

@Immutable
data class LyricLine(
    val timeMs: Long,
    val text: String,
    val translation: String? = null
)

@Immutable
data class LyricDocument(
    val lines: List<LyricLine>,
    val isSynced: Boolean
) {
    companion object {
        val EMPTY = LyricDocument(emptyList(), isSynced = false)
    }
}

enum class CloudServerType(val displayName: String) {
    SUBSONIC("Navidrome / OpenSubsonic"),
    WEBDAV("WebDAV 网盘 / NAS")
}

@Immutable
data class CloudServerConfig(
    val id: Long = 0L,
    val name: String,
    val type: CloudServerType,
    val baseUrl: String,
    val username: String,
    val password: String,
    val subPath: String = "/",
    val enabled: Boolean = true
)

@Immutable
data class RadioStationItem(
    val uuid: String,
    val name: String,
    val streamUrl: String,
    val faviconUrl: String?,
    val country: String,
    val tags: String,
    val bitrate: Int,
    val codec: String,
    val isHls: Boolean = false,
    val isFavorite: Boolean = false
) {
    fun toTrack(): Track = Track(
        id = "radio:$uuid",
        title = name,
        artist = listOf(country, tags.split(",").firstOrNull()?.trim().orEmpty())
            .filter { it.isNotBlank() }
            .joinToString(" · ")
            .ifBlank { "网络电台" },
        album = "全球免费电台",
        durationMs = 0L,
        mediaUri = streamUrl,
        artworkUri = faviconUrl?.takeIf { it.startsWith("http") },
        sourceType = TrackSourceType.RADIO,
        formatLabel = buildString {
            append("LIVE")
            if (isHls) append(" · HLS")
            else if (codec.isNotBlank() && !codec.equals("UNKNOWN", true)) append(" · $codec")
            if (bitrate > 0) append(" ${bitrate}k")
        },
        isLiveStream = true,
        isHls = isHls || streamUrl.contains(".m3u8", ignoreCase = true),
        isFavorite = isFavorite
    )
}

@Immutable
data class PodcastFeedItem(
    val id: Long = 0L,
    val title: String,
    val author: String,
    val feedUrl: String,
    val artworkUrl: String?,
    val description: String = ""
)

@Immutable
data class PodcastEpisodeItem(
    val guid: String,
    val feedId: Long,
    val feedTitle: String,
    val title: String,
    val audioUrl: String,
    val artworkUrl: String?,
    val durationMs: Long,
    val pubDateText: String,
    val description: String = ""
) {
    fun toTrack(): Track = Track(
        id = "podcast:${feedId}:${guid.hashCode()}",
        title = title,
        artist = feedTitle,
        album = pubDateText.ifBlank { "播客单集" },
        durationMs = durationMs,
        mediaUri = audioUrl,
        artworkUri = artworkUrl,
        sourceType = TrackSourceType.PODCAST,
        formatLabel = "PODCAST",
        isLiveStream = false
    )
}

enum class PlayMode(val displayName: String) {
    ORDER("顺序"),
    REPEAT_ONE("单曲"),
    SHUFFLE("随机")
}

enum class MusicThemeMode {
    SYSTEM, LIGHT, DARK
}

enum class MusicArtistPreset(val displayName: String) {
    MORANDI("莫兰迪 · 鼠尾草"),
    WU_GUANZHONG("吴冠中 · 水墨朱砂"),
    SONG_RUYAO("宋画 · 汝窑天青"),
    KENYA_HARA("原研哉 · 素白极简"),
    DYNAMIC("跟随系统")
}

@Immutable
data class MusicUserPreferences(
    val themeMode: MusicThemeMode = MusicThemeMode.SYSTEM,
    val artistPreset: MusicArtistPreset = MusicArtistPreset.MORANDI,
    val coverTintEnabled: Boolean = true,
    val minDurationSeconds: Int = 30,
    val playMode: PlayMode = PlayMode.ORDER,
    val lyricOffsetMs: Long = 0L
)

@Immutable
data class PlaybackUiState(
    val currentTrack: Track? = null,
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playMode: PlayMode = PlayMode.ORDER,
    val sleepTimerRemainingMs: Long = 0L,
    val currentLyric: LyricDocument = LyricDocument.EMPTY
)
