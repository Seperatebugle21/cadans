package app.cadans.training

import app.cadans.model.RepRange
import app.cadans.model.RoutineExercise
import app.cadans.model.Workout
import app.cadans.social.Move
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.serialization.Serializable
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.roundToInt

/**
 * What a programme can work towards. Every week asks at least [step] more, or a [rate] of what somebody can do.
 * Who cannot do any yet starts with [before] weeks of lighter exercises, and can do [after] of them then.
 */
@Serializable
enum class Aim(val move: Move?, internal val exerciseId: String, internal val step: Double, internal val rate: Double, internal val before: Int, internal val after: Double, val most: Int, internal val targets: List<Int>) {
    PullUps(Move.PullUps, "pullups", 0.6, 0.08, 8, 1.0, 60, listOf(1, 3, 5, 10, 15, 20, 30)),
    PushUps(Move.PushUps, "pushups", 2.5, 0.12, 4, 3.0, 300, listOf(10, 20, 30, 50, 75, 100, 150)),
    Plank(Move.Plank, "plank", 10.0, 0.12, 0, 10.0, 1800, listOf(60, 90, 120, 180, 240, 300, 600)),
    Squats(Move.Squats, "bodyweight-squat", 5.0, 0.12, 0, 5.0, 500, listOf(30, 50, 100, 150, 200, 300)),

    /** One repetition with a weight, of an exercise that somebody chooses. */
    Weight(null, "", 0.5, 0.01, 0, 1.0, 1000, emptyList()),
    ;

    val seconds: Boolean get() = move?.seconds == true

    /** How many days a week help. Heavy weights need more rest. */
    val days: IntRange get() = if (this == Weight) 1..3 else 2..4
    internal val usualDays: Int get() = if (this == Weight) 2 else 3
}

/** A plan that builds up to one goal, week by week. The trainings follow from it and are never stored. */
@Serializable
data class Programme(
    val id: String,
    val aim: Aim,
    val exerciseId: String,
    /** How the exercise was called on the day it was chosen. */
    val name: String,
    /** What somebody can do at the start of every week, and at the end the goal. Repetitions, seconds or kilos. */
    val levels: List<Double>,
    val from: LocalDate,
    val startedAtMs: Long,
    val weekdays: Set<Int>,
    /** An easier exercise for who has the equipment for it. */
    val helper: String? = null,
) {
    val target: Double get() = levels.last()
    val weeks: Int get() = levels.size - 1
    val days: Int get() = weekdays.size
}

/** One training of a programme. On a [test] the first exercise is one set of as many as possible, and [expected] would be enough. */
data class ProgrammeStep(val week: Int, val day: Int, val test: Boolean, val expected: Double, val work: List<RoutineExercise>)

/** How the last training went, and what that means for the next one. */
enum class ProgrammeTurn { Onward, Again, Easier, Ahead, Rested }

/** Where somebody stands: at which training, and since when the goal is reached. */
data class ProgrammeState(val at: Int, val turn: ProgrammeTurn?, val reachedOn: LocalDate?, val best: Double?)

/** Something that somebody did after the programme started. [value] is what was really done, [level] what that says about one try. */
data class ProgrammeEvent(val atMs: Long, val day: LocalDate, val value: Double, val level: Double, val session: Workout?)

object Programmes {
    /** Half a year. What is further away needs a goal on the way first. */
    const val LONGEST = 26
    private const val SHORTEST = 3
    private const val ENOUGH = 0.75
    private const val BREAK = 14

    /** What somebody can do at the start of each week until the goal, or as far as [LONGEST] weeks reach. */
    fun levels(aim: Aim, now: Double, target: Double, rate: Double = aim.rate): List<Double> {
        val levels = if (now < 1 && aim.before > 0) MutableList(aim.before) { 0.0 }.apply { add(min(target, aim.after)) } else mutableListOf(if (aim == Aim.Weight) now else max(now, aim.after))
        while (levels.last() < target && levels.size <= LONGEST) levels += min(target, levels.last() + max(aim.step, levels.last() * rate))
        if (levels.size > SHORTEST) return levels
        val first = levels.first()
        return List(SHORTEST + 1) { first + (target - first) * it / SHORTEST }
    }

    fun steps(programme: Programme): List<ProgrammeStep> = (0 until programme.weeks).flatMap { week -> (0 until programme.days).map { step(programme, week, it) } }

    fun step(programme: Programme, week: Int, day: Int): ProgrammeStep {
        val aim = programme.aim
        val level = programme.levels[week]
        val last = day == programme.days - 1
        val test = last && (week == programme.weeks - 1 || (week % 2 == 1 && aim != Aim.Weight))
        val next = programme.levels[week + 1]
        val expected = if (week == programme.weeks - 1) programme.target else if (aim == Aim.Plank) floor(next / 5) * 5 else floor(next)
        val work = Work(programme, "$week:$day")
        if (test) work.test(expected)
        when (aim) {
            Aim.PullUps -> work.pullUps(level, week, day, test)
            Aim.PushUps -> work.pushUps(level, week, day, test)
            Aim.Plank -> work.plank(level, day, test)
            Aim.Squats -> work.squats(level, day, test)
            Aim.Weight -> if (!test) work.weight(level, week, day)
        }
        return ProgrammeStep(week, day, test, expected, work.list)
    }

    private class Work(private val programme: Programme, private val place: String) {
        val list = mutableListOf<RoutineExercise>()

        private fun put(exercise: String, sets: Int, count: Int, rest: Int, kg: Double?) {
            list += RoutineExercise("${programme.id}:$place:${list.size}", exercise, "", sets, RepRange(count, count), rest, timed = exercise in HELD, kg = kg)
        }

        fun add(exercise: String, sets: Int, count: Double, rest: Int, kg: Double? = null) =
            put(exercise, sets, if (exercise in HELD) (round(count / 5) * 5).toInt().coerceAtLeast(5) else count.roundToInt().coerceAtLeast(1), rest, kg)

        fun test(expected: Double) {
            val heavy = programme.aim == Aim.Weight
            put(programme.exerciseId, 1, if (heavy) 1 else expected.roundToInt().coerceAtLeast(1), 150, expected.takeIf { heavy })
        }

        /** Many sets, short ones or long ones, so that every day of the week asks something else. */
        fun main(level: Double, day: Int, test: Boolean) {
            val exercise = programme.exerciseId
            if (test) return add(exercise, 2, level * 0.5, 90)
            when (if (day == programme.days - 1) 2 else day % 2) {
                0 -> add(exercise, 5, level * 0.55, 90)
                1 -> add(exercise, 6, level * 0.45, 60)
                else -> add(exercise, 4, level * 0.7, 120)
            }
        }

        fun pullUps(level: Double, week: Int, day: Int, test: Boolean) {
            val sets = if (test) 2 else 3
            if (level < 1) {
                add("dead-hang", sets, min(15.0 + 5 * week, 45.0), 75)
                add("scapular-pull-up", sets, min(5.0 + week, 12.0), 75)
            } else {
                main(level, day, test)
            }
            if (level < 5) programme.helper?.let { add(it, sets, min(5.0 + week / 2, 10.0), 90) }
            add("inverted-row", sets, if (level < 5) min(6.0 + week, 12.0) else 12.0, 75)
        }

        fun pushUps(level: Double, week: Int, day: Int, test: Boolean) {
            if (level >= 1) main(level, day, test)
            if (level < 6) add("incline-push-up", if (test) 2 else 4, min(6.0 + week, 15.0), 75)
            add("plank", 2, if (level < 6) 20.0 else 40.0, 45)
        }

        fun plank(level: Double, day: Int, test: Boolean) {
            main(level, day, test)
            add("side-bridge", 2, (level * 0.35).coerceIn(15.0, 60.0), 45)
            add("dead-bug", 2, 10.0, 45)
        }

        fun squats(level: Double, day: Int, test: Boolean) {
            main(level, day, test)
            add("single-leg-glute-bridge", 2, 12.0, 45)
        }

        /** Every fourth week is lighter, because strength grows while somebody rests. */
        fun weight(level: Double, week: Int, day: Int) {
            val light = week % 4 == 3 && week < programme.weeks - 1
            val kind = if (programme.days == 1) week % 2 * 2 else if (programme.days == 2) day * 2 else day
            val (sets, reps, share) = listOf(Triple(5, 5, 0.775), Triple(3, 8, 0.7), Triple(4, 3, 0.86))[kind]
            add(programme.exerciseId, if (light) 3 else sets, reps.toDouble(), if (reps < 5) 180 else 150, kg = plate(level * share * if (light) 0.9 else 1.0))
        }

        private fun plate(kg: Double): Double = (if (kg < 30) 1.25 else 2.5).let { max(it, round(kg / it) * it) }
    }

    /**
     * Follows what somebody did. A training that went well leads to the next one. Too little of it twice leads back a week,
     * as does a long break. Who can do more than the plan expects goes straight to the week that fits.
     */
    fun follow(programme: Programme, events: List<ProgrammeEvent>, today: LocalDate): ProgrammeState {
        val days = programme.days
        val end = programme.weeks * days - 1
        var at = 0
        var missed = 0
        var turn: ProgrammeTurn? = null
        var before = programme.from
        var best: Double? = null
        fun rest(until: LocalDate) {
            val weeks = before.daysUntil(until) / BREAK
            if (weeks > 0 && at > 0) {
                at = max(0, at - weeks * days)
                turn = ProgrammeTurn.Rested
            }
        }
        for (event in events.sortedBy { it.atMs }) {
            if (event.value > 0) best = max(best ?: 0.0, event.value)
            if (event.value >= programme.target) return ProgrammeState(end, null, event.day, best)
            if (event.session != null) {
                rest(event.day)
                before = event.day
                val step = step(programme, at / days, at % days)
                if (passed(programme, step, event)) {
                    at = min(end, at + 1)
                    missed = 0
                    turn = ProgrammeTurn.Onward
                } else if (step.test) {
                    at -= at % days
                    missed = 0
                    turn = ProgrammeTurn.Again
                } else if (++missed == 2) {
                    at = max(0, at - days)
                    missed = 0
                    turn = ProgrammeTurn.Easier
                } else {
                    turn = ProgrammeTurn.Again
                }
            }
            val fits = min(programme.weeks - 1, programme.levels.indexOfLast { it <= event.level + 0.001 })
            if (event.level >= 1 && fits * days > at) {
                at = fits * days
                turn = ProgrammeTurn.Ahead
            }
        }
        rest(today)
        return ProgrammeState(at, turn, null, best)
    }

    private fun passed(programme: Programme, step: ProgrammeStep, event: ProgrammeEvent): Boolean {
        if (step.test) return event.value >= step.expected
        val main = step.work.filter { it.exerciseId == programme.exerciseId }.ifEmpty { step.work }
        val done = event.session?.exercises.orEmpty().groupBy { it.exerciseId }
        val shares = main.map { plan ->
            val sets = done[plan.exerciseId].orEmpty().flatMap { it.sets }.filter { it.countsAsWork && (plan.kg == null || (it.weightKg ?: 0.0) >= plan.kg * 0.97) }
            min(1.0, sets.sumOf { (if (plan.timed == true) it.seconds else it.reps) ?: 0 }.toDouble() / (plan.sets * plan.reps.low))
        }
        return shares.average() >= ENOUGH
    }

    /** These are held and not repeated. */
    private val HELD = setOf("plank", "side-bridge", "dead-hang")
}
