package com.karl.kkmusic.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.util.Log
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.karl.kkmusic.data.local.MusicDao
import com.karl.kkmusic.data.local.MusicPreferencesStore
import com.karl.kkmusic.data.local.PlayHistoryEntity
import com.karl.kkmusic.data.lyric.LyricRepository
import com.karl.kkmusic.domain.lyric.LrcParser
import com.karl.kkmusic.domain.model.LyricDocument
import com.karl.kkmusic.domain.model.PlayMode
import com.karl.kkmusic.domain.model.PlaybackUiState
import com.karl.kkmusic.domain.model.Track
import com.karl.kkmusic.domain.model.TrackSourceType
import com.karl.kkmusic.widget.MusicWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/**
 * 全局播放控制器：封装 Media3 MediaController、队列管理、冷启动历史恢复、
 * 直播电台省电断流、播客断点保护、歌词加载、睡眠定时器与串行防竞态小组件同步。
 */
class PlaybackManager(
    private val appContext: Context,
    private val dao: MusicDao,
    private val prefsStore: MusicPreferencesStore,
    private val lyricRepository: LyricRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val widgetSyncMutex = Mutex()

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    private val _playbackMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val playbackMessage: SharedFlow<String> = _playbackMessage.asSharedFlow()

    private var controller: MediaController? = null
    private var currentQueue: List<Track> = emptyList()
    private var tickerJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var lyricLoadJob: Job? = null
    private var lastWidgetLyricLine: String = ""

    fun isControllerConnected(): Boolean = controller?.isConnected == true

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            val buffering = controller?.playbackState == Player.STATE_BUFFERING
            _state.update { it.copy(isPlaying = isPlaying, isBuffering = buffering) }
            syncWidgetStateAsync()
            if (isPlaying) {
                startPositionTicker()
            } else {
                flushPodcastPositionIfNeeded()
                stopPositionTicker()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val buffering = playbackState == Player.STATE_BUFFERING
            val dur = controller?.duration?.takeIf { it > 0 } ?: _state.value.currentTrack?.durationMs ?: 0L
            val playing = controller?.isPlaying ?: false
            _state.update { it.copy(isBuffering = buffering, isPlaying = playing, durationMs = dur) }
            syncWidgetStateAsync()
        }

        override fun onPlayerError(error: PlaybackException) {
            val cur = _state.value.currentTrack
            Log.e("KkMusicPlayer", "Playback error [${error.errorCodeName}] url=${cur?.mediaUri}", error)
            _state.update { it.copy(isPlaying = false, isBuffering = false) }
            stopPositionTicker()
            syncWidgetStateAsync()
            val title = cur?.title ?: "当前曲目"
            val reason = when (error.errorCode) {
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> "网络连接超时"
                PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> "电台或服务器拒绝响应"
                PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
                PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED -> "音频流格式暂不支持"
                else -> "线路暂不可用"
            }
            _playbackMessage.tryEmit("「$title」播放失败（$reason），请切换其他频道")
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            flushPodcastPositionIfNeeded()
            val idx = controller?.currentMediaItemIndex ?: -1
            val track = currentQueue.getOrNull(idx) ?: mediaItem?.toFallbackTrack()
            AudioCacheManager.isCurrentPlaybackLive = track?.isLiveStream == true
            val dur = controller?.duration?.takeIf { it > 0 } ?: track?.durationMs ?: 0L
            val playing = controller?.isPlaying ?: false
            val buffering = controller?.playbackState == Player.STATE_BUFFERING
            lastWidgetLyricLine = ""
            _state.update {
                it.copy(
                    currentTrack = track,
                    currentIndex = idx,
                    durationMs = dur,
                    positionMs = controller?.currentPosition?.coerceAtLeast(0L) ?: 0L,
                    isPlaying = playing,
                    isBuffering = buffering,
                    currentLyric = LyricDocument.EMPTY
                )
            }
            if (track != null) {
                recordPlayHistoryPreservePos(track)
                loadLyricsFor(track)
            }
            syncWidgetStateAsync()
        }
    }

    suspend fun ensureConnected(): MediaController? {
        controller?.let { if (it.isConnected) return it }
        return withContext(Dispatchers.Main.immediate) {
            controller?.let { if (it.isConnected) return@withContext it }
            runCatching {
                val token = SessionToken(appContext, ComponentName(appContext, KkMusicSessionService::class.java))
                val ctrl = MediaController.Builder(appContext, token).buildAsync().await()
                ctrl.addListener(playerListener)
                controller = ctrl
                val savedPrefs = prefsStore.getPreferencesOnce()
                applyPlayModeToPlayer(ctrl, savedPrefs.playMode)
                hydrateFromExistingController(ctrl, savedPrefs.playMode)
                ctrl
            }.getOrNull()
        }
    }

    private fun hydrateFromExistingController(ctrl: MediaController, playMode: PlayMode) {
        val activeItem = ctrl.currentMediaItem
        val idx = ctrl.currentMediaItemIndex
        val existingTrack = currentQueue.getOrNull(idx) ?: activeItem?.toFallbackTrack()
        if (existingTrack != null) {
            AudioCacheManager.isCurrentPlaybackLive = existingTrack.isLiveStream
            _state.update {
                it.copy(
                    currentTrack = existingTrack,
                    currentIndex = idx,
                    isPlaying = ctrl.isPlaying,
                    isBuffering = ctrl.playbackState == Player.STATE_BUFFERING,
                    positionMs = ctrl.currentPosition.coerceAtLeast(0L),
                    durationMs = ctrl.duration.takeIf { d -> d > 0 } ?: existingTrack.durationMs,
                    playMode = playMode
                )
            }
            if (ctrl.isPlaying) startPositionTicker()
        } else {
            _state.update { it.copy(playMode = playMode) }
        }
    }

    fun playQueue(tracks: List<Track>, startIndex: Int = 0) {
        scope.launch {
            playQueueSuspending(tracks, startIndex)
        }
    }

    suspend fun playQueueSuspending(tracks: List<Track>, startIndex: Int = 0) {
        if (tracks.isEmpty()) return
        val safeIdx = startIndex.coerceIn(0, tracks.lastIndex)
        withContext(Dispatchers.Main.immediate) {
            flushPodcastPositionIfNeeded()
            val ctrl = ensureConnected() ?: return@withContext
            // 解析当前待播电台若为 .pls / .m3u 播放列表，提取真实音频流 URL
            val resolvedTracks = tracks.mapIndexed { idx, t ->
                if (idx == safeIdx && t.isLiveStream) {
                    val realUrl = resolvePlaylistStreamIfNeeded(t.mediaUri)
                    t.copy(
                        mediaUri = realUrl,
                        isHls = t.isHls || realUrl.contains(".m3u8", ignoreCase = true)
                    )
                } else {
                    t
                }
            }
            currentQueue = resolvedTracks
            resolvedTracks.forEach { t ->
                if (!t.authHeader.isNullOrBlank()) {
                    AudioCacheManager.registerAuth(t.mediaUri, t.authHeader)
                }
                if (t.isLiveStream || t.isHls) {
                    AudioCacheManager.registerLiveStream(t.mediaUri)
                }
            }

            val mediaItems = resolvedTracks.map { it.toMediaItem() }
            val startTrack = resolvedTracks[safeIdx]
            AudioCacheManager.isCurrentPlaybackLive = startTrack.isLiveStream
            lastWidgetLyricLine = ""

            // 播客单集自动恢复上次断点进度，并保护原有断点不被覆盖清零
            val resumePos = if (startTrack.sourceType == TrackSourceType.PODCAST) {
                withContext(Dispatchers.IO) { dao.getSavedPosition(startTrack.id) ?: 0L }
            } else {
                0L
            }

            _state.update {
                it.copy(
                    queue = resolvedTracks,
                    currentTrack = startTrack,
                    currentIndex = safeIdx,
                    durationMs = startTrack.durationMs,
                    positionMs = resumePos,
                    isPlaying = false,
                    isBuffering = true,
                    currentLyric = LyricDocument.EMPTY
                )
            }

            ctrl.setMediaItems(mediaItems, safeIdx, resumePos)
            ctrl.prepare()
            ctrl.play()

            recordPlayHistory(startTrack, savedPositionMs = resumePos)
            loadLyricsFor(startTrack)
            startPositionTicker()
            syncWidgetStateNow()
        }
    }

    fun playSingle(track: Track) {
        playQueue(listOf(track), 0)
    }

    fun togglePlayPause() {
        scope.launch { togglePlayPauseSuspending() }
    }

    /**
     * 供 UI 与桌面小组件 ActionCallback 直接调用并等待状态落盘刷新：
     * - 若后台进程刚被系统回收导致队列为空，自动从历史记录恢复最近曲目开播；
     * - 暂停直播电台时主动 stop() 断开流，避免后台持续偷跑缓冲流量与耗电；恢复时直达直播最新点。
     */
    suspend fun togglePlayPauseSuspending() {
        withContext(Dispatchers.Main.immediate) {
            val ctrl = ensureConnected() ?: return@withContext
            if (ctrl.mediaItemCount == 0) {
                restoreQueueFromHistoryAndPlay(startIndex = 0)
                return@withContext
            }

            val cur = _state.value.currentTrack ?: currentQueue.getOrNull(ctrl.currentMediaItemIndex)
            val isLive = cur?.isLiveStream == true

            if (ctrl.isPlaying || (ctrl.playWhenReady && ctrl.playbackState == Player.STATE_BUFFERING)) {
                if (isLive) {
                    // 直播电台暂停时立即断流省电省流量，重置本次直播收听计时
                    ctrl.stop()
                } else {
                    flushPodcastPositionIfNeeded()
                    ctrl.pause()
                }
                _state.update {
                    it.copy(
                        isPlaying = false,
                        isBuffering = false,
                        positionMs = if (isLive) 0L else it.positionMs
                    )
                }
                stopPositionTicker()
                syncWidgetStateNow()
            } else {
                if (isLive) {
                    // 恢复直播电台时直接跳回最新实时边缘并重新连接
                    AudioCacheManager.isCurrentPlaybackLive = true
                    ctrl.seekToDefaultPosition()
                    ctrl.prepare()
                    ctrl.play()
                    _state.update { it.copy(isPlaying = false, isBuffering = true) }
                } else {
                    if (ctrl.playbackState == Player.STATE_IDLE || ctrl.playbackState == Player.STATE_ENDED) {
                        ctrl.prepare()
                    }
                    ctrl.play()
                    val nowPlaying = ctrl.isPlaying
                    _state.update {
                        it.copy(
                            isPlaying = nowPlaying,
                            isBuffering = !nowPlaying && ctrl.playbackState == Player.STATE_BUFFERING
                        )
                    }
                }
                syncWidgetStateNow()
            }
        }
    }

    fun skipNext() {
        scope.launch { skipNextSuspending() }
    }

    suspend fun skipNextSuspending() {
        withContext(Dispatchers.Main.immediate) {
            val ctrl = ensureConnected() ?: return@withContext
            if (ctrl.mediaItemCount == 0) {
                restoreQueueFromHistoryAndPlay(startIndex = 1)
                return@withContext
            }
            flushPodcastPositionIfNeeded()
            val targetIdx = if (ctrl.hasNextMediaItem()) {
                ctrl.nextMediaItemIndex
            } else {
                0
            }
            jumpToIndexAndPlay(ctrl, targetIdx)
        }
    }

    fun skipPrevious() {
        scope.launch { skipPreviousSuspending() }
    }

    suspend fun skipPreviousSuspending() {
        withContext(Dispatchers.Main.immediate) {
            val ctrl = ensureConnected() ?: return@withContext
            if (ctrl.mediaItemCount == 0) {
                restoreQueueFromHistoryAndPlay(startIndex = 0)
                return@withContext
            }
            val cur = _state.value.currentTrack ?: currentQueue.getOrNull(ctrl.currentMediaItemIndex)
            // 仅非直播点播曲目支持「播放超过 5 秒先回退本首开头」；直播电台始终直接切上一台
            if (cur?.isLiveStream != true && ctrl.currentPosition > 5_000L) {
                ctrl.seekTo(0L)
                _state.update { it.copy(positionMs = 0L) }
                return@withContext
            }
            flushPodcastPositionIfNeeded()
            val targetIdx = if (ctrl.hasPreviousMediaItem()) {
                ctrl.previousMediaItemIndex
            } else {
                (ctrl.mediaItemCount - 1).coerceAtLeast(0)
            }
            jumpToIndexAndPlay(ctrl, targetIdx)
        }
    }

    fun skipToQueueIndex(index: Int) {
        scope.launch {
            val ctrl = ensureConnected() ?: return@launch
            if (index in 0 until ctrl.mediaItemCount) {
                flushPodcastPositionIfNeeded()
                jumpToIndexAndPlay(ctrl, index)
            }
        }
    }

    private suspend fun jumpToIndexAndPlay(ctrl: MediaController, targetIdx: Int) {
        val safeIdx = targetIdx.coerceIn(0, (ctrl.mediaItemCount - 1).coerceAtLeast(0))
        val targetTrack = currentQueue.getOrNull(safeIdx)
        if (targetTrack != null) {
            AudioCacheManager.isCurrentPlaybackLive = targetTrack.isLiveStream
            if (targetTrack.isLiveStream || targetTrack.isHls) {
                AudioCacheManager.registerLiveStream(targetTrack.mediaUri)
            }
            lastWidgetLyricLine = ""
            _state.update {
                it.copy(
                    currentTrack = targetTrack,
                    currentIndex = safeIdx,
                    durationMs = targetTrack.durationMs,
                    positionMs = 0L,
                    isPlaying = false,
                    isBuffering = true,
                    currentLyric = LyricDocument.EMPTY
                )
            }
            // 先把目标曲目名称与缓冲状态同步到小组件，避免切歌文字滞后
            syncWidgetStateNow()
        }

        if (targetTrack?.isLiveStream == true) {
            ctrl.seekToDefaultPosition(safeIdx)
        } else {
            ctrl.seekTo(safeIdx, 0L)
        }
        if (ctrl.playbackState == Player.STATE_IDLE || targetTrack?.isLiveStream == true) {
            ctrl.prepare()
        }
        ctrl.play()
    }

    private suspend fun restoreQueueFromHistoryAndPlay(startIndex: Int) {
        val restored = withContext(Dispatchers.IO) {
            val favs = dao.getFavoriteIdsOnce().toSet()
            dao.getRecentHistoryOnce(limit = 30).map { it.toTrack(it.trackId in favs) }
        }
        if (restored.isNotEmpty()) {
            val idx = startIndex.coerceIn(0, restored.lastIndex)
            playQueueSuspending(restored, idx)
        }
    }

    fun seekTo(positionMs: Long) {
        scope.launch {
            val ctrl = ensureConnected() ?: return@launch
            val safe = positionMs.coerceAtLeast(0L)
            ctrl.seekTo(safe)
            _state.update { it.copy(positionMs = safe) }
        }
    }

    fun cyclePlayMode() {
        val next = when (_state.value.playMode) {
            PlayMode.ORDER -> PlayMode.REPEAT_ONE
            PlayMode.REPEAT_ONE -> PlayMode.SHUFFLE
            PlayMode.SHUFFLE -> PlayMode.ORDER
        }
        val tip = when (next) {
            PlayMode.ORDER -> "已切换：列表循环"
            PlayMode.REPEAT_ONE -> "已切换：单曲循环"
            PlayMode.SHUFFLE -> "已切换：随机播放"
        }
        _playbackMessage.tryEmit(tip)
        scope.launch {
            prefsStore.setPlayMode(next)
            _state.update { it.copy(playMode = next) }
            ensureConnected()?.let { applyPlayModeToPlayer(it, next) }
        }
    }

    fun setSleepTimerMinutes(minutes: Int) {
        sleepTimerJob?.cancel()
        if (minutes <= 0) {
            _state.update { it.copy(sleepTimerRemainingMs = 0L) }
            return
        }
        val endTime = System.currentTimeMillis() + minutes * 60_000L
        _state.update { it.copy(sleepTimerRemainingMs = minutes * 60_000L) }
        sleepTimerJob = scope.launch {
            while (isActive) {
                val left = (endTime - System.currentTimeMillis()).coerceAtLeast(0L)
                _state.update { it.copy(sleepTimerRemainingMs = left) }
                if (left <= 0L) {
                    val cur = _state.value.currentTrack
                    if (cur?.isLiveStream == true) {
                        controller?.stop()
                    } else {
                        flushPodcastPositionIfNeeded()
                        controller?.pause()
                    }
                    break
                }
                delay(1_000L)
            }
        }
    }

    fun updateFavoriteFlagInState(trackId: String, isFav: Boolean) {
        currentQueue = currentQueue.map { if (it.id == trackId) it.copy(isFavorite = isFav) else it }
        _state.update { st ->
            st.copy(
                queue = currentQueue,
                currentTrack = st.currentTrack?.let { if (it.id == trackId) it.copy(isFavorite = isFav) else it }
            )
        }
    }

    private fun applyPlayModeToPlayer(ctrl: MediaController, mode: PlayMode) {
        when (mode) {
            PlayMode.ORDER -> {
                ctrl.shuffleModeEnabled = false
                ctrl.repeatMode = Player.REPEAT_MODE_ALL
            }
            PlayMode.REPEAT_ONE -> {
                ctrl.shuffleModeEnabled = false
                ctrl.repeatMode = Player.REPEAT_MODE_ONE
            }
            PlayMode.SHUFFLE -> {
                ctrl.shuffleModeEnabled = true
                ctrl.repeatMode = Player.REPEAT_MODE_ALL
            }
        }
    }

    private fun startPositionTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            var tickCount = 0
            while (isActive) {
                val ctrl = controller
                if (ctrl != null && ctrl.isConnected) {
                    val cur = _state.value.currentTrack
                    val pos = if (cur?.isLiveStream == true) {
                        if (ctrl.isPlaying) _state.value.positionMs + 250L else _state.value.positionMs
                    } else {
                        ctrl.currentPosition.coerceAtLeast(0L)
                    }
                    val dur = ctrl.duration.takeIf { it > 0 } ?: _state.value.durationMs
                    _state.update { it.copy(positionMs = pos, durationMs = dur) }

                    // 每 10 秒保存一次播客断点进度
                    tickCount++
                    if (tickCount % 40 == 0 && cur != null && cur.sourceType == TrackSourceType.PODCAST) {
                        withContext(Dispatchers.IO) {
                            dao.updateHistoryPosition(cur.id, pos, System.currentTimeMillis())
                        }
                    }

                    // 当活跃歌词变化时低频更新桌面小组件歌词行
                    val lyricDoc = _state.value.currentLyric
                    if (lyricDoc.isSynced) {
                        val idx = LrcParser.findActiveLineIndex(lyricDoc, pos)
                        val lineText = lyricDoc.lines.getOrNull(idx)?.text.orEmpty()
                        if (lineText.isNotBlank() && lineText != lastWidgetLyricLine) {
                            lastWidgetLyricLine = lineText
                            syncWidgetStateAsync(lineText)
                        }
                    }
                }
                delay(250L)
            }
        }
    }

    private fun stopPositionTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }

    private fun flushPodcastPositionIfNeeded() {
        val cur = _state.value.currentTrack ?: return
        if (cur.sourceType != TrackSourceType.PODCAST) return
        val pos = controller?.currentPosition?.takeIf { it > 0L } ?: _state.value.positionMs
        if (pos <= 0L) return
        scope.launch(Dispatchers.IO) {
            dao.updateHistoryPosition(cur.id, pos, System.currentTimeMillis())
        }
    }

    private fun loadLyricsFor(track: Track) {
        lyricLoadJob?.cancel()
        lastWidgetLyricLine = ""
        lyricLoadJob = scope.launch {
            val doc = lyricRepository.loadLyrics(track)
            if (_state.value.currentTrack?.id == track.id) {
                _state.update { it.copy(currentLyric = doc) }
            }
        }
    }

    private fun recordPlayHistoryPreservePos(track: Track) {
        scope.launch(Dispatchers.IO) {
            val existingPos = if (track.sourceType == TrackSourceType.PODCAST) {
                dao.getSavedPosition(track.id) ?: 0L
            } else 0L
            upsertHistoryInternal(track, existingPos)
        }
    }

    private fun recordPlayHistory(track: Track, savedPositionMs: Long) {
        scope.launch(Dispatchers.IO) {
            upsertHistoryInternal(track, savedPositionMs)
        }
    }

    private suspend fun upsertHistoryInternal(track: Track, savedPositionMs: Long) {
        dao.upsertHistory(
            PlayHistoryEntity(
                trackId = track.id,
                title = track.title,
                artist = track.artist,
                album = track.album,
                durationMs = track.durationMs,
                mediaUri = track.mediaUri,
                artworkUri = track.artworkUri,
                sourceType = track.sourceType.name,
                formatLabel = track.qualityBadge(),
                authHeader = track.authHeader,
                localFilePath = track.localFilePath,
                isLiveStream = track.isLiveStream,
                serverId = track.serverId,
                remoteItemId = track.remoteItemId,
                lastPositionMs = savedPositionMs,
                playedAtMillis = System.currentTimeMillis()
            )
        )
    }

    private fun syncWidgetStateAsync(lyricOverride: String? = null) {
        scope.launch {
            syncWidgetStateNow(lyricOverride)
        }
    }

    /**
     * 串行写入桌面小组件快照并通知 Glance 刷新，彻底杜绝并发乱序覆盖。
     */
    private suspend fun syncWidgetStateNow(lyricOverride: String? = null) {
        widgetSyncMutex.withLock {
            val st = _state.value
            val track = st.currentTrack ?: return
            withContext(Dispatchers.IO) {
                prefsStore.saveWidgetSnapshot(
                    title = track.title,
                    artist = track.artist,
                    lyric = lyricOverride ?: lastWidgetLyricLine.ifBlank { track.artist },
                    isPlaying = st.isPlaying,
                    isBuffering = st.isBuffering,
                    formatLabel = track.qualityBadge().ifBlank { track.sourceType.displayName }
                )
                MusicWidgetUpdater.refreshAll(appContext)
            }
        }
    }

    private suspend fun resolvePlaylistStreamIfNeeded(url: String): String {
        val lower = url.substringBefore('?').lowercase()
        if (!lower.endsWith(".pls") && !lower.endsWith(".m3u")) return url
        return withContext(Dispatchers.IO) {
            runCatching {
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 6_000
                    readTimeout = 6_000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "Mozilla/5.0 KKMusic/1.0")
                }
                conn.inputStream.bufferedReader().useLines { lines ->
                    lines.map { it.trim() }
                        .firstOrNull { line ->
                            line.startsWith("http://", true) ||
                                line.startsWith("https://", true) ||
                                line.startsWith("File1=", true)
                        }
                        ?.removePrefix("File1=")
                        ?.removePrefix("file1=")
                        ?.trim()
                        ?.takeIf { it.startsWith("http", true) }
                        ?: url
                }
            }.getOrDefault(url)
        }
    }

    private fun MediaItem.toFallbackTrack(): Track {
        val uriStr = localConfiguration?.uri?.toString().orEmpty()
        val extras = mediaMetadata.extras
        val isLive = extras?.getBoolean("is_live", false) ?: false
        val isHls = extras?.getBoolean("is_hls", false) ?: uriStr.contains(".m3u8", ignoreCase = true)
        val formatLabel = extras?.getString("format_label").orEmpty()
        return Track(
            id = mediaId.ifBlank { uriStr },
            title = mediaMetadata.title?.toString().orEmpty().ifBlank { "未知曲目" },
            artist = mediaMetadata.artist?.toString().orEmpty().ifBlank { "未知歌手" },
            album = mediaMetadata.albumTitle?.toString().orEmpty(),
            mediaUri = uriStr,
            artworkUri = mediaMetadata.artworkUri?.toString(),
            formatLabel = formatLabel,
            isLiveStream = isLive,
            isHls = isHls
        )
    }

    private fun Track.toMediaItem(): MediaItem {
        val extras = Bundle().apply {
            putString("track_id", id)
            putBoolean("is_live", isLiveStream)
            putBoolean("is_hls", isHls)
            putString("format_label", qualityBadge())
        }
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setArtworkUri(artworkUri?.let { Uri.parse(it) })
            .setExtras(extras)
            .build()
        val builder = MediaItem.Builder()
            .setMediaId(id)
            .setUri(Uri.parse(mediaUri))
            .setMediaMetadata(metadata)
        // 为非直播流设置稳定 CacheKey，使 Subsonic 随机 salt URL 也能 100% 命中 512MB 缓存
        if (!isLiveStream && !isHls && (mediaUri.startsWith("http://", true) || mediaUri.startsWith("https://", true))) {
            builder.setCustomCacheKey(id)
        }
        if (isHls || mediaUri.contains(".m3u8", ignoreCase = true)) {
            builder.setMimeType(MimeTypes.APPLICATION_M3U8)
        }
        return builder.build()
    }
}
