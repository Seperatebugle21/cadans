package app.cadans.android.ui.health

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.cadans.android.R
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.live
import app.cadans.android.ui.parts.Action
import app.cadans.android.ui.parts.Chart
import app.cadans.android.ui.parts.Empty
import app.cadans.android.ui.parts.Line
import app.cadans.android.ui.parts.Point
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Round
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.Section
import app.cadans.android.ui.parts.Segments
import app.cadans.android.ui.parts.SoftButton
import app.cadans.android.ui.parts.Stepper
import app.cadans.app.Report
import app.cadans.app.ReportGroup
import app.cadans.app.ReportPeriod
import app.cadans.text.ChartScale
import app.cadans.text.T
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlin.math.roundToInt

private val periodNames = mapOf(ReportPeriod.Month to T.Month, ReportPeriod.Quarter to T.Quarter, ReportPeriod.Year to T.Year, ReportPeriod.Everything to T.AllTime)

@Composable
fun ReportScreen(go: Navigator) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var period by rememberSaveable { mutableStateOf(ReportPeriod.Month) }
    var back by rememberSaveable { mutableIntStateOf(0) }
    var message by remember { mutableStateOf<String?>(null) }
    val report = live(period, back) { it.reports.report(period, back) }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null && report != null) scope.launch {
            message = try {
                val text = withContext(Dispatchers.Default) { core.reports.spreadsheet(report) }
                withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.encodeToByteArray()) } ?: throw IOException("No stream") }
                t[T.Saved]
            } catch (_: IOException) {
                t[T.SaveFailed]
            }
        }
    }
    Screen(
        t[T.ReportTitle],
        go::back,
        actions = {
            if (report?.empty == false) Action(R.drawable.ic_share, t[T.Share]) {
                context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t.reportText(report)), t[T.ReportTitle]))
            }
        },
        lead = {
            Segments(ReportPeriod.entries, period, { t[periodNames.getValue(it)] }) { period = it; back = 0 }
            if (report != null) {
                Stepper(report, back) { back = it }
                if (!report.empty) Movement(report)
            }
        },
    ) {
        if (report == null) return@Screen
        if (report.empty) item { Empty(null, t[T.ReportEmpty]) }
        ReportGroup.entries.forEach { group ->
            val figures = report.figures(group)
            if (figures.isNotEmpty()) item {
                Section(t.of(group)) { figures.forEach { f -> Line(t.of(f.kind), t.figure(f.kind, f.value), f.before?.let { t.with(T.ReportBefore, t.figure(f.kind, it)) }) } }
            }
        }
        if (report.strength.isNotEmpty()) item {
            Section(t[T.ReportStrength]) { report.strength.forEach { Line(it.name, t.strengthChange(it)) } }
        }
        if (!report.empty) item {
            message?.let { Text(it, Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleMedium) }
            SoftButton({ save.launch("cadans-${report.from}-${report.to}.csv") }, Modifier.padding(top = 12.dp)) { Text(t[T.SaveSpreadsheet]) }
        }
    }
}

@Composable
private fun Stepper(report: Report, back: Int, onBack: (Int) -> Unit) {
    val t = LocalTexts.current
    if (report.period != ReportPeriod.Everything) Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Round(R.drawable.ic_chevron_left, t[T.PeriodBefore], { onBack(back + 1) })
        Text(t.reportTitle(report.period, report.from), Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
        Round(R.drawable.ic_chevron_right, t[T.PeriodAfter], { onBack(back - 1) }, enabled = back > 0)
    }
    val from = report.comparedFrom
    val to = report.comparedTo
    if (from != null && to != null && report.figures.any { it.before != null }) Quiet(t.with(T.ReportCompared, t.dateLong(from), t.dateLong(to)))
}

@Composable
private fun Movement(report: Report) {
    val t = LocalTexts.current
    if (report.bars.size < 2 || report.bars.none { it.minutes > 0 }) return
    val points = report.bars.mapIndexed { i, bar -> Point(i.toDouble(), if (report.barsAreWeeks) t.date(bar.start) else t.reportTitle(ReportPeriod.Month, bar.start), bar.minutes) }
    val title = t[if (report.barsAreWeeks) T.ReportPerWeek else T.ReportPerMonth]
    Column(Modifier.padding(top = 20.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Quiet(title)
        Chart(points, { t.duration(it.roundToInt()) }, title, scale = ChartScale.Minutes, bars = true)
    }
}
