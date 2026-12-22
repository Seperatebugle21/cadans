package app.cadans.android

import android.content.Intent
import androidx.compose.ui.test.onAllNodesWithText
import androidx.core.net.toUri
import app.cadans.android.platform.SignInReturn
import app.cadans.android.ui.Route
import app.cadans.text.T
import com.sun.net.httpserver.HttpServer
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.robolectric.Shadows.shadowOf
import java.net.InetSocketAddress
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The way to the browser and back. What the server does with it is tested against a real one. */
class SignInTest : AppTest() {
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)

    @Before
    fun start() {
        val settings = """{"external":{"google":true,"azure":true,"facebook":false,"email":true,"something_new":true}}""".toByteArray()
        server.createContext("/auth/v1/settings") { call ->
            call.sendResponseHeaders(200, settings.size.toLong())
            call.responseBody.use { it.write(settings) }
        }
        server.start()
    }

    @After
    fun stop() = server.stop(0)

    @Test
    fun aBrowserOpensForAnotherCompanyAndComesBack() {
        val app = Harness(server = "http://127.0.0.1:${server.address.port}").apply { fill() }
        val t = app.core.texts()
        app.show(Route.Account)
        val google = t.with(T.ContinueWith, "Google")
        ui.waitUntil(5_000) { ui.onAllNodesWithText(google).fetchSemanticsNodes().isNotEmpty() }
        see(t.with(T.ContinueWith, "Microsoft"))
        assertEquals(0, ui.onAllNodesWithText(t.with(T.ContinueWith, "Facebook")).fetchSemanticsNodes().size, "The server has not switched this on")
        shoot("sign-in")
        tap(google)
        var opened: Intent? = null
        ui.waitUntil(5_000) { shadowOf(app.context).nextStartedActivity?.let { opened = it } != null || opened != null }
        val page = checkNotNull(opened?.data)
        assertEquals("/auth/v1/authorize", page.path)
        assertEquals(listOf("google", "cadans://login", "s256"), listOf("provider", "redirect_to", "code_challenge_method").map(page::getQueryParameter))

        val back = Intent(Intent.ACTION_VIEW, "cadans://login?error=access_denied".toUri())
        SignInReturn.take(back)
        assertNull(back.data, "A code works once")
        ui.waitUntil(5_000) { SignInReturn.address.value == null }
        see(google)
        SignInReturn.take(Intent(Intent.ACTION_VIEW, "https://example.com/login".toUri()))
        assertNull(SignInReturn.address.value)
    }
}
