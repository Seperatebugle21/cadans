package app.cadans.android

import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import app.cadans.android.platform.News
import app.cadans.android.ui.Route
import app.cadans.model.Muscle
import app.cadans.text.T
import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.sun.net.httpserver.HttpServer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.After
import org.junit.Test
import java.io.File
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList
import javax.imageio.ImageIO
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A routine that goes to a friend, and the code with which two people become friends. */
class SendRoutineTest : AppTest() {
    private val asked = CopyOnWriteArrayList<Pair<String, String>>()
    private var state: JsonObject = Json.parseToJsonElement(checkNotNull(TestApp::class.java.getResource("/social.json")).readText()).jsonObject
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        createContext("/rest/v1/rpc/") { call ->
            val name = call.requestURI.path.substringAfterLast('/')
            asked += name to call.requestBody.readBytes().decodeToString()
            val answer = when (name) {
                "social_state" -> state.toString()
                "news_mark" -> "\"${state.hashCode()}\""
                "friend_code" -> "\"ABCDE23456\""
                "products_since", "media_left" -> "[]"
                else -> ""
            }.toByteArray()
            call.responseHeaders.add("Content-Type", "application/json")
            call.sendResponseHeaders(if (answer.isEmpty()) 204 else 200, if (answer.isEmpty()) -1 else answer.size.toLong())
            call.responseBody.use { it.write(answer) }
        }
        start()
    }

    @After
    fun stop() {
        server.stop(0)
        News.asked.value = null
    }

    private fun app(level: Int = 8): Harness {
        change("level", JsonPrimitive(level))
        return Harness("nl", social = true, server = "http://127.0.0.1:${server.address.port}").apply { fill() }
    }

    private fun change(key: String, value: JsonElement) {
        state = JsonObject(state + (key to value))
    }

    private fun waitFor(text: String) = ui.waitUntil(5000) { ui.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }

    private fun sent(name: String): JsonObject {
        ui.waitUntil(5000) { asked.any { it.first == name } }
        return Json.parseToJsonElement(asked.last { it.first == name }.second).jsonObject
    }

    @Test
    fun aRoutineIsSentToAFriend() {
        val app = app()
        val t = app.core.texts()
        val routine = app.core.training.routines().first()
        app.show(Route.Training)
        reach(hasText(t[T.Routines]))
        // The button may not lie below the bar.
        reach(hasContentDescription("${t[T.More]}: ${routine.name}"))
        ui.onNodeWithContentDescription("${t[T.More]}: ${routine.name}").performClick()
        shoot("routine-menu")
        tap(t[T.RoutineSend])
        waitFor(t[T.RoutineSendBody])
        val friend = app.core.social!!.state.value!!.accepted.first()
        reach(hasText(t[T.Send]))
        ui.onNodeWithText(t[T.Send]).assertIsNotEnabled()
        ui.onNode(hasText(friend.name) and isToggleable()).performScrollTo().performClick()
        shoot("routine-send")
        reach(hasText(t[T.Send]))
        // It waits until the list of friends was read again.
        ui.waitUntil(5000) { ui.onAllNodes(hasText(t[T.Send]) and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        tap(t[T.Send])
        waitFor(t.with(T.RoutineSent, friend.name))
        shoot("routine-sent")
        val body = sent("routine_send")
        assertEquals(listOf(friend.id), body.getValue("people").jsonArray.map { it.jsonPrimitive.content })
        val letter = body.getValue("body").jsonObject
        assertEquals(setOf("name", "exercises"), letter.keys - "own", "No days")
        assertEquals(routine.exercises.map { it.name }, letter.getValue("exercises").jsonArray.map { it.jsonObject.getValue("name").jsonPrimitive.content })
        tap(t[T.Done])
        waitFor(t[T.Routines])
    }

    @Test
    fun anOlderServerDoesNotOfferIt() {
        val app = app(level = 7)
        val t = app.core.texts()
        app.show(Route.SendRoutine(app.core.training.routines().first().id))
        waitFor(t[T.RoutineSendLater])
        assertTrue(ui.onAllNodesWithText(t[T.Send]).fetchSemanticsNodes().isEmpty())
    }

    /** What Hanne sends: something from the library in the app and something that she made. */
    private fun arrive() = change(
        "routines",
        Json.parseToJsonElement(
            """[{"id": 5, "person": "h", "name": "Hanne", "at": "2026-12-09T10:00:00Z", "body": {"name": "Borst thuis",
                "exercises": [{"id": "a", "exerciseId": "pushups", "name": "Something else", "sets": 4}, {"id": "b", "exerciseId": "own:1", "name": "Muurduw", "sets": 3}],
                "own": [{"id": "own:1", "name": "Muurduw", "pattern": "Isolation", "level": "Beginner", "equipment": null, "primary": ["Chest"], "secondary": [], "compound": false, "category": "strength", "custom": true}]}}]""",
        ),
    )

    @Test
    fun aRoutineFromAFriendIsTakenOverWithOneTap() {
        val app = app()
        val t = app.core.texts()
        arrive()
        app.show(Route.Friends)
        waitFor("Borst thuis")
        see(t.with(T.RoutineFrom, "Hanne"))
        shoot("routine-waits")
        tap("Borst thuis")
        see("Muurduw")
        shoot("routine-look")
        tap(checkNotNull(app.core.training.exercise("pushups")).name)
        see(t[T.Technique])
        tapIcon(t[T.Back])
        assertNull(app.core.training.routines().firstOrNull { it.name == "Borst thuis" }, "A look changes nothing")
        reach(hasText(t[T.RoutineTake]))
        tap(t[T.RoutineTake])
        waitFor(t[T.RoutineTaken])
        shoot("routine-taken")
        assertEquals(5, sent("routine_close").getValue("ids").jsonArray.single().jsonPrimitive.int)
        val mine = assertNotNull(app.core.training.routines().firstOrNull { it.name == "Borst thuis" })
        assertEquals(listOf(Muscle.Chest), app.core.training.exercise(mine.exercises.last().exerciseId)?.primary)
        tap(t[T.ChooseDays])
        see(t[T.RoutineWhen])
    }

    @Test
    fun aRoutineCanBeRefused() {
        val app = app()
        val t = app.core.texts()
        arrive()
        app.show(Route.News)
        waitFor("Borst thuis")
        shoot("news-routine")
        tap(t.with(T.RoutineSentYou, "Hanne", "Borst thuis"))
        reach(hasText(t[T.RoutineNoThanks]))
        tap(t[T.RoutineNoThanks])
        sent("routine_close")
        ui.waitUntil(5000) { ui.onAllNodesWithText("Borst thuis", substring = true).fetchSemanticsNodes().isEmpty() }
        assertNull(app.core.training.routines().firstOrNull { it.name == "Borst thuis" })
    }

    @Test
    fun aCodeIsShownScannedAndRunsOut() {
        val app = app()
        val t = app.core.texts()
        app.show(Route.AddFriend())
        waitFor(t[T.FriendMakeCode])
        shoot("friend-add")
        tap(t[T.FriendMakeCode])
        waitFor("ABCDE-23456")
        ui.onNodeWithContentDescription(t[T.FriendCodePicture]).assertExists()
        shoot("friend-code")
        val picture = ImageIO.read(File("build/screens/friend-code.png").takeIf { it.exists() } ?: return)
        val pixels = picture.getRGB(0, 0, picture.width, picture.height, null, 0, picture.width)
        val read = QRCodeReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(picture.width, picture.height, pixels))))
        assertEquals("cadans://friend?code=ABCDE-23456", read.text, "Another phone can read what stands on the screen")

        // Somebody scans it. The page asks for that by itself.
        change("friends", buildJsonArray { state.getValue("friends").jsonArray.forEach(::add); add(buildJsonObject { put("id", "n"); put("name", "Nora"); put("state", "asks") }) })
        app.now.time += 4000
        ui.waitUntil(5000) {
            ui.mainClock.advanceTimeBy(1000)
            ui.onAllNodesWithText("Nora").fetchSemanticsNodes().isNotEmpty()
        }
        shoot("friend-asks")
        app.now.time += 300_000
        ui.waitUntil(5000) {
            ui.mainClock.advanceTimeBy(1000)
            ui.onAllNodesWithText(t[T.FriendCodeOver]).fetchSemanticsNodes().isNotEmpty()
        }
        shoot("friend-code-over")
        tap(t[T.FriendCodeNew])
        waitFor("ABCDE-23456")
    }

    @Test
    fun aCodeIsTypedPastedOrComesFromALink() {
        val app = app()
        val t = app.core.texts()
        News.take(Intent(Intent.ACTION_VIEW, Uri.parse("cadans://friend?code=bcdef34567")))
        assertEquals(News.Goal.Code to "BCDEF-34567", News.asked.value?.what to News.code)
        app.show(Route.Today)
        waitFor(t[T.FriendHaveCode])
        reach(hasText(t[T.FriendAsk]))
        see("BCDEF-34567")
        ui.onNodeWithText(t[T.FriendAsk]).assertIsEnabled()
        shoot("friend-link")
        type(t[T.FriendCode], "ABCDE")
        ui.onNodeWithText(t[T.FriendAsk]).assertIsNotEnabled()
        // Letter by letter, and as a whole.
        type(t[T.FriendCode], "")
        "Mijn code voor Cadans: BCDEF-34567".forEach { ui.onNode(hasSetTextAction() and hasText(t[T.FriendCode])).performTextInput("$it") }
        see("BCDEF-34567")
        type(t[T.FriendCode], t.with(T.FriendCodeText, "ABCDE-23456"))
        tap(t[T.FriendAsk])
        assertEquals("ABCDE-23456", sent("friend_ask").getValue("code").jsonPrimitive.content)
    }
}
