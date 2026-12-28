package app.widgetbox

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import java.io.File
import org.json.JSONObject

class WidgetBoxWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { id ->
            val views = RemoteViews(context.packageName, R.layout.widgetbox_widget)
            val packageDir = File(context.filesDir, "packages")
            val first = packageDir.listFiles()?.firstOrNull { it.isDirectory && File(it, "widgetbox.json").isFile }
            val label = first?.let {
                runCatching { JSONObject(File(it, "widgetbox.json").readText()).optString("name") }.getOrNull()
            }?.takeIf { it.isNotBlank() } ?: "Нет установленных пакетов"
            views.setTextViewText(R.id.widget_title, "WidgetBox")
            views.setTextViewText(R.id.widget_status, label)
            val intent = Intent(context, MainActivity::class.java)
            val pending = PendingIntent.getActivity(
                context, id, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_open, pending)
            manager.updateAppWidget(id, views)
        }
    }
}
