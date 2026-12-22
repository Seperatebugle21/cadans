package app.cadans.android

import android.provider.Settings
import androidx.compose.foundation.layout.size
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import app.cadans.android.ui.Route
import app.cadans.model.CoachPermission
import app.cadans.text.T
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** A new user, by age, and what is stored at the end. */
class OnboardingTest : AppTest() {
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
    fun theLanguageChangesAtOnce() {
        val app = Harness("en").apply { core.profiles.finishOnboarding(adult()) }.show(Route.Settings)
        tap(app.core.texts()[T.LanguageLabel])
        tap("Français")
        ui.onNodeWithText("Réglages").assertIsDisplayed()
    }
}
