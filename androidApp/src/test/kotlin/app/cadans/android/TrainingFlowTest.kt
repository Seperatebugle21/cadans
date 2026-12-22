package app.cadans.android

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import app.cadans.android.ui.Route
import app.cadans.text.T
import org.junit.Test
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
}
