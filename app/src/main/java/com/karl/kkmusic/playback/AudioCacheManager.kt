package com.karl.kkmusic.playback

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * 512 MB 边听边缓存 LRU 引擎 + WebDAV Basic Auth 路由注册表。
 */
@OptIn(UnstableApi::class)
object AudioCacheManager {

    private const val MAX_CACHE_BYTES = 512L * 1024L * 1024L

    @Volatile
    private var simpleCache: SimpleCache? = null

    private val authByUrlPrefix = ConcurrentHashMap<String, String>()
    private val liveStreamUrls = ConcurrentHashMap.newKeySet<String>()

    @Volatile
    var isCurrentPlaybackLive: Boolean = false

    fun registerAuth(urlOrPrefix: String, authHeader: String?) {
        if (authHeader.isNullOrBlank()) return
        authByUrlPrefix[urlOrPrefix] = authHeader
    }

    fun registerLiveStream(url: String) {
        if (url.isNotBlank()) {
            liveStreamUrls.add(url)
        }
    }

    fun isLiveStream(url: String): Boolean {
        if (isCurrentPlaybackLive) return true
        if (url in liveStreamUrls) return true
        val lower = url.lowercase()
        return lower.contains(".m3u8") || lower.contains("/live/")
    }

    fun findAuthForUrl(url: String): String? {
        authByUrlPrefix[url]?.let { return it }
        return authByUrlPrefix.entries.firstOrNull { (prefix, _) -> url.startsWith(prefix) }?.value
    }

    fun getCache(context: Context): SimpleCache {
        return simpleCache ?: synchronized(this) {
            simpleCache ?: run {
                val dir = File(context.applicationContext.cacheDir, "audio_stream_cache")
                if (!dir.exists()) dir.mkdirs()
                SimpleCache(
                    dir,
                    LeastRecentlyUsedCacheEvictor(MAX_CACHE_BYTES),
                    StandaloneDatabaseProvider(context.applicationContext)
                ).also { simpleCache = it }
            }
        }
    }

    fun getCacheSizeBytes(context: Context): Long {
        val dir = File(context.applicationContext.cacheDir, "audio_stream_cache")
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    fun clearCache(context: Context) {
        synchronized(this) {
            runCatching {
                simpleCache?.release()
                simpleCache = null
            }
            val dir = File(context.applicationContext.cacheDir, "audio_stream_cache")
            if (dir.exists()) {
                dir.deleteRecursively()
            }
        }
    }
}
