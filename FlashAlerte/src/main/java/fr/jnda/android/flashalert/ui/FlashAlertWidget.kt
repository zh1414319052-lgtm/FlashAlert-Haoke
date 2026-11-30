package fr.jnda.android.flashalert.ui

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import fr.jnda.android.flashalert.R
import fr.jnda.android.flashalert.tools.AppLocaleManager

class FlashAlertWidget : AppWidgetProvider() {

    companion object {
        const val ACTION_TOGGLE_FLASHALERT = "fr.jnda.android.flashalert.ACTION_TOGGLE_FLASHALERT"

        fun updateAllWidgets(context: Context) {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val thisWidget = ComponentName(context, FlashAlertWidget::class.java)
            val appWidgetIds = appWidgetManager.getAppWidgetIds(thisWidget)
            if (appWidgetIds != null && appWidgetIds.isNotEmpty()) {
                val intent = Intent(context, FlashAlertWidget::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, appWidgetIds)
                }
                context.sendBroadcast(intent)
            }
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val isPaused = fr.jnda.android.flashalert.tools.PauseManager.isPaused(context)
        val isActivated = prefs.getBoolean("isActivate", true) && !isPaused
        val localizedCtx = AppLocaleManager.localizedContext(context)

        for (appWidgetId in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_flash_alert)

            val iconRes = if (isActivated) R.drawable.ic_widget_1x1_active else R.drawable.ic_widget_master_inactive
            val bgRes = if (isActivated) R.drawable.bg_widget_active else R.drawable.bg_widget_inactive
            views.setImageViewResource(R.id.widget_button, iconRes)
            views.setContentDescription(
                R.id.widget_button,
                localizedCtx.getString(if (isActivated) R.string.tile_enabled else R.string.tile_disabled)
            )
            views.setInt(R.id.widget_container, "setBackgroundResource", bgRes)

            val toggleIntent = Intent(context, FlashAlertWidget::class.java).apply {
                action = ACTION_TOGGLE_FLASHALERT
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                appWidgetId,
                toggleIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_container, pendingIntent)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_TOGGLE_FLASHALERT) {
            val prefs = PreferenceManager.getDefaultSharedPreferences(context)
            if (fr.jnda.android.flashalert.tools.PauseManager.isPaused(context)) {
                fr.jnda.android.flashalert.tools.PauseManager.resumeNow(context)
                prefs.edit { putBoolean("isActivate", true) }
            } else {
                val currentState = prefs.getBoolean("isActivate", true)
                prefs.edit { putBoolean("isActivate", !currentState) }
            }
            updateAllWidgets(context)
            FlashAlertControlWidget.updateAllWidgets(context)
        }
    }
}
