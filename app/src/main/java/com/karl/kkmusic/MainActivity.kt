package com.karl.kkmusic

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.karl.kkmusic.domain.model.MusicThemeMode
import com.karl.kkmusic.ui.MusicViewModel
import com.karl.kkmusic.ui.components.MiniPlayerBar
import com.karl.kkmusic.ui.discover.DiscoverScreen
import com.karl.kkmusic.ui.library.LibraryScreen
import com.karl.kkmusic.ui.player.FullPlayerScreen
import com.karl.kkmusic.ui.playlist.PlaylistScreen
import com.karl.kkmusic.ui.radio.RadioScreen
import com.karl.kkmusic.ui.settings.SettingsScreen
import com.karl.kkmusic.ui.theme.KkMusicTheme
import com.karl.kkmusic.ui.theme.LocalMusicColors

private enum class MusicMainTab(val label: String) {
    LIBRARY("曲库"),
    PLAYLIST("歌单"),
    RADIO("收音机"),
    DISCOVER("发现")
}

class MainActivity : ComponentActivity() {

    private val viewModel: MusicViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val prefs by viewModel.preferences.collectAsStateWithLifecycle()
            val isDark = when (prefs.themeMode) {
                MusicThemeMode.SYSTEM -> isSystemInDarkTheme()
                MusicThemeMode.LIGHT -> false
                MusicThemeMode.DARK -> true
            }
            DisposableEffect(isDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (isDark) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    }
                )
                onDispose {}
            }
            KkMusicTheme(
                themeMode = prefs.themeMode,
                dynamicColor = prefs.dynamicColor
            ) {
                KkMusicRoot(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun KkMusicRoot(viewModel: MusicViewModel) {
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var currentTab by rememberSaveable { mutableStateOf(MusicMainTab.LIBRARY) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showFullPlayer by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = showFullPlayer) {
        showFullPlayer = false
    }
    BackHandler(enabled = !showFullPlayer && showSettings) {
        showSettings = false
    }

    LaunchedEffect(statusBanner) {
        statusBanner?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeStatusBanner()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (showSettings) {
            SettingsScreen(
                viewModel = viewModel,
                onBack = { showSettings = false }
            )
        } else {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                bottomBar = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.background)
                    ) {
                        val curTrack = playbackState.currentTrack
                        if (curTrack != null) {
                            val progress = if (curTrack.isLiveStream || playbackState.durationMs <= 0L) {
                                0f
                            } else {
                                (playbackState.positionMs.toFloat() / playbackState.durationMs.toFloat())
                                    .coerceIn(0f, 1f)
                            }
                            MiniPlayerBar(
                                track = curTrack,
                                isPlaying = playbackState.isPlaying,
                                isBuffering = playbackState.isBuffering,
                                progressFraction = progress,
                                onOpenFullPlayer = { showFullPlayer = true },
                                onTogglePlayPause = { viewModel.playback.togglePlayPause() },
                                onSkipNext = { viewModel.playback.skipNext() }
                            )
                        }
                        EditorialMusicBottomBar(
                            tabs = MusicMainTab.entries,
                            currentTab = currentTab,
                            onSelect = { currentTab = it }
                        )
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    when (currentTab) {
                        MusicMainTab.LIBRARY -> LibraryScreen(
                            viewModel = viewModel,
                            onOpenSettings = { showSettings = true },
                            onJumpToDiscover = { currentTab = MusicMainTab.DISCOVER }
                        )
                        MusicMainTab.PLAYLIST -> PlaylistScreen(viewModel = viewModel)
                        MusicMainTab.RADIO -> RadioScreen(
                            viewModel = viewModel,
                            onOpenFullPlayer = { showFullPlayer = true }
                        )
                        MusicMainTab.DISCOVER -> DiscoverScreen(viewModel = viewModel)
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showFullPlayer && playbackState.currentTrack != null,
            enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut()
        ) {
            FullPlayerScreen(
                viewModel = viewModel,
                onCollapse = { showFullPlayer = false }
            )
        }

        // 将 SnackbarHost 置顶在全屏播放页之上，确保切换模式/电台异常提示随时可见
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = if (showFullPlayer) 108.dp else 72.dp)
        )
    }
}

/**
 * 与 KK Calendar 一脉相承的极简清秀底栏：0.5dp 极细分割线 + 4dp 悬浮圆点提示 + 舒展留白字距。
 */
@Composable
private fun EditorialMusicBottomBar(
    tabs: List<MusicMainTab>,
    currentTab: MusicMainTab,
    onSelect: (MusicMainTab) -> Unit
) {
    val musicColors = LocalMusicColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(musicColors.navBg)
            .navigationBarsPadding()
    ) {
        HorizontalDivider(color = musicColors.hairline, thickness = 0.5.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEach { tab ->
                val selected = tab == currentTab
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelect(tab) }
                        )
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = tab.label,
                        fontSize = 13.sp,
                        letterSpacing = 1.2.sp,
                        fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                        color = if (selected) musicColors.amberAccent else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(5.dp))
                    Box(
                        modifier = Modifier
                            .size(3.5.dp)
                            .clip(CircleShape)
                            .background(
                                if (selected) musicColors.amberAccent
                                else androidx.compose.ui.graphics.Color.Transparent
                            )
                    )
                }
            }
        }
    }
}
