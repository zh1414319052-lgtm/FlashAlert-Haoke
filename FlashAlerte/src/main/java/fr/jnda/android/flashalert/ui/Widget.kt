package fr.jnda.android.flashalert.ui

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.preference.PreferenceManager
import android.widget.RemoteViews
import android.widget.Toast
import androidx.core.content.edit
import fr.jnda.android.flashalert.R

/**
 * Implementation of App Widget functionality.
 */
class Widget : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {

        for (appWidgetId in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget)
            views.setOnClickPendingIntent(R.id.test, getPendingIntent(context, 2))
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onEnabled(context: Context) {}

    override fun onDisabled(context: Context) {
        PreferenceManager.getDefaultSharedPreferences(context).edit {
            putBoolean("isActivate", true)
        }
    }


    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if ("fr.jnda.android.flashalert.WIDGET" == intent.action) {
            val preferenceManager = PreferenceManager.getDefaultSharedPreferences(context)
            Toast.makeText(context, "msg msgasdasd", Toast.LENGTH_SHORT).show()
            preferenceManager.edit {
                putBoolean("isActivate", !preferenceManager.getBoolean("isActivate",true))
            }
        }
    }

    companion object {

        internal fun getPendingIntent(context: Context, value: Int): PendingIntent {
            val intent = Intent(context, Widget::class.java)
            intent.action = "fr.jnda.android.flashalert.WIDGET"
            intent.putExtra("KEY", value)
            return PendingIntent.getBroadcast(context, value, intent, 0)
        }

        internal fun updateAppWidget(context: Context, appWidgetManager: AppWidgetManager,
                                     appWidgetId: Int) {

            val views = RemoteViews(context.packageName, R.layout.widget)
            views.setOnClickPendingIntent(R.id.imageView, getPendingIntent(context, 432))
            views.setOnClickPendingIntent(R.id.imageView2,  getPendingIntent(context, 99))
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}

