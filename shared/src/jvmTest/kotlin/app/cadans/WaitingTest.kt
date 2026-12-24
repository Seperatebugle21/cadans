package app.cadans

import app.cadans.app.AdminBook
import app.cadans.app.AppCore
import app.cadans.app.Reminder
import app.cadans.app.Shared
import app.cadans.model.Nutrient
import app.cadans.model.Nutrients
import app.cadans.social.ServerProblem
import app.cadans.store.Days
import app.cadans.sync.CloudConfig
import app.cadans.sync.CloudException
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What a phone tells by itself: the one notification for an admin, the reminder of a challenge, and products that wait for a connection. */
class WaitingTest {
    private val now = TestNow()
    private val today = now.today()
    private var works = true
    private var level = AdminBook.NEWEST
    private var moderator = true
    private var desk = """{"mark": "0"}"""
    private var challenges = "[]"
    private var calls = "[]"
    private var suspended = false
    private var decisions = "[]"
    private var shared = "[]"
    private var suggested = "\"asked\""
    private val asked = mutableListOf<Pair<String, String>>()

    private val core: AppCore = run {
        val engine = MockEngine { request ->
            val path = request.url.encodedPath.substringAfterLast('/')
            asked += path to request.body.toByteArray().decodeToString()
            val answer = when (path) {
                "social_state" -> """{"me": {"id": "me", "name": "Anna", "minor": false, "shares": false, "suspended": $suspended}, "decisions": $decisions, "level": $level, "moderator": $moderator, "desk": $desk, "challenges": $challenges, "calls": $calls}"""
                "news_mark" -> "\"${desk.hashCode()}\""
                "product_suggest" -> suggested
                "products_since" -> shared
                else -> "[]"
            }
            if (works) respond(answer, HttpStatusCode.OK, headersOf("content-type", "application/json")) else respondError(HttpStatusCode.InternalServerError)
        }
        val platform = TestPlatform(engine, CloudConfig("http://test", "key"))
        platform.secrets.write("session", """{"access_token": "x", "refresh_token": "x", "user": {"id": "me", "email": "anna@example.com"}, "expiresAtMs": 9999999999999}""")
        core(now, platform).also { it.profiles.save(lifter()) }
    }
    private val social = checkNotNull(core.social)
    private val admin = checkNotNull(core.admin)

    private fun hours(count: Double) {
        now.time += (count * 3_600_000).toLong()
    }

    /** What the notification says after a look at the server, or null when there is no new one. */
    private suspend fun told(): String? {
        social.refresh()
        val t = core.texts()
        return admin.alert()?.let { (listOf(t.title(it)) + t.lines(it)).joinToString("|") }
    }

    private suspend fun noon() {
        while (now.minuteOfDay(now.time) / 60 != 12) hours(1.0)
        social.refresh()
    }

    /** What an admin ends stays on the server as a decision with an end that has passed. */
    @Test
    fun aSuspensionThatEndedSaysSoAndGoesAway(): Unit = runBlocking {
        val decision = { id: Int, until: String -> """{"id": $id, "kind": "suspension", "reason": "Several unwanted messages", "until": "$until", "appealed": true}""" }
        val end = { hours: Int -> kotlin.time.Instant.fromEpochMilliseconds(now.time + hours * 3_600_000L).toString() }
        moderator = false
        suspended = true
        decisions = "[${decision(7, end(72))}, ${decision(4, end(-200))}]"
        social.refresh()
        val running = social.state.value!!.decisions
        assertFalse(social.isOver(running.first()), "It runs")

        // The admin ends it. The phone hears that without anything new to tell, also when its own clock is behind.
        social.peek()
        suspended = false
        decisions = "[${decision(7, end(1))}, ${decision(4, end(-200))}]"
        social.peek()
        val over = social.state.value!!.decisions
        assertEquals(listOf(7L), over.map { it.id }, "Two that ended are one message")
        assertTrue(social.isOver(over.single()))
        asked.clear()
        social.seen(7)
        assertEquals(2, asked.count { it.first == "decision_seen" })
        assertEquals(emptyList(), social.state.value!!.decisions, "The server still keeps it because of the objection")

        decisions = """[{"id": 7, "kind": "suspension", "reason": "Several unwanted messages", "appealed": true, "answer": "You were right", "overturned": true}]"""
        social.refresh()
        assertEquals("You were right", social.state.value!!.decisions.single().answer, "An answer that came later is still read")
        social.seen(7)
        assertEquals(emptyList(), social.state.value!!.decisions)
    }

    @Test
    fun oneNotificationStaysUntilSomebodyLooks(): Unit = runBlocking {
        noon()
        assertNull(told(), "Nothing waits")
        desk = """{"feedback": 1, "mark": "1"}"""
        assertEquals("Something is waiting for you|1 feedback", told())
        assertNull(told())
        desk = """{"feedback": 2, "products": 3, "mark": "2"}"""
        hours(1.0)
        assertNull(told(), "More came in, and the first notification is still there")
        hours(4.9)
        assertNull(told())
        hours(0.2)
        assertEquals("Something is waiting for you|2 feedback, 3 products", told(), "Six hours later nobody had looked")
        assertNull(told())

        // Six hours after that it is past midnight, so it waits until the morning.
        hours(6.5)
        assertNull(told())
        hours(8.0)
        assertNotNull(told())
    }

    @Test
    fun afterLookingOnlySomethingNewCounts(): Unit = runBlocking {
        noon()
        desk = """{"feedback": 1, "mark": "1"}"""
        assertNotNull(told())
        admin.looked()
        hours(20.0)
        assertNull(told(), "The admin knows about it and did not answer yet")
        desk = """{"feedback": 2, "mark": "2"}"""
        assertNotNull(told(), "Something new")
        desk = """{"mark": "2"}"""
        assertNull(told(), "Somebody else answered everything")
        desk = """{"reports": 1, "mark": "3"}"""
        assertEquals("Something is waiting for you|1 report", told())
    }

    @Test
    fun itCanBeSwitchedOffAndIsOnlyForAdmins(): Unit = runBlocking {
        noon()
        desk = """{"feedback": 1, "mark": "1"}"""
        admin.notifies = false
        assertNull(told())
        admin.notifies = true
        moderator = false
        assertNull(told())
        assertNull(admin.waiting())
        moderator = true
        assertNotNull(told())
    }

    @Test
    fun problemsOfTheServerAreToldToo(): Unit = runBlocking {
        noon()
        desk = """{"mark": "0", "data_bytes": 450000000, "file_bytes": 1000}"""
        assertEquals("There is a problem with the server|The database is almost full.", told())
        admin.looked()
        assertNull(told())
        level = AdminBook.NEWEST - 1
        assertEquals(listOf(ServerProblem.Old, ServerProblem.DataFull), (told() to admin.waiting()!!.problems).second)
        // It names the file that somebody has to run, which is the last one there is.
        val files = File("../backend/migrations").list()!!.sorted()
        assertEquals(files.size to files.last(), AdminBook.NEWEST to AdminBook.NEWEST_FILE)
        assertTrue(files.last() in core.texts().of(ServerProblem.Old))
        level = AdminBook.NEWEST
        desk = """{"mark": "0"}"""
        assertNull(told())
        admin.looked()

        // One bad answer is no problem yet. Three during ten minutes are.
        works = false
        repeat(3) { assertFailsWith<CloudException> { social.refresh() } }
        assertNull(admin.alert())
        hours(0.2)
        assertFailsWith<CloudException> { social.refresh() }
        assertEquals(listOf(ServerProblem.Down), admin.alert()?.problems)
        works = true
        social.refresh()
        assertTrue(admin.waiting()!!.nothing)
    }

    private fun challenge(done: Int) = """[{"id": "c", "mine": true, "measure": "reps", "what": "Push-ups", "title": "Zomer", "mode": "each", "target": 50, "starts": "${Days.shift(today, -2)}", "period": "day", "periods": 30, "joined": true,
        "people": [{"id": "me", "name": "Anna", "joined": true, "scores": [{"day": "$today", "value": $done, "extra": $done, "by_hand": true}]}]}]"""

    @Test
    fun aChallengeRemindsAndOthersCallUntilItIsDone(): Unit = runBlocking {
        challenges = challenge(done = 20)
        calls = """[{"id": 7, "kind": "done", "name": "Bram", "challenge": "c", "at": "${kotlin.time.Instant.fromEpochMilliseconds(now.time)}"},
            {"id": 8, "kind": "nudge", "name": "Bram", "challenge": "c", "words": 3, "at": "${kotlin.time.Instant.fromEpochMilliseconds(now.time + 1000)}"}]"""
        social.refresh()
        assertTrue(core.reminders.due(Reminder.Challenge))
        assertEquals("Still to do today: Zomer", core.reminders.message(Reminder.Challenge, today, core.texts()))
        assertTrue(core.reminders.falls(Reminder.Challenge, Days.shift(today, 3)))
        assertFalse(core.reminders.falls(Reminder.Challenge, Days.shift(today, 90)), "It is over by then")
        assertEquals(listOf("Bram: “Shall we do it together?” (Zomer)", "Bram already did “Zomer” today. Your turn!"), social.freshNews())
        assertEquals(emptyList(), social.freshNews())

        challenges = challenge(done = 50)
        social.refresh()
        assertFalse(core.reminders.due(Reminder.Challenge))
        assertEquals(emptyList(), social.calls())
    }

    @Test
    fun aLookOnlyAsksForEverythingWhenSomethingChanged(): Unit = runBlocking {
        social.refresh()
        social.peek()
        asked.clear()
        social.peek()
        assertEquals(listOf("news_mark"), asked.map { it.first })
        desk = """{"feedback": 1, "mark": "1"}"""
        social.peek()
        assertTrue(asked.any { it.first == "social_state" })
    }

    @Test
    fun aProductWaitsForAConnection(): Unit = runBlocking {
        val code = "4912345678904"
        val soup = core.nutrition.createFood("Soep", "Bakker", code, Nutrients(mapOf(Nutrient.Energy to 40.0)), null)
        works = false
        assertEquals(Shared.Later, core.products.share(soup))
        works = true
        asked.clear()
        core.products.keepUp()
        val sent = asked.first { it.first == "product_suggest" }.second
        assertTrue(code in sent && "\"Energy\":40.0" in sent, sent)
        asked.clear()
        core.products.keepUp()
        assertTrue(asked.none { it.first == "product_suggest" }, "It goes once")
        // A thing without a real barcode never leaves the phone.
        assertEquals(Shared.Later, core.products.share(core.nutrition.createFood("Taart", null, null, Nutrients(mapOf(Nutrient.Energy to 400.0)), null)))
        assertTrue(asked.none { it.first == "product_suggest" })
    }

    @Test
    fun whatOthersAddedIsFoundByScanAndByName(): Unit = runBlocking {
        val code = "4912345678904"
        shared = """[{"code": "$code", "name": "Bosbessensoep", "per100": {"Energy": 62.5, "Something new": 3}, "serving": 250, "rev": 4}]"""
        core.products.keepUp()
        val soup = assertNotNull(core.products.scan(code).food)
        assertEquals("Bosbessensoep" to 62.5, soup.name to soup.per100g[Nutrient.Energy])
        assertEquals(soup, core.nutrition.search("bosbessens").first())
        assertTrue(asked.none { code in it.second }, "The server does not hear what was scanned")
        hours(13.0)
        shared = """[{"code": "$code", "name": "Bosbessensoep", "gone": true, "rev": 5}]"""
        core.products.keepUp()
        assertTrue("\"after\":4" in asked.last { it.first == "products_since" }.second)
        assertNull(core.nutrition.byBarcode(code))
    }

    @Test
    fun aScanSaysWhatIsKnownAlready(): Unit = runBlocking {
        val known = core.products.scan("4068261033218")
        assertNull(known.food)
        assertEquals("River Orange", known.start?.name)
        val unknown = core.products.scan("4912345678904")
        assertNull(unknown.food ?: unknown.start)
        assertFalse(unknown.offline)
        works = false
        core.products.online = true
        assertTrue(core.products.scan("4912345678904").offline)
    }
}
