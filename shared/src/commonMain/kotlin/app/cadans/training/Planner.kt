package app.cadans.training

import app.cadans.model.Routine
import app.cadans.model.Schedule
import app.cadans.store.Days
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.isoDayNumber

/** [Open] is for today only: what is planned and still has to happen. */
enum class PlannedState { Open, Done, Skipped, Missed, Coming }

/** [from] is the day that it was planned on first, when somebody moved it. */
data class PlannedTraining(val routine: Routine, val day: LocalDate, val state: PlannedState, val from: LocalDate? = null)

/**
 * Works out on which days a routine falls.
 *
 * A routine on fixed weekdays is over when its day is over. One that comes every so many days waits: it stays open
 * until it is done or skipped, and only then the counting starts again.
 */
object Planner {
    /** Days on which somebody did a routine, days on which it was skipped, and planned days that went to another day. */
    data class Past(val done: Set<LocalDate> = emptySet(), val skipped: Set<LocalDate> = emptySet(), val moved: Map<LocalDate, LocalDate> = emptyMap())

    fun plan(routine: Routine, past: Past, from: LocalDate, to: LocalDate, today: LocalDate): List<PlannedTraining> {
        val days = mutableMapOf<LocalDate, PlannedState>()
        var origins = emptyMap<LocalDate, LocalDate>()
        val schedule = routine.schedule?.takeIf { !it.isEmpty }
        if (schedule != null) {
            // Skipping says something about a planned day only. Afterwards the plan may have changed.
            past.skipped.forEach { days[it] = PlannedState.Skipped }
            origins = arrivals(schedule, past)
            (expected(schedule, past, from, to, today) + origins.keys).forEach { day ->
                if (day !in days) days[day] = if (day == today) PlannedState.Open else if (day < today) PlannedState.Missed else PlannedState.Coming
            }
        }
        // What was really done always counts, also on another day than planned.
        past.done.forEach { days[it] = PlannedState.Done }
        return days.filterKeys { it in from..to }.entries.sortedBy { it.key }.map { (day, state) -> PlannedTraining(routine, day, state, origins[day]) }
    }

    /** What was missed and not done on another day since. Every training on a day of its own makes up for one of them. */
    fun missed(routine: Routine, past: Past, from: LocalDate, to: LocalDate, today: LocalDate): List<PlannedTraining> {
        val schedule = routine.schedule?.takeIf { it.weekdays.isNotEmpty() } ?: return emptyList()
        val planned = plan(routine, past, from, to, today)
        val extra = past.done.filter { it in from..to && it !in leaves(schedule, past) && !regular(schedule, it) }.toMutableList()
        extra -= arrivals(schedule, past).keys
        return planned.filter { it.state == PlannedState.Missed }.filterNot { p -> extra.filter { it > p.day }.minOrNull()?.let(extra::remove) ?: false }
    }

    private fun regular(schedule: Schedule, day: LocalDate) = day >= schedule.from && day.dayOfWeek.isoDayNumber in schedule.weekdays

    /** The planned days that somebody moved. Another choice of days starts again, and then these mean nothing any more. */
    private fun leaves(schedule: Schedule, past: Past): Map<LocalDate, LocalDate> = if (schedule.everyDays != null) emptyMap() else past.moved.filterKeys { regular(schedule, it) }

    /** The days that they went to, each with the day it came from. Somebody who did it before that has done it. */
    private fun arrivals(schedule: Schedule, past: Past): Map<LocalDate, LocalDate> {
        val moved = leaves(schedule, past)
        return moved.filterNot { (day, to) -> past.done.any { it == day || (it > day && it < to && !regular(schedule, it) && it !in moved.values) } }.entries.associate { (day, to) -> to to day }
    }

    private fun expected(schedule: Schedule, past: Past, from: LocalDate, to: LocalDate, today: LocalDate): List<LocalDate> {
        val every = schedule.everyDays ?: return days(maxOf(from, schedule.from), to).filter { regular(schedule, it) && it !in past.moved }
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
        val every = schedule.everyDays ?: return day in arrivals(schedule, past) || (regular(schedule, day) && day !in past.moved)
        return nextAfter(schedule, every, past).daysUntil(day) in 0 until PATIENCE
    }

    private fun days(from: LocalDate, to: LocalDate): List<LocalDate> = generateSequence(from) { Days.shift(it, 1) }.takeWhile { it <= to }.toList()

    private const val PATIENCE = 3
}
