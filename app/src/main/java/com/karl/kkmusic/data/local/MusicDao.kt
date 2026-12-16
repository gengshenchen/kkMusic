package com.karl.kkmusic.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MusicDao {
    // Favorites
    @Query("SELECT * FROM favorite_tracks ORDER BY addedAtMillis DESC")
    fun observeFavorites(): Flow<List<FavoriteTrackEntity>>

    @Query("SELECT trackId FROM favorite_tracks")
    fun observeFavoriteIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFavorite(entity: FavoriteTrackEntity)

    @Query("DELETE FROM favorite_tracks WHERE trackId = :trackId")
    suspend fun deleteFavorite(trackId: String)

    // Playlists
    @Query("SELECT * FROM playlists ORDER BY createdAtMillis DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaylist(entity: PlaylistEntity): Long

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun deleteAllTracksOfPlaylist(playlistId: Long)

    @Query("SELECT * FROM playlist_tracks WHERE playlistId = :playlistId ORDER BY addedAtMillis DESC")
    fun observePlaylistTracks(playlistId: Long): Flow<List<PlaylistTrackEntity>>

    @Query("SELECT * FROM playlist_tracks ORDER BY addedAtMillis DESC")
    fun observeAllPlaylistTracks(): Flow<List<PlaylistTrackEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaylistTrack(entity: PlaylistTrackEntity)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: String)

    // Play History & Podcast Resume Position
    @Query("SELECT * FROM play_history ORDER BY playedAtMillis DESC LIMIT 100")
    fun observeRecentHistory(): Flow<List<PlayHistoryEntity>>

    @Query("SELECT * FROM play_history ORDER BY playedAtMillis DESC LIMIT :limit")
    suspend fun getRecentHistoryOnce(limit: Int = 30): List<PlayHistoryEntity>

    @Query("SELECT trackId FROM favorite_tracks")
    suspend fun getFavoriteIdsOnce(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHistory(entity: PlayHistoryEntity)

    @Query("UPDATE play_history SET lastPositionMs = :posMs, playedAtMillis = :now WHERE trackId = :trackId")
    suspend fun updateHistoryPosition(trackId: String, posMs: Long, now: Long)

    @Query("SELECT lastPositionMs FROM play_history WHERE trackId = :trackId LIMIT 1")
    suspend fun getSavedPosition(trackId: String): Long?

    // Cloud Servers (Navidrome / Subsonic / WebDAV)
    @Query("SELECT * FROM cloud_servers ORDER BY createdAtMillis DESC")
    fun observeCloudServers(): Flow<List<CloudServerEntity>>

    @Query("SELECT * FROM cloud_servers WHERE id = :id LIMIT 1")
    suspend fun getCloudServerById(id: Long): CloudServerEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCloudServer(entity: CloudServerEntity): Long

    @Query("DELETE FROM cloud_servers WHERE id = :id")
    suspend fun deleteCloudServer(id: Long)

    // Favorite Radios
    @Query("SELECT * FROM favorite_radios ORDER BY addedAtMillis DESC")
    fun observeFavoriteRadios(): Flow<List<FavoriteRadioEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFavoriteRadio(entity: FavoriteRadioEntity)

    @Query("DELETE FROM favorite_radios WHERE uuid = :uuid")
    suspend fun deleteFavoriteRadio(uuid: String)

    // Podcast RSS Feeds
    @Query("SELECT * FROM podcast_feeds ORDER BY addedAtMillis DESC")
    fun observePodcastFeeds(): Flow<List<PodcastFeedEntity>>

    @Query("SELECT * FROM podcast_feeds WHERE feedUrl = :url LIMIT 1")
    suspend fun findPodcastFeedByUrl(url: String): PodcastFeedEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPodcastFeed(entity: PodcastFeedEntity): Long

    @Query("DELETE FROM podcast_feeds WHERE id = :id")
    suspend fun deletePodcastFeed(id: Long)
}
