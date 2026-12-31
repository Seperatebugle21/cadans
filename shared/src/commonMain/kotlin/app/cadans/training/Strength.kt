package app.cadans.training

import app.cadans.model.Feat
import app.cadans.model.Muscle
import app.cadans.model.SetEntry
import app.cadans.model.Workout
import app.cadans.model.WorkoutExercise
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.round

enum class RecordKind { HeaviestWeight, EstimatedMax, MostReps, LongestHold }

data class PersonalRecord(val exerciseId: String, val name: String, val kind: RecordKind, val value: Double, val previous: Double?)

object Strength {
    /** Rep-max formulas drift apart quickly above this many reps, so no estimate is given there. */
    const val MAX_REPS_FOR_ESTIMATE = 12

    /**
     * Mean of the Epley and Brzycki formulas. Reps in reserve count as reps, because the set was
     * stopped early. Returns null when the set cannot support an estimate.
     */
    fun estimatedMax(set: SetEntry): Double? {
        val weight = set.weightKg ?: return null
        val reps = (set.reps ?: return null) + (set.rir ?: set.rpe?.let { (10 - it).toInt() } ?: 0)
        return if (set.countsAsWork) estimatedMax(weight, reps) else null
    }

    fun estimatedMax(weight: Double, reps: Int): Double? {
        if (weight <= 0 || reps !in 1..MAX_REPS_FOR_ESTIMATE) return null
        if (reps == 1) return weight
        val epley = weight * (1 + reps / 30.0)
        val brzycki = weight * 36.0 / (37.0 - reps)
        return (epley + brzycki) / 2
    }

    fun bestEstimatedMax(exercise: WorkoutExercise): Double? = exercise.sets.mapNotNull(::estimatedMax).maxOrNull()

    private fun bests(exercise: WorkoutExercise): Map<RecordKind, Double> = buildMap {
        val work = exercise.sets.filter { it.countsAsWork }
        val loaded = work.filter { (it.weightKg ?: 0.0) > 0 && (it.reps ?: it.seconds ?: 0) > 0 }
        loaded.maxOfOrNull { it.weightKg ?: 0.0 }?.let { put(RecordKind.HeaviestWeight, it) }
        bestEstimatedMax(exercise)?.let { put(RecordKind.EstimatedMax, it) }
        // These records only mean something for one load, so they are kept for unloaded sets.
        if (loaded.isNotEmpty()) return@buildMap
        work.mapNotNull { it.reps }.maxOrNull()?.let { put(RecordKind.MostReps, it.toDouble()) }
        work.mapNotNull { it.seconds }.maxOrNull()?.let { put(RecordKind.LongestHold, it.toDouble()) }
    }

    /**
     * For each day how the exercises went, as a percentage of what is usual for the same exercise in the weeks around it.
     * Kilograms alone would say that legs are always a better day than arms.
     */
    fun form(history: List<Workout>, from: LocalDate, dayOf: (Long) -> LocalDate): Map<LocalDate, Double> {
        val done = history.flatMap { w -> w.exercises.map { dayOf(w.startedAtMs) to it } }.filter { (day, _) -> day >= from }
        val percentages = done.groupBy { it.second.exerciseId }.values.flatMap { all ->
            val values = all.mapNotNull { (day, e) -> measure(e)?.let { (kind, value) -> Triple(day, kind, value) } }
            values.mapNotNull { (day, kind, value) ->
                val around = values.filter { it.second == kind && abs(it.first.daysUntil(day)) <= AROUND_DAYS }.map { it.third }.sorted()
                if (around.size < 4) null else day to value / around[around.size / 2] * 100
            }
        }
        return percentages.groupBy({ it.first }, { it.second }).mapValues { it.value.average() }
    }

    /** The one number that tells how an exercise went. */
    private fun measure(exercise: WorkoutExercise): Pair<RecordKind, Double>? =
        bests(exercise).let { b -> FORM.firstNotNullOfOrNull { kind -> b[kind]?.let { kind to it } } }

    private val FORM = listOf(RecordKind.EstimatedMax, RecordKind.MostReps, RecordKind.LongestHold)
    private const val AROUND_DAYS = 45

    /**
     * Records set in [workout] against [history] and the [lifts] and [feats] that somebody wrote down. The first time an exercise is
     * done is a baseline, not a record.
     */
    fun records(workout: Workout, history: List<Workout>, lifts: List<Lift> = emptyList(), feats: List<Feat> = emptyList()): List<PersonalRecord> {
        val earlier = history.filter { it.id != workout.id && it.startedAtMs < workout.startedAtMs }
        return workout.exercises.flatMap { exercise ->
            val past = earlier.flatMap { it.exercises }.filter { it.exerciseId == exercise.exerciseId }.map(::bests) +
                lifts.filter { it.exerciseId == exercise.exerciseId && it.atMs < workout.startedAtMs }.map { mapOf(RecordKind.HeaviestWeight to it.kg, RecordKind.EstimatedMax to (estimatedMax(it.kg, it.reps) ?: it.kg)) } +
                feats.filter { it.exerciseId == exercise.exerciseId && it.atMs < workout.startedAtMs }.map { mapOf((if (it.timed) RecordKind.LongestHold else RecordKind.MostReps) to it.amount.toDouble()) }
            bests(exercise).mapNotNull { (kind, value) ->
                val previous = past.mapNotNull { it[kind] }.maxOrNull()
                if (previous != null && value > previous + 1e-6) {
                    PersonalRecord(exercise.exerciseId, exercise.name, kind, value, previous)
                } else {
                    null
                }
            }
        }
    }

    /** Whether nothing else is as good as [record], also not what was done later. A training that somebody fills in for last week can be behind already. */
    fun standing(record: PersonalRecord, workout: Workout, history: List<Workout>, lifts: List<Lift>, feats: List<Feat>): Boolean {
        val others = history.filter { it.id != workout.id }.flatMap { it.exercises }.filter { it.exerciseId == record.exerciseId }.mapNotNull { bests(it)[record.kind] } +
            lifts.filter { it.exerciseId == record.exerciseId && record.kind == RecordKind.HeaviestWeight }.map { it.kg } +
            feats.filter { it.exerciseId == record.exerciseId && record.kind == (if (it.timed) RecordKind.LongestHold else RecordKind.MostReps) }.map { it.amount.toDouble() }
        return others.none { it >= record.value }
    }

    /** Working sets per muscle. A secondary muscle gets half a set, the usual convention in volume tracking. */
    fun setsPerMuscle(workouts: List<Workout>, musclesOf: (String) -> Pair<List<Muscle>, List<Muscle>>?): Map<Muscle, Double> {
        val totals = mutableMapOf<Muscle, Double>()
        for (exercise in workouts.flatMap { it.exercises }) {
            val count = exercise.sets.count { it.countsAsWork }.toDouble()
            val (primary, secondary) = musclesOf(exercise.exerciseId) ?: continue
            primary.forEach { totals[it] = (totals[it] ?: 0.0) + count }
            secondary.forEach { totals[it] = (totals[it] ?: 0.0) + count / 2 }
        }
        return totals.filterValues { it > 0 }
    }

    /** Plates for one side of the bar, heaviest first, plus what cannot be loaded with [plates]. */
    fun plates(totalKg: Double, barKg: Double = 20.0, plates: List<Double> = STANDARD_PLATES): Pair<List<Double>, Double> {
        var side = (totalKg - barKg) / 2
        if (side < 0) return emptyList<Double>() to totalKg - barKg
        val out = mutableListOf<Double>()
        for (plate in plates.sortedDescending()) {
            while (side + 1e-9 >= plate) {
                out += plate
                side -= plate
            }
        }
        return out to round(side * 2 * 1000) / 1000
    }

    /** A ramp to [workKg]: half, 70 % and 85 %, dropping steps that are too light to load. */
    fun warmup(workKg: Double, stepKg: Double = 2.5, barKg: Double = 20.0): List<Pair<Double, Int>> =
        listOf(0.5 to 8, 0.7 to 5, 0.85 to 2)
            .map { (share, reps) -> floor(workKg * share / stepKg) * stepKg to reps }
            .filter { (kg, _) -> kg >= barKg && kg < workKg }
            .distinctBy { it.first }

    val STANDARD_PLATES = listOf(25.0, 20.0, 15.0, 10.0, 5.0, 2.5, 1.25)
}
