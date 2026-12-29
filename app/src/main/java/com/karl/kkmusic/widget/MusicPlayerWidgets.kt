package com.karl.kkmusic.widget

import android.content.Context
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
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
import androidx.glance.color.DynamicThemeColorProviders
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
import androidx.glance.material3.ColorProviders
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider as GlanceColorProvider
import com.karl.kkmusic.KkMusicApp
import com.karl.kkmusic.MainActivity
import com.karl.kkmusic.R
import com.karl.kkmusic.data.local.WidgetSnapshot
import com.karl.kkmusic.domain.model.MusicUserPreferences
import com.karl.kkmusic.ui.theme.VinylAmberDarkScheme
import com.karl.kkmusic.ui.theme.VinylAmberLightScheme

private val CMD_KEY = ActionParameters.Key<String>("cmd")
private const val CMD_TOGGLE = "toggle"
private const val CMD_NEXT = "next"
private const val CMD_PREV = "prev"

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

@Composable
private fun MusicGlanceTheme(
    useDynamicColor: Boolean,
    content: @Composable () -> Unit
) {
    val colors = if (useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        DynamicThemeColorProviders
    } else {
        ColorProviders(
            light = VinylAmberLightScheme,
            dark = VinylAmberDarkScheme
        )
    }
    GlanceTheme(colors = colors, content = content)
}

/**
 * 4×2 播控小组件：定制 XML 矢量图标 + 跟随壁纸配色 / 黑胶暗房双模式 + DataStore 实时刷新。
 */
class MusicPlayer4x2Widget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as KkMusicApp
        val initial = runCatching { app.preferencesStore.readWidgetSnapshot() }
            .getOrDefault(WidgetSnapshot("", "", "", isPlaying = false, isBuffering = false, formatLabel = ""))
        val initialPrefs = runCatching { app.preferencesStore.getPreferencesOnce() }
            .getOrDefault(MusicUserPreferences())

        provideContent {
            val snapshot by app.preferencesStore.widgetSnapshotFlow.collectAsState(initial = initial)
            val prefs by app.preferencesStore.preferencesFlow.collectAsState(initial = initialPrefs)
            MusicGlanceTheme(useDynamicColor = prefs.dynamicColor) {
                Music4x2Content(snapshot = snapshot)
            }
        }
    }
}

@Composable
private fun Music4x2Content(snapshot: WidgetSnapshot) {
    val colors = GlanceTheme.colors
    val hasTrack = snapshot.title.isNotBlank()
    val title = snapshot.title.ifBlank { "KK Music" }
    val subtitle = when {
        snapshot.isBuffering -> "正在连接音频流…"
        hasTrack -> snapshot.lyric.ifBlank { snapshot.artist.ifBlank { "Vinyl Archive" } }
        else -> "轻触开启黑胶听音空间"
    }
    val badge = when {
        snapshot.isBuffering -> "LIVE…"
        snapshot.isPlaying -> snapshot.formatLabel.ifBlank { "PLAYING" }
        hasTrack -> "PAUSED"
        else -> "HI-FI"
    }

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(22.dp)
            .background(colors.widgetBackground)
            .padding(14.dp)
    ) {
        Row(
            modifier = GlanceModifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 左侧圆徽（点击进入主界面）
            Box(
                modifier = GlanceModifier
                    .size(64.dp)
                    .cornerRadius(32.dp)
                    .background(colors.secondaryContainer)
                    .clickable(actionStartActivity<MainActivity>()),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_disc),
                    contentDescription = "KK Music",
                    colorFilter = ColorFilter.tint(
                        if (snapshot.isPlaying) colors.primary else colors.onSurfaceVariant
                    ),
                    modifier = GlanceModifier.size(40.dp)
                )
            }

            Spacer(modifier = GlanceModifier.width(14.dp))

            // 右侧曲目信息与三联矢量播控键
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
                            color = colors.onSurface,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        modifier = GlanceModifier.defaultWeight()
                    )
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Box(
                        modifier = GlanceModifier
                            .cornerRadius(6.dp)
                            .background(if (snapshot.isPlaying || snapshot.isBuffering) colors.primaryContainer else colors.secondaryContainer)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = badge,
                            maxLines = 1,
                            style = TextStyle(
                                color = if (snapshot.isPlaying || snapshot.isBuffering) colors.onPrimaryContainer else colors.onSecondaryContainer,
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
                        color = if (snapshot.isBuffering) colors.primary else colors.onSurfaceVariant,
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
                    WidgetVectorButton(
                        iconRes = R.drawable.ic_widget_prev,
                        contentDescription = "上一首",
                        width = 38.dp,
                        height = 34.dp,
                        iconSize = 17.dp,
                        bgColor = colors.secondaryContainer,
                        tintColor = colors.onSecondaryContainer,
                        onClick = actionRunCallback<WidgetPlaybackAction>(
                            actionParametersOf(CMD_KEY to CMD_PREV)
                        )
                    )
                    Spacer(modifier = GlanceModifier.width(10.dp))
                    WidgetVectorButton(
                        iconRes = if (snapshot.isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
                        contentDescription = if (snapshot.isPlaying) "暂停" else "播放",
                        width = 48.dp,
                        height = 34.dp,
                        iconSize = 18.dp,
                        bgColor = if (snapshot.isPlaying) colors.primary else colors.primaryContainer,
                        tintColor = if (snapshot.isPlaying) colors.onPrimary else colors.onPrimaryContainer,
                        onClick = actionRunCallback<WidgetPlaybackAction>(
                            actionParametersOf(CMD_KEY to CMD_TOGGLE)
                        )
                    )
                    Spacer(modifier = GlanceModifier.width(10.dp))
                    WidgetVectorButton(
                        iconRes = R.drawable.ic_widget_next,
                        contentDescription = "下一首",
                        width = 38.dp,
                        height = 34.dp,
                        iconSize = 17.dp,
                        bgColor = colors.secondaryContainer,
                        tintColor = colors.onSecondaryContainer,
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
private fun WidgetVectorButton(
    iconRes: Int,
    contentDescription: String,
    width: Dp,
    height: Dp,
    iconSize: Dp,
    bgColor: GlanceColorProvider,
    tintColor: GlanceColorProvider,
    onClick: androidx.glance.action.Action
) {
    Box(
        modifier = GlanceModifier
            .size(width = width, height = height)
            .cornerRadius(17.dp)
            .background(bgColor)
            .clickable(onClick),
        contentAlignment = Alignment.Center
    ) {
        Image(
            provider = ImageProvider(iconRes),
            contentDescription = contentDescription,
            colorFilter = ColorFilter.tint(tintColor),
            modifier = GlanceModifier.size(iconSize)
        )
    }
}

class MusicPlayer4x2WidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MusicPlayer4x2Widget()
}

/**
 * 2×2 播控小组件：定制矢量播放/暂停键 + 跟随壁纸配色 / 黑胶暗房双模式。
 */
class MusicPlayer2x2Widget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as KkMusicApp
        val initial = runCatching { app.preferencesStore.readWidgetSnapshot() }
            .getOrDefault(WidgetSnapshot("", "", "", isPlaying = false, isBuffering = false, formatLabel = ""))
        val initialPrefs = runCatching { app.preferencesStore.getPreferencesOnce() }
            .getOrDefault(MusicUserPreferences())

        provideContent {
            val snapshot by app.preferencesStore.widgetSnapshotFlow.collectAsState(initial = initial)
            val prefs by app.preferencesStore.preferencesFlow.collectAsState(initial = initialPrefs)
            MusicGlanceTheme(useDynamicColor = prefs.dynamicColor) {
                Music2x2Content(snapshot = snapshot)
            }
        }
    }
}

@Composable
private fun Music2x2Content(snapshot: WidgetSnapshot) {
    val colors = GlanceTheme.colors
    val title = snapshot.title.ifBlank { "KK Music" }
    val artist = when {
        snapshot.isBuffering -> "连接中…"
        snapshot.artist.isNotBlank() -> snapshot.artist
        else -> "黑胶暗房"
    }

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(22.dp)
            .background(colors.widgetBackground)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = when {
                snapshot.isBuffering -> "LIVE…"
                snapshot.isPlaying -> snapshot.formatLabel.ifBlank { "PLAYING" }
                else -> "KK MUSIC"
            },
            maxLines = 1,
            style = TextStyle(
                color = if (snapshot.isPlaying || snapshot.isBuffering) colors.primary else colors.onSurfaceVariant,
                fontSize = 9.sp,
                fontWeight = FontWeight.Medium
            ),
            modifier = GlanceModifier.clickable(actionStartActivity<MainActivity>())
        )

        Spacer(modifier = GlanceModifier.height(10.dp))

        Box(
            modifier = GlanceModifier
                .size(50.dp)
                .cornerRadius(25.dp)
                .background(if (snapshot.isPlaying) colors.primary else colors.primaryContainer)
                .clickable(
                    actionRunCallback<WidgetPlaybackAction>(
                        actionParametersOf(CMD_KEY to CMD_TOGGLE)
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Image(
                provider = ImageProvider(
                    if (snapshot.isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play
                ),
                contentDescription = if (snapshot.isPlaying) "暂停" else "播放",
                colorFilter = ColorFilter.tint(
                    if (snapshot.isPlaying) colors.onPrimary else colors.onPrimaryContainer
                ),
                modifier = GlanceModifier.size(22.dp)
            )
        }

        Spacer(modifier = GlanceModifier.height(10.dp))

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
                    color = colors.onSurface,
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
                    color = colors.onSurfaceVariant,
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
