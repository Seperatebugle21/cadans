package app.cadans.app

import app.cadans.model.ActivityType
import app.cadans.model.Exercise
import app.cadans.model.Muscle
import app.cadans.model.RepRange
import app.cadans.model.Routine
import app.cadans.model.RoutineExercise
import app.cadans.model.SetEntry
import app.cadans.model.SetKind
import app.cadans.model.Workout
import app.cadans.model.WorkoutExercise
import app.cadans.store.RecordStore
import app.cadans.store.Shelves
import app.cadans.text.T
import app.cadans.text.Texts
import app.cadans.training.Holds
import app.cadans.training.PlanMaker
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** One exercise of a training that is being filled in. Only what is [on] was done. */
@Serializable
data class LogLine(val id: String, val exerciseId: String, val name: String, val timed: Boolean, val sets: List<SetEntry>, val on: Boolean = true, val heavy: Boolean = false, val restSeconds: Int = 75) {
    /** How many times, or how many seconds, when that is the same in every set. */
    val count: Int? get() = sets.map(::count).distinct().singleOrNull()

    /** The weight, when that is the same in every set. */
    val kg: Double? get() = sets.map { it.weightKg }.distinct().singleOrNull()

    /** Whether one set differs from another, so that there is no single number for all of them. */
    val mixed: Boolean get() = sets.map { count(it) to it.weightKg }.distinct().size > 1

    /** Whether every set says how much it was. */
    val complete: Boolean get() = sets.isNotEmpty() && sets.all { (count(it) ?: 0) > 0 }

    fun count(set: SetEntry): Int? = if (timed) set.seconds else set.reps

    fun ticked(on: Boolean): LogLine = copy(on = on)

    /** More sets are like the last one. */
    fun withSets(number: Int): LogLine = number.coerceIn(1, MOST_SETS).let { n -> copy(sets = List(n) { i -> sets.getOrNull(i) ?: sets.last().copy(id = "$id:$i") }) }

    fun withCount(count: Int?): LogLine = copy(sets = sets.map { counted(it, count) })

    fun withKg(kg: Double?): LogLine = copy(sets = sets.map { it.copy(weightKg = kg) })

    fun withSet(index: Int, count: Int?, kg: Double?): LogLine = copy(sets = sets.mapIndexed { i, set -> if (i == index) counted(set, count).copy(weightKg = kg) else set })

    private fun counted(set: SetEntry, count: Int?) = if (timed) set.copy(seconds = count, reps = null) else set.copy(reps = count, seconds = null)

    companion object {
        const val MOST_SETS = 20
    }
}

/**
 * A training that somebody fills in afterwards. The [muscles] are what somebody pointed at. They only count while there
 * are no exercises, because those say it better.
 */
@Serializable
data class LogDraft(
    val day: LocalDate,
    val name: String = "",
    val routineId: String? = null,
    val lines: List<LogLine> = emptyList(),
    val muscles: Set<Muscle> = emptySet(),
    /** Null while nobody filled it in. Then the app says about how long it takes. */
    val minutes: Int? = null,
    val effort: Int? = null,
    val note: String = "",
    /** The training that this changes. */
    val workoutId: String? = null,
) {
    val done: List<LogLine> get() = lines.filter { it.on }

    /** Whether somebody still can point at muscles. */
    val points: Boolean get() = done.isEmpty()

    fun named(name: String): LogDraft = copy(name = name)

    /** A name brings its muscles. */
    fun chosen(name: LogName): LogDraft = copy(name = name.name, muscles = name.muscles)
    fun on(day: LocalDate): LogDraft = copy(day = day)
    fun lasting(minutes: Int?): LogDraft = copy(minutes = minutes)
    fun rated(effort: Int?): LogDraft = copy(effort = effort)
    fun tapped(muscle: Muscle): LogDraft = copy(muscles = if (muscle in muscles) muscles - muscle else muscles + muscle)
    fun changed(line: LogLine): LogDraft = copy(lines = if (lines.any { it.id == line.id }) lines.map { if (it.id == line.id) line else it } else lines + line)
    fun without(line: LogLine): LogDraft = copy(lines = lines.filter { it.id != line.id })

    /** To keep it while the phone puts the app away. */
    fun asText(): String = Json.encodeToString(serializer(), this)

    companion object {
        fun read(text: String): LogDraft? = try { Json.decodeFromString(serializer(), text) } catch (_: IllegalArgumentException) { null }
    }
}

/** A name to choose, with the muscles that go with it. */
data class LogName(val name: String, val muscles: Set<Muscle>)

/** Trainings that somebody fills in afterwards: one of the own schedules, something new, or only a name. */
class LogBook internal constructor(private val store: RecordStore, private val shelves: Shelves, private val profiles: ProfileBook, private val training: TrainingBook, private val texts: () -> Texts) {
    private val now get() = store.now

    /** The schedules that somebody can have done on [day]: what was planned comes first, and then the one that waits the longest. */
    @Throws(Exception::class)
    fun routines(day: LocalDate): List<Routine> {
        val planned = training.planned(day, day).map { it.routine.id }
        val last = training.history().filter { it.routineId != null }.groupBy { it.routineId }.mapValues { (_, w) -> w.maxOf { it.startedAtMs } }
        return training.routines().filter { it.exercises.isNotEmpty() }.sortedWith(compareBy({ it.id !in planned }, { last[it.id] ?: 0L }))
    }

    /** What somebody did before outside a schedule, each name once, the newest first. */
    @Throws(Exception::class)
    fun before(): List<Workout> = training.history().filter { it.byHand && it.routineId == null }.distinctBy { it.name.trim().lowercase() }.take(5)

    /** Names that most people use, without those that somebody used already. */
    @Throws(Exception::class)
    fun names(): List<LogName> {
        val used = before().map { it.name.trim().lowercase() }.toSet()
        val t = texts()
        return NAMES.map { (name, muscles) -> LogName(t[name], muscles) }.filter { it.name.lowercase() !in used }
    }

    fun blank(day: LocalDate): LogDraft = LogDraft(day)

    /** Everything of [routine], ticked, with what somebody did the last time. */
    @Throws(Exception::class)
    fun of(routine: Routine, day: LocalDate): LogDraft = LogDraft(day, routine.name, routine.id, routine.exercises.map { line(it, training.goals.leads(routine.id)) })

    /** The same as another time. */
    fun again(workout: Workout, day: LocalDate): LogDraft = LogDraft(day, workout.name, null, workout.exercises.map(::line), workout.muscles.toSet(), workout.minutes, null)

    /** To change what was filled in before. What was left out of the schedule can still be ticked. */
    @Throws(Exception::class)
    fun edit(workout: Workout): LogDraft {
        val done = workout.exercises.map(::line)
        val open = workout.routineId?.let(training::routine)?.exercises.orEmpty().filter { plan -> done.none { it.exerciseId == plan.exerciseId } }.map { line(it, false).copy(on = false) }
        return LogDraft(now.dayOf(workout.startedAtMs), workout.name, workout.routineId, done + open, workout.muscles.toSet(), workout.minutes, workout.effort, workout.note, workout.id)
    }

    /** An exercise to add, with what somebody did the last time. */
    @Throws(Exception::class)
    fun line(exercise: Exercise): LogLine = line(training.added(exercise))

    private fun line(entry: WorkoutExercise): LogLine {
        val timed = entry.timed ?: entry.sets.any { it.seconds != null && it.reps == null }
        return LogLine(entry.id, entry.exerciseId, entry.name, timed, entry.sets.filter { it.kind != SetKind.Warmup }.ifEmpty { entry.sets }, heavy = heavy(entry.exerciseId, entry.sets), restSeconds = entry.restSeconds)
    }

    private fun line(plan: RoutineExercise, led: Boolean): LogLine {
        val timed = plan.timed == true
        // A programme asks something else every time, so the last time says nothing about it.
        val last = if (led) emptyList() else training.lastSets(plan.exerciseId).filter { it.kind != SetKind.Warmup && (it.seconds != null) == timed && (it.reps != null) != timed }
        val sets = last.map { it.copy(id = store.newId()) }.ifEmpty {
            List(plan.sets) { SetEntry(store.newId(), weightKg = plan.kg, reps = plan.reps.low.takeIf { !timed }, seconds = plan.reps.low.takeIf { timed }) }
        }
        return LogLine(store.newId(), plan.exerciseId, plan.name, timed, sets, heavy = heavy(plan.exerciseId, sets), restSeconds = plan.restSeconds)
    }

    private fun heavy(exerciseId: String, sets: List<SetEntry>) = sets.any { it.weightKg != null } || training.exercise(exerciseId)?.let(training.extras::takesWeight) == true

    /** About how long it took, when nobody says it. Without exercises that is how long somebody usually trains. */
    @Throws(Exception::class)
    fun minutes(draft: LogDraft): Int {
        val done = draft.done.filter { it.complete }
        if (done.isEmpty()) return training.history().filter { !it.byHand && it.minutes in 10..180 }.take(10).map { it.minutes }.sorted().let { it.getOrNull(it.size / 2) } ?: USUAL
        return PlanMaker.minutes(done.map { RoutineExercise(it.id, it.exerciseId, it.name, it.sets.size, average(it).let { n -> RepRange(n, n) }, it.restSeconds, timed = it.timed) }).coerceIn(5, LONGEST)
    }

    private fun average(line: LogLine): Int = line.sets.mapNotNull(line::count).average().toInt().coerceAtLeast(1)

    /** Whether there is enough to keep: a name or an exercise, and a number everywhere. */
    fun ready(draft: LogDraft): Boolean =
        (draft.name.isNotBlank() || draft.done.isNotEmpty() || draft.muscles.isNotEmpty()) && draft.day <= now.today() && (draft.minutes == null || draft.minutes in 1..LONGEST) &&
            draft.done.all { line -> line.complete && line.sets.all { training.extras.canKeep(line.count(it), line.timed, it.weightKg?.takeIf { kg -> kg != 0.0 }) } }

    /** The training that it would become, to show already which muscles it was. */
    @Throws(Exception::class)
    fun preview(draft: LogDraft): Workout {
        val old = draft.workoutId?.let(training::workout)
        val minutes = (draft.minutes ?: minutes(draft)).coerceIn(1, LONGEST)
        val start = if (old != null && now.dayOf(old.startedAtMs) == draft.day) old.startedAtMs else start(draft, minutes)
        return Workout(
            id = old?.id ?: draft.workoutId ?: "", name = draft.name.trim().ifEmpty { texts()[T.WorkoutDefaultName] }, startedAtMs = start, endedAtMs = start + minutes * 60_000L, routineId = draft.routineId,
            exercises = draft.done.filter { it.complete }.map { line ->
                WorkoutExercise(line.id, line.exerciseId, line.name, restSeconds = line.restSeconds, sets = line.sets.map { SetEntry(it.id, it.kind, it.weightKg?.takeIf { kg -> kg > 0 }, it.reps, it.seconds, it.metres, done = true) }, timed = line.timed)
            },
            effort = draft.effort, note = draft.note, energyKcal = profiles.energyOf(ActivityType.Gym, minutes), energyEstimated = true, byHand = true,
            muscles = if (draft.points) draft.muscles.sorted() else emptyList(),
        )
    }

    /** It ended just now, and on another day it was in the evening. Two on one day stand one after the other. */
    private fun start(draft: LogDraft, minutes: Int): Long {
        val today = draft.day == now.today()
        val from = if (today) maxOf(now.at(draft.day, 0), now.ms() - minutes * 60_000L) else now.at(draft.day, EVENING)
        val taken = training.history().filter { it.id != draft.workoutId }.map { it.startedAtMs }.toSet()
        return generateSequence(from) { if (today) it - 60_000L else it + 60_000L }.first { it !in taken }
    }

    /** Keeps it, or returns null when something is missing. */
    @Throws(Exception::class)
    fun save(draft: LogDraft): FinishedWorkout? {
        if (!ready(draft)) return null
        val workout = preview(draft).let { if (it.id.isEmpty()) it.copy(id = store.newId()) else it }
        store.save(shelves.workouts, workout)
        return FinishedWorkout(workout, training.records(workout))
    }

    /** Whether it makes sense to ask if this has to stay between the schedules. */
    @Throws(Exception::class)
    fun offers(workout: Workout): Boolean =
        workout.byHand && workout.routineId == null && workout.exercises.isNotEmpty() && training.ownRoutines().none { it.name.trim().equals(workout.name.trim(), ignoreCase = true) }

    /** Makes a schedule of it, without days. The training then belongs to that schedule. */
    fun keep(workout: Workout): Routine {
        val routine = training.newRoutine(workout.name).copy(
            exercises = workout.exercises.map { e ->
                val timed = e.timed == true
                val low = e.sets.mapNotNull { if (timed) it.seconds else it.reps }.minOrNull() ?: 1
                RoutineExercise(store.newId(), e.exerciseId, e.name, e.sets.size, range(e, low, timed), e.restSeconds, timed = timed)
            },
        )
        training.saveRoutine(routine)
        training.saveWorkout(workout.copy(routineId = routine.id))
        return routine
    }

    /** The usual range when it has what somebody did, and else a little room to grow from there. */
    private fun range(entry: WorkoutExercise, low: Int, timed: Boolean): RepRange {
        val usual = training.exercise(entry.exerciseId)?.let { training.counted(training.planned(it), timed).reps }
        return usual?.takeIf { low in it.low..it.high } ?: RepRange(low, low + if (timed) 2 * Holds.STEP else 2)
    }

    private companion object {
        const val USUAL = 45
        const val LONGEST = 300
        const val EVENING = 18 * 60
        val PUSH = setOf(Muscle.Chest, Muscle.Shoulders, Muscle.Triceps)
        val PULL = setOf(Muscle.Lats, Muscle.UpperBack, Muscle.Biceps, Muscle.Forearms)
        val LEGS = setOf(Muscle.Quads, Muscle.Hamstrings, Muscle.Glutes, Muscle.Calves)
        val NAMES = listOf(T.Log_Push to PUSH, T.Log_Pull to PULL, T.Log_Legs to LEGS, T.Log_Upper to PUSH + PULL, T.Log_Full to PUSH + PULL + LEGS + Muscle.Abs, T.Log_Core to setOf(Muscle.Abs, Muscle.LowerBack), T.Log_Home to emptySet())
    }
}
