package app.cadans

import app.cadans.model.Routine
import app.cadans.model.Schedule
import app.cadans.store.Days
import app.cadans.training.PlannedState
import app.cadans.training.Planner
import app.cadans.training.Planner.Past
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlannerTest {
    private val monday = Days.of(2026, 12, 21)
    private fun day(offset: Int): LocalDate = Days.shift(monday, offset)
    private fun routine(schedule: Schedule?) = Routine("r", "Legs", schedule = schedule)

    /** The two weeks from [monday] as day offset to state. */
    private fun plan(schedule: Schedule?, past: Past, today: Int, days: Int = 13) =
        Planner.plan(routine(schedule), past, monday, day(days), day(today)).map { (it.day.toEpochDays() - monday.toEpochDays()).toInt() to it.state }

    @Test
    fun fixedDaysPassWhetherOrNotSomebodyTrained() {
        val mondayAndThursday = Schedule(monday, weekdays = setOf(1, 4))
        assertEquals(
            listOf(0 to PlannedState.Missed, 3 to PlannedState.Open, 7 to PlannedState.Coming, 10 to PlannedState.Coming),
            plan(mondayAndThursday, Past(), today = 3),
        )
        assertEquals(
            listOf(0 to PlannedState.Done, 3 to PlannedState.Skipped, 7 to PlannedState.Coming, 10 to PlannedState.Coming),
            plan(mondayAndThursday, Past(done = setOf(day(0)), skipped = setOf(day(3))), today = 3),
        )
    }

    @Test
    fun trainingOnAnotherDayCountsThere() =
        assertEquals(listOf(0 to PlannedState.Missed, 1 to PlannedState.Done), plan(Schedule(monday, setOf(1)), Past(done = setOf(day(1))), today = 1, days = 6))

    @Test
    fun everySoManyDaysCountsFromTheLastTime() {
        val everyThird = Schedule(monday, everyDays = 3)
        assertEquals(listOf(0 to PlannedState.Open, 3 to PlannedState.Coming, 6 to PlannedState.Coming), plan(everyThird, Past(), today = 0, days = 6))
        assertEquals(listOf(0 to PlannedState.Done, 3 to PlannedState.Coming, 6 to PlannedState.Coming), plan(everyThird, Past(done = setOf(day(0))), today = 0, days = 6))
        // A day late moves everything after it along.
        assertEquals(listOf(0 to PlannedState.Done, 4 to PlannedState.Open, 7 to PlannedState.Coming), plan(everyThird, Past(done = setOf(day(0))), today = 4, days = 8))
        // Skipping starts the counting again.
        assertEquals(listOf(0 to PlannedState.Done, 4 to PlannedState.Skipped, 7 to PlannedState.Coming), plan(everyThird, Past(setOf(day(0)), setOf(day(4))), today = 4, days = 8))
    }

    @Test
    fun whatHappenedBeforeThePlanDoesNotMoveIt() =
        assertEquals(listOf(2 to PlannedState.Coming, 7 to PlannedState.Coming), plan(Schedule(day(2), everyDays = 5), Past(done = setOf(day(-1))), today = 0, days = 8))

    @Test
    fun withoutDaysNothingIsPlanned() {
        for (schedule in listOf(null, Schedule(monday))) {
            assertTrue(plan(schedule, Past(), today = 0).isEmpty())
            assertFalse(Planner.remind(routine(schedule), Past(), monday))
        }
        assertTrue(plan(Schedule(day(20), setOf(1)), Past(), today = 0).isEmpty(), "not before the first day")
    }

    @Test
    fun aReminderStopsWhenItIsDoneSkippedOrIgnoredForDays() {
        val fixed = routine(Schedule(monday, setOf(1, 4)))
        assertTrue(Planner.remind(fixed, Past(), monday))
        assertFalse(Planner.remind(fixed, Past(), day(1)))
        assertFalse(Planner.remind(fixed, Past(done = setOf(monday)), monday))
        assertFalse(Planner.remind(fixed, Past(skipped = setOf(monday)), monday))

        val every = routine(Schedule(monday, everyDays = 2))
        assertEquals(listOf(true, true, true, false, false), (0..4).map { Planner.remind(every, Past(), day(it)) })
        assertEquals(listOf(false, false, true, true, true, false), (0..5).map { Planner.remind(every, Past(done = setOf(monday)), day(it)) })
    }
}
