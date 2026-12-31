package app.cadans.android.ui.training

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.cadans.android.R
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.Route
import app.cadans.android.ui.live
import app.cadans.android.ui.onboarding.Label
import app.cadans.android.ui.onboarding.Toggle
import app.cadans.android.ui.parts.Action
import app.cadans.android.ui.parts.Button
import app.cadans.android.ui.parts.Chart
import app.cadans.android.ui.parts.Choices
import app.cadans.android.ui.parts.Confirm
import app.cadans.android.ui.parts.Entry
import app.cadans.android.ui.parts.ExercisePicture
import app.cadans.android.ui.parts.Field
import app.cadans.android.ui.parts.Glyph
import app.cadans.android.ui.parts.Line
import app.cadans.android.ui.parts.Point
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Rule
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.Section
import app.cadans.android.ui.parts.Segments
import app.cadans.android.ui.parts.SoftButton
import app.cadans.android.ui.parts.TextButton
import app.cadans.android.ui.parts.rows
import app.cadans.model.Equipment
import app.cadans.model.Exercise
import app.cadans.model.Muscle
import app.cadans.text.ChartScale
import app.cadans.text.T
import kotlin.math.roundToInt

@Composable
fun ExercisesScreen(go: Navigator) {
    val t = LocalTexts.current
    ExerciseSearch(t[T.ExerciseLibrary], go::back) { go.open(Route.ExerciseDetail(it.id)) }
}

/** The same search on top of a workout or routine. */
@Composable
fun ExercisePicker(title: String, onDismiss: () -> Unit, onPick: (Exercise) -> Unit) {
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface { ExerciseSearch(title, onDismiss) { onPick(it); onDismiss() } }
    }
}

@Composable
private fun ExerciseSearch(title: String, onBack: () -> Unit, onPick: (Exercise) -> Unit) {
    val t = LocalTexts.current
    var text by rememberSaveable { mutableStateOf("") }
    var muscle by rememberSaveable { mutableStateOf<Muscle?>(null) }
    var equipment by rememberSaveable { mutableStateOf<Equipment?>(null) }
    var creating by remember { mutableStateOf(false) }
    val found = live(text, muscle, equipment) { it.training.findExercises(text, muscle, equipment) }
    Screen(title, onBack, actions = { Action(R.drawable.ic_add, t[T.NewExercise]) { creating = true } }) {
        item {
            Field(text, { text = it }, Modifier.fillMaxWidth(), placeholder = { Text(t[T.Search]) }, leadingIcon = { Glyph(R.drawable.ic_search) }, singleLine = true)
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterMenu(t[T.MainMuscles], muscle, Muscle.entries, t::of) { muscle = it }
                FilterMenu(t[T.EquipmentLabel], equipment, Equipment.entries, t::of) { equipment = it }
            }
        }
        if (found == null) return@Screen
        item { Quiet(t.with(T.ExerciseCount, found.size), Modifier.padding(vertical = 4.dp)) }
        if (found.isEmpty() && text.isNotBlank()) item { Entry(t.with(T.CreateNamed, text.trim()), icon = R.drawable.ic_add) { creating = true } }
        rows(found, { it.id }) { exercise ->
            Entry(exercise.name, listOfNotNull(exercise.primary.joinToString { t.of(it) }, exercise.equipment?.let(t::of)).joinToString(" · ")) { onPick(exercise) }
        }
    }
    if (creating) CreateExercise(text.trim(), { creating = false }) { creating = false; onPick(it) }
}

@Composable
private fun <V> FilterMenu(label: String, value: V?, options: List<V>, name: (V) -> String, onPick: (V?) -> Unit) {
    val t = LocalTexts.current
    var open by remember { mutableStateOf(false) }
    Column {
        val content = @Composable {
            Text(value?.let(name) ?: label)
            Glyph(R.drawable.ic_keyboard_arrow_down, modifier = Modifier.padding(start = 6.dp))
        }
        if (value != null) Button({ open = true }) { content() } else SoftButton({ open = true }) { content() }
        DropdownMenu(open, { open = false }) {
            DropdownMenuItem({ Text(t[T.All]) }, { onPick(null); open = false })
            options.forEach { DropdownMenuItem({ Text(name(it)) }, { onPick(it); open = false }) }
        }
    }
}

@Composable
private fun CreateExercise(initial: String, onDismiss: () -> Unit, onCreated: (Exercise) -> Unit) {
    val core = LocalCore.current
    val t = LocalTexts.current
    var name by remember { mutableStateOf(initial) }
    var equipment by remember { mutableStateOf<Equipment?>(Equipment.Bodyweight) }
    var primary by remember { mutableStateOf(emptySet<Muscle>()) }
    var compound by remember { mutableStateOf(false) }
    var timed by remember { mutableStateOf(false) }
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface {
            Screen(t[T.NewExercise], onDismiss, actions = {
                TextButton({ onCreated(core.training.createExercise(name.trim(), equipment, primary.toList(), emptyList(), compound, timed)) }, enabled = name.isNotBlank() && primary.isNotEmpty()) { Text(t[T.Save]) }
            }) {
                item { Field(name, { name = it }, Modifier.fillMaxWidth(), label = { Text(t[T.NameLabel]) }, singleLine = true) }
                item { Label(T.MainMuscles); Choices(Muscle.entries, { it in primary }, t::of) { primary = if (it in primary) primary - it else primary + it } }
                item { Label(T.EquipmentLabel); Choices(Equipment.entries, { it == equipment }, t::of) { equipment = it } }
                item { Label(T.CountIn); CountIn(timed) { timed = it } }
                item { Toggle(t[T.CompoundLabel], null, compound) { compound = !compound } }
            }
        }
    }
}

/** Repetitions or seconds. */
@Composable
fun CountIn(timed: Boolean, onPick: (Boolean) -> Unit) {
    val t = LocalTexts.current
    Segments(listOf(false, true), timed, { t[if (it) T.Seconds else T.RepsLong] }) { if (it != timed) onPick(it) }
}

@Composable
fun ExerciseScreen(go: Navigator, id: String) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val data = live(id) { c -> Triple(c.training.exercise(id), c.training.progress(id), c.training.alternatives(id).take(6)) } ?: return
    val exercise = data.first ?: return
    val drawing = remember(id) { core.training.drawing(exercise) }
    var deleting by remember { mutableStateOf(false) }
    Screen(exercise.name, go::back, actions = { if (exercise.custom) Action(R.drawable.ic_delete, t[T.Delete]) { deleting = true } }) {
        if (drawing != null) item { ExercisePicture(exercise, drawing) }
        item {
            Section(t[T.Technique]) {
                val guide = remember(id, t) { core.training.guide(exercise) }
                if (guide != null) {
                    Text(guide.how, style = MaterialTheme.typography.bodyLarge)
                    Text("${t[T.WatchOut]}: ${guide.watch}", Modifier.padding(top = 10.dp), style = MaterialTheme.typography.titleSmall)
                } else t.cues(exercise.movement).forEach { cue -> Text("•  $cue", Modifier.padding(vertical = 4.dp), style = MaterialTheme.typography.bodyLarge) }
                Quiet(t[T.CueSafety], Modifier.padding(top = 8.dp))
            }
        }
        item { Box(Modifier.padding(top = 14.dp)) { AddExtra(go, exercise) } }
        val points = data.second
        val ofMax = points.any { it.estimatedMaxKg != null }
        val ofTime = !ofMax && points.lastOrNull()?.topSeconds != null
        val ofReps = !ofMax && !ofTime && points.any { it.topReps != null }
        if (ofMax || ofReps || ofTime) item {
            Section(t[if (ofMax) T.Record_EstimatedMax else if (ofTime) T.Record_LongestHold else T.Record_MostReps]) {
                Chart(
                    points.map { p -> Point(p.day.toEpochDays().toDouble(), t.date(p.day), if (ofMax) p.estimatedMaxKg else (if (ofTime) p.topSeconds else p.topReps)?.toDouble()) }.filter { it.value != null },
                    { if (ofMax) t.kg(it) else if (ofTime) t.held(it.roundToInt()) else t.with(T.RepsCount, t.number(it)) }, t[T.Progress],
                    scale = if (ofMax) ChartScale.Tenths else if (ofTime) ChartScale.Seconds else ChartScale.Whole,
                )
                if (ofMax) Quiet(t[T.EstimatedMaxNote], Modifier.padding(top = 8.dp))
                Entry(t[T.Records], t[T.RecordAll], R.drawable.ic_trophy) { go.open(Route.Record(id)) }
            }
        }
        item {
            Line(t[T.MainMuscles], exercise.primary.joinToString { t.of(it) })
            if (exercise.secondary.isNotEmpty()) { Rule(); Line(t[T.AlsoWorks], exercise.secondary.joinToString { t.of(it) }) }
            exercise.equipment?.let { Rule(); Line(t[T.EquipmentLabel], t.of(it)) }
        }
        if (exercise.custom) item { Section(t[T.CountIn]) { CountIn(exercise.timed) { core.training.count(exercise, it) } } }
        if (data.third.isNotEmpty()) item { Section(t[T.Alternatives]) { } }
        rows(data.third, { it.id }) { Entry(it.name, it.equipment?.let(t::of)) { go.open(Route.ExerciseDetail(it.id)) } }
    }
    if (deleting) Confirm("${t[T.Delete]}: ${exercise.name}", t[T.DiscardWorkoutBody], t[T.Delete], { deleting = false }) { core.training.deleteExercise(id); go.back() }
}
