package app.cadans.android.ui.health

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import app.cadans.android.ui.onboarding.Toggle
import app.cadans.android.ui.parts.Action
import app.cadans.android.ui.parts.Choices
import app.cadans.android.ui.parts.Confirm
import app.cadans.android.ui.parts.DayLine
import app.cadans.android.ui.parts.Empty
import app.cadans.android.ui.parts.Line
import app.cadans.android.ui.parts.Meter
import app.cadans.android.ui.parts.NumberField
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Rule
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.rows
import app.cadans.android.ui.training.ExercisePicker
import app.cadans.app.MilestoneBook
import app.cadans.app.MilestoneProgress
import app.cadans.home.HomeCard
import app.cadans.model.ActivityType
import app.cadans.model.Exercise
import app.cadans.model.Milestone
import app.cadans.model.MilestoneKind
import app.cadans.text.T
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.plus

/** The name, where it stands and a bar. Also used on the first screen. */
@Composable
fun MilestoneBlock(progress: MilestoneProgress, color: Color, modifier: Modifier = Modifier) {
    val t = LocalTexts.current
    val status = t.status(progress)
    Column(modifier.padding(vertical = 10.dp), Arrangement.spacedBy(6.dp)) {
        Text(t.title(progress.milestone), style = MaterialTheme.typography.titleMedium)
        Meter(progress.share, 1.0, color, status)
        Quiet(listOfNotNull(progress.now?.let { t.value(progress.milestone, it) }, status).joinToString(" · "))
    }
}

@Composable
fun MilestonesScreen(go: Navigator) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val list = live { it.milestones.all() }
    var adding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Milestone?>(null) }
    Screen(t.of(HomeCard.Milestones), go::back, actions = { Action(R.drawable.ic_add, t[T.MilestoneNew]) { adding = true } }) {
        if (list == null) return@Screen
        if (list.isEmpty()) item { Empty(null, t[T.MilestonesEmpty], t[T.MilestoneNew]) { adding = true } } else item { Quiet(t[T.MilestonesNote]) }
        rows(list, { it.milestone.id }) { progress ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                MilestoneBlock(progress, LocalDomains.current.move, Modifier.weight(1f))
                Action(R.drawable.ic_delete, "${t[T.Delete]}: ${t.title(progress.milestone)}") { deleting = progress.milestone }
            }
        }
    }
    if (adding) NewMilestone { adding = false }
    deleting?.let { m -> Confirm("${t[T.Delete]}: ${t.title(m)}", t[T.DiscardWorkoutBody], t[T.Delete], { deleting = null }) { core.milestones.delete(m.id) } }
}

private val FAR = listOf(
    ActivityType.Running, ActivityType.Walking, ActivityType.Cycling, ActivityType.MountainBiking, ActivityType.Hiking, ActivityType.Swimming, ActivityType.Rowing,
)

@Composable
private fun NewMilestone(onDismiss: () -> Unit) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val today = core.store.now.today()
    val kinds = remember { core.milestones.kinds() }
    var kind by remember { mutableStateOf(MilestoneKind.Lift) }
    var exercise by remember { mutableStateOf<Exercise?>(null) }
    var activity by remember { mutableStateOf(core.profiles.profile()?.activities.orEmpty().firstOrNull { it in FAR } ?: ActivityType.Running) }
    var number by remember { mutableStateOf("") }
    var byDay by remember { mutableStateOf(false) }
    var day by remember { mutableStateOf(today.plus(12, DateTimeUnit.WEEK)) }
    var searching by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<MilestoneBook.Problem?>(null) }
    val value = t.parse(number)
    val ready = value != null && (kind != MilestoneKind.Lift || exercise != null)

    fun save() {
        val by = day.takeIf { byDay }
        problem = when (kind) {
            MilestoneKind.Weight -> core.milestones.addWeight(value!!, by)
            MilestoneKind.Lift -> core.milestones.addLift(exercise!!, value!!, by)
            MilestoneKind.Distance -> core.milestones.addDistance(activity, value!! * 1000, by)
        }
        if (problem == null) onDismiss()
    }
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface {
            Screen(t[T.MilestoneNew], onDismiss, actions = { TextButton(::save, enabled = ready) { Text(t[T.Save]) } }) {
                item {
                    Label(T.MilestoneTarget)
                    Choices(kinds, { it == kind }, t::of) { kind = it; number = ""; problem = null }
                    Column(Modifier.padding(top = 12.dp)) {
                        if (kind == MilestoneKind.Lift) Line(t.of(MilestoneKind.Lift), exercise?.name ?: t[T.Choose], onClick = { searching = true })
                        if (kind == MilestoneKind.Distance) Choices(FAR, { it == activity }, t::of) { activity = it }
                        val unit = if (kind == MilestoneKind.Distance) "km" else "kg"
                        NumberField(t[if (kind == MilestoneKind.Distance) T.Distance else T.Metric_Weight], number, { number = it; problem = null }, Modifier.fillMaxWidth(), unit, last = true)
                        Rule()
                        Toggle(t[T.MilestoneBy], null, byDay) { byDay = !byDay; problem = null }
                        if (byDay) DayLine(t[T.DateLabel], day, today.plus(5, DateTimeUnit.YEAR), today.plus(1, DateTimeUnit.DAY)) { day = it; problem = null }
                        problem?.let { Text(t.of(it), Modifier.padding(top = 12.dp), color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
    }
    if (searching) ExercisePicker(t.of(MilestoneKind.Lift), { searching = false }) { exercise = it }
}
