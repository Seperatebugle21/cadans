package app.cadans

import app.cadans.app.GlanceKind
import app.cadans.app.glance
import app.cadans.app.glances
import app.cadans.model.Schedule
import app.cadans.store.Days
import kotlinx.datetime.isoDayNumber
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What the widget of today says. ChallengeWorkTest looks at the challenges. */
class GlanceTest {
    private val now = TestNow()
    private val core = core(now, TestPlatform(lang = "nl")).apply { profiles.save(lifter()) }
    private val training = core.training
    private val today = now.today()

    private fun plan(vararg after: Int) = training.newRoutine("Push day").copy(
        exercises = listOf(training.planned(training.exercise("pushups")!!)), schedule = Schedule(today, after.map { Days.shift(today, it).dayOfWeek.isoDayNumber }.toSet()),
    ).also(training::saveRoutine)

    @Test
    fun aTrainingStandsThereUntilItIsDone() {
        val routine = plan(0, 2)
        val glance = core.glance(today)
        assertEquals("Vandaag", glance.title)
        assertEquals(GlanceKind.Training, glance.lines.single().kind)
        assertTrue(glance.lines.single().text.startsWith("Push day · "), glance.lines.single().text)
        assertNull(glance.next)
        val running = training.start(routine, routine.name)
        assertEquals("Push day", core.glance(today).lines.single().text)
        assertEquals(GlanceKind.Rest, core.glance(Days.shift(today, 1)).lines.single().kind)
        now.time += 60_000
        assertNotNull(training.finish(running.copy(exercises = running.exercises.map { e -> e.copy(sets = e.sets.map { it.copy(reps = 10, done = true) }) }), 5))
        val done = core.glance(today)
        assertEquals("Alles is gedaan voor vandaag", done.lines.single().text)
        assertEquals("Volgende: Push day, ${core.texts().weekday(Days.shift(today, 2))}", done.next)
    }

    @Test
    fun aDayWithoutTrainingIsForRest() {
        plan(1)
        val rest = core.glance(today)
        assertEquals(listOf(GlanceKind.Rest to "Rustdag"), rest.lines.map { it.kind to it.text })
        assertTrue(assertNotNull(rest.next).startsWith("Volgende: Push day, "))
        val week = core.glances()
        assertEquals(7, week.size)
        assertEquals((0..6).map { Days.shift(today, it) }, week.map { it.day })
        assertEquals(listOf(GlanceKind.Rest, GlanceKind.Training, GlanceKind.Rest), week.take(3).map { it.lines.single().kind })
    }

    @Test
    fun withoutAPlanNothingIsPlanned() {
        assertEquals(listOf("Niets gepland"), core.glance(today).lines.map { it.text })
        assertNotNull(core.logs.save(core.logs.blank(today).named("Thuis")))
        assertEquals(GlanceKind.Done, core.glance(today).lines.single().kind)
    }
}
