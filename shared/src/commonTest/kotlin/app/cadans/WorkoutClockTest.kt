package app.cadans

import app.cadans.model.SetEntry
import app.cadans.model.SetKind
import app.cadans.model.Workout
import app.cadans.model.WorkoutExercise
import app.cadans.training.ClockStep
import app.cadans.training.Counting
import app.cadans.training.Running
import app.cadans.training.WorkoutClock
import app.cadans.training.WorkoutClocks
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A set that is counted in seconds starts by itself after the pause, and the pause starts by itself after it. */
class WorkoutClockTest {
    private val clocks = WorkoutClocks { if (it.timed == true) Counting.Time else Counting.WeightAndReps }

    private fun held(id: String, vararg seconds: Int?, rest: Int = 60, group: Int? = null) =
        WorkoutExercise(id, id, id.replaceFirstChar { it.uppercase() }, group = group, restSeconds = rest, sets = seconds.mapIndexed { i, it -> SetEntry("$id$i", seconds = it) }, timed = true)

    private fun lifted(id: String, sets: Int, rest: Int = 90) = WorkoutExercise(id, id, id.replaceFirstChar { it.uppercase() }, restSeconds = rest, sets = List(sets) { SetEntry("$id$it", weightKg = 60.0, reps = 8) })

    private fun workout(vararg entries: WorkoutExercise) = Workout("w", "Core", 0, exercises = entries.toList())

    private fun Workout.done(entry: Int, set: Int) = copy(exercises = exercises.mapIndexed { i, e -> if (i == entry) e.copy(sets = e.sets.mapIndexed { n, s -> if (n == set) s.copy(done = true) else s }) else e })

    private fun Workout.doneSets() = exercises.flatMap { it.sets }.filter { it.done }.map { it.id }

    @Test
    fun threePlanksRunByThemselves() {
        var step = ClockStep(workout(held("plank", 30, 30, 45)), null)
        val ready = assertNotNull(clocks.begin(step.workout, "plank", 1_000))
        assertEquals(listOf(Running.Ready, 1_000L, 6_000L, 30), listOf(ready.running, ready.startedMs, ready.endsMs, ready.seconds))

        step = clocks.over(step.workout, ready)
        assertEquals(WorkoutClock(Running.Hold, 6_000, 36_000, "Plank", "plank", 30), step.clock)
        assertEquals(emptyList(), step.workout.doneSets(), "Nothing is done before the seconds are over")

        step = clocks.over(step.workout, step.clock!!)
        assertEquals(listOf("plank0"), step.workout.doneSets())
        assertEquals(WorkoutClock(Running.Rest, 36_000, 96_000, "Plank", "plank", 30), step.clock)
        assertTrue(step.clock!!.leadsOn)

        // After the pause there is no time to get ready any more: the seconds run at once.
        step = clocks.over(step.workout, step.clock)
        assertEquals(WorkoutClock(Running.Hold, 96_000, 126_000, "Plank", "plank", 30), step.clock)
        step = clocks.over(step.workout, step.clock!!)
        step = clocks.over(step.workout, step.clock!!)
        assertEquals(45, step.clock!!.total)
        step = clocks.over(step.workout, step.clock)
        assertEquals(listOf("plank0", "plank1", "plank2"), step.workout.doneSets())
        assertEquals(Running.Rest, step.clock!!.running)
        assertNull(step.clock.next)
        assertFalse(step.clock.leadsOn)
        assertNull(clocks.over(step.workout, step.clock).clock)
    }

    @Test
    fun repetitionsNeverStartByThemselves() {
        val squats = workout(lifted("squat", 3), held("plank", 40)).done(0, 0)
        val rest = assertNotNull(clocks.after(squats, 0, 0))
        assertEquals("Squat", rest.next)
        assertFalse(rest.leadsOn)
        assertNull(clocks.over(squats, rest).clock)
        assertNull(clocks.begin(squats, "squat", 0))
        assertFalse(clocks.canStart(squats, "squat"))

        // After the last squat comes the plank, and that one does.
        val last = squats.done(0, 1).done(0, 2)
        val before = assertNotNull(clocks.after(last, 0, 0))
        assertEquals(listOf("Plank", "plank", 40), listOf(before.next, before.entryId, before.seconds))
        assertEquals(ClockStep(last, WorkoutClock(Running.Hold, 90_000, 130_000, "Plank", "plank", 40), "plank"), clocks.over(last, before))
    }

    @Test
    fun aSupersetWithoutPauseGivesTimeToGetReady() {
        val pair = workout(held("plank", 30, 30, group = 1), held("side", 20, 20, rest = 45, group = 1)).done(0, 0)
        val next = assertNotNull(clocks.after(pair, 0, 0))
        assertEquals(listOf(Running.Ready, "side", 20), listOf(next.running, next.entryId, next.seconds))
        val back = clocks.over(pair, clocks.over(pair, next).clock!!)
        assertEquals("plank", back.page)
        assertEquals(listOf(Running.Rest, "plank", "Plank"), listOf(back.clock!!.running, back.clock.entryId, back.clock.next))
    }

    @Test
    fun whatIsOnTheScreenStarts() {
        val both = workout(held("plank", 30, 30), lifted("squat", 3), held("hang", 20)).done(0, 0)
        val rest = clocks.after(both, 0, 0)!!
        assertEquals("plank", clocks.aimed(both, rest, null).entryId)
        assertEquals("plank", clocks.aimed(both, rest, "plank").entryId)
        val squat = clocks.aimed(both, rest, "squat")
        assertEquals(listOf(null, "Squat", null), listOf(squat.entryId, squat.next, squat.seconds))
        assertEquals(listOf("hang", "Hang", 20), clocks.aimed(both, squat, "hang").let { listOf(it.entryId, it.next, it.seconds) })
        assertNull(clocks.aimed(both, rest, "").entryId, "Somebody who picks an exercise is not surprised by a timer")
        // Somebody changes the seconds during the pause.
        val longer = both.copy(exercises = both.exercises.map { e -> if (e.id == "plank") e.copy(sets = e.sets.map { it.copy(seconds = 50) }) else e })
        assertEquals(50, clocks.aimed(longer, rest, "plank").seconds)
        assertEquals(50, clocks.over(longer, rest).clock!!.total)
    }

    @Test
    fun stoppingKeepsWhatWasHeld() {
        val plank = workout(held("plank", 60, 60))
        val hold = WorkoutClock(Running.Hold, 10_000, 70_000, "Plank", "plank", 60)
        val early = clocks.stop(plank, hold, 47_400)
        assertEquals(37, early.workout.exercises.single().sets.first().seconds)
        assertEquals(listOf("plank0"), early.workout.doneSets())
        assertEquals(47_400L + 60_000, early.clock!!.endsMs)
        assertEquals(ClockStep(plank, null), clocks.stop(plank, hold, 12_000), "Two seconds are a mistake")
        assertEquals(ClockStep(plank, null), clocks.stop(plank, clocks.begin(plank, "plank", 0)!!, 2_000))
        // Ten seconds longer also counts as ten seconds longer.
        assertEquals(70, clocks.over(plank, hold.longer(10)).workout.exercises.single().sets.first().seconds)
        // Who skips the pause still has the phone in the hand.
        val skipped = clocks.stop(early.workout, early.clock, 60_000)
        assertEquals(listOf(Running.Ready, 65_000L), listOf(skipped.clock!!.running, skipped.clock.endsMs))
        assertNull(clocks.stop(workout(lifted("squat", 2)), WorkoutClock(Running.Rest, 0, 90_000, "Squat"), 5_000).clock)
    }

    @Test
    fun withoutSecondsItCountsUpUntilSomebodyStops() {
        val hang = workout(held("hang", null, null))
        val hold = clocks.over(hang, clocks.begin(hang, "hang", 0)!!).clock!!
        assertNull(hold.endsMs)
        assertEquals(12, hold.shown(17_900))
        assertEquals(ClockStep(hang, hold), clocks.over(hang, hold))
        val stopped = clocks.stop(hang, hold, 48_000)
        assertEquals(43, stopped.workout.exercises.single().sets.first().seconds)
        // The next one gets the same goal.
        assertEquals(43, stopped.clock!!.seconds)
        assertEquals(43, clocks.over(stopped.workout, stopped.clock).clock!!.total)
    }

    @Test
    fun aPhoneThatWasLockedMakesUpForIt() {
        val planks = workout(held("plank", 30, 30, 30))
        val hold = WorkoutClock(Running.Hold, 0, 30_000, "Plank", "plank", 30)
        // 30 s hold, 60 s pause, 30 s hold, 60 s pause.
        val later = clocks.caughtUp(planks, hold, 100_000)
        assertEquals(listOf("plank0"), later.workout.doneSets())
        assertEquals(listOf(Running.Hold, 90_000L), listOf(later.clock!!.running, later.clock.startedMs))
        assertEquals(ClockStep(planks, hold), clocks.caughtUp(planks, hold, 29_000))
        assertEquals(3, clocks.caughtUp(planks, hold, 400_000).workout.doneSets().size)

        // Whoever left for an hour did not do ten planks in the meantime.
        val many = workout(held("plank", *Array(20) { 30 }))
        val away = clocks.caughtUp(many, hold, 3_600_000)
        assertNull(away.clock)
        assertTrue(away.workout.doneSets().size in 7..8, "Ten minutes at most: ${away.workout.doneSets().size}")

        val ahead = clocks.ahead(planks, hold, 12)
        assertEquals(listOf(30_000L to Running.Rest, 90_000L to Running.Hold, 120_000L to Running.Rest, 180_000L to Running.Hold, 210_000L to Running.Rest, 270_000L to null), ahead.map { it.atMs to it.starts })
        assertEquals(4, clocks.ahead(planks, hold, 4).size)
    }

    @Test
    fun aWarmupHasNoPause() {
        val warm = workout(held("plank", 20, 40).let { e -> e.copy(sets = listOf(e.sets[0].copy(kind = SetKind.Warmup), e.sets[1])) })
        val step = clocks.over(warm, WorkoutClock(Running.Hold, 0, 20_000, "Plank", "plank", 20))
        assertEquals(listOf("plank0"), step.workout.doneSets())
        // The next one starts by itself as well, after a few seconds.
        assertEquals(WorkoutClock(Running.Ready, 20_000, 25_000, "Plank", "plank", 40), step.clock)
        val lifted = workout(held("plank", 20).let { e -> e.copy(sets = listOf(e.sets[0].copy(kind = SetKind.Warmup))) }, lifted("squat", 2))
        assertNull(clocks.over(lifted, WorkoutClock(Running.Hold, 0, 20_000, "Plank", "plank", 20)).clock)
    }

    @Test
    fun aSetWithoutSecondsAlsoStartsAfterThePause() {
        val both = workout(lifted("squat", 1), held("hang", null, null)).done(0, 0)
        val rest = assertNotNull(clocks.after(both, 0, 0))
        assertEquals(listOf(true, "hang", null), listOf(rest.leadsOn, rest.entryId, rest.seconds))
        assertEquals("hang", clocks.aimed(both, rest, "hang").entryId)
        assertEquals(WorkoutClock(Running.Hold, 90_000, null, "Hang", "hang", null), clocks.over(both, rest).clock)
        assertEquals(Running.Ready, clocks.stop(both, rest, 5_000).clock!!.running)
    }
}
