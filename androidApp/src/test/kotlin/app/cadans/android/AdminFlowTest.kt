package app.cadans.android

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import app.cadans.android.ui.Route
import app.cadans.app.AdminBook
import app.cadans.social.DecisionKind
import app.cadans.social.ServerProblem
import app.cadans.text.T
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The pages for who runs the app, with fixed answers in place of a server. What the server allows is tested against a real one. */
class AdminFlowTest : AppTest() {
    private val asked = CopyOnWriteArrayList<Pair<String, JsonObject>>()
    private val answers = Json.parseToJsonElement(checkNotNull(TestApp::class.java.getResource("/admin.json")).readText()).jsonObject
    private var level = AdminBook.NEWEST
    private val state get() = checkNotNull(TestApp::class.java.getResource("/social.json")).readText().asAdmin(level)
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        createContext("/rest/v1/rpc/") { call ->
            val name = call.requestURI.path.substringAfterLast('/')
            asked += name to Json.parseToJsonElement(call.requestBody.readBytes().decodeToString()).jsonObject
            val body = (if (name == "social_state") state else answers[name]?.toString().orEmpty()).encodeToByteArray()
            call.responseHeaders.add("Content-Type", "application/json")
            call.sendResponseHeaders(if (body.isEmpty()) 204 else 200, if (body.isEmpty()) -1 else body.size.toLong())
            call.responseBody.use { it.write(body) }
        }
        start()
    }

    @After
    fun stop() = server.stop(0)

    private fun app(language: String = "en", theme: String = "light") =
        Harness(language, theme, social = true, server = "http://127.0.0.1:${server.address.port}", admin = true).apply { fill() }

    private fun asked(name: String): JsonObject {
        ui.waitUntil(5000) { asked.any { it.first == name } }
        return asked.last { it.first == name }.second
    }

    private fun waitFor(text: String) = ui.waitUntil(5000) { ui.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun onlyAnAdminSeesTheSection() {
        val app = Harness(social = true).apply { fill() }
        val t = app.core.texts()
        app.show(Route.Settings)
        scrollTo(t[T.About])
        assertEquals(0, ui.onAllNodesWithText(t[T.Developer]).fetchSemanticsNodes().size)
        assertTrue(app.core.admin?.allowed == false)
    }

    @Test
    fun aReportedMessageGoesAway() {
        val app = app()
        val t = app.core.texts()
        app.show(Route.Settings)
        scrollTo(t[T.AdminServer])
        waitFor(t.with(T.AdminOpen, 3))
        shoot("admin-settings")
        tap(t[T.AdminReports])
        waitFor("You are far too weak for this")
        shoot("admin-reports")
        ui.onAllNodesWithText(t.choice(DecisionKind.Removal)).onFirst().performClick()
        val reason = hasText(t.reason(DecisionKind.Removal)) and hasSetTextAction()
        ui.onNode(reason).performTextReplacement("Short")
        ui.onAllNodesWithText(t.choice(DecisionKind.Removal)).onFirst().assertIsNotEnabled()
        ui.onNode(hasText("Short") and hasSetTextAction()).performTextReplacement("This is not how we talk here.")
        shoot("admin-decide")
        ui.onAllNodesWithText(t.choice(DecisionKind.Removal)).onFirst().performClick()
        assertEquals("""{"report":7,"kind":"removal","reason":"This is not how we talk here.","days":7}""", asked("moderate").toString())
    }

    @Test
    fun feedbackCanBeAnsweredAndClosed() {
        val app = app()
        val t = app.core.texts()
        app.show(Route.AdminFeedback)
        waitFor("Can the rest timer make a different sound?")
        ui.onNodeWithText(t[T.AdminMail]).assertIsDisplayed()
        // The cards come up one after the other, and the picture waits for that.
        ui.mainClock.advanceTimeBy(1500)
        shoot("admin-feedback")
        // What a phone sent by itself reads as a fault, and not as something that somebody wrote.
        reach(hasText(t[T.AdminStopped]))
        ui.onNodeWithText("IllegalStateException · Activity").assertIsDisplayed()
        shoot("admin-stopped")
        ui.onAllNodesWithText(t[T.Done]).onFirst().performClick()
        assertEquals("""{"feedback":21}""", asked("close_feedback").toString())
    }

    @Test
    fun somebodyWhoLostTheCodeGetsBackIn() {
        val app = app()
        val t = app.core.texts()
        app.show(Route.AdminLetIn)
        fun look(email: String) {
            ui.onNode(hasSetTextAction()).performTextReplacement(email)
            tap(t[T.Search])
        }
        look("nobody@example.com")
        waitFor(t[T.AdminLetInNobody])
        look("anna@example.com")
        waitFor(t[T.AdminLetInSelf])
        look("zoe@example.com")
        waitFor(t.with(T.AdminLetInFree, "zoe@example.com"))
        look("BRAM@example.com")
        waitFor(t[T.AdminLetInGo])
        tap(t[T.AdminLetInGo])
        see(t.with(T.AdminLetInMail, "Bram"))
        shoot("admin-let-in")
        assertTrue(asked.none { it.first == "admin_let_in" })
        ui.onAllNodesWithText(t[T.AdminLetInGo])[2].performClick()
        assertEquals("""{"person":"b"}""", asked("admin_let_in").toString())
        waitFor(t.with(T.AdminLetInDone, "Bram"))
    }

    @Test
    fun everybodyWithAnAccountAndTheServer() {
        val app = app()
        val t = app.core.texts()
        app.show(Route.AdminPeople)
        waitFor("Dries")
        shoot("admin-people")
        ui.onNode(hasSetTextAction()).performTextInput("dri")
        tap(t[T.Search])
        ui.waitUntil(5000) { asked.any { it.toString().contains("dri") } }
        tap("Dries")
        waitFor(t[T.AdminResume])
        shoot("admin-person")
        tap(t[T.AdminResume])
        assertEquals("""{"person":"d"}""", asked("admin_resume").toString())
    }

    @Test
    fun aProductIsCorrectedAndApprovedForEverybody() {
        val app = app()
        val t = app.core.texts()
        app.show(Route.AdminProducts)
        waitFor("Oma's koekjes")
        shoot("admin-products")
        ui.onAllNodesWithText(t[T.AdminRefuse])[1].performClick()
        assertEquals(listOf("6", "false", "null"), asked("admin_product").let { sent -> listOf("ask", "agrees", "name").map { sent.getValue(it).jsonPrimitive.content } })
        ui.waitUntil(5000) { ui.onAllNodes(hasText(t[T.Edit]) and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        ui.onAllNodesWithText(t[T.Edit]).onFirst().performClick()
        ui.onNode(hasText("Oma's koekjes") and hasSetTextAction()).performTextReplacement("Koekjes met chocolade")
        shoot("admin-product-edit")
        tap(t[T.Save])
        ui.waitUntil(5000) { asked.any { "Koekjes met chocolade" in it.second.toString() } }
        val sent = asked("admin_product")
        assertEquals(listOf("5", "true", "Koekjes met chocolade"), listOf("ask", "agrees", "name").map { sent.getValue(it).jsonPrimitive.content })
        assertTrue("Energy" in sent.getValue("per100").jsonObject)
    }

    @Test
    fun theNotificationLeadsToWhatWaits() {
        val app = app()
        val t = app.core.texts()
        assertEquals(7, app.core.admin?.waiting()?.total)
        assertNotNull(app.core.admin?.alert())
        app.show(Route.Developer)
        waitFor(t[T.AdminProducts])
        waitFor(t.with(T.AdminOpen, 3))
        shoot("developer")
        app.now.time += 7 * 3_600_000L
        app.core.admin?.looked()
        assertEquals(null, app.core.admin?.alert(), "Who looked does not need a notification")
    }

    @Test
    fun anOldServerIsNamed() {
        level = AdminBook.NEWEST - 1
        val app = app()
        val t = app.core.texts()
        runBlocking { app.core.social!!.refresh() }
        app.show(Route.Developer)
        waitFor(t.of(ServerProblem.Old))
        shoot("developer-old")
    }

    @Test
    fun theNumbersOfTheServer() {
        val app = app()
        app.show(Route.AdminServer)
        waitFor("128")
        shoot("admin-server")
    }

    @Test
    fun inGermanWithLargeLettersAtNight() {
        RuntimeEnvironment.setFontScale(1.6f)
        app("de", "dark").show(Route.AdminReports)
        waitFor("You are far too weak for this")
        // Everything comes in one after another.
        ui.mainClock.advanceTimeBy(1500)
        shoot("admin-reports-large")
    }
}
