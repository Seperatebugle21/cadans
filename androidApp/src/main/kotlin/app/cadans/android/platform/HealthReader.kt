package app.cadans.android.platform

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseRoute
import androidx.health.connect.client.records.ExerciseRouteResult
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RespiratoryRateRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SkinTemperatureRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.Vo2MaxRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.request.AggregateGroupByDurationRequest
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import app.cadans.app.AppCore
import app.cadans.app.HealthImport
import app.cadans.health.ActivityTrack
import app.cadans.health.Beat
import app.cadans.health.Nights
import app.cadans.health.Phase
import app.cadans.health.PhaseSpan
import app.cadans.health.Signal
import app.cadans.health.SignalReading
import app.cadans.health.TrackPoint
import app.cadans.model.Activity
import app.cadans.model.ActivityType
import app.cadans.model.DataSource
import app.cadans.model.Measurement
import app.cadans.model.Metric
import app.cadans.model.SleepNight
import app.cadans.store.Now
import app.cadans.store.SystemNow
import kotlinx.datetime.LocalDate
import kotlinx.datetime.toKotlinLocalDate
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.Period
import kotlin.reflect.KClass

/** Reads from Health Connect. The app never writes to it. */
class HealthReader(private val context: Context, private val now: Now = SystemNow) {
    enum class Status { Ready, NeedsUpdate, Unavailable }

    val status: Status
        get() = when (HealthConnectClient.getSdkStatus(context)) {
            HealthConnectClient.SDK_AVAILABLE -> Status.Ready
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> Status.NeedsUpdate
            else -> Status.Unavailable
        }

    private val client by lazy { HealthConnectClient.getOrCreate(context) }

    suspend fun granted(): Set<String> = if (status == Status.Ready) client.permissionController.getGrantedPermissions() else emptySet()

    private fun knows(feature: Int) = status == Status.Ready && client.features.getFeatureStatus(feature) == HealthConnectFeatures.FEATURE_STATUS_AVAILABLE

    /** What to ask for. Older versions of Health Connect do not know the last two, and never give more than 30 days. */
    fun wanted(): Set<String> = permissions + listOfNotNull(
        HealthPermission.getReadPermission(SkinTemperatureRecord::class).takeIf { knows(HealthConnectFeatures.FEATURE_SKIN_TEMPERATURE) },
        HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY.takeIf { knows(HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_HISTORY) },
        HealthPermission.PERMISSION_READ_HEALTH_DATA_IN_BACKGROUND.takeIf { knows(HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_IN_BACKGROUND) },
    )

    /** Whether something about the night was not allowed yet. */
    suspend fun couldReadNight(): Boolean = ((wanted() intersect nightly) - granted()).isNotEmpty()

    /** Whether the phone could give older data, but the user has not allowed that yet. */
    suspend fun couldReadMore(): Boolean = (wanted() - granted()).contains(HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY)

    /** Whether the app may also read while it is closed. Null when this phone does not know that. */
    suspend fun readsWhenClosed(): Boolean? =
        if (knows(HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_IN_BACKGROUND)) HealthPermission.PERMISSION_READ_HEALTH_DATA_IN_BACKGROUND in granted() else null

    /** Everything there is the first time, and after that the last month. */
    suspend fun update(core: AppCore): Int {
        val history = HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY in granted()
        val count = core.health.import(read(if (history && !core.health.historyRead) HISTORY_DAYS else RECENT_DAYS))
        if (history) core.health.historyRead = true
        DevicePreferences(context).healthReadAt = now.ms()
        return count
    }

    /** Reads only the kinds the user allowed. */
    suspend fun read(days: Long): HealthImport {
        val allowed = granted()
        fun may(type: KClass<out Record>) = HealthPermission.getReadPermission(type) in allowed
        val to = Instant.ofEpochMilli(now.ms())
        val range = TimeRangeFilter.between(to.minus(Duration.ofDays(days)), to)
        val recent = TimeRangeFilter.between(to.minus(Duration.ofDays(minOf(days, RECENT_DAYS))), to)

        suspend fun <T : Record> all(type: KClass<T>, during: TimeRangeFilter = range): List<T> {
            if (!may(type)) return emptyList()
            val result = mutableListOf<T>()
            var page: String? = null
            do {
                val response = client.readRecords(ReadRecordsRequest(type, during, pageToken = page))
                result += response.records
                page = response.pageToken
            } while (page != null)
            return result
        }

        val variability = all(HeartRateVariabilityRmssdRecord::class)
        val measurements = buildList {
            addAll(daily(days, may(StepsRecord::class), may(ActiveCaloriesBurnedRecord::class)))
            all(WeightRecord::class).forEach { add(measurement(it.metadata.id, Metric.Weight, it.weight.inKilograms, it.time)) }
            all(BodyFatRecord::class).forEach { add(measurement(it.metadata.id, Metric.BodyFat, it.percentage.value, it.time)) }
            all(RestingHeartRateRecord::class).forEach { add(measurement(it.metadata.id, Metric.RestingHeartRate, it.beatsPerMinute.toDouble(), it.time)) }
            addAll(variability(variability, to))
            all(Vo2MaxRecord::class).forEach { add(measurement(it.metadata.id, Metric.Vo2Max, it.vo2MillilitersPerMinuteKilogram, it.time)) }
        }
        val nights = all(SleepSessionRecord::class).map(::night)
        // Distance and energy take a question for every activity, and Health Connect only answers so many in a row.
        val activities = all(ExerciseSessionRecord::class).sortedByDescending { it.startTime }
            .mapIndexed { i, it -> activity(it, i < DETAILED && may(DistanceRecord::class), i < DETAILED && may(ActiveCaloriesBurnedRecord::class)) }
        val signals = buildList {
            // A watch measures the heart all the time, so this comes as the average of every ten minutes of the clock.
            if (may(HeartRateRecord::class)) addAll(heart(to, minOf(days, RECENT_DAYS)))
            variability.forEach { add(signal(Signal.Variability, it.time, it.heartRateVariabilityMillis)) }
            all(RespiratoryRateRecord::class, recent).forEach { add(signal(Signal.Breathing, it.time, it.rate)) }
            all(OxygenSaturationRecord::class, recent).forEach { add(signal(Signal.Oxygen, it.time, it.percentage.value)) }
            if (knows(HealthConnectFeatures.FEATURE_SKIN_TEMPERATURE)) all(SkinTemperatureRecord::class, recent).forEach { record ->
                // Without the usual temperature there are only differences, and those say nothing alone.
                val usual = record.baseline?.inCelsius ?: return@forEach
                record.deltas.forEach { add(signal(Signal.Temperature, it.time, usual + it.delta.inCelsius)) }
            }
        }
        return HealthImport(measurements.filter { it.value > 0 }, nights, activities, signals)
    }

    /** What Health Connect has about one activity. With [asks] there is a way too, for which it wants to ask the person first. */
    class Found(val track: ActivityTrack, val asks: Boolean)

    /** The way, the heart and the steps of one activity. Read when somebody opens it, and kept nowhere. Null when it does not come from here. */
    suspend fun track(activity: Activity): Found? {
        val id = activity.externalId
        if (activity.source != DataSource.HealthConnect || id == null) return null
        val allowed = granted()
        fun may(type: KClass<out Record>) = HealthPermission.getReadPermission(type) in allowed
        if (!may(ExerciseSessionRecord::class)) return null
        val session = client.readRecord(ExerciseSessionRecord::class, id).record
        val during = TimeRangeFilter.between(session.startTime, session.endTime)
        val beats = mutableListOf<Beat>()
        if (may(HeartRateRecord::class)) {
            val slot = maxOf(Duration.ofSeconds(15), Duration.between(session.startTime, session.endTime).dividedBy(400))
            client.aggregateGroupByDuration(AggregateGroupByDurationRequest(setOf(HeartRateRecord.BPM_AVG), during, slot))
                .mapNotNullTo(beats) { part -> part.result[HeartRateRecord.BPM_AVG]?.let { Beat(part.startTime.toEpochMilli(), it.toInt()) } }
        }
        val walks = activity.type in setOf(ActivityType.Running, ActivityType.Walking, ActivityType.Hiking)
        val steps = if (walks && may(StepsRecord::class)) client.aggregate(AggregateRequest(setOf(StepsRecord.COUNT_TOTAL), during))[StepsRecord.COUNT_TOTAL]?.toInt() else null
        val way = session.exerciseRouteResult
        return Found(ActivityTrack((way as? ExerciseRouteResult.Data)?.exerciseRoute?.let(::points).orEmpty(), beats, steps), way is ExerciseRouteResult.ConsentRequired)
    }

    /** Watches measure this many times a night. What is older than three months becomes one average a day. */
    private fun variability(records: List<HeartRateVariabilityRmssdRecord>, to: Instant): List<Measurement> {
        val (old, recent) = records.partition { it.time < to.minus(Duration.ofDays(90)) }
        return recent.map { measurement(it.metadata.id, Metric.HeartRateVariability, it.heartRateVariabilityMillis, it.time) } +
            old.groupBy { now.dayOf(it.time.toEpochMilli()) }.map { (day, values) -> total(day, Metric.HeartRateVariability, values.map { it.heartRateVariabilityMillis }.average()) }
    }

    /** Day totals come from the aggregate call, which already removes steps counted by two devices. It gets a year at a time. */
    private suspend fun daily(days: Long, steps: Boolean, energy: Boolean): List<Measurement> {
        val metrics = setOfNotNull(StepsRecord.COUNT_TOTAL.takeIf { steps }, ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL.takeIf { energy })
        if (metrics.isEmpty()) return emptyList()
        val end = LocalDateTime.now()
        val first = end.toLocalDate().minusDays(days - 1).atStartOfDay()
        val years = generateSequence(first) { it.plusDays(365) }.takeWhile { it < end }.map { it to minOf(it.plusDays(365), end) }.toList()
        return years.flatMap { (from, to) -> client.aggregateGroupByPeriod(AggregateGroupByPeriodRequest(metrics, TimeRangeFilter.between(from, to), Period.ofDays(1))) }.flatMap { group ->
            val day = group.startTime.toLocalDate().toKotlinLocalDate()
            listOfNotNull(
                group.result[StepsRecord.COUNT_TOTAL]?.let { total(day, Metric.Steps, it.toDouble()) },
                group.result[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]?.let { total(day, Metric.ActiveEnergy, it.inKilocalories) },
            )
        }
    }

    private fun total(day: LocalDate, metric: Metric, value: Double) =
        Measurement("", metric, value, day, now.startOf(day), DataSource.HealthConnect, "$metric-$day")

    private fun measurement(id: String, metric: Metric, value: Double, time: Instant): Measurement {
        val at = time.toEpochMilli()
        return Measurement("", metric, value, now.dayOf(at), at, DataSource.HealthConnect, id)
    }

    private suspend fun heart(to: Instant, days: Long): List<SignalReading> {
        val slot = Duration.ofMinutes(10)
        val from = Instant.ofEpochMilli((to.toEpochMilli() / slot.toMillis() - days * 24 * 6) * slot.toMillis())
        return client.aggregateGroupByDuration(AggregateGroupByDurationRequest(setOf(HeartRateRecord.BPM_AVG), TimeRangeFilter.between(from, to), slot))
            .mapNotNull { part -> part.result[HeartRateRecord.BPM_AVG]?.let { signal(Signal.Heart, part.startTime, it.toDouble()) } }
    }

    private fun signal(signal: Signal, time: Instant, value: Double) = SignalReading(signal, time.toEpochMilli(), value)

    private fun night(session: SleepSessionRecord): SleepNight {
        fun minutes(vararg types: Int): Int? = session.stages.filter { it.stage in types }
            .takeIf { it.isNotEmpty() }?.sumOf { Duration.between(it.startTime, it.endTime).toMinutes() }?.toInt()
        val deep = minutes(SleepSessionRecord.STAGE_TYPE_DEEP)
        val rem = minutes(SleepSessionRecord.STAGE_TYPE_REM)
        val light = minutes(SleepSessionRecord.STAGE_TYPE_LIGHT)
        val awake = minutes(SleepSessionRecord.STAGE_TYPE_AWAKE, SleepSessionRecord.STAGE_TYPE_AWAKE_IN_BED, SleepSessionRecord.STAGE_TYPE_OUT_OF_BED)
        val inBed = Duration.between(session.startTime, session.endTime).toMinutes().toInt()
        return SleepNight(
            id = "", day = now.dayOf(session.endTime.toEpochMilli()),
            startMs = session.startTime.toEpochMilli(), endMs = session.endTime.toEpochMilli(),
            asleepMinutes = (inBed - (awake ?: 0)).coerceAtLeast(0),
            deepMinutes = deep, remMinutes = rem, lightMinutes = light, awakeMinutes = awake,
            source = DataSource.HealthConnect, externalId = session.metadata.id,
            phases = Nights.write(session.stages.mapNotNull { stage -> phase(stage.stage)?.let { PhaseSpan(it, stage.startTime.toEpochMilli(), stage.endTime.toEpochMilli()) } }, session.startTime.toEpochMilli()),
        )
    }

    private suspend fun activity(session: ExerciseSessionRecord, distance: Boolean, energy: Boolean): Activity {
        val metrics = setOfNotNull(DistanceRecord.DISTANCE_TOTAL.takeIf { distance }, ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL.takeIf { energy })
        val totals = if (metrics.isEmpty()) null else client.aggregate(AggregateRequest(metrics, TimeRangeFilter.between(session.startTime, session.endTime)))
        val start = session.startTime.toEpochMilli()
        return Activity(
            id = "", type = type(session.exerciseType), day = now.dayOf(start), startMs = start,
            minutes = Duration.between(session.startTime, session.endTime).toMinutes().toInt().coerceAtLeast(1),
            distanceM = totals?.get(DistanceRecord.DISTANCE_TOTAL)?.inMeters?.takeIf { it > 0 },
            energyKcal = totals?.get(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL)?.inKilocalories?.takeIf { it > 0 },
            source = DataSource.HealthConnect, externalId = session.metadata.id,
        )
    }

    companion object {
        const val RECENT_DAYS = 30L
        private const val HISTORY_DAYS = 3650L
        private const val DETAILED = 200

        val permissions: Set<String> = setOf(
            StepsRecord::class, SleepSessionRecord::class, RestingHeartRateRecord::class, HeartRateVariabilityRmssdRecord::class,
            WeightRecord::class, BodyFatRecord::class, ExerciseSessionRecord::class, DistanceRecord::class,
            ActiveCaloriesBurnedRecord::class, Vo2MaxRecord::class, HeartRateRecord::class, RespiratoryRateRecord::class, OxygenSaturationRecord::class,
        ).map { HealthPermission.getReadPermission(it) }.toSet()

        /** A place that can be wrong by more than sixty metres only makes the line jump. */
        fun points(route: ExerciseRoute): List<TrackPoint> = route.route.filter { (it.horizontalAccuracy?.inMeters ?: 0.0) < 60 }
            .map { TrackPoint(it.time.toEpochMilli(), it.latitude, it.longitude, it.altitude?.inMeters) }

        /** What the page about a night shows. */
        private val nightly = setOf(
            SleepSessionRecord::class, HeartRateRecord::class, HeartRateVariabilityRmssdRecord::class, RespiratoryRateRecord::class, OxygenSaturationRecord::class, SkinTemperatureRecord::class,
        ).map { HealthPermission.getReadPermission(it) }.toSet()

        internal fun phase(stage: Int): Phase? = when (stage) {
            SleepSessionRecord.STAGE_TYPE_DEEP -> Phase.Deep
            SleepSessionRecord.STAGE_TYPE_REM -> Phase.Rem
            SleepSessionRecord.STAGE_TYPE_LIGHT -> Phase.Light
            SleepSessionRecord.STAGE_TYPE_AWAKE, SleepSessionRecord.STAGE_TYPE_AWAKE_IN_BED, SleepSessionRecord.STAGE_TYPE_OUT_OF_BED -> Phase.Awake
            else -> null
        }

        fun type(code: Int): ActivityType = when (code) {
            ExerciseSessionRecord.EXERCISE_TYPE_RUNNING, ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL -> ActivityType.Running
            ExerciseSessionRecord.EXERCISE_TYPE_WALKING -> ActivityType.Walking
            ExerciseSessionRecord.EXERCISE_TYPE_BIKING, ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY -> ActivityType.Cycling
            ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL, ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_OPEN_WATER -> ActivityType.Swimming
            ExerciseSessionRecord.EXERCISE_TYPE_CALISTHENICS, ExerciseSessionRecord.EXERCISE_TYPE_GYMNASTICS -> ActivityType.Calisthenics
            ExerciseSessionRecord.EXERCISE_TYPE_SOCCER, ExerciseSessionRecord.EXERCISE_TYPE_BASKETBALL, ExerciseSessionRecord.EXERCISE_TYPE_VOLLEYBALL,
            ExerciseSessionRecord.EXERCISE_TYPE_HANDBALL, ExerciseSessionRecord.EXERCISE_TYPE_RUGBY, ExerciseSessionRecord.EXERCISE_TYPE_ICE_HOCKEY,
            ExerciseSessionRecord.EXERCISE_TYPE_ROLLER_HOCKEY, ExerciseSessionRecord.EXERCISE_TYPE_WATER_POLO,
            -> ActivityType.TeamSport
            ExerciseSessionRecord.EXERCISE_TYPE_TENNIS, ExerciseSessionRecord.EXERCISE_TYPE_BADMINTON, ExerciseSessionRecord.EXERCISE_TYPE_SQUASH,
            ExerciseSessionRecord.EXERCISE_TYPE_TABLE_TENNIS, ExerciseSessionRecord.EXERCISE_TYPE_RACQUETBALL,
            -> ActivityType.Racket
            ExerciseSessionRecord.EXERCISE_TYPE_YOGA -> ActivityType.Yoga
            ExerciseSessionRecord.EXERCISE_TYPE_PILATES, ExerciseSessionRecord.EXERCISE_TYPE_STRETCHING -> ActivityType.Mobility
            ExerciseSessionRecord.EXERCISE_TYPE_HIKING -> ActivityType.Hiking
            ExerciseSessionRecord.EXERCISE_TYPE_ROWING, ExerciseSessionRecord.EXERCISE_TYPE_ROWING_MACHINE -> ActivityType.Rowing
            ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING, ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING -> ActivityType.Gym
            else -> ActivityType.Other
        }
    }
}
