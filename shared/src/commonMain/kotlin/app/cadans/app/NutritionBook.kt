package app.cadans.app

import app.cadans.catalog.Catalog
import app.cadans.coach.IntakeWeek
import app.cadans.model.Food
import app.cadans.model.FoodLog
import app.cadans.model.FoodSource
import app.cadans.model.Ingredient
import app.cadans.model.Meal
import app.cadans.model.Nutrient
import app.cadans.model.Nutrients
import app.cadans.model.Recipe
import app.cadans.model.SavedMeal
import app.cadans.model.WaterLog
import app.cadans.nutrition.DayNutrition
import app.cadans.nutrition.NutritionMath
import app.cadans.store.Days
import app.cadans.store.RecordStore
import app.cadans.store.Shelves
import kotlinx.datetime.LocalDate

data class DayValue(val day: LocalDate, val value: Double)

class NutritionBook internal constructor(private val store: RecordStore, private val shelves: Shelves, private val catalog: Catalog) {
    private val now get() = store.now

    /** The meal someone most likely wants to log at this moment. */
    fun mealNow(): Meal = when (store.now.minuteOfDay(store.now.ms()) / 60) {
        in 4..10 -> Meal.Breakfast
        in 11..14 -> Meal.Lunch
        in 17..21 -> Meal.Dinner
        else -> Meal.Snack
    }

    fun logs(day: LocalDate): List<FoodLog> = store.between(shelves.foodLogs, day, day).sortedBy { it.loggedAtMs }

    fun summary(day: LocalDate): DayNutrition = NutritionMath.summarize(logs(day))

    fun log(food: Food, grams: Double, meal: Meal, day: LocalDate): FoodLog {
        require(grams > 0) { "A portion needs a weight" }
        val entry = FoodLog(store.newId(), day, meal, food, grams, now.ms())
        store.save(shelves.foodLogs, entry)
        return entry
    }

    fun update(entry: FoodLog) = store.save(shelves.foodLogs, entry)

    fun delete(id: String) = store.delete(shelves.foodLogs, id)

    fun undoDelete(id: String) = store.restore(shelves.foodLogs.name, id)

    fun copyDay(from: LocalDate, to: LocalDate, meal: Meal?) {
        val time = now.ms()
        store.saveAll(shelves.foodLogs, logs(from).filter { meal == null || it.meal == meal }.map { it.copy(id = store.newId(), day = to, loggedAtMs = time) })
    }

    /** Own foods and recipes first, because the user made them on purpose. */
    fun search(text: String): List<Food> {
        val words = text.lowercase().split(' ').filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        val own = (store.all(shelves.foods) + recipes().map(NutritionMath::asFood)).filter { f -> words.all(f.name.lowercase()::contains) }
        return own + catalog.search(text)
    }

    fun byBarcode(code: String): Food? = store.get(shelves.foods, code) ?: catalog.food(code)

    /** Foods from the last 60 days, most used first, each with the portion used last. */
    fun recent(max: Int = 25): List<FoodLog> =
        store.between(shelves.foodLogs, Days.shift(now.today(), -60), now.today())
            .groupBy { it.food.code }.values
            .sortedWith(compareByDescending<List<FoodLog>> { it.size }.thenByDescending { entries -> entries.maxOf { it.loggedAtMs } })
            .take(max).map { entries -> entries.sortedBy { it.loggedAtMs }.last() }

    fun createFood(name: String, brand: String?, barcode: String?, per100g: Nutrients, servingGrams: Double?): Food {
        require(name.isNotBlank()) { "A food needs a name" }
        val food = Food(barcode?.filter(Char::isDigit)?.ifEmpty { null } ?: "own:${store.newId()}", name.trim(), brand?.trim()?.ifEmpty { null }, FoodSource.Custom, per100g, servingGrams)
        store.save(shelves.foods, food)
        return food
    }

    /** Logs plain numbers, for when only the calories or macros are known. */
    fun quickAdd(name: String, amounts: Nutrients, meal: Meal, day: LocalDate): FoodLog =
        log(Food("quick:${store.newId()}", name, null, FoodSource.QuickAdd, amounts), 100.0, meal, day)

    fun recipes(): List<Recipe> = store.all(shelves.recipes).sortedBy { it.name.lowercase() }

    fun saveRecipe(id: String?, name: String, ingredients: List<Ingredient>, servings: Double, cookedGrams: Double?): Recipe {
        require(name.isNotBlank() && ingredients.isNotEmpty() && servings > 0) { "A recipe needs a name, ingredients and servings" }
        return Recipe(id ?: store.newId(), name.trim(), ingredients, servings, cookedGrams).also { store.save(shelves.recipes, it) }
    }

    fun deleteRecipe(id: String) = store.delete(shelves.recipes, id)

    fun savedMeals(): List<SavedMeal> = store.all(shelves.savedMeals).sortedBy { it.name.lowercase() }

    fun saveMeal(name: String, day: LocalDate, meal: Meal): SavedMeal? {
        val items = logs(day).filter { it.meal == meal }.map { Ingredient(it.food, it.grams) }
        if (items.isEmpty() || name.isBlank()) return null
        return SavedMeal(store.newId(), name.trim(), items).also { store.save(shelves.savedMeals, it) }
    }

    fun logMeal(saved: SavedMeal, meal: Meal, day: LocalDate) {
        val time = now.ms()
        store.saveAll(shelves.foodLogs, saved.items.map { FoodLog(store.newId(), day, meal, it.food, it.grams, time) })
    }

    fun deleteMeal(id: String) = store.delete(shelves.savedMeals, id)

    // Water

    fun water(day: LocalDate): Int = store.between(shelves.water, day, day).sumOf { it.millilitres }

    fun addWater(millilitres: Int, day: LocalDate) {
        require(millilitres in 1..5000) { "Unlikely amount of water" }
        store.save(shelves.water, WaterLog(store.newId(), day, millilitres, now.ms()))
    }

    fun undoWater(day: LocalDate) {
        store.between(shelves.water, day, day).sortedBy { it.loggedAtMs }.lastOrNull()?.let { store.delete(shelves.water, it.id) }
    }

    // Trends

    /** Only days with something logged. A day without entries is unknown, not zero. */
    fun trend(nutrient: Nutrient, from: LocalDate, to: LocalDate): List<DayValue> =
        store.between(shelves.foodLogs, from, to).groupBy { it.day }.entries.sortedBy { it.key }
            .mapNotNull { (day, items) -> NutritionMath.summarize(items).totals[nutrient]?.let { DayValue(day, it.amount) } }

    internal fun lastWeek(): IntakeWeek? {
        val today = now.today()
        // Today is still going on, so it would pull every average down.
        val days = store.between(shelves.foodLogs, Days.shift(today, -7), Days.shift(today, -1)).groupBy { it.day }.values.map(NutritionMath::summarize)
        if (days.isEmpty()) return null
        val fiber = days.mapNotNull { d -> d.totals[Nutrient.Fiber]?.takeIf { it.knownFor * 2 >= it.items }?.amount }
        return IntakeWeek(days.size, days.map { it[Nutrient.Energy] }.average(), days.map { it[Nutrient.Protein] }.average(), if (fiber.size * 2 >= days.size) fiber.average() else null)
    }
}
