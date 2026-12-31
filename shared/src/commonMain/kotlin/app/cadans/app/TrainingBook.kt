package app.cadans.app

import app.cadans.catalog.Catalog
import app.cadans.coach.ExerciseProgress
import app.cadans.model.ActivityType
import app.cadans.model.ChallengeWork
import app.cadans.model.Equipment
import app.cadans.model.Exercise
import app.cadans.model.Experience
import app.cadans.model.ExtraWork
import app.cadans.model.Feat
import app.cadans.model.Guide
import app.cadans.model.MovementPattern
import app.cadans.model.Muscle
import app.cadans.model.Postponed
import app.cadans.model.RepRange
import app.cadans.model.Repeat
import app.cadans.model.Routine
import app.cadans.model.RoutineExercise
import app.cadans.model.Schedule
import app.cadans.model.SetEntry
import app.cadans.model.SetKind
import app.cadans.model.Skip
import app.cadans.model.Workout
import app.cadans.model.WorkoutExercise
import app.cadans.social.Move
import app.cadans.social.RoutineLetter
import app.cadans.store.Days
import app.cadans.store.RecordStore
import app.cadans.store.Shelves
import app.cadans.text.T
import app.cadans.text.Texts
import app.cadans.text.planDay
import app.cadans.training.Attempt
import app.cadans.training.Best
import app.cadans.training.CatchUp
import app.cadans.training.CountedMove
import app.cadans.training.Drawing
import app.cadans.training.Holds
import app.cadans.training.Lift
import app.cadans.training.LiftBest
import app.cadans.training.LiftMark
import app.cadans.training.MuscleFatigue
import app.cadans.training.MuscleState
import app.cadans.training.NextTarget
import app.cadans.training.PersonalRecord
import app.cadans.training.PlanGenerator
import app.cadans.training.PlanMaker
import app.cadans.training.PlanMove
import app.cadans.training.PlanProposal
import app.cadans.training.PlanWish
import app.cadans.training.PlannedState
import app.cadans.training.PlannedTraining
import app.cadans.training.Planner
import app.cadans.training.ProgressStep
import app.cadans.training.Progression
import app.cadans.training.Rearranger
import app.cadans.training.RecordKind
import app.cadans.training.Split
import app.cadans.training.Strain
import app.cadans.training.Strength
import app.cadans.training.TrainingPlan
import app.cadans.training.VolumeGuide
import app.cadans.training.VolumeVerdict
import app.cadans.training.WeekDays
import app.cadans.training.WeekFacts
import app.cadans.training.WorkoutClock
import app.cadans.training.WorkoutClocks
import app.cadans.training.WorkoutSteps
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.isoDayNumber
import kotlinx.serialization.json.Json

data class MuscleVolume(val muscle: Muscle, val sets: Double, val verdict: VolumeVerdict)

data class ProgressPoint(val day: LocalDate, val estimatedMaxKg: Double?, val topWeightKg: Double?, val volumeKg: Double, val topReps: Int?, val topSeconds: Int?)

data class WeekTotal(val weekStart: LocalDate, val workouts: Int, val sets: Int, val volumeKg: Double, val minutes: Int)

/** One row of the history: a workout, what was done for a challenge, or something in between. */
data class Logged(val day: LocalDate, val workout: Workout? = null, val work: ChallengeWork? = null, val extra: ExtraWork? = null) {
    val id: String get() = workout?.id ?: work?.id ?: extra!!.id
}

data class FinishedWorkout(val workout: Workout, val records: List<PersonalRecord>)

/** One day of the week with what is planned on it, and whether somebody trained at all. */
data class PlannedDay(val day: LocalDate, val trainings: List<PlannedTraining>, val trained: Boolean = false)

enum class PlanState { None, Open, Done, Skipped, Rest }

/** [routine] is what is open or was skipped today, [next] the training that comes first from now on. */
data class PlanToday(val state: PlanState, val routine: Routine?, val next: PlannedTraining?)

class TrainingBook internal constructor(
    private val store: RecordStore,
    private val shelves: Shelves,
    private val catalog: Catalog,
    private val profiles: ProfileBook,
    private val texts: () -> Texts,
) {
    private val now get() = store.now

    /** Whether a training makes small sounds. This belongs to the phone and does not travel with the account. */
    private val heard = MutableStateFlow(store.setting(SOUNDS) != "no")
    val sounds: StateFlow<Boolean> = heard

    /** The same for the iPhone, which has its own way to follow it. */
    var hasSounds: Boolean
        get() = heard.value
        set(value) {
            store.putSetting(SOUNDS, if (value) null else "no")
            heard.value = value
        }

    // Exercises

    fun exercises(): List<Exercise> = (catalog.exercises() + store.all(shelves.exercises)).sortedBy { it.name.lowercase() }

    @Throws(Exception::class)
    fun exercise(id: String): Exercise? = catalog.exercise(id) ?: store.get(shelves.exercises, id)

    /** How it is done, as a figure that moves. Null for an exercise that somebody made: those have no drawing. */
    @Throws(Exception::class)
    fun drawing(exercise: Exercise): Drawing? = if (exercise.custom) null else catalog.drawing(exercise)

    /** How to do it and what to watch out for. Null for an exercise that somebody made: for those there are only the general tips. */
    @Throws(Exception::class)
    fun guide(exercise: Exercise): Guide? = guide(exercise, false)

    internal fun guide(exercise: Exercise, brief: Boolean): Guide? = if (exercise.custom) null else catalog.guide(exercise.id, brief)

    @Throws(Exception::class)
    fun drawing(of: Best): Drawing? = exercise(of.exerciseId)?.let(::drawing)

    /** An exercise with the words that lead to it. [known] ones come first: those that plans use, and those that somebody made. */
    private inner class Found(val exercise: Exercise, val known: Boolean) {
        val name = fold(exercise.name)
        val also = texts().let { t ->
            val stretching = t[T.Preset_Stretching].takeIf { exercise.movement == MovementPattern.Stretch }
            fold(listOfNotNull(catalog.englishName(exercise.id), catalog.otherName(exercise.id), exercise.category, exercise.equipment?.let(t::of), exercise.primary.joinToString(" ") { t.of(it) }, stretching).joinToString(" "))
        }
    }

    /** The exercises of the catalog, in order. It takes a moment to make, so it stays until the language changes. */
    private var library: Pair<List<Pair<Exercise, Int>>, List<Found>>? = null

    private fun library(): List<Found> {
        val ranked = catalog.ranked()
        return library?.takeIf { it.first === ranked }?.second ?: ranked.map { (e, rank) -> Found(e, rank > 0) }.sortedBy { it.exercise.name.lowercase() }.also { library = ranked to it }
    }

    /**
     * What somebody searches for. A name with all the words comes first. After those come the exercises of which the English
     * name, the muscle, the equipment or the kind has the words, because many names are the same in every language.
     */
    @Throws(Exception::class)
    fun findExercises(text: String, muscle: Muscle?, equipment: Equipment?): List<Exercise> {
        val words = words(text)
        val own = store.all(shelves.exercises).sortedBy { it.name.lowercase() }.map { Found(it, true) }
        return (own + library()).filter { (muscle == null || muscle in it.exercise.primary) && (equipment == null || it.exercise.equipment == equipment) }
            .mapNotNull { found ->
                val inName = words.all { found.name.has(it) }
                if (inName || words.all { found.name.has(it) || found.also.has(it) }) found.exercise to (if (inName) 0 else 2) + (if (found.known) 0 else 1) else null
            }.sortedBy { it.second }.map { it.first }
    }

    /** The exercise that somebody most likely means with these words, or null when no name has them. */
    fun named(text: String): Exercise? {
        val words = words(text)
        val fits = { found: Found -> words.all { found.name.has(it) } }
        return store.all(shelves.exercises).sortedBy { it.name.lowercase() }.map { Found(it, true) }.firstOrNull(fits)?.exercise
            ?: library().filter(fits).let { fitting -> fitting.firstOrNull { it.known } ?: fitting.firstOrNull() }?.exercise
    }

    /** Whether a [word] stands in a name, also when somebody types "crunches" and it is called a crunch. */
    private fun String.has(word: String): Boolean =
        word in this || (word.length > 3 && word.endsWith('s') && word.dropLast(1) in this) || (word.length > 5 && word.endsWith("es") && word.dropLast(2) in this)

    private fun words(text: String) = fold(text).split(' ').filter { it.isNotEmpty() }

    /** How the camera can count something that somebody typed, such as "Push-ups" or "Pompes", or null when it cannot. */
    fun moveFor(typed: String): CountedMove? = CountedMove.of(meant(typed))

    /** Other exercises with the same movement and main muscle, that fit the user's equipment. */
    @Throws(Exception::class)
    fun alternatives(id: String): List<Exercise> {
        val base = exercise(id) ?: return emptyList()
        val owned = profiles.profile()?.equipment ?: Equipment.entries.toSet()
        return catalog.ranked().filter { (e, _) ->
            e.id != id && e.movement == base.movement && e.primary.any(base.primary::contains) &&
                (e.equipment == null || e.equipment == Equipment.Bodyweight || e.equipment in owned)
        }.sortedByDescending { it.second > 0 }.map { it.first }.take(12)
    }

    fun createExercise(name: String, equipment: Equipment?, primary: List<Muscle>, secondary: List<Muscle>, compound: Boolean, timed: Boolean): Exercise {
        require(name.isNotBlank() && primary.isNotEmpty()) { "An exercise needs a name and a muscle" }
        val exercise = Exercise(
            "own:${store.newId()}", name.trim(), if (compound) "Compound" else "Isolation", Experience.Beginner,
            equipment, primary, secondary, compound, "strength", custom = true, seconds = if (timed) Holds.USUAL else 0,
        )
        store.save(shelves.exercises, exercise)
        return exercise
    }

    /** Counts an exercise that somebody made in seconds or in repetitions from now on. */
    fun count(own: Exercise, timed: Boolean) = store.save(shelves.exercises, own.copy(seconds = if (timed) Holds.USUAL else 0))

    fun deleteExercise(id: String) = store.delete(shelves.exercises, id)

    // Routines

    /** Those that somebody keeps. The next training of a programme stands in front of them. */
    fun routines(): List<Routine> = listOfNotNull(goals.routine()) + ownRoutines()

    /** The ones that somebody made or accepted, without the programme. */
    @Throws(Exception::class)
    fun ownRoutines(): List<Routine> = store.all(shelves.routines).map(::counted).sortedWith(compareBy({ it.plan ?: "" }, { it.order }, { it.name }))

    fun routine(id: String): Routine? = if (goals.leads(id)) goals.routine() else store.get(shelves.routines, id)?.let(::counted)

    /** The programme towards one goal. */
    val goals = GoalBook(store, shelves, this, profiles, texts)

    /** Gives an exercise that is held seconds when its routine is older than that. */
    private fun counted(routine: Routine): Routine {
        if (routine.exercises.all { it.timed != null }) return routine
        return routine.copy(exercises = routine.exercises.map { e -> if (e.timed == null && exercise(e.exerciseId)?.timed == true) counted(e, true) else e })
    }

    /** The same exercise counted in seconds or in repetitions, with a range that suits that. */
    fun counted(plan: RoutineExercise, timed: Boolean): RoutineExercise =
        if ((plan.timed == true) == timed) plan else plan.copy(timed = timed, reps = range(exercise(plan.exerciseId), timed))

    /** For an exercise of a running workout. The weights stay. */
    fun counted(entry: WorkoutExercise, timed: Boolean): WorkoutExercise {
        val hold = range(exercise(entry.exerciseId), true).low
        return entry.copy(timed = timed, sets = entry.sets.map { if (timed) it.copy(reps = null, seconds = it.seconds ?: hold) else it.copy(seconds = null, reps = it.reps ?: 10) })
    }

    private fun range(exercise: Exercise?, timed: Boolean): RepRange = when {
        timed -> Holds.range(exercise?.seconds?.takeIf { it > 0 } ?: Holds.USUAL)
        exercise?.compound == true -> RepRange(6, 10)
        else -> RepRange(10, 15)
    }

    fun newRoutine(name: String): Routine = Routine(store.newId(), name, order = ownRoutines().size)

    fun saveRoutine(routine: Routine) = store.save(shelves.routines, routine)

    fun deleteRoutine(id: String) = if (goals.leads(id)) goals.stop() else store.delete(shelves.routines, id)

    fun duplicateRoutine(id: String, name: String): Routine? = routine(id)?.let { original ->
        original.copy(id = store.newId(), name = name, order = ownRoutines().size, exercises = original.exercises.map { it.copy(id = store.newId()) })
            .also(::saveRoutine)
    }

    /** What a friend gets of [routine]: the exercises, without the days. */
    internal fun letter(routine: Routine): RoutineLetter =
        RoutineLetter(routine.name.trim(), routine.exercises, routine.exercises.mapNotNull { exercise(it.exerciseId)?.takeIf(Exercise::custom) }.distinctBy { it.id })

    /** The same routine for this person, with names from the own list. */
    internal fun arrived(letter: RoutineLetter): Routine =
        Routine("", letter.name, exercises = letter.exercises.mapIndexed { i, e -> e.copy(id = "$i", name = e.exerciseId.takeIf { !it.startsWith("own:") }?.let(::exercise)?.name ?: e.name) })

    /** Keeps a routine that somebody else made, together with the exercises that they made for it. */
    internal fun takeOver(routine: Routine, own: List<Exercise>): Routine {
        val mine = own.associate { it.id to adopt(it) }
        val exercises = routine.exercises.map { e -> (mine[e.exerciseId]?.let { e.copy(exerciseId = it.id, name = it.name) } ?: e).copy(id = store.newId()) }
        return routine.copy(id = store.newId(), order = ownRoutines().size, exercises = exercises).also(::saveRoutine)
    }

    /** An own exercise with the same name and the same muscles is the same one, also when both people made it. */
    private fun adopt(other: Exercise): Exercise =
        store.all(shelves.exercises).firstOrNull { it.name.equals(other.name, ignoreCase = true) && it.primary.toSet() == other.primary.toSet() && it.timed == other.timed }
            ?: other.copy(id = "own:${store.newId()}").also { store.save(shelves.exercises, it) }

    fun planned(exercise: Exercise): RoutineExercise =
        RoutineExercise(store.newId(), exercise.id, exercise.name, 3, range(exercise, exercise.timed), if (exercise.compound && !exercise.timed) 120 else 75, timed = exercise.timed)

    /** A proposal only. Nothing is stored until [acceptPlan]. */
    fun proposePlan(planName: String, dayName: (Split, Int) -> String): TrainingPlan? {
        val profile = profiles.profile() ?: return null
        return PlanGenerator(catalog.ranked(), store::newId).generate(profile, now.today(), planName, dayName)
    }

    /** What the page for a plan starts with: the time, days and equipment that somebody gave before. */
    fun planWish(): PlanWish? = profiles.profile()?.let(PlanWish::of)

    /** A plan for [wish] with the days for it. [chosen] are days that somebody picked instead of the suggested ones. */
    fun propose(wish: PlanWish, chosen: Set<Int>?, replace: Boolean, texts: Texts): PlanProposal? {
        val profile = profiles.profile() ?: return null
        val week = WeekFacts(now.today(), takenDays { !replace || goals.leads(it.id) }, usualDays())
        return PlanMaker(catalog.ranked(), store::newId).make(wish, profile, week, chosen, texts[T.PlanTitle]) { focus, split, letter -> texts.planDay(focus, split, letter) }
    }

    /** The days of [proposal] with [weekday] more or less. At least one stays, and never more than its muscles can take. */
    fun toggle(proposal: PlanProposal, weekday: Int): Set<Int> {
        val days = proposal.weekdays
        return if (weekday !in days) days + weekday.takeIf { days.size < proposal.most }.let(::setOfNotNull) else if (days.size > 1) days - weekday else days
    }

    /** Without [fixedDays] the routines are there for whenever somebody wants to train. */
    fun accept(proposal: PlanProposal, replace: Boolean, fixedDays: Boolean) {
        val names = if (replace) mutableSetOf() else ownRoutines().map { it.name }.toMutableSet()
        val routines = proposal.sessions.map { (routine) ->
            // Two routines with one name could not be told apart.
            val name = generateSequence(2) { it + 1 }.map { "${routine.name} $it" }.let { more -> (sequenceOf(routine.name) + more).first(names::add) }
            routine.copy(name = name, schedule = routine.schedule.takeIf { fixedDays })
        }
        acceptPlan(TrainingPlan(Split.FullBody, routines), replace)
    }

    /** Days of the week that already have a training, with the names of it. */
    private fun takenDays(counts: (Routine) -> Boolean): Map<Int, List<String>> =
        (1..7).associateWith { day -> scheduled().filter { counts(it) && day in it.schedule!!.weekdays }.map { it.name } }.filterValues { it.isNotEmpty() }

    /** Days on which a programme fits best next to everything else, spread over the week. */
    internal fun freeDays(count: Int): Set<Int> = WeekDays.suggest(count, takenDays { !goals.leads(it.id) }.keys, usualDays()).toSet()

    /** How large a part of the workouts of the last weeks fell on each day, or nothing while there are too few to know. */
    private fun usualDays(): Map<Int, Double> {
        val days = store.between(shelves.workouts, Days.shift(now.today(), -42), now.today()).map { now.dayOf(it.startedAtMs) }.distinct()
        if (days.size < 6) return emptyMap()
        return days.groupingBy { it.dayOfWeek.isoDayNumber }.eachCount().mapValues { it.value.toDouble() / days.size }
    }

    /** With [replace], older routines move to the trash, where they can be restored for 30 days. */
    fun acceptPlan(plan: TrainingPlan, replace: Boolean) {
        if (replace) ownRoutines().forEach { store.delete(shelves.routines, it.id) }
        store.saveAll(shelves.routines, plan.routines)
    }

    // Days

    private fun scheduled(): List<Routine> = routines().filter { it.exercises.isNotEmpty() && it.schedule?.isEmpty == false }

    /** True as soon as one routine has days of its own. */
    fun hasSchedule(): Boolean = scheduled().isNotEmpty()

    private fun pasts(): Map<String, Planner.Past> {
        val done = history().filter { it.routineId != null }.groupBy({ it.routineId!! }, { now.dayOf(it.startedAtMs) })
        val skipped = store.all(shelves.skips).groupBy({ it.routineId }, { it.day })
        val moved = store.all(shelves.postponed).groupBy { it.routineId }.mapValues { (_, all) -> all.associate { it.day to it.to } }
        return (done.keys + skipped.keys + moved.keys).associateWith { Planner.Past(done[it].orEmpty().toSet(), skipped[it].orEmpty().toSet(), moved[it].orEmpty()) }
    }

    /** What is planned from one day to another, with what became of it. */
    fun planned(from: LocalDate, to: LocalDate): List<PlannedTraining> {
        val past = pasts()
        val today = now.today()
        return scheduled().flatMap {
            val done = past[it.id] ?: Planner.Past()
            // Every training of a programme is another one, so those from today on have to be counted.
            if (goals.leads(it.id)) goals.each(Planner.plan(it, done, minOf(from, today), to, today)).filter { p -> p.day in from..to } else Planner.plan(it, done, from, to, today)
        }.sortedBy { it.day }
    }

    fun plannedToday(): List<PlannedTraining> = now.today().let { planned(it, it) }

    /** Today's training while it is open, and otherwise the first one after it. */
    fun nextPlanned(): PlannedTraining? = now.today().let { planned(it, Days.shift(it, 60)) }.firstOrNull { it.state == PlannedState.Open || it.state == PlannedState.Coming }

    /** This week from Monday to Sunday, with what is planned on every day. */
    @Throws(Exception::class)
    fun plannedWeek(): List<PlannedDay> = weekOf(now.today())

    /** The same for the week that [day] is in, also long ago. */
    @Throws(Exception::class)
    fun weekOf(day: LocalDate): List<PlannedDay> {
        val monday = Days.startOfWeek(day)
        val sunday = Days.shift(monday, 6)
        val all = planned(monday, sunday).groupBy { it.day }
        val trained = trainedDays(monday, sunday)
        return (0..6).map { Days.shift(monday, it) }.map { PlannedDay(it, all[it].orEmpty(), it in trained) }
    }

    /** Whether there is anything to look back at before this week. */
    fun hasBefore(day: LocalDate): Boolean = Days.startOfWeek(day).let { monday -> history().any { now.dayOf(it.startedAtMs) < monday } || extras.all().any { it.day < monday } }

    /** Where somebody stands today. Without days on any routine there is no plan. */
    @Throws(Exception::class)
    fun planToday(): PlanToday {
        if (!hasSchedule()) return PlanToday(PlanState.None, null, null)
        val today = plannedToday()
        fun first(state: PlannedState) = today.firstOrNull { it.state == state }
        first(PlannedState.Open)?.let { return PlanToday(PlanState.Open, it.routine, it) }
        val next = nextPlanned()
        if (now.today() in trainedDays(now.today(), now.today())) return PlanToday(PlanState.Done, null, next)
        first(PlannedState.Skipped)?.let { return PlanToday(PlanState.Skipped, it.routine, next) }
        return PlanToday(PlanState.Rest, null, next)
    }

    /** The schedule for another way of coming back. It starts today, so that nothing before that counts as missed. */
    fun schedule(repeat: Repeat): Schedule? = when (repeat) {
        Repeat.None -> null
        Repeat.Weekdays -> Schedule(now.today(), weekdays = setOf(now.today().dayOfWeek.isoDayNumber))
        Repeat.Every -> Schedule(now.today(), everyDays = 2)
    }

    /** The same schedule with one day of the week more or less. */
    fun toggle(schedule: Schedule, weekday: Int): Schedule =
        schedule.copy(from = now.today(), weekdays = if (weekday in schedule.weekdays) schedule.weekdays - weekday else schedule.weekdays + weekday)

    /** The routines that somebody can still be reminded of on [day]. */
    internal fun waiting(day: LocalDate): List<Routine> {
        val past = pasts()
        return scheduled().filter { Planner.remind(it, past[it.id] ?: Planner.Past(), day) }
    }

    fun skip(routineId: String, day: LocalDate) = store.save(shelves.skips, Skip(skipId(routineId, day), routineId, day))

    fun unskip(routineId: String, day: LocalDate) = store.delete(shelves.skips, skipId(routineId, day))

    private fun skipId(routineId: String, day: LocalDate) = "$routineId:$day"

    // Catching up

    private fun sunday(): LocalDate = Days.shift(Days.startOfWeek(now.today()), 6)

    private fun missed(): List<PlannedTraining> {
        val past = pasts()
        val today = now.today()
        return scheduled().flatMap { Planner.missed(it, past[it.id] ?: Planner.Past(), Days.startOfWeek(today), sunday(), today) }.sortedBy { it.day }
    }

    /** The first training of this week that was missed and still waits for an answer, with a day on which it fits. */
    @Throws(Exception::class)
    fun catchUp(): CatchUp? = missed().firstOrNull()?.let { catchUp(it, null) }

    /** The same for what was planned on [day]. With [on] somebody chose another day than the app would. Null when there is nothing to catch up. */
    @Throws(Exception::class)
    fun catchUp(routineId: String, day: LocalDate, on: LocalDate?): CatchUp? = missed().firstOrNull { it.routine.id == routineId && it.day == day }?.let { catchUp(it, on) }

    private fun catchUp(missed: PlannedTraining, on: LocalDate?): CatchUp {
        val today = now.today()
        val sunday = sunday()
        val days = generateSequence(today) { Days.shift(it, 1) }.takeWhile { it <= sunday }.toList()
        val fixed = scheduled().filter { it.schedule?.everyDays == null }.map { it.id }.toSet()
        // The days around it count as well: what somebody did yesterday, and what waits on Monday.
        val around = planned(Days.shift(today, -1), Days.shift(sunday, 1)).filter { it.state != PlannedState.Missed && it.state != PlannedState.Skipped }
            .map { slot(it, it.state != PlannedState.Done && it.routine.id in fixed && it.day in days) }
        val fit = Rearranger(days, prices(today)).fit(slot(missed, true), around, on?.takeIf { it in days })
        return CatchUp(missed, fit?.day, fit?.moves.orEmpty(), days, fit?.tight == true)
    }

    private fun slot(training: PlannedTraining, free: Boolean) =
        Rearranger.Slot(training, training.routine.exercises.flatMap { exercise(it.exerciseId)?.primary.orEmpty() }.toSet(), free)

    /** What makes a day less fit: that it is nearly over, that somebody never trains on it, or else that it is in the weekend. */
    private fun prices(today: LocalDate): (LocalDate) -> Double {
        val usual = usualDays()
        val late = now.minuteOfDay(now.ms()) >= LATE
        return { day ->
            val number = day.dayOfWeek.isoDayNumber
            (if (day == today && late) 10.0 else 0.0) + (if (usual.isEmpty()) (if (number > 5) 0.5 else 0.0) else if ((usual[number] ?: 0.0) < 0.1) 1.0 else 0.0)
        }
    }

    /** Puts the missed training on its new day, and moves what makes room for it. */
    fun accept(catchUp: CatchUp) {
        val day = catchUp.day ?: return
        store.saveAll(
            shelves.postponed,
            (listOf(PlanMove(catchUp.missed, day)) + catchUp.moves).map { (training, to) ->
                val first = training.from ?: training.day
                Postponed(skipId(training.routine.id, first), training.routine.id, first, to)
            },
        )
    }

    /** What is moved in this week and still has to happen. */
    private fun moved(): List<PlannedTraining> = planned(Days.startOfWeek(now.today()), sunday()).filter { it.from != null && it.state != PlannedState.Done }

    /** Whether trainings of this week stand on another day than usual, which can still be taken back. */
    @Throws(Exception::class)
    fun isRearranged(): Boolean = moved().isNotEmpty()

    /** Every training of this week goes back to its usual day. What was done stays. */
    fun putBack() = moved().forEach { training ->
        val first = training.from ?: return@forEach
        store.delete(shelves.postponed, skipId(training.routine.id, first))
        if (training.state == PlannedState.Skipped) unskip(training.routine.id, training.day)
    }

    /** An hour after somebody usually starts, on the quarter, or null while there are too few workouts to know. */
    internal fun usualMinute(): Int? {
        val starts = store.between(shelves.workouts, Days.shift(now.today(), -60), now.today()).filter { !it.byHand }.map { now.minuteOfDay(it.startedAtMs) }.sorted()
        if (starts.size < 4) return null
        return ((starts[starts.size / 2] + 60) / 15 * 15).coerceIn(8 * 60, 21 * 60)
    }

    /** What the plan says for today or the next day. Without a plan the routine that was done longest ago, or never. */
    @Throws(Exception::class)
    fun nextRoutine(): Routine? {
        nextPlanned()?.let { return it.routine }
        val last = history().filter { it.routineId != null }.groupBy { it.routineId }.mapValues { (_, w) -> w.maxOf { it.startedAtMs } }
        return routines().filter { it.exercises.isNotEmpty() }.minByOrNull { last[it.id] ?: 0L }
    }

    // Workouts

    /** The workouts as they were at a revision of the store. */
    private var readAt: Pair<Long, List<Workout>>? = null

    /** Reading years of training takes a while and one page asks for it many times, so it is done once after every change. */
    private fun workouts(): List<Workout> {
        // The revision comes first. What changes while reading then only means reading once more.
        val revision = store.revision.value
        readAt?.let { (then, workouts) -> if (then == revision) return workouts }
        return store.all(shelves.workouts).also { readAt = revision to it }
    }

    fun activeWorkout(): Workout? = workouts().filter { it.isActive }.maxByOrNull { it.startedAtMs }

    fun history(): List<Workout> = workouts().filter { !it.isActive }.sortedByDescending { it.startedAtMs }

    @Throws(Exception::class)
    fun workout(id: String): Workout? = store.get(shelves.workouts, id)

    /** Starts a workout with the suggested weights filled in, or returns the one that is running. */
    fun start(routine: Routine?, name: String): Workout {
        activeWorkout()?.let { return it }
        val past = history()
        val workout = Workout(
            id = store.newId(),
            name = routine?.name ?: name,
            startedAtMs = now.ms(),
            routineId = routine?.id,
            exercises = routine?.exercises.orEmpty().map { plan ->
                // A programme says itself how much it has to be.
                val next = if (goals.leads(routine?.id)) NextTarget(ProgressStep.Start, plan.kg, plan.reps.low, emptyList()) else target(plan, past)
                val ramp = if (plan.kg != null && plan.reps.high == 1) Strength.warmup(plan.kg).map { (kg, reps) -> newSet(null).copy(kind = SetKind.Warmup, weightKg = kg, reps = reps) } else emptyList()
                WorkoutExercise(
                    store.newId(), plan.exerciseId, plan.name, plan.group, plan.restSeconds,
                    sets = ramp + List(plan.sets) { SetEntry(store.newId(), weightKg = next.weightKg, reps = next.count.takeIf { plan.timed != true }, seconds = next.count.takeIf { plan.timed == true }) },
                    timed = plan.timed,
                )
            },
        )
        store.save(shelves.workouts, workout)
        return workout
    }

    fun repeatWorkout(id: String): Workout? {
        val old = workout(id) ?: return null
        activeWorkout()?.let { return it }
        val copy = old.copy(
            id = store.newId(), startedAtMs = now.ms(), endedAtMs = null, effort = null, note = "", byHand = false, muscles = emptyList(),
            exercises = old.exercises.map { e -> e.copy(id = store.newId(), sets = e.sets.map { it.copy(id = store.newId(), done = false) }) },
        )
        store.save(shelves.workouts, copy)
        return copy
    }

    fun saveWorkout(workout: Workout) = store.save(shelves.workouts, workout)

    /** The rules of the clock that runs in a training. */
    val clocks = WorkoutClocks { entry -> WorkoutSteps.counting(exercise(entry.exerciseId), entry, lastSets(entry.exerciseId)) }

    /** The clock of the training that runs. It belongs to this phone, and is still there after the app was closed. */
    var clock: WorkoutClock?
        get() = store.setting(CLOCK)?.let { try { Json.decodeFromString(WorkoutClock.serializer(), it) } catch (_: IllegalArgumentException) { null } }
        set(value) = store.putSetting(CLOCK, value?.let { Json.encodeToString(WorkoutClock.serializer(), it) })

    fun added(exercise: Exercise): WorkoutExercise {
        val last = lastTime(exercise.id)
        val timed = last?.timed ?: exercise.timed
        // What was once counted in another way says nothing about today.
        val sets = last?.sets.orEmpty().filter { it.done && (it.seconds != null) == timed }.ifEmpty {
            List(3) { if (timed) SetEntry("", seconds = range(exercise, true).low) else SetEntry("", reps = 10) }
        }
        return WorkoutExercise(
            store.newId(), exercise.id, exercise.name, restSeconds = if (exercise.compound && !timed) 120 else 75,
            sets = sets.map { SetEntry(store.newId(), it.kind, it.weightKg, it.reps, it.seconds, it.metres) }, timed = timed,
        )
    }

    fun newSet(after: SetEntry?): SetEntry =
        SetEntry(store.newId(), after?.kind ?: app.cadans.model.SetKind.Working, after?.weightKg, after?.reps, after?.seconds, after?.metres)

    /** Drops sets that were not done. Returns null and discards the workout when nothing was done at all. */
    fun finish(workout: Workout, effort: Int?): FinishedWorkout? {
        val kept = workout.exercises.map { e -> e.copy(sets = e.sets.filter { it.done }) }.filter { it.sets.isNotEmpty() }
        if (kept.isEmpty()) {
            discard(workout.id)
            return null
        }
        val ended = workout.copy(exercises = kept, endedAtMs = now.ms(), effort = effort)
        // Somebody who forgot to stop did not train all evening.
        val done = ended.copy(energyKcal = profiles.energyOf(ActivityType.Gym, ended.minutes.coerceAtMost(LONGEST)), energyEstimated = true)
        val records = records(done)
        store.save(shelves.workouts, done)
        return FinishedWorkout(done, records)
    }

    /** What a device measured during a workout takes the place of the estimate. */
    fun measured(id: String, energyKcal: Double?, averageHeartRate: Int?) {
        val workout = workout(id) ?: return
        val energy = energyKcal?.takeIf { it > 0 && !profiles.hidesEnergy() }
        store.save(
            shelves.workouts,
            workout.copy(
                energyKcal = energy ?: workout.energyKcal, energyEstimated = if (energy != null) false else workout.energyEstimated,
                averageHeartRate = averageHeartRate ?: workout.averageHeartRate,
            ),
        )
    }

    /** What was done without a training. */
    val extras = ExtraBook(store, shelves, this)

    // Challenges

    /** What this person did for challenges, newest first. */
    @Throws(Exception::class)
    fun challengeWork(from: LocalDate, to: LocalDate): List<ChallengeWork> = store.between(shelves.challengeWork, from, to).done()

    private fun List<ChallengeWork>.done() = filter { it.reps > 0 }.sortedWith(compareByDescending<ChallengeWork> { it.day }.thenBy { it.what })

    /**
     * Keeps what the server knows about this person, so that it stays when a challenge is over, and without a connection.
     * It is no workout: it does not count for the plan, the load or another challenge.
     */
    internal fun keep(work: List<ChallengeWork>) {
        val changed = work.filter { new -> store.get(shelves.challengeWork, new.id).let { old -> if (old == null) new.reps > 0 else old != new } }
        if (changed.isNotEmpty()) store.saveAll(shelves.challengeWork, changed)
    }

    /** Workouts, what was done for challenges and what was done in between, newest first. On one day they stand in that order. */
    @Throws(Exception::class)
    fun diary(): List<Logged> {
        val workouts = history().map { Logged(now.dayOf(it.startedAtMs), workout = it) }
        return (workouts + store.all(shelves.challengeWork).done().map { Logged(it.day, work = it) } + extras.all().map { Logged(it.day, extra = it) }).sortedByDescending { it.day }
    }

    fun discard(id: String) = store.delete(shelves.workouts, id)

    @Throws(Exception::class)
    fun records(workout: Workout): List<PersonalRecord> = Strength.records(workout, history(), store.all(shelves.lifts), feats())

    /** The records of [finished] that beat everything that is known, also of later days: one for each exercise, without estimates. */
    @Throws(Exception::class)
    fun toCelebrate(finished: FinishedWorkout): List<PersonalRecord> =
        finished.records.filter { it.kind != RecordKind.EstimatedMax && Strength.standing(it, finished.workout, history(), store.all(shelves.lifts), feats()) }.distinctBy { it.exerciseId }

    fun withWarmup(entry: WorkoutExercise): WorkoutExercise {
        val target = WorkoutSteps.warmupTarget(entry) ?: return entry
        val warmup = Strength.warmup(target).map { (kg, reps) -> newSet(null).copy(kind = SetKind.Warmup, weightKg = kg, reps = reps) }
        return entry.copy(sets = warmup + entry.sets)
    }

    /** Sets that are done belong to the old exercise, so the new one starts with its own. */
    fun swapped(entry: WorkoutExercise, exercise: Exercise): WorkoutExercise =
        added(exercise).copy(id = entry.id, group = entry.group, restSeconds = entry.restSeconds)

    /** The sets done the last time, shown next to the ones being logged now. */
    fun lastSets(exerciseId: String): List<SetEntry> = lastTime(exerciseId)?.sets.orEmpty().filter { it.done }

    private fun lastTime(exerciseId: String): WorkoutExercise? = history().firstNotNullOfOrNull { w -> w.exercises.firstOrNull { it.exerciseId == exerciseId } }

    fun nextTarget(plan: RoutineExercise): NextTarget = target(plan, history())

    private fun target(plan: RoutineExercise, past: List<Workout>): NextTarget {
        val primary = exercise(plan.exerciseId)?.primary.orEmpty()
        return Progression.next(plan, past, lowerBody = primary.any { it in LOWER })
    }

    // Records of one exercise in one go

    /** The exercises of which somebody can keep the record, with the one that shows how each is done. */
    private val kept = listOf(Move.PushUps to "pushups", Move.Plank to "plank", Move.Squats to "bodyweight-squat", Move.PullUps to "pullups")

    @Throws(Exception::class)
    fun bests(): List<Best> = store.all(shelves.attempts).groupBy { it.move }.let { all -> kept.map { (move, exercise) -> best(move, exercise, all[move].orEmpty()) } }

    @Throws(Exception::class)
    fun best(move: Move): Best = bests().first { it.move == move }

    private fun best(move: Move, exercise: String, attempts: List<Attempt>): Best {
        val newest = attempts.sortedByDescending { it.atMs }
        // Who does as many again has not lost the day on which it was done first.
        return Best(move, exercise, newest.reversed().maxByOrNull { it.value }, newest)
    }

    /** How many times or how long without a weight, as somebody wrote it down or the camera counted it. */
    internal fun feats(): List<Feat> {
        val of = kept.toMap()
        return store.all(shelves.feats) + store.all(shelves.attempts).mapNotNull { a -> of[a.move]?.let { Feat(a.id, it, exercise(it)?.name.orEmpty(), a.value, a.move.seconds, a.day, a.atMs) } }
    }

    /** The largest number that somebody can fill in: nobody ever held a plank for a whole day. */
    fun most(move: Move): Int = if (move.seconds) 12 * 3600 else 9999

    /** Keeps it, and tells whether it is a new record. */
    fun addAttempt(move: Move, value: Int, byCamera: Boolean): Boolean {
        if (value !in 1..most(move)) return false
        val before = best(move).best
        store.save(shelves.attempts, Attempt(store.newId(), move, value, now.today(), now.ms(), byCamera))
        return before == null || value > before.value
    }

    fun deleteAttempt(id: String) = store.delete(shelves.attempts, id)

    // Weights that somebody writes down

    /** The exercises of which somebody wrote a weight down, the newest record first. What was lifted in a training counts as well. */
    @Throws(Exception::class)
    fun lifts(): List<LiftBest> {
        val written = store.all(shelves.lifts).groupBy { it.exerciseId }
        val past = if (written.isEmpty()) emptyList() else history()
        return written.map { (exercise, lifts) -> lift(exercise, lifts, past) }.sortedByDescending { it.best?.atMs }
    }

    /** Everything that is known about the weights of one exercise, or null when it was never lifted. */
    @Throws(Exception::class)
    fun lift(exerciseId: String): LiftBest? = lift(exerciseId, store.all(shelves.lifts).filter { it.exerciseId == exerciseId }, history()).takeIf { it.marks.isNotEmpty() }

    private fun lift(exerciseId: String, written: List<Lift>, past: List<Workout>): LiftBest {
        val trained = past.mapNotNull { w ->
            val sets = w.exercises.filter { it.exerciseId == exerciseId }.flatMap { it.sets }.filter { it.countsAsWork && (it.weightKg ?: 0.0) > 0 && (it.reps ?: 0) > 0 }
            val top = sets.maxWithOrNull(compareBy<SetEntry> { it.weightKg }.thenBy { it.reps }) ?: return@mapNotNull null
            LiftMark(null, top.weightKg ?: 0.0, top.reps ?: 1, now.dayOf(w.startedAtMs), w.startedAtMs)
        }
        val marks = written.map { LiftMark(it.id, it.kg, it.reps, it.day, it.atMs) } + trained
        return LiftBest(exerciseId, exercise(exerciseId)?.name ?: written.lastOrNull()?.name.orEmpty(), marks.sortedByDescending { it.atMs })
    }

    /** Whether somebody can have lifted this. The heaviest lift ever was a little over 500 kg, and a leg press goes higher. */
    fun canLift(kg: Double?, reps: Int?): Boolean = kg != null && kg > 0 && kg <= 1000 && reps in 1..100

    /** Keeps it, and tells whether it is a new record. */
    fun addLift(exercise: Exercise, kg: Double, reps: Int, day: LocalDate): Boolean {
        if (!canLift(kg, reps) || day > now.today()) return false
        val before = lift(exercise.id)?.best
        // A lift from another day stands in the middle of that day, so that the order stays right.
        val at = if (day == now.today()) now.ms() else now.at(day, 12 * 60)
        store.save(shelves.lifts, Lift(store.newId(), exercise.id, exercise.name, kg, reps, day, at))
        return before == null || kg > before.kg || (kg == before.kg && reps > before.reps)
    }

    fun deleteLift(id: String) = store.delete(shelves.lifts, id)

    // Analysis

    /** The seven days up to and including [until], because half a calendar week always looks like too little. */
    @Throws(Exception::class)
    fun muscleVolume(until: LocalDate): List<MuscleVolume> {
        val sets = setsPerMuscle(Days.shift(until, -6), until)
        val level = profiles.profile()?.experience ?: Experience.Beginner
        return VolumeGuide.trackedMuscles.map { m -> (sets[m] ?: 0.0).let { MuscleVolume(m, it, VolumeGuide.verdict(it, level)) } }
    }

    /** How every muscle is doing now, after the trainings, the activities and what was done for challenges or in between. */
    @Throws(Exception::class)
    fun muscles(): List<MuscleState> {
        val today = now.today()
        val from = Days.shift(today, -MuscleFatigue.DAYS)
        val known = mutableMapOf<String, Exercise?>()
        val workouts = store.between(shelves.workouts, from, today).filter { !it.isActive }
        val strains = workouts.map { workout ->
            val sets = mutableMapOf<Muscle, Double>()
            workout.exercises.forEach { e ->
                val exercise = known.getOrPut(e.exerciseId) { exercise(e.exerciseId) } ?: return@forEach
                MuscleFatigue.of(exercise, e.sets).forEach { (muscle, count) -> sets[muscle] = (sets[muscle] ?: 0.0) + count * MuscleFatigue.effort(workout.effort) }
            }
            MuscleFatigue.of(workout.muscles, workout.minutes).forEach { (muscle, count) -> sets[muscle] = (sets[muscle] ?: 0.0) + count * MuscleFatigue.effort(workout.effort) }
            Strain(workout.endedAtMs ?: workout.startedAtMs, sets)
        }
        val activities = store.between(shelves.activities, from, today)
        val copies = copies(now, workouts, activities)
        val moved = activities.filter { it !in copies }.map { Strain(it.startMs + it.minutes * 60_000L, MuscleFatigue.of(it.type, it.minutes)) }
        // The day is known and not the hour, so it counts from the evening, or from now when that is still to come.
        val challenges = challengeWork(from, today).mapNotNull { work ->
            val exercise = known.getOrPut("\n${work.what}") { meant(work.what) } ?: return@mapNotNull null
            Strain(minOf(now.at(work.day, 18 * 60), now.ms()), MuscleFatigue.of(exercise, work.reps, work.timed))
        }
        val between = extras.between(from, today).mapNotNull { extra ->
            val exercise = known.getOrPut(extra.exerciseId) { exercise(extra.exerciseId) } ?: return@mapNotNull null
            Strain(extra.atMs, MuscleFatigue.of(exercise, extra.amount, extra.timed))
        }
        return MuscleFatigue.states(strains + moved + challenges + between, now.ms())
    }

    /** The exercise that somebody typed for a challenge, such as "Push-ups". */
    internal fun meant(typed: String): Exercise? {
        val name = fold(typed.trim())
        if (name.length < 3) return null
        if (T.Preset_PushUps.run { listOf(en, nl, fr, de) }.any { fold(it) == name }) return exercise("pushups")
        return listOf(name, name.removeSuffix("s")).firstNotNullOfOrNull(::named)
    }

    private fun setsPerMuscle(from: LocalDate, to: LocalDate): Map<Muscle, Double> {
        val library = exercises().associateBy { it.id }
        return Strength.setsPerMuscle(store.between(shelves.workouts, from, to).filter { !it.isActive }) { id ->
            library[id]?.let { it.primary to it.secondary }
        }
    }

    @Throws(Exception::class)
    fun weeks(count: Int): List<WeekTotal> {
        val current = Days.startOfWeek(now.today())
        val all = store.between(shelves.workouts, Days.shift(current, -7 * (count - 1)), Days.shift(current, 6))
            .filter { !it.isActive }.groupBy { Days.startOfWeek(now.dayOf(it.startedAtMs)) }
        return (count - 1 downTo 0).map { back ->
            val start = Days.shift(current, -7 * back)
            val items = all[start].orEmpty()
            WeekTotal(start, items.size, items.sumOf { it.workingSets }, items.sumOf { it.volumeKg }, items.sumOf { it.minutes })
        }
    }

    @Throws(Exception::class)
    fun trainedDays(from: LocalDate, to: LocalDate): Set<LocalDate> =
        store.between(shelves.workouts, from, to).filter { !it.isActive }.map { now.dayOf(it.startedAtMs) }.toSet()

    @Throws(Exception::class)
    fun progress(exerciseId: String): List<ProgressPoint> = history().asReversed().mapNotNull { w ->
        val e = w.exercises.firstOrNull { it.exerciseId == exerciseId } ?: return@mapNotNull null
        val work = e.sets.filter { it.countsAsWork }
        if (work.isEmpty()) return@mapNotNull null
        ProgressPoint(now.dayOf(w.startedAtMs), Strength.bestEstimatedMax(e), work.mapNotNull { it.weightKg }.maxOrNull(), e.sets.sumOf { it.volumeKg }, work.mapNotNull { it.reps }.maxOrNull(), work.mapNotNull { it.seconds }.maxOrNull())
    }

    /** For each day since [from] how somebody did, as a percentage of what is usual for them. */
    internal fun form(from: LocalDate): Map<LocalDate, Double> = Strength.form(history(), from) { now.dayOf(it) }

    /** Weeks in a row, up to last week, in which the planned number of training days was reached. */
    fun weeksOnTrack(): Int {
        val goal = profiles.profile()?.trainingDaysPerWeek ?: return 0
        return weeks(27).dropLast(1).asReversed().takeWhile { it.workouts >= goal }.size
    }

    internal fun progressForCoach(): List<ExerciseProgress> {
        val past = history()
        val library = exercises().associateBy { it.id }
        return routines().flatMap { routine ->
            routine.exercises.map { plan ->
                ExerciseProgress(plan.exerciseId, plan.name, library[plan.exerciseId]?.primary.orEmpty(), target(plan, past), weeksFlat(plan.exerciseId), routine)
            }
        }.distinctBy { it.exerciseId }
    }

    /** Whole weeks since the best estimated max, counted only when the exercise was still trained in between. */
    private fun weeksFlat(exerciseId: String): Int {
        val points = progress(exerciseId).filter { it.estimatedMaxKg != null }
        val best = points.maxByOrNull { it.estimatedMaxKg ?: 0.0 } ?: return 0
        val after = points.count { it.day > best.day }
        val recent = points.last().day.daysUntil(now.today()) <= 14
        return if (after >= 4 && recent) best.day.daysUntil(points.last().day) / 7 else 0
    }

    internal fun musclesBehind(): List<Pair<Muscle, Double>> {
        val past = weeks(5).dropLast(1)
        if (past.any { it.workouts == 0 }) return emptyList()
        val sets = setsPerMuscle(past.first().weekStart, Days.shift(past.last().weekStart, 6))
        val low = VolumeGuide.range(profiles.profile()?.experience ?: Experience.Beginner).first
        return VolumeGuide.trackedMuscles.map { it to (sets[it] ?: 0.0) / past.size }.filter { it.second < low * 0.8 }
    }

    private fun fold(text: String): String = text.lowercase().map { ACCENTS[it] ?: it }.joinToString("").replace('-', ' ')

    internal companion object {
        private const val LONGEST = 180

        /** Nobody starts a training after nine in the evening because the app says so. */
        private const val LATE = 21 * 60
        private const val SOUNDS = "sounds"
        private const val CLOCK = "workout.clock"
        val LOWER = setOf(Muscle.Quads, Muscle.Hamstrings, Muscle.Glutes, Muscle.Adductors)
        val ACCENTS = mapOf('é' to 'e', 'è' to 'e', 'ê' to 'e', 'ë' to 'e', 'à' to 'a', 'â' to 'a', 'ä' to 'a', 'ö' to 'o', 'ô' to 'o', 'ü' to 'u', 'û' to 'u', 'ï' to 'i', 'î' to 'i', 'ç' to 'c')
    }
}
