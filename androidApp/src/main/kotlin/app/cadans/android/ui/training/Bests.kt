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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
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
import androidx.compose.ui.res.painterResource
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
import app.cadans.android.ui.parts.DayLine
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
import app.cadans.model.Exercise
import app.cadans.social.Move
import app.cadans.text.ChartScale
import app.cadans.text.T
import app.cadans.training.Attempt
import app.cadans.training.Best
import app.cadans.training.Drawing
import app.cadans.training.LiftBest
import app.cadans.training.LiftMark
import kotlin.math.roundToInt

/** The records, two next to each other. After those that are counted come the weights that somebody wrote down. */
@Composable
fun Bests(bests: List<Best>, lifts: List<LiftBest>, go: Navigator) {
    val t = LocalTexts.current
    val training = LocalCore.current.training
    val across = if (LocalDensity.current.fontScale > 1.3f) 1 else 2
    var picking by remember { mutableStateOf(false) }
    var lifting by remember { mutableStateOf<Exercise?>(null) }
    val cards: List<@Composable (Modifier) -> Unit> = bests.map { best ->
        @Composable { modifier: Modifier ->
            val record = best.best
            val name = t.of(best.move)
            val note = if (record != null) t.date(record.day) else t[T.BestNone]
            BestCard(name, record?.let { t.score(best.move, it.value) }, note, remember(best.exerciseId) { training.drawing(best) }, modifier, if (record != null) "${t.attempt(record)}, $note" else "$name, $note") { go.open(Route.Best(best.move.name)) }
        }
    } + lifts.map { lift ->
        @Composable { modifier: Modifier ->
            val record = lift.best
            val score = record?.let { t.kg(it.kg) }
            val note = record?.let { (if (it.reps == 1) "" else "× ${it.reps} · ") + t.date(it.day) }.orEmpty()
            BestCard(lift.name, score, note, remember(lift.exerciseId) { training.exercise(lift.exerciseId)?.let(training::drawing) }, modifier, listOfNotNull(lift.name, score, note).joinToString()) { go.open(Route.Lift(lift.exerciseId)) }
        }
    }
    Column(Modifier.padding(top = 4.dp, bottom = 12.dp), Arrangement.spacedBy(12.dp)) {
        cards.chunked(across).forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), Arrangement.spacedBy(12.dp)) {
                row.forEach { card -> card(Modifier.weight(1f).fillMaxHeight()) }
                if (row.size < across) Spacer(Modifier.weight(1f))
            }
        }
        SoftButton({ picking = true }) {
            Icon(painterResource(R.drawable.ic_add), null, Modifier.padding(end = 8.dp).size(20.dp))
            Text(t[T.LiftAdd])
        }
    }
    if (picking) ExercisePicker(t[T.LiftWhich], { picking = false }) { lifting = it }
    lifting?.let { exercise -> FillLift(exercise, { lifting = null }) { lifting = null; go.open(Route.Lift(exercise.id)) } }
}

@Composable
private fun BestCard(name: String, score: String?, note: String, drawing: Drawing?, modifier: Modifier, spoken: String, onOpen: () -> Unit) = Painted(Place.Blush) {
    Column(
        modifier.clip(MaterialTheme.shapes.extraLarge).clickable(role = Role.Button, onClick = onOpen).background(LocalGround.current.field).padding(18.dp)
            .clearAndSetSemantics { contentDescription = spoken; role = Role.Button; onClick { onOpen(); true } },
    ) {
        if (drawing != null) ExerciseFigure(drawing, Modifier.fillMaxWidth().height(84.dp))
        Spacer(Modifier.heightIn(min = 14.dp).weight(1f))
        Fitted(name, style = MaterialTheme.typography.titleMedium)
        Fitted(score ?: "–", style = Figure.large, lines = 1)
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
                    { if (move.seconds) t.held(it.roundToInt()) else t.with(T.RepsCount, t.number(it, 0)) }, name, scale = if (move.seconds) ChartScale.Seconds else ChartScale.Whole,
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

/** Everything about the heaviest weight of one exercise: how it grew, and a new one. */
@Composable
fun LiftScreen(go: Navigator, id: String) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val exercise = remember(id) { core.training.exercise(id) }
    val lift = live(id) { Known(it.training.lift(id)) }?.lift
    val drawing = remember(id) { exercise?.let(core.training::drawing) }
    var filling by remember { mutableStateOf(false) }
    var broken by rememberSaveable { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<LiftMark?>(null) }
    Screen(lift?.name ?: exercise?.name.orEmpty(), go::back) {
        if (drawing != null) item { ExerciseFigure(drawing, Modifier.fillMaxWidth().padding(vertical = 12.dp).height(if (drawing.width > drawing.height) 120.dp else 200.dp)) }
        val best = lift?.best
        if (best != null) item {
            Column(Modifier.padding(bottom = 14.dp)) {
                Rolling(t.kg(best.kg), Figure.giant)
                val since = listOfNotNull(if (best.reps == 1) null else t.with(T.RepsCount, best.reps), t.dateLong(best.day)).joinToString(" · ")
                Text(if (broken) t[T.BestNew] else since, style = MaterialTheme.typography.titleMedium)
                t.oneRep(best)?.let { Quiet(it) }
            }
        }
        item {
            Column(Modifier.padding(bottom = 8.dp), Arrangement.spacedBy(10.dp)) {
                if (exercise != null) {
                    Go(t[T.LiftAdd], { broken = false; filling = true }, icon = R.drawable.ic_add)
                    SoftButton({ go.open(Route.ExerciseDetail(id)) }) { Text(t[T.HowTo]) }
                }
            }
        }
        if (lift == null) return@Screen
        if (lift.marks.size > 1) item {
            Section(t[T.Progress]) { Chart(lift.marks.asReversed().mapIndexed { i, m -> Point(i.toDouble(), t.date(m.day), m.kg) }, { t.kg(it) }, lift.name, scale = ChartScale.Tenths) }
        }
        item { Section(t[T.LiftAll]) { } }
        rows(lift.marks, { it.id ?: "${it.atMs}" }) { mark ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Line(t.lift(mark.kg, mark.reps), t.relative(mark.day), if (mark.id == null) t[T.LiftTrained] else null) }
                if (mark.id != null) Action(R.drawable.ic_delete, "${t[T.Delete]}: ${t.lift(mark.kg, mark.reps)}") { deleting = mark }
            }
        }
    }
    if (filling && exercise != null) FillLift(exercise, { filling = false }) { filling = false; broken = it }
    deleting?.let { mark -> Confirm("${t[T.Delete]}: ${t.lift(mark.kg, mark.reps)}", t[T.DiscardWorkoutBody], t[T.Delete], { deleting = null }) { mark.id?.let(core.training::deleteLift) } }
}

private class Known(val lift: LiftBest?)

/** The weight, how many times, and when. [onSaved] hears whether it is a new record. */
@Composable
private fun FillLift(exercise: Exercise, onDismiss: () -> Unit, onSaved: (Boolean) -> Unit) {
    val t = LocalTexts.current
    val core = LocalCore.current
    val haptics = LocalHapticFeedback.current
    val play = rememberSounds()
    val today = core.store.now.today()
    val now = remember(exercise.id) { core.training.lift(exercise.id)?.best }
    var kg by rememberSaveable { mutableStateOf("") }
    var reps by rememberSaveable { mutableStateOf("1") }
    var day by remember { mutableStateOf(today) }
    val weight = t.parse(kg)
    val count = reps.toIntOrNull()
    Sheet(onDismiss) {
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp).navigationBarsPadding(), Arrangement.spacedBy(14.dp)) {
            Column {
                Headline(exercise.name, style = MaterialTheme.typography.headlineSmall)
                if (now != null) Quiet(t.with(T.LiftNow, t.lift(now.kg, now.reps)))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NumberField("kg", kg, { kg = it }, Modifier.weight(1f))
                NumberField(t[T.RepsLong], reps, { reps = it.take(3) }, Modifier.weight(1f), whole = true, last = true)
            }
            DayLine(t[T.LiftWhen], day, today) { day = it }
            Go(t[T.Save], {
                val record = core.training.addLift(exercise, weight ?: 0.0, count ?: 0, day)
                if (record) {
                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                    play(Sounds.Cue.Done)
                }
                onSaved(record)
            }, enabled = core.training.canLift(weight, count), icon = R.drawable.ic_check)
        }
    }
}
