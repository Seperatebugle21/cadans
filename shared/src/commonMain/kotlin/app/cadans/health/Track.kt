package app.cadans.health

import app.cadans.model.Activity
import app.cadans.model.ActivityType
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class TrackPoint(val atMs: Long, val latitude: Double, val longitude: Double, val altitudeM: Double? = null)

data class Beat(val atMs: Long, val beats: Int)

/**
 * What a watch or a phone recorded during one activity. The app reads it from the health app of the phone when somebody
 * opens the activity. It is never stored, copied to another device or sent to anybody: a route tells where somebody lives.
 */
data class ActivityTrack(val route: List<TrackPoint> = emptyList(), val beats: List<Beat> = emptyList(), val steps: Int? = null, val ascentM: Double? = null) {
    val isEmpty: Boolean get() = route.isEmpty() && beats.isEmpty() && steps == null && ascentM == null
}

/** One kilometre, or five on a bicycle. The last one can be shorter. */
data class Lap(val number: Int, val metres: Double, val seconds: Int, val beats: Int?, val climbM: Int?, val whole: Boolean) {
    val metresPerSecond: Double get() = if (seconds > 0) metres / seconds else 0.0
}

/** A place along the way, for the drawings of speed and height. */
data class WayPoint(val metres: Double, val seconds: Int, val altitudeM: Double?, val metresPerSecond: Double?)

/** Time with the heart in one of five zones. [to] is null for the highest. */
data class ZoneTime(val number: Int, val from: Int, val to: Int?, val seconds: Int, val share: Double)

/** The names of the zones, from the lowest to the highest. */
enum class ZoneName { Rest, Easy, Steady, Hard, Top }

/** The same kind of activity in the year before. Null values were never recorded. */
data class ActivityUsual(val times: Int, val minutes: Int, val metres: Double?, val metresPerSecond: Double?)

data class ActivityReport(
    val activity: Activity,
    /** Thinned out, so that a phone draws it at once. */
    val route: List<TrackPoint>,
    val metres: Double?,
    /** Without the time that somebody stood still. Null without a route. */
    val movingSeconds: Int?,
    val metresPerSecond: Double?,
    val along: List<WayPoint>,
    val laps: List<Lap>,
    val ascentM: Int?,
    val averageBeats: Int?,
    val highestBeats: Int?,
    /** The average of every part of the activity, as many as fit in a drawing. */
    val beats: List<HeartPoint>,
    /** Empty when nobody knows the age, because the zones follow from it. */
    val zones: List<ZoneTime>,
    val steps: Int?,
    val usual: ActivityUsual?,
) {
    val hardShare: Double get() = zones.filter { it.number >= 4 }.sumOf { it.share }
    val easyShare: Double get() = zones.filter { it.number <= 2 }.sumOf { it.share }
}

object Tracks {
    private const val EARTH_M = 6_371_000.0
    private const val DRAWN = 400
    private const val PARTS = 60

    /** Standing still is moving less than this. */
    private const val STILL_M_S = 0.4

    /** A place that nobody could reach in time is a mistake of the satellites. */
    private fun fastest(type: ActivityType): Double = when (type) {
        ActivityType.Cycling, ActivityType.MountainBiking -> 30.0
        ActivityType.Running, ActivityType.TeamSport -> 12.5
        ActivityType.Walking, ActivityType.Hiking -> 5.0
        ActivityType.Other -> 70.0
        else -> 15.0
    }

    fun between(a: TrackPoint, b: TrackPoint): Double {
        fun rad(degrees: Double) = degrees * PI / 180
        val h = sin(rad(b.latitude - a.latitude) / 2).pow(2) + cos(rad(a.latitude)) * cos(rad(b.latitude)) * sin(rad(b.longitude - a.longitude) / 2).pow(2)
        return 2 * EARTH_M * asin(sqrt(h.coerceIn(0.0, 1.0)))
    }

    /** The highest heart rate that fits an age (Tanaka, 2001). A person can differ ten beats from it, so the zones are an estimate. */
    fun highestFor(age: Int): Int = (208 - 0.7 * age).roundToInt()

    private fun clean(route: List<TrackPoint>, type: ActivityType): List<TrackPoint> {
        val sound = mutableListOf<TrackPoint>()
        var refused = 0
        route.filter { it.latitude in -90.0..90.0 && it.longitude in -180.0..180.0 && (it.latitude != 0.0 || it.longitude != 0.0) }.sortedBy { it.atMs }.forEach { point ->
            val last = sound.lastOrNull()
            val seconds = last?.let { (point.atMs - it.atMs) / 1000.0 }
            if (seconds != null && seconds <= 0) return@forEach
            // After many strange places in a row, the one before them was the mistake.
            if (last != null && refused < 8 && between(last, point) > fastest(type) * seconds!! + 25) refused++ else {
                sound += point
                refused = 0
            }
        }
        return sound
    }

    /** Heights jump up and down by a few metres all the time. This takes the middle of some places before and after. */
    private fun heights(route: List<TrackPoint>): List<Double?> = route.indices.map { i ->
        val near = (maxOf(0, i - 7)..minOf(route.lastIndex, i + 7)).mapNotNull { route[it].altitudeM }
        if (near.size < 3) null else near.average()
    }

    /** Only what goes up at least three metres in one go counts, otherwise a flat road becomes a mountain. */
    private fun climb(heights: List<Double?>): Int? {
        val known = heights.filterNotNull()
        if (known.size < 2) return null
        var total = 0.0
        var low = known.first()
        var top = low
        known.forEach { height ->
            if (height > top) top = height
            if (top - height > 3 || height < low) {
                if (top - low >= 3) total += top - low
                low = height
                top = height
            }
        }
        if (top - low >= 3) total += top - low
        return total.roundToInt()
    }

    private class Step(val metres: Double, val seconds: Double, val atMs: Long, val height: Double?)

    /** [past] are activities of the year before, of any kind. [age] is null when nobody knows it. */
    fun report(activity: Activity, track: ActivityTrack?, past: List<Activity>, age: Int?): ActivityReport {
        val route = clean(track?.route.orEmpty(), activity.type)
        val heights = heights(route)
        var far = 0.0
        var moving = 0.0
        val steps = mutableListOf<Step>()
        if (route.size > 1) steps += Step(0.0, 0.0, route.first().atMs, heights.first())
        var still = 0.0
        for (i in 1..route.lastIndex) {
            val metres = between(route[i - 1], route[i])
            val seconds = (route[i].atMs - route[i - 1].atMs) / 1000.0
            if (metres / seconds >= STILL_M_S) {
                far += metres
                // A moment without moving belongs to moving. Waiting for a traffic light does not.
                moving += seconds + if (still <= 10) still else 0.0
                still = 0.0
            } else still += seconds
            steps += Step(far, moving, route[i].atMs, heights[i])
        }
        // A watch counts better than satellites, for instance under trees. The way itself keeps its shape.
        val known = activity.distanceM
        val factor = if (known != null && far > 0 && known / far in 0.75..1.33) known / far else 1.0
        val metres = known ?: far.takeIf { it >= 50 }
        val usable = route.size > 5 && far >= 100
        val seconds = if (usable) moving.roundToInt() else activity.minutes * 60
        val beats = track?.beats.orEmpty().filter { it.beats in 25..230 }.sortedBy { it.atMs }
        val steady = steps.map { Step(it.metres * factor, it.seconds, it.atMs, it.height) }
        return ActivityReport(
            activity, thin(route), metres, seconds.takeIf { usable }, metres?.takeIf { it >= 100 && seconds > 0 }?.let { it / seconds },
            along = if (usable) along(steady) else emptyList(), laps = if (usable) laps(steady, activity.type, beats) else emptyList(),
            ascentM = track?.ascentM?.roundToInt() ?: climb(heights),
            averageBeats = activity.averageHeartRate ?: beats.takeIf { it.isNotEmpty() }?.let { list -> list.map { it.beats }.average().roundToInt() },
            highestBeats = beats.maxOfOrNull { it.beats }, beats = drawn(beats), zones = zones(beats, age), steps = track?.steps?.takeIf { it > 0 },
            usual = usual(activity, past),
        )
    }

    private fun thin(route: List<TrackPoint>): List<TrackPoint> {
        if (route.size <= DRAWN) return route
        return List(DRAWN) { route[(it.toLong() * route.lastIndex / (DRAWN - 1)).toInt()] }
    }

    private fun drawn(beats: List<Beat>): List<HeartPoint> {
        if (beats.size < 3) return emptyList()
        val first = beats.first().atMs
        val part = ((beats.last().atMs - first) / PARTS + 1).coerceAtLeast(30_000)
        return beats.groupBy { (it.atMs - first) / part }.entries.sortedBy { it.key }.map { (i, some) -> HeartPoint(first + i * part, some.map { it.beats }.average().roundToInt()) }
    }

    private fun along(steps: List<Step>): List<WayPoint> {
        val whole = steps.last().metres
        var at = 0
        return List(PARTS + 1) { part ->
            val metres = whole * part / PARTS
            while (at < steps.lastIndex && steps[at].metres < metres) at++
            // The speed over a stretch around it, because from one place to the next it jumps too much.
            val from = steps.last { it.metres <= maxOf(0.0, metres - whole / PARTS) }
            val to = steps.first { it.metres >= minOf(whole, metres + whole / PARTS) }
            WayPoint(metres, steps[at].seconds.roundToInt(), steps[at].height, (to.metres - from.metres).takeIf { to.seconds > from.seconds }?.div(to.seconds - from.seconds))
        }
    }

    private fun laps(steps: List<Step>, type: ActivityType, beats: List<Beat>): List<Lap> {
        val whole = steps.last().metres
        val long = if (type in setOf(ActivityType.Cycling, ActivityType.MountainBiking) && whole >= 20_000) 5_000.0 else 1_000.0
        val laps = mutableListOf<Lap>()
        var from = 0
        while (from < steps.lastIndex) {
            val start = laps.size * long
            var to = steps.indexOfFirst { it.metres >= start + long }
            val full = to >= 0
            if (!full) to = steps.lastIndex
            val metres = minOf(whole - start, long)
            // Less than a hundred metres says nothing.
            if (metres < 100) break
            val seconds = (steps[to].seconds - steps[from].seconds) * metres / (steps[to].metres - steps[from].metres).coerceAtLeast(1.0)
            val during = beats.filter { it.atMs in steps[from].atMs..steps[to].atMs }
            laps += Lap(
                laps.size + 1, metres, seconds.roundToInt(), during.takeIf { it.isNotEmpty() }?.map { it.beats }?.average()?.roundToInt(),
                climb(steps.subList(from, to + 1).map { it.height }), full,
            )
            from = to
            if (!full) break
        }
        return laps
    }

    private fun zones(beats: List<Beat>, age: Int?): List<ZoneTime> {
        if (age == null || beats.size < 3) return emptyList()
        val top = highestFor(age)
        val from = listOf(0, 60, 70, 80, 90).map { it * top / 100 }
        val seconds = DoubleArray(5)
        beats.zipWithNext().forEach { (one, next) -> seconds[from.indexOfLast { one.beats >= it }] += minOf((next.atMs - one.atMs) / 1000.0, 90.0) }
        val all = seconds.sum()
        if (all < 120) return emptyList()
        return seconds.indices.map { ZoneTime(it + 1, from[it], from.getOrNull(it + 1), seconds[it].roundToInt(), seconds[it] / all) }
    }

    private fun usual(activity: Activity, past: List<Activity>): ActivityUsual? {
        val same = past.filter { it.type == activity.type && it.id != activity.id && it.startMs < activity.startMs }
        if (same.size < 3) return null
        val far = same.filter { (it.distanceM ?: 0.0) >= 100 }
        return ActivityUsual(
            same.size, same.map { it.minutes }.average().roundToInt(), far.takeIf { it.size >= 3 }?.map { it.distanceM!! }?.average(),
            far.takeIf { it.size >= 3 }?.let { list -> list.sumOf { it.distanceM!! } / (list.sumOf { it.minutes } * 60.0) },
        )
    }
}

/** Where a place is on a flat map of the world, from 0 to 1 in both directions, as every map on the internet draws it. */
object FlatMap {
    fun x(longitude: Double): Double = (longitude + 180) / 360

    fun y(latitude: Double): Double {
        val s = sin(latitude.coerceIn(-85.0511, 85.0511) * PI / 180)
        return 0.5 - ln((1 + s) / (1 - s)) / (4 * PI)
    }
}
