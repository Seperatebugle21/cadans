package app.cadans.android.ui.training

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cadans.android.R
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.parts.Action
import app.cadans.android.ui.parts.NumberField
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Rule
import app.cadans.android.ui.parts.Screen
import app.cadans.model.RepRange
import app.cadans.model.RoutineExercise
import app.cadans.text.T

@Composable
fun RoutineEditorScreen(go: Navigator, id: String?) {
    val core = LocalCore.current
    val t = LocalTexts.current
    var routine by remember { mutableStateOf(id?.let(core.training::routine) ?: core.training.newRoutine("")) }
    var adding by remember { mutableStateOf(false) }

    fun change(index: Int, exercise: RoutineExercise?) {
        val list = routine.exercises.toMutableList()
        if (exercise == null) list.removeAt(index) else list[index] = exercise
        routine = routine.copy(exercises = tidyGroups(list))
    }
    Screen(t[if (id == null) T.NewRoutine else T.Edit], go::back, actions = {
        TextButton({ core.training.saveRoutine(routine.copy(name = routine.name.trim())); go.back() }, enabled = routine.name.isNotBlank()) { Text(t[T.Save]) }
    }) {
        item { OutlinedTextField(routine.name, { routine = routine.copy(name = it) }, Modifier.fillMaxWidth().padding(bottom = 12.dp), label = { Text(t[T.RoutineName]) }, singleLine = true) }
        itemsIndexed(routine.exercises, key = { _, e -> e.id }) { index, exercise ->
            Column(Modifier.animateItem()) {
                if (index > 0) Rule()
                EditRow(
                    exercise, last = index == routine.exercises.lastIndex, first = index == 0,
                    linked = exercise.group != null && routine.exercises.getOrNull(index + 1)?.group == exercise.group,
                    onChange = { change(index, it) },
                    onMove = { by ->
                        val list = routine.exercises.toMutableList()
                        list.add(index + by, list.removeAt(index))
                        routine = routine.copy(exercises = tidyGroups(list))
                    },
                    onLink = { on -> routine = routine.copy(exercises = link(routine.exercises, index, on)) },
                )
            }
        }
        item { FilledTonalButton({ adding = true }, Modifier.padding(top = 12.dp)) { Text(t[T.AddExercise]) } }
    }
    if (adding) ExercisePicker(t[T.AddExercise], { adding = false }) { routine = routine.copy(exercises = routine.exercises + core.training.planned(it)) }
}

/** Joins the exercise with the next one, or cuts the superset after it. */
internal fun link(list: List<RoutineExercise>, index: Int, on: Boolean): List<RoutineExercise> {
    val next = list.getOrNull(index + 1) ?: return list
    val free = (list.mapNotNull { it.group }.maxOrNull() ?: 0) + 1
    val current = list[index]
    return if (on) {
        val group = current.group ?: next.group ?: free
        list.mapIndexed { i, e -> if (i == index || i == index + 1 || (next.group != null && e.group == next.group)) e.copy(group = group) else e }
    } else {
        tidyGroups(list.mapIndexed { i, e -> if (i > index && e.group == current.group) e.copy(group = free) else e })
    }
}

/** A group needs neighbours. One exercise alone is not a superset. */
internal fun tidyGroups(list: List<RoutineExercise>): List<RoutineExercise> {
    var number = 0
    return list.mapIndexed { i, e ->
        val before = list.getOrNull(i - 1)?.group
        val after = list.getOrNull(i + 1)?.group
        when {
            e.group == null || (before != e.group && after != e.group) -> e.copy(group = null)
            before != e.group -> e.copy(group = ++number)
            else -> e.copy(group = number)
        }
    }
}

@Composable
private fun EditRow(e: RoutineExercise, first: Boolean, last: Boolean, linked: Boolean, onChange: (RoutineExercise?) -> Unit, onMove: (Int) -> Unit, onLink: (Boolean) -> Unit) {
    val t = LocalTexts.current
    var menu by remember { mutableStateOf(false) }
    // The fields keep what was typed, also while it is not a valid number yet.
    var sets by remember(e.id) { mutableStateOf("${e.sets}") }
    var low by remember(e.id) { mutableStateOf("${e.reps.low}") }
    var high by remember(e.id) { mutableStateOf("${e.reps.high}") }
    var rest by remember(e.id) { mutableStateOf("${e.restSeconds}") }

    fun apply() {
        val from = low.toIntOrNull()?.takeIf { it in 1..100 } ?: return
        val to = high.toIntOrNull()?.takeIf { it in from..100 } ?: return
        onChange(e.copy(sets = sets.toIntOrNull()?.takeIf { it in 1..20 } ?: e.sets, reps = RepRange(from, to), restSeconds = rest.toIntOrNull()?.takeIf { it in 0..900 } ?: e.restSeconds))
    }
    val wrong = t[T.CheckNumber]
    val badReps = low.toIntOrNull().let { l -> l == null || l < 1 || (high.toIntOrNull() ?: 0) < l }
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
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberField(t[T.RepsFrom], low, { low = it; apply() }, Modifier.weight(1f), whole = true, error = wrong.takeIf { badReps })
            NumberField(t[T.RepsTo], high, { high = it; apply() }, Modifier.weight(1f), whole = true, error = wrong.takeIf { badReps }, last = true)
        }
    }
}

private operator fun IntRange.contains(value: Int?): Boolean = value != null && value in first..this.last
