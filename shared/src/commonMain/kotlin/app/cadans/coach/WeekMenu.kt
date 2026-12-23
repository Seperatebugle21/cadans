package app.cadans.coach

import app.cadans.model.Food
import app.cadans.model.Ingredient
import app.cadans.model.Meal
import app.cadans.model.Nutrient
import app.cadans.nutrition.MealIdea
import app.cadans.nutrition.MealIdeas
import app.cadans.nutrition.MealRoom
import app.cadans.product.Allergen
import kotlinx.datetime.LocalDate
import kotlin.math.roundToInt
import kotlin.random.Random

/** One meal of a menu. [key] says which dish it is. It is empty for food that was in the plan already, which the menu leaves alone. */
data class MenuMeal(val meal: Meal, val idea: MealIdea, val key: String, internal val seen: Set<String> = setOf(key)) {
    val fixed: Boolean get() = key.isEmpty()
}

data class MenuDay(val day: LocalDate, val meals: List<MenuMeal>) {
    val energyKcal: Double get() = meals.sumOf { it.idea.energyKcal }
    val proteinG: Double get() = meals.sumOf { it.idea.proteinG ?: 0.0 }
}

/** Something to eat for a week. [added] holds the diary entries that it became, or nothing while it is only a proposal. */
data class WeekMenu(val days: List<MenuDay>, internal val diet: Diet, internal val turn: Int, val added: List<String> = emptyList()) {
    /** Nothing to add, because every meal of the week was planned already. */
    val full: Boolean get() = days.all { day -> day.meals.all { it.fixed } }
}

/** A dish of somebody's own: a recipe or a saved meal, as one portion. */
class OwnDish(val key: String, val name: String, val meal: Meal, val items: List<Ingredient>)

/**
 * Makes a menu that fits somebody's goal. It chooses from their own dishes and from [Plates], fits the amounts to what
 * a day needs, and sees to it that the days differ.
 */
internal class MenuMaker(
    private val energyGoal: Int?,
    private val proteinGoal: Int?,
    private val diet: Diet,
    private val avoids: Set<Allergen>,
    private val own: List<OwnDish>,
    private val turn: Int,
    private val food: (String) -> Food?,
) {
    /** [first] is what a dish is mostly made of. Two of the same on one day, or two evenings in a row, is dull. */
    private class Dish(val key: String, val first: String, val own: Boolean, val fit: (MealRoom?) -> MealIdea?)

    /** Somebody who needs a lot fills the plate more. */
    private val most = if ((energyGoal ?: 0) > MUCH) 2.0 else 1.5

    /** The dishes for each meal, in an order that differs with every [turn] and stays the same for one. */
    private val dishes: Map<Meal, List<Dish>> = Meal.entries.associateWith { meal ->
        val mine = own.filter { it.meal == meal }.map { dish -> Dish(dish.key, dish.items.first().food.code, true) { scaled(dish, it) } }
        val simple = Plates.all.withIndex().filter { (_, plate) -> meal in plate.meals && Plates.suits(plate, diet, avoids) }
            .map { (number, plate) -> Dish("plate:$number", plate.parts.first().first, false) { Plates.idea(plate, it, food, most) } }
        (mine + simple).shuffled(Random(turn * 31 + meal.ordinal))
    }

    fun make(days: List<LocalDate>, planned: (LocalDate) -> Map<Meal, MealIdea>): WeekMenu {
        val made = mutableListOf<MenuDay>()
        for (day in days) made += day(day, planned(day), made)
        return WeekMenu(made, diet, turn)
    }

    private fun day(day: LocalDate, planned: Map<Meal, MealIdea>, before: List<MenuDay>): MenuDay {
        val meals = planned.map { (meal, idea) -> MenuMeal(meal, idea, "") }.toMutableList()
        val open = Meal.entries.filter { it !in planned }
        for (meal in open) {
            val room = room(meal, meals, open.filter { o -> meals.none { it.meal == o } })
            choose(meal, room, meals, before, emptySet())?.let { meals += it }
        }
        // And eats more often.
        if (energyGoal != null && Meal.Snack in open) {
            repeat(3) {
                val left = energyGoal - meals.sumOf { it.idea.energyKcal }
                if (left > SNACK) choose(Meal.Snack, MealRoom(left, protein(meals)), meals, before, emptySet())?.let { meals += it }
            }
        }
        return MenuDay(day, meals.sortedBy { ORDER.indexOf(it.meal) })
    }

    /** Another dish for one meal. What was shown there before comes back only when everything had its turn. */
    fun swap(menu: WeekMenu, day: LocalDate, index: Int): WeekMenu {
        val at = menu.days.indexOfFirst { it.day == day }
        val old = menu.days.getOrNull(at)?.meals?.getOrNull(index)?.takeIf { !it.fixed } ?: return menu
        val others = menu.days[at].meals.filterIndexed { i, _ -> i != index }
        val room = energyGoal?.let { MealRoom((it - others.sumOf { m -> m.idea.energyKcal }).coerceAtLeast(it * 0.05), protein(others)) }
        val rest = menu.days.filterIndexed { i, _ -> i != at }
        val new = choose(old.meal, room, others, rest, old.seen)?.let { it.copy(seen = old.seen + it.key) }
            ?: choose(old.meal, room, others, rest, setOf(old.key))?.let { it.copy(seen = setOf(old.key, it.key)) } ?: return menu
        val meals = menu.days[at].meals.toMutableList().also { it[index] = new }
        return menu.copy(days = menu.days.toMutableList().also { it[at] = it[at].copy(meals = meals) })
    }

    private fun protein(meals: List<MenuMeal>): Double? = proteinGoal?.let { (it - meals.sumOf { m -> m.idea.proteinG ?: 0.0 }).coerceAtLeast(0.0) }

    private fun room(meal: Meal, had: List<MenuMeal>, open: List<Meal>): MealRoom? {
        val left = (energyGoal ?: return null) - had.sumOf { it.idea.energyKcal }
        val share = MealIdeas.share(meal) / open.sumOf { MealIdeas.share(it) }
        return MealRoom((left * share).coerceIn(energyGoal * 0.05, energyGoal * MealIdeas.share(meal) * 1.5), protein(had)?.let { it * share })
    }

    private fun choose(meal: Meal, room: MealRoom?, today: List<MenuMeal>, rest: List<MenuDay>, not: Set<String>): MenuMeal? {
        val used = rest.flatMap { it.meals }
        val yesterday = rest.lastOrNull()?.meals.orEmpty()
        fun first(meal: MenuMeal) = meal.idea.items.first().food.code
        return dishes.getValue(meal).filter { dish -> dish.key !in not && today.none { it.key == dish.key } }.mapNotNull { dish ->
            val idea = dish.fit(room) ?: return@mapNotNull null
            var cost = used.count { it.key == dish.key } * 3.0
            if (yesterday.any { it.key == dish.key }) cost += 4
            if (meal != Meal.Snack && today.any { !it.fixed && first(it) == dish.first }) cost += 2
            if (meal == Meal.Dinner && yesterday.any { it.meal == meal && !it.fixed && first(it) == dish.first }) cost += 2
            if (room != null) {
                cost += 3 * kotlin.math.abs(idea.energyKcal - room.energyKcal) / room.energyKcal
                room.proteinG?.takeIf { it > 0 }?.let { cost += 1.5 * ((it - (idea.proteinG ?: (it / 2))) / it).coerceAtLeast(0.0) }
            }
            // Somebody made it on purpose, so it comes back sooner than a simple plate.
            if (dish.own) cost -= 1
            MenuMeal(meal, idea, dish.key) to cost
        }.minByOrNull { it.second }?.first
    }

    private fun scaled(dish: OwnDish, room: MealRoom?): MealIdea? {
        val whole = MealIdeas.idea(dish.name, dish.items) ?: return null
        if (room == null || whole.energyKcal <= 0) return whole
        val factor = (room.energyKcal / whole.energyKcal).coerceIn(0.6, most)
        return MealIdeas.idea(dish.name, dish.items.map { it.copy(grams = (it.grams * factor / 5).roundToInt().coerceAtLeast(1) * 5.0) })
    }

    companion object {
        const val DAYS = 7

        /** Less than this below the goal is close enough. */
        private const val SNACK = 150.0
        private const val MUCH = 2700
        private val ORDER = listOf(Meal.Breakfast, Meal.Lunch, Meal.Dinner, Meal.Snack)
    }
}
