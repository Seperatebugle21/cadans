package app.cadans.training

import kotlin.math.abs

/**
 * Where somebody is while holding a plank. [Slipping] is just before [Ended]: there is a moment to correct it, and the
 * seconds after that moment do not count. [Unseen] keeps counting for a while, because a head that hangs down or a
 * dark room does not end a plank.
 */
enum class HoldState { NotVisible, GetReady, InPosition, Holding, Slipping, Unseen, Ended }

/**
 * Watches a plank, on the elbows or on straight arms. It learns the height of the shoulders in the first seconds. The
 * plank ends when they drop to the floor or come up, and from the side also when the hips or the knees touch the floor.
 */
class HoldWatcher {
    var state = HoldState.NotVisible
        private set

    /** How long the position was held so far. */
    var heldMs = 0L
        private set

    private class Look(val shoulders: Double, val hips: Double?, val knees: Double?, val right: Boolean)

    private val shoulders = Steady(300)
    private val hips = Steady(300)
    private val knees = Steady(300)
    private val drops = Steady(300)
    private val legs = Steady(300)
    private val recent = ArrayDeque<Pair<Long, Look>>()
    private var running = false
    private var wentAt: Long? = null
    private var start: Long? = null
    private var normal: Look? = null
    private var rightSince: Long? = null
    private var wrongSince: Long? = null
    private var seenAt = Long.MIN_VALUE

    /** The countdown is over. The time starts as soon as the position is right. */
    fun go() {
        running = true
    }

    fun see(ms: Long, left: BodySide?, right: BodySide?): HoldState {
        if (state == HoldState.Ended) return state
        if (running && wentAt == null) wentAt = ms
        val look = look(ms, listOfNotNull(left, right))
        val began = start
        when {
            look == null -> state = unseen(ms, began)
            began == null -> state = prepare(ms, look)
            else -> state = hold(ms, look, began)
        }
        return state
    }

    private fun unseen(ms: Long, began: Long?): HoldState {
        val gone = if (seenAt == Long.MIN_VALUE) GONE_MS else ms - seenAt
        if (began == null) {
            if (gone < BLINK_MS) return state
            rightSince = null
            return HoldState.NotVisible
        }
        if (gone >= GONE_MS) {
            // Only what was seen counts in the end.
            heldMs = seenAt - began
            return HoldState.Ended
        }
        // It started to slip and then went out of view: that is somebody who got up.
        if (wrongSince != null) return if (gone >= SLIP_MS) finish(ms, began) else HoldState.Slipping
        heldMs = ms - began
        if (gone < BLINK_MS) return state
        return HoldState.Unseen
    }

    private fun prepare(ms: Long, look: Look): HoldState {
        seenAt = ms
        recent += ms to look
        while (ms - recent.first().first > STEADY_MS) recent.removeFirst()
        val still = recent.maxOf { it.second.shoulders } < recent.minOf { it.second.shoulders } * 1.15
        if (!look.right || !still) {
            rightSince = null
            return HoldState.GetReady
        }
        val since = rightSince ?: ms
        rightSince = since
        val went = wentAt
        if (went == null || ms - since < STEADY_MS) return if (ms - since < STEADY_MS) HoldState.GetReady else HoldState.InPosition
        val from = maxOf(went, since)
        start = from
        heldMs = ms - from
        normal = look
        recent.clear()
        return HoldState.Holding
    }

    private fun hold(ms: Long, look: Look, began: Long): HoldState {
        seenAt = ms
        val usual = normal ?: look
        if (isLost(look, usual)) {
            val since = wrongSince ?: ms
            wrongSince = since
            if (ms - since < SLIP_MS) return HoldState.Slipping
            // Still looking for the position, for instance from straight arms to the elbows: wait for it again.
            if (since - began >= SETTLE_MS) return finish(ms, began)
            start = null
            normal = null
            rightSince = null
            wrongSince = null
            heldMs = 0
            return HoldState.GetReady
        }
        wrongSince = null
        heldMs = ms - began
        if (ms - began < SETTLE_MS) {
            recent += ms to look
            normal = Look(middle(recent) { it.shoulders } ?: look.shoulders, middle(recent) { it.hips }, middle(recent) { it.knees }, true)
        }
        return HoldState.Holding
    }

    private fun finish(ms: Long, began: Long): HoldState {
        heldMs = (wrongSince ?: ms) - began
        return HoldState.Ended
    }

    private fun isLost(look: Look, usual: Look): Boolean {
        val part = look.shoulders / usual.shoulders
        fun fell(now: Double?, before: Double?, least: Double) = now != null && before != null && before > 0.12 * usual.shoulders && now < before * least
        return !look.right || part < 0.78 || part > 1.4 || fell(look.hips, usual.hips, 0.45) || fell(look.knees, usual.knees, 0.2)
    }

    private fun middle(looks: List<Pair<Long, Look>>, of: (Look) -> Double?): Double? = looks.mapNotNull { of(it.second) }.sorted().let { it.getOrNull(it.size / 2) }

    private fun look(ms: Long, sides: List<BodySide>): Look? {
        // The hands or the elbows are on the floor, whichever is lower in the picture.
        val high = BodySide.average(sides.map { it.height(it.shoulder, it.floor) }) ?: return null
        val drop = drops.add(ms, BodySide.average(sides.map { it.height(it.shoulder, it.hip) }))
        val hip = BodySide.average(sides.map { it.lift(it.hip) })
        val knee = BodySide.average(sides.map { it.lift(it.knee) })
        val standing = legs.add(ms, BodySide.average(sides.map { it.height(it.floor, it.knee) }))
        val now = shoulders.add(ms, high) ?: return null
        // Who stands has the hips far below the shoulders and the knees below the hands.
        val right = now > 0 && (drop == null || drop < 0.8 * now) && (standing == null || standing < 0.1 * now) && (hip == null || hip > 0.1 * now)
        return Look(now, hips.add(ms, hip), knees.add(ms, knee), right)
    }

    private val BodySide.floor: BodyPoint get() = if (elbow.y > wrist.y) elbow else wrist

    /** How far a joint is above the line from the hands to the feet. Null from the front, where that line cannot be seen. */
    private fun BodySide.lift(joint: BodyPoint): BodySide.Seen? {
        val along = ankle.x - floor.x
        if (abs(along) < 1.6 * (floor.y - shoulder.y)) return null
        val ground = floor.y + (ankle.y - floor.y) * (joint.x - floor.x) / along
        return height(joint, joint.copy(y = ground, confidence = minOf(floor.confidence, ankle.confidence)))
    }

    private companion object {
        const val STEADY_MS = 400L
        const val SETTLE_MS = 3000L
        const val SLIP_MS = 1000L
        const val BLINK_MS = 1500L
        const val GONE_MS = 10_000L
    }
}
