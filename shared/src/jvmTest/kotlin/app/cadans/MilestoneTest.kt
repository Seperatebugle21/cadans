package app.cadans

import app.cadans.app.AppCore
import app.cadans.app.MilestoneBook.Problem
import app.cadans.app.MilestonePace
import app.cadans.app.Reminder
import app.cadans.app.postCards
import app.cadans.home.HomeCard
import app.cadans.model.ActivityType
import app.cadans.model.Metric
import app.cadans.model.MilestoneKind
import app.cadans.model.SetEntry
import app.cadans.social.CardKind
import app.cadans.store.Days
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MilestoneTest {
    private val now = TestNow()
    private val core = core(now).apply { profiles.save(lifter()) }
    private val book = core.milestones
    private val today get() = now.today()
    private fun ahead(days: Int) = Days.shift(today, days)

    private fun AppCore.lift(kg: Double, reps: Int = 5) {
        val bench = training.exercises().first { it.name == "Barbell Bench Press" }
        val entry = training.added(bench).copy(sets = listOf(SetEntry("s$kg", weightKg = kg, reps = reps, done = true)))
        val workout = training.start(null, "Push")
        now.time += 3_600_000
        training.finish(workout.copy(exercises = listOf(entry)), 7)
    }

    private fun AppCore.run(km: Double) = health.addActivity(ActivityType.Running, today, now.ms(), 30, km * 1000, 5, "")

    @Test
    fun aWeightMovesFromWhereItBeganToTheTarget() {
        core.health.add(Metric.Weight, 80.0, today)
        assertNull(book.addWeight(76.0, ahead(70)))
        assertEquals(MilestonePace.OnCourse, book.all().single().pace)
        now.advanceDays(35)
        assertEquals(MilestonePace.Behind, book.all().single().pace)
        core.health.add(Metric.Weight, 78.0, today)
        val half = book.all().single()
        assertEquals(0.5, half.share)
        assertEquals(MilestonePace.OnCourse, half.pace)
        now.advanceDays(20)
        core.health.add(Metric.Weight, 75.9, today)
        val day = today
        now.advanceDays(30)
        core.health.add(Metric.Weight, 77.0, today)
        assertEquals(day, book.all().single().reachedOn, "Reached is reached, also when the weight comes back")
        assertEquals("Body weight, 76 kg", core.texts().title(book.all().single().milestone))
        assertTrue(core.texts().status(book.all().single()).startsWith("Reached on "))
    }

    @Test
    fun unhealthyWeightGoalsAreRefused() {
        core.health.add(Metric.Weight, 80.0, today)
        assertEquals(Problem.TooFast, book.addWeight(70.0, ahead(30)))
        assertEquals(Problem.TooLight, book.addWeight(55.0, null))
        assertEquals(Problem.AlreadyThere, book.addWeight(80.0, null))
        assertEquals(Problem.Number, book.addWeight(8.0, null))
        assertEquals(Problem.PastDay, book.addWeight(79.0, today))
        core.profiles.save(lifter().copy(pregnantOrNursing = true))
        assertEquals(Problem.NotNow, book.addWeight(78.0, null))
        assertFalse(book.any())

        core.profiles.save(lifter().copy(birthDate = ahead(-365 * 16)))
        assertFalse(MilestoneKind.Weight in book.kinds())
        assertEquals(Problem.NotForMinors, book.addWeight(79.0, null))
    }

    @Test
    fun aLiftCountsOnlyWhatWasLiftedSinceItWasSet() {
        val bench = core.training.exercises().first { it.name == "Barbell Bench Press" }
        core.lift(80.0)
        assertEquals(Problem.AlreadyThere, book.addLift(bench, 80.0, null))
        assertNull(book.addLift(bench, 100.0, null))
        assertEquals(0.0, book.all().single().share)
        now.advanceDays(7)
        core.lift(90.0)
        assertEquals(0.5, book.all().single().share)
        core.lift(100.0)
        assertEquals(MilestonePace.Reached, book.all().single().pace)
        assertEquals("Barbell Bench Press, 100 kg", core.texts().title(book.all().single().milestone))
    }

    @Test
    fun aDistanceHasToBeDoneInOneGoAndCanComeTooLate() {
        core.run(5.0)
        assertNull(book.addDistance(ActivityType.Running, 10_000.0, ahead(20)))
        now.advanceDays(1)
        core.run(6.0)
        core.run(6.0)
        assertEquals(0.2, book.all().single().share, 1e-9)
        now.advanceDays(30)
        assertEquals(MilestonePace.Late, book.all().single().pace)
        assertEquals("Running, 10 km", core.texts().title(book.all().single().milestone))
        book.delete(book.all().single().milestone.id)
        assertTrue(book.all().isEmpty())
        val deleted = core.trash.items().first { it.collection == "milestone" }
        assertEquals("Running, 10 km", deleted.title)
        core.trash.restore(deleted)
        assertEquals(1, book.all().size)
    }

    @Test
    fun theCardAppearsWithTheFirstMilestone() {
        assertFalse(HomeCard.Milestones in core.homeCards(workoutActive = false, coachHasNews = false))
        assertFalse(HomeCard.Milestones in core.homeArrangement().order)
        book.addDistance(ActivityType.Cycling, 100_000.0, null)
        assertTrue(HomeCard.Milestones in core.homeCards(workoutActive = false, coachHasNews = false))
        core.profiles.saveHomeLayout(listOf(HomeCard.Water), emptySet())
        assertTrue(HomeCard.Milestones in core.homeArrangement().order)
        assertEquals(MilestonePace.NoData, book.all().single().pace)
    }

    @Test
    fun waterStopsAtTheGoalAndTheWeekComesOnSunday() {
        core.reminders.set(Reminder.Water, 900)
        assertTrue(core.reminders.due(Reminder.Water))
        core.nutrition.addWater(core.profiles.target().waterMl, today)
        assertFalse(core.reminders.due(Reminder.Water))
        core.reminders.set(Reminder.Week, 1140)
        val days = (0..6).count {
            now.advanceDays(1)
            core.reminders.due(Reminder.Week)
        }
        assertEquals(1, days)
    }

    @Test
    fun whatCanGoWithAPostNeverHoldsBodyWeight() {
        core.lift(80.0)
        core.health.add(Metric.Weight, 76.4, today)
        book.addWeight(76.0, null)
        now.advanceDays(20)
        core.health.add(Metric.Weight, 75.0, today)
        book.addDistance(ActivityType.Running, 10_000.0, null)
        core.lift(85.0, 3)
        now.advanceDays(1)
        core.run(10.5)
        val t = core.texts()
        val cards = core.postCards()
        assertEquals(listOf("Running, 10 km", "Running", "Barbell Bench Press", "Push"), cards.map { it.title })
        assertEquals(listOf(CardKind.Milestone, CardKind.Workout, CardKind.Record, CardKind.Workout), cards.map { it.kind })
        assertEquals(listOf("Today", "10.5 km · 30 min · Today", "85 kg × 3 · Yesterday", "1 h · 1 set · 255 kg · Yesterday"), cards.map(t::text))
    }
}
