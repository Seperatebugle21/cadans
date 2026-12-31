package app.cadans.android

import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.text.TextLayoutResult
import app.cadans.android.ui.CadansRoot
import app.cadans.android.ui.Route
import app.cadans.android.ui.training.MuscleView
import app.cadans.model.Ingredient
import app.cadans.model.Meal
import app.cadans.model.Metric
import app.cadans.model.Spot
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.minus
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.test.assertTrue

/** Opens every screen, scrolls it to the end and checks what holds everywhere. */
abstract class EveryScreen : AppTest() {
    private fun Harness.routes(): List<Route> {
        val day = now.today().toString()
        val recipe = core.nutrition.logs(now.today()).let { logs ->
            core.nutrition.saveRecipe(null, "Pap", logs.take(2).map { Ingredient(it.food, it.grams) }, 2.0, null)
            core.nutrition.recipes().first().id
        }
        scanned()
        val filled = core.logs.save(core.logs.of(core.training.routines().first(), now.today()))!!.workout
        Spot.entries.forEach { core.progress.measure(it, 40.0, now.today()) }
        core.training.start(core.training.nextRoutine(), "Test")
        core.nutrition.delete(core.nutrition.logs(now.today()).last().id)
        return listOf(
            Route.Today, Route.Training, Route.Food(), Route.Health, Route.Arrange, Route.Coach, Route.ActiveWorkout,
            Route.WorkoutDetail(core.training.history().first().id, true), Route.RoutineEditor(core.training.routines().first().id), Route.RoutineEditor(),
            Route.Plan, Route.Proposal(core.training.planWish()!!.asText()), Route.Day(day), Route.Record("pushups"), Route.Record("plank"), Route.Programme, Route.Record(core.training.history().first().exercises.first().exerciseId), Route.Progress, Route.Girths, Route.Log(), Route.Log(workoutId = filled.id), Route.WorkoutDetail(filled.id), Route.Exercises, Route.ExerciseDetail(core.training.history().first().exercises.first().exerciseId), Route.Muscles(MuscleView.Recovery.name), Route.Muscles(MuscleView.Done.name), Route.Muscles(MuscleView.Today.name),
            Route.AddFood(day, Meal.Lunch.name), Route.Nutrients(day), Route.Targets, Route.Report, Route.Recipes, Route.Shopping, Route.Food(core.nutrition.lastPlanDay.toString()), Route.RecipeEditor(recipe), Route.RecipeEditor(), Route.Product("3017620422003"), Route.Product("9876543210982"), Route.Avoid,
            Route.Session("Core"), Route.SessionRun("Core", 10, 3), Route.Recovery, Route.Sleep, Route.Night(day), Route.Night(now.today().minus(40, DateTimeUnit.DAY).toString()), Route.MetricDetail(Metric.Weight.name), Route.MetricDetail(Metric.Waist.name), Route.Activities, Route.Activity(core.health.activities(now.today().minus(9, DateTimeUnit.DAY), now.today()).first().id), Route.CheckIn(day), Route.Links, Route.Week(), Route.Week(1), Route.Milestones,
            Route.Settings, Route.ProfileSettings, Route.Permissions, Route.Reminders, Route.HealthData, Route.Backup, Route.Trash, Route.Account, Route.About, Route.Updates, Route.Feedback,
            Route.Friends, Route.AddFriend(), Route.AddFriend("ABCDE-23456"), Route.SentRoutine(1), Route.SocialSettings, Route.ReportPerson("p1", "Bram"), Route.Challenge("c1"), Route.Challenge("c2"), Route.Challenge("c3"), Route.Challenge("c4"), Route.Challenge("c5"), Route.Challenge("c6"), Route.Challenge("c8"),
            Route.NewChallenge(), Route.NewChallenge("g1"), Route.Group("g1"), Route.Group("g2"), Route.GroupPeople("g1"), Route.NewGroup, Route.News, Route.Post("p1"), Route.Posts("c4"), Route.NewPost(), Route.ReportContent("p1", 1),
            Route.Developer, Route.AdminReports, Route.AdminFeedback, Route.AdminProducts, Route.AdminPeople, Route.AdminPerson("b"), Route.AdminLetIn, Route.AdminServer,
        )
    }

    protected fun walk(language: String, fontScale: Float) {
        RuntimeEnvironment.setFontScale(fontScale)
        val app = Harness(language, social = true).apply { fill() }
        val routes = app.routes()
        var route by mutableStateOf(routes.first())
        ui.setContent { key(route) { CadansRoot(app.core, app.device, route) } }
        val faults = linkedSetOf<String>()
        for (next in routes) {
            route = next
            ui.waitForIdle()
            val list = ui.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)).fetchSemanticsNodes().firstOrNull()
            if (list != null && list.config[SemanticsProperties.VerticalScrollAxisRange].value() != 0f) faults += "$next does not open at the top"
            var pages = 0
            do {
                faults += look("$next")
                val range = list?.config?.getOrNull(SemanticsProperties.VerticalScrollAxisRange)
                val more = range != null && range.value() < range.maxValue()
                if (more) {
                    ui.runOnUiThread { check(list.config[SemanticsActions.ScrollBy].action!!.invoke(0f, list.size.height * 0.7f)) }
                    ui.waitForIdle()
                }
            } while (more && ++pages < 15)
        }
        assertTrue(faults.isEmpty(), "$language at $fontScale:\n" + faults.joinToString("\n"))
    }

    private fun look(screen: String): List<String> {
        val texts = ui.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true).fetchSemanticsNodes().mapNotNull { node ->
            val out = mutableListOf<TextLayoutResult>()
            if (node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(out) == true) out.firstOrNull() else null
        }
        val broken = texts.filter { layout ->
            val text = layout.layoutInput.text
            (0 until layout.lineCount - 1).any { val end = layout.getLineEnd(it); end in 1 until text.length && text[end - 1].isLetterOrDigit() && text[end].isLetterOrDigit() }
        }.map { "$screen breaks a word: ${it.layoutInput.text}" }
        val nameless = ui.onAllNodes(hasClickAction()).fetchSemanticsNodes().filterNot(::named).map { "$screen has a control without a name at ${it.boundsInRoot}" }
        val least = with(ui.density) { 47.dp.toPx() }
        val small = ui.onAllNodes(hasClickAction()).fetchSemanticsNodes().filter { it.touchBoundsInRoot.run { width < least || height < least } && it.boundsInRoot == it.unclipped() }
            .map { "$screen has a small target: ${it.label()} ${it.size}" }
        return broken + nameless + small
    }

    private val Int.dp get() = androidx.compose.ui.unit.Dp(toFloat())
    private fun SemanticsNode.unclipped() = androidx.compose.ui.geometry.Rect(positionInRoot, androidx.compose.ui.geometry.Size(size.width.toFloat(), size.height.toFloat()))
    private fun SemanticsNode.label(): String = (config.getOrNull(SemanticsProperties.ContentDescription) ?: config.getOrNull(SemanticsProperties.Text) ?: children.map { it.label() }).joinToString()
    private fun named(node: SemanticsNode): Boolean = !node.config.getOrNull(SemanticsProperties.Text).isNullOrEmpty() ||
        !node.config.getOrNull(SemanticsProperties.ContentDescription).isNullOrEmpty() || node.children.any(::named)
}

const val SMALL_PHONE = "w360dp-h740dp-xhdpi"

@Config(qualifiers = SMALL_PHONE)
class EveryScreenDutchGermanTest : EveryScreen() {
    @Test fun dutch() = walk("nl", 1f)
    @Test fun germanWithLargeText() = walk("de", 1.5f)
}

@Config(qualifiers = SMALL_PHONE)
class EveryScreenEnglishFrenchTest : EveryScreen() {
    @Test fun french() = walk("fr", 1f)
    @Test fun englishWithLargeText() = walk("en", 1.5f)
}
