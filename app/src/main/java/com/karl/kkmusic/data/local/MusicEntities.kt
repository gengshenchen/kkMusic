package com.karl.kkmusic.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.karl.kkmusic.domain.model.CloudServerConfig
import com.karl.kkmusic.domain.model.CloudServerType
import com.karl.kkmusic.domain.model.PodcastFeedItem
import com.karl.kkmusic.domain.model.RadioStationItem
import com.karl.kkmusic.domain.model.Track
import com.karl.kkmusic.domain.model.TrackSourceType

@Entity(tableName = "favorite_tracks")
data class FavoriteTrackEntity(
    @PrimaryKey val trackId: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val mediaUri: String,
    val artworkUri: String?,
    val sourceType: String,
    val formatLabel: String,
    val authHeader: String?,
    val localFilePath: String?,
    val isLiveStream: Boolean,
    val serverId: Long,
    val remoteItemId: String,
    val addedAtMillis: Long
) {
    fun toTrack(): Track = Track(
        id = trackId,
        title = title,
        artist = artist,
        album = album,
        durationMs = durationMs,
        mediaUri = mediaUri,
        artworkUri = artworkUri,
        sourceType = runCatching { TrackSourceType.valueOf(sourceType) }.getOrDefault(TrackSourceType.LOCAL),
        formatLabel = formatLabel,
        authHeader = authHeader,
        localFilePath = localFilePath,
        isLiveStream = isLiveStream,
        isHls = mediaUri.contains(".m3u8", ignoreCase = true) || formatLabel.contains("HLS", ignoreCase = true),
        serverId = serverId,
        remoteItemId = remoteItemId,
        isFavorite = true
    )

    companion object {
        fun fromTrack(t: Track, now: Long = System.currentTimeMillis()) = FavoriteTrackEntity(
            trackId = t.id,
            title = t.title,
            artist = t.artist,
            album = t.album,
            durationMs = t.durationMs,
            mediaUri = t.mediaUri,
            artworkUri = t.artworkUri,
            sourceType = t.sourceType.name,
            formatLabel = t.qualityBadge(),
            authHeader = t.authHeader,
            localFilePath = t.localFilePath,
            isLiveStream = t.isLiveStream,
            serverId = t.serverId,
            remoteItemId = t.remoteItemId,
            addedAtMillis = now
        )
    }
}

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val createdAtMillis: Long
)

@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "trackId"],
    indices = [Index("playlistId")]
)
data class PlaylistTrackEntity(
    val playlistId: Long,
    val trackId: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val mediaUri: String,
    val artworkUri: String?,
    val sourceType: String,
    val formatLabel: String,
    val authHeader: String?,
    val localFilePath: String?,
    val isLiveStream: Boolean,
    val serverId: Long,
    val remoteItemId: String,
    val addedAtMillis: Long
) {
    fun toTrack(isFav: Boolean = false): Track = Track(
        id = trackId,
        title = title,
        artist = artist,
        album = album,
        durationMs = durationMs,
        mediaUri = mediaUri,
        artworkUri = artworkUri,
        sourceType = runCatching { TrackSourceType.valueOf(sourceType) }.getOrDefault(TrackSourceType.LOCAL),
        formatLabel = formatLabel,
        authHeader = authHeader,
        localFilePath = localFilePath,
        isLiveStream = isLiveStream,
        isHls = mediaUri.contains(".m3u8", ignoreCase = true) || formatLabel.contains("HLS", ignoreCase = true),
        serverId = serverId,
        remoteItemId = remoteItemId,
        isFavorite = isFav
    )

    companion object {
        fun fromTrack(playlistId: Long, t: Track, now: Long = System.currentTimeMillis()) = PlaylistTrackEntity(
            playlistId = playlistId,
            trackId = t.id,
            title = t.title,
            artist = t.artist,
            album = t.album,
            durationMs = t.durationMs,
            mediaUri = t.mediaUri,
            artworkUri = t.artworkUri,
            sourceType = t.sourceType.name,
            formatLabel = t.qualityBadge(),
            authHeader = t.authHeader,
            localFilePath = t.localFilePath,
            isLiveStream = t.isLiveStream,
            serverId = t.serverId,
            remoteItemId = t.remoteItemId,
            addedAtMillis = now
        )
    }
}

@Entity(tableName = "play_history")
data class PlayHistoryEntity(
    @PrimaryKey val trackId: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val mediaUri: String,
    val artworkUri: String?,
    val sourceType: String,
    val formatLabel: String,
    val authHeader: String?,
    val localFilePath: String?,
    val isLiveStream: Boolean,
    val serverId: Long,
    val remoteItemId: String,
    val lastPositionMs: Long,
    val playedAtMillis: Long
) {
    fun toTrack(isFav: Boolean = false): Track = Track(
        id = trackId,
        title = title,
        artist = artist,
        album = album,
        durationMs = durationMs,
        mediaUri = mediaUri,
        artworkUri = artworkUri,
        sourceType = runCatching { TrackSourceType.valueOf(sourceType) }.getOrDefault(TrackSourceType.LOCAL),
        formatLabel = formatLabel,
        authHeader = authHeader,
        localFilePath = localFilePath,
        isLiveStream = isLiveStream,
        isHls = mediaUri.contains(".m3u8", ignoreCase = true) || formatLabel.contains("HLS", ignoreCase = true),
        serverId = serverId,
        remoteItemId = remoteItemId,
        isFavorite = isFav
    )
}

@Entity(tableName = "cloud_servers")
data class CloudServerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val type: String,
    val baseUrl: String,
    val username: String,
    val password: String,
    val subPath: String,
    val enabled: Boolean,
    val createdAtMillis: Long
) {
    fun toDomain() = CloudServerConfig(
        id = id,
        name = name,
        type = runCatching { CloudServerType.valueOf(type) }.getOrDefault(CloudServerType.SUBSONIC),
        baseUrl = baseUrl,
        username = username,
        password = password,
        subPath = subPath,
        enabled = enabled
    )

    companion object {
        fun fromDomain(c: CloudServerConfig, now: Long = System.currentTimeMillis()) = CloudServerEntity(
            id = c.id,
            name = c.name.trim(),
            type = c.type.name,
            baseUrl = c.baseUrl.trim().trimEnd('/'),
            username = c.username.trim(),
            password = c.password,
            subPath = c.subPath.ifBlank { "/" },
            enabled = c.enabled,
            createdAtMillis = now
        )
    }
}

@Entity(tableName = "favorite_radios")
data class FavoriteRadioEntity(
    @PrimaryKey val uuid: String,
    val name: String,
    val streamUrl: String,
    val faviconUrl: String?,
    val country: String,
    val tags: String,
    val bitrate: Int,
    val codec: String,
    val addedAtMillis: Long
) {
    fun toDomain() = RadioStationItem(
        uuid = uuid,
        name = name,
        streamUrl = streamUrl,
        faviconUrl = faviconUrl,
        country = country,
        tags = tags,
        bitrate = bitrate,
        codec = codec,
        isHls = streamUrl.contains(".m3u8", ignoreCase = true),
        isFavorite = true
    )

    companion object {
        fun fromDomain(r: RadioStationItem, now: Long = System.currentTimeMillis()) = FavoriteRadioEntity(
            uuid = r.uuid,
            name = r.name,
            streamUrl = r.streamUrl,
            faviconUrl = r.faviconUrl,
            country = r.country,
            tags = r.tags,
            bitrate = r.bitrate,
            codec = r.codec,
            addedAtMillis = now
        )
    }
}

@Entity(tableName = "podcast_feeds")
data class PodcastFeedEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val author: String,
    val feedUrl: String,
    val artworkUrl: String?,
    val description: String,
    val addedAtMillis: Long
) {
    fun toDomain() = PodcastFeedItem(
        id = id,
        title = title,
        author = author,
        feedUrl = feedUrl,
        artworkUrl = artworkUrl,
        description = description
    )
}
