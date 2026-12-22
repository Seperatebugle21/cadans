package app.cadans.android.ui.coach

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.text
import androidx.compose.ui.unit.dp
import app.cadans.android.R
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.Route
import app.cadans.android.ui.food.NameDialog
import app.cadans.android.ui.live
import app.cadans.android.ui.parts.Action
import app.cadans.android.ui.parts.Button
import app.cadans.android.ui.parts.Confirm
import app.cadans.android.ui.parts.Empty
import app.cadans.android.ui.parts.Flush
import app.cadans.android.ui.parts.Headline
import app.cadans.android.ui.parts.Line
import app.cadans.android.ui.parts.Panel
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.Section
import app.cadans.android.ui.parts.SoftButton
import app.cadans.android.ui.parts.rows
import app.cadans.coach.Coach
import app.cadans.coach.CoachMemory
import app.cadans.coach.Insight
import app.cadans.coach.Proposal
import app.cadans.coach.ProposalStatus
import app.cadans.home.HomeCard
import app.cadans.model.CoachPermission
import app.cadans.text.T
import kotlinx.coroutines.launch

private data class CoachData(val on: Boolean, val insights: List<Insight>, val decisions: List<Proposal>, val memories: List<CoachMemory>, val mayRemember: Boolean)

@Composable
fun CoachScreen(go: Navigator) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val messages = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var writing by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<CoachMemory?>(null) }
    var clearing by remember { mutableStateOf(false) }
    val data = live { c -> CoachData(c.profiles.consents().granted.any { it != CoachPermission.Memory && it != CoachPermission.Proactive }, c.coach.insights(), c.coach.decisions(), c.coach.memories(), c.profiles.allows(CoachPermission.Memory)) }
    Screen(t.of(HomeCard.Coach), go::back, actions = { Action(R.drawable.ic_tune, t[T.CoachPermissions]) { go.open(Route.Permissions) } }, snackbar = { SnackbarHost(messages) }) {
        if (data == null) return@Screen
        when {
            !data.on -> item { Empty(t[T.CoachOffTitle], t[T.CoachOffBody], t[T.CoachPermissions]) { go.open(Route.Permissions) } }
            data.insights.isEmpty() -> item { Empty(t[T.CoachQuietTitle], t[T.CoachQuietBody]) }
        }
        rows(data.insights, { "${it.kind}${it.facts.hashCode()}" }) { insight ->
            InsightBlock(insight, onApprove = {
                val applied = core.coach.approve(insight)
                scope.launch { messages.showSnackbar(t[if (applied) T.DecisionApproved else T.ProposalOutdated]) }
            }) { core.coach.decline(insight) }
        }
        if (data.mayRemember) item {
            Section(t[T.CoachNotes], trailing = { Action(R.drawable.ic_add, "${t[T.Add]}: ${t[T.CoachNotes]}") { writing = true } }) {
                Quiet(t[T.CoachNotesBody])
                data.memories.forEach { memory ->
                    Row {
                        Column(Modifier.weight(1f)) { Line(memory.text, "", t.relative(core.store.now.dayOf(memory.createdAtMs)), onClick = { editing = memory }) }
                        Action(R.drawable.ic_delete, "${t[T.Delete]}: ${memory.text}") { core.coach.forget(memory.id) }
                    }
                }
                if (data.memories.isNotEmpty()) Flush({ clearing = true }) { Text(t[T.ForgetEverything], color = MaterialTheme.colorScheme.error) }
            }
        }
        if (data.decisions.isNotEmpty()) item {
            Section(t[T.Decisions]) {
                data.decisions.take(20).forEach { p -> Line(t.change(p.change), t[if (p.status == ProposalStatus.Approved) T.DecisionApproved else T.DecisionDeclined], p.decidedAtMs?.let { t.relative(core.store.now.dayOf(it)) }) }
            }
        }
    }
    if (writing) NameDialog(t[T.CoachNotes], "", { writing = false }) { core.coach.remember(it) }
    editing?.let { memory -> NameDialog(t[T.CoachNotes], memory.text, { editing = null }) { core.coach.editMemory(memory.copy(text = it)) } }
    if (clearing) Confirm(t[T.ForgetEverything], t[T.DiscardWorkoutBody], t[T.ForgetEverything], { clearing = false }) { core.coach.forgetEverything() }
}

@Composable
private fun InsightBlock(insight: Insight, onApprove: () -> Unit, onDecline: () -> Unit) {
    val t = LocalTexts.current
    var why by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Headline(t.title(insight), style = MaterialTheme.typography.headlineMedium)
        Text(t.body(insight), style = MaterialTheme.typography.bodyLarge)
        insight.proposal?.let { change ->
            Panel(Modifier.padding(top = 4.dp)) {
                Quiet(t[T.ProposalTitle])
                Text(t.change(change), Modifier.padding(top = 4.dp, bottom = 14.dp), style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onApprove) { Text(t[T.Approve]) }
                    SoftButton(onDecline) { Text(t[T.Decline]) }
                }
            }
        }
        if (why) insight.facts.forEach { Line(t.label(it), t.value(it)) }
        if (insight.facts.isNotEmpty()) Flush({ why = !why }) { Text(t[if (why) T.Close else T.WhyThis]) }
    }
}
