package app.cadans.android.ui.training

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.cadans.android.R
import app.cadans.android.ui.Figure
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalGround
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.Painted
import app.cadans.android.ui.Route
import app.cadans.android.ui.live
import app.cadans.android.ui.parts.Chart
import app.cadans.android.ui.parts.Choices
import app.cadans.android.ui.parts.Confirm
import app.cadans.android.ui.parts.Entry
import app.cadans.android.ui.parts.Flush
import app.cadans.android.ui.parts.Go
import app.cadans.android.ui.parts.Headline
import app.cadans.android.ui.parts.Meter
import app.cadans.android.ui.parts.NumberField
import app.cadans.android.ui.parts.Panel
import app.cadans.android.ui.parts.Point
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Rolling
import app.cadans.android.ui.parts.Rule
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.Section
import app.cadans.android.ui.parts.SoftButton
import app.cadans.app.GoalProgress
import app.cadans.app.GoalWeek
import app.cadans.home.Place
import app.cadans.text.ChartScale
import app.cadans.text.T
import app.cadans.text.Texts
import app.cadans.training.Aim
import app.cadans.training.Programme

/** The programme on the Training page: how far it is, or an invitation to start one. */
@Composable
fun GoalCard(progress: GoalProgress?, go: Navigator) = Painted(Place.Sky) {
    val t = LocalTexts.current
    Column(
        Modifier.padding(top = 20.dp).fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).clickable(role = Role.Button) { go.open(Route.Programme) }.background(LocalGround.current.field).padding(24.dp),
        Arrangement.spacedBy(8.dp),
    ) {
        if (progress == null) {
            Headline(t[T.AimTitle], style = MaterialTheme.typography.headlineMedium)
            Quiet(t[T.AimBody])
        } else {
            Headline(t.name(progress.programme), style = MaterialTheme.typography.headlineMedium)
            Text(if (progress.reached) t[T.AimReached] else t.week(progress), style = MaterialTheme.typography.titleSmall)
            Meter(progress.share, 1.0, t.name(progress.programme), Modifier.padding(vertical = 4.dp))
            if (!progress.reached) Quiet(t.length(progress))
        }
    }
}

/** The programme that runs, or the page on which somebody makes one. */
@Composable
fun ProgrammeScreen(go: Navigator) {
    val known = live { Running(it.training.goals.progress()) } ?: return Screen("", go::back) { }
    var making by rememberSaveable { mutableStateOf(false) }
    val progress = known.progress
    if (progress == null || making) GoalMaker(progress, { if (making) making = false else go.back() }) { making = false } else GoalPage(progress, go) { making = true }
}

private class Running(val progress: GoalProgress?)

@Composable
private fun GoalPage(progress: GoalProgress, go: Navigator, onChange: () -> Unit) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val programme = progress.programme
    val move = programme.aim.move
    var stopping by remember { mutableStateOf(false) }
    Screen(t.name(programme), go::back) {
        item {
            Column(Modifier.padding(bottom = 12.dp), Arrangement.spacedBy(6.dp)) {
                val reached = progress.state.reachedOn
                if (reached != null) {
                    Rolling(t.amount(programme.aim, progress.state.best ?: programme.target), Figure.giant)
                    Text(t[T.AimReached], style = MaterialTheme.typography.titleMedium)
                    Quiet(t.with(T.AimReachedOn, t.dateLong(reached)))
                } else {
                    Rolling(t.week(progress), Figure.large)
                    Meter(progress.share, 1.0, t.week(progress), Modifier.padding(vertical = 6.dp))
                    progress.state.turn?.let { Text(t.of(it), style = MaterialTheme.typography.bodyLarge) }
                    Quiet(t.length(progress))
                }
            }
        }
        if (progress.reached) item { Go(t[T.AimNew], onChange) } else item {
            Section(t[T.AimNext]) {
                Quiet(t.with(T.AimExpected, t.level(programme.aim, progress.weeks[progress.next.week])), Modifier.padding(bottom = 4.dp))
                progress.next.work.forEachIndexed { index, exercise ->
                    if (index > 0) Rule()
                    Entry(exercise.name, t.task(programme, progress.next, index)) { go.open(Route.ExerciseDetail(exercise.exerciseId)) }
                }
                val running = core.training.activeWorkout() != null
                Go(t[if (running) T.ResumeWorkout else T.StartWorkout], {
                    if (!running) core.training.routine(programme.id)?.let { core.training.start(it, it.name) }
                    go.open(Route.ActiveWorkout)
                }, Modifier.padding(top = 10.dp))
            }
        }
        item { Entry(t[T.Bests], if (move != null) t.of(move) else programme.name, R.drawable.ic_trophy) { go.open(Route.Record(move?.let { core.training.best(it).exerciseId } ?: programme.exerciseId)) } }
        item { Weeks(programme, progress.weeks, current = if (progress.reached) 0 else progress.next.week) }
        item {
            Column(Modifier.padding(top = 8.dp)) {
                if (!progress.reached) Flush(onChange) { Text(t[T.AimChange]) }
                Flush({ stopping = true }) { Text(t[T.AimStop]) }
            }
        }
    }
    if (stopping) Confirm("${t[T.AimStop]}?", t[T.AimStopBody], t[T.AimStop], { stopping = false }) { core.training.goals.stop(); go.back() }
}

/** How it builds up: a line, and below it what every week asks. Three weeks at first, from the one that is now. */
@Composable
private fun Weeks(programme: Programme, weeks: List<GoalWeek>, current: Int) {
    val t = LocalTexts.current
    var all by rememberSaveable { mutableStateOf(false) }
    Section(t[T.AimWeeks]) {
        Column(Modifier.animateContentSize()) {
            Chart(programme.levels.mapIndexed { i, level -> Point(i.toDouble(), if (i == 0) t[T.Today] else t.with(T.AimWeekNumber, i), level) }, { t.amount(programme.aim, it) }, t[T.AimWeeks], scale = ChartScale.of(programme.aim))
            val shown = if (all) weeks else weeks.drop(current).take(3)
            shown.forEachIndexed { index, week ->
                if (index > 0) Rule()
                WeekRow(programme, week, t)
            }
            if (shown.size < weeks.size) Flush({ all = true }) { Text(t[T.AimAllWeeks]) }
        }
    }
}

@Composable
private fun WeekRow(programme: Programme, week: GoalWeek, t: Texts) = Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), Arrangement.spacedBy(4.dp)) {
    val mark = if (week.done) " · ${t[T.Planned_Done]}" else ""
    Text("${t.with(T.AimWeekNumber, week.number)} · ${t.level(programme.aim, week)}$mark", style = MaterialTheme.typography.titleMedium)
    week.steps.forEach { step -> Quiet(t.work(programme, step).joinToString(" + ")) }
}

/** What somebody wants to reach, what they can do now, and on which days. The programme for it stands below at once. */
@Composable
private fun GoalMaker(old: GoalProgress?, onBack: () -> Unit, onStarted: () -> Unit) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val goals = core.training.goals
    val before = old?.programme
    var aim by rememberSaveable { mutableStateOf(before?.aim ?: Aim.PushUps) }
    var exerciseId by rememberSaveable { mutableStateOf(before?.exerciseId?.takeIf { before.aim == Aim.Weight }) }
    fun known() = goals.now(aim, exerciseId)
    var able by rememberSaveable { mutableStateOf(known()?.let { t.number(it, 1) }.orEmpty()) }
    var target by rememberSaveable { mutableStateOf(before?.takeIf { !old.reached }?.let { t.number(it.target, 1) }.orEmpty()) }
    var days by rememberSaveable { mutableStateOf((before?.weekdays ?: goals.days(aim)).toList()) }
    var picking by remember { mutableStateOf(false) }
    fun fresh() {
        able = known()?.let { t.number(it, 1) }.orEmpty()
        target = ""
        if (!goals.fits(aim, days.toSet())) days = goals.days(aim).toList()
    }
    val exercise = remember(exerciseId) { exerciseId?.let(core.training::exercise) }
    val unit = if (aim == Aim.Weight) "kg" else if (aim.seconds) "s" else null
    val proposal = remember(aim, exerciseId, able, target, days, t) { goals.propose(aim, exercise, t.parse(able), t.parse(target), days.toSet()) }
    val plan = remember(proposal) { proposal.programme?.let(goals::preview) }
    Screen(t[T.AimTitle], onBack) {
        item { Quiet(t[T.AimBody]) }
        item {
            Section(t[T.AimWhich]) {
                Choices(Aim.entries, { it == aim }, t::of) { if (it != aim) { aim = it; fresh() } }
                if (aim == Aim.Weight) Entry(exercise?.name ?: t[T.LiftWhich], null, R.drawable.ic_search) { picking = true }
            }
        }
        if (aim != Aim.Weight || exercise != null) item {
            Section(t[T.AimAbleTitle]) {
                NumberField(t.able(aim), able, { able = it.take(6) }, unit = unit, whole = aim != Aim.Weight)
                val sure = known()
                if (sure != null && t.parse(able) == sure) Quiet(t[T.AimAbleKnown], Modifier.padding(top = 6.dp)) else if (aim == Aim.PullUps || aim == Aim.PushUps) Quiet(t[T.AimAbleNone], Modifier.padding(top = 6.dp))
            }
        }
        if (aim != Aim.Weight || exercise != null) item {
            Section(t[T.AimTarget]) {
                Choices(goals.targets(aim, t.parse(able)), { it == t.parse(target) }, { t.amount(aim, it) }) { target = t.number(it, 1) }
                NumberField(t[T.AimTarget], target, { target = it.take(6) }, Modifier.padding(top = 8.dp), unit = unit, whole = aim != Aim.Weight, last = true)
                t.problem(aim, proposal)?.let { Text(it, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyLarge) }
                proposal.reach?.let { reach -> SoftButton({ target = t.number(reach, 1) }, Modifier.padding(top = 8.dp)) { Text(t.with(T.AimTakeReach, t.amount(aim, reach))) } }
            }
        }
        item { Section(t[T.AimDays]) { WeekChoice({ it in days }, goals.full(aim, days.toSet())) { days = goals.toggle(aim, days.toSet(), it).sorted() } } }
        if (plan == null) return@Screen
        item {
            Panel(Modifier.padding(top = 20.dp)) {
                Headline(t.name(plan.programme), style = MaterialTheme.typography.headlineMedium)
                Text(t.length(plan), style = MaterialTheme.typography.titleSmall)
                t.hints(plan.programme).forEach { Quiet(it) }
            }
        }
        item { Weeks(plan.programme, plan.weeks, 0) }
        item {
            Column(Modifier.padding(vertical = 12.dp), Arrangement.spacedBy(10.dp)) {
                if (before != null) Quiet(t.with(T.AimReplaces, t.name(before)))
                Go(t[T.AimStart], { goals.start(plan.programme); onStarted() })
            }
        }
    }
    if (picking) ExercisePicker(t[T.LiftWhich], { picking = false }) { exerciseId = it.id; fresh() }
}
