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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.karl.kkmusic.data.remote.PodcastRssClient
import com.karl.kkmusic.data.remote.RadioBrowserClient
import com.karl.kkmusic.domain.model.CloudServerConfig
import com.karl.kkmusic.domain.model.CloudServerType
import com.karl.kkmusic.domain.model.PodcastFeedItem
import com.karl.kkmusic.domain.model.RadioStationItem
import com.karl.kkmusic.domain.model.Track
import com.karl.kkmusic.ui.MusicViewModel
import com.karl.kkmusic.ui.components.AddToPlaylistDialog
import com.karl.kkmusic.ui.components.AlbumArtworkBox
import com.karl.kkmusic.ui.components.CloudServerEditorDialog
import com.karl.kkmusic.ui.components.TrackRowItem
import com.karl.kkmusic.ui.components.formatDuration
import com.karl.kkmusic.ui.theme.LocalMusicColors

private enum class DiscoverSubTab(val label: String) {
    CLOUD("私有云"),
    RADIO("电台"),
    PODCAST("播客")
}

@Composable
fun DiscoverScreen(
    viewModel: MusicViewModel
) {
    val musicColors = LocalMusicColors.current
    var currentSubTab by rememberSaveable { mutableStateOf(DiscoverSubTab.CLOUD) }
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    var trackForPlaylist by remember { mutableStateOf<Track?>(null) }

    trackForPlaylist?.let { target ->
        AddToPlaylistDialog(
            track = target,
            playlists = playlists,
            onDismiss = { trackForPlaylist = null },
            onCreatePlaylist = { viewModel.createPlaylist(it) },
            onSelectPlaylist = { pl ->
                viewModel.addTrackToPlaylist(pl.id, pl.name, target)
                trackForPlaylist = null
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp)
    ) {
        Column(modifier = Modifier.padding(top = 14.dp, bottom = 8.dp)) {
            Text(
                text = "发现",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "私有云无损直连 · 全球零广告电台 · 开源播客 RSS",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // 清秀子导航
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp)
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
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .size(width = if (selected) 18.dp else 0.dp, height = 2.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }
        }

        HorizontalDivider(color = musicColors.hairline, thickness = 0.5.dp)

        when (currentSubTab) {
            DiscoverSubTab.CLOUD -> PrivateCloudTab(
                viewModel = viewModel,
                onAddToPlaylist = { trackForPlaylist = it }
            )
            DiscoverSubTab.RADIO -> RadioBrowserTab(viewModel = viewModel)
            DiscoverSubTab.PODCAST -> PodcastRssTab(viewModel = viewModel)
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
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (cloudTracks.isNotEmpty()) {
                    TextButton(onClick = { viewModel.playback.playQueue(cloudTracks, 0) }) {
                        Text("播放全部")
                    }
                }
            }

            if (opened.type == CloudServerType.SUBSONIC) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = subsonicSearch,
                        onValueChange = { subsonicSearch = it },
                        placeholder = { Text("搜索 Navidrome / Subsonic 曲库") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { viewModel.searchSubsonic(opened, subsonicSearch) }) {
                        Text("搜索")
                    }
                }
            }

            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val folders = webDavListing?.folders.orEmpty()
                    if (folders.isNotEmpty()) {
                        items(folders, key = { it.resolvedUrl }) { dir ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(0.5.dp, musicColors.cardBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        webDavBackStack.add(dir.resolvedUrl)
                                        viewModel.openWebDavFolder(opened, dir.resolvedUrl)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "◫",
                                        fontSize = 16.sp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = dir.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "›",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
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
                                onClick = { viewModel.playback.playQueue(cloudTracks, idx) },
                                onToggleFavorite = { viewModel.toggleFavorite(track) },
                                onAddToPlaylist = { onAddToPlaylist(track) }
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
                        modifier = Modifier.size(16.dp)
                    )
                    Text("添加私有云")
                }
            }
        }

        if (servers.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.6.dp, musicColors.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "把你的 NAS / 私人云变成无损云音乐",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "原生支持 Navidrome / OpenSubsonic（支持原码流、搜索与远程歌词）及 WebDAV（群晖、飞牛 fnOS、Alist、Nextcloud），配合 512MB 边听边缓存，出差地铁也能畅听。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(onClick = { showAddDialog = true }) {
                            Text("配置第一个私有云")
                        }
                    }
                }
            }
        } else {
            items(servers, key = { it.id }) { server ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.6.dp, musicColors.cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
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
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = server.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = musicColors.badgeBg
                                ) {
                                    Text(
                                        text = if (server.type == CloudServerType.SUBSONIC) "Subsonic" else "WebDAV",
                                        fontSize = 9.sp,
                                        color = musicColors.badgeText,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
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

@Composable
private fun RadioBrowserTab(viewModel: MusicViewModel) {
    val musicColors = LocalMusicColors.current
    val stations by viewModel.radioStations.collectAsStateWithLifecycle()
    val favoriteRadios by viewModel.favoriteRadios.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoadingRadio.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()

    var selectedTag by rememberSaveable { mutableStateOf(RadioBrowserClient.TAG_CHINA_FEATURED) }
    var searchText by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(Unit) {
        if (stations.isEmpty()) {
            viewModel.loadRadioByTag(selectedTag)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 10.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchText,
                    onValueChange = { searchText = it },
                    placeholder = { Text("搜索全球免费无广告电台（如 Jazz / BBC / Lofi）") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { viewModel.searchRadio(searchText) },
                    enabled = searchText.isNotBlank()
                ) {
                    Icon(imageVector = Icons.Default.Search, contentDescription = "搜索电台")
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(RadioBrowserClient.CURATED_TAGS) { (tagKey, label) ->
                    FilterChip(
                        selected = selectedTag == tagKey,
                        onClick = {
                            selectedTag = tagKey
                            searchText = ""
                            viewModel.loadRadioByTag(tagKey)
                        },
                        label = { Text(label) }
                    )
                }
            }
        }

        if (favoriteRadios.isNotEmpty()) {
            item {
                Text(
                    text = "我的收藏电台 (${favoriteRadios.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(favoriteRadios, key = { _, s -> "fav_${s.uuid}" }) { idx, st ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(0.5.dp, musicColors.cardBorder),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    viewModel.playback.playQueue(favoriteRadios.map { it.toTrack() }, idx)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "●",
                                    fontSize = 8.sp,
                                    color = musicColors.warmAccent
                                )
                                Text(
                                    text = st.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        if (isLoading) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
                }
            }
        } else if (stations.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "暂无匹配电台，请切换标签或检查网络",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            itemsIndexed(stations, key = { _, st -> st.uuid }) { idx, station ->
                RadioStationRow(
                    station = station,
                    isActive = playbackState.currentTrack?.id == "radio:${station.uuid}",
                    onPlay = {
                        viewModel.playback.playQueue(stations.map { it.toTrack() }, idx)
                    },
                    onToggleFavorite = { viewModel.toggleFavoriteRadio(station) }
                )
            }
        }
    }
}

@Composable
private fun RadioStationRow(
    station: RadioStationItem,
    isActive: Boolean,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val musicColors = LocalMusicColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        else MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.5.dp, musicColors.cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onPlay)
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AlbumArtworkBox(
                artworkUri = station.faviconUrl,
                titleFallback = station.name,
                size = 44.dp,
                cornerRadius = 10.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = station.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (isActive) FontWeight.Medium else FontWeight.Normal,
                    color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = musicColors.badgeBg
                    ) {
                        Text(
                            text = buildString {
                                append("LIVE")
                                if (station.isHls) append(" · HLS")
                                else if (station.codec.isNotBlank() && !station.codec.equals("UNKNOWN", true)) append(" · ${station.codec}")
                                if (station.bitrate > 0) append(" ${station.bitrate}k")
                            },
                            fontSize = 8.5.sp,
                            color = musicColors.badgeText,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                    Text(
                        text = station.country.ifBlank { station.tags },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(onClick = onToggleFavorite, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = if (station.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = "收藏电台",
                    tint = if (station.isFavorite) musicColors.warmAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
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
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(episodes, key = { idx, ep -> "${ep.guid}_$idx" }) { idx, ep ->
                        val track = remember(ep) { ep.toTrack() }
                        val isActive = playbackState.currentTrack?.id == track.id
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(0.5.dp, musicColors.cardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    viewModel.playback.playQueue(episodes.map { it.toTrack() }, idx)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ep.title,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = if (isActive) FontWeight.Medium else FontWeight.Normal,
                                        color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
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
                                        }.ifBlank { "点击收听（自动记忆进度）" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "播放",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = rssInput,
                    onValueChange = { rssInput = it },
                    placeholder = { Text("粘贴任意公开播客 RSS 2.0 地址") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        viewModel.subscribePodcastRss(rssInput)
                        rssInput = ""
                    },
                    enabled = rssInput.trim().startsWith("http") && !isLoading
                ) {
                    Text("订阅")
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "一键试听公开播客源",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PodcastRssClient.STARTER_FEEDS.forEach { (title, _, url) ->
                        FilterChip(
                            selected = feeds.any { it.feedUrl == url },
                            onClick = { viewModel.subscribePodcastRss(url) },
                            label = { Text(title) }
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
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
                }
            }
        }

        item {
            Text(
                text = "已订阅播客 (${feeds.size})",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (feeds.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.5.dp, musicColors.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "播客全部直接从开源 RSS 拉取，无平台贴片广告，播放时每 10 秒自动记忆断点。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        } else {
            items(feeds, key = { it.id }) { feed ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.5.dp, musicColors.cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            openedFeed = feed
                            viewModel.loadPodcastEpisodes(feed)
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AlbumArtworkBox(
                            artworkUri = feed.artworkUrl,
                            titleFallback = feed.title,
                            size = 48.dp,
                            cornerRadius = 10.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = feed.title,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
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
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
