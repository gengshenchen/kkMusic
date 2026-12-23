package com.karl.kkmusic.data.remote.catalog

import com.karl.kkmusic.domain.model.Track
import com.karl.kkmusic.domain.model.TrackSourceType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class CatalogSearchEngineTest {

    private fun dummyTrack(id: String, title: String, artist: String): Track = Track(
        id = id,
        title = title,
        artist = artist,
        album = "Album",
        durationMs = 180_000L,
        mediaUri = "https://example.com/$id.mp3",
        sourceType = TrackSourceType.OPEN_CATALOG
    )

    @Test
    fun search_emitsProgressiveSnapshotsAndDeduplicates() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val fastSource = object : OpenCatalogSource {
                override val id = "fast"
                override val displayName = "Fast"
                override suspend fun search(query: String): Result<List<Track>> {
                    delay(15L)
                    return Result.success(listOf(dummyTrack("audius:1", "稻香", "周杰伦")))
                }
            }
            val slowSource = object : OpenCatalogSource {
                override val id = "slow"
                override val displayName = "Slow"
                override suspend fun search(query: String): Result<List<Track>> {
                    delay(120L)
                    return Result.success(
                        listOf(
                            // 同歌同歌手不同源应去重，保留繁体变体识别
                            dummyTrack("ov:dup", "稻香", "周杰倫"),
                            dummyTrack("ov:2", "七里香", "周杰伦")
                        )
                    )
                }
            }

            val engine = CatalogSearchEngine(
                sources = listOf(fastSource, slowSource),
                perSourceTimeoutMs = 2_000L,
                workScope = scope
            )
            val snapshots = engine.search("周杰伦").toList()
            assertTrue("Expected at least 3 snapshots, got ${snapshots.size}", snapshots.size >= 3)

            // 中间快照在慢源完成前就已经有快源结果
            val intermediateWithFast = snapshots.dropLast(1).lastOrNull { it.tracks.isNotEmpty() }
            assertTrue(intermediateWithFast != null && !intermediateWithFast.isComplete)
            assertEquals(listOf("audius:1"), intermediateWithFast!!.tracks.map { it.id })

            val finalSnap = snapshots.last()
            assertTrue(finalSnap.isComplete)
            assertFalse(finalSnap.fromCache)
            assertEquals(2, finalSnap.tracks.size)
            assertEquals(listOf("稻香", "七里香"), finalSnap.tracks.map { it.title })
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun search_marksTimedOutSourceFailedWithoutBlockingFastSource() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val fastSource = object : OpenCatalogSource {
                override val id = "fast"
                override val displayName = "Fast"
                override suspend fun search(query: String): Result<List<Track>> {
                    return Result.success(listOf(dummyTrack("audius:10", "Jazz Mood", "Miles")))
                }
            }
            val stuckSource = object : OpenCatalogSource {
                override val id = "stuck"
                override val displayName = "Stuck"
                override suspend fun search(query: String): Result<List<Track>> {
                    delay(5_000L)
                    return Result.success(emptyList())
                }
            }

            val engine = CatalogSearchEngine(
                sources = listOf(fastSource, stuckSource),
                perSourceTimeoutMs = 120L,
                workScope = scope
            )
            val snapshots = engine.search("jazz").toList()
            val last = snapshots.last()
            assertTrue(last.isComplete)
            assertFalse(last.allFailed)
            assertEquals(1, last.tracks.size)
            val stuckState = last.sourceStates.first { it.first.id == "stuck" }.second
            assertEquals(CatalogSearchEngine.SourceState.Failed("超时"), stuckState)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun search_usesCacheAcrossSimplifiedAndTraditionalVariants() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val calls = AtomicInteger(0)
            val source = object : OpenCatalogSource {
                override val id = "s1"
                override val displayName = "S1"
                override suspend fun search(query: String): Result<List<Track>> {
                    calls.incrementAndGet()
                    return Result.success(listOf(dummyTrack("audius:1", "青花瓷", "周杰伦")))
                }
            }

            val engine = CatalogSearchEngine(
                sources = listOf(source),
                perSourceTimeoutMs = 1_000L,
                workScope = scope
            )
            val first = engine.search("周杰伦").toList().last()
            assertFalse(first.fromCache)
            assertEquals(1, calls.get())

            // 用繁体再查一次直接命中同一份缓存
            val second = engine.search("周杰倫").toList()
            assertEquals(1, second.size)
            assertTrue(second[0].fromCache)
            assertEquals(1, calls.get())
        } finally {
            scope.cancel()
        }
    }
}
