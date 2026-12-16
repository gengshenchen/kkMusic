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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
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
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.karl.kkmusic.domain.model.PlaylistModel
import com.karl.kkmusic.domain.model.Track
import com.karl.kkmusic.ui.MusicViewModel
import com.karl.kkmusic.ui.components.AddToPlaylistDialog
import com.karl.kkmusic.ui.components.AlbumArtworkBox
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
            title = { Text("新建歌单", style = MaterialTheme.typography.titleMedium) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 24) name = it },
                    label = { Text("歌单名称（如：深夜纯音乐）") },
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
            title = { Text("删除歌单", style = MaterialTheme.typography.titleMedium) },
            text = { Text("确认删除自建歌单「${target.name}」吗？（不会删除本地音频文件）") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deletePlaylist(target.id)
                    pendingDeletePlaylist = null
                }) {
                    Text("删除", color = musicColors.warmAccent)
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
            onDismiss = { trackForPlaylist = null },
            onCreatePlaylist = { viewModel.createPlaylist(it) },
            onSelectPlaylist = { pl ->
                viewModel.addTrackToPlaylist(pl.id, pl.name, target)
                trackForPlaylist = null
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
            viewModel = viewModel,
            onBack = { destination = null },
            onAddToPlaylist = { trackForPlaylist = it }
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 14.dp, bottom = 10.dp),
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
                    text = "本地存储 · 离线可用 · 零账号绑定",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(onClick = { showCreateDialog = true }) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(2.dp))
                Text("新建歌单")
            }
        }

        // 顶部双联莫兰迪摘要卡：我喜欢的音乐 & 最近播放
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.6.dp, musicColors.cardBorder),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { destination = PlaylistDestination.Favorites }
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Icon(
                        imageVector = Icons.Default.Favorite,
                        contentDescription = null,
                        tint = musicColors.warmAccent,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "我喜欢的音乐",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${favoriteTracks.size} 首收藏",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.6.dp, musicColors.cardBorder),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { destination = PlaylistDestination.Recent }
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "♪",
                        fontSize = 20.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "最近播放",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${recentHistory.size} 条记录",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "自建歌单",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        if (playlists.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.5.dp, musicColors.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "还没有自建歌单",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "你可以点击右上角「新建歌单」，或直接在任意曲目右侧点击 + 号收纳喜爱的音乐。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(playlists, key = { it.id }) { pl ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(0.5.dp, musicColors.cardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { destination = PlaylistDestination.Custom(pl) }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AlbumArtworkBox(
                                artworkUri = pl.coverUri,
                                titleFallback = pl.name,
                                size = 46.dp,
                                cornerRadius = 10.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = pl.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${pl.trackCount} 首曲目",
                                    style = MaterialTheme.typography.bodySmall,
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
            .padding(horizontal = 18.dp)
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
                    text = "共 ${tracks.size} 首",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (tracks.isNotEmpty()) {
                TextButton(onClick = { viewModel.playback.playQueue(tracks, 0) }) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Text("播放全部")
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
                contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                itemsIndexed(tracks, key = { idx, t -> "${t.id}_$idx" }) { idx, track ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.weight(1f)) {
                            TrackRowItem(
                                track = track,
                                isActive = activeTrackId == track.id,
                                onClick = { viewModel.playback.playQueue(tracks, idx) },
                                onToggleFavorite = { viewModel.toggleFavorite(track) },
                                onAddToPlaylist = if (destination is PlaylistDestination.Custom) null else {
                                    { onAddToPlaylist(track) }
                                }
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
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
