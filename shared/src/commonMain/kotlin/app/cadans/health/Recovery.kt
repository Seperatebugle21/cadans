package app.cadans.health

import app.cadans.model.CheckIn
import app.cadans.model.Metric
import app.cadans.model.Measurement
import app.cadans.model.SleepNight
import app.cadans.training.LoadState
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlin.math.ln
import kotlin.math.roundToInt

enum class RecoveryFactor(val weight: Double, val measured: Boolean) {
    Sleep(0.30, true), HeartRateVariability(0.25, true), RestingHeartRate(0.15, true),
    TrainingLoad(0.15, false), CheckIn(0.15, false),
}

/** [score] runs 0 to 100, where 50 means "normal for you". [share] is the weight it really had today. */
data class RecoveryPart(val factor: RecoveryFactor, val score: Int, val share: Double, val value: Double, val usual: Double?)

enum class RecoveryBand { Low, Moderate, High }

enum class Confidence { Low, Medium, High }

data class RecoveryEstimate(val day: LocalDate, val score: Int, val band: RecoveryBand, val confidence: Confidence, val parts: List<RecoveryPart>)

/**
 * A recovery estimate that can be taken apart. Every input is compared with the user's own recent
 * normal, the weights are fixed and published, and missing inputs are left out instead of guessed.
 * It is a training aid, not a medical measurement.
 */
object Recovery {
    const val BASELINE_DAYS = 28
    const val MIN_BASELINE = 7

    /** Points per standard deviation: two deviations better or worse than usual give 90 or 10. */
    private const val POINTS_PER_DEVIATION = 20.0

    fun estimate(
        day: LocalDate,
        nights: List<SleepNight>,
        measurements: List<Measurement>,
        load: LoadState?,
        checkIn: CheckIn?,
        sleepGoalMinutes: Int = 480,
    ): RecoveryEstimate? {
        val parts = listOfNotNull(
            sleep(day, nights, sleepGoalMinutes),
            // HRV is skewed, so it is compared on a log scale, as is usual in the literature.
            against(day, measurements, Metric.HeartRateVariability, RecoveryFactor.HeartRateVariability, higherIsBetter = true, minSpread = 0.05) { ln(it) },
            against(day, measurements, Metric.RestingHeartRate, RecoveryFactor.RestingHeartRate, higherIsBetter = false, minSpread = 1.0) { it },
            load?.ratio?.let { ratio ->
                raw(RecoveryFactor.TrainingLoad, 50 + (1.0 - ratio) * 100, ratio, 1.0)
            },
            checkIn?.let(::felt),
        )
        // One source is not a combined estimate. Load alone also says nothing about today.
        if (parts.size < 2 || parts.none { it.factor != RecoveryFactor.TrainingLoad }) return null
        val total = parts.sumOf { it.factor.weight }
        val shared = parts.map { it.copy(share = it.factor.weight / total) }
        val score = shared.sumOf { it.score * it.share }.roundToInt()
        val confidence = when {
            total >= 0.8 -> Confidence.High
            total >= 0.5 -> Confidence.Medium
            else -> Confidence.Low
        }
        return RecoveryEstimate(day, score, band(score), confidence, shared)
    }

    fun band(score: Int): RecoveryBand = when {
        score < 35 -> RecoveryBand.Low
        score < 65 -> RecoveryBand.Moderate
        else -> RecoveryBand.High
    }

    private fun raw(factor: RecoveryFactor, score: Double, value: Double, usual: Double?): RecoveryPart =
        RecoveryPart(factor, score.coerceIn(0.0, 100.0).roundToInt(), 0.0, value, usual)

    private fun sleep(day: LocalDate, nights: List<SleepNight>, goal: Int): RecoveryPart? {
        val last = nights.filter { it.day == day }.maxByOrNull { it.asleepMinutes } ?: return null
        val share = last.asleepMinutes.toDouble() / goal
        // Reaching the goal gives 75; an hour short of eight gives about 56, five hours about 19.
        return raw(RecoveryFactor.Sleep, 75 - (1 - share) * 150, last.asleepMinutes.toDouble(), goal.toDouble())
    }

    private fun against(
        day: LocalDate,
        all: List<Measurement>,
        metric: Metric,
        factor: RecoveryFactor,
        higherIsBetter: Boolean,
        minSpread: Double,
        scale: (Double) -> Double,
    ): RecoveryPart? {
        val perDay = all.filter { it.metric == metric && it.value > 0 }.groupBy { it.day }.mapValues { (_, v) -> Statistics.mean(v.map { it.value }) }
        val today = perDay[day] ?: return null
        val from = day.minus(BASELINE_DAYS, DateTimeUnit.DAY)
        val past = perDay.filterKeys { it >= from && it < day }.values.toList()
        if (past.size < MIN_BASELINE) return null
        val usual = Statistics.mean(past.map(scale))
        val spread = Statistics.deviation(past.map(scale)).coerceAtLeast(minSpread)
        val deviations = (scale(today) - usual) / spread * if (higherIsBetter) 1 else -1
        return raw(factor, 50 + deviations * POINTS_PER_DEVIATION, today, Statistics.mean(past))
    }

    private fun felt(checkIn: CheckIn): RecoveryPart? {
        val answers = listOfNotNull(checkIn.energy, checkIn.mood, checkIn.freshness, checkIn.calm)
        if (answers.isEmpty()) return null
        val mean = answers.average()
        return raw(RecoveryFactor.CheckIn, (mean - 1) * 25, mean, 3.0)
    }
}

data class SleepSummary(val nights: Int, val averageMinutes: Int, val bedtimeSpreadMinutes: Int?)

object SleepMath {
    /** [bedtimes] are minutes after midnight in local time, one for each night. */
    fun summarize(nights: List<SleepNight>, bedtimes: List<Int>): SleepSummary? {
        if (nights.isEmpty()) return null
        return SleepSummary(
            nights = nights.size,
            averageMinutes = nights.map { it.asleepMinutes }.average().roundToInt(),
            bedtimeSpreadMinutes = if (bedtimes.size >= 5) circularDeviationMinutes(bedtimes).roundToInt() else null,
        )
    }
}
