package app.cadans

import app.cadans.app.AppCore
import app.cadans.coach.InsightKind
import app.cadans.coach.Topic
import app.cadans.health.Comparison
import app.cadans.health.PatternKind
import app.cadans.model.CoachPermission
import app.cadans.model.Meal
import app.cadans.model.Nutrient
import app.cadans.model.SetEntry
import app.cadans.model.SleepNight
import app.cadans.model.Workout
import app.cadans.model.WorkoutExercise
import app.cadans.store.Days
import app.cadans.store.Shelves
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The coach compares days with each other, and stays silent when there is nothing to tell. */
class PatternTest {
    private val now = TestNow()
    private val today = now.today()
    private val shelves = Shelves(now)
    private val core: AppCore = core(now).apply { profiles.save(lifter()) }

    /**
     * Sixty days with a training every other day. A short night is one of 5 h 30, a long one takes 8 hours.
     * [weaker] is the part of the weight that is lost after a short night, and [longer] the minutes a training adds to the next night.
     */
    private fun live(weaker: Double = 0.0, longer: Int = 0, hungrier: Double = 0.0, tired: Boolean = false, days: Int = 60) {
        val random = Random(4)
        val noon = 12 * 3_600_000L
        val banana = core.nutrition.search("banana").first()
        val perGram = checkNotNull(banana.per100g[Nutrient.Energy]) / 100
        for (back in days downTo 1) {
            val day = Days.shift(today, -back)
            val trainedBefore = (back + 1) % 2 == 0
            val short = random.nextInt(3) == 0
            val minutes = (if (short) 330 else 480) + random.nextInt(-15, 15) + if (trainedBefore) longer else 0
            val woke = now.startOf(day) + 7 * 3_600_000L
            core.store.save(shelves.nights, SleepNight("n$back", day, woke - minutes * 60_000L, woke, minutes))
            if (back % 2 == 0) {
                val kg = 80 * (1 + (60 - back) * 0.0005) * (if (short) 1 - weaker else 1.0) * (1 + random.nextDouble(-0.01, 0.01))
                val start = now.startOf(day) + noon + 5 * 3_600_000L
                core.store.save(shelves.workouts, Workout("w$back", "Push", start, start + 3_600_000L, exercises = listOf(WorkoutExercise("e$back", "bench-press", "Bench press", sets = List(3) { SetEntry("s$back$it", weightKg = kg, reps = 8, done = true) }))))
            }
            if (tired) core.health.saveCheckIn(day, if (short) random.nextInt(1, 4) else random.nextInt(3, 6), 3, 3, 3, "")
            if (hungrier > 0) core.nutrition.log(banana, (2200 + (if (short) hungrier else 0.0) + random.nextInt(-150, 150)) / perGram, Meal.Lunch, day)
        }
    }

    private fun of(kind: PatternKind): Comparison = core.patterns.comparisons().first { it.kind == kind }

    @Test
    fun aShortNightThatCostsStrengthIsFound() {
        live(weaker = 0.06)
        val found = assertNotNull(of(PatternKind.SleepAndTraining).pattern)
        assertTrue(found.cut in 330.0..480.0, "${found.cut}")
        assertEquals(6.0, found.high - found.low, 1.5)
        assertTrue(found.lowDays >= 6 && found.highDays > found.lowDays)
        val sentence = core.texts().title(found)
        assertTrue(sentence.startsWith("After a night of less than ") && sentence.endsWith("% less in training."), sentence)
        assertEquals("Less than ${core.texts().duration(found.cut.toInt())}", core.texts().side(found, high = false))
        assertEquals(PatternKind.SleepAndTraining, core.patterns.comparisons().first().kind, "What was found comes first")
    }

    @Test
    fun withoutAnyDifferenceNothingIsSaid() {
        live(hungrier = 1.0, tired = false)
        for (comparison in core.patterns.comparisons()) assertNull(comparison.pattern, "${comparison.kind}")
        val training = of(PatternKind.SleepAndTraining)
        assertTrue(training.enough)
        assertEquals("Nothing stands out over ${training.days} days", core.texts().state(training))
        assertTrue(core.coach.insights().none { it.kind == InsightKind.Together })
    }

    @Test
    fun threeWeeksAreNeeded() {
        live(weaker = 0.2, days = 30)
        val training = of(PatternKind.SleepAndTraining)
        assertEquals(15, training.days)
        assertFalse(training.enough)
        assertNull(training.pattern)
        assertEquals("15 of the 21 days that are needed", core.texts().state(training))
        assertTrue(core(now).patterns.comparisons().all { it.days == 0 && it.pattern == null })
    }

    @Test
    fun eatingFeelingAndTheNightAfterCountToo() {
        live(longer = 45, hungrier = 400.0, tired = true)
        val t = core.texts()
        val food = assertNotNull(of(PatternKind.SleepAndFood).pattern)
        assertEquals(400.0, food.low - food.high, 80.0)
        assertTrue(Regex("After a night of less than .* you eat \\d+ kcal more\\.").matches(t.title(food)), t.title(food))
        assertTrue(t.title(assertNotNull(of(PatternKind.SleepAndEnergy).pattern)).endsWith("you have less energy."))
        val night = of(PatternKind.TrainingAndSleep)
        night.pattern?.let { assertTrue(it.high > it.low && t.title(it).startsWith("After a day with training you sleep")) }
        assertEquals("With training", t.side(food.copy(kind = PatternKind.TrainingAndSleep), high = true))
    }

    @Test
    fun aMinorSeesNothingAboutEnergyInFood() {
        core.profiles.save(lifter().copy(birthDate = Days.shift(today, -365 * 16)))
        live(hungrier = 400.0)
        assertTrue(core.patterns.comparisons().none { it.kind == PatternKind.SleepAndFood || it.kind == PatternKind.FoodAndTraining })
    }

    @Test
    fun theCoachOnlyUsesWhatItMaySee() {
        live(weaker = 0.06)
        assertTrue(core.coach.insights().none { it.kind == InsightKind.Together })
        assertEquals(1, core.talk.ask(Topic.Together).lines.size)
        core.profiles.setPermission(CoachPermission.Sleep, true)
        assertTrue(core.coach.insights().none { it.kind == InsightKind.Together }, "Training is not allowed yet")
        core.profiles.setPermission(CoachPermission.Training, true)
        val insight = core.coach.insights().single { it.kind == InsightKind.Together }
        val t = core.texts()
        assertTrue(t.title(insight).startsWith("After a night of less than"))
        assertEquals(4, insight.facts.size)
        assertTrue(t.label(insight.facts[0]).startsWith("Less than") && t.label(insight.facts[1]).endsWith("or more"))
        assertTrue(t.value(insight.facts[0]).endsWith("%"))
        assertEquals(t.title(insight), core.talk.ask("Heeft mijn slaap invloed op mijn training?").lines.first())
        assertEquals(Topic.Together, core.talk.ask("wat hangt er samen bij mij").topic)
    }
}
