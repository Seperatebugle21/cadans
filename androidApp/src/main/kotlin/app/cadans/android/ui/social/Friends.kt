package app.cadans.android.ui.social

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.cadans.android.R
import app.cadans.android.platform.News
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalGround
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.Route
import app.cadans.android.ui.onboarding.Radio
import app.cadans.android.ui.onboarding.Toggle
import app.cadans.android.ui.parts.Action
import app.cadans.android.ui.parts.Arrow
import app.cadans.android.ui.parts.Button
import app.cadans.android.ui.parts.Confirm
import app.cadans.android.ui.parts.Empty
import app.cadans.android.ui.parts.Entry
import app.cadans.android.ui.parts.Field
import app.cadans.android.ui.parts.Flush
import app.cadans.android.ui.parts.Glyph
import app.cadans.android.ui.parts.Headline
import app.cadans.android.ui.parts.Meter
import app.cadans.android.ui.parts.Panel
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Round
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.Section
import app.cadans.android.ui.parts.Segments
import app.cadans.android.ui.parts.SoftButton
import app.cadans.android.ui.parts.TextButton
import app.cadans.android.ui.parts.Tick
import app.cadans.android.ui.parts.bounce
import app.cadans.android.ui.parts.openFirst
import app.cadans.android.ui.parts.rows
import app.cadans.app.SocialBook
import app.cadans.social.Challenge
import app.cadans.social.ChallengeBoard
import app.cadans.social.ChallengePhase
import app.cadans.social.Decision
import app.cadans.social.Friend
import app.cadans.social.Group
import app.cadans.social.Moment
import app.cadans.social.Person
import app.cadans.social.ReportReason
import app.cadans.social.SocialMe
import app.cadans.social.SocialState
import app.cadans.sync.CloudException
import app.cadans.sync.CloudProblem
import app.cadans.text.T
import kotlinx.coroutines.launch
import kotlin.reflect.KMutableProperty0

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

private enum class Side(val title: T) { Posts(T.Posts), Challenges(T.Challenges), Friends(T.Friends) }

@Composable
fun FriendsScreen(go: Navigator) {
    val t = LocalTexts.current
    val book = LocalCore.current.social ?: return Screen(t[T.Friends], go::back) { item { Empty(t[T.NoCloudTitle], t[T.NoCloudBody]) } }
    val state by book.state.collectAsStateWithLifecycle()
    val requests = rememberRequests()
    var person by remember { mutableStateOf<Friend?>(null) }
    var side by rememberSaveable { mutableStateOf(Side.Posts) }
    val feed = remember(book.signedIn) { book.feed() }
    val posts by feed.posts.collectAsStateWithLifecycle()
    fun load() = requests.run {
        book.refresh()
        if (book.state.value?.me != null) feed.load()
    }
    LaunchedEffect(book.signedIn) { if (book.signedIn) load() }
    val now = state
    val me = now?.me
    Screen(
        t[T.Friends], go::back,
        actions = {
            if (book.signedIn && me != null) {
                Bell(now.news.size) { go.open(Route.News) }
                Action(R.drawable.ic_settings, t[T.SocialSettings]) { go.open(Route.SocialSettings) }
            }
        },
    ) {
        if (!book.signedIn) {
            item { Empty(t[T.SocialNeedsAccount], t[T.SocialIntro], t[T.Account]) { go.open(Route.Account) } }
            return@Screen
        }
        item { Problem(requests) }
        if (now == null) {
            if (requests.problem != null) item { Button(::load) { Text(t[T.Retry]) } }
            return@Screen
        }
        if (me == null) {
            item { Join(book, requests) }
            return@Screen
        }
        waiting(book, now, requests, go)
        item { Box(Modifier.padding(top = 4.dp, bottom = 12.dp)) { Segments(Side.entries, side, { t[it.title] }) { side = it } } }
        when (side) {
            Side.Posts -> {
                if (!me.suspended) item { WritePost(me.name) { go.open(Route.NewPost()) } }
                feed(feed, posts, book, requests, go)
            }
            Side.Challenges -> challenges(book, me, go)
            Side.Friends -> people(book, now, me, requests, go) { person = it }
        }
    }
    person?.let { PersonDialog(it.id, it.name, it, requests, go) { person = null } }
}

/** The bell with how much is new. */
@Composable
private fun Bell(count: Int, onOpen: () -> Unit) {
    val t = LocalTexts.current
    val ground = LocalGround.current
    Box(Modifier.padding(start = 8.dp)) {
        Round(R.drawable.ic_notifications, if (count > 0) "${t[T.News]}: $count" else t[T.News], onOpen)
        AnimatedVisibility(count > 0, Modifier.align(Alignment.TopEnd), enter = scaleIn(bounce()), exit = scaleOut()) {
            Box(Modifier.heightIn(min = 22.dp).widthIn(min = 22.dp).background(ground.pop, CircleShape).padding(horizontal = 6.dp).clearAndSetSemantics { }, Alignment.Center) {
                Text(if (count > 99) "99+" else "$count", color = ground.onPop, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

/** Looks like the field in which the post will be written. */
@Composable
fun WritePost(name: String, onOpen: () -> Unit) {
    val t = LocalTexts.current
    Panel(Modifier.padding(vertical = 6.dp), onOpen) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Initial(name)
            Text(t[T.PostHint], Modifier.weight(1f).padding(horizontal = 14.dp), style = MaterialTheme.typography.titleMedium)
            Glyph(R.drawable.ic_image)
        }
    }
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
    Field(
        name, { if (it.length <= 30) onChange(it.replace("\n", "")) }, Modifier.fillMaxWidth(), label = { Text(t[T.SocialName]) }, supportingText = { Text(t[T.SocialNameHint]) },
        singleLine = true, keyboardOptions = KeyboardOptions(KeyboardCapitalization.Words),
    )
}

/** What other people wait for, above everything else. */
private fun LazyListScope.waiting(book: SocialBook, state: SocialState, requests: Requests, go: Navigator) {
    items(state.decisions, { "decision${it.id}" }) { DecisionCard(book, it, requests) }
    items(state.asking, { "ask${it.id}" }) { friend ->
        val t = LocalTexts.current
        Ask(friend.name, t[T.FriendAsks], t[T.AcceptRequest], !requests.busy) { yes -> requests.run { book.answer(friend.id, yes) } }
    }
    items(state.groupInvitations, { "group${it.id}" }) { group ->
        val t = LocalTexts.current
        Ask(group.name, t[T.GroupInvited], t[T.ChallengeJoin], !requests.busy) { yes -> requests.run { book.answerGroup(group.id, yes) } }
    }
    items(book.boards().filter { !it.challenge.joined && it.phase != ChallengePhase.Done }, { "challenge${it.challenge.id}" }) { board ->
        val t = LocalTexts.current
        val by = t.with(T.ChallengeInvite, board.challenge.by ?: t[T.SomebodyElse])
        // Joining happens on the page of the challenge itself, where the rules stand.
        Panel(Modifier.animateItem().padding(vertical = 6.dp), { go.open(Route.Challenge(board.challenge.id)) }) {
            Quiet(by)
            Headline(t.title(board.challenge), Modifier.padding(vertical = 4.dp), MaterialTheme.typography.headlineSmall)
            Quiet(t.period(board))
        }
    }
}

@Composable
private fun LazyItemScope.Ask(name: String, what: String, yes: String, enabled: Boolean, onAnswer: (Boolean) -> Unit) {
    val t = LocalTexts.current
    Panel(Modifier.animateItem().padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Initial(name)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(name, style = MaterialTheme.typography.titleMedium)
                Quiet(what)
            }
        }
        Answer(yes, t[T.DeclineRequest], enabled, Modifier.padding(top = 14.dp), onAnswer)
    }
}

private fun LazyListScope.challenges(book: SocialBook, me: SocialMe, go: Navigator) {
    val boards = book.boards().filter { it.challenge.joined }
    if (!me.suspended) item { SoftButton({ go.open(Route.NewChallenge()) }, Modifier.padding(bottom = 8.dp)) { Glyph(R.drawable.ic_add); Text(LocalTexts.current[T.ChallengeNew], Modifier.padding(start = 10.dp)) } }
    if (boards.isEmpty()) item { Quiet(LocalTexts.current[T.ChallengesNone], Modifier.padding(vertical = 12.dp)) }
    items(boards, { it.challenge.id }) { ChallengeCard(it, Modifier.animateItem()) { go.open(Route.Challenge(it.challenge.id)) } }
}

@Composable
fun ChallengeCard(board: ChallengeBoard, modifier: Modifier = Modifier, onOpen: () -> Unit) {
    val t = LocalTexts.current
    val waiting = board.challenge.waiting + board.breaksToAnswer.size
    Panel(modifier.padding(vertical = 6.dp), onOpen) {
        Headline(t.title(board.challenge), style = MaterialTheme.typography.headlineSmall)
        Quiet(t.period(board), Modifier.padding(top = 4.dp))
        val mine = board.mine
        when {
            board.phase != ChallengePhase.Running -> Unit
            // A habit is done or not. How many times in a row says more than "0 of 1".
            board.challenge.isHabit -> Text(t.progress(board), Modifier.padding(top = 14.dp), style = MaterialTheme.typography.titleMedium)
            board.challenge.target != null -> {
                Text(t.progress(board), Modifier.padding(top = 14.dp, bottom = 8.dp), style = MaterialTheme.typography.titleMedium)
                Meter(board.progress ?: 0.0, 1.0, t.progress(board))
            }
            mine != null -> Text("${t.with(T.ChallengeRank, mine.rank)} · ${t.amount(board.challenge.measure, mine.total)}", Modifier.padding(top = 14.dp), style = MaterialTheme.typography.titleMedium)
        }
        if (waiting > 0) Text("${t[T.ConfirmTitle]}: $waiting", Modifier.padding(top = 12.dp), style = MaterialTheme.typography.labelLarge)
    }
}

private fun LazyListScope.people(book: SocialBook, state: SocialState, me: SocialMe, requests: Requests, go: Navigator, onPerson: (Friend) -> Unit) {
    rows(state.accepted + state.waiting, { it.id }) { friend ->
        val t = LocalTexts.current
        PersonRow(friend.name, if (friend in state.waiting) t[T.FriendWaiting] else if (friend.muted) t[T.FriendMuted] else null) { onPerson(friend) }
    }
    item {
        val t = LocalTexts.current
        if (state.accepted.isEmpty() && state.waiting.isEmpty()) Quiet(t[T.FriendNone], Modifier.padding(vertical = 12.dp))
        if (!me.suspended) SoftButton({ go.open(Route.AddFriend) }, Modifier.padding(top = 8.dp)) { Glyph(R.drawable.ic_add); Text(t[T.FriendAdd], Modifier.padding(start = 10.dp)) }
    }
    val groups = state.groups.filter { it.joined }
    item {
        val t = LocalTexts.current
        Section(t[T.Groups]) {
            if (groups.isEmpty()) Quiet(t[T.GroupNone])
            groups.forEach { group -> PersonRow(group.name, t.people(group.people.count { it.joined })) { go.open(Route.Group(group.id)) } }
            if (!me.suspended) SoftButton({ go.open(Route.NewGroup) }, Modifier.padding(top = 8.dp)) { Glyph(R.drawable.ic_group_add); Text(t[T.GroupNew], Modifier.padding(start = 10.dp)) }
        }
    }
    item {
        val t = LocalTexts.current
        Section(t[T.Moments]) { if (state.moments.isEmpty()) Quiet(t[T.MomentsNone]) }
    }
    rows(state.moments, { it.id }) { moment -> MomentRow(moment, moment.person == me.id, !requests.busy) { requests.run { book.cheer(moment.id, !moment.cheered) } } }
}

/** A person or group in a list, with the first letter of the name. */
@Composable
fun PersonRow(name: String, note: String?, onOpen: (() -> Unit)?) {
    val touch = if (onOpen != null) Modifier.clickable(role = Role.Button, onClick = onOpen) else Modifier
    Row(touch.fillMaxWidth().heightIn(min = 68.dp).padding(vertical = 10.dp).semantics(mergeDescendants = true) { }, verticalAlignment = Alignment.CenterVertically) {
        Initial(name)
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(name, style = MaterialTheme.typography.titleMedium)
            if (note != null) Quiet(note)
        }
        if (onOpen != null) Arrow()
    }
}

/** People to choose from, for a group or a challenge. */
@Composable
fun PickPeople(people: List<Person>, chosen: Set<String>, onChange: (Set<String>) -> Unit) {
    val t = LocalTexts.current
    if (people.isEmpty()) Quiet(t[T.FriendNone])
    people.forEach { person ->
        val on = person.id in chosen
        Row(
            Modifier.fillMaxWidth().toggleable(on, role = Role.Checkbox) { onChange(if (on) chosen - person.id else chosen + person.id) }.heightIn(min = 64.dp).padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Initial(person.name)
            Text(person.name, Modifier.weight(1f).padding(horizontal = 14.dp), style = MaterialTheme.typography.titleMedium)
            Tick(on)
        }
    }
}

@Composable
fun Answer(yes: String, no: String, enabled: Boolean, modifier: Modifier = Modifier, onAnswer: (Boolean) -> Unit) {
    FlowRow(modifier, Arrangement.spacedBy(8.dp)) {
        Button({ onAnswer(true) }, enabled = enabled) { Text(yes) }
        SoftButton({ onAnswer(false) }, enabled = enabled) { Text(no) }
    }
}

@Composable
private fun MomentRow(moment: Moment, mine: Boolean, enabled: Boolean, onCheer: () -> Unit) {
    val t = LocalTexts.current
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(if (mine) t[T.You] else moment.name, style = MaterialTheme.typography.titleMedium)
            Quiet(t.text(moment))
            if (mine && moment.cheers > 0) Quiet(t.with(T.CheeredBy, moment.cheers))
        }
        if (!mine) Round(R.drawable.ic_thumb_up, "${t[T.Cheer]}: ${moment.name}", onCheer, strong = moment.cheered, enabled = enabled)
    }
}

@Composable
private fun DecisionCard(book: SocialBook, decision: Decision, requests: Requests) {
    val t = LocalTexts.current
    var objecting by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    val over = book.isOver(decision)
    val until = book.until(decision)?.takeIf { !over }?.let { t.with(T.ChallengeLastDay, t.date(it)) }
    Panel(Modifier.padding(vertical = 6.dp)) {
        Text(if (over) t[T.SuspensionOver] else t.of(decision.kind), Modifier.padding(bottom = 6.dp), style = MaterialTheme.typography.titleMedium)
        Text(if (over) t[T.SuspensionOverNote] else t.with(T.DecisionReason, decision.reason))
        if (until != null) Quiet(until)
        val answer = decision.answer
        when {
            answer != null -> Text(t.with(if (decision.overturned == true) T.DecisionOver else T.DecisionStands, answer), Modifier.padding(top = 8.dp))
            over -> Unit
            decision.appealed -> Quiet(t[T.DecisionWaiting], Modifier.padding(top = 8.dp))
            objecting -> {
                Field(note, { note = it.take(1000) }, Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text(t[T.DecisionObjectHint]) }, minLines = 3)
                Button({ requests.run { book.appeal(decision.id, note) } }, Modifier.padding(top = 8.dp), enabled = !requests.busy && note.trim().length >= 10) { Text(t[T.Send]) }
            }
        }
        FlowRow(Modifier.padding(top = 8.dp), Arrangement.spacedBy(8.dp)) {
            if (!decision.appealed && !objecting && !over) SoftButton({ objecting = true }) { Text(t[T.DecisionObject]) }
            if (until == null) SoftButton({ requests.run { book.seen(decision.id) } }, enabled = !requests.busy) { Text(t[T.Understood]) }
        }
    }
}

/** Everything somebody can do about another person. [friend] is null for somebody known from a group or challenge only. [more] comes first. */
@Composable
fun PersonDialog(id: String, name: String, friend: Friend?, requests: Requests, go: Navigator, more: List<Pair<String, () -> Unit>> = emptyList(), onClose: () -> Unit) {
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
                    more.forEach { (name, action) -> Flush({ onClose(); action() }) { Text(name) } }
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

@Composable
fun ReportPersonScreen(go: Navigator, id: String, name: String) {
    val book = LocalCore.current.social ?: return
    val t = LocalTexts.current
    ReportForm(go, t[T.ReportPerson], t.with(T.ReportPersonBody, name), ReportReason.entries.filter { it != ReportReason.Content }, canBlock = true) { reason, note, block -> book.report(id, reason, note, block) }
}

@Composable
fun ReportContentScreen(go: Navigator, post: String, comment: Long?) {
    val book = LocalCore.current.social ?: return
    val t = LocalTexts.current
    val known = book.knownPost(post)
    val name = (if (comment == null) known?.name else known?.talk?.firstOrNull { it.id == comment }?.name) ?: t[T.SomebodyElse]
    ReportForm(go, t[if (comment == null) T.PostReport else T.CommentReport], t.with(T.ReportPersonBody, name), ReportReason.entries.filter { it != ReportReason.BadName }, canBlock = false) { reason, note, _ ->
        book.reportContent(post.takeIf { comment == null }, comment, reason, note)
    }
}

/** A page and not a dialog: the form is long, and a text field of several lines keeps a window that wraps its content measuring itself. */
@Composable
private fun ReportForm(go: Navigator, title: String, body: String, reasons: List<ReportReason>, canBlock: Boolean, send: suspend (ReportReason, String, Boolean) -> Unit) {
    val t = LocalTexts.current
    val requests = rememberRequests()
    var reason by rememberSaveable { mutableStateOf<ReportReason?>(null) }
    var note by rememberSaveable { mutableStateOf("") }
    var block by rememberSaveable { mutableStateOf(canBlock) }
    Screen(title, go::back) {
        item {
            Text(body)
            Column(Modifier.selectableGroup().padding(vertical = 8.dp)) { reasons.forEach { r -> Radio(t.of(r), reason == r) { reason = r } } }
            Field(note, { note = it.take(1000) }, Modifier.fillMaxWidth(), label = { Text(t[T.ReportNote]) }, minLines = 2)
            if (canBlock) Toggle(t[T.ReportBlockToo], null, block) { block = !block }
            Problem(requests)
            Button({ reason?.let { requests.run { send(it, note, block); go.back() } } }, Modifier.padding(top = 8.dp).heightIn(min = 48.dp), enabled = reason != null && !requests.busy) { Text(t[T.Send]) }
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
                Field(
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
            NotifyToggle(t[T.NewsNotify], t[T.NewsNotifyBody], book::notifies)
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

/** Switches a kind of notifications that come from the server. The phone asks for permission when that is still needed. */
@Composable
fun NotifyToggle(title: String, note: String, wanted: KMutableProperty0<Boolean>) {
    val t = LocalTexts.current
    val context = LocalContext.current
    val core = LocalCore.current
    var on by remember { mutableStateOf(wanted.get()) }
    var allowed by remember { mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled()) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = it }
    Toggle(title, note, on && allowed) {
        on = !(on && allowed)
        wanted.set(on)
        News.schedule(context, core)
        if (on && !allowed) {
            if (Build.VERSION.SDK_INT >= 33) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
            else context.openFirst(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
        }
    }
    if (on && !allowed) Quiet(t[T.NotificationsOff])
}
