package app.cadans.training

import app.cadans.model.Experience
import app.cadans.model.Muscle
import app.cadans.model.RoutineExercise
import app.cadans.model.Workout
import app.cadans.model.WorkoutExercise
import kotlin.math.max
import kotlin.math.round

enum class ProgressStep { Start, AddWeight, AddReps, Repeat, Reduce }

/** What to do next for one exercise, with the sets it is based on. A suggestion, never applied by itself. */
data class NextTarget(val step: ProgressStep, val weightKg: Double?, val reps: Int, val basedOn: List<Pair<Double?, Int>>)

/**
 * Double progression: first add reps inside the range, then add weight and start at the bottom again.
 * Weight only goes down after the bottom of the range was missed twice in a row at the same load.
 */
object Progression {
    fun next(plan: RoutineExercise, history: List<Workout>, lowerBody: Boolean, stepKg: Double = 2.5): NextTarget {
        val sessions = history.filter { !it.isActive }.sortedByDescending { it.startedAtMs }
            .mapNotNull { w -> w.exercises.firstOrNull { it.exerciseId == plan.exerciseId }?.takeIf { workReps(it).isNotEmpty() } }
        val last = sessions.firstOrNull() ?: return NextTarget(ProgressStep.Start, null, plan.reps.low, emptyList())
        val load = topLoad(last)
        val sets = last.sets.filter { it.countsAsWork && it.reps != null && it.weightKg == load }
        val reps = sets.mapNotNull { it.reps }
        val done = sets.map { it.weightKg to (it.reps ?: 0) }

        val finished = reps.size >= plan.sets
        if (finished && reps.all { it >= plan.reps.high }) {
            if (load == null || load <= 0) return NextTarget(ProgressStep.AddReps, load, reps.min() + 1, done)
            return NextTarget(ProgressStep.AddWeight, load + increment(load, lowerBody, stepKg), plan.reps.low, done)
        }
        if (reps.max() < plan.reps.low) {
            val before = sessions.getOrNull(1)
            val missedBefore = before != null && topLoad(before) == load && workReps(before).max() < plan.reps.low
            if (missedBefore && load != null && load > stepKg) {
                return NextTarget(ProgressStep.Reduce, roundTo(load * 0.9, stepKg), plan.reps.low, done)
            }
            return NextTarget(ProgressStep.Repeat, load, plan.reps.low, done)
        }
        return NextTarget(ProgressStep.AddReps, load, (reps.min() + 1).coerceIn(plan.reps.low, plan.reps.high), done)
    }

    private fun workReps(e: WorkoutExercise): List<Int> = e.sets.filter { it.countsAsWork }.mapNotNull { it.reps }

    private fun topLoad(e: WorkoutExercise): Double? = e.sets.filter { it.countsAsWork && it.reps != null }.mapNotNull { it.weightKg }.maxOrNull()

    /** About 2.5 % for upper body and 5 % for lower body, but at least one plate step. */
    private fun increment(load: Double, lowerBody: Boolean, step: Double): Double =
        max(step, roundTo(load * if (lowerBody) 0.05 else 0.025, step))

    private fun roundTo(value: Double, step: Double): Double = round(value / step) * step
}

enum class VolumeVerdict { Low, InRange, High }

/** Weekly working sets per muscle that suit most people at each level. Broad ranges, not hard limits. */
object VolumeGuide {
    fun range(experience: Experience): IntRange = when (experience) {
        Experience.Beginner -> 5..12
        Experience.Intermediate -> 8..18
        Experience.Advanced -> 10..22
    }

    val trackedMuscles = listOf(
        Muscle.Chest, Muscle.UpperBack, Muscle.Lats, Muscle.Shoulders, Muscle.Quads, Muscle.Hamstrings,
        Muscle.Glutes, Muscle.Biceps, Muscle.Triceps, Muscle.Calves, Muscle.Abs,
    )

    fun verdict(sets: Double, experience: Experience): VolumeVerdict {
        val range = range(experience)
        return if (sets < range.first) VolumeVerdict.Low else if (sets > range.last) VolumeVerdict.High else VolumeVerdict.InRange
    }
}
