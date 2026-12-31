package app.cadans.training

import app.cadans.model.ActivityType
import app.cadans.model.Exercise
import app.cadans.model.MovementPattern
import app.cadans.model.Muscle
import app.cadans.model.SetEntry
import kotlin.math.roundToInt

enum class Readiness { Tired, Recovering, Ready }

/** How a muscle is doing. [tired] goes from 0, rested, to 1. [readyAtMs] is null when it is ready now. */
data class MuscleState(val muscle: Muscle, val tired: Double, val readyAtMs: Long?, val trainedAtMs: Long?) {
    val readiness: Readiness get() = when {
        tired >= MuscleFatigue.TIRED -> Readiness.Tired
        tired >= MuscleFatigue.READY -> Readiness.Recovering
        else -> Readiness.Ready
    }

    /** How far it has recovered. */
    val percent: Int get() = ((1 - tired) * 100).roundToInt()
}

/** What a muscle had to do at one moment, in hard sets of an exercise that is meant for it. */
class Strain(val atMs: Long, val sets: Map<Muscle, Double>)

/**
 * An estimate of how tired each muscle is. After a few sets a muscle needs a day to a day and a half, after many sets
 * up to three days and a half. That follows what studies find on average. Nobody measures anything here.
 */
object MuscleFatigue {
    const val TIRED = 0.5
    const val READY = 0.15

    /** Nothing before this still counts. */
    const val DAYS = 4
    private const val HOUR = 3_600_000L
    private const val LONGEST = 84.0

    fun states(strains: List<Strain>, nowMs: Long): List<MuscleState> = Muscle.entries.map { muscle ->
        val own = strains.filter { it.atMs <= nowMs && (it.sets[muscle] ?: 0.0) >= 0.5 }
        val tired = tired(own, muscle, nowMs)
        val ready = if (tired < READY) null else (1..LONGEST.toInt() + 1).map { nowMs + it * HOUR }.firstOrNull { tired(own, muscle, it) < READY }
        MuscleState(muscle, tired, ready, own.maxOfOrNull { it.atMs })
    }

    private fun tired(strains: List<Strain>, muscle: Muscle, atMs: Long): Double = strains.sumOf { strain ->
        val sets = strain.sets.getValue(muscle)
        val needed = (24 + 6 * sets).coerceAtMost(LONGEST)
        val passed = (atMs - strain.atMs).toDouble() / HOUR
        (sets / 6).coerceAtMost(1.0) * (1 - passed / needed).coerceAtLeast(0.0)
    }.coerceAtMost(1.0)

    /** How hard the whole training was, from 1 to 10. A normal one counts as it is. */
    internal fun effort(rated: Int?): Double = 0.7 + (rated ?: 6) * 0.05

    /** The sets of one exercise per muscle. Muscles that help count half, stretching does not tire. */
    internal fun of(exercise: Exercise, sets: List<SetEntry>): Map<Muscle, Double> {
        if (exercise.movement == MovementPattern.Stretch) return emptyMap()
        val work = sets.filter { it.countsAsWork }
        // Ten minutes on a treadmill are as much as one hard set.
        val count = if (exercise.movement == MovementPattern.Cardio) work.sumOf { (it.seconds ?: 60) / 600.0 } else work.size.toDouble()
        return shared(exercise, count)
    }

    /** What was done for a challenge or in between, at once or during the day: fifteen times, or three quarters of a minute, is a set. */
    internal fun of(exercise: Exercise, count: Int, timed: Boolean): Map<Muscle, Double> = when {
        exercise.movement == MovementPattern.Stretch -> emptyMap()
        !timed -> shared(exercise, count / 15.0)
        else -> shared(exercise, count / (if (exercise.movement == MovementPattern.Cardio) 600.0 else 45.0))
    }

    /** A training of which only the muscles are known: a set every four minutes, spread over them, and most exercises take more than one. */
    internal fun of(muscles: List<Muscle>, minutes: Int): Map<Muscle, Double> {
        val each = minutes / 4.0 * 1.5 / muscles.size.coerceAtLeast(1)
        return muscles.associateWith { each.coerceIn(2.0, 8.0) }
    }

    private fun shared(exercise: Exercise, sets: Double) = exercise.secondary.associateWith { sets / 2 } + exercise.primary.associateWith { sets }

    /** The sets that an hour of something is worth. What the app does not know, such as an hour in the gym without exercises, stays out. */
    internal fun of(type: ActivityType, minutes: Int): Map<Muscle, Double> = HOURS[type].orEmpty().mapValues { it.value * minutes.coerceAtMost(240) / 60.0 }

    private val HOURS: Map<ActivityType, Map<Muscle, Double>> = mapOf(
        ActivityType.Running to mapOf(Muscle.Quads to 4.0, Muscle.Hamstrings to 4.0, Muscle.Calves to 5.0, Muscle.Glutes to 3.0),
        ActivityType.Walking to mapOf(Muscle.Calves to 0.6, Muscle.Quads to 0.4),
        ActivityType.Hiking to mapOf(Muscle.Quads to 2.0, Muscle.Calves to 2.0, Muscle.Glutes to 2.0, Muscle.Hamstrings to 1.0),
        ActivityType.Cycling to mapOf(Muscle.Quads to 4.0, Muscle.Glutes to 2.5, Muscle.Hamstrings to 1.5, Muscle.Calves to 1.5),
        ActivityType.MountainBiking to mapOf(Muscle.Quads to 4.5, Muscle.Glutes to 3.0, Muscle.Hamstrings to 2.0, Muscle.Calves to 2.0, Muscle.Forearms to 1.5),
        ActivityType.Swimming to mapOf(Muscle.Shoulders to 4.0, Muscle.Lats to 4.0, Muscle.UpperBack to 2.5, Muscle.Triceps to 2.0, Muscle.Abs to 1.5),
        ActivityType.Calisthenics to mapOf(Muscle.Chest to 4.0, Muscle.Lats to 4.0, Muscle.Shoulders to 3.0, Muscle.Triceps to 3.0, Muscle.Abs to 3.0, Muscle.Biceps to 2.0, Muscle.Quads to 2.0),
        ActivityType.TeamSport to mapOf(Muscle.Quads to 4.0, Muscle.Hamstrings to 4.0, Muscle.Calves to 4.0, Muscle.Glutes to 3.0, Muscle.Adductors to 2.5),
        ActivityType.Racket to mapOf(Muscle.Calves to 3.0, Muscle.Quads to 3.0, Muscle.Forearms to 3.0, Muscle.Shoulders to 2.5, Muscle.Glutes to 2.0),
        ActivityType.Rowing to mapOf(Muscle.UpperBack to 4.0, Muscle.Lats to 4.0, Muscle.Quads to 4.0, Muscle.Hamstrings to 2.0, Muscle.LowerBack to 2.5, Muscle.Biceps to 2.0, Muscle.Glutes to 2.0),
    )
}
