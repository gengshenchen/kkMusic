package com.karl.kkmusic.ui.player

import android.os.Build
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.palette.graphics.Palette
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.karl.kkmusic.domain.lyric.LrcParser
import com.karl.kkmusic.domain.model.LyricLine
import com.karl.kkmusic.domain.model.PlayMode
import com.karl.kkmusic.domain.model.TrackCommentItem
import com.karl.kkmusic.domain.model.TrackSourceType
import com.karl.kkmusic.ui.MusicViewModel
import com.karl.kkmusic.ui.components.AddToPlaylistDialog
import com.karl.kkmusic.ui.components.AudioEqualizerBars
import com.karl.kkmusic.ui.components.MusicIcons
import com.karl.kkmusic.ui.components.SleepTimerDialog
import com.karl.kkmusic.ui.components.VinylTurntablePager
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
    val trackPlaylistIds by viewModel.trackPlaylistIds.collectAsStateWithLifecycle()
    val trackComments by viewModel.trackComments.collectAsStateWithLifecycle()
    val isLoadingComments by viewModel.isLoadingComments.collectAsStateWithLifecycle()
    val commentsError by viewModel.commentsError.collectAsStateWithLifecycle()

    val track = playbackState.currentTrack
    if (track == null) {
        onCollapse()
        return
    }

    var showLyrics by rememberSaveable { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showAddToPlaylist by remember { mutableStateOf(false) }
    var showCommentsSheet by remember { mutableStateOf(false) }
    val supportsComments = track.sourceType == TrackSourceType.OPEN_CATALOG && track.remoteItemId.isNotBlank()

    LaunchedEffect(track.id, showCommentsSheet) {
        if (showCommentsSheet && supportsComments) {
            viewModel.loadCommentsForTrack(track)
        }
    }

    // 参考网易云音乐 / Apple Music 真实沉浸背景：
    // 1. 有专辑封面时：直接使用真实封面大图 + Android 12+ 硬件高斯模糊 (85dp) + 柔雾遮罩层，100% 精准忠于黑胶图片色彩！
    // 2. 同时提取封面主色作为低版本 Android 兜底；无封面黑胶则始终与盘面琥珀暖金严格和谐统一，绝不串色违和！
    val vinylDefaultTop = if (musicColors.isDark) Color(0xFF31261B) else Color(0xFFF4ECDF)
    val vinylDefaultBottom = if (musicColors.isDark) Color(0xFF161311) else Color(0xFFF6F2E9)
    var extractedDominant by remember(track.artworkUri) { mutableStateOf<Color?>(null) }
    var hasLoadedArtwork by remember(track.artworkUri) { mutableStateOf(false) }

    LaunchedEffect(track.artworkUri, prefs.coverTintEnabled) {
        hasLoadedArtwork = false
        if (!prefs.coverTintEnabled || track.artworkUri.isNullOrBlank()) {
            extractedDominant = null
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
                val argb = palette.dominantSwatch?.rgb
                    ?: palette.mutedSwatch?.rgb
                    ?: palette.darkMutedSwatch?.rgb
                argb?.let { Color(it) }
            }.getOrNull()
        }
        extractedDominant = sampled
    }

    val baseBg = MaterialTheme.colorScheme.background
    val targetTopColor = when {
        !prefs.coverTintEnabled -> baseBg
        extractedDominant != null -> if (musicColors.isDark) {
            lerp(Color(0xFF161412), extractedDominant!!, 0.45f)
        } else {
            lerp(Color(0xFFF6F2E9), extractedDominant!!, 0.24f)
        }
        else -> vinylDefaultTop
    }
    val targetBottomColor = when {
        !prefs.coverTintEnabled -> baseBg
        extractedDominant != null -> if (musicColors.isDark) {
            lerp(Color(0xFF13110F), extractedDominant!!, 0.18f)
        } else {
            lerp(Color(0xFFF6F2E9), extractedDominant!!, 0.08f)
        }
        else -> vinylDefaultBottom
    }

    val animatedTop by animateColorAsState(
        targetValue = targetTopColor,
        animationSpec = tween(durationMillis = 650),
        label = "bgTop"
    )
    val animatedBottom by animateColorAsState(
        targetValue = targetBottomColor,
        animationSpec = tween(durationMillis = 650),
        label = "bgBottom"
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

    if (showCommentsSheet && supportsComments) {
        TrackCommentsBottomSheet(
            trackTitle = track.title,
            comments = trackComments,
            isLoading = isLoadingComments,
            errorMessage = commentsError,
            onDismiss = { showCommentsSheet = false },
            onRetry = { viewModel.loadCommentsForTrack(track, forceRefresh = true) },
            onSeekToSeconds = { sec ->
                viewModel.playback.seekTo(sec * 1000L)
                showCommentsSheet = false
            }
        )
    }

    if (showAddToPlaylist) {
        AddToPlaylistDialog(
            track = track,
            playlists = playlists,
            includedPlaylistIds = trackPlaylistIds[track.id].orEmpty(),
            onDismiss = { showAddToPlaylist = false },
            onCreatePlaylist = { viewModel.createPlaylist(it) },
            onTogglePlaylist = { pl, currentlyIncluded ->
                if (currentlyIncluded) {
                    viewModel.removeTrackFromPlaylist(pl.id, track.id, pl.name)
                } else {
                    viewModel.addTrackToPlaylist(pl.id, pl.name, track)
                }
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
                    .padding(horizontal = 22.dp)
                    .padding(bottom = 28.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "播放队列",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "${playbackState.queue.size} 首",
                        style = musicColors.monoLabel,
                        color = musicColors.amberAccent
                    )
                }
                HorizontalDivider(color = musicColors.hairline, thickness = 0.5.dp)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    itemsIndexed(playbackState.queue, key = { idx, t -> "${t.id}_$idx" }) { idx, item ->
                        val isCur = idx == playbackState.currentIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (isCur) musicColors.badgeBg else Color.Transparent
                                )
                                .clickable {
                                    viewModel.playback.skipToQueueIndex(idx)
                                    showQueueSheet = false
                                }
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier.width(28.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (isCur) {
                                    AudioEqualizerBars(
                                        isPlaying = playbackState.isPlaying,
                                        barCount = 3,
                                        barWidth = 2.dp,
                                        maxHeight = 11.dp,
                                        color = musicColors.amberAccent
                                    )
                                } else {
                                    Text(
                                        text = "%02d".format(idx + 1),
                                        style = musicColors.monoLabel,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isCur) FontWeight.Medium else FontWeight.Normal,
                                    color = if (isCur) musicColors.amberAccent else MaterialTheme.colorScheme.onSurface,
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

    val fallbackBgBrush = Brush.verticalGradient(
        colors = listOf(animatedTop, animatedBottom)
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(fallbackBgBrush)
            // 全屏播放页覆盖在主导航列表之上，必须拦截空白区域的触摸事件，防止点穿触发底层歌曲切换或收藏
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent().changes.forEach { it.consume() }
                    }
                }
            }
    ) {
        // 网易云同款真实专辑图全屏硬件高斯模糊背景（Android 12+ 120fps 丝滑渲染）
        if (prefs.coverTintEnabled && !track.artworkUri.isNullOrBlank() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Crossfade(
                targetState = track.artworkUri,
                animationSpec = tween(durationMillis = 650),
                label = "blurredCoverBackdrop",
                modifier = Modifier.fillMaxSize()
            ) { artUrl ->
                AsyncImage(
                    model = artUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    onSuccess = { hasLoadedArtwork = true },
                    onError = { hasLoadedArtwork = false },
                    modifier = Modifier
                        .fillMaxSize()
                        .blur(radius = 85.dp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
                )
            }
            if (hasLoadedArtwork) {
                // 精调高可读柔雾压暗/提亮遮罩：保留专辑真实光影色调，同时保证文字始终达到 WCAG AAA 清晰度
                val scrimBrush = if (musicColors.isDark) {
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color(0x94161412),
                            0.55f to Color(0xB3161412),
                            1.0f to Color(0xD9141210)
                        )
                    )
                } else {
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color(0xB8F6F2E9),
                            0.55f to Color(0xCCF6F2E9),
                            1.0f to Color(0xE6F6F2E9)
                        )
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(scrimBrush)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 顶部清晰三段栏：收起 / 品牌与高对比规格标 / 睡眠倒计时弯月 + 歌词开关
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onCollapse, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = MusicIcons.ChevronDown,
                        contentDescription = "收起播放页",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(23.dp)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "KK Music",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    val spec = remember(track, playbackState.currentIndex, playbackState.queue.size) {
                        val q = track.qualityBadge().ifBlank { track.sourceType.displayName }
                        if (playbackState.queue.size > 1 && playbackState.currentIndex >= 0) {
                            "$q · ${playbackState.currentIndex + 1}/${playbackState.queue.size}"
                        } else q
                    }
                    Text(
                        text = spec,
                        style = musicColors.monoLabel,
                        color = musicColors.badgeText
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    val hasTimer = playbackState.sleepTimerRemainingMs > 0L
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showSleepDialog = true }
                            .padding(horizontal = 6.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = MusicIcons.SleepMoon,
                            contentDescription = "睡眠定时",
                            tint = if (hasTimer) musicColors.amberAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                        if (hasTimer) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = formatDuration(playbackState.sleepTimerRemainingMs),
                                style = musicColors.monoLabel,
                                color = musicColors.amberAccent
                            )
                        }
                    }
                    if (supportsComments) {
                        IconButton(onClick = { showCommentsSheet = true }, modifier = Modifier.size(38.dp)) {
                            Icon(
                                imageVector = MusicIcons.CommentBubble,
                                contentDescription = "查看曲目评论",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                    if (!track.isLiveStream) {
                        IconButton(onClick = { showLyrics = !showLyrics }, modifier = Modifier.size(38.dp)) {
                            Icon(
                                imageVector = MusicIcons.LyricsLines,
                                contentDescription = "切换歌词",
                                tint = if (showLyrics) musicColors.amberAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }

            // 中央主舞台：实体黑胶旋转封套 <-> 全屏歌词
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Crossfade(
                    targetState = showLyrics && !track.isLiveStream,
                    animationSpec = tween(260),
                    label = "playerStage"
                ) { lyricsVisible ->
                    if (!lyricsVisible) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            // 经典实体黑胶唱机：支持左右滑动切换上一首/下一首 + 滑动自动抬针 + 播放精准落盘旋转
                            VinylTurntablePager(
                                queue = playbackState.queue,
                                currentIndex = playbackState.currentIndex,
                                currentTrack = track,
                                isPlaying = playbackState.isPlaying,
                                onSwipeToIndex = { targetIdx ->
                                    viewModel.playback.skipToQueueIndex(targetIdx)
                                },
                                onTapDisc = {
                                    if (!track.isLiveStream) showLyrics = true
                                }
                            )

                            Spacer(modifier = Modifier.height(18.dp))

                            // 居中衬线曲名 + 左右清晰对称收藏/加歌单
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { viewModel.toggleFavorite(track) },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = if (track.isFavorite) MusicIcons.HeartFilled else MusicIcons.HeartOutline,
                                        contentDescription = "收藏",
                                        tint = if (track.isFavorite) musicColors.heartActive
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }

                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = track.title,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        textAlign = TextAlign.Center,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(5.dp))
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
                                }

                                IconButton(
                                    onClick = { showAddToPlaylist = true },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = MusicIcons.PlaylistAdd,
                                        contentDescription = "加入歌单",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                            }

                            if (!track.isLiveStream && activeLyricPreview.isNotBlank()) {
                                Spacer(modifier = Modifier.height(14.dp))
                                Text(
                                    text = activeLyricPreview,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = musicColors.amberAccent,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 28.dp)
                                )
                            } else if (supportsComments) {
                                Spacer(modifier = Modifier.height(14.dp))
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                                    border = BorderStroke(0.6.dp, musicColors.hairline),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable { showCommentsSheet = true }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = MusicIcons.CommentBubble,
                                            contentDescription = null,
                                            tint = musicColors.amberAccent,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = "查看社区乐评",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Box(modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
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
            }

            // 下半部控件区统一留白 24dp（让上方黑胶 Pager 享有满屏无裁切滑动空间）
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
            // 进度区域：电台显示三态实时连接/声波/计时看板；点播曲目显示精密进度条
            if (track.isLiveStream) {
                LiveRadioStatusConsole(
                    isPlaying = playbackState.isPlaying,
                    isBuffering = playbackState.isBuffering,
                    elapsedMs = playbackState.positionMs,
                    qualitySpec = track.qualityBadge().ifBlank { "LIVE" }
                )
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
                        thumbColor = musicColors.amberAccent,
                        activeTrackColor = musicColors.amberAccent,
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
                        style = musicColors.monoLabel,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatDuration(playbackState.durationMs),
                        style = musicColors.monoLabel,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // 严格对称 5 键纯矢量播控区（零中文、高对比度、缓冲中主控键显示细腻加载环）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 22.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val modeIcon = when (playbackState.playMode) {
                    PlayMode.ORDER -> MusicIcons.RepeatAll
                    PlayMode.REPEAT_ONE -> MusicIcons.RepeatOne
                    PlayMode.SHUFFLE -> MusicIcons.Shuffle
                }
                val modeHighlighted = playbackState.playMode != PlayMode.ORDER
                IconButton(
                    onClick = { viewModel.playback.cyclePlayMode() },
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = modeIcon,
                        contentDescription = playbackState.playMode.displayName,
                        tint = if (modeHighlighted) musicColors.amberAccent
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(21.dp)
                    )
                }

                IconButton(
                    onClick = { viewModel.playback.skipPrevious() },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = MusicIcons.SkipPrevious,
                        contentDescription = "上一首",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(25.dp)
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(76.dp)
                ) {
                    if (musicColors.isDark) {
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(musicColors.amberGlow, Color.Transparent)
                                    )
                                )
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = musicColors.amberAccent,
                        shadowElevation = if (musicColors.isDark) 2.dp else 4.dp,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .clickable { viewModel.playback.togglePlayPause() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (playbackState.isBuffering) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.4.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(24.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = if (playbackState.isPlaying) MusicIcons.Pause else MusicIcons.Play,
                                    contentDescription = if (playbackState.isPlaying) "暂停" else "播放",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(27.dp)
                                )
                            }
                        }
                    }
                }

                IconButton(
                    onClick = { viewModel.playback.skipNext() },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = MusicIcons.SkipNext,
                        contentDescription = "下一首",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(25.dp)
                    )
                }

                IconButton(
                    onClick = { showQueueSheet = true },
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = MusicIcons.QueueList,
                        contentDescription = "播放队列",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
            }
        }
    }
}

/**
 * 电台直播三态可视化看板：
 * 即便手机静音，也能通过「连接中进度丝线 / 实时跳动 7 柱声波 + 已收听计时器 / 已暂停提示」一眼明确当前连接与播放状态。
 */
@Composable
private fun LiveRadioStatusConsole(
    isPlaying: Boolean,
    isBuffering: Boolean,
    elapsedMs: Long,
    qualitySpec: String
) {
    val musicColors = LocalMusicColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = musicColors.subtleSurface,
        border = BorderStroke(0.8.dp, if (isPlaying) musicColors.amberAccent.copy(alpha = 0.45f) else musicColors.cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when {
                        isBuffering -> {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = musicColors.amberAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "正在连接电台线路…",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = musicColors.amberAccent
                            )
                        }
                        isPlaying -> {
                            AudioEqualizerBars(
                                isPlaying = true,
                                barCount = 7,
                                barWidth = 2.6.dp,
                                maxHeight = 16.dp,
                                color = musicColors.amberAccent
                            )
                            Text(
                                text = "直播已连线 · 播放中",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        else -> {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.onSurfaceVariant)
                            )
                            Text(
                                text = "已暂停 · 点击播放重新接入",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Text(
                    text = if (isPlaying) formatDuration(elapsedMs) else qualitySpec,
                    style = musicColors.monoLabel,
                    color = if (isPlaying) musicColors.amberAccent else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (isBuffering) {
                LinearProgressIndicator(
                    color = musicColors.amberAccent,
                    trackColor = musicColors.hairline,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                )
            }
        }
    }
}

@Composable
private fun LyricStageView(
    title: String,
    artist: String,
    lyricLines: List<LyricLine>,
    isSynced: Boolean,
    activeIndex: Int,
    lyricOffsetMs: Long,
    onSwitchToCover: () -> Unit,
    onSeekToLine: (Long) -> Unit,
    onAdjustOffset: (Long) -> Unit
) {
    val musicColors = LocalMusicColors.current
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
                .padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "$artist · 轻触返回封面",
                style = MaterialTheme.typography.bodySmall,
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
                    text = "暂无同步歌词\n\n本地曲目支持同目录同名 .lrc（UTF-8 / GBK）\n私有云自动匹配 Subsonic 歌词",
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
                verticalArrangement = Arrangement.spacedBy(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                itemsIndexed(lyricLines, key = { idx, line -> "${line.timeMs}_$idx" }) { idx, line ->
                    val isCurrent = isSynced && idx == activeIndex
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                if (isSynced) onSeekToLine(line.timeMs) else onSwitchToCover()
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = line.text,
                            style = if (isCurrent) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isCurrent) FontWeight.Medium else FontWeight.Normal,
                            color = if (isCurrent) musicColors.amberAccent
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        if (!line.translation.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = line.translation,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isCurrent) musicColors.amberAccent.copy(alpha = 0.88f)
                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            if (isSynced) {
                Row(
                    modifier = Modifier.padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "-0.5s",
                        style = musicColors.monoLabel,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onAdjustOffset(-500L) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                    Text(
                        text = if (lyricOffsetMs == 0L) "0.0s" else "%+.1fs".format(lyricOffsetMs / 1000.0),
                        style = musicColors.monoLabel,
                        color = musicColors.amberAccent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onAdjustOffset(0L) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                    Text(
                        text = "+0.5s",
                        style = musicColors.monoLabel,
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

/**
 * 开放曲库（Audius）官方社区评论底部弹窗：支持作者赞过标识与时间点点击跳转。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TrackCommentsBottomSheet(
    trackTitle: String,
    comments: List<TrackCommentItem>,
    isLoading: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
    onSeekToSeconds: (Int) -> Unit
) {
    val musicColors = LocalMusicColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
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
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "社区乐评",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "$trackTitle · Audius 开放社区",
                        style = musicColors.monoLabel,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (comments.isNotEmpty()) {
                    Text(
                        text = "${comments.size} 条",
                        style = musicColors.monoLabel,
                        color = musicColors.amberAccent
                    )
                }
            }

            HorizontalDivider(color = musicColors.hairline, thickness = 0.5.dp)

            when {
                isLoading && comments.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            strokeWidth = 1.8.dp,
                            color = musicColors.amberAccent,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                errorMessage != null && comments.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "乐评加载失败：$errorMessage",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        TextButton(onClick = onRetry) {
                            Text("重试", color = musicColors.amberAccent)
                        }
                    }
                }
                comments.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "这首歌暂时还没有社区乐评",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(420.dp),
                        contentPadding = PaddingValues(vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        itemsIndexed(comments, key = { _, c -> c.id }) { idx, c ->
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        if (!c.avatarUrl.isNullOrBlank()) {
                                            AsyncImage(
                                                model = c.avatarUrl,
                                                contentDescription = c.authorName,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = c.authorName.take(1).uppercase(),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = musicColors.amberAccent
                                                )
                                            }
                                        }
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = c.authorName,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (c.isArtistReacted) {
                                                Surface(
                                                    shape = RoundedCornerShape(4.dp),
                                                    color = musicColors.badgeBg
                                                ) {
                                                    Text(
                                                        text = "作者赞过",
                                                        style = musicColors.monoLabel,
                                                        color = musicColors.amberAccent,
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                            if (c.createdAtDisplay.isNotBlank()) {
                                                Text(
                                                    text = c.createdAtDisplay,
                                                    style = musicColors.monoLabel,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(4.dp))

                                        Text(
                                            text = c.message,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )

                                        if (c.trackTimestampSec != null || c.reactCount > 0) {
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                c.trackTimestampSec?.let { sec ->
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = musicColors.badgeBg,
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(6.dp))
                                                            .clickable { onSeekToSeconds(sec) }
                                                    ) {
                                                        Text(
                                                            text = "跳转 ${formatDuration(sec * 1000L)}",
                                                            style = musicColors.monoLabel,
                                                            color = musicColors.amberAccent,
                                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                                if (c.reactCount > 0) {
                                                    Text(
                                                        text = "♥ ${c.reactCount}",
                                                        style = musicColors.monoLabel,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                if (idx < comments.lastIndex) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    HorizontalDivider(
                                        color = musicColors.hairline.copy(alpha = 0.65f),
                                        thickness = 0.5.dp,
                                        modifier = Modifier.padding(start = 42.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
