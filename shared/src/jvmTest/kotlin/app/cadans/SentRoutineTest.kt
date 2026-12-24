package app.cadans

import app.cadans.app.AppCore
import app.cadans.model.Muscle
import app.cadans.model.RepRange
import app.cadans.model.Repeat
import app.cadans.model.Routine
import app.cadans.social.Asks
import app.cadans.social.FriendCode
import app.cadans.sync.CloudConfig
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A routine that goes from one phone to another, and the codes with which people become friends. */
class SentRoutineTest {
    private val now = TestNow()
    private var works = true
    private var level = 8
    private val waiting = mutableMapOf<Long, JsonElement>()
    private val asked = mutableListOf<Pair<String, String>>()

    private fun phone(name: String): AppCore {
        val engine = MockEngine { request ->
            val path = request.url.encodedPath.substringAfterLast('/')
            val body = request.body.toByteArray().decodeToString()
            asked += path to body
            if (!works) return@MockEngine respondError(HttpStatusCode.InternalServerError)
            if (path == "routine_close") Json.parseToJsonElement(body).jsonObject.getValue("ids").toString().removeSurrounding("[", "]").split(',').forEach { waiting -= it.toLong() }
            val answer = when (path) {
                "social_state" -> buildJsonObject {
                    put("me", Json.parseToJsonElement("""{"id": "me", "name": "$name", "minor": false, "shares": false}"""))
                    put("level", level)
                    put("routines", buildJsonArray { waiting.forEach { (id, body) -> add(buildJsonObject { put("id", id); put("person", "p1"); put("name", "Bram"); put("at", "2026-12-24T10:00:00Z"); put("body", body) }) } })
                }.toString()
                "friend_code" -> "\"ABCDE23456\""
                else -> "[]"
            }
            respond(answer, HttpStatusCode.OK, headersOf("content-type", "application/json"))
        }
        val platform = TestPlatform(engine, CloudConfig("http://test", "key"))
        platform.secrets.write("session", """{"access_token": "x", "refresh_token": "x", "user": {"id": "me", "email": "anna@example.com"}, "expiresAtMs": 9999999999999}""")
        return core(now, platform).also { it.profiles.save(lifter()) }
    }
    private val AppCore.friends get() = checkNotNull(social)

    private fun AppCore.pushDay(): Routine {
        val own = training.createExercise("Wall lean", null, listOf(Muscle.Chest), listOf(Muscle.Triceps), compound = false, timed = true)
        val bench = training.planned(training.exercises().first { it.name == "Barbell Bench Press" }).copy(sets = 4, reps = RepRange(5, 8), restSeconds = 180, group = 1)
        val push = training.planned(training.exercises().first { it.name == "Push-Up" }).copy(group = 1)
        val routine = training.newRoutine("Push day").copy(exercises = listOf(bench, push, training.planned(own)), schedule = training.schedule(Repeat.Weekdays))
        training.saveRoutine(routine)
        return routine
    }

    /** What the server would keep of what was sent last. */
    private fun body() = Json.parseToJsonElement(asked.last { it.first == "routine_send" }.second).jsonObject.getValue("body")

    @Test
    fun aFriendTakesARoutineOverWithOneTap(): Unit = runBlocking {
        val bram = phone("Bram")
        val sent = bram.pushDay()
        bram.friends.send(sent, setOf("me"))
        val body = body()
        assertEquals(setOf("name", "exercises", "own"), body.jsonObject.keys, "No days, and nothing about the person")
        assertTrue(body.toString().length < 20_000)

        val anna = phone("Anna")
        val before = anna.training.routines().size
        anna.friends.refresh()
        assertEquals(emptyList(), anna.friends.offers())
        waiting[7] = body
        anna.friends.refresh()
        assertEquals(Asks.Something, anna.friends.asks())
        val offer = anna.friends.offers().single()
        assertEquals("Bram sent you a routine: Push day", anna.texts().text(offer))
        assertEquals(listOf("Bram sent you a routine: Push day"), anna.friends.freshNews())
        assertEquals(emptyList(), anna.friends.freshNews(), "One notification is enough")
        assertEquals(sent.exercises.map { it.name to it.sets }, offer.routine.exercises.map { it.name to it.sets })
        assertEquals(listOf(offer.routine.exercises.last().exerciseId), offer.own.map { it.id })
        assertEquals(before, anna.training.routines().size, "Looking stores nothing")
        assertNull(anna.training.exercise(offer.routine.exercises.last().exerciseId))

        val routine = anna.friends.take(offer)
        assertEquals(routine, anna.training.routine(routine.id))
        assertNull(routine.schedule)
        assertEquals(listOf(4 to RepRange(5, 8), 180 to 1), listOf(routine.exercises[0].sets to routine.exercises[0].reps, routine.exercises[0].restSeconds to routine.exercises[0].group))
        assertEquals(sent.exercises.take(2).map { it.exerciseId }, routine.exercises.take(2).map { it.exerciseId })
        val own = checkNotNull(anna.training.exercise(routine.exercises.last().exerciseId))
        assertEquals("Wall lean", own.name)
        assertTrue(own.custom && own.timed)
        assertNotEquals(sent.exercises.last().exerciseId, own.id)
        assertEquals(routine.exercises.size, routine.exercises.map { it.id }.toSet().size)
        assertTrue(waiting.isEmpty(), "The server lets it go")
        assertEquals(emptyList(), anna.friends.offers())
        assertNull(anna.friends.asks())
        anna.training.start(routine, routine.name)

        // Once more: the exercise that was made is already there.
        waiting[8] = body
        anna.friends.refresh()
        val again = anna.friends.take(anna.friends.offers().single())
        assertEquals(own.id, again.exercises.last().exerciseId)
        assertEquals(before + 2, anna.training.routines().size)
    }

    @Test
    fun anAnswerWithoutAConnectionIsNotForgotten(): Unit = runBlocking {
        val bram = phone("Bram")
        bram.friends.send(bram.pushDay(), setOf("me"))
        waiting += mapOf(7L to body(), 8L to body())
        val anna = phone("Anna")
        anna.friends.refresh()
        works = false
        anna.friends.take(checkNotNull(anna.friends.offer(7)))
        assertEquals(listOf(8L), anna.friends.offers().map { it.id }, "It is gone at once")
        assertEquals(setOf(7L, 8L), waiting.keys)
        works = true
        anna.friends.refresh()
        assertEquals(listOf(8L), anna.friends.offers().map { it.id }, "And does not come back")
        assertEquals(setOf(8L), waiting.keys, "The server heard it")
        anna.friends.decline(anna.friends.offers().single())
        assertTrue(waiting.isEmpty())
        assertEquals(1, anna.training.routines().count { it.name == "Push day" })
        asked.clear()
        anna.friends.refresh()
        assertFalse(asked.any { it.first == "routine_close" })
    }

    @Test
    fun whatAnotherAppSendsCanNotDoHarm(): Unit = runBlocking {
        val anna = phone("Anna")
        val bad = listOf(
            "[]", "{}", """{"name": "Empty", "exercises": []}""", """{"name": " ", "exercises": [{"id": "1", "exerciseId": "x", "name": "Squat"}]}""", """{"name": "Bad", "exercises": [{"id": "1"}]}""",
            """{"name": "Bad", "exercises": [{"id": "1", "exerciseId": "x", "name": "\u0007 "}]}""", """{"name": "Bad", "exercises": 5}""", """{"name": "Bad", "exercises": [{"id": "1", "exerciseId": "x", "name": "Squat", "reps": {"low": 9, "high": 2}}]}""",
        )
        bad.forEachIndexed { i, body -> waiting[i.toLong()] = Json.parseToJsonElement(body) }
        waiting[50] = Json.parseToJsonElement(
            """{"name": "Leg\nday", "more": true, "exercises": [{"id": "1", "exerciseId": "nothing", "name": "${"x".repeat(200)}", "sets": 4000, "reps": {"low": 7, "high": 99999}, "restSeconds": -5, "group": 9}],
            "own": [{"id": "barbell-squat", "name": "Not the squat", "pattern": "x", "level": "Beginner", "equipment": null, "primary": ["Quads"], "secondary": [], "compound": true, "category": "strength"}]}""",
        )
        anna.friends.refresh()
        val offer = anna.friends.offers().single()
        assertEquals("Legday", offer.routine.name)
        val exercise = offer.routine.exercises.single()
        assertEquals(listOf(80, 20, 7, 3600, 0), listOf(exercise.name.length, exercise.sets, exercise.reps.low, exercise.reps.high, exercise.restSeconds))
        val own = anna.training.exercises().count { it.custom }
        anna.friends.take(offer)
        assertEquals(own, anna.training.exercises().count { it.custom }, "Nobody changes the list of the app")
    }

    @Test
    fun anOlderServerSaysSo(): Unit = runBlocking {
        level = 7
        val anna = phone("Anna")
        assertTrue(anna.friends.canSend, "Nobody knows it yet")
        anna.friends.refresh()
        assertFalse(anna.friends.canSend)
        level = 8
        anna.friends.refresh()
        assertTrue(anna.friends.canSend)
    }

    @Test
    fun aCodeWorksForFiveMinutes(): Unit = runBlocking {
        val anna = phone("Anna")
        val code = anna.friends.code()
        assertEquals("ABCDE-23456", code.text)
        assertEquals(300, anna.friends.secondsLeft(code))
        now.time += 60_500
        assertEquals(240, anna.friends.secondsLeft(code))
        now.time += 400_000
        assertEquals(0, anna.friends.secondsLeft(code))
        assertEquals("ABCDE-23456", anna.friends.codeIn(code.link))
    }

    @Test
    fun aCodeIsFoundInWhatPeopleSendAndScan() {
        val code = "ABCDE-23456"
        for (text in listOf("ABCDE-23456", "abcde23456", " abcde 23456 ", "cadans://friend?code=ABCDE-23456", "CADANS://FRIEND?CODE=abcde23456", "Mijn code voor Cadans: ABCDE-23456 Ze werkt één keer, vijf minuten lang.")) assertEquals(code, FriendCode.find(text), text)
        for (text in listOf("", "ABCDE", "ABCDE-2345", "ABCDE-234567", "5410041000108", "https://example.com/ABCDEFGHJK", "AAAAA-IIIII", "https://cadans.example/?x=hello", "cadans://login?code=ABCDE-2345")) assertNull(FriendCode.find(text), text)
    }
}
