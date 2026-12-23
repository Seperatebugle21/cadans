package app.cadans.android.ui.health

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import app.cadans.android.ui.parts.Bars
import app.cadans.android.ui.parts.Choices
import app.cadans.android.ui.parts.Edge
import app.cadans.android.ui.parts.Empty
import app.cadans.android.ui.parts.Go
import app.cadans.android.ui.parts.Headline
import app.cadans.android.ui.parts.Line
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Rolling
import app.cadans.android.ui.parts.Round
import app.cadans.android.ui.parts.Rule
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.Sheet
import app.cadans.android.ui.parts.SoftButton
import app.cadans.android.ui.parts.WeekRhythm
import app.cadans.app.DayValue
import app.cadans.app.ReportFigure
import app.cadans.app.ReportGroup
import app.cadans.app.ReportKind
import app.cadans.app.Week
import app.cadans.app.WeekPart
import app.cadans.home.Place
import app.cadans.text.T
import kotlin.math.roundToInt

/** A week to look back at: how much somebody moved, and a card for every part of the app that has something to tell. */
@Composable
fun WeekScreen(go: Navigator, first: Int) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val social = core.social?.state?.collectAsStateWithLifecycle()?.value
    var back by rememberSaveable { mutableIntStateOf(first) }
    var sharing by remember { mutableStateOf(false) }
    val week = live(also = back to social) { it.reports.week(back) }
    Screen(
        t[T.WeekTitle],
        go::back,
        actions = { if (week?.parts?.isNotEmpty() == true) Action(R.drawable.ic_share, t[T.Share]) { sharing = true } },
        lead = {
            if (week != null) {
                Row(Modifier.padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Round(R.drawable.ic_chevron_left, t[T.WeekBefore], { back++ })
                    Text(t.weekTitle(week), Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
                    Round(R.drawable.ic_chevron_right, t[T.WeekAfter], { back-- }, enabled = back > 0)
                }
                if (!week.empty) {
                    if (week.movedMinutes >= 1) Rolling(t.duration(week.movedMinutes.roundToInt()), Figure.large)
                    Text(t.headline(week), Modifier.padding(bottom = 20.dp), style = MaterialTheme.typography.titleLarge)
                    WeekRhythm(week.days.map { DayValue(it.day, it.moved) }, core.store.now.today())
                }
            }
        },
    ) {
        if (week == null) return@Screen
        if (week.empty) item { Empty(null, t[T.WeekEmpty]) }
        if (week.figures(ReportGroup.Training).isNotEmpty() || week.figures(ReportGroup.Movement).isNotEmpty()) item { Trained(week) { go.open(Route.Training) } }
        if (week.challenges.isNotEmpty()) item { Challenged(week, go) }
        week.figure(ReportKind.Sleep)?.let { item { Slept(week, it) { go.open(Route.Sleep) } } }
        if (week.figures(ReportGroup.Food).isNotEmpty()) item { Eaten(week) { go.open(Route.Food()) } }
        if (week.records.isNotEmpty() || week.milestones.isNotEmpty()) item {
            Part(Place.Night, t[T.WeekProud], null) {
                week.records.forEach { Line(it.name, t.record(it), t.recordBefore(it)) }
                week.milestones.forEach { Line(t.title(it), "") }
            }
        }
        if (!week.empty) item { SoftButton({ go.open(Route.Links) }, Modifier.padding(top = 20.dp)) { Text(t[T.LinksTitle]) } }
    }
    if (sharing && week != null) ShareWeek(week, social?.me != null, go) { sharing = false }
}

/** A card in the colour of the part of the app that it opens. */
@Composable
private fun Part(place: Place, title: String, onOpen: (() -> Unit)?, content: @Composable ColumnScope.() -> Unit) = Painted(place) {
    val touch = if (onOpen == null) Modifier else Modifier.clickable(role = Role.Button, onClick = onOpen)
    Column(Modifier.padding(top = 14.dp).fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).then(touch).background(LocalGround.current.field).padding(24.dp)) {
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        content()
    }
}

@Composable
private fun Before(figure: ReportFigure) {
    val t = LocalTexts.current
    figure.before?.let { Quiet(t.with(T.ReportBefore, t.figure(figure.kind, it))) }
}

@Composable
private fun Figures(figures: List<ReportFigure>) {
    val t = LocalTexts.current
    figures.forEachIndexed { index, f ->
        if (index > 0) Rule()
        Line(t.of(f.kind), t.figure(f.kind, f.value), f.before?.let { t.with(T.ReportBefore, t.figure(f.kind, it)) })
    }
}

@Composable
private fun Trained(week: Week, onOpen: () -> Unit) {
    val t = LocalTexts.current
    Part(Place.Training, t.of(ReportGroup.Training), onOpen) {
        val workouts = week.figure(ReportKind.Workouts)
        if (workouts != null) {
            Headline(t.workouts(workouts.value.toInt()), Modifier.padding(top = 4.dp), Figure.medium)
            Before(workouts)
        }
        if (week.planned > 0) Line(t[T.WeekPlanned], t.with(T.WeekOf, week.plannedDone, week.planned))
        Figures(week.figures(ReportGroup.Training).filter { it.kind != ReportKind.Workouts } + week.figures(ReportGroup.Movement))
    }
}

@Composable
private fun Challenged(week: Week, go: Navigator) {
    val t = LocalTexts.current
    Part(Place.Friends, t[T.Challenges], null) {
        Headline(t.with(T.WeekOf, week.challenges.sumOf { it.met }, week.challenges.sumOf { it.asked }), Modifier.padding(top = 4.dp), Figure.medium)
        week.challenges.forEachIndexed { index, it ->
            if (index > 0) Rule()
            Line(t.title(it.challenge), t.with(T.WeekOf, it.met, it.asked), onClick = { go.open(Route.Challenge(it.challenge.id)) })
        }
    }
}

@Composable
private fun Slept(week: Week, average: ReportFigure, onOpen: () -> Unit) {
    val t = LocalTexts.current
    Part(Place.Sky, t.of(ReportKind.Sleep), onOpen) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Headline(t.figure(average.kind, average.value), Modifier.padding(top = 4.dp), Figure.medium)
                Quiet(t.with(T.WeekGoal, t.duration(week.sleepGoalMinutes)))
                Before(average)
            }
            val nights = week.days.mapNotNull { it.asleepMinutes?.toDouble() }
            if (nights.size > 1) Box(Modifier.padding(start = 16.dp).width(116.dp)) { Bars(nights) }
        }
    }
}

@Composable
private fun Eaten(week: Week, onOpen: () -> Unit) {
    val t = LocalTexts.current
    Part(Place.Food, t.of(ReportGroup.Food), onOpen) { Figures(week.figures(ReportGroup.Food)) }
}

/** What friends get to see is chosen before anything leaves the phone. Sleep and food start switched off. */
@Composable
private fun ShareWeek(week: Week, friends: Boolean, go: Navigator, onDismiss: () -> Unit) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val context = LocalContext.current
    var shown by remember { mutableStateOf(week.parts.filter { it == WeekPart.Training || it == WeekPart.Challenges }.toSet()) }
    Sheet(onDismiss) {
        Column(Modifier.padding(horizontal = Edge).padding(bottom = 32.dp), Arrangement.spacedBy(14.dp)) {
            Headline(t[T.Share], style = MaterialTheme.typography.headlineSmall)
            Quiet(t[T.WeekShows])
            Choices(week.parts, { it in shown }, t::of) { shown = if (it in shown) shown - it else shown + it }
            val card = core.reports.weekCard(week, shown)
            t.text(card).takeIf { it.isNotEmpty() }?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
            if (friends) Go(t[T.WeekShare], { onDismiss(); go.open(Route.NewPost(week = week.from.toString(), parts = shown.joinToString(",") { it.name })) }, enabled = shown.isNotEmpty(), icon = R.drawable.ic_send)
            SoftButton({
                onDismiss()
                context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t.weekText(week, shown)), t[T.WeekTitle]))
            }, enabled = shown.isNotEmpty()) { Text(t[T.WeekSend]) }
        }
    }
}
