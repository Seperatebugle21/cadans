package app.cadans

import app.cadans.app.ReportBar
import app.cadans.app.ReportGroup
import app.cadans.app.ReportKind
import app.cadans.app.ReportPeriod
import app.cadans.model.ActivityType
import app.cadans.model.Meal
import app.cadans.model.Metric
import app.cadans.model.SetEntry
import app.cadans.model.Workout
import app.cadans.model.WorkoutExercise
import app.cadans.store.Days
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReportTest {
    private val now = TestNow(1_792_065_600_000) // 15 October 2026
    private val platform = TestPlatform()
    private val core = core(now, platform).also { it.profiles.save(lifter()) }
    private val today = now.today()

    private fun workout(back: Int, kg: Double) {
        val start = now.at(Days.shift(today, -back), 18 * 60)
        val sets = List(3) { SetEntry("$back-$it", weightKg = kg, reps = 5, done = true) }
        core.training.saveWorkout(Workout("w$back", "A", start, start + 3_600_000, exercises = listOf(WorkoutExercise("e$back", "squat", "Squat", sets = sets))))
    }

    private fun value(kind: ReportKind, period: ReportPeriod = ReportPeriod.Month, back: Int = 0) = core.reports.report(period, back).figures.firstOrNull { it.kind == kind }

    @Test
    fun aRunningMonthIsComparedWithTheSameDaysOfTheMonthBefore() {
        workout(2, 105.0) // 13 October
        workout(9, 100.0) // 6 October
        workout(40, 90.0) // 5 September
        workout(20, 95.0) // 25 September, after the compared days
        val report = core.reports.report(ReportPeriod.Month, 0)
        assertEquals(Days.of(2026, 10, 1) to today, report.from to report.to)
        assertEquals(Days.of(2026, 9, 1) to Days.of(2026, 9, 15), report.comparedFrom to report.comparedTo)
        val workouts = assertNotNull(value(ReportKind.Workouts))
        assertEquals(2.0 to 1.0, workouts.value to workouts.before)
        assertEquals(3 * 5 * 205.0, value(ReportKind.LiftedWeight)?.value)
        val change = report.strength.single()
        assertTrue(change.name == "Squat" && change.last > change.first)

        val september = core.reports.report(ReportPeriod.Month, 1)
        assertEquals(Days.of(2026, 8, 1) to Days.of(2026, 8, 31), september.comparedFrom to september.comparedTo)
        assertEquals(2.0, september.figures.first { it.kind == ReportKind.Workouts }.value)
        assertNull(september.figures.first { it.kind == ReportKind.Workouts }.before)
    }

    @Test
    fun quartersAndYearsStartWhereTheCalendarSaysAndEverythingStartsAtTheFirstRecord() {
        workout(400, 80.0)
        assertEquals(Days.of(2026, 10, 1), core.reports.report(ReportPeriod.Quarter, 0).from)
        assertEquals(Days.of(2026, 7, 1) to Days.of(2026, 9, 30), core.reports.report(ReportPeriod.Quarter, 1).let { it.from to it.to })
        assertEquals(Days.of(2025, 1, 1) to Days.of(2025, 12, 31), core.reports.report(ReportPeriod.Year, 1).let { it.from to it.to })
        val all = core.reports.report(ReportPeriod.Everything, 0)
        assertEquals(Days.shift(today, -400), all.from)
        assertNull(all.comparedFrom)
        assertEquals(14, all.bars.size)
        assertEquals(60.0, all.bars.first().minutes)
        assertEquals("2025", core.texts().reportTitle(ReportPeriod.Year, Days.of(2025, 1, 1)))
        assertEquals("Q4 2026", core.texts().reportTitle(ReportPeriod.Quarter, Days.of(2026, 10, 1)))
    }

    @Test
    fun aWorkoutThatAWatchAlsoRecordedCountsOnceInTheBars() {
        workout(1, 100.0)
        val start = now.at(Days.shift(today, -1), 18 * 60)
        core.health.addActivity(ActivityType.Gym, Days.shift(today, -1), start, 60, null, null, "")
        core.health.addActivity(ActivityType.Running, today, now.at(today, 8 * 60), 30, 5000.0, null, "")
        val bars = core.reports.report(ReportPeriod.Month, 0).bars
        assertEquals(ReportBar(Days.of(2026, 10, 12), 90.0), bars.last())
        assertEquals(3, bars.size)
    }

    @Test
    fun averagesUseOnlyDaysWithDataAndMinorsGetNoEnergyOrWeight() {
        val banana = core.nutrition.search("banana").first()
        core.nutrition.log(banana, 200.0, Meal.Snack, today)
        core.nutrition.log(banana, 100.0, Meal.Snack, Days.shift(today, -3))
        core.health.add(Metric.Weight, 81.0, Days.shift(today, -35))
        core.health.add(Metric.Weight, 80.0, today)
        assertEquals(2.0, value(ReportKind.LoggedDays)?.value)
        assertEquals(133.5, value(ReportKind.Energy)!!.value, 0.5)
        assertEquals(80.0 to 81.0, value(ReportKind.Weight)?.let { it.value to it.before })
        core.profiles.save(lifter().copy(birthDate = Days.of(2011, 1, 1)))
        assertNull(value(ReportKind.Energy))
        assertNull(value(ReportKind.Weight))
        assertNotNull(value(ReportKind.Protein))
    }

    @Test
    fun theTextAndTheSpreadsheetFollowTheLanguage() {
        workout(1, 100.0)
        core.health.add(Metric.Weight, 80.45, today)
        val report = core.reports.report(ReportPeriod.Month, 0)
        assertTrue("- Workouts: 1\n" in core.texts().reportText(report), core.texts().reportText(report))
        assertEquals("2026-10-15,,,,,,,,80.5,,,", core.reports.spreadsheet(report).lines().last().trim())
        platform.lang = "nl"
        val rows = core.reports.spreadsheet(report).lines()
        assertTrue(rows.first().startsWith("\uFEFFDatum;Tijd bewogen (min);Energie (kcal)"), rows.first())
        assertEquals("2026-10-15;;;;;;;;80,5;;;", rows.last().trim())
        assertEquals(1, rows.map { r -> r.count { it == ';' } }.distinct().size)
        assertTrue(core.texts().reportTitle(ReportPeriod.Month, report.from) == "oktober 2026")
        assertTrue(ReportGroup.entries.all { core.texts().of(it).isNotEmpty() })
    }

    @Test
    fun aPeriodWithoutDataIsEmpty() {
        assertTrue(core.reports.report(ReportPeriod.Year, 3).empty)
        assertTrue(core.reports.report(ReportPeriod.Everything, 0).empty)
    }
}
