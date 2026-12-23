package app.cadans.android.ui.social

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.records.Record
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.cadans.android.R
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalEvening
import app.cadans.android.ui.LocalGround
import app.cadans.android.ui.LocalReducedMotion
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.Painted
import app.cadans.android.ui.Route
import app.cadans.android.ui.groundOf
import app.cadans.android.ui.parts.Button
import app.cadans.android.ui.parts.Choices
import app.cadans.android.ui.parts.Confirm
import app.cadans.android.ui.parts.Edge
import app.cadans.android.ui.parts.Empty
import app.cadans.android.ui.parts.Field
import app.cadans.android.ui.parts.Glyph
import app.cadans.android.ui.parts.Go
import app.cadans.android.ui.parts.Headline
import app.cadans.android.ui.parts.PageWidth
import app.cadans.android.ui.parts.Panel
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Round
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.Section
import app.cadans.android.ui.parts.Sheet
import app.cadans.android.ui.parts.SoftButton
import app.cadans.android.ui.parts.bounce
import app.cadans.android.ui.parts.rows
import app.cadans.app.Feed
import app.cadans.app.SocialBook
import app.cadans.app.WeekPart
import app.cadans.app.postCards
import app.cadans.home.Place
import app.cadans.model.Food
import app.cadans.model.Milestone
import app.cadans.model.Workout
import app.cadans.social.Audience
import app.cadans.social.CardKind
import app.cadans.social.Comment
import app.cadans.social.Post
import app.cadans.social.PostCard
import app.cadans.social.ReactionKind
import app.cadans.text.T
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

/** The first letter of a name on a colour that stays the same for that name. */
@Composable
fun Initial(name: String, size: Dp = 46.dp) {
    val evening = LocalEvening.current
    val ground = groundOf(faces[name.sumOf { it.code } % faces.size])
    Box(Modifier.size(size).background(if (evening) ground.pop else ground.field, CircleShape).clearAndSetSemantics { }, Alignment.Center) {
        Text(name.take(1).uppercase(), color = if (evening) ground.onPop else ground.ink, style = if (size < 40.dp) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleLarge)
    }
}

private val faces = listOf(Place.Training, Place.Food, Place.Sky, Place.Blush, Place.Health)

/** The posts for one audience, with the button for older ones. */
fun LazyListScope.feed(feed: Feed, posts: List<Post>, book: SocialBook, requests: Requests, go: Navigator) {
    if (posts.isEmpty() && feed.hasOlder != null) item { Quiet(LocalTexts.current[T.PostNone], Modifier.padding(vertical = 12.dp)) }
    items(posts.size, key = { posts[it].id }) { index -> Box(Modifier.animateItem()) { PostView(posts[index], book, requests, go, inFeed = feed.audience) } }
    if (feed.hasOlder == true && posts.isNotEmpty()) item {
        SoftButton({ requests.run { feed.older() } }, Modifier.padding(top = 8.dp), enabled = !requests.busy) { Text(LocalTexts.current[T.PostMore]) }
    }
}

/** One post as a card. Without [inFeed] it is the page of the post itself. */
@Composable
fun PostView(post: Post, book: SocialBook, requests: Requests, go: Navigator, inFeed: Audience? = null) {
    val t = LocalTexts.current
    val group = post.group?.let { book.group(it)?.name }?.takeIf { inFeed?.group == null }
    Panel(Modifier.padding(vertical = 6.dp), onClick = if (inFeed != null) ({ go.open(Route.Post(post.id)) }) else null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Initial(post.name)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(if (group != null) t.with(T.PostIn, post.name, group) else post.name, style = MaterialTheme.typography.titleMedium)
                Quiet(t.moment(post.at))
            }
            More(post.removable, T.PostDelete, T.PostDeleteBody, T.PostReport, { go.open(Route.ReportContent(post.id)) }) {
                requests.run {
                    book.delete(post)
                    if (inFeed == null) go.back()
                }
            }
        }
        if (post.body.isNotEmpty()) Text(post.body, Modifier.padding(top = 14.dp), style = if (post.body.length < 60 && post.media == null) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.bodyLarge)
        post.card?.let { CardView(it, Modifier.padding(top = 14.dp)) }
        post.media?.let { Media(book, it, post.video, post.width, post.height, if (post.video) t[T.VideoPlay] else t.with(T.PhotoOf, post.name), Modifier.padding(top = 14.dp)) }
        FlowRow(Modifier.padding(top = 14.dp), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
            ReactionKind.entries.forEach { kind -> Reaction(kind, post.reactions[kind] ?: 0, post.reacted == kind, !requests.busy) { requests.run { book.react(post, kind) } } }
            if (inFeed != null) Pebble(R.drawable.ic_chat_bubble, post.comments, false, t.comments(post.comments), onClick = null)
        }
    }
}

/** What somebody shows from the app, in the colour of the part it comes from. */
@Composable
fun CardView(card: PostCard, modifier: Modifier = Modifier, onRemove: (() -> Unit)? = null) {
    val t = LocalTexts.current
    val (place, icon) = when (card.kind) {
        CardKind.Workout -> Place.Training to R.drawable.ic_exercise
        CardKind.Record -> Place.Food to R.drawable.ic_trophy
        CardKind.Milestone -> Place.Sky to R.drawable.ic_flag
    }
    Painted(place) {
        val ground = LocalGround.current
        Row(modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(ground.field).padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) { }) {
                Headline(card.title, style = MaterialTheme.typography.headlineSmall, color = ground.ink)
                Quiet(t.text(card), Modifier.padding(top = 4.dp))
            }
            if (onRemove != null) Round(R.drawable.ic_close, t[T.Remove], onRemove, Modifier.padding(start = 12.dp), strong = true)
            else Box(Modifier.padding(start = 12.dp).size(52.dp).background(ground.panel, CircleShape), Alignment.Center) { Glyph(icon, ground.ink, Modifier.size(28.dp)) }
        }
    }
}

@Composable
private fun Reaction(kind: ReactionKind, count: Int, on: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val t = LocalTexts.current
    val icon = when (kind) {
        ReactionKind.Bravo -> R.drawable.ic_thumb_up
        ReactionKind.Strong -> R.drawable.ic_exercise
        ReactionKind.Heart -> R.drawable.ic_favorite
    }
    Pebble(icon, count, on, "${t.of(kind)}: $count", onClick.takeIf { enabled })
}

/** A small pill with an icon and a number. It jumps when it is switched on. */
@Composable
private fun Pebble(@DrawableRes icon: Int, count: Int, on: Boolean, label: String, onClick: (() -> Unit)?) {
    val ground = LocalGround.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val still = LocalReducedMotion.current
    val jump = remember { Animatable(1f) }
    val back by animateColorAsState(if (on) ground.action else ground.ink.copy(alpha = 0.08f), label = "pebble")
    val ink by animateColorAsState(if (on) ground.onAction else ground.ink, label = "pebble ink")
    val touch = if (onClick == null) Modifier else Modifier.selectable(on, role = Role.Checkbox) {
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        if (!still) scope.launch { jump.snapTo(1.35f); jump.animateTo(1f, bounce()) }
        onClick()
    }
    Row(
        Modifier.clip(CircleShape).then(touch).background(back).heightIn(min = 48.dp).padding(horizontal = 14.dp).clearAndSetSemantics { contentDescription = label },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Glyph(icon, ink, Modifier.size(22.dp).graphicsLayer { scaleX = jump.value; scaleY = jump.value })
        if (count > 0) Text("$count", Modifier.padding(start = 8.dp), color = ink, style = MaterialTheme.typography.labelLarge)
    }
}

/** Removes what is yours, or reports what is not. */
@Composable
private fun More(removable: Boolean, delete: T, deleteBody: T, report: T, onReport: () -> Unit, onDelete: () -> Unit) {
    val t = LocalTexts.current
    var open by remember { mutableStateOf(false) }
    var asking by remember { mutableStateOf(false) }
    Box {
        Round(R.drawable.ic_more_vert, t[T.More], { open = true })
        DropdownMenu(open, { open = false }) {
            if (removable) DropdownMenuItem({ Text(t[delete]) }, { open = false; asking = true })
            else DropdownMenuItem({ Text(t[report]) }, { open = false; onReport() })
        }
    }
    if (asking) Confirm(t[delete], t[deleteBody], t[delete], { asking = false }, onDelete)
}

@Composable
fun PostScreen(go: Navigator, id: String) {
    val book = LocalCore.current.social ?: return
    val t = LocalTexts.current
    val requests = rememberRequests()
    var opened by remember { mutableStateOf<Post?>(null) }
    var gone by remember { mutableStateOf(false) }
    var words by rememberSaveable { mutableStateOf("") }
    val known by book.feed().posts.collectAsStateWithLifecycle()
    // A reaction changes the list. The talk only comes with the opened post.
    val post = (known.firstOrNull { it.id == id } ?: opened ?: book.knownPost(id))?.copy(talk = opened?.talk.orEmpty())
    LaunchedEffect(id) { requests.run { opened = book.post(id); gone = opened == null } }
    Screen(
        t[T.Comments], go::back,
        bottom = {
            if (post != null && !gone) Row(
                Modifier.navigationBarsPadding().padding(horizontal = Edge, vertical = 10.dp).widthIn(max = PageWidth),
                Arrangement.spacedBy(10.dp), Alignment.Bottom,
            ) {
                Field(words, { words = it.take(500) }, Modifier.weight(1f), placeholder = { Text(t[T.CommentHint]) }, keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences))
                Round(R.drawable.ic_send, t[T.CommentSend], { requests.run { opened = book.comment(id, words); words = "" } }, Modifier.size(56.dp), strong = true, enabled = !requests.busy && words.isNotBlank())
            }
        },
    ) {
        item { Problem(requests) }
        if (gone || post == null) {
            if (gone) item { Quiet(t[T.PostGone]) }
            return@Screen
        }
        item { PostView(post, book, requests, go) }
        item { Spacer(Modifier.padding(top = 10.dp)) }
        rows(post.talk, { it.id }) { comment -> CommentRow(comment, { go.open(Route.ReportContent(id, comment.id)) }) { requests.run { opened = book.deleteComment(id, comment.id) } } }
    }
}

@Composable
private fun CommentRow(comment: Comment, onReport: () -> Unit, onDelete: () -> Unit) {
    val t = LocalTexts.current
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        Initial(comment.name, 36.dp)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(comment.name, style = MaterialTheme.typography.titleSmall)
            Text(comment.body, style = MaterialTheme.typography.bodyLarge)
            Quiet(t.moment(comment.at))
        }
        More(comment.removable, T.CommentDelete, T.CommentDeleteBody, T.CommentReport, onReport, onDelete)
    }
}

/** The posts of a challenge. Those of a group stand on the page of the group. */
@Composable
fun PostsScreen(go: Navigator, challenge: String) {
    val book = LocalCore.current.social ?: return
    val t = LocalTexts.current
    val requests = rememberRequests()
    val feed = remember { book.feed(Audience(challenge = challenge)) }
    val posts by feed.posts.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { requests.run { feed.load() } }
    Screen(t[T.Posts], go::back, actions = { Round(R.drawable.ic_add, t[T.PostNew], { go.open(Route.NewPost(challenge = challenge)) }, strong = true) }) {
        item { Problem(requests) }
        feed(feed, posts, book, requests, go)
    }
}

@Composable
fun NewPostScreen(go: Navigator, group: String?, challenge: String?, week: String? = null, parts: String = "") {
    val core = LocalCore.current
    val book = core.social ?: return
    val t = LocalTexts.current
    val state by book.state.collectAsStateWithLifecycle()
    val requests = rememberRequests()
    val picked = rememberPicked()
    var words by rememberSaveable { mutableStateOf("") }
    var card by remember { mutableStateOf(week?.let { day -> core.reports.weekCard(core.reports.weekOf(LocalDate.parse(day)), WeekPart.entries.filter { it.name in parts.split(',') }.toSet()) }) }
    var choosing by remember { mutableStateOf(false) }
    var where by rememberSaveable { mutableStateOf(group) }
    val me = state?.me ?: return
    Screen(
        t[T.PostNew], go::back,
        bottom = {
            Column(Modifier.navigationBarsPadding().padding(horizontal = Edge, vertical = 12.dp).widthIn(max = PageWidth)) {
                Go(
                    t[if (requests.busy) T.PostSending else T.PostSend],
                    { requests.run { book.publish(words, card, picked.ready?.file, Audience(where, challenge)); go.back() } },
                    enabled = !requests.busy && !picked.working && (words.isNotBlank() || card != null || picked.ready != null), icon = R.drawable.ic_send,
                )
            }
        },
    ) {
        item {
            Problem(requests)
            Field(words, { words = it.take(1000) }, Modifier.fillMaxWidth(), placeholder = { Text(t[T.PostHint]) }, minLines = 4, keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences))
        }
        item {
            val chosen = card
            if (chosen == null) {
                SoftButton({ choosing = true }, Modifier.padding(top = 16.dp)) { Glyph(R.drawable.ic_exercise); Text(t[T.PostWorkout], Modifier.padding(start = 10.dp)) }
            } else {
                CardView(chosen, Modifier.padding(top = 16.dp)) { card = null }
                Quiet(t[T.PostShows], Modifier.padding(top = 8.dp))
            }
        }
        item { if (me.minor) Quiet(t[T.PostNoPhotos], Modifier.padding(top = 16.dp)) else PickMedia(picked, t[T.PostPhoto]) }
        val groups = state?.groups.orEmpty().filter { it.joined }
        if (challenge == null && groups.isNotEmpty()) item {
            Section(t[T.PostFor]) { Choices(listOf(null) + groups.map { it.id }, { it == where }, { id -> groups.firstOrNull { it.id == id }?.name ?: t[T.PostForFriends] }) { where = it } }
        }
    }
    if (choosing) Sheet({ choosing = false }) {
        val cards = remember { core.postCards() }
        Column(Modifier.padding(horizontal = Edge).padding(bottom = 32.dp), Arrangement.spacedBy(10.dp)) {
            Headline(t[T.PostWorkout], style = MaterialTheme.typography.headlineSmall)
            if (cards.isEmpty()) Empty(null, t[T.NoHistoryBody])
            cards.take(8).forEach { one -> Box(Modifier.clip(MaterialTheme.shapes.medium).selectable(false, role = Role.Button) { card = one; choosing = false }) { CardView(one) } }
        }
    }
}
