package app.cadans.training

import app.cadans.model.Exercise
import app.cadans.model.MovementPattern
import app.cadans.model.Muscle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sign

/** The joint whose angle goes back and forth once in every repetition. [swing] is the least it has to move, in degrees. */
enum class CountedJoint(internal val swing: Double) {
    Knee(40.0), Hip(35.0), Elbow(45.0), Shoulder(35.0);

    companion object {
        /** Null when a camera cannot see a repetition reliably, for instance with crunches, calf raises or a hold. */
        fun of(exercise: Exercise?): CountedJoint? = when {
            exercise == null || exercise.category !in setOf("strength", "powerlifting") -> null
            else -> when (exercise.movement) {
                MovementPattern.Squat, MovementPattern.Lunge -> Knee
                MovementPattern.Hinge -> Hip
                MovementPattern.PushHorizontal, MovementPattern.PushVertical, MovementPattern.PullHorizontal, MovementPattern.PullVertical -> Elbow
                MovementPattern.Isolation -> when (exercise.primary.firstOrNull()) {
                    Muscle.Biceps, Muscle.Triceps -> Elbow
                    Muscle.Quads, Muscle.Hamstrings -> Knee
                    Muscle.Shoulders -> Shoulder
                    else -> null
                }
                else -> null
            }
        }
    }
}

/** A place in the picture, with the same unit in both directions. [confidence] goes from 0 to 1. */
data class BodyPoint(val x: Double, val y: Double, val confidence: Double)

/** The points of the left or the right half of the body. */
data class BodySide(val shoulder: BodyPoint, val elbow: BodyPoint, val wrist: BodyPoint, val hip: BodyPoint, val knee: BodyPoint, val ankle: BodyPoint) {
    private fun points(joint: CountedJoint) = when (joint) {
        CountedJoint.Knee -> Triple(hip, knee, ankle)
        CountedJoint.Hip -> Triple(shoulder, hip, knee)
        CountedJoint.Elbow -> Triple(shoulder, elbow, wrist)
        CountedJoint.Shoulder -> Triple(hip, shoulder, elbow)
    }

    internal fun confidence(joint: CountedJoint) = points(joint).let { (a, b, c) -> minOf(a.confidence, b.confidence, c.confidence) }

    internal fun angle(joint: CountedJoint): Double? {
        val (a, b, c) = points(joint)
        val lengths = hypot(a.x - b.x, a.y - b.y) * hypot(c.x - b.x, c.y - b.y)
        if (lengths <= 0.0) return null
        return acos((((a.x - b.x) * (c.x - b.x) + (a.y - b.y) * (c.y - b.y)) / lengths).coerceIn(-1.0, 1.0)) * 180 / PI
    }
}

enum class CountState { NotVisible, HoldStill, Counting }

/**
 * Counts repetitions from the angle of one joint. It first waits until the person holds the starting position, so that
 * walking to the bar does not count. After that a repetition is a clear move away from that position and back.
 */
class RepCounter(val joint: CountedJoint) {
    var reps = 0
        private set
    var state = CountState.NotVisible
        private set

    private class Moment(val ms: Long, val angle: Double)

    private val raw = ArrayDeque<Moment>()
    private val recent = ArrayDeque<Moment>()
    private var smooth: Double? = null
    private var smoothedAt = 0L
    private var seenAt = Long.MIN_VALUE
    private var leftSide = true

    private var rest = 0.0
    private var direction = 0.0
    private var farthest = 0.0
    private var away = false
    private var turningSince: Long? = null

    /** Takes one picture into account. Returns true when it completes a repetition. */
    fun see(ms: Long, left: BodySide?, right: BodySide?): Boolean {
        val angle = measure(left, right)
        if (angle == null) {
            if (seenAt == Long.MIN_VALUE || ms - seenAt > LOST_MS) lose()
            return false
        }
        if (state == CountState.NotVisible) state = CountState.HoldStill
        seenAt = ms
        raw += Moment(ms, angle)
        while (raw.size > 3 && ms - raw.first().ms > MIDDLE_MS) raw.removeFirst()
        // The middle of the last few removes wrong pictures, the average after it removes trembling.
        val middle = raw.map { it.angle }.sorted()[raw.size / 2]
        val old = smooth
        val now = if (old == null) middle else old + (middle - old) * (1 - exp(-(ms - smoothedAt) / SMOOTH_MS))
        smooth = now
        smoothedAt = ms
        return if (state == CountState.HoldStill) settle(ms, now) else follow(ms, now)
    }

    /** For a count that the person corrects by hand. */
    fun correct(by: Int) {
        reps = maxOf(0, reps + by)
    }

    private fun measure(left: BodySide?, right: BodySide?): Double? {
        val l = left?.confidence(joint) ?: 0.0
        val r = right?.confidence(joint) ?: 0.0
        // Staying with one side avoids jumps, unless the other one is clearly easier to see.
        if (leftSide && r > l + 0.25) leftSide = false else if (!leftSide && l > r + 0.25) leftSide = true
        val side = if (leftSide) left else right
        return if ((if (leftSide) l else r) < VISIBLE) null else side?.angle(joint)
    }

    private fun lose() {
        state = CountState.NotVisible
        raw.clear()
        recent.clear()
        smooth = null
        away = false
        turningSince = null
    }

    private fun settle(ms: Long, angle: Double): Boolean {
        recent += Moment(ms, angle)
        while (ms - recent.first().ms > STILL_MS) recent.removeFirst()
        val longEnough = ms - recent.first().ms > STILL_MS * 0.8
        if (longEnough && recent.maxOf { it.angle } - recent.minOf { it.angle } < STILL_DEGREES) {
            rest = recent.map { it.angle }.average()
            recent.clear()
            state = CountState.Counting
        }
        return false
    }

    private fun follow(ms: Long, angle: Double): Boolean {
        val offset = angle - rest
        val turned = if (away) sign(offset) != sign(farthest) || abs(offset) <= abs(farthest) * BACK else abs(offset) >= joint.swing && (direction == 0.0 || sign(offset) == direction)
        if (!turned) {
            turningSince = null
            if (away && abs(offset) > abs(farthest)) farthest = offset
            // The starting position shifts a little during a set.
            if (!away && abs(offset) < joint.swing / 2) rest += offset * 0.05
            return false
        }
        // Two wrong pictures in a row may look like a turn, but they do not last.
        val since = turningSince ?: ms.also { turningSince = ms }
        if (ms - since < SURE_MS) return false
        turningSince = null
        away = !away
        if (away) {
            farthest = offset
            return false
        }
        direction = sign(farthest)
        reps++
        return true
    }

    private companion object {
        const val VISIBLE = 0.5
        const val LOST_MS = 1500L
        const val STILL_MS = 700L
        const val STILL_DEGREES = 14.0
        const val MIDDLE_MS = 170L
        const val SMOOTH_MS = 60.0
        const val SURE_MS = 120L
        const val BACK = 0.4
    }
}
