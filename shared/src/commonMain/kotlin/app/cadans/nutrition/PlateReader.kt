package app.cadans.nutrition

import app.cadans.model.Nutrient
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * What the model says about a photo. [present] has one number for each food. [food], [mass] and [rich] have one for each of the 16 by 16
 * places: whether something to eat lies there, and how many grams and kcal that is for each square centimetre when all foods that it
 * could be are taken together. The others have one for each food at each place, first all foods of the place at the top left: whether it
 * is [here], what it would [weight] in grams for each square centimetre, and whether this is the [middle] of one piece.
 */
class PlateNumbers(
    val present: FloatArray,
    val here: FloatArray,
    val weight: FloatArray,
    val middle: FloatArray,
    val food: FloatArray,
    val mass: FloatArray,
    val rich: FloatArray,
)

/**
 * Makes a list of foods with their weight and their number of pieces out of the numbers of the model. First it chooses what is on the
 * plate. Then every place with food on it is divided among those, so that each place counts once. All fixed numbers in here were
 * chosen with photos that the model was not trained with: docs/AI_MODELS.md.
 */
object PlateReader {
    /** The model is a bit too careful, so this makes real chances of what it says. */
    private const val STEEPER = 1.2
    private const val HIGHER = 0.45

    /** From here on something is on the list, and from here on the app does not ask whether it is right. */
    private const val MAYBE = 0.35
    private const val SURE = 0.6

    /** When nothing is that likely, one doubtful food is still better than an empty list. */
    private const val LAST = 0.15

    /** How much of a food has to lie at the places of another one before the two are about the same thing. */
    private const val SAME = 0.5

    /** Rice under a curry is really there too. So what is this clear only goes when it lies almost completely under the other one. */
    private const val CLEAR = 0.6
    private const val UNDER = 0.95
    private const val MOST = 7

    /** A place that is less likely to be food than this says nothing about which food it is. */
    private const val EMPTY = 0.3

    /** What stands up shows its side on a slanted photo. So a place is not as much bigger as it would be for something flat. */
    private const val ANGLE = 0.78

    /** How much the kcal of the whole plate count against those of the foods that were chosen. */
    private const val WHOLE = 0.5

    /** The model marks more than one place as the middle of a piece: this many, on pictures where people drew a box around each piece. */
    private const val AROUND = 1.9

    /** A place with less than this part of the fullest one is only the edge of a food. */
    private const val PART = 0.25

    /** How much the number of pieces counts for the weight. */
    private const val COUNTED = 0.33

    private class Seen(val index: Int, val food: PlateFood, val chance: Double, val here: DoubleArray) {
        val cover = here.sum()

        /** The part of this food that lies where [other] is. */
        fun within(other: Seen): Double = if (cover == 0.0) 0.0 else here.indices.sumOf { min(here[it], other.here[it]) } / cover
    }

    /** One of the foods on the plate: its [share] of each place, and its [grams] there. */
    private class Heap(val seen: Seen, val share: DoubleArray, val grams: DoubleArray)

    fun read(numbers: PlateNumbers, foods: List<PlateFood>, shot: PlateShot): List<PlateItem> {
        val places = (0 until PlateShot.SIDE * PlateShot.SIDE).filter(shot::covers)
        val full = places.map { likely(numbers.food[it].toDouble()) * shot.edges.inside(it) }
        val seen = foods.mapIndexed { n, food ->
            val here = DoubleArray(places.size) { if (full[it] > EMPTY) likely(numbers.here[places[it] * foods.size + n].toDouble()) else 0.0 }
            Seen(n, food, likely(numbers.present[n] * STEEPER + HIGHER), here)
        }
        val kept = choose(seen)
        val area = shot.area * shot.flatness.pow(1 - ANGLE)
        val heaps = divide(kept, numbers, places, full.map { it * area }, foods.size)
        return heaps.mapIndexedNotNull { id, heap ->
            val one = heap.seen
            val grams = heap.grams.sum()
            if (grams < least(one.food)) return@mapIndexedNotNull null
            val pieces = pieces(heap, numbers, places, foods.size, grams)
            val (x, y) = spot(heap, heaps, places)
            val others = seen.filter { it !in kept && it.food.looksLike(one.food) }.sortedByDescending { it.chance }.take(4).map { other ->
                // The same heap, but of something that is heavier or lighter.
                guess(other.food, grams * (other.food.density / one.food.density).pow(0.7), other.food.piece > 0 && pieces > 0)
            }
            val item = guess(one.food, blend(grams, one.food, pieces), pieces > 0, pieces)
            PlateItem(id, item.food, item.grams, item.pieces, x, y, sure = one.chance > SURE, others = others)
        }
    }

    /** The foods that are on the plate, the most certain one first. At a place only one of those that look alike can be. */
    private fun choose(seen: List<Seen>): List<Seen> {
        val kept = mutableListOf<Seen>()
        for (one in seen.filter { it.chance > MAYBE }.sortedByDescending { it.chance }) {
            if (kept.size == MOST) break
            val again = kept.any { other ->
                val alike = one.food.looksLike(other.food)
                // Lasagne is made of pasta, meat and tomato. Those are not there once more.
                val part = other.food.mixed || one.food.mixed
                (alike || part) && max(one.within(other), if (alike) other.within(one) else 0.0) > if (alike || one.chance < CLEAR) SAME else UNDER
            }
            if (!again) kept += one
        }
        return kept.ifEmpty { listOfNotNull(seen.maxByOrNull { it.chance }?.takeIf { it.chance > LAST }) }
    }

    /** How the weight of the places, each as big as [areas] says, is divided among what was chosen. */
    private fun divide(kept: List<Seen>, numbers: PlateNumbers, places: List<Int>, areas: List<Double>, foods: Int): List<Heap> {
        if (kept.isEmpty()) return emptyList()
        val heaps = kept.map { Heap(it, DoubleArray(places.size), DoubleArray(places.size)) }
        for ((at, place) in places.withIndex()) {
            val here = heaps.map { numbers.here[place * foods + it.seen.index].toDouble() }
            val likes = here.map { exp(it - here.max()) }
            heaps.forEachIndexed { n, heap -> heap.share[at] = likes[n] / likes.sum() }
            val weights = heaps.map { it.share[at] * numbers.weight[place * foods + it.seen.index] }
            heaps.forEachIndexed { n, heap -> heap.grams[at] = areas[at] * numbers.mass[place] * weights[n] / max(weights.sum(), 1e-6) }
        }
        // The whole plate is easier to guess than its parts, so those move halfway towards that.
        val chosen = heaps.sumOf { it.grams.sum() * (it.seen.food.food.per100g[Nutrient.Energy] ?: 0.0) / 100 }
        val whole = places.indices.sumOf { areas[it] * numbers.rich[places[it]] }
        val factor = if (chosen > 0 && whole > 0) (whole / chosen).pow(WHOLE) else 1.0
        for (heap in heaps) for (at in heap.grams.indices) heap.grams[at] *= factor
        return heaps
    }

    /**
     * Where the number of a heap stands: in its middle. What lies around something else, such as berries around a cake, has
     * its middle on that other food. Then the number goes to where the most of it lies together.
     */
    private fun spot(heap: Heap, heaps: List<Heap>, places: List<Int>): Pair<Double, Double> {
        fun column(at: Int) = places[at] % PlateShot.SIDE
        fun row(at: Int) = places[at] / PlateShot.SIDE
        fun middle(of: (Int) -> Int) = places.indices.sumOf { heap.grams[it] * (of(it) + 0.5) } / max(heap.grams.sum(), 1e-9)
        val x = middle(::column)
        val y = middle(::row)
        val most = heap.grams.max()
        val own = places.indices.filter { at -> heap.grams[at] > most * PART && heaps.none { it.share[at] > heap.share[at] } }
        val best = if (own.isEmpty() || own.any { column(it) == x.toInt() && row(it) == y.toInt() }) null else own.maxBy { at ->
            own.sumOf { if (abs(column(it) - column(at)) <= 1 && abs(row(it) - row(at)) <= 1) heap.grams[it] else 0.0 }
        }
        return if (best == null) x / PlateShot.SIDE to y / PlateShot.SIDE else (column(best) + 0.5) / PlateShot.SIDE to (row(best) + 0.5) / PlateShot.SIDE
    }

    /** A leaf of lettuce is worth saying, but not a gram of rice. */
    private fun least(food: PlateFood): Double = min(6.0, food.portion / 15).coerceAtLeast(1.5)

    /** How many there are, for what somebody would count, or 0. */
    private fun pieces(heap: Heap, numbers: PlateNumbers, places: List<Int>, foods: Int, grams: Double): Int {
        val piece = heap.seen.food.piece
        if (piece <= 0) return 0
        val seen = places.indices.filter { heap.share[it] > 0.3 }.sumOf { likely(numbers.middle[places[it] * foods + heap.seen.index].toDouble()) } / AROUND
        val byWeight = grams / piece
        // Counting goes well for what lies apart. For a heap the weight says more.
        val count = if (seen < 0.25) byWeight else exp((ln(seen) + ln(max(byWeight, 0.25))) / 2)
        return if (count > 24) 0 else count.roundToInt().coerceAtLeast(1)
    }

    /** What the photo says about the weight, together with what one piece usually weighs. */
    private fun blend(grams: Double, food: PlateFood, pieces: Int): Double =
        if (pieces == 0) grams else exp((1 - COUNTED) * ln(max(grams, 1.0)) + COUNTED * ln(pieces * food.piece))

    private fun guess(food: PlateFood, grams: Double, counted: Boolean, pieces: Int = 0): PlateGuess {
        val round = if (grams < 20) grams.roundToInt().toDouble() else (grams / 5).roundToInt() * 5.0
        return PlateGuess(food.food, round, if (!counted) 0 else if (pieces > 0) pieces else (grams / food.piece).roundToInt().coerceAtLeast(1))
    }

    private fun likely(number: Double): Double = 1 / (1 + exp(-number))
}
