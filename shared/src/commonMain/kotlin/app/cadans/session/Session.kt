package app.cadans.session

import app.cadans.home.Place
import app.cadans.model.ActivityType
import app.cadans.model.Exercise

/** What somebody can be led through. [minutes] are the lengths that fit, [cover] is the exercise that stands for it. */
enum class SessionKind(val minutes: List<Int>, val activity: ActivityType, val place: Place, internal val cover: String) {
    Yoga(listOf(5, 10, 15, 20, 30), ActivityType.Yoga, Place.Friends, "warrior-ii"),
    StretchLegs(listOf(5, 10, 15, 20), ActivityType.Mobility, Place.Blush, "kneeling-hip-flexor"),
    StretchUpper(listOf(5, 10, 15), ActivityType.Mobility, Place.Sky, "overhead-triceps"),
    StretchAll(listOf(5, 10, 15, 20, 30), ActivityType.Mobility, Place.Home, "standing-lateral-stretch"),
    WarmUp(listOf(5, 10, 15), ActivityType.Mobility, Place.Food, "jumping-jacks"),
    Core(listOf(5, 10, 15, 20), ActivityType.Calisthenics, Place.Health, "plank"),
    Pilates(listOf(10, 15, 20), ActivityType.Mobility, Place.Blush, "pilates-single-leg-stretch"),
    Evening(listOf(5, 10, 15, 20), ActivityType.Yoga, Place.Night, "seated-forward-fold"),
}

/** Which side an exercise is done on. [Both] is for one that has no sides. */
enum class Side { Both, First, Second }

/** One thing to do: [lead] seconds to get ready and then [hold] seconds of doing it. */
data class SessionStep(val exercise: Exercise, val side: Side, val lead: Int, val hold: Int) {
    val seconds: Int get() = lead + hold
}

/** Where a session is after some time. [lead] counts down to the start of a step and is 0 while it is done. [left] counts down to the end of it. */
data class SessionMoment(val index: Int, val lead: Int, val left: Int, val done: Boolean)

/** What has to be heard: a new exercise, the start of it, one of its last seconds, and the end of everything. */
enum class CueKind { Announce, Go, Tick, Done }

data class SessionCue(val kind: CueKind, val index: Int)

/** A row of exercises that goes on by itself. Everything here follows from the time that went by, so that a phone can pause and go on. */
data class Session(val kind: SessionKind, val minutes: Int, val turn: Int, val steps: List<SessionStep>) {
    private val starts: List<Int> = steps.runningFold(0) { sum, step -> sum + step.seconds }
    val seconds: Int get() = starts.last()

    /** The exercises with both sides taken together. */
    val exercises: List<SessionStep> get() = steps.filter { it.side != Side.Second }

    fun at(ms: Long): SessionMoment {
        if (ms >= seconds * 1000L) return SessionMoment(steps.lastIndex, 0, 0, true)
        val index = indexAt(ms)
        val step = steps[index]
        val passed = ms.coerceAtLeast(0) - starts[index] * 1000L
        val held = passed - step.lead * 1000L

        // The first moment of a second still shows the whole number.
        fun up(left: Long) = ((left + 999) / 1000).toInt()
        return if (held < 0) SessionMoment(index, up(-held), step.hold, false)
        else SessionMoment(index, 0, up(step.hold * 1000L - held), false)
    }

    /** The seconds that went by, for the line that fills up. */
    fun passed(moment: SessionMoment): Int = if (moment.done) seconds else starts[moment.index] + steps[moment.index].seconds - moment.lead - moment.left

    private fun indexAt(ms: Long): Int = starts.indexOfLast { it * 1000L <= ms }.coerceIn(0, steps.lastIndex)

    /** The moment to go to for the next step. */
    fun next(ms: Long): Long = starts[indexAt(ms) + 1] * 1000L

    /** Back to the start of this step, or to the one before when it only just began. */
    fun previous(ms: Long): Long {
        val index = indexAt(ms)
        return starts[if (ms - starts[index] * 1000L > 3000 || index == 0) index else index - 1] * 1000L
    }

    /** What has to be heard from after [from] up to and including [to]. Start with -1 to hear the first exercise. */
    fun cues(from: Long, to: Long): List<SessionCue> {
        if (to <= from) return emptyList()
        val all = mutableListOf<Pair<Long, SessionCue>>()
        // Only what is near: a session has a few hundred of these.
        for (index in indexAt(from.coerceAtLeast(0))..indexAt(to)) {
            val start = starts[index] * 1000L
            val step = steps[index]
            all += start to SessionCue(CueKind.Announce, index)
            all += start + step.lead * 1000L to SessionCue(CueKind.Go, index)
            for (left in 3 downTo 1) all += start + (step.seconds - left) * 1000L to SessionCue(CueKind.Tick, index)
        }
        all += seconds * 1000L to SessionCue(CueKind.Done, steps.lastIndex)
        return all.filter { it.first in (from + 1)..to }.map { it.second }
    }
}

/**
 * Plays a session. It does not have a clock of its own: every call brings the time of the phone, in milliseconds that
 * only go up. [elapsed] is where it was, for a phone that threw the screen away in between.
 */
class SessionPlayer(val session: Session, private var elapsed: Long = 0) {
    private var since: Long? = null

    /** Up to where everything was heard. */
    private var heard = if (elapsed > 0) elapsed else -1

    val running: Boolean get() = since != null

    fun at(now: Long): Long = (elapsed + (since?.let { now - it } ?: 0)).coerceIn(0, session.seconds * 1000L)

    fun moment(now: Long): SessionMoment = session.at(at(now))

    fun resume(now: Long) {
        if (since == null && elapsed < session.seconds * 1000L) since = now
    }

    fun pause(now: Long) {
        elapsed = at(now)
        since = null
    }

    fun next(now: Long) = jump(session.next(at(now)), now)
    fun previous(now: Long) = jump(session.previous(at(now)), now)

    private fun jump(to: Long, now: Long) {
        elapsed = to
        heard = to - 1
        if (running) since = now
    }

    /** What has to be heard since the last time. It stops by itself at the end. */
    fun hear(now: Long): List<SessionCue> {
        if (!running) return emptyList()
        val ms = at(now)
        val cues = session.cues(heard, ms)
        heard = ms
        if (ms >= session.seconds * 1000L) pause(now)
        return cues
    }
}
