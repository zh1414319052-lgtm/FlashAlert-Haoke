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
const val ACTION_WIDGET = "fr.jnda.android.flashalert.WIDGET"
class Widget : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {

        for (appWidgetId in appWidgetIds) {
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
        if (ACTION_WIDGET == intent.action) {
            val preferenceManager = PreferenceManager.getDefaultSharedPreferences(context)
            Toast.makeText(context, "msg msgasdasd", Toast.LENGTH_SHORT).show()
            preferenceManager.edit {
                putBoolean("isActivate", !preferenceManager.getBoolean("isActivate",true))
            }
        }
    }

    companion object {

        private fun getPendingIntent(context: Context): PendingIntent {
            val intent = Intent(context, Widget::class.java)
            intent.action = ACTION_WIDGET
            return PendingIntent.getBroadcast(context, 0, intent, 0)
        }

        internal fun updateAppWidget(context: Context, appWidgetManager: AppWidgetManager,
                                     appWidgetId: Int) {

            val views = RemoteViews(context.packageName, R.layout.widget)

            // Changement de couleur du bouton 2 pour indiquer le status du widget

            views.setOnClickPendingIntent(R.id.imageView, getPendingIntent(context))
            views.setOnClickPendingIntent(R.id.imageView2,  getPendingIntent(context))
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}

