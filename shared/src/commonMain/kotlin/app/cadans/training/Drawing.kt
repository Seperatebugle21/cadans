package app.cadans.training

import app.cadans.model.Muscle
import kotlin.math.hypot

/** What a part of a drawing is, which decides its colour. [Gap] has the colour of the background and keeps limbs apart. */
enum class Ink { Far, Body, Gap, Gear, Prop, Muscle }

enum class ShapeKind { Line, Dot, Ring, Area }

/**
 * One shape, measured in metres with up as positive. [width] is how thick a line or the edge of an area is, or the radius
 * of a dot or ring. [points] has x and y in turns.
 */
class FigureShape(val ink: Ink, val kind: ShapeKind, val width: Double, val points: List<Double>)

/** What to draw at one moment. */
class FigurePicture(val shapes: List<FigureShape>, val opacity: Double)

/**
 * How an exercise is done, as a figure that moves. The poses come from tools/drawings and are stored by pack.py.
 * The muscles that do the work are drawn on top of the figure.
 */
class Drawing private constructor(
    private val loop: Boolean,
    private val once: Boolean,
    private val fromSide: Boolean,
    private val pace: Double,
    private val rest: Double,
    /** Whether there is ground to draw, at height 0. */
    val floor: Boolean,
    /** The frame that everything stays in, in metres. */
    val left: Double,
    val bottom: Double,
    val width: Double,
    val height: Double,
    private val frames: Int,
    /** x and y for every frame, or only once for a point that stands still. */
    private val tracks: List<DoubleArray>,
    private val shapes: List<Shape>,
    private val muscles: List<Muscle>,
) {
    private class Shape(val ink: Ink, val kind: ShapeKind, val width: Double, val part: Part, val points: List<Int>)

    private enum class Part { None, Head, Neck, Torso, Arm, Fore, Thigh, Shin, Foot, Arm2, Fore2, Thigh2, Shin2, Foot2, Hand }

    /** One way through the poses, without going back. */
    private val run = pace * (if (loop) frames else frames - 1) / STEPS

    /** How long it takes before everything repeats. 0 for a drawing that does not move. */
    val seconds: Double = when {
        frames == 1 -> 0.0
        loop -> run
        once -> run + 2 * rest + 2 * FADE
        else -> 2 * (run + rest)
    }

    val moves: Boolean get() = seconds > 0

    /** The picture after [time] seconds. */
    fun at(time: Double): FigurePicture {
        if (!moves || !time.isFinite()) return FigurePicture(strokes(0.0), 1.0)
        val t = time.mod(seconds)
        return when {
            loop -> FigurePicture(strokes(t / run * frames), 1.0)
            once -> FigurePicture(strokes(eased((t - FADE - rest / 2) / run) * (frames - 1)), (minOf(t, seconds - t) / FADE).coerceIn(0.0, 1.0))
            t < run + rest -> FigurePicture(strokes(eased((t - rest / 2) / run) * (frames - 1)), 1.0)
            else -> FigurePicture(strokes(eased(1 - (t - run - rest * 1.5) / run) * (frames - 1)), 1.0)
        }
    }

    /** For who prefers no movement: how it starts and the pose that is farthest from it. */
    fun start(): List<FigureShape> = strokes(0.0)

    fun end(): List<FigureShape> = strokes(if (loop) (frames / 2).toDouble() else (frames - 1).toDouble())

    /** Slow at both ends and even in between. */
    private fun eased(u: Double): Double {
        val x = u.coerceIn(0.0, 1.0)
        val ramp = minOf(0.5, 0.6 * STEPS / (frames - 1))
        val top = 1 / (1 - ramp)
        return when {
            x < ramp -> top * x * x / (2 * ramp)
            x > 1 - ramp -> 1 - top * (1 - x) * (1 - x) / (2 * ramp)
            else -> top * (x - ramp / 2)
        }
    }

    private fun strokes(frame: Double): List<FigureShape> {
        val i = frame.toInt().coerceIn(0, frames - 1)
        val next = if (loop) (i + 1) % frames else minOf(i + 1, frames - 1)
        val u = frame - i
        fun point(track: Int): Spot {
            val places = tracks[track]
            if (places.size == 2) return Spot(places[0], places[1])
            return Spot(places[2 * i] + (places[2 * next] - places[2 * i]) * u, places[2 * i + 1] + (places[2 * next + 1] - places[2 * i + 1]) * u)
        }
        val placed = shapes.map { shape -> shape.points.map(::point) }
        val body = shapes.indices.filter { shapes[it].part != Part.None }.associate { shapes[it].part to placed[it] }
        val out = ArrayList<FigureShape>(shapes.size + 8)
        fun worked(after: Part) = muscles.forEach { muscle -> if (layer(muscle) == after) out += marks(muscle, body) }
        shapes.forEachIndexed { n, shape ->
            out += FigureShape(shape.ink, shape.kind, shape.width, placed[n].flatMap { listOf(it.x, it.y) })
            // Each muscle comes right after the part it lies on, so that whatever is in front of that part stays in front.
            if (shape.part != Part.None) worked(shape.part)
        }
        return out
    }

    private data class Spot(val x: Double, val y: Double) {
        operator fun plus(o: Spot) = Spot(x + o.x, y + o.y)
        operator fun minus(o: Spot) = Spot(x - o.x, y - o.y)
        operator fun times(n: Double) = Spot(x * n, y * n)
        fun toward(o: Spot, u: Double) = this + (o - this) * u
        fun unit(): Spot = hypot(x, y).let { if (it > 0) Spot(x / it, y / it) else Spot(0.0, 0.0) }

        /** A quarter turn to the left. */
        fun left() = Spot(-y, x)
    }

    private fun layer(muscle: Muscle): Part = when (muscle) {
        Muscle.Quads, Muscle.Hamstrings, Muscle.Glutes, Muscle.Adductors, Muscle.Abductors, Muscle.Calves -> if (fromSide) Part.Thigh else Part.Torso
        Muscle.Shoulders, Muscle.Biceps, Muscle.Triceps, Muscle.Forearms -> if (fromSide) Part.Fore else Part.Fore2
        else -> Part.Torso
    }

    private fun mark(width: Double, vararg points: Spot) =
        FigureShape(Ink.Muscle, if (points.size == 1) ShapeKind.Dot else ShapeKind.Line, width, points.flatMap { listOf(it.x, it.y) })

    /** A line on a limb between two parts of its length, [off] metres from the middle. Seen from the side, positive is the front. */
    private fun on(limb: List<Spot>, from: Double, to: Double, off: Double, width: Double): FigureShape {
        val aside = (limb[1] - limb[0]).unit().left() * off
        return mark(width, limb[0].toward(limb[1], from) + aside, limb[0].toward(limb[1], to) + aside)
    }

    private fun marks(muscle: Muscle, body: Map<Part, List<Spot>>): List<FigureShape> {
        val torso = body[Part.Torso].orEmpty()
        val neck = body[Part.Neck].orEmpty()
        if (layer(muscle) != Part.Torso || (!fromSide && muscle in LEGS)) return if (fromSide) limb(muscle, body, "", torso) else limb(muscle, body, "", torso) + limb(muscle, body, "2", torso)
        if (neck.size < 2) return emptyList()
        return if (fromSide) trunk(muscle, torso, neck) else front(muscle, torso, neck)
    }

    private fun limb(muscle: Muscle, body: Map<Part, List<Spot>>, side: String, torso: List<Spot>): List<FigureShape> {
        fun part(one: Part, other: Part) = body[if (side.isEmpty()) one else other]?.takeIf { it.size >= 2 }
        val thigh = part(Part.Thigh, Part.Thigh2)
        val shin = part(Part.Shin, Part.Shin2)
        val arm = part(Part.Arm, Part.Arm2)
        val fore = part(Part.Fore, Part.Fore2)
        // From the front only what is on the inside or the outside is not in the middle.
        val front = if (fromSide) 1.0 else 0.0
        val outside = if (fromSide) 0.0 else if (side.isEmpty()) 0.022 else -0.022
        return listOfNotNull(
            when (muscle) {
                Muscle.Quads -> thigh?.let { on(it, 0.18, 0.88, 0.022 * front, 0.062) }
                Muscle.Hamstrings -> thigh?.let { on(it, 0.18, 0.88, -0.022 * front, 0.062) }
                Muscle.Adductors -> thigh?.let { on(it, 0.12, 0.8, -outside, 0.055) }
                Muscle.Abductors -> thigh?.let { on(it, 0.05, 0.6, outside, 0.055) }
                Muscle.Calves -> shin?.let { on(it, 0.12, 0.55, -0.014 * front, 0.05) }
                Muscle.Biceps -> arm?.let { on(it, 0.2, 0.82, 0.012 * front, 0.05) }
                Muscle.Triceps -> arm?.let { on(it, 0.2, 0.82, -0.012 * front, 0.05) }
                Muscle.Forearms -> fore?.let { on(it, 0.1, 0.75, 0.0, 0.042) }
                Muscle.Shoulders -> arm?.let { mark(0.05, it[0]) }
                Muscle.Glutes -> when {
                    thigh == null -> null
                    fromSide && torso.size >= 2 -> mark(0.058, torso[0] + (torso[1] - torso[0]).unit().left() * 0.038)
                    else -> mark(0.052, thigh[0])
                }
                else -> null
            },
        )
    }

    /** The trunk from the side: hip, waist and shoulder. */
    private fun trunk(muscle: Muscle, torso: List<Spot>, neck: List<Spot>): List<FigureShape> {
        if (torso.size < 3) return emptyList()
        val (hip, waist, shoulder) = torso
        val low = (waist - hip).unit()
        val high = (shoulder - waist).unit()
        fun near(place: Spot, up: Spot, forward: Double, along: Double) = place - up.left() * forward + up * along
        return listOfNotNull(
            when (muscle) {
                Muscle.Chest -> mark(0.075, near(shoulder, high, 0.055, -0.05), near(waist, high, 0.055, 0.07))
                Muscle.UpperBack -> mark(0.07, near(shoulder, high, -0.058, -0.04), near(waist, high, -0.058, 0.08))
                Muscle.Lats -> mark(0.07, near(shoulder, high, -0.058, -0.09), near(waist, high, -0.058, 0.0))
                Muscle.LowerBack -> mark(0.06, near(waist, low, -0.062, 0.0), near(hip, low, -0.062, 0.09))
                Muscle.Abs -> mark(0.065, near(waist, low, 0.06, 0.06), near(hip, low, 0.06, 0.05))
                Muscle.Traps -> mark(0.06, near(shoulder, high, -0.06, -0.03), near(shoulder, high, -0.03, 0.06))
                Muscle.Neck -> mark(0.05, neck[0], neck[1])
                else -> null
            },
        )
    }

    /** The trunk from the front or the back: the corners of its shape, first down one side and then up the other. */
    private fun front(muscle: Muscle, torso: List<Spot>, neck: List<Spot>): List<FigureShape> {
        if (torso.size < 6) return emptyList()
        fun across(row: Int, x: Double) = torso[row].toward(torso[5 - row], x)
        fun upper(x: Double, y: Double) = across(0, x).toward(across(1, x), y)
        fun lower(x: Double, y: Double) = across(1, x).toward(across(2, x), y)
        fun both(line: (Double) -> FigureShape) = listOf(line(0.0), line(1.0))
        fun at(side: Double, x: Double) = if (side == 0.0) x else 1 - x
        return when (muscle) {
            Muscle.Chest, Muscle.UpperBack -> both { mark(0.085, upper(at(it, 0.2), 0.3), upper(at(it, 0.4), 0.36)) }
            Muscle.Lats -> both { mark(0.06, upper(at(it, 0.1), 0.45), upper(at(it, 0.16), 0.98)) }
            Muscle.LowerBack -> listOf(mark(0.09, lower(0.5, 0.05), lower(0.5, 0.6)))
            Muscle.Abs -> listOf(mark(0.09, upper(0.5, 0.75), lower(0.5, 0.6)))
            Muscle.Traps -> both { mark(0.055, upper(at(it, 0.15), 0.02), neck[1]) }
            Muscle.Neck -> listOf(mark(0.05, neck[0], neck[1]))
            else -> emptyList()
        }
    }

    private class Reader(private val bytes: ByteArray) {
        private var at = 0
        val done get() = at == bytes.size

        fun next(): Int {
            var value = 0
            var shift = 0
            while (true) {
                val byte = bytes[at++].toInt()
                value = value or (byte and 127 shl shift)
                if (byte >= 0) return value
                shift += 7
                require(shift < 28)
            }
        }

        fun signed(): Int = next().let { (it ushr 1) xor -(it and 1) }

        fun count(max: Int): Int = next().also { require(it in 1..max) }
    }

    companion object {
        /** Pictures from one pose to the next, as in tools/drawings/figure.py. */
        private const val STEPS = 6
        private const val FADE = 0.25
        private const val VERSION = 1
        private const val PER_METRE = 500.0
        private val LEGS = setOf(Muscle.Quads, Muscle.Hamstrings, Muscle.Glutes, Muscle.Adductors, Muscle.Abductors, Muscle.Calves)

        /** Null when there is nothing to show, also when the data is not what this version of the app expects. */
        fun read(bytes: ByteArray?, muscles: List<Muscle>): Drawing? {
            if (bytes == null || bytes.isEmpty()) return null
            return runCatching { parse(Reader(bytes), muscles) }.getOrNull()
        }

        private fun parse(data: Reader, muscles: List<Muscle>): Drawing {
            require(data.next() == VERSION)
            val flags = data.next()
            val pace = data.count(1000) / 100.0
            val rest = data.next().also { require(it <= 1000) } / 100.0
            val (left, lowest, width, tall) = List(4) { data.signed() / PER_METRE }
            require(width > 0 && tall > 0)
            // The ground is always in the frame, also under somebody who hangs.
            val gap = if ((flags and 4 != 0) && lowest > 0) lowest else 0.0
            val frames = data.count(400)
            val tracks = List(data.count(400)) {
                val places = DoubleArray(if (data.next() == 0) 2 else 2 * frames)
                var x = 0
                var y = 0
                for (i in places.indices step 2) {
                    x += data.signed()
                    y += data.signed()
                    places[i] = x / PER_METRE
                    places[i + 1] = y / PER_METRE
                }
                places
            }
            val shapes = List(data.count(400)) {
                val ink = Ink.entries[data.next()]
                val kind = ShapeKind.entries[data.next()]
                val thick = data.next() / PER_METRE
                val part = Part.entries[data.next()]
                Shape(ink, kind, thick, part, List(data.count(60)) { data.next().also { require(it in tracks.indices) } })
            }
            require(data.done)
            return Drawing(
                loop = flags and 1 != 0, once = flags and 2 != 0, floor = flags and 4 != 0, fromSide = flags and 8 != 0,
                pace = pace, rest = rest, left = left, bottom = lowest - gap, width = width, height = tall + gap,
                frames = frames, tracks = tracks, shapes = shapes, muscles = muscles,
            )
        }
    }
}
