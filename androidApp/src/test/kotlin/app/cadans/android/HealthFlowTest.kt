package app.cadans.android

import androidx.compose.foundation.layout.size
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.cadans.android.ui.Route
import app.cadans.app.Report
import app.cadans.app.ReportPeriod
import app.cadans.home.HomeCard
import app.cadans.model.CheckIn
import app.cadans.model.Metric
import app.cadans.model.MilestoneKind
import app.cadans.text.T
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Entering how you feel and what you measured. */
class HealthFlowTest : AppTest() {
    @Test
    fun theCheckInFeedsRecovery() {
        val app = Harness().apply { fill() }.show(Route.CheckIn("2026-12-09"))
        val t = app.core.texts()
        listOf(T.CheckInEnergy to 4, T.CheckInMood to 5, T.CheckInFreshness to 2).forEach { (question, value) -> tapIcon(t.with(T.AnswerOf, t[question], value)) }
        shoot("check-in")
        reach(hasText(t[T.Save]))
        tap(t[T.Save])
        val saved = assertNotNull(app.core.health.checkIn(app.now.today()))
        assertEquals(listOf(4, 5, 2, null), listOf(saved.energy, saved.mood, saved.freshness, saved.calm))
    }

    @Test
    fun aReportStepsThroughThePeriods() {
        val app = Harness().apply { fill() }.show(Route.Report)
        val t = app.core.texts()
        val month = app.core.reports.report(ReportPeriod.Month, 0)
        ui.onNodeWithText(t.reportTitle(ReportPeriod.Month, month.from)).assertIsDisplayed()
        shoot("report")
        tapIcon(t[T.PeriodBefore])
        ui.onNodeWithText(t.reportTitle(ReportPeriod.Month, app.core.reports.report(ReportPeriod.Month, 1).from)).assertIsDisplayed()
        tapIcon(t[T.PeriodAfter])
        ui.onNodeWithText(t[T.Year]).performClick()
        ui.onNodeWithText(t.reportTitle(ReportPeriod.Year, app.now.today())).assertIsDisplayed()
        ui.onNodeWithText(t[T.AllTime]).performClick()
        ui.onNodeWithContentDescription(t[T.PeriodBefore]).assertDoesNotExist()
        shoot("report-all")
    }

    @Test
    fun aMilestoneIsCheckedSavedAndShownOnTheFirstScreen() {
        val app = Harness().apply { core.profiles.finishOnboarding(adult()) }.show(Route.Milestones)
        val t = app.core.texts()
        tap(t[T.MilestoneNew])
        tap(t.of(MilestoneKind.Weight))
        type(t[T.Metric_Weight], "50")
        tap(t[T.Save])
        ui.onNodeWithText(t[T.MilestoneProblem_TooLight]).assertIsDisplayed()
        type(t[T.Metric_Weight], "72")
        tap(t[T.MilestoneBy])
        shoot("milestone-new")
        tap(t[T.Save])
        ui.onNodeWithText("Body weight, 72 kg").assertIsDisplayed()
        assertEquals(1, app.core.milestones.all().size)
        assertTrue(HomeCard.Milestones in app.core.homeCards(workoutActive = false, coachHasNews = false))
    }

    @Test
    fun milestonesShowHowFarYouAre() {
        Harness().apply { fill() }.show(Route.Milestones)
        ui.onNodeWithText("Running, 10 km").assertIsDisplayed()
        shoot("milestones")
    }

    @Test
    fun aTypingMistakeInAWeightIsRefused() {
        val app = Harness().apply { core.profiles.finishOnboarding(adult()) }.show(Route.MetricDetail(Metric.Weight.name))
        val t = app.core.texts()
        tapIcon(t[T.AddMeasurement])
        type(t[T.Metric_Weight], "764")
        ui.onNodeWithText(t[T.CheckNumber]).assertIsDisplayed()
        ui.onNodeWithText(t[T.Save]).assertIsNotEnabled()
        type(t[T.Metric_Weight], "77.1")
        ui.onNodeWithText(t[T.Save]).performClick()
        assertEquals(77.1, app.core.profiles.latestWeight())
    }
}
