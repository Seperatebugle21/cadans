package app.cadans

import app.cadans.model.Equipment
import app.cadans.model.Muscle
import app.cadans.model.RepRange
import app.cadans.model.RoutineExercise
import app.cadans.text.Texts
import app.cadans.training.Counting
import app.cadans.training.PlanIntensity
import app.cadans.training.PlanWish
import app.cadans.training.WorkoutSteps
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Planks and other things that are held count in seconds, from the routine to the history. */
class HoldTest {
    private val now = TestNow()
    private val core = core(now).also { it.profiles.save(lifter()) }
    private val training get() = core.training
    private fun exercise(id: String) = assertNotNull(training.exercise(id))

    @Test
    fun theLibraryKnowsWhatIsHeld() {
        for (id in listOf("plank", "side-bridge", "hollow-hold", "wall-sit", "dead-hang", "farmers-walk", "running-treadmill")) assertTrue(exercise(id).timed, id)
        for (id in listOf("barbell-squat", "pushups", "burpees", "hanging-leg-raise", "push-up-to-side-plank")) assertFalse(exercise(id).timed, id)
        assertEquals("3 × 20–40 s", core.texts().plan(training.planned(exercise("plank"))))
        assertEquals("3 × 5:00–10:00", core.texts().plan(training.planned(exercise("running-treadmill"))))
    }

    @Test
    fun aRoutineStartsWithSecondsAndGoesUp() {
        val routine = training.newRoutine("Core").copy(exercises = listOf(training.planned(exercise("plank"))))
        training.saveRoutine(routine)
        val first = training.start(routine, "")
        assertEquals(listOf(20, 20, 20), first.exercises.single().sets.map { it.seconds })
        assertTrue(first.exercises.single().sets.all { it.reps == null })
        assertEquals(Counting.Time, WorkoutSteps.counting(exercise("plank"), first.exercises.single(), emptyList()))
        now.time += 20 * 60_000L
        training.finish(first.copy(exercises = first.exercises.map { e -> e.copy(sets = e.sets.map { it.copy(seconds = 35, done = true) }) }), null)
        assertEquals("35 s", core.texts().set(training.lastSets("plank").first()))
        assertEquals(35, training.progress("plank").single().topSeconds)
        now.time += 60 * 60_000L
        assertEquals(40, training.start(routine, "").exercises.single().sets.first().seconds)
    }

    @Test
    fun aRoutineFromBeforeGetsSecondsForAPlankOnly() {
        val old = training.newRoutine("Old").copy(
            exercises = listOf(RoutineExercise("a", "plank", "Plank", reps = RepRange(10, 15)), RoutineExercise("b", "barbell-squat", "Squat", reps = RepRange(6, 10))),
        )
        training.saveRoutine(old)
        assertEquals(listOf(RepRange(20, 40), RepRange(6, 10)), training.routine(old.id)!!.exercises.map { it.reps })
        // Whoever wants repetitions for it keeps them.
        val plank = training.counted(training.routine(old.id)!!.exercises.first(), false)
        training.saveRoutine(old.copy(exercises = listOf(plank)))
        assertEquals(RepRange(10, 15), training.routines().single().exercises.single().reps)
        assertEquals(10, training.start(training.routines().single(), "").exercises.single().sets.first().reps)
    }

    @Test
    fun anOwnExerciseCanCountInSeconds() {
        val hold = training.createExercise("Copenhagen", Equipment.Bodyweight, listOf(Muscle.Adductors), emptyList(), compound = false, timed = true)
        assertTrue(training.exercise(hold.id)!!.timed)
        assertTrue(training.planned(hold).timed == true)
        assertTrue(training.added(hold).sets.all { it.seconds == 20 && it.reps == null })
        training.count(hold, false)
        assertFalse(training.exercise(hold.id)!!.timed)
        assertTrue(training.added(training.exercise(hold.id)!!).sets.all { it.seconds == null && it.reps == 10 })
    }

    @Test
    fun theCountCanChangeDuringAWorkout() {
        val workout = training.start(null, "Loose")
        val squat = training.added(exercise("barbell-squat"))
        val held = training.counted(squat.copy(sets = squat.sets.map { it.copy(weightKg = 40.0) }), true)
        assertEquals(Counting.WeightAndTime, WorkoutSteps.counting(exercise("barbell-squat"), held, emptyList()))
        assertTrue(held.sets.all { it.weightKg == 40.0 && it.seconds == 20 && it.reps == null })
        assertNull(WorkoutSteps.warmupTarget(held))
        val done = held.copy(sets = held.sets.map { it.copy(done = true) })
        assertFalse(WorkoutSteps.canSwitch(done))
        now.time += 30 * 60_000L
        training.finish(workout.copy(exercises = listOf(done)), null)
        assertEquals("40 kg · 20 s", core.texts().set(training.lastSets("barbell-squat").first()))
        // The next time it starts the way it was counted last.
        assertTrue(training.added(exercise("barbell-squat")).sets.all { it.seconds == 20 })
    }

    @Test
    fun aMadePlanHoldsAPlankInSeconds() {
        val planks = PlanIntensity.entries.associateWith { intensity ->
            val wish: PlanWish = training.planWish()!!.copy(intensity = intensity, minutes = 90)
            training.propose(wish, null, true, Texts("en", core.store.now))!!.sessions.flatMap { it.routine.exercises }.filter { exercise(it.exerciseId).timed }
        }
        assertTrue(planks.values.any { it.isNotEmpty() })
        assertTrue(planks.values.flatten().all { it.timed == true && it.reps.low >= 10 && it.reps.high >= 20 })
    }
}
