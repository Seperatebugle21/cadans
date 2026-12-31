package app.cadans.app

import app.cadans.model.Exercise
import app.cadans.model.Experience
import app.cadans.model.Muscle
import app.cadans.model.Routine
import app.cadans.model.SetEntry
import app.cadans.model.Workout
import app.cadans.store.Days
import app.cadans.store.RecordStore
import app.cadans.text.T
import app.cadans.text.Texts
import app.cadans.training.MuscleFatigue
import app.cadans.training.MusclePart
import app.cadans.training.MuscleState
import app.cadans.training.MuscleWork
import app.cadans.training.Readiness
import app.cadans.training.VolumeGuide
import app.cadans.training.WorkLevel
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlin.math.roundToInt

/** A routine with the muscles that it needs and that are still tired. */
data class RoutineFit(val routine: Routine, val tired: List<Muscle>) {
    val ready: Boolean get() = tired.isEmpty()
}

/** What fits today. [routine] is what can be started now, and [others] are the schedules that somebody can do instead. */
data class TrainToday(val title: String, val lines: List<String>, val routine: Routine?, val ready: List<Muscle>, val tired: List<MuscleState>, val others: List<RoutineFit>)

/** Which muscles worked, how much, and which can work today. */
class MuscleBook internal constructor(
    private val store: RecordStore,
    private val training: TrainingBook,
    private val health: HealthBook,
    private val profiles: ProfileBook,
    private val advice: () -> DayAdvice,
    private val texts: () -> Texts,
) {
    private val now get() = store.now

    /** One thing that somebody did, for one muscle. The [load] is in sets, also when it was something else. */
    private class Part(
        val muscle: Muscle,
        val name: String,
        val load: Double,
        val kg: Double,
        val top: SetEntry?,
        val helps: Boolean,
        val day: LocalDate,
        val effort: Int?,
        val minutes: Int = 0,
        val pointed: Boolean = false,
    ) {
        val sets: Double get() = if (minutes > 0) 0.0 else load
    }

    /** Those of the library never change. It is replaced and not changed, because more than one page can ask at a time. */
    private var known: Map<String, Exercise> = emptyMap()

    private fun exercise(id: String): Exercise? = known[id] ?: training.exercise(id)?.also { if (!it.custom) known = known + (id to it) }

    /** What every muscle did from one day to another, the most first. A muscle that did nothing is not there. */
    @Throws(Exception::class)
    fun work(from: LocalDate, to: LocalDate): List<MuscleWork> {
        val workouts = training.history().filter { now.dayOf(it.startedAtMs) in from..to }
        val activities = health.activities(from, to)
        val copies = copies(now, workouts, activities)
        val t = texts()
        val moved = activities.filter { it !in copies }.flatMap { a -> MuscleFatigue.of(a.type, a.minutes).map { (muscle, sets) -> Part(muscle, t.of(a.type), sets, 0.0, null, false, a.day, a.effort, a.minutes) } }
        val challenges = training.challengeWork(from, to).flatMap { work -> training.meant(work.what)?.let { e -> parts(e, work.reps, work.timed, null, work.day) }.orEmpty() }
        val extras = training.extras.between(from, to).flatMap { extra -> exercise(extra.exerciseId)?.let { e -> parts(e, extra.amount, extra.timed, extra.kg, extra.day) }.orEmpty() }
        return together(workouts.flatMap(::parts) + moved + challenges + extras, from.daysUntil(to) + 1)
    }

    /** What the muscles did in one training, also one that is still being filled in. */
    @Throws(Exception::class)
    fun work(workout: Workout): List<MuscleWork> = together(parts(workout), 1)

    private fun parts(workout: Workout): List<Part> {
        val day = now.dayOf(workout.startedAtMs)
        val done = workout.exercises.flatMap { e ->
            val exercise = exercise(e.exerciseId) ?: return@flatMap emptyList()
            val top = e.sets.filter { it.countsAsWork }.maxWithOrNull(compareBy<SetEntry> { it.weightKg ?: 0.0 }.thenBy { it.reps ?: it.seconds ?: 0 })
            MuscleFatigue.of(exercise, e.sets).filterValues { it > 0 }.map { (muscle, sets) ->
                val helps = muscle !in exercise.primary
                Part(muscle, e.name, sets, if (helps) 0.0 else e.sets.sumOf { it.volumeKg }, top.takeIf { !helps }, helps, day, workout.effort)
            }
        }
        return done + MuscleFatigue.of(workout.muscles, workout.minutes).map { (muscle, sets) -> Part(muscle, workout.name, sets, 0.0, null, false, day, workout.effort, pointed = true) }
    }

    private fun parts(exercise: Exercise, count: Int, timed: Boolean, kg: Double?, day: LocalDate): List<Part> {
        val top = SetEntry("", weightKg = kg, reps = count.takeIf { !timed }, seconds = count.takeIf { timed }, done = true)
        return MuscleFatigue.of(exercise, count, timed).map { (muscle, sets) ->
            val helps = muscle !in exercise.primary
            Part(muscle, exercise.name, sets, if (helps) 0.0 else top.volumeKg, top.takeIf { !helps }, helps, day, null)
        }
    }

    private fun together(parts: List<Part>, days: Int): List<MuscleWork> = parts.groupBy { it.muscle }.map { (muscle, own) ->
        val counted = own.filter { !it.pointed }
        val names = counted.groupBy { it.name to it.helps }.map { (key, all) ->
            MusclePart(key.first, all.sumOf { it.sets }, all.sumOf { it.minutes }, all.sumOf { it.kg }, all.mapNotNull { it.top }.maxWithOrNull(HEAVIEST), key.second) to all.sumOf { it.load }
        }.sortedWith(compareBy({ it.first.helps }, { -it.second })).map { it.first }
        val pointed = own.filter { it.pointed }
        val rated = own.mapNotNull { it.effort }
        MuscleWork(
            muscle, counted.sumOf { it.sets }, counted.sumOf { it.minutes }, counted.sumOf { it.kg }, counted.mapNotNull { it.top }.maxWithOrNull(HEAVIEST), rated.ifEmpty { null }?.average()?.roundToInt(),
            names + pointed.map { it.name }.distinct().map { MusclePart(it, 0.0, 0, 0.0, null, false) }, own.maxOf { it.day }, level(own.sumOf { it.load }, days), counted.isEmpty(),
        ) to own.sumOf { it.load }
    }.sortedWith(compareBy({ -it.second }, { it.first.muscle })).map { it.first }

    /** On one day a muscle gets what it can take in a few sets. Over weeks the guideline for somebody's level says what is a lot. */
    private fun level(sets: Double, days: Int): WorkLevel {
        val guide = VolumeGuide.range(profiles.profile()?.experience ?: Experience.Beginner)
        val (low, high) = if (days == 1) 3.0 to 7.0 else guide.first.toDouble() to guide.last.toDouble()
        val each = if (days < 7) sets else sets * 7 / days
        return if (each < low) WorkLevel.Light else if (each < high) WorkLevel.Solid else WorkLevel.Heavy
    }

    /** The schedules with the main muscles of each that are still tired. */
    private fun fits(states: Map<Muscle, MuscleState>): List<RoutineFit> = training.routines().filter { it.exercises.isNotEmpty() }.map { routine ->
        val sets = mutableMapOf<Muscle, Int>()
        routine.exercises.forEach { plan -> exercise(plan.exerciseId)?.primary.orEmpty().forEach { sets[it] = (sets[it] ?: 0) + plan.sets } }
        RoutineFit(routine, sets.filter { (muscle, count) -> count >= 2 && states[muscle]?.readiness == Readiness.Tired }.entries.sortedByDescending { it.value }.map { it.key })
    }

    /** What to train today. It starts from what the coach says for this day, and looks which muscles can take it. */
    @Throws(Exception::class)
    fun today(): TrainToday {
        val t = texts()
        val states = training.muscles()
        val fits = fits(states.associateBy { it.muscle })
        val call = advice()
        val own = call.routine?.takeIf { call.call != DayCall.Skipped }?.let { r -> fits.firstOrNull { it.routine.id == r.id } }
        val better = if (call.call == DayCall.Free && own != null && !own.ready) fits.firstOrNull { it.ready } else null
        val names = own?.tired.orEmpty().take(3).map { t.within(t.of(it)) }
        val lines = when {
            better != null && own != null -> listOf(t.with(T.Train_Better, own.routine.name, t.and(names)))
            own != null && !own.ready -> listOf(call.body, t.with(T.Train_Tired, t.and(names)))
            else -> listOf(call.body)
        }
        val open = call.call == DayCall.Busy || call.call == DayCall.Done
        return TrainToday(
            better?.let { t.with(T.Train_Instead, it.routine.name) } ?: call.title, lines.filter { it.isNotEmpty() }, (better ?: own)?.routine.takeIf { !open },
            states.filter { it.readiness == Readiness.Ready && it.muscle in VolumeGuide.trackedMuscles }.map { it.muscle }, states.filter { it.readiness == Readiness.Tired }.sortedByDescending { it.tired },
            if (open) emptyList() else fits.filter { it.routine.id != (better ?: own)?.routine?.id },
        )
    }

    /** The days that somebody can look back over. */
    fun since(weeks: Int): LocalDate = Days.shift(now.today(), 1 - 7 * weeks)

    private companion object {
        val HEAVIEST = compareBy<SetEntry> { it.weightKg ?: 0.0 }.thenBy { it.reps ?: it.seconds ?: 0 }
    }
}
