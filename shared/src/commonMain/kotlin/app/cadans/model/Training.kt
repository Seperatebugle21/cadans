package app.cadans.model

import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

@Serializable
enum class SetKind { Warmup, Working, Drop, Failure }

/** One performed set. Empty fields mean "not recorded" and are never treated as zero. */
@Serializable
data class SetEntry(
    val id: String,
    val kind: SetKind = SetKind.Working,
    val weightKg: Double? = null,
    val reps: Int? = null,
    val seconds: Int? = null,
    val metres: Double? = null,
    val rpe: Double? = null,
    val rir: Int? = null,
    val done: Boolean = false,
) {
    val volumeKg: Double get() = if (done && kind != SetKind.Warmup) (weightKg ?: 0.0) * (reps ?: 0) else 0.0
    val countsAsWork: Boolean get() = done && kind != SetKind.Warmup
}

/** Exercises that share a [group] are done back to back: two make a superset, three or more a circuit. */
@Serializable
data class WorkoutExercise(
    val id: String,
    val exerciseId: String,
    val name: String,
    val group: Int? = null,
    val restSeconds: Int = 120,
    val note: String = "",
    val sets: List<SetEntry> = emptyList(),
)

@Serializable
data class Workout(
    val id: String,
    val name: String,
    val startedAtMs: Long,
    val endedAtMs: Long? = null,
    val routineId: String? = null,
    val exercises: List<WorkoutExercise> = emptyList(),
    /** How hard the whole session felt, 1 to 10. Drives the training load estimate. */
    val effort: Int? = null,
    val note: String = "",
) {
    val isActive: Boolean get() = endedAtMs == null
    val volumeKg: Double get() = exercises.sumOf { e -> e.sets.sumOf { it.volumeKg } }
    val workingSets: Int get() = exercises.sumOf { e -> e.sets.count { it.countsAsWork } }
    val minutes: Int get() = endedAtMs?.let { ((it - startedAtMs) / 60_000).toInt().coerceAtLeast(0) } ?: 0
}

@Serializable
data class RepRange(val low: Int, val high: Int) {
    init {
        require(low in 1..high) { "Rep range $low to $high is not valid" }
    }
}

@Serializable
data class RoutineExercise(
    val id: String,
    val exerciseId: String,
    val name: String,
    val sets: Int = 3,
    val reps: RepRange = RepRange(8, 12),
    val restSeconds: Int = 120,
    val group: Int? = null,
)

@Serializable
data class Routine(
    val id: String,
    val name: String,
    val plan: String? = null,
    val order: Int = 0,
    val exercises: List<RoutineExercise> = emptyList(),
    /** Null when it is done whenever somebody feels like it. */
    val schedule: Schedule? = null,
)

/** When a routine is meant to be done: on fixed days of the week, or a number of days after the last time. */
@Serializable
data class Schedule(
    /** The first day that counts. */
    val from: LocalDate,
    /** 1 is Monday, 7 is Sunday. */
    val weekdays: Set<Int> = emptySet(),
    val everyDays: Int? = null,
) {
    val isEmpty: Boolean get() = weekdays.isEmpty() && everyDays == null
}

/** The ways in which a routine can come back. */
enum class Repeat { None, Weekdays, Every }

val Schedule?.repeat: Repeat get() = if (this == null) Repeat.None else if (everyDays != null) Repeat.Every else Repeat.Weekdays

/** A planned day that somebody decided to leave out. */
@Serializable
data class Skip(val id: String, val routineId: String, val day: LocalDate)

enum class MovementPattern { Squat, Hinge, Lunge, PushHorizontal, PushVertical, PullHorizontal, PullVertical, Core, Isolation, Carry, Jump, Cardio, Stretch }

@Serializable
enum class Muscle {
    Quads, Hamstrings, Glutes, Calves, Adductors, Abductors, Chest, Shoulders, Triceps, Biceps, Forearms,
    Lats, UpperBack, LowerBack, Traps, Abs, Neck,
}

@Serializable
data class Exercise(
    val id: String,
    val name: String,
    val pattern: String,
    val level: Experience,
    val equipment: Equipment?,
    val primary: List<Muscle>,
    val secondary: List<Muscle>,
    val compound: Boolean,
    val category: String,
    val custom: Boolean = false,
) {
    val movement: MovementPattern
        get() = MovementPattern.entries.firstOrNull { it.name == pattern } ?: MovementPattern.Isolation
}
