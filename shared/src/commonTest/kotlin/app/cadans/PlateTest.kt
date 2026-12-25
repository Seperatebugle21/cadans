package app.cadans

import app.cadans.model.Food
import app.cadans.model.FoodSource
import app.cadans.model.Nutrient
import app.cadans.model.Nutrients
import app.cadans.nutrition.OnPlate
import app.cadans.nutrition.PlateEdges
import app.cadans.nutrition.PlateGuess
import app.cadans.nutrition.PlateItem
import app.cadans.nutrition.PlateShot
import app.cadans.nutrition.PlateSize
import kotlin.math.PI
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What lies on a plate, and how that changes when somebody goes through it. */
class PlateTest {
    private fun food(name: String, kcal: Double) = Food(name, name, null, FoodSource.Generic, Nutrients(mapOf(Nutrient.Energy to kcal)))

    private val potatoes = PlateItem(0, food("potatoes", 86.0), 210.0, 3, 0.3, 0.4)
    private val rice = PlateItem(1, food("rice", 130.0), 180.0, 0, 0.6, 0.5, sure = false, others = listOf(PlateGuess(food("couscous", 112.0), 150.0)))

    @Test
    fun oneMoreAndOneLess() {
        assertEquals(280.0 to 4, potatoes.step(true).let { it.grams to it.pieces })
        assertEquals(70.0 to 1, potatoes.step(false).step(false).step(false).let { it.grams to it.pieces })
        assertEquals(listOf(200.0, 150.0), listOf(rice.step(true).grams, rice.step(false).grams))
        assertEquals(5.0, (1..20).fold(rice) { item, _ -> item.step(false) }.grams)
        assertTrue(rice.step(true).sure)
    }

    @Test
    fun aTypedWeightKeepsThePiecesInStep() {
        assertEquals(6, potatoes.weighing(420.0).pieces)
        assertEquals(1, potatoes.weighing(10.0).pieces)
        assertEquals(0, rice.weighing(300.0).pieces)
    }

    @Test
    fun aWrongFoodIsChangedAndCanBeChangedBack() {
        val couscous = rice.swap(rice.others.single())
        assertEquals("couscous" to 150.0, couscous.food.name to couscous.grams)
        assertEquals("rice" to 180.0, couscous.swap(couscous.others.single()).let { it.food.name to it.grams })
    }

    @Test
    fun aBiggerPlateHasMoreOnItExceptWhatSomebodyWeighed() {
        val large = OnPlate.resized(listOf(potatoes, rice.weighing(100.0)), PlateSize.Normal, PlateSize.Large)
        assertEquals(210 * (31.0 / 27) * (31.0 / 27), large[0].grams, 0.01)
        assertEquals(100.0, large[1].grams)
        assertEquals(210.0, OnPlate.resized(large, PlateSize.Large, PlateSize.Normal)[0].grams, 0.01)
    }

    @Test
    fun somethingElseAndSomethingMore() {
        val soup = food("soup", 40.0)
        val more = OnPlate.added(OnPlate.added(listOf(potatoes, rice), soup, 250.0), soup, 100.0)
        assertEquals(4, more.map { it.id }.toSet().size)
        assertEquals(0.86 * 210 + 1.3 * 180 + 0.4 * 350, OnPlate.kcal(more), 0.01)
        assertEquals("soup" to 0, OnPlate.replaced(more, 0, soup, 30.0)[0].let { it.food.name to it.pieces })
        assertEquals(listOf(210.0, 180.0, 250.0, 100.0), OnPlate.meal(more).map { it.grams })
    }

    @Test
    fun theSquareCanBeLargerThanThePhoto() {
        // A photo of 400 by 300 in a square of 600: a band of 100 is empty on the left and on the right, and of 150 above and below.
        val edges = PlateEdges.around(0.5, 0.5, 600.0, 400.0, 300.0)
        for ((expected, found) in listOf(1 / 6.0 to edges.left, 0.25 to edges.top, 5 / 6.0 to edges.right, 0.75 to edges.bottom)) assertEquals(expected, found, 1e-9)
        assertEquals(256 * 400 * 300 / 360_000.0, (0 until 256).sumOf(edges::inside), 0.01)
        assertEquals(PlateEdges.whole, PlateEdges.around(0.4, 0.5, 200.0, 400.0, 300.0))
    }

    @Test
    fun theRingSaysHowBigEverythingIs() {
        val flat = PlateShot(PlateSize.Normal)
        // All places on the plate together are as big as the plate.
        val places = (0 until PlateShot.SIDE * PlateShot.SIDE)
        assertEquals(PI * 13.5 * 13.5, places.count(flat::covers) * flat.area, 90.0)
        val leaning = PlateShot(PlateSize.Normal, tilt = 0.9)
        assertEquals(PI * 13.5 * 13.5, places.count(leaning::covers) * leaning.area, 120.0)
        // Above the plate there is table, next to it is still plate.
        val above = 2 * PlateShot.SIDE + 8
        val beside = 8 * PlateShot.SIDE + 2
        assertTrue(flat.covers(above) && flat.covers(beside) && leaning.covers(beside))
        assertFalse(leaning.covers(above))
        assertTrue(leaning.copy(way = 0.0).let { it.covers(above) && !it.covers(beside) })
        assertTrue(abs(PlateShot(PlateSize.Normal, tilt = 1.5).flatness) > 0.3)
    }
}
