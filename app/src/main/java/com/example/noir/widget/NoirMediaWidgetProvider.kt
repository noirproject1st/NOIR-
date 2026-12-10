package com.example.noir.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R

class NoirMediaWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (widgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, widgetId, lastTitle, lastSubtitle, lastPlaying)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_WIDGET_PLAY_PAUSE -> onPlayPauseAction?.invoke()
            ACTION_WIDGET_NEXT -> onNextAction?.invoke()
        }
    }

    companion object {
        const val ACTION_WIDGET_PLAY_PAUSE = "com.aistudio.noirplays.WIDGET_PLAY_PAUSE"
        const val ACTION_WIDGET_NEXT = "com.aistudio.noirplays.WIDGET_NEXT"

        @Volatile var lastTitle: String = "Ready to Play"
        @Volatile var lastSubtitle: String = "𝗡Ø𝗜𝗥 🏴 Ecosystem"
        @Volatile var lastPlaying: Boolean = false
        @Volatile var onPlayPauseAction: (() -> Unit)? = null
        @Volatile var onNextAction: (() -> Unit)? = null

        fun pushState(context: Context, title: String, subtitle: String, isPlaying: Boolean) {
            lastTitle = title
            lastSubtitle = subtitle
            lastPlaying = isPlaying
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, NoirMediaWidgetProvider::class.java))
            ids.forEach { id -> updateWidget(context, manager, id, title, subtitle, isPlaying) }
        }

        private fun updateWidget(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int,
            title: String,
            subtitle: String,
            isPlaying: Boolean
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_noir_media)
            views.setTextViewText(R.id.widget_title, title)
            views.setTextViewText(R.id.widget_subtitle, subtitle)
            views.setImageViewResource(
                R.id.widget_play_pause,
                if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
            )

            val openIntent = PendingIntent.getActivity(
                context, 0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, openIntent)

            val playIntent = PendingIntent.getBroadcast(
                context, 1,
                Intent(context, NoirMediaWidgetProvider::class.java).setAction(ACTION_WIDGET_PLAY_PAUSE),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_play_pause, playIntent)

            val nextIntent = PendingIntent.getBroadcast(
                context, 2,
                Intent(context, NoirMediaWidgetProvider::class.java).setAction(ACTION_WIDGET_NEXT),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_next, nextIntent)

            manager.updateAppWidget(widgetId, views)
        }
    }
}
