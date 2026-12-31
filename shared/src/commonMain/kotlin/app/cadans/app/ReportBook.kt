package app.cadans.app

import app.cadans.model.Metric
import app.cadans.model.Milestone
import app.cadans.model.Nutrient
import app.cadans.model.Workout
import app.cadans.social.CardKind
import app.cadans.social.Challenge
import app.cadans.social.PostCard
import app.cadans.store.Days
import app.cadans.store.RecordStore
import app.cadans.text.T
import app.cadans.text.Texts
import app.cadans.training.PersonalRecord
import app.cadans.training.PlannedState
import app.cadans.training.Strength
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlin.math.roundToInt

enum class ReportPeriod(internal val months: Int) { Month(1), Quarter(3), Year(12), Everything(0) }

enum class ReportGroup { Training, Movement, Food, Health }

enum class ReportKind(val group: ReportGroup) {
    Workouts(ReportGroup.Training), TrainingTime(ReportGroup.Training), WorkingSets(ReportGroup.Training), LiftedWeight(ReportGroup.Training),
    ActivityTime(ReportGroup.Movement), Distance(ReportGroup.Movement), Steps(ReportGroup.Movement),
    LoggedDays(ReportGroup.Food), Energy(ReportGroup.Food), Protein(ReportGroup.Food),
    Sleep(ReportGroup.Health), RestingHeartRate(ReportGroup.Health), HeartRateVariability(ReportGroup.Health), Weight(ReportGroup.Health),
}

/** [before] is the same figure for the period before, or null when nothing was recorded then. */
data class ReportFigure(val kind: ReportKind, val value: Double, val before: Double?)

/** Estimated one-repetition maximum at the start and at the end of the period. */
data class StrengthChange(val name: String, val first: Double, val last: Double)

/** Training and activity minutes from [start] until the next bar. */
data class ReportBar(val start: LocalDate, val minutes: Double)

data class Report(
    val period: ReportPeriod,
    val from: LocalDate,
    val to: LocalDate,
    /** The days [ReportFigure.before] is about. Null when the report covers everything. */
    val comparedFrom: LocalDate?,
    val comparedTo: LocalDate?,
    val figures: List<ReportFigure>,
    val strength: List<StrengthChange>,
    val bars: List<ReportBar>,
    val barsAreWeeks: Boolean,
) {
    val empty: Boolean get() = figures.isEmpty()

    fun figures(group: ReportGroup): List<ReportFigure> = figures.filter { it.kind.group == group }
}

/** One day of a week that somebody looks back at. [met] of the [asked] challenges of that day were done. */
data class WeekDay(val day: LocalDate, val moved: Double, val trained: Boolean, val asleepMinutes: Int?, val logged: Boolean, val asked: Int, val met: Int)

/** How often a challenge was done in a week. */
data class WeekChallenge(val challenge: Challenge, val asked: Int, val met: Int)

/** What somebody can leave out when friends get to see their week. */
enum class WeekPart { Training, Challenges, Sleep, Food }

/** A week from Monday to Sunday. A week that still goes on is compared with the same days of the one before. */
data class Week(
    val from: LocalDate,
    val to: LocalDate,
    val running: Boolean,
    val days: List<WeekDay>,
    val figures: List<ReportFigure>,
    /** Trainings on the plan, and how many of those were done. */
    val planned: Int,
    val plannedDone: Int,
    val challenges: List<WeekChallenge>,
    val records: List<PersonalRecord>,
    val milestones: List<Milestone>,
    val sleepGoalMinutes: Int,
    val movedMinutes: Double,
    val movedBefore: Double,
) {
    val empty: Boolean get() = figures.isEmpty() && challenges.all { it.met == 0 }

    fun figure(kind: ReportKind): ReportFigure? = figures.firstOrNull { it.kind == kind }
    fun figures(group: ReportGroup): List<ReportFigure> = figures.filter { it.kind.group == group }

    /** The parts that hold something to show. */
    val parts: List<WeekPart> get() = WeekPart.entries.filter {
        when (it) {
            WeekPart.Training -> movedMinutes > 0
            WeekPart.Challenges -> challenges.isNotEmpty()
            WeekPart.Sleep -> figure(ReportKind.Sleep) != null
            WeekPart.Food -> figure(ReportKind.LoggedDays) != null
        }
    }

    /** What friends see of it. Only what is in [shown], and never what somebody weighs or how much they eat. */
    fun card(title: String, shown: Set<WeekPart>): PostCard {
        val training = WeekPart.Training in shown && movedMinutes > 0
        val some = WeekPart.Challenges in shown && challenges.isNotEmpty()
        return PostCard(
            CardKind.Workout, title,
            minutes = movedMinutes.roundToInt().takeIf { training },
            sets = figure(ReportKind.WorkingSets)?.value?.toInt()?.takeIf { training },
            volumeKg = figure(ReportKind.LiftedWeight)?.value?.takeIf { training },
            workouts = figure(ReportKind.Workouts)?.value?.toInt()?.takeIf { training },
            sleep = figure(ReportKind.Sleep)?.value?.roundToInt()?.takeIf { WeekPart.Sleep in shown },
            logged = figure(ReportKind.LoggedDays)?.value?.toInt()?.takeIf { WeekPart.Food in shown },
            met = challenges.sumOf { it.met }.takeIf { some },
            asked = challenges.sumOf { it.asked }.takeIf { some },
        )
    }
}

/** One day in the spreadsheet. Null means not recorded. */
internal data class ReportDay(val day: LocalDate, val values: List<Double?>)

/** Adds up what was recorded over a month, a quarter, a year or everything. */
class ReportBook internal constructor(
    private val store: RecordStore,
    private val training: TrainingBook,
    private val nutrition: NutritionBook,
    private val health: HealthBook,
    private val profiles: ProfileBook,
    private val milestones: MilestoneBook,
    private val challenges: (LocalDate) -> List<DayChallenge>,
    private val texts: () -> Texts,
) {
    private val now get() = store.now

    /** Knows when the card about the week on the first screen may go. */
    val card = WeekCard(store)

    /** [back] is the number of periods ago, with 0 for the current one. */
    @Throws(Exception::class)
    fun report(period: ReportPeriod, back: Int): Report {
        val today = now.today()
        val history = training.history()
        if (period == ReportPeriod.Everything) {
            val from = firstDay(history) ?: today
            return build(period, from, today, null, history)
        }
        val start = startOf(period, today).minus(back * period.months, DateTimeUnit.MONTH)
        val end = start.plus(period.months, DateTimeUnit.MONTH).minus(1, DateTimeUnit.DAY)
        val to = minOf(end, today)
        val before = start.minus(period.months, DateTimeUnit.MONTH)
        // A period that is still running is compared with the same number of days of the one before.
        val beforeEnd = if (to == end) start.minus(1, DateTimeUnit.DAY) else minOf(before.plus(start.daysUntil(to), DateTimeUnit.DAY), start.minus(1, DateTimeUnit.DAY))
        return build(period, start, to, before to beforeEnd, history)
    }

    /** [back] is the number of weeks ago, with 0 for this week. */
    @Throws(Exception::class)
    fun week(back: Int): Week {
        val today = now.today()
        val from = Days.shift(Days.startOfWeek(today), -7 * back)
        val sunday = Days.shift(from, 6)
        val to = minOf(sunday, today)
        val history = training.history()
        val before = Days.shift(from, -7) to Days.shift(to, -7)
        val compared = measure(before.first, before.second, history)
        val moved = movedMinutes(from, to)
        val trained = training.trainedDays(from, to)
        val nights = health.nights(from, to).associate { it.day to it.asleepMinutes }
        val logged = nutrition.trend(Nutrient.Energy, from, to).map { it.day }.toSet()
        val asked = generateSequence(from) { Days.shift(it, 1) }.takeWhile { it <= to }.associateWith(challenges)
        val planned = training.planned(from, to).filter { it.state != PlannedState.Skipped }
        return Week(
            from, sunday, to == today,
            (0..6).map { Days.shift(from, it) }.map { day ->
                WeekDay(day, moved[day] ?: 0.0, day in trained, nights[day], day in logged, asked[day].orEmpty().size, asked[day].orEmpty().count { it.moved })
            },
            measure(from, to, history).map { (kind, value) -> ReportFigure(kind, value, compared[kind]) },
            planned.size, planned.count { it.state == PlannedState.Done },
            asked.values.flatten().groupBy { it.challenge.id }.values.map { days -> WeekChallenge(days.first().challenge, days.size, days.count { it.moved }) },
            history.filter { now.dayOf(it.startedAtMs) in from..to }.flatMap(training::records)
                // One record for each exercise says enough: a heavier weight nearly always is a higher estimate too.
                .sortedBy { it.kind.ordinal }.distinctBy { it.exerciseId },
            milestones.all().filter { m -> m.reachedOn?.let { it in from..to } == true }.map { it.milestone },
            health.sleepGoalMinutes(), moved.values.sum(), movedMinutes(before.first, before.second).values.sum(),
        )
    }

    /** The week that [day] is in. */
    fun weekOf(day: LocalDate): Week = week(Days.startOfWeek(day).daysUntil(Days.startOfWeek(now.today())) / 7)

    /** What goes with a message to friends. Nothing outside [shown] leaves this phone. */
    fun weekCard(week: Week, shown: Set<WeekPart>): PostCard = texts().let { it.with(T.WeekCard, it.weekTitle(week)) }.let { week.card(it, shown) }

    /** On Sunday it is time to look back at this week, and on Monday at the one that just ended. Null on other days, when there is nothing to tell, or when somebody looked at it. */
    @Throws(Exception::class)
    fun weekToLookAt(): Int? = when (now.today().dayOfWeek) {
        DayOfWeek.SUNDAY -> 0
        DayOfWeek.MONDAY -> 1
        else -> null
    }?.takeIf { back -> card.wanted(Days.shift(Days.startOfWeek(now.today()), -7 * back)) && !week(back).empty }

    private fun startOf(period: ReportPeriod, day: LocalDate): LocalDate {
        val month = day.month.number
        return LocalDate(day.year, if (period == ReportPeriod.Year) 1 else (month - 1) / period.months * period.months + 1, 1)
    }

    private fun firstDay(history: List<Workout>): LocalDate? = listOfNotNull(
        history.lastOrNull()?.let { now.dayOf(it.startedAtMs) },
        health.firstDay(),
        nutrition.trend(Nutrient.Energy, EARLIEST, now.today()).firstOrNull()?.day,
    ).minOrNull()

    private fun build(period: ReportPeriod, from: LocalDate, to: LocalDate, compared: Pair<LocalDate, LocalDate>?, history: List<Workout>): Report {
        val before = compared?.let { measure(it.first, it.second, history) }.orEmpty()
        val figures = measure(from, to, history).map { (kind, value) -> ReportFigure(kind, value, before[kind]) }
        val weeks = period == ReportPeriod.Month || period == ReportPeriod.Quarter
        return Report(period, from, to, compared?.first, compared?.second, figures, strength(from, to, history), bars(from, to, weeks), weeks)
    }

    private fun measure(from: LocalDate, to: LocalDate, history: List<Workout>): Map<ReportKind, Double> {
        val workouts = history.filter { now.dayOf(it.startedAtMs) in from..to }
        val activities = health.activities(from, to)
        // Minors get no weight or energy figures anywhere in the app, so not here either.
        val adult = profiles.profile()?.ageBandOn(now.today())?.isMinor == false
        fun average(metric: Metric) = health.daily(metric, from, to).map { it.value }.ifEmpty { null }?.average()
        val energy = nutrition.trend(Nutrient.Energy, from, to)
        return buildMap {
            fun set(kind: ReportKind, value: Double?) {
                if (value != null && value > 0) put(kind, value)
            }
            set(ReportKind.Workouts, workouts.size.toDouble())
            set(ReportKind.TrainingTime, workouts.sumOf { it.minutes }.toDouble())
            set(ReportKind.WorkingSets, workouts.sumOf { it.workingSets }.toDouble())
            set(ReportKind.LiftedWeight, workouts.sumOf { it.volumeKg })
            set(ReportKind.ActivityTime, activities.sumOf { it.minutes }.toDouble())
            set(ReportKind.Distance, activities.sumOf { it.distanceM ?: 0.0 })
            set(ReportKind.Steps, average(Metric.Steps))
            set(ReportKind.LoggedDays, energy.size.toDouble())
            if (adult) set(ReportKind.Energy, energy.map { it.value }.ifEmpty { null }?.average())
            set(ReportKind.Protein, nutrition.trend(Nutrient.Protein, from, to).map { it.value }.ifEmpty { null }?.average())
            set(ReportKind.Sleep, health.nights(from, to).map { it.asleepMinutes }.ifEmpty { null }?.average())
            set(ReportKind.RestingHeartRate, average(Metric.RestingHeartRate))
            set(ReportKind.HeartRateVariability, average(Metric.HeartRateVariability))
            if (adult) set(ReportKind.Weight, health.daily(Metric.Weight, from, to).lastOrNull()?.value)
        }
    }

    /** The exercises that were done most often, with at least two sessions to compare. */
    private fun strength(from: LocalDate, to: LocalDate, history: List<Workout>): List<StrengthChange> = history
        .filter { now.dayOf(it.startedAtMs) in from..to }.asReversed()
        .flatMap { w -> w.exercises.mapNotNull { e -> Strength.bestEstimatedMax(e)?.let { e to it } } }
        .groupBy({ it.first.exerciseId }, { it.first.name to it.second }).values
        .filter { it.size >= 2 }.sortedByDescending { it.size }.take(5)
        .map { StrengthChange(it.last().first, it.first().second, it.last().second) }

    private fun bars(from: LocalDate, to: LocalDate, weeks: Boolean): List<ReportBar> {
        fun start(day: LocalDate) = if (weeks) Days.startOfWeek(day) else LocalDate(day.year, day.month, 1)
        val minutes = movedMinutes(from, to).entries.groupBy({ start(it.key) }, { it.value }).mapValues { it.value.sum() }
        val starts = generateSequence(start(from)) { if (weeks) it.plus(7, DateTimeUnit.DAY) else it.plus(1, DateTimeUnit.MONTH) }.takeWhile { it <= to }
        return starts.map { ReportBar(it, minutes[it] ?: 0.0) }.toList()
    }

    /** Workouts that a watch recorded as well are not counted twice. */
    internal fun movedMinutes(from: LocalDate, to: LocalDate): Map<LocalDate, Double> {
        val workouts = training.history().filter { now.dayOf(it.startedAtMs) in from..to }
        val activities = health.activities(from, to)
        val copies = copies(now, workouts, activities)
        return (workouts.map { now.dayOf(it.startedAtMs) to copies.lasted(it).toDouble() } + activities.filter { it !in copies }.map { it.day to it.minutes.toDouble() })
            .groupBy({ it.first }, { it.second }).mapValues { it.value.sum() }
    }

    internal fun days(from: LocalDate, to: LocalDate): List<ReportDay> {
        val moved = movedMinutes(from, to)
        val nights = health.nights(from, to).associate { it.day to it.asleepMinutes.toDouble() }
        val columns = listOf(moved) +
            SPREADSHEET_NUTRIENTS.map { n -> nutrition.trend(n, from, to).associate { it.day to it.value } } +
            nights + SPREADSHEET_METRICS.map { m -> health.daily(m, from, to).associate { it.day to it.value } }
        return columns.flatMap { it.keys }.distinct().sorted().map { day -> ReportDay(day, columns.map { it[day] }) }
    }

    /** One row for each day, in the notation that a spreadsheet in the user's language expects. */
    fun spreadsheet(report: Report): String = texts().spreadsheet(days(report.from, report.to))

    companion object {
        private val EARLIEST = LocalDate(1990, 1, 1)
        internal val SPREADSHEET_NUTRIENTS = listOf(Nutrient.Energy, Nutrient.Protein, Nutrient.Carbs, Nutrient.Fat, Nutrient.Fiber)
        internal val SPREADSHEET_METRICS = listOf(Metric.Weight, Metric.Steps, Metric.RestingHeartRate, Metric.HeartRateVariability)
    }
}
