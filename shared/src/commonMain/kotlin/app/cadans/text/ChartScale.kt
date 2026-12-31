package app.cadans.text

import app.cadans.model.Metric
import app.cadans.training.Aim
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.round

/**
 * What the numbers next to a chart count in. The lines stand only where the text next to them says all of it. A line at
 * 1 h 40 min for which there is only room for a "1" makes every bar look higher than it is.
 */
enum class ChartScale {
    Whole,
    Tenths,
    Seconds,

    /** Counts in hours as soon as there is more than one. */
    Minutes,
    Hours,
    ;

    /** Round steps that cover the data: 0, 50, 100 instead of 0, 37, 74. */
    fun ticks(low: Double, high: Double): List<Double> {
        // A single value stands in the middle, away from the days below it.
        if (high <= low) return if (low >= 1) listOf(low - 1, low, low + 1) else listOf(low, low + 1)
        val step = step((high - low) / 3, high)
        val first = floor(low / step + SLACK).toInt()
        val last = ceil(high / step - SLACK).toInt().coerceAtLeast(first + 1)
        return (first..last).map { it * step }
    }

    /** What stands next to a line, out of the full text of its value. Time keeps its unit, because that changes along the way. */
    fun label(value: Double, text: String): String = if (value != 0.0 && (this == Seconds || this == Minutes || this == Hours)) text else text.substringBefore(' ')

    private fun step(raw: Double, high: Double): Double = when (this) {
        Whole -> round(raw, 1.0)
        Tenths -> round(raw, 0.1)
        Seconds -> CLOCK.firstOrNull { it >= raw } ?: (600 * round(raw / 600, 1.0))
        Minutes -> if (high > 60) 60 * hours(raw / 60) else CLOCK.first { it >= raw }
        Hours -> hours(raw)
    }

    private fun hours(raw: Double): Double = if (raw <= 4) ceil(raw - SLACK).coerceAtLeast(1.0) else round(raw, 1.0)

    /** The first of 1, 2, 2.5, 5, 10, 20, 25 and so on that is large enough and holds [least] a whole number of times. */
    private fun round(raw: Double, least: Double): Double {
        val wanted = raw.coerceAtLeast(least)
        val power = 10.0.pow(floor(log10(wanted) + SLACK))
        return STEPS.map { it * power }.first { step -> step >= wanted - SLACK && (step / least).let { abs(it - round(it)) < SLACK } }
    }

    companion object {
        private const val SLACK = 1e-9
        private val STEPS = listOf(1.0, 2.0, 2.5, 5.0, 10.0)
        private val CLOCK = listOf(1.0, 2.0, 5.0, 10.0, 15.0, 20.0, 30.0, 60.0, 120.0, 180.0, 300.0, 600.0)

        fun of(metric: Metric): ChartScale = when (metric) {
            Metric.ActiveMinutes -> Minutes
            Metric.Steps, Metric.RestingHeartRate, Metric.HeartRateVariability, Metric.ActiveEnergy -> Whole
            else -> Tenths
        }

        fun of(aim: Aim): ChartScale = if (aim == Aim.Weight) Tenths else if (aim.seconds) Seconds else Whole
    }
}
