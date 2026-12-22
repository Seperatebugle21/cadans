package app.cadans.android.platform

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.Vo2MaxRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import app.cadans.app.HealthImport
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

    /** Reads only the kinds the user allowed. Health Connect gives apps at most the last 30 days by default. */
    suspend fun read(days: Long = 30): HealthImport {
        val allowed = granted()
        fun may(type: KClass<out Record>) = HealthPermission.getReadPermission(type) in allowed
        val to = Instant.ofEpochMilli(now.ms())
        val range = TimeRangeFilter.between(to.minus(Duration.ofDays(days)), to)

        suspend fun <T : Record> all(type: KClass<T>): List<T> {
            if (!may(type)) return emptyList()
            val result = mutableListOf<T>()
            var page: String? = null
            do {
                val response = client.readRecords(ReadRecordsRequest(type, range, pageToken = page))
                result += response.records
                page = response.pageToken
            } while (page != null)
            return result
        }

        val measurements = buildList {
            addAll(daily(days, may(StepsRecord::class), may(ActiveCaloriesBurnedRecord::class)))
            all(WeightRecord::class).forEach { add(measurement(it.metadata.id, Metric.Weight, it.weight.inKilograms, it.time)) }
            all(BodyFatRecord::class).forEach { add(measurement(it.metadata.id, Metric.BodyFat, it.percentage.value, it.time)) }
            all(RestingHeartRateRecord::class).forEach { add(measurement(it.metadata.id, Metric.RestingHeartRate, it.beatsPerMinute.toDouble(), it.time)) }
            all(HeartRateVariabilityRmssdRecord::class).forEach { add(measurement(it.metadata.id, Metric.HeartRateVariability, it.heartRateVariabilityMillis, it.time)) }
            all(Vo2MaxRecord::class).forEach { add(measurement(it.metadata.id, Metric.Vo2Max, it.vo2MillilitersPerMinuteKilogram, it.time)) }
        }
        val nights = all(SleepSessionRecord::class).map(::night)
        val activities = all(ExerciseSessionRecord::class).map { activity(it, may(DistanceRecord::class), may(ActiveCaloriesBurnedRecord::class)) }
        return HealthImport(measurements.filter { it.value > 0 }, nights, activities)
    }

    /** Day totals come from the aggregate call, which already removes steps counted by two devices. */
    private suspend fun daily(days: Long, steps: Boolean, energy: Boolean): List<Measurement> {
        val metrics = setOfNotNull(StepsRecord.COUNT_TOTAL.takeIf { steps }, ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL.takeIf { energy })
        if (metrics.isEmpty()) return emptyList()
        val end = LocalDateTime.now()
        val request = AggregateGroupByPeriodRequest(metrics, TimeRangeFilter.between(end.toLocalDate().minusDays(days - 1).atStartOfDay(), end), Period.ofDays(1))
        return client.aggregateGroupByPeriod(request).flatMap { group ->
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
        val permissions: Set<String> = setOf(
            StepsRecord::class, SleepSessionRecord::class, RestingHeartRateRecord::class, HeartRateVariabilityRmssdRecord::class,
            WeightRecord::class, BodyFatRecord::class, ExerciseSessionRecord::class, DistanceRecord::class,
            ActiveCaloriesBurnedRecord::class, Vo2MaxRecord::class,
        ).map { HealthPermission.getReadPermission(it) }.toSet()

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
