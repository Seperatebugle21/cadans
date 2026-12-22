package app.cadans.android

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import androidx.core.app.NotificationCompat
import app.cadans.android.platform.News
import app.cadans.social.Notice
import app.cadans.social.NoticeKind
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** What somebody sees on the phone when friends did something. */
@RunWith(RobolectricTestRunner::class)
class NewsTest {
    private val app = Harness()
    private val phone = app.context.getSystemService(NotificationManager::class.java)

    private fun notice(id: Long, name: String) = Notice(id, NoticeKind.FriendAsk, name, at = "2026-12-09T10:00:00Z")

    @After
    fun forget() {
        News.asked.value = false
    }

    @Test
    fun severalNewsBecomeOneNotificationThatOpensThem() {
        shadowOf(app.context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        News.show(app.context, app.core, listOf(notice(1, "Bram"), notice(3, "Cleo"), notice(2, "Bram")))
        val shown = shadowOf(phone).allNotifications.single()
        assertTrue("Cleo" in shown.extras.getString(Notification.EXTRA_TITLE).orEmpty())
        val lines = shown.extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES).orEmpty()
        assertEquals(1, lines.size, "The same sentence only stands there once")
        assertTrue("Bram" in lines.single())
        assertNotEquals(NotificationCompat.VISIBILITY_PUBLIC, shown.visibility, "A locked phone does not say from whom")

        val opened = shadowOf(shown.contentIntent).savedIntent
        News.take(opened)
        assertTrue(News.asked.value)
        News.asked.value = false
        News.take(opened)
        assertFalse(News.asked.value, "Coming back to the app later does not open the news again")
    }

    @Test
    fun withoutNewsOrPermissionNothingAppears() {
        News.show(app.context, app.core, emptyList())
        shadowOf(phone).setNotificationsEnabled(false)
        News.show(app.context, app.core, listOf(notice(1, "Bram")))
        assertTrue(shadowOf(phone).allNotifications.isEmpty())
        News.take(Intent())
        assertFalse(News.asked.value)
    }
}
