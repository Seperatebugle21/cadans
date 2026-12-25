package app.cadans.nutrition

import app.cadans.model.Food
import app.cadans.model.Ingredient
import app.cadans.model.Nutrient
import kotlin.math.roundToInt

/** What fills the circle on the photo. From that the app knows how big everything on it is. */
enum class PlateSize(val centimetres: Double) { Small(21.0), Normal(27.0), Large(31.0), Bowl(17.0) }

/** A food that a photo can show, from data/plate.tsv. */
class PlateFood(
    val food: Food,
    /** What somebody usually has of it, in grams. */
    val portion: Double,
    /** What one of them weighs, or 0 when nobody would count them. */
    val piece: Double,
    /** How many grams usually lie on a square centimetre of the plate. */
    val density: Double,
)

/**
 * Something that was found on a plate. [x] and [y] say where it lies, from 0 to 1. [pieces] is 0 for what nobody counts.
 * [others] are what else it could be.
 */
data class PlateItem(
    val id: Int,
    val food: Food,
    val grams: Double,
    val pieces: Int = 0,
    val x: Double,
    val y: Double,
    val sure: Boolean = true,
    val others: List<PlateGuess> = emptyList(),
) {
    val kcal: Double? get() = food.per100g[Nutrient.Energy]?.let { it * grams / 100 }

    /** One piece or one step more or less. It never becomes nothing: for that there is a button to take it away. */
    fun step(up: Boolean): PlateItem {
        val sign = if (up) 1 else -1
        if (pieces > 0) {
            val count = (pieces + sign).coerceIn(1, 99)
            return copy(pieces = count, grams = grams / pieces * count, sure = true)
        }
        val by = if (grams < 40) 5 else if (grams < 100) 10 else 25
        return copy(grams = (((grams / by).roundToInt() + sign) * by).coerceIn(by, 5000).toDouble(), sure = true)
    }

    /** The number of pieces changes along when somebody types the weight. */
    fun weighing(grams: Double): PlateItem = copy(grams = grams, pieces = if (pieces == 0) 0 else (pieces * grams / this.grams).roundToInt().coerceAtLeast(1), sure = true)

    /** It was something else. What was there stays possible, so that nobody has to look for it after a wrong tap. */
    fun swap(guess: PlateGuess): PlateItem =
        copy(food = guess.food, grams = guess.grams, pieces = guess.pieces, sure = true, others = listOf(PlateGuess(food, grams, pieces)) + others.filter { it.food.code != guess.food.code })
}

/** What it could also be, and how much there would be of it then. */
data class PlateGuess(val food: Food, val grams: Double, val pieces: Int = 0)

fun List<PlateItem>.asMeal(): List<Ingredient> = map { Ingredient(it.food, it.grams) }
