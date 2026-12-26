package app.cadans.health

import app.cadans.model.Activity
import app.cadans.model.ActivityType
import kotlin.math.roundToInt

enum class ActivityRemark {
    // What went well.
    Longest, LongestTime, Fastest, Quicker, Farther, StrongFinish, EvenPace, EasyBase, Climbed, WeekDone, First, Back, GoodTime, Moved,

    // What can be better.
    FastStart, Faded, TooHard, BigStep, Tired, LittleLonger,
}

/** One thing to say. What [a] and [b] are depends on [kind]. */
data class ActivityLine(val kind: ActivityRemark, val a: Double = 0.0, val b: Double = 0.0)

data class ActivityNote(val rating: Rating, val strong: Boolean, val good: List<ActivityLine>, val better: List<ActivityLine>)

/** What a trainer would say after one look at an activity. It compares with the same person, never with other people. */
object ActivityJudge {
    /** The minutes a week that the World Health Organization advises to adults. */
    const val HEALTHY_WEEK = 150
    private val ENDURANCE = setOf(ActivityType.Running, ActivityType.Walking, ActivityType.Cycling, ActivityType.MountainBiking, ActivityType.Hiking, ActivityType.Swimming, ActivityType.Rowing)
    private const val DAY_MS = 86_400_000L

    /** [past] are the activities of the year before, of any kind. [weekMinutes] is all movement in the seven days until this one, or null for who is under 18. */
    fun judge(report: ActivityReport, past: List<Activity>, weekMinutes: Int?): ActivityNote {
        val activity = report.activity
        val same = past.filter { it.type == activity.type && it.id != activity.id && it.startMs < activity.startMs }
        val endurance = activity.type in ENDURANCE
        val metres = report.metres
        val speed = metres?.takeIf { it >= 500 && activity.minutes > 0 }?.let { it / (activity.minutes * 60.0) }
        val full = report.laps.filter { it.whole }

        val good = mutableListOf<ActivityLine>()
        fun well(kind: ActivityRemark, a: Double = 0.0, b: Double = 0.0) { good += ActivityLine(kind, a, b) }
        val before = same.maxByOrNull { it.startMs }
        val away = before?.let { ((activity.startMs - it.startMs) / DAY_MS).toInt() }
        if (before == null && past.any { it.startMs < activity.startMs }) well(ActivityRemark.First)
        val farthest = same.mapNotNull { it.distanceM }.maxOrNull()
        if (same.size >= 3 && metres != null && farthest != null && metres > farthest * 1.01) well(ActivityRemark.Longest, metres, farthest)
        else if (same.size >= 3 && metres == null && activity.minutes > same.maxOf { it.minutes } + 2) well(ActivityRemark.LongestTime, activity.minutes.toDouble())
        // Only what was at least about as far can be compared. Half as far is always quicker.
        val alike = same.mapNotNull { before -> before.distanceM?.takeIf { it > 500 && it >= (metres ?: 0.0) * 0.8 }?.let { it / (before.minutes * 60.0) } }
        val usualSpeed = report.usual?.metresPerSecond
        if (speed != null && alike.size >= 3 && speed > alike.max() * 1.005) well(ActivityRemark.Fastest, speed)
        else if (speed != null && usualSpeed != null && speed >= usualSpeed * 1.03) well(ActivityRemark.Quicker, speed, usualSpeed)
        val half = halves(full)
        val steady = full.size >= 3 && full.map { it.metresPerSecond }.let { Statistics.deviation(it) / Statistics.mean(it) } < 0.045
        if (half != null && half >= 1.02) well(ActivityRemark.StrongFinish, (half - 1) * 100) else if (steady) well(ActivityRemark.EvenPace)
        if (endurance && activity.minutes >= 25 && report.easyShare >= 0.7) well(ActivityRemark.EasyBase, report.easyShare * 100)
        val climb = report.ascentM
        if (climb != null && metres != null && climb >= 80 && climb / (metres / 1000) >= 12) well(ActivityRemark.Climbed, climb.toDouble())
        if (away != null && away > 21) well(ActivityRemark.Back, away.toDouble())
        if (report.usual?.metres != null && metres != null && metres >= report.usual.metres * 1.1 && good.none { it.kind == ActivityRemark.Longest }) well(ActivityRemark.Farther, metres, report.usual.metres)
        if (weekMinutes != null && weekMinutes >= HEALTHY_WEEK) well(ActivityRemark.WeekDone, weekMinutes.toDouble())
        if (activity.minutes >= 30) well(ActivityRemark.GoodTime, activity.minutes.toDouble())
        // There is always something: somebody went and did it.
        if (good.isEmpty()) well(ActivityRemark.Moved, activity.minutes.toDouble())

        val better = mutableListOf<ActivityLine>()
        fun could(kind: ActivityRemark, a: Double = 0.0, b: Double = 0.0) { better += ActivityLine(kind, a, b) }
        val first = full.firstOrNull()
        val rest = full.drop(1)
        if (first != null && rest.size >= 2 && half != null && half <= 0.97) {
            val pace = rest.sumOf { it.metres } / rest.sumOf { it.seconds }
            if (first.metresPerSecond >= pace * 1.05) could(ActivityRemark.FastStart, first.metresPerSecond, pace) else if (half <= 0.93) could(ActivityRemark.Faded, (1 - half) * 100)
        }
        val month = same.filter { activity.startMs - it.startMs <= 30 * DAY_MS }.mapNotNull { it.distanceM }
        if (metres != null && month.size >= 3 && metres > month.max() * 1.3 && metres >= 3_000) could(ActivityRemark.BigStep, (metres / month.max() - 1) * 100)
        if (endurance && activity.minutes >= 20 && report.hardShare >= 0.5) could(ActivityRemark.TooHard, report.hardShare * 100)
        val beats = report.averageBeats
        val usualBeats = same.mapNotNull { it.averageHeartRate }.takeIf { it.size >= 3 }?.average()
        if (speed != null && usualSpeed != null && speed <= usualSpeed * 0.94 && beats != null && usualBeats != null && beats >= usualBeats + 4) could(ActivityRemark.Tired, beats.toDouble(), usualBeats.roundToInt().toDouble())
        if (better.isEmpty() && endurance && activity.minutes < 20) could(ActivityRemark.LittleLonger, activity.minutes.toDouble())

        val weighty = better.any { it.kind != ActivityRemark.LittleLonger }
        val proud = good.count { it.kind in PROUD }
        return ActivityNote(if (weighty && proud == 0) Rating.Fair else Rating.Good, strong = proud > 0 && !weighty, good.take(2), better.take(if (proud > 0) 1 else 2))
    }

    private val PROUD = setOf(ActivityRemark.Longest, ActivityRemark.LongestTime, ActivityRemark.Fastest, ActivityRemark.StrongFinish, ActivityRemark.Quicker)

    /** The speed of the second half against that of the first. Hills go against this, so a way with much climbing says nothing. */
    private fun halves(full: List<Lap>): Double? {
        if (full.size < 4 || full.sumOf { it.climbM ?: 0 } > full.sumOf { it.metres } / 1000 * 15) return null
        fun speed(some: List<Lap>) = some.sumOf { it.metres } / some.sumOf { it.seconds }
        return speed(full.takeLast(full.size / 2)) / speed(full.take(full.size / 2))
    }
}
