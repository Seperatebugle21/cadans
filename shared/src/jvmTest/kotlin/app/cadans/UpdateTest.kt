package app.cadans

import app.cadans.app.AppCore
import app.cadans.app.Platform
import app.cadans.app.ThisApp
import app.cadans.app.UpdateAnswer
import app.cadans.app.UpdateBook
import app.cadans.sync.CloudConfig
import app.cadans.text.Texts
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UpdateTest {
    private val asked = mutableListOf<String>()
    private var answer: String? = release(build = 420)
    private val engine = MockEngine { request ->
        asked += request.url.toString()
        assertNull(request.headers["Authorization"])
        answer?.let { respond(it) } ?: respondError(HttpStatusCode.NotFound)
    }
    private val now = TestNow()

    private fun release(build: Int, page: String = "https://example.com/cadans") =
        """{"version":"0.3.0","build":$build,"page":"$page","files":{"ios":{}},"news":{"en":["A new page"],"nl":["Een nieuwe pagina"]},"own":{"test":{"en":["Only here"],"nl":["Alleen hier"]},"ios":{"en":["Only there"]}}}"""

    private class App(build: Int, platform: TestPlatform) : Platform by platform {
        override val app = ThisApp("0.2.0", build, "Test phone")
    }

    private fun open(build: Int = 400, platform: TestPlatform = TestPlatform(engine)) = AppCore(App(build, platform), now)

    @Test
    fun saysWhenThereIsANewerVersion() = runTest {
        val platform = TestPlatform(engine)
        val core = open(platform = platform)
        assertNull(core.updates.newer())
        val before = core.store.revision.value
        assertEquals(UpdateAnswer.Newer, core.updates.look())
        assertTrue(core.store.revision.value > before, "Today shows it at once")
        val version = assertNotNull(core.updates.newer())
        assertEquals("0.3.0", version.name)
        assertEquals("https://example.com/cadans", version.page)
        assertEquals(listOf("A new page", "Only here"), version.news)
        platform.lang = "nl"
        assertEquals(listOf("Een nieuwe pagina", "Alleen hier"), core.updates.newer()?.news)
        platform.lang = "de"
        assertEquals(listOf("A new page", "Only here"), core.updates.newer()?.news)
        assertEquals(listOf(UpdateBook.ADDRESS), asked)
        // The same phone with the new version on it.
        assertNull(open(420, platform).updates.newer())
    }

    @Test
    fun looksTwiceADayAtMostAndNotWhenItIsOff() = runTest {
        val core = open()
        repeat(3) { core.updates.keepUp() }
        assertEquals(1, asked.size)
        now.time += 13 * 3_600_000L
        core.updates.keepUp()
        assertEquals(2, asked.size)
        now.time += 13 * 3_600_000L
        core.updates.looks = false
        core.updates.keepUp()
        assertEquals(2, asked.size)
    }

    @Test
    fun staysQuietAboutWhatItCannotUse() = runTest {
        val core = open()
        for (bad in listOf(null, "<html>", "{}", release(420, page = "javascript:alert(1)"))) {
            answer = bad
            assertEquals(UpdateAnswer.Failed, core.updates.look(), "$bad")
            assertNull(core.updates.newer())
            assertFalse(core.updates.looked, "nobody knows whether this is the newest")
        }
        answer = release(build = 400)
        assertEquals(UpdateAnswer.Newest, core.updates.look())
        assertTrue(core.updates.looked)
        // A version from a desk does not ask.
        asked.clear()
        assertEquals(UpdateAnswer.Newest, open(build = 1).updates.look())
        assertEquals(emptyList(), asked)
    }

    @Test
    fun tellsWhatIsNewOnceAfterAnUpdate() {
        val core = open()
        assertNull(core.updates.news(), "not to somebody who opens the app for the first time")
        // What an older version left behind.
        core.store.putSetting("release-seen", "0.1.0")
        val news = assertNotNull(core.updates.news())
        assertEquals("0.2.0", news.name)
        assertEquals(news, core.updates.news(), "until it is seen")
        core.updates.seen()
        assertNull(core.updates.news())
    }

    @Test
    fun everyLanguageHasTheNewsOfThisVersion() {
        val version = File("../gradle.properties").readLines().first { it.startsWith("CADANS_VERSION=") }.substringAfter('=')
        assertEquals(version, File("../i18n/news.psv").readLines().first { it.isNotBlank() && !it.startsWith("#") }.substringBefore(" | "))
        assertTrue(File("../iosApp/project.yml").readText().contains("MARKETING_VERSION: \"$version\""), "the iPhone has the same version")
        val lists = Texts.SUPPORTED.map { Texts(it, now).news(version, "ios") }
        assertTrue(lists.all { it.isNotEmpty() })
        assertEquals(lists.size, lists.distinct().size)
        assertEquals(emptyList(), Texts("en", now).news("9.9", "ios"))
        // What is only new on one phone is not told on the other.
        assertTrue(Texts("en", now).news("0.2.0", "ios").any { "Siri" in it })
        assertTrue(Texts("en", now).news("0.2.0", "android").let { news -> news.isNotEmpty() && news.none { "Siri" in it } })
    }

    @Test
    fun asksOnceAboutAFaultAndKeepsItUntilThen() = runTest {
        val core = open()
        assertNull(core.troubles.waiting)
        val trouble = core.troubles.broke(IllegalStateException("secret"), "Today").copy(stopped = true)
        assertEquals("Cadans 0.2.0 (400), Test phone", trouble.about)
        core.troubles.put(trouble.toJson())
        assertEquals(trouble, core.troubles.waiting)
        assertFalse(core.troubles.canSend)
        core.troubles.settle(trouble)
        assertNull(core.troubles.waiting)
        core.troubles.put(trouble.toJson())
        assertNull(core.troubles.waiting, "the same one is not asked about again")
        core.troubles.put(trouble.copy(what = "Another").toJson())
        assertNotNull(core.troubles.waiting)
    }

    @Test
    fun aFaultGoesToTheAdminAsFeedback() = runTest {
        val sent = mutableListOf<String>()
        val server = MockEngine { request ->
            sent += request.url.encodedPath + " " + request.body.toByteArray().decodeToString()
            respond("null")
        }
        val platform = TestPlatform(server, CloudConfig("http://localhost", "key"))
        platform.secrets.write("session", """{"access_token":"x","refresh_token":"x","user":{"id":"me","email":"anna@example.com"},"expiresAtMs":9999999999999}""")
        val core = open(platform = platform)
        assertTrue(core.troubles.canSend)
        val trouble = core.troubles.broke(IllegalStateException("I weigh 74 kilos"), "Activity")
        core.troubles.put(trouble.toJson())
        core.troubles.send(trouble)
        assertNull(core.troubles.waiting)
        val request = sent.single { "send_feedback" in it }
        assertTrue("[broke] IllegalStateException" in request && "\"kind\":\"problem\"" in request && "Cadans 0.2.0 (400), Test phone" in request, request)
        assertFalse("74" in request, request)
    }
}
