package app.cadans.android

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import app.cadans.android.ui.Route
import app.cadans.store.Days
import app.cadans.text.T
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Something that was done without a training, and the card about the week that goes away. */
class ExtraFlowTest : AppTest() {
    @Test
    fun fiftyBurpeesInBetween() {
        val app = Harness().apply { fill() }.show(Route.Training)
        val t = app.core.texts()
        val extras = app.core.training.extras
        val burpees = app.core.training.exercise("burpees")!!
        tap(t[T.LogOpen])
        tap(t[T.LogOne])
        ui.onNodeWithText(t[T.Save]).assertIsNotEnabled()
        tap(burpees.name)
        ui.onAllNodes(hasSetTextAction()).onLast().performTextReplacement("50")
        ui.waitForIdle()
        shoot("extra-new")
        tap(t[T.Save])
        assertEquals(listOf(Triple("burpees", 50, app.now.today())), extras.all().map { Triple(it.exerciseId, it.amount, it.day) })
        // It stands in the history. There a tap changes it.
        reach(hasText("50 × ${burpees.name}"))
        shoot("training-extra")
        tap("50 × ${burpees.name}")
        ui.onNodeWithText(t[T.ExtraWhat]).assertDoesNotExist()
        ui.onAllNodes(hasSetTextAction()).onLast().performTextReplacement("60")
        ui.waitForIdle()
        shoot("extra-change")
        tap(t[T.Save])
        assertEquals(60, extras.all().single().amount)
        reach(hasText("60 × ${burpees.name}"))
        tap("60 × ${burpees.name}")
        tap(t[T.Delete])
        ui.onNodeWithText(t[T.DiscardWorkoutBody]).assertIsDisplayed()
        assertEquals(1, extras.all().size, "Only after the question")
        ui.onAllNodes(hasText(t[T.Delete])).onLast().performClick()
        ui.waitForIdle()
        assertEquals(emptyList(), extras.all())
        ui.onNodeWithText("60 × ${burpees.name}").assertDoesNotExist()
    }

    @Test
    fun anotherExerciseWithAWeightOnAnEarlierDay() {
        val app = Harness().apply { fill() }
        val t = app.core.texts()
        val yesterday = Days.shift(app.now.today(), -1)
        val swing = app.core.training.exercise("kettlebell-deadlift")!!
        app.show(Route.Day(yesterday.toString()))
        reach(hasText(t[T.LogOpen]))
        tap(t[T.LogOpen])
        tap(t[T.LogOne])
        tap(t[T.ExtraOther])
        ui.onAllNodes(hasSetTextAction()).onLast().performTextReplacement(swing.name)
        ui.waitUntil(5_000) { ui.onAllNodes(hasText(swing.name)).fetchSemanticsNodes().size > 1 }
        ui.onAllNodes(hasText(swing.name)).onLast().performClick()
        ui.waitForIdle()
        val fields = ui.onAllNodes(hasSetTextAction())
        fields.onFirst().performTextReplacement("20")
        fields.onLast().performTextReplacement("16")
        ui.waitForIdle()
        shoot("extra-other")
        tap(t[T.Save])
        assertEquals(listOf(Triple(20, 16.0, yesterday)), app.core.training.extras.all().map { Triple(it.amount, it.kg, it.day) })
        reach(hasText("20 × ${swing.name} · 16 kg"))
        shoot("day-extra")
    }

    @Test
    fun aHoldInSecondsFromThePageOfTheExercise() {
        val app = Harness().apply { fill() }.show(Route.ExerciseDetail("plank"))
        val t = app.core.texts()
        reach(hasText(t[T.ExtraAdd]))
        shoot("exercise-extra")
        tap(t[T.ExtraAdd])
        val fields = ui.onAllNodes(hasSetTextAction())
        fields.onFirst().performTextReplacement("2")
        fields.onLast().performTextReplacement("30")
        ui.waitForIdle()
        tap(t[T.Save])
        assertEquals(listOf(150 to true), app.core.training.extras.all().map { it.amount to it.timed })
    }

    @Test
    fun todayTellsWhatWasDone() {
        val app = Harness().apply { fill() }
        val t = app.core.texts()
        app.core.training.extras.add(app.core.training.exercise("burpees")!!, 50, false, null, app.now.today())
        app.show(Route.Today)
        reach(hasText(t.with(T.ExtraToday, "50 × Burpees")))
        ui.onNodeWithText(t[T.LogOpen]).assertExists()
        shoot("today-extra")
    }

    @Test
    fun aChallengeForTheSameExerciseIsOneTapAway() {
        val app = Harness(social = true).apply { fill() }
        val t = app.core.texts()
        val challenge = app.core.challengeWith("pushups")!!
        app.show(Route.ExerciseDetail("pushups"))
        reach(hasText(t[T.ExtraAdd]))
        tap(t[T.ExtraAdd])
        ui.onNodeWithText(t[T.ExtraChallenge]).assertExists()
        shoot("extra-challenge")
        tap(t[T.ExtraChallenge])
        ui.onNodeWithText(t[T.ExtraChallenge]).assertDoesNotExist()
        assertTrue(ui.onAllNodes(hasText(t.title(challenge))).fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    fun theCardAboutTheWeekLeavesAfterTwoTimes() {
        // The Sunday of that week.
        val app = Harness(now = TestNow().apply { time += 4 * 86_400_000L }).apply { fill() }.show(Route.Today)
        val t = app.core.texts()
        val card = app.core.reports.card
        ui.onNodeWithText(t[T.WeekTitle]).assertIsDisplayed()
        card.wentOut()
        card.cameIn()
        ui.waitForIdle()
        ui.onNodeWithText(t[T.WeekTitle]).assertIsDisplayed()
        card.wentOut()
        ui.waitUntil(5_000) { ui.onAllNodes(hasText(t[T.WeekTitle])).fetchSemanticsNodes().isEmpty() }
        shoot("today-week-gone")
    }
}
