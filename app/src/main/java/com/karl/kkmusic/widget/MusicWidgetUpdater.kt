package com.karl.kkmusic.widget

import android.content.Context
import androidx.glance.appwidget.updateAll

object MusicWidgetUpdater {
    suspend fun refreshAll(context: Context) {
        runCatching { MusicPlayer4x2Widget().updateAll(context) }
        runCatching { MusicPlayer2x2Widget().updateAll(context) }
    }
}
