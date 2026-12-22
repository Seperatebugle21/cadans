package app.cadans.app

import app.cadans.model.Metric
import app.cadans.model.Nutrient
import app.cadans.model.Workout
import app.cadans.store.Days
import app.cadans.store.RecordStore
import app.cadans.text.Texts
import app.cadans.training.Strength
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.plus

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

/** One day in the spreadsheet. Null means not recorded. */
internal data class ReportDay(val day: LocalDate, val values: List<Double?>)

/** Adds up what was recorded over a month, a quarter, a year or everything. */
class ReportBook internal constructor(
    private val store: RecordStore,
    private val training: TrainingBook,
    private val nutrition: NutritionBook,
    private val health: HealthBook,
    private val profiles: ProfileBook,
    private val texts: () -> Texts,
) {
    private val now get() = store.now

    /** [back] is the number of periods ago, with 0 for the current one. */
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

    private fun startOf(period: ReportPeriod, day: LocalDate): LocalDate {
        val month = day.month.number
        return LocalDate(day.year, if (period == ReportPeriod.Year) 1 else (month - 1) / period.months * period.months + 1, 1)
    }

    private fun firstDay(history: List<Workout>): LocalDate? = listOfNotNull(
        history.lastOrNull()?.let { now.dayOf(it.startedAtMs) },
        health.activities(EARLIEST, now.today()).lastOrNull()?.day,
        health.nights(EARLIEST, now.today()).firstOrNull()?.day,
        nutrition.trend(Nutrient.Energy, EARLIEST, now.today()).firstOrNull()?.day,
        Metric.entries.mapNotNull { health.entries(it, EARLIEST, now.today()).firstOrNull()?.day }.minOrNull(),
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
    private fun movedMinutes(from: LocalDate, to: LocalDate): Map<LocalDate, Double> {
        val workouts = training.history().filter { now.dayOf(it.startedAtMs) in from..to }
        val activities = health.activities(from, to).filter { a -> workouts.none { health.overlaps(it.startedAtMs, it.endedAtMs, a) } }
        return (workouts.map { now.dayOf(it.startedAtMs) to it.minutes.toDouble() } + activities.map { it.day to it.minutes.toDouble() })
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
