package app.cadans

import app.cadans.app.AppCore
import app.cadans.coach.Diet
import app.cadans.coach.Plates
import app.cadans.coach.Topic
import app.cadans.coach.WeekMenu
import app.cadans.model.CoachPermission
import app.cadans.model.EnergyAim
import app.cadans.model.FoodSource
import app.cadans.model.Ingredient
import app.cadans.model.Meal
import app.cadans.model.Metric
import app.cadans.model.Nutrient
import app.cadans.model.NutritionTarget
import app.cadans.product.Allergen
import app.cadans.store.Days
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** A menu for a week, asked through Coach. */
class WeekMenuTest {
    private val now = TestNow()
    private val today get() = now.today()

    private fun fed(energy: Int? = 2400, protein: Int? = 140): AppCore = core(now).apply {
        profiles.save(lifter())
        CoachPermission.entries.forEach { profiles.setPermission(it, true) }
        health.add(Metric.Weight, 80.0, today)
        assertEquals(null, profiles.setManualTarget(NutritionTarget(EnergyAim.Maintain, energy, protein), insist = true))
    }

    private fun codes(menu: WeekMenu) = menu.days.flatMap { it.meals }.flatMap { it.idea.items }.map { it.food.code }.toSet()

    @Test
    fun everyPlateIsMadeOfFoodThatIsThereAndIsANormalMeal() {
        val core = fed()
        for (plate in Plates.all + Plates.protein) {
            val idea = assertNotNull(Plates.idea(plate, null, core.nutrition::common), plate.parts.joinToString())
            val range = if (Meal.Snack in plate.meals) 80.0..320.0 else 280.0..760.0
            assertTrue(idea.energyKcal in range, "${idea.name}: ${idea.energyKcal}")
            assertTrue(idea.items.all { it.food.name.isNotBlank() && it.grams >= 5 })
        }
        assertEquals(Plates.all.size, Plates.all.map { p -> p.meals to p.parts.map { it.first } }.toSet().size, "The same plate twice")
    }

    @Test
    fun coachMakesAWeekThatFitsTheGoal() {
        for (energy in listOf(1500, 1900, 2400, 3000, 3600)) {
            val core = fed(energy, energy / 17)
            val answer = core.talk.ask(Topic.Menu)
            val menu = assertNotNull(answer.menu)
            assertEquals(List(7) { Days.shift(today, it + 1) }, menu.days.map { it.day })
            for (day in menu.days) {
                assertEquals(listOf(Meal.Breakfast, Meal.Lunch, Meal.Dinner, Meal.Snack), day.meals.map { it.meal }.distinct(), "In the order of the day")
                assertTrue(abs(day.energyKcal - energy) < energy * 0.12, "$energy: ${day.energyKcal}")
                assertTrue(day.proteinG > energy / 17 * 0.75, "$energy: ${day.proteinG} g of protein")
                assertEquals(day.meals.size, day.meals.map { it.key }.toSet().size, "Twice the same on one day")
            }
            val dinners = menu.days.map { day -> day.meals.first { it.meal == Meal.Dinner } }
            assertTrue(dinners.map { it.key }.toSet().size >= 6, "The evenings differ")
            assertTrue(answer.lines.none { '{' in it })
        }
    }

    @Test
    fun theQuestionStandsBetweenTheOthers() {
        val core = fed()
        assertTrue(Topic.Menu in core.talk.suggestions())
        for (question in listOf("Maak een weekmenu voor mij", "maak iets om te eten voor een week", "wat kan ik eten deze week met een boodschappenlijst", "make me a meal plan", "fais-moi un menu pour la semaine", "mach mir ein Wochenmenü", "Speiseplan bitte")) {
            assertEquals(Topic.Menu, core.talk.ask(question).topic, question)
        }
        assertEquals(Topic.Eat, core.talk.ask("wat kan ik nog eten").topic)
    }

    @Test
    fun wishesAreFollowed() {
        val core = fed()
        core.products.saveWishes(setOf(Allergen.Milk, Allergen.Nuts, Allergen.Gluten), Diet.Vegetarian)
        val menu = assertNotNull(core.talk.ask("vegan week menu").menu)
        val names = menu.days.flatMap { it.meals }.flatMap { it.idea.items }.map { it.food.name.lowercase() }
        for (no in listOf("yoghurt", "milk", "feta", "bread", "pasta", "almond", "egg", "chicken", "beef", "salmon")) assertTrue(names.none { no in it }, "$no in $names")
        // An own recipe cannot be checked, so it stays out.
        val milk = core.nutrition.search("whole milk").first()
        core.nutrition.saveRecipe(null, "Milk rice", listOf(Ingredient(milk, 400.0)), 1.0, null)
        assertTrue(core.menus.make().days.flatMap { it.meals }.none { it.idea.name == "Milk rice" })
    }

    @Test
    fun ownDishesComeBackAndPlannedMealsStay() {
        val core = fed()
        val beans = core.nutrition.search("black beans").first()
        val rice = core.nutrition.search("white rice").first()
        core.nutrition.saveRecipe(null, "Chili", listOf(Ingredient(beans, 400.0), Ingredient(rice, 600.0)), 2.0, null)
        val day = Days.shift(today, 2)
        core.nutrition.log(rice, 200.0, Meal.Dinner, day)
        val menu = core.menus.make()
        val meals = menu.days.flatMap { it.meals }
        val planned = meals.single { it.fixed }
        assertEquals(rice.code, planned.idea.items.single().food.code)
        assertEquals(Meal.Dinner, planned.meal)
        assertTrue(meals.count { it.idea.name == "Chili" } in 1..3)

        val before = core.nutrition.planned(day).size
        val added = core.menus.plan(menu)
        assertEquals(added, core.menus.plan(added), "Never twice")
        assertEquals(menu.days.sumOf { d -> d.meals.filter { !it.fixed }.sumOf { it.idea.items.size } }, added.added.size)
        assertTrue(core.nutrition.logs(today).isEmpty())
        assertTrue(core.menus.make().full)
        // What was eaten stays when the rest goes.
        core.nutrition.markEaten(added.added.first())
        val back = core.menus.undo(added)
        assertTrue(back.added.isEmpty())
        assertEquals(before, core.nutrition.planned(day).size)
        assertEquals(1, menu.days.sumOf { core.nutrition.logs(it.day).size })
    }

    @Test
    fun theShoppingListHasWhatAShopSells() {
        val core = fed()
        core.menus.plan(core.menus.make())
        val list = core.nutrition.shoppingList()
        assertTrue(list.size > 15)
        for (cooked in listOf("White rice, cooked", "Pasta, cooked", "Potatoes, boiled", "Chicken breast, cooked", "Egg, boiled", "Couscous, cooked")) assertTrue(list.none { it.food.name == cooked }, cooked)
        val rice = core.nutrition.search("white rice cooked").first { it.source == FoodSource.Generic }
        val other = fed()
        other.nutrition.log(rice, 180.0, Meal.Dinner, Days.shift(today, 1))
        val dry = other.nutrition.shoppingList().single()
        assertEquals("White rice, dry", dry.food.name)
        assertEquals(rice.per100g[Nutrient.Energy]!! * 180, dry.food.per100g[Nutrient.Energy]!! * dry.grams, 700.0)
        other.nutrition.setBought(dry, true)
        assertTrue(other.nutrition.shoppingList().single().bought)
    }

    @Test
    fun oneMealCanBeSomethingElse() {
        val core = fed()
        val menu = core.menus.make()
        val day = menu.days[3]
        val shown = mutableSetOf(day.meals[2].key)
        var now = menu
        repeat(12) {
            val next = core.menus.swap(now, day.day, 2)
            assertNotEquals(now.days[3].meals[2].key, next.days[3].meals[2].key)
            assertEquals(now.days.filterIndexed { i, _ -> i != 3 }, next.days.filterIndexed { i, _ -> i != 3 })
            assertTrue(abs(next.days[3].energyKcal - 2400) < 2400 * 0.2, "${next.days[3].energyKcal}")
            shown += next.days[3].meals[2].key
            now = next
        }
        assertEquals(13, shown.size, "Nothing comes back before the rest had its turn")
        assertNotEquals(menu.days, core.menus.other(menu).days)
        val answer = core.talk.ask(Topic.Menu).also(core.talk::keep)
        core.talk.keep(answer, now)
        assertEquals(now, core.talk.answers.first().menu)
    }

    @Test
    fun withoutAGoalThePortionsAreNormal() {
        val core = fed(null, null)
        val answer = core.talk.ask(Topic.Menu)
        assertTrue(answer.lines.none { "kcal" in it }, answer.lines.toString())
        assertTrue(answer.menu!!.days.all { it.meals.size == 4 })
        core.profiles.setPermission(CoachPermission.Nutrition, false)
        assertEquals(null, core.talk.ask(Topic.Menu).menu)
    }
}
