package com.karl.kkmusic.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * KK Music 定制极简线性矢量图标库（统一 24dp 视口、1.65dp 纤细笔触、圆润端点），
 * 彻底告别粗糙系统符号与播放页中文控件文字。
 */
object MusicIcons {

    private fun buildIcon(
        name: String,
        block: ImageVector.Builder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply(block).build()

    private val strokeBrush = SolidColor(Color.Black)

    val Play: ImageVector by lazy {
        buildIcon("Play") {
            path(fill = strokeBrush) {
                moveTo(8.2f, 5.4f)
                lineTo(18.8f, 12f)
                lineTo(8.2f, 18.6f)
                close()
            }
        }
    }

    val Pause: ImageVector by lazy {
        buildIcon("Pause") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 2.6f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(8.8f, 5.8f)
                lineTo(8.8f, 18.2f)
                moveTo(15.2f, 5.8f)
                lineTo(15.2f, 18.2f)
            }
        }
    }

    val SkipPrevious: ImageVector by lazy {
        buildIcon("SkipPrevious") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(6.2f, 6.2f)
                lineTo(6.2f, 17.8f)
            }
            path(fill = strokeBrush) {
                moveTo(17.8f, 6.4f)
                lineTo(9.0f, 12f)
                lineTo(17.8f, 17.6f)
                close()
            }
        }
    }

    val SkipNext: ImageVector by lazy {
        buildIcon("SkipNext") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(17.8f, 6.2f)
                lineTo(17.8f, 17.8f)
            }
            path(fill = strokeBrush) {
                moveTo(6.2f, 6.4f)
                lineTo(15.0f, 12f)
                lineTo(6.2f, 17.6f)
                close()
            }
        }
    }

    /** 列表循环（顺序） */
    val RepeatAll: ImageVector by lazy {
        buildIcon("RepeatAll") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(17f, 2.8f)
                lineTo(20.2f, 6f)
                lineTo(17f, 9.2f)
                moveTo(3.8f, 11f)
                verticalLineTo(9f)
                arcTo(3f, 3f, 0f, false, true, 6.8f, 6f)
                horizontalLineTo(20f)

                moveTo(7f, 21.2f)
                lineTo(3.8f, 18f)
                lineTo(7f, 14.8f)
                moveTo(20.2f, 13f)
                verticalLineTo(15f)
                arcTo(3f, 3f, 0f, false, true, 17.2f, 18f)
                horizontalLineTo(4f)
            }
        }
    }

    /** 单曲循环（循环环内含清晰纤细数字 1） */
    val RepeatOne: ImageVector by lazy {
        buildIcon("RepeatOne") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(17f, 2.8f)
                lineTo(20.2f, 6f)
                lineTo(17f, 9.2f)
                moveTo(3.8f, 11f)
                verticalLineTo(9f)
                arcTo(3f, 3f, 0f, false, true, 6.8f, 6f)
                horizontalLineTo(20f)

                moveTo(7f, 21.2f)
                lineTo(3.8f, 18f)
                lineTo(7f, 14.8f)
                moveTo(20.2f, 13f)
                verticalLineTo(15f)
                arcTo(3f, 3f, 0f, false, true, 17.2f, 18f)
                horizontalLineTo(4f)

                // 中央数字 1
                moveTo(11.1f, 10.3f)
                lineTo(12.3f, 9.4f)
                verticalLineTo(14.7f)
            }
        }
    }

    /** 随机播放 */
    val Shuffle: ImageVector by lazy {
        buildIcon("Shuffle") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(16.5f, 3.8f)
                lineTo(20.2f, 7.2f)
                lineTo(16.5f, 10.6f)
                moveTo(3.8f, 16.8f)
                horizontalLineTo(7.5f)
                lineTo(15f, 7.2f)
                horizontalLineTo(20f)

                moveTo(16.5f, 13.4f)
                lineTo(20.2f, 16.8f)
                lineTo(16.5f, 20.2f)
                moveTo(3.8f, 7.2f)
                horizontalLineTo(7.5f)
                lineTo(10.2f, 10.7f)
                moveTo(12.8f, 14.0f)
                lineTo(15f, 16.8f)
                horizontalLineTo(20f)
            }
        }
    }

    /** 播放队列 */
    val QueueList: ImageVector by lazy {
        buildIcon("QueueList") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 6.5f)
                horizontalLineTo(19.5f)
                moveTo(4f, 12f)
                horizontalLineTo(15.5f)
                moveTo(4f, 17.5f)
                horizontalLineTo(12.5f)
                // 右下音符点缀
                moveTo(18.5f, 18.5f)
                verticalLineTo(11.5f)
                lineTo(21.2f, 12.6f)
            }
            path(fill = strokeBrush) {
                moveTo(17.1f, 18.5f)
                arcTo(1.6f, 1.6f, 0f, true, true, 17.1f, 18.51f)
                close()
            }
        }
    }

    /** 睡眠定时（极简弯月） */
    val SleepMoon: ImageVector by lazy {
        buildIcon("SleepMoon") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(19.5f, 14.5f)
                arcTo(7.5f, 7.5f, 0f, true, true, 9.5f, 4.5f)
                arcTo(5.8f, 5.8f, 0f, false, false, 19.5f, 14.5f)
                close()
            }
        }
    }

    /** 沉浸歌词开关 */
    val LyricsLines: ImageVector by lazy {
        buildIcon("LyricsLines") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(5f, 6.5f)
                horizontalLineTo(19f)
                moveTo(7f, 12f)
                horizontalLineTo(17f)
                moveTo(5f, 17.5f)
                horizontalLineTo(15f)
            }
        }
    }

    /** 收藏红心（空心） */
    val HeartOutline: ImageVector by lazy {
        buildIcon("HeartOutline") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 20.2f)
                curveTo(12f, 20.2f, 4f, 14.8f, 4f, 9.2f)
                curveTo(4f, 6.4f, 6.1f, 4.4f, 8.6f, 4.4f)
                curveTo(10.1f, 4.4f, 11.3f, 5.2f, 12f, 6.3f)
                curveTo(12.7f, 5.2f, 13.9f, 4.4f, 15.4f, 4.4f)
                curveTo(17.9f, 4.4f, 20f, 6.4f, 20f, 9.2f)
                curveTo(20f, 14.8f, 12f, 20.2f, 12f, 20.2f)
                close()
            }
        }
    }

    /** 收藏红心（实心） */
    val HeartFilled: ImageVector by lazy {
        buildIcon("HeartFilled") {
            path(fill = strokeBrush) {
                moveTo(12f, 20.4f)
                curveTo(12f, 20.4f, 3.8f, 14.9f, 3.8f, 9.2f)
                curveTo(3.8f, 6.2f, 6.0f, 4.2f, 8.6f, 4.2f)
                curveTo(10.2f, 4.2f, 11.4f, 5.0f, 12f, 6.1f)
                curveTo(12.6f, 5.0f, 13.8f, 4.2f, 15.4f, 4.2f)
                curveTo(18.0f, 4.2f, 20.2f, 6.2f, 20.2f, 9.2f)
                curveTo(20.2f, 14.9f, 12f, 20.4f, 12f, 20.4f)
                close()
            }
        }
    }

    /** 加入歌单 */
    val PlaylistAdd: ImageVector by lazy {
        buildIcon("PlaylistAdd") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(4f, 7f)
                horizontalLineTo(16f)
                moveTo(4f, 12f)
                horizontalLineTo(12.5f)
                moveTo(4f, 17f)
                horizontalLineTo(11f)
                moveTo(17.5f, 12.5f)
                verticalLineTo(19.5f)
                moveTo(14f, 16f)
                horizontalLineTo(21f)
            }
        }
    }

    /** 文件夹（极简线条） */
    val FolderOutline: ImageVector by lazy {
        buildIcon("FolderOutline") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(3.5f, 7f)
                arcTo(1.8f, 1.8f, 0f, false, true, 5.3f, 5.2f)
                horizontalLineTo(9.2f)
                lineTo(11f, 7.4f)
                horizontalLineTo(18.7f)
                arcTo(1.8f, 1.8f, 0f, false, true, 20.5f, 9.2f)
                verticalLineTo(17.2f)
                arcTo(1.8f, 1.8f, 0f, false, true, 18.7f, 19f)
                horizontalLineTo(5.3f)
                arcTo(1.8f, 1.8f, 0f, false, true, 3.5f, 17.2f)
                close()
            }
        }
    }

    /** 黑胶唱片 / 最近播放 */
    val DiscVinyl: ImageVector by lazy {
        buildIcon("DiscVinyl") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.6f
            ) {
                // 外圆
                moveTo(20.5f, 12f)
                arcTo(8.5f, 8.5f, 0f, true, true, 3.5f, 12f)
                arcTo(8.5f, 8.5f, 0f, true, true, 20.5f, 12f)
                // 内圆
                moveTo(14.4f, 12f)
                arcTo(2.4f, 2.4f, 0f, true, true, 9.6f, 12f)
                arcTo(2.4f, 2.4f, 0f, true, true, 14.4f, 12f)
            }
        }
    }

    /** 向下收起 */
    val ChevronDown: ImageVector by lazy {
        buildIcon("ChevronDown") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.75f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(6f, 9.2f)
                lineTo(12f, 15.2f)
                lineTo(18f, 9.2f)
            }
        }
    }

    /** 向右进入 */
    val ChevronRight: ImageVector by lazy {
        buildIcon("ChevronRight") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(9.5f, 6.5f)
                lineTo(15f, 12f)
                lineTo(9.5f, 17.5f)
            }
        }
    }

    /** 设置齿轮（极简线条） */
    val SettingsOutline: ImageVector by lazy {
        buildIcon("SettingsOutline") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 15.2f)
                arcTo(3.2f, 3.2f, 0f, true, true, 12f, 8.8f)
                arcTo(3.2f, 3.2f, 0f, true, true, 12f, 15.2f)
                moveTo(12f, 3.8f)
                verticalLineTo(5.6f)
                moveTo(12f, 18.4f)
                verticalLineTo(20.2f)
                moveTo(3.8f, 12f)
                horizontalLineTo(5.6f)
                moveTo(18.4f, 12f)
                horizontalLineTo(20.2f)
                moveTo(6.2f, 6.2f)
                lineTo(7.5f, 7.5f)
                moveTo(16.5f, 16.5f)
                lineTo(17.8f, 17.8f)
                moveTo(17.8f, 6.2f)
                lineTo(16.5f, 7.5f)
                moveTo(7.5f, 16.5f)
                lineTo(6.2f, 17.8f)
            }
        }
    }

    /** 极简收音机天线电波图标 */
    val RadioTuner: ImageVector by lazy {
        buildIcon("RadioTuner") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                // 机身
                moveTo(4.2f, 9.5f)
                arcTo(2f, 2f, 0f, false, true, 6.2f, 7.5f)
                horizontalLineTo(17.8f)
                arcTo(2f, 2f, 0f, false, true, 19.8f, 9.5f)
                verticalLineTo(17.5f)
                arcTo(2f, 2f, 0f, false, true, 17.8f, 19.5f)
                horizontalLineTo(6.2f)
                arcTo(2f, 2f, 0f, false, true, 4.2f, 17.5f)
                close()
                // 斜天线
                moveTo(7.5f, 7.5f)
                lineTo(16.2f, 3.8f)
                // 调频旋钮圆
                moveTo(16.2f, 13.8f)
                arcTo(2f, 2f, 0f, true, true, 12.2f, 13.8f)
                arcTo(2f, 2f, 0f, true, true, 16.2f, 13.8f)
                // 扬声器细纹
                moveTo(7.2f, 11.8f)
                horizontalLineTo(10.2f)
                moveTo(7.2f, 14.2f)
                horizontalLineTo(10.2f)
                moveTo(7.2f, 16.6f)
                horizontalLineTo(10.2f)
            }
        }
    }

    /** 评论气泡图标 */
    val CommentBubble: ImageVector by lazy {
        buildIcon("CommentBubble") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4.2f, 7.2f)
                arcTo(2.6f, 2.6f, 0f, false, true, 6.8f, 4.6f)
                horizontalLineTo(17.2f)
                arcTo(2.6f, 2.6f, 0f, false, true, 19.8f, 7.2f)
                verticalLineTo(14.2f)
                arcTo(2.6f, 2.6f, 0f, false, true, 17.2f, 16.8f)
                horizontalLineTo(10.6f)
                lineTo(6.4f, 19.8f)
                verticalLineTo(16.8f)
                horizontalLineTo(6.8f)
                arcTo(2.6f, 2.6f, 0f, false, true, 4.2f, 14.2f)
                close()
                moveTo(8.2f, 9.4f)
                horizontalLineTo(15.8f)
                moveTo(8.2f, 12.6f)
                horizontalLineTo(13.2f)
            }
        }
    }
}
