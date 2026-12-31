package app.cadans.android

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import app.cadans.android.ui.Route
import app.cadans.social.Move
import app.cadans.store.Days
import app.cadans.text.T
import app.cadans.training.Aim
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Records in kilos that somebody writes down, and a programme towards one goal. */
class ProgrammeTest : AppTest() {
    @Test
    fun aWeightCanBeWrittenDownAsARecord() {
        val app = Harness().apply { fill() }.show(Route.Progress)
        val t = app.core.texts()
        val bench = app.core.training.exercise("barbell-bench-press-medium-grip")!!
        tap(t[T.Records])
        tap(t[T.LiftAdd])
        ui.onAllNodes(hasSetTextAction()).onLast().performTextReplacement(bench.name)
        ui.waitUntil(5_000) { ui.onAllNodes(hasText(bench.name)).fetchSemanticsNodes().size > 1 }
        ui.onAllNodes(hasText(bench.name)).onLast().performClick()
        ui.waitForIdle()
        ui.onNodeWithText(t[T.Save]).assertIsNotEnabled()
        ui.onAllNodes(hasSetTextAction()).onFirst().performTextReplacement("102,5")
        ui.waitForIdle()
        shoot("lift-new")
        tap(t[T.Save])
        see(t[T.BestNew])
        shoot("progress-party")
        val card = hasContentDescription("${bench.name}, ${t.kg(102.5)}, ${t.date(app.now.today())}")
        reach(card)
        shoot("progress-records")
        ui.onNode(card).performClick()
        reach(hasText(t[T.RecordAll]))
        assertEquals(102.5, app.core.training.lift(bench.id)?.best?.kg)
        app.core.training.addLift(bench, 95.0, 1, Days.shift(app.now.today(), -40))
        app.core.training.addLift(bench, 87.5, 5, Days.shift(app.now.today(), -80))
        ui.waitForIdle()
        ui.mainClock.advanceTimeBy(2_000) // the line draws itself
        shoot("lift")
        val delete = "${t[T.Delete]}: ${t.lift(95.0, 1)}"
        reach(hasContentDescription(delete))
        tapIcon(delete)
        tap(t[T.Delete])
        assertTrue(app.core.training.lift(bench.id)!!.marks.none { it.kg == 95.0 })
    }

    @Test
    fun aProgrammeIsMadeAndItsFirstTrainingStarts() {
        val app = Harness().apply { fill() }.show(Route.Training)
        val t = app.core.texts()
        val goals = app.core.training.goals
        app.core.training.addAttempt(Move.PushUps, 22, byCamera = true)
        reach(hasText(t[T.AimBody]))
        shoot("goal-card")
        tap(t[T.AimBody])
        // It knows the record already.
        reach(hasText(t[T.AimAbleKnown]))
        reach(hasText("50"))
        ui.onAllNodes(hasText("50")).onFirst().performClick()
        ui.waitForIdle()
        shoot("goal-new")
        reach(hasText(t[T.AimStart]))
        shoot("goal-new-end")
        assertNull(goals.programme())
        tap(t[T.AimStart])
        val programme = assertNotNull(goals.programme())
        assertEquals(Aim.PushUps, programme.aim)
        assertEquals(50.0, programme.target)
        ui.onNodeWithText(t.week(goals.progress()!!)).assertIsDisplayed()
        shoot("goal")
        reach(hasText(t[T.StartWorkout]))
        tap(t[T.StartWorkout])
        val workout = assertNotNull(app.core.training.activeWorkout())
        assertEquals(programme.id, workout.routineId)
        assertEquals("pushups", workout.exercises.first().exerciseId)
        assertEquals(12, workout.exercises.first().sets.first().reps)
    }

    @Test
    fun aGoalThatIsTooFarOrAlreadyReachedSaysSo() {
        val app = Harness().apply { fill() }.show(Route.Programme)
        val t = app.core.texts()
        tap(t.of(Aim.PullUps))
        ui.onAllNodes(hasSetTextAction()).onFirst().performTextReplacement("0")
        ui.waitForIdle()
        reach(hasText(t[T.AimDays]))
        ui.onAllNodes(hasSetTextAction()).onLast().performTextReplacement("30")
        ui.waitForIdle()
        reach(hasText(t[T.AimDays]))
        val reach = app.core.training.goals.propose(Aim.PullUps, null, 0.0, 30.0, setOf(1, 3)).reach!!
        val take = t.with(T.AimTakeReach, t.amount(Aim.PullUps, reach))
        ui.onNodeWithText(take).assertIsDisplayed()
        shoot("goal-far")
        tap(take)
        reach(hasText(t[T.AimStart]))
        tap(t[T.AimStart])
        val programme = app.core.training.goals.programme()!!
        assertEquals(reach, programme.target)
        // Who does it along the way is there.
        app.core.training.addAttempt(Move.PullUps, reach.toInt(), byCamera = false)
        ui.waitForIdle()
        ui.onNodeWithText(t[T.AimReached]).assertIsDisplayed()
        shoot("goal-reached")
        reach(hasText(t[T.AimStop]))
        tap(t[T.AimStop])
        ui.onAllNodes(hasText(t[T.AimStop])).onLast().performClick()
        ui.waitForIdle()
        assertNull(app.core.training.goals.programme())
    }
}
