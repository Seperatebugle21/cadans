package app.cadans.android.ui.social

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.cadans.android.R
import app.cadans.android.camera.hasCamera
import app.cadans.android.ui.Figure
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalGround
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.Route
import app.cadans.android.ui.onboarding.Toggle
import app.cadans.android.ui.parts.Arrow
import app.cadans.android.ui.parts.Button
import app.cadans.android.ui.parts.Choices
import app.cadans.android.ui.parts.Confirm
import app.cadans.android.ui.parts.DayLine
import app.cadans.android.ui.parts.Edge
import app.cadans.android.ui.parts.Entry
import app.cadans.android.ui.parts.Field
import app.cadans.android.ui.parts.Flush
import app.cadans.android.ui.parts.Glyph
import app.cadans.android.ui.parts.Go
import app.cadans.android.ui.parts.Headline
import app.cadans.android.ui.parts.Line
import app.cadans.android.ui.parts.Meter
import app.cadans.android.ui.parts.NumberField
import app.cadans.android.ui.parts.Panel
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Rolling
import app.cadans.android.ui.parts.Round
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.Section
import app.cadans.android.ui.parts.Segments
import app.cadans.android.ui.parts.Sheet
import app.cadans.android.ui.parts.SoftButton
import app.cadans.android.ui.parts.Stepper
import app.cadans.android.ui.parts.Tick
import app.cadans.android.ui.parts.Together
import app.cadans.android.ui.parts.rememberDraft
import app.cadans.android.ui.parts.rememberGrowth
import app.cadans.android.ui.parts.rows
import app.cadans.android.ui.settings.rememberReminderSwitch
import app.cadans.android.ui.training.CountDialog
import app.cadans.android.ui.training.HoldDialog
import app.cadans.android.workout.Rest
import app.cadans.app.Reminder
import app.cadans.app.SocialBook
import app.cadans.social.BreakReason
import app.cadans.social.BreakRule
import app.cadans.social.Challenge
import app.cadans.social.ChallengeBoard
import app.cadans.social.ChallengeBreak
import app.cadans.social.ChallengeDraft
import app.cadans.social.ChallengeMode
import app.cadans.social.ChallengePeriod
import app.cadans.social.ChallengePerson
import app.cadans.social.ChallengePhase
import app.cadans.social.Growth
import app.cadans.social.Measure
import app.cadans.social.MediaFile
import app.cadans.social.Nudge
import app.cadans.social.Period
import app.cadans.social.PeriodState
import app.cadans.social.Person
import app.cadans.social.ProofRule
import app.cadans.social.Reading
import app.cadans.social.SocialMe
import app.cadans.social.SocialState
import app.cadans.social.Standing
import app.cadans.social.ToConfirm
import app.cadans.store.Days
import app.cadans.text.T
import kotlinx.coroutines.flow.map
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlin.math.roundToInt

@Composable
fun ChallengeScreen(go: Navigator, id: String) {
    val book = LocalCore.current.social ?: return
    val t = LocalTexts.current
    val state by book.state.collectAsStateWithLifecycle()
    val requests = rememberRequests()
    var round by rememberSaveable { mutableStateOf<Int?>(null) }
    // The days of the others come with a request of their own, which does not change the state.
    var loaded by remember { mutableIntStateOf(0) }
    var leaving by remember { mutableStateOf(false) }
    var stopping by remember { mutableStateOf(false) }
    var inviting by remember { mutableStateOf(false) }
    var pausing by remember { mutableStateOf(false) }
    var person by remember { mutableStateOf<Pair<String, String>?>(null) }
    var cheering by remember { mutableStateOf<ChallengePerson?>(null) }
    val reminder = rememberReminderSwitch(Reminder.Challenge)
    fun act(action: suspend () -> Unit) = requests.run { action(); loaded++ }
    LaunchedEffect(id) { act { book.refresh(); book.open(id) } }
    val board = remember(state, id, round, loaded) { book.challenge(id, round) }
    val free = !requests.busy
    val suspended = state?.me?.suspended == true
    Screen(board?.let { t.title(it.challenge) } ?: t[T.Challenges], go::back) {
        item { Problem(requests) }
        if (board == null) return@Screen
        val challenge = board.challenge
        item { Header(board) { round = it } }
        if (!challenge.joined) {
            item {
                Join(challenge, free && !suspended) { joins, team ->
                    // The reminder is on by itself, but the phone still has to allow notifications.
                    if (joins && reminder.on) reminder.set(true) {}
                    act { book.respond(id, joins, team); if (joins) book.open(id) else go.back() }
                }
            }
        } else if (challenge.measure.entered && board.round == board.currentRound) {
            item { EnterPanel(board, free) { day, amount, camera, note, media -> act { book.enter(id, day, amount, camera, note, media) } } }
        }
        items(board.breaksToAnswer, { "break${it.second.id}" }) { (who, pause) ->
            BreakToAnswer(who, pause, free) { yes -> act { book.answerBreak(id, pause.id, yes) } }
        }
        if (board.toConfirm.isNotEmpty()) item { Section(t[T.ConfirmTitle]) {} }
        items(board.toConfirm, { "${it.person.id}${it.score.day}" }) { one ->
            ConfirmPanel(book, board, one, free) { yes -> one.person.id?.let { act { book.confirm(id, it, one.score.day, yes) } } }
        }
        if (board.teams.isNotEmpty()) item { Teams(board) }
        item { Section(t.of(challenge.mode)) {} }
        rows(board.standings) { standing ->
            val theirs = standing.person.id?.let { it to (standing.person.name ?: "") }?.takeIf { !standing.me }
            StandingRow(board, standing, theirs?.let { { person = it } })
        }
        val idle = if (challenge.joined && !suspended) book.idle(id) else emptyList()
        if (idle.isNotEmpty()) item {
            Section(t[T.NudgeOpen]) {
                idle.forEach { who -> IdleRow(who, sent = who.id?.let { book.nudged(id, it) } == true, free) { cheering = who } }
            }
        }
        val waiting = challenge.people.filter { !it.joined }
        if (waiting.isNotEmpty() && board.phase != ChallengePhase.Done) rows(waiting) { PersonRow(it.name ?: t[T.SomebodyElse], t[T.FriendWaiting], null) }
        if (challenge.joined) item { Column(Modifier.padding(top = 12.dp)) { Entry(t[T.Posts], icon = R.drawable.ic_chat_bubble) { go.open(Route.Posts(id)) } } }
        val pauses = board.mine?.person?.breaks.orEmpty()
        val canPause = challenge.joined && challenge.mode == ChallengeMode.Each && challenge.breaks != BreakRule.None && board.phase != ChallengePhase.Done
        if (canPause || pauses.isNotEmpty()) item {
            Section(t[T.ChallengeBreaks]) {
                pauses.forEach { pause -> MyBreak(pause, free) { act { book.cancelBreak(id, pause.id) } } }
                if (canPause) SoftButton({ pausing = true }, Modifier.padding(top = 8.dp), enabled = free && !suspended) { Text(t[if (challenge.breaks == BreakRule.Ask) T.BreakAskFor else T.BreakTake]) }
            }
        }
        item {
            Section(t[T.ChallengeMeasure]) {
                Quiet(t.rule(challenge.measure))
                t.agreements(challenge).forEach { (name, value) -> Line(name, value) }
                Quiet(t[T.ChallengeSees], Modifier.padding(top = 8.dp))
            }
        }
        item {
            Column(Modifier.padding(top = 12.dp), Arrangement.spacedBy(4.dp)) {
                if (challenge.mine == true && board.phase != ChallengePhase.Done && !suspended) SoftButton({ inviting = true }, enabled = free) { Glyph(R.drawable.ic_group_add); Text(t[T.GroupInvite], Modifier.padding(start = 10.dp)) }
                if (challenge.mine == true && challenge.repeats && challenge.stopped == null) Flush({ stopping = true }, enabled = free) { Text(t[T.ChallengeStop]) }
                if (challenge.joined) Flush({ leaving = true }, enabled = free) { Text(t[T.ChallengeLeave], color = MaterialTheme.colorScheme.error) }
            }
        }
    }
    if (leaving) Confirm(t[T.ChallengeLeave], t[T.ChallengeLeaveBody], t[T.ChallengeLeave], { leaving = false }) { requests.run { book.respond(id, false); go.back() } }
    if (stopping && board != null) Confirm(t[T.ChallengeStop], t.with(T.ChallengeStopBody, t.date(board.ends)), t[T.ChallengeStop], { stopping = false }) { act { book.stopRepeating(id) } }
    if (pausing && board != null) Sheet({ pausing = false }) { BreakForm(board) { from, to, reason, note -> pausing = false; act { book.takeBreak(id, from, to, reason, note) } } }
    if (inviting && board != null) Sheet({ inviting = false }) {
        val known = board.challenge.people.map { it.id }.toSet()
        val others = remember(state) { whoCanJoin(book, state, board.challenge.group).filter { it.id !in known } }
        InviteForm(others) { people -> inviting = false; act { book.inviteTo(id, people) } }
    }
    cheering?.let { who ->
        Sheet({ cheering = null }) { Cheer(who.name ?: t[T.SomebodyElse]) { words -> cheering = null; who.id?.let { act { book.nudge(id, it, words) } } } }
    }
    person?.let { (who, name) ->
        val more = if (board?.challenge?.mine == true) listOf(t[T.ChallengeRemove] to { act { book.removeFrom(id, who) } }) else emptyList()
        PersonDialog(who, name, state?.friends?.firstOrNull { it.id == who }, requests, go, more) { person = null }
    }
}

/** Somebody who still has something to do today, with a button to send a few words. */
@Composable
private fun IdleRow(who: ChallengePerson, sent: Boolean, free: Boolean, onCheer: () -> Unit) {
    val t = LocalTexts.current
    val name = who.name ?: t[T.SomebodyElse]
    Row(Modifier.fillMaxWidth().heightIn(min = 68.dp).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Initial(name)
        Text(name, Modifier.weight(1f).padding(horizontal = 14.dp), style = MaterialTheme.typography.titleMedium)
        if (sent) Quiet(t[T.NudgeSent]) else SoftButton(onCheer, enabled = free) { Text(t[T.NudgeSend]) }
    }
}

/** Fixed sentences, so that nobody can send something mean. */
@Composable
private fun ColumnScope.Cheer(name: String, onSend: (Nudge) -> Unit) {
    val t = LocalTexts.current
    Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
        Headline(t.with(T.NudgeTo, name), style = MaterialTheme.typography.headlineSmall)
        Quiet(t.with(T.NudgeNote, name), Modifier.padding(top = 6.dp, bottom = 10.dp))
        Nudge.entries.forEach { words -> Entry(t.of(words), trailing = { Glyph(R.drawable.ic_send) }) { onSend(words) } }
    }
}

/** Friends, or everybody in the group of the challenge. */
private fun whoCanJoin(book: SocialBook, state: SocialState?, group: String?): List<Person> {
    val friends = state?.accepted.orEmpty().map { Person(it.id, it.name) }
    val members = group?.let(book::group)?.people.orEmpty().filter { it.joined && it.id != state?.me?.id }.mapNotNull { p -> p.id?.let { Person(it, p.name ?: "") } }
    return if (group == null) friends else members
}

@Composable
private fun Header(board: ChallengeBoard, onRound: (Int) -> Unit) {
    val t = LocalTexts.current
    val challenge = board.challenge
    Row(verticalAlignment = Alignment.CenterVertically) {
        Quiet(t.period(board), Modifier.weight(1f))
        if (board.currentRound > 0) {
            Round(R.drawable.ic_chevron_left, t[T.ChallengeRoundBefore], { onRound(board.round - 1) }, enabled = board.round > 0)
            Round(R.drawable.ic_chevron_right, t[T.ChallengeRoundNext], { onRound(board.round + 1) }, Modifier.padding(start = 8.dp), enabled = board.round < board.currentRound)
        }
    }
    val mine = board.mine
    if (challenge.isHabit && mine != null) {
        if (mine.streak > 0) Rolling(t.with(T.ChallengeStreak, mine.streak), Figure.small, Modifier.padding(top = 16.dp))
    } else if (challenge.target != null && board.phase != ChallengePhase.Coming && (challenge.mode == ChallengeMode.Together || board.phase == ChallengePhase.Running)) {
        Text(t.progress(board), Modifier.padding(top = 16.dp, bottom = 10.dp), style = Figure.small)
        Meter(board.progress ?: 0.0, 1.0, t.progress(board))
        t.next(board)?.let { Quiet(it, Modifier.padding(top = 10.dp)) }
    } else if (challenge.mode == ChallengeMode.Most && mine != null && mine.total > 0) {
        Rolling(t.with(T.ChallengeRank, mine.rank), Figure.medium, Modifier.padding(top = 16.dp))
    }
    if (mine?.out == true) Text(t[T.ChallengeOut], Modifier.padding(top = 10.dp), style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun Join(challenge: Challenge, free: Boolean, onAnswer: (Boolean, Int?) -> Unit) {
    val t = LocalTexts.current
    var team by rememberSaveable { mutableIntStateOf(0) }
    val teams = challenge.teams.orEmpty()
    Panel(Modifier.padding(top = 16.dp)) {
        Text(t.with(T.ChallengeInvite, challenge.by ?: t[T.SomebodyElse]), style = MaterialTheme.typography.titleMedium)
        Quiet(t[T.ChallengeSees], Modifier.padding(vertical = 8.dp))
        if (teams.isNotEmpty()) {
            Text(t[T.ChallengeTeamChoose], Modifier.padding(top = 4.dp, bottom = 8.dp), style = MaterialTheme.typography.titleSmall)
            Choices(teams.indices.toList(), { it == team }, { teams[it] }) { team = it }
        }
        Answer(t[T.ChallengeJoin], t[T.DeclineRequest], free, Modifier.padding(top = 12.dp)) { yes -> onAnswer(yes, team.takeIf { teams.isNotEmpty() }) }
    }
}

/** Where somebody enters repetitions or ticks off a habit, for today or a day that is still open. */
@Composable
private fun EnterPanel(board: ChallengeBoard, free: Boolean, onEnter: (LocalDate, Int, Boolean, String, MediaFile?) -> Unit) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val challenge = board.challenge
    val today = core.store.now.today()
    val latest = minOf(today, board.ends)
    if (!board.open(latest)) return
    var day by remember(board.round) { mutableStateOf(latest) }
    val score = board.mineOn(day)
    val had = score?.extra ?: 0
    var text by rememberDraft(day.toString(), had) { if (had > 0) "$had" else "" }
    var note by rememberDraft(day.toString(), score?.note) { score?.note ?: "" }
    var camera by remember(day) { mutableStateOf(false) }
    var counting by remember { mutableStateOf(false) }
    var holding by remember { mutableStateOf(false) }
    val picked = rememberPicked()
    val shows = challenge.proof != ProofRule.None || challenge.confirmations > 0
    val done = challenge.measure == Measure.Done
    fun send(amount: Int) {
        onEnter(day, amount, camera, note, picked.ready?.file)
        picked.ready = null
    }
    Panel(Modifier.padding(top = 16.dp)) {
        if (done) {
            val on = had > 0
            Row(Modifier.fillMaxWidth().toggleable(on, enabled = free, role = Role.Checkbox) { send(if (on) 0 else 1) }.heightIn(min = 64.dp), verticalAlignment = Alignment.CenterVertically) {
                Headline(if (day == today) t[T.EntryDone] else t.relative(day), Modifier.weight(1f).padding(end = 12.dp), MaterialTheme.typography.headlineSmall)
                Tick(on, size = 60.dp)
            }
        } else {
            val amount = text.toIntOrNull() ?: 0
            val timed = challenge.measure == Measure.Seconds
            val move = if (timed) null else remember(challenge.what) { core.training.moveFor(challenge.what.orEmpty()) }
            fun add(more: Int) {
                text = "${(amount + more).coerceAtMost(challenge.measure.perDay)}"
            }
            Text(if (day == today) t[T.EntryToday] else t.relative(day), Modifier.padding(bottom = 10.dp), style = MaterialTheme.typography.titleMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                NumberField(challenge.what.orEmpty(), text, { text = it.take(4); camera = false }, Modifier.weight(1f), whole = true, last = true)
                if (move != null && hasCamera()) Round(R.drawable.ic_photo_camera, t[T.CountWithCamera], { counting = true }, Modifier.padding(start = 10.dp).size(56.dp))
                if (timed) Round(R.drawable.ic_timer, t[T.HoldTimer], { holding = true }, Modifier.padding(start = 10.dp).size(56.dp))
            }
            FlowRow(Modifier.padding(vertical = 10.dp), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
                (if (timed) listOf(10, 30, 60) else listOf(5, 10, 25)).forEach { more -> SoftButton({ add(more); camera = false }) { Text("+${t.count(challenge.measure, more)}") } }
            }
            if (counting && move != null) CountDialog(challenge.what.orEmpty(), move, { counting = false }, { counted -> counting = false; camera = had == 0 && amount == 0; add(counted) })
            if (holding) HoldDialog(challenge.what.orEmpty(), board.left.takeIf { day == today }, { holding = false }) { seconds -> holding = false; add(seconds) }
            if (shows) Field(note, { note = it.take(200) }, Modifier.fillMaxWidth(), label = { Text(t[T.EntryNote]) }, singleLine = true)
            if (challenge.proof != ProofRule.None) PickMedia(picked, t[T.EntryProof], challenge.proof)
            Go(t[T.Save], { send(amount) }, Modifier.padding(top = 12.dp), enabled = free && !picked.working && (amount != had || picked.ready != null || note != (score?.note ?: "")) && amount <= challenge.measure.perDay, icon = R.drawable.ic_check)
        }
        if (done && challenge.proof != ProofRule.None) PickMedia(picked, t[T.EntryProof], challenge.proof)
        if (done && picked.ready != null) Go(t[T.Save], { send(1) }, Modifier.padding(top = 12.dp), enabled = free, icon = R.drawable.ic_check)
        if (score != null && had > 0 && shows) Text(t.of(score.state), Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleSmall)
        if (board.starts < latest) DayLine(t[T.DateLabel], day, latest, board.starts) { day = it }
    }
}

@Composable
private fun LazyItemScope.ConfirmPanel(book: SocialBook, board: ChallengeBoard, one: ToConfirm, free: Boolean, onAnswer: (Boolean) -> Unit) {
    val t = LocalTexts.current
    val name = one.person.name ?: t[T.SomebodyElse]
    Panel(Modifier.animateItem().padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Initial(name)
            Result(
                name, listOfNotNull(t.relative(one.score.day), if (one.score.camera) t[T.EntryCounted] else null).joinToString(" · "),
                if (board.challenge.measure == Measure.Done) board.challenge.what.orEmpty() else t.amount(board.challenge.measure, one.score.value), Modifier.weight(1f).padding(start = 12.dp),
            )
        }
        one.score.note?.let { Text(it, Modifier.padding(top = 12.dp)) }
        one.score.media?.let { Media(book, it, one.score.video, null, null, if (one.score.video) t[T.VideoPlay] else t.with(T.PhotoOf, name), Modifier.padding(top = 12.dp)) }
        Answer(t[T.ConfirmYes], t[T.ConfirmNo], free, Modifier.padding(top = 14.dp), onAnswer)
    }
}

@Composable
private fun LazyItemScope.BreakToAnswer(who: ChallengePerson, pause: ChallengeBreak, free: Boolean, onAnswer: (Boolean) -> Unit) {
    val t = LocalTexts.current
    Panel(Modifier.animateItem().padding(top = 16.dp)) {
        Text(t.with(T.BreakAnswer, who.name ?: t[T.SomebodyElse]), style = MaterialTheme.typography.titleMedium)
        Quiet(listOfNotNull(t.span(pause.from, pause.to), pause.reason?.let { t.of(it) }).joinToString(" · "), Modifier.padding(top = 4.dp))
        pause.note?.takeIf { it.isNotEmpty() }?.let { Text(it, Modifier.padding(top = 8.dp)) }
        Answer(t[T.BreakApprove], t[T.DeclineRequest], free, Modifier.padding(top = 14.dp), onAnswer)
    }
}

@Composable
private fun MyBreak(pause: ChallengeBreak, free: Boolean, onCancel: () -> Unit) {
    val t = LocalTexts.current
    Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(t.span(pause.from, pause.to), style = MaterialTheme.typography.titleMedium)
            Quiet(listOfNotNull(pause.reason?.let { t.of(it) }, t.of(pause.state)).joinToString(" · "))
        }
        Round(R.drawable.ic_close, t[T.BreakCancel], onCancel, enabled = free)
    }
}

@Composable
private fun ColumnScope.BreakForm(board: ChallengeBoard, onSend: (LocalDate, LocalDate, BreakReason, String) -> Unit) {
    val t = LocalTexts.current
    val today = LocalCore.current.store.now.today()
    val now = board.period?.let { board.mine?.periods?.getOrNull(it) }
    val last = board.challenge.ends ?: Days.shift(today, 90)
    var from by remember { mutableStateOf(maxOf(today, board.starts)) }
    var to by remember { mutableStateOf(maxOf(now?.to ?: board.starts, board.starts)) }
    var reason by rememberSaveable { mutableStateOf(BreakReason.Rest) }
    var note by rememberSaveable { mutableStateOf("") }
    val ask = board.challenge.breaks == BreakRule.Ask
    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Edge).padding(bottom = 32.dp), Arrangement.spacedBy(8.dp)) {
        Headline(t[if (ask) T.BreakAskFor else T.BreakTake], style = MaterialTheme.typography.headlineSmall)
        DayLine(t[T.BreakFrom], from, last, board.starts) { from = it; if (to < it) to = it }
        DayLine(t[T.BreakTo], to, last, from) { to = it }
        Choices(BreakReason.entries, { it == reason }, { t.of(it) }) { reason = it }
        if (ask) Field(note, { note = it.take(200) }, Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text(t[T.EntryNote]) }, singleLine = true)
        Quiet(t[T.BreakBody], Modifier.padding(vertical = 8.dp))
        Go(t[if (ask) T.BreakAskFor else T.BreakTake], { onSend(from, to, reason, note) })
    }
}

@Composable
private fun ColumnScope.InviteForm(people: List<Person>, onInvite: (Set<String>) -> Unit) {
    val t = LocalTexts.current
    var chosen by remember { mutableStateOf(emptySet<String>()) }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Edge).padding(bottom = 32.dp)) {
        Headline(t[T.GroupInvite], style = MaterialTheme.typography.headlineSmall)
        PickPeople(people, chosen) { chosen = it }
        Go(t[T.ChallengeSend], { onInvite(chosen) }, Modifier.padding(top = 16.dp), enabled = chosen.isNotEmpty(), icon = R.drawable.ic_send)
    }
}

@Composable
private fun Teams(board: ChallengeBoard) {
    val t = LocalTexts.current
    val most = board.teams.maxOf { it.average }.coerceAtLeast(1.0)
    Section(t[T.ChallengeTeams]) {
        board.teams.forEach { team ->
            val amount = t.with(T.ChallengeTeamAverage, t.amount(board.challenge.measure, team.average.roundToInt()))
            Column(Modifier.padding(vertical = 10.dp)) {
                Text("${team.rank}. ${team.name}", style = MaterialTheme.typography.titleLarge)
                Quiet("${t.people(team.people)} · $amount", Modifier.padding(bottom = 8.dp))
                Meter(team.average, most, "${team.name}: $amount")
            }
        }
    }
}

/** A name with what that person did. The amount goes below the name when there is no room next to it. */
@Composable
private fun Result(name: String, note: String, amount: String, modifier: Modifier) {
    FlowRow(modifier, Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.padding(end = 12.dp)) {
            Text(name, style = MaterialTheme.typography.titleMedium)
            if (note.isNotEmpty()) Quiet(note)
        }
        Text(amount, style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
private fun StandingRow(board: ChallengeBoard, standing: Standing, onOpen: (() -> Unit)?) {
    val t = LocalTexts.current
    val challenge = board.challenge
    val name = if (standing.me) t[T.You] else standing.person.name ?: t[T.SomebodyElse]
    val notes = listOfNotNull(
        t.with(T.ChallengeRank, standing.rank).takeIf { challenge.mode == ChallengeMode.Most },
        standing.person.team?.let { challenge.teams?.getOrNull(it) },
        t.with(T.ChallengeStreak, standing.streak).takeIf { challenge.mode == ChallengeMode.Each && standing.streak > 1 },
        t[T.ChallengeOut].takeIf { standing.out },
        t[T.ScoreUnusual].takeIf { standing.unusual } ?: t[T.ChallengeByHand].takeIf { standing.byHand && !challenge.measure.entered },
    )
    val touch = if (onOpen != null) Modifier.clickable(role = Role.Button, onClick = onOpen) else Modifier
    Column(touch.fillMaxWidth().padding(vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Initial(standing.person.name ?: name)
            Result(name, notes.joinToString(" · "), t.amount(challenge.measure, standing.total), Modifier.weight(1f).padding(start = 14.dp))
        }
        when (challenge.mode) {
            ChallengeMode.Each -> Marks(standing.near, Modifier.padding(top = 12.dp))
            else -> Meter(standing.total.toDouble(), board.standings.maxOf { it.total }.toDouble(), "$name: ${t.amount(challenge.measure, standing.total)}", Modifier.padding(top = 12.dp))
        }
    }
}

/** One mark for each day, week or month. The shape tells the state too, not only the colour. */
@Composable
private fun Marks(periods: List<ChallengePeriod>, modifier: Modifier = Modifier) {
    val t = LocalTexts.current
    val ground = LocalGround.current
    val grown = rememberGrowth()
    val spoken = periods.groupingBy { it.state }.eachCount().filterKeys { it != PeriodState.Coming }.map { (state, count) -> "${t.of(state)}: $count" }.joinToString()
    val many = periods.size > 14
    val cell = if (many) 16.dp else 24.dp
    val gap = if (many) 6.dp else 9.dp
    BoxWithConstraints(modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = spoken }) {
        val across = ((maxWidth + gap) / (cell + gap)).toInt().coerceAtLeast(1)
        val down = (periods.size + across - 1) / across
        Canvas(Modifier.fillMaxWidth().height((cell + gap) * down - gap)) {
            val step = (cell + gap).toPx()
            val line = 2.5.dp.toPx()
            periods.forEachIndexed { i, period ->
                // One after the other, from left to right.
                val part = (grown() * periods.size - i * 0.6f).coerceIn(0f, 1f)
                val middle = Offset(i % across * step + cell.toPx() / 2, i / across * step + cell.toPx() / 2)
                val r = cell.toPx() / 2 * part
                fun stripe(y: Float) = drawLine(ground.outline, middle + Offset(-r * 0.7f, y), middle + Offset(r * 0.7f, y), line, StrokeCap.Round)
                when (period.state) {
                    PeriodState.Reached -> drawCircle(ground.mark, r, middle)
                    PeriodState.Running -> drawCircle(ground.mark, (r - line / 2).coerceAtLeast(0f), middle, style = Stroke(line))
                    PeriodState.Coming -> drawCircle(ground.outline, line, middle)
                    PeriodState.Excused, PeriodState.Rest -> { stripe(-r * 0.3f); stripe(r * 0.3f) }
                    PeriodState.Missed -> stripe(0f)
                }
            }
        }
    }
}

@Composable
fun NewChallengeScreen(go: Navigator, group: String?) {
    val core = LocalCore.current
    val book = core.social ?: return
    val t = LocalTexts.current
    val state by book.state.collectAsStateWithLifecycle()
    val requests = rememberRequests()
    var draft by remember { mutableStateOf<ChallengeDraft?>(null) }
    val reminder = rememberReminderSwitch(Reminder.Challenge)

    /** What the app made of a sentence, before the person agrees with it. */
    var read by remember { mutableStateOf<Reading?>(null) }
    val me = state?.me ?: return
    val today = core.store.now.today()
    val others = remember(state) { whoCanJoin(book, state, group) }

    // A challenge that starts in a group is for everybody there, until somebody chooses otherwise.
    fun choose(new: ChallengeDraft) {
        draft = book.tidy(new.copy(group = group, people = if (group != null) others.map { it.id }.toSet() else new.people, growth = new.growth.takeIf { book.canGrow }))
    }
    BackHandler(draft != null) { draft = null }
    val now = draft
    Screen(if (now == null) t[T.ChallengeNew] else t.title(now), { if (draft != null) draft = null else go.back() }) {
        if (now == null) {
            item { SayChallenge(book) { read = it; choose(it.draft) } }
            item { Section(t[T.ChallengeReady]) {} }
            items(book.presets()) { preset ->
                val ready = remember { preset.draft(today, t.what(preset)) }
                Panel(Modifier.padding(vertical = 6.dp), { read = null; choose(ready) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).padding(end = 12.dp)) {
                            Headline(t.title(ready), style = MaterialTheme.typography.headlineSmall)
                            Quiet(if (ready.repeats) t[T.ChallengeRepeats] else t.length(ready.period, ready.periods), Modifier.padding(top = 4.dp))
                        }
                        Arrow()
                    }
                }
            }
            item { Go(t[T.ChallengeOwn], { read = null; choose(book.draft()) }, Modifier.padding(top = 16.dp)) }
        } else {
            item {
                read?.let {
                    Quiet(t[T.SayCheck])
                    if (it.limited) Text(t[T.SayLimits], Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium)
                }
                ChallengeForm(book, now, me, others, today) { draft = it }
                Problem(requests)
                Go(
                    t[if (now.people.isEmpty()) T.ChallengeStart else T.ChallengeSend], { requests.run { go.replace(Route.Challenge(book.create(now))) }; if (reminder.on) reminder.set(true) {} }, Modifier.padding(top = 20.dp),
                    enabled = !requests.busy && now.complete, icon = if (now.people.isEmpty()) R.drawable.ic_flag else R.drawable.ic_send,
                )
            }
        }
    }
}

/** Somebody says in their own words what they want, and the app fills in the form. */
@Composable
private fun SayChallenge(book: SocialBook, onRead: (Reading) -> Unit) {
    val t = LocalTexts.current
    val keyboard = LocalSoftwareKeyboardController.current
    var said by rememberSaveable { mutableStateOf("") }
    var unclear by rememberSaveable { mutableStateOf(false) }
    fun make() {
        val read = book.read(said)
        unclear = read == null
        if (read != null) {
            keyboard?.hide()
            onRead(read)
        }
    }
    val title = t[T.SayTitle]
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
        Field(
            said, { said = it.take(300) }, Modifier.fillMaxWidth().semantics { contentDescription = title }, placeholder = { Text(t[T.SayHint]) }, minLines = 2,
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Go), keyboardActions = KeyboardActions(onGo = { make() }),
        )
        AnimatedVisibility(unclear) { Text(t[T.SayUnclear], style = MaterialTheme.typography.labelLarge) }
        Go(t[T.SayMake], ::make, enabled = said.trim().length >= 3, icon = R.drawable.ic_wand_stars)
        Quiet(t[T.SayRules])
    }
}

/** A goal that goes up, and where that leads to. */
@Composable
private fun Grow(draft: ChallengeDraft, minor: Boolean, can: Boolean, onChange: (ChallengeDraft) -> Unit) {
    val t = LocalTexts.current
    val steps = draft.steps(minor)
    val growth = draft.growth
    Column {
        if (!can) {
            Quiet(t[T.ChallengeGrowOld], Modifier.padding(vertical = 12.dp))
            return@Column
        }
        Toggle(t[T.ChallengeGrow], null, growth != null) { onChange(draft.copy(growth = if (growth == null) Growth(steps.suggestion) else null)) }
        if (growth == null) return@Column
        Stepper(t[T.ChallengeGrowStep], growth.step, steps.least..steps.most, steps.step, { t.count(draft.measure, it) }) { onChange(draft.copy(growth = growth.copy(step = it, top = null))) }
        Text(t[T.ChallengeGrowWhen], Modifier.padding(top = 10.dp, bottom = 8.dp), style = MaterialTheme.typography.titleMedium)
        Choices(draft.rhythms, { it == growth.every }, { t.every(draft.period, it) }) { onChange(draft.copy(growth = growth.copy(every = it, top = null))) }
        Column(Modifier.padding(top = 8.dp)) { t.path(draft).forEach { (at, goal) -> Line(at, goal) } }
        growth.top?.let { Quiet("${t[T.ChallengeGrowTop]} ${t.count(draft.measure, it)}") }
        Quiet(t.sum(draft), Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun ChallengeForm(book: SocialBook, draft: ChallengeDraft, me: SocialMe, others: List<Person>, today: LocalDate, onChange: (ChallengeDraft) -> Unit) {
    val t = LocalTexts.current
    var more by rememberSaveable { mutableStateOf(false) }

    // Some changes make the old goal meaningless. Then the app suggests a new one.
    fun set(new: ChallengeDraft, goalToo: Boolean = false) = onChange(book.tidy(if (goalToo) new.suggested() else new))
    val together = draft.mode == ChallengeMode.Together
    Section(t[T.ChallengeWho]) {
        PickPeople(others, draft.people) { set(draft.copy(people = it), together) }
        if (draft.people.isEmpty() && others.isNotEmpty()) Quiet(t[T.ChallengeAlone])
    }
    Section(t[T.ChallengeMeasure]) {
        Choices(book.measures, { it == draft.measure }, { t.of(it) }) { set(draft.copy(measure = it), true) }
        if (draft.measure.entered) Field(draft.what, { onChange(draft.copy(what = it.take(60))) }, Modifier.fillMaxWidth().padding(top = 10.dp), label = { Text(t.question(draft.measure)) }, singleLine = true, keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences))
        Quiet(t.rule(draft.measure), Modifier.padding(top = 8.dp))
    }
    Section(t[T.ChallengeMode]) {
        Choices(ChallengeMode.entries.filter { it != ChallengeMode.Most || !me.minor }, { it == draft.mode }, { t.of(it) }) { set(draft.copy(mode = it), true) }
        Text(t[T.ChallengeEach], Modifier.padding(top = 14.dp, bottom = 8.dp), style = MaterialTheme.typography.titleMedium)
        Segments(Period.entries, draft.period, { t.of(it) }) { set(draft.copy(period = it, periods = it.suggestion), true) }
        val goals = draft.goals(me.minor)
        if (draft.mode != ChallengeMode.Most && goals.most > goals.least) {
            Stepper(t[if (together) T.ChallengeGoalTogether else if (draft.growth != null) T.ChallengeGrowFirst else T.ChallengeGoal], draft.target, goals.least..goals.most, goals.step, { t.count(draft.measure, it) }) { set(draft.copy(target = it)) }
        }
        if (draft.period == Period.Day) RestDays(draft) { set(draft.copy(restDays = it)) }
    }
    Section(t[T.ChallengeLength]) {
        Stepper(t.length(draft.period, draft.periods), draft.periods, 1..draft.period.most) { set(draft.copy(periods = it), together) }
        Choices(draft.period.lengths, { it == draft.periods }, { t.length(draft.period, it) }) { set(draft.copy(periods = it), together) }
        Spacer(Modifier.height(12.dp))
        val starts = listOf(today, Days.shift(Days.startOfWeek(today), 7), LocalDate(today.year, today.month, 1).plus(DatePeriod(months = 1))).distinct().sorted()
        Choices(starts, { it == draft.starts }, { if (it == today) t[T.Today] else "${t.weekdayShort(it)} ${t.date(it)}" }) { set(draft.copy(starts = it)) }
        if (draft.growth == null) Toggle(t[T.ChallengeRepeats], null, draft.repeats) { set(draft.copy(repeats = !draft.repeats)) }
    }
    if (draft.canGrow) Grow(draft, me.minor, book.canGrow) { set(it) }
    Entry(t[T.More], trailing = { Glyph(if (more) R.drawable.ic_keyboard_arrow_up else R.drawable.ic_keyboard_arrow_down) }) { more = !more }
    AnimatedVisibility(more) { Column { MoreRules(draft, me.minor, ::set) } }
    Quiet(t[T.ChallengeSees], Modifier.padding(top = 12.dp))
}

@Composable
private fun RestDays(draft: ChallengeDraft, onChange: (Set<Int>) -> Unit) {
    val t = LocalTexts.current
    val monday = Days.startOfWeek(draft.starts)
    Text(t[T.ChallengeRestDays], Modifier.padding(top = 14.dp, bottom = 8.dp), style = MaterialTheme.typography.titleMedium)
    Choices((1..7).toList(), { it in draft.restDays }, { t.weekdayShort(Days.shift(monday, it - 1)) }) { onChange(if (it in draft.restDays) draft.restDays - it else (draft.restDays + it).takeIf { days -> days.size < 7 } ?: draft.restDays) }
    if (draft.measure.needsRest(draft.period)) Quiet(t[T.ChallengeRestNeeded], Modifier.padding(top = 6.dp))
}

@Composable
private fun ColumnScope.MoreRules(draft: ChallengeDraft, minor: Boolean, onChange: (ChallengeDraft) -> Unit) {
    val t = LocalTexts.current
    Field(draft.title, { onChange(draft.copy(title = it.take(60))) }, Modifier.fillMaxWidth(), label = { Text(t[T.ChallengeName]) }, singleLine = true, keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences))
    if (draft.mode == ChallengeMode.Each) {
        Section(t[T.ChallengeMisses]) { Choices(listOf(null, 3, 2, 1, 0), { it == draft.misses }, { t.misses(it) }) { onChange(draft.copy(misses = it)) } }
        Section(t[T.ChallengeBreaks]) { Choices(BreakRule.entries, { it == draft.breaks }, { t.of(it) }) { onChange(draft.copy(breaks = it)) } }
    }
    if (!minor) Section(t[T.ChallengeProof]) { Choices(ProofRule.entries, { it == draft.proof }, { t.of(it) }) { onChange(draft.copy(proof = it)) } }
    Section(t[T.ChallengeConfirm]) { Choices((0..3).toList(), { it == draft.confirmations }, { t.confirmations(it) }) { onChange(draft.copy(confirmations = it)) } }
    if (draft.mode == ChallengeMode.Most) Column(Modifier.padding(top = 12.dp)) {
        val names = draft.teams
        Toggle(t[T.ChallengeTeams], null, names.isNotEmpty()) { onChange(draft.copy(teams = if (names.isEmpty()) listOf(1, 2).map { t.with(T.ChallengeTeam, it) } else emptyList())) }
        names.forEachIndexed { index, name ->
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Field(name, { new -> onChange(draft.copy(teams = names.toMutableList().also { it[index] = new.take(30) })) }, Modifier.weight(1f), label = { Text(t.with(T.ChallengeTeam, index + 1)) }, singleLine = true)
                if (names.size > 2) Round(R.drawable.ic_close, "${t[T.Remove]}: $name", { onChange(draft.copy(teams = names - name)) }, Modifier.padding(start = 8.dp))
            }
        }
        if (names.size in 2..3) SoftButton({ onChange(draft.copy(teams = names + t.with(T.ChallengeTeam, names.size + 1))) }, Modifier.padding(top = 8.dp)) { Glyph(R.drawable.ic_add); Text(t.with(T.ChallengeTeam, names.size + 1), Modifier.padding(start = 8.dp)) }
    }
}
