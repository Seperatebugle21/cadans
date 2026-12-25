package app.cadans.training

import app.cadans.model.SetEntry
import app.cadans.model.SetKind
import app.cadans.model.Workout
import app.cadans.model.WorkoutExercise
import kotlinx.serialization.Serializable

/** What runs in a training: a pause, a few seconds to get ready, or a set that is counted in seconds. */
enum class Running { Rest, Ready, Hold }

/**
 * The one clock that runs in a training. A pause leads to a set by itself when that set is counted in seconds, and such a
 * set leads to the next pause.
 */
@Serializable
data class WorkoutClock(
    val running: Running,
    val startedMs: Long,
    /** Null for a set without a goal, which goes on until somebody stops it. */
    val endsMs: Long?,
    /** What follows a pause, or the name of what is held. */
    val next: String?,
    /** The exercise in the training that runs, or that starts by itself after the pause. */
    val entryId: String? = null,
    /** How long that set takes. Null when no seconds are filled in, and then it counts up. */
    val seconds: Int? = null,
) {
    /** Whether something starts by itself when this ends. */
    val leadsOn: Boolean get() = running == Running.Rest && entryId != null

    /** The seconds that are left, rounded up. For a set without a goal, the seconds so far. */
    fun shown(nowMs: Long): Int = (if (endsMs == null) (nowMs - startedMs) / 1000 else (endsMs - nowMs + 999) / 1000).coerceAtLeast(0).toInt()

    /** How long it takes in all. */
    val total: Int? get() = endsMs?.let { ((it - startedMs) / 1000).toInt() }

    fun longer(by: Int): WorkoutClock = if (endsMs == null) this else copy(endsMs = endsMs + by * 1000L, seconds = if (running == Running.Hold) seconds?.plus(by) else seconds)
}

/** A training after a clock ended. [page] is the exercise to show, when that changes. */
data class ClockStep(val workout: Workout, val clock: WorkoutClock?, val page: String? = null)

/** What somebody has to hear at a moment that is still to come. */
data class ClockMoment(val atMs: Long, val ended: Running, val starts: Running?, val name: String?, val seconds: Int?)

/** The rules of the clock, the same on both phones. */
class WorkoutClocks internal constructor(private val counting: (WorkoutExercise) -> Counting) {
    /** The set of [entry] that is next, when it is counted in seconds. */
    private fun held(entry: WorkoutExercise?): SetEntry? {
        val set = entry?.sets?.firstOrNull { !it.done } ?: return null
        return set.takeIf { counting(entry).timed }
    }

    /** The planned seconds, or else those of the set before. */
    private fun goal(entry: WorkoutExercise, set: SetEntry): Int? = (set.seconds ?: entry.sets.lastOrNull { it.done && it.seconds != null }?.seconds)?.takeIf { it > 0 }

    private fun goal(entry: WorkoutExercise?): Int? = held(entry)?.let { goal(entry!!, it) }

    private fun entry(workout: Workout, id: String?): WorkoutExercise? = workout.exercises.firstOrNull { it.id == id }

    /** Whether the next set of this exercise has a button that starts it. */
    fun canStart(workout: Workout, entryId: String): Boolean = held(entry(workout, entryId)) != null

    fun planned(workout: Workout, entryId: String): Int? = goal(entry(workout, entryId))

    /** Starts the next set of [entryId], with a few seconds to go from the phone to the floor. */
    fun begin(workout: Workout, entryId: String, nowMs: Long): WorkoutClock? {
        val entry = entry(workout, entryId)?.takeIf { held(it) != null } ?: return null
        return WorkoutClock(Running.Ready, nowMs, nowMs + READY * 1000, entry.name, entry.id, goal(entry))
    }

    /** The clock after a set of the exercise at [index] was done. */
    fun after(workout: Workout, index: Int, nowMs: Long): WorkoutClock? {
        val follows = workout.exercises[WorkoutSteps.goesTo(workout, index) ?: index]
        val rest = WorkoutSteps.restAfter(workout, index)
        if (rest <= 0) return begin(workout, follows.id, nowMs)
        return WorkoutClock(Running.Rest, nowMs, nowMs + rest * 1000L, follows.name.takeIf { follows.sets.any { !it.done } }, follows.id.takeIf { held(follows) != null }, goal(follows))
    }

    /**
     * What starts after a pause is what somebody looks at. [viewing] is the exercise on the screen, "" for a page without
     * one, and null when the training is not on the screen.
     */
    fun aimed(workout: Workout, clock: WorkoutClock, viewing: String?): WorkoutClock {
        if (clock.running != Running.Rest) return clock
        if (viewing == "") return clock.copy(entryId = null, seconds = null)
        val seen = entry(workout, viewing)?.takeIf { e -> e.sets.any { !it.done } }
        // An exercise that is done makes room for the next one in a moment.
        val follows = seen ?: entry(workout, clock.entryId) ?: return clock
        return clock.copy(next = follows.name, entryId = follows.id.takeIf { held(follows) != null }, seconds = goal(follows))
    }

    /** What happens when [clock] has run out. */
    fun over(workout: Workout, clock: WorkoutClock): ClockStep {
        val at = clock.endsMs ?: return ClockStep(workout, clock)
        if (clock.running == Running.Hold) return finished(workout, clock, clock.total ?: 0, at)
        val entry = entry(workout, clock.entryId)?.takeIf { held(it) != null } ?: return ClockStep(workout, null)
        val seconds = goal(entry)
        return ClockStep(workout, WorkoutClock(Running.Hold, at, seconds?.let { at + it * 1000L }, entry.name, entry.id, seconds), entry.id)
    }

    /** Somebody ends it: a pause is skipped, and a set keeps the seconds that were held. */
    fun stop(workout: Workout, clock: WorkoutClock, nowMs: Long): ClockStep = when (clock.running) {
        Running.Rest -> ClockStep(workout, clock.entryId?.let { begin(workout, it, nowMs) })
        Running.Ready -> ClockStep(workout, null)
        Running.Hold -> {
            val seconds = ((nowMs - clock.startedMs) / 1000).toInt()
            // Whoever stops at once was not ready yet. That is not a set.
            if (seconds < SHORTEST) ClockStep(workout, null) else finished(workout, clock, seconds, nowMs)
        }
    }

    private fun finished(workout: Workout, clock: WorkoutClock, seconds: Int, atMs: Long): ClockStep {
        val index = workout.exercises.indexOfFirst { it.id == clock.entryId }
        val entry = workout.exercises.getOrNull(index) ?: return ClockStep(workout, null)
        val set = held(entry) ?: return ClockStep(workout, null)
        val done = workout.copy(exercises = workout.exercises.map { e -> if (e.id == entry.id) e.copy(sets = e.sets.map { if (it.id == set.id) it.copy(seconds = seconds, done = true) else it }) else e })
        // A warm-up has no pause, so what follows only waits until somebody is ready.
        return ClockStep(done, if (set.kind == SetKind.Warmup) begin(done, entry.id, atMs) else after(done, index, atMs), WorkoutSteps.goesTo(done, index)?.let { done.exercises[it].id })
    }

    /**
     * Makes up for the time that the app stood still. Whoever stays away for long has stopped, so what would have come
     * after [AWAY] minutes does not count as done.
     */
    fun caughtUp(workout: Workout, clock: WorkoutClock, nowMs: Long): ClockStep {
        val until = (clock.endsMs ?: return ClockStep(workout, clock)) + AWAY * 60_000L
        var step = ClockStep(workout, clock)
        while (true) {
            val ends = step.clock?.endsMs ?: return step
            if (ends > nowMs) return step
            if (ends > until) return step.copy(clock = null)
            step = over(step.workout, step.clock).let { it.copy(page = it.page ?: step.page) }
        }
    }

    /** The moments that are coming, for a phone that is locked. It stops where [caughtUp] stops as well. */
    fun ahead(workout: Workout, clock: WorkoutClock, limit: Int): List<ClockMoment> {
        val until = (clock.endsMs ?: return emptyList()) + AWAY * 60_000L
        var step = ClockStep(workout, clock)
        val list = mutableListOf<ClockMoment>()
        while (list.size < limit) {
            val now = step.clock ?: break
            val ends = now.endsMs?.takeIf { it <= until } ?: break
            step = over(step.workout, now)
            val next = step.clock
            list += ClockMoment(ends, now.running, next?.running, next?.next ?: now.next.takeIf { now.running == Running.Rest }, next?.seconds)
        }
        return list
    }

    companion object {
        /** The seconds that somebody gets to go from the phone to the floor. */
        const val READY = 5

        /** Fewer seconds than this are a mistake. */
        const val SHORTEST = 3

        /** Minutes. */
        const val AWAY = 10
    }
}
