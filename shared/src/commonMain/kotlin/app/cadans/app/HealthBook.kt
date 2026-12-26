package app.cadans.app

import app.cadans.health.ActivityJudge
import app.cadans.health.ActivityNote
import app.cadans.health.ActivityReport
import app.cadans.health.ActivityTrack
import app.cadans.health.NightJudge
import app.cadans.health.NightNote
import app.cadans.health.NightReport
import app.cadans.health.Nights
import app.cadans.health.Recovery
import app.cadans.health.RecoveryEstimate
import app.cadans.health.SignalReading
import app.cadans.health.SleepMath
import app.cadans.health.SleepSummary
import app.cadans.health.Statistics
import app.cadans.health.Tracks
import app.cadans.model.Activity
import app.cadans.model.ActivityType
import app.cadans.model.AgeBand
import app.cadans.model.CheckIn
import app.cadans.model.DataSource
import app.cadans.model.Measurement
import app.cadans.model.Metric
import app.cadans.model.NightVitals
import app.cadans.model.SleepNight
import app.cadans.store.Days
import app.cadans.store.RecordStore
import app.cadans.store.Shelves
import app.cadans.training.LoadState
import app.cadans.training.TrainingLoad
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil

/** Data read from HealthKit or Health Connect. Every item needs the id it has in that source. [signals] are kept with the night they belong to. */
data class HealthImport(val measurements: List<Measurement>, val nights: List<SleepNight>, val activities: List<Activity>, val signals: List<SignalReading> = emptyList())

class HealthBook internal constructor(private val store: RecordStore, private val shelves: Shelves, private val profiles: ProfileBook) {
    private val now get() = store.now

    // Measurements

    fun add(metric: Metric, value: Double, day: LocalDate): Measurement {
        require(value.isFinite() && value > 0) { "A measurement has to be above zero" }
        val at = if (day == now.today()) now.ms() else now.startOf(day) + NOON_MS
        val measurement = Measurement(store.newId(), metric, value, day, at)
        store.save(shelves.measurements, measurement)
        if (metric == Metric.Weight) profiles.recalculate()
        return measurement
    }

    /** Wide limits that only stop typing mistakes, such as 750 instead of 75.0. */
    fun sensible(metric: Metric): ClosedFloatingPointRange<Double> = when (metric) {
        Metric.Weight -> 20.0..400.0
        Metric.BodyFat -> 2.0..75.0
        Metric.Waist, Metric.Hip, Metric.Chest -> 30.0..250.0
        Metric.Arm, Metric.Thigh -> 10.0..150.0
        Metric.RestingHeartRate -> 25.0..160.0
        Metric.HeartRateVariability -> 1.0..400.0
        Metric.Steps -> 1.0..150_000.0
        Metric.ActiveMinutes -> 1.0..1440.0
        Metric.ActiveEnergy -> 1.0..15_000.0
        Metric.Vo2Max -> 10.0..100.0
    }

    fun delete(measurementId: String) = store.delete(shelves.measurements, measurementId)

    @Throws(Exception::class)
    fun latest(metric: Metric): Measurement? =
        store.newest(shelves.measurements, "metric", metric.name).reduceOrNull { a, b -> if (b.atMs >= a.atMs) b else a }

    /** The newest value of every metric that has one. */
    @Throws(Exception::class)
    fun latest(): List<Measurement> = Metric.entries.mapNotNull(::latest)

    @Throws(Exception::class)
    fun entries(metric: Metric, from: LocalDate, to: LocalDate): List<Measurement> =
        store.between(shelves.measurements, from, to, "metric", metric.name).sortedBy { it.atMs }

    /** The first day with a measurement, a night or an activity. */
    internal fun firstDay(): LocalDate? = listOfNotNull(store.firstDay(shelves.measurements), store.firstDay(shelves.nights), store.firstDay(shelves.activities)).minOrNull()

    /** One value a day: a total for steps and energy, an average for everything else. */
    @Throws(Exception::class)
    fun daily(metric: Metric, from: LocalDate, to: LocalDate): List<DayValue> =
        entries(metric, from, to).groupBy { it.day }.entries.sortedBy { it.key }.map { (day, items) ->
            DayValue(day, if (metric in TOTALS) total(items) else items.map { it.value }.average())
        }

    /** A phone and a watch both count the same steps, so the highest single source is used, not the sum. */
    private fun total(items: List<Measurement>): Double = items.groupBy { it.source }.values.maxOf { s -> s.sumOf { it.value } }

    /** Kilograms a week over the last four weeks, or null with too few or too close measurements. */
    @Throws(Exception::class)
    fun weightChangePerWeek(): Double? {
        val today = now.today()
        val points = daily(Metric.Weight, Days.shift(today, -28), today)
        if (points.size < 4 || points.first().day.daysUntil(points.last().day) < 10) return null
        return Statistics.slope(points.map { points.first().day.daysUntil(it.day).toDouble() to it.value })?.times(7)
    }

    // Sleep

    @Throws(Exception::class)
    fun nights(from: LocalDate, to: LocalDate): List<SleepNight> = store.between(shelves.nights, from, to).groupBy { it.day }.values.map(::best).sortedBy { it.day }

    /** A typed night wins over an imported one, and otherwise the longest recording counts. */
    private fun best(same: List<SleepNight>): SleepNight = same.maxWith(compareBy({ it.source == DataSource.Manual }, { it.asleepMinutes }))

    @Throws(Exception::class)
    fun night(day: LocalDate): SleepNight? = nights(day, day).firstOrNull()

    /** Everything about the night that ended on [day], next to the four weeks before it. */
    @Throws(Exception::class)
    fun nightReport(day: LocalDate): NightReport? =
        night(day)?.let { Nights.report(it, nights(Days.shift(day, -Nights.BASELINE_DAYS), Days.shift(day, -1)), sleepGoalMinutes()) }

    /** What there is to say about [report] in a few lines. */
    fun nightNote(report: NightReport): NightNote {
        val day = report.night.day
        return NightJudge.judge(report, nights(Days.shift(day, -Nights.BASELINE_DAYS), Days.shift(day, -1)), now::minuteOfDay)
    }

    fun addNight(day: LocalDate, startMs: Long, endMs: Long): SleepNight {
        val minutes = ((endMs - startMs) / 60_000).toInt()
        require(minutes in 30..18 * 60) { "Unlikely length of sleep" }
        val night = SleepNight("manual:$day", day, startMs, endMs, minutes)
        store.save(shelves.nights, night)
        return night
    }

    /** Only what somebody typed. What a watch measured stays in the health app of the phone. */
    fun deleteNight(night: SleepNight) {
        if (night.source == DataSource.Manual) store.delete(shelves.nights, night.id)
    }

    @Throws(Exception::class)
    fun sleepGoalMinutes(): Int = when (profiles.profile()?.ageBandOn(now.today())) {
        AgeBand.Child, AgeBand.YoungTeen, AgeBand.Teen -> 540
        else -> 480
    }

    /** Whether everything from before the last weeks was read once. Belongs to this phone, like the permission to read. */
    var historyRead: Boolean
        get() = store.setting(HISTORY) != null
        set(value) = store.putSetting(HISTORY, if (value) "1" else null)

    @Throws(Exception::class)
    fun sleepSummary(days: Int = 7): SleepSummary? {
        val nights = nights(Days.shift(now.today(), -(days - 1)), now.today())
        return SleepMath.summarize(nights, nights.map { now.minuteOfDay(it.startMs) })
    }

    // Check-in

    @Throws(Exception::class)
    fun checkIn(day: LocalDate): CheckIn? = store.between(shelves.checkIns, day, day).firstOrNull()

    fun saveCheckIn(day: LocalDate, energy: Int?, mood: Int?, freshness: Int?, calm: Int?, note: String) {
        require(listOfNotNull(energy, mood, freshness, calm).all { it in 1..5 }) { "Answers run from 1 to 5" }
        store.save(shelves.checkIns, CheckIn("day:$day", day, energy, mood, freshness, calm, note.trim()))
    }

    // Activities

    @Throws(Exception::class)
    fun activities(from: LocalDate, to: LocalDate): List<Activity> = store.between(shelves.activities, from, to).sortedByDescending { it.startMs }

    fun addActivity(type: ActivityType, day: LocalDate, startMs: Long, minutes: Int, distanceM: Double?, effort: Int?, note: String): Activity {
        require(minutes in 1..24 * 60) { "Unlikely duration" }
        val activity = Activity(
            store.newId(), type, day, startMs, minutes, distanceM,
            energyKcal = profiles.energyOf(type, minutes), energyEstimated = true, effort = effort, note = note.trim(),
        )
        store.save(shelves.activities, activity)
        return activity
    }

    @Throws(Exception::class)
    fun activity(id: String): Activity? = store.get(shelves.activities, id)

    /** Everything about one activity. [track] is what the health app of the phone recorded, or null when there is nothing. */
    @Throws(Exception::class)
    fun activityReport(activity: Activity, track: ActivityTrack?): ActivityReport =
        Tracks.report(activity, track, before(activity), profiles.profile()?.ageOn(activity.day))

    fun activityNote(report: ActivityReport): ActivityNote {
        val activity = report.activity
        val minor = profiles.profile()?.ageBandOn(now.today())?.isMinor ?: true
        return ActivityJudge.judge(report, before(activity), if (minor) null else movedMinutes(activity.day))
    }

    private fun before(activity: Activity): List<Activity> = activities(Days.shift(activity.day, -365), activity.day).filter { it.startMs < activity.startMs }

    /** All movement in the seven days until [day]: activities, and the trainings of this app that are not in there already. */
    private fun movedMinutes(day: LocalDate): Int {
        val from = Days.shift(day, -6)
        val activities = activities(from, day)
        val own = store.between(shelves.workouts, from, day).filter { w -> !w.isActive && activities.none { overlaps(w.startedAtMs, w.endedAtMs, it) } }
        return activities.sumOf { it.minutes } + own.sumOf { it.minutes }
    }

    fun deleteActivity(id: String) = store.delete(shelves.activities, id)

    // Load and recovery

    @Throws(Exception::class)
    fun load(until: LocalDate, days: Int): List<LoadState> {
        val from = Days.shift(until, -179 - days)
        val daily = mutableMapOf<LocalDate, Double>()
        val own = store.between(shelves.workouts, from, until).filter { !it.isActive }
        own.forEach { w -> now.dayOf(w.startedAtMs).let { daily[it] = (daily[it] ?: 0.0) + TrainingLoad.of(w) } }
        // A strength session logged here is often also in the health platform. Skip the copy.
        store.between(shelves.activities, from, until).filter { a -> a.source == DataSource.Manual || own.none { overlaps(it.startedAtMs, it.endedAtMs, a) } }.forEach { a ->
            daily[a.day] = (daily[a.day] ?: 0.0) + TrainingLoad.of(a)
        }
        return TrainingLoad.series(daily, until, days)
    }

    internal fun overlaps(start: Long, end: Long?, a: Activity): Boolean = a.startMs < (end ?: start) && start < a.startMs + a.minutes * 60_000L

    @Throws(Exception::class)
    fun recovery(day: LocalDate): RecoveryEstimate? = recoveries(day, 1).firstOrNull()

    /** The last [days] days until [until], without the days that say too little. Reads everything once, which matters with a year of data. */
    @Throws(Exception::class)
    fun recoveries(until: LocalDate, days: Int): List<RecoveryEstimate> {
        val from = Days.shift(until, 1 - days)
        val nights = nights(from, until).associateBy { it.day }
        val measurements = store.between(shelves.measurements, Days.shift(from, -Recovery.BASELINE_DAYS), until)
        val loads = load(Days.shift(until, -1), days).associateBy { it.day }
        val checkIns = store.between(shelves.checkIns, from, until).associateBy { it.day }
        val goal = sleepGoalMinutes()
        return List(days) { Days.shift(from, it) }.mapNotNull { day ->
            Recovery.estimate(day, listOfNotNull(nights[day]), measurements, loads[Days.shift(day, -1)], checkIns[day], goal)
        }
    }

    // Import

    /**
     * Stores imported data under an id made from the source id, so importing twice changes
     * nothing. Returns how many items were new or different.
     */
    fun import(data: HealthImport): Int {
        val known = store.trash().map { it.collection to it.id }.toSet()
        fun <T : Any> fresh(shelf: app.cadans.store.Shelf<T>, items: List<T>, id: (T) -> String): List<T> {
            // Years of data come in at once the first time. Looking up each of them alone would take too long.
            val have = if (items.size > 200) store.all(shelf).associateBy(id) else null
            return items.filter { (if (have != null) have[id(it)] else store.get(shelf, id(it))) != it && (shelf.name to id(it)) !in known }
        }

        val measurements = fresh(shelves.measurements, data.measurements.map { it.copy(id = importId(it.source, it.externalId)) }) { it.id }
        val nights = fresh(shelves.nights, data.nights.map { whole(it.copy(id = importId(it.source, it.externalId)), data.signals) }) { it.id }
        val activities = fresh(shelves.activities, data.activities.map { it.copy(id = importId(it.source, it.externalId)) }) { it.id }
        store.saveAll(shelves.measurements, measurements)
        store.saveAll(shelves.nights, nights)
        store.saveAll(shelves.activities, activities)
        if (measurements.any { it.metric == Metric.Weight }) profiles.recalculate()
        return measurements.size + nights.size + activities.size
    }

    /** Adds what was measured that night. What an earlier import knew stays, because later on the source gives less or may no longer be read. */
    private fun whole(night: SleepNight, signals: List<SignalReading>): SleepNight {
        val old = store.get(shelves.nights, night.id)
        val new = Nights.vitals(night.startMs, night.endMs, signals)
        val before = old?.vitals
        val vitals = if (new == null || before == null) new ?: before else NightVitals(
            new.heart.ifEmpty { if (old.startMs == night.startMs) before.heart else emptyList() }, new.variability ?: before.variability, new.breathing ?: before.breathing,
            new.oxygen ?: before.oxygen, new.oxygenLow ?: before.oxygenLow, new.temperature ?: before.temperature,
        )
        return night.copy(phases = night.phases ?: old?.phases?.takeIf { old.startMs == night.startMs }, vitals = vitals)
    }

    private fun importId(source: DataSource, externalId: String?): String = "$source:${requireNotNull(externalId) { "Imported data needs its source id" }}"

    private companion object {
        const val NOON_MS = 12 * 3_600_000L
        const val HISTORY = "health_history"
        val TOTALS = setOf(Metric.Steps, Metric.ActiveMinutes, Metric.ActiveEnergy)
    }
}
