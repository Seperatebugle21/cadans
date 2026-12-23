package app.cadans.training

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.sign

/** [TooShallow] is there for a moment after a repetition that did not go deep enough to count. */
enum class CountState { NotVisible, GetReady, Counting, TooShallow }

/** What one more picture shows. [Shallow] is a repetition that is finished but did not go deep enough to count. */
enum class CountStep { Nothing, Repetition, Shallow }

/** Counts repetitions from the joints that are found in the pictures of the camera. */
class RepCounter(val move: CountedMove) {
    private val counting: Follower = if (move == CountedMove.PushUp || move == CountedMove.Squat) BodyCounting(move) else JointCounting(move)
    private var seenAt = Long.MIN_VALUE
    private var shallowAt = Long.MIN_VALUE
    private var saidAt = Long.MIN_VALUE

    var reps = 0
        private set
    var state = CountState.NotVisible
        private set

    /**
     * True right after a shallow repetition that is worth saying out loud. Not for each one: somebody who hears the
     * same sentence every time turns the sound off.
     */
    var speaks = false
        private set

    /** Takes one picture into account. */
    fun see(ms: Long, left: BodySide?, right: BodySide?): CountStep {
        val sides = listOf(left, right).map { side -> side?.takeIf { it.possible(move) } }
        val before = counting.counted
        speaks = false
        val step = counting.see(ms, sides)
        if (step == null) {
            if (seenAt == Long.MIN_VALUE || ms - seenAt > LOST_MS) {
                counting.lose()
                state = CountState.NotVisible
            }
            return CountStep.Nothing
        }
        seenAt = ms
        reps += counting.counted - before
        when (step) {
            CountStep.Shallow -> {
                shallowAt = ms
                speaks = saidAt == Long.MIN_VALUE || ms - saidAt >= SAY_AGAIN_MS
                if (speaks) saidAt = ms
            }
            CountStep.Repetition -> shallowAt = Long.MIN_VALUE
            CountStep.Nothing -> Unit
        }
        state = when {
            !counting.ready -> CountState.GetReady
            shallowAt != Long.MIN_VALUE && ms - shallowAt < SHOW_MS -> CountState.TooShallow
            else -> CountState.Counting
        }
        return step
    }

    /** For a count that the person corrects by hand. */
    fun correct(by: Int) {
        reps = maxOf(0, reps + by)
    }

    private companion object {
        const val LOST_MS = 1500L
        const val SHOW_MS = 3000L
        const val SAY_AGAIN_MS = 10_000L
    }
}

private abstract class Follower {
    var counted = 0
        protected set
    abstract val ready: Boolean

    /** Null when the joints that matter are not in the picture. */
    abstract fun see(ms: Long, sides: List<BodySide?>): CountStep?
    abstract fun lose()
}

/**
 * Push-ups and squats. It follows two things at the same time: the angle of the elbow or the knee, and how high the
 * shoulders are above the hands or the hips above the feet. From the side the angle tells the most, from the front the
 * height does. The one that goes the deepest decides, but without the body going down there is no repetition.
 */
private class BodyCounting(private val move: CountedMove) : Follower() {
    private val pushUp = move == CountedMove.PushUp

    /** The angle of the joint, the height as an angle, and where the shoulders are in the picture. */
    private class Measure(val joint: Double?, val height: Double?, val place: Double?) {
        val both: Double get() = listOfNotNull(joint, height).min()
        fun merge(other: Measure, choose: (Double, Double) -> Double) = Measure(merge(joint, other.joint, choose), merge(height, other.height, choose), merge(place, other.place, choose))
        private fun merge(a: Double?, b: Double?, choose: (Double, Double) -> Double) = if (a == null) b else if (b == null) a else choose(a, b)
    }

    private var joint = Steady()
    private var height = Steady()
    private var place = Steady()
    private var full = 0.0
    private val heights = ArrayDeque<Pair<Long, Double>>()
    private var changing: Long? = null
    private var top: Measure? = null
    private var highest = 0.0
    private var bottom: Measure? = null
    private var lowest = 0.0
    private var downAt = 0L

    override var ready = false
        private set

    override fun see(ms: Long, sides: List<BodySide?>): CountStep? {
        val angle = BodySide.average(sides.map { it?.angle(move) })
        // While walking there is always one straight leg. In a squat both legs bend.
        val tall = if (pushUp) BodySide.average(sides.map { it?.run { height(shoulder, wrist) } }) else BodySide.largest(sides.map { it?.run { height(hip, ankle) } })
        if (angle == null && tall == null) return null
        val part = tall?.let { stretched(ms, it, sides) }
        val shoulders = BodySide.average(sides.map { it?.run { height(shoulder.copy(y = 0.0), shoulder) } })
        val now = Measure(joint.add(ms, angle), height.add(ms, part?.let(::bent)), place.add(ms, shoulders?.let { -it }))
        if (!ready || (now.joint == null && now.height == null)) {
            top = null
            bottom = null
            return CountStep.Nothing
        }
        return follow(ms, now)
    }

    /**
     * The angle of an arm or a leg that has two equal parts and is [part] of its full length from end to end. So a
     * height means the same as an angle, and "deep enough" is the same from the front as from the side.
     */
    private fun bent(part: Double) = 2 * asin((part * 0.99).coerceIn(0.1, 0.99)) * 180 / PI

    /** Which part of the full length the arms or legs have now. It learns the full length from the last seconds. */
    private fun stretched(ms: Long, tall: Double, sides: List<BodySide?>): Double? {
        heights += ms to tall
        while (ms - heights.first().first > REMEMBER_MS) heights.removeFirst()
        full = heights.map { it.second }.sorted().let { it[minOf(it.lastIndex, (it.size * 0.93).toInt())] }
        val torso = BodySide.average(sides.map { it?.torso })
        val drop = BodySide.average(sides.map { it?.run { height(shoulder, hip) } })
        // On hands and feet the hips are hardly lower than the shoulders. Who stands on straight legs is not doing push-ups.
        val right = full > 0 && if (pushUp) drop == null || drop < 0.72 * full else torso == null || full > 0.55 * torso
        if (right == ready) changing = null else {
            val since = changing ?: ms
            changing = since
            if (ms - since >= if (right) ARRIVE_MS else LEAVE_MS) ready = right
        }
        // Shoulders cannot be below the hands, or hips below the feet.
        return (tall / full).takeIf { full > 0 && it > -0.1 }
    }

    private fun follow(ms: Long, now: Measure): CountStep {
        val from = top
        if (from == null) {
            rest(now)
            return CountStep.Nothing
        }
        val low = bottom
        if (low == null) {
            highest = maxOf(highest, now.both)
            top = from.merge(now, ::maxOf)
            if (now.both < highest - LEAVE) {
                bottom = now
                lowest = now.both
                downAt = ms
            }
            return CountStep.Nothing
        }
        lowest = minOf(lowest, now.both)
        val deepest = low.merge(now, ::minOf)
        bottom = deepest
        val swing = highest - lowest
        // Not deep yet and up a little may still go on down. Only back at the top it is sure that it was too shallow.
        if (now.both < lowest + maxOf(BACK, swing * if (lowest > DEEP) 0.75 else 0.5)) return CountStep.Nothing
        val step = judge(ms - downAt, swing, from, deepest)
        rest(now)
        return step
    }

    private fun rest(now: Measure) {
        top = now
        highest = now.both
        bottom = null
    }

    private fun judge(took: Long, swing: Double, from: Measure, deepest: Measure): CountStep {
        // Somebody who only takes a step stays as tall. The phone stands still, so then the shoulders do not go down.
        if (from.place != null && deepest.place != null && from.place - deepest.place < LOWER * full) return CountStep.Nothing
        // An arm or a leg that seems to bend while the body stays as high was seen wrongly. The other way around is
        // normal: from some places a joint that bends looks almost straight.
        val sank = if (from.height == null || deepest.height == null) null else from.height - deepest.height
        val real = took >= SHORTEST_MS && swing >= move.swing && lowest > IMPOSSIBLE && (sank == null || sank >= AGREE)
        if (!real) return CountStep.Nothing
        if (lowest > DEEP) return if (took >= ATTEMPT_MS && sank != null && sank >= move.swing) CountStep.Shallow else CountStep.Nothing
        counted++
        return CountStep.Repetition
    }

    override fun lose() {
        joint = Steady()
        height = Steady()
        place = Steady()
        heights.clear()
        changing = null
        top = null
        bottom = null
        ready = false
    }

    private companion object {
        /** The elbows or the knees have to bend to about a right angle. */
        const val DEEP = 108.0

        /** Faster than this is only a bounce. */
        const val ATTEMPT_MS = 400L
        const val REMEMBER_MS = 8000L
        const val ARRIVE_MS = 300L
        const val LEAVE_MS = 700L
        const val LEAVE = 20.0
        const val BACK = 18.0
        const val AGREE = 16.0
        const val LOWER = 0.07
        const val IMPOSSIBLE = 12.0
        const val SHORTEST_MS = 200L
    }
}

/**
 * Every other exercise: the angle of one joint that goes away from the starting position and back. Which position that
 * is differs, so it learns it: from a moment of standing still, or from two repetitions in a row that look the same.
 * Those two then count after all. Walking to the bar does neither.
 */
private class JointCounting(private val move: CountedMove) : Follower() {
    private class Turn(val ms: Long, val angle: Double)

    private var steady = Steady()
    private val recent = ArrayDeque<Turn>()
    private val turns = ArrayDeque<Turn>()
    private var going = 0.0
    private var end = Turn(0, 0.0)
    private var turning: Long? = null

    /** The size of the repetitions so far, and the side of the starting position: 1 for a large angle. */
    private var usual: Double? = null
    private var restSide = 0.0

    override var ready = false
        private set

    override fun see(ms: Long, sides: List<BodySide?>): CountStep? {
        val measured = BodySide.average(sides.map { it?.angle(move) }) ?: return null
        val angle = steady.add(ms, measured) ?: return null
        settle(ms, angle)
        return follow(Turn(ms, angle))
    }

    /** Somebody who stands still is in the starting position. */
    private fun settle(ms: Long, angle: Double) {
        // A pause halfway the first repetition is not a new start.
        if (usual != null || (ready && turns.isNotEmpty())) return
        recent += Turn(ms, angle)
        while (ms - recent.first().ms > STILL_MS) recent.removeFirst()
        if (ms - recent.first().ms < STILL_MS * 0.8 || recent.maxOf { it.angle } - recent.minOf { it.angle } > STILL) return
        turns.clear()
        going = 0.0
        restSide = 0.0
        end = Turn(ms, recent.map { it.angle }.average())
        ready = true
    }

    /** Several wrong pictures in a row may look like a turn, but they do not last. */
    private fun lasts(ms: Long, turned: Boolean): Boolean {
        val since = if (turned) turning ?: ms else null
        turning = since
        if (since == null || ms - since < SURE_MS) return false
        turning = null
        return true
    }

    private fun follow(now: Turn): CountStep {
        if (going == 0.0) {
            if (turns.isEmpty() && !ready && end.ms == 0L) end = now
            if (lasts(now.ms, abs(now.angle - end.angle) >= move.swing * 0.6)) {
                turns += end
                going = sign(now.angle - end.angle)
                end = now
            }
            return CountStep.Nothing
        }
        if ((now.angle - end.angle) * going >= 0) {
            end = now
            turning = null
            return CountStep.Nothing
        }
        val size = abs(end.angle - turns.last().angle)
        // Going back a little is not a turn yet. How much is needed grows with the size of the repetitions.
        val away = restSide == 0.0 || going != restSide
        val needed = if (away) maxOf(move.swing * 0.6, size * 0.6) else move.swing * 0.6
        if (!lasts(now.ms, abs(now.angle - end.angle) >= needed)) return CountStep.Nothing
        turns += end
        going = -going
        end = now
        while (turns.size > 6) turns.removeFirst()
        return if (ready) known(size) else unknown()
    }

    /** The starting position is known, so every way back to it is a repetition. */
    private fun known(size: Double): CountStep {
        if (size < move.swing) return CountStep.Nothing
        if (restSide == 0.0) restSide = going
        if (going != restSide) return CountStep.Nothing
        val normal = usual
        if (normal != null && (size < normal * 0.5 || size > normal * 1.9)) return CountStep.Nothing
        usual = if (normal == null) size else normal + (size - normal) * 0.3
        counted++
        return CountStep.Repetition
    }

    private fun unknown(): CountStep {
        if (turns.size < 4) return CountStep.Nothing
        val last = turns.takeLast(4)
        val sizes = last.zipWithNext { a, b -> abs(b.angle - a.angle) }
        val times = last.zipWithNext { a, b -> b.ms - a.ms }
        if (sizes.min() < move.swing || sizes.max() > sizes.min() * 1.5 || times.min() < SHORTEST_MS || times.max() > times.min() * 2.5) return CountStep.Nothing
        ready = true
        restSide = going
        usual = sizes.average()
        counted += 2
        return CountStep.Repetition
    }

    override fun lose() {
        steady = Steady()
        recent.clear()
        turns.clear()
        going = 0.0
        end = Turn(0, 0.0)
        turning = null
        usual = null
        restSide = 0.0
        ready = false
    }

    private companion object {
        const val STILL_MS = 700L
        const val STILL = 14.0
        const val SHORTEST_MS = 250L
        const val SURE_MS = 120L
    }
}
