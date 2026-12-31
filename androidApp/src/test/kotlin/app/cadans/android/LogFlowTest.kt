package app.cadans.android

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import app.cadans.android.ui.Route
import app.cadans.model.Exercise
import app.cadans.model.Muscle
import app.cadans.store.Days
import app.cadans.text.T
import app.cadans.text.about
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** "I trained": a training that somebody fills in afterwards, and the muscles of a day. */
class LogFlowTest : AppTest() {
    private fun Harness.pick(exercise: Exercise) {
        ui.onAllNodes(hasSetTextAction()).onLast().performTextReplacement(exercise.name)
        ui.waitUntil(5_000) { ui.onAllNodes(hasText(exercise.name)).fetchSemanticsNodes().size > 1 }
        ui.onAllNodes(hasText(exercise.name)).onLast().performClick()
        ui.waitForIdle()
        checkNotNull(core.training.exercise(exercise.id))
    }

    @Test
    fun aScheduleOfWhichSomebodyDidNotDoEverything() {
        val app = Harness("nl").apply { fill() }.show(Route.Today)
        val t = app.core.texts()
        val routine = app.core.logs.routines(app.now.today()).first()
        val before = app.core.training.history().size
        reach(hasText(t[T.LogOpen]))
        tap(t[T.LogOpen])
        see(routine.name)
        shoot("log-choose")
        tap(routine.name)
        ui.waitForIdle()
        shoot("log-schedule")
        val left = routine.exercises[1]
        ui.onNode(isToggleable() and hasContentDescription(left.name)).performClick()
        // The numbers of the last time stand there, and a tap opens them.
        val first = app.core.logs.of(routine, app.now.today()).lines.first()
        ui.onAllNodes(hasText(t.about(first))).onFirst().assertExists()
        tap(first.name)
        ui.waitForIdle()
        shoot("log-numbers")
        tapIcon("${t[T.Sets]} −1")
        reach(hasText(t[T.LogTrained]))
        shoot("log-muscles")
        tap(t[T.Save])
        see(t[T.WorkoutDone])
        val workout = app.core.training.history().first()
        assertEquals(before + 1, app.core.training.history().size)
        assertTrue(workout.byHand)
        assertEquals(routine.id, workout.routineId)
        assertEquals(routine.exercises.map { it.exerciseId } - left.exerciseId, workout.exercises.map { it.exerciseId })
        assertEquals(first.sets.size - 1, workout.exercises.first().sets.size)
        shoot("log-done")
        reach(hasText(t[T.LogTrained]))
        shoot("log-done-muscles")
        assertTrue(app.core.training.planToday().routine?.id != routine.id || app.core.training.planToday().plan(), "A schedule that is filled in counts for the plan")
    }

    private fun app.cadans.app.PlanToday.plan() = state == app.cadans.app.PlanState.Done

    @Test
    fun somethingNewCanStayBetweenTheSchedules() {
        val app = Harness().apply { fill() }.show(Route.Training)
        val t = app.core.texts()
        val burpees = app.core.training.exercise("burpees")!!
        tap(t[T.LogOpen])
        tap(t[T.LogNew])
        app.pick(burpees)
        // Without a number there is nothing to keep.
        type(t[T.RepsLong], "")
        ui.waitForIdle()
        ui.onNodeWithText(t[T.Save]).assertIsNotEnabled()
        see(t[T.LogFill])
        shoot("log-new")
        type(t[T.RepsLong], "12")
        type(t[T.NameLabel], "Hotel room")
        ui.waitForIdle()
        ui.onNodeWithText(t[T.Save]).assertIsEnabled()
        tap(t[T.Save])
        see(t[T.LogKeep])
        shoot("log-keep")
        assertTrue(app.core.training.ownRoutines().none { it.name == "Hotel room" })
        tap(t[T.LogKeep_Yes])
        see(t[T.WorkoutDone])
        val routine = assertNotNull(app.core.training.ownRoutines().firstOrNull { it.name == "Hotel room" })
        assertEquals(listOf("burpees"), routine.exercises.map { it.exerciseId })
        assertEquals(routine.id, app.core.training.history().first { it.name == "Hotel room" }.routineId)
    }

    @Test
    fun somethingForOnlyOneTimeStaysOut() {
        val app = Harness().apply { fill() }.show(Route.Training)
        val t = app.core.texts()
        val routines = app.core.training.ownRoutines().size
        tap(t[T.LogOpen])
        tap(t[T.LogNew])
        app.pick(app.core.training.exercise("burpees")!!)
        type(t[T.RepsLong], "12")
        ui.waitForIdle()
        tap(t[T.Save])
        tap(t[T.LogKeep_No])
        see(t[T.WorkoutDone])
        assertEquals(routines, app.core.training.ownRoutines().size)
    }

    @Test
    fun onlyANameWithMusclesThatSomebodyTaps() {
        val app = Harness("nl").apply { fill() }
        val t = app.core.texts()
        val day = Days.shift(app.now.today(), -1)
        app.core.training.history().filter { app.now.dayOf(it.startedAtMs) == day }.forEach { app.core.training.discard(it.id) }
        app.show(Route.Day(day.toString()))
        reach(hasText(t[T.LogOpen]))
        tap(t[T.LogOpen])
        tap(t[T.LogName])
        ui.onNodeWithText(t[T.Save]).assertIsNotEnabled()
        tap(t[T.Log_Push])
        ui.waitForIdle()
        shoot("log-name")
        reach(hasContentDescription(t[T.LogPoint]))
        shoot("log-point")
        // What a finger does on the map, a screen reader does by name.
        val map = ui.onNodeWithContentDescription(t[T.LogPoint]).fetchSemanticsNode()
        val calves = map.config[SemanticsActions.CustomActions].first { it.label == t.of(Muscle.Calves) }
        ui.runOnUiThread { calves.action() }
        ui.waitForIdle()
        assertTrue(t.of(Muscle.Calves) in ui.onNodeWithContentDescription(t[T.LogPoint]).fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription).orEmpty())
        tap(t[T.Save])
        see(t[T.WorkoutDone])
        val workout = app.core.training.history().first { it.byHand }
        assertEquals(t[T.Log_Push], workout.name)
        assertEquals(setOf(Muscle.Chest, Muscle.Shoulders, Muscle.Triceps, Muscle.Calves), workout.muscles.toSet())
        assertEquals(day, app.now.dayOf(workout.startedAtMs))
        ui.onNodeWithText(t.sets(0)).assertDoesNotExist()
        ui.onNodeWithText(t[T.RepeatWorkout]).assertDoesNotExist()
        shoot("log-name-done")
        // The day shows it, with its muscles.
        tapIcon(t[T.Back])
        reach(hasText(t[T.Map_Day]))
        shoot("day-muscles")
        ui.onNode(hasText(workout.name)).assertExists()
    }

    @Test
    fun whatWasFilledInCanBeChanged() {
        val app = Harness().apply { fill() }
        val t = app.core.texts()
        val routine = app.core.training.routines().first()
        val workout = app.core.logs.save(app.core.logs.of(routine, app.now.today()))!!.workout
        app.show(Route.WorkoutDetail(workout.id))
        tapIcon(t[T.LogEdit])
        ui.onNode(isToggleable() and hasContentDescription(routine.exercises[0].name)).performClick()
        type(t[T.NameLabel], "Quick one")
        ui.waitForIdle()
        tap(t[T.Save])
        ui.waitForIdle()
        val changed = app.core.training.workout(workout.id)!!
        assertEquals("Quick one", changed.name)
        assertEquals(routine.exercises.size - 1, changed.exercises.size)
        ui.onAllNodes(hasText("Quick one")).onFirst().assertIsDisplayed()
        // A training that ran in the app says what really happened, so there is nothing to change.
        val real = app.core.training.history().first { !it.byHand }
        assertNull(app.core.training.workout(real.id)?.takeIf { it.byHand })
    }

    @Test
    fun theWeeksBeforeAreOneTapAway() {
        val app = Harness("nl").apply { fill() }.show(Route.Training)
        val t = app.core.texts()
        see(t[T.ThisWeek])
        val today = app.now.today()
        tapIcon(t[T.WeekBefore])
        ui.waitForIdle()
        val monday = Days.shift(Days.startOfWeek(today), -7)
        ui.onNodeWithText("${t.date(monday)} – ${t.date(Days.shift(monday, 6))}").assertIsDisplayed()
        val day = app.core.training.weekOf(monday).first { it.trained }
        ui.onNodeWithContentDescription(t.spoken(day)).performClick()
        ui.waitForIdle()
        see(t.title(day.day))
        reach(hasText(t[T.Map_Day]))
        ui.onAllNodes(hasText(t[T.Map_Tap])).onFirst().assertExists()
        shoot("day-before")
        reach(hasText(t[T.Map_All]))
        tap(t[T.Map_All])
        see(t[T.Map_Recovery])
    }
}
