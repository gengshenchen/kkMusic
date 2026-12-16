package com.karl.kkmusic.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider as GlanceColorProvider
import com.karl.kkmusic.KkMusicApp
import com.karl.kkmusic.MainActivity
import com.karl.kkmusic.data.local.WidgetSnapshot

private val CMD_KEY = ActionParameters.Key<String>("cmd")
private const val CMD_TOGGLE = "toggle"
private const val CMD_NEXT = "next"
private const val CMD_PREV = "prev"

/**
 * 挂起等待播放指令执行完毕并立刻落盘同步小组件状态，避免异步竞态导致图标/文字不刷新。
 */
class WidgetPlaybackAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val app = context.applicationContext as? KkMusicApp ?: return
        when (parameters[CMD_KEY]) {
            CMD_TOGGLE -> app.playbackManager.togglePlayPauseSuspending()
            CMD_NEXT -> app.playbackManager.skipNextSuspending()
            CMD_PREV -> app.playbackManager.skipPreviousSuspending()
        }
    }
}

private object MorandiWidgetPalette {
    val bg: GlanceColorProvider = ColorProvider(day = Color(0xFFF5F1EB), night = Color(0xFF171513))
    val card: GlanceColorProvider = ColorProvider(day = Color(0xFFFBF9F5), night = Color(0xFF211E1B))
    val primary: GlanceColorProvider = ColorProvider(day = Color(0xFF6D8276), night = Color(0xFF93AE9E))
    val primarySoft: GlanceColorProvider = ColorProvider(day = Color(0xFFE5ECE7), night = Color(0xFF26332C))
    val warm: GlanceColorProvider = ColorProvider(day = Color(0xFFB57367), night = Color(0xFFCF8D81))
    val onSurface: GlanceColorProvider = ColorProvider(day = Color(0xFF3A3531), night = Color(0xFFEDE7DF))
    val muted: GlanceColorProvider = ColorProvider(day = Color(0xFF8C847B), night = Color(0xFF978F86))
    val onPrimary: GlanceColorProvider = ColorProvider(day = Color(0xFFFFFFFF), night = Color(0xFF161D19))
}

/**
 * 4×2 莫兰迪桌面播控小组件：
 * 在 provideContent 内响应式订阅 widgetSnapshotFlow，播放/暂停/切歌/歌词变更均即时重绘。
 */
class MusicPlayer4x2Widget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as KkMusicApp
        val initial = runCatching { app.preferencesStore.readWidgetSnapshot() }
            .getOrDefault(WidgetSnapshot("", "", "", isPlaying = false, isBuffering = false, formatLabel = ""))

        provideContent {
            val snapshot by app.preferencesStore.widgetSnapshotFlow.collectAsState(initial = initial)
            Music4x2Content(snapshot = snapshot)
        }
    }
}

@Composable
private fun Music4x2Content(snapshot: WidgetSnapshot) {
    val hasTrack = snapshot.title.isNotBlank()
    val title = snapshot.title.ifBlank { "KK Music" }
    val subtitle = when {
        snapshot.isBuffering -> "正在连接音频流…"
        hasTrack -> snapshot.lyric.ifBlank { snapshot.artist.ifBlank { "纯净无损音乐" } }
        else -> "轻触开启纯净音乐之旅"
    }
    val badge = when {
        snapshot.isBuffering -> "缓冲中"
        snapshot.isPlaying -> snapshot.formatLabel.ifBlank { "播放中" }
        hasTrack -> "已暂停"
        else -> "Hi-Fi"
    }
    val playSymbol = when {
        snapshot.isBuffering -> "…"
        snapshot.isPlaying -> "❚❚"
        else -> "▶"
    }

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(22.dp)
            .background(MorandiWidgetPalette.bg)
            .padding(14.dp)
    ) {
        Row(
            modifier = GlanceModifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 左侧莫兰迪黑胶圆徽（播放中显示暖陶土音符，暂停显示鼠尾草 KK）
            Box(
                modifier = GlanceModifier
                    .size(64.dp)
                    .cornerRadius(32.dp)
                    .background(if (snapshot.isPlaying) MorandiWidgetPalette.primary else MorandiWidgetPalette.primarySoft)
                    .clickable(actionStartActivity<MainActivity>()),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = GlanceModifier
                        .size(28.dp)
                        .cornerRadius(14.dp)
                        .background(if (snapshot.isPlaying) MorandiWidgetPalette.warm else MorandiWidgetPalette.card),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (snapshot.isPlaying) "♪" else "KK",
                        style = TextStyle(
                            color = if (snapshot.isPlaying) MorandiWidgetPalette.onPrimary else MorandiWidgetPalette.primary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    )
                }
            }

            Spacer(modifier = GlanceModifier.width(14.dp))

            // 右侧曲目信息与三联播控按钮
            Column(
                modifier = GlanceModifier.defaultWeight(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .clickable(actionStartActivity<MainActivity>()),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        maxLines = 1,
                        style = TextStyle(
                            color = MorandiWidgetPalette.onSurface,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        modifier = GlanceModifier.defaultWeight()
                    )
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Box(
                        modifier = GlanceModifier
                            .cornerRadius(6.dp)
                            .background(if (snapshot.isPlaying) MorandiWidgetPalette.primarySoft else MorandiWidgetPalette.card)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = badge,
                            maxLines = 1,
                            style = TextStyle(
                                color = if (snapshot.isPlaying || snapshot.isBuffering) MorandiWidgetPalette.primary else MorandiWidgetPalette.muted,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Medium
                            )
                        )
                    }
                }

                Spacer(modifier = GlanceModifier.height(3.dp))

                Text(
                    text = subtitle,
                    maxLines = 1,
                    style = TextStyle(
                        color = if (snapshot.isBuffering) MorandiWidgetPalette.primary else MorandiWidgetPalette.muted,
                        fontSize = 11.sp
                    ),
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .clickable(actionStartActivity<MainActivity>())
                )

                Spacer(modifier = GlanceModifier.height(10.dp))

                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WidgetControlButton(
                        symbol = "⏮",
                        active = false,
                        onClick = actionRunCallback<WidgetPlaybackAction>(
                            actionParametersOf(CMD_KEY to CMD_PREV)
                        )
                    )
                    Spacer(modifier = GlanceModifier.width(10.dp))
                    WidgetControlButton(
                        symbol = playSymbol,
                        active = true,
                        isWarmAccent = snapshot.isPlaying,
                        onClick = actionRunCallback<WidgetPlaybackAction>(
                            actionParametersOf(CMD_KEY to CMD_TOGGLE)
                        )
                    )
                    Spacer(modifier = GlanceModifier.width(10.dp))
                    WidgetControlButton(
                        symbol = "⏭",
                        active = false,
                        onClick = actionRunCallback<WidgetPlaybackAction>(
                            actionParametersOf(CMD_KEY to CMD_NEXT)
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun WidgetControlButton(
    symbol: String,
    active: Boolean,
    isWarmAccent: Boolean = false,
    onClick: androidx.glance.action.Action
) {
    val bgColor = when {
        !active -> MorandiWidgetPalette.card
        isWarmAccent -> MorandiWidgetPalette.warm
        else -> MorandiWidgetPalette.primary
    }
    Box(
        modifier = GlanceModifier
            .size(width = if (active) 48.dp else 38.dp, height = 34.dp)
            .cornerRadius(17.dp)
            .background(bgColor)
            .clickable(onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = symbol,
            style = TextStyle(
                color = if (active) MorandiWidgetPalette.onPrimary else MorandiWidgetPalette.onSurface,
                fontSize = if (active) 12.sp else 13.sp,
                fontWeight = FontWeight.Medium
            )
        )
    }
}

class MusicPlayer4x2WidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MusicPlayer4x2Widget()
}

/**
 * 2×2 极简莫兰迪唱片小组件：
 * 响应式订阅 widgetSnapshotFlow，点击中央圆键即时切换播放/暂停（不误触外层跳转）。
 */
class MusicPlayer2x2Widget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as KkMusicApp
        val initial = runCatching { app.preferencesStore.readWidgetSnapshot() }
            .getOrDefault(WidgetSnapshot("", "", "", isPlaying = false, isBuffering = false, formatLabel = ""))

        provideContent {
            val snapshot by app.preferencesStore.widgetSnapshotFlow.collectAsState(initial = initial)
            Music2x2Content(snapshot = snapshot)
        }
    }
}

@Composable
private fun Music2x2Content(snapshot: WidgetSnapshot) {
    val title = snapshot.title.ifBlank { "KK Music" }
    val artist = when {
        snapshot.isBuffering -> "连接中…"
        snapshot.artist.isNotBlank() -> snapshot.artist
        else -> "纯净音乐"
    }
    val playSymbol = when {
        snapshot.isBuffering -> "…"
        snapshot.isPlaying -> "❚❚"
        else -> "▶"
    }

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(22.dp)
            .background(MorandiWidgetPalette.bg)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = when {
                snapshot.isBuffering -> "缓冲中"
                snapshot.isPlaying -> snapshot.formatLabel.ifBlank { "PLAYING" }
                else -> "KK MUSIC"
            },
            maxLines = 1,
            style = TextStyle(
                color = if (snapshot.isPlaying) MorandiWidgetPalette.warm else MorandiWidgetPalette.primary,
                fontSize = 9.sp,
                fontWeight = FontWeight.Medium
            ),
            modifier = GlanceModifier.clickable(actionStartActivity<MainActivity>())
        )

        Spacer(modifier = GlanceModifier.height(8.dp))

        // 中央独立可点击圆键（与外层标题解耦，避免点击播放误打开主界面）
        Box(
            modifier = GlanceModifier
                .size(50.dp)
                .cornerRadius(25.dp)
                .background(if (snapshot.isPlaying) MorandiWidgetPalette.warm else MorandiWidgetPalette.primary)
                .clickable(
                    actionRunCallback<WidgetPlaybackAction>(
                        actionParametersOf(CMD_KEY to CMD_TOGGLE)
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = playSymbol,
                style = TextStyle(
                    color = MorandiWidgetPalette.onPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            )
        }

        Spacer(modifier = GlanceModifier.height(8.dp))

        Column(
            modifier = GlanceModifier
                .fillMaxWidth()
                .clickable(actionStartActivity<MainActivity>()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                maxLines = 1,
                style = TextStyle(
                    color = MorandiWidgetPalette.onSurface,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                )
            )

            Spacer(modifier = GlanceModifier.height(2.dp))

            Text(
                text = artist,
                maxLines = 1,
                style = TextStyle(
                    color = MorandiWidgetPalette.muted,
                    fontSize = 10.sp,
                    textAlign = TextAlign.Center
                )
            )
        }
    }
}

class MusicPlayer2x2WidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MusicPlayer2x2Widget()
}
