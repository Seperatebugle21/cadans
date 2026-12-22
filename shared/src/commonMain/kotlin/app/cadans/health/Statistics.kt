package app.cadans.health

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

object Statistics {
    fun mean(values: List<Double>): Double = values.sum() / values.size

    fun deviation(values: List<Double>): Double {
        if (values.size < 2) return 0.0
        val m = mean(values)
        return sqrt(values.sumOf { (it - m) * (it - m) } / (values.size - 1))
    }

    /** Least-squares slope per step of x, or null when x does not vary. */
    fun slope(points: List<Pair<Double, Double>>): Double? {
        if (points.size < 2) return null
        val mx = mean(points.map { it.first })
        val my = mean(points.map { it.second })
        val spread = points.sumOf { (it.first - mx).pow(2) }
        return if (spread == 0.0) null else points.sumOf { (it.first - mx) * (it.second - my) } / spread
    }

    private fun ranks(values: List<Double>): List<Double> {
        val order = values.indices.sortedBy { values[it] }
        val out = DoubleArray(values.size)
        var i = 0
        while (i < order.size) {
            var j = i
            while (j + 1 < order.size && values[order[j + 1]] == values[order[i]]) j++
            for (k in i..j) out[order[k]] = (i + j) / 2.0 + 1
            i = j + 1
        }
        return out.toList()
    }

    /** Spearman rank correlation: copes with outliers and with curved but steady relations. */
    fun spearman(pairs: List<Pair<Double, Double>>): Double? {
        if (pairs.size < 3) return null
        val a = ranks(pairs.map { it.first })
        val b = ranks(pairs.map { it.second })
        val ma = mean(a)
        val mb = mean(b)
        val va = a.sumOf { (it - ma).pow(2) }
        val vb = b.sumOf { (it - mb).pow(2) }
        if (va == 0.0 || vb == 0.0) return null
        return a.indices.sumOf { (a[it] - ma) * (b[it] - mb) } / sqrt(va * vb)
    }
}

enum class LinkStrength { Weak, Moderate, Strong }

data class Link(val rho: Double, val days: Int, val strength: LinkStrength) {
    val positive: Boolean get() = rho > 0
}

/** Looks for days that move together. The result is an association and says nothing about the cause. */
object Links {
    /** With fewer paired days, chance alone produces impressive numbers. */
    const val MIN_DAYS = 21

    /** Returns null when there is too little data or the link could well be chance. */
    fun between(cause: Map<LocalDate, Double>, effect: Map<LocalDate, Double>, lagDays: Int = 0): Link? {
        val pairs = cause.mapNotNull { (day, x) -> effect[day.plus(lagDays, DateTimeUnit.DAY)]?.let { x to it } }
        if (pairs.size < MIN_DAYS) return null
        val rho = Statistics.spearman(pairs) ?: return null
        // Several pairs are screened at once, so the bar is a 99 % interval (Fisher z) that excludes zero.
        val z = 0.5 * ln((1 + rho.coerceIn(-0.999, 0.999)) / (1 - rho.coerceIn(-0.999, 0.999)))
        if (abs(z) < 2.576 * 1.03 / sqrt(pairs.size - 3.0)) return null
        val strength = when {
            abs(rho) >= 0.6 -> LinkStrength.Strong
            abs(rho) >= 0.4 -> LinkStrength.Moderate
            else -> LinkStrength.Weak
        }
        return Link(rho, pairs.size, strength)
    }
}

/** How much bedtimes vary. Uses a 24 hour circle, so 23:50 and 00:10 are 20 minutes apart. */
internal fun circularDeviationMinutes(minutesOfDay: List<Int>): Double {
    if (minutesOfDay.size < 2) return 0.0
    val angles = minutesOfDay.map { it / 1440.0 * 2 * PI }
    val x = Statistics.mean(angles.map { cos(it) })
    val y = Statistics.mean(angles.map { sin(it) })
    val length = sqrt(x * x + y * y).coerceIn(1e-9, 1.0)
    return sqrt(-2 * ln(length)) / (2 * PI) * 1440
}
