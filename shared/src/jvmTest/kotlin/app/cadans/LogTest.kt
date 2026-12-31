package app.cadans

import app.cadans.app.HealthImport
import app.cadans.app.LogDraft
import app.cadans.model.Activity
import app.cadans.model.ActivityType
import app.cadans.model.DataSource
import app.cadans.model.Muscle
import app.cadans.model.Routine
import app.cadans.model.Schedule
import app.cadans.model.Workout
import app.cadans.store.Days
import app.cadans.training.PlannedState
import app.cadans.training.RecordKind
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A training that somebody did without the app, and fills in afterwards. */
class LogTest {
    private val now = TestNow()
    private val core = core(now, TestPlatform(lang = "nl")).apply { profiles.save(lifter()) }
    private val training = core.training
    private val logs = core.logs
    private val today = now.today()

    private fun exercise(id: String) = checkNotNull(training.exercise(id))

    private fun legs(vararg weekdays: Int): Routine =
        training.newRoutine("Leg day").copy(exercises = listOf("barbell-squat", "leg-press", "plank").map { training.planned(exercise(it)) }, schedule = Schedule(Days.shift(today, -28), weekdays.toSet()).takeIf { weekdays.isNotEmpty() })
            .also(training::saveRoutine)

    private fun full(routine: Routine, day: LocalDate = today, kg: Double = 60.0): LogDraft =
        logs.of(routine, day).let { d -> d.lines.fold(d) { all, line -> all.changed(if (line.timed) line.withCount(45) else line.withCount(8).withKg(kg)) } }

    private fun save(draft: LogDraft): Workout = assertNotNull(logs.save(draft)).workout

    private fun watch(day: LocalDate, minute: Int, minutes: Int) =
        core.health.import(HealthImport(emptyList(), emptyList(), listOf(Activity("w$minute", ActivityType.Gym, day, now.at(day, minute), minutes, source = DataSource.HealthKit, externalId = "w$minute"))))

    @Test
    fun aWholeScheduleTakesOneTap() {
        val routine = legs(today.dayOfWeek.isoDayNumber)
        assertEquals(PlannedState.Open, training.plannedToday().single().state)
        assertEquals(routine.id, logs.routines(today).first().id)
        val draft = logs.of(routine, today)
        assertEquals(listOf(true, true, true), draft.lines.map { it.on })
        assertTrue(draft.lines.all { it.complete }, "There is a number everywhere, so nobody has to type")
        assertTrue(logs.ready(draft))
        val workout = save(full(routine))
        assertTrue(workout.byHand && !workout.isActive)
        assertEquals(routine.id, workout.routineId)
        assertEquals(today, now.dayOf(workout.startedAtMs))
        assertTrue(workout.workingSets > 0 && workout.minutes >= 5)
        assertEquals(PlannedState.Done, training.plannedToday().single().state)
        assertTrue(today in training.trainedDays(today, today))
        assertTrue(core.weekRhythm().sumOf { it.value } >= workout.minutes)
        assertEquals(workout, core.dayPlan(today).trainings.single().workout)
        // The next time stands there what somebody did now.
        assertEquals(listOf<Double?>(60.0, 60.0, null), logs.of(routine, today).lines.map { it.kg })
    }

    @Test
    fun onlyAPartOfAScheduleCountsToo() {
        val routine = legs(today.dayOfWeek.isoDayNumber)
        val all = full(routine)
        val workout = save(all.changed(all.lines[1].ticked(false)))
        assertEquals(listOf("barbell-squat", "plank"), workout.exercises.map { it.exerciseId })
        assertEquals(PlannedState.Done, training.plannedToday().single().state)
        // Whoever changes it later sees what was left out, and can still tick it.
        val again = logs.edit(workout)
        assertEquals(listOf("barbell-squat" to true, "plank" to true, "leg-press" to false), again.lines.map { it.exerciseId to it.on })
        val more = save(again.changed(again.lines.last().ticked(true).withCount(10).withKg(100.0)))
        assertEquals(workout.id, more.id)
        assertEquals(workout.startedAtMs, more.startedAtMs)
        assertEquals(1, training.history().size)
        assertEquals(3, training.history().single().exercises.size)
    }

    @Test
    fun somethingNewCanStayOrNot() {
        val draft = logs.blank(today).named("Thuis").changed(logs.line(exercise("pushups")).withSets(3).withCount(20)).changed(logs.line(exercise("plank")).withSets(2).withCount(60))
        val once = save(draft)
        assertTrue(logs.offers(once))
        assertEquals(emptyList(), training.ownRoutines())
        val routine = logs.keep(once)
        assertEquals("Thuis", routine.name)
        assertEquals(listOf("pushups" to 3, "plank" to 2), routine.exercises.map { it.exerciseId to it.sets })
        assertTrue(20 in routine.exercises.first().reps.low..routine.exercises.first().reps.high)
        assertEquals(true, routine.exercises.last().timed)
        assertEquals(routine.id, training.workout(once.id)?.routineId)
        assertFalse(logs.offers(training.workout(once.id)!!))
        assertEquals(1, training.history().size)
        // Next time it is one of the schedules.
        assertEquals(listOf<Int?>(20, 60), logs.of(logs.routines(today).single(), today).lines.map { it.count })
    }

    @Test
    fun aNameAloneIsEnough() {
        val name = logs.names().first()
        assertEquals("Push day", name.name)
        val plain = save(logs.blank(Days.shift(today, -1)).named("Voetbal met de buren"))
        assertEquals(0, plain.workingSets)
        assertEquals(emptyList(), plain.muscles)
        assertTrue(plain.minutes >= 1)
        assertFalse(logs.offers(plain), "Without exercises there is no schedule to make")
        val push = save(logs.blank(today).named(name.name).copy(muscles = name.muscles))
        assertEquals(setOf(Muscle.Chest, Muscle.Shoulders, Muscle.Triceps), push.muscles.toSet())
        assertEquals(2, training.weeks(1).single().workouts + if (Days.startOfWeek(today) == today) 1 else 0)
        val states = training.muscles().associateBy { it.muscle }
        assertTrue(states.getValue(Muscle.Chest).tired > 0)
        assertEquals(0.0, states.getValue(Muscle.Quads).tired)
        assertEquals(emptyList(), training.records(push))
        val t = core.texts()
        assertEquals("${t.duration(push.minutes)} · borst, schouders, triceps", t.size(push))
        assertEquals(t.duration(plain.minutes), t.size(plain))
        assertEquals(listOf("Push day", "Voetbal met de buren"), logs.before().map { it.name })
        assertFalse("Push day" in logs.names().map { it.name }, "It stands between the own ones already")
    }

    @Test
    fun exercisesSayItBetterThanPointedMuscles() {
        val draft = logs.blank(today).named("Leg day").tapped(Muscle.Quads).tapped(Muscle.Calves).tapped(Muscle.Calves)
        assertEquals(setOf(Muscle.Quads), draft.muscles)
        val with = draft.changed(logs.line(exercise("pushups")).withCount(10))
        assertFalse(with.points)
        assertEquals(emptyList(), save(with).muscles)
    }

    @Test
    fun whatIsMissingIsNotKept() {
        assertNull(logs.save(logs.blank(today)))
        assertNull(logs.save(logs.blank(Days.shift(today, 1)).named("Morgen")), "Tomorrow is not done yet")
        assertNull(logs.save(logs.blank(today).named("X").changed(logs.line(exercise("pushups")).withCount(null))))
        assertNull(logs.save(logs.blank(today).named("X").lasting(0)))
        assertNull(logs.save(logs.blank(today).named("X").lasting(301)))
        assertNotNull(logs.save(logs.blank(today).named("X").lasting(300)))
        assertEquals(1, training.history().size)
    }

    @Test
    fun setsCanDiffer() {
        val line = logs.line(exercise("barbell-squat")).withSets(3).withCount(8).withKg(60.0)
        assertFalse(line.mixed)
        assertEquals(8, line.count)
        val other = line.withSet(2, 6, 70.0)
        assertTrue(other.mixed)
        assertNull(other.count)
        assertNull(other.kg)
        assertEquals(4, other.withSets(4).sets.size)
        assertEquals(4, other.withSets(4).sets.map { it.id }.toSet().size)
        assertEquals(70.0, other.withSets(4).sets.last().weightKg)
        val t = core.texts()
        val saved = save(logs.blank(today).changed(other))
        assertEquals(2 * 8 * 60.0 + 6 * 70.0, saved.volumeKg)
        assertEquals("Training", saved.name)
        assertEquals(3, saved.workingSets)
        assertTrue("60" in t.record(training.records(save(logs.blank(today).changed(line.withKg(60.0)))).firstOrNull() ?: return))
    }

    @Test
    fun aDraftSurvivesThePhoneClosingTheApp() {
        val draft = full(legs()).tapped(Muscle.Abs).lasting(50).rated(7)
        assertEquals(draft, LogDraft.read(draft.asText()))
        assertNull(LogDraft.read("{"))
        assertNull(LogDraft.read(""))
    }

    @Test
    fun whatAWatchRecordedCountsOnce() {
        val routine = legs()
        watch(today, 9 * 60, 52)
        val workout = save(full(routine).lasting(40))
        assertEquals(52.0, core.weekRhythm().sumOf { it.value }, "The watch knows best how long it took")
        assertEquals(emptyList(), core.dayPlan(today).activities)
        // A second training that day has nothing to do with it.
        save(logs.blank(today).named("Nog iets").lasting(20))
        assertEquals(72.0, core.weekRhythm().sumOf { it.value })
        training.discard(workout.id)
        assertEquals(1, training.history().size)
        // Something else, such as a run, stays.
        core.health.addActivity(ActivityType.Running, today, now.at(today, 600), 30, null, null, "")
        assertEquals(listOf(ActivityType.Running), core.dayPlan(today).activities.map { it.type })
    }

    @Test
    fun aRecordIsOnlyCelebratedWhenNothingIsBetter() {
        val routine = legs()
        save(full(routine, Days.shift(today, -20), 60.0))
        save(full(routine, Days.shift(today, -3), 100.0))
        val late = assertNotNull(logs.save(full(routine, Days.shift(today, -10), 80.0)))
        assertTrue(late.records.any { it.kind == RecordKind.HeaviestWeight }, "On that day it was a record")
        assertEquals(emptyList(), training.toCelebrate(late), "But not any more")
        val best = assertNotNull(logs.save(full(routine, today, 110.0)))
        assertEquals(setOf("barbell-squat", "leg-press"), training.toCelebrate(best).map { it.exerciseId }.toSet())
        assertTrue(training.toCelebrate(best).all { it.kind == RecordKind.HeaviestWeight })
    }

    @Test
    fun theHourOfAFilledInTrainingSaysNothing() {
        val routine = legs()
        repeat(4) { save(full(routine, Days.shift(today, -it - 1))) }
        assertNull(training.usualMinute())
        // On another day two trainings stand one after the other.
        val day = Days.shift(today, -1)
        val second = save(logs.blank(day).named("Nog een"))
        assertEquals(5, training.history().map { it.startedAtMs }.toSet().size)
        assertEquals(day, now.dayOf(second.startedAtMs))
    }

    @Test
    fun aFilledInTrainingCanGoAndComeBack() {
        val workout = save(full(legs()))
        training.discard(workout.id)
        assertEquals(emptyList(), training.history())
        val deleted = core.trash.items().first()
        assertEquals("Leg day", deleted.title.substringBefore(","))
        core.trash.restore(deleted)
        assertEquals(workout, training.history().single())
    }

    @Test
    fun theDayOfARecordedTrainingStaysWhatItWas() {
        val running = training.start(null, "Nu")
        now.time += 30 * 60_000L
        val measured = assertNotNull(training.finish(running.copy(exercises = listOf(training.added(exercise("pushups")).let { e -> e.copy(sets = e.sets.map { it.copy(reps = 12, done = true) }) })), 6)).workout
        assertFalse(measured.byHand)
        val copy = assertNotNull(training.repeatWorkout(save(full(legs())).id))
        assertFalse(copy.byHand, "Whoever does it again now is measured")
    }
}
