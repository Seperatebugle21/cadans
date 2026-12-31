package app.cadans.android.ui.training

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.cadans.android.R
import app.cadans.android.ui.Figure
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.Route
import app.cadans.android.ui.live
import app.cadans.android.ui.parts.Action
import app.cadans.android.ui.parts.Button
import app.cadans.android.ui.parts.Celebration
import app.cadans.android.ui.parts.Confirm
import app.cadans.android.ui.parts.Line
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Rule
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.Section
import app.cadans.android.ui.parts.SoftButton
import app.cadans.android.ui.parts.rememberParty
import app.cadans.app.FinishedWorkout
import app.cadans.model.ChallengeWork
import app.cadans.model.ExtraWork
import app.cadans.model.Muscle
import app.cadans.model.SetKind
import app.cadans.model.Workout
import app.cadans.text.T
import app.cadans.text.cheer
import app.cadans.training.MuscleWork
import app.cadans.training.PersonalRecord
import java.time.Duration

/** A workout with what else was done on its day. */
private class Detail(val workout: Workout?, val records: List<PersonalRecord>, val challenges: List<ChallengeWork>, val extras: List<ExtraWork>, val muscles: List<MuscleWork>, val party: List<PersonalRecord>)

@Composable
fun WorkoutDetailScreen(go: Navigator, id: String, justFinished: Boolean) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val haptics = LocalHapticFeedback.current
    var deleting by remember { mutableStateOf(false) }
    val data = live(id) { c ->
        val workout = c.training.workout(id)
        val day = workout?.let { c.store.now.dayOf(it.startedAtMs) }
        val records = workout?.let(c.training::records).orEmpty()
        // What was trained with the app had its party when the set was done.
        val party = workout?.takeIf { justFinished && it.byHand }?.let { c.training.toCelebrate(FinishedWorkout(it, records)) }.orEmpty()
        Detail(workout, records, day?.let { c.training.challengeWork(it, it) }.orEmpty(), day?.let { c.training.extras.between(it, it) }.orEmpty(), workout?.let(c.muscles::work).orEmpty(), party)
    } ?: return
    val workout = data.workout ?: return
    val records = data.records
    val challenges = data.challenges
    val party = rememberParty()
    var celebrated by rememberSaveable { mutableStateOf(false) }
    var muscle by rememberSaveable { mutableStateOf<Muscle?>(null) }
    if (justFinished) LaunchedEffect(Unit) {
        if (celebrated) return@LaunchedEffect
        celebrated = true
        if (data.party.isNotEmpty()) party.begin(t.cheer(data.party)) else haptics.performHapticFeedback(HapticFeedbackType.Confirm)
    }
    Box {
        Screen(if (justFinished) t[T.WorkoutDone] else workout.name, go::back, actions = {
            if (workout.byHand) Action(R.drawable.ic_edit, t[T.LogEdit]) { go.open(Route.Log(workoutId = id)) }
            Action(R.drawable.ic_delete, t[T.Delete]) { deleting = true }
        }) {
            item {
                Text(workout.name, style = MaterialTheme.typography.headlineSmall)
                Quiet("${t.dateLong(core.store.now.dayOf(workout.startedAtMs))}, ${t.time(workout.startedAtMs)}")
                FlowRow(Modifier.padding(vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Total(t.duration(workout.minutes), t[T.Duration])
                    if (workout.workingSets > 0) Total("${workout.workingSets}", t[T.Sets])
                    if (workout.volumeKg > 0) Total("${t.number(workout.volumeKg)} kg", t[T.Volume])
                    workout.energyKcal?.let { Total(t.kcal(it), t[if (workout.energyEstimated) T.BurnedAbout else T.Burned]) }
                    workout.averageHeartRate?.let { Total("$it", t[T.AverageHeartRate]) }
                }
                workout.effort?.let { Quiet(t.with(T.EffortValue, it), Modifier.padding(bottom = 16.dp)) }
                if (workout.note.isNotEmpty()) Text(workout.note, Modifier.padding(bottom = 16.dp))
            }
            if (records.isNotEmpty()) item {
                Section(t[T.Records]) {
                    records.forEach { r -> Line(r.name, t.record(r), listOfNotNull(t.of(r.kind), t.recordBefore(r)).joinToString(", ")) }
                }
            }
            if (data.muscles.isNotEmpty()) item {
                Section(t[T.LogTrained]) { WorkMap(data.muscles, muscle) { muscle = if (muscle == it) null else it } }
            }
            items(workout.exercises.size) { index ->
                val exercise = workout.exercises[index]
                Rule()
                Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(exercise.name, style = MaterialTheme.typography.titleMedium)
                    exercise.sets.forEach { Quiet(listOfNotNull(t.set(it), t.of(it.kind).takeIf { _ -> it.kind != app.cadans.model.SetKind.Working }).joinToString(" · ")) }
                }
            }
            if (challenges.isNotEmpty()) item {
                Section(t[T.AlsoThatDay]) { challenges.forEach { ChallengeWorkRow(it, t.why(it), go) } }
            }
            if (data.extras.isNotEmpty()) item {
                Section(t[T.DayAlso]) { data.extras.forEach { ExtraRow(it, null, go) } }
            }
            item {
                FlowRow(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (justFinished) {
                        Button(go::back) { Text(t[T.Done]) }
                        val stretching = remember(workout) { core.sessions.after(workout) }
                        SoftButton({ go.replace(Route.Session(stretching.name)) }) { Text(t.of(stretching)) }
                    }
                    if (workout.exercises.isNotEmpty()) SoftButton({
                        if (core.training.activeWorkout() == null) core.training.repeatWorkout(id)
                        go.replace(Route.ActiveWorkout)
                    }) { Text(t[T.RepeatWorkout]) }
                }
            }
        }
        Celebration(party)
    }
    if (deleting) Confirm(t[T.Delete], t[T.DiscardWorkoutBody], t[T.Delete], { deleting = false }) { core.training.discard(id); go.back() }
}

@Composable
private fun Total(value: String, label: String) = Column(Modifier.semantics(mergeDescendants = true) { }) {
    Text(value, style = Figure.medium)
    Quiet(label)
}
