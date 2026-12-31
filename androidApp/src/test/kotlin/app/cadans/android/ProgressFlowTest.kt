package app.cadans.android

import android.content.Context
import android.widget.FrameLayout
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.compose
import androidx.glance.appwidget.provideContent
import app.cadans.android.ui.Route
import app.cadans.android.ui.training.MuscleView
import app.cadans.android.widget.TodayWidget
import app.cadans.app.Span
import app.cadans.model.CoachPermission
import app.cadans.model.Spot
import app.cadans.store.Days
import app.cadans.text.T
import app.cadans.text.about
import app.cadans.text.cm
import app.cadans.text.score
import kotlinx.coroutines.runBlocking
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The page about progress, the page about muscles, the party for a record and the widget about today. */
class ProgressFlowTest : AppTest() {
    @Test
    fun theCoachTheMonthAndEveryExerciseOnOnePage() {
        val app = Harness("nl").apply { fill() }.show(Route.Training)
        val t = app.core.texts()
        reach(hasText(t[T.Progress]))
        shoot("training-progress")
        tap(t[T.Progress])
        val note = app.core.progress.notes().first()
        see(note.title)
        reach(hasText(t[T.MonthAgainst]))
        shoot("progress-month")
        reach(hasText(t[T.Trends]))
        shoot("progress-trends")
        val trend = app.core.progress.trends().first()
        reach(hasText(trend.name))
        tap(trend.name)
        see(t[T.HowTo])
        reach(hasText(t[T.RecordAll]))
        shoot("record-lift")
    }

    @Test
    fun aRecordCanStandOnTop() {
        val app = Harness("nl").apply { fill() }
        val t = app.core.texts()
        val card = app.core.progress.records().filter { it.day != null }[3]
        app.show(Route.Progress)
        tap(t[T.Records])
        reach(hasContentDescription("${t[T.RecordPin]}: ${card.name}"))
        tapIcon("${t[T.RecordPin]}: ${card.name}")
        ui.waitForIdle()
        assertEquals(card.exerciseId, app.core.progress.records().first().exerciseId)
        val tile = hasContentDescription(listOf(card.name, t.score(card)!!, t.about(card), t[T.RecordPinned]).joinToString())
        reach(tile)
        shoot("progress-pinned")
        ui.onNode(tile).performClick()
        tapIcon(t[T.RecordUnpin])
        ui.waitForIdle()
        assertTrue(app.core.progress.records().none { it.pinned })
    }

    @Test
    fun aChartForEveryExerciseAndEveryPeriod() {
        val app = Harness("nl").apply { fill() }.show(Route.Progress)
        val t = app.core.texts()
        tap(t[T.Charts])
        ui.waitForIdle()
        shoot("progress-charts")
        val shown = app.core.progress.charted()
        val chart = app.core.progress.chart(shown.first().exerciseId, Span.Quarter, null)
        ui.onNode(hasContentDescription("${chart.name}, ${t.of(chart.measure)}", substring = true)).assertExists()
        tap(t.of(Span.Month))
        tap(t.of(chart.choices.last()))
        ui.waitForIdle()
        ui.onNode(hasContentDescription("${chart.name}, ${t.of(chart.choices.last())}", substring = true)).assertExists()
        tap(shown[1].name)
        ui.waitForIdle()
        ui.onNode(hasContentDescription(shown[1].name + ", ", substring = true)).assertExists()
        shoot("progress-charts-other")
    }

    @Test
    fun withoutPermissionTheCoachSaysNothing() {
        val app = Harness().apply { fill() }
        val t = app.core.texts()
        app.core.profiles.setPermission(CoachPermission.Training, false)
        app.show(Route.Progress)
        see(t[T.Progress_Off])
        reach(hasText(t[T.MonthAgainst]))
        ui.onNodeWithText(t[T.MonthAgainst]).assertExists()
    }

    @Test
    fun measurementsOfTheBody() {
        val app = Harness("nl").apply { fill() }.show(Route.Progress)
        val t = app.core.texts()
        reach(hasText(t[T.Girths]))
        tap(t[T.Girths])
        see(t[T.GirthHow])
        tap(t[T.GirthAdd])
        ui.onNodeWithText(t[T.Save]).assertIsNotEnabled()
        type(t.of(Spot.Waist), "84,5")
        ui.waitForIdle()
        shoot("girth-add")
        tap(t[T.Save])
        ui.waitForIdle()
        assertEquals(84.5, app.core.progress.girths().first { it.spot == Spot.Waist }.latest?.cm)
        app.core.progress.measure(Spot.Waist, 88.0, Days.shift(app.now.today(), -60))
        app.core.progress.measure(Spot.Waist, 86.0, Days.shift(app.now.today(), -30))
        ui.waitForIdle()
        ui.mainClock.advanceTimeBy(2_000) // the line draws itself
        shoot("girth")
        val delete = "${t[T.Delete]}: ${t.of(Spot.Waist)}: ${t.cm(88.0)}"
        reach(hasContentDescription(delete))
        tapIcon(delete)
        tap(t[T.Delete])
        assertEquals(listOf(86.0, 84.5), app.core.progress.girths().first { it.spot == Spot.Waist }.marks.map { it.cm })
    }

    @Test
    fun whatTheMusclesDidAndWhatTheyCanDoToday() {
        val app = Harness("nl").apply { fill() }.show(Route.Training)
        val t = app.core.texts()
        tapIcon(t[T.MuscleMap])
        see(t[T.Map_Recovery])
        tap(t[T.Map_Done])
        ui.waitForIdle()
        val most = app.core.muscles.work(app.core.muscles.since(1), app.now.today()).first()
        val row = "${t.of(most.level)} · ${t.about(most)}"
        reach(hasText(row))
        tap(row)
        shoot("muscles-done")
        // Everything about the one that was touched.
        assertTrue(ui.onAllNodes(hasText(most.parts.first().name, substring = true)).fetchSemanticsNodes().isNotEmpty() || ui.onAllNodes(hasText(t.of(most.muscle) + ": ", substring = true)).fetchSemanticsNodes().isNotEmpty())
        reach(hasText(t[T.Map_Weeks]))
        tap(t[T.Map_Weeks])
        ui.waitForIdle()
        ui.onNodeWithText(t[T.MuscleVolumeTitle]).assertDoesNotExist()
    }

    @Test
    fun theTrainingThatFitsTodayStartsFromTheMap() {
        val app = Harness("nl").apply { fill() }.show(Route.Muscles(MuscleView.Today.name))
        val t = app.core.texts()
        val advice = app.core.muscles.today()
        see(advice.title)
        val routine = advice.routine ?: advice.others.first().routine
        val start = "${t[T.StartWorkout]}: ${routine.name}"
        if (advice.routine != null) tap(start) else { reach(hasContentDescription(start)); tapIcon(start) }
        ui.waitForIdle()
        assertEquals(routine.id, app.core.training.activeWorkout()?.routineId)
    }

    @Test
    fun aBrokenRecordIsAParty() {
        val app = Harness("nl").apply { fill() }
        val t = app.core.texts()
        val routine = app.core.training.routines().first { r -> r.exercises.any { it.timed != true } }
        val started = app.core.training.start(routine, routine.name)
        val index = started.exercises.indexOfFirst { e -> e.sets.none { it.seconds != null } }
        val heavy = started.exercises[index].let { e -> e.copy(sets = e.sets.map { it.copy(weightKg = 400.0, reps = 5) }) }
        app.core.training.saveWorkout(started.copy(exercises = listOf(heavy)))
        app.show(Route.ActiveWorkout)
        // The rest after the set runs for two minutes. The clock of the test would run along with it at once, and the party would be over.
        ui.mainClock.autoAdvance = false
        ui.onNode(hasText(t[T.SlideToFinish].substringBefore("{").trim(), substring = true) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
        ui.mainClock.advanceTimeBy(1_000)
        ui.onNodeWithText(t[T.BestNew], useUnmergedTree = true).assertIsDisplayed()
        ui.onNode(hasText("400 kg", substring = true) and hasText(heavy.name, substring = true)).assertIsDisplayed()
        shoot("workout-party")
        // It leaves by itself.
        ui.mainClock.advanceTimeBy(6_000)
        assertTrue(ui.onAllNodes(hasText(t[T.BestNew])).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun theWidgetTellsWhatThereIsToDoToday() {
        val app = Harness("nl", social = true).apply { fill() }
        val widget = object : GlanceAppWidget() {
            override val sizeMode = TodayWidget().sizeMode
            override suspend fun provideGlance(context: Context, id: GlanceId) = provideContent { TodayWidget().Content(app.core) }
        }
        for ((name, size) in listOf("line" to DpSize(180.dp, 60.dp), "block" to DpSize(180.dp, 120.dp), "tall" to DpSize(200.dp, 190.dp))) {
            val views = runBlocking { widget.compose(app.context, size = size) }
            ui.runOnUiThread {
                val room = FrameLayout(ui.activity)
                val d = ui.activity.resources.displayMetrics.density
                room.addView(views.apply(ui.activity, room), FrameLayout.LayoutParams((size.width.value * d).toInt(), (size.height.value * d).toInt()))
                ui.activity.setContentView(room)
            }
            shoot("widget-today-$name")
        }
    }
}
