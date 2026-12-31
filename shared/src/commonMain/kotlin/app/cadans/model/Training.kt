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
    /** Counted in seconds or in repetitions. Null is what the exercise itself says. */
    val timed: Boolean? = null,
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
    /** What it burned above resting, or null when that is not known. Never for somebody under 18. */
    val energyKcal: Double? = null,
    /** True when [energyKcal] comes from a formula and not from a device. */
    val energyEstimated: Boolean = false,
    val averageHeartRate: Int? = null,
    /** Filled in afterwards. The day is right, but nobody measured the hour, and how long it took is what somebody said. */
    val byHand: Boolean = false,
    /** The muscles that somebody pointed at, for a training of which only the name is known. */
    val muscles: List<Muscle> = emptyList(),
) {
    val isActive: Boolean get() = endedAtMs == null
    val volumeKg: Double get() = exercises.sumOf { e -> e.sets.sumOf { it.volumeKg } }
    val workingSets: Int get() = exercises.sumOf { e -> e.sets.count { it.countsAsWork } }
    val minutes: Int get() = endedAtMs?.let { ((it - startedAtMs) / 60_000).toInt().coerceAtLeast(0) } ?: 0
}

/** Repetitions, or seconds for something that is held. */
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
    /** True when [reps] are seconds. Null in what was saved before an exercise could be held. */
    val timed: Boolean? = null,
    /** The weight that a programme asks for. Without one the weight follows from the last time. */
    val kg: Double? = null,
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

/** A planned day that somebody moved, once, to another day of that week. */
@Serializable
data class Postponed(val id: String, val routineId: String, val day: LocalDate, val to: LocalDate)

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
    /** How long a set of it usually lasts, or 0 when it is counted in repetitions. */
    val seconds: Int = 0,
) {
    val timed: Boolean get() = seconds > 0

    val movement: MovementPattern
        get() = MovementPattern.entries.firstOrNull { it.name == pattern } ?: MovementPattern.Isolation
}

/** How to do an exercise and what to watch out for, each in one or a few sentences. */
data class Guide(val how: String, val watch: String)

/** Something that somebody did without a training, such as fifty burpees in between. It is no workout, just as what is done for a challenge. */
@Serializable
data class ExtraWork(
    val id: String,
    val day: LocalDate,
    val exerciseId: String,
    val name: String,
    /** How many times, or how many seconds when it is [timed]. */
    val amount: Int,
    val timed: Boolean = false,
    /** The weight that was used, when somebody filled one in. */
    val kg: Double? = null,
    val atMs: Long,
)

/** How many times in one go, or how many seconds, for an exercise without a weight. Somebody wrote it down apart from a training. */
@Serializable
data class Feat(
    val id: String,
    val exerciseId: String,
    val name: String,
    /** How many times, or how many seconds when it is [timed]. */
    val amount: Int,
    val timed: Boolean = false,
    val day: LocalDate,
    val atMs: Long,
)

/** An exercise that somebody wants to see first between the records. The id is that of the exercise. */
@Serializable
data class Pin(val id: String, val atMs: Long)

/** Where somebody can put a tape around. */
@Serializable
enum class Spot { Waist, Hips, Chest, Arm, Leg }

/** How far it is around one place of the body on one day. */
@Serializable
data class Girth(val id: String, val spot: Spot, val cm: Double, val day: LocalDate, val atMs: Long)

/** What this person did for a challenge on one day. It stands next to the workouts of that day and is not one itself. */
@Serializable
data class ChallengeWork(
    val id: String,
    val day: LocalDate,
    /** The exercise, as whoever made the challenge wrote it. */
    val what: String,
    /** How many times, or how many seconds when it is [timed]. */
    val reps: Int,
    val challengeId: String,
    /** The name of the challenge, when it has one. */
    val challenge: String? = null,
    val timed: Boolean = false,
)
