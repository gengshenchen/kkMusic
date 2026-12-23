package com.karl.kkmusic.ui.discover

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.karl.kkmusic.data.remote.AudiusClient
import com.karl.kkmusic.data.remote.PodcastRssClient
import com.karl.kkmusic.data.remote.catalog.CatalogSearchEngine
import com.karl.kkmusic.domain.model.CloudServerConfig
import com.karl.kkmusic.domain.model.CloudServerType
import com.karl.kkmusic.domain.model.PodcastFeedItem
import com.karl.kkmusic.domain.model.Track
import com.karl.kkmusic.ui.MusicViewModel
import com.karl.kkmusic.ui.components.AddToPlaylistDialog
import com.karl.kkmusic.ui.components.AlbumArtworkBox
import com.karl.kkmusic.ui.components.AudioEqualizerBars
import com.karl.kkmusic.ui.components.CloudServerEditorDialog
import com.karl.kkmusic.ui.components.EditorialPill
import com.karl.kkmusic.ui.components.EditorialSearchBar
import com.karl.kkmusic.ui.components.MusicIcons
import com.karl.kkmusic.ui.components.TrackRowItem
import com.karl.kkmusic.ui.components.formatDuration
import com.karl.kkmusic.ui.theme.LocalMusicColors

private enum class DiscoverSubTab(val label: String) {
    CATALOG("在线曲库"),
    PODCAST("播客"),
    CLOUD("私有云")
}

@Composable
fun DiscoverScreen(
    viewModel: MusicViewModel
) {
    val musicColors = LocalMusicColors.current
    var currentSubTab by rememberSaveable { mutableStateOf(DiscoverSubTab.CATALOG) }
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val trackPlaylistIds by viewModel.trackPlaylistIds.collectAsStateWithLifecycle()
    var trackForPlaylist by remember { mutableStateOf<Track?>(null) }

    trackForPlaylist?.let { target ->
        AddToPlaylistDialog(
            track = target,
            playlists = playlists,
            includedPlaylistIds = trackPlaylistIds[target.id].orEmpty(),
            onDismiss = { trackForPlaylist = null },
            onCreatePlaylist = { viewModel.createPlaylist(it) },
            onTogglePlaylist = { pl, currentlyIncluded ->
                if (currentlyIncluded) {
                    viewModel.removeTrackFromPlaylist(pl.id, target.id, pl.name)
                } else {
                    viewModel.addTrackToPlaylist(pl.id, pl.name, target)
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
    ) {
        Column(modifier = Modifier.padding(top = 16.dp, bottom = 10.dp)) {
            Text(
                text = "发现",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "OPEN CATALOG · PODCAST · PRIVATE CLOUD",
                style = musicColors.monoLabel,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // 清雅子导航
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(26.dp)
        ) {
            DiscoverSubTab.entries.forEach { tab ->
                val selected = tab == currentSubTab
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { currentSubTab = tab }
                        )
                        .padding(vertical = 4.dp)
                ) {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                        color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(5.dp))
                    Box(
                        modifier = Modifier
                            .size(width = if (selected) 18.dp else 0.dp, height = 1.8.dp)
                            .clip(CircleShape)
                            .background(musicColors.amberAccent)
                    )
                }
            }
        }

        HorizontalDivider(color = musicColors.hairline, thickness = 0.5.dp)

        when (currentSubTab) {
            DiscoverSubTab.CATALOG -> OpenCatalogTab(
                viewModel = viewModel,
                onAddToPlaylist = { trackForPlaylist = it }
            )
            DiscoverSubTab.PODCAST -> PodcastRssTab(viewModel = viewModel)
            DiscoverSubTab.CLOUD -> PrivateCloudTab(
                viewModel = viewModel,
                onAddToPlaylist = { trackForPlaylist = it }
            )
        }
    }
}

@Composable
private fun OpenCatalogTab(
    viewModel: MusicViewModel,
    onAddToPlaylist: (Track) -> Unit
) {
    val musicColors = LocalMusicColors.current
    val tracks by viewModel.openCatalogTracks.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoadingOpenCatalog.collectAsStateWithLifecycle()
    val searchSnapshot by viewModel.openCatalogSearchSnapshot.collectAsStateWithLifecycle()
    val searchHistory by viewModel.catalogSearchHistory.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()

    var selectedGenre by rememberSaveable { mutableStateOf("") }
    var searchText by rememberSaveable { mutableStateOf("") }
    var selectedSourceFilter by rememberSaveable { mutableStateOf("all") }

    LaunchedEffect(Unit) {
        if (tracks.isEmpty() && searchSnapshot == null) {
            viewModel.loadOpenCatalogTrending(selectedGenre)
        }
    }

    val activeSearch = searchSnapshot
    val displayedTracks = remember(tracks, activeSearch, selectedSourceFilter) {
        if (activeSearch == null) tracks
        else when (selectedSourceFilter) {
            "audius" -> tracks.filter { it.id.startsWith("audius:") }
            "openverse" -> tracks.filter { it.id.startsWith("ov:") }
            "archive" -> tracks.filter { it.id.startsWith("ia:") }
            else -> tracks
        }
    }

    val submitSearch = { raw: String ->
        val q = raw.trim()
        if (q.isNotBlank()) {
            searchText = q
            selectedGenre = "__search__"
            selectedSourceFilter = "all"
            viewModel.searchOpenCatalog(q)
        } else {
            selectedGenre = ""
            selectedSourceFilter = "all"
            viewModel.clearCatalogSearch("")
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "catalog_search") {
            EditorialSearchBar(
                value = searchText,
                onValueChange = { searchText = it },
                placeholder = "",
                trailingActionLabel = "搜索",
                onTrailingAction = { submitSearch(searchText) },
                onClear = {
                    selectedGenre = ""
                    selectedSourceFilter = "all"
                    viewModel.clearCatalogSearch("")
                }
            )
        }

        // 搜索历史：非搜索态且有记录时展示，点击直接开搜
        if (activeSearch == null && searchHistory.isNotEmpty()) {
            item(key = "catalog_history") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "最近搜索",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "清空",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { viewModel.clearCatalogSearchHistory() }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items(searchHistory, key = { "hist_$it" }) { term ->
                            EditorialPill(
                                label = term,
                                selected = false,
                                onClick = { submitSearch(term) }
                            )
                        }
                    }
                }
            }
        }

        item(key = "catalog_genres") {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(AudiusClient.CURATED_GENRES, key = { it.first }) { (genreKey, label) ->
                    EditorialPill(
                        label = label,
                        selected = activeSearch == null && selectedGenre == genreKey,
                        onClick = {
                            selectedGenre = genreKey
                            selectedSourceFilter = "all"
                            searchText = ""
                            viewModel.loadOpenCatalogTrending(genreKey)
                        }
                    )
                }
            }
        }

        // 搜索态下实时展示各开放曲库（Audius / Jamendo / Archive）的并发响应进度与分源筛选
        if (activeSearch != null && activeSearch.sourceStates.isNotEmpty()) {
            item(key = "catalog_source_filters") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item(key = "src_all") {
                        EditorialPill(
                            label = "全部 (${tracks.size})",
                            selected = selectedSourceFilter == "all",
                            onClick = { selectedSourceFilter = "all" }
                        )
                    }
                    items(activeSearch.sourceStates, key = { it.first.id }) { (src, state) ->
                        val chipLabel = when (state) {
                            is CatalogSearchEngine.SourceState.Loading -> "${src.displayName} …"
                            is CatalogSearchEngine.SourceState.Done -> "${src.displayName} ${state.count}"
                            is CatalogSearchEngine.SourceState.Failed -> "${src.displayName} ${state.reason}"
                        }
                        EditorialPill(
                            label = chipLabel,
                            selected = selectedSourceFilter == src.id,
                            onClick = {
                                selectedSourceFilter = if (selectedSourceFilter == src.id) "all" else src.id
                            }
                        )
                    }
                }
            }
        }

        item(key = "catalog_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    val sectionTitle = when {
                        activeSearch != null -> "搜索「${activeSearch.query}」"
                        else -> AudiusClient.CURATED_GENRES.firstOrNull { it.first == selectedGenre }?.second ?: "开放曲库"
                    }
                    Text(
                        text = "$sectionTitle · ${displayedTracks.size} 首",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = when {
                            activeSearch?.fromCache == true -> "三源聚合 · 缓存秒出"
                            activeSearch != null && !activeSearch.isComplete -> "Audius · Jamendo · Archive 并发搜索中…"
                            else -> "Audius · Jamendo · Archive 三开放曲库"
                        },
                        style = musicColors.monoLabel,
                        color = musicColors.badgeText
                    )
                }
                if (displayedTracks.isNotEmpty()) {
                    TextButton(onClick = { viewModel.playback.playQueue(displayedTracks, 0) }) {
                        Text("播放全部", color = musicColors.amberAccent)
                    }
                }
            }
        }

        if (isLoading && displayedTracks.isNotEmpty()) {
            item(key = "catalog_refresh_bar") {
                LinearProgressIndicator(
                    color = musicColors.amberAccent,
                    trackColor = musicColors.hairline,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.8.dp)
                )
            }
        }

        if (isLoading && displayedTracks.isEmpty()) {
            item(key = "catalog_loading") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(
                        strokeWidth = 1.8.dp,
                        color = musicColors.amberAccent,
                        modifier = Modifier.size(26.dp)
                    )
                    if (activeSearch != null) {
                        Text(
                            text = "正在并发搜索 Audius · Jamendo · Archive…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else if (displayedTracks.isEmpty()) {
            item(key = "catalog_empty") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val emptyMsg = when {
                        activeSearch?.allFailed == true -> "开放曲库暂时连接失败，请检查网络后重试"
                        activeSearch != null && selectedSourceFilter != "all" -> "该来源下没有匹配曲目，点「全部」可查看其他曲库结果"
                        else -> "暂无匹配曲目，试试切换流派或换个关键词"
                    }
                    Text(
                        text = emptyMsg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (activeSearch?.allFailed == true) {
                        TextButton(onClick = { viewModel.searchOpenCatalog(activeSearch.query) }) {
                            Text("重试", color = musicColors.amberAccent)
                        }
                    } else if (activeSearch != null && selectedSourceFilter != "all") {
                        TextButton(onClick = { selectedSourceFilter = "all" }) {
                            Text("查看全部来源", color = musicColors.amberAccent)
                        }
                    } else {
                        TextButton(
                            onClick = {
                                selectedGenre = ""
                                selectedSourceFilter = "all"
                                searchText = ""
                                viewModel.clearCatalogSearch("")
                            }
                        ) {
                            Text("回到本周热门", color = musicColors.amberAccent)
                        }
                    }
                }
            }
        } else {
            itemsIndexed(displayedTracks, key = { _, t -> t.id }) { idx, track ->
                TrackRowItem(
                    track = track,
                    isActive = playbackState.currentTrack?.id == track.id,
                    isPlaying = playbackState.isPlaying,
                    isBuffering = playbackState.isBuffering,
                    onClick = { viewModel.playback.playQueue(displayedTracks, idx) },
                    onToggleFavorite = { viewModel.toggleFavorite(track) },
                    onAddToPlaylist = { onAddToPlaylist(track) },
                    showBottomDivider = idx < displayedTracks.lastIndex
                )
            }
        }
    }
}

@Composable
private fun PrivateCloudTab(
    viewModel: MusicViewModel,
    onAddToPlaylist: (Track) -> Unit
) {
    val musicColors = LocalMusicColors.current
    val servers by viewModel.cloudServers.collectAsStateWithLifecycle()
    val cloudTracks by viewModel.activeCloudTracks.collectAsStateWithLifecycle()
    val webDavListing by viewModel.webDavListing.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoadingCloud.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()

    var editingServer by remember { mutableStateOf<CloudServerConfig?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var activeServer by remember { mutableStateOf<CloudServerConfig?>(null) }
    var subsonicSearch by rememberSaveable { mutableStateOf("") }
    val webDavBackStack = remember { mutableStateListOf<String>() }

    BackHandler(enabled = activeServer != null) {
        if (webDavBackStack.size > 1 && activeServer != null) {
            webDavBackStack.removeAt(webDavBackStack.lastIndex)
            viewModel.openWebDavFolder(activeServer!!, webDavBackStack.last())
        } else {
            activeServer = null
            webDavBackStack.clear()
        }
    }

    if (showAddDialog || editingServer != null) {
        CloudServerEditorDialog(
            initial = editingServer,
            onDismiss = {
                showAddDialog = false
                editingServer = null
            },
            onSave = { config ->
                viewModel.saveCloudServer(config)
                showAddDialog = false
                editingServer = null
            }
        )
    }

    val opened = activeServer
    if (opened != null) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        if (webDavBackStack.size > 1) {
                            webDavBackStack.removeAt(webDavBackStack.lastIndex)
                            viewModel.openWebDavFolder(opened, webDavBackStack.last())
                        } else {
                            activeServer = null
                            webDavBackStack.clear()
                        }
                    },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = opened.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = webDavListing?.currentUrl ?: opened.baseUrl,
                        style = musicColors.monoLabel,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (cloudTracks.isNotEmpty()) {
                    TextButton(onClick = { viewModel.playback.playQueue(cloudTracks, 0) }) {
                        Text("播放全部", color = musicColors.amberAccent)
                    }
                }
            }

            if (opened.type == CloudServerType.SUBSONIC) {
                EditorialSearchBar(
                    value = subsonicSearch,
                    onValueChange = { subsonicSearch = it },
                    placeholder = "",
                    trailingActionLabel = "搜索",
                    onTrailingAction = { viewModel.searchSubsonic(opened, subsonicSearch) },
                    onClear = { viewModel.testAndLoadCloudServer(opened) },
                    modifier = Modifier.padding(bottom = 10.dp)
                )
            }

            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        strokeWidth = 1.8.dp,
                        color = musicColors.amberAccent,
                        modifier = Modifier.size(26.dp)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp)
                ) {
                    val folders = webDavListing?.folders.orEmpty()
                    if (folders.isNotEmpty()) {
                        items(folders, key = { it.resolvedUrl }) { dir ->
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            webDavBackStack.add(dir.resolvedUrl)
                                            viewModel.openWebDavFolder(opened, dir.resolvedUrl)
                                        }
                                        .padding(horizontal = 6.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = MusicIcons.FolderOutline,
                                        contentDescription = null,
                                        tint = musicColors.amberAccent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = dir.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Icon(
                                        imageVector = MusicIcons.ChevronRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                HorizontalDivider(
                                    color = musicColors.hairline.copy(alpha = 0.7f),
                                    thickness = 0.5.dp,
                                    modifier = Modifier.padding(start = 38.dp)
                                )
                            }
                        }
                    }

                    if (cloudTracks.isEmpty() && folders.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 36.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "当前目录或搜索结果暂无音频",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        itemsIndexed(cloudTracks, key = { _, t -> t.id }) { idx, track ->
                            TrackRowItem(
                                track = track,
                                isActive = playbackState.currentTrack?.id == track.id,
                                isPlaying = playbackState.isPlaying,
                                isBuffering = playbackState.isBuffering,
                                onClick = { viewModel.playback.playQueue(cloudTracks, idx) },
                                onToggleFavorite = { viewModel.toggleFavorite(track) },
                                onAddToPlaylist = { onAddToPlaylist(track) },
                                showBottomDivider = idx < cloudTracks.lastIndex
                            )
                        }
                    }
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "我的私有音乐服务器",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = { showAddDialog = true }) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        tint = musicColors.amberAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text("添加私有云", color = musicColors.amberAccent)
                }
            }
        }

        if (servers.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.6.dp, musicColors.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "把你的 NAS / 私人云变成无损音乐库",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "原生支持 Navidrome / OpenSubsonic（原码流直连、搜索与远程歌词）及 WebDAV（群晖、飞牛 fnOS、Alist、Nextcloud），配合 512MB 稳定边听边缓存。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(onClick = { showAddDialog = true }) {
                            Text("配置私有云")
                        }
                    }
                }
            }
        } else {
            items(servers, key = { it.id }) { server ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.6.dp, musicColors.cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            activeServer = server
                            subsonicSearch = ""
                            webDavBackStack.clear()
                            val rootUrl = server.baseUrl.trimEnd('/') +
                                if (server.subPath.isBlank() || server.subPath == "/") "/" else "/${server.subPath.trim('/')}/"
                            webDavBackStack.add(rootUrl)
                            viewModel.testAndLoadCloudServer(server)
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = server.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (server.type == CloudServerType.SUBSONIC) "SUBSONIC" else "WEBDAV",
                                    style = musicColors.monoLabel,
                                    color = musicColors.badgeText
                                )
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = server.baseUrl,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { editingServer = server },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "编辑",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        IconButton(
                            onClick = { viewModel.deleteCloudServer(server.id) },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "删除",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PodcastRssTab(viewModel: MusicViewModel) {
    val musicColors = LocalMusicColors.current
    val feeds by viewModel.podcastFeeds.collectAsStateWithLifecycle()
    val episodes by viewModel.activePodcastEpisodes.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoadingPodcast.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()

    var rssInput by rememberSaveable { mutableStateOf("") }
    var openedFeed by remember { mutableStateOf<PodcastFeedItem?>(null) }

    BackHandler(enabled = openedFeed != null) {
        openedFeed = null
    }

    val activeFeed = openedFeed
    if (activeFeed != null) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { openedFeed = null }, modifier = Modifier.size(34.dp)) {
                    Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activeFeed.title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = activeFeed.author.ifBlank { "RSS 播客 · 自动断点续播" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider(color = musicColors.hairline, thickness = 0.5.dp)

            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        strokeWidth = 1.8.dp,
                        color = musicColors.amberAccent,
                        modifier = Modifier.size(26.dp)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp)
                ) {
                    itemsIndexed(episodes, key = { idx, ep -> "${ep.guid}_$idx" }) { idx, ep ->
                        val track = remember(ep) { ep.toTrack() }
                        val isActive = playbackState.currentTrack?.id == track.id
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isActive) musicColors.badgeBg.copy(alpha = 0.55f) else Color.Transparent)
                                    .clickable {
                                        viewModel.playback.playQueue(episodes.map { it.toTrack() }, idx)
                                    }
                                    .padding(horizontal = 6.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ep.title,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = if (isActive) FontWeight.Medium else FontWeight.Normal,
                                        color = if (isActive) musicColors.amberAccent else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = buildString {
                                            if (ep.pubDateText.isNotBlank()) append(ep.pubDateText)
                                            if (ep.durationMs > 0L) {
                                                if (isNotEmpty()) append(" · ")
                                                append(formatDuration(ep.durationMs))
                                            }
                                        }.ifBlank { "点击收听（自动记忆断点）" },
                                        style = musicColors.monoLabel,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                when {
                                    isActive && playbackState.isBuffering -> CircularProgressIndicator(
                                        strokeWidth = 1.8.dp,
                                        color = musicColors.amberAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    isActive && playbackState.isPlaying -> AudioEqualizerBars(
                                        isPlaying = true,
                                        barCount = 3,
                                        barWidth = 2.2.dp,
                                        maxHeight = 14.dp,
                                        color = musicColors.amberAccent
                                    )
                                    else -> Icon(
                                        imageVector = MusicIcons.Play,
                                        contentDescription = "播放",
                                        tint = musicColors.amberAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            if (idx < episodes.lastIndex) {
                                HorizontalDivider(
                                    color = musicColors.hairline.copy(alpha = 0.7f),
                                    thickness = 0.5.dp
                                )
                            }
                        }
                    }
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            EditorialSearchBar(
                value = rssInput,
                onValueChange = { rssInput = it },
                placeholder = "",
                trailingActionLabel = "订阅",
                onTrailingAction = {
                    if (rssInput.trim().startsWith("http") && !isLoading) {
                        viewModel.subscribePodcastRss(rssInput)
                        rssInput = ""
                    }
                }
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "公开播客精选",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PodcastRssClient.STARTER_FEEDS.forEach { (title, _, url) ->
                        EditorialPill(
                            label = title,
                            selected = feeds.any { it.feedUrl == url },
                            onClick = { viewModel.subscribePodcastRss(url) }
                        )
                    }
                }
            }
        }

        if (isLoading) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        strokeWidth = 1.8.dp,
                        color = musicColors.amberAccent,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }

        item {
            Column {
                Text(
                    text = "已订阅播客 (${feeds.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
                HorizontalDivider(color = musicColors.hairline, thickness = 0.5.dp)
            }
        }

        if (feeds.isEmpty()) {
            item {
                Text(
                    text = "直接拉取开源 RSS，无平台贴片广告，播放期间自动记忆断点。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 10.dp)
                )
            }
        } else {
            itemsIndexed(feeds, key = { _, it -> it.id }) { idx, feed ->
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                openedFeed = feed
                                viewModel.loadPodcastEpisodes(feed)
                            }
                            .padding(horizontal = 4.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AlbumArtworkBox(
                            artworkUri = feed.artworkUrl,
                            titleFallback = feed.title,
                            size = 48.dp,
                            cornerRadius = 6.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = feed.title,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = feed.author.ifBlank { feed.feedUrl },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { viewModel.deletePodcastFeed(feed.id) },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "取消订阅",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    if (idx < feeds.lastIndex) {
                        HorizontalDivider(
                            color = musicColors.hairline.copy(alpha = 0.7f),
                            thickness = 0.5.dp,
                            modifier = Modifier.padding(start = 64.dp)
                        )
                    }
                }
            }
        }
    }
}
