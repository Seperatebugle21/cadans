package app.cadans.android

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import app.cadans.android.ui.Route
import app.cadans.model.CoachPermission
import app.cadans.model.Meal
import app.cadans.model.Metric
import app.cadans.model.Nutrient
import app.cadans.text.T
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Uses the app like a person: tap, type, look at the result and at what was stored. */
class FlowsTest : AppTest() {
    private fun tap(text: String) = ui.onAllNodesWithText(text).onFirst().performClick()
    private fun tapIcon(label: String) = ui.onNodeWithContentDescription(label).performClick()
    private fun type(label: String, text: String) = ui.onNode(hasSetTextAction() and hasText(label, substring = true)).performTextReplacement(text)

    private fun Harness.onboard(birth: String, goals: List<String>) {
        val t = core.texts()
        tap(t[T.GetStarted])
        tap(t[T.DateLabel])
        ui.onNode(hasSetTextAction()).performTextInput(birth)
        tap(t[T.Done])
        tap(t[T.Continue])
        goals.forEach { ui.onNodeWithText(it).performScrollTo().performClick() }
    }

    @Test
    fun aNewUserGetsAPlanAndADashboard() {
        val app = Harness().show()
        val t = app.core.texts()
        app.onboard("05171994", listOf(t[T.Goal_BuildMuscle], t[T.Goal_SleepBetter]))
        shoot("onboarding-goals")
        tap(t[T.Continue])
        ui.onNodeWithText(t[T.Activity_Gym]).performScrollTo().performClick()
        tap(t[T.Continue])
        ui.onNodeWithText(t[T.Continue]).assertIsNotEnabled()
        tap(t[T.Experience_Intermediate])
        tap(t[T.Continue])
        tapIcon("${t[T.DaysPerWeek]} +1")
        tap(t[T.Continue])
        tap(t[T.FullGym])
        tap(t[T.Continue])
        type(t[T.Height], "178")
        type(t[T.Metric_Weight], "76.4")
        shoot("onboarding-body")
        tap(t[T.Continue])
        tap(t[T.Continue])
        ui.onNodeWithText(t[T.Permission_Training]).performClick()
        tap(t[T.Continue])
        ui.onNodeWithText(t[T.ReadyTitle]).assertIsDisplayed()
        shoot("onboarding-plan")
        tap(t[T.UsePlan])

        ui.onNodeWithText(t[T.StartWorkout]).assertIsDisplayed()
        val profile = assertNotNull(app.core.profiles.profile())
        assertEquals(4, profile.trainingDaysPerWeek)
        assertEquals(4, app.core.training.routines().size)
        assertEquals(76.4, app.core.profiles.latestWeight())
        assertNotNull(app.core.profiles.target().energyKcal)
        assertEquals(setOf(CoachPermission.Training), app.core.profiles.consents().granted)
    }

    @Test
    fun aMinorIsNeverAskedForWeightAndGetsNoCalorieTarget() {
        val app = Harness().show()
        val t = app.core.texts()
        app.onboard("03012011", listOf(t[T.Goal_BuildMuscle]))
        ui.onNodeWithText(t[T.Goal_LoseFat]).assertDoesNotExist()
        tap(t[T.Continue]); tap(t[T.Continue])
        tap(t[T.Experience_Beginner]); tap(t[T.Continue]); tap(t[T.Continue])
        tap(t[T.Continue])
        ui.onNodeWithText(t[T.BodyTitle]).assertDoesNotExist()
        ui.onNodeWithText(t[T.ImportTitle]).assertIsDisplayed()
        tap(t[T.Continue]); tap(t[T.Continue]); tap(t[T.UsePlan])
        assertNull(app.core.profiles.target().energyKcal)
    }

    @Test
    fun aChildIsStoppedAndNothingIsStored() {
        val app = Harness().show()
        app.onboard("03012016", emptyList())
        ui.onNodeWithText(app.core.texts()[T.TooYoungTitle]).assertIsDisplayed()
        assertNull(app.core.profiles.profile())
    }

    @Test
    fun aWorkoutFromStartToSummary() {
        val app = Harness().apply { fill() }.show()
        val t = app.core.texts()
        val before = app.core.training.history().size
        tap(t[T.StartWorkout])
        val first = app.core.training.activeWorkout()!!.exercises.first()
        ui.onNodeWithText(first.name).assertIsDisplayed()

        val weight = ui.onAllNodes(hasContentDescription("${t[T.WeightKg]}, ${t.with(T.SetLabel, 1)}") and hasSetTextAction()).onFirst()
        weight.performTextReplacement("82.5")
        ui.onAllNodes(hasContentDescription("${t[T.Reps]}, ${t.with(T.SetLabel, 1)}") and hasSetTextAction()).onFirst().performTextReplacement("8")
        ui.onAllNodes(hasContentDescription(t.with(T.MarkDone, 1))).onFirst().performClick()
        val stored = app.core.training.activeWorkout()!!.exercises.first().sets.first()
        assertEquals(82.5, stored.weightKg)
        assertEquals(8, stored.reps)
        assertTrue(stored.done)
        ui.onNodeWithText(t[T.SkipRest]).assertIsDisplayed()
        shoot("workout")
        tap(t[T.SkipRest])
        ui.onNodeWithText(t[T.SkipRest]).assertDoesNotExist()

        app.now.time += 45 * 60_000L
        tap(t[T.Done])
        shoot("workout-finish")
        ui.onNodeWithText(t[T.FinishWorkout]).performClick()
        ui.onNodeWithText(t[T.WorkoutDone]).assertIsDisplayed()
        ui.onNodeWithText(t[T.Records]).assertExists()
        shoot("workout-done")
        assertNull(app.core.training.activeWorkout())
        assertEquals(before + 1, app.core.training.history().size)
        assertEquals(1, app.core.training.history().first().workingSets)
    }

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
    fun theCheckInFeedsRecovery() {
        val app = Harness().apply { fill() }.show(Route.CheckIn("2026-12-09"))
        val t = app.core.texts()
        listOf(T.CheckInEnergy to 4, T.CheckInMood to 5, T.CheckInFreshness to 2).forEach { (question, value) -> tapIcon(t.with(T.AnswerOf, t[question], value)) }
        shoot("check-in")
        ui.onNodeWithText(t[T.Save]).performScrollTo().performClick()
        val saved = assertNotNull(app.core.health.checkIn(app.now.today()))
        assertEquals(listOf(4, 5, 2, null), listOf(saved.energy, saved.mood, saved.freshness, saved.calm))
    }

    @Test
    fun aTypingMistakeInAWeightIsRefused() {
        val app = Harness().apply { core.profiles.finishOnboarding(adult()) }.show(Route.MetricDetail(Metric.Weight.name))
        val t = app.core.texts()
        tapIcon(t[T.AddMeasurement])
        type(t[T.Metric_Weight], "764")
        ui.onNodeWithText(t[T.CheckNumber]).assertIsDisplayed()
        ui.onNodeWithText(t[T.Save]).assertIsNotEnabled()
        type(t[T.Metric_Weight], "77.1")
        ui.onNodeWithText(t[T.Save]).performClick()
        assertEquals(77.1, app.core.profiles.latestWeight())
    }

    @Test
    fun theLanguageChangesAtOnce() {
        val app = Harness("en").apply { core.profiles.finishOnboarding(adult()) }.show(Route.Settings)
        tap(app.core.texts()[T.LanguageLabel])
        tap("Français")
        ui.onNodeWithText("Réglages").assertIsDisplayed()
    }

    @Test
    fun theCoachChangesNothingWithoutApproval() {
        val app = Harness().apply { fill() }.show(Route.Coach)
        val t = app.core.texts()
        val insight = app.core.coach.insights().first { it.proposal != null }
        val before = app.core.training.routines()
        ui.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(t.change(insight.proposal!!)))
        assertEquals(before, app.core.training.routines())
        tap(t[T.Approve])
        assertTrue(app.core.training.routines() != before)
    }

    /** Every control must have a name for a screen reader. */
    @Test
    fun everyButtonHasAName() {
        val app = Harness().apply { fill() }
        app.show(Route.Today)
        val t = app.core.texts()
        for (tab in listOf(T.TabToday, T.TabTraining, T.TabFood, T.TabHealth)) {
            ui.onAllNodesWithText(t[tab]).onLast().performClick()
            ui.waitForIdle()
            val nameless = ui.onAllNodes(hasClickAction() and SemanticsMatcher("has no name") { node ->
                fun named(n: androidx.compose.ui.semantics.SemanticsNode): Boolean =
                    !n.config.getOrNull(SemanticsProperties.Text).isNullOrEmpty() || !n.config.getOrNull(SemanticsProperties.ContentDescription).isNullOrEmpty() || n.children.any(::named)
                !named(node)
            }).fetchSemanticsNodes()
            assertTrue(nameless.isEmpty(), "${t[tab]}: ${nameless.map { it.boundsInRoot }}")
        }
        check(ui.onAllNodes(isRoot()).fetchSemanticsNodes().isNotEmpty())
    }
}
