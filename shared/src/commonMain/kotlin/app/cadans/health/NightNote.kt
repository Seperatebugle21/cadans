package app.cadans.health

import app.cadans.model.SleepNight
import kotlin.math.abs
import kotlin.math.roundToInt

/** How something went, from the best to the one that asks for attention. */
enum class Rating { Good, Fair, Poor }

enum class NightRemark {
    Enough, Almost, Short, Long,

    // What went well.
    DeepMore, HeartCalm, OneGo, RemMore,

    // What did not.
    Restless, HeartHigh, VariabilityLow, DeepLess, RemLess, LateToBed,

    // What helps.
    BedAt, Calm, EasyDay,
}

/** One thing to say. [a] and [b] are minutes, beats or a time in minutes since midnight, as [kind] asks. */
data class NightLine(val kind: NightRemark, val a: Double = 0.0, val b: Double = 0.0)

data class NightNote(val rating: Rating, val restless: Boolean, val lines: List<NightLine>)

/** A short judgement about one night. It compares with the goal and with the same person, never with other people. */
object NightJudge {
    /** Watches put a few loose minutes awake in every night. */
    private const val AWAKE = 40
    private const val LINES = 3

    /** [minuteOfDay] tells what time it was for this person. [past] are the nights of the weeks before. */
    fun judge(report: NightReport, past: List<SleepNight>, minuteOfDay: (Long) -> Int): NightNote {
        val night = report.night
        val asleep = night.asleepMinutes
        val short = report.goalMinutes - asleep
        val awake = report.parts.firstOrNull { it.phase == Phase.Awake }
        val restless = awake != null && awake.minutes >= AWAKE && awake.minutes >= (awake.usualMinutes ?: 0) * 1.25
        val signs = report.vitals.associateBy { it.vital }
        fun state(vital: Vital) = signs[vital]?.state
        fun part(phase: Phase) = report.parts.firstOrNull { it.phase == phase }?.takeIf { it.usualMinutes != null }
        fun more(phase: Phase) = part(phase)?.takeIf { it.minutes >= it.usualMinutes!! * 1.25 && it.minutes - it.usualMinutes >= 15 }
        fun less(phase: Phase) = part(phase)?.takeIf { it.minutes <= it.usualMinutes!! * 0.7 && it.usualMinutes - it.minutes >= 15 }
        val heart = listOf(Vital.HeartLow, Vital.HeartAverage)
        val high = heart.firstOrNull { state(it) == VitalState.Higher }
        val late = later(night, past, minuteOfDay)

        val length = when {
            short > 60 -> NightLine(NightRemark.Short, asleep.toDouble(), short.toDouble())
            short > 30 -> NightLine(NightRemark.Almost, asleep.toDouble(), report.goalMinutes.toDouble())
            short < -120 -> NightLine(NightRemark.Long, asleep.toDouble(), report.goalMinutes.toDouble())
            else -> NightLine(NightRemark.Enough, asleep.toDouble())
        }
        val bad = listOfNotNull(
            if (restless) NightLine(NightRemark.Restless, awake.minutes.toDouble()) else null,
            high?.let { NightLine(NightRemark.HeartHigh, signs.getValue(it).value) },
            if (state(Vital.Variability) == VitalState.Lower) NightLine(NightRemark.VariabilityLow, signs.getValue(Vital.Variability).value) else null,
            late?.takeIf { short > 60 }?.let { NightLine(NightRemark.LateToBed, it.toDouble()) },
            less(Phase.Deep)?.let { NightLine(NightRemark.DeepLess, it.minutes.toDouble(), it.usualMinutes!!.toDouble()) },
            less(Phase.Rem)?.let { NightLine(NightRemark.RemLess, it.minutes.toDouble(), it.usualMinutes!!.toDouble()) },
        )
        val good = listOfNotNull(
            more(Phase.Deep)?.let { NightLine(NightRemark.DeepMore, it.minutes.toDouble(), it.usualMinutes!!.toDouble()) },
            heart.firstOrNull { state(it) == VitalState.Lower }?.takeIf { high == null }?.let { NightLine(NightRemark.HeartCalm, signs.getValue(it).value) },
            if (report.timesAwake != null && report.timesAwake <= 1 && (awake?.minutes ?: 0) < 20) NightLine(NightRemark.OneGo) else null,
            more(Phase.Rem)?.let { NightLine(NightRemark.RemMore, it.minutes.toDouble(), it.usualMinutes!!.toDouble()) },
        )
        val rating = when {
            short > 120 || (short > 60 && restless) -> Rating.Poor
            short > 60 || restless || high != null -> Rating.Fair
            else -> Rating.Good
        }
        val tip = when {
            rating == Rating.Good -> null
            short > 60 -> bedtime(night, past, report.goalMinutes, minuteOfDay)?.let { NightLine(NightRemark.BedAt, it.toDouble()) }
            restless -> NightLine(NightRemark.Calm)
            else -> NightLine(NightRemark.EasyDay)
        }
        // First what stands out for this night. Something good is said as well when there is room.
        val middle = (if (rating == Rating.Good) good.take(1) + bad.take(1) else bad.take(1) + good.take(1)).take(LINES - 1 - (if (tip != null) 1 else 0))
        return NightNote(rating, restless, listOfNotNull(length) + middle + listOfNotNull(tip))
    }

    /** Minutes from [from] to [to] on a clock, from minus twelve hours to twelve hours. */
    private fun apart(from: Int, to: Int): Int = ((to - from + 720 + 1440) % 1440) - 720

    /** The middle of the times, which one strange night does not move. */
    private fun usual(times: List<Int>): Int? {
        if (times.size < Recovery.MIN_BASELINE) return null
        val first = times.first()
        val sorted = times.map { apart(first, it) }.sorted()
        return (first + sorted[sorted.size / 2] + 2880) % 1440
    }

    /** How much later than usual somebody fell asleep, when that is more than an hour. */
    private fun later(night: SleepNight, past: List<SleepNight>, minuteOfDay: (Long) -> Int): Int? =
        usual(past.map { minuteOfDay(it.startMs) })?.let { apart(it, minuteOfDay(night.startMs)) }?.takeIf { it > 60 }

    /** When to be in bed to reach the goal, with the time to fall asleep, on a quarter of an hour. */
    private fun bedtime(night: SleepNight, past: List<SleepNight>, goal: Int, minuteOfDay: (Long) -> Int): Int? {
        val up = usual(past.map { minuteOfDay(it.endMs) }) ?: minuteOfDay(night.endMs)
        val bed = ((up - goal - 20 + 2880) % 1440 / 15.0).roundToInt() * 15 % 1440
        // Somebody who sleeps by day gets no time to go to bed: the next sleep may be at another moment.
        return bed.takeIf { abs(apart(0, it)) <= 270 }
    }
}
