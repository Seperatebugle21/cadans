package app.cadans.android.ui.training

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import app.cadans.android.R
import app.cadans.android.camera.hasCamera
import app.cadans.android.ui.Figure
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalGround
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.Painted
import app.cadans.android.ui.Route
import app.cadans.android.ui.live
import app.cadans.android.ui.parts.Action
import app.cadans.android.ui.parts.Chart
import app.cadans.android.ui.parts.Confirm
import app.cadans.android.ui.parts.ExerciseFigure
import app.cadans.android.ui.parts.Fitted
import app.cadans.android.ui.parts.Go
import app.cadans.android.ui.parts.Headline
import app.cadans.android.ui.parts.Line
import app.cadans.android.ui.parts.NumberField
import app.cadans.android.ui.parts.Point
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Rolling
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.Section
import app.cadans.android.ui.parts.Sheet
import app.cadans.android.ui.parts.SoftButton
import app.cadans.android.ui.parts.rows
import app.cadans.android.workout.Sounds
import app.cadans.home.Place
import app.cadans.social.Move
import app.cadans.text.T
import app.cadans.training.Attempt
import app.cadans.training.Best
import kotlin.math.roundToInt

/** The records, two next to each other. */
@Composable
fun Bests(bests: List<Best>, go: Navigator) {
    val across = if (LocalDensity.current.fontScale > 1.3f) 1 else 2
    Column(Modifier.padding(top = 4.dp, bottom = 12.dp), Arrangement.spacedBy(12.dp)) {
        bests.chunked(across).forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), Arrangement.spacedBy(12.dp)) {
                row.forEach { best -> BestCard(best, Modifier.weight(1f).fillMaxHeight()) { go.open(Route.Best(best.move.name)) } }
            }
        }
    }
}

@Composable
private fun BestCard(best: Best, modifier: Modifier, onOpen: () -> Unit) = Painted(Place.Blush) {
    val t = LocalTexts.current
    val training = LocalCore.current.training
    val drawing = remember(best.exerciseId) { training.drawing(best) }
    val name = t.of(best.move)
    val record = best.best
    val note = if (record != null) t.date(record.day) else t[T.BestNone]
    val spoken = if (record != null) "${t.attempt(record)}, $note" else "$name, $note"
    Column(
        modifier.clip(MaterialTheme.shapes.extraLarge).clickable(role = Role.Button, onClick = onOpen).background(LocalGround.current.field).padding(18.dp)
            .clearAndSetSemantics { contentDescription = spoken; role = Role.Button; onClick { onOpen(); true } },
    ) {
        if (drawing != null) ExerciseFigure(drawing, Modifier.fillMaxWidth().height(84.dp))
        Spacer(Modifier.height(14.dp))
        Fitted(name, style = MaterialTheme.typography.titleMedium)
        Fitted(record?.let { t.score(best.move, it.value) } ?: "–", style = Figure.large)
        Quiet(note)
    }
}

/** Everything about one record: do it again, and every attempt so far. */
@Composable
fun BestScreen(go: Navigator, move: Move) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val haptics = LocalHapticFeedback.current
    val play = rememberSounds()
    val best = live(move) { it.training.best(move) } ?: return
    val drawing = remember(move) { core.training.drawing(best) }
    var watching by remember { mutableStateOf(false) }
    var timing by remember { mutableStateOf(false) }
    var filling by remember { mutableStateOf(false) }
    var broken by rememberSaveable { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Attempt?>(null) }
    val name = t.of(move)

    fun keep(value: Int, byCamera: Boolean) {
        watching = false
        timing = false
        filling = false
        broken = core.training.addAttempt(move, value, byCamera)
        if (broken) {
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            play(Sounds.Cue.Done)
        }
    }
    Screen(name, go::back) {
        // Somebody who lies down needs less height than somebody who stands.
        if (drawing != null) item { ExerciseFigure(drawing, Modifier.fillMaxWidth().padding(vertical = 12.dp).height(if (drawing.width > drawing.height) 120.dp else 200.dp)) }
        item {
            val record = best.best
            Column(Modifier.padding(bottom = 14.dp)) {
                Rolling(record?.let { t.score(move, it.value) } ?: "–", Figure.giant)
                val since = record?.let { t.dateLong(it.day) } ?: t[T.BestNone]
                Text(if (broken && record != null) t[T.BestNew] else since, style = MaterialTheme.typography.titleMedium)
            }
        }
        item {
            Column(Modifier.padding(bottom = 8.dp), Arrangement.spacedBy(10.dp)) {
                val camera = hasCamera()
                if (camera) Go(t[T.CountWithCamera], { broken = false; watching = true }, icon = R.drawable.ic_photo_camera)
                else if (move.seconds) Go(t[T.HoldTimer], { broken = false; timing = true }, icon = R.drawable.ic_timer)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (camera && move.seconds) SoftButton({ broken = false; timing = true }) { Text(t[T.BestTimer]) }
                    SoftButton({ broken = false; filling = true }) { Text(t[T.BestFill]) }
                }
            }
        }
        if (best.attempts.size > 1) item {
            Section(t[T.Progress]) {
                Chart(
                    best.attempts.asReversed().mapIndexed { i, a -> Point(i.toDouble(), t.date(a.day), a.value.toDouble()) },
                    { if (move.seconds) t.held(it.roundToInt()) else t.with(T.RepsCount, t.number(it, 0)) }, name,
                )
            }
        }
        if (best.attempts.isNotEmpty()) item { Section(t[T.BestAttempts]) { } }
        rows(best.attempts, { it.id }) { attempt ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Line(if (move.seconds) t.held(attempt.value) else t.with(T.RepsCount, attempt.value), t.relative(attempt.day), if (attempt.byCamera) t[T.BestByCamera] else null)
                }
                Action(R.drawable.ic_delete, "${t[T.Delete]}: ${t.attempt(attempt)}") { deleting = attempt }
            }
        }
    }
    val counted = best.counted
    if (watching && counted != null) CountDialog(name, counted, { watching = false }, { keep(it, true) })
    if (watching && move.seconds) PlankDialog(name, { watching = false }, { keep(it, true) })
    if (timing) HoldDialog(name, null, { timing = false }) { keep(it, false) }
    if (filling) FillIn(move, { filling = false }) { keep(it, false) }
    deleting?.let { attempt -> Confirm("${t[T.Delete]}: ${t.attempt(attempt)}", t[T.DiscardWorkoutBody], t[T.Delete], { deleting = null }) { core.training.deleteAttempt(attempt.id) } }
}

/** For somebody who counted it without the phone. */
@Composable
private fun FillIn(move: Move, onDismiss: () -> Unit, onSave: (Int) -> Unit) {
    val t = LocalTexts.current
    val most = LocalCore.current.training.most(move)
    var minutes by remember { mutableStateOf("") }
    var units by remember { mutableStateOf("") }
    val value = (minutes.toIntOrNull() ?: 0) * 60 + (units.toIntOrNull() ?: 0)
    Sheet(onDismiss) {
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp).navigationBarsPadding(), Arrangement.spacedBy(14.dp)) {
            Headline(t[if (move.seconds) T.BestHeld else T.BestReps], style = MaterialTheme.typography.headlineSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (move.seconds) NumberField(t[T.Minutes], minutes, { minutes = it.take(3) }, Modifier.weight(1f), whole = true)
                NumberField(t[if (move.seconds) T.Seconds else T.RepsLong], units, { units = it.take(4) }, Modifier.weight(1f), whole = true, last = true)
            }
            Go(t[T.Save], { onSave(value) }, enabled = value in 1..most, icon = R.drawable.ic_check)
        }
    }
}
