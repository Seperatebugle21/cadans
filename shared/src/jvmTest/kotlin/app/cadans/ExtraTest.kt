package app.cadans

import app.cadans.app.PlanState
import app.cadans.model.Equipment
import app.cadans.model.Experience
import app.cadans.model.ExtraWork
import app.cadans.model.Muscle
import app.cadans.store.Days
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Fifty burpees in between, without a training. */
class ExtraTest {
    private val now = TestNow()
    private val platform = TestPlatform(lang = "nl")
    private val core = core(now, platform).apply { profiles.save(lifter()) }
    private val today = now.today()
    private val extras get() = core.training.extras

    private fun exercise(id: String) = checkNotNull(core.training.exercise(id))

    private fun load(muscle: Muscle) = core.training.muscles().first { it.muscle == muscle }

    @Test
    fun whatSomebodyDidStandsInTheHistoryAndOnItsDay() {
        assertTrue(extras.add(exercise("burpees"), 50, false, null, today))
        assertTrue(extras.add(exercise("plank"), 90, true, null, Days.shift(today, -1)))
        val t = core.texts()
        val diary = core.training.diary()
        assertEquals(listOf("50 × Burpees", "Plank 90 s"), diary.map { t.done(it.extra!!) })
        assertEquals(listOf(t.relative(today), t.relative(Days.shift(today, -1))), diary.map(t::about))
        assertEquals(listOf("burpees"), core.dayPlan(today).extras.map { it.exerciseId })
        assertEquals(listOf("plank"), core.dayPlan(Days.shift(today, -1)).extras.map { it.exerciseId })
        assertEquals(emptyList(), core.dayPlan(Days.shift(today, -2)).extras)
        // It is still there after the app was closed.
        assertEquals(extras.all(), core(now, platform).training.extras.all())
    }

    @Test
    fun itIsNoTraining() {
        extras.add(exercise("pushups"), 60, false, null, today)
        assertEquals(emptyList(), core.training.history())
        assertEquals(emptySet(), core.training.trainedDays(today, today).toSet())
        assertEquals(PlanState.None, core.training.planToday().state)
        assertTrue(core.training.bests().all { it.best == null })
        assertEquals(0.0, core.weekRhythm().sumOf { it.value })
    }

    @Test
    fun theMusclesFeelIt() {
        val fresh = load(Muscle.Chest)
        extras.add(exercise("pushups"), 60, false, null, today)
        val after = load(Muscle.Chest)
        assertTrue(after.tired > fresh.tired, "${after.tired} after ${fresh.tired}")
        assertEquals(load(Muscle.Hamstrings).tired, 0.0)
        val stretch = core.training.exercises().first { it.category == "stretching" && it.primary.first() == Muscle.Hamstrings }
        extras.add(stretch, 120, true, null, today)
        assertEquals(load(Muscle.Hamstrings).tired, 0.0, "Stretching does not tire")
    }

    @Test
    fun onlyWhatCanBeTrueIsKept() {
        val burpees = exercise("burpees")
        assertFalse(extras.add(burpees, 0, false, null, today))
        assertFalse(extras.add(burpees, 10_000, false, null, today))
        assertFalse(extras.add(burpees, 50, false, null, Days.shift(today, 1)), "Tomorrow is not done yet")
        assertFalse(extras.add(burpees, 50, false, -5.0, today))
        assertTrue(extras.canKeep(12 * 3600, true, null))
        assertFalse(extras.canKeep(null, false, null))
        assertEquals(emptyList(), extras.all())
    }

    @Test
    fun itCanBeChangedAndTakenAway() {
        extras.add(exercise("kettlebell-deadlift"), 20, false, 16.0, today)
        val t = core.texts()
        val first = extras.all().single()
        assertEquals("20 × Deadlift met kettlebell · 16 kg", t.done(first))
        assertTrue(extras.change(first, 25, false, null, Days.shift(today, -2)))
        val changed = extras.all().single()
        assertEquals(first.id to "25 × Deadlift met kettlebell", changed.id to t.done(changed))
        assertEquals(Days.shift(today, -2), changed.day)
        assertEquals(changed.day, now.dayOf(changed.atMs))
        extras.delete(changed.id)
        assertEquals(emptyList(), core.training.diary())
        val gone = core.trash.items().single()
        assertEquals("25 × Deadlift met kettlebell, ${t.relative(changed.day)}" to "Ook gedaan", gone.title to gone.kind)
        core.trash.restore(gone)
        assertEquals(listOf(changed), extras.all())
    }

    @Test
    fun whatSomebodyDidBeforeIsSuggestedFirst() {
        val start = extras.suggested().map { it.id }
        assertEquals(listOf("pushups", "burpees", "bodyweight-squat"), start.take(3))
        assertEquals(8, start.size, "All of them have to be in the library")
        extras.add(exercise("wall-sit"), 60, true, null, today)
        now.time += 60_000
        extras.add(exercise("burpees"), 50, false, null, today)
        assertEquals(listOf("burpees", "wall-sit", "pushups"), extras.suggested().map { it.id }.take(3))
        assertEquals(8, extras.suggested().distinct().size)
    }

    @Test
    fun anOwnExerciseCanGoWithoutTakingItsPastAlong() {
        val own = core.training.createExercise("Traplopen", Equipment.Bodyweight, listOf(Muscle.Quads), emptyList(), true, false)
        extras.add(own, 12, false, null, today)
        assertEquals(own.id, extras.suggested().first().id)
        core.training.deleteExercise(own.id)
        assertEquals("12 × Traplopen", core.texts().done(core.training.diary().single().extra!!))
        assertEquals("pushups", extras.suggested().first().id)
        core.training.muscles()
        val left = extras.all().single()
        assertTrue(extras.change(left, 15, false, null, today))
        assertEquals(15, extras.all().single().amount)
    }

    @Test
    fun aWeightOnlyMakesSenseWithSomethingHeavy() {
        assertTrue(extras.takesWeight(exercise("kettlebell-deadlift")))
        listOf("burpees", "pullups", "plank", "jumping-jacks").forEach { assertFalse(extras.takesWeight(exercise(it)), it) }
        val own = core.training.createExercise("Iets", null, listOf(Muscle.Abs), emptyList(), false, false)
        assertFalse(extras.takesWeight(own))
        assertEquals(Experience.Beginner, own.level)
    }

    @Test
    fun withoutFriendsNoChallengeAsksForIt() = assertNull(core.challengeWith("burpees"))

    @Test
    fun itReadsWhatItWrote() {
        extras.add(exercise("burpees"), 50, false, null, today)
        val extra = extras.all().single()
        assertEquals(extra, core.store.json.decodeFromString<ExtraWork>(core.store.json.encodeToString(extra)))
    }
}
