package com.karl.kkmusic.data.remote

import com.karl.kkmusic.domain.model.TrackSourceType
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AudiusClientTest {

    private val client = AudiusClient(OkHttpClient())

    @Test
    fun parseTracksResponse_mapsPlayableTracksAndFiltersUnstreamable() {
        val sampleJson = """
            {
              "data": [
                {
                  "id": "Zp6ZvE7",
                  "title": "Midnight Lofi Tea",
                  "genre": "Lo-Fi",
                  "duration": 215,
                  "comment_count": 12,
                  "is_streamable": true,
                  "is_delete": false,
                  "access": { "stream": true },
                  "artwork": {
                    "150x150": "https://cdn.example.com/150.jpg",
                    "480x480": "https://cdn.example.com/480.jpg"
                  },
                  "user": { "id": "u1", "name": "Karl Beats", "handle": "karlbeats" }
                },
                {
                  "id": "gated99",
                  "title": "Members Only Track",
                  "genre": "Pop",
                  "duration": 180,
                  "is_streamable": true,
                  "access": { "stream": false },
                  "user": { "id": "u2", "name": "Gated" }
                },
                {
                  "id": "deleted1",
                  "title": "Deleted",
                  "duration": 100,
                  "is_streamable": true,
                  "is_delete": true
                }
              ]
            }
        """.trimIndent()

        val tracks = client.parseTracksResponse(
            body = sampleJson,
            baseHost = "https://api.audius.co",
            favoriteIds = setOf("audius:Zp6ZvE7")
        )

        assertEquals(1, tracks.size)
        val t = tracks[0]
        assertEquals("audius:Zp6ZvE7", t.id)
        assertEquals("Midnight Lofi Tea", t.title)
        assertEquals("Karl Beats", t.artist)
        assertEquals("Lo-Fi · 12 条评论", t.album)
        assertEquals(215_000L, t.durationMs)
        assertEquals("https://api.audius.co/v1/tracks/Zp6ZvE7/stream?app_name=KKMusic", t.mediaUri)
        assertEquals("https://cdn.example.com/480.jpg", t.artworkUri)
        assertEquals(TrackSourceType.OPEN_CATALOG, t.sourceType)
        assertEquals("Zp6ZvE7", t.remoteItemId)
        assertTrue(t.isFavorite)
        assertFalse(t.isLiveStream)
    }

    @Test
    fun parseCommentsResponse_resolvesAuthorsReactionsAndTimestamps() {
        val sampleJson = """
            {
              "data": [
                {
                  "id": "c1",
                  "user_id": "u1",
                  "message": "The guitar drop at 1:15 is magic!",
                  "react_count": 7,
                  "is_artist_reacted": true,
                  "track_timestamp_s": 75,
                  "is_muted": false,
                  "is_tombstone": false,
                  "created_at": "2026-12-15T19:27:03.178305Z"
                },
                {
                  "id": "c2",
                  "user_id": "u_missing",
                  "message": "Muted comment",
                  "is_muted": true,
                  "created_at": "2026-12-15T19:00:00Z"
                },
                {
                  "id": "c3",
                  "user_id": "u_unknown",
                  "message": "Clean chill vibe",
                  "react_count": 0,
                  "is_artist_reacted": false,
                  "track_timestamp_s": null,
                  "created_at": "2026-12-14T10:00:00Z"
                }
              ],
              "related": {
                "users": [
                  {
                    "id": "u1",
                    "name": "Mina",
                    "handle": "mina_music",
                    "profile_picture": {
                      "150x150": "https://cdn.example.com/avatar150.jpg"
                    }
                  }
                ]
              }
            }
        """.trimIndent()

        val comments = client.parseCommentsResponse(sampleJson)
        assertEquals(2, comments.size)

        val first = comments[0]
        assertEquals("Mina", first.authorName)
        assertEquals("@mina_music", first.authorHandle)
        assertEquals("https://cdn.example.com/avatar150.jpg", first.avatarUrl)
        assertEquals(7, first.reactCount)
        assertTrue(first.isArtistReacted)
        assertEquals(75, first.trackTimestampSec)
        assertEquals("2026-12-15", first.createdAtDisplay)

        val second = comments[1]
        assertEquals("社区听友", second.authorName)
        assertNull(second.trackTimestampSec)
        assertFalse(second.isArtistReacted)
    }
}
