package app.cadans.android

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.cadans.android.platform.Stops
import app.cadans.android.ui.Route
import app.cadans.app.Trouble
import app.cadans.text.T
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpStatusCode
import org.junit.Test
import org.robolectric.Shadows.shadowOf
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What happens when something goes wrong, and when there is a newer version. */
class TroubleFlowTest : AppTest() {
    private fun gone(text: String) = ui.waitUntil(5000) { ui.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty() }
    private val fault = Trouble.of(IllegalStateException("Anna slept badly"), "Night", "Cadans 0.2.0 (400), Test phone", stopped = true)

    @Test
    fun aBrokenPageSaysSoAndTheRestGoesOn() {
        val app = Harness().apply { fill() }
        val t = app.core.texts()
        app.database.shelf = "sleep_night"
        app.show(Route.Sleep)
        see(t[T.BrokenTitle])
        shoot("broken")
        tap(t[T.BrokenTell])
        see(t[T.TroubleTitle])
        shoot("broken-tell")
        tap(t[T.TroubleLook])
        val sent = ui.onNode(hasText("[broke] IllegalStateException\nPage: Sleep", substring = true))
        sent.assertExists()
        ui.onNode(hasText("slept badly", substring = true)).assertDoesNotExist()
        shoot("broken-look")
        tap(t[T.TroubleNot])
        gone(t[T.TroubleTitle])
        // Other pages do not notice, and this one works again when the cause is gone.
        app.database.shelf = null
        tap(t[T.Retry])
        gone(t[T.BrokenTitle])
        see(t[T.LastNight])
    }

    @Test
    fun otherPagesWorkWhileOneIsBroken() {
        val app = Harness().apply { fill() }
        val t = app.core.texts()
        app.database.shelf = "food_log"
        app.show(Route.Food())
        see(t[T.BrokenTitle])
        tapIcon(t[T.TabHealth])
        see(t[T.Activities])
        gone(t[T.BrokenTitle])
    }

    @Test
    fun asksOnceWhenTheAppStopped() {
        val app = Harness().apply { fill() }
        val t = app.core.texts()
        app.core.troubles.put(fault.toJson())
        app.show()
        see(t[T.StoppedTitle])
        // Nobody is signed in, so there is nobody to send it to directly.
        ui.onNodeWithText(t[T.TroubleShare]).assertExists()
        shoot("stopped")
        tap(t[T.TroubleNot])
        gone(t[T.StoppedTitle])
        assertNull(app.core.troubles.waiting)
        app.core.troubles.put(fault.toJson())
        assertNull(app.core.troubles.waiting, "the same fault in the same version")
    }

    @Test
    fun sendsAfterAYes() {
        val bodies = mutableListOf<String>()
        val engine = MockEngine { request ->
            if (request.url.encodedPath.endsWith("send_feedback")) bodies += request.body.toByteArray().decodeToString()
            respond("null")
        }
        val app = Harness(social = true, engine = engine).apply { fill() }
        val t = app.core.texts()
        app.core.troubles.put(fault.toJson())
        app.show()
        see(t[T.StoppedTitle])
        assertEquals(emptyList(), bodies, "nothing goes before the yes")
        shoot("stopped-send")
        tap(t[T.Send])
        see(t[T.TroubleSent])
        shoot("stopped-sent")
        assertTrue(bodies.single().contains("[stopped] IllegalStateException"), bodies.single())
        assertFalse(bodies.single().contains("slept badly"))
        assertNull(app.core.troubles.waiting)
    }

    @Test
    fun theAppWritesDownWhereItStopped() {
        val app = Harness()
        val before = Thread.getDefaultUncaughtExceptionHandler()
        val passed = mutableListOf<Throwable>()
        try {
            Thread.setDefaultUncaughtExceptionHandler { _, error -> passed += error }
            Stops.watch(app.context)
            Stops.place = "Night"
            val error = IllegalStateException("Anna slept badly")
            checkNotNull(Thread.getDefaultUncaughtExceptionHandler()).uncaughtException(Thread.currentThread(), error)
            assertEquals(listOf<Throwable>(error), passed, "Android hears about it too")
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(before)
            Stops.place = null
        }
        val file = assertNotNull(Stops.take(app.context))
        assertFalse(file.contains("slept badly"))
        app.core.troubles.put(file)
        val trouble = assertNotNull(app.core.troubles.waiting)
        assertEquals("IllegalStateException", trouble.what)
        assertEquals("Night", trouble.place)
        assertTrue(trouble.lines.any { it.contains("TroubleFlowTest") }, "${trouble.lines}")
        assertNull(Stops.take(app.context), "only once")
    }

    @Test
    fun todayAndSettingsTellAboutANewerVersion() {
        val app = Harness(build = 400).apply { fill() }
        val t = app.core.texts()
        app.core.store.putSetting("release", """{"version":"0.3.0","build":420,"page":"https://example.com/cadans","news":{"en":["A page that did not exist before."]}}""")
        app.show()
        see(t.with(T.UpdateReady, "0.3.0"))
        shoot("update-today")
        tap(t[T.UpdateDownload])
        assertEquals("https://example.com/cadans", shadowOf(app.context).nextStartedActivity?.dataString)
        tap(t[T.UpdateNews])
        see("A page that did not exist before.")
        shoot("update-page")
        ui.onNodeWithText(t[T.UpdateLooks]).performScrollTo().performClick()
        assertFalse(app.core.updates.looks)
    }

    @Test
    fun settingsShowTheNewerVersion() {
        val app = Harness(build = 400).apply { fill() }
        val t = app.core.texts()
        app.core.store.putSetting("release", """{"version":"0.3.0","build":420,"page":"https://example.com/cadans"}""")
        app.show(Route.Settings)
        see(t.with(T.UpdateReady, "0.3.0"))
        shoot("update-settings")
        reach(hasText(t[T.Updates]))
        ui.onAllNodesWithText(t[T.Updates]).onFirst().performClick()
        see(t[T.UpdateReadyBody])
    }

    @Test
    fun withoutANewerVersionThePageSaysSo() {
        val app = Harness("nl").apply { fill() }
        val t = app.core.texts()
        app.show(Route.Updates)
        see(t[T.UpdateNewest])
        tap(t[T.UpdateLook])
        ui.waitForIdle()
        ui.onNodeWithText(t[T.UpdateNewest]).assertIsDisplayed()
        shoot("update-newest")
    }

    @Test
    fun aPageThatCouldNotLookDoesNotSayThatThisIsTheNewest() {
        var file: String? = null
        val app = Harness("nl", build = 400, engine = MockEngine { file?.let { respond(it) } ?: respondError(HttpStatusCode.NotFound) }).apply { fill() }
        val t = app.core.texts()
        app.show(Route.Updates)
        see(t.with(T.VersionLabel, app.core.app.version))
        ui.onNodeWithText(t[T.UpdateNewest]).assertDoesNotExist()
        tap(t[T.UpdateLook])
        see(t[T.UpdateFailed])
        ui.onNodeWithText(t[T.UpdateNewest]).assertDoesNotExist()
        shoot("update-failed")
        file = """{"version":"${app.core.app.version}","build":400,"page":"https://example.com/cadans"}"""
        tap(t[T.UpdateLook])
        see(t[T.UpdateNewest])
        gone(t[T.UpdateFailed])
    }

    @Test
    fun tellsOnceWhatIsNew() {
        val app = Harness("nl").apply { fill() }
        val t = app.core.texts()
        app.core.store.putSetting("release-seen", "0.1.0")
        app.show()
        see(t.with(T.UpdateNewsIn, app.core.app.version))
        shoot("update-news")
        tap(t[T.Close])
        gone(t.with(T.UpdateNewsIn, app.core.app.version))
        assertNull(app.core.updates.news())
    }
}
