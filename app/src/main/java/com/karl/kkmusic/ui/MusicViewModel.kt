package com.karl.kkmusic.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.karl.kkmusic.KkMusicApp
import com.karl.kkmusic.data.local.CloudServerEntity
import com.karl.kkmusic.data.local.FavoriteRadioEntity
import com.karl.kkmusic.data.local.FavoriteTrackEntity
import com.karl.kkmusic.data.local.PlaylistEntity
import com.karl.kkmusic.data.local.PlaylistTrackEntity
import com.karl.kkmusic.data.local.PodcastFeedEntity
import com.karl.kkmusic.data.remote.AudiusClient
import com.karl.kkmusic.data.remote.InternetArchiveClient
import com.karl.kkmusic.data.remote.WebDavListing
import com.karl.kkmusic.data.remote.catalog.CatalogRanking
import com.karl.kkmusic.data.remote.catalog.CatalogSearchEngine
import com.karl.kkmusic.domain.model.AlbumGroup
import com.karl.kkmusic.domain.model.ArtistGroup
import com.karl.kkmusic.domain.model.CloudServerConfig
import com.karl.kkmusic.domain.model.CloudServerType
import com.karl.kkmusic.domain.model.FolderGroup
import com.karl.kkmusic.domain.model.MusicThemeMode
import com.karl.kkmusic.domain.model.MusicUserPreferences
import com.karl.kkmusic.domain.model.PlaybackUiState
import com.karl.kkmusic.domain.model.PlaylistModel
import com.karl.kkmusic.domain.model.PodcastEpisodeItem
import com.karl.kkmusic.domain.model.PodcastFeedItem
import com.karl.kkmusic.domain.model.RadioStationItem
import com.karl.kkmusic.domain.model.Track
import com.karl.kkmusic.domain.model.TrackCommentItem
import com.karl.kkmusic.domain.model.TrackSourceType
import com.karl.kkmusic.playback.AudioCacheManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

class MusicViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as KkMusicApp
    private val dao = app.database.musicDao()
    private val prefsStore = app.preferencesStore
    val playback = app.playbackManager

    val preferences: StateFlow<MusicUserPreferences> = prefsStore.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MusicUserPreferences())

    val playbackState: StateFlow<PlaybackUiState> = playback.state

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    // 本地曲库
    private val _rawLocalTracks = MutableStateFlow<List<Track>>(emptyList())
    private val _isScanningLocal = MutableStateFlow(false)
    val isScanningLocal: StateFlow<Boolean> = _isScanningLocal.asStateFlow()

    val favoriteIds: StateFlow<Set<String>> = dao.observeFavoriteIds()
        .map { it.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val localTracks: StateFlow<List<Track>> = combine(_rawLocalTracks, favoriteIds) { tracks, favs ->
        tracks.map { it.copy(isFavorite = it.id in favs) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val albums: StateFlow<List<AlbumGroup>> = localTracks.map { list ->
        list.groupBy { it.album }
            .map { (album, items) ->
                AlbumGroup(
                    name = album,
                    artist = items.firstOrNull()?.artist ?: "未知歌手",
                    artworkUri = items.firstNotNullOfOrNull { it.artworkUri },
                    trackCount = items.size,
                    tracks = items
                )
            }
            .sortedByDescending { it.trackCount }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val artists: StateFlow<List<ArtistGroup>> = localTracks.map { list ->
        list.groupBy { it.artist }
            .map { (artist, items) ->
                ArtistGroup(
                    name = artist,
                    artworkUri = items.firstNotNullOfOrNull { it.artworkUri },
                    trackCount = items.size,
                    tracks = items
                )
            }
            .sortedByDescending { it.trackCount }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val folders: StateFlow<List<FolderGroup>> = localTracks.map { list ->
        list.groupBy { it.folderPath.ifBlank { "默认目录" } }
            .map { (path, items) ->
                FolderGroup(
                    folderName = File(path).name.ifBlank { path },
                    fullPath = path,
                    trackCount = items.size,
                    tracks = items
                )
            }
            .sortedByDescending { it.trackCount }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // 收藏、自建歌单与播放历史
    val favoriteTracks: StateFlow<List<Track>> = dao.observeFavorites()
        .map { list -> list.map { it.toTrack() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val playlists: StateFlow<List<PlaylistModel>> = combine(
        dao.observePlaylists(),
        dao.observeAllPlaylistTracks()
    ) { pls, allTracks ->
        val byPl = allTracks.groupBy { it.playlistId }
        pls.map { pl ->
            val tracks = byPl[pl.id].orEmpty()
            PlaylistModel(
                id = pl.id,
                name = pl.name,
                trackCount = tracks.size,
                coverUri = tracks.firstNotNullOfOrNull { it.artworkUri }
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** 记录每首歌当前已加入哪些自建歌单，用于在「加入歌单」弹窗中支持勾选与取消移出。 */
    val trackPlaylistIds: StateFlow<Map<String, Set<Long>>> = dao.observeAllPlaylistTracks()
        .map { rows ->
            rows.groupBy({ it.trackId }, { it.playlistId })
                .mapValues { it.value.toSet() }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val recentHistory: StateFlow<List<Track>> = combine(
        dao.observeRecentHistory(),
        favoriteIds
    ) { hist, favs ->
        hist.map { it.toTrack(it.trackId in favs) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // 私有云（Navidrome / OpenSubsonic & WebDAV）
    val cloudServers: StateFlow<List<CloudServerConfig>> = dao.observeCloudServers()
        .map { list -> list.map { it.toDomain() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _activeCloudTracks = MutableStateFlow<List<Track>>(emptyList())
    val activeCloudTracks: StateFlow<List<Track>> = combine(_activeCloudTracks, favoriteIds) { list, favs ->
        list.map { it.copy(isFavorite = it.id in favs) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _webDavListing = MutableStateFlow<WebDavListing?>(null)
    val webDavListing: StateFlow<WebDavListing?> = _webDavListing.asStateFlow()

    private val _isLoadingCloud = MutableStateFlow(false)
    val isLoadingCloud: StateFlow<Boolean> = _isLoadingCloud.asStateFlow()

    // 开放合法在线曲库（Audius Open Music API，含官方社区评论）
    private val _rawOpenCatalogTracks = MutableStateFlow<List<Track>>(emptyList())
    val openCatalogTracks: StateFlow<List<Track>> = combine(_rawOpenCatalogTracks, favoriteIds) { list, favs ->
        list.map { it.copy(isFavorite = it.id in favs) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _isLoadingOpenCatalog = MutableStateFlow(false)
    val isLoadingOpenCatalog: StateFlow<Boolean> = _isLoadingOpenCatalog.asStateFlow()
    private val _openCatalogSearchSnapshot = MutableStateFlow<CatalogSearchEngine.Snapshot?>(null)
    val openCatalogSearchSnapshot: StateFlow<CatalogSearchEngine.Snapshot?> = _openCatalogSearchSnapshot.asStateFlow()
    val catalogSearchHistory: StateFlow<List<String>> = prefsStore.catalogSearchHistoryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    private var openCatalogJob: Job? = null

    private val _trackComments = MutableStateFlow<List<TrackCommentItem>>(emptyList())
    val trackComments: StateFlow<List<TrackCommentItem>> = _trackComments.asStateFlow()
    private val _isLoadingComments = MutableStateFlow(false)
    val isLoadingComments: StateFlow<Boolean> = _isLoadingComments.asStateFlow()
    private val _commentsError = MutableStateFlow<String?>(null)
    val commentsError: StateFlow<String?> = _commentsError.asStateFlow()
    private var commentsLoadedTrackId: String? = null
    private var commentsJob: Job? = null

    // 开源网络电台（Radio Browser）
    val favoriteRadios: StateFlow<List<RadioStationItem>> = dao.observeFavoriteRadios()
        .map { list -> list.map { it.toDomain() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _radioStations = MutableStateFlow<List<RadioStationItem>>(emptyList())
    val radioStations: StateFlow<List<RadioStationItem>> = combine(
        _radioStations,
        favoriteRadios
    ) { stations, favs ->
        val favSet = favs.map { it.uuid }.toSet()
        stations.map { it.copy(isFavorite = it.uuid in favSet) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _isLoadingRadio = MutableStateFlow(false)
    val isLoadingRadio: StateFlow<Boolean> = _isLoadingRadio.asStateFlow()
    private var radioLoadJob: Job? = null

    // 开源播客 RSS
    val podcastFeeds: StateFlow<List<PodcastFeedItem>> = dao.observePodcastFeeds()
        .map { list -> list.map { it.toDomain() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _activePodcastEpisodes = MutableStateFlow<List<PodcastEpisodeItem>>(emptyList())
    val activePodcastEpisodes: StateFlow<List<PodcastEpisodeItem>> = _activePodcastEpisodes.asStateFlow()

    private val _isLoadingPodcast = MutableStateFlow(false)
    val isLoadingPodcast: StateFlow<Boolean> = _isLoadingPodcast.asStateFlow()

    // 音频流缓存统计
    private val _cacheSizeMb = MutableStateFlow(0.0)
    val cacheSizeMb: StateFlow<Double> = _cacheSizeMb.asStateFlow()

    init {
        viewModelScope.launch { playback.ensureConnected() }
        viewModelScope.launch {
            playback.playbackMessage.collect { msg ->
                _statusBanner.value = msg
            }
        }
        refreshCacheSize()
    }

    fun scanLocalAudio() {
        if (_isScanningLocal.value) return
        viewModelScope.launch {
            _isScanningLocal.value = true
            try {
                val minSec = preferences.value.minDurationSeconds
                val favs = favoriteIds.value
                val scanned = app.localScanner.scanTracks(minSec, favs)
                _rawLocalTracks.value = scanned
            } finally {
                _isScanningLocal.value = false
            }
        }
    }

    fun toggleFavorite(track: Track) {
        viewModelScope.launch(Dispatchers.IO) {
            val currentlyFav = track.id in favoriteIds.value
            if (currentlyFav) {
                dao.deleteFavorite(track.id)
                playback.updateFavoriteFlagInState(track.id, false)
                _statusBanner.value = "已取消收藏「${track.title}」"
            } else {
                dao.upsertFavorite(FavoriteTrackEntity.fromTrack(track))
                playback.updateFavoriteFlagInState(track.id, true)
                _statusBanner.value = "已收藏「${track.title}」"
            }
        }
    }

    fun createPlaylist(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertPlaylist(PlaylistEntity(name = clean, createdAtMillis = System.currentTimeMillis()))
            _statusBanner.value = "已创建歌单「$clean」"
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.deleteAllTracksOfPlaylist(playlistId)
            dao.deletePlaylist(playlistId)
            _statusBanner.value = "已删除歌单"
        }
    }

    fun addTrackToPlaylist(playlistId: Long, playlistName: String, track: Track) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertPlaylistTrack(PlaylistTrackEntity.fromTrack(playlistId, track))
            _statusBanner.value = "已加入歌单「$playlistName」"
        }
    }

    fun removeTrackFromPlaylist(playlistId: Long, trackId: String, playlistName: String? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.removeTrackFromPlaylist(playlistId, trackId)
            if (!playlistName.isNullOrBlank()) {
                _statusBanner.value = "已从歌单「$playlistName」移出"
            }
        }
    }

    fun observeTracksOfPlaylist(playlistId: Long): StateFlow<List<Track>> {
        return combine(dao.observePlaylistTracks(playlistId), favoriteIds) { list, favs ->
            list.map { it.toTrack(it.trackId in favs) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    }

    // 私有云服务操作
    fun saveCloudServer(config: CloudServerConfig) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertCloudServer(CloudServerEntity.fromDomain(config))
            _statusBanner.value = "已保存私有云「${config.name}」"
        }
    }

    fun deleteCloudServer(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.deleteCloudServer(id)
            _statusBanner.value = "已移除私有云配置"
        }
    }

    fun testAndLoadCloudServer(server: CloudServerConfig) {
        viewModelScope.launch {
            _isLoadingCloud.value = true
            _webDavListing.value = null
            _activeCloudTracks.value = emptyList()
            try {
                when (server.type) {
                    CloudServerType.SUBSONIC -> {
                        val res = app.subsonicClient.fetchLibrarySongs(server, size = 120, favoriteIds = favoriteIds.value)
                        res.onSuccess { songs ->
                            _activeCloudTracks.value = songs
                            _statusBanner.value = "已加载 ${server.name}（${songs.size} 首）"
                        }.onFailure { err ->
                            _statusBanner.value = "连接失败：${err.message}"
                        }
                    }
                    CloudServerType.WEBDAV -> {
                        val res = app.webDavClient.listDirectory(server, favoriteIds = favoriteIds.value)
                        res.onSuccess { listing ->
                            _webDavListing.value = listing
                            _activeCloudTracks.value = listing.tracks
                            _statusBanner.value = "已打开 ${server.name}（${listing.folders.size} 目录 / ${listing.tracks.size} 音频）"
                        }.onFailure { err ->
                            _statusBanner.value = "WebDAV 连接失败：${err.message}"
                        }
                    }
                }
            } finally {
                _isLoadingCloud.value = false
            }
        }
    }

    fun openWebDavFolder(server: CloudServerConfig, folderUrl: String) {
        viewModelScope.launch {
            _isLoadingCloud.value = true
            try {
                app.webDavClient.listDirectory(server, directoryUrl = folderUrl, favoriteIds = favoriteIds.value)
                    .onSuccess { listing ->
                        _webDavListing.value = listing
                        _activeCloudTracks.value = listing.tracks
                    }
                    .onFailure { err ->
                        _statusBanner.value = "读取目录失败：${err.message}"
                    }
            } finally {
                _isLoadingCloud.value = false
            }
        }
    }

    fun searchSubsonic(server: CloudServerConfig, query: String) {
        if (query.isBlank()) {
            testAndLoadCloudServer(server)
            return
        }
        viewModelScope.launch {
            _isLoadingCloud.value = true
            try {
                app.subsonicClient.searchSongs(server, query, favoriteIds.value)
                    .onSuccess { _activeCloudTracks.value = it }
                    .onFailure { _statusBanner.value = "搜索失败：${it.message}" }
            } finally {
                _isLoadingCloud.value = false
            }
        }
    }

    fun removeCatalogSearchHistory(query: String) {
        viewModelScope.launch(Dispatchers.IO) {
            prefsStore.removeCatalogSearchHistory(query)
        }
    }

    fun clearCatalogSearchHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            prefsStore.clearCatalogSearchHistory()
        }
    }

    fun clearCatalogSearch(reloadGenre: String = "") {
        openCatalogJob?.cancel()
        _openCatalogSearchSnapshot.value = null
        loadOpenCatalogTrending(reloadGenre)
    }

    // 开放合法在线曲库（Audius + Openverse/Jamendo + Internet Archive 并发流式聚合）
    fun loadOpenCatalogTrending(genre: String = "") {
        openCatalogJob?.cancel()
        _openCatalogSearchSnapshot.value = null
        _rawOpenCatalogTracks.value = emptyList()
        openCatalogJob = viewModelScope.launch {
            _isLoadingOpenCatalog.value = true
            try {
                val favs = favoriteIds.value
                when (genre) {
                    InternetArchiveClient.PRESET_CHINESE_CLASSICS,
                    InternetArchiveClient.PRESET_MINNAN_OLDIES,
                    InternetArchiveClient.PRESET_GUOFENG -> {
                        val audiusQuery = when (genre) {
                            InternetArchiveClient.PRESET_CHINESE_CLASSICS -> "周杰伦"
                            InternetArchiveClient.PRESET_MINNAN_OLDIES -> "邓丽君"
                            else -> "古筝"
                        }
                        emitDualTracksProgressively(
                            queryForRank = audiusQuery,
                            primaryFetch = { app.audiusClient.searchTracks(audiusQuery, limit = 20, favoriteIds = favs) },
                            secondaryFetch = { app.archiveClient.fetchCuratedPreset(genre, favoriteIds = favs) }
                        )
                    }
                    "Classical" -> {
                        emitDualTracksProgressively(
                            queryForRank = "",
                            primaryFetch = { app.audiusClient.fetchTrending(genre = "Classical", favoriteIds = favs) },
                            secondaryFetch = {
                                app.archiveClient.fetchCuratedPreset(
                                    InternetArchiveClient.PRESET_CLASSICAL,
                                    favoriteIds = favs
                                )
                            }
                        )
                    }
                    "Lo-Fi", "Pop", "Electronic", "Jazz", "Acoustic", "Ambient", "R&B/Soul", "Rock", "Folk" -> {
                        val openverseQuery = when (genre) {
                            "R&B/Soul" -> "rnb soul"
                            else -> genre.lowercase()
                        }
                        emitDualTracksProgressively(
                            queryForRank = "",
                            primaryFetch = { app.audiusClient.fetchTrending(genre = genre, favoriteIds = favs) },
                            secondaryFetch = { app.openverseClient.searchTracks(openverseQuery, pageSize = 15) }
                        )
                    }
                    else -> {
                        app.audiusClient.fetchTrending(genre = genre, favoriteIds = favs)
                            .onSuccess { _rawOpenCatalogTracks.value = it }
                            .onFailure { _statusBanner.value = "在线曲库加载失败：${it.message}" }
                    }
                }
            } finally {
                _isLoadingOpenCatalog.value = false
            }
        }
    }

    private suspend fun emitDualTracksProgressively(
        queryForRank: String,
        primaryFetch: suspend () -> Result<List<Track>>,
        secondaryFetch: suspend () -> Result<List<Track>>
    ) {
        val mutex = Mutex()
        var firstList: List<Track>? = null
        var secondList: List<Track>? = null
        var anyFailure: Throwable? = null

        coroutineScope {
            launch {
                val res = primaryFetch()
                mutex.withLock {
                    res.onSuccess { firstList = it }.onFailure { anyFailure = it }
                    val merged = CatalogRanking.mergeRankDedupe(
                        queryForRank,
                        listOfNotNull(firstList, secondList)
                    )
                    if (merged.isNotEmpty()) _rawOpenCatalogTracks.value = merged
                }
            }
            launch {
                val res = secondaryFetch()
                mutex.withLock {
                    res.onSuccess { secondList = it }.onFailure { if (anyFailure == null) anyFailure = it }
                    val merged = CatalogRanking.mergeRankDedupe(
                        queryForRank,
                        listOfNotNull(firstList, secondList)
                    )
                    if (merged.isNotEmpty()) _rawOpenCatalogTracks.value = merged
                }
            }
        }
        if (firstList.isNullOrEmpty() && secondList.isNullOrEmpty() && anyFailure != null) {
            _statusBanner.value = "在线曲库加载失败：${anyFailure?.message}"
        }
    }

    fun searchOpenCatalog(query: String) {
        val clean = app.catalogSearchEngine.normalizeQuery(query)
        if (clean.isBlank()) {
            clearCatalogSearch()
            return
        }
        openCatalogJob?.cancel()
        viewModelScope.launch(Dispatchers.IO) {
            prefsStore.addCatalogSearchHistory(clean)
        }
        if (app.catalogSearchEngine.cachedSnapshot(clean) == null) {
            // 非命中缓存时立刻清空上次结果，绝不残留旧列表
            _rawOpenCatalogTracks.value = emptyList()
        }
        openCatalogJob = viewModelScope.launch {
            _isLoadingOpenCatalog.value = true
            try {
                app.catalogSearchEngine.search(clean).collect { snap ->
                    _openCatalogSearchSnapshot.value = snap
                    _rawOpenCatalogTracks.value = snap.tracks
                    _isLoadingOpenCatalog.value = !snap.isComplete
                    if (snap.allFailed) {
                        _statusBanner.value = "在线曲库暂不可用，请检查网络后重试"
                    }
                }
            } finally {
                _isLoadingOpenCatalog.value = false
            }
        }
    }

    fun loadCommentsForTrack(track: Track, forceRefresh: Boolean = false) {
        if (track.sourceType != TrackSourceType.OPEN_CATALOG || track.remoteItemId.isBlank()) {
            _trackComments.value = emptyList()
            _commentsError.value = null
            commentsLoadedTrackId = null
            return
        }
        if (!forceRefresh && commentsLoadedTrackId == track.remoteItemId && _commentsError.value == null) {
            return
        }
        commentsJob?.cancel()
        commentsJob = viewModelScope.launch {
            _isLoadingComments.value = true
            _commentsError.value = null
            if (commentsLoadedTrackId != track.remoteItemId) {
                _trackComments.value = emptyList()
            }
            try {
                app.audiusClient.fetchTrackComments(track.remoteItemId)
                    .onSuccess { list ->
                        commentsLoadedTrackId = track.remoteItemId
                        _trackComments.value = list
                    }
                    .onFailure { err ->
                        _commentsError.value = err.message ?: "评论加载失败"
                    }
            } finally {
                _isLoadingComments.value = false
            }
        }
    }

    // 开源网络收音机操作（支持闽南语/福建/台湾实测精选秒开 + 远端实时聚合）
    fun loadRadioByTag(tag: String) {
        radioLoadJob?.cancel()
        val favUuids = favoriteRadios.value.map { it.uuid }.toSet()
        // 闽南语/福建/台湾专区先同步展示实测可用精选，做到 0ms 秒开，再后台合并远端社区新台
        val instantSeed = when (tag) {
            com.karl.kkmusic.data.remote.RadioBrowserClient.TAG_HOKKIEN_FEATURED ->
                com.karl.kkmusic.data.remote.RadioBrowserClient.CURATED_HOKKIEN
            com.karl.kkmusic.data.remote.RadioBrowserClient.TAG_FUJIAN_FEATURED ->
                com.karl.kkmusic.data.remote.RadioBrowserClient.CURATED_FUJIAN
            com.karl.kkmusic.data.remote.RadioBrowserClient.TAG_TAIWAN_FEATURED ->
                com.karl.kkmusic.data.remote.RadioBrowserClient.CURATED_TAIWAN
            else -> emptyList()
        }
        if (instantSeed.isNotEmpty()) {
            _radioStations.value = instantSeed.map { it.copy(isFavorite = it.uuid in favUuids) }
        }
        radioLoadJob = viewModelScope.launch {
            _isLoadingRadio.value = true
            try {
                val res = app.radioClient.loadCuratedCategory(tag, favoriteUuids = favUuids)
                res.onSuccess { _radioStations.value = it }
                    .onFailure {
                        if (instantSeed.isEmpty()) {
                            _statusBanner.value = "电台加载失败：${it.message}"
                        }
                    }
            } finally {
                _isLoadingRadio.value = false
            }
        }
    }

    fun searchRadio(query: String) {
        if (query.isBlank()) return
        radioLoadJob?.cancel()
        _radioStations.value = emptyList()
        radioLoadJob = viewModelScope.launch {
            _isLoadingRadio.value = true
            try {
                val favUuids = favoriteRadios.value.map { it.uuid }.toSet()
                app.radioClient.searchByName(query, favoriteUuids = favUuids)
                    .onSuccess { _radioStations.value = it }
                    .onFailure { _statusBanner.value = "搜索电台失败：${it.message}" }
            } finally {
                _isLoadingRadio.value = false
            }
        }
    }

    fun addCustomRadioStation(
        name: String,
        regionNote: String,
        streamUrl: String,
        playImmediately: Boolean = true
    ) {
        val cleanName = name.trim()
        val cleanUrl = com.karl.kkmusic.data.remote.RadioBrowserClient.normalizeStreamUrl(streamUrl)
        if (cleanName.isBlank() || (!cleanUrl.startsWith("http://", true) && !cleanUrl.startsWith("https://", true))) {
            _statusBanner.value = "请输入有效的电台名称与直播流地址"
            return
        }
        val isHls = cleanUrl.contains(".m3u8", ignoreCase = true)
        val station = RadioStationItem(
            uuid = "custom_${System.currentTimeMillis()}",
            name = cleanName,
            streamUrl = cleanUrl,
            faviconUrl = null,
            country = regionNote.ifBlank { "自定义频点" },
            tags = if (isHls) "自定义,HLS" else "自定义,网络电台",
            bitrate = 0,
            codec = if (isHls) "HLS" else "LIVE",
            isHls = isHls,
            isFavorite = true
        )
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertFavoriteRadio(FavoriteRadioEntity.fromDomain(station))
            withContext(Dispatchers.Main) {
                _statusBanner.value = "已保存并收藏「$cleanName」"
                if (playImmediately) {
                    playback.playQueue(listOf(station.toTrack()), 0)
                }
            }
        }
    }

    fun toggleFavoriteRadio(station: RadioStationItem) {
        viewModelScope.launch(Dispatchers.IO) {
            val isFav = favoriteRadios.value.any { it.uuid == station.uuid }
            if (isFav) {
                dao.deleteFavoriteRadio(station.uuid)
                _statusBanner.value = "已取消收藏电台「${station.name}」"
            } else {
                dao.upsertFavoriteRadio(FavoriteRadioEntity.fromDomain(station))
                _statusBanner.value = "已收藏电台「${station.name}」"
            }
        }
    }

    // 开源播客 RSS 操作
    fun subscribePodcastRss(feedUrl: String) {
        val clean = feedUrl.trim()
        if (!clean.startsWith("http")) {
            _statusBanner.value = "请输入以 http:// 或 https:// 开头的有效 RSS 地址"
            return
        }
        viewModelScope.launch {
            _isLoadingPodcast.value = true
            try {
                val res = app.podcastClient.fetchFeed(clean)
                res.onSuccess { parsed ->
                    val savedId = withContext(Dispatchers.IO) {
                        val existing = dao.findPodcastFeedByUrl(clean)
                        dao.upsertPodcastFeed(
                            PodcastFeedEntity(
                                id = existing?.id ?: 0L,
                                title = parsed.feed.title,
                                author = parsed.feed.author,
                                feedUrl = clean,
                                artworkUrl = parsed.feed.artworkUrl,
                                description = parsed.feed.description,
                                addedAtMillis = existing?.addedAtMillis ?: System.currentTimeMillis()
                            )
                        )
                    }
                    _activePodcastEpisodes.value = parsed.episodes.map { it.copy(feedId = savedId) }
                    _statusBanner.value = "已订阅「${parsed.feed.title}」（${parsed.episodes.size} 期）"
                }.onFailure { err ->
                    _statusBanner.value = "订阅失败：${err.message}"
                }
            } finally {
                _isLoadingPodcast.value = false
            }
        }
    }

    fun loadPodcastEpisodes(feed: PodcastFeedItem) {
        viewModelScope.launch {
            _isLoadingPodcast.value = true
            try {
                app.podcastClient.fetchFeed(feed.feedUrl, feedId = feed.id)
                    .onSuccess { parsed -> _activePodcastEpisodes.value = parsed.episodes }
                    .onFailure { err -> _statusBanner.value = "刷新单集失败：${err.message}" }
            } finally {
                _isLoadingPodcast.value = false
            }
        }
    }

    fun deletePodcastFeed(feedId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.deletePodcastFeed(feedId)
            _statusBanner.value = "已取消订阅播客"
        }
    }

    // 偏好与缓存操作
    fun setThemeMode(mode: MusicThemeMode) {
        viewModelScope.launch { prefsStore.setThemeMode(mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch {
            prefsStore.setDynamicColor(enabled)
            com.karl.kkmusic.widget.MusicWidgetUpdater.refreshAll(app)
        }
    }

    fun setCoverTintEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsStore.setCoverTintEnabled(enabled) }
    }

    fun setMinDurationSeconds(sec: Int) {
        viewModelScope.launch {
            prefsStore.setMinDurationSeconds(sec)
            scanLocalAudio()
        }
    }

    fun adjustLyricOffset(deltaMs: Long) {
        viewModelScope.launch {
            val next = if (deltaMs == 0L) 0L else preferences.value.lyricOffsetMs + deltaMs
            prefsStore.setLyricOffsetMs(next)
        }
    }

    fun refreshCacheSize() {
        viewModelScope.launch(Dispatchers.IO) {
            val bytes = AudioCacheManager.getCacheSizeBytes(app)
            _cacheSizeMb.value = bytes / (1024.0 * 1024.0)
        }
    }

    fun clearAudioCache() {
        viewModelScope.launch(Dispatchers.IO) {
            AudioCacheManager.clearCache(app)
            _cacheSizeMb.value = 0.0
            _statusBanner.value = "已清空音频流缓存"
        }
    }

    fun consumeStatusBanner() {
        _statusBanner.value = null
    }
}
