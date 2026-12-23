package app.cadans.model

import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

@Serializable
enum class Metric(val unit: String) {
    Weight("kg"), BodyFat("%"), Waist("cm"), Hip("cm"), Chest("cm"), Arm("cm"), Thigh("cm"),
    RestingHeartRate("bpm"), HeartRateVariability("ms"), Steps("count"), ActiveMinutes("min"),
    ActiveEnergy("kcal"), Vo2Max("ml/kg/min"),
}

@Serializable
enum class DataSource { Manual, HealthKit, HealthConnect, Import }

/** [externalId] is the id in the source platform. It makes a repeated import harmless. */
@Serializable
data class Measurement(
    val id: String,
    val metric: Metric,
    val value: Double,
    val day: LocalDate,
    val atMs: Long,
    val source: DataSource = DataSource.Manual,
    val externalId: String? = null,
)

@Serializable
data class SleepNight(
    val id: String,
    /** The day the person woke up. */
    val day: LocalDate,
    val startMs: Long,
    val endMs: Long,
    val asleepMinutes: Int,
    val deepMinutes: Int? = null,
    val remMinutes: Int? = null,
    val lightMinutes: Int? = null,
    val awakeMinutes: Int? = null,
    val source: DataSource = DataSource.Manual,
    val externalId: String? = null,
    /** The phases one after the other from [startMs], each a letter and its minutes: "L24D35R22". Null when the source does not tell. */
    val phases: String? = null,
    val vitals: NightVitals? = null,
)

/** What a watch measured during a night. Each part is only there when it was measured and may be read. */
@Serializable
data class NightVitals(
    /** The average of every ten minutes of the clock, from the one in which the night starts. 0 where nothing was measured. */
    val heart: List<Int> = emptyList(),
    val variability: Double? = null,
    val breathing: Double? = null,
    val oxygen: Double? = null,
    val oxygenLow: Double? = null,
    val temperature: Double? = null,
)

/** Every answer runs from 1 (worst) to 5 (best), so that soreness 5 means "not sore". */
@Serializable
data class CheckIn(
    val id: String,
    val day: LocalDate,
    val energy: Int? = null,
    val mood: Int? = null,
    val freshness: Int? = null,
    val calm: Int? = null,
    val note: String = "",
)

@Serializable
enum class ActivityType(val met: Double) {
    Running(9.0), Walking(3.5), Cycling(7.0), MountainBiking(8.5), Swimming(6.5), Calisthenics(5.0),
    TeamSport(7.0), Racket(6.5), Yoga(2.8), Mobility(2.5), Hiking(6.0), Rowing(7.0), Gym(5.0), Other(4.0),
}

@Serializable
data class Activity(
    val id: String,
    val type: ActivityType,
    val day: LocalDate,
    val startMs: Long,
    val minutes: Int,
    val distanceM: Double? = null,
    val energyKcal: Double? = null,
    /** True when [energyKcal] comes from a MET formula and not from a device. */
    val energyEstimated: Boolean = false,
    val averageHeartRate: Int? = null,
    val effort: Int? = null,
    val note: String = "",
    val source: DataSource = DataSource.Manual,
    val externalId: String? = null,
)
