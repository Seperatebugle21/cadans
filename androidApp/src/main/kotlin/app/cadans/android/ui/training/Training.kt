package app.cadans.android.ui.training

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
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
import app.cadans.android.ui.parts.Confirm
import app.cadans.android.ui.parts.Edge
import app.cadans.android.ui.parts.Empty
import app.cadans.android.ui.parts.Entry
import app.cadans.android.ui.parts.Flush
import app.cadans.android.ui.parts.Glyph
import app.cadans.android.ui.parts.Go
import app.cadans.android.ui.parts.Headline
import app.cadans.android.ui.parts.LeadPanel
import app.cadans.android.ui.parts.Line
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Round
import app.cadans.android.ui.parts.Rule
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.Section
import app.cadans.android.ui.parts.SoftButton
import app.cadans.android.ui.parts.arrive
import app.cadans.android.ui.parts.grows
import app.cadans.android.ui.parts.rows
import app.cadans.app.GoalProgress
import app.cadans.app.Logged
import app.cadans.app.PlanState
import app.cadans.app.PlanToday
import app.cadans.app.PlannedDay
import app.cadans.home.Place
import app.cadans.model.ChallengeWork
import app.cadans.model.Routine
import app.cadans.model.Workout
import app.cadans.store.Days
import app.cadans.text.T
import app.cadans.training.CatchUp
import app.cadans.training.PlannedState
import app.cadans.training.TrainingPlan
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber

private data class TrainingData(val active: Workout?, val routines: List<Routine>, val next: Routine?, val diary: List<Logged>, val plan: PlanToday, val goal: GoalProgress?, val catchUp: CatchUp?, val rearranged: Boolean)

@Composable
fun TrainingScreen(go: Navigator) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val data = live { TrainingData(it.training.activeWorkout(), it.training.ownRoutines(), it.training.nextRoutine(), it.training.diary(), it.training.planToday(), it.training.goals.progress(), it.training.catchUp(), it.training.isRearranged()) }
    var all by remember { mutableStateOf(false) }
    val today = core.store.now.today()
    // The arrows go back to the weeks before.
    var week by rememberSaveable { mutableStateOf(today.toString()) }

    fun begin(routine: Routine?) {
        if (core.training.activeWorkout() == null) core.training.start(routine, routine?.name ?: t[T.WorkoutDefaultName])
        go.open(Route.ActiveWorkout)
    }
    Screen(t[T.TabTraining], actions = {
        Action(R.drawable.ic_accessibility, t[T.MuscleMap]) { go.open(Route.Muscles(MuscleView.Recovery.name)) }
        Action(R.drawable.ic_menu_book, t[T.ExerciseLibrary]) { go.open(Route.Exercises) }
    }) {
        if (data == null) return@Screen
        item {
            Column(Modifier.padding(bottom = 8.dp), Arrangement.spacedBy(10.dp)) {
                val next = data.next
                if (data.active != null) Go(t[T.ResumeWorkout], { go.open(Route.ActiveWorkout) })
                else if (next != null) {
                    Go("${t[T.StartWorkout]}: ${next.name}", { begin(next) })
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SoftButton({ begin(null) }) { Text(t[T.EmptyWorkout]) }
                        PlanChoice(data.plan)
                        Trained(go)
                    }
                    PlanNote(data.plan)
                } else Go(t[T.EmptyWorkout], { begin(null) })
                if (data.active != null || next == null) Trained(go)
            }
        }
        item {
            WeekOfDays(LocalDate.parse(week), null, { week = it.toString() }) { go.open(Route.Day(it.toString())) }
            Column {
                data.catchUp?.let { late -> LeadPanel(t.missed(late), t.fits(late), Modifier.padding(top = 8.dp)) { go.open(Route.Day(late.missed.day.toString())) } }
                if (data.rearranged) {
                    Quiet(t[T.CatchUpMoved], Modifier.padding(top = 8.dp))
                    Flush({ core.training.putBack() }) { Text(t[T.CatchUpBack]) }
                }
            }
        }
        item { LeadPanel(t[T.Progress], t[T.Progress_Lead], Modifier.padding(top = 18.dp)) { go.open(Route.Progress) } }
        item {
            Section(t[T.Routines], trailing = { Round(R.drawable.ic_add, t[T.NewRoutine], { go.open(Route.RoutineEditor()) }) }) {
                if (data.routines.isEmpty()) Empty(null, t[T.NoRoutinesBody], t[T.MakePlan]) { go.open(Route.Plan) }
            }
        }
        if (data.routines.isNotEmpty()) item {
            Shelf {
                data.routines.forEachIndexed { index, routine -> RoutineCard(routine, index, routine.id == data.next?.id, go, canStart = data.active == null) { begin(routine) } }
            }
        }
        if (data.routines.isNotEmpty()) item { Flush({ go.open(Route.Plan) }, Modifier.padding(top = 8.dp)) { Text(t[T.MakePlan]) } }
        item { GoalCard(data.goal, go) }
        item { SessionCards(go) }
        item { Section(t[T.History]) { if (data.diary.isEmpty()) Quiet(t[T.NoHistoryBody]) } }
        rows(if (all) data.diary else data.diary.take(8), { it.id }) { HistoryRow(it, go) }
        if (!all && data.diary.size > 8) item { Flush({ all = true }) { Text(t[T.All]) } }
    }
}

@Composable
private fun HistoryRow(logged: Logged, go: Navigator) {
    val t = LocalTexts.current
    logged.workout?.let { Entry(it.name, t.about(logged)) { go.open(Route.WorkoutDetail(it.id)) } }
    logged.work?.let { ChallengeWorkRow(it, t.about(logged), go) }
    logged.extra?.let { ExtraRow(it, t.about(logged), go) }
}

/** What was done for a challenge. It opens the challenge for as long as that is known. */
@Composable
fun ChallengeWorkRow(work: ChallengeWork, note: String, go: Navigator) {
    val t = LocalTexts.current
    val known = LocalCore.current.social?.challenge(work.challengeId) != null
    if (known) Entry(t.done(work), note, R.drawable.ic_trophy) { go.open(Route.Challenge(work.challengeId)) } else Line(t.done(work), "", note, icon = R.drawable.ic_trophy)
}

/** Leaves out what is planned for today, or takes that back. */
@Composable
fun PlanChoice(plan: PlanToday) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val today = core.store.now.today()
    val routine = plan.routine
    when (plan.state) {
        PlanState.Open -> if (routine != null) SoftButton({ core.training.skip(routine.id, today) }) { Text(t[T.Do_Skip]) }
        PlanState.Skipped -> if (routine != null) SoftButton({ core.training.unskip(routine.id, today) }) { Text(t[T.Do_Unskip]) }
        PlanState.None, PlanState.Done, PlanState.Rest -> Unit
    }
}

/** Says why there is nothing left to do today, and when the next training is. */
@Composable
private fun PlanNote(plan: PlanToday) {
    val t = LocalTexts.current
    val state = when (plan.state) {
        PlanState.None, PlanState.Open -> return
        PlanState.Done -> T.Day_Done
        PlanState.Skipped -> T.Day_Skipped
        PlanState.Rest -> T.Day_Rest
    }
    Quiet(listOfNotNull("${t[state]}.", plan.next?.let(t::next)).joinToString(" "))
}

/** A week with its days, and arrows to the weeks before. [shown] is a day in it. */
@Composable
fun WeekOfDays(shown: LocalDate, chosen: LocalDate?, onMove: (LocalDate) -> Unit, onPick: (LocalDate) -> Unit) {
    val today = LocalCore.current.store.now.today()
    val t = LocalTexts.current
    val week = live(also = shown) { it.training.weekOf(shown) to it.training.hasBefore(shown) }
    val first = week?.first?.first()?.day ?: Days.startOfWeek(shown)
    val now = today <= Days.shift(first, 6)
    Section(if (now) t[T.ThisWeek] else "${t.date(first)} – ${t.date(Days.shift(first, 6))}", trailing = {
        if (week?.second == true || !now) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Round(R.drawable.ic_chevron_left, t[T.WeekBefore], { onMove(Days.shift(shown, -7)) }, enabled = week?.second == true)
            Round(R.drawable.ic_chevron_right, t[T.WeekAfter], { onMove(minOf(Days.shift(shown, 7), today)) }, enabled = !now)
        }
    }) { if (week != null) PlannedWeek(week.first, today, chosen, onPick) }
}

/**
 * The days of this week with what is planned on them. A day tells with its shape what became of it, not only with its
 * colour. A tap opens the day. [chosen] is the day that is open, with a ring around it.
 */
@Composable
fun PlannedWeek(days: List<PlannedDay>, today: LocalDate, chosen: LocalDate? = null, onPick: (LocalDate) -> Unit) {
    val t = LocalTexts.current
    val ground = LocalGround.current
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), Arrangement.SpaceBetween) {
        days.forEach { day ->
            // Somebody can also train on a day without a plan.
            val state = day.trainings.map { it.state }.minByOrNull { it.ordinal } ?: PlannedState.Done.takeIf { day.trained }
            val (back, ink) = when (state) {
                PlannedState.Done -> ground.action to ground.onAction
                PlannedState.Open -> ground.pop to ground.onPop
                null -> Color.Transparent to ground.quiet
                else -> ground.panel to ground.ink
            }
            Column(
                Modifier.clip(MaterialTheme.shapes.medium).selectable(day.day == chosen, role = Role.Button, onClick = { onPick(day.day) }).clearAndSetSemantics {
                    contentDescription = t.spoken(day)
                    onClick(t[T.DayOpen]) { onPick(day.day); true }
                    role = Role.Button
                    selected = day.day == chosen
                }.padding(vertical = 4.dp),
                Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally,
            ) {
                Box(Modifier.size(42.dp).background(back, CircleShape).border(3.dp, if (day.day == chosen) ground.ink else Color.Transparent, CircleShape), contentAlignment = Alignment.Center) {
                    when (state) {
                        PlannedState.Done -> Glyph(R.drawable.ic_check, ink)
                        PlannedState.Open, PlannedState.Coming -> Glyph(R.drawable.ic_exercise, ink)
                        PlannedState.Skipped -> Glyph(R.drawable.ic_remove, ink)
                        PlannedState.Missed -> Glyph(R.drawable.ic_close, ink)
                        null -> Box(Modifier.size(6.dp).background(ground.outline, CircleShape))
                    }
                }
                Text(t.weekdayShort(day.day.dayOfWeek.isoDayNumber), color = if (day.day == today) ground.ink else ground.quiet, style = if (day.day == today) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelSmall)
            }
        }
    }
}

/** Cards next to each other that run off both edges of the screen, so it is clear that there are more. */
@Composable
fun Shelf(content: @Composable RowScope.() -> Unit) = Row(
    Modifier.layout { measurable, constraints ->
        val more = Edge.roundToPx()
        val placed = measurable.measure(constraints.copy(minWidth = 0, maxWidth = constraints.maxWidth + 2 * more))
        layout(constraints.maxWidth, placed.height) { placed.place(-more, 0) }
    }.horizontalScroll(rememberScrollState()).padding(horizontal = Edge).height(IntrinsicSize.Max),
    Arrangement.spacedBy(12.dp),
    content = content,
)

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
            if (routine.schedule != null) Text(t.of(routine.schedule), Modifier.padding(top = 6.dp), style = MaterialTheme.typography.titleSmall)
            Quiet(routine.exercises.take(4).joinToString { it.name }.ifEmpty { t.with(T.ExerciseCount, 0) }, Modifier.padding(top = 6.dp, bottom = 16.dp))
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (canStart) Round(R.drawable.ic_play_arrow, "${t[T.StartWorkout]}: ${routine.name}", onStart, strong = true)
                Spacer(Modifier.weight(1f))
                Box {
                    Round(R.drawable.ic_more_vert, "${t[T.More]}: ${routine.name}", { menu = true })
                    DropdownMenu(menu, { menu = false }) {
                        DropdownMenuItem({ Text(t[T.ChooseDays]) }, { menu = false; go.open(Route.RoutineEditor(routine.id)) })
                        DropdownMenuItem({ Text(t[T.Edit]) }, { menu = false; go.open(Route.RoutineEditor(routine.id)) })
                        if (core.social?.canSend == true && routine.exercises.isNotEmpty()) DropdownMenuItem({ Text(t[T.RoutineSend]) }, { menu = false; go.open(Route.SendRoutine(routine.id)) })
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
