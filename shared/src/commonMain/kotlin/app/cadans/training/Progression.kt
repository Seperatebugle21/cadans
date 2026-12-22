package app.cadans.training

import app.cadans.model.Experience
import app.cadans.model.Muscle
import app.cadans.model.RepRange
import app.cadans.model.RoutineExercise
import app.cadans.model.SetEntry
import app.cadans.model.Workout
import app.cadans.model.WorkoutExercise
import kotlin.math.max
import kotlin.math.round

enum class ProgressStep { Start, AddWeight, AddReps, Repeat, Reduce }

/**
 * What to do next for one exercise, with the sets it is based on. A suggestion, never applied by itself.
 * [count] are repetitions, or seconds for something that is held.
 */
data class NextTarget(val step: ProgressStep, val weightKg: Double?, val count: Int, val basedOn: List<Pair<Double?, Int>>)

/** Something that is held for a while instead of repeated. */
object Holds {
    /** For an exercise that is normally counted in repetitions. */
    const val USUAL = 40
    const val STEP = 5

    /** From half of [seconds] up to all of it, in steps that somebody can count. */
    fun range(seconds: Int): RepRange = RepRange(whole(seconds / 2), whole(seconds))

    internal fun whole(seconds: Int): Int = (seconds / STEP * STEP).coerceAtLeast(STEP)
}

/**
 * Double progression: first add reps inside the range, then add weight and start at the bottom again.
 * Weight only goes down after the bottom of the range was missed twice in a row at the same load.
 * What is held gets five seconds more each time instead of one rep.
 */
object Progression {
    fun next(plan: RoutineExercise, history: List<Workout>, lowerBody: Boolean, stepKg: Double = 2.5): NextTarget {
        val count: (SetEntry) -> Int? = if (plan.timed == true) { set -> set.seconds } else { set -> set.reps }
        fun work(e: WorkoutExercise) = e.sets.filter { it.countsAsWork && count(it) != null }
        fun counts(e: WorkoutExercise) = work(e).mapNotNull(count)
        fun load(e: WorkoutExercise) = work(e).mapNotNull { it.weightKg }.maxOrNull()
        fun more(least: Int) = if (plan.timed == true) Holds.whole(least + Holds.STEP) else least + 1

        val sessions = history.filter { !it.isActive }.sortedByDescending { it.startedAtMs }
            .mapNotNull { w -> w.exercises.firstOrNull { it.exerciseId == plan.exerciseId }?.takeIf { work(it).isNotEmpty() } }
        val last = sessions.firstOrNull() ?: return NextTarget(ProgressStep.Start, null, plan.reps.low, emptyList())
        val load = load(last)
        val sets = work(last).filter { it.weightKg == load }
        val reps = sets.mapNotNull(count)
        val done = sets.map { it.weightKg to (count(it) ?: 0) }

        val finished = reps.size >= plan.sets
        if (finished && reps.all { it >= plan.reps.high }) {
            if (load == null || load <= 0) return NextTarget(ProgressStep.AddReps, load, more(reps.min()), done)
            return NextTarget(ProgressStep.AddWeight, load + increment(load, lowerBody, stepKg), plan.reps.low, done)
        }
        if (reps.max() < plan.reps.low) {
            val before = sessions.getOrNull(1)
            val missedBefore = before != null && load(before) == load && counts(before).max() < plan.reps.low
            if (missedBefore && load != null && load > stepKg) {
                return NextTarget(ProgressStep.Reduce, roundTo(load * 0.9, stepKg), plan.reps.low, done)
            }
            return NextTarget(ProgressStep.Repeat, load, plan.reps.low, done)
        }
        return NextTarget(ProgressStep.AddReps, load, more(reps.min()).coerceIn(plan.reps.low, plan.reps.high), done)
    }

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
