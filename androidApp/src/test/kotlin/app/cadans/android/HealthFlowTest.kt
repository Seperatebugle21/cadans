package app.cadans.android

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.cadans.android.ui.Route
import app.cadans.app.ReportPeriod
import app.cadans.model.Metric
import app.cadans.text.T
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** Entering how you feel and what you measured. */
class HealthFlowTest : AppTest() {
    @Test
    fun theCheckInFeedsRecovery() {
        val app = Harness().apply { fill() }.show(Route.CheckIn("2026-12-09"))
        val t = app.core.texts()
        listOf(T.CheckInEnergy to 4, T.CheckInMood to 5, T.CheckInFreshness to 2).forEach { (question, value) -> tapIcon(t.with(T.AnswerOf, t[question], value)) }
        shoot("check-in")
        ui.onNodeWithText(t[T.Save]).performScrollTo().performClick()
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
