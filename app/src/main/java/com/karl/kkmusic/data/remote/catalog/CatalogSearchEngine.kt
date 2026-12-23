package com.karl.kkmusic.data.remote.catalog

import com.karl.kkmusic.domain.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/**
 * 多曲库并行搜索：
 * - 每个曲库同时发请求，谁先回来先显示谁（不用等最慢的那个）；
 * - 每个曲库单独限时，超时就标记超时，不拖累其他结果；
 * - 搜过的词在内存里缓存 10 分钟，再搜同一个词直接秒出。
 */
class CatalogSearchEngine(
    private val sources: List<OpenCatalogSource>,
    private val perSourceTimeoutMs: Long = 10_000L,
    private val cacheTtlMs: Long = 10 * 60_000L,
    private val maxCacheEntries: Int = 30,
    private val clock: () -> Long = System::currentTimeMillis,
    private val workScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) {

    sealed interface SourceState {
        data object Loading : SourceState
        data class Done(val count: Int) : SourceState
        data class Failed(val reason: String) : SourceState
    }

    data class Snapshot(
        val query: String,
        val tracks: List<Track>,
        /** 有序：按 sources 的登记顺序 */
        val sourceStates: List<Pair<OpenCatalogSource, SourceState>>,
        val isComplete: Boolean,
        val fromCache: Boolean = false
    ) {
        val allFailed: Boolean
            get() = isComplete && sourceStates.isNotEmpty() && sourceStates.all { it.second is SourceState.Failed }
    }

    private data class CacheEntry(val snapshot: Snapshot, val savedAt: Long)

    private val cacheLock = Any()
    private val cache = object : LinkedHashMap<String, CacheEntry>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CacheEntry>?): Boolean =
            size > maxCacheEntries
    }

    fun normalizeQuery(raw: String): String = raw.trim().replace(Regex("""\s+"""), " ")

    private fun cacheKey(q: String) = CatalogRanking.fold(q)

    fun cachedSnapshot(query: String): Snapshot? {
        val q = normalizeQuery(query)
        synchronized(cacheLock) {
            val entry = cache[cacheKey(q)] ?: return null
            if (clock() - entry.savedAt > cacheTtlMs) {
                cache.remove(cacheKey(q))
                return null
            }
            return entry.snapshot.copy(fromCache = true)
        }
    }

    fun clearCache() {
        synchronized(cacheLock) { cache.clear() }
    }

    fun search(query: String): Flow<Snapshot> = channelFlow {
        val q = normalizeQuery(query)
        if (q.isBlank()) {
            send(Snapshot(q, emptyList(), emptyList(), isComplete = true))
            close()
            return@channelFlow
        }

        cachedSnapshot(q)?.let {
            send(it)
            close()
            return@channelFlow
        }

        val mutex = Mutex()
        val states = LinkedHashMap<String, SourceState>().apply {
            sources.forEach { put(it.id, SourceState.Loading) }
        }
        val results = HashMap<String, List<Track>>()

        fun buildSnapshot(): Snapshot {
            val ordered = sources.mapNotNull { src -> results[src.id] }
            return Snapshot(
                query = q,
                tracks = CatalogRanking.mergeRankDedupe(q, ordered),
                sourceStates = sources.map { it to (states[it.id] ?: SourceState.Loading) },
                isComplete = states.values.none { it is SourceState.Loading }
            )
        }

        send(buildSnapshot())

        // 网络请求放到独立作用域里跑：某个曲库卡住时，超时后直接放弃它，不让整个搜索一直挂着
        val pending = mutableListOf<Deferred<Result<List<Track>>>>()
        sources.forEach { src ->
            val deferred = workScope.async {
                runCatching { src.search(q).getOrThrow() }
            }
            pending += deferred
            launch {
                val res = withTimeoutOrNull(perSourceTimeoutMs) { deferred.await() }
                mutex.withLock {
                    when {
                        res == null -> {
                            deferred.cancel()
                            states[src.id] = SourceState.Failed("超时")
                        }
                        res.isSuccess -> {
                            val list = res.getOrDefault(emptyList())
                            results[src.id] = list
                            states[src.id] = SourceState.Done(list.size)
                        }
                        else -> states[src.id] = SourceState.Failed(
                            res.exceptionOrNull()?.message?.take(40) ?: "失败"
                        )
                    }
                    val snap = buildSnapshot()
                    send(snap)
                    if (snap.isComplete && results.isNotEmpty()) {
                        synchronized(cacheLock) {
                            cache[cacheKey(q)] = CacheEntry(snap, clock())
                        }
                    }
                    if (snap.isComplete) close()
                }
            }
        }

        awaitClose {
            pending.forEach { if (it.isActive) it.cancel() }
        }
    }
}
