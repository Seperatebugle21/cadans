package app.cadans.android.ui.training

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.cadans.android.R
import app.cadans.android.camera.hasCamera
import app.cadans.android.ui.Figure
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalDomains
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.Route
import app.cadans.android.ui.parts.Action
import app.cadans.android.ui.parts.Choices
import app.cadans.android.ui.parts.Confirm
import app.cadans.android.ui.parts.Effort
import app.cadans.android.ui.parts.Entry
import app.cadans.android.ui.parts.Flush
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Rule
import app.cadans.android.ui.parts.Screen
import app.cadans.android.workout.RestTimer
import app.cadans.android.workout.WorkoutService
import app.cadans.model.Exercise
import app.cadans.model.SetEntry
import app.cadans.model.SetKind
import app.cadans.model.Workout
import app.cadans.model.WorkoutExercise
import app.cadans.text.T
import app.cadans.training.CountedJoint
import app.cadans.training.Counting
import app.cadans.training.Strength
import app.cadans.training.WorkoutSteps
import kotlinx.coroutines.delay

@Composable
fun WorkoutScreen(go: Navigator) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val context = LocalContext.current
    // Typing changes this copy at once. Every change is also stored, so a crash loses nothing.
    var workout by remember { mutableStateOf(core.training.activeWorkout()) }
    var adding by remember { mutableStateOf(false) }
    var finishing by remember { mutableStateOf(false) }
    var discarding by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { WorkoutService.start(context) }
    LaunchedEffect(Unit) {
        if (workout == null) return@LaunchedEffect go.back()
        if (Build.VERSION.SDK_INT >= 33) ask.launch(Manifest.permission.POST_NOTIFICATIONS) else WorkoutService.start(context)
    }
    val current = workout ?: return

    fun save(new: Workout) {
        workout = new
        core.training.saveWorkout(new)
    }

    fun change(index: Int, exercise: WorkoutExercise?) {
        val list = current.exercises.toMutableList()
        if (exercise == null) list.removeAt(index) else list[index] = exercise
        save(current.copy(exercises = list))
    }
    Screen(
        current.name, go::back,
        actions = {
            Elapsed(current.startedAtMs)
            TextButton({ finishing = true }) { Text(t[T.Done]) }
            Action(R.drawable.ic_more_vert, t[T.More]) { menu = true }
            DropdownMenu(menu, { menu = false }) { DropdownMenuItem({ Text(t[T.DiscardWorkout]) }, { menu = false; discarding = true }) }
        },
        bottom = { RestBar() },
    ) {
        itemsIndexed(current.exercises, key = { _, e -> e.id }) { index, exercise ->
            Column(Modifier.animateItem()) {
                if (index > 0) Rule()
                ExerciseBlock(
                    exercise, go,
                    onChange = { change(index, it) },
                    onDone = { set -> RestTimer.start(WorkoutSteps.restAfter(current, index), WorkoutSteps.nextUp(current, index, set.id)) },
                )
            }
        }
        item { FilledTonalButton({ adding = true }, Modifier.padding(top = 16.dp).fillMaxWidth().heightIn(min = 48.dp)) { Text(t[T.AddExercise]) } }
    }
    if (adding) ExercisePicker(t[T.AddExercise], { adding = false }) { save(current.copy(exercises = current.exercises + core.training.added(it))) }
    if (discarding) Confirm(t[T.DiscardWorkout], t[T.DiscardWorkoutBody], t[T.DiscardWorkout], { discarding = false }) {
        RestTimer.stop()
        core.training.discard(current.id)
        go.back()
    }
    if (finishing) FinishSheet(current, { finishing = false }) { effort, note ->
        finishing = false
        RestTimer.stop()
        val finished = core.training.finish(current.copy(note = note.trim()), effort)
        if (finished == null) go.back() else go.replace(Route.WorkoutDetail(finished.workout.id, justFinished = true))
    }
}

@Composable
private fun Elapsed(sinceMs: Long) {
    val core = LocalCore.current
    var now by remember { mutableLongStateOf(core.store.now.ms()) }
    LaunchedEffect(sinceMs) {
        while (true) {
            now = core.store.now.ms()
            delay(1000)
        }
    }
    Text(LocalTexts.current.clock(((now - sinceMs) / 1000).toInt()), style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"))
}

@Composable
private fun RestBar() {
    val t = LocalTexts.current
    val rest = RestTimer.rest.collectAsStateWithLifecycle().value ?: return
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(rest) {
        while (rest.secondsLeft(now) > 0) {
            now = System.currentTimeMillis()
            delay(200)
        }
    }
    val live = LocalDomains.current
    Surface(color = live.live, contentColor = live.onLive) {
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(t.clock(rest.secondsLeft(now)), Modifier.semantics { contentDescription = t[T.Rest] }, style = Figure.medium)
            Text(rest.next?.let { t.with(T.RestNext, it) } ?: "", Modifier.weight(1f).padding(horizontal = 12.dp), maxLines = 2, style = MaterialTheme.typography.bodyMedium)
            TextButton({ RestTimer.extend(30) }) { Text(t[T.AddThirtySeconds], color = live.onLive) }
            TextButton({ RestTimer.stop() }) { Text(t[T.SkipRest], color = live.onLive) }
        }
    }
}

@Composable
private fun ExerciseBlock(entry: WorkoutExercise, go: Navigator, onChange: (WorkoutExercise?) -> Unit, onDone: (SetEntry) -> Unit) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val exercise = remember(entry.exerciseId) { core.training.exercise(entry.exerciseId) }
    val before = remember(entry.exerciseId) { core.training.lastSets(entry.exerciseId) }
    val counting = WorkoutSteps.counting(exercise, entry.sets + before)
    var menu by remember { mutableStateOf(false) }
    var swapping by remember { mutableStateOf(false) }
    var watching by remember { mutableStateOf(false) }
    val joint = if (counting != Counting.Time && hasCamera()) CountedJoint.of(exercise) else null
    val open = entry.sets.firstOrNull { !it.done }
    var editing by remember { mutableStateOf<SetEntry?>(null) }

    fun change(set: SetEntry) = onChange(entry.copy(sets = entry.sets.map { if (it.id == set.id) set else it }))

    Column(Modifier.padding(top = 16.dp, bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).clip(MaterialTheme.shapes.small).clickable { go.open(Route.ExerciseDetail(entry.exerciseId)) }.padding(vertical = 4.dp)) {
                Text(entry.name, style = MaterialTheme.typography.titleMedium)
                if (entry.group != null) Quiet(t[T.Superset])
            }
            Action(R.drawable.ic_more_vert, "${t[T.More]}: ${entry.name}") { menu = true }
            DropdownMenu(menu, { menu = false }) {
                if (joint != null && open != null) DropdownMenuItem({ Text(t[T.CountWithCamera]) }, { menu = false; watching = true })
                DropdownMenuItem({ Text(t[T.SwapExercise]) }, { menu = false; swapping = true })
                if (WorkoutSteps.warmupTarget(entry) != null) DropdownMenuItem({ Text(t[T.AddWarmup]) }, { menu = false; onChange(core.training.withWarmup(entry)) })
                DropdownMenuItem({ Text(t[T.RemoveExercise]) }, { menu = false; onChange(null) })
            }
        }
        WorkoutSteps.barLoad(exercise, entry)?.let { kg ->
            val (plates, rest) = Strength.plates(kg)
            Quiet(t.plates(plates, rest))
        }
        Header(counting)
        val marks = WorkoutSteps.marks(entry.sets)
        entry.sets.forEachIndexed { index, set ->
            SetRow(set, marks[index], before.getOrNull(index), counting, onChange = ::change, onOpen = { editing = set }) {
                val done = set.copy(done = !set.done)
                change(done)
                if (done.done && done.kind != SetKind.Warmup) onDone(done)
            }
        }
        Flush({ onChange(entry.copy(sets = entry.sets + core.training.newSet(entry.sets.lastOrNull()))) }) { Text(t[T.AddSet]) }
    }
    if (watching && joint != null && open != null) CountDialog(entry.name, joint, { watching = false }, { reps -> watching = false; change(open.copy(reps = reps)) })
    if (swapping) SwapSheet(entry, { swapping = false }) { new ->
        swapping = false
        onChange(core.training.swapped(entry, new))
    }
    editing?.let { set ->
        SetSheet(set, { editing = null }, { change(it); editing = it }) { onChange(entry.copy(sets = entry.sets.filter { it.id != set.id })); editing = null }
    }
}

private val NUMBER = 44.dp
private val CHECK = 52.dp

@Composable
private fun Header(counting: Counting) {
    val t = LocalTexts.current
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        @Composable
        fun head(text: String, modifier: Modifier) = Text(text, modifier, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        Spacer(Modifier.width(NUMBER))
        head(t[T.Previous], Modifier.weight(1.1f))
        if (counting == Counting.WeightAndReps) head(t[T.WeightKg], Modifier.weight(1f))
        head(t[if (counting == Counting.Time) T.Seconds else T.Reps], Modifier.weight(1f))
        Spacer(Modifier.width(CHECK))
    }
}

@Composable
private fun SetRow(set: SetEntry, mark: String, before: SetEntry?, counting: Counting, onChange: (SetEntry) -> Unit, onOpen: () -> Unit, onCheck: () -> Unit) {
    val t = LocalTexts.current
    val haptics = LocalHapticFeedback.current
    val train = LocalDomains.current.train
    val back by animateColorAsState(if (set.done) train.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface, label = "done")
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp).clip(MaterialTheme.shapes.small).background(back).height(IntrinsicSize.Min).heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(NUMBER).heightIn(min = 48.dp).fillMaxHeight().clickable(role = Role.Button, onClick = onOpen).semantics { contentDescription = "${t[T.SetKindLabel]}: ${t.of(set.kind)}, ${t.with(T.SetLabel, mark)}" }, contentAlignment = Alignment.Center) {
            val sign = when (set.kind) { SetKind.Drop -> "↓"; SetKind.Failure -> "!"; else -> "" }
            Text("$mark$sign", style = MaterialTheme.typography.titleMedium, color = if (set.kind == SetKind.Warmup) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
        }
        Text(before?.let(t::set) ?: "–", Modifier.weight(1.1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (counting == Counting.WeightAndReps) Cell("${t[T.WeightKg]}, ${t.with(T.SetLabel, mark)}", set.weightKg?.let { t.number(it, 2) } ?: "", set.id, Modifier.weight(1f), decimals = true) { onChange(set.copy(weightKg = t.parse(it))) }
        if (counting == Counting.Time) Cell("${t[T.Seconds]}, ${t.with(T.SetLabel, mark)}", set.seconds?.toString() ?: "", set.id, Modifier.weight(1f)) { onChange(set.copy(seconds = it.toIntOrNull())) }
        else Cell("${t[T.Reps]}, ${t.with(T.SetLabel, mark)}", set.reps?.toString() ?: "", set.id, Modifier.weight(1f)) { onChange(set.copy(reps = it.toIntOrNull())) }
        val ready = WorkoutSteps.canCheck(set, counting)
        Box(
            Modifier.width(CHECK).heightIn(min = 48.dp).fillMaxHeight().toggleable(set.done, enabled = ready, role = Role.Checkbox) {
                haptics.performHapticFeedback(if (it) HapticFeedbackType.Confirm else HapticFeedbackType.ToggleOff)
                onCheck()
            }.semantics { contentDescription = t.with(T.MarkDone, mark) },
            contentAlignment = Alignment.Center,
        ) {
            val shape = MaterialTheme.shapes.small
            Box(Modifier.size(32.dp).clip(shape).background(if (set.done) train else MaterialTheme.colorScheme.surface.copy(alpha = 0f)).border(2.dp, if (set.done) train else MaterialTheme.colorScheme.outline.copy(alpha = if (ready) 1f else 0.4f), shape), contentAlignment = Alignment.Center) {
                if (set.done) Icon(painterResource(R.drawable.ic_check), null, Modifier.size(20.dp), MaterialTheme.colorScheme.surface)
            }
        }
    }
}

/** A number in the table. Tapping it selects everything, so typing replaces the old value. */
@Composable
private fun Cell(label: String, value: String, key: String, modifier: Modifier, decimals: Boolean = false, onChange: (String) -> Unit) {
    val state = remember(key) { TextFieldState(value) }
    LaunchedEffect(value) {
        // Follow changes from outside, such as another set type, without fighting the person who is typing "82,".
        val typed = state.text.toString().replace(',', '.').toDoubleOrNull()
        if (typed != value.replace(',', '.').toDoubleOrNull()) state.edit { replace(0, length, value) }
    }
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    LaunchedEffect(focused) { if (focused) state.edit { selection = TextRange(0, length) } }
    BasicTextField(
        state,
        modifier.padding(horizontal = 4.dp, vertical = 4.dp).semantics { contentDescription = label },
        inputTransformation = {
            if (length > 6 || asCharSequence().any { !it.isDigit() && !(decimals && it in ",.") }) revertAllChanges() else onChange(asCharSequence().toString())
        },
        lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = MaterialTheme.typography.titleMedium.copy(color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center, fontFeatureSettings = "tnum"),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(keyboardType = if (decimals) KeyboardType.Decimal else KeyboardType.Number, imeAction = ImeAction.Next),
        interactionSource = source,
        decorator = { inner ->
            Box(Modifier.heightIn(min = 44.dp).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(horizontal = 6.dp), contentAlignment = Alignment.Center) { inner() }
        },
    )
}

@Composable
private fun SetSheet(set: SetEntry, onDismiss: () -> Unit, onChange: (SetEntry) -> Unit, onRemove: () -> Unit) {
    val t = LocalTexts.current
    ModalBottomSheet(onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(t[T.SetKindLabel], style = MaterialTheme.typography.titleMedium)
            Choices(SetKind.entries, { it == set.kind }, t::of) { onChange(set.copy(kind = it)) }
            Text(t[T.RirLabel], style = MaterialTheme.typography.titleMedium)
            Choices((0..5).toList(), { it == set.rir }, { if (it == 5) "5+" else "$it" }) { onChange(set.copy(rir = if (set.rir == it) null else it)) }
            Flush(onRemove) { Text(t[T.RemoveSet], color = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
private fun SwapSheet(entry: WorkoutExercise, onDismiss: () -> Unit, onPick: (Exercise) -> Unit) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val options = remember { core.training.alternatives(entry.exerciseId).take(6) }
    var searching by remember { mutableStateOf(options.isEmpty()) }
    if (searching) return ExercisePicker(t[T.SwapExercise], onDismiss, onPick)
    ModalBottomSheet(onDismiss) {
        Column(Modifier.padding(horizontal = 8.dp).padding(bottom = 24.dp)) {
            Text(t[T.Alternatives], Modifier.padding(horizontal = 16.dp, vertical = 8.dp), style = MaterialTheme.typography.titleMedium)
            options.forEach { Entry(it.name, it.equipment?.let(t::of), trailing = { }) { onPick(it) } }
            TextButton({ searching = true }, Modifier.padding(horizontal = 8.dp)) { Text(t[T.Search]) }
        }
    }
}

@Composable
private fun FinishSheet(workout: Workout, onDismiss: () -> Unit, onFinish: (Int, String) -> Unit) {
    val t = LocalTexts.current
    var effort by remember { mutableStateOf(workout.effort ?: 6) }
    var note by remember { mutableStateOf(workout.note) }
    val open = WorkoutSteps.openSets(workout)
    ModalBottomSheet(onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(t[T.HowHard], style = MaterialTheme.typography.headlineSmall)
            Effort(effort) { effort = it }
            OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth(), label = { Text(t[T.NoteLabel]) })
            if (open > 0) Quiet(t.with(T.FinishOpenSets, open))
            Button({ onFinish(effort, note) }, Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(t[T.FinishWorkout]) }
        }
    }
}
