package app.cadans.android

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import app.cadans.android.ui.Route
import app.cadans.model.Meal
import app.cadans.model.Nutrient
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
    fun aDeletedFoodCanBeUndone() {
        val app = Harness().apply { fill() }.show(Route.Food())
        val t = app.core.texts()
        val log = app.core.nutrition.logs(app.now.today()).first()
        ui.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(log.food.name))
        tap(log.food.name)
        ui.onNodeWithText(t[T.Delete]).performClick()
        assertTrue(app.core.nutrition.logs(app.now.today()).none { it.id == log.id })
        ui.onAllNodesWithText(t[T.Undo]).onLast().performClick()
        ui.waitForIdle()
        assertTrue(app.core.nutrition.logs(app.now.today()).any { it.id == log.id })
    }

    @Test
    fun aMealIsSavedUnderAName() {
        val app = Harness().apply { fill() }.show(Route.Food())
        val t = app.core.texts()
        ui.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(t[T.SaveAsMeal]))
        tap(t[T.SaveAsMeal])
        type(t[T.NameLabel], "Weekday breakfast")
        ui.onNodeWithText(t[T.Save]).performClick()
        assertEquals("Weekday breakfast", app.core.nutrition.savedMeals().single().name)
    }
}
