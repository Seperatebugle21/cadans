package app.cadans.app

import app.cadans.model.Activity
import app.cadans.model.ActivityType
import app.cadans.model.DataSource
import app.cadans.model.Workout
import app.cadans.store.Now

/** The activities that a watch recorded of something that is a training of this app as well, by their ids. */
internal class Copies(private val ids: Set<String>, private val measured: Map<String, Activity>) {
    operator fun contains(activity: Activity): Boolean = activity.id in ids

    fun has(workout: Workout): Boolean = workout.id in measured

    /** How long a training took. What a watch measured says more than what somebody filled in. */
    fun lasted(workout: Workout): Int = if (workout.byHand) measured[workout.id]?.minutes ?: workout.minutes else workout.minutes
}

/**
 * Finds what stands there twice, so that it counts once.
 *
 * A training that was filled in afterwards has no hour. It takes one strength training of its day that no other training
 * explains, because somebody who wore a watch did not train twice.
 */
internal fun copies(now: Now, workouts: List<Workout>, activities: List<Activity>): Copies {
    val (filled, timed) = workouts.partition { it.byHand }
    val ids = mutableSetOf<String>()
    val measured = mutableMapOf<String, Activity>()
    activities.forEach { a -> timed.filter { overlaps(it, a) }.forEach { ids += a.id; measured[it.id] = a } }
    filled.sortedBy { it.startedAtMs }.forEach { workout ->
        val day = now.dayOf(workout.startedAtMs)
        activities.filter { it.day == day && it.type in STRENGTH && it.source != DataSource.Manual && it.id !in ids }.maxByOrNull { it.minutes }?.let { ids += it.id; measured[workout.id] = it }
    }
    return Copies(ids, measured)
}

private fun overlaps(workout: Workout, a: Activity): Boolean = a.startMs < (workout.endedAtMs ?: workout.startedAtMs) && workout.startedAtMs < a.startMs + a.minutes * 60_000L

private val STRENGTH = setOf(ActivityType.Gym, ActivityType.Calisthenics)
