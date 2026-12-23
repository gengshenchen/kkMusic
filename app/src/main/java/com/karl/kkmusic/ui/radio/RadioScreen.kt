package com.karl.kkmusic.ui.radio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.karl.kkmusic.data.remote.RadioBrowserClient
import com.karl.kkmusic.domain.model.RadioStationItem
import com.karl.kkmusic.domain.model.TrackSourceType
import com.karl.kkmusic.ui.MusicViewModel
import com.karl.kkmusic.ui.components.AudioEqualizerBars
import com.karl.kkmusic.ui.components.EditorialPill
import com.karl.kkmusic.ui.components.EditorialSearchBar
import com.karl.kkmusic.ui.components.MusicIcons
import com.karl.kkmusic.ui.components.SleepTimerDialog
import com.karl.kkmusic.ui.components.formatDuration
import com.karl.kkmusic.ui.theme.LocalMusicColors
import kotlin.math.roundToInt

private const val TAG_FAVORITES_ONLY = "__favorites_only__"

/**
 * KK Music 专属收音机界面：
 * - Braun / 德生风格精密调频刻度盘（支持手指拖动刻度搜台、上一台/下一台直切、定时关闭）；
 * - 闽南语 / 福建本地 / 台湾电台三大直达分区 + 全球电台搜索；
 * - 支持手动添加自定义直播流频点（.m3u8 / .mp3 / .aac）。
 */
@Composable
fun RadioScreen(
    viewModel: MusicViewModel,
    onOpenFullPlayer: () -> Unit
) {
    val musicColors = LocalMusicColors.current
    val stations by viewModel.radioStations.collectAsStateWithLifecycle()
    val favoriteRadios by viewModel.favoriteRadios.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoadingRadio.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()

    var selectedTag by rememberSaveable { mutableStateOf(RadioBrowserClient.TAG_HOKKIEN_FEATURED) }
    var searchText by rememberSaveable { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (stations.isEmpty()) {
            viewModel.loadRadioByTag(selectedTag)
        }
    }

    val displayedStations: List<RadioStationItem> = remember(selectedTag, stations, favoriteRadios) {
        if (selectedTag == TAG_FAVORITES_ONLY) favoriteRadios else stations
    }

    val currentTrack = playbackState.currentTrack
    val isCurrentRadio = currentTrack?.sourceType == TrackSourceType.RADIO
    val activeUuid = if (isCurrentRadio) currentTrack?.id?.removePrefix("radio:") else null

    // 当前刻度盘锁定电台：优先当前正在播放的电台，否则默认定位列表第一个台
    val activeIndexInList = remember(displayedStations, activeUuid) {
        if (activeUuid != null) displayedStations.indexOfFirst { it.uuid == activeUuid } else -1
    }
    val tunerStation: RadioStationItem? = remember(
        displayedStations,
        favoriteRadios,
        activeUuid,
        activeIndexInList,
        currentTrack
    ) {
        when {
            activeIndexInList >= 0 -> displayedStations[activeIndexInList]
            activeUuid != null -> {
                favoriteRadios.firstOrNull { it.uuid == activeUuid }
                    ?: currentTrack?.let { t ->
                        RadioStationItem(
                            uuid = activeUuid,
                            name = t.title,
                            streamUrl = t.mediaUri,
                            faviconUrl = t.artworkUri,
                            country = t.artist,
                            tags = t.formatLabel,
                            bitrate = t.bitrateKbps,
                            codec = t.formatLabel,
                            isHls = t.isHls,
                            isFavorite = favoriteRadios.any { it.uuid == activeUuid }
                        )
                    }
            }
            else -> displayedStations.firstOrNull()
        }
    }

    if (showSleepDialog) {
        SleepTimerDialog(
            remainingMs = playbackState.sleepTimerRemainingMs,
            onDismiss = { showSleepDialog = false },
            onSelectMinutes = { viewModel.playback.setSleepTimerMinutes(it) }
        )
    }

    if (showAddDialog) {
        AddCustomRadioDialog(
            onDismiss = { showAddDialog = false },
            onSave = { name, region, url, playNow ->
                viewModel.addCustomRadioStation(
                    name = name,
                    regionNote = region,
                    streamUrl = url,
                    playImmediately = playNow
                )
                showAddDialog = false
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
    ) {
        // 顶部标题栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "收音机",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "FM · 闽南语 · 福建 · 台湾",
                    style = musicColors.monoLabel,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.7.dp, musicColors.cardBorder),
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { showAddDialog = true }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "添加频点",
                        tint = musicColors.amberAccent,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "添加频点",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 精密调频收音机面板
            item(key = "fm_tuner_card") {
                FmRadioTunerCard(
                    station = tunerStation,
                    stationsInBand = displayedStations,
                    activeIndex = if (activeIndexInList >= 0) activeIndexInList else 0,
                    isActiveStationPlaying = isCurrentRadio && tunerStation != null &&
                        activeUuid == tunerStation.uuid && playbackState.isPlaying,
                    isActiveStationBuffering = isCurrentRadio && tunerStation != null &&
                        activeUuid == tunerStation.uuid && playbackState.isBuffering,
                    isCurrentRadio = isCurrentRadio,
                    sleepTimerRemainingMs = playbackState.sleepTimerRemainingMs,
                    onTuneToIndex = { targetIdx ->
                        if (targetIdx in displayedStations.indices) {
                            viewModel.playback.playQueue(displayedStations.map { it.toTrack() }, targetIdx)
                        }
                    },
                    onTogglePlay = {
                        val st = tunerStation ?: return@FmRadioTunerCard
                        if (isCurrentRadio && activeUuid == st.uuid) {
                            viewModel.playback.togglePlayPause()
                        } else {
                            val idx = displayedStations.indexOfFirst { it.uuid == st.uuid }.coerceAtLeast(0)
                            if (displayedStations.isNotEmpty()) {
                                viewModel.playback.playQueue(displayedStations.map { it.toTrack() }, idx)
                            } else {
                                viewModel.playback.playQueue(listOf(st.toTrack()), 0)
                            }
                        }
                    },
                    onPrevStation = {
                        if (displayedStations.isNotEmpty()) {
                            val cur = if (activeIndexInList >= 0) activeIndexInList else 0
                            val prev = if (cur - 1 < 0) displayedStations.lastIndex else cur - 1
                            viewModel.playback.playQueue(displayedStations.map { it.toTrack() }, prev)
                        } else {
                            viewModel.playback.skipPrevious()
                        }
                    },
                    onNextStation = {
                        if (displayedStations.isNotEmpty()) {
                            val cur = if (activeIndexInList >= 0) activeIndexInList else 0
                            val next = (cur + 1) % displayedStations.size
                            viewModel.playback.playQueue(displayedStations.map { it.toTrack() }, next)
                        } else {
                            viewModel.playback.skipNext()
                        }
                    },
                    onToggleFavorite = { st -> viewModel.toggleFavoriteRadio(st) },
                    onOpenSleepTimer = { showSleepDialog = true },
                    onOpenFullPlayer = onOpenFullPlayer
                )
            }

            // 搜索栏
            item(key = "radio_search") {
                EditorialSearchBar(
                    value = searchText,
                    onValueChange = { searchText = it },
                    placeholder = "",
                    trailingActionLabel = "搜台",
                    onTrailingAction = {
                        if (searchText.isNotBlank()) {
                            selectedTag = ""
                            viewModel.searchRadio(searchText)
                        }
                    },
                    onClear = {
                        selectedTag = RadioBrowserClient.TAG_HOKKIEN_FEATURED
                        viewModel.loadRadioByTag(RadioBrowserClient.TAG_HOKKIEN_FEATURED)
                    }
                )
            }

            // 专区波段胶囊（闽南语 / 福建本地 / 台湾电台 置顶）
            item(key = "radio_band_pills") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    if (favoriteRadios.isNotEmpty()) {
                        item(key = TAG_FAVORITES_ONLY) {
                            EditorialPill(
                                label = "收藏 (${favoriteRadios.size})",
                                selected = selectedTag == TAG_FAVORITES_ONLY,
                                onClick = {
                                    selectedTag = TAG_FAVORITES_ONLY
                                    searchText = ""
                                }
                            )
                        }
                    }
                    items(RadioBrowserClient.CURATED_TAGS, key = { it.first }) { (tagKey, label) ->
                        EditorialPill(
                            label = label,
                            selected = selectedTag == tagKey,
                            onClick = {
                                selectedTag = tagKey
                                searchText = ""
                                viewModel.loadRadioByTag(tagKey)
                            }
                        )
                    }
                }
            }

            // 频道数量与提示条
            item(key = "radio_section_meta") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val bandTitle = when (selectedTag) {
                        TAG_FAVORITES_ONLY -> "我的收藏与自建频点"
                        "" -> "搜索结果「$searchText」"
                        else -> RadioBrowserClient.CURATED_TAGS.firstOrNull { it.first == selectedTag }?.second ?: "电台列表"
                    }
                    Text(
                        text = "$bandTitle · ${displayedStations.size} 台",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (selectedTag == RadioBrowserClient.TAG_HOKKIEN_FEATURED ||
                        selectedTag == RadioBrowserClient.TAG_TAIWAN_FEATURED
                    ) {
                        Text(
                            text = "纯净直连 · 0 广告",
                            style = musicColors.monoLabel,
                            color = musicColors.badgeText
                        )
                    }
                }
            }

            if (isLoading && displayedStations.isNotEmpty()) {
                item(key = "radio_refresh_bar") {
                    LinearProgressIndicator(
                        color = musicColors.amberAccent,
                        trackColor = musicColors.hairline,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.8.dp)
                    )
                }
            }

            // 频道列表
            if (isLoading && displayedStations.isEmpty()) {
                item(key = "radio_loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            strokeWidth = 1.8.dp,
                            color = musicColors.amberAccent,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            } else if (displayedStations.isEmpty()) {
                item(key = "radio_empty") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (selectedTag == TAG_FAVORITES_ONLY) "还没有收藏电台，点亮红心或添加频点即可保存"
                            else "暂无匹配电台，试试换个关键词或切换分区",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (selectedTag != TAG_FAVORITES_ONLY) {
                            TextButton(
                                onClick = {
                                    val fallback = selectedTag.ifBlank { RadioBrowserClient.TAG_HOKKIEN_FEATURED }
                                    selectedTag = fallback
                                    viewModel.loadRadioByTag(fallback)
                                }
                            ) {
                                Text("重新加载", color = musicColors.amberAccent)
                            }
                        }
                    }
                }
            } else {
                itemsIndexed(displayedStations, key = { _, st -> st.uuid }) { idx, station ->
                    RadioStationListRow(
                        station = station,
                        isActive = activeUuid == station.uuid,
                        isPlaying = playbackState.isPlaying,
                        isBuffering = playbackState.isBuffering,
                        showDivider = idx < displayedStations.lastIndex,
                        onPlay = {
                            viewModel.playback.playQueue(displayedStations.map { it.toTrack() }, idx)
                        },
                        onToggleFavorite = { viewModel.toggleFavoriteRadio(station) }
                    )
                }
            }
        }
    }
}

/**
 * Braun / 德生风格精密调频收音机面板：
 * 频率数字表盘 + 手指可拖动的模拟调频刻度尺 + 一键上一台/播放/下一台。
 */
@Composable
private fun FmRadioTunerCard(
    station: RadioStationItem?,
    stationsInBand: List<RadioStationItem>,
    activeIndex: Int,
    isActiveStationPlaying: Boolean,
    isActiveStationBuffering: Boolean,
    isCurrentRadio: Boolean,
    sleepTimerRemainingMs: Long,
    onTuneToIndex: (Int) -> Unit,
    onTogglePlay: () -> Unit,
    onPrevStation: () -> Unit,
    onNextStation: () -> Unit,
    onToggleFavorite: (RadioStationItem) -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenFullPlayer: () -> Unit
) {
    val musicColors = LocalMusicColors.current
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubIndex by remember(activeIndex, stationsInBand.size) {
        mutableIntStateOf(activeIndex.coerceIn(0, (stationsInBand.size - 1).coerceAtLeast(0)))
    }
    val previewStation = if (isScrubbing && scrubIndex in stationsInBand.indices) {
        stationsInBand[scrubIndex]
    } else {
        station
    }
    val dialIndex = if (isScrubbing) scrubIndex else activeIndex

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.8.dp, musicColors.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            // 顶部状态灯 + 定时关闭 + 收藏
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    when {
                        isScrubbing -> {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(musicColors.amberAccent)
                            )
                            Text(
                                text = "调谐选台 · 松手即播",
                                style = musicColors.monoLabel,
                                color = musicColors.amberAccent
                            )
                        }
                        isActiveStationBuffering -> {
                            CircularProgressIndicator(
                                strokeWidth = 1.6.dp,
                                color = musicColors.amberAccent,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = "正在调谐信号…",
                                style = musicColors.monoLabel,
                                color = musicColors.amberAccent
                            )
                        }
                        isActiveStationPlaying -> {
                            AudioEqualizerBars(
                                isPlaying = true,
                                barCount = 3,
                                barWidth = 2.dp,
                                maxHeight = 10.dp,
                                color = musicColors.amberAccent
                            )
                            Text(
                                text = "ON AIR · 直播中",
                                style = musicColors.monoLabel,
                                color = musicColors.amberAccent
                            )
                        }
                        else -> {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
                            )
                            Text(
                                text = "TUNER STANDBY",
                                style = musicColors.monoLabel,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val hasTimer = sleepTimerRemainingMs > 0L
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (hasTimer) musicColors.badgeBg else Color.Transparent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onOpenSleepTimer)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = MusicIcons.SleepMoon,
                                contentDescription = "定时关闭",
                                tint = if (hasTimer) musicColors.amberAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                            if (hasTimer) {
                                Text(
                                    text = formatDuration(sleepTimerRemainingMs),
                                    style = musicColors.monoLabel,
                                    color = musicColors.amberAccent
                                )
                            }
                        }
                    }
                    if (previewStation != null) {
                        IconButton(
                            onClick = { onToggleFavorite(previewStation) },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                imageVector = if (previewStation.isFavorite) MusicIcons.HeartFilled else MusicIcons.HeartOutline,
                                contentDescription = "收藏当前电台",
                                tint = if (previewStation.isFavorite) musicColors.heartActive
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 频率数字显示 + 台名与地区信息
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = previewStation?.frequencyLabel() ?: "FM --.-",
                        fontSize = 28.sp,
                        lineHeight = 32.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.6.sp,
                        color = if (isActiveStationPlaying || isScrubbing) musicColors.amberAccent
                        else MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = previewStation?.name ?: "请选择下方频道",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = buildList {
                        previewStation?.regionDisplay()?.takeIf { it.isNotBlank() }?.let(::add)
                        previewStation?.let { st ->
                            when {
                                st.isHls -> add("HLS 高清流")
                                st.codec.isNotBlank() && !st.codec.equals("UNKNOWN", true) -> {
                                    add(if (st.bitrate > 0) "${st.codec} ${st.bitrate}k" else st.codec)
                                }
                            }
                        }
                    }.joinToString(" · ")
                    if (meta.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (isCurrentRadio) {
                    TextButton(
                        onClick = onOpenFullPlayer,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "黑胶全屏",
                            style = MaterialTheme.typography.labelMedium,
                            color = musicColors.amberAccent
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 拟真可拖动 FM 刻度尺
            FmTuningDialScale(
                stationCount = stationsInBand.size,
                activeIndex = dialIndex,
                isLive = isActiveStationPlaying || isActiveStationBuffering || isScrubbing,
                onScrubChange = { idx ->
                    isScrubbing = true
                    scrubIndex = idx
                },
                onScrubFinished = { idx ->
                    isScrubbing = false
                    onTuneToIndex(idx)
                }
            )

            Spacer(modifier = Modifier.height(12.dp))

            // 底部精密播控栏：上一台 / 播放暂停 / 下一台
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onPrevStation)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = MusicIcons.SkipPrevious,
                            contentDescription = "上一台",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "上一台",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // 中央播放/暂停琥珀圆钮
                Surface(
                    shape = CircleShape,
                    color = musicColors.amberAccent,
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onTogglePlay)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        when {
                            isActiveStationBuffering -> CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            isActiveStationPlaying -> Icon(
                                imageVector = MusicIcons.Pause,
                                contentDescription = "暂停收音机",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                            else -> Icon(
                                imageVector = MusicIcons.Play,
                                contentDescription = "收听当前电台",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onNextStation)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = "下一台",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Icon(
                            imageVector = MusicIcons.SkipNext,
                            contentDescription = "下一台",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * 可点击/手指水平滑动调台的拟真 FM 刻度表盘。
 */
@Composable
private fun FmTuningDialScale(
    stationCount: Int,
    activeIndex: Int,
    isLive: Boolean,
    onScrubChange: (Int) -> Unit,
    onScrubFinished: (Int) -> Unit
) {
    val musicColors = LocalMusicColors.current
    val tickColor = MaterialTheme.colorScheme.onSurfaceVariant
    val needleColor = musicColors.amberAccent
    val wellBg = MaterialTheme.colorScheme.surfaceVariant
    val borderColor = musicColors.hairline
    var lastDragX by remember { mutableFloatStateOf(0f) }

    fun xToIndex(x: Float, widthPx: Float, count: Int): Int {
        if (count <= 1 || widthPx <= 0f) return 0
        val pad = widthPx * 0.05f
        val usable = (widthPx - pad * 2f).coerceAtLeast(1f)
        val frac = ((x - pad) / usable).coerceIn(0f, 1f)
        return (frac * (count - 1)).roundToInt().coerceIn(0, count - 1)
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(wellBg)
                .pointerInput(stationCount) {
                    detectTapGestures { offset ->
                        if (stationCount > 0) {
                            val idx = xToIndex(offset.x, size.width.toFloat(), stationCount)
                            onScrubFinished(idx)
                        }
                    }
                }
                .pointerInput(stationCount) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            lastDragX = offset.x
                            if (stationCount > 0) {
                                onScrubChange(xToIndex(offset.x, size.width.toFloat(), stationCount))
                            }
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            lastDragX = (lastDragX + dragAmount).coerceIn(0f, size.width.toFloat())
                            if (stationCount > 0) {
                                onScrubChange(xToIndex(lastDragX, size.width.toFloat(), stationCount))
                            }
                        },
                        onDragEnd = {
                            if (stationCount > 0) {
                                onScrubFinished(xToIndex(lastDragX, size.width.toFloat(), stationCount))
                            }
                        },
                        onDragCancel = {
                            if (stationCount > 0) {
                                onScrubFinished(activeIndex.coerceIn(0, stationCount - 1))
                            }
                        }
                    )
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val padX = w * 0.05f
                val usableW = (w - padX * 2f).coerceAtLeast(1f)

                // 外框细线
                drawRoundRect(
                    color = borderColor,
                    topLeft = Offset(0.5f, 0.5f),
                    size = Size(w - 1f, h - 1f),
                    cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 0.8.dp.toPx())
                )

                // 中央基准水平细轨
                val midY = h * 0.62f
                drawLine(
                    color = tickColor.copy(alpha = 0.20f),
                    start = Offset(padX, midY),
                    end = Offset(w - padX, midY),
                    strokeWidth = 1.dp.toPx()
                )

                // 41 根精密调频刻度线（每 5 格大刻度）
                val totalTicks = 40
                for (i in 0..totalTicks) {
                    val x = padX + (i.toFloat() / totalTicks) * usableW
                    val isMajor = i % 5 == 0
                    val tickTop = if (isMajor) h * 0.24f else h * 0.42f
                    val tickBottom = if (isMajor) h * 0.78f else h * 0.68f
                    drawLine(
                        color = tickColor.copy(alpha = if (isMajor) 0.58f else 0.28f),
                        start = Offset(x, tickTop),
                        end = Offset(x, tickBottom),
                        strokeWidth = if (isMajor) 1.3.dp.toPx() else 0.9.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // 当前台位对应的琥珀调谐指针 + 柔和辉光
                val needleFrac = when {
                    stationCount <= 1 -> 0.5f
                    else -> activeIndex.coerceIn(0, stationCount - 1).toFloat() / (stationCount - 1).toFloat()
                }
                val needleX = padX + needleFrac * usableW
                if (isLive) {
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                needleColor.copy(alpha = 0.28f),
                                Color.Transparent
                            ),
                            startX = needleX - 18.dp.toPx(),
                            endX = needleX + 18.dp.toPx()
                        ),
                        topLeft = Offset(needleX - 18.dp.toPx(), 2.dp.toPx()),
                        size = Size(36.dp.toPx(), h - 4.dp.toPx())
                    )
                }
                // 指针主干
                drawLine(
                    color = needleColor,
                    start = Offset(needleX, 5.dp.toPx()),
                    end = Offset(needleX, h - 5.dp.toPx()),
                    strokeWidth = 2.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
                // 顶部三角指示头
                val triHalf = 4.dp.toPx()
                val triPath = Path().apply {
                    moveTo(needleX - triHalf, 2.dp.toPx())
                    lineTo(needleX + triHalf, 2.dp.toPx())
                    lineTo(needleX, 7.5.dp.toPx())
                    close()
                }
                drawPath(path = triPath, color = needleColor)
            }
        }

        // 刻度盘下方 FM 频率参考数字
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            listOf("88", "92", "96", "100", "104", "108 MHz").forEach { mark ->
                Text(
                    text = mark,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            }
        }
    }
}

@Composable
private fun RadioStationListRow(
    station: RadioStationItem,
    isActive: Boolean,
    isPlaying: Boolean,
    isBuffering: Boolean,
    showDivider: Boolean,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val musicColors = LocalMusicColors.current
    val freq = remember(station.name, station.tags, station.isHls) { station.frequencyLabel() }
    val parts = remember(freq) { freq.split(" ").filter { it.isNotBlank() } }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(if (isActive) musicColors.badgeBg.copy(alpha = 0.72f) else Color.Transparent)
                .clickable(onClick = onPlay)
                .padding(horizontal = 6.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 左侧频点徽章（有清晰台标则展示台标，无台标展示精密 FM 频率块）
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isActive) musicColors.amberAccent.copy(alpha = 0.18f)
                else MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(
                    width = if (isActive) 0.9.dp else 0.5.dp,
                    color = if (isActive) musicColors.amberAccent.copy(alpha = 0.65f) else musicColors.hairline
                ),
                modifier = Modifier.size(width = 50.dp, height = 44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (!station.faviconUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = station.faviconUrl,
                            contentDescription = station.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = parts.firstOrNull() ?: "LIVE",
                                fontSize = 9.sp,
                                lineHeight = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Medium,
                                color = if (isActive) musicColors.amberAccent
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = parts.lastOrNull()?.takeIf { parts.size > 1 } ?: "LIVE",
                                fontSize = 11.5.sp,
                                lineHeight = 14.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isActive) musicColors.amberAccent
                                else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    if (isActive) {
                        when {
                            isBuffering -> CircularProgressIndicator(
                                strokeWidth = 1.6.dp,
                                color = musicColors.amberAccent,
                                modifier = Modifier.size(12.dp)
                            )
                            isPlaying -> AudioEqualizerBars(
                                isPlaying = true,
                                barCount = 3,
                                barWidth = 2.dp,
                                maxHeight = 11.dp,
                                color = musicColors.amberAccent
                            )
                            else -> Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(musicColors.amberAccent)
                            )
                        }
                    }
                    Text(
                        text = station.name,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (isActive) FontWeight.Medium else FontWeight.Normal,
                        color = if (isActive) musicColors.amberAccent else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = when {
                            isActive && isBuffering -> "连接中…"
                            isActive && isPlaying -> "直播中"
                            else -> buildString {
                                if (station.isHls) append("HLS")
                                else if (station.codec.isNotBlank() && !station.codec.equals("UNKNOWN", true)) append(station.codec)
                                else append("LIVE")
                                if (station.bitrate > 0) append(" ${station.bitrate}k")
                            }
                        },
                        style = musicColors.monoLabel,
                        color = musicColors.badgeText
                    )
                    val meta = station.regionDisplay().ifBlank { station.tags }
                    if (meta.isNotBlank()) {
                        Text(
                            text = "· $meta",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            IconButton(onClick = onToggleFavorite, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = if (station.isFavorite) MusicIcons.HeartFilled else MusicIcons.HeartOutline,
                    contentDescription = "收藏电台",
                    tint = if (station.isFavorite) musicColors.heartActive
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        if (showDivider) {
            HorizontalDivider(
                color = musicColors.hairline,
                thickness = 0.5.dp,
                modifier = Modifier.padding(start = 68.dp)
            )
        }
    }
}

/**
 * 手动添加自定义电台直播流弹窗（防误触退出）。
 */
@Composable
private fun AddCustomRadioDialog(
    onDismiss: () -> Unit,
    onSave: (name: String, regionNote: String, streamUrl: String, playNow: Boolean) -> Unit
) {
    val musicColors = LocalMusicColors.current
    var name by rememberSaveable { mutableStateOf("") }
    var regionNote by rememberSaveable { mutableStateOf("") }
    var streamUrl by rememberSaveable { mutableStateOf("") }
    var errorHint by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnClickOutside = false),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = "添加自定义电台频点",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "支持标准网络电台直播流（.m3u8 / .mp3 / .aac / Icecast），保存后自动加入你的「收藏」波段。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        errorHint = null
                    },
                    label = { Text("电台名称（必填）") },
                    placeholder = { Text("如：厦门闽南之声 FM101.2") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = regionNote,
                    onValueChange = { regionNote = it },
                    label = { Text("地区 / 方言备注（可选）") },
                    placeholder = { Text("如：福建厦门 · 闽南语") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = streamUrl,
                    onValueChange = {
                        streamUrl = it
                        errorHint = null
                    },
                    label = { Text("直播流地址（必填）") },
                    placeholder = { Text("http:// 或 https:// 开头") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                errorHint?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = name.trim()
                    val cleanUrl = streamUrl.trim()
                    when {
                        cleanName.isBlank() -> errorHint = "请输入电台名称"
                        !cleanUrl.startsWith("http://", true) && !cleanUrl.startsWith("https://", true) -> {
                            errorHint = "请输入以 http:// 或 https:// 开头的直播流地址"
                        }
                        else -> onSave(cleanName, regionNote.trim(), cleanUrl, true)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = musicColors.amberAccent)
            ) {
                Text("保存并收听")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}
