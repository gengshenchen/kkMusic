package com.karl.kkmusic.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.karl.kkmusic.domain.model.MusicThemeMode
import com.karl.kkmusic.domain.model.MusicUserPreferences
import com.karl.kkmusic.domain.model.PlayMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.musicDataStore: DataStore<Preferences> by preferencesDataStore(name = "kk_music_prefs")

class MusicPreferencesStore(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val COVER_TINT = booleanPreferencesKey("cover_tint")
        val MIN_DURATION_SEC = intPreferencesKey("min_duration_sec")
        val PLAY_MODE = stringPreferencesKey("play_mode")
        val LYRIC_OFFSET_MS = longPreferencesKey("lyric_offset_ms")
        // 桌面小组件轻量快照（不启动服务即可秒显最后曲目）
        val WIDGET_TITLE = stringPreferencesKey("widget_title")
        val WIDGET_ARTIST = stringPreferencesKey("widget_artist")
        val WIDGET_LYRIC = stringPreferencesKey("widget_lyric")
        val WIDGET_PLAYING = booleanPreferencesKey("widget_playing")
        val WIDGET_BUFFERING = booleanPreferencesKey("widget_buffering")
        val WIDGET_FORMAT = stringPreferencesKey("widget_format")
        val WIDGET_UPDATED_AT = longPreferencesKey("widget_updated_at")
        val CATALOG_SEARCH_HISTORY = stringPreferencesKey("catalog_search_history")
    }

    val catalogSearchHistoryFlow: Flow<List<String>> = context.musicDataStore.data.map { p ->
        p[Keys.CATALOG_SEARCH_HISTORY]
            .orEmpty()
            .split("\n")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .take(10)
    }

    val widgetSnapshotFlow: Flow<WidgetSnapshot> = context.musicDataStore.data.map { p ->
        WidgetSnapshot(
            title = p[Keys.WIDGET_TITLE].orEmpty(),
            artist = p[Keys.WIDGET_ARTIST].orEmpty(),
            lyric = p[Keys.WIDGET_LYRIC].orEmpty(),
            isPlaying = p[Keys.WIDGET_PLAYING] ?: false,
            isBuffering = p[Keys.WIDGET_BUFFERING] ?: false,
            formatLabel = p[Keys.WIDGET_FORMAT].orEmpty(),
            updatedAtMillis = p[Keys.WIDGET_UPDATED_AT] ?: 0L
        )
    }

    val preferencesFlow: Flow<MusicUserPreferences> = context.musicDataStore.data.map { p ->
        MusicUserPreferences(
            themeMode = p[Keys.THEME_MODE]?.let { runCatching { MusicThemeMode.valueOf(it) }.getOrNull() }
                ?: MusicThemeMode.SYSTEM,
            dynamicColor = p[Keys.DYNAMIC_COLOR] ?: true,
            coverTintEnabled = p[Keys.COVER_TINT] ?: true,
            minDurationSeconds = p[Keys.MIN_DURATION_SEC] ?: 30,
            playMode = p[Keys.PLAY_MODE]?.let { runCatching { PlayMode.valueOf(it) }.getOrNull() }
                ?: PlayMode.ORDER,
            lyricOffsetMs = p[Keys.LYRIC_OFFSET_MS] ?: 0L
        )
    }

    suspend fun getPreferencesOnce(): MusicUserPreferences = preferencesFlow.first()

    suspend fun setThemeMode(mode: MusicThemeMode) {
        context.musicDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.musicDataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setCoverTintEnabled(enabled: Boolean) {
        context.musicDataStore.edit { it[Keys.COVER_TINT] = enabled }
    }

    suspend fun setMinDurationSeconds(sec: Int) {
        context.musicDataStore.edit { it[Keys.MIN_DURATION_SEC] = sec.coerceIn(0, 180) }
    }

    suspend fun setPlayMode(mode: PlayMode) {
        context.musicDataStore.edit { it[Keys.PLAY_MODE] = mode.name }
    }

    suspend fun setLyricOffsetMs(offsetMs: Long) {
        context.musicDataStore.edit { it[Keys.LYRIC_OFFSET_MS] = offsetMs.coerceIn(-10_000L, 10_000L) }
    }

    suspend fun saveWidgetSnapshot(
        title: String,
        artist: String,
        lyric: String,
        isPlaying: Boolean,
        isBuffering: Boolean = false,
        formatLabel: String
    ) {
        context.musicDataStore.edit {
            it[Keys.WIDGET_TITLE] = title
            it[Keys.WIDGET_ARTIST] = artist
            it[Keys.WIDGET_LYRIC] = lyric
            it[Keys.WIDGET_PLAYING] = isPlaying
            it[Keys.WIDGET_BUFFERING] = isBuffering
            it[Keys.WIDGET_FORMAT] = formatLabel
            it[Keys.WIDGET_UPDATED_AT] = System.currentTimeMillis()
        }
    }

    suspend fun readWidgetSnapshot(): WidgetSnapshot {
        return widgetSnapshotFlow.first()
    }

    suspend fun addCatalogSearchHistory(query: String) {
        val clean = query.trim().replace(Regex("""\s+"""), " ")
        if (clean.isBlank()) return
        context.musicDataStore.edit { p ->
            val current = p[Keys.CATALOG_SEARCH_HISTORY]
                .orEmpty()
                .split("\n")
                .map { it.trim() }
                .filter { it.isNotBlank() && !it.equals(clean, ignoreCase = true) }
            p[Keys.CATALOG_SEARCH_HISTORY] = (listOf(clean) + current).take(10).joinToString("\n")
        }
    }

    suspend fun removeCatalogSearchHistory(query: String) {
        context.musicDataStore.edit { p ->
            val remaining = p[Keys.CATALOG_SEARCH_HISTORY]
                .orEmpty()
                .split("\n")
                .map { it.trim() }
                .filter { it.isNotBlank() && it != query }
            p[Keys.CATALOG_SEARCH_HISTORY] = remaining.joinToString("\n")
        }
    }

    suspend fun clearCatalogSearchHistory() {
        context.musicDataStore.edit { it[Keys.CATALOG_SEARCH_HISTORY] = "" }
    }
}

data class WidgetSnapshot(
    val title: String,
    val artist: String,
    val lyric: String,
    val isPlaying: Boolean,
    val isBuffering: Boolean = false,
    val formatLabel: String,
    val updatedAtMillis: Long = 0L
)
