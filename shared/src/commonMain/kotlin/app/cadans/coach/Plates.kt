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
    private val evening = setOf(Meal.Dinner)
    private val warm = setOf(Meal.Lunch, Meal.Dinner)
    private val between = setOf(Meal.Snack)

    val all = listOf(
        Plate(morning, Diet.Vegetarian, YOGHURT to 200, OATS to 40, BLUEBERRIES to 100),
        Plate(morning, Diet.Vegetarian, BREAD to 70, EGG to 100, TOMATO to 120),
        Plate(morning, Diet.Vegan, SOY_DRINK to 250, OATS to 50, RASPBERRIES to 100),
        Plate(morning, Diet.Vegan, BREAD to 70, PEANUT_BUTTER to 20, BANANA to 120),
        Plate(morning, Diet.Vegetarian, SCRAMBLED_EGG to 120, RYE_BREAD to 70),
        Plate(morning, Diet.Vegetarian, EGG to 100, BANANA to 120, STRAWBERRIES to 100),
        Plate(morning, Diet.Vegan, SOY_DRINK to 250, BANANA to 120, ALMONDS to 25),
        Plate(morning, Diet.Vegetarian, LOW_FAT_YOGHURT to 250, OATS to 50, STRAWBERRIES to 100, WALNUTS to 15),
        Plate(morning, Diet.Vegetarian, OATS to 60, MILK to 250, BANANA to 100),
        Plate(morning, Diet.Everything, BREAD to 70, HAM to 40, APPLE to 150),
        Plate(morning, Diet.Vegetarian, BREAD to 70, COTTAGE_CHEESE to 100, RASPBERRIES to 80),
        Plate(morning, Diet.Vegetarian, BREAD to 70, GOUDA to 30, KIWI to 150),
        Plate(morning, Diet.Vegan, OATS to 50, SOY_DRINK to 250, PEAR to 150, CHIA to 10),
        Plate(noon, Diet.Everything, BREAD to 105, TURKEY to 80, TOMATO to 120),
        Plate(noon, Diet.Everything, TUNA to 100, POTATO to 200, BEANS to 150),
        Plate(noon, Diet.Vegan, CHICKPEAS to 150, COUSCOUS to 160, PEPPER to 120),
        Plate(noon, Diet.Vegetarian, LENTILS to 180, FETA to 50, TOMATO to 150),
        Plate(noon, Diet.Vegetarian, BREAD to 105, COTTAGE_CHEESE to 100, CUCUMBER to 100),
        Plate(noon, Diet.Vegetarian, BREAD to 105, EGG to 100, LETTUCE to 40, TOMATO to 100),
        Plate(noon, Diet.Everything, BREAD to 105, HAM to 60, CUCUMBER to 100),
        Plate(noon, Diet.Everything, BREAD to 105, TUNA to 80, SWEETCORN to 50, LETTUCE to 40),
        Plate(noon, Diet.Vegan, BREAD to 105, HUMMUS to 60, CARROT to 100),
        Plate(noon, Diet.Vegetarian, BREAD to 105, MOZZARELLA to 60, TOMATO to 150),
        Plate(noon, Diet.Everything, QUINOA to 180, CHICKEN to 100, CUCUMBER to 100, OIL to 10),
        Plate(noon, Diet.Vegan, QUINOA to 180, BLACK_BEANS to 120, SWEETCORN to 80, PEPPER to 100),
        Plate(noon, Diet.Vegetarian, PASTA to 200, MOZZARELLA to 60, TOMATO to 150, SPINACH to 50),
        Plate(noon, Diet.Vegan, BULGUR to 200, CHICKPEAS to 120, TOMATO to 150, OIL to 10),
        Plate(warm, Diet.Everything, CHICKEN to 150, RICE to 180, BROCCOLI to 200),
        Plate(warm, Diet.Everything, SALMON to 140, POTATO to 250, BEANS to 200),
        Plate(warm, Diet.Vegan, TOFU to 150, BROWN_RICE to 180, BROCCOLI to 200),
        Plate(warm, Diet.Everything, PRAWNS to 150, PASTA to 220, COURGETTE to 200),
        Plate(warm, Diet.Vegan, BLACK_BEANS to 180, RICE to 150, AVOCADO to 75),
        Plate(warm, Diet.Everything, TURKEY to 150, SWEET_POTATO to 250, PEAS to 120),
        Plate(warm, Diet.Vegan, TEMPEH to 120, BULGUR to 180, PEPPER to 160),
        Plate(evening, Diet.Everything, MINCED_BEEF to 125, PASTA to 220, TOMATO to 200, ONION to 50),
        Plate(evening, Diet.Everything, MINCED_BEEF to 125, KIDNEY_BEANS to 120, RICE to 180, PEPPER to 120),
        Plate(evening, Diet.Everything, STEAK to 150, POTATO to 250, LETTUCE to 80, OIL to 10),
        Plate(evening, Diet.Everything, COD to 180, POTATO to 250, LEEK to 200, OIL to 10),
        Plate(evening, Diet.Everything, CHICKEN to 150, COUSCOUS to 200, COURGETTE to 200, OIL to 10),
        Plate(evening, Diet.Everything, PORK to 150, POTATO to 250, SPROUTS to 200, OIL to 10),
        Plate(evening, Diet.Everything, CHICKEN_THIGH to 140, SWEET_POTATO to 250, BEANS to 200),
        Plate(evening, Diet.Everything, SALMON to 140, RICE to 180, SPINACH to 150),
        Plate(evening, Diet.Everything, MUSSELS to 200, POTATO to 250, CELERY to 100),
        Plate(evening, Diet.Everything, PRAWNS to 150, RICE to 180, PEPPER to 150, OIL to 10),
        Plate(evening, Diet.Vegetarian, EGG to 150, POTATO to 250, SPINACH to 150, OIL to 10),
        Plate(evening, Diet.Vegetarian, FETA to 60, BULGUR to 200, COURGETTE to 150, PEPPER to 120),
        Plate(evening, Diet.Vegetarian, LENTILS to 150, PASTA to 200, TOMATO to 200, MOZZARELLA to 40),
        Plate(evening, Diet.Vegan, TOFU to 150, RICE to 180, PEPPER to 120, MUSHROOMS to 100, OIL to 10),
        Plate(evening, Diet.Vegan, CHICKPEAS to 180, RICE to 180, SPINACH to 150, TOMATO to 150, OIL to 10),
        Plate(evening, Diet.Vegan, KIDNEY_BEANS to 180, SWEET_POTATO to 250, SWEETCORN to 80, PEPPER to 100),
        Plate(evening, Diet.Vegan, LENTILS to 200, POTATO to 250, CARROT to 150, OIL to 10),
        Plate(between, Diet.Vegetarian, YOGHURT to 150, STRAWBERRIES to 150),
        Plate(between, Diet.Vegetarian, COTTAGE_CHEESE to 150, PINEAPPLE to 100),
        Plate(between, Diet.Vegan, APPLE to 180, ALMONDS to 25),
        Plate(between, Diet.Vegan, HUMMUS to 40, CARROT to 120),
        Plate(between, Diet.Vegetarian, EGG to 100, CUCUMBER to 100),
        Plate(between, Diet.Vegan, BANANA to 120, PEANUT_BUTTER to 16),
        Plate(between, Diet.Vegan, KIWI to 150),
        Plate(between, Diet.Vegetarian, LOW_FAT_YOGHURT to 200, RASPBERRIES to 100),
        Plate(between, Diet.Vegetarian, GOUDA to 30, GRAPES to 100),
        Plate(between, Diet.Vegetarian, MILK to 250, BANANA to 120),
        Plate(between, Diet.Vegan, PEAR to 170, WALNUTS to 20),
        Plate(between, Diet.Vegan, MANDARIN to 120, HAZELNUTS to 25),
    )

    /** Foods with a lot of protein, each with a normal amount. */
    val protein = listOf(
        Plate(between, Diet.Vegetarian, YOGHURT to 200), Plate(between, Diet.Everything, CHICKEN to 120), Plate(between, Diet.Vegan, TOFU to 125),
        Plate(between, Diet.Vegetarian, EGG to 100), Plate(between, Diet.Everything, TUNA to 100), Plate(between, Diet.Vegan, LENTILS to 200),
        Plate(between, Diet.Vegetarian, COTTAGE_CHEESE to 150), Plate(between, Diet.Vegan, TEMPEH to 100), Plate(between, Diet.Vegetarian, WHEY to 30),
    )

    fun suits(plate: Plate, diet: Diet, avoids: Set<Allergen> = emptySet()): Boolean = plate.diet >= diet && plate.parts.none { (code, _) -> avoids.any { it in allergens[code].orEmpty() } }

    /** What the foods above contain. Oats count as gluten, because most of them were near wheat. */
    private val allergens: Map<String, Set<Allergen>> = listOf(
        Allergen.Milk to listOf(YOGHURT, LOW_FAT_YOGHURT, MILK, COTTAGE_CHEESE, GOUDA, MOZZARELLA, FETA, WHEY, SCRAMBLED_EGG),
        Allergen.Gluten to listOf(OATS, BREAD, RYE_BREAD, PASTA, COUSCOUS, BULGUR),
        Allergen.Egg to listOf(EGG, SCRAMBLED_EGG),
        Allergen.Soy to listOf(TOFU, SOY_DRINK, TEMPEH),
        Allergen.Peanut to listOf(PEANUT_BUTTER),
        Allergen.Nuts to listOf(ALMONDS, WALNUTS, HAZELNUTS),
        Allergen.Sesame to listOf(HUMMUS),
        Allergen.Fish to listOf(TUNA, SALMON, COD),
        Allergen.Crustaceans to listOf(PRAWNS),
        Allergen.Molluscs to listOf(MUSSELS),
        Allergen.Celery to listOf(CELERY),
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

    /** [most] is how much more than a normal portion it can be. */
    fun idea(plate: Plate, room: MealRoom?, food: (String) -> Food?, most: Double = 1.5): MealIdea? {
        val items = plate.parts.map { (code, grams) -> Ingredient(food(code) ?: return null, grams.toDouble()) }
        val energy = items.sumOf { (it.food.per100g[Nutrient.Energy] ?: return null) * it.grams / 100 }
        val factor = if (room == null) 1.0 else (room.energyKcal / energy).coerceIn(0.6, most)
        val sized = items.map { it.copy(grams = (it.grams * factor / 5).roundToInt() * 5.0) }
        return MealIdeas.idea(sized.joinToString { "${it.food.name.substringBefore(',')} ${it.grams.roundToInt()} g" }, sized)
    }

    private const val COUNT = 3
    private const val YOGHURT = "usda170894"
    private const val LOW_FAT_YOGHURT = "usda170886"
    private const val MILK = "usda171267"
    private const val SOY_DRINK = "usda172446"
    private const val COTTAGE_CHEESE = "usda172182"
    private const val GOUDA = "usda171241"
    private const val MOZZARELLA = "usda170845"
    private const val FETA = "usda173420"
    private const val WHEY = "usda173180"
    private const val EGG = "usda173424"
    private const val SCRAMBLED_EGG = "usda172187"
    private const val OATS = "usda173904"
    private const val BREAD = "usda172688"
    private const val RYE_BREAD = "usda172684"
    private const val PASTA = "usda169737"
    private const val RICE = "usda168878"
    private const val BROWN_RICE = "usda169704"
    private const val COUSCOUS = "usda169700"
    private const val BULGUR = "usda170287"
    private const val QUINOA = "usda168917"
    private const val POTATO = "usda170440"
    private const val SWEET_POTATO = "usda168483"
    private const val CHICKEN = "usda171477"
    private const val CHICKEN_THIGH = "usda172388"
    private const val TURKEY = "usda171496"
    private const val HAM = "usda173864"
    private const val MINCED_BEEF = "usda174030"
    private const val STEAK = "usda174763"
    private const val PORK = "usda168249"
    private const val SALMON = "usda175168"
    private const val COD = "usda171955"
    private const val TUNA = "usda173709"
    private const val PRAWNS = "usda175180"
    private const val MUSSELS = "usda174217"
    private const val TOFU = "usda172475"
    private const val TEMPEH = "usda174272"
    private const val CHICKPEAS = "usda173757"
    private const val LENTILS = "usda172421"
    private const val BLACK_BEANS = "usda173735"
    private const val KIDNEY_BEANS = "usda175194"
    private const val HUMMUS = "usda174289"
    private const val PEANUT_BUTTER = "usda172470"
    private const val ALMONDS = "usda170567"
    private const val WALNUTS = "usda170187"
    private const val HAZELNUTS = "usda170581"
    private const val CHIA = "usda170554"
    private const val OIL = "usda171413"
    private const val BEANS = "usda169961"
    private const val BROCCOLI = "usda169967"
    private const val TOMATO = "usda170457"
    private const val PEPPER = "usda170108"
    private const val CUCUMBER = "usda168409"
    private const val CARROT = "usda170393"
    private const val LETTUCE = "usda169249"
    private const val SPINACH = "usda168462"
    private const val COURGETTE = "usda169291"
    private const val LEEK = "usda169246"
    private const val SPROUTS = "usda170383"
    private const val CELERY = "usda169988"
    private const val MUSHROOMS = "usda169251"
    private const val ONION = "usda170000"
    private const val SWEETCORN = "usda169998"
    private const val PEAS = "usda170419"
    private const val AVOCADO = "usda171705"
    private const val BANANA = "usda173944"
    private const val APPLE = "usda171688"
    private const val PEAR = "usda169118"
    private const val KIWI = "usda168153"
    private const val GRAPES = "usda174683"
    private const val MANDARIN = "usda169105"
    private const val PINEAPPLE = "usda169124"
    private const val STRAWBERRIES = "usda167762"
    private const val RASPBERRIES = "usda167755"
    private const val BLUEBERRIES = "usda171711"
}
