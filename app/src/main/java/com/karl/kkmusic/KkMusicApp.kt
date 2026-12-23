package com.karl.kkmusic

import android.app.Application
import com.karl.kkmusic.data.local.KkMusicDatabase
import com.karl.kkmusic.data.local.MusicPreferencesStore
import com.karl.kkmusic.data.lyric.LyricRepository
import com.karl.kkmusic.data.remote.AudiusClient
import com.karl.kkmusic.data.remote.InternetArchiveClient
import com.karl.kkmusic.data.remote.OpenverseClient
import com.karl.kkmusic.data.remote.PodcastRssClient
import com.karl.kkmusic.data.remote.RadioBrowserClient
import com.karl.kkmusic.data.remote.SubsonicApiClient
import com.karl.kkmusic.data.remote.WebDavAudioClient
import com.karl.kkmusic.data.remote.catalog.CatalogSearchEngine
import com.karl.kkmusic.data.remote.catalog.OpenCatalogSource
import com.karl.kkmusic.data.source.LocalAudioScanner
import com.karl.kkmusic.playback.PlaybackManager
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class KkMusicApp : Application() {

    val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    val database: KkMusicDatabase by lazy { KkMusicDatabase.getInstance(this) }
    val preferencesStore: MusicPreferencesStore by lazy { MusicPreferencesStore(this) }
    val localScanner: LocalAudioScanner by lazy { LocalAudioScanner(this) }
    val audiusClient: AudiusClient by lazy { AudiusClient(okHttpClient) }
    val openverseClient: OpenverseClient by lazy { OpenverseClient(okHttpClient) }
    val archiveClient: InternetArchiveClient by lazy { InternetArchiveClient(okHttpClient) }
    /**
     * 开放曲库插拔注册表：想增删某个曲库源，只需增删这里的一行。
     */
    val catalogSources: List<OpenCatalogSource> by lazy {
        listOf(audiusClient, openverseClient, archiveClient)
    }
    val catalogSearchEngine: CatalogSearchEngine by lazy {
        CatalogSearchEngine(
            sources = catalogSources,
            perSourceTimeoutMs = 8_000L
        )
    }
    val subsonicClient: SubsonicApiClient by lazy { SubsonicApiClient(okHttpClient) }
    val webDavClient: WebDavAudioClient by lazy { WebDavAudioClient(okHttpClient) }
    val radioClient: RadioBrowserClient by lazy { RadioBrowserClient(okHttpClient) }
    val podcastClient: PodcastRssClient by lazy { PodcastRssClient(okHttpClient) }
    val lyricRepository: LyricRepository by lazy {
        LyricRepository(dao = database.musicDao(), subsonicClient = subsonicClient)
    }
    val playbackManager: PlaybackManager by lazy {
        PlaybackManager(
            appContext = this,
            dao = database.musicDao(),
            prefsStore = preferencesStore,
            lyricRepository = lyricRepository
        )
    }
}
