package app.cadans.training

import app.cadans.model.Equipment
import app.cadans.model.Exercise
import app.cadans.model.MovementPattern
import app.cadans.model.Muscle
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.exp
import kotlin.math.hypot

/**
 * What the camera follows in a repetition. For push-ups and squats that is the whole body, so it also knows whether
 * somebody went deep enough. For the others it is one joint, which has to move at least [swing] degrees.
 */
enum class CountedMove(internal val swing: Double) {
    PushUp(32.0), Squat(32.0), Knee(40.0), Hip(35.0), Elbow(45.0), Shoulder(35.0);

    companion object {
        /** Null when a camera cannot see a repetition reliably, for instance with crunches, calf raises or a hold. */
        fun of(exercise: Exercise?): CountedMove? = when {
            exercise == null || exercise.category !in setOf("strength", "powerlifting") -> null
            exercise.id in ODD -> ODD[exercise.id]
            UNSEEN.containsMatchIn(exercise.id) -> null
            // One leg stays straight, so only the knee of the other one tells something.
            ONE_KNEE.containsMatchIn(exercise.id) -> Knee
            else -> when (exercise.movement) {
                MovementPattern.Squat, MovementPattern.Lunge -> if (exercise.equipment == Equipment.Machine && !exercise.id.startsWith("smith")) Knee else Squat
                MovementPattern.Hinge -> Hip
                MovementPattern.PushHorizontal -> if (PUSH_UP.containsMatchIn(exercise.id) && !UPRIGHT.containsMatchIn(exercise.id)) PushUp else Elbow
                MovementPattern.PushVertical, MovementPattern.PullHorizontal, MovementPattern.PullVertical -> Elbow
                MovementPattern.Isolation -> when (exercise.primary.firstOrNull()) {
                    Muscle.Biceps, Muscle.Triceps -> Elbow
                    Muscle.Quads, Muscle.Hamstrings -> Knee
                    Muscle.Shoulders -> Shoulder
                    else -> null
                }
                else -> null
            }
        }

        private val PUSH_UP = Regex("push-?ups?")

        /** Push-ups in which the hands or the hips are so high, or the arms stay so low, that the body does not go down as in the others. */
        private val UPRIGHT = Regex("^wall-push|sphinx|tiger-bend|pike-push")

        private val ONE_KNEE = Regex("step-up|step-down|(lateral|side)-lunge|cossack|pistol|shrimp|skater-squat|suspended-single-leg-squat")

        /** No joint that a camera follows bends far enough, or it bends more than once in one repetition. */
        private val UNSEEN = Regex(
            "rotation|cuban|halo|arm-circle|dislocate|climb|skin-the-cat|ice-cream|lever-raise|typewriter|scapular|fly-push|chest-fly|dive-bomber|hindu-push|" +
                "plank-to|pulse|bridge-march|walkout|wall-walk|to-handstand|clean-and|long-cycle|devils-press|man-maker|frog-pump|straight-leg-raise|heel-dig|" +
                "terminal-knee|short-arc|push-up-walk",
        )

        /** Named a squat or a push-up, but the body moves in another way: on the knees, only a small dip, or getting up from the floor. */
        private val ODD = mapOf(
            "kneeling-squat" to Hip, "jerk-dip-squat" to null, "smith-machine-leg-press" to Knee, "push-up-to-side-plank" to null,
            "kettlebell-turkish-get-up-lunge-style" to null, "kettlebell-turkish-get-up-squat-style" to null,
        )
    }
}

/** A place in the picture, with the same unit in both directions. [y] grows downwards. [confidence] goes from 0 to 1. */
data class BodyPoint(val x: Double, val y: Double, val confidence: Double)

/** The points of the left or the right half of the body. */
data class BodySide(val shoulder: BodyPoint, val elbow: BodyPoint, val wrist: BodyPoint, val hip: BodyPoint, val knee: BodyPoint, val ankle: BodyPoint) {
    private fun points(move: CountedMove) = when (move) {
        CountedMove.Knee, CountedMove.Squat -> Triple(hip, knee, ankle)
        CountedMove.Hip -> Triple(shoulder, hip, knee)
        CountedMove.Elbow, CountedMove.PushUp -> Triple(shoulder, elbow, wrist)
        CountedMove.Shoulder -> Triple(hip, shoulder, elbow)
    }

    internal fun angle(move: CountedMove): Seen? {
        val (a, b, c) = points(move)
        val lengths = distance(a, b) * distance(c, b)
        if (lengths <= 0.0) return null
        val degrees = acos((((a.x - b.x) * (c.x - b.x) + (a.y - b.y) * (c.y - b.y)) / lengths).coerceIn(-1.0, 1.0)) * 180 / PI
        return seen(degrees, a, b, c)
    }

    /** How far apart two joints are in height. Positive when [below] is lower in the picture. */
    internal fun height(above: BodyPoint, below: BodyPoint): Seen? = seen(below.y - above.y, above, below)

    internal val torso: Seen? get() = seen(distance(shoulder, hip), shoulder, hip)

    /** False for a picture in which the hands or the feet were put in a place where they cannot be. */
    internal fun possible(move: CountedMove): Boolean = when (move) {
        CountedMove.PushUp -> wrist.y >= shoulder.y - 0.2 * distance(shoulder, elbow)
        CountedMove.Squat -> ankle.y >= hip.y
        else -> true
    }

    /** A measure with how much it can be trusted. */
    internal class Seen(val value: Double, val weight: Double)

    internal companion object {
        fun distance(a: BodyPoint, b: BodyPoint) = hypot(a.x - b.x, a.y - b.y)

        private fun seen(value: Double, vararg points: BodyPoint): Seen? {
            val sure = points.minOf { it.confidence }
            return if (sure < USABLE) null else Seen(value, (sure - USABLE + 0.1) * (sure - USABLE + 0.1))
        }

        /** Both halves of the body together. The one that is easier to see counts the most. */
        fun average(measures: List<Seen?>): Double? {
            val found = measures.filterNotNull()
            return if (found.isEmpty()) null else found.sumOf { it.value * it.weight } / found.sumOf { it.weight }
        }

        /** The largest of both halves, when both can be seen about as well. */
        fun largest(measures: List<Seen?>): Double? {
            val found = measures.filterNotNull()
            val best = found.maxOfOrNull { it.weight } ?: return null
            return found.filter { it.weight > best * 0.3 }.maxOf { it.value }
        }

        private const val USABLE = 0.3
    }
}

/** Makes a trembling measure steady: the middle of the last few removes wrong pictures, the average after it the rest. */
internal class Steady(private val middleMs: Long = 200, private val smoothMs: Double = 50.0) {
    private val raw = ArrayDeque<Pair<Long, Double>>()
    private var value: Double? = null
    private var at = 0L

    fun add(ms: Long, measure: Double?): Double? {
        if (measure == null) return value.takeIf { ms - at < KEEP_MS }
        raw += ms to measure
        while (raw.size > 3 && ms - raw.first().first > middleMs) raw.removeFirst()
        val middle = raw.map { it.second }.sorted()[raw.size / 2]
        val old = value
        val now = if (old == null) middle else old + (middle - old) * (1 - exp(-(ms - at) / smoothMs))
        value = now
        at = ms
        return now
    }

    private companion object {
        /** A joint that is hidden for a moment stays where it was. */
        const val KEEP_MS = 400L
    }
}
