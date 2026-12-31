package app.cadans.android.ui.training

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.cadans.android.R
import app.cadans.android.ui.Figure
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalGround
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.Painted
import app.cadans.android.ui.Route
import app.cadans.android.ui.live
import app.cadans.android.ui.parts.Action
import app.cadans.android.ui.parts.Button
import app.cadans.android.ui.parts.Celebration
import app.cadans.android.ui.parts.Chart
import app.cadans.android.ui.parts.Choice
import app.cadans.android.ui.parts.Choices
import app.cadans.android.ui.parts.Confirm
import app.cadans.android.ui.parts.DayLine
import app.cadans.android.ui.parts.Entry
import app.cadans.android.ui.parts.Fitted
import app.cadans.android.ui.parts.Flush
import app.cadans.android.ui.parts.Glyph
import app.cadans.android.ui.parts.Go
import app.cadans.android.ui.parts.Headline
import app.cadans.android.ui.parts.LeadPanel
import app.cadans.android.ui.parts.Line
import app.cadans.android.ui.parts.NumberField
import app.cadans.android.ui.parts.Panel
import app.cadans.android.ui.parts.Point
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Reference
import app.cadans.android.ui.parts.Rule
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.Section
import app.cadans.android.ui.parts.Segments
import app.cadans.android.ui.parts.Sheet
import app.cadans.android.ui.parts.Spark
import app.cadans.android.ui.parts.rememberParty
import app.cadans.android.ui.parts.rows
import app.cadans.app.ExerciseTrend
import app.cadans.app.GirthLine
import app.cadans.app.Measured
import app.cadans.app.NoteKind
import app.cadans.app.ProgressNote
import app.cadans.app.RecordCard
import app.cadans.app.Report
import app.cadans.app.ReportFigure
import app.cadans.app.ReportKind
import app.cadans.app.ReportPeriod
import app.cadans.app.Span
import app.cadans.app.WeekTotal
import app.cadans.home.Place
import app.cadans.model.Exercise
import app.cadans.model.Girth
import app.cadans.model.Spot
import app.cadans.text.ChartScale
import app.cadans.text.T
import app.cadans.text.about
import app.cadans.text.change
import app.cadans.text.cheer
import app.cadans.text.cm
import app.cadans.text.goal
import app.cadans.text.measured
import app.cadans.text.scale
import kotlin.math.abs

private enum class ProgressView { Overview, Records, Charts }

private class ProgressData(
    val notes: List<ProgressNote>?,
    val month: Report,
    val weeks: List<WeekTotal>,
    val trends: List<ExerciseTrend>,
    val girths: List<GirthLine>?,
    val records: List<RecordCard>,
    val charted: List<RecordCard>,
    val planned: Boolean,
)

/** Everything about getting better in one place: what the coach sees, the records and the charts. */
@Composable
fun ProgressScreen(go: Navigator) {
    val t = LocalTexts.current
    val party = rememberParty()
    val data = live { c ->
        val p = c.progress
        ProgressData(
            if (p.isCoached()) p.notes() else null, c.reports.report(ReportPeriod.Month, 0), c.training.weeks(12), p.trends(), if (p.showsBody()) p.girths() else null,
            p.records(), p.charted(), c.training.routines().isNotEmpty(),
        )
    }
    var view by rememberSaveable { mutableStateOf(ProgressView.Overview) }
    var all by rememberSaveable { mutableStateOf(false) }
    var charted by rememberSaveable { mutableStateOf<String?>(null) }
    var picking by remember { mutableStateOf(false) }
    var filling by remember { mutableStateOf<Exercise?>(null) }
    val across = recordsAcross()
    Box {
        Screen(t[T.Progress], go::back) {
            item { Segments(ProgressView.entries, view, { t[if (it == ProgressView.Overview) T.Progress_All else if (it == ProgressView.Records) T.Records else T.Charts] }) { view = it } }
            if (data == null) return@Screen
            when (view) {
                ProgressView.Overview -> overview(data, all, go) { all = true }
                ProgressView.Records -> {
                    item { Go(t[T.LiftAdd], { picking = true }, Modifier.padding(vertical = 8.dp), icon = R.drawable.ic_add) }
                    val rows = data.records.chunked(across)
                    items(rows.size, { rows[it].joinToString { card -> card.exerciseId } }) { RecordRow(rows[it], across, go) }
                }
                ProgressView.Charts -> {
                    val shown = data.charted.firstOrNull { it.exerciseId == charted } ?: data.charted.firstOrNull()
                    if (shown == null) item { Quiet(t[T.ChartsNone], Modifier.padding(top = 12.dp)) } else {
                        item {
                            // More than fit next to each other. The order says which ones somebody most likely wants.
                            Column(Modifier.padding(vertical = 8.dp)) {
                                Shelf { data.charted.take(24).forEach { card -> Choice(card.name, card.exerciseId == shown.exerciseId) { charted = card.exerciseId } } }
                            }
                        }
                        item(key = "chart ${shown.exerciseId}") { ExerciseLine(shown.exerciseId) }
                        item { LeadPanel(shown.name, t[T.Records] + " · " + t[T.RecordAll], Modifier.padding(top = 18.dp)) { go.open(Route.Record(shown.exerciseId)) } }
                    }
                }
            }
        }
        Celebration(party)
    }
    if (picking) ExercisePicker(t[T.LiftWhich], { picking = false }) { filling = it }
    filling?.let { exercise ->
        FillRecord(exercise, { filling = null }) { record ->
            filling = null
            // What is not the best is still kept, and stands on the page of the exercise.
            if (record != null) party.begin(t.cheer(record)) else go.open(Route.Record(exercise.id))
        }
    }
}

private val MONTH = listOf(ReportKind.Workouts, ReportKind.TrainingTime, ReportKind.WorkingSets, ReportKind.LiftedWeight)
private const val FEW = 6

private fun LazyListScope.overview(data: ProgressData, all: Boolean, go: Navigator, onAll: () -> Unit) {
    item { CoachNotes(data.notes, go) }
    val month = MONTH.mapNotNull { kind -> data.month.figures.firstOrNull { it.kind == kind } }
    if (month.isNotEmpty()) item {
        val t = LocalTexts.current
        val across = recordsAcross()
        Section(t[T.MonthAgainst]) {
            Quiet(t[T.MonthAgainst_Body], Modifier.padding(bottom = 6.dp))
            month.chunked(across).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).height(IntrinsicSize.Max), Arrangement.spacedBy(12.dp)) {
                    row.forEach { MonthTile(it, Modifier.weight(1f).fillMaxHeight()) }
                    repeat(across - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
    if (data.weeks.any { it.workouts > 0 }) item {
        val t = LocalTexts.current
        Section(t[T.WorkoutsPerWeek]) { Chart(data.weeks.mapIndexed { i, w -> Point(i.toDouble(), t.date(w.weekStart), w.workouts.toDouble()) }, { t.number(it) }, t[T.WorkoutsPerWeek], bars = true) }
    }
    if (data.trends.isNotEmpty()) {
        item { Section(LocalTexts.current[T.Trends]) { Quiet(LocalTexts.current[T.Trends_Body]) } }
        rows(if (all) data.trends else data.trends.take(FEW), { it.exerciseId }) { TrendRow(it) { go.open(Route.Record(it.exerciseId)) } }
        if (!all && data.trends.size > FEW) item { Flush(onAll) { Text(LocalTexts.current[T.All]) } }
    }
    val girths = data.girths
    if (girths != null) item {
        val t = LocalTexts.current
        val known = girths.mapNotNull { line -> line.latest?.let { "${t.of(line.spot)} ${t.cm(it.cm)}" } }
        LeadPanel(t[T.Girths], known.joinToString(" · ").ifEmpty { t[T.GirthNone] }, Modifier.padding(top = 24.dp)) { go.open(Route.Girths) }
    }
}

/** What the coach makes of it. Without permission it says so, and the rest of the page goes on. */
@Composable
private fun CoachNotes(notes: List<ProgressNote>?, go: Navigator) = Painted(Place.Night) {
    val t = LocalTexts.current
    Column(Modifier.padding(top = 10.dp).fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).background(LocalGround.current.field).padding(horizontal = 22.dp, vertical = 18.dp)) {
        Text(t[T.TabCoach], Modifier.padding(bottom = 4.dp).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
        if (notes == null) {
            Quiet(t[T.Progress_Off], Modifier.padding(bottom = 12.dp))
            Button({ go.open(Route.Permissions) }) { Text(t[T.CoachPermissions]) }
        } else notes.forEachIndexed { index, note ->
            if (index > 0) Rule()
            Note(note, onOpen = note.exerciseId?.let { id -> { go.open(Route.Record(id)) } } ?: note.muscle?.let { { go.open(Route.Muscles(MuscleView.Done.name)) } })
        }
    }
}

@DrawableRes
private fun icon(kind: NoteKind): Int = when (kind) {
    NoteKind.Better -> R.drawable.ic_trending_up
    NoteKind.Flat -> R.drawable.ic_autorenew
    NoteKind.Behind -> R.drawable.ic_accessibility
    NoteKind.Often -> R.drawable.ic_check
    NoteKind.Seldom -> R.drawable.ic_today
    NoteKind.Start -> R.drawable.ic_lightbulb
}

@Composable
private fun Note(note: ProgressNote, onOpen: (() -> Unit)?) {
    val ground = LocalGround.current
    val good = note.kind == NoteKind.Better || note.kind == NoteKind.Often
    Row((if (onOpen != null) Modifier.clickable(role = Role.Button, onClick = onOpen) else Modifier).fillMaxWidth().padding(vertical = 14.dp)) {
        Box(Modifier.size(40.dp).background(if (good) ground.pop else ground.panel, CircleShape), contentAlignment = Alignment.Center) { Glyph(icon(note.kind), if (good) ground.onPop else ground.ink) }
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(note.title, style = MaterialTheme.typography.titleMedium)
            Quiet(note.body, Modifier.padding(top = 2.dp))
        }
    }
}

@Composable
private fun MonthTile(figure: ReportFigure, modifier: Modifier) = Panel(modifier.semantics(mergeDescendants = true) { }) {
    val t = LocalTexts.current
    Fitted(t.of(figure.kind), style = MaterialTheme.typography.titleSmall)
    Spacer(Modifier.weight(1f))
    Fitted(t.figure(figure.kind, figure.value), Modifier.padding(top = 8.dp), Figure.small, lines = 1)
    figure.before?.let { Quiet(t.with(T.ReportBefore, t.figure(figure.kind, it))) }
}

/** An exercise with its line of the last months and how much it changed. */
@Composable
private fun TrendRow(trend: ExerciseTrend, onOpen: () -> Unit) {
    val t = LocalTexts.current
    val ground = LocalGround.current
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onOpen).heightIn(min = 72.dp).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Fitted(trend.name, style = MaterialTheme.typography.titleMedium)
            Quiet(t.about(trend))
        }
        Spark(trend.values, Modifier.width(84.dp).height(40.dp), if ((trend.change ?: 0.0) < -0.5) ground.quiet else ground.mark)
        Box(Modifier.padding(start = 10.dp).width(62.dp), Alignment.CenterEnd) { trend.change?.let { Fitted(t.change(it), style = MaterialTheme.typography.titleMedium, lines = 1) } }
    }
}

/** The line of one exercise, with the time to look back, what to see of it, and the records on it. */
@Composable
fun ExerciseLine(id: String) = Column {
    val t = LocalTexts.current
    var span by rememberSaveable { mutableStateOf(Span.Quarter) }
    var measure by rememberSaveable(id) { mutableStateOf<Measured?>(null) }
    val chart = live(id, also = span to measure) { it.progress.chart(id, span, measure) } ?: return@Column
    Segments(Span.entries, span, t::of) { span = it }
    if (chart.choices.size > 1) Choices(chart.choices, { it == chart.measure }, t::of) { measure = it }
    Spacer(Modifier.height(12.dp))
    if (chart.steps.isEmpty()) Quiet(t[T.ChartNone]) else Chart(
        chart.steps.map { step -> Point(step.day.toEpochDays().toDouble(), t.date(step.day), step.value, step.record, t[T.ChartRecord].takeIf { step.record }) },
        { t.measured(chart.measure, it) }, "${chart.name}, ${t.of(chart.measure)}", scale = chart.measure.scale(),
        reference = chart.goal?.let { goal -> Reference(goal, t.goal(chart).orEmpty()) }, caption = t.change(chart),
    )
    t.change(chart)?.let { Text(it, Modifier.padding(top = 10.dp), style = MaterialTheme.typography.titleSmall) }
}

/** How far it is around the waist, the arms and so on, with a line for each. */
@Composable
fun GirthsScreen(go: Navigator) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val lines = live { it.progress.girths() }
    var spot by rememberSaveable { mutableStateOf<Spot?>(null) }
    var adding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Girth?>(null) }
    Screen(t[T.Girths], go::back) {
        item { Go(t[T.GirthAdd], { adding = true }, icon = R.drawable.ic_add) }
        if (lines == null) return@Screen
        val known = lines.filter { it.marks.isNotEmpty() }
        val shown = known.firstOrNull { it.spot == spot } ?: known.firstOrNull()
        if (shown == null) item { Quiet(t[T.GirthHow], Modifier.padding(top = 18.dp)) } else {
            item { Column(Modifier.padding(top = 18.dp)) { Choices(known.map { it.spot }, { it == shown.spot }, t::of) { spot = it } } }
            item(key = "girth ${shown.spot}") {
                Column(Modifier.padding(top = 12.dp)) {
                    Chart(shown.marks.map { Point(it.day.toEpochDays().toDouble(), t.date(it.day), it.cm) }, { t.cm(it) }, t.of(shown.spot), scale = ChartScale.Tenths)
                    shown.change?.takeIf { abs(it) >= 0.05 }?.let { Text(t.about(shown), Modifier.padding(top = 10.dp), style = MaterialTheme.typography.titleSmall) }
                }
            }
            item { Section(t[T.RecordAll]) { } }
            rows(shown.marks.asReversed(), { it.id }) { mark ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Line(t.cm(mark.cm), t.relative(mark.day)) }
                    Action(R.drawable.ic_delete, "${t[T.Delete]}: ${t.about(mark)}") { deleting = mark }
                }
            }
        }
    }
    if (adding) MeasureSheet(lines.orEmpty()) { adding = false }
    deleting?.let { mark -> Confirm("${t[T.Delete]}: ${t.about(mark)}", t[T.DiscardWorkoutBody], t[T.Delete], { deleting = null }) { core.progress.deleteGirth(mark.id) } }
}

@Composable
private fun MeasureSheet(lines: List<GirthLine>, onDismiss: () -> Unit) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val today = core.store.now.today()
    val typed = remember { mutableStateMapOf<Spot, String>() }
    var day by remember { mutableStateOf(today) }
    val filled = typed.filterValues { it.isNotBlank() }.mapValues { t.parse(it.value) }
    Sheet(onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp).navigationBarsPadding(), Arrangement.spacedBy(14.dp)) {
            Headline(t[T.GirthAdd], style = MaterialTheme.typography.headlineSmall)
            Quiet(t[T.GirthHow])
            Spot.entries.forEach { spot ->
                val last = lines.firstOrNull { it.spot == spot }?.latest
                NumberField(listOfNotNull(t.of(spot), last?.let { t.cm(it.cm) }).joinToString(" · "), typed[spot].orEmpty(), { typed[spot] = it }, Modifier.fillMaxWidth(), "cm", last = spot == Spot.entries.last())
            }
            DayLine(t[T.LiftWhen], day, today) { day = it }
            Go(t[T.Save], {
                filled.forEach { (spot, cm) -> if (cm != null) core.progress.measure(spot, cm, day) }
                onDismiss()
            }, enabled = filled.isNotEmpty() && filled.values.all(core.progress::canMeasure), icon = R.drawable.ic_check)
        }
    }
}
