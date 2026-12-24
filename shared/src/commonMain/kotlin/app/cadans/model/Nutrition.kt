package app.cadans.model

import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

/** [unit] is the unit amounts are stored in. */
@Serializable
enum class Nutrient(val key: String, val unit: String) {
    Energy("kcal", "kcal"), Protein("protein", "g"), Carbs("carbs", "g"), Fat("fat", "g"),
    Fiber("fiber", "g"), Sugar("sugar", "g"), SaturatedFat("satfat", "g"), Sodium("sodium", "mg"),
    VitaminA("vita", "µg"), VitaminB1("vitb1", "mg"), VitaminB2("vitb2", "mg"), VitaminB3("vitb3", "mg"),
    VitaminB6("vitb6", "mg"), Folate("vitb9", "µg"), VitaminB12("vitb12", "µg"), VitaminC("vitc", "mg"),
    VitaminD("vitd", "µg"), VitaminE("vite", "mg"), VitaminK("vitk", "µg"),
    Calcium("calcium", "mg"), Iron("iron", "mg"), Magnesium("magnesium", "mg"),
    Potassium("potassium", "mg"), Zinc("zinc", "mg");

    companion object {
        private val byKey = entries.associateBy { it.key }
        fun ofKey(key: String): Nutrient? = byKey[key]
        val macros = listOf(Energy, Protein, Carbs, Fat)
    }
}

/** Amounts by nutrient. A nutrient the source does not list is absent, which is not the same as zero. */
@Serializable
data class Nutrients(val amounts: Map<Nutrient, Double> = emptyMap()) {
    operator fun get(nutrient: Nutrient): Double? = amounts[nutrient]

    fun scaled(factor: Double): Nutrients = Nutrients(amounts.mapValues { it.value * factor })
}

@Serializable
enum class FoodSource { OpenFoodFacts, Generic, Custom, Recipe, QuickAdd }

@Serializable
data class Food(
    val code: String,
    val name: String,
    val brand: String? = null,
    val source: FoodSource,
    val per100g: Nutrients,
    val servingGrams: Double? = null,
    val servingLabel: String? = null,
)

@Serializable
enum class Meal { Breakfast, Lunch, Dinner, Snack }

/** Stores a copy of the food, so later catalogue updates never rewrite history. */
@Serializable
data class FoodLog(
    val id: String,
    val day: LocalDate,
    val meal: Meal,
    val food: Food,
    val grams: Double,
    val loggedAtMs: Long,
    /** Meant for later. It counts for nothing until the user says it was eaten. */
    val planned: Boolean = false,
) {
    val nutrients: Nutrients get() = food.per100g.scaled(grams / 100.0)
}

@Serializable
data class Ingredient(val food: Food, val grams: Double)

@Serializable
data class Recipe(
    val id: String,
    val name: String,
    val ingredients: List<Ingredient>,
    val servings: Double = 1.0,
    /** Weight after cooking, when it was weighed. Otherwise the raw weights are added up. */
    val cookedGrams: Double? = null,
    /** The page that it came from, to read again how it is made. */
    val link: String? = null,
)

/** A set of foods that is logged together, such as a usual breakfast. */
@Serializable
data class SavedMeal(val id: String, val name: String, val items: List<Ingredient>)

/** What was ticked off on the shopping list: food code to grams. */
@Serializable
data class Bought(val grams: Map<String, Double> = emptyMap())

@Serializable
data class WaterLog(val id: String, val day: LocalDate, val millilitres: Int, val loggedAtMs: Long)

@Serializable
enum class EnergyAim { Lose, Maintain, Gain }

@Serializable
data class NutritionTarget(
    val aim: EnergyAim,
    val energyKcal: Int? = null,
    val proteinG: Int? = null,
    val carbsG: Int? = null,
    val fatG: Int? = null,
    val fiberG: Int? = null,
    val waterMl: Int = 2000,
    /** True when the user typed the numbers, so a recalculation must not replace them. */
    val manual: Boolean = false,
)
