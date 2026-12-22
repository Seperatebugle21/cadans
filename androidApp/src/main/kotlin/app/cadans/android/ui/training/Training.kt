package app.cadans.android.ui.training

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import app.cadans.android.R
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalGround
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.Night
import app.cadans.android.ui.Painted
import app.cadans.android.ui.Route
import app.cadans.android.ui.live
import app.cadans.android.ui.parts.Action
import app.cadans.android.ui.parts.Button
import app.cadans.android.ui.parts.Chart
import app.cadans.android.ui.parts.Confirm
import app.cadans.android.ui.parts.Edge
import app.cadans.android.ui.parts.Empty
import app.cadans.android.ui.parts.Entry
import app.cadans.android.ui.parts.Flush
import app.cadans.android.ui.parts.Go
import app.cadans.android.ui.parts.Headline
import app.cadans.android.ui.parts.Point
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Round
import app.cadans.android.ui.parts.Rule
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.Section
import app.cadans.android.ui.parts.SoftButton
import app.cadans.android.ui.parts.arrive
import app.cadans.android.ui.parts.grows
import app.cadans.android.ui.parts.rows
import app.cadans.app.WeekTotal
import app.cadans.home.Place
import app.cadans.model.Experience
import app.cadans.model.Routine
import app.cadans.model.Workout
import app.cadans.text.T
import app.cadans.training.TrainingPlan
import app.cadans.training.VolumeGuide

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
                Chart(data.weeks.mapIndexed { i, w -> Point(i.toDouble(), t.date(w.weekStart), w.workouts.toDouble()) }, { t.number(it) }, t[T.WorkoutsPerWeek], bars = true)
            }
            Entry(t[T.MuscleVolumeTitle]) { go.open(Route.Muscles) }
        }
    }) {
        if (data == null) return@Screen
        item {
            Column(Modifier.padding(bottom = 8.dp), Arrangement.spacedBy(10.dp)) {
                val next = data.next
                if (data.active != null) Go(t[T.ResumeWorkout], { go.open(Route.ActiveWorkout) })
                else if (next != null) {
                    Go("${t[T.StartWorkout]}: ${next.name}", { begin(next) })
                    SoftButton({ begin(null) }) { Text(t[T.EmptyWorkout]) }
                } else Go(t[T.EmptyWorkout], { begin(null) })
            }
        }
        item {
            Section(t[T.Routines], trailing = { Round(R.drawable.ic_add, t[T.NewRoutine], { go.open(Route.RoutineEditor()) }) }) {
                if (data.routines.isEmpty()) Empty(null, t[T.NoRoutinesBody], t[T.MakePlan]) { go.open(Route.Plan) }
            }
        }
        if (data.routines.isNotEmpty()) item {
            // The cards run off both edges of the screen, so it is clear that there are more.
            Row(
                Modifier.layout { measurable, constraints ->
                    val more = Edge.roundToPx()
                    val placed = measurable.measure(constraints.copy(minWidth = 0, maxWidth = constraints.maxWidth + 2 * more))
                    layout(constraints.maxWidth, placed.height) { placed.place(-more, 0) }
                }.horizontalScroll(rememberScrollState()).padding(horizontal = Edge).height(IntrinsicSize.Max),
                Arrangement.spacedBy(12.dp),
            ) {
                data.routines.forEachIndexed { index, routine -> RoutineCard(routine, index, routine.id == data.next?.id, go, canStart = data.active == null) { begin(routine) } }
            }
        }
        if (data.routines.isNotEmpty()) item { Flush({ go.open(Route.Plan) }, Modifier.padding(top = 8.dp)) { Text(t[T.MakePlan]) } }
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

/** A routine as a card that springs open. The next one is the bright one. */
@Composable
private fun RoutineCard(routine: Routine, index: Int, next: Boolean, go: Navigator, canStart: Boolean, onStart: () -> Unit) {
    val core = LocalCore.current
    val t = LocalTexts.current
    var menu by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val key = "routine-${routine.id}"
    Painted(if (next) Place.Night else Place.Blush) {
        val ground = LocalGround.current
        Column(
            Modifier.arrive(index + 3, 90.dp).width(248.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.35f)).fillMaxHeight().heightIn(min = 268.dp).clickable(role = Role.Button) { go.open(Route.RoutineEditor(routine.id), key) }
                .grows(key).clip(MaterialTheme.shapes.extraLarge).background(ground.field).padding(22.dp),
        ) {
            Headline(routine.name, style = MaterialTheme.typography.headlineMedium)
            Quiet(routine.exercises.take(4).joinToString { it.name }.ifEmpty { t.with(T.ExerciseCount, 0) }, Modifier.padding(top = 6.dp, bottom = 16.dp))
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (canStart) Round(R.drawable.ic_play_arrow, "${t[T.StartWorkout]}: ${routine.name}", onStart, strong = true)
                Spacer(Modifier.weight(1f))
                Box {
                    Round(R.drawable.ic_more_vert, "${t[T.More]}: ${routine.name}", { menu = true })
                    DropdownMenu(menu, { menu = false }) {
                        DropdownMenuItem({ Text(t[T.Edit]) }, { menu = false; go.open(Route.RoutineEditor(routine.id)) })
                        DropdownMenuItem({ Text(t[T.DuplicateRoutine]) }, { menu = false; core.training.duplicateRoutine(routine.id, t.with(T.CopyName, routine.name)) })
                        DropdownMenuItem({ Text(t[T.Delete]) }, { menu = false; deleting = true })
                    }
                }
            }
        }
    }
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
                    SoftButton({ core.training.acceptPlan(plan, false); go.back() }) { Text(t[T.KeepRoutines]) }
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
