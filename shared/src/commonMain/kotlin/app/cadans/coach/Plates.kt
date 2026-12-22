package app.cadans.coach

import app.cadans.model.Food
import app.cadans.model.Ingredient
import app.cadans.model.Meal
import app.cadans.model.Nutrient
import app.cadans.nutrition.MealIdea
import app.cadans.nutrition.MealIdeas
import app.cadans.nutrition.MealRoom
import app.cadans.product.Allergen
import kotlin.math.roundToInt

/**
 * Simple meals of common foods, for somebody who asks what to eat. The amounts follow what is left of the day, and
 * every number comes from the food list (USDA FoodData Central).
 */
object Plates {
    /** Food codes with a normal amount in grams. */
    class Plate(val meals: Set<Meal>, val diet: Diet, vararg val parts: Pair<String, Int>)

    private val morning = setOf(Meal.Breakfast)
    private val noon = setOf(Meal.Lunch)
    private val warm = setOf(Meal.Lunch, Meal.Dinner)
    private val between = setOf(Meal.Snack)

    val all = listOf(
        Plate(morning, Diet.Vegetarian, YOGHURT to 200, OATS to 40, "usda171711" to 100),
        Plate(morning, Diet.Vegetarian, BREAD to 70, EGG to 100, "usda170457" to 120),
        Plate(morning, Diet.Vegan, "usda172446" to 250, OATS to 50, "usda167755" to 100),
        Plate(morning, Diet.Vegan, BREAD to 70, "usda172470" to 20, BANANA to 120),
        Plate(morning, Diet.Vegetarian, "usda172187" to 120, "usda172684" to 70),
        Plate(morning, Diet.Vegetarian, EGG to 100, BANANA to 120, "usda167762" to 100),
        Plate(morning, Diet.Vegan, "usda172446" to 250, BANANA to 120, "usda170567" to 25),
        Plate(noon, Diet.Everything, BREAD to 105, "usda171496" to 80, "usda170457" to 120),
        Plate(noon, Diet.Everything, "usda173709" to 100, POTATO to 200, BEANS to 150),
        Plate(noon, Diet.Vegan, "usda173757" to 150, "usda169700" to 160, "usda170108" to 120),
        Plate(noon, Diet.Vegetarian, "usda172421" to 180, "usda173420" to 50, "usda170457" to 150),
        Plate(noon, Diet.Vegetarian, BREAD to 105, "usda172182" to 100, "usda168409" to 100),
        Plate(warm, Diet.Everything, CHICKEN to 150, "usda168878" to 180, BROCCOLI to 200),
        Plate(warm, Diet.Everything, "usda175168" to 140, POTATO to 250, BEANS to 200),
        Plate(warm, Diet.Vegan, TOFU to 150, "usda169704" to 180, BROCCOLI to 200),
        Plate(warm, Diet.Everything, "usda175180" to 150, "usda169737" to 220, "usda169291" to 200),
        Plate(warm, Diet.Vegan, "usda173735" to 180, "usda168878" to 150, "usda171705" to 75),
        Plate(warm, Diet.Everything, "usda171496" to 150, "usda168483" to 250, "usda170419" to 120),
        Plate(warm, Diet.Vegan, "usda174272" to 120, "usda170287" to 180, "usda170108" to 160),
        Plate(between, Diet.Vegetarian, YOGHURT to 150, "usda167762" to 150),
        Plate(between, Diet.Vegetarian, "usda172182" to 150, "usda169124" to 100),
        Plate(between, Diet.Vegan, "usda171688" to 180, "usda170567" to 25),
        Plate(between, Diet.Vegan, "usda174289" to 40, "usda170393" to 120),
        Plate(between, Diet.Vegetarian, EGG to 100, "usda168409" to 100),
        Plate(between, Diet.Vegan, BANANA to 120, "usda172470" to 16),
        Plate(between, Diet.Vegan, "usda168153" to 150),
    )

    /** Foods with a lot of protein, each with a normal amount. */
    val protein = listOf(
        Plate(between, Diet.Vegetarian, YOGHURT to 200), Plate(between, Diet.Everything, CHICKEN to 120), Plate(between, Diet.Vegan, TOFU to 125),
        Plate(between, Diet.Vegetarian, EGG to 100), Plate(between, Diet.Everything, "usda173709" to 100), Plate(between, Diet.Vegan, "usda172421" to 200),
        Plate(between, Diet.Vegetarian, "usda172182" to 150), Plate(between, Diet.Vegan, "usda174272" to 100), Plate(between, Diet.Vegetarian, "usda173180" to 30),
    )

    fun suits(plate: Plate, diet: Diet, avoids: Set<Allergen> = emptySet()): Boolean = plate.diet >= diet && plate.parts.none { (code, _) -> avoids.any { it in allergens[code].orEmpty() } }

    /** What the foods above contain. Oats count as gluten, because most of them were near wheat. */
    private val allergens: Map<String, Set<Allergen>> = listOf(
        Allergen.Milk to listOf(YOGHURT, "usda172182", "usda172187", "usda173420", "usda173180"),
        Allergen.Gluten to listOf(OATS, BREAD, "usda172684", "usda169700", "usda169737", "usda170287"),
        Allergen.Egg to listOf(EGG, "usda172187"),
        Allergen.Soy to listOf(TOFU, "usda172446", "usda174272"),
        Allergen.Peanut to listOf("usda172470"),
        Allergen.Nuts to listOf("usda170567"),
        Allergen.Sesame to listOf("usda174289"),
        Allergen.Fish to listOf("usda173709", "usda175168"),
        Allergen.Crustaceans to listOf("usda175180"),
    ).flatMap { (allergen, codes) -> codes.map { it to allergen } }.groupBy({ it.first }, { it.second }).mapValues { it.value.toSet() }

    /**
     * The amounts fit [room] as far as that still gives a normal portion. [turn] changes which one comes first, so that
     * the same question does not give the same meal every day.
     */
    fun pick(plates: List<Plate>, room: MealRoom?, turn: Int, food: (String) -> Food?): List<MealIdea> {
        val start = if (plates.isEmpty()) 0 else turn.mod(plates.size)
        val ideas = (plates.drop(start) + plates.take(start)).mapNotNull { idea(it, room, food) }
        return if (room == null) ideas.take(COUNT) else MealIdeas.pick(ideas, room, COUNT)
    }

    fun idea(plate: Plate, room: MealRoom?, food: (String) -> Food?): MealIdea? {
        val items = plate.parts.map { (code, grams) -> Ingredient(food(code) ?: return null, grams.toDouble()) }
        val energy = items.sumOf { (it.food.per100g[Nutrient.Energy] ?: return null) * it.grams / 100 }
        val factor = if (room == null) 1.0 else (room.energyKcal / energy).coerceIn(0.6, 1.5)
        val sized = items.map { it.copy(grams = (it.grams * factor / 5).roundToInt() * 5.0) }
        return MealIdeas.idea(sized.joinToString { "${it.food.name.substringBefore(',')} ${it.grams.roundToInt()} g" }, sized)
    }

    private const val COUNT = 3
    private const val YOGHURT = "usda170894"
    private const val OATS = "usda173904"
    private const val BREAD = "usda172688"
    private const val EGG = "usda173424"
    private const val BANANA = "usda173944"
    private const val POTATO = "usda170440"
    private const val BEANS = "usda169961"
    private const val CHICKEN = "usda171477"
    private const val BROCCOLI = "usda169967"
    private const val TOFU = "usda172475"
}
