package app.cadans.android

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.cadans.android.ui.Route
import app.cadans.sync.CloudProblem
import app.cadans.text.T
import com.sun.net.httpserver.HttpServer
import org.junit.After
import org.junit.Test
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A phone of somebody who has data on the server. That is a stand-in here; CloudLiveTest does the same with a real one. */
class AccountFlowTest : AppTest() {
    private val asked = CopyOnWriteArrayList<String>()
    private var kept = true

    /** Somebody typed the right code. */
    private var opened = false
    private val session = """{"access_token":"t","refresh_token":"r","expires_in":3600,"user":{"id":"me","email":"anna@example.com"}}"""
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        createContext("/") { call ->
            val path = call.requestURI.path.substringAfter("/v1/")
            val body = call.requestBody.readBytes().decodeToString()
            asked += path
            val (status, answer) = when (path) {
                "settings" -> 200 to """{"external":{"email":true}}"""
                "token" -> 200 to session
                "otp" -> 200 to "{}"
                "verify" -> if ("\"$CODE\"" in body) 200 to session.also { opened = true } else 403 to """{"code":403,"error_code":"otp_expired","msg":"Token has expired or is invalid"}"""
                "key_envelope" -> 200 to """[{"salt":"x","rounds":1,"wrapped":"x"}]"""
                "device", "rpc/pull_items", "rpc/push_items" -> 200 to "[]"
                "rpc/key_kept" -> 200 to "$kept"
                "rpc/key_open" -> 200 to if (opened) """{"key":"${"A".repeat(43)}=","code":"AAAA-BBBB-CCCC"}""" else "null"
                "rpc/key_forget" -> 204 to "".also { kept = false }
                "rpc/key_keep" -> 204 to "".also { kept = true }
                "rpc/register_device" -> 204 to ""
                else -> 404 to "{}"
            }
            call.responseHeaders.add("Content-Type", "application/json")
            call.sendResponseHeaders(status, if (answer.isEmpty()) -1 else answer.length.toLong())
            call.responseBody.use { it.write(answer.toByteArray()) }
        }
        start()
    }

    @After
    fun stop() = server.stop(0)

    private fun app(language: String = "nl", social: Boolean = false) = Harness(language, server = "http://127.0.0.1:${server.address.port}", social = social).apply { fill() }

    private fun waitFor(text: String) = ui.waitUntil(5000) { ui.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun aNewPhoneAsksForTheCodeFromTheMail() {
        val app = app()
        val t = app.core.texts()
        app.show(Route.Account)
        type(t[T.Email], "anna@example.com")
        type(t[T.Password], "a-long-password")
        tap(t[T.SignIn])
        waitFor(t[T.EnterMailTitle])
        waitFor("anna@example.com")
        assertEquals(1, asked.count { it == "otp" })
        ui.onNodeWithText(t[T.UseRecoveryCode]).assertIsDisplayed()
        shoot("account-mail-code")

        type(t[T.EmailCode], "111")
        tap(t[T.Continue])
        waitFor(t.of(CloudProblem.WrongCode))
        type(t[T.EmailCode], CODE)
        tap(t[T.Continue])
        waitFor(t[T.CodeByMailOn])
        assertEquals(true, app.core.account?.codeByMail)
        assertTrue("rpc/pull_items" in asked && "rpc/push_items" in asked, "What is on the server comes along, without a tap")
        shoot("account-signed-in")

        // Without it the recovery code has to be written down, so the app shows that at once.
        ui.onNode(isToggleable() and hasText(t[T.CodeByMail])).assertIsOn().performClick()
        waitFor("AAAA-BBBB-CCCC")
        ui.onNode(isToggleable() and hasText(t[T.CodeByMail])).assertIsOff()
        waitFor(t[T.CodeByMailOff])
        assertFalse(kept)
    }

    @Test
    fun theRecoveryCodeStillHasItsPlace() {
        val app = app("en")
        val t = app.core.texts()
        app.show(Route.Account)
        type(t[T.Email], "anna@example.com")
        type(t[T.Password], "a-long-password")
        tap(t[T.SignIn])
        waitFor(t[T.EnterMailTitle])
        tap(t[T.UseRecoveryCode])
        waitFor(t[T.EnterCodeTitle])
    }

    /** Somebody from before this existed: the phone has the key, and the server does not. */
    @Test
    fun whoHadARecoveryCodeIsAskedOnce() {
        kept = false
        val app = app(social = true)
        val t = app.core.texts()
        app.secrets.write("data_key", "${"A".repeat(43)}=")
        app.show(Route.Today)
        waitFor(t[T.CodeByMailAsk])
        shoot("account-question")
        tap(t[T.CodeByMailYes])
        ui.waitUntil(5000) { kept }
        assertTrue(ui.onAllNodesWithText(t[T.CodeByMailAsk]).fetchSemanticsNodes().isEmpty())
        assertEquals(true, app.core.account?.codeByMail)
    }

    private companion object {
        const val CODE = "12345678"
    }
}
