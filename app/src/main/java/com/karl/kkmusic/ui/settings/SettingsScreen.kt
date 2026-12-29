package com.karl.kkmusic.ui.settings

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.karl.kkmusic.BuildConfig
import com.karl.kkmusic.domain.model.MusicThemeMode
import com.karl.kkmusic.ui.MusicViewModel
import com.karl.kkmusic.ui.components.EditorialPill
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
                .padding(horizontal = 10.dp, vertical = 10.dp),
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
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. 外观与暗夜模式（专注单一黑胶暗房视觉体系）
            SettingsSection(title = "外观") {
                Text(
                    text = "显示模式",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        MusicThemeMode.SYSTEM to "跟随系统",
                        MusicThemeMode.LIGHT to "象牙浅色",
                        MusicThemeMode.DARK to "黑胶暗夜"
                    ).forEach { (mode, label) ->
                        EditorialPill(
                            label = label,
                            selected = prefs.themeMode == mode,
                            onClick = { viewModel.setThemeMode(mode) }
                        )
                    }
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "跟随壁纸配色",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = "开启后自动提取手机壁纸主色，同步应用与桌面小组件；关闭则恢复黑胶暗房配色",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = prefs.dynamicColor,
                            onCheckedChange = { viewModel.setDynamicColor(it) },
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = musicColors.amberAccent,
                                checkedThumbColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "播放页封面暖雾微晕染",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "取专辑主色以低饱和暖雾轻染顶部背景",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = prefs.coverTintEnabled,
                        onCheckedChange = { viewModel.setCoverTintEnabled(it) },
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = musicColors.amberAccent,
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                }
            }

            // 2. 本地曲库扫描
            SettingsSection(title = "本地曲库") {
                Text(
                    text = "过滤短于以下时长的音频（自动忽略语音与提示音）",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0 to "不过滤", 15 to "15 秒", 30 to "30 秒", 60 to "60 秒").forEach { (sec, label) ->
                        EditorialPill(
                            label = label,
                            selected = prefs.minDurationSeconds == sec,
                            onClick = { viewModel.setMinDurationSeconds(sec) }
                        )
                    }
                }
                OutlinedButton(onClick = { viewModel.scanLocalAudio() }) {
                    Text("立即重新扫描本机音频")
                }
            }

            // 3. 音频流缓存
            SettingsSection(title = "音频流缓存") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "私有云与播客边听边缓存",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "%.1f MB / 512 MB".format(cacheSizeMb),
                            style = musicColors.monoLabel,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(onClick = { viewModel.clearAudioCache() }) {
                        Text("清空缓存")
                    }
                }
            }

            // 4. 关于
            SettingsSection(title = "关于 KK Music") {
                Text(
                    text = "KK Music v${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = "0 广告 · 0 第三方追踪 · 0 后台定时唤醒 · 仅申请必要音频权限。\n支持本地 Hi-Fi、Navidrome / OpenSubsonic、WebDAV、全球零广告电台、开源播客 RSS 与桌面播控小组件。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit
) {
    val musicColors = LocalMusicColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.6.dp, musicColors.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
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
