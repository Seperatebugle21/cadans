package app.cadans.android.ui.training

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.cadans.android.R
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalGround
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.Route
import app.cadans.android.ui.health.Bodies
import app.cadans.android.ui.health.Sides
import app.cadans.android.ui.health.of
import app.cadans.android.ui.live
import app.cadans.android.ui.parts.Choices
import app.cadans.android.ui.parts.DayLine
import app.cadans.android.ui.parts.Edge
import app.cadans.android.ui.parts.Effort
import app.cadans.android.ui.parts.Entry
import app.cadans.android.ui.parts.Field
import app.cadans.android.ui.parts.Flush
import app.cadans.android.ui.parts.Glyph
import app.cadans.android.ui.parts.Go
import app.cadans.android.ui.parts.NumberField
import app.cadans.android.ui.parts.PageWidth
import app.cadans.android.ui.parts.Panel
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Rule
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.Section
import app.cadans.android.ui.parts.SoftButton
import app.cadans.android.ui.parts.Stepper
import app.cadans.android.ui.parts.TextButton
import app.cadans.android.ui.parts.Tick
import app.cadans.android.ui.parts.rows
import app.cadans.app.LogDraft
import app.cadans.app.LogLine
import app.cadans.model.Routine
import app.cadans.model.Workout
import app.cadans.text.T
import app.cadans.text.about
import app.cadans.training.WorkLevel
import kotlinx.datetime.LocalDate

/** Stays while the phone puts the app away. */
private val drafts = Saver<LogDraft?, String>({ it?.asText().orEmpty() }, { text -> LogDraft.read(text) })

private class LogData(val routines: List<Routine>, val planned: Set<String>, val last: Map<String?, Workout>, val before: List<Workout>)

/**
 * Fills in a training afterwards. First what it was: a schedule, something new, only a name or one exercise. Then what
 * somebody really did, with everything filled in already as far as the app knows it.
 */
@Composable
fun LogScreen(go: Navigator, start: LocalDate?, workoutId: String?) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val haptics = LocalHapticFeedback.current
    var day by rememberSaveable(stateSaver = Saver({ it.toString() }, { LocalDate.parse(it) })) { mutableStateOf(start ?: core.store.now.today()) }
    var draft by rememberSaveable(stateSaver = drafts) { mutableStateOf(workoutId?.let(core.training::workout)?.let(core.logs::edit)) }
    var single by rememberSaveable { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    var opened by rememberSaveable { mutableStateOf<String?>(null) }
    var asking by remember { mutableStateOf<Workout?>(null) }
    val now = draft

    fun show(id: String) = go.replace(Route.WorkoutDetail(id, justFinished = true))

    fun save() {
        val finished = core.logs.save(now ?: return) ?: return
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        if (workoutId != null) go.back() else if (core.logs.offers(finished.workout)) asking = finished.workout else show(finished.workout.id)
    }

    fun begin(new: LogDraft) {
        draft = new
        // Without a number nobody can save it, so that one is open already.
        opened = new.lines.firstOrNull { !it.complete }?.id
    }
    BackHandler(now != null && workoutId == null) { draft = null }
    if (now == null) Choose(go, day, { day = it }, ::begin, { adding = true; begin(core.logs.blank(day)) }) { single = true }
    else Screen(t[if (workoutId != null) T.LogEdit else T.LogTitle], { if (workoutId != null) go.back() else draft = null }, bottom = {
        Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Edge, vertical = 10.dp), Alignment.Center) {
            Go(t[T.Save], ::save, Modifier.widthIn(max = PageWidth), enabled = core.logs.ready(now), icon = R.drawable.ic_check)
        }
    }) { editor(now, opened, { opened = it }, { adding = true }) { draft = it } }
    if (single) ExtraSheet(go, null, null, day, { single = false }, go::back)
    if (adding) ExercisePicker(t[T.AddExercise], { adding = false }) { exercise ->
        val line = core.logs.line(exercise)
        draft = (draft ?: core.logs.blank(day)).changed(line)
        opened = line.id
    }
    asking?.let { workout ->
        fun answer(keep: Boolean) {
            asking = null
            if (keep) core.logs.keep(workout)
            show(workout.id)
        }
        AlertDialog(
            onDismissRequest = { answer(false) },
            title = { Text(t[T.LogKeep]) },
            text = { Text(t.with(T.LogKeep_Body, workout.name)) },
            confirmButton = { TextButton({ answer(true) }) { Text(t[T.LogKeep_Yes]) } },
            dismissButton = { TextButton({ answer(false) }) { Text(t[T.LogKeep_No]) } },
        )
    }
}

@Composable
private fun Choose(go: Navigator, day: LocalDate, onDay: (LocalDate) -> Unit, onPick: (LogDraft) -> Unit, onNew: () -> Unit, onSingle: () -> Unit) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val data = live(also = day) { c ->
        val last = c.training.history().filter { it.routineId != null }.groupBy { it.routineId }.mapValues { (_, all) -> all.maxBy { it.startedAtMs } }
        LogData(c.logs.routines(day), c.training.planned(day, day).map { it.routine.id }.toSet(), last, c.logs.before())
    }
    Screen(t[T.LogTitle], go::back) {
        item { DayLine(t[T.LiftWhen], day, core.store.now.today(), onPick = onDay) }
        if (data == null) return@Screen
        if (data.routines.isNotEmpty()) {
            item { Section(t[T.LogRoutines]) { } }
            rows(data.routines, { it.id }) { routine ->
                val last = data.last[routine.id]?.let { t.with(T.LogLast, t.within(t.relative(core.store.now.dayOf(it.startedAtMs)))) }
                Entry(routine.name, listOfNotNull(t[T.LogPlanned].takeIf { routine.id in data.planned }, last).joinToString(" · ").ifEmpty { null }, R.drawable.ic_exercise) { onPick(core.logs.of(routine, day)) }
            }
        }
        item {
            Section(if (data.routines.isEmpty()) t[T.LogTrained] else t[T.LogOther]) {
                Entry(t[T.LogNew], t[T.LogNew_Body], R.drawable.ic_add, onClick = onNew)
                Rule()
                Entry(t[T.LogName], t[T.LogName_Body], R.drawable.ic_edit) { onPick(core.logs.blank(day)) }
                Rule()
                Entry(t[T.LogOne], t[T.LogOne_Body], R.drawable.ic_timer, onClick = onSingle)
            }
        }
        if (data.before.isNotEmpty()) {
            item { Section(t[T.LogBefore]) { } }
            rows(data.before, { it.id }) { workout -> Entry(workout.name, t.size(workout), R.drawable.ic_autorenew) { onPick(core.logs.again(workout, day)) } }
        }
    }
}

private fun LazyListScope.editor(draft: LogDraft, opened: String?, onOpen: (String?) -> Unit, onAdd: () -> Unit, onChange: (LogDraft) -> Unit) {
    item {
        val t = LocalTexts.current
        Column(Modifier.padding(bottom = 6.dp), Arrangement.spacedBy(8.dp)) {
            Field(draft.name, { onChange(draft.named(it.take(60))) }, Modifier.fillMaxWidth(), label = { Text(t[T.NameLabel]) }, singleLine = true)
            // A name goes with its muscles, for who does not want to fill in more.
            if (draft.lines.isEmpty()) {
                val names = live { it.logs.names() }.orEmpty()
                Choices(names, { it.name == draft.name }, { it.name }) { onChange(draft.copy(name = it.name, muscles = it.muscles)) }
            }
            DayLine(t[T.LiftWhen], draft.day, LocalCore.current.store.now.today()) { onChange(draft.on(it)) }
        }
    }
    if (draft.lines.size > 1) item { Quiet(LocalTexts.current[T.LogTick], Modifier.padding(vertical = 6.dp)) }
    rows(draft.lines, { it.id }) { line ->
        Done(line, line.id == opened, { onOpen(if (line.id == opened) null else line.id) }, { onChange(draft.without(line)) }) { onChange(draft.changed(it)) }
    }
    item {
        SoftButton(onAdd, Modifier.padding(top = 8.dp)) {
            Icon(painterResource(R.drawable.ic_add), null, Modifier.padding(end = 8.dp).size(20.dp))
            Text(LocalTexts.current[T.AddExercise])
        }
    }
    item { Muscles(draft, onChange) }
    item {
        val t = LocalTexts.current
        val guess = live(also = draft) { it.logs.minutes(draft) }
        Section(t[T.LogMinutes]) {
            NumberField(t[T.Minutes], draft.minutes?.toString().orEmpty(), { onChange(draft.lasting(it.take(3).toIntOrNull())) }, Modifier.fillMaxWidth(), whole = true, last = true)
            if (draft.minutes == null && guess != null) Quiet(t.with(T.LogGuess, t.duration(guess)), Modifier.padding(top = 8.dp))
        }
        Section(t[T.HowHard]) { Effort(draft.effort) { onChange(draft.rated(it)) } }
    }
}

/** The muscles: those of the exercises, or without exercises the ones that somebody taps. */
@Composable
private fun Muscles(draft: LogDraft, onChange: (LogDraft) -> Unit) {
    val t = LocalTexts.current
    val ground = LocalGround.current
    val work = live(also = draft) { it.muscles.work(it.logs.preview(draft)) }.orEmpty().associateBy { it.muscle }
    Section(t[if (draft.points) T.LogPoint else T.LogTrained]) {
        val room = Modifier.padding(vertical = 8.dp).widthIn(max = 460.dp).align(Alignment.CenterHorizontally)
        if (draft.points) {
            Bodies({ ground.of(WorkLevel.Heavy.takeIf { _ -> it in draft.muscles }) }, room, draft.muscles, t[T.LogPoint]) { onChange(draft.tapped(it)) }
            Sides()
            if (draft.muscles.isNotEmpty()) Quiet(t.with(T.LogPointedNow, draft.muscles.sorted().joinToString { t.of(it) }), Modifier.padding(top = 10.dp))
        } else {
            Bodies({ ground.of(work[it]?.level) }, room)
            Sides()
            Quiet(work.keys.joinToString { t.of(it) }, Modifier.padding(top = 10.dp))
        }
    }
}

/** One exercise: a tick for whether it was done, and the numbers, that open with a tap. */
@Composable
private fun Done(line: LogLine, open: Boolean, onOpen: () -> Unit, onRemove: () -> Unit, onChange: (LogLine) -> Unit) = Column(Modifier.animateContentSize()) {
    val t = LocalTexts.current
    Row(Modifier.fillMaxWidth().heightIn(min = 68.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(52.dp).clip(CircleShape).toggleable(line.on, role = Role.Checkbox) { onChange(line.ticked(it)) }.semantics { contentDescription = line.name }, contentAlignment = Alignment.Center) { Tick(line.on) }
        Row(Modifier.weight(1f).clickable(role = Role.Button, onClick = onOpen).heightIn(min = 68.dp).padding(start = 10.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(line.name, color = if (line.on) LocalGround.current.ink else LocalGround.current.quiet, style = MaterialTheme.typography.titleMedium)
                Quiet(t.about(line))
            }
            Glyph(if (open) R.drawable.ic_keyboard_arrow_up else R.drawable.ic_keyboard_arrow_down)
        }
    }
    if (open) Numbers(line, onRemove, onChange)
}

@Composable
private fun Numbers(line: LogLine, onRemove: () -> Unit, onChange: (LogLine) -> Unit) = Panel(Modifier.padding(bottom = 12.dp)) {
    val t = LocalTexts.current
    var each by rememberSaveable(line.id) { mutableStateOf(line.mixed) }
    Stepper(t[T.Sets], line.sets.size, 1..LogLine.MOST_SETS) { onChange(line.withSets(it)) }
    if (each) line.sets.forEachIndexed { index, set ->
        Quiet(t.with(T.LogSetNumber, index + 1), Modifier.padding(top = 10.dp, bottom = 4.dp))
        Fields("${line.id}:$index", line, line.count(set), set.weightKg, last = index == line.sets.lastIndex) { count, kg -> onChange(line.withSet(index, count, kg)) }
    } else Fields(line.id, line, line.count, line.kg, last = true) { count, kg -> onChange(line.withCount(count).withKg(kg)) }
    Flush({
        // Going back to one number for all takes that of the first set.
        if (each) line.sets.first().let { onChange(line.withCount(line.count(it)).withKg(it.weightKg)) }
        each = !each
    }, Modifier.padding(top = 4.dp)) { Text(t[if (each) T.LogSame else T.LogEach]) }
    Flush(onRemove) { Text(t.with(T.LogRemove, line.name)) }
}

/** What is typed stays as it is, also when it is not a number yet. */
@Composable
private fun Fields(key: String, line: LogLine, count: Int?, kg: Double?, last: Boolean, onChange: (Int?, Double?) -> Unit) {
    val t = LocalTexts.current
    var much by rememberSaveable(key) { mutableStateOf(count?.takeIf { it > 0 }?.toString().orEmpty()) }
    var weight by rememberSaveable(key) { mutableStateOf(kg?.takeIf { it > 0 }?.let { t.number(it, 2) }.orEmpty()) }
    fun tell() = onChange(much.toIntOrNull(), if (line.heavy) t.parse(weight) else kg)
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
        NumberField(t[if (line.timed) T.Seconds else T.RepsLong], much, { much = it.take(4); tell() }, Modifier.weight(1f), whole = true, last = last && !line.heavy)
        if (line.heavy) NumberField(t[T.ExtraKg], weight, { weight = it; tell() }, Modifier.weight(1f), last = last)
    }
}
