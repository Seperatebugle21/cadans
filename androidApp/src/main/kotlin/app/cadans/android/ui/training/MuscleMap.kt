package app.cadans.android.ui.training

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.cadans.android.R
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalGround
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.Route
import app.cadans.android.ui.health.Bodies
import app.cadans.android.ui.health.MuscleRow
import app.cadans.android.ui.health.ReadinessLegend
import app.cadans.android.ui.health.Sides
import app.cadans.android.ui.health.WorkLegend
import app.cadans.android.ui.health.of
import app.cadans.android.ui.live
import app.cadans.android.ui.parts.Empty
import app.cadans.android.ui.parts.Entry
import app.cadans.android.ui.parts.Go
import app.cadans.android.ui.parts.Headline
import app.cadans.android.ui.parts.Panel
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Round
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.Section
import app.cadans.android.ui.parts.Segments
import app.cadans.android.ui.parts.rows
import app.cadans.app.MuscleVolume
import app.cadans.app.TrainToday
import app.cadans.model.Experience
import app.cadans.model.Muscle
import app.cadans.model.Routine
import app.cadans.text.T
import app.cadans.text.about
import app.cadans.text.name
import app.cadans.training.MuscleState
import app.cadans.training.MuscleWork
import app.cadans.training.VolumeGuide

/** The three things to ask about muscles: how tired they are, what they did, and what they can do today. */
enum class MuscleView { Recovery, Done, Today }

private class MuscleData(val states: List<MuscleState>, val today: TrainToday, val volumes: List<MuscleVolume>, val range: IntRange, val active: Boolean, val none: Boolean)

@Composable
fun MusclesScreen(go: Navigator, start: MuscleView) {
    val core = LocalCore.current
    val t = LocalTexts.current
    var part by rememberSaveable { mutableStateOf(start) }
    var weeks by rememberSaveable { mutableStateOf(1) }
    var chosen by rememberSaveable { mutableStateOf<Muscle?>(null) }
    val data = live { c ->
        val today = c.store.now.today()
        MuscleData(c.training.muscles(), c.muscles.today(), c.training.muscleVolume(today), VolumeGuide.range(c.profiles.profile()?.experience ?: Experience.Beginner), c.training.activeWorkout() != null, c.training.routines().isEmpty())
    }
    val work = live(also = weeks) { c -> c.muscles.work(c.muscles.since(weeks), c.store.now.today()) }
    fun pick(muscle: Muscle) {
        chosen = if (chosen == muscle) null else muscle
    }
    Screen(t[T.MuscleMap], go::back) {
        item {
            Segments(MuscleView.entries, part, { t[if (it == MuscleView.Recovery) T.Map_Recovery else if (it == MuscleView.Done) T.Map_Done else T.Today] }) { part = it }
        }
        if (data == null || work == null) return@Screen
        when (part) {
            MuscleView.Recovery -> recovery(data.states, chosen, ::pick)
            MuscleView.Done -> {
                item { Segments(listOf(1, 4), weeks, { t[if (it == 1) T.Map_Days else T.Map_Weeks] }) { weeks = it } }
                item { WorkMap(work, chosen, onPick = ::pick) }
                workRows(work, chosen, ::pick)
                if (weeks == 1) {
                    item { Section(t[T.MuscleVolumeTitle]) { Quiet(t.with(T.MuscleVolumeBody, data.range.first, data.range.last)) } }
                    rows(data.volumes.sortedByDescending { it.sets }, { "volume ${it.muscle}" }) { volume -> RangeBar(t.of(volume.muscle), volume.sets, data.range, t.with(T.SetCount, t.number(volume.sets, 1)), t.of(volume.verdict)) }
                }
            }
            MuscleView.Today -> today(data, go) { routine ->
                if (core.training.activeWorkout() == null) core.training.start(routine, routine.name)
                go.open(Route.ActiveWorkout)
            }
        }
    }
}

private val MapWidth = 520.dp

private fun LazyListScope.recovery(states: List<MuscleState>, chosen: Muscle?, onPick: (Muscle) -> Unit) {
    item {
        val t = LocalTexts.current
        Column {
            Bodies(states, Modifier.padding(vertical = 8.dp).widthIn(max = MapWidth).align(Alignment.CenterHorizontally), chosen, onPick)
            Sides()
            ReadinessLegend(Modifier.padding(top = 14.dp))
            val state = states.firstOrNull { it.muscle == chosen }
            Told {
                if (state == null) Text(t[T.Body_Tap], style = MaterialTheme.typography.bodyLarge) else {
                    Text("${t.of(state.muscle)}: ${t.within(t.of(state.readiness))}", style = MaterialTheme.typography.titleMedium)
                    Quiet(t.about(state), Modifier.padding(top = 2.dp))
                }
            }
        }
    }
    rows(states.sortedBy { -it.tired }, { it.muscle }) { state ->
        val t = LocalTexts.current
        MuscleRow(t.of(state.muscle), listOf(t.of(state.readiness), t.about(state)).joinToString(" · "), LocalGround.current.of(state.readiness), state.muscle == chosen) { onPick(state.muscle) }
    }
    item { Quiet(LocalTexts.current[T.Body_How], Modifier.padding(top = 16.dp)) }
}

/** What stands below the map about the muscle that somebody touched. */
@Composable
private fun Told(content: @Composable ColumnScope.() -> Unit) = Panel(Modifier.padding(top = 14.dp).semantics { liveRegion = LiveRegionMode.Polite }, content = content)

/** The map with how much every muscle did, and everything about the one that was touched. */
@Composable
fun WorkMap(work: List<MuscleWork>, chosen: Muscle?, modifier: Modifier = Modifier, onPick: (Muscle) -> Unit) {
    val t = LocalTexts.current
    val ground = LocalGround.current
    val by = remember(work) { work.associateBy { it.muscle } }
    Column(modifier) {
        Bodies({ ground.of(by[it]?.level) }, Modifier.padding(vertical = 8.dp).widthIn(max = MapWidth).align(Alignment.CenterHorizontally), setOfNotNull(chosen), onPick = onPick)
        Sides()
        WorkLegend(Modifier.padding(top = 14.dp))
        Told {
            val mine = by[chosen]
            if (work.isEmpty()) Text(t[T.Map_None], style = MaterialTheme.typography.bodyLarge)
            else if (chosen == null) Text(t[T.Map_Tap], style = MaterialTheme.typography.bodyLarge)
            else if (mine == null) Text(t.with(T.Map_Rested, t.of(chosen)), style = MaterialTheme.typography.titleMedium)
            else {
                Text("${t.of(mine.muscle)}: ${t.within(t.of(mine.level))}", style = MaterialTheme.typography.titleMedium)
                Quiet(t.about(mine), Modifier.padding(top = 2.dp))
                mine.parts.forEach { part ->
                    Text(t.name(part), Modifier.padding(top = 10.dp), style = MaterialTheme.typography.titleSmall)
                    if (!mine.pointed) Quiet(t.about(part))
                }
            }
        }
    }
}

/** The same in words, one row for each muscle that worked. */
fun LazyListScope.workRows(work: List<MuscleWork>, chosen: Muscle?, onPick: (Muscle) -> Unit) = rows(work, { "work ${it.muscle}" }) { mine ->
    val t = LocalTexts.current
    MuscleRow(t.of(mine.muscle), listOf(t.of(mine.level), t.about(mine)).joinToString(" · "), LocalGround.current.of(mine.level), mine.muscle == chosen) { onPick(mine.muscle) }
}

private fun LazyListScope.today(data: MuscleData, go: Navigator, onStart: (Routine) -> Unit) {
    val advice = data.today
    item {
        val t = LocalTexts.current
        Column(Modifier.padding(top = 8.dp, bottom = 8.dp)) {
            Headline(advice.title, style = MaterialTheme.typography.headlineMedium)
            advice.lines.forEach { Text(it, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyLarge) }
            val routine = advice.routine
            if (data.active) Go(t[T.ResumeWorkout], { go.open(Route.ActiveWorkout) }, Modifier.padding(top = 18.dp))
            else if (routine != null) Go("${t[T.StartWorkout]}: ${routine.name}", { onStart(routine) }, Modifier.padding(top = 18.dp))
        }
    }
    item {
        val t = LocalTexts.current
        Column {
            Bodies(data.states, Modifier.padding(vertical = 8.dp).widthIn(max = MapWidth).align(Alignment.CenterHorizontally))
            Sides()
            ReadinessLegend(Modifier.padding(top = 14.dp))
            Panel(Modifier.padding(top = 14.dp)) {
                if (advice.tired.isEmpty()) Text(t[T.Train_NoneTired], style = MaterialTheme.typography.bodyLarge) else {
                    Text(t[T.Train_Ready], style = MaterialTheme.typography.titleMedium)
                    Quiet(advice.ready.joinToString { t.of(it) }.ifEmpty { "–" })
                    Text(t[T.Train_Rest], Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleMedium)
                    Quiet(advice.tired.joinToString { t.of(it.muscle) })
                }
            }
        }
    }
    if (data.none) item { Empty(null, LocalTexts.current[T.NoRoutinesBody], LocalTexts.current[T.MakePlan]) { go.open(Route.Plan) } }
    if (advice.others.isNotEmpty()) {
        item { Section(LocalTexts.current[T.Train_Others]) { } }
        rows(advice.others, { it.routine.id }) { fit ->
            val t = LocalTexts.current
            Entry(fit.routine.name, t.about(fit), if (fit.ready) R.drawable.ic_check else R.drawable.ic_bedtime, trailing = {
                if (!data.active) Round(R.drawable.ic_play_arrow, "${t[T.StartWorkout]}: ${fit.routine.name}", { onStart(fit.routine) }, strong = fit.ready)
            }) { go.open(Route.RoutineEditor(fit.routine.id)) }
        }
    }
}
