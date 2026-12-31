package app.cadans

import app.cadans.app.Measured
import app.cadans.app.NoteKind
import app.cadans.app.Span
import app.cadans.model.Equipment
import app.cadans.model.Muscle
import app.cadans.model.SetEntry
import app.cadans.model.Spot
import app.cadans.model.Workout
import app.cadans.model.WorkoutExercise
import app.cadans.social.Move
import app.cadans.store.Days
import app.cadans.text.about
import app.cadans.text.change
import app.cadans.text.goal
import app.cadans.text.mark
import app.cadans.text.score
import app.cadans.training.RecordKind
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Records, charts, the coach and the tape. */
class ProgressTest {
    private val now = TestNow()
    private val core = core(now, TestPlatform(lang = "nl")).apply { profiles.save(lifter()) }
    private val training = core.training
    private val progress = core.progress
    private val today = now.today()
    private val bench = exercise("barbell-bench-press-medium-grip")

    private fun exercise(id: String) = checkNotNull(training.exercise(id))

    private fun ago(days: Int): LocalDate = Days.shift(today, -days)

    private fun did(day: LocalDate, id: String, kg: Double?, count: Int, sets: Int = 3): Workout {
        val line = core.logs.line(exercise(id)).withSets(sets).withCount(count).withKg(kg)
        return assertNotNull(core.logs.save(core.logs.blank(day).named("Training").changed(line))).workout
    }

    private fun card(id: String) = assertNotNull(progress.records().firstOrNull { it.exerciseId == id })

    @Test
    fun everyExerciseHasItsRecord() {
        did(ago(10), bench.id, 60.0, 8)
        did(ago(3), bench.id, 70.0, 5)
        did(ago(2), "pushups", null, 25)
        did(ago(1), "plank", null, 90)
        assertNotNull(progress.fill(bench, 75.0, 1, today))
        val t = core.texts()
        assertEquals("75 kg", t.score(card(bench.id)))
        assertEquals("25", t.score(card("pushups")))
        assertEquals("1:30", t.score(card("plank")))
        assertEquals(RecordKind.LongestHold, card("plank").kind)
        assertEquals(Move.PushUps, card("pushups").move)
        assertEquals(today, card(bench.id).day)
        // What the camera can count is always there, also without a record.
        val empty = progress.records().filter { it.day == null }
        assertTrue(empty.isNotEmpty() && empty.all { it.move != null && t.score(it) == null })
        assertEquals(empty, progress.records().takeLast(empty.size))
        val all = progress.records(bench.id)
        assertEquals(listOf<Double?>(75.0, 70.0, 60.0), all.marks.map { it.kg })
        assertEquals(listOf("75 kg", "70 kg × 5", "60 kg × 8"), all.marks.map(t::mark))
        assertEquals(listOf(true, false, false), all.marks.map { it.workoutId == null })
        assertEquals(listOf(RecordKind.HeaviestWeight, RecordKind.EstimatedMax), all.kinds.map { it.kind })
    }

    /** The first time with the camera is no record for who already did better in a training. */
    @Test
    fun whatTheCameraCountsIsOnlyARecordWhenItIsTheBest() {
        did(ago(2), "plank", null, 57)
        assertNull(progress.counted(Move.Plank, 6, byCamera = true))
        assertEquals("0:57", core.texts().score(card("plank")))
        assertTrue(progress.records("plank").marks.first().byCamera, "It is kept all the same")
        assertEquals("0:58", core.texts().score(assertNotNull(progress.counted(Move.Plank, 58, byCamera = false))))
        assertNull(progress.counted(Move.Plank, 58, byCamera = false))
        assertNotNull(progress.counted(Move.Squats, 12, byCamera = true), "The very first one is a record")
        assertNull(progress.counted(Move.Squats, 0, byCamera = true))
    }

    @Test
    fun aRecordTellsWhetherItIsOne() {
        assertNotNull(progress.fill(bench, 80.0, 3, ago(5)), "The first is a record")
        assertNull(progress.fill(bench, 75.0, 3, today))
        assertNotNull(progress.fill(bench, 80.0, 5, today), "The same weight more often is better")
        assertNull(progress.fill(bench, 80.0, 5, today), "Again the same is not")
        assertNull(progress.fill(bench, 200.0, 1, Days.shift(today, 1)))
        assertFalse(progress.canFill(bench, null, 5))
        assertFalse(progress.canFill(bench, 0.0, 5))
        assertEquals(ago(5), progress.records(bench.id).marks.last().day)
        // An exercise without a weight counts how many times.
        val burpees = exercise("burpees")
        assertFalse(progress.isWeight(burpees))
        assertNotNull(progress.fill(burpees, null, 40, ago(1)))
        assertNotNull(progress.fill(burpees, null, 41, today))
        assertEquals("41", core.texts().score(card("burpees")))
        // Push-ups go where the camera keeps them too.
        assertNotNull(progress.fill(exercise("pushups"), null, 50, today))
        assertEquals(50, training.best(Move.PushUps).best?.value)
        assertNotNull(progress.fill(exercise("wall-sit").takeIf { it.timed } ?: exercise("plank"), null, 120, today))
    }

    @Test
    fun whatSomebodyWroteDownCanGo() {
        progress.fill(bench, 80.0, 3, ago(5))
        progress.fill(exercise("burpees"), null, 40, ago(1))
        progress.fill(exercise("pushups"), null, 30, today)
        did(ago(2), bench.id, 60.0, 8)
        listOf(bench.id, "burpees", "pushups").forEach { id -> progress.records(id).marks.forEach(progress::delete) }
        assertEquals(1, progress.records(bench.id).marks.size, "What comes from a training stays")
        assertNull(progress.records("burpees").best)
        assertNull(progress.records("pushups").best)
        val names = core.trash.items().map { it.title }
        assertTrue(names.any { it.startsWith("Burpees, 40 herhalingen") }, "$names")
    }

    @Test
    fun favouritesStandOnTop() {
        did(ago(10), bench.id, 60.0, 8)
        did(ago(3), "pushups", null, 25)
        did(ago(1), "plank", null, 90)
        assertEquals(listOf("plank", "pushups", bench.id), progress.records().map { it.exerciseId }.take(3))
        progress.pin(bench.id, true)
        now.time += 1000
        progress.pin("pushups", true)
        assertEquals(listOf(bench.id, "pushups", "plank"), progress.records().map { it.exerciseId }.take(3))
        assertEquals(listOf(true, true, false), progress.records().map { it.pinned }.take(3))
        assertTrue(progress.isPinned(bench.id))
        assertEquals(bench.id, progress.charted().first().exerciseId)
        progress.pin(bench.id, false)
        assertEquals("pushups", progress.records().first().exerciseId)
    }

    @Test
    fun aChartFollowsThePeriodAndTheMeasure() {
        did(ago(200), bench.id, 50.0, 10)
        did(ago(60), bench.id, 60.0, 8)
        did(ago(20), bench.id, 55.0, 8)
        did(ago(10), bench.id, 65.0, 6)
        val all = progress.chart(bench.id, Span.Everything, null)
        assertEquals(Measured.Weight, all.measure)
        assertEquals(listOf(Measured.Weight, Measured.Reps, Measured.Volume), all.choices)
        assertEquals(listOf(50.0, 60.0, 55.0, 65.0), all.steps.map { it.value })
        assertEquals(listOf(false, true, false, true), all.steps.map { it.record })
        assertEquals(3, progress.chart(bench.id, Span.Quarter, null).steps.size)
        val month = progress.chart(bench.id, Span.Month, null)
        assertEquals(listOf(55.0, 65.0), month.steps.map { it.value })
        assertEquals(listOf(false, true), month.steps.map { it.record }, "What was better before the period still counts")
        val t = core.texts()
        assertTrue(assertNotNull(t.change(month)).startsWith("+18"), t.change(month))
        assertEquals(listOf(3 * 8 * 55.0, 3 * 6 * 65.0), progress.chart(bench.id, Span.Month, Measured.Volume).steps.map { it.value })
        // Another exercise has other choices, so it shows what it has.
        did(ago(4), "plank", null, 60)
        assertEquals(Measured.Seconds, progress.chart("plank", Span.Month, Measured.Weight).measure)
        did(ago(4), "pushups", null, 20)
        assertEquals(listOf(Measured.Reps, Measured.Total), progress.chart("pushups", Span.Month, null).choices)
        assertEquals(60.0, progress.chart("pushups", Span.Month, Measured.Total).steps.single().value)
        assertEquals(emptyList(), progress.chart("burpees", Span.Year, null).steps)
        assertNull(progress.chart("burpees", Span.Year, null).change)
    }

    @Test
    fun aMilestoneIsTheLineToReach() {
        did(ago(10), bench.id, 60.0, 8)
        assertNull(core.milestones.addLift(bench, 80.0, null))
        val chart = progress.chart(bench.id, Span.Month, Measured.Weight)
        assertEquals(80.0, chart.goal)
        assertEquals("Je doel: 80 kg", core.texts().goal(chart)?.replace('\u00a0', ' '))
        assertNull(progress.chart(bench.id, Span.Month, Measured.Reps).goal)
        progress.fill(bench, 82.5, 1, today)
        assertNull(progress.chart(bench.id, Span.Month, Measured.Weight).goal, "It is reached")
    }

    @Test
    fun theOverviewShowsHowMuchBetterItWent() {
        did(ago(40), bench.id, 50.0, 8)
        did(ago(20), bench.id, 55.0, 8)
        did(ago(5), bench.id, 60.0, 8)
        did(ago(5), "plank", null, 60)
        val trend = progress.trends().single()
        assertEquals(listOf(50.0, 55.0, 60.0), trend.values)
        assertEquals(20.0, assertNotNull(trend.change), 0.01)
        assertEquals("60 kg", core.texts().about(trend).replace('\u00a0', ' '))
        assertEquals("+20%", core.texts().change(20.0).replace("\u00a0", "").replace("\u202f", "").replace(" ", ""))
    }

    @Test
    fun theCoachOnlySaysWhatTheNumbersSay() {
        assertEquals(listOf(NoteKind.Start), progress.notes().map { it.kind })
        did(ago(24), bench.id, 50.0, 8)
        did(ago(17), bench.id, 55.0, 8)
        did(ago(3), bench.id, 60.0, 8)
        val better = progress.notes().first()
        assertEquals(NoteKind.Better, better.kind)
        assertEquals(bench.id, better.exerciseId)
        assertTrue("50 kg" in better.body.replace('\u00a0', ' ') && "60 kg" in better.body.replace('\u00a0', ' '), better.body)
        assertTrue("Volgende keer: " in better.body, better.body)
        // Weeks without a step ahead turn it around.
        val other = core(now, TestPlatform(lang = "nl")).apply { profiles.save(lifter()) }
        (0..6).forEach { week -> other.logs.save(other.logs.blank(ago(7 * week + 1)).named("T").changed(other.logs.line(bench).withSets(3).withCount(8).withKg(60.0)).rated(9)) }
        val flat = other.progress.notes().first { it.kind == NoteKind.Flat }
        assertEquals(bench.id, flat.exerciseId)
        assertTrue("al 6 weken stil" in flat.title, flat.title)
        assertTrue("helft van de sets" in flat.body, flat.body)
        assertTrue(other.progress.notes().none { it.kind == NoteKind.Better })
    }

    @Test
    fun aSetThatBeatsEverythingIsNoticedAtOnce() {
        did(ago(10), bench.id, 60.0, 8)
        fun set(id: String, kg: Double?, reps: Int?, done: Boolean = true, seconds: Int? = null) = SetEntry(id, weightKg = kg, reps = reps, seconds = seconds, done = done)
        fun going(id: String, vararg sets: SetEntry) = Workout("now", "Nu", now.ms(), exercises = listOf(WorkoutExercise("e", id, "X", sets = sets.toList())))
        assertNull(progress.broken(going(bench.id, set("a", 60.0, 8)), "a"), "The same is no record")
        assertNull(progress.broken(going(bench.id, set("a", 60.0, 12)), "a"), "More times is not heavier")
        assertNull(progress.broken(going(bench.id, set("a", 62.5, 8, done = false)), "a"))
        val record = assertNotNull(progress.broken(going(bench.id, set("a", 62.5, 8)), "a"))
        assertEquals(62.5, record.value)
        assertEquals(60.0, record.previous)
        assertNull(progress.broken(going(bench.id, set("a", 62.5, 8), set("b", 62.5, 8)), "b"), "It is broken once")
        assertNotNull(progress.broken(going(bench.id, set("a", 62.5, 8), set("b", 65.0, 3)), "b"))
        assertNull(progress.broken(going("barbell-squat", set("a", 100.0, 8)), "a"), "The first time is where it starts")
        progress.fill(exercise("pushups"), null, 30, ago(4))
        assertNull(progress.broken(going("pushups", set("a", null, 30)), "a"))
        assertEquals(RecordKind.MostReps, progress.broken(going("pushups", set("a", null, 31)), "a")?.kind)
        did(ago(3), "plank", null, 60)
        assertEquals(RecordKind.LongestHold, progress.broken(going("plank", set("a", null, null, seconds = 75)), "a")?.kind)
    }

    @Test
    fun theTapeKeepsOneNumberForADay() {
        assertTrue(progress.showsBody())
        assertTrue(progress.measure(Spot.Waist, 90.0, ago(30)))
        assertTrue(progress.measure(Spot.Waist, 88.0, today))
        assertTrue(progress.measure(Spot.Waist, 87.5, today))
        assertFalse(progress.measure(Spot.Arm, 3.0, today))
        assertFalse(progress.measure(Spot.Arm, 35.0, Days.shift(today, 1)))
        val waist = progress.girths().first { it.spot == Spot.Waist }
        assertEquals(listOf(90.0, 87.5), waist.marks.map { it.cm })
        assertEquals(-2.5, waist.change)
        val t = core.texts()
        assertEquals("${t.relative(today)} · −2,5 cm", t.about(waist))
        assertEquals("Nog niet gemeten", t.about(progress.girths().first { it.spot == Spot.Arm }))
        progress.deleteGirth(waist.marks.last().id)
        assertEquals(1, progress.girths().first { it.spot == Spot.Waist }.marks.size)
        assertTrue(core.trash.items().single().title.startsWith("Taille, 87,5 cm"))
        core.profiles.save(lifter().copy(birthDate = Days.shift(today, -15 * 365)))
        assertFalse(progress.showsBody(), "The body is no subject for numbers under 18")
    }

    @Test
    fun ownExercisesWorkEverywhere() {
        val own = training.createExercise("Bankje", Equipment.Dumbbell, listOf(Muscle.Chest), emptyList(), true, false)
        assertNotNull(progress.fill(own, 12.0, 10, ago(2)))
        did(ago(1), own.id, 14.0, 10)
        assertEquals("Bankje", card(own.id).name)
        assertEquals(2, progress.chart(own.id, Span.Month, null).steps.size)
        assertTrue(core.muscles.work(ago(1), today).any { it.muscle == Muscle.Chest })
        training.deleteExercise(own.id)
        assertEquals("Bankje", card(own.id).name, "The name stays when the exercise is gone")
        assertEquals(emptyList(), core.muscles.work(ago(1), today))
    }
}
