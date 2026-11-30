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

class FlashAlertControlWidget : AppWidgetProvider() {

    companion object {
        const val ACTION_TOGGLE_MASTER = "fr.jnda.android.flashalert.ACTION_TOGGLE_CONTROL_MASTER"
        const val ACTION_TOGGLE_CALLS = "fr.jnda.android.flashalert.ACTION_TOGGLE_CONTROL_CALLS"
        const val ACTION_TOGGLE_SMS = "fr.jnda.android.flashalert.ACTION_TOGGLE_CONTROL_SMS"
        const val ACTION_TOGGLE_APPS = "fr.jnda.android.flashalert.ACTION_TOGGLE_CONTROL_APPS"

        fun updateAllWidgets(context: Context) {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val thisWidget = ComponentName(context, FlashAlertControlWidget::class.java)
            val appWidgetIds = appWidgetManager.getAppWidgetIds(thisWidget)
            if (appWidgetIds != null && appWidgetIds.isNotEmpty()) {
                val intent = Intent(context, FlashAlertControlWidget::class.java).apply {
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
        val callActivated = prefs.getBoolean("event_call", false)
        val smsActivated = prefs.getBoolean("event_sms", false)
        val appsActivated = prefs.getBoolean("event_apps", true)
        val localizedCtx = AppLocaleManager.localizedContext(context)

        for (appWidgetId in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_flash_alert_control)

            // Master Button
            val masterBg = if (isActivated) R.drawable.bg_widget_item_active else R.drawable.bg_widget_item_inactive
            val masterIcon = if (isActivated) R.drawable.ic_widget_master_active else R.drawable.ic_widget_master_inactive
            views.setInt(R.id.btn_widget_master, "setBackgroundResource", masterBg)
            views.setImageViewResource(R.id.icon_widget_master, masterIcon)
            views.setContentDescription(
                R.id.icon_widget_master,
                localizedCtx.getString(if (isActivated) R.string.tile_enabled else R.string.tile_disabled)
            )
            views.setOnClickPendingIntent(
                R.id.btn_widget_master,
                createPendingIntent(context, appWidgetId, ACTION_TOGGLE_MASTER, 1)
            )

            // Calls Button
            val callBg = if (callActivated) R.drawable.bg_widget_item_amber_soft else R.drawable.bg_widget_item_inactive
            val callIcon = if (callActivated) R.drawable.ic_widget_call_active else R.drawable.ic_widget_call_inactive
            views.setInt(R.id.btn_widget_calls, "setBackgroundResource", callBg)
            views.setImageViewResource(R.id.icon_widget_calls, callIcon)
            views.setContentDescription(R.id.icon_widget_calls, localizedCtx.getString(R.string.event_call))
            views.setOnClickPendingIntent(
                R.id.btn_widget_calls,
                createPendingIntent(context, appWidgetId, ACTION_TOGGLE_CALLS, 2)
            )

            // SMS Button
            val smsBg = if (smsActivated) R.drawable.bg_widget_item_amber_soft else R.drawable.bg_widget_item_inactive
            val smsIcon = if (smsActivated) R.drawable.ic_widget_sms_active else R.drawable.ic_widget_sms_inactive
            views.setInt(R.id.btn_widget_sms, "setBackgroundResource", smsBg)
            views.setImageViewResource(R.id.icon_widget_sms, smsIcon)
            views.setContentDescription(R.id.icon_widget_sms, localizedCtx.getString(R.string.event_sms))
            views.setOnClickPendingIntent(
                R.id.btn_widget_sms,
                createPendingIntent(context, appWidgetId, ACTION_TOGGLE_SMS, 3)
            )

            // Apps Button
            val appsBg = if (appsActivated) R.drawable.bg_widget_item_teal_soft else R.drawable.bg_widget_item_inactive
            val appsIcon = if (appsActivated) R.drawable.ic_widget_apps_active else R.drawable.ic_widget_apps_inactive
            views.setInt(R.id.btn_widget_apps, "setBackgroundResource", appsBg)
            views.setImageViewResource(R.id.icon_widget_apps, appsIcon)
            views.setContentDescription(R.id.icon_widget_apps, localizedCtx.getString(R.string.event_apps))
            views.setOnClickPendingIntent(
                R.id.btn_widget_apps,
                createPendingIntent(context, appWidgetId, ACTION_TOGGLE_APPS, 4)
            )

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }

    private fun createPendingIntent(
        context: Context,
        appWidgetId: Int,
        action: String,
        buttonCode: Int
    ): PendingIntent {
        val intent = Intent(context, FlashAlertControlWidget::class.java).apply {
            this.action = action
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
        val requestCode = appWidgetId * 10 + buttonCode
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        when (intent.action) {
            ACTION_TOGGLE_MASTER -> {
                if (fr.jnda.android.flashalert.tools.PauseManager.isPaused(context)) {
                    fr.jnda.android.flashalert.tools.PauseManager.resumeNow(context)
                    prefs.edit { putBoolean("isActivate", true) }
                } else {
                    val current = prefs.getBoolean("isActivate", true)
                    prefs.edit { putBoolean("isActivate", !current) }
                }
                updateAllWidgets(context)
                FlashAlertWidget.updateAllWidgets(context)
            }
            ACTION_TOGGLE_CALLS -> {
                val current = prefs.getBoolean("event_call", false)
                prefs.edit { putBoolean("event_call", !current) }
                updateAllWidgets(context)
            }
            ACTION_TOGGLE_SMS -> {
                val current = prefs.getBoolean("event_sms", false)
                prefs.edit { putBoolean("event_sms", !current) }
                updateAllWidgets(context)
            }
            ACTION_TOGGLE_APPS -> {
                val current = prefs.getBoolean("event_apps", true)
                prefs.edit { putBoolean("event_apps", !current) }
                updateAllWidgets(context)
            }
        }
    }
}
