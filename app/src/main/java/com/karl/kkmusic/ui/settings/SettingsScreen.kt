package com.karl.kkmusic.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.karl.kkmusic.BuildConfig
import com.karl.kkmusic.domain.model.MusicArtistPreset
import com.karl.kkmusic.domain.model.MusicThemeMode
import com.karl.kkmusic.ui.MusicViewModel
import com.karl.kkmusic.ui.theme.LocalMusicColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: MusicViewModel,
    onBack: () -> Unit
) {
    val musicColors = LocalMusicColors.current
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val cacheSizeMb by viewModel.cacheSizeMb.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.refreshCacheSize()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Text(
                text = "设置",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        HorizontalDivider(color = musicColors.hairline, thickness = 0.5.dp)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. 视觉与艺术配色
            SettingsCard(title = "视觉与艺术主题") {
                Text(
                    text = "明暗模式",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        MusicThemeMode.SYSTEM to "跟随系统",
                        MusicThemeMode.LIGHT to "素雅浅色",
                        MusicThemeMode.DARK to "墨韵深色"
                    ).forEach { (mode, label) ->
                        FilterChip(
                            selected = prefs.themeMode == mode,
                            onClick = { viewModel.setThemeMode(mode) },
                            label = { Text(label) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "艺术画派配色（与 KK Calendar 同源）",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                val swatches = mapOf(
                    MusicArtistPreset.MORANDI to Pair(Color(0xFF6D8276), Color(0xFFB57367)),
                    MusicArtistPreset.WU_GUANZHONG to Pair(Color(0xFFC2493A), Color(0xFF467969)),
                    MusicArtistPreset.SONG_RUYAO to Pair(Color(0xFF557D82), Color(0xFFB55D50)),
                    MusicArtistPreset.KENYA_HARA to Pair(Color(0xFFB84A3E), Color(0xFF333333)),
                    MusicArtistPreset.DYNAMIC to Pair(Color(0xFF6B7B8C), Color(0xFFA08D7A))
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MusicArtistPreset.entries.forEach { preset ->
                        val selected = prefs.artistPreset == preset
                        val pair = swatches[preset] ?: (Color.Gray to Color.DarkGray)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { viewModel.setArtistPreset(preset) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(pair.first)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(pair.second)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = preset.displayName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                if (selected) {
                                    Text(
                                        text = "使用中",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "播放页封面微氛围晕染",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "从专辑封面提取低饱和柔和色晕染顶部背景",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = prefs.coverTintEnabled,
                        onCheckedChange = { viewModel.setCoverTintEnabled(it) }
                    )
                }
            }

            // 2. 本地扫描设置
            SettingsCard(title = "本地曲库过滤") {
                Text(
                    text = "忽略短于以下时长的音频（过滤微信语音与提示音）",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "不过滤", 15 to "15 秒", 30 to "30 秒", 60 to "60 秒").forEach { (sec, label) ->
                        FilterChip(
                            selected = prefs.minDurationSeconds == sec,
                            onClick = { viewModel.setMinDurationSeconds(sec) },
                            label = { Text(label) }
                        )
                    }
                }
                OutlinedButton(onClick = { viewModel.scanLocalAudio() }) {
                    Text("立即重新扫描本机音频")
                }
            }

            // 3. 音频缓存
            SettingsCard(title = "私有云与播客流媒体缓存") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "边听边缓存（上限 512 MB）",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "当前已占用：%.1f MB".format(cacheSizeMb),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(onClick = { viewModel.clearAudioCache() }) {
                        Text("清空缓存")
                    }
                }
            }

            // 4. 纯净宣言
            SettingsCard(title = "关于 KK Music") {
                Text(
                    text = "KK Music v${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = "0 广告 · 0 第三方追踪 SDK · 0 后台定时唤醒 · 仅申请必要音频读取权限。\n支持本地 Hi-Fi 无损、Navidrome / OpenSubsonic、WebDAV、全球免费网络电台、开源播客 RSS 与桌面播控小组件。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    val musicColors = LocalMusicColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.6.dp, musicColors.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            content()
        }
    }
}
