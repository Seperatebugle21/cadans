package app.cadans.app

import app.cadans.model.Activity
import app.cadans.model.DataSource
import app.cadans.model.Workout
import app.cadans.store.Days
import kotlinx.datetime.LocalDate

/** One thing that somebody did: a training of this app, or another activity. Exactly one of the two is there. */
data class Movement(val workout: Workout?, val activity: Activity?) {
    val id: String get() = workout?.id ?: activity!!.id
    val startMs: Long get() = workout?.startedAtMs ?: activity!!.startMs
}

/**
 * Everything that was done in the last [days] days until [until], the newest first.
 *
 * A training that a watch recorded as well stands there once, as what the watch measured, because that says more. A short
 * run to warm up is something else and does not take the place of the training around it.
 */
@Throws(Exception::class)
fun AppCore.movements(until: LocalDate, days: Int): List<Movement> {
    val from = Days.shift(until, 1 - days)
    val activities = health.activities(from, until)
    val all = training.history().filter { store.now.dayOf(it.startedAtMs) in from..until }
    val copies = copies(store.now, all, activities)
    val workouts = all.filter { w -> if (w.byHand) !copies.has(w) else activities.none { it.source != DataSource.Manual && isCopy(it, w) } }
    return (workouts.map { Movement(it, null) } + activities.map { Movement(null, it) }).sortedByDescending { it.startMs }
}

/** Whether [activity] covers at least half of [workout]. */
private fun isCopy(activity: Activity, workout: Workout): Boolean {
    val start = workout.startedAtMs
    val end = workout.endedAtMs ?: return false
    val shared = minOf(end, activity.startMs + activity.minutes * 60_000L) - maxOf(start, activity.startMs)
    return shared > 0 && shared * 2 >= end - start
}
