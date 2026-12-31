package app.cadans.android.ui.training

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.platform.LocalDensity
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
import app.cadans.android.ui.parts.Celebration
import app.cadans.android.ui.parts.Confirm
import app.cadans.android.ui.parts.DayLine
import app.cadans.android.ui.parts.ExerciseFigure
import app.cadans.android.ui.parts.Fitted
import app.cadans.android.ui.parts.Go
import app.cadans.android.ui.parts.Headline
import app.cadans.android.ui.parts.Line
import app.cadans.android.ui.parts.NumberField
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Rolling
import app.cadans.android.ui.parts.Round
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.Section
import app.cadans.android.ui.parts.Sheet
import app.cadans.android.ui.parts.SoftButton
import app.cadans.android.ui.parts.rememberParty
import app.cadans.android.ui.parts.rows
import app.cadans.app.RecordCard
import app.cadans.app.RecordMark
import app.cadans.home.Place
import app.cadans.model.Exercise
import app.cadans.text.T
import app.cadans.text.about
import app.cadans.text.cheer
import app.cadans.text.mark
import app.cadans.text.score
import app.cadans.text.source

/** Records next to each other, as many as [across] says. */
@Composable
fun RecordRow(cards: List<RecordCard>, across: Int, go: Navigator) = Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).height(IntrinsicSize.Max), Arrangement.spacedBy(12.dp)) {
    cards.forEach { RecordTile(it, Modifier.weight(1f).fillMaxHeight()) { go.open(Route.Record(it.exerciseId)) } }
    repeat(across - cards.size) { Spacer(Modifier.weight(1f)) }
}

/** With large letters there is only room for one. */
@Composable
fun recordsAcross(): Int = if (LocalDensity.current.fontScale > 1.3f) 1 else 2

@Composable
private fun RecordTile(card: RecordCard, modifier: Modifier, onOpen: () -> Unit) = Painted(if (card.pinned) Place.Night else Place.Blush) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val ground = LocalGround.current
    val drawing = remember(card.exerciseId) { core.training.exercise(card.exerciseId)?.let(core.training::drawing) }
    val spoken = listOfNotNull(card.name, t.score(card), t.about(card), t[T.RecordPinned].takeIf { card.pinned }).joinToString()
    Box(modifier.clip(MaterialTheme.shapes.extraLarge).background(ground.field)) {
        Column(
            Modifier.fillMaxWidth().fillMaxHeight().clickable(role = Role.Button, onClick = onOpen).padding(18.dp)
                .clearAndSetSemantics { contentDescription = spoken; role = Role.Button; onClick { onOpen(); true } },
        ) {
            if (drawing != null) ExerciseFigure(drawing, Modifier.fillMaxWidth().height(84.dp).padding(end = 26.dp))
            Spacer(Modifier.heightIn(min = if (drawing == null) 40.dp else 14.dp).weight(1f))
            Fitted(card.name, style = MaterialTheme.typography.titleMedium)
            Fitted(t.score(card) ?: "–", style = Figure.large, lines = 1)
            Quiet(t.about(card))
        }
        Pin(card.exerciseId, card.name, card.pinned, Modifier.align(Alignment.TopEnd).padding(8.dp))
    }
}

/** Keeps a record on top, or lets it go again. */
@Composable
private fun Pin(exerciseId: String, name: String, on: Boolean, modifier: Modifier = Modifier) {
    val core = LocalCore.current
    val t = LocalTexts.current
    Round(if (on) R.drawable.ic_keep_filled else R.drawable.ic_keep, "${t[if (on) T.RecordUnpin else T.RecordPin]}: $name", { core.progress.pin(exerciseId, !on) }, modifier)
}

/** Everything about the record of one exercise: do it again, write one down, how it went, and every time so far. */
@Composable
fun RecordScreen(go: Navigator, id: String) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val exercise = remember(id) { core.training.exercise(id) }
    val move = remember(id) { core.training.bests().firstOrNull { it.exerciseId == id }?.move }
    val drawing = remember(id) { exercise?.let(core.training::drawing) }
    val data = live(id) { it.progress.records(id) } ?: return
    val party = rememberParty()
    val name = data.name.ifEmpty { exercise?.name.orEmpty() }
    var watching by remember { mutableStateOf(false) }
    var timing by remember { mutableStateOf(false) }
    var filling by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<RecordMark?>(null) }

    fun keep(value: Int, byCamera: Boolean) {
        watching = false
        timing = false
        if (move != null && core.training.addAttempt(move, value, byCamera)) core.progress.records(id).best?.let { party.begin(t.cheer(it)) }
    }
    Box {
        Screen(name, go::back, actions = {
            Action(if (data.pinned) R.drawable.ic_keep_filled else R.drawable.ic_keep, t[if (data.pinned) T.RecordUnpin else T.RecordPin]) { core.progress.pin(id, !data.pinned) }
        }) {
            // Somebody who lies down needs less height than somebody who stands.
            if (drawing != null) item { ExerciseFigure(drawing, Modifier.fillMaxWidth().padding(vertical = 12.dp).height(if (drawing.width > drawing.height) 120.dp else 200.dp)) }
            item {
                val best = data.best
                Column(Modifier.padding(bottom = 14.dp)) {
                    Rolling(best?.let(t::score) ?: "–", Figure.giant)
                    Text(best?.let(t::about) ?: t[T.BestNone], style = MaterialTheme.typography.titleMedium)
                    data.kinds.drop(1).forEach { Quiet("${t.of(it.kind)}: ${t.score(it)}") }
                }
            }
            item {
                Column(Modifier.padding(bottom = 8.dp), Arrangement.spacedBy(10.dp)) {
                    val camera = move != null && hasCamera()
                    val timer = move?.seconds == true
                    if (camera) Go(t[T.CountWithCamera], { watching = true }, icon = R.drawable.ic_photo_camera)
                    else if (timer) Go(t[T.HoldTimer], { timing = true }, icon = R.drawable.ic_timer)
                    else if (exercise != null) Go(t[T.LiftAdd], { filling = true }, icon = R.drawable.ic_add)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (camera && timer) SoftButton({ timing = true }) { Text(t[T.BestTimer]) }
                        if (exercise != null && (camera || timer)) SoftButton({ filling = true }) { Text(t[T.BestFill]) }
                        if (exercise != null) SoftButton({ go.open(Route.ExerciseDetail(id)) }) { Text(t[T.HowTo]) }
                    }
                }
            }
            if (data.marks.size > 1) item { Section(t[T.Progress]) { ExerciseLine(id) } }
            if (data.marks.isNotEmpty()) item { Section(t[T.RecordAll]) { } }
            rows(data.marks, { it.id }) { mark ->
                val workout = mark.workoutId
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Line(t.mark(mark), t.relative(mark.day), t.source(mark), onClick = if (workout != null) ({ go.open(Route.WorkoutDetail(workout)) }) else null) }
                    if (workout == null) Action(R.drawable.ic_delete, "${t[T.Delete]}: ${t.mark(mark)}") { deleting = mark }
                }
            }
        }
        Celebration(party)
    }
    val counted = move?.let { core.training.best(it).counted }
    if (watching && counted != null) CountDialog(name, counted, { watching = false }, { keep(it, true) })
    if (watching && move?.seconds == true) PlankDialog(name, { watching = false }, { keep(it, true) })
    if (timing) HoldDialog(name, null, { timing = false }) { keep(it, false) }
    if (filling && exercise != null) FillRecord(exercise, { filling = false }) { record ->
        filling = false
        if (record != null) party.begin(t.cheer(record))
    }
    deleting?.let { mark -> Confirm("${t[T.Delete]}: ${t.mark(mark)}", t[T.DiscardWorkoutBody], t[T.Delete], { deleting = null }) { core.progress.delete(mark) } }
}

/** A record that somebody writes down: a weight, how many times or how long, and when. [onSaved] hears which record it is, or null when it is not the best. */
@Composable
fun FillRecord(exercise: Exercise, onDismiss: () -> Unit, onSaved: (RecordCard?) -> Unit) {
    val t = LocalTexts.current
    val core = LocalCore.current
    val today = core.store.now.today()
    val now = remember(exercise.id) { core.progress.records(exercise.id).best }
    val weight = remember(exercise.id) { core.progress.isWeight(exercise) }
    var kg by rememberSaveable { mutableStateOf("") }
    var minutes by rememberSaveable { mutableStateOf("") }
    var units by rememberSaveable { mutableStateOf(if (weight) "1" else "") }
    var day by remember { mutableStateOf(today) }
    val lifted = t.parse(kg)
    val count = (if (exercise.timed) (minutes.toIntOrNull() ?: 0) * 60 else 0) + (units.toIntOrNull() ?: 0)
    Sheet(onDismiss) {
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp).navigationBarsPadding(), Arrangement.spacedBy(14.dp)) {
            Column {
                Headline(exercise.name, style = MaterialTheme.typography.headlineSmall)
                if (now != null) Quiet(t.with(T.LiftNow, listOfNotNull(t.score(now), t.about(now)).joinToString(" · ")))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (weight) NumberField("kg", kg, { kg = it }, Modifier.weight(1f))
                if (exercise.timed) NumberField(t[T.Minutes], minutes, { minutes = it.take(3) }, Modifier.weight(1f), whole = true)
                NumberField(t[if (exercise.timed) T.Seconds else T.RepsLong], units, { units = it.take(4) }, Modifier.weight(1f), whole = true, last = true)
            }
            DayLine(t[T.LiftWhen], day, today) { day = it }
            Go(t[T.Save], { onSaved(core.progress.fill(exercise, lifted, count, day)) }, enabled = core.progress.canFill(exercise, lifted.takeIf { weight }, count), icon = R.drawable.ic_check)
        }
    }
}
