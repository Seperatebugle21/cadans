package app.cadans

import app.cadans.model.EnergyAim
import app.cadans.model.Food
import app.cadans.model.FoodSource
import app.cadans.model.Ingredient
import app.cadans.model.Meal
import app.cadans.model.Nutrient
import app.cadans.model.Nutrients
import app.cadans.model.NutritionTarget
import app.cadans.nutrition.MealIdeas
import app.cadans.store.Days
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MealIdeasTest {
    private val now = TestNow()
    private val core = core(now).apply { profiles.save(lifter()) }
    private val book = core.nutrition
    private val today get() = now.today()
    private val target = NutritionTarget(EnergyAim.Maintain, energyKcal = 2400, proteinG = 140)

    private fun food(name: String, kcal: Double?, protein: Double? = 10.0) =
        Food(name, name, null, FoodSource.Custom, Nutrients(listOfNotNull(kcal?.let { Nutrient.Energy to it }, protein?.let { Nutrient.Protein to it }).toMap()))

    private fun ideas(meal: Meal = Meal.Dinner) = book.ideas(today, meal, target)

    @Test
    fun aMealLeavesRoomForTheRestOfTheDay() {
        assertEquals(600.0, assertNotNull(MealIdeas.room(Meal.Breakfast, 2400.0, 2400.0, 140.0, emptySet())).energyKcal, 1e-6)
        val late = assertNotNull(MealIdeas.room(Meal.Dinner, 2400.0, 2400.0, 140.0, emptySet()))
        assertEquals(1260.0, late.energyKcal, 1e-6, "A dinner never makes up for a day without entries")
        val dinner = assertNotNull(MealIdeas.room(Meal.Dinner, 2400.0, 900.0, 60.0, setOf(Meal.Breakfast, Meal.Lunch, Meal.Snack)))
        assertEquals(900.0, dinner.energyKcal, 1e-6)
        assertEquals(60.0, assertNotNull(dinner.proteinG), 1e-6)
        assertNull(MealIdeas.room(Meal.Dinner, 2400.0, -300.0, 10.0, emptySet()), "Nothing fits a full day")
    }

    @Test
    fun theDiaryCookingAndSavedMealsAreTheOnlySources() {
        assertTrue(ideas().isEmpty())
        book.log(food("Pasta", 150.0), 500.0, Meal.Dinner, Days.shift(today, -3))
        book.log(food("Porridge", 150.0), 500.0, Meal.Breakfast, Days.shift(today, -3))
        val eaten = ideas().single()
        assertEquals("Pasta" to Days.shift(today, -3), eaten.name to eaten.eatenOn)
        book.saveRecipe(null, "Chili", listOf(Ingredient(food("Beans", 100.0, 20.0), 1600.0)), 2.0, null)
        assertEquals(listOf("Chili", "Pasta"), ideas().map { it.name }.sorted())
        assertEquals(800.0, ideas().first { it.name == "Chili" }.energyKcal, 1e-6)
        assertEquals("Chili", ideas().first().name, "It holds more of the protein that is still missing")
    }

    @Test
    fun anIdeaIsLoggedAsTheFoodsItConsistsOf() {
        val before = Days.shift(today, -1)
        book.log(food("Rice", 130.0), 300.0, Meal.Dinner, before)
        book.log(food("Tofu", 120.0, 14.0), 250.0, Meal.Dinner, before)
        val idea = ideas().single()
        assertEquals("690 kcal · Protein: 65 g · Eaten: Yesterday", core.texts().about(idea))
        book.logIdea(idea, Meal.Dinner, today)
        assertEquals(listOf("Rice" to 300.0, "Tofu" to 250.0), book.logs(today).map { it.food.name to it.grams })
        assertEquals(0, book.savedMeals().size)
    }

    @Test
    fun theSameMealComesOnceAndABigOneNotAtAll() {
        (1..5).forEach { book.log(food("Soup", 80.0), 800.0 + it, Meal.Dinner, Days.shift(today, -it)) }
        book.log(food("Feast", 300.0), 1000.0, Meal.Dinner, Days.shift(today, -6))
        assertEquals(listOf("Soup"), ideas().map { it.name })
    }

    @Test
    fun withoutFullNumbersThereIsNoAdvice() {
        book.log(food("Pasta", 150.0), 500.0, Meal.Dinner, Days.shift(today, -3))
        assertTrue(book.ideas(today, Meal.Dinner, NutritionTarget(EnergyAim.Maintain)).isEmpty(), "No target, so also not for minors")
        assertTrue(book.ideas(Days.shift(today, -1), Meal.Dinner, target).isEmpty(), "The day is over")
        book.log(food("Mystery", null), 100.0, Meal.Dinner, Days.shift(today, -2))
        assertEquals(listOf("Pasta"), ideas().map { it.name })
        book.log(food("Mystery", null), 100.0, Meal.Snack, today)
        assertTrue(ideas().isEmpty(), "What is left today is unknown")
    }
}
