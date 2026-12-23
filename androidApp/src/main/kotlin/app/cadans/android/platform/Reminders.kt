package app.cadans.android.platform

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.getSystemService
import app.cadans.android.MainActivity
import app.cadans.android.R
import app.cadans.android.cadans
import app.cadans.app.AppCore
import app.cadans.app.Reminder
import app.cadans.text.T
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/** Daily reminders that the user switched on. Times are approximate, so no exact-alarm permission is needed. */
object Reminders {
    private const val CHANNEL = "reminders"
    const val KIND = "kind"

    fun schedule(context: Context, core: AppCore) {
        val alarms = context.getSystemService<AlarmManager>() ?: return
        for (kind in Reminder.entries) {
            val intent = pending(context, kind)
            val minute = core.reminders.time(kind)
            if (minute == null) alarms.cancel(intent) else alarms.setWindow(AlarmManager.RTC_WAKEUP, next(minute), WINDOW_MS, intent)
        }
    }

    fun next(minuteOfDay: Int, from: ZonedDateTime = ZonedDateTime.now(ZoneId.systemDefault())): Long {
        val today = from.with(LocalTime.of(minuteOfDay / 60, minuteOfDay % 60))
        return (if (today.isAfter(from)) today else today.plusDays(1)).toInstant().toEpochMilli()
    }

    fun show(context: Context, core: AppCore, kind: Reminder) {
        if (!core.reminders.due(kind)) return
        val t = core.texts()
        val manager = NotificationManagerCompat.from(context)
        manager.createNotificationChannel(NotificationChannelCompat.Builder(CHANNEL, NotificationManager.IMPORTANCE_DEFAULT).setName(t[T.ChannelReminders]).build())
        if (!manager.areNotificationsEnabled()) return
        val open = PendingIntent.getActivity(context, 100 + kind.ordinal, if (kind == Reminder.Week) News.open(context, News.Goal.Week) else Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(t.of(kind))
            .setContentText(core.reminders.message(kind, core.store.now.today(), t))
            .setContentIntent(open)
            .setAutoCancel(true)
            // The lock screen shows that there is a reminder, not what it is about.
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .build()
        try {
            manager.notify(200 + kind.ordinal, notification)
        } catch (_: SecurityException) {
            // Permission was withdrawn between the check and the call.
        }
    }

    private fun pending(context: Context, kind: Reminder): PendingIntent =
        PendingIntent.getBroadcast(context, kind.ordinal, Intent(context, ReminderReceiver::class.java).putExtra(KIND, kind.name), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private const val WINDOW_MS = 10 * 60_000L
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // Our own alarms carry no action. Anything else must be one of the system events in the manifest.
        if (intent.action != null && intent.action !in EVENTS) return
        val result = goAsync()
        context.cadans.scope.launch {
            try {
                val core = context.cadans.core.await()
                Reminder.entries.firstOrNull { it.name == intent.getStringExtra(Reminders.KIND) }?.let { Reminders.show(context, core, it) }
                // Also restores the alarms after a restart or a change of time zone.
                Reminders.schedule(context, core)
            } finally {
                result.finish()
            }
        }
    }

    private companion object {
        val EVENTS = setOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_TIME_CHANGED)
    }
}
