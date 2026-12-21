package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.local.UserPreferencesDataStore
import com.example.data.local.WidgetSnapshot
import com.example.media.RadioPlaybackService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Nocturnal broadcast studio home screen widget displaying the active station, live/standby
 * health indicator, latest translated subtitle line, and Play/Pause + Next station controls.
 */
class WorldRadioWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val snapshot = runCatching {
                    UserPreferencesDataStore(context).observeWidgetSnapshot().first()
                }.getOrDefault(WidgetSnapshot())
                appWidgetIds.forEach { widgetId ->
                    appWidgetManager.updateAppWidget(widgetId, buildRemoteViews(context, snapshot))
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_WIDGET_PLAY_PAUSE -> {
                dispatchServiceCommand(context, RadioPlaybackService.ACTION_TOGGLE_PLAY_PAUSE)
            }
            ACTION_WIDGET_NEXT -> {
                dispatchServiceCommand(context, RadioPlaybackService.ACTION_NEXT_STATION)
            }
            else -> super.onReceive(context, intent)
        }
    }

    private fun dispatchServiceCommand(context: Context, serviceAction: String) {
        val serviceIntent = Intent(context, RadioPlaybackService::class.java).apply {
            action = serviceAction
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(serviceIntent)
            } else {
                context.startService(serviceIntent)
            }
        }
    }

    companion object {
        const val ACTION_WIDGET_PLAY_PAUSE = "com.example.widget.ACTION_PLAY_PAUSE"
        const val ACTION_WIDGET_NEXT = "com.example.widget.ACTION_NEXT"

        fun refreshAllWidgets(context: Context) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val ids = manager.getAppWidgetIds(
                ComponentName(appContext, WorldRadioWidgetProvider::class.java)
            )
            if (ids.isEmpty()) return
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                val snapshot = runCatching {
                    UserPreferencesDataStore(appContext).observeWidgetSnapshot().first()
                }.getOrDefault(WidgetSnapshot())
                val views = buildRemoteViews(appContext, snapshot)
                ids.forEach { id -> manager.updateAppWidget(id, views) }
            }
        }

        private fun buildRemoteViews(context: Context, snapshot: WidgetSnapshot): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_world_radio)
            views.setTextViewText(R.id.widget_status_label, snapshot.healthLabel)
            views.setTextViewText(R.id.widget_station_name, snapshot.stationName)
            views.setTextViewText(
                R.id.widget_subtitle_line,
                snapshot.subtitleLine.ifBlank { snapshot.stationMeta }
            )
            views.setTextViewText(
                R.id.widget_play_pause_btn,
                context.getString(
                    if (snapshot.isPlaying) R.string.widget_pause_label else R.string.widget_play_label
                )
            )

            val openAppIntent = PendingIntent.getActivity(
                context,
                100,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, openAppIntent)

            val playPauseIntent = PendingIntent.getBroadcast(
                context,
                101,
                Intent(context, WorldRadioWidgetProvider::class.java).apply {
                    action = ACTION_WIDGET_PLAY_PAUSE
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_play_pause_btn, playPauseIntent)

            val nextIntent = PendingIntent.getBroadcast(
                context,
                102,
                Intent(context, WorldRadioWidgetProvider::class.java).apply {
                    action = ACTION_WIDGET_NEXT
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_next_btn, nextIntent)

            return views
        }
    }
}
