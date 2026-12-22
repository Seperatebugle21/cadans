package app.cadans.training

import app.cadans.model.Activity
import app.cadans.model.Workout
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/** Fatigue is the short-term (7 day) and fitness the long-term (28 day) weighted average of daily load. */
data class LoadState(val day: LocalDate, val today: Double, val fatigue: Double, val fitness: Double) {
    /** Above 1 means more than usual lately. Null until there is enough history to call anything usual. */
    val ratio: Double? get() = if (fitness >= MIN_FITNESS) fatigue / fitness else null

    companion object {
        const val MIN_FITNESS = 10.0
    }
}

object TrainingLoad {
    /** Session load (Foster): minutes times how hard it felt, 1 to 10. Unrated sessions count as moderate. */
    const val ASSUMED_EFFORT = 5

    fun of(workout: Workout): Double = workout.minutes.coerceAtMost(240).toDouble() * (workout.effort ?: ASSUMED_EFFORT)

    fun of(activity: Activity): Double = activity.minutes.coerceAtMost(720).toDouble() * (activity.effort ?: effortFromMet(activity.type.met))

    private fun effortFromMet(met: Double): Int = when {
        met < 3 -> 2
        met < 5 -> 3
        met < 7 -> 5
        else -> 6
    }

    fun series(daily: Map<LocalDate, Double>, until: LocalDate, days: Int): List<LoadState> {
        val first = daily.keys.minOrNull() ?: return emptyList()
        var fatigue = 0.0
        var fitness = 0.0
        val out = mutableListOf<LoadState>()
        var day = first
        while (day <= until) {
            val load = daily[day] ?: 0.0
            fatigue += (load - fatigue) * 2 / (7 + 1)
            fitness += (load - fitness) * 2 / (28 + 1)
            out += LoadState(day, load, fatigue, fitness)
            day = day.plus(1, DateTimeUnit.DAY)
        }
        val from = until.minus(days - 1, DateTimeUnit.DAY)
        return out.filter { it.day >= from }
    }
}
