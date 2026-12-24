package app.cadans

import app.cadans.app.Reminder
import app.cadans.model.ActivityType
import app.cadans.model.Goal
import app.cadans.model.GoalType
import app.cadans.model.Meal
import app.cadans.model.Metric
import app.cadans.model.Muscle
import app.cadans.model.Schedule
import app.cadans.store.Days
import app.cadans.training.CountedMove
import app.cadans.training.PlannedState
import kotlinx.datetime.isoDayNumber
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Reminders, the trash, the week overview and the small helpers the screens lean on. */
class EverydayTest {
    @Test
    fun theCameraKnowsWhatSomebodyTypedForAChallenge() {
        val training = core().training
        for (word in listOf("Push-ups", " push-ups ", "Pompes")) assertEquals(CountedMove.PushUp, training.moveFor(word), word)
        assertEquals(CountedMove.Squat, training.moveFor("Squats"))
        for (word in listOf("", "ab", "Stretching", "Reading")) assertNull(training.moveFor(word), word)
    }

    @Test
    fun exercisesAreFoundByNameFirstAndAlsoByMuscleKindAndEnglishName() {
        val training = core(platform = TestPlatform().apply { lang = "nl" }).training
        fun ids(text: String, muscle: Muscle? = null) = training.findExercises(text, muscle, null).map { it.id }
        assertEquals(training.exercises().size, ids("").size)
        assertEquals("barbell-bench-press-medium-grip", ids("bankdrukken").first())
        assertTrue("barbell-bench-press-medium-grip" in ids("bench press"), "The English name also works in Dutch")
        assertTrue("downward-facing-dog" in ids("yoga") && "pilates-hundred" in ids("pilates"))
        assertTrue(training.findExercises("borst", null, null).any { it.primary == listOf(Muscle.Chest) }, "The muscle in the language of the app")
        assertTrue(training.findExercises("rekken borst", Muscle.Chest, null).all { Muscle.Chest in it.primary })
        // Everybody says "bicycle crunches", and the list that we started from calls it an air bike.
        listOf("bicycle crunches", "bicycle crunch", "Bicycle-crunches", "air bike").forEach { assertEquals("air-bike", ids(it).first(), it) }
        assertEquals("air-bike", training.named("bicycle crunches")?.id)
        val rows = training.findExercises("push up", null, null)
        val last = rows.indexOfLast { "push up" in it.name.lowercase().replace('-', ' ') }
        assertTrue(rows.take(last + 1).all { "push" in it.name.lowercase() }, "Names with the words come before the rest")
        val own = training.createExercise("Push-up van oma", null, listOf(Muscle.Chest), emptyList(), false, false)
        assertEquals(own.id, ids("push up").first())
        assertEquals(own.id, training.named("van oma")?.id)
        training.deleteExercise(own.id)
        assertNull(training.named("van oma"))
        assertNull(training.named("borst en rug"), "Only a name says which exercise is meant")
        assertTrue(ids("zzzz").isEmpty())
    }

    @Test
    fun soundsAreOnUntilSomebodyTurnsThemOff() {
        val platform = TestPlatform()
        fun training() = core(platform = platform).training
        assertTrue(training().hasSounds)
        training().hasSounds = false
        assertFalse(training().hasSounds, "Also after a new start")
        training().hasSounds = true
        assertTrue(training().sounds.value)
    }

    @Test
    fun remindersAreOffUntilSetAndSurviveOnlyValidTimes() {
        val core = core()
        for (kind in Reminder.entries) {
            // Who joins a challenge asked for this one. Without a challenge it never comes.
            assertEquals(if (kind == Reminder.Challenge) 19 * 60 + 30 else null, core.reminders.time(kind))
            assertFalse(core.reminders.due(kind))
        }
        core.reminders.set(Reminder.Challenge, null)
        assertNull(core.reminders.time(Reminder.Challenge), "It stays off")
        core.reminders.set(Reminder.Food, 1230)
        assertEquals(1230, core.reminders.time(Reminder.Food))
        assertFailsWith<IllegalArgumentException> { core.reminders.set(Reminder.Food, 1440) }
        core.reminders.set(Reminder.Food, null)
        assertNull(core.reminders.time(Reminder.Food))
    }

    @Test
    fun aReminderIsNotDueOnceItsTaskIsDone() {
        val now = TestNow()
        val core = core(now).apply { profiles.save(lifter()) }
        val today = now.today()
        val daily = Reminder.entries - Reminder.Week - Reminder.Challenge
        daily.forEach { core.reminders.set(it, 600) }
        assertTrue(daily.all(core.reminders::due))

        core.health.saveCheckIn(today, 4, 4, 4, 4, "")
        assertFalse(core.reminders.due(Reminder.CheckIn))
        core.nutrition.log(core.nutrition.search("banana").first(), 100.0, Meal.Snack, today)
        assertFalse(core.reminders.due(Reminder.Food))

        val workout = core.training.start(null, "Test")
        assertFalse(core.reminders.due(Reminder.Training), "not while training")
        core.training.finish(workout.copy(exercises = listOf(doneExercise(core))), 6)
        assertFalse(core.reminders.due(Reminder.Training), "not after training")

        now.advanceDays(1)
        assertTrue(daily.all(core.reminders::due), "everything is due again tomorrow")
    }

    @Test
    fun theTrainingReminderFollowsThePlan() {
        val now = TestNow()
        val core = core(now).apply { profiles.save(lifter()) }
        val training = core.training
        val today = now.today()
        val push = training.newRoutine("Push").copy(exercises = listOf(training.planned(training.exercises().first())))
        val pull = push.copy(id = "pull", name = "Pull")
        training.saveRoutine(push.copy(schedule = Schedule(today, setOf(today.dayOfWeek.isoDayNumber))))
        training.saveRoutine(pull.copy(schedule = Schedule(Days.shift(today, 1), everyDays = 3)))
        core.reminders.set(Reminder.Training, 1020)

        assertTrue(core.reminders.due(Reminder.Training))
        assertEquals("Push is planned for today and still open.", core.reminders.message(Reminder.Training, today, core.texts()))
        assertEquals("Pull is planned for today and still open.", core.reminders.message(Reminder.Training, Days.shift(today, 1), core.texts()))
        assertFalse(core.reminders.falls(Reminder.Training, Days.shift(today, 5)))
        assertEquals(listOf("Push"), training.plannedToday().map { it.routine.name })
        assertEquals("Push", training.nextRoutine()?.name)

        training.skip(push.id, today)
        assertFalse(core.reminders.due(Reminder.Training), "not after skipping")
        assertEquals("Pull", training.nextRoutine()?.name)
        training.unskip(push.id, today)
        assertTrue(core.reminders.due(Reminder.Training))
        // Doing and undoing a skip more than once keeps working.
        training.skip(push.id, today)
        assertEquals(PlannedState.Skipped, training.plannedToday().single().state)
        training.unskip(push.id, today)

        val workout = training.start(training.routine(push.id), "Test")
        assertFalse(core.reminders.due(Reminder.Training), "not while training")
        training.finish(workout.copy(exercises = listOf(doneExercise(core))), 6)
        assertFalse(core.reminders.due(Reminder.Training), "not after training")
        assertEquals(PlannedState.Done, training.plannedToday().single().state)

        now.advanceDays(1)
        assertTrue(core.reminders.due(Reminder.Training), "the next one is planned for tomorrow")
        now.advanceDays(4)
        assertFalse(core.reminders.due(Reminder.Training), "no nagging after days without an answer")
        assertEquals(listOf("Pull" to PlannedState.Open), training.plannedToday().map { it.routine.name to it.state })
    }

    @Test
    fun theFirstReminderTimeFollowsWhenSomebodyUsuallyTrains() {
        val now = TestNow()
        val core = core(now).apply { profiles.save(lifter()) }
        assertEquals(17 * 60, core.reminders.suggested(Reminder.Training))
        now.time += 13 * 3_600_000
        repeat(5) {
            val workout = core.training.start(null, "Test")
            now.time += 3_600_000
            core.training.finish(workout.copy(exercises = listOf(doneExercise(core))), 6)
            now.advanceDays(1)
            now.time -= 3_600_000
        }
        val usual = now.minuteOfDay(now.time)
        assertEquals((usual + 60) / 15 * 15, core.reminders.suggested(Reminder.Training))
        assertEquals(20 * 60, core.reminders.suggested(Reminder.Food))
    }

    private fun doneExercise(core: app.cadans.app.AppCore) = core.training.added(core.training.exercises().first { it.primary.contains(Muscle.Chest) })
        .let { e -> e.copy(sets = e.sets.map { it.copy(weightKg = 60.0, reps = 8, done = true) }) }

    @Test
    fun theTrashShowsReadableNamesAndGivesItemsBack() {
        val now = TestNow()
        val core = core(now).apply { profiles.save(lifter()) }
        val today = now.today()
        val banana = core.nutrition.search("banana").first()
        val log = core.nutrition.log(banana, 100.0, Meal.Snack, today)
        core.health.add(Metric.Weight, 77.5, today)
        val weight = assertNotNull(core.health.latest(Metric.Weight))
        core.nutrition.delete(log.id)
        core.health.delete(weight.id)

        val items = core.trash.items()
        assertEquals(2, items.size)
        assertTrue(items.any { it.title.startsWith(banana.name) })
        assertTrue(items.any { it.title.startsWith("77.5 kg") }, items.toString())
        assertTrue(items.all { it.kind.isNotBlank() && it.deletedAtMs == now.time })

        items.forEach(core.trash::restore)
        assertTrue(core.trash.items().isEmpty())
        assertEquals(log.id, core.nutrition.logs(today).single().id)
        assertEquals(77.5, core.health.latest(Metric.Weight)?.value)
    }

    @Test
    fun theWeekRhythmAddsTrainingAndMovementPerDayFromMonday() {
        val now = TestNow() // a Wednesday
        val core = core(now).apply { profiles.save(lifter()) }
        val today = now.today()
        val monday = Days.startOfWeek(today)
        core.health.addActivity(ActivityType.Running, monday, now.at(monday, 480), 30, 5000.0, 5, "")
        core.health.addActivity(ActivityType.Walking, monday, now.at(monday, 1100), 20, null, 2, "")
        core.health.addActivity(ActivityType.Running, Days.shift(monday, -1), now.at(Days.shift(monday, -1), 480), 90, null, 5, "")
        val workout = core.training.start(null, "Test")
        now.time += 45 * 60_000L
        core.training.finish(workout.copy(exercises = listOf(doneExercise(core))), 6)

        val week = core.weekRhythm()
        assertEquals((0..6).map { Days.shift(monday, it) }, week.map { it.day })
        assertEquals(listOf(50.0, 0.0, 45.0, 0.0, 0.0, 0.0, 0.0), week.map { it.value })
    }

    @Test
    fun aStarterPlanIsOfferedOnlyToPeopleWhoLift() {
        val core = core()
        assertNull(core.starterPlan(), "no profile yet")
        core.profiles.save(lifter().copy(trainingDaysPerWeek = 3))
        assertEquals(3, assertNotNull(core.starterPlan()).routines.size)
        core.profiles.save(lifter().copy(goals = listOf(Goal(GoalType.SleepBetter)), activities = listOf(ActivityType.Running)))
        assertNull(core.starterPlan())
    }

    @Test
    fun everyMetricHasLimitsThatAcceptNormalValuesAndRefuseTypingMistakes() {
        val core = core()
        val normal = mapOf(
            Metric.Weight to 76.4, Metric.BodyFat to 18.0, Metric.Waist to 84.0, Metric.Hip to 98.0, Metric.Chest to 102.0, Metric.Arm to 35.0,
            Metric.Thigh to 58.0, Metric.RestingHeartRate to 56.0, Metric.HeartRateVariability to 60.0, Metric.Steps to 9000.0,
            Metric.ActiveMinutes to 45.0, Metric.ActiveEnergy to 500.0, Metric.Vo2Max to 48.0,
        )
        assertEquals(Metric.entries.toSet(), normal.keys)
        normal.forEach { (metric, value) ->
            assertTrue(value in core.health.sensible(metric), "$metric $value")
            assertFalse(value * 1000 in core.health.sensible(metric), "$metric ${value * 1000}")
        }
        assertFalse(764.0 in core.health.sensible(Metric.Weight))
    }

    @Test
    fun aTimeOfDayStaysTheSameWhenTheClocksChange() {
        val now = TestNow()
        for (day in listOf(Days.of(2026, 10, 25), Days.of(2027, 3, 28), Days.of(2026, 7, 1))) {
            for (minute in listOf(0, 60, 480, 1439)) {
                val at = now.at(day, minute)
                assertEquals(day, now.dayOf(at))
                assertEquals(minute, now.minuteOfDay(at))
            }
        }
    }
}
