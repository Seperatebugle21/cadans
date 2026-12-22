package app.cadans.nutrition

import app.cadans.model.Food
import app.cadans.model.FoodLog
import app.cadans.model.FoodSource
import app.cadans.model.Ingredient
import app.cadans.model.Meal
import app.cadans.model.Nutrient
import app.cadans.model.Nutrients
import app.cadans.model.Recipe

/** [knownFor] out of [items] logged foods list this nutrient, so a partial total can be labelled as such. */
data class NutrientTotal(val nutrient: Nutrient, val amount: Double, val knownFor: Int, val items: Int) {
    val complete: Boolean get() = knownFor == items
}

data class DayNutrition(val totals: Map<Nutrient, NutrientTotal>, val byMeal: Map<Meal, Double>, val items: Int) {
    operator fun get(nutrient: Nutrient): Double = totals[nutrient]?.amount ?: 0.0
}

object NutritionMath {
    fun summarize(logs: List<FoodLog>): DayNutrition {
        val totals = Nutrient.entries.mapNotNull { nutrient ->
            val known = logs.mapNotNull { it.nutrients[nutrient] }
            if (known.isEmpty()) null else nutrient to NutrientTotal(nutrient, known.sum(), known.size, logs.size)
        }.toMap()
        val byMeal = logs.groupBy { it.meal }.mapValues { (_, items) -> items.sumOf { it.nutrients[Nutrient.Energy] ?: 0.0 } }
        return DayNutrition(totals, byMeal, logs.size)
    }

    /** Values per 100 g of a mix. A nutrient is only listed when every ingredient has a value for it. */
    fun mix(ingredients: List<Ingredient>, totalGrams: Double = ingredients.sumOf { it.grams }): Nutrients {
        if (ingredients.isEmpty() || totalGrams <= 0) return Nutrients()
        val shared = ingredients.map { it.food.per100g.amounts.keys }.reduce { a, b -> a intersect b }
        return Nutrients(shared.associateWith { n -> ingredients.sumOf { (it.food.per100g[n] ?: 0.0) * it.grams } / totalGrams })
    }

    fun asFood(recipe: Recipe): Food {
        val total = recipe.cookedGrams ?: recipe.ingredients.sumOf { it.grams }
        return Food(
            code = "recipe:${recipe.id}",
            name = recipe.name,
            source = FoodSource.Recipe,
            per100g = mix(recipe.ingredients, total),
            servingGrams = if (recipe.servings > 0) total / recipe.servings else null,
        )
    }
}
