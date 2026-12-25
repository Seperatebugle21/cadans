package app.cadans.nutrition

import app.cadans.model.Food
import app.cadans.model.Ingredient
import app.cadans.model.Nutrient
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** What fills the circle on the photo. From that the app knows how big everything on it is. */
enum class PlateSize(val centimetres: Double) { Small(21.0), Normal(27.0), Large(31.0), Bowl(17.0) }

/** The part of the square that the photo fills, from 0 to 1. Around it there is nothing to see. */
data class PlateEdges(val left: Double, val top: Double, val right: Double, val bottom: Double) {
    /** How much of a place, counted from the corner at the top left, is on the photo. */
    fun inside(place: Int): Double {
        fun part(at: Int, from: Double, to: Double) = (min(to * PlateShot.SIDE, at + 1.0) - max(from * PlateShot.SIDE, at.toDouble())).coerceIn(0.0, 1.0)
        return part(place % PlateShot.SIDE, left, right) * part(place / PlateShot.SIDE, top, bottom)
    }

    companion object {
        val whole = PlateEdges(0.0, 0.0, 1.0, 1.0)

        /** For a square with sides of [side] pixels around a point of a photo. [x] and [y] of that point go from 0 to 1. */
        fun around(x: Double, y: Double, side: Double, width: Double, height: Double): PlateEdges {
            val left = (side / 2 - x * width) / side
            val top = (side / 2 - y * height) / side
            return PlateEdges(max(0.0, left), max(0.0, top), min(1.0, left + width / side), min(1.0, top + height / side))
        }
    }
}

/**
 * How a photo was made: the edge of the plate lies on a ring in the middle of a square. [tilt] is how far the phone was from flat
 * above the plate, in radians, and [way] is the direction on the photo in which the plate looks flatter because of that.
 */
data class PlateShot(val size: PlateSize, val tilt: Double = 0.0, val way: Double = PI / 2, val edges: PlateEdges = PlateEdges.whole) {
    /** How high the ring is when it is one wide. */
    val flatness: Double get() = cos(tilt.coerceIn(0.0, STEEPEST))

    /** The table that is behind one of the [SIDE] by [SIDE] places of the photo, in square centimetres. */
    val area: Double get() = (size.centimetres / RING / SIDE).let { it * it } / flatness

    /** Whether a place, counted from the corner at the top left, is on the plate or on its edge. */
    fun covers(place: Int): Boolean {
        val x = (place % SIDE + 0.5) / SIDE - 0.5
        val y = (place / SIDE + 0.5) / SIDE - 0.5
        val along = (x * cos(way) + y * sin(way)) / flatness
        val across = y * cos(way) - x * sin(way)
        return hypot(along, across) <= RING / 2 * EDGE
    }

    companion object {
        /** The part of the square that the ring takes up. */
        const val RING = 0.88
        const val SIDE = 16

        /** From here on the phone is so far from flat that food hides other food. */
        const val TILTED = 0.7
        const val STEEPEST = 1.15

        /** What just hangs over the edge counts too. */
        private const val EDGE = 1.06
    }
}

/** A food that a photo can show, from data/plate.tsv. */
class PlateFood(
    val food: Food,
    /** What somebody usually has of it, in grams. */
    val portion: Double,
    /** What one of them weighs, or 0 when nobody would count them. */
    val piece: Double,
    /** How many grams usually lie on a square centimetre of the plate. */
    val density: Double,
    /** Groups of foods that look like each other. */
    val kin: Set<String>,
    /** Whether it is made of several foods, such as lasagne. */
    val mixed: Boolean,
) {
    fun looksLike(other: PlateFood): Boolean = kin.any(other.kin::contains)
}

/**
 * Something that was found on a plate. [x] and [y] say where it lies on the photo, from 0 to 1, or are null for what somebody added.
 * [pieces] is 0 for what nobody counts. [others] are what else it could be. [own] is true once a person set the amount.
 */
data class PlateItem(
    val id: Int,
    val food: Food,
    val grams: Double,
    val pieces: Int = 0,
    val x: Double? = null,
    val y: Double? = null,
    val sure: Boolean = true,
    val own: Boolean = false,
    val others: List<PlateGuess> = emptyList(),
) {
    val kcal: Double? get() = food.per100g[Nutrient.Energy]?.let { it * grams / 100 }

    /** One piece or one step more or less. It never becomes nothing: for that there is a button to take it away. */
    fun step(up: Boolean): PlateItem {
        val sign = if (up) 1 else -1
        if (pieces > 0) {
            val count = (pieces + sign).coerceIn(1, 99)
            return copy(pieces = count, grams = grams / pieces * count, sure = true, own = true)
        }
        val by = if (grams < 40) 5 else if (grams < 100) 10 else 25
        return copy(grams = (((grams / by).roundToInt() + sign) * by).coerceIn(by, 5000).toDouble(), sure = true, own = true)
    }

    /** The number of pieces changes along when somebody types the weight. */
    fun weighing(grams: Double): PlateItem = copy(grams = grams, pieces = if (pieces == 0) 0 else (pieces * grams / this.grams).roundToInt().coerceAtLeast(1), sure = true, own = true)

    /** It was something else. What was there stays possible, so that nobody has to look for it after a wrong tap. */
    fun swap(guess: PlateGuess): PlateItem =
        copy(food = guess.food, grams = guess.grams, pieces = guess.pieces, sure = true, others = listOf(PlateGuess(food, grams, pieces)) + others.filter { it.food.code != guess.food.code })
}

/** What it could also be, and how much there would be of it then. */
data class PlateGuess(val food: Food, val grams: Double, val pieces: Int = 0)

object OnPlate {
    /** The plate turned out to be bigger or smaller, so what lies on it is too. What somebody filled in stays. */
    fun resized(items: List<PlateItem>, from: PlateSize, to: PlateSize): List<PlateItem> {
        val factor = (to.centimetres / from.centimetres).let { it * it }
        return items.map { item -> if (item.own) item else item.copy(grams = item.grams * factor, others = item.others.map { it.copy(grams = it.grams * factor) }) }
    }

    fun kcal(items: List<PlateItem>): Double = items.sumOf { it.kcal ?: 0.0 }

    /** Something that is not on the photo, or that the model did not see. */
    fun added(items: List<PlateItem>, food: Food, grams: Double): List<PlateItem> = items + PlateItem((items.maxOfOrNull { it.id } ?: 0).coerceAtLeast(999) + 1, food, grams, own = true)

    /** Something else from the search in the place of what was there. */
    fun replaced(items: List<PlateItem>, id: Int, food: Food, grams: Double): List<PlateItem> =
        items.map { if (it.id == id) it.copy(food = food, grams = grams, pieces = 0, sure = true, own = true, others = emptyList()) else it }

    fun meal(items: List<PlateItem>): List<Ingredient> = items.map { Ingredient(it.food, it.grams) }
}
