package app.practices

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.widget.RemoteViews
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PracticeWidget : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) { draw(c, m, ids) }

    companion object {
        fun refresh(c: Context) {
            val m = AppWidgetManager.getInstance(c)
            draw(c, m, m.getAppWidgetIds(ComponentName(c, PracticeWidget::class.java)))
        }

        fun draw(c: Context, m: AppWidgetManager, ids: IntArray) {
            val d = try { JSONObject(c.getSharedPreferences("widget", Context.MODE_PRIVATE).getString("data", "{}")!!) } catch (_: Exception) { JSONObject() }
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(System.currentTimeMillis() - 4 * 3600_000L))
            val sameDay = d.optString("date") == today
            val done = if (sameDay) d.optInt("done", 0) else 0
            val total = d.optInt("total", 0)
            for (id in ids) {
                val v = RemoteViews(c.packageName, R.layout.widget)
                v.setTextViewText(R.id.w_stage, d.optString("stage", "Практики").ifEmpty { "Практики" })
                v.setTextViewText(R.id.w_phr, d.optString("phrases", "Открой приложение").ifEmpty { "Открой приложение" })
                v.setTextViewText(R.id.w_prog, "Сегодня $done из $total · подряд ${d.optInt("streak", 0)} дн.")
                v.setOnClickPendingIntent(R.id.w_root, Notif.open(c))
                m.updateAppWidget(id, v)
            }
        }
    }
}
