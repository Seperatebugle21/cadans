package app.cadans.training

import app.cadans.model.Equipment
import app.cadans.model.Exercise
import app.cadans.model.Experience
import app.cadans.model.GoalType
import app.cadans.model.MovementPattern
import app.cadans.model.MovementPattern.Hinge
import app.cadans.model.MovementPattern.Isolation
import app.cadans.model.MovementPattern.Lunge
import app.cadans.model.MovementPattern.PullHorizontal
import app.cadans.model.MovementPattern.PullVertical
import app.cadans.model.MovementPattern.PushHorizontal
import app.cadans.model.MovementPattern.PushVertical
import app.cadans.model.MovementPattern.Squat
import app.cadans.model.Muscle
import app.cadans.model.Profile
import app.cadans.model.RepRange
import app.cadans.model.Routine
import app.cadans.model.RoutineExercise
import app.cadans.model.Schedule
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Muscles that work together and that recover together. The core goes with any of them. */
internal enum class Region { Push, Pull, Legs, Core }

/** What somebody can choose to train. [ways] are the movements for it, the most useful one first. */
enum class MuscleFocus(val muscles: Set<Muscle>, internal val region: Region, internal val big: Boolean, internal val ways: List<MovementPattern>) {
    Chest(setOf(Muscle.Chest), Region.Push, true, listOf(PushHorizontal)),
    Back(setOf(Muscle.Lats, Muscle.UpperBack), Region.Pull, true, listOf(PullVertical, PullHorizontal)),
    Shoulders(setOf(Muscle.Shoulders), Region.Push, true, listOf(PushVertical, Isolation)),
    Biceps(setOf(Muscle.Biceps), Region.Pull, false, listOf(Isolation)),
    Triceps(setOf(Muscle.Triceps), Region.Push, false, listOf(Isolation, PushHorizontal)),
    Core(setOf(Muscle.Abs), Region.Core, false, listOf(MovementPattern.Core)),
    Quads(setOf(Muscle.Quads), Region.Legs, true, listOf(Squat, Lunge, Isolation)),
    Hamstrings(setOf(Muscle.Hamstrings), Region.Legs, true, listOf(Hinge, Isolation)),
    Glutes(setOf(Muscle.Glutes), Region.Legs, false, listOf(Hinge)),
    Calves(setOf(Muscle.Calves), Region.Legs, false, listOf(Isolation)),
}

enum class PlanIntensity { Light, Normal, Hard }

/** What somebody asks for. Without a [focus] the plan is for the whole body. */
@Serializable
data class PlanWish(
    val focus: Set<MuscleFocus> = emptySet(),
    val intensity: PlanIntensity = PlanIntensity.Normal,
    val minutes: Int = 60,
    val days: Int = 3,
    val equipment: Set<Equipment> = emptySet(),
) {
    /** To hand it from one screen to the next. */
    fun asText(): String = Json.encodeToString(serializer(), this)

    companion object {
        fun of(profile: Profile) = PlanWish(minutes = profile.sessionMinutes.coerceIn(20, 120), days = profile.trainingDaysPerWeek.coerceIn(1, 6), equipment = profile.equipment)
        fun of(text: String): PlanWish = Json.decodeFromString(serializer(), text)
    }
}

/** Something about the plan that somebody should know before using it. */
sealed interface PlanNote {
    /** Fewer days than asked, because these muscles need a day of rest in between. */
    data class FewerDays(val days: Int) : PlanNote

    /** Hard, but with weights that somebody new to it, or under 18, can handle well. */
    data object Careful : PlanNote

    /** Shorter than asked, because more would be too much for these muscles in one week. */
    data object Enough : PlanNote

    /** Shorter than asked, because there are no more exercises for these muscles with this equipment. */
    data object NoMoreExercises : PlanNote

    /** These get no exercise of their own, but work along in others. */
    data class Along(val focus: List<MuscleFocus>) : PlanNote

    /** There is no time for these. */
    data class NoTime(val focus: List<MuscleFocus>) : PlanNote

    /** On these days of the week the same muscles were trained the day before. */
    data class NoRest(val days: List<Int>) : PlanNote

    /** On this day there is already something else. */
    data class Busy(val day: Int, val names: List<String>) : PlanNote
}

data class PlanSession(val routine: Routine, val focus: List<MuscleFocus>, val weekday: Int, val minutes: Int)

/** Nothing of it is stored until somebody agrees. [most] is the number of days that these muscles can take. */
data class PlanProposal(val wish: PlanWish, val sessions: List<PlanSession>, val most: Int, val usual: Boolean, val notes: List<PlanNote>) {
    val weekdays: Set<Int> get() = sessions.map { it.weekday }.toSet()
}

/** What the maker has to know about the week of somebody. Days of the week run from 1, Monday, to 7. */
data class WeekFacts(val today: LocalDate, val busy: Map<Int, List<String>> = emptyMap(), val usual: Map<Int, Double> = emptyMap())

/**
 * Makes a plan out of what somebody asks for, with fixed rules and the exercises of the library.
 *
 * Up to three days a week every session trains everything that was asked. With more days the muscles are divided, so
 * that each of them has a day of rest. No muscle gets more sets in a week than [VolumeGuide] finds useful.
 */
class PlanMaker(private val library: List<Pair<Exercise, Int>>, private val newId: () -> String) {

    fun make(wish: PlanWish, profile: Profile, week: WeekFacts, chosen: Set<Int>?, planName: String, name: (focus: List<MuscleFocus>, split: Int, letter: String) -> String): PlanProposal {
        val focus = ORDER.filter { wish.focus.isEmpty() || it in wish.focus }
        val most = most(focus, profile.experience)
        val days = (chosen?.size ?: wish.days).coerceIn(1, most)
        val weekdays = (chosen?.sorted() ?: WeekDays.suggest(days, week.busy.keys, week.usual)).take(days)
        val parts = parts(focus, days)
        val build = Build(wish, profile, week.today, parts, days)
        val sessions = weekdays.mapIndexed { index, weekday ->
            val part = parts[index % parts.size]
            // The letter tells two days with the same muscles apart.
            val same = days / parts.size + if (index % parts.size < days % parts.size) 1 else 0
            val letter = if (same > 1) ('A' + index / parts.size).toString() else ""
            val exercises = build.session(part, index / parts.size)
            val routine = Routine(newId(), name(part.sorted(), parts.size, letter), planName, index, exercises, Schedule(week.today, setOf(weekday)))
            PlanSession(routine, part.sorted(), weekday, minutes(exercises))
        }.filter { it.routine.exercises.isNotEmpty() }

        val notes = buildList {
            if (chosen == null && wish.days > most) add(PlanNote.FewerDays(most))
            if (wish.intensity == PlanIntensity.Hard && careful(profile, week.today)) add(PlanNote.Careful)
            if (sessions.isNotEmpty() && sessions.all { it.minutes < wish.minutes - 10 }) add(if (build.full) PlanNote.Enough else PlanNote.NoMoreExercises)
            val (along, never) = focus.filter { build.exercises(it) == 0 }.sorted().partition { build.sets(it) > 0 }
            // For the whole body it goes without saying that small muscles work along.
            if (along.isNotEmpty() && wish.focus.isNotEmpty()) add(PlanNote.Along(along))
            if (never.isNotEmpty()) add(PlanNote.NoTime(never))
            val tired = sessions.filter { now ->
                sessions.any { before -> before !== now && before.weekday % 7 + 1 == now.weekday && before.focus.any { it != MuscleFocus.Core && it in now.focus } }
            }
            if (tired.isNotEmpty()) add(PlanNote.NoRest(tired.map { it.weekday }))
            sessions.forEach { session -> week.busy[session.weekday]?.let { add(PlanNote.Busy(session.weekday, it)) } }
        }
        return PlanProposal(wish, sessions, most, chosen == null && week.usual.isNotEmpty(), notes)
    }

    /** Muscles that belong together need a day in between, so then more than three days a week has no use. */
    private fun most(focus: List<MuscleFocus>, experience: Experience): Int = when {
        focus.map { it.region }.filter { it != Region.Core }.distinct().size > 1 -> 6
        focus.size == 1 && experience == Experience.Beginner -> 2
        else -> 3
    }

    private fun parts(focus: List<MuscleFocus>, days: Int): List<List<MuscleFocus>> {
        if (days <= 3) return listOf(focus)
        val regions = focus.filter { it.region != Region.Core }.groupBy { it.region }
        val parts = when {
            regions.size == 3 && days < 6 -> listOf(regions.getValue(Region.Push) + regions.getValue(Region.Pull), regions.getValue(Region.Legs))
            else -> listOf(Region.Push, Region.Pull, Region.Legs).mapNotNull { regions[it] }
        }
        // The core closes the day of the legs, or the last one.
        return parts.mapIndexed { index, part -> ORDER.filter { it in part || (it == MuscleFocus.Core && it in focus && index == parts.lastIndex) } }
    }

    private fun careful(profile: Profile, today: LocalDate) = profile.experience == Experience.Beginner || profile.ageBandOn(today).isMinor

    /** Keeps count of the week while the sessions are filled one by one. */
    private inner class Build(private val wish: PlanWish, private val profile: Profile, today: LocalDate, private val parts: List<List<MuscleFocus>>, private val days: Int) {
        private val scheme = Scheme(wish.intensity, profile, careful(profile, today))
        private val usable = library.filter { (e, rank) -> rank > 0 && e.fits(wish.equipment, profile.experience) }
        private val used = mutableSetOf<String>()
        private val times = mutableMapOf<MuscleFocus, Int>()
        private val load = mutableMapOf<Muscle, Double>()

        /** True as soon as one of the muscles had enough for the week. */
        var full = false
            private set

        fun exercises(focus: MuscleFocus): Int = times[focus] ?: 0
        fun sets(focus: MuscleFocus): Double = focus.muscles.maxOf { load[it] ?: 0.0 }

        fun session(part: List<MuscleFocus>, round: Int): List<RoutineExercise> {
            val picked = mutableListOf<Pair<Exercise, RoutineExercise>>()
            val now = mutableMapOf<Muscle, Double>()
            val turns = mutableMapOf<MuscleFocus, Int>()
            val open = part.toMutableList()
            // Sets for one muscle in one session, so that its week stays within the guide.
            val limit = VolumeGuide.range(profile.experience).last.toDouble() / (0 until days).count { parts[it % parts.size] == part }
            while (open.isNotEmpty()) {
                // Everything gets a turn before anything gets a second one, and large muscles come back more often.
                val focus = open.minWith(compareBy({ turns[it] ?: 0 }, { exercises(it) * (if (it.big) 1.0 else 2.0) + if (it.big) 0.0 else 1.5 }, { ORDER.indexOf(it) }))
                val room = { e: Exercise -> limit - (e.primary + focus.muscles.filter { it in e.secondary }).maxOf { now[it] ?: 0.0 } }
                val session = picked.map { it.first }
                val exercise = if ((turns[focus] ?: 0) < MOST_EACH) next(focus, round, session) { room(it) >= 2 } else null
                if (exercise == null) {
                    // Without the limit there would have been another one.
                    if (next(focus, round, session) { true } != null) full = true
                    open -= focus
                    continue
                }
                val row = scheme.row(newId(), exercise, picked.count { it.first.compound }, room(exercise).toInt())
                if (picked.isNotEmpty() && seconds(picked.map { it.second } + row) > (wish.minutes + 2) * 60) {
                    open -= focus
                    continue
                }
                picked += exercise to row
                used += exercise.id
                turns[focus] = (turns[focus] ?: 0) + 1
                if (exercise.primary.any(focus.muscles::contains)) times[focus] = exercises(focus) + 1
                for (count in listOf(now, load)) {
                    exercise.primary.forEach { count[it] = (count[it] ?: 0.0) + row.sets }
                    exercise.secondary.forEach { count[it] = (count[it] ?: 0.0) + row.sets / 2.0 }
                }
            }
            // The large movements while somebody is fresh, the core at the end.
            return picked.sortedBy { (e, _) -> if (e.movement == MovementPattern.Core) 2 else if (e.compound) 0 else 1 }.map { it.second }
        }

        private fun next(focus: MuscleFocus, round: Int, session: List<Exercise>, allowed: (Exercise) -> Boolean): Exercise? {
            val (small, large) = focus.ways.partition { it == Isolation }
            // Another day starts with another movement.
            val ways = if (focus.big && large.isNotEmpty()) large.indices.map { large[(it + round) % large.size] } + small else focus.ways
            val turn = session.count { it.primary.any(focus.muscles::contains) }
            for (step in ways.indices) {
                val way = ways[(turn + step) % ways.size]
                best(session, way, allowed) { it.primary.any(focus.muscles::contains) }?.let { return it }
            }
            // Nothing for this muscle alone. Then something large in which it works along.
            val alone = usable.any { (e, _) -> e.movement in focus.ways && e.primary.any(focus.muscles::contains) }
            return if (alone || turn > 0) null else best(session, null, allowed) { e -> e.compound && e.secondary.any(focus.muscles::contains) }
        }

        private fun asksTheBack(e: Exercise) = e.movement == Hinge && Muscle.LowerBack in e.primary + e.secondary

        private fun best(session: List<Exercise>, way: MovementPattern?, allowed: (Exercise) -> Boolean, trains: (Exercise) -> Boolean): Exercise? {
            val alike = session.filter { it.movement == way && trains(it) }
            // Two exercises that ask a lot of the lower back are enough for one day.
            val backTired = session.count(::asksTheBack) >= 2
            val ranks = usable.filter { it.first in alike }.map { it.second }
            return usable.filter { (e, _) -> (way == null || e.movement == way) && e !in session && trains(e) && allowed(e) && !(backTired && asksTheBack(e)) }.minWithOrNull(
                compareBy(
                    { it.first.id in used },
                    // A second one of the same kind is another variant, with something else in the hands.
                    { alike.isNotEmpty() && it.second in ranks },
                    { alike.any { other -> other.equipment == it.first.equipment } },
                    { it.first.primary.size },
                    { preference(it.first.equipment, profile.experience) },
                    { it.second },
                    { it.first.id },
                ),
            )?.first
        }
    }

    /** Sets, repetitions and rest for each kind of exercise. */
    private class Scheme(private val intensity: PlanIntensity, private val profile: Profile, private val careful: Boolean) {
        fun row(id: String, e: Exercise, largeBefore: Int, room: Int): RoutineExercise {
            val core = e.movement == MovementPattern.Core
            val first = e.compound && !core && largeBefore < 2
            val beginner = profile.experience == Experience.Beginner
            val stronger = profile.goals.firstOrNull()?.type == GoalType.GetStronger
            val (sets, reps, rest) = when (intensity) {
                PlanIntensity.Light -> Triple(2, if (core) RepRange(8, 12) else if (e.compound) RepRange(10, 15) else RepRange(12, 15), if (e.compound) 75 else 60)
                PlanIntensity.Normal -> Triple(
                    if (beginner && !e.compound) 2 else 3,
                    if (core) RepRange(8, 15) else if (first) RepRange(6, 10) else if (e.compound) RepRange(8, 12) else RepRange(10, 15),
                    if (core || !e.compound) 75 else 120,
                )
                PlanIntensity.Hard -> when {
                    core -> Triple(3, RepRange(10, 15), 90)
                    !e.compound -> Triple(3, if (careful) RepRange(10, 15) else RepRange(8, 12), 90)
                    careful -> Triple(4, RepRange(6, 10), 150)
                    first -> Triple(4, if (stronger) RepRange(3, 6) else RepRange(4, 6), 180)
                    else -> Triple(3, RepRange(6, 10), 150)
                }
            }
            val long = when (intensity) {
                PlanIntensity.Light -> 0.75
                PlanIntensity.Normal -> 1.0
                PlanIntensity.Hard -> 1.5
            }
            return RoutineExercise(id, e.id, e.name, minOf(sets, room), if (e.timed) Holds.range((e.seconds * long).toInt()) else reps, rest, timed = e.timed)
        }
    }

    companion object {
        /** In this order they are done, so that no two sessions in a row ask the same of somebody. */
        private val ORDER = listOf(
            MuscleFocus.Quads, MuscleFocus.Chest, MuscleFocus.Back, MuscleFocus.Hamstrings, MuscleFocus.Shoulders, MuscleFocus.Glutes, MuscleFocus.Triceps, MuscleFocus.Biceps, MuscleFocus.Calves, MuscleFocus.Core,
        )
        private const val MOST_EACH = 4

        /** Five minutes to warm up, five seconds for a repetition and two minutes to go to the next exercise. */
        fun minutes(exercises: List<RoutineExercise>): Int = (seconds(exercises) + 30) / 60

        private fun seconds(exercises: List<RoutineExercise>): Int =
            300 + exercises.sumOf { it.sets * (it.reps.low + it.reps.high) * (if (it.timed == true) 1 else 5) / 2 + (it.sets - 1) * it.restSeconds + 120 }
    }
}

/** Days of the week that suit somebody: spread out, next to what is already planned, and when they usually train. */
object WeekDays {
    fun suggest(count: Int, busy: Set<Int>, usual: Map<Int, Double>): List<Int> =
        choices(count).minWith(compareBy({ days -> cost(days, busy, usual) }, { it.joinToString("") }))

    private fun cost(days: List<Int>, busy: Set<Int>, usual: Map<Int, Double>): Double {
        val gaps = days.indices.sumOf { i -> days[(i + 1) % days.size].let { next -> if (next > days[i]) next - days[i] else next + 7 - days[i] }.let { it * it } }
        // Two and two is nicer than three in a row.
        val between = days.count { (it + 5) % 7 + 1 in days && it % 7 + 1 in days }
        return gaps + between * 0.3 + days.sumOf { day -> (WEEKEND[day] ?: 0.0) + (if (day in busy) 100.0 else 0.0) - (usual[day] ?: 0.0) * 14 }
    }

    private fun choices(count: Int): List<List<Int>> =
        (1 until (1 shl 7)).map { bits -> (1..7).filter { bits shr (it - 1) and 1 == 1 } }.filter { it.size == count }

    /** Without anything else to go by, the weekend stays free as long as possible. */
    private val WEEKEND = mapOf(6 to 3.0, 7 to 4.0)
}
