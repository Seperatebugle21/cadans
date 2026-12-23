package app.cadans.app

import app.cadans.coach.Diet
import app.cadans.coach.MenuMaker
import app.cadans.coach.OwnDish
import app.cadans.coach.WeekMenu
import app.cadans.model.Meal
import app.cadans.store.Days
import app.cadans.store.RecordStore
import kotlinx.datetime.LocalDate

/** Something to eat for the coming week. It is a proposal until somebody puts it in the plan, which also fills the shopping list. */
class MenuBook internal constructor(private val store: RecordStore, private val profiles: ProfileBook, private val nutrition: NutritionBook, private val products: ProductBook) {
    /** Every menu of this app run differs from the one before. */
    private var turns = 0

    /** From tomorrow on. Meals that are planned already stay as they are. */
    fun make(diet: Diet = Diet.Everything): WeekMenu {
        val turn = store.now.today().toEpochDays().toInt() + turns++
        val wished = maxOf(diet, products.wishes().diet)
        return maker(wished, turn).make(List(MenuMaker.DAYS) { Days.shift(store.now.today(), it + 1) }, nutrition::plannedMeals)
    }

    /** Another menu for the same wishes. */
    fun other(menu: WeekMenu): WeekMenu = make(menu.diet)

    /** Something else for the meal at [index] of one day. */
    fun swap(menu: WeekMenu, day: LocalDate, index: Int): WeekMenu = if (menu.added.isEmpty()) maker(menu.diet, menu.turn).swap(menu, day, index) else menu

    fun plan(menu: WeekMenu): WeekMenu {
        if (menu.added.isNotEmpty()) return menu
        return menu.copy(added = nutrition.planMeals(menu.days.flatMap { day -> day.meals.filter { !it.fixed }.map { Triple(day.day, it.meal, it.idea) } }))
    }

    /** Takes what this menu added out of the plan again. What was eaten in the meantime stays. */
    fun undo(menu: WeekMenu): WeekMenu {
        nutrition.unplan(menu.added)
        return menu.copy(added = emptyList())
    }

    private fun maker(diet: Diet, turn: Int): MenuMaker {
        val target = profiles.target()
        val avoids = products.wishes().avoids
        // Nobody can check an own dish for "without meat" or "without nuts".
        val own = if (diet == Diet.Everything && avoids.isEmpty()) dishes() else emptyList()
        return MenuMaker(target.energyKcal, target.proteinG, diet, avoids, own, turn, nutrition::common)
    }

    private fun dishes(): List<OwnDish> = nutrition.ownDishes().mapNotNull { (key, idea) ->
        // Half a day in one dish, or next to nothing, is not a meal for one.
        if (idea.energyKcal !in 60.0..1300.0) null else OwnDish(key, idea.name, nutrition.usualMeal(idea.items.map { it.food.code }.toSet()) ?: Meal.Dinner.takeIf { key.startsWith("recipe:") } ?: return@mapNotNull null, idea.items)
    }
}
