package com.sytto.soundremote

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.sytto.soundremote.engine.RemoteEngine
import com.sytto.soundremote.engine.RemoteTab
import com.sytto.soundremote.ir.SoundbarCommand
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Widget minimalista en Morado y Oro con cambio rápido Barra HTB100 ↔ TV Samsung.
 */
class RemoteWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        RemoteEngine.init(context)
        for (appWidgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        if (!action.startsWith("com.sytto.soundremote.WIDGET_")) return

        RemoteEngine.init(context)

        if (action == ACTION_TOGGLE_MODE) {
            val next = if (RemoteEngine.getActiveTab() == RemoteTab.SOUNDBAR) {
                RemoteTab.TV
            } else {
                RemoteTab.SOUNDBAR
            }
            RemoteEngine.setActiveTab(next)
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, RemoteWidgetProvider::class.java))
            for (id in ids) {
                updateWidget(context, manager, id)
            }
            return
        }

        val pendingResult = goAsync()
        val tab = RemoteEngine.getActiveTab()
        widgetScope.launch {
            try {
                when (action) {
                    ACTION_POWER -> RemoteEngine.widgetPower(tab)
                    ACTION_VOL_UP -> RemoteEngine.widgetVolume(tab, SoundbarCommand.VOL_UP)
                    ACTION_VOL_DOWN -> RemoteEngine.widgetVolume(tab, SoundbarCommand.VOL_DOWN)
                    ACTION_MUTE -> RemoteEngine.widgetVolume(tab, SoundbarCommand.MUTE)
                    ACTION_SOURCE -> RemoteEngine.widgetSourceOrChannel(tab)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private val widgetScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

        private const val ACTION_TOGGLE_MODE = "com.sytto.soundremote.WIDGET_TOGGLE_MODE"
        private const val ACTION_POWER = "com.sytto.soundremote.WIDGET_POWER"
        private const val ACTION_VOL_UP = "com.sytto.soundremote.WIDGET_VOL_UP"
        private const val ACTION_VOL_DOWN = "com.sytto.soundremote.WIDGET_VOL_DOWN"
        private const val ACTION_MUTE = "com.sytto.soundremote.WIDGET_MUTE"
        private const val ACTION_SOURCE = "com.sytto.soundremote.WIDGET_SOURCE"

        fun updateWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val activeTab = RemoteEngine.getActiveTab()
            val modeText = if (activeTab == RemoteTab.SOUNDBAR) "BARRA HTB100" else "TV SAMSUNG"
            val sourceText = if (activeTab == RemoteTab.SOUNDBAR) "SOURCE" else "HDMI"

            val views = RemoteViews(context.packageName, R.layout.widget_remote)
            views.setTextViewText(R.id.btn_w_mode, modeText)
            views.setTextViewText(R.id.btn_w_source, sourceText)
            views.setOnClickPendingIntent(R.id.btn_w_mode, makeBroadcastIntent(context, ACTION_TOGGLE_MODE, 1))
            views.setOnClickPendingIntent(R.id.btn_w_app, makeActivityIntent(context, 2))
            views.setOnClickPendingIntent(R.id.btn_w_power, makeBroadcastIntent(context, ACTION_POWER, 3))
            views.setOnClickPendingIntent(R.id.btn_w_source, makeBroadcastIntent(context, ACTION_SOURCE, 4))
            views.setOnClickPendingIntent(R.id.btn_w_vol_down, makeBroadcastIntent(context, ACTION_VOL_DOWN, 5))
            views.setOnClickPendingIntent(R.id.btn_w_vol_up, makeBroadcastIntent(context, ACTION_VOL_UP, 6))
            views.setOnClickPendingIntent(R.id.btn_w_mute, makeBroadcastIntent(context, ACTION_MUTE, 7))
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        private fun makeBroadcastIntent(context: Context, action: String, reqCode: Int): PendingIntent {
            val intent = Intent(context, RemoteWidgetProvider::class.java).apply {
                this.action = action
            }
            return PendingIntent.getBroadcast(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun makeActivityIntent(context: Context, reqCode: Int): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            return PendingIntent.getActivity(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
