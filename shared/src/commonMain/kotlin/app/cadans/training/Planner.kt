package app.cadans.training

import app.cadans.model.Routine
import app.cadans.model.Schedule
import app.cadans.store.Days
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.isoDayNumber

/** [Open] is for today only: what is planned and still has to happen. */
enum class PlannedState { Open, Done, Skipped, Missed, Coming }

data class PlannedTraining(val routine: Routine, val day: LocalDate, val state: PlannedState)

/**
 * Works out on which days a routine falls.
 *
 * A routine on fixed weekdays is over when its day is over. One that comes every so many days waits: it stays open
 * until it is done or skipped, and only then the counting starts again.
 */
object Planner {
    /** Days on which somebody did a routine, and days on which it was skipped. */
    data class Past(val done: Set<LocalDate> = emptySet(), val skipped: Set<LocalDate> = emptySet())

    fun plan(routine: Routine, past: Past, from: LocalDate, to: LocalDate, today: LocalDate): List<PlannedTraining> {
        val days = mutableMapOf<LocalDate, PlannedState>()
        val schedule = routine.schedule?.takeIf { !it.isEmpty }
        if (schedule != null) {
            // Skipping says something about a planned day only. Afterwards the plan may have changed.
            past.skipped.forEach { days[it] = PlannedState.Skipped }
            expected(schedule, past, from, to, today).forEach { day ->
                if (day !in days) days[day] = if (day == today) PlannedState.Open else if (day < today) PlannedState.Missed else PlannedState.Coming
            }
        }
        // What was really done always counts, also on another day than planned.
        past.done.forEach { days[it] = PlannedState.Done }
        return days.filterKeys { it in from..to }.entries.sortedBy { it.key }.map { (day, state) -> PlannedTraining(routine, day, state) }
    }

    private fun expected(schedule: Schedule, past: Past, from: LocalDate, to: LocalDate, today: LocalDate): List<LocalDate> {
        val every = schedule.everyDays ?: return days(maxOf(from, schedule.from), to).filter { it.dayOfWeek.isoDayNumber in schedule.weekdays }
        val next = nextAfter(schedule, every, past)
        // Whatever is late is for today, and the days after it follow from there.
        return generateSequence(maxOf(next, today)) { Days.shift(it, every) }.takeWhile { it <= to }.filter { it >= from }.toList()
    }

    private fun nextAfter(schedule: Schedule, every: Int, past: Past): LocalDate =
        (past.done + past.skipped).filter { it >= schedule.from }.maxOrNull()?.let { Days.shift(it, every) } ?: schedule.from

    /**
     * Whether a reminder makes sense on [day], when nothing happens until then. After three days without an answer
     * a routine that keeps waiting is no longer brought up.
     */
    fun remind(routine: Routine, past: Past, day: LocalDate): Boolean {
        val schedule = routine.schedule?.takeIf { !it.isEmpty && day >= it.from } ?: return false
        if (day in past.done || day in past.skipped) return false
        val every = schedule.everyDays ?: return day.dayOfWeek.isoDayNumber in schedule.weekdays
        return nextAfter(schedule, every, past).daysUntil(day) in 0 until PATIENCE
    }

    private fun days(from: LocalDate, to: LocalDate): List<LocalDate> = generateSequence(from) { Days.shift(it, 1) }.takeWhile { it <= to }.toList()

    private const val PATIENCE = 3
}
