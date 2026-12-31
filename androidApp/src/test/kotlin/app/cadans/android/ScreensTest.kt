package app.cadans.android

import android.provider.Settings
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.onFirst
import app.cadans.android.ui.Route
import app.cadans.android.ui.training.MuscleView
import app.cadans.coach.Coach
import app.cadans.health.Recovery
import app.cadans.model.Food
import app.cadans.model.Metric
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Draws every screen with real data. A crash or a missing text fails the test, the images are for people. */
class ScreensTest : AppTest() {
    private fun draw(name: String, start: Route, language: String = "en", theme: String = "light") {
        Harness(language, theme).apply { fill() }.show(start)
        shoot(name)
    }

    @Test fun today() = draw("today", Route.Today)

    /** The whole deck of cards, a screen at a time. */
    @Test fun todayDeck() = deck("today", "light")
    @Test fun todayDeckDark() = deck("today-dark", "dark")

    private fun deck(name: String, theme: String) {
        Harness("en", theme, social = true).apply { fill() }.show(Route.Today)
        repeat(4) { page ->
            ui.runOnUiThread { ui.onAllNodes(hasScrollToNodeAction()).onFirst().fetchSemanticsNode().config[SemanticsActions.ScrollBy].action!!.invoke(0f, 1500f) }
            shoot("$name-${page + 2}")
        }
    }

    /** The whole coach page, after a question. */
    @Test fun coachDeck() {
        val app = Harness("nl").apply { fill() }
        app.core.talk.keep(app.core.talk.ask("moet ik vandaag sporten?"))
        app.show(Route.Coach)
        repeat(4) { page ->
            ui.runOnUiThread { ui.onAllNodes(hasScrollToNodeAction()).onFirst().fetchSemanticsNode().config[SemanticsActions.ScrollBy].action!!.invoke(0f, 1300f) }
            shoot("coach-${page + 2}")
        }
    }

    @Test fun arrange() = draw("arrange", Route.Arrange, "nl")
    @Test fun welcome() {
        Harness().show()
        ui.mainClock.advanceTimeBy(2500)
        shoot("welcome")
    }

    @Test fun todayDark() = draw("today-dark", Route.Today, theme = "dark")
    @Test fun training() = draw("training", Route.Training, "nl")
    @Test fun food() = draw("food", Route.Food(), "nl")
    @Test fun health() = draw("health", Route.Health)
    @Test fun session() = draw("session", Route.Session("Yoga"), "nl")
    @Test fun sessionRun() = draw("session_run", Route.SessionRun("Yoga", 10, 1), "nl")
    @Test fun sessionRunDark() = draw("session_run_dark", Route.SessionRun("Evening", 10, 1), "nl", "dark")
    @Test fun body() = draw("body", Route.Muscles(MuscleView.Recovery.name), "nl")
    @Test fun bodyDark() = draw("body-dark", Route.Health, "fr", "dark")
    @Test fun recovery() = draw("recovery", Route.Recovery)
    @Test fun sleep() = draw("sleep", Route.Sleep, "de")
    @Test fun night() = night("nl", "light")
    @Test fun nightDark() = night("fr", "dark")

    /** The whole page about last night, a screen at a time. */
    private fun night(language: String, theme: String) {
        val app = Harness(language, theme).apply { fill() }
        app.show(Route.Night(app.now.today().toString()))
        shoot("night-$theme")
        repeat(2) { page ->
            ui.runOnUiThread { ui.onAllNodes(hasScrollToNodeAction()).onFirst().fetchSemanticsNode().config[SemanticsActions.ScrollBy].action!!.invoke(0f, 1500f) }
            shoot("night-$theme-${page + 2}")
        }
    }

    @Test fun weight() = draw("weight", Route.MetricDetail(Metric.Weight.name), theme = "dark")
    @Test fun coach() = draw("coach", Route.Coach, "fr")
    @Test fun muscles() = draw("muscles", Route.Muscles(MuscleView.Done.name))
    @Test fun musclesToday() = draw("muscles-today", Route.Muscles(MuscleView.Today.name), "nl")
    @Test fun progress() = draw("progress", Route.Progress, "nl")
    @Test fun progressDark() = draw("progress-dark", Route.Progress, "fr", "dark")
    @Test fun recordDark() = draw("record-dark", Route.Record("barbell-bench-press-medium-grip"), "de", "dark")
    @Test fun logDark() = draw("log-dark", Route.Log(), "fr", "dark")
    @Test @Config(qualifiers = TABLET) fun tabletProgress() = draw("tablet-progress", Route.Progress)
    @Test @Config(qualifiers = TABLET) fun tabletMuscles() = draw("tablet-muscles", Route.Muscles(MuscleView.Done.name), theme = "dark")

    /** What has two columns goes to one, and nothing may be cut off. */
    @Test @Config(qualifiers = SMALL_PHONE) fun largeProgress() = large("progress", Route.Progress)
    @Test @Config(qualifiers = SMALL_PHONE) fun largeTraining() = large("training", Route.Training)
    @Test @Config(qualifiers = SMALL_PHONE) fun largeMuscles() = large("muscles", Route.Muscles(MuscleView.Today.name))

    private fun large(name: String, route: Route) {
        RuntimeEnvironment.setFontScale(1.5f)
        draw("large-$name", route, "de")
    }

    @Test @Config(qualifiers = TABLET) fun tabletTraining() = draw("tablet-training", Route.Training)
    @Test fun settings() = draw("settings", Route.Settings, "nl")

    @Test @Config(qualifiers = TABLET) fun tabletToday() = draw("tablet-today", Route.Today)
    @Test @Config(qualifiers = TABLET) fun tabletFood() = draw("tablet-food", Route.Food(), theme = "dark")

    @Test @Config(qualifiers = SMALL_PHONE) fun largeText() {
        RuntimeEnvironment.setFontScale(1.5f)
        draw("large-text", Route.Food(), "de")
    }

    @Test fun exercises() = draw("exercises", Route.Exercises, "nl")
    @Test fun routine() {
        val app = Harness("nl").apply { fill() }
        app.show(Route.RoutineEditor(app.core.training.routines().first().id))
        shoot("routine")
    }
}
