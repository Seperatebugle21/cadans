package app.cadans

import app.cadans.model.Experience
import app.cadans.model.Muscle
import app.cadans.model.RepRange
import app.cadans.model.RoutineExercise
import app.cadans.model.SetEntry
import app.cadans.model.SetKind
import app.cadans.model.Workout
import app.cadans.model.WorkoutExercise
import app.cadans.store.Days
import app.cadans.training.Holds
import app.cadans.training.ProgressStep
import app.cadans.training.Progression
import app.cadans.training.RecordKind
import app.cadans.training.Strength
import app.cadans.training.TrainingLoad
import app.cadans.training.VolumeGuide
import app.cadans.training.VolumeVerdict
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

private var ids = 0

internal fun set(kg: Double?, reps: Int?, kind: SetKind = SetKind.Working, done: Boolean = true, rir: Int? = null, seconds: Int? = null) =
    SetEntry("s${ids++}", kind, kg, reps, seconds, rir = rir, done = done)

internal fun session(day: Int, exercise: String, vararg sets: SetEntry) = Workout(
    "w${ids++}", "Test", day * 86_400_000L, day * 86_400_000L + 3_600_000L,
    exercises = listOf(WorkoutExercise("e${ids++}", exercise, exercise, sets = sets.toList())),
)

class TrainingTest {
    private val plan = RoutineExercise("r", "squat", "Squat", sets = 3, reps = RepRange(6, 10))

    @Test
    fun estimatedMaxIsTheWeightForASingle() = assertEquals(140.0, Strength.estimatedMax(set(140.0, 1)))

    @Test
    fun estimatedMaxLiesBetweenBothFormulas() {
        // Epley gives 116.67 and Brzycki 112.5 for 100 kg x 5.
        assertEquals(114.58, Strength.estimatedMax(set(100.0, 5))!!, 0.01)
    }

    @Test
    fun repsInReserveRaiseTheEstimate() =
        assertEquals(Strength.estimatedMax(set(100.0, 7)), Strength.estimatedMax(set(100.0, 5, rir = 2)))

    @Test
    fun noEstimateWhereTheFormulasFail() {
        assertNull(Strength.estimatedMax(set(40.0, 20)))
        assertNull(Strength.estimatedMax(set(null, 10)))
        assertNull(Strength.estimatedMax(set(60.0, 5, kind = SetKind.Warmup)))
        assertNull(Strength.estimatedMax(set(60.0, 5, done = false)))
    }

    @Test
    fun firstSessionIsABaselineAndNotARecord() = assertTrue(Strength.records(session(1, "squat", set(100.0, 5)), emptyList()).isEmpty())

    @Test
    fun recordsCompareWithEarlierSessionsOnly() {
        val first = session(1, "squat", set(100.0, 5))
        val later = session(9, "squat", set(200.0, 5))
        val records = Strength.records(session(5, "squat", set(105.0, 5)), listOf(first, later))
        assertEquals(setOf(RecordKind.HeaviestWeight, RecordKind.EstimatedMax), records.map { it.kind }.toSet())
        assertEquals(100.0, records.first { it.kind == RecordKind.HeaviestWeight }.previous)
    }

    @Test
    fun bodyweightExercisesTrackReps() {
        val records = Strength.records(session(2, "pushup", set(null, 22)), listOf(session(1, "pushup", set(null, 20))))
        assertEquals(listOf(RecordKind.MostReps), records.map { it.kind })
    }

    @Test
    fun warmupsDoNotCountAsVolume() {
        val workout = session(1, "squat", set(60.0, 5, kind = SetKind.Warmup), set(100.0, 5), set(100.0, 5, done = false))
        assertEquals(500.0, workout.volumeKg)
        assertEquals(1, workout.workingSets)
    }

    @Test
    fun secondaryMusclesGetHalfASet() {
        val sets = Strength.setsPerMuscle(listOf(session(1, "squat", set(100.0, 5), set(100.0, 5)))) { listOf(Muscle.Quads) to listOf(Muscle.Glutes) }
        assertEquals(mapOf(Muscle.Quads to 2.0, Muscle.Glutes to 1.0), sets)
    }

    @Test
    fun platesReportWhatCannotBeLoaded() {
        assertEquals(listOf(25.0, 15.0) to 0.0, Strength.plates(100.0))
        assertEquals(listOf(20.0, 1.25) to 1.0, Strength.plates(63.5))
        assertEquals(emptyList<Double>() to -5.0, Strength.plates(15.0))
    }

    @Test
    fun warmupRampsUpAndSkipsStepsBelowTheBar() {
        assertEquals(listOf(50.0 to 8, 70.0 to 5, 85.0 to 2), Strength.warmup(100.0))
        assertTrue(Strength.warmup(20.0).isEmpty())
    }

    @Test
    fun newExerciseHasNoInventedWeight() {
        val next = Progression.next(plan, emptyList(), lowerBody = true)
        assertEquals(ProgressStep.Start, next.step)
        assertNull(next.weightKg)
    }

    @Test
    fun weightGoesUpOnceEverySetReachesTheTop() {
        val history = listOf(session(1, "squat", set(100.0, 10), set(100.0, 10), set(100.0, 10)))
        val next = Progression.next(plan, history, lowerBody = true)
        assertEquals(ProgressStep.AddWeight, next.step)
        assertEquals(105.0, next.weightKg)
        assertEquals(6, next.count)
        assertEquals(102.5, Progression.next(plan, history, lowerBody = false).weightKg)
    }

    @Test
    fun skippedSetsBlockAWeightIncrease() {
        val history = listOf(session(1, "squat", set(100.0, 10), set(100.0, 10)))
        assertEquals(ProgressStep.AddReps, Progression.next(plan, history, lowerBody = true).step)
    }

    @Test
    fun oneBadDayRepeatsAndTwoReduce() {
        val bad = session(2, "squat", set(100.0, 4), set(100.0, 3), set(100.0, 3))
        val worse = session(5, "squat", set(100.0, 4), set(100.0, 4), set(100.0, 3))
        assertEquals(ProgressStep.Repeat, Progression.next(plan, listOf(bad), lowerBody = true).step)
        val next = Progression.next(plan, listOf(bad, worse), lowerBody = true)
        assertEquals(ProgressStep.Reduce, next.step)
        assertEquals(90.0, next.weightKg)
    }

    @Test
    fun whatIsHeldGetsFiveSecondsMoreEachTime() {
        val plank = RoutineExercise("r", "plank", "Plank", sets = 2, reps = Holds.range(40), timed = true)
        fun held(vararg seconds: Int) = listOf(session(1, "plank", *seconds.map { SetEntry("$it", seconds = it, done = true) }.toTypedArray()))
        fun next(vararg seconds: Int) = Progression.next(plank, held(*seconds), lowerBody = false)
        assertEquals(RepRange(20, 40), plank.reps)
        assertEquals(20, Progression.next(plank, emptyList(), lowerBody = false).count)
        assertEquals(25, next(20, 20).count)
        assertEquals(30, next(32, 27).count)
        assertEquals(45, next(40, 40).count)
        assertEquals(ProgressStep.Repeat, next(12, 10).step)
        // Repetitions from before say nothing about seconds.
        assertEquals(ProgressStep.Start, Progression.next(plank, listOf(session(1, "plank", SetEntry("a", reps = 12, done = true))), lowerBody = false).step)
    }

    @Test
    fun aLongerHoldIsARecordOnlyWithoutAWeight() {
        fun held(day: Int, seconds: Int, kg: Double? = null) = session(day, "plank", SetEntry("$day", weightKg = kg, seconds = seconds, done = true))
        assertEquals(listOf(RecordKind.LongestHold to 50.0), Strength.records(held(2, 50), listOf(held(1, 40))).map { it.kind to it.value })
        assertEquals(listOf(RecordKind.HeaviestWeight to 10.0), Strength.records(held(2, 50, 10.0), listOf(held(1, 60, 5.0))).map { it.kind to it.value })
    }

    @Test
    fun steadyTrainingGivesARatioNearOne() {
        val start = Days.of(2026, 1, 1)
        val daily = (0 until 120).associate { Days.shift(start, it) to 300.0 }
        val last = TrainingLoad.series(daily, Days.shift(start, 119), 1).single()
        assertEquals(1.0, last.ratio!!, 0.01)
    }

    @Test
    fun aSuddenHardWeekRaisesTheRatio() {
        val start = Days.of(2026, 1, 1)
        val daily = (0 until 60).associate { Days.shift(start, it) to if (it < 53) 200.0 else 700.0 }
        assertTrue(TrainingLoad.series(daily, Days.shift(start, 59), 1).single().ratio!! > 1.4)
    }

    @Test
    fun volumeRangesGrowWithExperience() {
        assertEquals(VolumeVerdict.InRange, VolumeGuide.verdict(6.0, Experience.Beginner))
        assertEquals(VolumeVerdict.Low, VolumeGuide.verdict(6.0, Experience.Advanced))
        assertEquals(VolumeVerdict.High, VolumeGuide.verdict(14.0, Experience.Beginner))
    }
}
