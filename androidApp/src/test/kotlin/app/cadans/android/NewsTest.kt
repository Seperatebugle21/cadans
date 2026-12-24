package app.cadans.android

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import androidx.core.app.NotificationCompat
import app.cadans.android.platform.News
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What somebody sees on the phone when friends did something, or when something waits for who runs the app. */
@RunWith(RobolectricTestRunner::class)
class NewsTest {
    private fun app(admin: Boolean = false) = Harness(social = true, admin = admin).apply { fill() }

    private val Harness.phone get() = context.getSystemService(NotificationManager::class.java)
    private val Harness.shown: List<Notification> get() = shadowOf(phone).allNotifications

    private fun Harness.allowed() = apply {
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        core.social!!.notifies = true
    }

    @After
    fun forget() {
        News.asked.value = null
    }

    @Test
    fun severalNewsBecomeOneNotificationThatOpensThem() {
        val app = app().allowed()
        News.tell(app.context, app.core)
        val shown = app.shown.single()
        val lines = shown.extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES).orEmpty()
        assertTrue(lines.isNotEmpty())
        val all = listOf(shown.extras.getString(Notification.EXTRA_TITLE)) + lines.map { "$it" }
        assertEquals(all.distinct(), all, "The same sentence only stands there once")
        assertNotEquals(NotificationCompat.VISIBILITY_PUBLIC, shown.visibility, "A locked phone does not say from whom")
        app.phone.cancelAll()
        News.tell(app.context, app.core)
        assertTrue(app.shown.isEmpty(), "Everything is told once")

        val opened = shadowOf(shown.contentIntent).savedIntent
        News.take(opened)
        assertEquals(News.Goal.Friends, News.asked.value?.what)
        News.asked.value = null
        News.take(opened)
        assertNull(News.asked.value, "Coming back to the app later does not open the news again")
    }

    @Test
    fun withoutPermissionNothingAppears() {
        val app = app().allowed()
        shadowOf(app.phone).setNotificationsEnabled(false)
        News.tell(app.context, app.core)
        assertTrue(app.shown.isEmpty())
        News.take(Intent())
        assertNull(News.asked.value)
    }

    @Test
    fun whatWaitsForAnAdminIsOneNotificationUntilSomebodyLooks() {
        val app = app(admin = true).allowed()
        val admin = app.core.admin!!
        app.core.social!!.notifies = false
        admin.notifies = true
        News.tell(app.context, app.core)
        val first = app.shown.single()
        assertEquals(app.core.texts().title(admin.waiting()!!), first.extras.getString(Notification.EXTRA_TITLE))
        app.phone.cancelAll()
        app.now.time += 2 * HOUR
        News.tell(app.context, app.core)
        assertTrue(app.shown.isEmpty(), "Two hours later the first one still counts")
        app.now.time += 16 * HOUR
        News.tell(app.context, app.core)
        assertEquals(1, app.shown.size, "Nobody looked for a long time")
        News.take(shadowOf(app.shown.single().contentIntent).savedIntent)
        assertEquals(News.Goal.Desk, News.asked.value?.what)
        app.phone.cancelAll()
        admin.looked()
        app.now.time += 24 * HOUR
        News.tell(app.context, app.core)
        assertTrue(app.shown.isEmpty(), "Who looked is not reminded of the same things")
    }

    private companion object {
        const val HOUR = 3_600_000L
    }
}
