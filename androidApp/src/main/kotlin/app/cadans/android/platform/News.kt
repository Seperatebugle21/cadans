package app.cadans.android.platform

import android.app.NotificationManager
import android.app.PendingIntent
import android.app.SearchManager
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
import app.cadans.coach.Topic
import app.cadans.social.FriendCode
import app.cadans.text.T
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.concurrent.TimeUnit

/**
 * Looks for news about four times an hour, because Cadans has no service of another company that could push it. Android
 * does not allow more, decides the exact moment itself and saves the battery first. While the app is open it looks more often.
 */
object News {
    /** What a notification was about, or what a widget opens. */
    enum class Goal { Friends, Desk, Week, Scan, Code, Ask }

    /** Two of these are never the same, so that asking for the same thing twice in a row counts twice. */
    class Asked<T : Any>(val what: T)

    private const val CHANNEL = "news"
    private const val DESK_CHANNEL = "desk"
    private const val WORK = "news"
    private const val OPEN = "news"
    private const val QUESTION = "question"

    /** "Search for … in Cadans", said to the assistant of the phone. */
    private const val SEARCH = "com.google.android.gms.actions.SEARCH_ACTION"
    private const val FIRST = 300

    /** Somebody touched a notification or a widget and wants to see what it is about. It waits until the app is unlocked. */
    val asked = MutableStateFlow<Asked<Goal>?>(null)

    /** What came with [Goal.Code]: the code of a friend, from the camera of the phone or from a link. */
    var code: String? = null
        private set

    /** What came with [Goal.Ask]: the name of a topic, or a question in words. Coach takes it away when it answers. */
    val question = MutableStateFlow<Asked<String>?>(null)

    /** Opens the app at [goal]. */
    fun open(context: Context, goal: Goal): Intent = Intent(context, MainActivity::class.java).putExtra(OPEN, goal.name)

    /** Opens Coach with an answer that is also read aloud. */
    fun ask(context: Context, topic: Topic): Intent = open(context, Goal.Ask).putExtra(QUESTION, topic.name)

    fun take(intent: Intent) {
        // Android gives the same intent again when somebody comes back to the app from the list of recent ones.
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        val link = intent.data?.takeIf { it.scheme == "cadans" && it.host == "friend" }?.toString()
        if (link != null) {
            code = FriendCode.find(link)
            asked.value = Asked(Goal.Code)
            intent.data = null
            return
        }
        if (intent.action == SEARCH) {
            question.value = intent.getStringExtra(SearchManager.QUERY)?.trim()?.take(300)?.ifEmpty { null }?.let(::Asked)
            asked.value = Asked(Goal.Ask)
            intent.action = Intent.ACTION_MAIN
            return
        }
        val goal = Goal.entries.firstOrNull { it.name == intent.getStringExtra(OPEN) } ?: return
        if (goal == Goal.Ask) question.value = intent.getStringExtra(QUESTION)?.let(::Asked)
        asked.value = Asked(goal)
        intent.removeExtra(OPEN)
    }

    /** Only somebody who takes part or runs the app, and wants it, has work in the background. */
    fun schedule(context: Context, core: AppCore) {
        val work = WorkManager.getInstance(context)
        val friends = core.social?.let { it.signedIn && it.notifies && it.state.value?.me != null } == true
        val wanted = friends || core.admin?.let { it.allowed && it.notifies } == true
        if (!wanted) {
            work.cancelUniqueWork(WORK)
            return
        }
        val request = PeriodicWorkRequestBuilder<NewsWorker>(15, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).setRequiresBatteryNotLow(true).build()).build()
        work.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    /** Shows what this device did not tell yet. */
    fun tell(context: Context, core: AppCore) {
        val t = core.texts()
        core.social?.takeIf { it.notifies }?.freshNews()?.takeIf { it.isNotEmpty() }?.let { show(context, Goal.Friends, CHANNEL, t[T.ChannelNews], it, it.size) }
        val admin = core.admin ?: return
        // As long as nobody looked this gives nothing, so the notification that is there already just stays.
        admin.alert()?.let { show(context, Goal.Desk, DESK_CHANNEL, t[T.ChannelAdmin], listOf(t.title(it)) + t.lines(it), it.total) }
        if (admin.waiting()?.nothing == true) clear(context, Goal.Desk)
    }

    /** Takes the notification away, because somebody looks at what it is about. */
    fun clear(context: Context, goal: Goal) = NotificationManagerCompat.from(context).cancel(FIRST + goal.ordinal)

    private fun show(context: Context, goal: Goal, channel: String, name: String, lines: List<String>, count: Int) {
        val manager = NotificationManagerCompat.from(context)
        manager.createNotificationChannel(NotificationChannelCompat.Builder(channel, NotificationManager.IMPORTANCE_DEFAULT).setName(name).build())
        if (!manager.areNotificationsEnabled()) return
        val open = PendingIntent.getActivity(
            context, FIRST + goal.ordinal, open(context, goal), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(lines.first())
            .setStyle(NotificationCompat.InboxStyle().also { style -> lines.drop(1).take(5).forEach(style::addLine) })
            .setContentText(lines.getOrNull(1))
            .setNumber(count)
            .setContentIntent(open)
            .setAutoCancel(true)
            // The lock screen shows that there is news, not from whom.
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .build()
        try {
            manager.notify(FIRST + goal.ordinal, notification)
        } catch (_: SecurityException) {
            // Permission was withdrawn between the check and the call.
        }
    }
}

class NewsWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val core = applicationContext.cadans.core.await()
        core.social?.keepUp()
        News.tell(applicationContext, core)
        return Result.success()
    }
}
