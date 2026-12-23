package app.cadans.session

import app.cadans.model.Exercise
import app.cadans.model.Experience
import kotlin.math.abs
import kotlin.random.Random

/**
 * Puts a session together. Every kind has its exercises in the order in which they are pleasant to do. A short session
 * takes the most important ones, and which of the choices it takes differs from time to time.
 */
internal class SessionMaker(private val experience: Experience, private val exercise: (String) -> Exercise?) {
    /** One place in the row. The lower [rank], the sooner it is in a short session. A star means that it has two sides. */
    private class Spot(val rank: Int, val choices: List<String>, val weight: Double = 1.0)

    /** [lead] is the time between two exercises, [ideal] how long one of them takes, [rounds] whether everything can be done again. */
    private class Plan(val lead: Int, val ideal: Int, val rounds: Boolean, val spots: List<Spot>)

    fun make(kind: SessionKind, minutes: Int, turn: Int): Session {
        val plan = plans.getValue(kind)
        val random = Random(turn * 31 + kind.ordinal)
        val total = minutes * 60
        val poses = plan.spots.map { spot -> spot to pick(spot, random) }
        fun time(spot: Spot, sided: Boolean) = if (sided) plan.lead + SWITCH + 2 * plan.ideal else plan.lead + (plan.ideal * spot.weight).toInt()

        fun time(row: List<Pair<Spot, Pair<Exercise, Boolean>>>) = row.sumOf { (spot, pose) -> time(spot, pose.second) }

        /** What fits in [room] seconds, the most important first. The first ones always come along, however short it is. */
        fun fitting(all: List<Pair<Spot, Pair<Exercise, Boolean>>>, room: Int): List<Pair<Spot, Pair<Exercise, Boolean>>> {
            val chosen = mutableSetOf<Int>()
            var used = 0
            for (index in all.indices.sortedBy { all[it].first.rank }) {
                val more = time(listOf(all[index]))
                if (all[index].first.rank == 1 || used + more <= room) {
                    chosen += index
                    used += more
                }
            }
            return all.filterIndexed { index, _ -> index in chosen }
        }
        val row = if (!plan.rounds) fitting(poses, total) else {
            // What closes the session comes only once. As many rounds as make every exercise about as long as it should be.
            val end = poses.last()
            val room = total - time(listOf(end))
            (1..4).map { times -> List(times) { fitting(poses.dropLast(1), room / times) }.flatten() }.minBy { abs(time(it) - room) } + end
        }
        return Session(kind, minutes, turn, steps(row, plan, total))
    }

    /** The steps that together take exactly [total] seconds. */
    private fun steps(row: List<Pair<Spot, Pair<Exercise, Boolean>>>, plan: Plan, total: Int): List<SessionStep> {
        val turns = row.flatMap { (spot, pose) -> if (pose.second) listOf(spot to Side.First, spot to Side.Second) else listOf(spot to Side.Both) }
        val exercises = row.flatMap { (_, pose) -> List(if (pose.second) 2 else 1) { pose.first } }
        val leads = turns.mapIndexed { index, (_, side) -> if (index == 0) FIRST else if (side == Side.Second) SWITCH else plan.lead }
        val unit = (total - leads.sum()) / turns.sumOf { it.first.weight }
        val holds = turns.map { (spot, _) -> ((unit * spot.weight).toInt() / 5 * 5).coerceAtLeast(10) }.toMutableList()
        // What is left over goes to the exercises from the end on, five seconds each, and the last bit to the last one.
        var left = total - leads.sum() - holds.sum()
        var index = holds.lastIndex
        while (left >= 5) {
            holds[index] += 5
            left -= 5
            index = if (index == 0) holds.lastIndex else index - 1
        }
        holds[holds.lastIndex] += left
        return turns.indices.map { SessionStep(exercises[it], turns[it].second, leads[it], holds[it]) }
    }

    /** One of the choices of a place that is not too hard, with whether it has two sides. */
    private fun pick(spot: Spot, random: Random): Pair<Exercise, Boolean> {
        val all = spot.choices.map { (exercise(it.removeSuffix("*")) ?: error("No exercise $it")) to it.endsWith('*') }
        return all.filter { it.first.level <= experience }.ifEmpty { listOf(all.minBy { it.first.level }) }.random(random)
    }

    companion object {
        /** The seconds before the first exercise, and those to change sides. */
        private const val FIRST = 10
        private const val SWITCH = 5

        private fun spot(rank: Int, vararg choices: String) = Spot(rank, choices.toList())
        private fun rest(rank: Int, vararg choices: String) = Spot(rank, choices.toList(), 1.6)

        private val plans = mapOf(
            SessionKind.Yoga to Plan(
                8, 40, false,
                listOf(
                    spot(1, "easy-pose", "mountain-pose"), spot(1, "cat-cow"), spot(3, "thread-the-needle*", "puppy-pose"), spot(1, "downward-facing-dog"),
                    spot(2, "low-crescent-lunge*", "lizard-pose*"), spot(3, "standing-forward-fold", "half-forward-fold", "ragdoll-pose"), spot(3, "chair-pose"),
                    spot(4, "warrior-i*", "crescent-lunge*"), spot(1, "warrior-ii*"), spot(3, "triangle-pose*", "extended-side-angle-pose*", "reverse-warrior*"),
                    spot(3, "tree-pose*", "eagle-pose*", "warrior-iii*"), spot(5, "wide-legged-forward-fold"), spot(5, "garland-pose", "goddess-pose"),
                    spot(2, "cobra-pose", "sphinx-pose", "upward-facing-dog"), spot(5, "locust-pose"), spot(2, "childs-pose", "wide-knee-childs-pose"),
                    spot(4, "pigeon-pose*", "cow-face-pose*"), spot(4, "bridge-pose"), spot(4, "seated-forward-fold", "head-to-knee-pose*"),
                    spot(3, "supine-spinal-twist*"), spot(5, "happy-baby-pose", "reclined-butterfly"), rest(1, "corpse-pose"),
                ),
            ),
            SessionKind.Evening to Plan(
                8, 60, false,
                listOf(
                    spot(3, "neck-tilt"), spot(1, "cat-cow"), spot(1, "wide-knee-childs-pose", "childs-pose"), spot(3, "thread-the-needle*"), spot(4, "puppy-pose"),
                    spot(1, "seated-forward-fold"), spot(2, "butterfly-stretch", "bound-angle-pose"), spot(4, "sleeping-pigeon-pose*", "head-to-knee-pose*"), spot(3, "happy-baby-pose"),
                    spot(2, "supine-spinal-twist*"), spot(4, "reclined-butterfly"), rest(2, "legs-up-the-wall"), rest(1, "corpse-pose"),
                ),
            ),
            SessionKind.StretchLegs to Plan(
                7, 35, false,
                listOf(
                    spot(1, "calf-stretch-hands-against-wall*", "calf-stretch-elbows-against-wall*"), spot(4, "bent-knee-calf-stretch-against-the-wall*"), spot(3, "standing-toe-touches"),
                    spot(3, "side-lunge-stretch", "kneeling-adductor-stretch", "frog-stretch"), spot(1, "kneeling-hip-flexor*", "couch-stretch*"), spot(5, "kneeling-shin-stretch"),
                    spot(4, "sit-squats"), spot(2, "on-your-side-quad-stretch*", "lying-prone-quadriceps*"), spot(1, "90-90-hamstring*", "leg-up-hamstring-stretch*"),
                    spot(2, "lying-glute*", "seated-glute*", "seated-figure-four-stretch*"), spot(3, "butterfly-stretch"), spot(4, "lying-crossover*"), spot(4, "hug-knees-to-chest"), spot(2, "childs-pose"),
                ),
            ),
            SessionKind.StretchUpper to Plan(
                7, 35, false,
                listOf(
                    spot(3, "shoulder-circles", "elbow-circles"), spot(2, "neck-tilt", "side-neck-stretch"), spot(4, "upper-trapezius-stretch"), spot(1, "cross-body-shoulder-stretch*"),
                    spot(1, "overhead-triceps*", "triceps-stretch*"), spot(1, "doorway-chest-stretch", "wall-chest-stretch*"), spot(3, "wall-biceps-stretch*"), spot(1, "wall-lat-stretch", "one-arm-against-wall*"),
                    spot(3, "forearm-flexor-stretch*", "prayer-stretch"), spot(4, "clasped-hands-chest-opener"), spot(4, "standing-lateral-stretch*"), spot(5, "eagle-arms-stretch"),
                    spot(4, "thread-the-needle*", "open-book-stretch*"), spot(3, "cat-stretch"), spot(2, "childs-pose"),
                ),
            ),
            SessionKind.StretchAll to Plan(
                7, 35, false,
                listOf(
                    spot(3, "neck-tilt"), spot(2, "cross-body-shoulder-stretch*"), spot(4, "overhead-triceps*"), spot(1, "doorway-chest-stretch", "wall-chest-stretch*"), spot(3, "standing-lateral-stretch*"),
                    spot(2, "calf-stretch-hands-against-wall*"), spot(4, "standing-toe-touches"), spot(5, "side-lunge-stretch", "frog-stretch"), spot(1, "kneeling-hip-flexor*"), spot(3, "on-your-side-quad-stretch*"),
                    spot(3, "cat-stretch"), spot(5, "thread-the-needle*"), spot(1, "90-90-hamstring*", "leg-up-hamstring-stretch*"), spot(2, "lying-glute*", "seated-glute*"), spot(5, "butterfly-stretch"),
                    spot(4, "supine-spinal-twist*"), spot(1, "childs-pose"),
                ),
            ),
            SessionKind.WarmUp to Plan(
                5, 30, false,
                listOf(
                    spot(1, "march-in-place", "step-jack"), spot(1, "arm-circles", "arm-swing"), spot(4, "shoulder-circles", "scapular-circle"), spot(2, "cat-cow"), spot(2, "standing-hip-circles", "standing-hip-controlled-rotation"),
                    spot(3, "standing-trunk-twist"), spot(2, "leg-swing-front-to-back*"), spot(4, "leg-swing-side-to-side*"), spot(3, "knee-to-wall-ankle-mobilization*", "ankle-circles"), spot(1, "bodyweight-squat", "squat-to-stand"),
                    spot(3, "inchworm"), spot(1, "worlds-greatest-stretch*"), spot(3, "butt-lift-bridge"), spot(4, "bodyweight-hip-hinge-good-morning"), spot(4, "bodyweight-lunge", "walking-knee-hug"),
                    spot(2, "jumping-jacks", "high-knees", "jog-in-place"),
                ),
            ),
            SessionKind.Core to Plan(
                12, 35, true,
                listOf(
                    spot(1, "dead-bug", "bird-dog"), spot(1, "plank", "high-plank", "knee-plank"), spot(2, "crunches", "air-bike", "cross-body-crunch"), spot(1, "knee-side-plank*", "high-side-plank*"),
                    spot(2, "glute-bridge-hold", "glute-bridge-march"), spot(3, "superman-hold", "swimmer"), spot(3, "mountain-climbers", "plank-shoulder-tap"), spot(4, "russian-twist"), spot(4, "reverse-crunch", "lying-leg-raise"),
                    spot(5, "hollow-hold", "dead-bug-hold"), spot(1, "childs-pose", "cobra-pose"),
                ),
            ),
            SessionKind.Pilates to Plan(
                9, 40, false,
                listOf(
                    spot(1, "pilates-hundred"), spot(2, "pilates-roll-up"), spot(3, "pilates-single-leg-circle*"), spot(4, "rolling-like-a-ball"), spot(1, "pilates-single-leg-stretch"), spot(2, "pilates-double-leg-stretch"),
                    spot(4, "pilates-scissors"), spot(3, "pilates-spine-stretch"), spot(3, "pilates-saw"), spot(1, "pilates-swan"), spot(4, "pilates-single-leg-kick"), spot(3, "glute-bridge-march", "bridge-pose"),
                    spot(3, "side-lying-leg-raise*", "clamshell*"), spot(5, "pilates-teaser"), spot(4, "swimmer"), spot(5, "pilates-double-leg-kick"), spot(2, "mermaid-stretch*"), spot(1, "childs-pose"),
                ),
            ),
        )

        /** Everything that can be in a session, for the test that looks whether it exists. */
        internal val used: Set<String> get() = plans.values.flatMap { plan -> plan.spots.flatMap { it.choices } }.toSet()
    }
}
