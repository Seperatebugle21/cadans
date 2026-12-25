package app.cadans

import app.cadans.model.SetEntry
import app.cadans.model.WorkoutExercise
import app.cadans.store.Days
import app.cadans.training.RecordKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The heaviest weights that somebody writes down by hand. */
class LiftTest {
    private val now = TestNow()
    private val core = core(now)
    private val training = core.training
    private val bench = training.exercise("barbell-bench-press-medium-grip")!!

    private fun train(kg: Double, reps: Int) {
        val workout = training.start(null, "Gym")
        val entry = WorkoutExercise("e", bench.id, bench.name, sets = listOf(SetEntry("s", weightKg = kg, reps = reps, done = true)))
        now.time += 60_000
        training.finish(workout.copy(exercises = listOf(entry)), null)
        now.time += 60_000
    }

    @Test
    fun onlyAHeavierWeightIsANewRecord() {
        assertTrue(training.lifts().isEmpty())
        assertNull(training.lift(bench.id))
        assertTrue(training.addLift(bench, 80.0, 1, now.today()))
        now.time += 60_000
        assertFalse(training.addLift(bench, 80.0, 1, now.today()))
        assertFalse(training.addLift(bench, 77.5, 3, now.today()))
        assertTrue(training.addLift(bench, 82.5, 1, now.today()))
        val lift = training.lifts().single()
        assertEquals(82.5, lift.best?.kg)
        assertEquals(4, lift.marks.size)
        // Three times 77.5 says more than one time 82.5. Still the record stays what was really lifted.
        assertEquals(83.65, lift.marks.first { it.reps == 3 }.estimatedMax!!, 0.1)
    }

    @Test
    fun aRecordOfLongAgoStandsOnItsOwnDay() {
        training.addLift(bench, 90.0, 1, now.today())
        assertFalse(training.addLift(bench, 70.0, 1, Days.shift(now.today(), -30)))
        assertEquals(listOf(90.0, 70.0), training.lift(bench.id)!!.marks.map { it.kg })
        assertFalse(training.addLift(bench, 200.0, 1, Days.shift(now.today(), 1)))
    }

    @Test
    fun trainingsCountAsWell() {
        train(85.0, 5)
        // Only what somebody writes down makes a card, otherwise there would be one for every exercise.
        assertTrue(training.lifts().isEmpty())
        assertEquals(85.0, training.lift(bench.id)?.best?.kg)
        assertFalse(training.addLift(bench, 80.0, 1, now.today()))
        assertEquals(listOf(null, 85.0), training.lifts().single().let { listOf(it.best?.id, it.best?.kg) })
        // A weight that was written down is the one to beat in a training.
        now.time += 60_000
        training.addLift(bench, 100.0, 1, now.today())
        now.time += 60_000
        val workout = training.start(null, "Gym")
        val set = SetEntry("s", weightKg = 90.0, reps = 1, done = true)
        val records = training.finish(workout.copy(exercises = listOf(WorkoutExercise("e", bench.id, bench.name, sets = listOf(set)))), null)!!.records
        assertTrue(records.none { it.kind == RecordKind.HeaviestWeight || it.kind == RecordKind.EstimatedMax })
    }

    @Test
    fun aDeletedOneCanComeBack() {
        training.addLift(bench, 100.0, 1, now.today())
        training.deleteLift(training.lift(bench.id)!!.marks.single().id!!)
        assertTrue(training.lifts().isEmpty())
        val item = core.trash.items().single()
        assertTrue("100 kg" in item.title, item.title)
        core.trash.restore(item)
        assertEquals(100.0, training.lifts().single().best?.kg)
    }

    @Test
    fun whatNobodyCanLiftIsNotKept() {
        for ((kg, reps) in listOf(0.0 to 1, -5.0 to 1, 1500.0 to 1, 80.0 to 0, 80.0 to 101)) assertFalse(training.addLift(bench, kg, reps, now.today()))
        assertTrue(training.lifts().isEmpty())
    }

    @Test
    fun itSurvivesTheBackupOfAnOwnExercise() {
        val own = training.createExercise("Sandbag to shoulder", null, listOf(app.cadans.model.Muscle.Glutes), emptyList(), compound = true, timed = false)
        assertTrue(training.addLift(own, 60.0, 2, now.today()))
        training.deleteExercise(own.id)
        // The name stays with the record, also when the exercise is gone.
        assertEquals("Sandbag to shoulder", training.lifts().single().name)
        assertNotNull(training.lift(own.id))
    }
}
