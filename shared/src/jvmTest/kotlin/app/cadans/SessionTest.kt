package app.cadans

import app.cadans.app.AppCore
import app.cadans.model.ActivityType
import app.cadans.model.Experience
import app.cadans.session.CueKind
import app.cadans.session.Session
import app.cadans.session.SessionCue
import app.cadans.session.SessionKind
import app.cadans.session.SessionMaker
import app.cadans.session.SessionPlayer
import app.cadans.session.Side
import app.cadans.text.Texts
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Guided sessions: what is in them, and that they go on by themselves. */
class SessionTest {
    private val now = TestNow()
    private val platform = TestPlatform()

    private fun trained(experience: Experience = Experience.Beginner): AppCore = core(now, platform).apply { profiles.save(lifter().copy(experience = experience)) }

    @Test
    fun everyExerciseIsThereWithADrawingAndAnExplanation() {
        val core = trained()
        for (id in SessionMaker.used) {
            val exercise = assertNotNull(core.training.exercise(id.removeSuffix("*")), id)
            assertNotNull(core.training.drawing(exercise), "$id has no drawing")
            assertNotNull(core.training.guide(exercise), "$id has no explanation")
        }
    }

    @Test
    fun aSessionTakesExactlyAsLongAsAsked() {
        for (experience in Experience.entries) {
            val core = trained(experience)
            for (kind in SessionKind.entries) for (minutes in kind.minutes) for (turn in 1..6) {
                val session = SessionMaker(experience, core.training::exercise).make(kind, minutes, turn)
                val what = "$kind $minutes $turn"
                assertEquals(minutes * 60, session.seconds, what)
                assertTrue(session.steps.all { it.hold in 15..150 }, "$what: ${session.steps.map { it.hold }}")
                assertTrue(session.exercises.size >= 4, what)
                assertTrue(session.steps.zipWithNext().all { (a, b) -> (a.side == Side.First) == (b.side == Side.Second) && (a.side != Side.First || a.exercise == b.exercise) }, what)
                assertTrue(session.steps.zipWithNext().all { (a, b) -> b.side == Side.Second || a.exercise != b.exercise }, "$what twice the same after each other")
                if (kind != SessionKind.Core) assertEquals(session.exercises.size, session.exercises.map { it.exercise.id }.toSet().size, what)
            }
        }
    }

    @Test
    fun itGoesOnByItself() {
        val session = trained().sessions.make(SessionKind.Yoga, 10)
        assertEquals(0, session.at(0).index)
        assertEquals(10, session.at(0).lead)
        assertEquals(1, session.at(9_999).lead)
        assertEquals(0, session.at(10_000).lead)
        assertEquals(session.steps[0].hold, session.at(10_000).left)
        assertEquals(listOf(0, 9, 10, 30, session.seconds), listOf(0L, 9_500, 10_000, 30_400, session.seconds * 1000L).map { session.passed(session.at(it)) })
        // Every moment, as a phone sees them.
        var ms = -1L
        val heard = mutableListOf<Pair<Int, CueKind>>()
        while (ms < session.seconds * 1000L) {
            val next = minOf(ms + 70, session.seconds * 1000L)
            session.cues(ms, next).forEach { heard += it.index to it.kind }
            ms = next
        }
        assertEquals(session.steps.size * 5 + 1, heard.size)
        assertEquals(heard.size, heard.withIndex().distinctBy { (i, it) -> if (it.second == CueKind.Tick) i else it }.size)
        assertEquals(listOf(CueKind.Announce, CueKind.Go, CueKind.Tick, CueKind.Tick, CueKind.Tick), heard.take(5).map { it.second })
        assertEquals(session.steps.lastIndex to CueKind.Done, heard.last())
        assertTrue(session.at(ms).done)
    }

    @Test
    fun somebodyCanGoForwardAndBack() {
        val session = trained().sessions.make(SessionKind.StretchLegs, 5)
        val second = session.next(2_000)
        assertEquals(1, session.at(second).index)
        assertEquals(listOf(CueKind.Announce), session.cues(second - 1, second).map { it.kind }, "It says what comes after a jump")
        assertEquals(0, session.at(session.previous(second + 1_000)).index)
        assertEquals(second, session.previous(second + 5_000))
        assertEquals(0L, session.previous(100))
        assertTrue(session.at(session.next(session.seconds * 1000L - 1)).done)
    }

    @Test
    fun aPauseStopsTheTimeAndAJumpDoesNotRepeatWhatWasHeard() {
        val session = trained().sessions.make(SessionKind.Core, 5)
        val player = SessionPlayer(session)
        assertEquals(emptyList(), player.hear(1_000), "It does not start by itself")
        player.resume(1_000)
        assertEquals(listOf(CueKind.Announce), player.hear(1_050).map { it.kind })
        assertEquals(emptyList(), player.hear(1_100))
        player.pause(5_000)
        assertEquals(4_000, player.at(99_000))
        player.resume(99_000)
        assertEquals(5_000, player.at(100_000))
        assertEquals(emptyList(), player.hear(100_000))
        player.next(100_000)
        assertEquals(1, player.moment(100_000).index)
        assertEquals(listOf(SessionCue(CueKind.Announce, 1)), player.hear(100_020))
        assertEquals(CueKind.Done, player.hear(900_000).last().kind)
        assertTrue(!player.running && player.moment(900_000).done)
        // The screen was made again halfway: it goes on where it was.
        val again = SessionPlayer(session, 20_000)
        again.resume(0)
        assertEquals(emptyList(), again.hear(0))
        assertEquals(20_500, again.at(500))
    }

    @Test
    fun everyKindHasACoverAndTheSameTurnGivesTheSame() {
        val core = trained()
        for (kind in SessionKind.entries) {
            assertNotNull(core.sessions.cover(kind), "$kind")
            val session = core.sessions.make(kind)
            assertEquals(session, core.sessions.make(kind, session.minutes, session.turn))
        }
    }

    @Test
    fun theVoiceSpeaksEveryLanguage() {
        for (language in Texts.SUPPORTED) {
            platform.lang = language
            val core = trained()
            val session = core.sessions.make(SessionKind.Yoga, 20)
            val said = session.cues(-1, session.seconds * 1000L).mapNotNull { core.sessions.spoken(session, it) }
            assertEquals(session.steps.size + 1, said.size)
            assertTrue(said.all { it.isNotBlank() && '{' !in it })
            assertEquals(Texts(language, now).of(Side.Second) + ".", said[session.steps.indexOfFirst { it.side == Side.Second }])
        }
    }

    @Test
    fun whatWasDoneIsKept() {
        val core = trained()
        val session = core.sessions.make(SessionKind.Yoga, 10)
        val start = now.ms()
        assertNull(core.sessions.finish(session, 40_000, start))
        val done = assertNotNull(core.sessions.finish(session, session.seconds * 1000L, start))
        assertEquals(10, done.minutes)
        assertEquals(ActivityType.Yoga, done.type)
        assertEquals("Yoga", core.health.activities(now.today(), now.today()).single().note)
        assertEquals(4, core.sessions.finish(session, 250_000, start)!!.minutes)
    }

    @Test
    fun otherExercisesAndTheLengthOfLastTime() {
        val core = trained()
        for (kind in SessionKind.entries) {
            val session = core.sessions.make(kind)
            assertEquals(session, core.sessions.make(kind), "It stays the same while somebody looks at it")
            assertNotEquals(session.steps, core.sessions.other(session).steps, "$kind")
        }
        val longer: Session = core.sessions.ofLength(core.sessions.make(SessionKind.Yoga), 20)
        assertEquals(20, longer.minutes)
        assertEquals(20, core.sessions.usualMinutes(SessionKind.Yoga))
        assertEquals(10, core.sessions.usualMinutes(SessionKind.WarmUp), "That is not a length of a warm-up")
    }

    @Test
    fun theStretchingSuitsTheWorkout() {
        val core = trained()
        fun after(vararg names: String): SessionKind {
            val routine = core.training.newRoutine("A").copy(exercises = names.map { core.training.planned(core.training.named(it)!!) })
            val workout = core.training.start(routine, "A")
            val done = workout.copy(exercises = workout.exercises.map { e -> e.copy(sets = e.sets.map { it.copy(done = true) }) })
            return core.sessions.after(core.training.finish(done, null)!!.workout)
        }
        assertEquals(SessionKind.StretchLegs, after("barbell squat", "leg press"))
        assertEquals(SessionKind.StretchUpper, after("bench press", "lat pulldown"))
        assertEquals(SessionKind.StretchAll, after("barbell squat", "bench press"))
    }
}
