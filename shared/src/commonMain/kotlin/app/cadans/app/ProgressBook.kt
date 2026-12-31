package app.cadans.app

import app.cadans.coach.Coach
import app.cadans.model.CoachPermission
import app.cadans.model.Exercise
import app.cadans.model.Experience
import app.cadans.model.Feat
import app.cadans.model.Girth
import app.cadans.model.MilestoneKind
import app.cadans.model.Muscle
import app.cadans.model.Pin
import app.cadans.model.SetEntry
import app.cadans.model.Spot
import app.cadans.model.Workout
import app.cadans.social.Move
import app.cadans.store.Days
import app.cadans.store.RecordStore
import app.cadans.store.Shelves
import app.cadans.text.T
import app.cadans.text.Texts
import app.cadans.text.measured
import app.cadans.training.Aim
import app.cadans.training.Attempt
import app.cadans.training.Lift
import app.cadans.training.PersonalRecord
import app.cadans.training.ProgressStep
import app.cadans.training.RecordKind
import app.cadans.training.Strength
import app.cadans.training.VolumeGuide
import app.cadans.training.VolumeVerdict
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil

/** How far a chart looks back. */
enum class Span(internal val days: Int?) { Month(31), Quarter(92), Year(366), Everything(null) }

/** What a chart shows of an exercise. [Total] is for what has no weight. */
enum class Measured { Weight, Reps, Seconds, Volume, Total }

/** The value of one day. A [record] beat everything before it. */
data class ChartStep(val day: LocalDate, val value: Double, val record: Boolean)

/** One exercise as a line. [goal] is what somebody wants to reach, and [change] how much more the end is than the start, in percent. */
data class ExerciseChart(val exerciseId: String, val name: String, val measure: Measured, val choices: List<Measured>, val steps: List<ChartStep>, val goal: Double?, val change: Double?)

/** The record of one exercise. [move] is there when the camera or a timer can count it, and [day] is null when there is no record yet. */
data class RecordCard(val exerciseId: String, val name: String, val kind: RecordKind, val value: Double, val reps: Int?, val day: LocalDate?, val pinned: Boolean, val move: Move?)

/** One time that somebody did an exercise. [workoutId] tells which training it comes from. Without one, somebody wrote it down, and can take it away. */
data class RecordMark(val id: String, val kg: Double?, val count: Int, val timed: Boolean, val day: LocalDate, val workoutId: String?, val byCamera: Boolean = false)

/** Everything about the records of one exercise. */
data class ExerciseRecords(val exerciseId: String, val name: String, val best: RecordCard?, val kinds: List<RecordCard>, val marks: List<RecordMark>, val pinned: Boolean)

/** How an exercise went over the last months: a small line and how much better it is than at the start, in percent. */
data class ExerciseTrend(val exerciseId: String, val name: String, val measure: Measured, val values: List<Double>, val change: Double?, val since: LocalDate, val pinned: Boolean)

enum class NoteKind { Better, Flat, Behind, Often, Seldom, Start }

/** One thing that the coach sees in the trainings, with why and what to do. It opens the exercise when there is one. */
data class ProgressNote(val kind: NoteKind, val title: String, val body: String, val exerciseId: String? = null, val muscle: Muscle? = null)

/** How far it is around one place of the body now, and all times before. */
data class GirthLine(val spot: Spot, val marks: List<Girth>) {
    val latest: Girth? get() = marks.lastOrNull()

    /** How much it changed since the first time. */
    val change: Double? get() = if (marks.size < 2) null else marks.last().cm - marks.first().cm
}

/** Whether somebody gets better: records, charts and what the coach makes of it. It only uses what was filled in or trained. */
class ProgressBook internal constructor(
    private val store: RecordStore,
    private val shelves: Shelves,
    private val profiles: ProfileBook,
    private val training: TrainingBook,
    private val milestones: MilestoneBook,
    private val texts: () -> Texts,
) {
    private val now get() = store.now

    /** One time that somebody did an exercise. What was written down is one set. */
    private class Time(val id: String, val day: LocalDate, val atMs: Long, val name: String, val sets: List<SetEntry>, val workoutId: String?)

    private var readAt: Pair<Long, Map<String, List<Time>>>? = null

    /** Everything for each exercise, the oldest first. One page asks for it many times, so it is read once after every change. */
    private fun times(): Map<String, List<Time>> {
        val revision = store.revision.value
        readAt?.let { (then, all) -> if (then == revision) return all }
        val trained = training.history().flatMap { w ->
            w.exercises.mapNotNull { e ->
                val sets = e.sets.filter { it.countsAsWork && ((it.reps ?: 0) > 0 || (it.seconds ?: 0) > 0) }
                if (sets.isEmpty()) null else e.exerciseId to Time(e.id, now.dayOf(w.startedAtMs), w.startedAtMs, e.name, sets, w.id)
            }
        }
        val lifts = store.all(shelves.lifts).map { it.exerciseId to Time(it.id, it.day, it.atMs, it.name, listOf(SetEntry(it.id, weightKg = it.kg, reps = it.reps, done = true)), null) }
        val feats = training.feats().map { it.exerciseId to Time(it.id, it.day, it.atMs, it.name, listOf(SetEntry(it.id, reps = it.amount.takeIf { _ -> !it.timed }, seconds = it.amount.takeIf { _ -> it.timed }, done = true)), null) }
        return (trained + lifts + feats).groupBy({ it.first }, { it.second }).mapValues { (_, all) -> all.sortedBy { it.atMs } }.also { readAt = revision to it }
    }

    private fun name(id: String, times: List<Time>): String = training.exercise(id)?.name ?: times.lastOrNull()?.name.orEmpty()

    // Records

    private fun pins(): Map<String, Long> = store.all(shelves.pins).associate { it.id to it.atMs }

    @Throws(Exception::class)
    fun isPinned(exerciseId: String): Boolean = store.get(shelves.pins, exerciseId) != null

    fun pin(exerciseId: String, on: Boolean) = if (on) store.save(shelves.pins, Pin(exerciseId, now.ms())) else store.delete(shelves.pins, exerciseId)

    /** The record of every exercise that has one: the pinned ones first, and then the newest. Those that the camera counts are always there. */
    @Throws(Exception::class)
    fun records(): List<RecordCard> {
        val pins = pins()
        val cards = times().mapNotNull { (id, times) -> best(id, times, pins) }
        val empty = training.bests().filter { b -> cards.none { it.exerciseId == b.exerciseId } }
            .map { RecordCard(it.exerciseId, texts().of(it.move), if (it.move.seconds) RecordKind.LongestHold else RecordKind.MostReps, 0.0, null, null, it.exerciseId in pins, it.move) }
        return cards.sortedWith(compareBy({ pins[it.exerciseId] ?: Long.MAX_VALUE }, { it.day?.daysUntil(now.today()) }, { it.name })) + empty
    }

    /** The one that says the most: a weight when there is one, and else how many times or how long. */
    private fun best(id: String, times: List<Time>, pins: Map<String, Long>): RecordCard? = kinds(id, times, pins).firstOrNull()

    private fun kinds(id: String, times: List<Time>, pins: Map<String, Long>): List<RecordCard> {
        val name = name(id, times)
        val sets = times.flatMap { time -> time.sets.map { time.day to it } }
        fun card(kind: RecordKind, value: (SetEntry) -> Double?, more: (SetEntry) -> Int = { 0 }): RecordCard? {
            // Who does as much again has not lost the day on which it was done first.
            val (day, set) = sets.filter { (value(it.second) ?: 0.0) > 0 }.maxWithOrNull(compareBy<Pair<LocalDate, SetEntry>> { value(it.second) }.thenBy { more(it.second) }.thenByDescending { it.first }) ?: return null
            return RecordCard(id, name, kind, value(set) ?: 0.0, set.reps, day, id in pins, training.bests().firstOrNull { it.exerciseId == id }?.move)
        }
        val heaviest = card(RecordKind.HeaviestWeight, { it.weightKg }, { it.reps ?: 0 })
        // How many times only means something for one load, so it is kept for what has no weight.
        val free = heaviest == null
        return listOfNotNull(
            heaviest, if (free) null else card(RecordKind.EstimatedMax, Strength::estimatedMax),
            card(RecordKind.MostReps, { set -> set.reps?.toDouble().takeIf { free } }), card(RecordKind.LongestHold, { set -> set.seconds?.toDouble() }),
        ).sortedBy { it.kind == RecordKind.MostReps && training.exercise(id)?.timed == true }
    }

    /** Everything about one exercise, the newest time first. */
    @Throws(Exception::class)
    fun records(exerciseId: String): ExerciseRecords {
        val times = times()[exerciseId].orEmpty()
        val kinds = kinds(exerciseId, times, pins())
        val seen = store.all(shelves.attempts).filter { it.byCamera }.map { it.id }.toSet()
        val marks = times.asReversed().mapNotNull { time ->
            val top = time.sets.maxWithOrNull(compareBy<SetEntry> { it.weightKg ?: 0.0 }.thenBy { it.reps ?: it.seconds ?: 0 }) ?: return@mapNotNull null
            RecordMark(time.id, top.weightKg?.takeIf { it > 0 }, top.reps ?: top.seconds ?: 0, top.reps == null, time.day, time.workoutId, time.id in seen)
        }
        return ExerciseRecords(exerciseId, name(exerciseId, times), kinds.firstOrNull(), kinds, marks, isPinned(exerciseId))
    }

    /** Whether a record of this exercise is a weight. */
    fun isWeight(exercise: Exercise): Boolean = training.extras.takesWeight(exercise) && !exercise.timed

    /** Whether somebody can have done this. A weight needs a number of times as well. */
    fun canFill(exercise: Exercise, kg: Double?, count: Int?): Boolean =
        if (isWeight(exercise)) training.canLift(kg, count) else count in 1..(if (exercise.timed) 12 * 3600 else 9999)

    /** Keeps a record that somebody wrote down, and tells which one it broke, or null when it is not the best. The first one is a record too. */
    fun fill(exercise: Exercise, kg: Double?, count: Int, day: LocalDate): RecordCard? {
        if (!canFill(exercise, kg, count) || day > now.today()) return null
        val before = records(exercise.id).best
        // What was done on another day stands in the middle of that day, so that the order stays right.
        val at = if (day == now.today()) now.ms() else now.at(day, 12 * 60)
        val move = training.bests().firstOrNull { it.exerciseId == exercise.id }?.move
        when {
            isWeight(exercise) -> store.save(shelves.lifts, Lift(store.newId(), exercise.id, exercise.name, kg ?: 0.0, count, day, at))
            move != null -> store.save(shelves.attempts, Attempt(store.newId(), move, count, day, at))
            else -> store.save(shelves.feats, Feat(store.newId(), exercise.id, exercise.name, count, exercise.timed, day, at))
        }
        return records(exercise.id).best?.takeIf { it.beats(before) }
    }

    /** Keeps what the camera or the timer counted, and tells which record it broke, or null when somebody did better before, in a training too. */
    fun counted(move: Move, value: Int, byCamera: Boolean): RecordCard? {
        val id = training.bests().first { it.move == move }.exerciseId
        val before = records(id).best
        training.addAttempt(move, value, byCamera)
        return records(id).best?.takeIf { it.beats(before) }
    }

    private fun RecordCard.beats(before: RecordCard?): Boolean =
        before == null || kind != before.kind || value > before.value || (value == before.value && kind == RecordKind.HeaviestWeight && (reps ?: 0) > (before.reps ?: 0))

    /** Takes away what somebody wrote down. What comes from a training changes there. */
    fun delete(mark: RecordMark) {
        if (mark.workoutId != null) return
        listOf(shelves.lifts, shelves.attempts, shelves.feats).firstOrNull { store.get(it, mark.id) != null }?.let { store.delete(it, mark.id) }
    }

    /** The record that a set of a training broke just now. The first time that somebody does an exercise there is nothing to break. */
    @Throws(Exception::class)
    fun broken(workout: Workout, setId: String): PersonalRecord? {
        val exercise = workout.exercises.firstOrNull { e -> e.sets.any { it.id == setId } } ?: return null
        val set = exercise.sets.first { it.id == setId }.takeIf { it.countsAsWork } ?: return null
        val before = times()[exercise.exerciseId].orEmpty().filter { it.workoutId != workout.id }.flatMap { it.sets }.ifEmpty { return null }
        val now = workout.exercises.filter { it.exerciseId == exercise.exerciseId }.flatMap { it.sets }.filter { it.countsAsWork && it.id != setId }
        val weighs = (before + now + set).any { (it.weightKg ?: 0.0) > 0 }
        val (kind, value) = when {
            weighs -> RecordKind.HeaviestWeight to { s: SetEntry -> s.weightKg?.takeIf { (s.reps ?: s.seconds ?: 0) > 0 } }
            set.seconds != null -> RecordKind.LongestHold to { s: SetEntry -> s.seconds?.toDouble() }
            else -> RecordKind.MostReps to { s: SetEntry -> s.reps?.toDouble() }
        }
        val best = before.mapNotNull(value).maxOrNull() ?: return null
        val most = (now.mapNotNull(value) + best).max()
        return value(set)?.takeIf { it > most + 1e-6 }?.let { PersonalRecord(exercise.exerciseId, exercise.name, kind, it, best) }
    }

    // Charts

    /** What can be shown of an exercise, the one that says the most first. */
    private fun choices(times: List<Time>): List<Measured> {
        val sets = times.flatMap { it.sets }
        val weight = sets.any { (it.weightKg ?: 0.0) > 0 }
        val reps = sets.any { it.reps != null }
        return listOfNotNull(
            Measured.Weight.takeIf { weight }, Measured.Seconds.takeIf { sets.any { it.seconds != null } }, Measured.Reps.takeIf { reps },
            Measured.Volume.takeIf { weight && reps }, Measured.Total.takeIf { !weight && reps && times.any { it.sets.size > 1 } },
        )
    }

    private fun value(time: Time, measure: Measured): Double? = when (measure) {
        Measured.Weight -> time.sets.mapNotNull { it.weightKg }.maxOrNull()
        Measured.Reps -> time.sets.mapNotNull { it.reps }.maxOrNull()?.toDouble()
        Measured.Seconds -> time.sets.mapNotNull { it.seconds }.maxOrNull()?.toDouble()
        Measured.Volume -> if (time.workoutId == null) null else time.sets.sumOf { it.volumeKg }
        Measured.Total -> if (time.workoutId == null) null else time.sets.sumOf { it.reps ?: 0 }.toDouble()
    }?.takeIf { it > 0 }

    /** One value for each day, with what was a record on that day. The first time is the start and not a record. */
    private fun steps(times: List<Time>, measure: Measured): List<ChartStep> {
        val days = times.mapNotNull { time -> value(time, measure)?.let { time.day to it } }.groupBy({ it.first }, { it.second })
        var most = Double.MAX_VALUE
        return days.entries.sortedBy { it.key }.map { (day, values) ->
            val value = if (measure == Measured.Volume || measure == Measured.Total) values.sum() else values.max()
            ChartStep(day, value, value > most).also { most = if (most == Double.MAX_VALUE) value else maxOf(most, value) }
        }
    }

    /** The line of an exercise. What an exercise does not have, such as a weight, becomes what it does have. */
    @Throws(Exception::class)
    fun chart(exerciseId: String, span: Span, measure: Measured?): ExerciseChart {
        val times = times()[exerciseId].orEmpty()
        val choices = choices(times)
        val shown = measure?.takeIf { it in choices } ?: choices.firstOrNull() ?: Measured.Weight
        val from = span.days?.let { Days.shift(now.today(), 1 - it) }
        val steps = steps(times, shown).filter { from == null || it.day >= from }
        return ExerciseChart(exerciseId, name(exerciseId, times), shown, choices, steps, goal(exerciseId, shown), change(steps.map { it.value }))
    }

    /** What somebody wants to reach with an exercise, from the milestones or the programme. */
    private fun goal(exerciseId: String, measure: Measured): Double? {
        val lift = milestones.all().firstOrNull { it.milestone.kind == MilestoneKind.Lift && it.milestone.exerciseId == exerciseId && it.reachedOn == null }?.milestone?.target?.takeIf { measure == Measured.Weight }
        val programme = training.goals.progress()?.programme?.takeIf { it.exerciseId == exerciseId && measure == if (it.aim == Aim.Weight) Measured.Weight else if (it.aim.seconds) Measured.Seconds else Measured.Reps }
        return lift ?: programme?.target
    }

    /** The end against the start, in percent. One bad day says little, so with enough days the best of two counts. */
    private fun change(values: List<Double>): Double? {
        if (values.size < 2) return null
        val (first, last) = if (values.size < 4) values.first() to values.last() else values.take(2).max() to values.takeLast(2).max()
        return if (first > 0) (last / first - 1) * 100 else null
    }

    /** The exercises that somebody trained at least twice in the last three months: the pinned ones first, and then those that were done most. */
    @Throws(Exception::class)
    fun trends(): List<ExerciseTrend> {
        val from = Days.shift(now.today(), 1 - (Span.Quarter.days ?: 0))
        val pins = pins()
        return times().mapNotNull { (id, times) ->
            val measure = choices(times).firstOrNull() ?: return@mapNotNull null
            val steps = steps(times, measure).filter { it.day >= from }.ifEmpty { return@mapNotNull null }
            if (steps.size < 2) null else ExerciseTrend(id, name(id, times), measure, steps.map { it.value }, change(steps.map { it.value }), steps.first().day, id in pins)
        }.sortedWith(compareBy({ !it.pinned }, { -it.values.size }, { it.name }))
    }

    /** The exercises to choose from for a chart, in the order in which somebody most likely wants them. */
    @Throws(Exception::class)
    fun charted(): List<RecordCard> {
        val pins = pins()
        return times().entries.sortedWith(compareBy({ pins[it.key] ?: Long.MAX_VALUE }, { -it.value.size })).mapNotNull { (id, times) -> best(id, times, pins) }
    }

    // What the coach makes of it

    /** Whether the coach may look at trainings. Without that the rest of the page still works. */
    @Throws(Exception::class)
    fun isCoached(): Boolean = profiles.allows(CoachPermission.Training)

    @Throws(Exception::class)
    fun notes(): List<ProgressNote> {
        val t = texts()
        if (training.history().count { it.exercises.isNotEmpty() } < 3) return listOf(ProgressNote(NoteKind.Start, t[T.Progress_Start], t[T.Progress_Start_Body]))
        val flat = times().mapValues { (_, times) -> weeksFlat(times) }.filterValues { it >= Coach.STALL_WEEKS }.entries.sortedByDescending { it.value }.take(2)
        val better = trends().filter { (it.change ?: 0.0) >= 2 && it.measure != Measured.Volume && flat.none { f -> f.key == it.exerciseId } }.sortedByDescending { it.change }.take(3).map { better(it, t) }
        val behind = training.musclesBehind().sortedBy { it.second }.take(2).map { (muscle, sets) ->
            ProgressNote(NoteKind.Behind, t.with(T.Progress_Behind, t.of(muscle)), t.with(T.Progress_Behind_Body, t.number(sets, 1), low()), muscle = muscle)
        }
        return (better + flat.map { (id, weeks) -> stands(id, weeks, t) } + behind + listOfNotNull(rhythm(t))).ifEmpty { listOf(ProgressNote(NoteKind.Start, t[T.Progress_Steady], t[T.Progress_Steady_Body])) }
    }

    private fun low(): Int = VolumeGuide.range(profiles.profile()?.experience ?: Experience.Beginner).first

    private fun better(trend: ExerciseTrend, t: Texts): ProgressNote {
        val (first, last) = if (trend.values.size < 4) trend.values.first() to trend.values.last() else trend.values.take(2).max() to trend.values.takeLast(2).max()
        val grew = t.with(T.Progress_Better_Body, t.measured(trend.measure, first), t.measured(trend.measure, last), t.inLine(trend.since))
        return ProgressNote(NoteKind.Better, t.with(T.Progress_Better, trend.name, t.percent(trend.change ?: 0.0)), listOfNotNull(grew, next(trend.exerciseId, t)).joinToString(" "), trend.exerciseId)
    }

    /** What to do the next time, from the same rules that fill in a training. */
    private fun next(exerciseId: String, t: Texts): String? {
        val plan = training.routines().flatMap { it.exercises }.firstOrNull { it.exerciseId == exerciseId } ?: training.exercise(exerciseId)?.let(training::planned) ?: return null
        val target = training.nextTarget(plan)
        val much = if (plan.timed == true) t.held(target.count) else t.with(T.RepsCount, target.count)
        return when (target.step) {
            ProgressStep.Start -> null
            else -> t.with(T.Progress_Next, listOfNotNull("${plan.sets} × $much", target.weightKg?.takeIf { it > 0 }?.let(t::kg)).joinToString(" · "))
        }
    }

    /** Whole weeks since the best, when somebody trained it often enough after that. The same weight more often is better too. */
    private fun weeksFlat(times: List<Time>): Int {
        val weighs = times.any { time -> time.sets.any { (it.weightKg ?: 0.0) > 0 } }
        val points = times.mapNotNull { time -> time.sets.mapNotNull { if (weighs) Strength.estimatedMax(it) else (it.reps ?: it.seconds)?.toDouble() }.maxOrNull()?.let { time.day to it } }
        val best = points.maxByOrNull { it.second }?.first ?: return 0
        val last = points.last().first
        return if (points.count { it.first > best } >= 4 && last.daysUntil(now.today()) <= 14) best.daysUntil(last) / 7 else 0
    }

    /** Why it can stand still depends on how much and how hard somebody trains. */
    private fun stands(id: String, weeks: Int, t: Texts): ProgressNote {
        val primary = training.exercise(id)?.primary.orEmpty()
        val volume = training.muscleVolume(now.today()).filter { it.muscle in primary }
        val hard = training.history().filter { w -> w.exercises.any { it.exerciseId == id } }.take(4).mapNotNull { it.effort }
        val why = when {
            volume.any { it.verdict == VolumeVerdict.High } || (hard.size >= 2 && hard.average() >= 8.5) -> T.Progress_Flat_Rest
            volume.isNotEmpty() && volume.all { it.verdict == VolumeVerdict.Low } -> T.Progress_Flat_More
            else -> T.Progress_Flat_Other
        }
        return ProgressNote(NoteKind.Flat, t.with(T.Progress_Flat, name(id, times()[id].orEmpty()), weeks), t[why], id)
    }

    private fun rhythm(t: Texts): ProgressNote? {
        val goal = profiles.profile()?.trainingDaysPerWeek ?: return null
        val past = training.weeks(5).dropLast(1)
        val track = training.weeksOnTrack()
        val average = past.map { it.workouts }.average()
        return when {
            track >= 2 -> ProgressNote(NoteKind.Often, t.with(T.Insight_OnARoll, track), t[T.Insight_OnARoll_Body])
            // Who started last week is not behind.
            past.first().workouts > 0 && average < goal - 0.9 -> ProgressNote(NoteKind.Seldom, t[T.Progress_Seldom], t.with(T.Progress_Seldom_Body, t.number(average, 1), goal))
            else -> null
        }
    }

    // Around the body

    /** The body is no subject for numbers under 18. */
    @Throws(Exception::class)
    fun showsBody(): Boolean = profiles.profile()?.ageBandOn(now.today())?.isMinor == false

    @Throws(Exception::class)
    fun girths(): List<GirthLine> = store.all(shelves.girths).groupBy { it.spot }.let { all -> Spot.entries.map { spot -> GirthLine(spot, all[spot].orEmpty().sortedBy { it.day }) } }

    fun canMeasure(cm: Double?): Boolean = cm != null && cm in 10.0..250.0

    /** One number for each place and day: who measures again on that day corrects it. */
    fun measure(spot: Spot, cm: Double, day: LocalDate): Boolean {
        if (!canMeasure(cm) || day > now.today()) return false
        store.save(shelves.girths, Girth("${spot.name}:$day", spot, cm, day, now.ms()))
        return true
    }

    fun deleteGirth(id: String) = store.delete(shelves.girths, id)
}
