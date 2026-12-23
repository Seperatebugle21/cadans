package app.cadans

import app.cadans.training.BodyPoint
import app.cadans.training.BodySide
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** A place in the room, in metres: x along the body, y up, z to the left. */
data class Spot(val x: Double, val y: Double, val z: Double) {
    operator fun plus(o: Spot) = Spot(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Spot) = Spot(x - o.x, y - o.y, z - o.z)
    operator fun times(f: Double) = Spot(x * f, y * f, z * f)
    infix fun dot(o: Spot) = x * o.x + y * o.y + z * o.z
    val length get() = sqrt(this dot this)
}

/** The joints of one half of a body in the room: shoulder, elbow, wrist, hip, knee and ankle. */
data class Half(val shoulder: Spot, val elbow: Spot, val wrist: Spot, val hip: Spot, val knee: Spot, val ankle: Spot)

/** Bodies of an average size in the positions that the camera has to recognise. */
object Pose {
    /** The elbow or the knee between two fixed ends, bent towards [side]. */
    private fun bend(from: Spot, to: Spot, first: Double, second: Double, side: Spot): Spot {
        val way = to - from
        val far = way.length.coerceAtMost(first + second - 0.001)
        val unit = way * (1 / way.length)
        val along = (first * first - second * second + far * far) / (2 * far)
        val out = side - unit * (side dot unit)
        return from + unit * along + out * (sqrt(maxOf(0.0, first * first - along * along)) / out.length)
    }

    private fun both(half: (Double) -> Half) = half(1.0) to half(-1.0)

    /** [depth] is 0 on straight arms and 1 with the chest just above the floor. */
    fun pushUp(depth: Double) = both { s ->
        val shoulder = Spot(0.02, 0.56 - 0.42 * depth, 0.19 * s)
        val wrist = Spot(0.0, 0.03, 0.27 * s)
        val ankle = Spot(1.32, 0.09, 0.1 * s)
        val body = ankle - shoulder
        Half(shoulder, bend(shoulder, wrist, 0.29, 0.26, Spot(0.7, 0.1, 0.7 * s)), wrist, shoulder + body * 0.39 + Spot(0.0, 0.0, -0.02 * s), shoulder + body * 0.7, ankle)
    }

    /** [depth] is 0 standing and 1 with the hips below the knees. */
    fun squat(depth: Double) = both { s ->
        val ankle = Spot(0.0, 0.09, 0.17 * s)
        val hip = Spot(0.3 * depth, 0.94 - 0.52 * depth, 0.12 * s)
        val shoulder = hip + Spot(-0.32 * depth, 0.5 - 0.08 * depth, 0.07 * s)
        Half(shoulder, shoulder + Spot(-0.25, -0.1, 0.0), shoulder + Spot(-0.4, 0.05, -0.1 * s), hip, bend(hip, ankle, 0.43, 0.43, Spot(-1.0, 0.0, 0.5 * s)), ankle)
    }

    /** [step] says how far the legs are apart while walking, from -1 to 1. */
    fun walk(step: Double) = both { s ->
        val hip = Spot(0.0, 0.92, 0.12 * s)
        val shoulder = Spot(0.0, 1.42, 0.19 * s)
        val swing = step * s
        val ankle = Spot(-0.32 * swing, 0.09 + 0.12 * maxOf(0.0, swing) * (1 - swing), 0.1 * s)
        Half(shoulder, shoulder + Spot(0.1 * swing, -0.28, 0.04 * s), shoulder + Spot(0.0, -0.53, 0.05 * s), hip, bend(hip, ankle, 0.43, 0.43, Spot(-1.0, 0.0, 0.0)), ankle)
    }

    /** On the elbows. [fall] lets the whole body sink to the floor, [sag] only the hips and [knees] only the knees. */
    fun plank(fall: Double = 0.0, sag: Double = 0.0, knees: Double = 0.0) = both { s ->
        val shoulder = Spot(0.0, 0.33 - 0.2 * fall, 0.19 * s)
        val ankle = Spot(1.32, 0.09, 0.1 * s)
        val lowest = maxOf(fall, sag)
        Half(
            shoulder, Spot(0.02 + 0.05 * fall, 0.03 + 0.03 * fall, (0.2 + 0.12 * fall) * s), Spot(-0.24, 0.03, 0.06 * s),
            Spot(0.5, 0.3 - 0.19 * lowest, 0.12 * s), Spot(0.92, 0.2 - 0.14 * maxOf(lowest, knees), 0.1 * s), ankle,
        )
    }

    fun mix(a: Pair<Half, Half>, b: Pair<Half, Half>, part: Double): Pair<Half, Half> {
        fun mix(a: Spot, b: Spot) = a + (b - a) * part
        fun mix(a: Half, b: Half) = Half(mix(a.shoulder, b.shoulder), mix(a.elbow, b.elbow), mix(a.wrist, b.wrist), mix(a.hip, b.hip), mix(a.knee, b.knee), mix(a.ankle, b.ankle))
        return mix(a.first, b.first) to mix(a.second, b.second)
    }
}

/**
 * A phone on the floor or on a chair. [turned] is where it stands: 0 beside the body and 90 in front of the head.
 * The joints tremble in the pictures, some pictures find nobody and in some of them a joint is plainly wrong.
 */
class Lens(private val turned: Double, private val fps: Int = 20, private val height: Double = 0.4, private val away: Double = 2.2, seed: Int = 1, private val see: (Long, BodySide?, BodySide?) -> Unit) {
    private val random = Random(seed)
    var ms = 1000L
        private set
    private var pose = Pose.walk(0.0)

    fun show(now: Pair<Half, Half>) {
        pose = now
        ms += 1000L / fps + random.nextInt(-8, 9)
        if (random.nextDouble() < 0.04) see(ms, null, null) else see(ms, picture(now.first, 1.0), picture(now.second, -1.0))
    }

    fun nobody(seconds: Double) = repeat((seconds * fps).toInt()) {
        ms += 1000L / fps
        see(ms, null, null)
    }

    fun hold(seconds: Double) = repeat((seconds * fps).toInt()) { show(pose) }

    fun move(seconds: Double, at: (Double) -> Pair<Half, Half>) {
        val steps = maxOf(1, (seconds * fps).toInt())
        for (i in 1..steps) show(at((1 - cos(PI * i / steps)) / 2))
    }

    fun to(next: Pair<Half, Half>, seconds: Double) {
        val from = pose
        move(seconds) { Pose.mix(from, next, it) }
    }

    /** One repetition: down to [depth] and up again. */
    fun rep(seconds: Double, depth: Double = 1.0, pose: (Double) -> Pair<Half, Half>) {
        move(seconds / 2) { pose(it * depth) }
        move(seconds / 2) { pose((1 - it) * depth) }
    }

    private fun picture(half: Half, side: Double): BodySide {
        // Seen from the side, the arm and the leg behind the body are harder to find.
        val hidden = cos(turned * PI / 180) * side < -0.5
        fun point(spot: Spot): BodyPoint {
            val middle = spot - Spot(0.5, 0.0, 0.0)
            val a = turned * PI / 180
            val across = middle.x * cos(a) - middle.z * sin(a)
            val near = middle.x * sin(a) + middle.z * cos(a)
            val depth = away - near * (if (turned > 45) -1 else 1)
            val wrong = if (random.nextDouble() < 0.01) random.nextDouble(-0.3, 0.3) else 0.0
            fun tremble() = (random.nextDouble() + random.nextDouble() - 1) * if (hidden) 0.03 else 0.015
            return BodyPoint((across + tremble() + wrong) / depth * 500 + 240, (height - spot.y + tremble() + wrong) / depth * 500 + 320, if (hidden) random.nextDouble(0.2, 0.6) else random.nextDouble(0.7, 1.0))
        }
        return half.run { BodySide(point(shoulder), point(elbow), point(wrist), point(hip), point(knee), point(ankle)) }
    }
}
