package app.cadans

import app.cadans.app.AppCore
import app.cadans.app.PlanState
import app.cadans.model.ChallengeWork
import app.cadans.model.Measurement
import app.cadans.model.Metric
import app.cadans.model.Repeat
import app.cadans.model.SetEntry
import app.cadans.store.Days
import app.cadans.sync.CloudConfig
import app.cadans.sync.CloudException
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What somebody does for a challenge stands with the training of that day, and what a workout burned. */
class ChallengeWorkTest {
    private val now = TestNow()
    private val today = now.today()

    /** The answer of the server about two people. [mine] and [theirs] are repetitions, today first. */
    private fun state(mine: List<Int>, theirs: List<Int>, more: String = ""): String {
        fun scores(reps: List<Int>) = reps.withIndex().filter { it.value > 0 }.joinToString(",", "[", "]") { (back, n) -> """{"day": "${Days.shift(today, -back)}", "value": $n, "extra": $n, "by_hand": true}""" }
        return """{"me": {"id": "me", "name": "Anna", "minor": false, "shares": false}, "level": 5, "challenges": [
            {"id": "c", "mine": true, "measure": "reps", "what": "Push-ups", "title": "Zomer", "mode": "each", "target": 50, "starts": "${Days.shift(today, -5)}", "period": "day", "periods": 30, "joined": true,
             "people": [{"id": "me", "name": "Anna", "joined": true, "scores": ${scores(mine)}}, {"id": "b", "name": "Bram", "joined": true, "scores": ${scores(theirs)}}]},
            {"id": "h", "measure": "done", "what": "No sweets", "mode": "each", "target": 1, "starts": "$today", "period": "day", "periods": 30, "joined": true,
             "people": [{"id": "me", "name": "Anna", "joined": true, "scores": [{"day": "$today", "value": 1, "extra": 1}]}]}$more]}"""
    }

    private fun signedIn(answer: () -> String?): AppCore {
        val engine = MockEngine { request ->
            val text = if (request.url.encodedPath.endsWith("/social_state")) answer() else "[]"
            if (text == null) respondError(HttpStatusCode.ServiceUnavailable) else respond(text, HttpStatusCode.OK, headersOf("content-type", "application/json"))
        }
        val platform = TestPlatform(engine, CloudConfig("http://test", "key"))
        platform.secrets.write("session", """{"access_token": "x", "refresh_token": "x", "user": {"id": "me", "email": "anna@example.com"}, "expiresAtMs": 9999999999999}""")
        return core(now, platform).also { it.profiles.save(lifter()) }
    }

    @Test
    fun onlyWhatThisPersonDidStandsInTheTraining() = runBlocking {
        val core = signedIn { state(mine = listOf(40, 0, 25), theirs = listOf(100, 90, 80)) }
        checkNotNull(core.social).refresh()
        val work = core.training.challengeWork(Days.shift(today, -30), today)
        assertEquals(listOf(today to 40, Days.shift(today, -2) to 25), work.map { it.day to it.reps })
        assertEquals(listOf("40 × Push-ups", "25 × Push-ups"), work.map { core.texts().done(it) })
        assertEquals("Today · For the challenge Zomer", core.texts().about(core.training.diary().first()))
    }

    @Test
    fun secondsOfAPlankStandThereAsATime() = runBlocking {
        val core = signedIn { state(mine = listOf(90), theirs = listOf(100)).replace("\"what\": \"Push-ups\"", "\"timed\": true, \"what\": \"Plank\"") }
        checkNotNull(core.social).refresh()
        val work = core.training.challengeWork(today, today)
        assertEquals("Plank 90 s", core.texts().done(work.single()))
        assertEquals(work, core.training.challengeWork(today, today).map { core.store.json.decodeFromString<ChallengeWork>(core.store.json.encodeToString(it)) })
    }

    @Test
    fun aChangeComesAlongAndTheRestStaysWhenTheChallengeIsGone() = runBlocking {
        var answer: String? = state(mine = listOf(40, 30), theirs = listOf(100))
        val core = signedIn { answer }
        val social = checkNotNull(core.social)
        social.refresh()
        val stored = core.store.pendingCount()
        social.refresh()
        assertEquals(stored, core.store.pendingCount(), "The same again changes nothing")
        answer = state(mine = listOf(55, 0), theirs = listOf(100)).replaceFirst("\"scores\": [{", "\"scores\": [{\"day\": \"${Days.shift(today, -1)}\", \"value\": 0}, {")
        social.refresh()
        fun reps() = core.training.challengeWork(Days.shift(today, -30), today).map { it.reps }
        assertEquals(listOf(55), reps(), "Somebody corrected today and took yesterday back")
        answer = """{"me": {"id": "me", "name": "Anna", "minor": false, "shares": false}, "level": 5}"""
        social.refresh()
        assertEquals(listOf(55), reps())
        answer = null
        assertFailsWith<CloudException> { social.refresh() }
        assertEquals(listOf(55), reps())
    }

    @Test
    fun itIsNoWorkoutForThePlanTheLoadOrAnotherChallenge() {
        val core = core(now)
        core.profiles.save(lifter())
        val routine = core.training.newRoutine("Push").copy(schedule = core.training.schedule(Repeat.Weekdays), exercises = listOf(core.training.planned(core.training.exercises().first())))
        core.training.saveRoutine(routine)
        core.training.keep(listOf(ChallengeWork("c:$today", today, "Push-ups", 200, "c")))
        assertEquals(PlanState.Open, core.training.planToday().state)
        assertTrue(core.training.history().isEmpty())
        assertTrue(core.health.load(today, 1).isEmpty())
        assertEquals(0, core.training.weeks(1).single().workouts)
        assertEquals("For a challenge", core.texts().why(core.training.diary().single().work!!))
        assertTrue(core.trash.items().isEmpty())
    }

    private fun AppCore.train(minutes: Int): String {
        val workout = training.start(null, "Workout")
        val exercise = training.added(training.exercises().first())
        now.time += minutes * 60_000L
        return checkNotNull(training.finish(workout.copy(exercises = listOf(exercise.copy(sets = listOf(SetEntry("s", weightKg = 40.0, reps = 10, done = true))))), null)).workout.id
    }

    private fun weighed(core: AppCore, kg: Double) = core.store.save(app.cadans.store.Shelves(now).measurements, Measurement("w", Metric.Weight, kg, today, now.ms()))

    @Test
    fun aWorkoutKnowsWhatItBurned() {
        val core = core(now)
        core.profiles.save(lifter())
        assertNull(core.training.workout(core.train(60))?.energyKcal, "Without a weight there is nothing to calculate with")
        weighed(core, 80.0)
        val id = core.train(60)
        assertEquals(320.0 to true, core.training.workout(id)?.let { it.energyKcal to it.energyEstimated })
        core.training.measured(id, null, 118)
        assertEquals(Triple(320.0, true, 118), core.training.workout(id)?.let { Triple(it.energyKcal, it.energyEstimated, it.averageHeartRate) })
        core.training.measured(id, 281.0, 121)
        assertEquals(Triple(281.0, false, 121), core.training.workout(id)?.let { Triple(it.energyKcal, it.energyEstimated, it.averageHeartRate) })
        assertEquals(960.0, core.training.workout(core.train(600))?.energyKcal, "Somebody forgot to stop")
    }

    @Test
    fun somebodyUnder18GetsNoEnergyFigure() {
        val core = core(now)
        core.profiles.save(lifter().copy(birthDate = Days.shift(today, -16 * 365)))
        weighed(core, 60.0)
        val id = core.train(60)
        core.training.measured(id, 200.0, 120)
        assertEquals(null to 120, core.training.workout(id)?.let { it.energyKcal to it.averageHeartRate })
    }
}
