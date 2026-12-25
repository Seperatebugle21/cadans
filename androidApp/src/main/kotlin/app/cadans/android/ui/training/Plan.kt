package app.cadans.android.ui.training

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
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
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.Route
import app.cadans.android.ui.onboarding.Radio
import app.cadans.android.ui.onboarding.Toggle
import app.cadans.android.ui.parts.Choices
import app.cadans.android.ui.parts.Flush
import app.cadans.android.ui.parts.Go
import app.cadans.android.ui.parts.Panel
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Rule
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.Section
import app.cadans.android.ui.parts.Segments
import app.cadans.android.ui.parts.Stepper
import app.cadans.model.Equipment
import app.cadans.text.T
import app.cadans.text.about
import app.cadans.text.daysWhy
import app.cadans.text.effort
import app.cadans.text.notes
import app.cadans.text.of
import app.cadans.training.MuscleFocus
import app.cadans.training.PlanIntensity
import app.cadans.training.PlanSession
import app.cadans.training.PlanWish

/** What somebody wants to train, how hard, how long and how often. */
@Composable
fun PlanScreen(go: Navigator) {
    val core = LocalCore.current
    val t = LocalTexts.current
    var asked by rememberSaveable { mutableStateOf(core.training.planWish()?.asText()) }
    val wish = remember(asked) { asked?.let { PlanWish.of(it) } }
    fun change(new: PlanWish) {
        asked = new.asText()
    }
    Screen(t[T.MakePlan], go::back) {
        item { Quiet(t[T.PlanBody]) }
        if (wish == null) return@Screen
        item {
            Section(t[T.PlanMuscles]) {
                Choices(MuscleFocus.entries, { it in wish.focus }, { t.of(it) }) { change(wish.copy(focus = if (it in wish.focus) wish.focus - it else wish.focus + it)) }
                if (wish.focus.isEmpty()) Quiet(t[T.PlanWholeBody], Modifier.padding(top = 4.dp))
            }
        }
        item {
            Section(t[T.PlanIntensity]) {
                Segments(PlanIntensity.entries, wish.intensity, { t.of(it) }) { change(wish.copy(intensity = it)) }
                Quiet(t.effort(wish.intensity), Modifier.padding(top = 10.dp))
            }
        }
        item {
            Section(t[T.PlanTime]) {
                Stepper(t[T.MinutesPerSession], wish.minutes, 20..120, 5) { change(wish.copy(minutes = it)) }
                Stepper(t[T.DaysPerWeek], wish.days, 1..6) { change(wish.copy(days = it)) }
            }
        }
        item {
            Section(t[T.EquipmentTitle]) {
                Choices(Equipment.entries, { it in wish.equipment }, t::of) { change(wish.copy(equipment = if (it in wish.equipment) wish.equipment - it else wish.equipment + it)) }
                Quiet(t[T.PlanEquipmentNote], Modifier.padding(top = 4.dp))
            }
        }
        item { Go(t[T.PlanShow], { go.open(Route.Proposal(wish.asText())) }, Modifier.padding(vertical = 12.dp)) }
    }
}

/** The plan with the days for it. Nothing is saved until somebody agrees. */
@Composable
fun ProposalScreen(go: Navigator, wish: PlanWish) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val existing = remember { core.training.ownRoutines().isNotEmpty() }
    // Days that somebody picked instead of the suggested ones.
    var chosen by rememberSaveable { mutableStateOf<List<Int>?>(null) }
    var fixedDays by rememberSaveable { mutableStateOf(true) }
    var replaces by rememberSaveable { mutableStateOf(false) }
    // The days depend on what is already planned, so another answer can give other days.
    val proposal = remember(wish, chosen, replaces, t) { core.training.propose(wish, chosen?.toSet(), replaces || !existing, t) }
    Screen(t[T.PlanTitle], go::back) {
        if (proposal == null) return@Screen
        item {
            Panel(Modifier.padding(bottom = 8.dp).animateContentSize()) {
                Toggle(t[T.PlanDays], null, fixedDays) { fixedDays = !fixedDays }
                if (!fixedDays) return@Panel Quiet(t[T.PlanFree])
                val full = proposal.weekdays.size >= proposal.most
                WeekChoice({ it in proposal.weekdays }, full) { chosen = core.training.toggle(proposal, it).toList() }
                if (chosen == null) Quiet(t.daysWhy(proposal)) else Flush({ chosen = null }) { Text(t[T.PlanDaysBack]) }
                if (full) Quiet(t.with(T.PlanDaysMost, proposal.most))
            }
        }
        item {
            Column(Modifier.animateContentSize()) {
                proposal.sessions.forEachIndexed { index, session ->
                    if (index > 0) Rule()
                    SessionRow(session, fixedDays)
                }
            }
        }
        val notes = t.notes(proposal, fixedDays)
        if (notes.isNotEmpty()) item {
            Section(t[T.PlanGood]) { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { notes.forEach { Text(it, style = MaterialTheme.typography.bodyLarge) } } }
        }
        if (existing) item {
            Section(t[T.PlanOthers]) {
                Column(Modifier.selectableGroup()) {
                    Radio(t[T.KeepRoutines], !replaces) { replaces = false }
                    Radio(t[T.ReplaceRoutines], replaces) { replaces = true }
                }
                Quiet(t[if (replaces) T.PlanReplaced else T.PlanKept], Modifier.padding(top = 4.dp))
            }
        }
        item {
            Go(t[T.UsePlan], {
                core.training.accept(proposal, replaces, fixedDays)
                go.pastPlan()
            }, Modifier.padding(vertical = 12.dp))
        }
    }
}

@Composable
private fun SessionRow(session: PlanSession, fixedDays: Boolean) {
    val t = LocalTexts.current
    Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(session.routine.name, style = MaterialTheme.typography.titleMedium)
        Text(t.about(session, fixedDays), style = MaterialTheme.typography.labelLarge)
        session.routine.exercises.forEach { Quiet("${it.name}, ${t.plan(it)}") }
    }
}
