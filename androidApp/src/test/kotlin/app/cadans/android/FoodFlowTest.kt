package app.cadans.android

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.requestFocus
import app.cadans.android.ui.Route
import app.cadans.model.Food
import app.cadans.model.Meal
import app.cadans.model.Nutrient
import app.cadans.nutrition.MealIdeas
import app.cadans.store.Days
import app.cadans.text.T
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Finding, logging and removing food. */
class FoodFlowTest : AppTest() {
    @Test
    fun searchingAndLoggingAFood() {
        val app = Harness("nl").apply { core.profiles.finishOnboarding(adult()) }.show(Route.Food())
        val t = app.core.texts()
        ui.onNodeWithContentDescription("${t[T.AddFood]}: ${t.of(Meal.Breakfast)}").performClick()
        ui.onNode(hasSetTextAction()).performTextInput("havermout")
        ui.waitForIdle()
        shoot("food-search")
        ui.onAllNodes(hasText("havermout", substring = true, ignoreCase = true) and hasClickAction() and !hasSetTextAction()).onFirst().performClick()
        type(t[T.AmountGrams], "80")
        shoot("food-portion")
        ui.onAllNodesWithText(t[T.Add]).onLast().performClick()
        val log = app.core.nutrition.logs(app.now.today()).single()
        assertEquals(80.0, log.grams)
        assertEquals(Meal.Breakfast, log.meal)
        assertTrue(log.nutrients[Nutrient.Energy]!! in 250.0..340.0)
        ui.onNodeWithText(log.food.name).assertIsDisplayed()
    }

    @Test
    fun aTappedAmountIsReplacedByWhatIsTyped() {
        val app = Harness().apply { core.profiles.finishOnboarding(adult()) }.show(Route.Food())
        val t = app.core.texts()
        ui.onNodeWithContentDescription("${t[T.AddFood]}: ${t.of(Meal.Breakfast)}").performClick()
        ui.onNode(hasSetTextAction()).performTextInput("banana")
        ui.onNode(hasSetTextAction()).assertIsFocused()
        ui.waitForIdle()
        ui.onAllNodes(hasText("banana", substring = true, ignoreCase = true) and hasClickAction() and !hasSetTextAction()).onFirst().performClick()
        // With the focus still there the keyboard would come back once the amount is filled in, over the page with the meals.
        ui.onNode(hasSetTextAction() and hasText("banana")).assertIsNotFocused()
        val amount = ui.onNode(hasSetTextAction() and hasText(t[T.AmountGrams], substring = true))
        // Android 8 gives the first field of a window the focus by itself, so this comes before the tap.
        amount.requestFocus()
        ui.waitForIdle()
        amount.performClick()
        ui.waitForIdle()
        amount.performTextInput("120")
        ui.onAllNodesWithText(t[T.Add]).onLast().performClick()
        assertEquals(120.0, app.core.nutrition.logs(app.now.today()).single().grams)
    }

    @Test
    fun theOtherPartsStayWithinReachAfterLogging() {
        val app = Harness().apply { fill() }.show()
        val t = app.core.texts()
        tap(t[T.StartWorkout])
        ui.onAllNodes(hasContentDescription(t.with(T.MarkDone, 1))).onFirst().performClick()
        tap(t[T.Done])
        tap(t[T.FinishWorkout])
        ui.onNodeWithText(t[T.WorkoutDone]).assertIsDisplayed()
        ui.runOnUiThread { ui.activity.onBackPressedDispatcher.onBackPressed() }
        repeat(4) { round ->
            // Once through the card on the first screen and once through the bar.
            if (round % 2 == 0) {
                reach(hasText(t[T.TabFood]))
                ui.onNode(hasText(t[T.TabFood]) and hasClickAction()).performClick()
            } else tapIcon(t[T.TabFood])
            ui.onNodeWithContentDescription("${t[T.AddFood]}: ${t.of(Meal.Breakfast)}").performScrollTo().performClick()
            ui.onNode(hasSetTextAction()).performTextInput("banana")
            ui.waitForIdle()
            ui.onAllNodes(hasText("banana", substring = true, ignoreCase = true) and hasClickAction() and !hasSetTextAction()).onFirst().performClick()
            ui.onAllNodesWithText(t[T.Add]).onLast().performClick()
            tapIcon(t[T.TabToday])
            ui.onNodeWithContentDescription(t[T.TabToday]).assertIsSelected()
        }
    }

    @Test
    fun aSecondTapPutsTheCursorInTheNumber() {
        val app = Harness().apply { core.profiles.finishOnboarding(adult()) }.show(Route.Food())
        val t = app.core.texts()
        ui.onNodeWithContentDescription("${t[T.AddFood]}: ${t.of(Meal.Breakfast)}").performClick()
        tapIcon(t[T.ScanBarcode])
        val field = ui.onNode(hasSetTextAction() and hasText(t[T.TypeBarcode], substring = true))
        field.performTextInput("12")
        repeat(2) { ui.waitForIdle(); field.performClick() }
        ui.waitForIdle()
        field.performTextInput("3")
        ui.onNodeWithText("3").assertDoesNotExist()
    }

    @Test
    fun aWholeBarcodeCanBeTyped() {
        val app = Harness().apply { core.profiles.finishOnboarding(adult()) }.show(Route.Food())
        val t = app.core.texts()
        ui.onNodeWithContentDescription("${t[T.AddFood]}: ${t.of(Meal.Breakfast)}").performClick()
        tapIcon(t[T.ScanBarcode])
        ui.onNode(hasSetTextAction() and hasText(t[T.TypeBarcode], substring = true)).performTextInput("5400000000017")
        ui.onNodeWithText("5400000000017").assertIsDisplayed()
    }

    @Test
    fun aMealThatFitsTheDayIsLoggedWithOneTap() {
        val app = Harness().apply { fill() }.show(Route.AddFood("2026-12-09", Meal.Dinner.name))
        val t = app.core.texts()
        ui.onNodeWithText(t[T.MealIdeas]).assertIsDisplayed()
        val idea = app.core.mealIdeas(app.now.today(), Meal.Dinner).first { it.name == "Chicken with rice" }
        shoot("food-ideas")
        ui.onNodeWithText(t.about(idea)).performClick()
        assertEquals(listOf("Chicken with rice"), app.core.nutrition.logs(app.now.today()).filter { it.meal == Meal.Dinner }.map { it.food.name })
    }

    @Test
    fun aDeletedFoodCanBeUndone() {
        val app = Harness().apply { fill() }.show(Route.Food())
        val t = app.core.texts()
        val log = app.core.nutrition.logs(app.now.today()).first()
        reach(hasText(log.food.name))
        tap(log.food.name)
        ui.onNodeWithText(t[T.Delete]).performClick()
        // The first tap only asks.
        assertTrue(app.core.nutrition.logs(app.now.today()).any { it.id == log.id })
        ui.onNodeWithText(t[T.DeleteBody]).assertIsDisplayed()
        ui.onAllNodesWithText(t[T.Delete]).onLast().performClick()
        assertTrue(app.core.nutrition.logs(app.now.today()).none { it.id == log.id })
        ui.onAllNodesWithText(t[T.Undo]).onLast().performClick()
        ui.waitForIdle()
        assertTrue(app.core.nutrition.logs(app.now.today()).any { it.id == log.id })
    }

    @Test
    fun aPlannedMealGoesOnTheShoppingListAndIsTickedOffWhenEaten() {
        val app = Harness().apply { fill() }.show(Route.Food())
        val t = app.core.texts()
        val tomorrow = Days.shift(app.now.today(), 1)
        ui.onNodeWithContentDescription(t.relative(tomorrow)).performClick()
        ui.onNodeWithText(t[T.PlannedBody]).assertIsDisplayed()
        app.core.nutrition.copyDay(app.now.today(), tomorrow, null)
        ui.waitForIdle()
        val planned = app.core.nutrition.planned(tomorrow)
        shoot("food-planned")
        ui.onNodeWithContentDescription(t[T.ShoppingList]).performClick()
        val item = app.core.nutrition.shoppingList().first()
        ui.onNodeWithText(item.food.name).performClick()
        ui.waitForIdle()
        assertTrue(app.core.nutrition.shoppingList().first().bought)
        shoot("shopping")
        app.now.time += 86_400_000L
        ui.onNodeWithContentDescription(t[T.Back]).performClick()
        val label = "${t[T.MarkEaten]}: ${planned.first().food.name}"
        reach(hasContentDescription(label))
        ui.onNodeWithContentDescription(label).performClick()
        ui.waitForIdle()
        assertEquals(planned.first().id, app.core.nutrition.logs(tomorrow).single().id)
        shoot("food-planned-today")
    }

    @Test
    fun aMealIsSavedUnderAName() {
        val app = Harness().apply { fill() }.show(Route.Food())
        val t = app.core.texts()
        reach(hasText(t[T.SaveAsMeal]))
        tap(t[T.SaveAsMeal])
        type(t[T.NameLabel], "Weekday breakfast")
        ui.onNodeWithText(t[T.Save]).performClick()
        assertEquals("Weekday breakfast", app.core.nutrition.savedMeals().single().name)
    }
}
