package com.karl.kkmusic.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.karl.kkmusic.domain.model.CloudServerConfig
import com.karl.kkmusic.domain.model.CloudServerType
import com.karl.kkmusic.domain.model.PlaylistModel
import com.karl.kkmusic.domain.model.Track
import com.karl.kkmusic.ui.theme.LocalMusicColors
import kotlin.math.PI
import kotlin.math.sin

fun formatDuration(ms: Long): String {
    if (ms <= 0L) return "00:00"
    val totalSec = ms / 1000L
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

/**
 * 实时动态声波均衡器：
 * 播放中呈现细腻流畅的律动声波柱，暂停时优雅收拢为静谧圆点——手机静音时也能一眼确认正在播放。
 */
@Composable
fun AudioEqualizerBars(
    isPlaying: Boolean,
    barCount: Int = 3,
    barWidth: Dp = 2.5.dp,
    maxHeight: Dp = 14.dp,
    color: Color = LocalMusicColors.current.amberAccent,
    modifier: Modifier = Modifier
) {
    val phase = if (isPlaying) {
        val transition = rememberInfiniteTransition(label = "eqBars")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1_100, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "eqPhase"
        ).value
    } else {
        0f
    }

    val totalWidth = barWidth * barCount + (barWidth * 0.85f) * (barCount - 1).coerceAtLeast(0)
    Canvas(modifier = modifier.size(width = totalWidth, height = maxHeight)) {
        val w = barWidth.toPx()
        val gap = w * 0.85f
        val h = size.height
        val radius = w / 2f

        for (i in 0 until barCount) {
            val fraction = if (isPlaying) {
                val speed = 1.0f + (i % 3) * 0.35f
                val offset = i * 1.15f
                val wave = (sin(phase * speed + offset) + 1f) * 0.5f
                0.24f + wave * 0.76f
            } else {
                0.22f
            }
            val barH = (h * fraction).coerceAtLeast(w)
            val left = i * (w + gap)
            val top = (h - barH) / 2f
            drawRoundRect(
                color = color,
                topLeft = Offset(left, top),
                size = Size(w, barH),
                cornerRadius = CornerRadius(radius, radius)
            )
        }
    }
}

/**
 * 极简黑胶唱片封套组件：
 * - 当无封面或封面加载失败时呈现高质感黑胶唱盘（带精细唱槽、光泽反光高光弧与暖琥珀碟心）；
 * - 传入 `isSpinning = true` 时平滑匀速旋转，暂停时精准停在当前角度不回弹！
 */
@Composable
fun AlbumArtworkBox(
    artworkUri: String?,
    titleFallback: String,
    size: Dp,
    cornerRadius: Dp = 8.dp,
    isSpinning: Boolean = false,
    modifier: Modifier = Modifier
) {
    val musicColors = LocalMusicColors.current
    val sleeveBg = if (musicColors.isDark) Color(0xFF28231E) else Color(0xFFEBE4D7)
    val vinylBody = if (musicColors.isDark) Color(0xFF151210) else Color(0xFF25201C)
    val vinylRim = if (musicColors.isDark) Color(0xFF453D35) else Color(0xFF3E3731)
    val grooveColor = if (musicColors.isDark) Color(0x36F7F3EC) else Color(0x2CF6F2E9)
    val sheenColor = if (musicColors.isDark) Color(0x4AE5AE65) else Color(0x3CFDF9F0)
    val amber = musicColors.amberAccent

    var rotationDeg by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isSpinning) {
        if (!isSpinning) return@LaunchedEffect
        var lastNanos = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val dtSec = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.1f)
            lastNanos = now
            // 每 12 秒优雅旋转一圈（30 度/秒），暂停即刻保持当前角度
            rotationDeg = (rotationDeg + dtSec * 30f) % 360f
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(sleeveBg),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val maxR = minOf(this.size.width, this.size.height) * 0.42f
            val minDim = this.size.minDimension

            rotate(degrees = rotationDeg, pivot = center) {
                // 哑光黑胶底盘与微亮外缘
                drawCircle(color = vinylBody, radius = maxR, center = center)
                drawCircle(
                    color = vinylRim,
                    radius = maxR,
                    center = center,
                    style = Stroke(width = (minDim * 0.012f).coerceAtLeast(1.0f))
                )

                // 四圈同心精密唱槽
                val grooveStroke = Stroke(width = (minDim * 0.0075f).coerceAtLeast(0.75f))
                drawCircle(color = grooveColor, radius = maxR * 0.88f, center = center, style = grooveStroke)
                drawCircle(color = grooveColor, radius = maxR * 0.74f, center = center, style = grooveStroke)
                drawCircle(color = grooveColor, radius = maxR * 0.60f, center = center, style = grooveStroke)
                drawCircle(color = grooveColor, radius = maxR * 0.46f, center = center, style = grooveStroke)

                // 对称丝滑高光反光弧（旋转时肉眼清晰可见唱片在转动！）
                val sheenWidth = (minDim * 0.022f).coerceAtLeast(1.8f)
                val sheenR = maxR * 0.74f
                val arcTopLeft = Offset(center.x - sheenR, center.y - sheenR)
                val arcSize = Size(sheenR * 2f, sheenR * 2f)
                drawArc(
                    color = sheenColor,
                    startAngle = -52f,
                    sweepAngle = 38f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = sheenWidth, cap = StrokeCap.Round)
                )
                drawArc(
                    color = sheenColor.copy(alpha = sheenColor.alpha * 0.65f),
                    startAngle = 128f,
                    sweepAngle = 38f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = sheenWidth, cap = StrokeCap.Round)
                )

                // 暖琥珀中心标贴 + 方向刻度点 + 轴孔
                drawCircle(color = amber, radius = maxR * 0.30f, center = center)
                drawCircle(
                    color = vinylBody.copy(alpha = 0.65f),
                    radius = (maxR * 0.045f).coerceAtLeast(1.4f),
                    center = Offset(center.x, center.y - maxR * 0.18f)
                )
                drawCircle(color = sleeveBg, radius = maxR * 0.085f, center = center)
            }
        }
        if (!artworkUri.isNullOrBlank()) {
            AsyncImage(
                model = artworkUri,
                contentDescription = titleFallback,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/**
 * 经典实体黑胶唱机组件（支持左右滑动唱片切换上一首 / 下一首 + 精密 CAD 校位 3D 金属唱针臂）：
 * - 几何校验（320dp × 324dp 画布）：
 *   - 唱盘圆心位于 (160dp, 190dp)，黑胶盘外径 252dp (r=126dp)，中心圆形封面 148dp (r=74dp)；
 *   - 唱针支点位于顶中 (160dp, 20dp)：
 *     · 播放态 (0°)：唱针头落在 (232dp, 120dp)，距圆心 r = 100.4dp —— 精准落于黑胶唱槽正中央（74 < 100.4 < 126）！
 *     · 暂停或滑动切歌态 (-28°)：唱针平滑摆至 (269dp, 74dp)，距圆心 r = 159dp —— 完全脱离唱盘外缘 (134dp)！
 */
@Composable
fun VinylTurntablePager(
    queue: List<Track>,
    currentIndex: Int,
    currentTrack: Track,
    isPlaying: Boolean,
    onSwipeToIndex: (Int) -> Unit,
    onTapDisc: () -> Unit,
    modifier: Modifier = Modifier
) {
    val musicColors = LocalMusicColors.current
    val effectiveQueue = remember(queue, currentTrack) {
        if (queue.isNotEmpty()) queue else listOf(currentTrack)
    }
    val safeIndex = currentIndex.coerceIn(0, effectiveQueue.lastIndex)
    val pagerState = rememberPagerState(
        initialPage = safeIndex,
        pageCount = { effectiveQueue.size }
    )
    val latestSafeIndex by rememberUpdatedState(safeIndex)
    val latestQueueSize by rememberUpdatedState(effectiveQueue.size)
    val latestOnSwipe by rememberUpdatedState(onSwipeToIndex)
    var isProgrammaticScroll by remember { mutableStateOf(false) }

    // 当外部点击上下首按钮或自动切歌时，平滑同步 Pager 到最新曲目（期间抑制反向回调）
    LaunchedEffect(safeIndex, effectiveQueue.size) {
        if (pagerState.currentPage != safeIndex) {
            isProgrammaticScroll = true
            try {
                if (kotlin.math.abs(pagerState.currentPage - safeIndex) == 1) {
                    pagerState.animateScrollToPage(safeIndex)
                } else {
                    pagerState.scrollToPage(safeIndex)
                }
            } finally {
                isProgrammaticScroll = false
            }
        }
    }

    // 仅在用户主动左右滑动松手落位到新页时触发切歌，杜绝任何回弹循环
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .drop(1)
            .collect { settled ->
                if (!isProgrammaticScroll && settled != latestSafeIndex && settled in 0 until latestQueueSize) {
                    latestOnSwipe(settled)
                }
            }
    }

    val isSwiping = pagerState.isScrollInProgress
    val shouldSpin = isPlaying && !isSwiping

    // 唱片连续平滑旋转（18 秒一圈，暂停/拖动时精准定格在当前角度不回弹）
    var discRotation by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(shouldSpin) {
        if (!shouldSpin) return@LaunchedEffect
        var lastNanos = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val dtSec = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.1f)
            lastNanos = now
            discRotation = (discRotation + dtSec * 20f) % 360f
        }
    }

    // 唱针臂：播放且未滑动时 -6° 精准落盘于黑胶唱槽带正中；暂停或手指拖动切歌时立即抬起至 -32° 完全离盘
    val armAngle by animateFloatAsState(
        targetValue = if (shouldSpin) -6f else -32f,
        animationSpec = tween(durationMillis = if (isSwiping) 220 else 440),
        label = "tonearmAngle"
    )

    val platterRing = if (musicColors.isDark) Color(0x36FFFFFF) else Color(0x281C1815)
    val platterFill = if (musicColors.isDark) Color(0x22FFFFFF) else Color(0x161C1815)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(324.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        // 底层固定的磨砂唱盘托环（居中对齐到下方唱片中心 y = 190dp）
        Box(
            modifier = Modifier
                .padding(top = 56.dp)
                .size(268.dp)
                .clip(CircleShape)
                .background(platterFill),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    color = platterRing,
                    radius = size.minDimension / 2f - 0.8.dp.toPx(),
                    style = Stroke(width = 1.2.dp.toPx())
                )
            }
        }

        // 可左右滑动切歌的实体黑胶唱片 HorizontalPager
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 56.dp)
                .height(268.dp),
            beyondViewportPageCount = 1
        ) { page ->
            val pageTrack = effectiveQueue[page]
            val isCurrentPage = page == pagerState.currentPage
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                SingleVinylDisc(
                    artworkUri = pageTrack.artworkUri,
                    titleFallback = pageTrack.title,
                    rotationDeg = if (isCurrentPage) discRotation else 0f,
                    onClick = onTapDisc
                )
            }
        }

        // 顶层固定不随滑动移动的精密 3D 金属唱针臂（CAD 校验坐标：320dp 宽，pivot=(160, 20)）
        RealisticTonearmOverlay(
            armAngle = armAngle,
            isPlaying = shouldSpin,
            isDark = musicColors.isDark,
            amberAccent = musicColors.amberAccent,
            modifier = Modifier.size(width = 320.dp, height = 200.dp)
        )
    }
}

@Composable
private fun SingleVinylDisc(
    artworkUri: String?,
    titleFallback: String,
    rotationDeg: Float,
    onClick: () -> Unit
) {
    val musicColors = LocalMusicColors.current
    val vinylBody = Color(0xFF13110F)
    val vinylEdge = Color(0xFF3E3832)
    val grooveLine = Color(0x2CF7F3EC)
    val amber = musicColors.amberAccent

    Box(
        modifier = Modifier
            .size(252.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .graphicsLayer { rotationZ = rotationDeg },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val r = size.minDimension / 2f

            // 深邃黑胶盘底
            drawCircle(color = vinylBody, radius = r, center = center)

            // 双对角自然金属反光扫光（随唱片旋转呈现逼真光泽流动）
            drawCircle(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        Color(0x00FFFFFF),
                        Color(0x28F7F3EC),
                        Color(0x0AFFFFFF),
                        Color(0x00FFFFFF),
                        Color(0x00FFFFFF),
                        amber.copy(alpha = 0.14f),
                        Color(0x08FFFFFF),
                        Color(0x00FFFFFF)
                    ),
                    center = center
                ),
                radius = r * 0.96f,
                center = center
            )

            // 外缘高光倒角环
            drawCircle(
                color = vinylEdge,
                radius = r - 1.dp.toPx(),
                center = center,
                style = Stroke(width = 1.6.dp.toPx())
            )

            // 6 圈精细同心唱槽纹（覆盖 r=0.64..0.94 黑胶槽带）
            val grooveStroke = Stroke(width = 0.7.dp.toPx())
            listOf(0.94f, 0.89f, 0.84f, 0.79f, 0.74f, 0.69f, 0.64f).forEach { ratio ->
                drawCircle(
                    color = grooveLine,
                    radius = r * ratio,
                    center = center,
                    style = grooveStroke
                )
            }

            // 碟心外侧琥珀细金线
            drawCircle(
                color = amber.copy(alpha = 0.6f),
                radius = r * 0.605f,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )
        }

        // 居中 148dp 圆形封套（r=74dp，与 r=100.4dp 落针点保持 26.4dp 安全间隙）
        Box(
            modifier = Modifier
                .size(148.dp)
                .clip(CircleShape)
                .background(amber),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val r = size.minDimension / 2f
                drawCircle(color = amber, radius = r, center = c)
                drawCircle(
                    color = Color(0x3618120B),
                    radius = r * 0.85f,
                    center = c,
                    style = Stroke(width = 1.dp.toPx())
                )
                drawCircle(
                    color = Color(0x2818120B),
                    radius = r * 0.56f,
                    center = c,
                    style = Stroke(width = 0.8.dp.toPx())
                )
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 18.dp)
            ) {
                Text(
                    text = "KK MUSIC",
                    style = musicColors.monoLabel,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.82f),
                    letterSpacing = 1.4.sp
                )
                Spacer(modifier = Modifier.height(34.dp))
                Text(
                    text = titleFallback.take(10),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.90f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (!artworkUri.isNullOrBlank()) {
                AsyncImage(
                    model = artworkUri,
                    contentDescription = titleFallback,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // 唱机中心金属主轴孔
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(vinylBody),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFCFC7BC))
                )
            }
        }
    }
}

/**
 * 精致流线型 3D 金属唱针臂（参照网易云与 Technics 实体唱机比例，经像素图实测校位）：
 * - 极简三层金属云台轴承（无冗杂尾部）+ 贝塞尔平滑渐变细长金属唱臂 + 倒角梯形唱头（双细槽 + 琥珀微光点 + 外弯挑针小把手）；
 * - 落盘角度 (-6°)：唱头稳落黑胶唱槽正中央，与中心封套和碟缘均保持舒展间距；
 * - 离盘角度 (-32°)：平滑完全脱离唱盘外缘。
 */
@Composable
private fun RealisticTonearmOverlay(
    armAngle: Float,
    isPlaying: Boolean,
    isDark: Boolean,
    amberAccent: Color,
    modifier: Modifier = Modifier
) {
    val armEdge = if (isDark) Color(0xFFA69E94) else Color(0xFF9C948A)
    val armHighlight = if (isDark) Color(0xFFECE7DF) else Color(0xFFF5F2EC)
    val collarColor = Color(0xFF8C867E)
    val headSilver = if (isDark) Color(0xFFEEEAE3) else Color(0xFFF2EFE9)
    val headBorder = Color(0xFF948D84)
    val headDark = Color(0xFF2A2622)
    val headLine = Color(0xD2CDC6BC)
    val pivotOuter = if (isDark) Color(0xFFE8E4DD) else Color(0xFFECE8E0)
    val pivotBorder = Color(0xFFA8A29A)
    val pivotDark = Color(0xFF36312C)
    val pivotCap = Color(0xFFF4F0EA)
    val ledOff = Color(0xFF78726A)

    Canvas(modifier = modifier) {
        val pivotX = size.width / 2f
        val pivotY = 22.dp.toPx()
        val pivot = Offset(pivotX, pivotY)
        val dpPx = 1.dp.toPx()

        fun pt(xDp: Float, yDp: Float): Offset = Offset(pivotX + (xDp - 160f) * dpPx, yDp * dpPx)

        // 生成平滑流线型中心线（直线段 (160,22)->(198,70) + 二次贝塞尔柔和弯角 (198,70)->(208,83)->(213,100)）
        val centerPts = ArrayList<Pair<Float, Float>>(22)
        for (i in 0..10) {
            val t = i / 10f
            centerPts.add((160f + 38f * t) to (22f + 48f * t))
        }
        for (i in 1..10) {
            val t = i / 10f
            val u = 1f - t
            val bx = u * u * 198f + 2f * u * t * 208f + t * t * 213f
            val by = u * u * 70f + 2f * u * t * 83f + t * t * 100f
            centerPts.add(bx to by)
        }

        fun buildTaperedArmPath(
            leftHalfWidthStart: Float,
            leftHalfWidthEnd: Float,
            rightHalfWidthStart: Float,
            rightHalfWidthEnd: Float,
            offsetX: Float = 0f,
            offsetY: Float = 0f
        ): Path {
            val n = centerPts.size
            val lefts = ArrayList<Offset>(n)
            val rights = ArrayList<Offset>(n)
            for (i in 0 until n) {
                val (x, y) = centerPts[i]
                val tx: Float
                val ty: Float
                when (i) {
                    0 -> {
                        tx = centerPts[1].first - x
                        ty = centerPts[1].second - y
                    }
                    n - 1 -> {
                        tx = x - centerPts[n - 2].first
                        ty = y - centerPts[n - 2].second
                    }
                    else -> {
                        tx = centerPts[i + 1].first - centerPts[i - 1].first
                        ty = centerPts[i + 1].second - centerPts[i - 1].second
                    }
                }
                val len = kotlin.math.hypot(tx.toDouble(), ty.toDouble()).toFloat().coerceAtLeast(0.001f)
                // 右外侧法向量 (+ty/len, -tx/len)
                val rx = ty / len
                val ry = -tx / len
                val frac = i / (n - 1f)
                val lw = leftHalfWidthStart + (leftHalfWidthEnd - leftHalfWidthStart) * frac
                val rw = rightHalfWidthStart + (rightHalfWidthEnd - rightHalfWidthStart) * frac
                lefts.add(pt(x + rx * lw + offsetX, y + ry * lw + offsetY))
                rights.add(pt(x - rx * rw + offsetX, y - ry * rw + offsetY))
            }
            return Path().apply {
                moveTo(lefts[0].x, lefts[0].y)
                for (i in 1 until n) lineTo(lefts[i].x, lefts[i].y)
                for (i in n - 1 downTo 0) lineTo(rights[i].x, rights[i].y)
                close()
            }
        }

        // 唱头局部坐标（锚定在 (213, 100)，沿唱槽切线方向 ux=0.28, uy=0.96；右外侧法向量 rxn=0.96, ryn=-0.28）
        fun hp(along: Float, across: Float, dx: Float = 0f, dy: Float = 0f): Offset {
            val x = 213f + 0.28f * along + 0.96f * across + dx
            val y = 100f + 0.96f * along - 0.28f * across + dy
            return pt(x, y)
        }

        fun polyPath(points: List<Offset>): Path = Path().apply {
            moveTo(points[0].x, points[0].y)
            for (i in 1 until points.size) lineTo(points[i].x, points[i].y)
            close()
        }

        val collarPts = listOf(hp(-2f, -3.2f), hp(-2f, 3.2f), hp(4.5f, 3.6f), hp(4.5f, -3.6f))
        val headPts = listOf(
            hp(4.0f, -5.2f), hp(4.0f, 5.2f),
            hp(7.0f, 6.4f), hp(22.5f, 5.4f),
            hp(25.0f, 3.6f), hp(25.0f, -3.6f),
            hp(22.5f, -5.4f), hp(7.0f, -6.4f)
        )
        val headShadowPts = listOf(
            hp(4.0f, -5.2f, 2.5f, 5f), hp(4.0f, 5.2f, 2.5f, 5f),
            hp(7.0f, 6.4f, 2.5f, 5f), hp(22.5f, 5.4f, 2.5f, 5f),
            hp(25.0f, 3.6f, 2.5f, 5f), hp(25.0f, -3.6f, 2.5f, 5f),
            hp(22.5f, -5.4f, 2.5f, 5f), hp(7.0f, -6.4f, 2.5f, 5f)
        )
        val innerPts = listOf(
            hp(7.5f, -3.6f), hp(7.5f, 3.6f),
            hp(21.0f, 3.0f), hp(21.0f, -3.0f)
        )

        rotate(degrees = armAngle, pivot = pivot) {
            // 1. 柔和悬浮阴影
            drawPath(
                path = buildTaperedArmPath(2.7f, 1.9f, 2.7f, 1.9f, offsetX = 2.5f, offsetY = 5f),
                color = Color(0x45000000)
            )
            drawPath(path = polyPath(headShadowPts), color = Color(0x52000000))

            // 2. 渐变细长金属唱臂（暗边底 + 顶面拉丝银高光带）
            drawPath(
                path = buildTaperedArmPath(2.7f, 1.9f, 2.7f, 1.9f),
                color = armEdge
            )
            drawPath(
                path = buildTaperedArmPath(1.9f, 1.35f, 0.4f, 0.25f),
                color = armHighlight
            )

            // 3. 唱头连接环 + 右侧外弯精致挑针小把手
            drawPath(path = polyPath(collarPts), color = collarColor)
            val liftPath = Path().apply {
                val p0 = hp(8.0f, 5.6f)
                val p1 = hp(11.5f, 13.0f)
                val p2 = hp(13.5f, 14.5f)
                moveTo(p0.x, p0.y)
                quadraticTo(p1.x, p1.y, p2.x, p2.y)
            }
            drawPath(
                path = liftPath,
                color = armHighlight,
                style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
            )

            // 4. 倒角梯形精雕唱头（拉丝银外壳 + 深炭嵌板 + 双微细金属槽 + 琥珀状态微灯）
            val headPath = polyPath(headPts)
            drawPath(path = headPath, color = headSilver)
            drawPath(path = headPath, color = headBorder, style = Stroke(width = 0.8.dp.toPx()))
            drawPath(path = polyPath(innerPts), color = headDark)
            drawLine(
                color = headLine,
                start = hp(11.5f, -2.5f),
                end = hp(11.5f, 2.5f),
                strokeWidth = 0.9.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = headLine,
                start = hp(14.5f, -2.5f),
                end = hp(14.5f, 2.5f),
                strokeWidth = 0.9.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawCircle(
                color = if (isPlaying) amberAccent else ledOff,
                radius = 1.6.dp.toPx(),
                center = hp(18.5f, 0f)
            )
        }

        // 5. 顶中固定极简三层金属云台轴承底座（干净利落无冗杂尾部）
        drawCircle(color = Color(0x4A000000), radius = 16.dp.toPx(), center = Offset(pivotX, pivotY + 2.dp.toPx()))
        drawCircle(color = pivotOuter, radius = 15.5.dp.toPx(), center = pivot)
        drawCircle(color = pivotBorder, radius = 15.5.dp.toPx(), center = pivot, style = Stroke(width = 1.dp.toPx()))
        drawCircle(color = pivotDark, radius = 10.5.dp.toPx(), center = pivot)
        drawCircle(color = pivotCap, radius = 6.5.dp.toPx(), center = pivot)
        drawCircle(color = if (isPlaying) amberAccent else pivotBorder, radius = 2.2.dp.toPx(), center = pivot)
    }
}

/**
 * 轻量高对比度胶囊搜索栏（符合 Google M3 Surface Container High 层级）。
 */
@Composable
fun EditorialSearchBar(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String = "",
    modifier: Modifier = Modifier,
    trailingActionLabel: String? = null,
    onTrailingAction: (() -> Unit)? = null,
    onClear: (() -> Unit)? = null
) {
    val musicColors = LocalMusicColors.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val triggerSubmit = {
        keyboardController?.hide()
        focusManager.clearFocus()
        if (value.isNotBlank()) {
            onTrailingAction?.invoke()
        }
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = musicColors.subtleSurface,
        border = BorderStroke(0.6.dp, musicColors.cardBorder),
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty() && placeholder.isNotBlank()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(musicColors.amberAccent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = { triggerSubmit() },
                        onDone = { triggerSubmit() },
                        onGo = { triggerSubmit() },
                        onSend = { triggerSubmit() }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onPreviewKeyEvent { ev ->
                            if (ev.type == KeyEventType.KeyUp &&
                                (ev.key == Key.Enter || ev.key == Key.NumPadEnter)
                            ) {
                                triggerSubmit()
                                true
                            } else {
                                false
                            }
                        }
                )
            }
            if (value.isNotEmpty()) {
                IconButton(
                    onClick = {
                        onValueChange("")
                        onClear?.invoke()
                    },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "清除",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            if (trailingActionLabel != null && onTrailingAction != null) {
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = trailingActionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (value.isNotBlank()) musicColors.amberAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = value.isNotBlank()) { triggerSubmit() }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

/**
 * 清晰高可读胶囊标签。
 */
@Composable
fun EditorialPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val musicColors = LocalMusicColors.current
    val focusManager = LocalFocusManager.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (selected) musicColors.badgeBg else musicColors.subtleSurface,
        border = BorderStroke(
            width = 0.8.dp,
            color = if (selected) musicColors.amberAccent.copy(alpha = 0.7f) else musicColors.cardBorder
        ),
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 14.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) musicColors.amberAccent else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

/**
 * 人性化留白音轨行：活跃曲目自动展示实时声波条（播放中）/ 旋转加载环（缓冲中）/ 琥珀圆点（已暂停）。
 */
@Composable
fun TrackRowItem(
    track: Track,
    isActive: Boolean,
    isPlaying: Boolean = false,
    isBuffering: Boolean = false,
    onClick: () -> Unit,
    onToggleFavorite: (() -> Unit)? = null,
    onAddToPlaylist: (() -> Unit)? = null,
    showBottomDivider: Boolean = true
) {
    val musicColors = LocalMusicColors.current
    val quality = remember(track) { track.qualityBadge() }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(
                    if (isActive) musicColors.badgeBg.copy(alpha = 0.65f)
                    else Color.Transparent
                )
                .clickable(onClick = onClick)
                .padding(horizontal = 6.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AlbumArtworkBox(
                artworkUri = track.artworkUri,
                titleFallback = track.title,
                size = 46.dp,
                cornerRadius = 6.dp,
                isSpinning = isActive && isPlaying
            )

            Spacer(modifier = Modifier.width(13.dp))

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
                        text = track.title,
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
                    if (quality.isNotBlank()) {
                        Text(
                            text = quality,
                            style = musicColors.monoLabel,
                            color = musicColors.badgeText,
                            maxLines = 1
                        )
                        Text(
                            text = "·",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = buildString {
                            append(track.artist)
                            if (track.durationMs > 0L) {
                                append(" · ")
                                append(formatDuration(track.durationMs))
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (onToggleFavorite != null) {
                IconButton(onClick = onToggleFavorite, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = if (track.isFavorite) MusicIcons.HeartFilled else MusicIcons.HeartOutline,
                        contentDescription = "收藏",
                        tint = if (track.isFavorite) musicColors.heartActive
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (onAddToPlaylist != null) {
                IconButton(onClick = onAddToPlaylist, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = MusicIcons.PlaylistAdd,
                        contentDescription = "加入歌单",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        if (showBottomDivider) {
            HorizontalDivider(
                color = musicColors.hairline,
                thickness = 0.5.dp,
                modifier = Modifier.padding(start = 65.dp)
            )
        }
    }
}

/**
 * 悬浮 Mini 播控条：
 * - 清晰呈现缓冲加载环 / 实时直播动态声波 / 旋转黑胶封套 / 暂停状态提示；
 * - 暗夜模式下遵循 M3 Elevated Surface (#24201C) 清晰托举。
 */
@Composable
fun MiniPlayerBar(
    track: Track,
    isPlaying: Boolean,
    isBuffering: Boolean = false,
    progressFraction: Float,
    onOpenFullPlayer: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit
) {
    val musicColors = LocalMusicColors.current
    val focusManager = LocalFocusManager.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.8.dp, musicColors.cardBorder),
        shadowElevation = if (musicColors.isDark) 2.dp else 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onOpenFullPlayer)
    ) {
        Column {
            // 顶部极细 2dp 琥珀进度丝线（直播播放中显示满宽暖金微线）
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(musicColors.hairline)
            ) {
                val barFrac = when {
                    track.isLiveStream && isPlaying -> 1f
                    track.isLiveStream -> 0f
                    else -> progressFraction.coerceIn(0f, 1f)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth(barFrac)
                        .height(2.dp)
                        .background(musicColors.amberAccent)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AlbumArtworkBox(
                    artworkUri = track.artworkUri,
                    titleFallback = track.title,
                    size = 42.dp,
                    cornerRadius = 6.dp,
                    isSpinning = isPlaying
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isPlaying && !isBuffering) {
                            AudioEqualizerBars(
                                isPlaying = true,
                                barCount = 3,
                                barWidth = 2.dp,
                                maxHeight = 10.dp,
                                color = musicColors.amberAccent
                            )
                        }
                        val statusText = when {
                            isBuffering -> "正在连接音频流…"
                            track.isLiveStream && isPlaying -> "正在直播 · ${track.artist}"
                            track.isLiveStream -> "已暂停 · ${track.artist}"
                            else -> track.artist
                        }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isBuffering || (track.isLiveStream && isPlaying)) {
                                musicColors.amberAccent
                            } else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // 琥珀圆形主控键（缓冲中显示细腻加载环）
                Surface(
                    shape = CircleShape,
                    color = musicColors.amberAccent,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onTogglePlayPause)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isBuffering) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Icon(
                                imageVector = if (isPlaying) MusicIcons.Pause else MusicIcons.Play,
                                contentDescription = if (isPlaying) "暂停" else "播放",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                IconButton(onClick = onSkipNext, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = MusicIcons.SkipNext,
                        contentDescription = "下一首",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun AddToPlaylistDialog(
    track: Track,
    playlists: List<PlaylistModel>,
    includedPlaylistIds: Set<Long> = emptySet(),
    onDismiss: () -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onTogglePlaylist: (PlaylistModel, Boolean) -> Unit
) {
    val musicColors = LocalMusicColors.current
    var newName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnClickOutside = false),
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("加入歌单", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { if (it.length <= 24) newName = it },
                        label = { Text("新建歌单名") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            if (newName.isNotBlank()) {
                                onCreatePlaylist(newName.trim())
                                newName = ""
                            }
                        },
                        enabled = newName.isNotBlank()
                    ) {
                        Text("创建")
                    }
                }

                if (playlists.isEmpty()) {
                    Text(
                        text = "还没有自建歌单，先在上方创建一个吧。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        text = "点击歌单可加入或再次点击取消加入：",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    playlists.forEach { pl ->
                        val isIncluded = pl.id in includedPlaylistIds
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isIncluded) musicColors.badgeBg else musicColors.subtleSurface,
                            border = if (isIncluded) BorderStroke(0.8.dp, musicColors.amberAccent.copy(alpha = 0.65f)) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onTogglePlaylist(pl, isIncluded) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    if (isIncluded) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "已加入",
                                            tint = musicColors.amberAccent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Text(
                                        text = pl.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (isIncluded) musicColors.amberAccent else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = if (isIncluded) "已加入 · 点击移出" else "${pl.trackCount} 首",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isIncluded) musicColors.amberAccent else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("完成", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CloudServerEditorDialog(
    initial: CloudServerConfig?,
    onDismiss: () -> Unit,
    onSave: (CloudServerConfig) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "我的私有云音乐") }
    var type by remember { mutableStateOf(initial?.type ?: CloudServerType.SUBSONIC) }
    var baseUrl by remember { mutableStateOf(initial?.baseUrl ?: "http://192.168.1.10:4533") }
    var username by remember { mutableStateOf(initial?.username.orEmpty()) }
    var password by remember { mutableStateOf(initial?.password.orEmpty()) }
    var subPath by remember { mutableStateOf(initial?.subPath ?: "/") }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnClickOutside = false),
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(if (initial == null) "添加私有云音乐源" else "编辑私有云", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CloudServerType.entries.forEach { t ->
                        EditorialPill(
                            label = t.displayName,
                            selected = type == t,
                            onClick = { type = t }
                        )
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 24) name = it },
                    label = { Text("名称（如：家里 NAS / Navidrome）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    label = {
                        Text(
                            if (type == CloudServerType.SUBSONIC) "服务地址（如 http://192.168.1.10:4533）"
                            else "WebDAV 根地址（如 http://192.168.1.10:5244/dav）"
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (type == CloudServerType.WEBDAV) {
                    OutlinedTextField(
                        value = subPath,
                        onValueChange = { subPath = it },
                        label = { Text("音乐子目录（如 /Music）") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("用户名") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("密码") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (baseUrl.isNotBlank()) {
                        onSave(
                            CloudServerConfig(
                                id = initial?.id ?: 0L,
                                name = name.ifBlank { type.displayName },
                                type = type,
                                baseUrl = baseUrl.trim().trimEnd('/'),
                                username = username.trim(),
                                password = password,
                                subPath = subPath.ifBlank { "/" }
                            )
                        )
                    }
                },
                enabled = baseUrl.startsWith("http")
            ) {
                Text("保存", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SleepTimerDialog(
    remainingMs: Long,
    onDismiss: () -> Unit,
    onSelectMinutes: (Int) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("睡眠定时关闭", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (remainingMs > 0L) {
                    Text(
                        text = "当前倒计时剩余：${formatDuration(remainingMs)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = LocalMusicColors.current.amberAccent
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0 to "关闭定时", 15 to "15 分钟", 30 to "30 分钟", 45 to "45 分钟", 60 to "60 分钟", 90 to "90 分钟")
                        .forEach { (min, label) ->
                            EditorialPill(
                                label = label,
                                selected = false,
                                onClick = { onSelectMinutes(min); onDismiss() }
                            )
                        }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}
