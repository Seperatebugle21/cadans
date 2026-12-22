package app.cadans

import app.cadans.model.ActivityLevel
import app.cadans.model.EnergyAim
import app.cadans.model.EnergySex
import app.cadans.model.Food
import app.cadans.model.FoodLog
import app.cadans.model.FoodSource
import app.cadans.model.Goal
import app.cadans.model.GoalType
import app.cadans.model.Ingredient
import app.cadans.model.Meal
import app.cadans.model.Nutrient
import app.cadans.model.Nutrients
import app.cadans.model.Profile
import app.cadans.model.Recipe
import app.cadans.nutrition.NutritionMath
import app.cadans.nutrition.TargetNote
import app.cadans.nutrition.Targets
import app.cadans.store.Days
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NutritionTest {
    private val today = Days.of(2026, 12, 22)

    private fun person(age: Int, goal: GoalType, height: Double = 180.0, sex: EnergySex = EnergySex.Male, pregnant: Boolean = false) =
        Profile(Days.of(2026 - age, 1, 1), heightCm = height, goals = listOf(Goal(goal)), energySex = sex, pregnantOrNursing = pregnant)

    private fun food(name: String, vararg values: Pair<Nutrient, Double>) = Food(name, name, source = FoodSource.Custom, per100g = Nutrients(mapOf(*values)))

    private fun log(food: Food, grams: Double) = FoodLog("l", today, Meal.Lunch, food, grams, 0)

    @Test
    fun restingEnergyFollowsMifflinStJeor() {
        assertEquals(1780.0, Targets.restingEnergy(80.0, 180.0, 30, EnergySex.Male))
        assertEquals(1614.0, Targets.restingEnergy(80.0, 180.0, 30, EnergySex.Female))
    }

    @Test
    fun minorsNeverGetAnEnergyTarget() {
        for (age in 13..17) for (goal in GoalType.entries) {
            val proposal = Targets.propose(person(age, goal), 90.0, today)
            assertNull(proposal.target.energyKcal)
            assertNull(proposal.maintenanceKcal)
            assertEquals(EnergyAim.Maintain, proposal.target.aim)
            assertTrue(TargetNote.MinorNoEnergyTarget in proposal.notes)
        }
        assertEquals(Targets.ManualProblem.NotForMinors, Targets.check(2500, person(16, GoalType.GetStronger), 70.0, today))
    }

    @Test
    fun noTargetIsEverBelowRestingEnergyOrTheDeficitCap() {
        for (weight in 50..160 step 5) for (height in 150..200 step 10) for (age in listOf(18, 40, 75)) for (sex in EnergySex.entries) {
            val p = person(age, GoalType.LoseFat, height.toDouble(), sex)
            val proposal = Targets.propose(p, weight.toDouble(), today)
            val target = assertNotNull(proposal.target.energyKcal)
            assertTrue(target >= proposal.restingKcal!! - 5, "$weight kg, $height cm, $age: $target under ${proposal.restingKcal}")
            assertTrue(target >= proposal.maintenanceKcal!! * 0.85 - 6)
        }
    }

    @Test
    fun noDeficitWhenUnderweightOrPregnant() {
        val thin = Targets.propose(person(25, GoalType.LoseFat), 55.0, today)
        assertEquals(EnergyAim.Maintain, thin.target.aim)
        assertTrue(TargetNote.UnderweightNoDeficit in thin.notes)
        val pregnant = Targets.propose(person(30, GoalType.LoseFat, 168.0, EnergySex.Female, pregnant = true), 75.0, today)
        assertEquals(EnergyAim.Maintain, pregnant.target.aim)
        assertTrue(TargetNote.PregnancyNoDeficit in pregnant.notes)
    }

    @Test
    fun missingMeasurementsGiveNoNumbers() {
        assertNull(Targets.propose(person(30, GoalType.LoseFat), null, today).target.energyKcal)
    }

    @Test
    fun macrosAddUpToTheEnergyTarget() {
        val target = Targets.propose(person(30, GoalType.BuildMuscle), 80.0, today).target
        val sum = target.proteinG!! * 4 + target.carbsG!! * 4 + target.fatG!! * 9
        assertEquals(target.energyKcal!!.toDouble(), sum.toDouble(), 15.0)
    }

    @Test
    fun manualTargetsKeepTheSameFloor() {
        val adult = person(30, GoalType.LoseFat)
        assertEquals(Targets.ManualProblem.BelowResting, Targets.check(1500, adult, 80.0, today))
        assertEquals(Targets.ManualProblem.MissingMeasurements, Targets.check(1000, adult, null, today))
        assertNull(Targets.check(2400, adult, 80.0, today))
    }

    @Test
    fun someLimitsStayClosedWhateverSomebodyChooses() {
        val adult = person(30, GoalType.LoseFat)
        assertTrue(Targets.check(1300, adult, 80.0, today)!!.mayInsist)
        val firm = mapOf(
            Targets.check(1190, adult, 80.0, today) to Targets.ManualProblem.FarTooLow,
            Targets.check(1300, adult, 55.0, today) to Targets.ManualProblem.Underweight,
            Targets.check(1300, person(30, GoalType.LoseFat, 168.0, EnergySex.Female, pregnant = true), 75.0, today) to Targets.ManualProblem.Pregnant,
            Targets.check(1300, person(17, GoalType.LoseFat), 80.0, today) to Targets.ManualProblem.NotForMinors,
            Targets.check(1300, adult, null, today) to Targets.ManualProblem.MissingMeasurements,
            Targets.check(26_500, adult, 80.0, today) to Targets.ManualProblem.TooHigh,
        )
        firm.forEach { (found, expected) ->
            assertEquals(expected, found)
            assertTrue(!found!!.mayInsist)
        }
        // Somebody small and older can rest on less than 1,200, and then resting energy is the lowest number.
        val small = person(80, GoalType.LoseFat, 150.0, EnergySex.Female)
        val resting = Targets.restingEnergy(48.0, 150.0, 80, EnergySex.Female)
        assertTrue(resting < Targets.FLOOR)
        assertEquals(Targets.ManualProblem.FarTooLow, Targets.check(resting.toInt() - 10, small, 48.0, today))
    }

    @Test
    fun theLowestAdvisedNumberPassesAndTenLessDoesNot() {
        for (weight in 60..140 step 20) for (level in ActivityLevel.entries) {
            val p = person(35, GoalType.LoseFat).copy(activityLevel = level)
            val lowest = assertNotNull(Targets.lowestAdvised(p, weight.toDouble(), today))
            assertNull(Targets.check(lowest, p, weight.toDouble(), today))
            assertNotNull(Targets.check(lowest - 10, p, weight.toDouble(), today))
        }
        assertNull(Targets.lowestAdvised(person(16, GoalType.LoseFat), 80.0, today))
    }

    @Test
    fun unknownNutrientsAreNotCountedAsZero() {
        val known = food("a", Nutrient.Energy to 100.0, Nutrient.Iron to 2.0)
        val unknown = food("b", Nutrient.Energy to 50.0)
        val day = NutritionMath.summarize(listOf(log(known, 200.0), log(unknown, 100.0)))
        assertEquals(250.0, day[Nutrient.Energy])
        val iron = day.totals.getValue(Nutrient.Iron)
        assertEquals(4.0, iron.amount)
        assertEquals(1 to 2, iron.knownFor to iron.items)
        assertTrue(!iron.complete)
        assertNull(day.totals[Nutrient.Zinc])
    }

    @Test
    fun recipesUseCookedWeightAndOnlySharedNutrients() {
        val rice = food("rice", Nutrient.Energy to 360.0, Nutrient.Fiber to 1.0)
        val oil = food("oil", Nutrient.Energy to 900.0)
        val recipe = Recipe("r", "Rice", listOf(Ingredient(rice, 200.0), Ingredient(oil, 20.0)), servings = 2.0, cookedGrams = 600.0)
        val food = NutritionMath.asFood(recipe)
        assertEquals(150.0, food.per100g[Nutrient.Energy]!!, 0.001)
        assertEquals(300.0, food.servingGrams)
        assertNull(food.per100g[Nutrient.Fiber])
    }
}
