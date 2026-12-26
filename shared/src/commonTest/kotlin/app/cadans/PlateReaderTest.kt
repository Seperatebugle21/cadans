package app.cadans

import app.cadans.model.Food
import app.cadans.model.FoodSource
import app.cadans.model.Nutrient
import app.cadans.model.Nutrients
import app.cadans.nutrition.PlateEdges
import app.cadans.nutrition.PlateFood
import app.cadans.nutrition.PlateNumbers
import app.cadans.nutrition.PlateReader
import app.cadans.nutrition.PlateShot
import app.cadans.nutrition.PlateSize
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** How the numbers of the model become a list, with numbers that are made up. */
class PlateReaderTest {
    private val side = PlateShot.SIDE
    private val shot = PlateShot(PlateSize.Normal)
    private val foods = listOf(
        food("steak", 200.0, 0.0, 1.6, "beef"),
        food("pork", 150.0, 0.0, 1.5, "beef"),
        food("fries", 150.0, 0.0, 0.8, "potato"),
        food("potatoes", 200.0, 70.0, 1.6, "potato"),
        food("lasagne", 300.0, 0.0, 2.2, "oven", mixed = true),
        food("pasta", 200.0, 0.0, 1.2, "pasta"),
    )

    private fun food(name: String, portion: Double, piece: Double, density: Double, kin: String, mixed: Boolean = false) =
        PlateFood(Food(name, name, null, FoodSource.Generic, Nutrients(mapOf(Nutrient.Energy to 100.0))), portion, piece, density, setOf(kin), mixed)

    /** A food that lies in a square of places, with how sure the model is and how many grams there are in all. */
    private class Lies(val name: String, val sure: Float, val columns: IntRange, val rows: IntRange, val grams: Double, val pieces: Int = 0)

    private fun numbers(vararg lies: Lies): PlateNumbers {
        val n = foods.size
        val present = FloatArray(n) { -6f }
        val here = FloatArray(side * side * n) { -8f }
        val weight = FloatArray(side * side * n)
        val middle = FloatArray(side * side * n) { -12f }
        val eaten = FloatArray(side * side) { -9f }
        val mass = FloatArray(side * side)
        for (one in lies) {
            val food = foods.indexOfFirst { it.food.name == one.name }
            present[food] = one.sure
            val places = one.rows.flatMap { y -> one.columns.map { x -> y * side + x } }
            for (place in places) {
                here[place * n + food] = 4f
                eaten[place] = 9f
                val heavy = (one.grams / places.size / shot.area).toFloat()
                weight[place * n + food] = heavy
                // Where two foods could be, the model takes the middle.
                mass[place] = if (mass[place] == 0f) heavy else (mass[place] + heavy) / 2
            }
            // The model marks about two places for each piece.
            for (piece in 0 until one.pieces) for (next in 0..1) middle[places[piece * places.size / one.pieces + next] * n + food] = 6f
        }
        return PlateNumbers(present, here, weight, middle, eaten, mass, mass.copyOf())
    }

    @Test
    fun whatLiesNextToEachOtherIsBothOnTheList() {
        val found = PlateReader.read(numbers(Lies("steak", 3f, 3..7, 4..10, 210.0), Lies("fries", 2f, 9..12, 4..10, 140.0)), foods, shot)
        assertEquals(listOf("steak" to 210.0, "fries" to 140.0), found.map { it.food.name to it.grams })
        assertTrue(found.all { it.sure })
        // The mark stands in the middle of the food.
        assertEquals(5.5 / side, found[0].x!!, 0.02)
        assertEquals(7.5 / side, found[0].y!!, 0.02)
    }

    @Test
    fun theNumberOfBerriesAroundACakeDoesNotStandOnTheCake() {
        val around = PlateReader.read(numbers(Lies("steak", 3f, 5..10, 5..10, 210.0), Lies("fries", 2f, 3..4, 4..11, 70.0), Lies("fries", 2f, 11..12, 4..11, 70.0)), foods, shot).associateBy { it.food.name }
        val (cake, berries) = around.getValue("steak") to around.getValue("fries")
        assertEquals(8.0 / side, cake.x!!, 0.02)
        assertTrue(berries.x!! * side < 5 || berries.x * side > 11, "${berries.x * side}")
    }

    @Test
    fun oneThingIsNotTwoFoods() {
        val found = PlateReader.read(numbers(Lies("steak", -0.2f, 3..7, 4..10, 120.0), Lies("pork", -0.4f, 3..7, 4..10, 90.0)), foods, shot).single()
        assertEquals("steak", found.food.name)
        // Every place counts once, and the app asks which one it is.
        assertEquals(105.0, found.grams)
        assertFalse(found.sure)
        assertEquals("pork", found.others.first().food.name)
    }

    @Test
    fun aDishIsNotCountedOnceMoreInItsParts() {
        assertEquals(listOf("lasagne"), PlateReader.read(numbers(Lies("lasagne", 2f, 4..11, 4..11, 350.0), Lies("pasta", 1f, 5..10, 5..10, 100.0)), foods, shot).map { it.food.name })
        // Next to it is something else.
        assertEquals(2, PlateReader.read(numbers(Lies("lasagne", 2f, 3..7, 4..11, 350.0), Lies("pasta", 1f, 9..12, 5..10, 100.0)), foods, shot).size)
    }

    @Test
    fun piecesAreCounted() {
        val three = PlateReader.read(numbers(Lies("potatoes", 3f, 4..9, 4..9, 230.0, pieces = 3)), foods, shot).single()
        assertEquals(3, three.pieces)
        assertTrue(three.grams in 215.0..235.0, "${three.grams}")
        // Nobody counts fries.
        assertEquals(0, PlateReader.read(numbers(Lies("fries", 3f, 4..9, 4..9, 150.0)), foods, shot).single().pieces)
    }

    @Test
    fun aCrumbAndAGuessAreLeftOut() {
        assertTrue(PlateReader.read(numbers(Lies("steak", 3f, 5..5, 5..5, 2.0)), foods, shot).isEmpty())
        assertEquals(listOf("steak"), PlateReader.read(numbers(Lies("steak", 3f, 4..9, 4..9, 200.0), Lies("fries", -1.5f, 10..11, 4..9, 40.0)), foods, shot).map { it.food.name })
        // When there is nothing better, the app says what it thinks and asks.
        val doubt = PlateReader.read(numbers(Lies("fries", -1.5f, 4..9, 4..9, 150.0)), foods, shot).single()
        assertEquals("fries" to false, doubt.food.name to doubt.sure)
        assertTrue(PlateReader.read(numbers(Lies("fries", -4f, 4..9, 4..9, 150.0)), foods, shot).isEmpty())
        // What lies next to the plate is of somebody else.
        assertTrue(PlateReader.read(numbers(Lies("fries", 3f, 0..1, 0..1, 90.0)), foods, shot).isEmpty())
    }

    @Test
    fun thePlateAsAWholeKeepsTheKcalInCheck() {
        val numbers = numbers(Lies("fries", 3f, 4..9, 4..9, 100.0))
        // The model thinks that there are four times as many kcal on the plate. The list moves halfway.
        for (place in numbers.rich.indices) numbers.rich[place] *= 4
        assertEquals(200.0, PlateReader.read(numbers, foods, shot).single().grams, 3.0)
    }

    @Test
    fun aroundThePhotoIsNoFood() {
        val numbers = numbers(Lies("fries", 3f, 4..11, 4..11, 200.0))
        val half = PlateReader.read(numbers, foods, shot.copy(edges = PlateEdges(0.0, 0.0, 0.5, 1.0))).single()
        assertEquals(100.0, half.grams, 3.0)
        assertEquals(6.0 / side, half.x!!, 0.02)
    }

    @Test
    fun onASlantedPhotoTheSameFoodLooksSmaller() {
        val numbers = numbers(Lies("fries", 3f, 5..10, 7..8, 100.0))
        val slanted = PlateReader.read(numbers, foods, shot.copy(tilt = 1.0)).single().grams
        // More than what is seen, but less than when it would lie completely flat.
        assertTrue(slanted in 135.0..180.0, "$slanted")
    }

    @Test
    fun aBiggerPlateHasMoreOnIt() {
        val numbers = numbers(Lies("fries", 3f, 4..9, 4..9, 100.0))
        val large = PlateReader.read(numbers, foods, PlateShot(PlateSize.Large)).single().grams
        assertEquals(100 * (31.0 / 27) * (31.0 / 27), large, 4.0)
    }
}
