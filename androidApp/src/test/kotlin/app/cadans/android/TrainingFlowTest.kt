package app.cadans.android

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import app.cadans.android.ui.CadansTheme
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Route
import app.cadans.android.ui.training.CountDialog
import app.cadans.android.ui.training.See
import app.cadans.coach.Coach
import app.cadans.text.T
import app.cadans.training.BodyPoint
import app.cadans.training.BodySide
import app.cadans.training.CountedJoint
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Training and the coach, used like a person would: tap, type, look at the result and at what was stored. */
class TrainingFlowTest : AppTest() {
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
        assertNull(app.core.training.history().first().effort, "Nobody said how hard it was")
    }

    @Test
    fun theCameraCountsRepetitionsAndThePersonDecides() {
        val app = Harness()
        val t = app.core.texts()
        var used = 0
        var see: See = { _, _, _ -> }
        ui.setContent {
            CompositionLocalProvider(LocalTexts provides t) {
                CadansTheme("light") { CountDialog("Squat", CountedJoint.Knee, onDismiss = { }, onUse = { used = it }) { _, _, watch -> see = watch } }
            }
        }
        ui.onNodeWithText(t[T.CountStepIntoView]).assertIsDisplayed()
        ui.onNodeWithText(t.with(T.CountUse, 0)).assertIsNotEnabled()
        var ms = 0L
        fun knee(degrees: Double) {
            val a = degrees * PI / 180
            val other = BodyPoint(0.0, 0.0, 0.9)
            see(ms.also { ms += 50 }, null, BodySide(other, other, other, hip = BodyPoint(0.5, 0.2, 0.9), knee = BodyPoint(0.5, 0.5, 0.9), ankle = BodyPoint(0.5 + 0.3 * sin(a), 0.5 - 0.3 * cos(a), 0.9)))
        }
        ui.runOnUiThread { repeat(3) { knee(170.0) } }
        ui.onNodeWithText(t[T.CountHoldStill]).assertIsDisplayed()
        ui.runOnUiThread {
            repeat(30) { knee(170.0) }
            repeat(9) {
                for (i in 0..20) knee(170.0 - i * 4)
                for (i in 0..20) knee(90.0 + i * 4)
            }
        }
        ui.onNodeWithText(t[T.CountGoing]).assertIsDisplayed()
        ui.onNodeWithText("9").assertIsDisplayed()
        shoot("count")
        tapIcon("${t[T.Reps]} −1")
        tap(t.with(T.CountUse, 8))
        assertEquals(8, used)
    }

    @Test
    fun theCoachChangesNothingWithoutApproval() {
        val app = Harness().apply { fill() }.show(Route.Coach)
        val t = app.core.texts()
        val insight = app.core.coach.insights().first { it.proposal != null }
        val before = app.core.training.routines()
        reach(hasText(t.change(insight.proposal!!)))
        assertEquals(before, app.core.training.routines())
        tap(t[T.Approve])
        assertTrue(app.core.training.routines() != before)
    }
}
