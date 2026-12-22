package app.cadans.android.ui.health

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.cadans.android.R
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalDomains
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.live
import app.cadans.android.ui.onboarding.Label
import app.cadans.android.ui.parts.Action
import app.cadans.android.ui.parts.Choices
import app.cadans.android.ui.parts.Confirm
import app.cadans.android.ui.parts.DayLine
import app.cadans.android.ui.parts.Effort
import app.cadans.android.ui.parts.Empty
import app.cadans.android.ui.parts.Entry
import app.cadans.android.ui.parts.NumberField
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.TimeLine
import app.cadans.android.ui.parts.rows
import app.cadans.model.Activity
import app.cadans.model.ActivityType
import app.cadans.text.T
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.minus

fun iconOf(type: ActivityType): Int = when (type) {
    ActivityType.Running -> R.drawable.ic_directions_run
    ActivityType.Walking -> R.drawable.ic_directions_walk
    ActivityType.Cycling, ActivityType.MountainBiking -> R.drawable.ic_directions_bike
    ActivityType.Swimming -> R.drawable.ic_pool
    ActivityType.Calisthenics -> R.drawable.ic_sports_gymnastics
    ActivityType.TeamSport -> R.drawable.ic_sports_soccer
    ActivityType.Racket -> R.drawable.ic_sports_tennis
    ActivityType.Yoga, ActivityType.Mobility -> R.drawable.ic_self_improvement
    ActivityType.Hiking -> R.drawable.ic_hiking
    ActivityType.Rowing -> R.drawable.ic_rowing
    ActivityType.Gym -> R.drawable.ic_exercise
    ActivityType.Other -> R.drawable.ic_timer
}

@Composable
fun ActivitiesScreen(go: Navigator) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val today = core.store.now.today()
    val list = live { it.health.activities(today.minus(365, DateTimeUnit.DAY), today) }
    var adding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Activity?>(null) }
    Screen(t[T.Activities], go::back, actions = { Action(R.drawable.ic_add, t[T.AddActivity]) { adding = true } }) {
        if (list == null) return@Screen
        if (list.isEmpty()) item { Empty(null, t[T.ActivitiesEmpty], t[T.AddActivity]) { adding = true } }
        rows(list, { it.id }) { a ->
            val energy = a.energyKcal?.let { if (a.energyEstimated) t.with(T.EnergyEstimated, t.number(it)) else t.kcal(it) }
            val facts = listOfNotNull(t.relative(a.day), t.duration(a.minutes), a.distanceM?.let(t::distance), a.distanceM?.let { t.pace(a.type, it, a.minutes) }, energy)
            Entry(t.of(a.type), facts.joinToString(" · "), iconOf(a.type), LocalDomains.current.move, trailing = { Action(R.drawable.ic_delete, "${t[T.Delete]}: ${t.of(a.type)}") { deleting = a } }) { deleting = a }
        }
    }
    if (adding) AddActivity { adding = false }
    deleting?.let { a -> Confirm("${t[T.Delete]}: ${t.of(a.type)}", t[T.DiscardWorkoutBody], t[T.Delete], { deleting = null }) { core.health.deleteActivity(a.id) } }
}

@Composable
private fun AddActivity(onDismiss: () -> Unit) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val today = core.store.now.today()
    val favourites = remember { core.profiles.profile()?.activities.orEmpty() }
    var type by remember { mutableStateOf(favourites.firstOrNull { it != ActivityType.Gym } ?: ActivityType.Running) }
    var day by remember { mutableStateOf(today) }
    var start by remember { mutableStateOf(core.store.now.minuteOfDay(core.store.now.ms())) }
    var minutes by remember { mutableStateOf("") }
    var distance by remember { mutableStateOf("") }
    var effort by remember { mutableStateOf(5) }
    var note by remember { mutableStateOf("") }
    val length = minutes.toIntOrNull()?.takeIf { it in 1..1440 }
    val metres = t.parse(distance)?.let { it * 1000 }
    val farOk = metres == null || metres <= 1_000_000
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface {
            Screen(t[T.AddActivity], onDismiss, actions = {
                TextButton({
                    core.health.addActivity(type, day, core.store.now.at(day, start), length!!, metres?.takeIf { it > 0 }, effort, note.trim())
                    onDismiss()
                }, enabled = length != null && farOk) { Text(t[T.Save]) }
            }) {
                item { Choices(favourites + ActivityType.entries.filter { it !in favourites }, { it == type }, t::of) { type = it } }
                item {
                    Column(Modifier.padding(top = 12.dp)) {
                        NumberField("${t[T.Duration]} (min)", minutes, { minutes = it }, Modifier.fillMaxWidth(), whole = true, error = t[T.CheckNumber].takeIf { minutes.isNotEmpty() && length == null })
                        NumberField("${t[T.Distance]} (${t[T.Optional]})", distance, { distance = it }, Modifier.fillMaxWidth(), "km", error = t[T.CheckNumber].takeIf { !farOk }, last = true)
                        DayLine(t[T.DateLabel], day, today) { day = it }
                        TimeLine(t[T.StartTime], start) { start = it }
                        Label(T.HowHard)
                        Effort(effort) { effort = it }
                        OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth(), label = { Text("${t[T.NoteLabel]} (${t[T.Optional]})") })
                    }
                }
            }
        }
    }
}
