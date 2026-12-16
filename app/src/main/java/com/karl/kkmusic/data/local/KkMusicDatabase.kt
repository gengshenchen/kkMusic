package com.karl.kkmusic.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        FavoriteTrackEntity::class,
        PlaylistEntity::class,
        PlaylistTrackEntity::class,
        PlayHistoryEntity::class,
        CloudServerEntity::class,
        FavoriteRadioEntity::class,
        PodcastFeedEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class KkMusicDatabase : RoomDatabase() {
    abstract fun musicDao(): MusicDao

    companion object {
        @Volatile
        private var instance: KkMusicDatabase? = null

        fun getInstance(context: Context): KkMusicDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    KkMusicDatabase::class.java,
                    "kk_music.db"
                ).build().also { instance = it }
            }
        }
    }
}
