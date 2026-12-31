package app.cadans.android.ui.training

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.cadans.android.R
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.Route
import app.cadans.android.ui.live
import app.cadans.android.ui.parts.Choices
import app.cadans.android.ui.parts.Entry
import app.cadans.android.ui.parts.Flush
import app.cadans.android.ui.parts.Go
import app.cadans.android.ui.parts.Line
import app.cadans.android.ui.parts.Panel
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Rule
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.Section
import app.cadans.android.ui.parts.SoftButton
import app.cadans.android.ui.parts.rows
import app.cadans.app.DayTraining
import app.cadans.model.Muscle
import app.cadans.text.T
import app.cadans.training.PlannedState
import kotlinx.datetime.LocalDate

/** Everything of one day of this week: the training with its exercises, the challenges and the goals. */
@Composable
fun DayScreen(go: Navigator, day: LocalDate) {
    val core = LocalCore.current
    val t = LocalTexts.current
    var shown by rememberSaveable { mutableStateOf(day.toString()) }
    val chosen = LocalDate.parse(shown)
    var muscle by rememberSaveable { mutableStateOf<Muscle?>(null) }
    val plan = live(also = shown) { it.dayPlan(chosen) }
    val work = live(also = shown) { it.muscles.work(chosen, chosen) }

    fun show(day: LocalDate) {
        shown = day.toString()
        muscle = null
    }
    Screen(t.title(chosen), go::back) {
        item { WeekOfDays(chosen, chosen, ::show, ::show) }
        if (plan == null || work == null) return@Screen
        t.about(plan).takeIf { it.isNotEmpty() }?.let { text -> item { Text(text, Modifier.padding(top = 16.dp), style = MaterialTheme.typography.titleMedium) } }
        plan.trainings.forEach { training -> item(key = training.planned.routine.id) { TrainingOfDay(training, core.store.now.today(), go, ::show) } }
        if (plan.challenges.isNotEmpty()) {
            item { Section(t[T.Challenges]) {} }
            rows(plan.challenges, { it.challenge.id }) { Entry(t.title(it.challenge), t.about(it), R.drawable.ic_trophy) { go.open(Route.Challenge(it.challenge.id)) } }
        }
        if (plan.others.isNotEmpty() || plan.activities.isNotEmpty() || plan.extras.isNotEmpty()) item {
            Section(t[T.DayAlso]) {
                plan.others.forEach { Entry(it.name, t.size(it)) { go.open(Route.WorkoutDetail(it.id)) } }
                plan.activities.forEach { Line(t.of(it.type), t.duration(it.minutes)) }
                plan.extras.forEach { ExtraRow(it, null, go) }
            }
        }
        // What is still to come cannot be done yet.
        if (chosen <= core.store.now.today()) item(key = "add $shown") { Box(Modifier.padding(top = 14.dp)) { Trained(go, chosen) } }
        if (work.isNotEmpty()) item(key = "muscles $shown") {
            Section(t[T.Map_Day]) {
                WorkMap(work, muscle) { muscle = if (muscle == it) null else it }
                Flush({ go.open(Route.Muscles(MuscleView.Recovery.name)) }, Modifier.padding(top = 6.dp)) { Text(t[T.Map_All]) }
            }
        }
        item {
            Section(t[T.DayGoals]) {
                plan.target.energyKcal?.let { Line(t[T.TabFood], t.kcal(it.toDouble()), plan.target.proteinG?.let { g -> "${t[T.Nutrient_Protein]} $g g" }) }
                Line(t[T.Card_Water], "${t.number(plan.target.waterMl.toDouble())} ml")
                Line(t[T.Card_Sleep], t.duration(plan.sleepGoalMinutes))
            }
        }
    }
}

@Composable
private fun TrainingOfDay(training: DayTraining, now: LocalDate, go: Navigator, onMoved: (LocalDate) -> Unit) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val routine = training.planned.routine
    val done = training.workout
    val day = training.planned.day
    val today = day == now
    Section(routine.name) {
        Quiet(t.about(training), Modifier.padding(bottom = 4.dp))
        if (training.planned.state == PlannedState.Missed) AnotherDay(routine.id, day, onMoved)
        routine.exercises.forEachIndexed { index, exercise ->
            if (index > 0) Rule()
            // An own exercise can be gone from the library while the routine still has it. Then there is nothing to open.
            val known = remember(exercise.exerciseId) { core.training.exercise(exercise.exerciseId) != null }
            if (known) Entry(exercise.name, t.plan(exercise)) { go.open(Route.ExerciseDetail(exercise.exerciseId)) } else Line(exercise.name, t.plan(exercise))
        }
        Column(Modifier.padding(top = 10.dp), Arrangement.spacedBy(8.dp)) {
            if (done != null) SoftButton({ go.open(Route.WorkoutDetail(done.id)) }) { Text(t[T.DayWorkout]) }
            else if (today && training.planned.state != PlannedState.Done) {
                val running = core.training.activeWorkout() != null
                Go(t[if (running) T.ResumeWorkout else T.StartWorkout], {
                    if (!running) core.training.start(routine, routine.name)
                    go.open(Route.ActiveWorkout)
                })
                if (training.planned.state == PlannedState.Skipped) SoftButton({ core.training.unskip(routine.id, day) }) { Text(t[T.Do_Unskip]) }
                else SoftButton({ core.training.skip(routine.id, day) }) { Text(t[T.Do_Skip]) }
            } else if (day < now && training.planned.state == PlannedState.Skipped) SoftButton({ core.training.unskip(routine.id, day) }) { Text(t[T.Undo]) }
            Flush({ go.open(Route.RoutineEditor(routine.id)) }) { Text(t[T.ChooseDays]) }
        }
    }
}

/** On which day a missed training still fits, and what that does to the others. Nothing moves before somebody agrees. */
@Composable
private fun AnotherDay(routineId: String, day: LocalDate, onMoved: (LocalDate) -> Unit) {
    val core = LocalCore.current
    val t = LocalTexts.current
    var picked by rememberSaveable(routineId, day) { mutableStateOf<String?>(null) }
    val late = live(routineId, day, also = picked) { listOfNotNull(it.training.catchUp(routineId, day, picked?.let(LocalDate::parse))) }?.firstOrNull() ?: return
    Panel(Modifier.padding(vertical = 8.dp).animateContentSize()) {
        Text(t[T.CatchUpTitle], Modifier.padding(bottom = 6.dp).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        Choices(late.days, { it == late.day }, t::choice) { picked = it.toString() }
        t.about(late).forEach { Quiet(it, Modifier.padding(top = 4.dp)) }
        FlowRow(Modifier.padding(top = 14.dp), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
            late.day?.let { to ->
                Button({
                    core.training.accept(late)
                    onMoved(to)
                }) { Text(t.with(T.CatchUpDo, t.soon(to))) }
            }
            SoftButton({ core.training.skip(routineId, day) }) { Text(t[T.CatchUpDrop]) }
        }
    }
}
