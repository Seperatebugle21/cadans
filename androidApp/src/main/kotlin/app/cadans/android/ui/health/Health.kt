package app.cadans.android.ui.health

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cadans.android.R
import app.cadans.android.ui.Figure
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.Route
import app.cadans.android.ui.live
import app.cadans.android.ui.parts.Action
import app.cadans.android.ui.parts.Button
import app.cadans.android.ui.parts.Chart
import app.cadans.android.ui.parts.DayLine
import app.cadans.android.ui.parts.DialogNumberField
import app.cadans.android.ui.parts.Empty
import app.cadans.android.ui.parts.Entry
import app.cadans.android.ui.parts.Field
import app.cadans.android.ui.parts.Go
import app.cadans.android.ui.parts.Line
import app.cadans.android.ui.parts.Meter
import app.cadans.android.ui.parts.Point
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Reference
import app.cadans.android.ui.parts.Rolling
import app.cadans.android.ui.parts.Round
import app.cadans.android.ui.parts.Rule
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.Section
import app.cadans.android.ui.parts.Segments
import app.cadans.android.ui.parts.Spark
import app.cadans.android.ui.parts.TextButton
import app.cadans.android.ui.parts.TimeLine
import app.cadans.android.ui.parts.rows
import app.cadans.app.DayValue
import app.cadans.app.Report
import app.cadans.health.Link
import app.cadans.health.LinkStrength
import app.cadans.health.Links
import app.cadans.health.NightReport
import app.cadans.health.Recovery
import app.cadans.health.RecoveryEstimate
import app.cadans.health.SleepSummary
import app.cadans.home.HomeCard
import app.cadans.model.CheckIn
import app.cadans.model.DataSource
import app.cadans.model.Measurement
import app.cadans.model.Metric
import app.cadans.model.SleepNight
import app.cadans.social.Period
import app.cadans.text.T
import app.cadans.training.LoadState
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus

private data class HealthData(val recovery: RecoveryEstimate?, val scores: List<Pair<LocalDate, Int>>, val night: SleepNight?, val pulse: Measurement?, val latest: List<Measurement>)

@Composable
fun HealthScreen(go: Navigator) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val today = core.store.now.today()
    val data = live { c ->
        val latest = c.health.latest()
        val recoveries = c.health.recoveries(today, 14)
        HealthData(recoveries.lastOrNull()?.takeIf { it.day == today }, recoveries.map { it.day to it.score }, c.health.night(today), latest.firstOrNull { it.metric == Metric.RestingHeartRate }, latest)
    }
    var adding by remember { mutableStateOf(false) }
    Screen(t[T.TabHealth], trail = {
        if (data != null) Section(t[T.Measurements], trailing = { Round(R.drawable.ic_add, t[T.AddMeasurement], { adding = true }, strong = true) }) {
            if (data.latest.isEmpty()) Empty(null, t[T.NothingLoggedYet], t[T.AddMeasurement]) { adding = true }
            data.latest.forEachIndexed { i, m ->
                if (i > 0) Rule()
                Line(t.of(m.metric), t.metric(m.metric, m.value), t.relative(m.day), onClick = { go.open(Route.MetricDetail(m.metric.name)) })
            }
        }
    }) {
        if (data == null) return@Screen
        item {
            Column(Modifier.clickable(role = Role.Button) { go.open(Route.Recovery) }) {
                Text(t[T.RecoveryTitle], Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                if (data.recovery == null) Quiet(t[T.RecoveryNone], Modifier.padding(vertical = 8.dp)) else {
                    RecoveryHead(data.recovery)
                    if (data.scores.size > 2) Spark(data.scores.map { it.second.toDouble() }, Modifier.padding(vertical = 16.dp).height(110.dp))
                }
            }
        }
        item {
            FlowRow(Modifier.fillMaxWidth().padding(vertical = 8.dp), Arrangement.spacedBy(28.dp), Arrangement.spacedBy(12.dp)) {
                Fact(data.night?.let { t.duration(it.asleepMinutes) } ?: "–", t[T.SleepTitle]) { go.open(Route.Sleep) }
                data.pulse?.let { m -> Fact(t.metric(m.metric, m.value), t.of(m.metric)) { go.open(Route.MetricDetail(m.metric.name)) } }
            }
            Column(Modifier.padding(top = 8.dp)) {
                Entry(t[T.HowAreYou]) { go.open(Route.CheckIn(today.toString())) }
                Entry(t[T.Activities]) { go.open(Route.Activities) }
                Entry(t.of(HomeCard.Milestones)) { go.open(Route.Milestones) }
                Entry(t[T.LinksTitle]) { go.open(Route.Links) }
                Entry(t[T.ReportTitle]) { go.open(Route.Report) }
            }
        }
    }
    if (adding) MeasurementDialog(null) { adding = false }
}

@Composable
private fun Fact(value: String, name: String, onOpen: () -> Unit) = Column(Modifier.clickable(role = Role.Button, onClick = onOpen).heightIn(min = 56.dp)) {
    Text(value, style = Figure.medium)
    Quiet(name)
}

@Composable
private fun RecoveryHead(estimate: RecoveryEstimate) {
    val t = LocalTexts.current
    Row(verticalAlignment = Alignment.Bottom) {
        Rolling("${estimate.score}", Figure.giant.copy(fontSize = 128.sp))
        Quiet(t.outOfHundred(estimate.confidence), Modifier.padding(start = 12.dp, bottom = 22.dp))
    }
    Text(t.of(estimate.band), style = MaterialTheme.typography.headlineSmall)
}

@Composable
fun RecoveryScreen(go: Navigator) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val today = core.store.now.today()
    val data = live { listOfNotNull(it.health.recovery(today)) to it.health.load(today, 42) }
    Screen(t[T.RecoveryTitle], go::back) {
        val (estimates, load) = data ?: return@Screen
        val estimate = estimates.firstOrNull()
        if (estimate == null) item { Empty(null, t[T.RecoveryNone], t.of(HomeCard.CheckIn)) { go.open(Route.CheckIn(today.toString())) } }
        else {
            item { Column { RecoveryHead(estimate) } }
            item { Section(t[T.RecoveryHow]) { Quiet(t[T.RecoveryHowBody]) } }
            rows(estimate.parts, { it.factor }) { part ->
                Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row {
                        Text(t.of(part.factor), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        Text(t.value(part), style = MaterialTheme.typography.bodyLarge)
                    }
                    Meter(part.score.toDouble(), 100.0, "${t.of(part.factor)} ${part.score} / 100")
                    Quiet(listOfNotNull(t.usual(part), t.with(T.CountsFor, t.percent(part.share * 100)), t[if (part.factor.measured) T.Measured else T.Estimate]).joinToString(" · "))
                }
            }
        }
        if (load.any { it.today > 0 }) item { LoadSection(load) }
        item { Quiet(t[T.NotMedical], Modifier.padding(top = 16.dp)) }
    }
}

@Composable
private fun LoadSection(load: List<LoadState>) {
    val t = LocalTexts.current
    Section(t[T.LoadTitle]) {
        Quiet(t[T.LoadBody])
        Chart(
            load.mapIndexed { i, l -> Point(i.toDouble(), t.date(l.day), l.fatigue) }, { t.number(it) }, t[T.LoadTitle], Modifier.padding(top = 12.dp),
            fromZero = true, reference = load.last().fitness.takeIf { it > 0 }?.let { Reference(it, t[T.LoadUsual]) },
        )
    }
}

private data class SleepData(val nights: List<SleepNight>, val last: NightReport?, val summary: SleepSummary?, val goal: Int)

@Composable
fun SleepScreen(go: Navigator) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val today = core.store.now.today()
    val data = live { c ->
        val nights = c.health.nights(today.minus(13, DateTimeUnit.DAY), today)
        SleepData(nights, nights.lastOrNull()?.let { c.health.nightReport(it.day) }, c.health.sleepSummary(), c.health.sleepGoalMinutes())
    }
    var adding by remember { mutableStateOf(false) }
    Screen(t[T.SleepTitle], go::back, actions = { Action(R.drawable.ic_add, t[T.AddNight]) { adding = true } }) {
        val (nights, last, summary, goal) = data ?: return@Screen
        if (nights.isEmpty()) return@Screen item { Empty(null, t[T.SleepEmpty], t[T.AddNight]) { adding = true } }
        if (last != null) item {
            Section(t.nightOf(last.night.day)) {
                NightHead(last)
                if (last.spans.isNotEmpty()) PhaseChart(last, Modifier.padding(top = 14.dp))
                Entry(t[T.NightOpen]) { go.open(Route.Night(last.night.day.toString())) }
            }
        }
        item { Section(t.length(Period.Day, 14)) { SleepChart(nights, today, goal, summary) } }
        item { Section(t[T.History]) { } }
        rows(nights.asReversed(), { it.id }) { night ->
            Line(t.relative(night.day), t.duration(night.asleepMinutes), "${t.time(night.startMs)} – ${t.time(night.endMs)} · ${t.of(night.source)}", onClick = { go.open(Route.Night(night.day.toString())) })
        }
    }
    if (adding) NightDialog(today) { adding = false }
}

@Composable
private fun SleepChart(nights: List<SleepNight>, today: LocalDate, goal: Int, summary: SleepSummary?) {
    val t = LocalTexts.current
    val byDay = nights.associateBy { it.day }
    Chart(
        (13 downTo 0).map { back -> today.minus(back, DateTimeUnit.DAY) }.mapIndexed { i, day -> Point(i.toDouble(), t.date(day), byDay[day]?.let { it.asleepMinutes / 60.0 }) },
        { t.duration((it * 60).toInt()) }, t[T.SleepTitle], bars = true, reference = Reference(goal / 60.0, t.with(T.GoalValue, t.duration(goal))),
    )
    summary?.let { Line(t[T.SleepAverage], t.duration(it.averageMinutes)) }
}

@Composable
private fun NightDialog(today: LocalDate, onDismiss: () -> Unit) {
    val core = LocalCore.current
    val t = LocalTexts.current
    var day by remember { mutableStateOf(today) }
    var asleep by remember { mutableStateOf(23 * 60) }
    var awake by remember { mutableStateOf(7 * 60) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(t[T.AddNight]) },
        text = {
            Column {
                DayLine(t[T.WokeUp], day, today) { day = it }
                TimeLine(t[T.FellAsleep], asleep) { asleep = it }
                TimeLine(t[T.WokeUp], awake) { awake = it }
                // Falling asleep later than waking up means it was the evening before.
                Quiet(t.duration(((awake - asleep + 1440) % 1440)))
            }
        },
        confirmButton = {
            TextButton({
                val startDay = if (asleep >= awake) day.minus(1, DateTimeUnit.DAY) else day
                core.health.addNight(day, core.store.now.at(startDay, asleep), core.store.now.at(day, awake))
                onDismiss()
            }, enabled = (awake - asleep + 1440) % 1440 in 30..18 * 60) { Text(t[T.Save]) }
        },
        dismissButton = { TextButton(onDismiss) { Text(t[T.Cancel]) } },
    )
}

/** With [metric] null the user chooses what to enter. */
@Composable
private fun MeasurementDialog(metric: Metric?, onDismiss: () -> Unit) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val today = core.store.now.today()
    var kind by remember { mutableStateOf(metric ?: Metric.Weight) }
    var choosing by remember { mutableStateOf(false) }
    val field = rememberTextFieldState()
    val text = field.text.toString()
    var day by remember { mutableStateOf(today) }
    val value = t.parse(text)
    val valid = value != null && value in core.health.sensible(kind)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(t[T.AddMeasurement]) },
        text = {
            Column {
                if (metric == null) {
                    Line(t.of(kind), "", onClick = { choosing = true })
                    DropdownMenu(choosing, { choosing = false }) {
                        Metric.entries.forEach { DropdownMenuItem({ Text(t.of(it)) }, { kind = it; choosing = false }) }
                    }
                }
                DialogNumberField(t.of(kind), field, Modifier.fillMaxWidth(), kind.unit.takeIf { it != "count" }, error = t[T.CheckNumber].takeIf { text.isNotEmpty() && !valid })
                DayLine(t[T.DateLabel], day, today) { day = it }
            }
        },
        confirmButton = { TextButton({ core.health.add(kind, value!!, day); onDismiss() }, enabled = valid) { Text(t[T.Save]) } },
        dismissButton = { TextButton(onDismiss) { Text(t[T.Cancel]) } },
    )
}

private enum class Span(val label: T, val days: Int) { Month(T.Month, 30), Quarter(T.ThreeMonths, 91), Year(T.Year, 365), All(T.AllTime, 36_500) }

@Composable
fun MetricScreen(go: Navigator, metric: Metric) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val today = core.store.now.today()
    var span by rememberSaveable { mutableStateOf(Span.Quarter) }
    var adding by remember { mutableStateOf(false) }
    val data = live(metric, span) { c ->
        val from = today.minus(span.days - 1, DateTimeUnit.DAY)
        c.health.daily(metric, from, today) to c.health.entries(metric, from, today).asReversed()
    }
    Screen(t.of(metric), go::back, actions = { Action(R.drawable.ic_add, t[T.AddMeasurement]) { adding = true } }) {
        item {
            Segments(Span.entries, span, { t[it.label] }) { span = it }
        }
        val (days, entries) = data ?: return@Screen
        if (days.isEmpty()) item { Empty(null, t[T.NothingLoggedYet], t[T.AddMeasurement]) { adding = true } }
        else {
            item { MetricChart(metric, days) }
            item { Section(t[T.History]) { } }
            rows(entries, { it.id }) { m ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Line(t.metric(metric, m.value), t.relative(m.day), t.of(m.source)) }
                    if (m.source == DataSource.Manual) Action(R.drawable.ic_delete, "${t[T.Delete]}: ${t.metric(metric, m.value)}") { core.health.delete(m.id) }
                }
            }
        }
    }
    if (adding) MeasurementDialog(metric) { adding = false }
}

@Composable
private fun MetricChart(metric: Metric, days: List<DayValue>) {
    val t = LocalTexts.current
    val total = metric == Metric.Steps || metric == Metric.ActiveMinutes || metric == Metric.ActiveEnergy
    Chart(days.map { Point(it.day.toEpochDays().toDouble(), t.date(it.day), it.value) }, { t.metric(metric, it) }, t.of(metric), fromZero = total)
}

@Composable
fun LinksScreen(go: Navigator) {
    val t = LocalTexts.current
    val links = live { c -> listOfNotNull(c.health.sleepAndEnergy()?.let { T.Insight_SleepAndEnergy to it }, c.health.sleepAndTraining()?.let { T.Insight_SleepAndTraining to it }) }
    Screen(t[T.LinksTitle], go::back) {
        if (links == null) return@Screen
        if (links.isEmpty()) item { Quiet(t[T.LinksEmpty]) }
        rows<Pair<T, Link>>(links) { (title, link) ->
            Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(t[title], style = MaterialTheme.typography.titleMedium)
                Text(t[if (link.positive) T.LinkUp else T.LinkDown], style = MaterialTheme.typography.bodyLarge)
                Quiet(t.with(T.LinkStrength, t.of(link.strength), link.days))
            }
        }
        if (links.isNotEmpty()) item { Quiet(t[T.LinksNote], Modifier.padding(top = 12.dp)) }
    }
}

@Composable
fun CheckInScreen(go: Navigator, day: LocalDate) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val old = remember { core.health.checkIn(day) }
    var answers by remember { mutableStateOf(listOf(old?.energy, old?.mood, old?.freshness, old?.calm)) }
    var note by remember { mutableStateOf(old?.note ?: "") }
    val questions = listOf(
        Triple(T.CheckInEnergy, T.CheckInEnergyLow, T.CheckInEnergyHigh), Triple(T.CheckInMood, T.CheckInMoodLow, T.CheckInMoodHigh),
        Triple(T.CheckInFreshness, T.CheckInFreshnessLow, T.CheckInFreshnessHigh), Triple(T.CheckInCalm, T.CheckInCalmLow, T.CheckInCalmHigh),
    )
    Screen(t[T.HowAreYou], go::back) {
        items(questions.size) { index ->
            val (title, low, high) = questions[index]
            Scale(t[title], t[low], t[high], answers[index]) { value -> answers = answers.toMutableList().also { it[index] = value } }
        }
        item {
            Field(note, { note = it }, Modifier.fillMaxWidth().padding(top = 12.dp), label = { Text("${t[T.NoteLabel]} (${t[T.Optional]})") })
            Go(t[T.Save], { core.health.saveCheckIn(day, answers[0], answers[1], answers[2], answers[3], note.trim()); go.back() }, Modifier.padding(top = 16.dp), enabled = answers.any { it != null }, icon = R.drawable.ic_check)
        }
    }
}
