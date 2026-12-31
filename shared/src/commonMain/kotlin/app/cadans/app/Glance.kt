package app.cadans.app

import app.cadans.store.Days
import app.cadans.text.T
import app.cadans.training.PlannedState
import kotlinx.datetime.LocalDate

enum class GlanceKind { Training, Challenge, Done, Rest, Free }

/** One short line of what a day asks. */
data class GlanceLine(val kind: GlanceKind, val text: String)

/** A day in a few words, for a widget: what there still is to do, or that it is a day of rest. [next] is the training after that. */
data class DayGlance(val day: LocalDate, val title: String, val lines: List<GlanceLine>, val next: String?)

/** Today and the days after it. A widget cannot ask the app what a new day brings, so it knows the whole week ahead. */
@Throws(Exception::class)
fun AppCore.glances(): List<DayGlance> = (0..6).map { glance(Days.shift(store.now.today(), it)) }

/** The training comes first and then every challenge that is still open. When nothing is left it says why. */
@Throws(Exception::class)
fun AppCore.glance(day: LocalDate): DayGlance {
    val t = texts()
    val plan = dayPlan(day)
    fun waits(state: PlannedState) = state == PlannedState.Open || state == PlannedState.Coming
    val running = training.activeWorkout()?.takeIf { day == store.now.today() }
    val trainings = if (running != null) listOf(running.name) else plan.trainings.filter { waits(it.planned.state) }.map { "${it.planned.routine.name} · ${t.duration(it.minutes)}" }
    val open = trainings.map { GlanceLine(GlanceKind.Training, it) } + plan.challenges.filter { waits(it.state) }.map { GlanceLine(GlanceKind.Challenge, t.title(it.challenge)) }
    val did = plan.others.isNotEmpty() || plan.trainings.any { it.planned.state == PlannedState.Done } || plan.challenges.any { it.state == PlannedState.Done }
    val next = training.planned(Days.shift(day, 1), Days.shift(day, 14)).firstOrNull { it.state == PlannedState.Coming }
    val lines = open.ifEmpty {
        listOf(if (did) GlanceLine(GlanceKind.Done, t[T.DayAllDone]) else if (training.hasSchedule()) GlanceLine(GlanceKind.Rest, t[T.Day_Rest]) else GlanceLine(GlanceKind.Free, t[T.DayFree]))
    }
    return DayGlance(day, t[T.WidgetTodayTitle], lines, next?.takeIf { open.isEmpty() }?.let { t.with(T.GlanceNext, it.routine.name, t.weekday(it.day)) })
}
