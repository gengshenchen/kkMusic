package com.karl.kkmusic.ui.player

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.palette.graphics.Palette
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.karl.kkmusic.domain.lyric.LrcParser
import com.karl.kkmusic.domain.model.PlayMode
import com.karl.kkmusic.ui.MusicViewModel
import com.karl.kkmusic.ui.components.AddToPlaylistDialog
import com.karl.kkmusic.ui.components.AlbumArtworkBox
import com.karl.kkmusic.ui.components.SleepTimerDialog
import com.karl.kkmusic.ui.components.formatDuration
import com.karl.kkmusic.ui.theme.LocalMusicColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullPlayerScreen(
    viewModel: MusicViewModel,
    onCollapse: () -> Unit
) {
    val context = LocalContext.current
    val musicColors = LocalMusicColors.current
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()

    val track = playbackState.currentTrack
    if (track == null) {
        onCollapse()
        return
    }

    var showLyrics by rememberSaveable { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showAddToPlaylist by remember { mutableStateOf(false) }

    // 柔和莫兰迪封面微晕染取色（绝不刺眼，仅提取 Muted 低饱和色与底色柔和混合）
    val fallbackTint = MaterialTheme.colorScheme.primaryContainer
    var extractedColor by remember(track.artworkUri) { mutableStateOf<Color?>(null) }

    LaunchedEffect(track.artworkUri, prefs.coverTintEnabled) {
        if (!prefs.coverTintEnabled || track.artworkUri.isNullOrBlank()) {
            extractedColor = null
            return@LaunchedEffect
        }
        val sampled = withContext(Dispatchers.IO) {
            runCatching {
                val loader = SingletonImageLoader.get(context)
                val req = ImageRequest.Builder(context)
                    .data(track.artworkUri)
                    .size(160)
                    .allowHardware(false)
                    .build()
                val bmp = loader.execute(req).image?.toBitmap() ?: return@runCatching null
                val palette = Palette.from(bmp).generate()
                val argb = palette.mutedSwatch?.rgb
                    ?: palette.darkMutedSwatch?.rgb
                    ?: palette.lightMutedSwatch?.rgb
                    ?: palette.dominantSwatch?.rgb
                argb?.let { Color(it) }
            }.getOrNull()
        }
        extractedColor = sampled
    }

    val animatedTint by animateColorAsState(
        targetValue = if (prefs.coverTintEnabled) (extractedColor ?: fallbackTint) else MaterialTheme.colorScheme.background,
        animationSpec = tween(durationMillis = 550),
        label = "coverTint"
    )

    val adjustedPositionMs = (playbackState.positionMs + prefs.lyricOffsetMs).coerceAtLeast(0L)
    val activeLyricIndex = remember(playbackState.currentLyric, adjustedPositionMs) {
        LrcParser.findActiveLineIndex(playbackState.currentLyric, adjustedPositionMs)
    }
    val activeLyricPreview = playbackState.currentLyric.lines.getOrNull(activeLyricIndex)?.text.orEmpty()

    if (showSleepDialog) {
        SleepTimerDialog(
            remainingMs = playbackState.sleepTimerRemainingMs,
            onDismiss = { showSleepDialog = false },
            onSelectMinutes = { viewModel.playback.setSleepTimerMinutes(it) }
        )
    }

    if (showAddToPlaylist) {
        AddToPlaylistDialog(
            track = track,
            playlists = playlists,
            onDismiss = { showAddToPlaylist = false },
            onCreatePlaylist = { viewModel.createPlaylist(it) },
            onSelectPlaylist = { pl ->
                viewModel.addTrackToPlaylist(pl.id, pl.name, track)
                showAddToPlaylist = false
            }
        )
    }

    if (showQueueSheet) {
        ModalBottomSheet(
            onDismissRequest = { showQueueSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "当前播放队列 (${playbackState.queue.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = playbackState.playMode.displayName,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                HorizontalDivider(color = musicColors.hairline, thickness = 0.5.dp)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    itemsIndexed(playbackState.queue, key = { idx, t -> "${t.id}_$idx" }) { idx, item ->
                        val isCur = idx == playbackState.currentIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isCur) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                    else Color.Transparent
                                )
                                .clickable {
                                    viewModel.playback.skipToQueueIndex(idx)
                                    showQueueSheet = false
                                }
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isCur) "♪" else "${idx + 1}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isCur) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(24.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isCur) FontWeight.Medium else FontWeight.Normal,
                                    color = if (isCur) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = item.artist,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val bgBrush = Brush.verticalGradient(
        colors = listOf(
            animatedTint.copy(alpha = if (prefs.coverTintEnabled) 0.24f else 0f),
            MaterialTheme.colorScheme.background,
            MaterialTheme.colorScheme.background
        )
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .background(bgBrush)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 顶部极简栏：收起 / 音质徽章 / 定时与队列
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onCollapse, modifier = Modifier.size(38.dp)) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = "收起播放页",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(26.dp)
                    )
                }

                val badge = remember(track) { track.qualityBadge().ifBlank { track.sourceType.displayName } }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = musicColors.badgeBg
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = musicColors.badgeText,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (playbackState.sleepTimerRemainingMs > 0L) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else Color.Transparent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showSleepDialog = true }
                    ) {
                        Text(
                            text = if (playbackState.sleepTimerRemainingMs > 0L) {
                                formatDuration(playbackState.sleepTimerRemainingMs)
                            } else "定时",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (playbackState.sleepTimerRemainingMs > 0L) {
                                MaterialTheme.colorScheme.primary
                            } else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                    IconButton(onClick = { showQueueSheet = true }, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.List,
                            contentDescription = "播放队列",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }

            // 中央主舞台：封面画廊 <-> 全屏沉浸歌词 平滑切换
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Crossfade(
                    targetState = showLyrics,
                    animationSpec = tween(260),
                    label = "playerStage"
                ) { lyricsVisible ->
                    if (!lyricsVisible) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { showLyrics = true }
                                ),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                shadowElevation = 10.dp,
                                border = BorderStroke(0.6.dp, musicColors.cardBorder)
                            ) {
                                AlbumArtworkBox(
                                    artworkUri = track.artworkUri,
                                    titleFallback = track.title,
                                    size = 264.dp,
                                    cornerRadius = 22.dp
                                )
                            }

                            Spacer(modifier = Modifier.height(28.dp))

                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = buildString {
                                    append(track.artist)
                                    if (track.album.isNotBlank() && track.album != track.artist) {
                                        append(" · ")
                                        append(track.album)
                                    }
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Spacer(modifier = Modifier.height(16.dp))

                            Text(
                                text = activeLyricPreview.ifBlank { "轻触封面切换沉浸歌词" },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (activeLyricPreview.isNotBlank()) {
                                    MaterialTheme.colorScheme.primary
                                } else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        LyricStageView(
                            title = track.title,
                            artist = track.artist,
                            lyricLines = playbackState.currentLyric.lines,
                            isSynced = playbackState.currentLyric.isSynced,
                            activeIndex = activeLyricIndex,
                            lyricOffsetMs = prefs.lyricOffsetMs,
                            onSwitchToCover = { showLyrics = false },
                            onSeekToLine = { lineMs ->
                                viewModel.playback.seekTo((lineMs - prefs.lyricOffsetMs).coerceAtLeast(0L))
                            },
                            onAdjustOffset = { viewModel.adjustLyricOffset(it) }
                        )
                    }
                }
            }

            // 进度条区域（电台直播显示实时状态，点播音轨支持拖拽定位）
            if (track.isLiveStream) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (playbackState.isBuffering) "● 正在缓冲直播流…" else "● 实时电台直连 · 零插播广告",
                        style = MaterialTheme.typography.labelMedium,
                        color = musicColors.warmAccent
                    )
                }
            } else {
                val totalMs = playbackState.durationMs.coerceAtLeast(1L)
                var isDragging by remember { mutableStateOf(false) }
                var dragValue by remember { mutableFloatStateOf(0f) }

                val sliderPos = if (isDragging) {
                    dragValue
                } else {
                    (playbackState.positionMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
                }

                Slider(
                    value = sliderPos,
                    onValueChange = {
                        isDragging = true
                        dragValue = it
                    },
                    onValueChangeFinished = {
                        isDragging = false
                        viewModel.playback.seekTo((dragValue * totalMs).toLong())
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = musicColors.hairline
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatDuration(
                            if (isDragging) (dragValue * totalMs).toLong() else playbackState.positionMs
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatDuration(playbackState.durationMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 底部核心播控栏
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // 播放模式切换
                Text(
                    text = when (playbackState.playMode) {
                        PlayMode.ORDER -> "顺序"
                        PlayMode.REPEAT_ONE -> "单曲"
                        PlayMode.SHUFFLE -> "随机"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { viewModel.playback.cyclePlayMode() }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                )

                // 上一首
                Text(
                    text = "⏮",
                    fontSize = 22.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { viewModel.playback.skipPrevious() }
                        .padding(10.dp)
                )

                // 中央莫兰迪圆形播放/暂停键
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .size(62.dp)
                        .clip(CircleShape)
                        .clickable { viewModel.playback.togglePlayPause() }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (playbackState.isPlaying) {
                            Text(
                                text = "❚❚",
                                fontSize = 18.sp,
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = "播放",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                }

                // 下一首
                Text(
                    text = "⏭",
                    fontSize = 22.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { viewModel.playback.skipNext() }
                        .padding(10.dp)
                )

                // 收藏 + 加入歌单
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { viewModel.toggleFavorite(track) },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = if (track.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "收藏",
                            tint = if (track.isFavorite) musicColors.warmAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    IconButton(
                        onClick = { showAddToPlaylist = true },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "加入歌单",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LyricStageView(
    title: String,
    artist: String,
    lyricLines: List<com.karl.kkmusic.domain.model.LyricLine>,
    isSynced: Boolean,
    activeIndex: Int,
    lyricOffsetMs: Long,
    onSwitchToCover: () -> Unit,
    onSeekToLine: (Long) -> Unit,
    onAdjustOffset: (Long) -> Unit
) {
    val listState = rememberLazyListState()

    LaunchedEffect(activeIndex) {
        if (isSynced && activeIndex in lyricLines.indices) {
            val target = (activeIndex - 3).coerceAtLeast(0)
            listState.animateScrollToItem(target)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onSwitchToCover
                )
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "$artist · 轻触返回封面",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (lyricLines.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onSwitchToCover
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "暂无同步歌词\n\n本地曲目支持同目录同名 .lrc（自动识别 UTF-8 / GBK）\n私有云自动匹配 Subsonic 歌词",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 48.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                itemsIndexed(lyricLines, key = { idx, line -> "${line.timeMs}_$idx" }) { idx, line ->
                    val isCurrent = isSynced && idx == activeIndex
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                if (isSynced) onSeekToLine(line.timeMs) else onSwitchToCover()
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = line.text,
                            style = if (isCurrent) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isCurrent) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                            textAlign = TextAlign.Center
                        )
                        if (!line.translation.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = line.translation,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            if (isSynced) {
                Row(
                    modifier = Modifier.padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "-0.5s",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onAdjustOffset(-500L) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                    Text(
                        text = if (lyricOffsetMs == 0L) "歌词同步" else "偏移 %+.1fs".format(lyricOffsetMs / 1000.0),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onAdjustOffset(0L) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                    Text(
                        text = "+0.5s",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onAdjustOffset(500L) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}
