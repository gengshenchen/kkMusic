package com.karl.kkmusic.ui.playlist

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.karl.kkmusic.domain.model.PlaylistModel
import com.karl.kkmusic.domain.model.Track
import com.karl.kkmusic.ui.MusicViewModel
import com.karl.kkmusic.ui.components.AddToPlaylistDialog
import com.karl.kkmusic.ui.components.AlbumArtworkBox
import com.karl.kkmusic.ui.components.MusicIcons
import com.karl.kkmusic.ui.components.TrackRowItem
import com.karl.kkmusic.ui.theme.LocalMusicColors

private sealed interface PlaylistDestination {
    data object Favorites : PlaylistDestination
    data object Recent : PlaylistDestination
    data class Custom(val playlist: PlaylistModel) : PlaylistDestination
}

@Composable
fun PlaylistScreen(
    viewModel: MusicViewModel
) {
    val musicColors = LocalMusicColors.current
    val favoriteTracks by viewModel.favoriteTracks.collectAsStateWithLifecycle()
    val recentHistory by viewModel.recentHistory.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val trackPlaylistIds by viewModel.trackPlaylistIds.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()

    var destination by remember { mutableStateOf<PlaylistDestination?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var pendingDeletePlaylist by remember { mutableStateOf<PlaylistModel?>(null) }
    var trackForPlaylist by remember { mutableStateOf<Track?>(null) }

    BackHandler(enabled = destination != null) {
        destination = null
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            properties = DialogProperties(dismissOnClickOutside = false),
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("新建歌单", style = MaterialTheme.typography.titleMedium) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 24) name = it },
                    label = { Text("歌单名称（如：深夜黑胶）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.createPlaylist(name)
                        showCreateDialog = false
                    },
                    enabled = name.isNotBlank()
                ) {
                    Text("创建", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("取消") }
            }
        )
    }

    pendingDeletePlaylist?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeletePlaylist = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("删除歌单", style = MaterialTheme.typography.titleMedium) },
            text = { Text("确认删除自建歌单「${target.name}」吗？（不会删除本地音频文件）") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deletePlaylist(target.id)
                    pendingDeletePlaylist = null
                }) {
                    Text("删除", color = musicColors.heartActive)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeletePlaylist = null }) { Text("取消") }
            }
        )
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

    val activeDest = destination
    if (activeDest != null) {
        PlaylistDetailContent(
            destination = activeDest,
            favoriteTracks = favoriteTracks,
            recentHistory = recentHistory,
            activeTrackId = playbackState.currentTrack?.id,
            isPlaying = playbackState.isPlaying,
            isBuffering = playbackState.isBuffering,
            viewModel = viewModel,
            onBack = { destination = null },
            onAddToPlaylist = { trackForPlaylist = it }
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "歌单",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "LOCAL ARCHIVE · OFFLINE FIRST",
                    style = musicColors.monoLabel,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(onClick = { showCreateDialog = true }) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    tint = musicColors.amberAccent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text("新建", color = musicColors.amberAccent)
            }
        }

        // 双联温润卡片：我喜欢的音乐 & 最近播放（定制线性矢量图标）
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.6.dp, musicColors.cardBorder),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { destination = PlaylistDestination.Favorites }
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Icon(
                        imageVector = MusicIcons.HeartFilled,
                        contentDescription = null,
                        tint = musicColors.heartActive,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "我喜欢的音乐",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "${favoriteTracks.size} 首收藏",
                        style = musicColors.monoLabel,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.6.dp, musicColors.cardBorder),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { destination = PlaylistDestination.Recent }
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Icon(
                        imageVector = MusicIcons.DiscVinyl,
                        contentDescription = null,
                        tint = musicColors.amberAccent,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "最近播放",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "${recentHistory.size} 条记录",
                        style = musicColors.monoLabel,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = "自建歌单",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        HorizontalDivider(color = musicColors.hairline, thickness = 0.5.dp)

        if (playlists.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 36.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "还没有自建歌单，点右上角「新建」或在曲目右侧直接收纳",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp)
            ) {
                itemsIndexed(playlists, key = { _, it -> it.id }) { idx, pl ->
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { destination = PlaylistDestination.Custom(pl) }
                                .padding(horizontal = 4.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AlbumArtworkBox(
                                artworkUri = pl.coverUri,
                                titleFallback = pl.name,
                                size = 46.dp,
                                cornerRadius = 6.dp
                            )
                            Spacer(modifier = Modifier.width(13.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = pl.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${pl.trackCount} 首曲目",
                                    style = musicColors.monoLabel,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { pendingDeletePlaylist = pl },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "删除歌单",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        if (idx < playlists.lastIndex) {
                            HorizontalDivider(
                                color = musicColors.hairline.copy(alpha = 0.7f),
                                thickness = 0.5.dp,
                                modifier = Modifier.padding(start = 63.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistDetailContent(
    destination: PlaylistDestination,
    favoriteTracks: List<Track>,
    recentHistory: List<Track>,
    activeTrackId: String?,
    isPlaying: Boolean,
    isBuffering: Boolean,
    viewModel: MusicViewModel,
    onBack: () -> Unit,
    onAddToPlaylist: (Track) -> Unit
) {
    val musicColors = LocalMusicColors.current
    val customTracksFlow = remember(destination) {
        if (destination is PlaylistDestination.Custom) {
            viewModel.observeTracksOfPlaylist(destination.playlist.id)
        } else null
    }
    val customTracks by (customTracksFlow?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(emptyList()) })

    val (title, tracks) = when (destination) {
        PlaylistDestination.Favorites -> "我喜欢的音乐" to favoriteTracks
        PlaylistDestination.Recent -> "最近播放" to recentHistory
        is PlaylistDestination.Custom -> destination.playlist.name to customTracks
    }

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
                    contentDescription = "返回"
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${tracks.size} 首",
                    style = musicColors.monoLabel,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (tracks.isNotEmpty()) {
                TextButton(onClick = { viewModel.playback.playQueue(tracks, 0) }) {
                    Icon(
                        imageVector = MusicIcons.Play,
                        contentDescription = null,
                        tint = musicColors.amberAccent,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("播放全部", color = musicColors.amberAccent)
                }
            }
        }

        HorizontalDivider(color = musicColors.hairline, thickness = 0.5.dp)

        if (tracks.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "这里还没有曲目",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp)
            ) {
                itemsIndexed(tracks, key = { idx, t -> "${t.id}_$idx" }) { idx, track ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.weight(1f)) {
                            TrackRowItem(
                                track = track,
                                isActive = activeTrackId == track.id,
                                isPlaying = isPlaying,
                                isBuffering = isBuffering,
                                onClick = { viewModel.playback.playQueue(tracks, idx) },
                                onToggleFavorite = { viewModel.toggleFavorite(track) },
                                onAddToPlaylist = if (destination is PlaylistDestination.Custom) null else {
                                    { onAddToPlaylist(track) }
                                },
                                showBottomDivider = idx < tracks.lastIndex
                            )
                        }
                        if (destination is PlaylistDestination.Custom) {
                            IconButton(
                                onClick = {
                                    viewModel.removeTrackFromPlaylist(destination.playlist.id, track.id)
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "移出歌单",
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
}
