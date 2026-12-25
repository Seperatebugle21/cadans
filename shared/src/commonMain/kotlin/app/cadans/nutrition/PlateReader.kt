package app.cadans.nutrition

import kotlin.math.exp
import kotlin.math.roundToInt

/**
 * What the model says about a photo. [present] has one number for each food. The others have one for each food at each of the
 * 16 by 16 places, first all foods of the place at the top left: whether it is [here], what it [weight]s in grams for each
 * square centimetre, and whether this is the [middle] of one piece.
 */
class PlateNumbers(val present: FloatArray, val here: FloatArray, val weight: FloatArray, val middle: FloatArray)

/** Makes a list of foods with their weight out of the numbers of the model. */
object PlateReader {
    fun read(numbers: PlateNumbers, foods: List<PlateFood>, shot: PlateShot): List<PlateItem> {
        val places = (0 until PlateShot.SIDE * PlateShot.SIDE).filter(shot::covers)
        val found = foods.indices.filter { likely(numbers.present[it]) > 0.5 }.sortedByDescending { numbers.present[it] }
        return found.mapIndexedNotNull { id, food ->
            val grams = places.sumOf { numbers.weight[it * foods.size + food].toDouble() } * shot.area
            if (grams < 3) return@mapIndexedNotNull null
            val sum = places.sumOf { likely(numbers.here[it * foods.size + food]) }
            fun mean(of: (Int) -> Double) = places.sumOf { likely(numbers.here[it * foods.size + food]) * of(it) } / sum
            PlateItem(id, foods[food].food, (grams / 5).roundToInt() * 5.0, 0, mean { (it % PlateShot.SIDE + 0.5) / PlateShot.SIDE }, mean { (it / PlateShot.SIDE + 0.5) / PlateShot.SIDE })
        }
    }

    private fun likely(number: Float): Double = 1 / (1 + exp(-number.toDouble()))
}
