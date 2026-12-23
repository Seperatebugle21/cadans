package app.cadans.android

import android.content.Intent
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import app.cadans.android.ui.Route
import app.cadans.app.WeekPart
import app.cadans.model.Meal
import app.cadans.model.Nutrient
import app.cadans.social.Nudge
import app.cadans.text.T
import com.sun.net.httpserver.HttpServer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Test
import org.robolectric.Shadows.shadowOf
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What people do for each other: a few words in a challenge, a week that friends may see, and a product for everybody. */
class TogetherTest : AppTest() {
    private val asked = CopyOnWriteArrayList<Pair<String, String>>()
    private var state = checkNotNull(TestApp::class.java.getResource("/social.json")).readText()
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        createContext("/rest/v1/rpc/") { call ->
            val name = call.requestURI.path.substringAfterLast('/')
            val body = call.requestBody.readBytes().decodeToString()
            asked += name to body
            val answer = when (name) {
                "social_state" -> state
                "challenge_open" -> Json.parseToJsonElement(state).jsonObject.getValue("challenges").jsonArray.first { it.jsonObject["id"] == Json.parseToJsonElement(body).jsonObject["challenge"] }.toString()
                "challenge_nudge" -> "".also { state = state.replaceFirst("{", """{"nudged":[{"challenge":"c4","person":"h"}],""") }
                "products_since", "media_left" -> "[]"
                "product_suggest" -> "\"asked\""
                else -> ""
            }.toByteArray()
            call.responseHeaders.add("Content-Type", "application/json")
            call.sendResponseHeaders(if (answer.isEmpty()) 204 else 200, if (answer.isEmpty()) -1 else answer.size.toLong())
            call.responseBody.use { it.write(answer) }
        }
        start()
    }

    @After
    fun stop() = server.stop(0)

    private fun app(language: String = "nl") = Harness(language, social = true, server = "http://127.0.0.1:${server.address.port}").apply { fill() }

    private fun waitFor(text: String) = ui.waitUntil(5000) { ui.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }

    private fun sent(name: String): String {
        ui.waitUntil(5000) { asked.any { it.first == name } }
        return asked.last { it.first == name }.second
    }

    @Test
    fun aFriendWhoStillHasToDoItGetsAFewWords() {
        val app = app()
        val t = app.core.texts()
        app.show(Route.Challenge("c4"))
        ui.waitUntil(5000) { app.core.social!!.idle("c4").isNotEmpty() }
        val who = app.core.social!!.idle("c4").single()
        assertEquals("Hanne", who.name)
        reach(hasText(t[T.NudgeSend]))
        shoot("challenge-open")
        tap(t[T.NudgeSend])
        see(t.with(T.NudgeTo, "Hanne"))
        shoot("challenge-encourage")
        ui.onNodeWithText(t.of(Nudge.Turn)).performClick()
        assertEquals("""{"challenge":"c4","person":"${who.id}","words":${Nudge.Turn.ordinal}}""", sent("challenge_nudge"))
        waitFor(t[T.NudgeSent])
    }

    @Test
    fun aWeekShowsEveryPartAndIsSharedByChoice() {
        val app = app()
        val t = app.core.texts()
        app.show(Route.Week())
        val now = app.core.reports.week(0)
        see(t.weekTitle(now))
        ui.onNodeWithContentDescription(t[T.WeekAfter]).assertIsNotEnabled()
        shoot("week")
        tapIcon(t[T.WeekBefore])
        val before = app.core.reports.week(1)
        waitFor(t.weekTitle(before))
        see(t.headline(before))
        shoot("week-before")
        reach(hasText(t[T.LinksTitle]))
        shoot("week-end")

        tapIcon(t[T.Share])
        ui.onNode(isSelectable() and hasText(t.of(WeekPart.Training))).assertIsSelected()
        ui.onNode(isSelectable() and hasText(t.of(WeekPart.Sleep))).assertIsNotSelected()
        assertEquals(setOf(WeekPart.Training, WeekPart.Challenges, WeekPart.Sleep), before.parts.toSet() - WeekPart.Food)
        val card = t.text(app.core.reports.weekCard(before, setOf(WeekPart.Training, WeekPart.Challenges)))
        see(card)
        assertFalse(t.of(WeekPart.Sleep) in card)
        shoot("week-share")
        tap(t[T.WeekSend])
        val text = checkNotNull(shadowOf(app.context).nextStartedActivity?.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)?.getStringExtra(Intent.EXTRA_TEXT))
        assertEquals(t.weekText(before, setOf(WeekPart.Training, WeekPart.Challenges)), text)

        tapIcon(t[T.Share])
        tap(t[T.WeekShare])
        see(card)
        shoot("week-post")
    }

    @Test
    fun onSundayTodayLeadsToTheWeek() {
        val app = app("en")
        val t = app.core.texts()
        while (app.now.today().dayOfWeek.ordinal != 6) app.now.time += 24 * 3_600_000L
        app.show(Route.Today)
        val week = app.core.reports.week(0)
        see(t.summary(week))
        shoot("today-week")
        ui.onNodeWithText(t[T.WeekTitle]).performClick()
        see(t.weekTitle(week))
    }

    @Test
    fun whatGoesTogetherIsOnlySaidWithNumbers() {
        val app = app()
        val t = app.core.texts()
        app.show(Route.Links)
        val all = app.core.patterns.comparisons()
        assertTrue(all.isNotEmpty())
        all.forEach { one ->
            val found = one.pattern
            reach(hasText(if (found != null) t.title(found) else t.of(one.kind)))
        }
        shoot("links")
    }

    @Test
    fun aProductThatNobodyKnowsGoesToTheAdmins() {
        val app = app()
        val t = app.core.texts()
        app.core.products.online = false
        app.show(Route.AddFood("2026-12-09", Meal.Snack.name))
        tapIcon(t[T.ScanBarcode])
        type(t[T.TypeBarcode], UNKNOWN)
        ui.onAllNodesWithText(t[T.Search]).onLast().performClick()
        waitFor(t[T.ProductUnknown])
        shoot("product-unknown")
        ui.onAllNodesWithText(t[T.CreateFood]).onFirst().performClick()
        type(t[T.NameLabel], "Oma's koekjes")
        type(t.of(Nutrient.Energy), "480")
        ui.onAllNodes(hasScrollToNodeAction()).onLast().performScrollToNode(isToggleable() and hasText(t[T.ProductShare]))
        ui.onNode(isToggleable() and hasText(t[T.ProductShare])).assertIsOn()
        shoot("product-share")
        tap(t[T.Save])
        val body = Json.parseToJsonElement(sent("product_suggest")).jsonObject
        assertEquals(listOf(UNKNOWN, "Oma's koekjes"), listOf("code", "name").map { body.getValue(it).jsonPrimitive.content })
        assertEquals("480.0", body.getValue("per100").jsonObject.getValue("Energy").jsonPrimitive.content)
        assertEquals("Oma's koekjes", app.core.nutrition.byBarcode(UNKNOWN)?.name)
    }

    @Test
    fun aDayOfThisWeekShowsEverythingToDo() {
        val app = app()
        val t = app.core.texts()
        val day = app.now.today()
        app.show(Route.Day(day.toString()))
        val plan = app.core.dayPlan(day)
        see(t.title(day))
        reach(hasText(t[T.DayGoals]))
        shoot("day")
        plan.challenges.forEach { reach(hasText(t.title(it.challenge))) }
    }

    private companion object {
        /** A number with the right last digit that belongs to no product. */
        const val UNKNOWN = "9876543210982"
    }
}
