package app.practices

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        when {
            i.action == "timer" -> Notif.show(c, Notif.TIMER, Notif.TIMER_ID,
                i.getStringExtra("title") ?: "Время вышло", i.getStringExtra("text") ?: "")
            i.action?.startsWith("remind_") == true -> {
                Notif.show(c, Notif.REMIND, if (i.action == "remind_m") 201 else 202,
                    i.getStringExtra("title") ?: "Практика", "Открой приложение и нажми «Старт».")
                Alarms.reminders(c)
            }
        }
    }
}
