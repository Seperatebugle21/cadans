package app.cadans.android.ui.training

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import app.cadans.android.R
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalDomains
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.Route
import app.cadans.android.ui.live
import app.cadans.android.ui.parts.Action
import app.cadans.android.ui.parts.Chart
import app.cadans.android.ui.parts.Confirm
import app.cadans.android.ui.parts.Empty
import app.cadans.android.ui.parts.Entry
import app.cadans.android.ui.parts.Flush
import app.cadans.android.ui.parts.Point
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Rule
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.Section
import app.cadans.android.ui.parts.rows
import app.cadans.app.WeekTotal
import app.cadans.model.Routine
import app.cadans.model.Workout
import app.cadans.text.T
import app.cadans.training.TrainingPlan

private data class TrainingData(val active: Workout?, val routines: List<Routine>, val next: Routine?, val weeks: List<WeekTotal>, val history: List<Workout>)

@Composable
fun TrainingScreen(go: Navigator) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val data = live { TrainingData(it.training.activeWorkout(), it.training.routines(), it.training.nextRoutine(), it.training.weeks(12), it.training.history()) }
    var all by remember { mutableStateOf(false) }

    fun begin(routine: Routine?) {
        if (core.training.activeWorkout() == null) core.training.start(routine, routine?.name ?: t[T.WorkoutDefaultName])
        go.open(Route.ActiveWorkout)
    }
    Screen(t[T.TabTraining], actions = {
        Action(R.drawable.ic_menu_book, t[T.ExerciseLibrary]) { go.open(Route.Exercises) }
    }, trail = {
        if (data != null) {
            if (data.history.isNotEmpty()) Section(t[T.WorkoutsPerWeek]) {
                Chart(
                    data.weeks.mapIndexed { i, w -> Point(i.toDouble(), t.date(w.weekStart), w.workouts.toDouble()) },
                    LocalDomains.current.train, { t.number(it) }, t[T.WorkoutsPerWeek], bars = true,
                )
            }
            Entry(t[T.MuscleVolumeTitle], icon = R.drawable.ic_sports_gymnastics, tint = LocalDomains.current.train) { go.open(Route.Muscles) }
        }
    }) {
        if (data == null) return@Screen
        item {
            FlowRow(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (data.active != null) {
                    Button({ go.open(Route.ActiveWorkout) }, colors = ButtonDefaults.buttonColors(LocalDomains.current.live, LocalDomains.current.onLive)) { Text(t[T.ResumeWorkout]) }
                } else {
                    data.next?.let { next -> Button({ begin(next) }) { Text("${t[T.StartWorkout]}: ${next.name}") } }
                    OutlinedButton({ begin(null) }) { Text(t[T.EmptyWorkout]) }
                }
            }
        }
        item {
            Section(t[T.Routines], trailing = { IconButton({ go.open(Route.RoutineEditor()) }) { Icon(painterResource(R.drawable.ic_add), t[T.NewRoutine]) } }) {
                if (data.routines.isEmpty()) Empty(null, t[T.NoRoutinesBody], t[T.MakePlan]) { go.open(Route.Plan) }
                data.routines.forEachIndexed { index, routine ->
                    if (index > 0) Rule()
                    RoutineRow(routine, go, canStart = data.active == null) { begin(routine) }
                }
                if (data.routines.isNotEmpty()) Flush({ go.open(Route.Plan) }) { Text(t[T.MakePlan]) }
            }
        }
        item { Section(t[T.History]) { if (data.history.isEmpty()) Quiet(t[T.NoHistoryBody]) } }
        rows(if (all) data.history else data.history.take(8), { it.id }) { workout -> HistoryRow(workout) { go.open(Route.WorkoutDetail(workout.id)) } }
        if (!all && data.history.size > 8) item { Flush({ all = true }) { Text(t[T.All]) } }
    }
}

@Composable
private fun HistoryRow(workout: Workout, onClick: () -> Unit) {
    val t = LocalTexts.current
    val day = LocalCore.current.store.now.dayOf(workout.startedAtMs)
    Entry(workout.name, listOf(t.relative(day), t.duration(workout.minutes), t.with(T.SetCount, workout.workingSets)).joinToString(" · "), onClick = onClick)
}

@Composable
private fun RoutineRow(routine: Routine, go: Navigator, canStart: Boolean, onStart: () -> Unit) {
    val core = LocalCore.current
    val t = LocalTexts.current
    var menu by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    Entry(routine.name, routine.exercises.joinToString { it.name }.ifEmpty { t.with(T.ExerciseCount, 0) }, trailing = {
        androidx.compose.foundation.layout.Row {
            if (canStart) IconButton(onStart) { Icon(painterResource(R.drawable.ic_play_arrow), "${t[T.StartWorkout]}: ${routine.name}", tint = MaterialTheme.colorScheme.primary) }
            IconButton({ menu = true }) { Icon(painterResource(R.drawable.ic_more_vert), "${t[T.More]}: ${routine.name}") }
            DropdownMenu(menu, { menu = false }) {
                DropdownMenuItem({ Text(t[T.Edit]) }, { menu = false; go.open(Route.RoutineEditor(routine.id)) })
                DropdownMenuItem({ Text(t[T.DuplicateRoutine]) }, { menu = false; core.training.duplicateRoutine(routine.id, t.with(T.CopyName, routine.name)) })
                DropdownMenuItem({ Text(t[T.Delete]) }, { menu = false; deleting = true })
            }
        }
    }) { go.open(Route.RoutineEditor(routine.id)) }
    if (deleting) Confirm("${t[T.Delete]}: ${routine.name}", t[T.DiscardWorkoutBody], t[T.Delete], { deleting = false }) { core.training.deleteRoutine(routine.id) }
}

@Composable
fun PlanPreview(plan: TrainingPlan) {
    val t = LocalTexts.current
    plan.routines.forEachIndexed { index, routine ->
        if (index > 0) Rule()
        Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(routine.name, style = MaterialTheme.typography.titleMedium)
            routine.exercises.forEach { Quiet("${it.name}, ${t.plan(it)}") }
        }
    }
}

@Composable
fun PlanScreen(go: Navigator) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val plan = remember { core.training.proposePlan(t[T.PlanTitle], t::planDay) }
    val existing = remember { core.training.routines().isNotEmpty() }
    Screen(t[T.PlanTitle], go::back) {
        item { Quiet(t[T.PlanBody]) }
        if (plan == null) return@Screen
        item { PlanPreview(plan) }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (existing) {
                    Button({ core.training.acceptPlan(plan, true); go.back() }) { Text(t[T.ReplaceRoutines]) }
                    FilledTonalButton({ core.training.acceptPlan(plan, false); go.back() }) { Text(t[T.KeepRoutines]) }
                } else {
                    Button({ core.training.acceptPlan(plan, false); go.back() }) { Text(t[T.UsePlan]) }
                }
            }
        }
    }
}

@Composable
fun MusclesScreen(go: Navigator) {
    val t = LocalTexts.current
    val data = live { core -> core.training.muscleVolume(core.store.now.today()) to (core.profiles.profile()?.experience ?: app.cadans.model.Experience.Beginner) }
    Screen(t[T.MuscleVolumeTitle], go::back) {
        val (volumes, experience) = data ?: return@Screen
        val range = app.cadans.training.VolumeGuide.range(experience)
        item { Quiet(t.with(T.MuscleVolumeBody, range.first, range.last), Modifier.padding(bottom = 12.dp)) }
        rows(volumes.sortedByDescending { it.sets }, { it.muscle }) { volume -> RangeBar(t.of(volume.muscle), volume.sets, range, t.with(T.SetCount, t.number(volume.sets, 1)), t.of(volume.verdict)) }
    }
}
