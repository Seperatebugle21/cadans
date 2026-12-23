package app.cadans.android.workout

import android.annotation.SuppressLint
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import app.cadans.android.MainActivity
import app.cadans.android.R
import app.cadans.android.cadans
import app.cadans.model.Workout
import app.cadans.text.T
import app.cadans.text.Texts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** Keeps the workout and the rest timer going with the screen off, and shows both as a live notification. */
class WorkoutService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var wake: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wake = getSystemService<PowerManager>()?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "cadans:rest")?.apply { setReferenceCounted(false) }
        scope.launch {
            val core = cadans.core.await()
            combine(core.store.revision, RestTimer.rest) { _, rest -> rest }.collectLatest { rest ->
                val workout = core.training.activeWorkout()
                if (workout == null) {
                    RestTimer.stop()
                    stopSelf()
                    return@collectLatest
                }
                post(notification(this@WorkoutService, workout, rest, core.texts()))
                if (rest != null) {
                    val left = rest.endsAtMs - System.currentTimeMillis()
                    // The phone may otherwise sleep through the end of the pause.
                    wake?.acquire(left.coerceAtLeast(0) + 5_000)
                    delay(left)
                    RestTimer.stop()
                    Sounds.of(this@WorkoutService).play(core.training, Sounds.Cue.Go)
                    alert(rest, core.texts())
                } else {
                    wake?.takeIf { it.isHeld }?.release()
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            SKIP -> RestTimer.stop()
            MORE -> RestTimer.extend(30)
            // Android wants the notification within seconds, before the data has been read.
            else -> post(NotificationCompat.Builder(this, channel(this, null)).setSmallIcon(R.drawable.ic_notification).setOngoing(true).build())
        }
        return START_NOT_STICKY
    }

    // Older versions ignore the type, ServiceCompat takes care of that.
    @SuppressLint("InlinedApi")
    private fun post(notification: android.app.Notification) {
        try {
            ServiceCompat.startForeground(this, ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH)
        } catch (_: IllegalStateException) {
            // Started from the background, which Android refuses. The app still works, only without a notification.
            stopSelf()
        }
    }

    private fun alert(rest: Rest, t: Texts) {
        val manager = NotificationManagerCompat.from(this)
        // The app makes the sound itself, so it can be turned off in the workout. A channel cannot change its sound afterwards.
        manager.deleteNotificationChannel("rest")
        manager.createNotificationChannel(
            NotificationChannelCompat.Builder(ALERT, NotificationManager.IMPORTANCE_HIGH).setName(t[T.RestOver]).setSound(null, null).setVibrationEnabled(true).setVibrationPattern(longArrayOf(0, 250, 150, 250)).build(),
        )
        if (!manager.areNotificationsEnabled()) return
        val notification = NotificationCompat.Builder(this, ALERT).setSmallIcon(R.drawable.ic_notification).setContentTitle(t[T.RestOver])
            .setContentText(rest.next?.let { t.with(T.RestNext, it) }).setCategory(NotificationCompat.CATEGORY_ALARM).setContentIntent(open(this)).setAutoCancel(true).setTimeoutAfter(20_000).build()
        try {
            manager.notify(ID + 1, notification)
        } catch (_: SecurityException) {
            // Permission was withdrawn between the check and the call.
        }
    }

    override fun onDestroy() {
        scope.cancel()
        wake?.takeIf { it.isHeld }?.release()
        super.onDestroy()
    }

    companion object {
        private const val ID = 1
        private const val CHANNEL = "workout"
        private const val ALERT = "rest-over"
        private const val SKIP = "skip"
        private const val MORE = "more"

        fun start(context: Context) {
            try {
                ContextCompat.startForegroundService(context, Intent(context, WorkoutService::class.java))
            } catch (_: IllegalStateException) {
                // Only allowed while the app is visible.
            }
        }

        private fun channel(context: Context, t: Texts?): String {
            NotificationManagerCompat.from(context).createNotificationChannel(
                NotificationChannelCompat.Builder(CHANNEL, NotificationManager.IMPORTANCE_LOW).setName(t?.get(T.ChannelWorkout) ?: context.getString(R.string.app_name)).build(),
            )
            return CHANNEL
        }

        private fun open(context: Context) = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)

        private fun action(context: Context, name: String) =
            PendingIntent.getService(context, name.hashCode(), Intent(context, WorkoutService::class.java).setAction(name), PendingIntent.FLAG_IMMUTABLE)

        fun notification(context: Context, workout: Workout, rest: Rest?, t: Texts): android.app.Notification {
            val builder = NotificationCompat.Builder(context, channel(context, t)).setSmallIcon(R.drawable.ic_notification)
                .setOngoing(true).setOnlyAlertOnce(true).setSilent(true).setShowWhen(true).setUsesChronometer(true)
                .setCategory(NotificationCompat.CATEGORY_WORKOUT).setContentIntent(open(context)).setRequestPromotedOngoing(true)
                .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE).setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            val done = workout.exercises.sumOf { e -> e.sets.count { it.done } }
            val all = workout.exercises.sumOf { it.sets.size }
            if (rest != null) {
                builder.setContentTitle(t[T.Rest]).setContentText(rest.next?.let { t.with(T.RestNext, it) }).setWhen(rest.endsAtMs).setChronometerCountDown(true)
                    .addAction(0, t[T.SkipRest], action(context, SKIP)).addAction(0, t[T.AddThirtySeconds], action(context, MORE))
            } else {
                builder.setContentTitle(workout.name).setContentText(t.with(T.LoggedSetsOf, done, all)).setWhen(workout.startedAtMs)
            }
            if (all > 0) builder.setProgress(all, done, false)
            return builder.build()
        }
    }
}
