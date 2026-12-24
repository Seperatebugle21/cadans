package app.cadans.android.ui.training

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cadans.android.R
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.Route
import app.cadans.android.ui.live
import app.cadans.android.ui.parts.Entry
import app.cadans.android.ui.parts.Flush
import app.cadans.android.ui.parts.Go
import app.cadans.android.ui.parts.Line
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Rule
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.Section
import app.cadans.android.ui.parts.SoftButton
import app.cadans.android.ui.parts.rows
import app.cadans.app.DayTraining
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
    val week = live { it.training.plannedWeek() }
    val plan = live(also = shown) { it.dayPlan(chosen) }
    Screen(t.title(chosen), go::back) {
        if (week == null || plan == null) return@Screen
        item { PlannedWeek(week, core.store.now.today(), chosen) { shown = it.toString() } }
        t.about(plan).takeIf { it.isNotEmpty() }?.let { text -> item { Text(text, Modifier.padding(top = 16.dp), style = MaterialTheme.typography.titleMedium) } }
        plan.trainings.forEach { training -> item(key = training.planned.routine.id) { TrainingOfDay(training, chosen == core.store.now.today(), go) } }
        if (plan.challenges.isNotEmpty()) {
            item { Section(t[T.Challenges]) {} }
            rows(plan.challenges, { it.challenge.id }) { Entry(t.title(it.challenge), t.about(it), R.drawable.ic_trophy) { go.open(Route.Challenge(it.challenge.id)) } }
        }
        if (plan.others.isNotEmpty() || plan.activities.isNotEmpty()) item {
            Section(t[T.DayAlso]) {
                plan.others.forEach { Entry(it.name, "${t.duration(it.minutes)} · ${t.sets(it.workingSets)}") { go.open(Route.WorkoutDetail(it.id)) } }
                plan.activities.forEach { Line(t.of(it.type), t.duration(it.minutes)) }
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
private fun TrainingOfDay(training: DayTraining, today: Boolean, go: Navigator) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val routine = training.planned.routine
    val done = training.workout
    Section(routine.name) {
        Quiet(t.about(training), Modifier.padding(bottom = 4.dp))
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
                if (training.planned.state == PlannedState.Skipped) SoftButton({ core.training.unskip(routine.id, training.planned.day) }) { Text(t[T.Do_Unskip]) }
                else SoftButton({ core.training.skip(routine.id, training.planned.day) }) { Text(t[T.Do_Skip]) }
            }
            Flush({ go.open(Route.RoutineEditor(routine.id)) }) { Text(t[T.ChooseDays]) }
        }
    }
}
