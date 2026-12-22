package app.cadans.training

import app.cadans.model.Equipment
import app.cadans.model.Exercise
import app.cadans.model.MovementPattern
import app.cadans.model.RoutineExercise
import app.cadans.model.SetEntry
import app.cadans.model.SetKind
import app.cadans.model.Workout
import app.cadans.model.WorkoutExercise

/** What a set of an exercise is counted in. */
enum class Counting {
    WeightAndReps, Reps, WeightAndTime, Time;

    val timed: Boolean get() = this == Time || this == WeightAndTime
    val weighed: Boolean get() = this == WeightAndReps || this == WeightAndTime
}

/** The small decisions during a workout, the same on both platforms. */
object WorkoutSteps {
    /** [before] are the sets of last time. */
    fun counting(exercise: Exercise?, entry: WorkoutExercise, before: List<SetEntry>): Counting {
        val weighed = (entry.sets + before).any { it.weightKg != null }
        if (entry.timed ?: (exercise?.timed == true || entry.sets.any { it.seconds != null })) {
            val carried = exercise?.movement == MovementPattern.Carry || (exercise?.equipment in LOADS && exercise?.movement !in LIGHT)
            return if (weighed || carried) Counting.WeightAndTime else Counting.Time
        }
        return if (exercise?.equipment == Equipment.Bodyweight && !weighed) Counting.Reps else Counting.WeightAndReps
    }

    /** A set without a count is not a set, so it cannot be checked off. */
    fun canCheck(set: SetEntry, counting: Counting): Boolean = set.done || (if (counting.timed) set.seconds else set.reps) != null

    /** Another way to count makes the numbers of a set that is done wrong, so that is only for an exercise that still has to start. */
    fun canSwitch(entry: WorkoutExercise): Boolean = entry.sets.none { it.done }

    /** Within a superset the pause comes after the last exercise of the group. */
    fun restAfter(workout: Workout, index: Int): Int {
        val exercise = workout.exercises[index]
        val next = workout.exercises.getOrNull(index + 1)
        return if (exercise.group != null && next?.group == exercise.group) 0 else exercise.restSeconds
    }

    /** The name of the exercise that follows the set [doneId], or null when everything is done. */
    fun nextUp(workout: Workout, index: Int, doneId: String): String? {
        val exercise = workout.exercises[index]
        if (exercise.sets.any { !it.done && it.id != doneId }) return exercise.name
        return workout.exercises.drop(index + 1).firstOrNull { e -> e.sets.any { !it.done } }?.name
    }

    /** The exercise to show after a set of [index]: the next one of its superset, or another one once this one is done. Null means stay. */
    fun goesTo(workout: Workout, index: Int): Int? {
        fun next(among: List<Int>) = (among.filter { it > index } + among.filter { it < index }).firstOrNull { i -> workout.exercises[i].sets.any { !it.done } }
        val here = workout.exercises[index]
        if (here.group != null) next(workout.exercises.indices.filter { workout.exercises[it].group == here.group })?.let { return it }
        return if (here.sets.any { !it.done }) null else next(workout.exercises.indices.toList())
    }

    /** The exercise where a workout goes on. */
    fun firstOpen(workout: Workout): Int = workout.exercises.indexOfFirst { e -> e.sets.any { !it.done } }.coerceAtLeast(0)

    fun openSets(workout: Workout): Int = workout.exercises.sumOf { e -> e.sets.count { !it.done } }

    /** The load a warm-up can lead to, or null when a warm-up makes no sense or is already there. */
    fun warmupTarget(entry: WorkoutExercise): Double? =
        entry.sets.firstOrNull { it.kind == SetKind.Working && it.seconds == null }?.weightKg?.takeIf { kg -> kg > 20 && entry.sets.none { it.kind == SetKind.Warmup } }

    /** The load of the next set that goes on a bar of 20 kg. */
    fun barLoad(exercise: Exercise?, entry: WorkoutExercise): Double? =
        if (exercise?.equipment != Equipment.Barbell) null else entry.sets.firstOrNull { !it.done && it.weightKg != null }?.weightKg?.takeIf { it >= 20 }

    /** "1", "2" and so on for the sets that count. A warm-up gets a dot. */
    fun marks(sets: List<SetEntry>): List<String> {
        var number = 0
        return sets.map { if (it.kind == SetKind.Warmup) "•" else "${++number}" }
    }

    private val LOADS = setOf(Equipment.Dumbbell, Equipment.Barbell, Equipment.Kettlebell, Equipment.Cable, Equipment.Machine)
    private val LIGHT = setOf(MovementPattern.Stretch, MovementPattern.Cardio)
}

/** Supersets in a routine. Exercises with the same group number are neighbours and done back to back. */
object Supersets {
    fun linked(list: List<RoutineExercise>, index: Int): Boolean = list[index].group != null && list.getOrNull(index + 1)?.group == list[index].group

    /** Joins the exercise with the next one, or cuts the superset after it. */
    fun link(list: List<RoutineExercise>, index: Int, on: Boolean): List<RoutineExercise> {
        val next = list.getOrNull(index + 1) ?: return list
        val free = (list.mapNotNull { it.group }.maxOrNull() ?: 0) + 1
        val current = list[index]
        return if (on) {
            val group = current.group ?: next.group ?: free
            list.mapIndexed { i, e -> if (i == index || i == index + 1 || (next.group != null && e.group == next.group)) e.copy(group = group) else e }
        } else {
            tidy(list.mapIndexed { i, e -> if (i > index && e.group == current.group) e.copy(group = free) else e })
        }
    }

    fun move(list: List<RoutineExercise>, index: Int, by: Int): List<RoutineExercise> {
        val to = index + by
        if (index !in list.indices || to !in list.indices) return list
        return tidy(list.toMutableList().apply { add(to, removeAt(index)) })
    }

    /** A group needs neighbours. One exercise alone is not a superset. */
    fun tidy(list: List<RoutineExercise>): List<RoutineExercise> {
        var number = 0
        return list.mapIndexed { i, e ->
            val before = list.getOrNull(i - 1)?.group
            val after = list.getOrNull(i + 1)?.group
            when {
                e.group == null || (before != e.group && after != e.group) -> e.copy(group = null)
                before != e.group -> e.copy(group = ++number)
                else -> e.copy(group = number)
            }
        }
    }
}
