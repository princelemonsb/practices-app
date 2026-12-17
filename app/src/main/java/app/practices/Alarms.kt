package app.practices

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import org.json.JSONObject
import java.util.Calendar

object Alarms {
    private const val MAX_TIMER = 10

    private fun pi(c: Context, code: Int, i: Intent? = null): PendingIntent =
        PendingIntent.getBroadcast(c, code, i ?: Intent(c, AlarmReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private fun set(c: Context, at: Long, p: PendingIntent) {
        val am = c.getSystemService(AlarmManager::class.java)
        val exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
        if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p)
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p)
    }

    fun timer(c: Context, idx: Int, at: Long, title: String, text: String, last: Boolean) {
        if (idx >= MAX_TIMER) return
        val i = Intent(c, AlarmReceiver::class.java).setAction("timer")
            .putExtra("title", title).putExtra("text", text).putExtra("last", last)
        set(c, at, pi(c, 1000 + idx, i))
    }

    fun cancelTimer(c: Context) {
        val am = c.getSystemService(AlarmManager::class.java)
        for (k in 0 until MAX_TIMER) am.cancel(pi(c, 1000 + k, Intent(c, AlarmReceiver::class.java).setAction("timer")))
    }

    fun reminders(c: Context) {
        val am = c.getSystemService(AlarmManager::class.java)
        val cfg = try { JSONObject(c.getSharedPreferences("rem", Context.MODE_PRIVATE).getString("cfg", "{}")!!) } catch (_: Exception) { JSONObject() }
        listOf(Triple("m", 2001, "Утро: практика 10 минут"), Triple("e", 2002, "Вечер: практика 5 минут")).forEach { (k, code, title) ->
            val intent = Intent(c, AlarmReceiver::class.java).setAction("remind_$k").putExtra("title", title)
            val p = pi(c, code, intent)
            am.cancel(p)
            if (cfg.optBoolean("${k}On", false)) {
                val hm = cfg.optString(k, if (k == "m") "07:00" else "22:30").split(":")
                val cal = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, hm.getOrNull(0)?.toIntOrNull() ?: 7)
                    set(Calendar.MINUTE, hm.getOrNull(1)?.toIntOrNull() ?: 0)
                    set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                    if (timeInMillis <= System.currentTimeMillis() + 1000) add(Calendar.DAY_OF_YEAR, 1)
                }
                set(c, cal.timeInMillis, p)
            }
        }
    }
}
