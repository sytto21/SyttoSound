package com.sytto.soundremote

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.sytto.soundremote.engine.RemoteEngine
import com.sytto.soundremote.ir.SoundbarCommand
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Widget minimalista en Morado y Oro dedicado a la barra de sonido Panasonic SC-HTB100.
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
        val pendingResult = goAsync()
        widgetScope.launch {
            try {
                val cmd = when (action) {
                    ACTION_POWER -> SoundbarCommand.POWER
                    ACTION_BT -> SoundbarCommand.BLUETOOTH
                    ACTION_SOURCE -> SoundbarCommand.SOURCE
                    ACTION_EQ -> SoundbarCommand.EQ
                    ACTION_VOL_UP -> SoundbarCommand.VOL_UP
                    ACTION_VOL_DOWN -> SoundbarCommand.VOL_DOWN
                    ACTION_MUTE -> SoundbarCommand.MUTE
                    else -> null
                }
                if (cmd != null) {
                    RemoteEngine.executeFromWidget(cmd)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private val widgetScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

        private const val ACTION_POWER = "com.sytto.soundremote.WIDGET_POWER"
        private const val ACTION_BT = "com.sytto.soundremote.WIDGET_BT"
        private const val ACTION_SOURCE = "com.sytto.soundremote.WIDGET_SOURCE"
        private const val ACTION_EQ = "com.sytto.soundremote.WIDGET_EQ"
        private const val ACTION_VOL_UP = "com.sytto.soundremote.WIDGET_VOL_UP"
        private const val ACTION_VOL_DOWN = "com.sytto.soundremote.WIDGET_VOL_DOWN"
        private const val ACTION_MUTE = "com.sytto.soundremote.WIDGET_MUTE"

        fun updateWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_remote)
            views.setOnClickPendingIntent(R.id.btn_w_power, makeBroadcastIntent(context, ACTION_POWER, 1))
            views.setOnClickPendingIntent(R.id.btn_w_bt, makeBroadcastIntent(context, ACTION_BT, 2))
            views.setOnClickPendingIntent(R.id.btn_w_app, makeActivityIntent(context, 3))
            views.setOnClickPendingIntent(R.id.btn_w_source, makeBroadcastIntent(context, ACTION_SOURCE, 4))
            views.setOnClickPendingIntent(R.id.btn_w_eq, makeBroadcastIntent(context, ACTION_EQ, 5))
            views.setOnClickPendingIntent(R.id.btn_w_vol_down, makeBroadcastIntent(context, ACTION_VOL_DOWN, 6))
            views.setOnClickPendingIntent(R.id.btn_w_vol_up, makeBroadcastIntent(context, ACTION_VOL_UP, 7))
            views.setOnClickPendingIntent(R.id.btn_w_mute, makeBroadcastIntent(context, ACTION_MUTE, 8))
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
