package app.cadans.health

import app.cadans.model.CoachPermission
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlin.math.abs
import kotlin.math.roundToInt

/** What can go together. The first of the two comes first in time. */
enum class PatternKind(val needs: Set<CoachPermission>, internal val step: Double, internal val least: Double) {
    /** The effect is a percentage of what somebody usually does with the same exercises. */
    SleepAndTraining(setOf(CoachPermission.Sleep, CoachPermission.Training), 30.0, 1.0),

    /** The effect is the answer about energy in the check-in, from 1 to 5. */
    SleepAndEnergy(setOf(CoachPermission.Sleep, CoachPermission.Recovery), 30.0, 0.3),
    SleepAndFood(setOf(CoachPermission.Sleep, CoachPermission.Nutrition), 30.0, 50.0),
    FoodAndTraining(setOf(CoachPermission.Nutrition, CoachPermission.Training), 100.0, 1.0),

    /** A day with or without training, so there is nothing to round. */
    TrainingAndSleep(setOf(CoachPermission.Training, CoachPermission.Sleep), 0.0, 8.0),
}

/** [low] is the average after days with less than [cut], and [high] the average after the other days. */
data class Pattern(val kind: PatternKind, val link: Link, val cut: Double, val low: Double, val high: Double, val lowDays: Int, val highDays: Int)

/** [days] is how many days could be compared, also when that shows nothing or is not enough yet. */
data class Comparison(val kind: PatternKind, val days: Int, val pattern: Pattern?) {
    val enough: Boolean get() = days >= Links.MIN_DAYS
}

object Patterns {
    /** An average of fewer days than this says more about those days than about the person. */
    const val MIN_SIDE = 6

    fun compare(kind: PatternKind, cause: Map<LocalDate, Double>, effect: Map<LocalDate, Double>, lagDays: Int = 0): Comparison {
        val pairs = cause.mapNotNull { (day, x) -> effect[day.plus(lagDays, DateTimeUnit.DAY)]?.let { x to it } }
        // [Links] decides whether there is anything to tell. What follows only puts it into numbers that mean something.
        val link = Links.between(cause, effect, lagDays) ?: return Comparison(kind, pairs.size, null)
        val cut = cut(pairs.map { it.first }, kind.step) ?: return Comparison(kind, pairs.size, null)
        val (low, high) = pairs.partition { it.first < cut }
        val pattern = Pattern(kind, link, cut, Statistics.mean(low.map { it.second }), Statistics.mean(high.map { it.second }), low.size, high.size)
        val difference = pattern.high - pattern.low
        return Comparison(kind, pairs.size, pattern.takeIf { abs(difference) >= kind.least && (difference > 0) == link.positive })
    }

    /** A round number that sets about the lowest third apart, such as 6 h 30. Null when one side would be too small. */
    private fun cut(values: List<Double>, step: Double): Double? {
        if (step == 0.0) return 0.5.takeIf { c -> values.count { it < c }.let { it >= MIN_SIDE && values.size - it >= MIN_SIDE } }
        val third = values.sorted()[values.size / 3]
        val middle = (third / step).roundToInt()
        return (middle - 3..middle + 3).map { it * step }.filter { c -> values.count { it < c }.let { it >= MIN_SIDE && values.size - it >= MIN_SIDE } }.minByOrNull { abs(it - third) }
    }
}
