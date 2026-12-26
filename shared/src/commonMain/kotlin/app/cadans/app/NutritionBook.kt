package app.cadans.app

import app.cadans.catalog.Catalog
import app.cadans.coach.IntakeWeek
import app.cadans.coach.Questions
import app.cadans.model.Bought
import app.cadans.model.Food
import app.cadans.model.FoodLog
import app.cadans.model.FoodSource
import app.cadans.model.Ingredient
import app.cadans.model.Meal
import app.cadans.model.Nutrient
import app.cadans.model.Nutrients
import app.cadans.model.NutritionTarget
import app.cadans.model.Recipe
import app.cadans.model.SavedMeal
import app.cadans.model.WaterLog
import app.cadans.nutrition.DayNutrition
import app.cadans.nutrition.MealIdea
import app.cadans.nutrition.MealIdeas
import app.cadans.nutrition.MealRoom
import app.cadans.nutrition.NutritionMath
import app.cadans.nutrition.OnPlate
import app.cadans.nutrition.PlateFood
import app.cadans.nutrition.PlateItem
import app.cadans.nutrition.PlateSize
import app.cadans.store.Days
import app.cadans.store.RecordStore
import app.cadans.store.Shelves
import kotlinx.datetime.LocalDate

data class DayValue(val day: LocalDate, val value: Double)

/** Something to buy for the planned meals, added up over all of them. */
data class ShoppingItem(val food: Food, val grams: Double, val bought: Boolean)

class NutritionBook internal constructor(private val store: RecordStore, private val shelves: Shelves, private val catalog: Catalog, private val shared: SharedFoods) {
    private val now get() = store.now

    /** The meal someone most likely wants to log at this moment. */
    fun mealNow(): Meal = when (store.now.minuteOfDay(store.now.ms()) / 60) {
        in 4..10 -> Meal.Breakfast
        in 11..14 -> Meal.Lunch
        in 17..21 -> Meal.Dinner
        else -> Meal.Snack
    }

    private fun eaten(from: LocalDate, to: LocalDate) = store.between(shelves.foodLogs, from, to).filter { !it.planned }

    /** What was eaten. Planned food is left out, also when its day has passed. */
    @Throws(Exception::class)
    fun logs(day: LocalDate): List<FoodLog> = eaten(day, day).sortedBy { it.loggedAtMs }

    @Throws(Exception::class)
    fun planned(day: LocalDate): List<FoodLog> = store.between(shelves.foodLogs, day, day).filter { it.planned }.sortedBy { it.loggedAtMs }

    val lastPlanDay: LocalDate get() = Days.shift(now.today(), PLAN_DAYS)

    /** What a day is about: the plan for a coming day, and otherwise what was eaten. */
    private fun entries(day: LocalDate) = if (day > now.today()) planned(day) else logs(day)

    @Throws(Exception::class)
    fun summary(day: LocalDate): DayNutrition = NutritionMath.summarize(entries(day))

    fun log(food: Food, grams: Double, meal: Meal, day: LocalDate): FoodLog {
        require(grams > 0) { "A portion needs a weight" }
        val entry = FoodLog(store.newId(), day, meal, food, grams, now.ms(), day > now.today())
        store.save(shelves.foodLogs, entry)
        return entry
    }

    /** Turns a planned food into an eaten one. */
    fun markEaten(id: String) {
        val entry = store.get(shelves.foodLogs, id) ?: return
        store.save(shelves.foodLogs, entry.copy(planned = false, loggedAtMs = now.ms()))
    }

    fun update(entry: FoodLog) = store.save(shelves.foodLogs, entry)

    fun delete(id: String) = store.delete(shelves.foodLogs, id)

    fun undoDelete(id: String) = store.restore(shelves.foodLogs.name, id)

    fun copyDay(from: LocalDate, to: LocalDate, meal: Meal?) {
        val time = now.ms()
        store.saveAll(shelves.foodLogs, entries(from).filter { meal == null || it.meal == meal }.map { it.copy(id = store.newId(), day = to, loggedAtMs = time, planned = to > now.today()) })
    }

    /** Own foods and recipes first, because the user made them on purpose. */
    @Throws(Exception::class)
    fun search(text: String): List<Food> {
        val words = text.lowercase().split(' ').filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        val own = (store.all(shelves.foods) + recipes().map(NutritionMath::asFood)).filter { f -> words.all(f.name.lowercase()::contains) }
        val taken = own.map { it.code }.toSet()
        return own + shared.search(words).filter { it.code !in taken } + catalog.search(text)
    }

    /** Somebody typed these numbers, so a database must not replace them. */
    internal fun isOwn(food: Food): Boolean = food.source == FoodSource.Custom

    fun byBarcode(code: String): Food? = own(code) ?: shared.food(code) ?: catalog.food(code)

    /** What this person typed over from the label. */
    internal fun own(code: String): Food? = Catalog.variants(code).firstNotNullOfOrNull { store.get(shelves.foods, it) } ?: store.get(shelves.foods, code)

    /** Foods from the last 60 days, most used first, each with the portion used last. */
    @Throws(Exception::class)
    fun recent(max: Int = 25): List<FoodLog> =
        eaten(Days.shift(now.today(), -60), now.today())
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

    @Throws(Exception::class)
    fun recipes(): List<Recipe> = store.all(shelves.recipes).sortedBy { it.name.lowercase() }

    fun saveRecipe(id: String?, name: String, ingredients: List<Ingredient>, servings: Double, cookedGrams: Double?, link: String? = null): Recipe {
        require(name.isNotBlank() && ingredients.isNotEmpty() && servings > 0) { "A recipe needs a name, ingredients and servings" }
        return Recipe(id ?: store.newId(), name.trim(), ingredients, servings, cookedGrams, link).also { store.save(shelves.recipes, it) }
    }

    fun deleteRecipe(id: String) = store.delete(shelves.recipes, id)

    @Throws(Exception::class)
    fun savedMeals(): List<SavedMeal> = store.all(shelves.savedMeals).sortedBy { it.name.lowercase() }

    fun saveMeal(name: String, day: LocalDate, meal: Meal): SavedMeal? {
        val items = entries(day).filter { it.meal == meal }.map { Ingredient(it.food, it.grams) }
        if (items.isEmpty() || name.isBlank()) return null
        return SavedMeal(store.newId(), name.trim(), items).also { store.save(shelves.savedMeals, it) }
    }

    fun logMeal(saved: SavedMeal, meal: Meal, day: LocalDate) {
        val time = now.ms()
        store.saveAll(shelves.foodLogs, saved.items.map { FoodLog(store.newId(), day, meal, it.food, it.grams, time, day > now.today()) })
    }

    /** Most people have one kind of plate at home, so the last choice stays. */
    var plateSize: PlateSize
        get() = PlateSize.entries.firstOrNull { it.name == store.setting(PLATE) } ?: PlateSize.Normal
        set(value) = store.putSetting(PLATE, value.name)

    /** What a photo of a plate can show. */
    fun plateFoods(): List<PlateFood> = catalog.plate()

    /** What was found on a photo of a plate, one line in the diary for each food. */
    fun logPlate(items: List<PlateItem>, meal: Meal, day: LocalDate) = logMeal(SavedMeal("", "", OnPlate.meal(items)), meal, day)

    fun deleteMeal(id: String) = store.delete(shelves.savedMeals, id)

    /** Meals that fit what is left of the day, from the user's own meals, recipes and diary. Empty for days that are over, and without a target for energy, so also for minors. */
    fun ideas(day: LocalDate, meal: Meal, target: NutritionTarget): List<MealIdea> {
        val energy = target.energyKcal?.takeIf { day >= now.today() } ?: return emptyList()
        val entries = entries(day)
        val sum = NutritionMath.summarize(entries)
        // With a food of unknown energy the rest of the day is unknown too.
        if (entries.isNotEmpty() && sum.totals[Nutrient.Energy]?.complete != true) return emptyList()
        val room = MealIdeas.room(meal, energy.toDouble(), energy - sum[Nutrient.Energy], target.proteinG?.let { it - sum[Nutrient.Protein] }, entries.map { it.meal }.toSet()) ?: return emptyList()
        val eaten = eaten(Days.shift(now.today(), -60), now.today())
            .filter { it.meal == meal && it.day != day && it.food.source != FoodSource.QuickAdd }
            .groupBy { it.day }.entries.sortedByDescending { it.key }
            .mapNotNull { (date, logs) -> MealIdeas.idea(logs.joinToString { it.food.name }, logs.map { Ingredient(it.food, it.grams) }, date) }
        return MealIdeas.pick(ownDishes().map { it.second } + eaten, room)
    }

    /** Saved meals and recipes as one portion, each with a key of its own. Only those of which the energy is known. */
    internal fun ownDishes(): List<Pair<String, MealIdea>> =
        savedMeals().mapNotNull { saved -> MealIdeas.idea(saved.name, saved.items)?.let { "meal:${saved.id}" to it } } +
            recipes().mapNotNull { recipe ->
                val food = NutritionMath.asFood(recipe)
                food.servingGrams?.let { MealIdeas.idea(recipe.name, listOf(Ingredient(food, it))) }?.let { food.code to it }
            }

    /** When somebody usually eats this, going by the last three months. Null when they never did. */
    internal fun usualMeal(codes: Set<String>): Meal? =
        eaten(Days.shift(now.today(), -90), now.today()).groupBy { it.day to it.meal }.entries.filter { (_, logs) -> logs.map { it.food.code }.containsAll(codes) }
            .groupingBy { it.key.second }.eachCount().maxByOrNull { it.value }?.key

    /** What stands in the plan of a coming day, per meal. A food of unknown energy counts as nothing. */
    internal fun plannedMeals(day: LocalDate): Map<Meal, MealIdea> = planned(day).groupBy { it.meal }.mapValues { (_, logs) ->
        val items = logs.map { Ingredient(it.food, it.grams) }
        val name = items.joinToString { it.food.name.substringBefore(',') }
        MealIdeas.idea(name, items) ?: MealIdea(name, items, logs.sumOf { it.nutrients[Nutrient.Energy] ?: 0.0 }, null)
    }

    /** Puts many meals in the plan at once and gives the entries that this made. */
    internal fun planMeals(meals: List<Triple<LocalDate, Meal, MealIdea>>): List<String> {
        val time = now.ms()
        val logs = meals.flatMap { (day, meal, idea) -> idea.items.map { FoodLog(store.newId(), day, meal, it.food, it.grams, time, day > now.today()) } }
        store.saveAll(shelves.foodLogs, logs)
        return logs.map { it.id }
    }

    internal fun unplan(ids: List<String>) = ids.forEach { id -> if (store.get(shelves.foodLogs, id)?.planned == true) delete(id) }

    /** What is left of [day] for one meal. Null when that is unknown or when there is no target for energy. */
    internal fun room(day: LocalDate, meal: Meal, target: NutritionTarget): MealRoom? = left(day, target)?.let { left ->
        MealIdeas.room(meal, (target.energyKcal ?: return null).toDouble(), left, target.proteinG?.let { it - summary(day)[Nutrient.Protein] }, entries(day).map { it.meal }.toSet())
    }

    /** Below zero when more was eaten than the target. Null without a target, or with a food of which nobody knows the energy. */
    internal fun left(day: LocalDate, target: NutritionTarget): Double? {
        val energy = target.energyKcal ?: return null
        val sum = summary(day)
        return if (sum.items > 0 && sum.totals[Nutrient.Energy]?.complete != true) null else energy - sum[Nutrient.Energy]
    }

    /** One of the common foods in the list that comes with the app. */
    internal fun common(code: String): Food? = catalog.common(code)

    /** The food that somebody means with a few words, or null when none of them really carries that name. */
    internal fun named(words: String, headFirst: Boolean): Food? {
        val wanted = words.split(' ')
        fun closeness(food: Food): Int {
            val name = Questions.plain(food.name).split(' ')
            // The last word before the comma says what it is: "Whole milk" is milk and "Milk chocolate" is not. The same
            // goes for compounds, such as "Vollmilch" and "Milchschokolade". In French the first word does that.
            val before = food.name.substringBefore(',')
            val head = Questions.plain(before).split(' ').let { if (headFirst) it.first() else it.last() }
            // "Süßkartoffel-Pommes" is one word, so it is not simply "Pommes".
            val joined = !headFirst && '-' in before.substringAfterLast(' ')
            return wanted.minOf { w -> if (!joined && stem(head) == stem(w)) 4 else name.maxOf { n -> if (stem(n) == stem(w)) 3 else if (w.length > 3 && n.endsWith(w)) 2 else if (n.startsWith(w) && n.length - w.length > 3) 1 else 0 } }
        }
        fun best(foods: List<Food>, least: Int) = foods.filter { it.per100g[Nutrient.Energy] != null }.map { it to closeness(it) }.filter { it.second >= least }
            .sortedWith(compareByDescending<Pair<Food, Int>> { it.second }.thenBy { Questions.plain(it.first.name).count { c -> c == ' ' } }).firstOrNull()?.first
        val own = store.all(shelves.foods) + recipes().map(NutritionMath::asFood)

        // Who asks about chicken does not mean raw chicken.
        fun ready(food: Food) = (FRIED[food.code] ?: RAW.entries.firstOrNull { it.value.first == food.code }?.key)?.let(::common) ?: food
        return best(own, 4) ?: catalog.meant(words)?.let(::ready) ?: best(own + catalog.common(), 2) ?: best(catalog.search(words), 3) ?: best(catalog.common(), 1)
    }

    /** Enough to see that "frietje" and "frieten", or "egg" and "eggs", are the same thing. */
    private fun stem(word: String): String = when (word) {
        "eieren", "eitje", "eitjes", "eier" -> "ei"
        "kip", "kippen" -> "kippenborst"
        "hahnchen", "huhn" -> "hahnchenbrust"
        "patat", "friet", "frietje", "frietjes", "fritten" -> "friet"
        else -> ENDINGS.firstOrNull { word.length - it.length >= 3 && word.endsWith(it) }?.let(word::removeSuffix) ?: word
    }

    fun logIdea(idea: MealIdea, meal: Meal, day: LocalDate) = logMeal(SavedMeal("", idea.name, idea.items), meal, day)

    // Shopping

    /** Everything needed for the planned meals from today on. Recipes are split into their ingredients, and what is planned cooked is bought raw. */
    @Throws(Exception::class)
    fun shoppingList(): List<ShoppingItem> {
        val bought = store.get(shelves.bought, Shelves.ONLY)?.grams.orEmpty()
        val recipes = recipes().associateBy { "recipe:${it.id}" }
        return store.between(shelves.foodLogs, now.today(), lastPlanDay)
            .filter { it.planned && it.food.source != FoodSource.QuickAdd }
            .flatMap { log ->
                val recipe = recipes[log.food.code] ?: return@flatMap listOf(Ingredient(log.food, log.grams))
                val part = log.grams / (recipe.cookedGrams ?: recipe.ingredients.sumOf { it.grams })
                recipe.ingredients.map { it.copy(grams = it.grams * part) }
            }
            .map { item -> RAW[item.food.code]?.let { (code, factor) -> common(code)?.let { Ingredient(it, item.grams * factor) } } ?: item }
            .groupBy { it.food.code }.values
            .map { same ->
                val grams = same.sumOf { it.grams }
                // Planning more of something puts it back on the list.
                ShoppingItem(same.first().food, grams, (bought[same.first().food.code] ?: 0.0) >= grams - 0.5)
            }
            .sortedBy { it.food.name.lowercase() }
    }

    fun setBought(item: ShoppingItem, bought: Boolean) {
        // Only what is still on the list is kept, so old ticks do not pile up.
        val ticked = shoppingList().filter { it.bought && it.food.code != item.food.code }.associate { it.food.code to it.grams }
        store.save(shelves.bought, Bought(if (bought) ticked + (item.food.code to item.grams) else ticked))
    }

    // Water

    @Throws(Exception::class)
    fun water(day: LocalDate): Int = store.between(shelves.water, day, day).sumOf { it.millilitres }

    fun addWater(millilitres: Int, day: LocalDate) {
        require(millilitres in 1..5000) { "Unlikely amount of water" }
        store.save(shelves.water, WaterLog(store.newId(), day, millilitres, now.ms()))
    }

    fun undoWater(day: LocalDate) {
        store.between(shelves.water, day, day).sortedBy { it.loggedAtMs }.lastOrNull()?.let { store.delete(shelves.water, it.id) }
    }

    // Trends

    private class Span(val revision: Long, val from: LocalDate, val to: LocalDate, val days: List<Pair<LocalDate, DayNutrition>>)

    /** The last spans that were added up. A report asks for the same year once for every nutrient. */
    private var spans: List<Span> = emptyList()

    private fun days(from: LocalDate, to: LocalDate): List<Pair<LocalDate, DayNutrition>> {
        // The revision comes first. What changes while reading then only means reading once more.
        val revision = store.revision.value
        val known = spans.filter { it.revision == revision }
        known.firstOrNull { it.from == from && it.to == to }?.let { return it.days }
        val days = eaten(from, to).groupBy { it.day }.entries.sortedBy { it.key }.map { (day, items) -> day to NutritionMath.summarize(items) }
        spans = (listOf(Span(revision, from, to, days)) + known).take(SPANS)
        return days
    }

    /** Only days with something logged. A day without entries is unknown, not zero. */
    @Throws(Exception::class)
    fun trend(nutrient: Nutrient, from: LocalDate, to: LocalDate): List<DayValue> =
        days(from, to).mapNotNull { (day, summary) -> summary.totals[nutrient]?.let { DayValue(day, it.amount) } }

    internal fun lastWeek(): IntakeWeek? {
        val today = now.today()
        // Today is still going on, so it would pull every average down.
        val days = eaten(Days.shift(today, -7), Days.shift(today, -1)).groupBy { it.day }.values.map(NutritionMath::summarize)
        if (days.isEmpty()) return null
        val fiber = days.mapNotNull { d -> d.totals[Nutrient.Fiber]?.takeIf { it.knownFor * 2 >= it.items }?.amount }
        return IntakeWeek(days.size, days.map { it[Nutrient.Energy] }.average(), days.map { it[Nutrient.Protein] }.average(), if (fiber.size * 2 >= days.size) fiber.average() else null)
    }

    companion object {
        const val PLAN_DAYS = 14
        private const val PLATE = "plate_size"
        private const val SPANS = 4

        /** What to buy for a food from the list that is given cooked, and how much of it for a gram on the plate. */
        private val RAW = mapOf(
            "usda168878" to ("usda168877" to 0.36), "usda169704" to ("usda169703" to 0.34), "usda169737" to ("usda169736" to 0.43),
            "usda169700" to ("usda169699" to 0.3), "usda170287" to ("usda170688" to 0.25), "usda168917" to ("usda168874" to 0.33), "usda172421" to ("usda172420" to 0.33),
            "usda170440" to ("usda170026" to 1.1), "usda168483" to ("usda168482" to 1.2), "usda169967" to ("usda170379" to 1.0),
            "usda171477" to ("usda171077" to 1.35), "usda175168" to ("usda175167" to 1.25), "usda173424" to ("usda171287" to 1.0), "usda172187" to ("usda171287" to 0.9),
        )

        /** What people buy raw but would not eat like that: steak, minced meat, cod, bacon, sausages and so on. */
        private val FRIED = mapOf(
            "usda174763" to "fndds21101000", "usda174036" to "fndds21500100", "usda174030" to "fndds21500100", "usda167902" to "fndds22002000", "usda171955" to "fndds26109120",
            "usda168249" to "fndds22210300", "usda168277" to "usda168322", "usda171631" to "fndds25221405", "usda174515" to "usda171496", "usda173627" to "usda172388",
            "usda171505" to "fndds24207000", "usda174370" to "fndds23132000", "usda175290" to "fndds23220010", "usda174317" to "fndds23101000", "usda175159" to "usda173709", "usda168482" to "usda168483",
            "usda167812" to "fndds22708020", "usda168230" to "fndds22101020",
        )
        private val ENDINGS = listOf("tjes", "tje", "jes", "je", "en", "s", "n", "e", "x")
    }
}
