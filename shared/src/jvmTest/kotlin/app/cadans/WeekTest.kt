package app.cadans

import app.cadans.app.AppCore
import app.cadans.app.ReportKind
import app.cadans.app.WeekPart
import app.cadans.model.Activity
import app.cadans.model.ActivityType
import app.cadans.model.Meal
import app.cadans.model.SetEntry
import app.cadans.model.SleepNight
import app.cadans.model.Workout
import app.cadans.model.WorkoutExercise
import app.cadans.store.Days
import app.cadans.store.Shelves
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The page that looks back at a week. */
class WeekTest {
    private val now = TestNow()
    private val shelves = Shelves(now)
    private val core: AppCore = core(now, TestPlatform(lang = "nl")).apply { profiles.save(lifter()) }
    private val monday = Days.startOfWeek(now.today())

    private fun workout(day: LocalDate, minutes: Int, kg: Double) {
        val start = now.startOf(day) + 18 * 3_600_000L
        core.store.save(shelves.workouts, Workout("w$day", "Push", start, start + minutes * 60_000L, exercises = listOf(WorkoutExercise("e$day", "bench-press", "Bench press", sets = listOf(SetEntry("s$day", weightKg = kg, reps = 5, done = true))))))
    }

    private fun night(day: LocalDate, minutes: Int) = core.store.save(shelves.nights, SleepNight("n$day", day, now.startOf(day) + 7 * 3_600_000L - minutes * 60_000L, now.startOf(day) + 7 * 3_600_000L, minutes))

    @Test
    fun aWeekThatIsOverAddsUp() {
        while (now.today() < Days.shift(monday, 7)) now.advanceDays(1)
        workout(Days.shift(monday, -6), 50, 60.0)
        workout(monday, 60, 60.0)
        workout(Days.shift(monday, 3), 45, 65.0)
        night(monday, 420)
        night(Days.shift(monday, 1), 480)
        core.nutrition.log(core.nutrition.search("banana").first(), 100.0, Meal.Snack, Days.shift(monday, 1))

        val week = core.reports.week(1)
        assertEquals(monday to Days.shift(monday, 6), week.from to week.to)
        assertFalse(week.running)
        assertEquals(listOf(60.0, 0.0, 0.0, 45.0, 0.0, 0.0, 0.0), week.days.map { it.moved })
        assertEquals(listOf(420, 480, null), week.days.take(3).map { it.asleepMinutes })
        assertEquals(listOf(1), week.days.indices.filter { week.days[it].logged })
        assertEquals(2.0 to 1.0, week.figure(ReportKind.Workouts)?.let { it.value to it.before })
        assertEquals(450.0, week.figure(ReportKind.Sleep)?.value)
        assertEquals(listOf("Bench press"), week.records.map { it.name })
        assertEquals(105.0 to 50.0, week.movedMinutes to week.movedBefore)
        val t = core.texts()
        assertEquals("55 min meer dan de week ervoor", t.headline(week))
        assertEquals("2 trainingen · 1 u 45 min bewogen · 7 u 30 min slaap per nacht", t.summary(week))
        assertEquals(listOf(WeekPart.Training, WeekPart.Sleep, WeekPart.Food), week.parts)
    }

    @Test
    fun aRunningWeekIsComparedWithTheSameDays() {
        // The Wednesday of a week.
        while (now.today() != Days.shift(Days.startOfWeek(now.today()), 2)) now.advanceDays(1)
        val start = Days.startOfWeek(now.today())
        workout(Days.shift(start, -7), 30, 60.0)
        workout(Days.shift(start, -2), 90, 60.0)
        workout(start, 60, 60.0)
        core.store.save(shelves.activities, Activity("a", ActivityType.Running, Days.shift(start, 1), now.startOf(Days.shift(start, 1)) + 1000, 25))
        val week = core.reports.week(0)
        assertTrue(week.running)
        assertEquals(85.0 to 30.0, week.movedMinutes to week.movedBefore, "Saturday of last week does not count yet")
        assertEquals("55 min meer dan vorige week op dit moment", core.texts().headline(week))
        assertNull(core.reports.weekToLookAt(), "Only around the weekend")
    }

    @Test
    fun onSundayAndMondayThereIsSomethingToLookAt() {
        while (now.today().dayOfWeek.ordinal != 6) now.advanceDays(1)
        assertNull(core.reports.weekToLookAt(), "Nothing happened")
        workout(now.today(), 40, 60.0)
        assertEquals(0, core.reports.weekToLookAt())
        now.advanceDays(1)
        assertEquals(1, core.reports.weekToLookAt())
        now.advanceDays(1)
        assertNull(core.reports.weekToLookAt())
    }

    /** A Sunday with a training, so that there is a card. */
    private fun sunday(): AppCore {
        while (now.today().dayOfWeek.ordinal != 6) now.advanceDays(1)
        workout(now.today(), 40, 60.0)
        return core
    }

    @Test
    fun theCardGoesAwayAfterLeavingTwice() {
        val card = sunday().reports.card
        fun there() = core.reports.weekToLookAt() != null
        card.cameIn()
        card.wentOut()
        card.cameIn()
        card.wentOut()
        assertTrue(there(), "Nobody saw it yet")
        card.cameIn()
        card.seen(core.reports.week(0))
        card.seen(core.reports.week(0))
        assertTrue(there())
        val before = core.store.revision.value
        card.wentOut()
        card.wentOut()
        assertTrue(there(), "Once is not enough, and going away twice without coming back is once")
        assertEquals(before, core.store.revision.value)
        card.cameIn()
        card.cameIn()
        assertTrue(there())
        card.wentOut()
        assertFalse(there(), "Twice, also when the card was not looked at again")
        assertTrue(core.store.revision.value > before, "The first screen has to read again")
        now.advanceDays(1)
        assertFalse(there(), "On Monday it would be the same week")
        // A week later there is a new one.
        now.advanceDays(6)
        workout(now.today(), 40, 60.0)
        card.cameIn()
        assertEquals(0, core.reports.weekToLookAt())
        card.seen(core.reports.week(0))
        card.wentOut()
        assertEquals(0, core.reports.weekToLookAt(), "This one counts from the start")
    }

    @Test
    fun closingTheAppCountsAsLeavingOnce() {
        val platform = TestPlatform(lang = "nl")
        fun open() = core(now, platform)
        while (now.today().dayOfWeek.ordinal != 6) now.advanceDays(1)
        val first = open().apply { profiles.save(lifter()) }
        val start = now.startOf(now.today()) + 1000
        first.store.save(shelves.workouts, Workout("w", "Push", start, start + 2_400_000L, exercises = listOf(WorkoutExercise("e", "bench-press", "Bench press", sets = listOf(SetEntry("s", weightKg = 60.0, reps = 5, done = true))))))
        first.reports.card.cameIn()
        first.reports.card.seen(first.reports.week(0))
        // The app is closed without a word, and opened again.
        val second = open()
        assertEquals(0, second.reports.weekToLookAt())
        second.reports.card.cameIn()
        second.reports.card.seen(second.reports.week(0))
        assertEquals(0, second.reports.weekToLookAt(), "That was once")
        assertNull(open().reports.weekToLookAt(), "And that was twice")

        // Putting it away and closing it after that is one time and not two.
        now.advanceDays(7)
        val third = open()
        val later = now.startOf(now.today()) + 1000
        third.store.save(shelves.workouts, Workout("w2", "Push", later, later + 2_400_000L, exercises = listOf(WorkoutExercise("e", "bench-press", "Bench press", sets = listOf(SetEntry("s", weightKg = 60.0, reps = 5, done = true))))))
        third.reports.card.cameIn()
        third.reports.card.seen(third.reports.week(0))
        third.reports.card.wentOut()
        val fourth = open()
        fourth.reports.card.cameIn()
        assertEquals(0, fourth.reports.weekToLookAt())
        fourth.reports.card.wentOut()
        assertNull(fourth.reports.weekToLookAt())
    }

    @Test
    fun friendsOnlySeeWhatSomebodyChose() {
        workout(monday, 60, 60.0)
        night(monday, 420)
        core.nutrition.log(core.nutrition.search("banana").first(), 100.0, Meal.Snack, monday)
        val week = core.reports.week(0)
        val t = core.texts()
        val title = t.weekTitle(week)
        assertEquals("1 training · 1 u · 1 set · 300 kg", t.text(week.card(title, setOf(WeekPart.Training))))
        assertEquals("7 u slaap per nacht", t.text(week.card(title, setOf(WeekPart.Sleep))))
        assertEquals("", t.text(week.card(title, emptySet())))
        val all = week.card(title, WeekPart.entries.toSet())
        assertEquals(1, all.logged)
        assertNull(all.weightKg)
        assertEquals("Mijn week, $title\n- 7 u slaap per nacht", t.weekText(week, setOf(WeekPart.Sleep)))
    }

    @Test
    fun anEmptyWeekSaysSo() {
        val week = core.reports.week(5)
        assertTrue(week.empty)
        assertEquals(emptyList(), week.parts)
        assertEquals("Een rustige week zonder training", core.texts().headline(week))
    }
}
