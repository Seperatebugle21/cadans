package app.cadans.social

import app.cadans.store.Days
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.plus
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class Period(val most: Int, val suggestion: Int) {
    @SerialName("day")
    Day(366, 30),

    @SerialName("week")
    Week(53, 4),

    @SerialName("month")
    Month(12, 3),
    ;

    /** Lengths that people often choose. */
    val lengths: List<Int> get() = when (this) {
        Day -> listOf(7, 30, 100, 365)
        Week -> listOf(4, 8, 12, 52)
        Month -> listOf(1, 3, 6, 12)
    }

    fun after(start: LocalDate, count: Int): LocalDate = when (this) {
        Day -> Days.shift(start, count)
        Week -> Days.shift(start, count * 7)
        Month -> start.plus(DatePeriod(months = count))
    }
}

/** Between which goals somebody can choose, how big one step is, and what the app suggests. */
class GoalRange(val least: Int, val most: Int, val step: Int, val suggestion: Int)

@Serializable
enum class Measure(val perDay: Int, private val day: IntArray, private val week: IntArray, private val month: IntArray) {
    // Each list: lowest goal, highest goal, highest goal under 18, step, suggestion. The server has the same limits.
    @SerialName("workouts")
    Workouts(3, intArrayOf(1, 1, 1, 1, 1), intArrayOf(1, 6, 5, 1, 3), intArrayOf(1, 26, 22, 1, 12)),

    @SerialName("minutes")
    Minutes(180, intArrayOf(10, 120, 90, 10, 30), intArrayOf(30, 900, 600, 30, 150), intArrayOf(60, 3_600, 2_400, 60, 600)),

    @SerialName("steps")
    Steps(30_000, intArrayOf(1_000, 25_000, 15_000, 500, 8_000), intArrayOf(5_000, 140_000, 100_000, 5_000, 50_000), intArrayOf(20_000, 600_000, 400_000, 10_000, 200_000)),

    /** Repetitions of one exercise, typed in or counted with the camera. */
    @SerialName("reps")
    Reps(2_000, intArrayOf(5, 500, 150, 5, 50), intArrayOf(10, 3_000, 750, 10, 300), intArrayOf(50, 13_000, 3_000, 50, 1_200)),

    /** How long somebody holds something, such as a plank. The server calls it repetitions with a mark, for older apps. */
    @SerialName("seconds")
    Seconds(1_800, intArrayOf(5, 600, 180, 5, 30), intArrayOf(30, 3_600, 900, 30, 300), intArrayOf(60, 15_600, 3_600, 60, 1_200)),

    /** A habit that is done or not. */
    @SerialName("done")
    Done(1, intArrayOf(1, 1, 1, 1, 1), intArrayOf(1, 7, 7, 1, 5), intArrayOf(1, 28, 28, 1, 20)),
    ;

    /** The person says what to do and enters it. The others come from the app itself. */
    val entered: Boolean get() = counted || this == Done

    /** So many times, or so many seconds, of one exercise. */
    val counted: Boolean get() = this == Reps || this == Seconds

    /** Nobody is asked to train every single day. */
    fun needsRest(period: Period): Boolean = period == Period.Day && (this == Workouts || this == Minutes)

    fun goals(period: Period, minor: Boolean): GoalRange {
        val limits = when (period) {
            Period.Day -> day
            Period.Week -> week
            Period.Month -> month
        }
        return GoalRange(limits[0], if (minor) limits[2] else limits[1], limits[3], limits[4])
    }
}

@Serializable
enum class ChallengeMode {
    /** Everybody reaches the goal for themselves, every period. */
    @SerialName("each")
    Each,

    /** One goal for the whole group. */
    @SerialName("together")
    Together,

    /** A ranking of people or teams. Not possible with somebody under 18. */
    @SerialName("most")
    Most,
}

/** Whether somebody can take a break without asking. */
@Serializable
enum class BreakRule {
    @SerialName("free")
    Free,

    @SerialName("ask")
    Ask,

    @SerialName("none")
    None,
}

@Serializable
enum class ProofRule {
    @SerialName("none")
    None,

    @SerialName("photo")
    Photo,

    @SerialName("video")
    Video,

    @SerialName("any")
    Any,
}

@Serializable
enum class BreakReason {
    @SerialName("rest")
    Rest,

    @SerialName("holiday")
    Holiday,

    @SerialName("illness")
    Illness,

    @SerialName("injury")
    Injury,

    @SerialName("other")
    Other,
}

@Serializable
enum class BreakState {
    @SerialName("asked")
    Asked,

    @SerialName("yes")
    Yes,

    @SerialName("no")
    No,
}

/** [reason] and [note] are only there for the person and for whoever answers. */
@Serializable
data class ChallengeBreak(val id: Long, val from: LocalDate, val to: LocalDate, val state: BreakState, val reason: BreakReason? = null, val note: String? = null)

@Serializable
enum class ScoreState {
    @SerialName("counts")
    Counts,

    /** Others still have to confirm it. */
    @SerialName("waiting")
    Waiting,

    @SerialName("refused")
    Refused,

    /** A photo or video is missing. */
    @SerialName("proof")
    Proof,
}

@Serializable
data class Score(
    val day: LocalDate,
    val value: Int,
    @SerialName("by_hand") val byHand: Boolean = false,
    /** The part of [value] that was entered for this challenge. */
    val extra: Int = 0,
    val camera: Boolean = false,
    val state: ScoreState = ScoreState.Counts,
    /** What the person who looks said about it, or null. */
    val voted: Boolean? = null,
    val note: String? = null,
    val media: String? = null,
    val video: Boolean = false,
)

/** [id] and [name] are null for somebody under 18 who is not a friend. */
@Serializable
data class ChallengePerson(
    val id: String? = null,
    val name: String? = null,
    val joined: Boolean = false,
    val team: Int? = null,
    /** What counts in the current round, also when [scores] was not loaded. */
    val total: Int = 0,
    val breaks: List<ChallengeBreak> = emptyList(),
    val scores: List<Score> = emptyList(),
)

@Serializable
data class Challenge(
    val id: String,
    val mine: Boolean? = false,
    val by: String? = null,
    @SerialName("measure") private val kind: Measure,
    val what: String? = null,
    val title: String? = null,
    val mode: ChallengeMode,
    val target: Int? = null,
    val starts: LocalDate,
    val period: Period = Period.Week,
    val periods: Int,
    @SerialName("rest_days") val restDays: List<Int> = emptyList(),
    val misses: Int? = null,
    val breaks: BreakRule = BreakRule.Free,
    val proof: ProofRule = ProofRule.None,
    val confirmations: Int = 0,
    val teams: List<String>? = null,
    val repeats: Boolean = false,
    val stopped: LocalDate? = null,
    @SerialName("circle") val group: String? = null,
    /** How much the goal goes up. Nothing for a goal that stays the same. */
    val step: Int = 0,
    /** After how many days, weeks or months it goes up again. */
    @SerialName("step_every") val stepEvery: Int = 1,
    /** Where it stops going up, or null. */
    @SerialName("step_top") val stepTop: Int? = null,
    private val timed: Boolean = false,
    val joined: Boolean,
    /** What counts of everybody in the current round. */
    val total: Int = 0,
    /** How many days of others this person can confirm. */
    val waiting: Int = 0,
    val people: List<ChallengePerson> = emptyList(),
) {
    val measure: Measure get() = if (timed) Measure.Seconds else kind

    fun roundStart(round: Int): LocalDate = period.after(starts, round * periods)

    /** The round that a day belongs to. A challenge that does not repeat has one. */
    fun round(day: LocalDate): Int {
        if (!repeats || day <= starts) return 0
        var round = when (period) {
            Period.Day -> starts.daysUntil(day) / periods
            Period.Week -> starts.daysUntil(day) / 7 / periods
            Period.Month -> ((day.year - starts.year) * 12 + (day.month.ordinal - starts.month.ordinal)) / periods
        }
        while (roundStart(round) > day) round--
        return round
    }

    /** The last day, or null while rounds keep coming. */
    val ends: LocalDate? get() = if (repeats) stopped else Days.shift(roundStart(1), -1)

    fun rests(day: LocalDate): Boolean = period == Period.Day && day.dayOfWeek.isoDayNumber in restDays

    val growth: Growth? get() = if (step > 0) Growth(step, stepEvery, stepTop) else null

    /** Whether every day has a goal of its own. A week, a month and a goal of the whole group are spread over their days. */
    val daily: Boolean get() = mode == ChallengeMode.Each && period == Period.Day

    /** Done or not done, so the days in a row say more than "0 of 1". */
    val isHabit: Boolean get() = target == 1 && growth == null

    /** The goal of one day, week or month of a round, counted from 0. */
    fun goal(index: Int): Int? = target?.let { growth?.goal(it, index) ?: it }
}

/** A goal that goes up by [step] after every [every] days, weeks or months, until [top]. */
data class Growth(val step: Int, val every: Int = 1, val top: Int? = null) {
    fun goal(first: Int, index: Int): Int = (first + step * (index.coerceAtLeast(0) / every)).coerceAtMost(maxOf(first, top ?: Int.MAX_VALUE))
}

/** A new challenge while it is being put together. */
data class ChallengeDraft(
    val measure: Measure,
    val mode: ChallengeMode,
    val target: Int,
    val period: Period,
    val periods: Int,
    val starts: LocalDate,
    val people: Set<String> = emptySet(),
    val what: String = "",
    val title: String = "",
    val restDays: Set<Int> = emptySet(),
    val misses: Int? = null,
    val breaks: BreakRule = BreakRule.Free,
    val proof: ProofRule = ProofRule.None,
    val confirmations: Int = 0,
    val teams: List<String> = emptyList(),
    val repeats: Boolean = false,
    val group: String? = null,
    val growth: Growth? = null,
) {
    private val size get() = people.size + 1

    fun goals(minor: Boolean): GoalRange = measure.goals(period, minor).let {
        when {
            mode == ChallengeMode.Together -> GoalRange(it.least, it.most * periods * size, it.step, it.suggestion * periods * size)
            // Something that grows can start small.
            growth != null && mode == ChallengeMode.Each && measure == Measure.Reps -> GoalRange(1, it.most, 1, it.suggestion)
            else -> it
        }
    }

    /** A goal can only go up when everybody has one of their own, and when there is something between the lowest and the highest. */
    val canGrow: Boolean get() = mode == ChallengeMode.Each && periods > 1 && measure.goals(period, false).let { it.most > it.least }

    /** How much more there can be each time. */
    fun steps(minor: Boolean): GoalRange = measure.goals(period, minor).let {
        val one = if (measure.counted) 1 else it.step
        GoalRange(one, maxOf(one, it.most / 2 / one * one), one, if (measure == Measure.Seconds) 5 else one)
    }

    /** After how long the goal can go up again: what people often choose, and what is chosen now. */
    val rhythms: List<Int> get() = (if (period == Period.Day) listOf(1, 2, 7, 14, 30) else listOf(1, 2, 4)).filter { it < periods }.plus(growth?.every ?: 1).distinct().sorted()

    /** The goal of one day, week or month, counted from 0. */
    fun goal(index: Int): Int = growth?.goal(target, index) ?: target

    /** The goal of the last day, week or month. */
    val lastGoal: Int get() = goal(periods - 1)

    /** The goal follows everything else, until the person chooses one. */
    fun suggested(): ChallengeDraft = copy(target = goals(false).suggestion)

    /** The same with everything that this kind of challenge needs or cannot have. */
    fun tidy(minor: Boolean): ChallengeDraft {
        val rest = when {
            period != Period.Day -> emptySet()
            measure.needsRest(period) && restDays.isEmpty() -> setOf(7)
            else -> restDays
        }
        val goals = goals(minor)
        val mode = if (minor && mode == ChallengeMode.Most) ChallengeMode.Each else mode
        val first = target.coerceIn(goals.least, goals.most)
        return copy(
            growth = growth?.takeIf { canGrow }?.let { grown(it, first, goals.most, steps(minor)) },
            restDays = rest,
            mode = mode,
            proof = if (minor) ProofRule.None else proof,
            teams = if (mode == ChallengeMode.Most) teams else emptyList(),
            target = first,
            // A second round would start at the bottom again.
            repeats = repeats && (growth == null || !canGrow),
            misses = if (mode == ChallengeMode.Each) misses else null,
            starts = if (period == Period.Month && starts.day > 28) Days.shift(starts, 28 - starts.day) else starts,
        )
    }

    /** Never goes past the [most] that is sensible: when it would get there, it stays there. */
    private fun grown(wish: Growth, first: Int, most: Int, steps: GoalRange): Growth {
        val step = wish.step.coerceIn(steps.least, steps.most)
        val every = wish.every.coerceIn(1, maxOf(1, periods - 1))
        val end = Growth(step, every).goal(first, periods - 1)
        val top = wish.top?.coerceIn(first, most) ?: most
        return Growth(step, every, top.takeIf { it < end })
    }

    /** What is still missing: what to do, or the names of the teams. */
    val complete: Boolean get() = (!measure.entered || what.trim().length in 2..60) && title.trim().length !in 1..1 && (teams.isEmpty() || (teams.size in 2..4 && teams.all { it.isNotBlank() }))
}

/** Ready-made challenges that somebody can start as they are or change first. */
enum class ChallengePreset(internal val measure: Measure, internal val period: Period, internal val target: Int, internal val periods: Int, internal val repeats: Boolean = false, internal val mode: ChallengeMode = ChallengeMode.Each, internal val growth: Growth? = null) {
    PushUps(Measure.Reps, Period.Day, 100, 90),

    /** One on the first day, and one more every day of the year. */
    PushUpYear(Measure.Reps, Period.Day, 1, 365, growth = Growth(1)),

    /** Thirty seconds on the first day, and three minutes after a month. */
    Plank(Measure.Seconds, Period.Day, 30, 31, growth = Growth(5)),
    ThreeWorkouts(Measure.Workouts, Period.Week, 3, 1, repeats = true),
    DailySteps(Measure.Steps, Period.Day, 8_000, 30),
    Stretching(Measure.Done, Period.Day, 1, 30),
    MillionSteps(Measure.Steps, Period.Week, 1_000_000, 4, mode = ChallengeMode.Together),
    ;

    fun draft(starts: LocalDate, what: String = ""): ChallengeDraft = ChallengeDraft(measure, mode, target, period, periods, starts, what = what, repeats = repeats, growth = growth)
}
