package app.cadans

import app.cadans.model.Equipment
import app.cadans.model.Exercise
import app.cadans.model.Experience
import app.cadans.model.Muscle
import app.cadans.model.RoutineExercise
import app.cadans.model.SetEntry
import app.cadans.model.SetKind
import app.cadans.model.Workout
import app.cadans.model.WorkoutExercise
import app.cadans.training.Counting
import app.cadans.training.Supersets
import app.cadans.training.WorkoutSteps
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StepsTest {
    private fun exercise(equipment: Equipment, pattern: String = "PushHorizontal", seconds: Int = 0) =
        Exercise("e", "Name", pattern, Experience.Beginner, equipment, listOf(Muscle.Chest), emptyList(), true, "strength", seconds = seconds)

    private fun counting(exercise: Exercise?, vararg sets: SetEntry, timed: Boolean? = null, before: List<SetEntry> = emptyList()) =
        WorkoutSteps.counting(exercise, WorkoutExercise("w", "e", "Name", sets = sets.toList(), timed = timed), before)

    private fun planned(vararg groups: Int?) = groups.mapIndexed { i, group -> RoutineExercise("$i", "e$i", "Exercise $i", group = group) }

    private fun groups(list: List<RoutineExercise>) = list.map { it.group }

    @Test
    fun countsInWhatFitsTheExercise() {
        assertEquals(Counting.WeightAndReps, counting(exercise(Equipment.Barbell)))
        assertEquals(Counting.Reps, counting(exercise(Equipment.Bodyweight), SetEntry("1", reps = 8)))
        assertEquals(Counting.WeightAndReps, counting(exercise(Equipment.Bodyweight), SetEntry("1", weightKg = 10.0, reps = 8)))
        assertEquals(Counting.WeightAndReps, counting(null))
    }

    @Test
    fun whatIsHeldCountsInSeconds() {
        assertEquals(Counting.Time, counting(exercise(Equipment.Bodyweight, "Core", seconds = 40)))
        assertEquals(Counting.Time, counting(exercise(Equipment.Machine, "Cardio", seconds = 600)))
        assertEquals(Counting.WeightAndTime, counting(exercise(Equipment.Bodyweight, "Core", seconds = 40), before = listOf(SetEntry("1", weightKg = 10.0, seconds = 30))))
        assertEquals(Counting.WeightAndTime, counting(exercise(Equipment.Dumbbell, "Carry", seconds = 40)))
        // Somebody can choose otherwise for one training.
        assertEquals(Counting.Reps, counting(exercise(Equipment.Bodyweight, "Core", seconds = 40), SetEntry("1", reps = 8), timed = false))
        assertEquals(Counting.Time, counting(exercise(Equipment.Bodyweight), SetEntry("1", seconds = 30), timed = true))
        assertEquals(Counting.WeightAndTime, counting(exercise(Equipment.Barbell), timed = true))
    }

    @Test
    fun anEmptySetCannotBeCheckedOff() {
        assertFalse(WorkoutSteps.canCheck(SetEntry("1", weightKg = 60.0), Counting.WeightAndReps))
        assertTrue(WorkoutSteps.canCheck(SetEntry("1", reps = 5), Counting.WeightAndReps))
        assertTrue(WorkoutSteps.canCheck(SetEntry("1", seconds = 30), Counting.Time))
        assertTrue(WorkoutSteps.canCheck(SetEntry("1", done = true), Counting.Reps))
    }

    @Test
    fun aSupersetRestsAfterItsLastExercise() {
        val workout = Workout(
            "w", "Push", 0,
            exercises = listOf(
                WorkoutExercise("a", "a", "Bench", group = 1, restSeconds = 90, sets = listOf(SetEntry("a1"))),
                WorkoutExercise("b", "b", "Row", group = 1, restSeconds = 100, sets = listOf(SetEntry("b1"), SetEntry("b2"))),
                WorkoutExercise("c", "c", "Curl", sets = listOf(SetEntry("c1", done = true))),
            ),
        )
        assertEquals(0, WorkoutSteps.restAfter(workout, 0))
        assertEquals(100, WorkoutSteps.restAfter(workout, 1))
        assertEquals("Row", WorkoutSteps.nextUp(workout, 0, "a1"))
        assertEquals("Row", WorkoutSteps.nextUp(workout, 1, "b1"))
        assertNull(WorkoutSteps.nextUp(workout, 2, "c1"))
        assertEquals(3, WorkoutSteps.openSets(workout))
    }

    @Test
    fun warmupsHaveNoNumberAndAreAddedOnce() {
        val work = WorkoutExercise("a", "a", "Squat", sets = listOf(SetEntry("1", weightKg = 100.0)))
        assertEquals(100.0, WorkoutSteps.warmupTarget(work))
        val warm = work.copy(sets = listOf(SetEntry("0", SetKind.Warmup)) + work.sets)
        assertNull(WorkoutSteps.warmupTarget(warm))
        assertNull(WorkoutSteps.warmupTarget(work.copy(sets = listOf(SetEntry("1", weightKg = 20.0)))))
        assertEquals(listOf("•", "1"), WorkoutSteps.marks(warm.sets))
    }

    @Test
    fun linkingAndCuttingSupersets() {
        val pair = Supersets.link(planned(null, null, null), 0, true)
        assertEquals(listOf(1, 1, null), groups(pair))
        val circuit = Supersets.link(pair, 1, true)
        assertEquals(listOf(1, 1, 1), groups(circuit))
        assertTrue(Supersets.linked(circuit, 1))
        assertFalse(Supersets.linked(circuit, 2))
        assertEquals(listOf(null, 1, 1), groups(Supersets.link(circuit, 0, false)))
        assertEquals(listOf(null, null, null), groups(Supersets.link(pair, 0, false)))
        assertEquals(listOf(1, 1, 2, 2), groups(Supersets.link(planned(1, 1, null, null), 2, true)))
        // Joining two supersets makes one circuit of four.
        assertEquals(listOf(1, 1, 1, 1), groups(Supersets.link(planned(1, 1, 2, 2), 1, true)))
    }

    @Test
    fun movingAnExerciseKeepsGroupsWhole() {
        val moved = Supersets.move(planned(1, 1, null), 1, 1)
        assertEquals(listOf("0", "2", "1"), moved.map { it.id })
        assertEquals(listOf(null, null, null), groups(moved))
        assertEquals(planned(1, 1), Supersets.move(planned(1, 1), 0, -1))
    }

    @Test
    fun theWorkoutGoesToWhatIsStillOpen() {
        fun entry(id: String, group: Int?, vararg done: Boolean) = WorkoutExercise(id, id, id, group = group, sets = done.mapIndexed { i, it -> SetEntry("$id$i", done = it) })
        fun workout(vararg entries: WorkoutExercise) = Workout("w", "Push", 0, exercises = entries.toList())
        // A superset goes back and forth, also when this exercise has more sets.
        assertEquals(1, WorkoutSteps.goesTo(workout(entry("a", 1, true, false), entry("b", 1, false), entry("c", null, false)), 0))
        assertEquals(0, WorkoutSteps.goesTo(workout(entry("a", 1, true, false), entry("b", 1, true), entry("c", null, false)), 1))
        // An exercise with open sets keeps its place.
        assertNull(WorkoutSteps.goesTo(workout(entry("a", null, true, false), entry("b", null, false)), 0))
        assertEquals(1, WorkoutSteps.goesTo(workout(entry("a", null, true), entry("b", null, false)), 0))
        // What was skipped comes after the last one.
        assertEquals(0, WorkoutSteps.goesTo(workout(entry("a", null, false), entry("b", null, true)), 1))
        assertNull(WorkoutSteps.goesTo(workout(entry("a", null, true), entry("b", null, true)), 1))
        assertEquals(1, WorkoutSteps.firstOpen(workout(entry("a", null, true), entry("b", null, false))))
        assertEquals(0, WorkoutSteps.firstOpen(workout(entry("a", null, true))))
    }
}
