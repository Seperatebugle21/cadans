package app.cadans.android.ui.social

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.cadans.android.ui.Figure
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalGround
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.onboarding.Toggle
import app.cadans.android.ui.parts.Button
import app.cadans.android.ui.parts.Choices
import app.cadans.android.ui.parts.Confirm
import app.cadans.android.ui.parts.Flush
import app.cadans.android.ui.parts.Line
import app.cadans.android.ui.parts.Meter
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Round
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.Section
import app.cadans.android.ui.parts.Stepper
import app.cadans.android.ui.parts.Together
import app.cadans.android.ui.parts.rows
import app.cadans.android.workout.Rest
import app.cadans.social.BreakReason
import app.cadans.social.ChallengeBoard
import app.cadans.social.ChallengeMode
import app.cadans.social.ChallengePeriod
import app.cadans.social.ChallengePhase
import app.cadans.social.Measure
import app.cadans.social.PeriodState
import app.cadans.social.Standing
import app.cadans.store.Days
import app.cadans.text.T

/** How far this week, or how far the group is. */
@Composable
fun progressText(board: ChallengeBoard): String {
    val t = LocalTexts.current
    val target = board.challenge.target ?: return ""
    val now = if (board.challenge.mode == ChallengeMode.Each) board.mine?.periods?.getOrNull(board.period ?: -1)?.total ?: 0 else board.challenge.total
    return t.with(T.ChallengeProgress, t.number(now.toDouble()), t.amount(board.challenge.measure, target))
}

@Composable
fun ChallengeScreen(go: Navigator, id: String) {
    val book = LocalCore.current.social ?: return
    val t = LocalTexts.current
    val state by book.state.collectAsStateWithLifecycle()
    val requests = rememberRequests()
    var leaving by remember { mutableStateOf(false) }
    var person by remember { mutableStateOf<Pair<String, String>?>(null) }
    LaunchedEffect(Unit) { requests.run(book::refresh) }
    val board = remember(state, id) { book.challenge(id) }
    Screen(t[T.Challenges], go::back) {
        item { Problem(requests) }
        if (board == null) return@Screen
        val challenge = board.challenge
        item {
            Text(t.title(challenge), style = MaterialTheme.typography.headlineSmall)
            Quiet(t.period(board))
            if (challenge.target != null && board.phase != ChallengePhase.Coming && (challenge.mode == ChallengeMode.Together || board.phase == ChallengePhase.Running)) {
                Text(progressText(board), Modifier.padding(top = 12.dp, bottom = 8.dp), style = Figure.small)
                Meter(board.progress ?: 0.0, 1.0, progressText(board))
            }
        }
        item { Section(t.of(challenge.mode)) {} }
        rows(board.standings) { standing ->
            val theirs = standing.person.id?.let { it to (standing.person.name ?: "") }?.takeIf { !standing.me }
            StandingRow(board, standing, theirs?.let { { person = it } })
        }
        val waiting = challenge.people.filter { !it.joined }
        if (waiting.isNotEmpty() && board.phase != ChallengePhase.Done) item {
            Column { waiting.forEach { Line(it.name ?: t[T.SomebodyElse], "", t[T.FriendWaiting]) } }
        }
        item {
            val now = board.mine?.periods?.getOrNull(board.period ?: -1)
            if (challenge.mode == ChallengeMode.Each && now != null && now.state == PeriodState.Running) {
                Section(t[T.ChallengeBreaks]) {
                    Flush({ requests.run { book.takeBreak(id, now.from, now.to, BreakReason.Rest, "") } }, enabled = !requests.busy) { Text(t[T.BreakTake]) }
                }
            }
            Section(t[T.ChallengeMeasure]) {
                Quiet(t.rule(challenge.measure))
                Quiet(t[T.ChallengeSees], Modifier.padding(top = 8.dp))
            }
            Flush({ leaving = true }, enabled = !requests.busy) { Text(t[T.ChallengeLeave], color = MaterialTheme.colorScheme.error) }
        }
    }
    if (leaving) Confirm(t[T.ChallengeLeave], t[T.ChallengeLeaveBody], t[T.ChallengeLeave], { leaving = false }) { requests.run { book.respond(id, false); go.back() } }
    person?.let { (who, name) -> PersonDialog(who, name, state?.friends?.firstOrNull { it.id == who }, requests, go) { person = null } }
}

@Composable
private fun StandingRow(board: ChallengeBoard, standing: Standing, onOpen: (() -> Unit)?) {
    val t = LocalTexts.current
    val name = if (standing.me) t[T.You] else standing.person.name ?: t[T.SomebodyElse]
    val notes = listOfNotNull(
        t.with(T.ChallengeRank, standing.rank).takeIf { board.challenge.mode == ChallengeMode.Most },
        t.with(T.ChallengeStreak, standing.streak).takeIf { board.challenge.mode == ChallengeMode.Each && standing.streak > 1 },
        t[T.ChallengeByHand].takeIf { standing.byHand },
    )
    Column {
        Line(name, t.amount(board.challenge.measure, standing.total), notes.joinToString(" · ").ifEmpty { null }, onOpen)
        if (board.challenge.mode == ChallengeMode.Each) Weeks(standing.periods)
    }
}

/** One mark for each week. The shape tells the state too, not only the colour. */
@Composable
private fun Weeks(weeks: List<ChallengePeriod>) {
    val t = LocalTexts.current
    val ink = LocalGround.current.mark
    val faint = LocalGround.current.outline
    val spoken = weeks.filter { it.state != PeriodState.Coming }.joinToString { "${t.date(it.from)}: ${t.of(it.state)}" }
    FlowRow(Modifier.padding(bottom = 12.dp).clearAndSetSemantics { contentDescription = spoken }, Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
        weeks.forEach { week ->
            Canvas(Modifier.size(16.dp)) {
                val line = 2.dp.toPx()
                val radius = size.minDimension / 2 - line / 2
                when (week.state) {
                    PeriodState.Reached -> drawCircle(ink)
                    PeriodState.Running -> drawCircle(ink, radius, style = Stroke(line))
                    PeriodState.Coming -> drawCircle(faint, line)
                    PeriodState.Excused, PeriodState.Rest -> for (y in listOf(0.35f, 0.65f)) drawLine(faint, Offset(size.width * 0.15f, size.height * y), Offset(size.width * 0.85f, size.height * y), line, StrokeCap.Round)
                    PeriodState.Missed -> drawLine(faint, Offset(size.width * 0.15f, size.height / 2), Offset(size.width * 0.85f, size.height / 2), line, StrokeCap.Round)
                }
            }
        }
    }
}

@Composable
fun NewChallengeScreen(go: Navigator) {
    val core = LocalCore.current
    val book = core.social ?: return
    val t = LocalTexts.current
    val state by book.state.collectAsStateWithLifecycle()
    val requests = rememberRequests()
    var draft by remember { mutableStateOf(book.draft()) }
    val me = state?.me ?: return
    val today = core.store.now.today()
    val starts = listOf(today, Days.shift(Days.startOfWeek(today), 7)).distinct()
    Screen(t[T.ChallengeNew], go::back) {
        item {
            Section(t[T.ChallengeWho]) {
                state?.accepted.orEmpty().forEach { friend ->
                    val on = friend.id in draft.people
                    Toggle(friend.name, null, on) {
                        val new = draft.copy(people = if (on) draft.people - friend.id else draft.people + friend.id)
                        draft = if (new.mode == ChallengeMode.Together) new.suggested() else new
                    }
                }
            }
            Section(t[T.ChallengeMeasure]) {
                Choices(Measure.entries.filter { !it.entered }, { it == draft.measure }, { t.of(it) }) { draft = draft.copy(measure = it).suggested() }
                Quiet(t.rule(draft.measure), Modifier.padding(top = 4.dp))
            }
            Section(t[T.ChallengeMode]) {
                Choices(ChallengeMode.entries.filter { it != ChallengeMode.Most || !me.minor }, { it == draft.mode }, { t.of(it) }) { draft = draft.copy(mode = it).suggested() }
                if (draft.mode != ChallengeMode.Most) {
                    Stepper(t[if (draft.mode == ChallengeMode.Each) T.ChallengeGoal else T.ChallengeGoalTogether], draft.target, draft.goals(me.minor).let { it.least..it.most }, draft.goals(me.minor).step) { draft = draft.copy(target = it) }
                }
            }
            Section(t[T.StartTime]) {
                Choices(starts, { it == draft.starts }, { if (it == today) t[T.Today] else "${t.weekdayShort(it)} ${t.date(it)}" }) { draft = draft.copy(starts = it) }
                Stepper(t[T.ChallengeLength], draft.periods, 1..draft.period.most) { draft = draft.copy(periods = it).let { d -> if (d.mode == ChallengeMode.Together) d.suggested() else d } }
            }
            Quiet(t[T.ChallengeSees])
            Problem(requests)
            Button({ requests.run { book.create(draft); go.back() } }, Modifier.padding(top = 16.dp).heightIn(min = 48.dp), enabled = !requests.busy && draft.people.isNotEmpty()) { Text(t[T.ChallengeSend]) }
        }
    }
}
