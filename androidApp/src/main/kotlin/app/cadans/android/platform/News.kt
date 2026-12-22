package app.cadans.android.platform

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.cadans.android.MainActivity
import app.cadans.android.R
import app.cadans.android.cadans
import app.cadans.app.AppCore
import app.cadans.social.Notice
import app.cadans.text.T
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.concurrent.TimeUnit

/**
 * Looks for news from friends about once an hour, because Cadans has no service of another company that could push it.
 * Android decides the exact moment and saves the battery first.
 */
object News {
    private const val CHANNEL = "news"
    private const val WORK = "news"
    private const val OPEN = "news"

    /** Somebody touched the notification and wants to see the news. It waits until the app is unlocked. */
    val asked = MutableStateFlow(false)

    fun take(intent: Intent) {
        if (!intent.getBooleanExtra(OPEN, false)) return
        asked.value = true
        intent.removeExtra(OPEN)
    }

    /** Only somebody who takes part and wants it has work in the background. */
    fun schedule(context: Context, core: AppCore) {
        val work = WorkManager.getInstance(context)
        val wanted = core.social?.let { it.signedIn && it.notifies && it.state.value?.me != null } == true
        if (!wanted) {
            work.cancelUniqueWork(WORK)
            return
        }
        val request = PeriodicWorkRequestBuilder<NewsWorker>(1, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).setRequiresBatteryNotLow(true).build()).build()
        work.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    fun show(context: Context, core: AppCore, news: List<Notice>) {
        if (news.isEmpty()) return
        val t = core.texts()
        val manager = NotificationManagerCompat.from(context)
        manager.createNotificationChannel(NotificationChannelCompat.Builder(CHANNEL, NotificationManager.IMPORTANCE_DEFAULT).setName(t[T.ChannelNews]).build())
        if (!manager.areNotificationsEnabled()) return
        val open = PendingIntent.getActivity(context, 300, Intent(context, MainActivity::class.java).putExtra(OPEN, true), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val lines = news.sortedByDescending { it.id }.map(t::text).distinct()
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(lines.first())
            .setStyle(NotificationCompat.InboxStyle().also { style -> lines.drop(1).take(5).forEach(style::addLine) })
            .setContentText(lines.getOrNull(1))
            .setNumber(news.size)
            .setContentIntent(open)
            .setAutoCancel(true)
            // The lock screen shows that there is news, not from whom.
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .build()
        try {
            manager.notify(300, notification)
        } catch (_: SecurityException) {
            // Permission was withdrawn between the check and the call.
        }
    }
}

class NewsWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val core = applicationContext.cadans.core.await()
        val book = core.social ?: return Result.success()
        book.keepUp()
        if (book.notifies) News.show(applicationContext, core, book.freshNews())
        return Result.success()
    }
}
