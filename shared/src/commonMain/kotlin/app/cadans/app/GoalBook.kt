package app.cadans.app

import app.cadans.model.Equipment
import app.cadans.model.Exercise
import app.cadans.model.Experience
import app.cadans.model.RepRange
import app.cadans.model.Routine
import app.cadans.model.RoutineExercise
import app.cadans.model.Schedule
import app.cadans.model.Workout
import app.cadans.model.WorkoutExercise
import app.cadans.store.Days
import app.cadans.store.RecordStore
import app.cadans.store.Shelves
import app.cadans.text.T
import app.cadans.text.Texts
import app.cadans.training.Aim
import app.cadans.training.PlannedState
import app.cadans.training.PlannedTraining
import app.cadans.training.Programme
import app.cadans.training.ProgrammeEvent
import app.cadans.training.ProgrammeState
import app.cadans.training.ProgrammeStep
import app.cadans.training.Programmes
import app.cadans.training.Strength
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import kotlin.math.floor
import kotlin.math.max

/** What stands in the way of a programme. */
enum class GoalProblem { Missing, AlreadyThere, TooFar, TooMuch }

/** A programme that nobody started yet. With [GoalProblem.TooFar], [reach] is what half a year can bring. */
data class GoalProposal(val programme: Programme?, val problem: GoalProblem?, val reach: Double? = null)

/** One week of a programme. */
data class GoalWeek(val number: Int, val level: Double, val steps: List<ProgrammeStep>, val done: Boolean, val current: Boolean)

/** The programme of somebody and how far it is. [next] is the training that comes now, and [ends] about the last day. */
data class GoalProgress(val programme: Programme, val state: ProgrammeState, val weeks: List<GoalWeek>, val next: ProgrammeStep, val ends: LocalDate) {
    val week: Int get() = next.week + 1
    val reached: Boolean get() = state.reachedOn != null

    /** From 0 to 1. */
    val share: Double get() = if (reached) 1.0 else state.at.toDouble() / (programme.weeks * programme.days)
}

/** The programme towards one goal. There is one at a time. */
class GoalBook internal constructor(
    private val store: RecordStore,
    private val shelves: Shelves,
    private val training: TrainingBook,
    private val profiles: ProfileBook,
    private val texts: () -> Texts,
) {
    private val now get() = store.now

    /** Whether a routine is the next training of the programme. */
    fun leads(routineId: String?): Boolean = routineId?.startsWith(PREFIX) == true

    fun programme(): Programme? = store.all(shelves.programmes).maxByOrNull { it.startedAtMs }

    @Throws(Exception::class)
    fun progress(): GoalProgress? = programme()?.let(::progress)

    private fun progress(programme: Programme): GoalProgress {
        val state = Programmes.follow(programme, events(programme), now.today())
        val current = state.at / programme.days
        val steps = Programmes.steps(programme).map(::named)
        val weeks = steps.groupBy { it.week }.map { (week, list) -> GoalWeek(week + 1, programme.levels[week + 1], list, week < current || state.reachedOn != null, week == current && state.reachedOn == null) }
        return GoalProgress(programme, state, weeks, steps[state.at], ends(programme, steps.size - state.at))
    }

    /** A proposal looks the same as a programme that runs, before its first training. */
    fun preview(programme: Programme): GoalProgress = progress(programme)

    /** The next training, as a routine on its own days. After the goal is reached there is none. */
    internal fun routine(): Routine? = progress()?.takeIf { !it.reached }?.let { routine(it.programme, it.next) }

    private fun routine(programme: Programme, step: ProgrammeStep): Routine {
        val t = texts()
        val name = t.name(programme)
        return Routine(programme.id, if (step.test) t.with(T.AimTestName, name) else name, exercises = step.work, schedule = Schedule(programme.from, programme.weekdays))
    }

    /** Gives every planned day of the programme its own training: what was done, or what is up by then. */
    internal fun each(planned: List<PlannedTraining>): List<PlannedTraining> {
        val progress = progress() ?: return planned
        val steps = progress.weeks.flatMap { it.steps }
        val done = training.history().filter { it.routineId == progress.programme.id }.associateBy { now.dayOf(it.startedAtMs) }
        var at = progress.state.at
        return planned.mapNotNull { training ->
            when (training.state) {
                PlannedState.Open, PlannedState.Coming -> steps.getOrNull(at++)?.let { training.copy(routine = routine(progress.programme, it)) }
                PlannedState.Done -> done[training.day]?.let { training.copy(routine = training.routine.copy(name = it.name, exercises = it.exercises.map(::asDone))) } ?: training
                PlannedState.Skipped, PlannedState.Missed -> training
            }
        }
    }

    private fun asDone(entry: WorkoutExercise): RoutineExercise {
        val counts = entry.sets.filter { it.countsAsWork }.mapNotNull { if (entry.timed == true) it.seconds else it.reps }.filter { it > 0 }.ifEmpty { listOf(1) }
        return RoutineExercise(entry.id, entry.exerciseId, entry.name, counts.size, RepRange(counts.min(), counts.max()), entry.restSeconds, timed = entry.timed)
    }

    private fun named(step: ProgrammeStep) = step.copy(work = step.work.map { it.copy(name = training.exercise(it.exerciseId)?.name ?: it.name) })

    private fun ends(programme: Programme, left: Int): LocalDate {
        val today = now.today()
        val trained = store.between(shelves.workouts, today, today).any { it.routineId == programme.id && !it.isActive }
        return generateSequence(if (trained) Days.shift(today, 1) else today) { Days.shift(it, 1) }.filter { it.dayOfWeek.isoDayNumber in programme.weekdays }.elementAt(max(0, left - 1))
    }

    private fun events(programme: Programme): List<ProgrammeEvent> {
        val heavy = programme.aim == Aim.Weight
        fun event(workout: Workout): ProgrammeEvent? {
            val own = workout.routineId == programme.id
            val sets = workout.exercises.filter { it.exerciseId == programme.exerciseId }.flatMap { it.sets }.filter { it.countsAsWork }
            if (!own && sets.isEmpty()) return null
            val value = sets.maxOfOrNull { (if (heavy) it.weightKg?.takeIf { _ -> (it.reps ?: 0) > 0 } else if (programme.aim.seconds) it.seconds?.toDouble() else it.reps?.toDouble()) ?: 0.0 } ?: 0.0
            val level = if (heavy) sets.maxOfOrNull { Strength.estimatedMax(it) ?: 0.0 } ?: 0.0 else value
            return ProgrammeEvent(workout.startedAtMs, now.dayOf(workout.startedAtMs), value, level, workout.takeIf { own })
        }
        val workouts = training.history().filter { it.startedAtMs >= programme.startedAtMs }.mapNotNull(::event)
        val tries = store.all(shelves.attempts).filter { it.move == programme.aim.move }.map { ProgrammeEvent(it.atMs, it.day, it.value.toDouble(), it.value.toDouble(), null) }
        val lifts = if (heavy) store.all(shelves.lifts).filter { it.exerciseId == programme.exerciseId }.map { ProgrammeEvent(it.atMs, it.day, it.kg, Strength.estimatedMax(it.kg, it.reps) ?: it.kg, null) } else emptyList()
        return workouts + (tries + lifts).filter { it.atMs >= programme.startedAtMs }
    }

    // Making one

    /** What somebody can do now, as far as the app knows. For a weight that is one repetition. */
    fun now(aim: Aim, exerciseId: String?): Double? {
        val move = aim.move ?: return exerciseId?.let(training::lift)?.marks?.maxOfOrNull { it.estimatedMax ?: it.kg }?.let(::half)
        val trained = training.history().flatMap { it.exercises }.filter { it.exerciseId == aim.exerciseId }.flatMap { it.sets }.filter { it.countsAsWork }.mapNotNull { if (aim.seconds) it.seconds else it.reps }
        return (trained + listOfNotNull(training.best(move).best?.value)).maxOrNull()?.toDouble()
    }

    private fun half(kg: Double): Double = floor(kg * 2) / 2

    /** Goals that make sense for who can do [now]. */
    fun targets(aim: Aim, now: Double?): List<Double> {
        if (aim != Aim.Weight) return aim.targets.map { it.toDouble() }.filter { it > (now ?: 0.0) }.take(4)
        val kg = now?.takeIf { it > 0 } ?: return emptyList()
        val step = if (kg < 40) 2.5 else 5.0
        return listOf(1.05, 1.1, 1.2, 1.3).map { floor(kg * it / step + 1) * step }.distinct()
    }

    /** Days for a programme that are still free, spread over the week. */
    fun days(aim: Aim): Set<Int> = training.freeDays(aim.usualDays)

    /** Whether another day would be too much. */
    fun full(aim: Aim, days: Set<Int>): Boolean = days.size >= aim.days.last

    fun fits(aim: Aim, days: Set<Int>): Boolean = days.size in aim.days

    /** The days with [weekday] more or less, as long as that is not too few or too many. */
    fun toggle(aim: Aim, days: Set<Int>, weekday: Int): Set<Int> = (if (weekday in days) days - weekday else days + weekday).takeIf { it.size in aim.days } ?: days

    /** The programme for a goal, or what stands in its way. */
    fun propose(aim: Aim, exercise: Exercise?, able: Double?, target: Double?, days: Set<Int>): GoalProposal {
        if (able == null || target == null || target < 1 || (aim == Aim.Weight && (exercise == null || able <= 0))) return GoalProposal(null, GoalProblem.Missing)
        if (target > aim.most || able > aim.most) return GoalProposal(null, GoalProblem.TooMuch)
        if (able >= target) return GoalProposal(null, GoalProblem.AlreadyThere)
        val levels = if (aim == Aim.Weight) Programmes.levels(aim, able, target, rate(exercise)) else Programmes.levels(aim, able, target)
        if (levels.last() < target) return GoalProposal(null, GoalProblem.TooFar, levels.last().let { if (aim == Aim.Weight) floor(it / 2.5) * 2.5 else if (aim.seconds) floor(it / 10) * 10 else floor(it) })
        val id = exercise?.id?.takeIf { aim == Aim.Weight } ?: aim.exerciseId
        return GoalProposal(Programme("$PREFIX${store.newId()}", aim, id, training.exercise(id)?.name.orEmpty(), levels, now.today(), now.ms(), days, helper(aim)), null)
    }

    /** How much stronger somebody gets in a week. New muscles learn fast, and legs carry more than arms. */
    private fun rate(exercise: Exercise?): Double {
        val legs = exercise?.primary.orEmpty().any { it in TrainingBook.LOWER }
        return when (profiles.profile()?.experience) {
            Experience.Advanced -> if (legs) 0.007 else 0.005
            Experience.Intermediate -> if (legs) 0.013 else 0.01
            else -> if (legs) 0.02 else 0.015
        }
    }

    private fun helper(aim: Aim): String? {
        val owned = profiles.profile()?.equipment.orEmpty()
        return if (aim != Aim.PullUps) null else if (Equipment.Bands in owned) "band-assisted-pull-up" else if (Equipment.Cable in owned) "wide-grip-lat-pulldown" else null
    }

    /** The one before it goes to the trash. */
    fun start(proposal: Programme) {
        stop()
        store.save(shelves.programmes, proposal.copy(startedAtMs = now.ms()))
    }

    fun stop() = store.all(shelves.programmes).forEach { store.delete(shelves.programmes, it.id) }

    private companion object {
        const val PREFIX = "goal:"
    }
}
