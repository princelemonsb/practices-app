package app.practices

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.app.Notification

object Notif {
    const val TIMER = "timer2"
    const val REMIND = "remind"
    const val TIMER_ID = 100

    fun channels(c: Context) {
        val nm = c.getSystemService(NotificationManager::class.java)
        val t = NotificationChannel(TIMER, "Таймер практики", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Сигнал, когда закончилось время"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 400, 200, 400, 200, 400)
            setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
        }
        val r = NotificationChannel(REMIND, "Напоминания", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Утро и вечер"
            enableVibration(true)
        }
        nm.createNotificationChannel(t)
        nm.createNotificationChannel(r)
    }

    fun open(c: Context): PendingIntent = PendingIntent.getActivity(
        c, 0, Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    fun show(c: Context, channel: String, id: Int, title: String, text: String) {
        channels(c)
        val n = Notification.Builder(c, channel)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setCategory(if (channel == TIMER) Notification.CATEGORY_ALARM else Notification.CATEGORY_REMINDER)
            .setContentIntent(open(c))
            .build()
        try { c.getSystemService(NotificationManager::class.java).notify(id, n) } catch (_: SecurityException) {}
    }

    fun clearTimer(c: Context) {
        c.getSystemService(NotificationManager::class.java).cancel(TIMER_ID)
    }
}
