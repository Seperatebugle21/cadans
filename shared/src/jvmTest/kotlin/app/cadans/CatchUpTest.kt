package app.cadans

import app.cadans.app.AppCore
import app.cadans.app.Reminder
import app.cadans.model.ActivityType
import app.cadans.model.CoachPermission
import app.cadans.model.Muscle
import app.cadans.model.Routine
import app.cadans.model.Schedule
import app.cadans.store.Days
import app.cadans.training.PlannedState
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A training that somebody missed finds another day in the same week, and the others make room when that gives more rest. */
class CatchUpTest {
    private val now = TestNow()
    private val monday = Days.startOfWeek(now.today()).let { Days.shift(it, 7) }
    private val core = core(now).apply {
        profiles.save(lifter())
        profiles.setPermission(CoachPermission.Training, true)
    }
    private val training = core.training

    private fun day(number: Int): LocalDate = Days.shift(monday, number - 1)

    /** To [number] of the week, 1 for Monday, at ten in the morning. */
    private fun goTo(number: Int, minute: Int = 600) {
        now.time = now.at(day(number), minute)
    }

    private fun routine(name: String, muscle: Muscle, vararg days: Int): Routine {
        val exercises = training.exercises().filter { it.primary == listOf(muscle) }.take(2)
        return training.newRoutine(name).copy(exercises = exercises.map(training::planned), schedule = Schedule(monday, days.toSet())).also(training::saveRoutine)
    }

    private fun AppCore.week() = training.plannedWeek().flatMap { it.trainings }.map { "${it.day.toEpochDays() - monday.toEpochDays() + 1} ${it.routine.name} ${it.state}" }

    private fun train(routine: Routine) {
        val workout = training.start(training.routine(routine.id), "Test")
        now.time += 45 * 60_000L
        training.finish(workout.copy(exercises = workout.exercises.map { e -> e.copy(sets = e.sets.map { it.copy(done = true, weightKg = 40.0, reps = 8) }) }), 6)
    }

    @Test
    fun aFreeDayComesFirstAndNothingElseMoves() {
        val push = routine("Push", Muscle.Chest, 1)
        routine("Pull", Muscle.Lats, 3)
        routine("Legs", Muscle.Quads, 5)
        goTo(1)
        assertNull(training.catchUp(), "It is still open today")
        goTo(2)
        val found = assertNotNull(training.catchUp())
        assertEquals(day(2), found.day)
        assertTrue(found.moves.isEmpty() && !found.tight)
        assertEquals((2..7).map(::day), found.days)
        val t = core.texts()
        assertEquals(listOf("Missed: Push", "You can still do it today."), listOf(t.missed(found), t.fits(found)))
        assertEquals(listOf("The rest of your week stays as it is."), t.about(found))

        training.accept(found)
        assertEquals(listOf("2 Push Open", "3 Pull Coming", "5 Legs Coming"), core.week())
        assertNull(training.catchUp())
        assertEquals("Push", training.nextRoutine()?.name)
        assertTrue(training.isRearranged())
        assertTrue("first planned on Monday" in t.about(core.dayPlan(day(2)).trainings.single()))
        assertEquals("Push is planned for today and still open.", core.reminders.message(Reminder.Training, day(2), t))
        assertFalse(core.reminders.falls(Reminder.Training, day(4)))

        train(push)
        assertEquals(listOf("2 Push Done", "3 Pull Coming", "5 Legs Coming"), core.week())
        assertFalse(training.isRearranged(), "What is done stays")
        assertNull(training.catchUp())
        goTo(8)
        assertEquals(listOf("8 Push Open", "10 Pull Coming", "12 Legs Coming"), core.week(), "Next week is the usual one")
    }

    @Test
    fun theOthersMakeRoomWhenTheSameMusclesNeedRest() {
        val one = routine("One", Muscle.Chest, 1)
        routine("Two", Muscle.Chest, 3)
        routine("Three", Muscle.Chest, 5)
        goTo(2)
        val found = assertNotNull(training.catchUp())
        assertEquals(day(2), found.day)
        assertEquals(listOf("Two" to day(4), "Three" to day(6)), found.moves.map { it.training.routine.name to it.to })
        assertFalse(found.tight)
        assertEquals(listOf("Two moves to Thursday.", "Three moves to Saturday."), core.texts().about(found))
        training.accept(found)
        assertEquals(listOf("2 One Open", "4 Two Coming", "6 Three Coming"), core.week())

        // Missed again: then it goes on from there.
        goTo(3)
        assertEquals(listOf("2 One Missed", "4 Two Coming", "6 Three Coming"), core.week())
        val again = assertNotNull(training.catchUp())
        assertEquals(one.id, again.missed.routine.id)
        training.accept(again)
        assertEquals(3, core.week().size)
        assertTrue(core.week().none { "Missed" in it }, "${core.week()}")

        training.putBack()
        assertEquals(listOf("1 One Missed", "3 Two Open", "5 Three Coming"), core.week())
        assertFalse(training.isRearranged())
    }

    @Test
    fun somebodyCanChooseAnotherDayOrLetItGo() {
        val push = routine("Push", Muscle.Chest, 1)
        routine("Bench", Muscle.Chest, 4)
        goTo(2)
        val chosen = assertNotNull(training.catchUp(push.id, day(1), day(5)))
        assertEquals(day(5), chosen.day)
        assertTrue(chosen.tight || chosen.moves.isNotEmpty())
        val onTop = assertNotNull(training.catchUp(push.id, day(1), day(4)))
        assertEquals(day(4), onTop.day)
        assertNull(training.catchUp(push.id, day(4), null), "That one was not missed")
        assertEquals(training.catchUp(), training.catchUp(push.id, day(1), day(1)), "A day that is over, such as just after midnight")

        training.skip(push.id, day(1))
        assertNull(training.catchUp())
        training.unskip(push.id, day(1))
        assertNotNull(training.catchUp())
    }

    @Test
    fun aFullWeekSaysThatItDoesNotFitAnyMore() {
        for (day in 1..6) routine("Day $day", Muscle.Chest, day)
        goTo(6)
        for (day in 2..5) training.skip(training.routines().first { it.name == "Day $day" }.id, day(day))
        val found = assertNotNull(training.catchUp())
        // Sunday is free, but on Monday the same muscles work again.
        assertNull(found.day)
        assertEquals(listOf("No day with enough rest is left this week.", "Then letting it go is better. Do you want to do it anyway? Choose a day yourself."), core.texts().about(found))
        training.accept(found)
        assertFalse(training.isRearranged(), "Nothing happens without a day")
        val anyway = assertNotNull(training.catchUp(found.missed.routine.id, day(1), day(7)))
        assertEquals(day(7), anyway.day)
        assertTrue(anyway.tight)
    }

    @Test
    fun whatSomebodyDidOnTheirOwnDayIsNotAskedAgain() {
        val push = routine("Push", Muscle.Chest, 1)
        val pull = routine("Pull", Muscle.Lats, 2)
        goTo(3)
        train(push)
        assertEquals(pull.id, training.catchUp()?.missed?.routine?.id)
        // Moved ahead, and then done on the day itself after all.
        val found = assertNotNull(training.catchUp(pull.id, day(2), day(5)))
        training.accept(found)
        goTo(4)
        train(pull)
        assertEquals(listOf("1 Push Missed", "3 Push Done", "4 Pull Done"), core.week())
        assertNull(training.catchUp())
    }

    @Test
    fun lateInTheEveningItIsForTomorrow() {
        routine("Push", Muscle.Chest, 1)
        goTo(2, 22 * 60)
        assertEquals(day(3), training.catchUp()?.day)
    }

    @Test
    fun trainingsThatWaitByThemselvesAreNeverMissedAndStayWhereTheyAre() {
        val waits = routine("Waits", Muscle.Lats).copy(schedule = Schedule(monday, everyDays = 3))
        training.saveRoutine(waits)
        goTo(3)
        assertNull(training.catchUp())
        routine("Push", Muscle.Lats, 1)
        val found = assertNotNull(training.catchUp())
        assertTrue(found.moves.isEmpty())
        assertTrue(found.day != day(3), "Something for the same muscles waits today")
    }

    @Test
    fun otherDaysForTheRoutineEndWhatWasMoved() {
        val push = routine("Push", Muscle.Chest, 1)
        goTo(2)
        training.accept(assertNotNull(training.catchUp(push.id, day(1), day(4))))
        assertEquals(listOf("4 Push Coming"), core.week())
        training.saveRoutine(training.routine(push.id)!!.let { it.copy(schedule = training.toggle(it.schedule!!, 5)) })
        assertEquals(listOf("5 Push Coming"), core.week())
        assertFalse(training.isRearranged())
    }

    @Test
    fun aProgrammeAndTheCoachFollow() {
        routine("Push", Muscle.Chest, 1)
        routine("Pull", Muscle.Lats, 2)
        goTo(3)
        val found = assertNotNull(training.catchUp())
        val day = assertNotNull(core.talk.day())
        assertTrue(day.toString().contains("Missed: Push. You can still do it today."), "$day")
        training.accept(found)
        assertEquals("Pull", training.catchUp()?.missed?.routine?.name, "One after the other")
    }

    @Test
    fun aTrainingThatAWatchRecordedTooCountsOnceInTheWeek() {
        val push = routine("Push", Muscle.Chest, 1)
        goTo(1)
        val start = now.time
        train(push)
        core.health.addActivity(ActivityType.Gym, day(1), start, 45, null, 5, "")
        core.health.addActivity(ActivityType.Walking, day(1), start + 5 * 3_600_000, 20, null, 2, "")
        assertEquals(65.0, core.weekRhythm().first().value)
        val plan = core.dayPlan(day(1))
        assertEquals(PlannedState.Done, plan.trainings.single().planned.state)
        assertEquals(listOf(ActivityType.Walking), plan.activities.map { it.type })
    }
}
