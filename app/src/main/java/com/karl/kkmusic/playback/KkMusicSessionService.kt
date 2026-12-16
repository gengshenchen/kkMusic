package com.karl.kkmusic.playback

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.karl.kkmusic.KkMusicApp
import com.karl.kkmusic.MainActivity
import com.karl.kkmusic.widget.MusicWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * AndroidX Media3 后台音频播放服务：
 * - 支持 FLAC/ALAC/WAV/MP3/OPUS/AAC 无隙播放与 HLS (.m3u8) / Icecast / Shoutcast 网络电台直播流；
 * - 直播电台自动绕过文件缓存并启用跨协议重定向与 ICY 头，点播流走 512MB LRU 边听边缓存；
 * - 自动处理音频焦点、拔耳机自动暂停、锁屏/通知栏/蓝牙车机 AVRCP 播控。
 */
class KkMusicSessionService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        val app = application as KkMusicApp

        // 1) 私有云/播客点播通道：OkHttp 自动注入 WebDAV Basic Auth + 512MB LRU 边听边缓存
        val streamOkHttp = app.okHttpClient.newBuilder()
            .followRedirects(true)
            .followSslRedirects(true)
            .addInterceptor { chain ->
                val req = chain.request()
                val auth = AudioCacheManager.findAuthForUrl(req.url.toString())
                if (auth != null && req.header("Authorization") == null) {
                    chain.proceed(req.newBuilder().header("Authorization", auth).build())
                } else {
                    chain.proceed(req)
                }
            }
            .build()

        val vodHttpFactory = OkHttpDataSource.Factory(streamOkHttp)
            .setUserAgent("Mozilla/5.0 (Linux; Android) KKMusic/1.0")
        val vodUpstream = DefaultDataSource.Factory(this, vodHttpFactory)

        val cacheFactory = CacheDataSource.Factory()
            .setCache(AudioCacheManager.getCache(this))
            .setUpstreamDataSourceFactory(vodUpstream)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

        // 2) 电台直播专用直连通道：绕过文件缓存，开启跨协议重定向与 Icy-MetaData 支持
        val liveHttpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 KKMusic/1.0")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(10_000)
            .setReadTimeoutMs(15_000)
            .setDefaultRequestProperties(mapOf("Icy-MetaData" to "1"))

        val routingFactory = DataSource.Factory {
            SmartRoutingDataSource(
                liveDataSource = liveHttpFactory.createDataSource(),
                cachedDataSource = cacheFactory.createDataSource()
            )
        }

        val extractorsFactory = DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)

        val mediaSourceFactory = DefaultMediaSourceFactory(routingFactory, extractorsFactory)

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 15_000,
                /* maxBufferMs = */ 50_000,
                /* bufferForPlaybackMs = */ 1_500,
                /* bufferForPlaybackAfterRebufferMs = */ 2_500
            )
            .build()

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        // 当用户直接通过锁屏通知栏或蓝牙耳机线控操作、且主 UI 未绑定 Controller 时，兜底同步桌面小组件
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (!app.playbackManager.isControllerConnected()) {
                    syncWidgetFromServicePlayer(app, player)
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (!app.playbackManager.isControllerConnected()) {
                    syncWidgetFromServicePlayer(app, player)
                }
            }
        })

        val sessionIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionIntent)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    private fun syncWidgetFromServicePlayer(app: KkMusicApp, player: Player) {
        val item = player.currentMediaItem ?: return
        val meta = item.mediaMetadata
        val title = meta.title?.toString().orEmpty()
        if (title.isBlank()) return
        val artist = meta.artist?.toString().orEmpty()
        val formatLabel = meta.extras?.getString("format_label").orEmpty()
        val playing = player.isPlaying
        val buffering = player.playbackState == Player.STATE_BUFFERING
        serviceScope.launch {
            app.preferencesStore.saveWidgetSnapshot(
                title = title,
                artist = artist,
                lyric = artist,
                isPlaying = playing,
                isBuffering = buffering,
                formatLabel = formatLabel
            )
            MusicWidgetUpdater.refreshAll(this@KkMusicSessionService)
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        super.onDestroy()
    }
}

/**
 * 按 URL 类型智能分流：直播电台 / HLS 直连不落盘缓存，点播与本机音频走缓存/本机通道。
 */
@OptIn(UnstableApi::class)
private class SmartRoutingDataSource(
    private val liveDataSource: DataSource,
    private val cachedDataSource: DataSource
) : DataSource {

    private var activeSource: DataSource? = null
    private val listeners = mutableListOf<TransferListener>()

    override fun addTransferListener(transferListener: TransferListener) {
        listeners.add(transferListener)
        liveDataSource.addTransferListener(transferListener)
        cachedDataSource.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        val uriStr = dataSpec.uri.toString()
        val isHttp = uriStr.startsWith("http://", ignoreCase = true) ||
            uriStr.startsWith("https://", ignoreCase = true)
        val useLive = isHttp && AudioCacheManager.isLiveStream(uriStr)
        val chosen = if (useLive) liveDataSource else cachedDataSource
        activeSource = chosen
        return chosen.open(dataSpec)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        return activeSource?.read(buffer, offset, length) ?: C.RESULT_END_OF_INPUT
    }

    override fun getUri(): Uri? = activeSource?.uri

    override fun getResponseHeaders(): Map<String, List<String>> {
        return activeSource?.responseHeaders ?: emptyMap()
    }

    override fun close() {
        try {
            activeSource?.close()
        } finally {
            activeSource = null
        }
    }
}
