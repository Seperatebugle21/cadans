package app.cadans.training

import app.cadans.model.Muscle
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil

/** A training that goes to another day of the same week. */
data class PlanMove(val training: PlannedTraining, val to: LocalDate)

/**
 * What can still be done about a training that somebody missed. Nothing changes until they agree.
 *
 * [day] is null when no day that is left gives enough rest. [moves] are the trainings that make room, [days] are the
 * days to choose from, and with [tight] the same muscles work two days in a row.
 */
data class CatchUp(val missed: PlannedTraining, val day: LocalDate?, val moves: List<PlanMove>, val days: List<LocalDate>, val tight: Boolean)

/**
 * Finds a day for a missed training between the others of that week.
 *
 * It weighs three things: muscles get a day of rest, as few trainings as possible move, and it happens soon. So a day
 * that is free comes first, and only when that gives too little rest do the others make room. [days] are those that are
 * left, and [price] says what makes one of them less fit.
 */
internal class Rearranger(private val days: List<LocalDate>, private val price: (LocalDate) -> Double) {
    /** A [free] training may go to a later day. The others stay, such as what is done already. */
    data class Slot(val training: PlannedTraining, val muscles: Set<Muscle>, val free: Boolean)

    data class Fit(val day: LocalDate, val moves: List<PlanMove>, val tight: Boolean)

    private class Place(val slot: Slot, val day: LocalDate)

    /** The best way, or null when every way takes too much rest. With [on] somebody chose the day already. */
    fun fit(missed: Slot, others: List<Slot>, on: LocalDate? = null): Fit? {
        val loose = others.filter { it.free }.takeIf { it.size <= MOST }.orEmpty()
        val placed = others.filter { it !in loose }.map { Place(it, it.training.day) }.toMutableList()
        var best = emptyList<Place>()
        var least = Double.MAX_VALUE

        fun next(at: Int, spent: Double) {
            if (spent >= least) return
            val slot = loose.getOrNull(at)
            if (slot == null) {
                val total = spent + strain(placed)
                if (total < least) {
                    least = total
                    best = placed.toList()
                }
                return
            }
            val own = slot.training.day
            // One routine does not come twice on a day.
            for (day in (listOf(own) + days.filter { it > own }).filter { day -> placed.none { it.day == day && it.slot.training.routine.id == slot.training.routine.id } }) {
                placed += Place(slot, day)
                next(at + 1, spent + if (day == own) 0.0 else MOVED + own.daysUntil(day) * DELAY + price(day))
                placed.removeAt(placed.lastIndex)
            }
        }
        for (day in if (on == null) days else listOf(on)) {
            if (placed.any { it.day == day && it.slot.training.routine.id == missed.training.routine.id }) continue
            placed += Place(missed, day)
            next(0, days.first().daysUntil(day) * DELAY + price(day))
            placed.removeAt(placed.lastIndex)
        }
        if (best.isEmpty() || (on == null && least - strain(others.map { Place(it, it.training.day) }) > LIMIT)) return null
        val (own, rest) = best.filter { it.day != it.slot.training.day }.partition { it.slot === missed }
        val tight = (own + rest).any { one -> best.any { it !== one && one.day.daysUntil(it.day) in -1..1 && shared(one.slot, it.slot) >= SAME } }
        return Fit(own.single().day, rest.sortedBy { it.day }.map { PlanMove(it.slot.training, it.day) }, tight)
    }

    /** How little rest there is: trainings on one day or on days next to each other, and more so with the same muscles. */
    private fun strain(all: List<Place>): Double {
        var sum = 0.0
        for (i in all.indices) for (j in i + 1 until all.size) {
            val apart = all[i].day.daysUntil(all[j].day)
            if (apart !in -1..1) continue
            val same = shared(all[i].slot, all[j].slot)
            sum += (if (apart == 0) TOGETHER else NEXT) + SORE * same * same
        }
        return sum
    }

    /** Which part of the muscles of the smaller training the other one uses too. */
    private fun shared(a: Slot, b: Slot): Double {
        val least = minOf(a.muscles.size, b.muscles.size)
        return if (least == 0) 0.0 else a.muscles.count { it in b.muscles }.toDouble() / least
    }

    private companion object {
        /** With more trainings than this in what is left of a week, only the missed one moves. */
        const val MOST = 7
        const val NEXT = 2.0
        const val TOGETHER = 8.0
        const val SORE = 10.0
        const val MOVED = 2.5
        const val DELAY = 0.3
        const val SAME = 0.5
        const val LIMIT = 12.0
    }
}
