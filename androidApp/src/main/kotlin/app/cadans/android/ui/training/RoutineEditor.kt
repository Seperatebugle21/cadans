package app.cadans.android.ui.training

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.cadans.android.R
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalGround
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.onboarding.Toggle
import app.cadans.android.ui.parts.Action
import app.cadans.android.ui.parts.Choices
import app.cadans.android.ui.parts.DayLine
import app.cadans.android.ui.parts.Field
import app.cadans.android.ui.parts.NumberField
import app.cadans.android.ui.parts.Panel
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Rule
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.SoftButton
import app.cadans.android.ui.parts.Stepper
import app.cadans.android.ui.parts.TextButton
import app.cadans.android.ui.parts.clockOf
import app.cadans.android.ui.parts.settle
import app.cadans.android.ui.settings.rememberReminderSwitch
import app.cadans.android.workout.Rest
import app.cadans.app.Reminder
import app.cadans.model.RepRange
import app.cadans.model.Repeat
import app.cadans.model.RoutineExercise
import app.cadans.model.Schedule
import app.cadans.model.repeat
import app.cadans.text.T
import app.cadans.training.Supersets
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

@Composable
fun RoutineEditorScreen(go: Navigator, id: String?) {
    val core = LocalCore.current
    val t = LocalTexts.current
    var routine by remember { mutableStateOf(id?.let(core.training::routine) ?: core.training.newRoutine("")) }
    var adding by remember { mutableStateOf(false) }
    val reminders = rememberReminderSwitch(Reminder.Training)
    // Whoever chooses days for the first time gets the reminder along with it, and can switch it off here.
    var remind by remember { mutableStateOf(reminders.on || !core.training.hasSchedule()) }

    fun save() {
        core.training.saveRoutine(routine.copy(name = routine.name.trim(), schedule = routine.schedule?.takeIf { !it.isEmpty }))
        if (routine.schedule?.isEmpty != false || remind == reminders.on) go.back() else reminders.set(remind, go::back)
    }

    fun change(index: Int, exercise: RoutineExercise?) {
        val list = routine.exercises.toMutableList()
        if (exercise == null) list.removeAt(index) else list[index] = exercise
        routine = routine.copy(exercises = Supersets.tidy(list))
    }
    Screen(t[if (id == null) T.NewRoutine else T.Edit], go::back, actions = {
        TextButton(::save, enabled = routine.name.isNotBlank()) { Text(t[T.Save]) }
    }) {
        item { Field(routine.name, { routine = routine.copy(name = it) }, Modifier.fillMaxWidth().padding(bottom = 12.dp), label = { Text(t[T.RoutineName]) }, singleLine = true) }
        item { When(routine.schedule, core.store.now.today(), remind, reminders.minute, { remind = it }) { routine = routine.copy(schedule = it) } }
        itemsIndexed(routine.exercises, key = { _, e -> e.id }) { index, exercise ->
            Column(Modifier.animateItem()) {
                if (index > 0) Rule()
                EditRow(
                    exercise, last = index == routine.exercises.lastIndex, first = index == 0,
                    linked = Supersets.linked(routine.exercises, index),
                    onChange = { change(index, it) },
                    onMove = { by -> routine = routine.copy(exercises = Supersets.move(routine.exercises, index, by)) },
                    onLink = { on -> routine = routine.copy(exercises = Supersets.link(routine.exercises, index, on)) },
                )
            }
        }
        item { SoftButton({ adding = true }, Modifier.padding(top = 12.dp)) { Text(t[T.AddExercise]) } }
    }
    if (adding) ExercisePicker(t[T.AddExercise], { adding = false }) { routine = routine.copy(exercises = routine.exercises + core.training.planned(it)) }
}

/** On which days a routine comes back, and whether the phone may say so. */
@Composable
private fun When(schedule: Schedule?, today: LocalDate, remind: Boolean, minute: Int, onRemind: (Boolean) -> Unit, onChange: (Schedule?) -> Unit) {
    val core = LocalCore.current
    val t = LocalTexts.current
    Panel(Modifier.padding(bottom = 12.dp).animateContentSize()) {
        Text(t[T.RoutineWhen], Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        Choices(Repeat.entries, { it == schedule.repeat }, t::of) { if (it != schedule.repeat) onChange(core.training.schedule(it)) }
        if (schedule == null) return@Panel
        val every = schedule.everyDays
        if (every == null) {
            WeekChoice({ it in schedule.weekdays }) { onChange(core.training.toggle(schedule, it)) }
        } else {
            Stepper(t[T.RepeatDays], every, 1..30) { onChange(schedule.copy(everyDays = it)) }
            DayLine(t[T.RepeatFrom], maxOf(schedule.from, today), today.plus(60, DateTimeUnit.DAY), today) { onChange(schedule.copy(from = it)) }
        }
        if (!schedule.isEmpty) Toggle(t[T.RemindOpen], t.with(T.RemindAt, clockOf(minute)).takeIf { remind }, remind) { onRemind(!remind) }
    }
}

/** The seven days of the week as buttons. With [full] no other day can be added. */
@Composable
fun WeekChoice(isOn: (Int) -> Boolean, full: Boolean = false, onPick: (Int) -> Unit) {
    val t = LocalTexts.current
    Column(Modifier.padding(vertical = 8.dp), Arrangement.spacedBy(6.dp)) {
        for (days in listOf(1..4, 5..7)) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (day in days) DayChoice(t.weekdayShort(day), t.weekday(day), isOn(day), !full || isOn(day), Modifier.weight(1f)) { onPick(day) }
            // The weekend gets days as wide as the others.
            repeat(4 - days.count()) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun DayChoice(short: String, name: String, on: Boolean, enabled: Boolean, modifier: Modifier, onPick: () -> Unit) {
    val ground = LocalGround.current
    val back by animateColorAsState(if (on) ground.action else ground.panel, settle(), label = "day")
    Box(
        modifier.alpha(if (enabled) 1f else 0.45f).clip(CircleShape).toggleable(on, enabled, Role.Checkbox) { onPick() }.background(back).defaultMinSize(48.dp, 48.dp).padding(horizontal = 6.dp).semantics { contentDescription = name },
        contentAlignment = Alignment.Center,
    ) { Text(short, Modifier.clearAndSetSemantics { }, color = if (on) ground.onAction else ground.ink, style = MaterialTheme.typography.labelLarge) }
}

@Composable
private fun EditRow(e: RoutineExercise, first: Boolean, last: Boolean, linked: Boolean, onChange: (RoutineExercise?) -> Unit, onMove: (Int) -> Unit, onLink: (Boolean) -> Unit) {
    val core = LocalCore.current
    val t = LocalTexts.current
    var menu by remember { mutableStateOf(false) }
    // The fields keep what was typed, also while it is not a valid number yet.
    var sets by remember(e.id) { mutableStateOf("${e.sets}") }
    val timed = e.timed == true
    var low by remember(e.id, timed) { mutableStateOf("${e.reps.low}") }
    var high by remember(e.id, timed) { mutableStateOf("${e.reps.high}") }
    var rest by remember(e.id) { mutableStateOf("${e.restSeconds}") }

    val most = if (timed) 3600 else 100

    fun apply() {
        val from = low.toIntOrNull()?.takeIf { it in 1..most } ?: return
        val to = high.toIntOrNull()?.takeIf { it in from..most } ?: return
        onChange(e.copy(sets = sets.toIntOrNull()?.takeIf { it in 1..20 } ?: e.sets, reps = RepRange(from, to), restSeconds = rest.toIntOrNull()?.takeIf { it in 0..900 } ?: e.restSeconds))
    }
    val wrong = t[T.CheckNumber]
    val badReps = low.toIntOrNull().let { l -> l == null || l < 1 || high.toIntOrNull() !in l..most }
    Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(e.name, style = MaterialTheme.typography.titleMedium)
                if (e.group != null) Quiet(t[T.Superset])
            }
            Action(R.drawable.ic_more_vert, "${t[T.More]}: ${e.name}") { menu = true }
            DropdownMenu(menu, { menu = false }) {
                if (!first) DropdownMenuItem({ Text(t[T.MoveUp]) }, { menu = false; onMove(-1) })
                if (!last) DropdownMenuItem({ Text(t[T.MoveDown]) }, { menu = false; onMove(1) })
                if (!last) DropdownMenuItem({ Text(t[if (linked) T.LeaveSuperset else T.SupersetWithNext]) }, { menu = false; onLink(!linked) })
                DropdownMenuItem({ Text(t[T.RemoveExercise]) }, { menu = false; onChange(null) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberField(t[T.Sets], sets, { sets = it; apply() }, Modifier.weight(1f), whole = true, error = wrong.takeIf { sets.toIntOrNull() !in 1..20 })
            NumberField(t[T.Rest], rest, { rest = it; apply() }, Modifier.weight(1f), "s", whole = true)
        }
        CountIn(timed) { onChange(core.training.counted(e, it)) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val unit = "s".takeIf { timed }
            NumberField(t[if (timed) T.SecondsFrom else T.RepsFrom], low, { low = it; apply() }, Modifier.weight(1f), unit, whole = true, error = wrong.takeIf { badReps })
            NumberField(t[T.RepsTo], high, { high = it; apply() }, Modifier.weight(1f), unit, whole = true, error = wrong.takeIf { badReps }, last = true)
        }
    }
}

private operator fun IntRange.contains(value: Int?): Boolean = value != null && value in first..this.last
