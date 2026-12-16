package com.karl.kkmusic.ui.library

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.karl.kkmusic.domain.model.Track
import com.karl.kkmusic.ui.MusicViewModel
import com.karl.kkmusic.ui.components.AddToPlaylistDialog
import com.karl.kkmusic.ui.components.AlbumArtworkBox
import com.karl.kkmusic.ui.components.EditorialSearchBar
import com.karl.kkmusic.ui.components.MusicIcons
import com.karl.kkmusic.ui.components.TrackRowItem
import com.karl.kkmusic.ui.theme.LocalMusicColors

private enum class LibrarySubTab(val label: String) {
    SONGS("歌曲"),
    ALBUMS("专辑"),
    ARTISTS("歌手"),
    FOLDERS("文件夹")
}

private data class GroupDetailSelection(
    val title: String,
    val subtitle: String,
    val artworkUri: String?,
    val tracks: List<Track>
)

@Composable
fun LibraryScreen(
    viewModel: MusicViewModel,
    onOpenSettings: () -> Unit,
    onJumpToDiscover: () -> Unit
) {
    val context = LocalContext.current
    val musicColors = LocalMusicColors.current

    val localTracks by viewModel.localTracks.collectAsStateWithLifecycle()
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    val artists by viewModel.artists.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val isScanning by viewModel.isScanningLocal.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val trackPlaylistIds by viewModel.trackPlaylistIds.collectAsStateWithLifecycle()

    val audioPermission = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
    }

    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED
        )
    }
    var hasAutoScanned by rememberSaveable { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAudioPermission = granted
        if (granted) {
            viewModel.scanLocalAudio()
        }
    }

    LaunchedEffect(hasAudioPermission) {
        if (hasAudioPermission && !hasAutoScanned) {
            hasAutoScanned = true
            viewModel.scanLocalAudio()
        }
    }

    var currentSubTab by rememberSaveable { mutableStateOf(LibrarySubTab.SONGS) }
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var detailSelection by remember { mutableStateOf<GroupDetailSelection?>(null) }
    var trackForPlaylist by remember { mutableStateOf<Track?>(null) }

    BackHandler(enabled = detailSelection != null) {
        detailSelection = null
    }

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

    val activeDetail = detailSelection
    if (activeDetail != null) {
        GroupDetailView(
            selection = activeDetail,
            activeTrackId = playbackState.currentTrack?.id,
            isPlaying = playbackState.isPlaying,
            isBuffering = playbackState.isBuffering,
            onBack = { detailSelection = null },
            onPlayAll = { viewModel.playback.playQueue(activeDetail.tracks, 0) },
            onPlayTrack = { idx -> viewModel.playback.playQueue(activeDetail.tracks, idx) },
            onToggleFavorite = { viewModel.toggleFavorite(it) },
            onAddToPlaylist = { trackForPlaylist = it }
        )
        return
    }

    val filteredTracks = remember(localTracks, searchQuery) {
        if (searchQuery.isBlank()) localTracks
        else {
            val q = searchQuery.trim()
            localTracks.filter {
                it.title.contains(q, ignoreCase = true) ||
                    it.artist.contains(q, ignoreCase = true) ||
                    it.album.contains(q, ignoreCase = true)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
    ) {
        // 顶部留白画廊标题栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "KK Music",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = if (hasAudioPermission) "${localTracks.size} TRACKS · HI-FI LOCAL" else "VINYL ARCHIVE",
                    style = musicColors.monoLabel,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        searchExpanded = !searchExpanded
                        if (!searchExpanded) searchQuery = ""
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = if (searchExpanded) Icons.Default.Close else Icons.Default.Search,
                        contentDescription = "搜索",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                }
                if (hasAudioPermission) {
                    IconButton(
                        onClick = { viewModel.scanLocalAudio() },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "重新扫描",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = MusicIcons.SettingsOutline,
                        contentDescription = "设置",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        if (searchExpanded) {
            EditorialSearchBar(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = "搜索本地歌曲、歌手或专辑",
                modifier = Modifier.padding(bottom = 10.dp)
            )
        }

        // 清雅子导航条（无厚重胶囊，仅极细琥珀底杠）
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LibrarySubTab.entries.forEach { tab ->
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
                            .size(width = if (selected) 16.dp else 0.dp, height = 1.8.dp)
                            .clip(CircleShape)
                            .background(musicColors.amberAccent)
                    )
                }
            }
        }

        HorizontalDivider(color = musicColors.hairline, thickness = 0.5.dp)

        if (!hasAudioPermission) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 28.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.6.dp, musicColors.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "读取本机无损音频",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "KK Music 仅申请「音频文件读取」单一权限，用于扫描手机中的 FLAC / MP3 / M4A 与同目录 .lrc 歌词，绝不触碰相册、通讯录或位置信息。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = { permissionLauncher.launch(audioPermission) }) {
                                Text("授予音频权限")
                            }
                            OutlinedButton(onClick = onJumpToDiscover) {
                                Text("去听电台 / 私有云")
                            }
                        }
                    }
                }
            }
            return
        }

        if (isScanning && localTracks.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(
                        strokeWidth = 1.8.dp,
                        color = musicColors.amberAccent,
                        modifier = Modifier.size(26.dp)
                    )
                    Text(
                        text = "正在扫描本机音频…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            return
        }

        if (localTracks.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 28.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.6.dp, musicColors.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "本机曲库为空",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "将音频放入手机 Music / Download 目录即可自动识别；你也可以在「发现」页挂载 Navidrome / WebDAV 私有云，或收听全球零广告网络电台与开源播客。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = onJumpToDiscover) {
                                Text("前往发现")
                            }
                            OutlinedButton(onClick = { viewModel.scanLocalAudio() }) {
                                Text("重新扫描")
                            }
                        }
                    }
                }
            }
            return
        }

        when (currentSubTab) {
            LibrarySubTab.SONGS -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp)
                ) {
                    item(key = "play_bar") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = musicColors.amberAccent,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(20.dp))
                                        .clickable {
                                            if (filteredTracks.isNotEmpty()) {
                                                viewModel.playback.playQueue(filteredTracks, 0)
                                            }
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = MusicIcons.Play,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = "播放全部",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = musicColors.subtleSurface,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(20.dp))
                                        .clickable {
                                            if (filteredTracks.isNotEmpty()) {
                                                viewModel.playback.playQueue(filteredTracks.shuffled(), 0)
                                            }
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = MusicIcons.Shuffle,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = "随机",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            Text(
                                text = "${filteredTracks.size} 首",
                                style = musicColors.monoLabel,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    itemsIndexed(filteredTracks, key = { _, t -> t.id }) { idx, track ->
                        TrackRowItem(
                            track = track,
                            isActive = playbackState.currentTrack?.id == track.id,
                            isPlaying = playbackState.isPlaying,
                            isBuffering = playbackState.isBuffering,
                            onClick = { viewModel.playback.playQueue(filteredTracks, idx) },
                            onToggleFavorite = { viewModel.toggleFavorite(track) },
                            onAddToPlaylist = { trackForPlaylist = track },
                            showBottomDivider = idx < filteredTracks.lastIndex
                        )
                    }
                }
            }

            LibrarySubTab.ALBUMS -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp)
                ) {
                    itemsIndexed(albums, key = { _, it -> it.name }) { idx, album ->
                        GroupRowItem(
                            title = album.name,
                            subtitle = "${album.artist} · ${album.trackCount} 首",
                            artworkUri = album.artworkUri,
                            showDivider = idx < albums.lastIndex,
                            onClick = {
                                detailSelection = GroupDetailSelection(
                                    title = album.name,
                                    subtitle = "${album.artist} · 共 ${album.trackCount} 首",
                                    artworkUri = album.artworkUri,
                                    tracks = album.tracks
                                )
                            }
                        )
                    }
                }
            }

            LibrarySubTab.ARTISTS -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp)
                ) {
                    itemsIndexed(artists, key = { _, it -> it.name }) { idx, artist ->
                        GroupRowItem(
                            title = artist.name,
                            subtitle = "${artist.trackCount} 首本地曲目",
                            artworkUri = artist.artworkUri,
                            showDivider = idx < artists.lastIndex,
                            onClick = {
                                detailSelection = GroupDetailSelection(
                                    title = artist.name,
                                    subtitle = "本地歌手 · ${artist.trackCount} 首",
                                    artworkUri = artist.artworkUri,
                                    tracks = artist.tracks
                                )
                            }
                        )
                    }
                }
            }

            LibrarySubTab.FOLDERS -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp)
                ) {
                    itemsIndexed(folders, key = { _, it -> it.fullPath }) { idx, folder ->
                        GroupRowItem(
                            title = folder.folderName,
                            subtitle = "${folder.fullPath} · ${folder.trackCount} 首",
                            artworkUri = folder.tracks.firstNotNullOfOrNull { it.artworkUri },
                            showDivider = idx < folders.lastIndex,
                            onClick = {
                                detailSelection = GroupDetailSelection(
                                    title = folder.folderName,
                                    subtitle = folder.fullPath,
                                    artworkUri = folder.tracks.firstNotNullOfOrNull { it.artworkUri },
                                    tracks = folder.tracks
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupRowItem(
    title: String,
    subtitle: String,
    artworkUri: String?,
    showDivider: Boolean,
    onClick: () -> Unit
) {
    val musicColors = LocalMusicColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 4.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AlbumArtworkBox(
                artworkUri = artworkUri,
                titleFallback = title,
                size = 48.dp,
                cornerRadius = 6.dp
            )
            Spacer(modifier = Modifier.width(13.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = MusicIcons.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
        if (showDivider) {
            HorizontalDivider(
                color = musicColors.hairline.copy(alpha = 0.7f),
                thickness = 0.5.dp,
                modifier = Modifier.padding(start = 65.dp)
            )
        }
    }
}

@Composable
private fun GroupDetailView(
    selection: GroupDetailSelection,
    activeTrackId: String?,
    isPlaying: Boolean,
    isBuffering: Boolean,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onPlayTrack: (Int) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit
) {
    val musicColors = LocalMusicColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "返回",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = selection.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = selection.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TextButton(onClick = onPlayAll) {
                Text("播放全部", color = musicColors.amberAccent)
            }
        }

        HorizontalDivider(color = musicColors.hairline, thickness = 0.5.dp)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp)
        ) {
            itemsIndexed(selection.tracks, key = { _, t -> t.id }) { idx, track ->
                TrackRowItem(
                    track = track,
                    isActive = activeTrackId == track.id,
                    isPlaying = isPlaying,
                    isBuffering = isBuffering,
                    onClick = { onPlayTrack(idx) },
                    onToggleFavorite = { onToggleFavorite(track) },
                    onAddToPlaylist = { onAddToPlaylist(track) },
                    showBottomDivider = idx < selection.tracks.lastIndex
                )
            }
        }
    }
}
