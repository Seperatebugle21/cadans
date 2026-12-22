package app.cadans.android

import app.cadans.android.ui.Route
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
    @Test fun todayDark() = draw("today-dark", Route.Today, theme = "dark")
    @Test fun training() = draw("training", Route.Training, "nl")
    @Test fun food() = draw("food", Route.Food(), "nl")
    @Test fun health() = draw("health", Route.Health)
    @Test fun recovery() = draw("recovery", Route.Recovery)
    @Test fun sleep() = draw("sleep", Route.Sleep, "de")
    @Test fun weight() = draw("weight", Route.MetricDetail(Metric.Weight.name), theme = "dark")
    @Test fun coach() = draw("coach", Route.Coach, "fr")
    @Test fun muscles() = draw("muscles", Route.Muscles)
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
