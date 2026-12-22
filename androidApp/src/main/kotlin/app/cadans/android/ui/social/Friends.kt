package app.cadans.android.ui.social

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.cadans.android.R
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalDomains
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.Route
import app.cadans.android.ui.onboarding.Radio
import app.cadans.android.ui.onboarding.Toggle
import app.cadans.android.ui.parts.Confirm
import app.cadans.android.ui.parts.Empty
import app.cadans.android.ui.parts.Entry
import app.cadans.android.ui.parts.Flush
import app.cadans.android.ui.parts.Line
import app.cadans.android.ui.parts.Meter
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.Section
import app.cadans.android.ui.parts.rows
import app.cadans.app.SocialBook
import app.cadans.social.ChallengeBoard
import app.cadans.social.ChallengePhase
import app.cadans.social.Decision
import app.cadans.social.Friend
import app.cadans.social.Moment
import app.cadans.social.ReportReason
import app.cadans.social.SocialState
import app.cadans.sync.CloudException
import app.cadans.sync.CloudProblem
import app.cadans.text.T
import kotlinx.coroutines.launch

/** Runs one request at a time and keeps what went wrong for the screen to show. */
class Requests(private val launch: (suspend () -> Unit) -> Unit) {
    var busy by mutableStateOf(false)
    var problem by mutableStateOf<CloudProblem?>(null)

    fun run(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        launch {
            problem = null
            try {
                action()
            } catch (e: CloudException) {
                problem = e.problem
            } finally {
                busy = false
            }
        }
    }
}

@Composable
fun rememberRequests(): Requests {
    val scope = rememberCoroutineScope()
    return remember { Requests { work -> scope.launch { work() } } }
}

@Composable
fun Problem(requests: Requests) {
    val t = LocalTexts.current
    requests.problem?.let { Text(if (it == CloudProblem.Offline) t[T.SocialOffline] else t.of(it), Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.error) }
}

@Composable
fun FriendsScreen(go: Navigator) {
    val t = LocalTexts.current
    val book = LocalCore.current.social ?: return Screen(t[T.Friends], go::back) { item { Empty(t[T.NoCloudTitle], t[T.NoCloudBody]) } }
    val state by book.state.collectAsStateWithLifecycle()
    val requests = rememberRequests()
    var person by remember { mutableStateOf<Friend?>(null) }
    LaunchedEffect(book.signedIn) { if (book.signedIn) requests.run(book::refresh) }
    Screen(t[T.Friends], go::back) {
        val now = state
        if (!book.signedIn) {
            item { Empty(t[T.SocialNeedsAccount], t[T.SocialIntro], t[T.Account]) { go.open(Route.Account) } }
            return@Screen
        }
        item { Problem(requests) }
        if (now == null) {
            if (requests.problem != null) item { Button({ requests.run(book::refresh) }) { Text(t[T.Retry]) } }
        } else if (now.me == null) {
            item { Join(book, requests) }
        } else {
            overview(book, now, requests, go) { person = it }
        }
    }
    person?.let { PersonDialog(it.id, it.name, it, requests, go) { person = null } }
}

@Composable
private fun Join(book: SocialBook, requests: Requests) {
    val core = LocalCore.current
    val t = LocalTexts.current
    var name by remember { mutableStateOf("") }
    val minor = core.profiles.profile()?.ageBandOn(core.store.now.today())?.isMinor == true
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(t[T.SocialIntro], style = MaterialTheme.typography.bodyLarge)
        Text(t[T.SocialSees])
        if (minor) Text(t[T.SocialMinor])
        Quiet(t[T.SocialOpen])
        NameField(name) { name = it }
        Button({ requests.run { book.join(name) } }, Modifier.heightIn(min = 48.dp), enabled = !requests.busy && name.trim().length >= 2) { Text(t[T.SocialJoin]) }
    }
}

@Composable
private fun NameField(name: String, onChange: (String) -> Unit) {
    val t = LocalTexts.current
    OutlinedTextField(
        name, { if (it.length <= 30) onChange(it.replace("\n", "")) }, Modifier.fillMaxWidth(), label = { Text(t[T.SocialName]) }, supportingText = { Text(t[T.SocialNameHint]) },
        singleLine = true, keyboardOptions = KeyboardOptions(KeyboardCapitalization.Words),
    )
}

private fun LazyListScope.overview(book: SocialBook, state: SocialState, requests: Requests, go: Navigator, onPerson: (Friend) -> Unit) {
    val me = state.me ?: return
    val boards = book.boards()
    items(state.decisions.size) { DecisionCard(book, state.decisions[it], requests) }
    if (state.asking.isNotEmpty()) item {
        val t = LocalTexts.current
        Section(t[T.FriendAsks], R.drawable.ic_group) {
            state.asking.forEach { friend ->
                Line(friend.name, "")
                Answer(t[T.AcceptRequest], t[T.DeclineRequest], !requests.busy) { yes -> requests.run { book.answer(friend.id, yes) } }
            }
        }
    }
    item {
        val t = LocalTexts.current
        Section(t[T.Challenges], R.drawable.ic_trophy, LocalDomains.current.move) {
            boards.forEach { board ->
                if (board.challenge.joined) ChallengeEntry(board) { go.open(Route.Challenge(board.challenge.id)) } else {
                    Line(t.title(board.challenge), "", "${t.with(T.ChallengeInvite, board.challenge.by ?: t[T.SomebodyElse])} · ${t.period(board)}")
                    Quiet(t[T.ChallengeSees])
                    Answer(t[T.ChallengeJoin], t[T.DeclineRequest], !requests.busy && !me.suspended) { yes -> requests.run { book.respond(board.challenge.id, yes) } }
                }
            }
            if (boards.isEmpty()) Quiet(t[T.ChallengesNone])
            if (state.accepted.isNotEmpty() && !me.suspended) FilledTonalButton({ go.open(Route.NewChallenge) }, Modifier.padding(top = 8.dp)) { Text(t[T.ChallengeNew]) }
        }
    }
    item {
        val t = LocalTexts.current
        Section(t[T.Friends], R.drawable.ic_group) {
            (state.accepted + state.waiting).forEach { friend ->
                val note = if (friend in state.waiting) t[T.FriendWaiting] else if (friend.muted) t[T.FriendMuted] else null
                Entry(friend.name, note) { onPerson(friend) }
            }
            if (state.accepted.isEmpty() && state.waiting.isEmpty()) Quiet(t[T.FriendNone])
            if (!me.suspended) FilledTonalButton({ go.open(Route.AddFriend) }, Modifier.padding(top = 8.dp)) { Text(t[T.FriendAdd]) }
        }
    }
    item {
        val t = LocalTexts.current
        Section(t[T.Moments], R.drawable.ic_directions_run, LocalDomains.current.train) { if (state.moments.isEmpty()) Quiet(t[T.MomentsNone]) }
    }
    rows(state.moments, { it.id }) { moment -> MomentRow(moment, moment.person == me.id, !requests.busy) { requests.run { book.cheer(moment.id, !moment.cheered) } } }
    item { Entry(LocalTexts.current[T.SocialSettings], icon = R.drawable.ic_visibility) { go.open(Route.SocialSettings) } }
}

@Composable
private fun Answer(yes: String, no: String, enabled: Boolean, onAnswer: (Boolean) -> Unit) {
    FlowRow(Modifier.padding(bottom = 8.dp), Arrangement.spacedBy(8.dp)) {
        Button({ onAnswer(true) }, enabled = enabled) { Text(yes) }
        OutlinedButton({ onAnswer(false) }, enabled = enabled) { Text(no) }
    }
}

@Composable
private fun ChallengeEntry(board: ChallengeBoard, onOpen: () -> Unit) {
    val t = LocalTexts.current
    Entry(t.title(board.challenge), t.period(board), onClick = onOpen)
    val target = board.challenge.target
    if (board.phase == ChallengePhase.Running && target != null) Meter(board.progress ?: 0.0, 1.0, LocalDomains.current.move, progressText(board), Modifier.padding(bottom = 12.dp))
}

@Composable
private fun MomentRow(moment: Moment, mine: Boolean, enabled: Boolean, onCheer: () -> Unit) {
    val t = LocalTexts.current
    Column(Modifier.padding(vertical = 8.dp)) {
        Text(if (mine) t[T.You] else moment.name, style = MaterialTheme.typography.bodyLarge)
        Quiet(t.text(moment))
        if (mine) {
            if (moment.cheers > 0) Quiet(t.with(T.CheeredBy, moment.cheers))
        } else {
            FilterChip(
                moment.cheered, onCheer, { Text(t[T.Cheer]) }, Modifier.semantics { contentDescription = "${t[T.Cheer]}: ${moment.name}" }, enabled,
                leadingIcon = { Icon(painterResource(R.drawable.ic_thumb_up), null) },
            )
        }
    }
}

@Composable
private fun DecisionCard(book: SocialBook, decision: Decision, requests: Requests) {
    val t = LocalTexts.current
    var objecting by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    val until = book.until(decision)?.let { t.with(T.ChallengeLastDay, t.date(it)) }
    Section(t.of(decision.kind), R.drawable.ic_info, MaterialTheme.colorScheme.error) {
        Text(t.with(T.DecisionReason, decision.reason))
        if (until != null) Quiet(until)
        val answer = decision.answer
        when {
            answer != null -> Text(t.with(if (decision.overturned == true) T.DecisionOver else T.DecisionStands, answer), Modifier.padding(top = 8.dp))
            decision.appealed -> Quiet(t[T.DecisionWaiting], Modifier.padding(top = 8.dp))
            objecting -> {
                OutlinedTextField(note, { note = it.take(1000) }, Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text(t[T.DecisionObjectHint]) }, minLines = 3)
                Button({ requests.run { book.appeal(decision.id, note) } }, Modifier.padding(top = 8.dp), enabled = !requests.busy && note.trim().length >= 10) { Text(t[T.Send]) }
            }
        }
        FlowRow(Modifier.padding(top = 8.dp), Arrangement.spacedBy(8.dp)) {
            if (!decision.appealed && !objecting) OutlinedButton({ objecting = true }) { Text(t[T.DecisionObject]) }
            if (until == null || answer != null) OutlinedButton({ requests.run { book.seen(decision.id) } }, enabled = !requests.busy) { Text(t[T.Understood]) }
        }
    }
}

/** Everything somebody can do about another person. [friend] is null for somebody known from a challenge only. */
@Composable
fun PersonDialog(id: String, name: String, friend: Friend?, requests: Requests, go: Navigator, onClose: () -> Unit) {
    val book = LocalCore.current.social ?: return
    val t = LocalTexts.current
    var asking by remember { mutableStateOf<T?>(null) }
    fun leave(action: suspend () -> Unit) {
        onClose()
        requests.run(action)
    }
    when (asking) {
        T.FriendRemove -> Confirm(t[T.FriendRemove], t.with(T.FriendRemoveBody, name), t[T.FriendRemove], { asking = null }) { leave { book.answer(id, false) } }
        T.BlockPerson -> Confirm(t[T.BlockPerson], t.with(T.BlockBody, name), t[T.BlockPerson], { asking = null }) { leave { book.block(id, true) } }
        else -> AlertDialog(
            onDismissRequest = onClose,
            title = { Text(name) },
            text = {
                Column {
                    if (friend != null) {
                        Flush({ leave { book.mute(id, !friend.muted) } }) { Text(t[if (friend.muted) T.FriendUnmute else T.FriendMute]) }
                        Flush({ asking = T.FriendRemove }) { Text(t[T.FriendRemove]) }
                    }
                    Flush({ asking = T.BlockPerson }) { Text(t[T.BlockPerson]) }
                    Flush({ onClose(); go.open(Route.ReportPerson(id, name)) }) { Text(t[T.ReportPerson]) }
                }
            },
            confirmButton = { TextButton(onClose) { Text(t[T.Close]) } },
        )
    }
}

/** A page and not a dialog: the form is long, and a text field of several lines keeps a window that wraps its content measuring itself. */
@Composable
fun ReportPersonScreen(go: Navigator, id: String, name: String) {
    val book = LocalCore.current.social ?: return
    val t = LocalTexts.current
    val requests = rememberRequests()
    var reason by rememberSaveable { mutableStateOf<ReportReason?>(null) }
    var note by rememberSaveable { mutableStateOf("") }
    var block by rememberSaveable { mutableStateOf(true) }
    Screen(t[T.ReportPerson], go::back) {
        item {
            Text(t.with(T.ReportPersonBody, name))
            Column(Modifier.selectableGroup().padding(vertical = 8.dp)) { ReportReason.entries.forEach { r -> Radio(t.of(r), reason == r) { reason = r } } }
            OutlinedTextField(note, { note = it.take(1000) }, Modifier.fillMaxWidth(), label = { Text(t[T.ReportNote]) }, minLines = 2)
            Toggle(t[T.ReportBlockToo], null, block) { block = !block }
            Problem(requests)
            Button(
                { reason?.let { requests.run { book.report(id, it, note, block); go.back() } } },
                Modifier.padding(top = 8.dp).heightIn(min = 48.dp),
                enabled = reason != null && !requests.busy,
            ) { Text(t[T.Send]) }
        }
    }
}

@Composable
fun AddFriendScreen(go: Navigator) {
    val book = LocalCore.current.social ?: return
    val t = LocalTexts.current
    val context = LocalContext.current
    val requests = rememberRequests()
    var mine by remember { mutableStateOf<String?>(null) }
    var theirs by remember { mutableStateOf("") }
    Screen(t[T.FriendAdd], go::back) {
        item {
            Problem(requests)
            Text(t[T.FriendCodeBody])
            val code = mine
            if (code == null) {
                Button({ requests.run { mine = book.code() } }, Modifier.padding(top = 12.dp).heightIn(min = 48.dp), enabled = !requests.busy) { Text(t[T.FriendMakeCode]) }
            } else {
                SelectionContainer(Modifier.padding(top = 16.dp)) { Text(code, style = MaterialTheme.typography.headlineMedium.copy(fontFamily = FontFamily.Monospace)) }
                Button(
                    {
                        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t.with(T.FriendCodeText, code))
                        context.startActivity(Intent.createChooser(send, null))
                    },
                    Modifier.padding(top = 8.dp).heightIn(min = 48.dp),
                ) { Text(t[T.Share]) }
            }
            Section(t[T.FriendHaveCode]) {
                OutlinedTextField(
                    theirs, { theirs = it.take(20) }, Modifier.fillMaxWidth(), label = { Text(t[T.FriendCode]) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(KeyboardCapitalization.Characters, autoCorrectEnabled = false),
                )
                Button({ requests.run { book.ask(theirs); go.back() } }, Modifier.padding(top = 12.dp).heightIn(min = 48.dp), enabled = !requests.busy && theirs.count { it.isLetterOrDigit() } == 10) { Text(t[T.FriendAsk]) }
            }
        }
    }
}

@Composable
fun SocialSettingsScreen(go: Navigator) {
    val book = LocalCore.current.social ?: return
    val t = LocalTexts.current
    val state by book.state.collectAsStateWithLifecycle()
    val requests = rememberRequests()
    val me = state?.me
    var name by remember(me?.name) { mutableStateOf(me?.name ?: "") }
    var leaving by remember { mutableStateOf(false) }
    Screen(t[T.SocialSettings], go::back) {
        if (me == null) return@Screen
        item {
            Problem(requests)
            NameField(name) { name = it }
            if (name.trim() != me.name) Button({ requests.run { book.update(name, me.shares) } }, enabled = !requests.busy && name.trim().length >= 2) { Text(t[T.Save]) }
            Toggle(t[T.SocialShare], null, me.shares) { requests.run { book.update(me.name, !me.shares) } }
            Text(t[T.SocialSees], Modifier.padding(top = 8.dp))
            if (me.minor) Text(t[T.SocialMinor], Modifier.padding(top = 8.dp))
            Quiet(t[T.SocialOpen], Modifier.padding(top = 8.dp))
        }
        val blocked = state?.blocked.orEmpty()
        if (blocked.isNotEmpty()) item {
            Section(t[T.Blocked]) {
                blocked.forEach { person ->
                    Entry(person.name, trailing = { TextButton({ requests.run { book.block(person.id, false) } }, enabled = !requests.busy) { Text(t[T.Unblock]) } }) { requests.run { book.block(person.id, false) } }
                }
            }
        }
        item { Flush({ leaving = true }, Modifier.padding(top = 24.dp), enabled = !requests.busy) { Text(t[T.SocialLeave], color = MaterialTheme.colorScheme.error) } }
    }
    if (leaving) Confirm(t[T.SocialLeave], t[T.SocialLeaveBody], t[T.SocialLeave], { leaving = false }) { requests.run { book.leave(); go.back() } }
}
