package app.cadans.nutrition

import app.cadans.model.Ingredient
import app.cadans.model.Meal
import app.cadans.model.Nutrient
import kotlinx.datetime.LocalDate
import kotlin.math.abs

/** Something the user knows how to make or buy. [eatenOn] is set when it is a meal from the diary. */
data class MealIdea(val name: String, val items: List<Ingredient>, val energyKcal: Double, val proteinG: Double?, val eatenOn: LocalDate? = null)

/** What is left for one meal. The rest of the day keeps its share. */
data class MealRoom(val energyKcal: Double, val proteinG: Double?)

/**
 * Picks meals that fit what is left of a day. It only chooses from what the user saved, cooked or ate before,
 * so nobody gets a dish they never asked for, and every number comes from their own food.
 */
object MealIdeas {
    private val shares = mapOf(Meal.Breakfast to 0.25, Meal.Lunch to 0.3, Meal.Dinner to 0.35, Meal.Snack to 0.1)

    /** The part of a day that a meal usually is. */
    internal fun share(meal: Meal): Double = shares.getValue(meal)

    /**
     * Meals that are already logged took their part. An earlier meal that is missing was skipped or not written down;
     * nobody knows which, so a later meal gets at most half more than its usual share and never has to make up for it.
     */
    fun room(meal: Meal, energyGoal: Double, energyLeft: Double, proteinLeft: Double?, logged: Set<Meal>): MealRoom? {
        if (energyLeft < SMALLEST_KCAL) return null
        val toCome = Meal.entries.filter { it == meal || (it !in logged && (it == Meal.Snack || it > meal || meal == Meal.Snack)) }
        val most = energyGoal * shares.getValue(meal) * 1.5
        val part = (shares.getValue(meal) / toCome.sumOf { shares.getValue(it) }).coerceAtMost(most / energyLeft)
        return MealRoom(energyLeft * part, proteinLeft?.let { it.coerceAtLeast(0.0) * part })
    }

    fun pick(options: List<MealIdea>, room: MealRoom, max: Int = 3): List<MealIdea> = options
        .filter { it.energyKcal in room.energyKcal * 0.5..room.energyKcal * 1.15 }
        .distinctBy { idea -> idea.items.map { it.food.code }.toSet() }
        .sortedBy { distance(it, room) }
        .take(max)

    /** How far off the energy is, plus how much of the protein is missing. More protein than needed is no problem. */
    private fun distance(idea: MealIdea, room: MealRoom): Double {
        val energy = abs(idea.energyKcal - room.energyKcal) / room.energyKcal
        val wanted = room.proteinG?.takeIf { it > 0 } ?: return energy
        // Unknown protein counts as half missing: not good, not the worst.
        return energy + ((wanted - (idea.proteinG ?: (wanted / 2))) / wanted).coerceAtLeast(0.0)
    }

    /** Null when the energy of one of the foods is unknown, because then nobody can say whether it fits. */
    fun idea(name: String, items: List<Ingredient>, eatenOn: LocalDate? = null): MealIdea? {
        fun total(nutrient: Nutrient): Double? = items.map { (it.food.per100g[nutrient] ?: return null) * it.grams / 100 }.sum()
        if (items.isEmpty()) return null
        return MealIdea(name, items, total(Nutrient.Energy) ?: return null, total(Nutrient.Protein), eatenOn)
    }

    private const val SMALLEST_KCAL = 80.0
}
