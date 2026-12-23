package com.karl.kkmusic.data.remote

import com.karl.kkmusic.domain.model.TrackSourceType
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OpenverseClientTest {

    private val client = OpenverseClient(OkHttpClient())

    @Test
    fun parseSearchResponse_mapsValidMusicAndFiltersShortMature() {
        val sampleJson = """
            {
              "results": [
                {
                  "id": "track-jam-1",
                  "title": "All About Jazz",
                  "creator": "Brotha D",
                  "url": "https://prod-1.storage.jamendo.com/?trackid=123&format=mp32",
                  "thumbnail": "https://api.openverse.org/v1/audio/track-jam-1/thumb/",
                  "duration": 235000,
                  "filetype": "mp32",
                  "source": "jamendo",
                  "genres": ["acidjazz", "jazz"],
                  "audio_set": { "title": "Midnight Sessions" },
                  "mature": false
                },
                {
                  "id": "sfx-short",
                  "title": "Piano Melody Effect",
                  "creator": "benpm",
                  "url": "https://example.com/sfx.mp3",
                  "duration": 10193,
                  "filetype": "mp3",
                  "source": "jamendo",
                  "mature": false
                },
                {
                  "id": "wiki-1",
                  "title": "File:Bach Partita.ogg",
                  "creator": "Performer",
                  "url": "https://upload.wikimedia.org/bach.ogg",
                  "thumbnail": null,
                  "duration": 180000,
                  "filetype": "ogg",
                  "source": "wikimedia_audio",
                  "mature": false
                },
                {
                  "id": "mature-skip",
                  "title": "Explicit",
                  "creator": "X",
                  "url": "https://example.com/x.mp3",
                  "duration": 200000,
                  "filetype": "mp3",
                  "source": "jamendo",
                  "mature": true
                }
              ]
            }
        """.trimIndent()

        val tracks = client.parseSearchResponse(sampleJson)
        assertEquals(2, tracks.size)

        val jam = tracks[0]
        assertEquals("ov:track-jam-1", jam.id)
        assertEquals("All About Jazz", jam.title)
        assertEquals("Brotha D", jam.artist)
        assertEquals("Midnight Sessions", jam.album)
        assertEquals(235_000L, jam.durationMs)
        assertEquals("MP3 · Jamendo", jam.formatLabel)
        assertEquals("https://api.openverse.org/v1/audio/track-jam-1/thumb/", jam.artworkUri)
        assertEquals(TrackSourceType.OPEN_CATALOG, jam.sourceType)

        val wiki = tracks[1]
        assertEquals("ov:wiki-1", wiki.id)
        assertEquals("Bach Partita", wiki.title)
        assertEquals("OGG · Wikimedia", wiki.formatLabel)
        assertNull(wiki.artworkUri)
    }
}
