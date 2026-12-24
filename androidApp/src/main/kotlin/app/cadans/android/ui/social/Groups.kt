package app.cadans.android.ui.social

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.cadans.android.R
import app.cadans.android.platform.News
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalGround
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.Route
import app.cadans.android.ui.parts.Arrow
import app.cadans.android.ui.parts.Button
import app.cadans.android.ui.parts.Confirm
import app.cadans.android.ui.parts.Empty
import app.cadans.android.ui.parts.Field
import app.cadans.android.ui.parts.Flush
import app.cadans.android.ui.parts.Glyph
import app.cadans.android.ui.parts.Go
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Round
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.Section
import app.cadans.android.ui.parts.SoftButton
import app.cadans.android.ui.parts.arrive
import app.cadans.android.ui.parts.rows
import app.cadans.social.Audience
import app.cadans.social.CallKind
import app.cadans.social.Challenge
import app.cadans.social.ChallengePhase
import app.cadans.social.Comment
import app.cadans.social.Group
import app.cadans.social.GroupChange
import app.cadans.social.GroupPerson
import app.cadans.social.Notice
import app.cadans.social.NoticeKind
import app.cadans.social.Person
import app.cadans.social.Post
import app.cadans.text.T
import kotlinx.coroutines.flow.map

@Composable
fun GroupScreen(go: Navigator, id: String) {
    val book = LocalCore.current.social ?: return
    val t = LocalTexts.current
    val state by book.state.collectAsStateWithLifecycle()
    val requests = rememberRequests()
    val group = remember(state, id) { book.group(id) }
    val feed = remember(id) { book.feed(Audience(group = id)) }
    val posts by feed.posts.collectAsStateWithLifecycle()
    LaunchedEffect(id) {
        requests.run {
            book.refresh()
            if (book.group(id)?.joined == true) feed.load()
        }
    }
    val may = group?.joined == true && state?.me?.suspended == false
    Screen(group?.name ?: t[T.Groups], go::back, actions = { if (may) Round(R.drawable.ic_group, t[T.Friends], { go.open(Route.GroupPeople(id)) }) }) {
        item { Problem(requests) }
        if (group == null) return@Screen
        if (!group.joined) {
            item {
                Text(t[T.GroupInvited], style = MaterialTheme.typography.titleMedium)
                Quiet(t[T.GroupBody], Modifier.padding(vertical = 8.dp))
                Answer(t[T.ChallengeJoin], t[T.DeclineRequest], !requests.busy) { yes -> requests.run { book.answerGroup(id, yes); if (yes) feed.load() else go.back() } }
            }
            return@Screen
        }
        item { Faces(group.people.filter { it.joined }) { go.open(Route.GroupPeople(id)) } }
        val boards = book.boards().filter { it.challenge.group == id && it.phase != ChallengePhase.Done }
        items(boards, { it.challenge.id }) { ChallengeCard(it) { go.open(Route.Challenge(it.challenge.id)) } }
        if (may) item {
            SoftButton({ go.open(Route.NewChallenge(id)) }, Modifier.padding(vertical = 8.dp)) { Glyph(R.drawable.ic_flag); Text(t[T.ChallengeNew], Modifier.padding(start = 10.dp)) }
            WritePost(state?.me?.name ?: "") { go.open(Route.NewPost(group = id)) }
        }
        feed(feed, posts, book, requests, go)
    }
}

/** The people of a group as circles that overlap, and how many there are. */
@Composable
private fun Faces(people: List<GroupPerson>, onOpen: () -> Unit) {
    val t = LocalTexts.current
    val ground = LocalGround.current
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onOpen).heightIn(min = 64.dp).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        // With large text the number needs the room.
        val shown = if (LocalDensity.current.fontScale > 1.3f) 0 else if (LocalConfiguration.current.screenWidthDp < 400) 3 else 5
        Row(horizontalArrangement = Arrangement.spacedBy((-14).dp)) {
            people.take(shown).forEachIndexed { index, person -> Box(Modifier.arrive(index).background(ground.field, CircleShape).padding(3.dp)) { Initial(person.name ?: t[T.SomebodyElse]) } }
        }
        Text(t.people(people.size), Modifier.weight(1f).padding(horizontal = 14.dp), style = MaterialTheme.typography.titleMedium)
        Arrow()
    }
}

@Composable
fun GroupPeopleScreen(go: Navigator, id: String) {
    val book = LocalCore.current.social ?: return
    val t = LocalTexts.current
    val state by book.state.collectAsStateWithLifecycle()
    val requests = rememberRequests()
    val group = remember(state, id) { book.group(id) }
    var opened by remember { mutableStateOf<GroupPerson?>(null) }
    var removing by remember { mutableStateOf<GroupPerson?>(null) }
    var leaving by remember { mutableStateOf(false) }
    var chosen by remember { mutableStateOf(emptySet<String>()) }
    var name by rememberSaveable(group?.name) { mutableStateOf(group?.name ?: "") }
    val me = state?.me ?: return
    Screen(group?.name ?: t[T.Groups], go::back) {
        item { Problem(requests) }
        if (group == null) return@Screen
        rows(group.people) { person ->
            val note = if (!person.joined) t[T.FriendWaiting] else if (person.organizer) t[T.GroupOrganizer] else null
            PersonRow(if (person.id == me.id) t[T.You] else person.name ?: t[T.SomebodyElse], note, if (person.id == null || person.id == me.id) null else ({ opened = person }))
        }
        val left = state?.accepted.orEmpty().filter { friend -> group.people.none { it.id == friend.id } }
        if (left.isNotEmpty() && !me.suspended) item {
            Section(t[T.GroupInvite]) {
                PickPeople(left.map { Person(it.id, it.name) }, chosen) { chosen = it }
                if (chosen.isNotEmpty()) Button({ requests.run { book.invite(id, chosen); chosen = emptySet() } }, Modifier.padding(top = 8.dp), enabled = !requests.busy) { Text(t[T.ChallengeSend]) }
            }
        }
        if (group.organizer) item {
            Section(t[T.GroupName]) {
                GroupName(name) { name = it }
                if (name.trim() != group.name) Button({ requests.run { book.renameGroup(id, name) } }, Modifier.padding(top = 8.dp), enabled = !requests.busy && name.trim().length >= 2) { Text(t[T.Save]) }
            }
        }
        item { Flush({ leaving = true }, Modifier.padding(top = 20.dp), enabled = !requests.busy) { Text(t[T.GroupLeave], color = MaterialTheme.colorScheme.error) } }
    }
    opened?.let { person ->
        val who = person.id ?: return@let
        fun change(change: GroupChange) = requests.run { book.changePerson(id, who, change) }
        val more = if (group?.organizer != true) emptyList() else listOfNotNull(
            if (person.organizer) t[T.GroupUnmakeOrganizer] to { change(GroupChange.Member) } else (t[T.GroupMakeOrganizer] to { change(GroupChange.Organizer) }).takeIf { person.joined },
            t[T.GroupRemove] to { removing = person },
        )
        PersonDialog(who, person.name ?: t[T.SomebodyElse], state?.friends?.firstOrNull { it.id == who }, requests, go, more) { opened = null }
    }
    removing?.let { person ->
        Confirm(t[T.GroupRemove], t.with(T.GroupRemoveBody, person.name ?: t[T.SomebodyElse]), t[T.GroupRemove], { removing = null }) { person.id?.let { requests.run { book.changePerson(id, it, GroupChange.Remove) } } }
    }
    if (leaving) Confirm(t[T.GroupLeave], t[T.GroupLeaveBody], t[T.GroupLeave], { leaving = false }) { requests.run { book.answerGroup(id, false); go.toFriends() } }
}

@Composable
private fun GroupName(name: String, onChange: (String) -> Unit) = Field(
    name, { if (it.length <= 40) onChange(it.replace("\n", "")) }, Modifier.fillMaxWidth(), label = { Text(LocalTexts.current[T.GroupName]) }, singleLine = true,
    keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences),
)

@Composable
fun NewGroupScreen(go: Navigator) {
    val book = LocalCore.current.social ?: return
    val t = LocalTexts.current
    val state by book.state.collectAsStateWithLifecycle()
    val requests = rememberRequests()
    var name by rememberSaveable { mutableStateOf("") }
    var chosen by remember { mutableStateOf(emptySet<String>()) }
    val ready = name.trim().length >= 2
    Screen(t[T.GroupNew], go::back) {
        item {
            Problem(requests)
            GroupName(name) { name = it }
            Quiet(t[T.GroupBody], Modifier.padding(top = 12.dp))
            Section(t[T.GroupInvite]) { PickPeople(state?.accepted.orEmpty().map { Person(it.id, it.name) }, chosen) { chosen = it } }
            Go(if (ready) t.with(T.CreateNamed, name.trim()) else t[T.GroupNew], { requests.run { go.replace(Route.Group(book.createGroup(name, chosen))) } }, Modifier.padding(top = 16.dp), enabled = ready && !requests.busy)
        }
    }
}

@Composable
fun NewsScreen(go: Navigator) {
    val book = LocalCore.current.social ?: return
    val t = LocalTexts.current
    val state by book.state.collectAsStateWithLifecycle()
    val requests = rememberRequests()
    val context = LocalContext.current
    // What was new when the page opened keeps its mark until it closes.
    var fresh by remember { mutableStateOf(state?.news.orEmpty().map { it.id }.toSet()) }
    LaunchedEffect(Unit) {
        requests.run {
            book.refresh()
            fresh = fresh + book.state.value?.news.orEmpty().map { it.id }
            book.seenNews()
        }
        News.clear(context, News.Goal.Friends)
    }
    Screen(t[T.News], go::back) {
        item { Problem(requests) }
        val notices = state?.notices.orEmpty()
        val calls = if (state == null) emptyList() else book.calls()
        val offers = if (state == null) emptyList() else book.offers()
        if (notices.isEmpty() && calls.isEmpty() && offers.isEmpty()) item { Empty(null, t[T.NewsNone]) }
        rows(offers, { "routine${it.id}" }) { offer -> NewsRow(R.drawable.ic_exercise, t.text(offer), offer.at, true) { go.open(Route.SentRoutine(offer.id)) } }
        rows(calls, { "call${it.id}" }) { call -> NewsRow(if (call.kind == CallKind.Done) R.drawable.ic_check else R.drawable.ic_star, t.text(call, book.nameOf(call)), call.at, true) { go.open(Route.Challenge(call.challenge)) } }
        rows(notices, { it.id }) { notice -> NewsRow(iconOf(notice.kind), t.text(notice), notice.at, notice.id in fresh) { go.open(goalOf(notice)) } }
    }
}

/** The page where somebody can do something with the news. */
fun goalOf(notice: Notice): Route = when {
    notice.post != null -> Route.Post(notice.post!!)
    notice.challenge != null -> Route.Challenge(notice.challenge!!)
    notice.group != null -> Route.Group(notice.group!!)
    else -> Route.Friends
}

private fun iconOf(kind: NoticeKind): Int = when (kind) {
    NoticeKind.FriendAsk, NoticeKind.FriendYes -> R.drawable.ic_person
    NoticeKind.GroupInvite -> R.drawable.ic_group
    NoticeKind.ChallengeInvite -> R.drawable.ic_flag
    NoticeKind.Reaction -> R.drawable.ic_thumb_up
    NoticeKind.Comment -> R.drawable.ic_chat_bubble
    NoticeKind.Proof, NoticeKind.ProofYes, NoticeKind.ProofNo -> R.drawable.ic_check
    NoticeKind.BreakAsk, NoticeKind.BreakYes, NoticeKind.BreakNo -> R.drawable.ic_timer
}

@Composable
private fun NewsRow(@DrawableRes icon: Int, text: String, at: String, fresh: Boolean, onOpen: () -> Unit) {
    val t = LocalTexts.current
    val ground = LocalGround.current
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onOpen).heightIn(min = 72.dp).padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(46.dp).background(if (fresh) ground.pop else ground.panel, CircleShape), Alignment.Center) { Glyph(icon, if (fresh) ground.onPop else ground.ink) }
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(text, style = if (fresh) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge)
            Quiet(t.moment(at))
        }
    }
}
