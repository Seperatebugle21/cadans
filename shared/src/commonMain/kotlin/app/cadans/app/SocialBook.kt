package app.cadans.app

import app.cadans.model.ChallengeWork
import app.cadans.model.DataSource
import app.cadans.model.Metric
import app.cadans.model.Routine
import app.cadans.social.Asks
import app.cadans.social.Audience
import app.cadans.social.BreakReason
import app.cadans.social.BreakState
import app.cadans.social.Challenge
import app.cadans.social.ChallengeBoard
import app.cadans.social.ChallengeCall
import app.cadans.social.ChallengeDraft
import app.cadans.social.ChallengeMode
import app.cadans.social.ChallengePerson
import app.cadans.social.ChallengePhase
import app.cadans.social.ChallengePreset
import app.cadans.social.ChallengeReader
import app.cadans.social.Decision
import app.cadans.social.DecisionKind
import app.cadans.social.FeedbackKind
import app.cadans.social.FriendCode
import app.cadans.social.Group
import app.cadans.social.GroupChange
import app.cadans.social.Measure
import app.cadans.social.MediaFile
import app.cadans.social.Nudge
import app.cadans.social.Period
import app.cadans.social.Person
import app.cadans.social.Post
import app.cadans.social.PostCard
import app.cadans.social.ReactionKind
import app.cadans.social.Reading
import app.cadans.social.ReportReason
import app.cadans.social.RoutineLetter
import app.cadans.social.RoutineOffer
import app.cadans.social.ScoreState
import app.cadans.social.SocialState
import app.cadans.social.Wish
import app.cadans.store.Days
import app.cadans.store.RecordStore
import app.cadans.sync.Cloud
import app.cadans.sync.CloudException
import app.cadans.sync.CloudProblem
import app.cadans.text.Texts
import app.cadans.training.PlannedState
import io.ktor.http.ContentType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonArrayBuilder
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import kotlin.time.Instant
import kotlin.uuid.Uuid

/**
 * Friends, groups, posts and challenges. Unlike everything else in the app this lives on the server,
 * because other people have to see it. The last known state is kept, so it can be read without a connection.
 */
class SocialBook internal constructor(
    private val store: RecordStore,
    private val cloud: Cloud,
    private val profiles: ProfileBook,
    private val training: TrainingBook,
    private val health: HealthBook,
    private val texts: () -> Texts,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val loading = Mutex()
    private val mutable = MutableStateFlow(store.setting(KEPT)?.let { runCatching { json.decodeFromString<SocialState>(it) }.getOrNull() }?.let(::unread))

    /** Null until it was loaded once. */
    val state: StateFlow<SocialState?> = mutable.asStateFlow()

    /** What the server already has, so the same is not sent on every start. */
    private var sent: List<Outgoing> = emptyList()

    init {
        // For who did something for a challenge before the app kept it with the training.
        mutable.value?.let(::keepOwnWork)
    }

    val signedIn: Boolean get() = cloud.session != null
    private val today get() = store.now.today()
    private val minor: Boolean get() = profiles.profile()?.ageBandOn(today)?.isMinor ?: true

    /** Whether a suspension has ended, by itself or because an admin ended it. The server says so, because the clock of a phone can be wrong. */
    fun isOver(decision: Decision): Boolean = isOver(decision, state.value?.me?.suspended == true)

    private fun isOver(decision: Decision, suspended: Boolean) = decision.kind == DecisionKind.Suspension && (decision.until == null || !suspended)

    /** The server keeps a decision for a while after an objection. What somebody has read stays away until there is an answer. */
    private fun unread(state: SocialState): SocialState {
        val read = read()
        val left = state.decisions.filter { mark(it) !in read }
        val over = left.filter { isOver(it, state.me?.suspended == true) }
        val answered = answered()
        return state.copy(decisions = left - over.drop(1).toSet(), routines = state.routines.filter { it.id !in answered })
    }

    private fun read(): Set<String> = store.setting(READ)?.split(' ').orEmpty().toSet()
    private fun mark(decision: Decision) = if (decision.answer == null) "${decision.id}" else "${decision.id}a"

    fun until(decision: Decision): LocalDate? = decision.until?.let { store.now.dayOf(Instant.parse(it).toEpochMilliseconds()) }

    fun board(challenge: Challenge): ChallengeBoard = ChallengeBoard(challenge, today, state.value?.me?.id)

    /** Every day of everybody, for challenges that were opened. The state only has the days of this person. */
    private val opened = mutableMapOf<String, Challenge>()

    fun challenge(id: String, round: Int? = null): ChallengeBoard? {
        val known = state.value?.challenges?.firstOrNull { it.id == id } ?: return null
        return ChallengeBoard(opened[id] ?: known, today, state.value?.me?.id, round)
    }

    @Throws(Exception::class)
    suspend fun open(challenge: String): ChallengeBoard? {
        decode<Challenge?>(call("challenge_open") { put("challenge", challenge) })?.let { opened[challenge] = it }
        return challenge(challenge)
    }

    /** Running and coming challenges first, then what ended. */
    fun boards(): List<ChallengeBoard> = state.value?.challenges.orEmpty().map(::board).sortedWith(compareBy({ it.phase == ChallengePhase.Done }, { it.starts }))

    /** The challenges that run for this person, with the ones that still ask something today first, and of those what takes one tap. */
    @Throws(Exception::class)
    fun running(): List<ChallengeBoard> = state.value?.challenges.orEmpty().filter { it.joined }.map(::board).filter { it.phase == ChallengePhase.Running }.sortedWith(compareBy({ it.asks.ordinal }, { it.finish == null }, { it.challenge.isHabit }, { it.starts }))

    /** What the challenges of this person ask on [day]. Days of rest and breaks are left out. */
    fun on(day: LocalDate): List<DayChallenge> = state.value?.challenges.orEmpty().filter { it.joined && !it.rests(day) }.mapNotNull { challenge ->
        val round = challenge.round(day)
        val starts = challenge.roundStart(round)
        val index = (0 until challenge.periods).firstOrNull { day >= starts && day < challenge.period.after(starts, it + 1) } ?: return@mapNotNull null
        val mine = challenge.people.firstOrNull { it.id != null && it.id == state.value?.me?.id } ?: return@mapNotNull null
        if (mine.breaks.any { it.state == BreakState.Yes && day in it.from..it.to }) return@mapNotNull null
        val goal = if (challenge.mode == ChallengeMode.Each) challenge.goal(index) else null
        val valid = mine.scores.filter { it.state == ScoreState.Counts || it.state == ScoreState.Waiting }
        val done = valid.filter { it.day == day }.sumOf { it.value }
        val total = valid.filter { it.day in challenge.period.after(starts, index)..day }.sumOf { it.value }
        val now = when {
            day == today -> when (board(challenge).asks) {
                Asks.Something -> PlannedState.Open
                Asks.Done -> PlannedState.Done
                Asks.Nothing -> PlannedState.Done.takeIf { done > 0 }
            }
            // What was reached for the whole week asks nothing more.
            day > today -> PlannedState.Coming.takeIf { goal == null || total < goal }
            challenge.daily -> if (done >= (goal ?: 1)) PlannedState.Done else PlannedState.Missed
            // A week or a month can still be reached on another day.
            else -> PlannedState.Done.takeIf { done > 0 }
        } ?: return@mapNotNull null
        DayChallenge(challenge, goal, done, total, now)
    }.sortedBy { it.state.ordinal }

    /** What friends and challenges ask of this person today. Null when nothing goes on. */
    fun asks(): Asks? {
        val social = state.value ?: return null
        if (social.me == null) return null
        if (social.invitations.isNotEmpty() || social.asking.isNotEmpty() || offers().isNotEmpty()) return Asks.Something
        val now = running()
        return if (now.any { it.waitsForMe }) Asks.Something else now.minOfOrNull { it.asks }
    }

    fun draft(): ChallengeDraft = ChallengeDraft(Measure.Workouts, ChallengeMode.Each, Measure.Workouts.goals(Period.Week, minor).suggestion, Period.Week, Period.Week.suggestion, today)

    /** Turns a sentence into a challenge that the person still checks. Null when it is not clear. */
    fun read(typed: String): Reading? = reader().read(typed)

    /** The same for what a model on the phone made of the sentence. */
    fun read(wish: Wish): Reading? = reader().read(wish)

    private fun reader() = ChallengeReader(today, minor, canTime, state.value?.accepted.orEmpty().map { Person(it.id, it.name) }) { move, measure -> texts().of(move, measure) }

    /** Ready-made challenges that are possible for this person. */
    fun presets(): List<ChallengePreset> = ChallengePreset.entries.filter { (it.growth == null || canGrow) && it.measure in measures }.filter { preset ->
        val ready = preset.draft(today)
        ready.tidy(minor).let { it.target == ready.target && it.growth == ready.growth } || preset.mode == ChallengeMode.Together
    }

    /** Whether the server knows goals that go up. One that was set up earlier would keep the goal of the first day for ever. */
    val canGrow: Boolean get() = (state.value?.level ?: 0) >= GROWING

    /** The same for a challenge in seconds. */
    private val canTime: Boolean get() = (state.value?.level ?: 0) >= TIMING

    /** Everything that a challenge can count. */
    val measures: List<Measure> get() = Measure.entries.filter { it != Measure.Seconds || canTime }

    fun tidy(draft: ChallengeDraft): ChallengeDraft = draft.tidy(minor)

    /** Loads the current state and sends what friends and challenges may know. */
    @Throws(Exception::class)
    suspend fun refresh() {
        if (!signedIn || !loading.tryLock()) return
        try {
            load()
            tellAnswers()
            val me = state.value?.me ?: return
            if (me.suspended) return
            if (me.minor != minor) call("social_update") { put("name", me.name); put("minor", minor); put("shares", me.shares) }
            val outgoing = listOfNotNull(
                if (me.shares) Outgoing("share_moments", moments()) else null,
                Outgoing("challenge_scores", scores()).takeIf { it.items.isNotEmpty() },
            )
            tidyFiles()
            if (outgoing == sent) return
            outgoing.filter { it !in sent }.forEach { change -> call(change.function) { put("items", change.items) } }
            sent = outgoing
            load()
        } finally {
            loading.unlock()
        }
    }

    /** For the background: only for who takes part, and it is fine when it fails. */
    @Throws(Exception::class)
    suspend fun keepUp() {
        val now = state.value
        if (!signedIn || (now != null && now.me == null && !now.moderator)) return
        try {
            // A quick look costs almost nothing. Now and then everything, because it also sends the own steps and minutes.
            if (now == null || now.level < CALLING || store.now.ms() - (store.setting(LOADED)?.toLongOrNull() ?: 0) > HOUR) refresh() else peek()
        } catch (_: CloudException) {
            return
        }
    }

    /** Asks whether something is new, and only then for what it is. For an app that is open, so it can be asked often. */
    @Throws(Exception::class)
    suspend fun peek() {
        if (!signedIn || (state.value?.level ?: 0) < CALLING) return
        val mark = call("news_mark") {}
        // The end of a suspension is no news, so somebody who waits for that asks every time.
        if (mark == store.setting(MARK) && state.value?.me?.suspended != true) return
        refresh()
        store.putSetting(MARK, mark)
    }

    @Throws(Exception::class)
    suspend fun join(name: String) = act("social_join") { put("name", name.trim()); put("minor", minor) }

    @Throws(Exception::class)
    suspend fun update(name: String, shares: Boolean) {
        call("social_update") { put("name", name.trim()); put("minor", minor); put("shares", shares) }
        sent = emptyList()
        refresh()
    }

    @Throws(Exception::class)
    suspend fun leave() {
        removeFiles()
        act("social_leave") {}
    }

    /** A new code that works once, for five minutes. The previous one stops working. */
    @Throws(Exception::class)
    suspend fun code(): FriendCode {
        // From before the question, so that the time on the screen never ends later than that of the server.
        val until = store.now.ms() + FriendCode.LASTS_MS
        return FriendCode(json.parseToJsonElement(call("friend_code") {}).jsonPrimitive.content.chunked(5).joinToString("-"), until)
    }

    fun secondsLeft(code: FriendCode): Int = ((code.untilMs - store.now.ms() + 999) / 1000).coerceIn(0, FriendCode.LASTS_MS / 1000).toInt()

    /** The code in what a camera read, what somebody typed or a whole message that they pasted. */
    fun codeIn(text: String): String? = FriendCode.find(text)

    @Throws(Exception::class)
    suspend fun ask(code: String) {
        call("friend_attempt") {}
        act("friend_ask") { put("code", codeIn(code) ?: code) }
    }

    /** Also ends a friendship or withdraws a request when [agrees] is false. */
    @Throws(Exception::class)
    suspend fun answer(person: String, agrees: Boolean) = act("friend_answer") { put("person", person); put("agrees", agrees) }

    @Throws(Exception::class)
    suspend fun block(person: String, active: Boolean) = act("person_block") { put("person", person); put("active", active) }

    @Throws(Exception::class)
    suspend fun mute(person: String, active: Boolean) = act("person_mute") { put("person", person); put("active", active) }

    @Throws(Exception::class)
    suspend fun report(person: String, reason: ReportReason, note: String, block: Boolean) {
        call("person_report") { put("person", person); put("reason", json.encodeToJsonElement(reason)); put("note", note.trim().take(1000)) }
        if (block) block(person, true)
    }

    @Throws(Exception::class)
    suspend fun cheer(moment: Long, active: Boolean) = act("cheer") { put("moment", moment); put("active", active) }

    // Routines

    /** Whether the server can take a routine to a friend. True as long as nobody asked it. */
    val canSend: Boolean get() = (state.value?.level ?: SENDING) >= SENDING

    /** Sends the exercises of [routine] to friends. The days and the weights stay here. */
    @Throws(Exception::class)
    suspend fun send(routine: Routine, people: Set<String>) {
        call("routine_send") { people(people); put("body", json.encodeToJsonElement(training.letter(routine))) }
    }

    /** What friends sent and what still waits for an answer. */
    fun offers(): List<RoutineOffer> = state.value?.routines.orEmpty().mapNotNull { sent ->
        // What another app sends is not always something that this one can read.
        val letter = runCatching { json.decodeFromJsonElement<RoutineLetter>(sent.body) }.getOrNull()?.tidy() ?: return@mapNotNull null
        RoutineOffer(sent.id, sent.person, sent.name, sent.at, training.arrived(letter), letter.own)
    }

    fun offer(id: Long): RoutineOffer? = offers().firstOrNull { it.id == id }

    /** Puts the routine with the own ones. It also works without a connection, and then the server hears it later. */
    @Throws(Exception::class)
    suspend fun take(offer: RoutineOffer): Routine {
        val routine = training.takeOver(offer.routine, offer.own)
        decline(offer)
        return routine
    }

    @Throws(Exception::class)
    suspend fun decline(offer: RoutineOffer) {
        store.putSetting(ANSWERED, (answered() + offer.id).joinToString(" "))
        mutable.value = state.value?.let(::unread)
        try {
            tellAnswers()
        } catch (_: CloudException) {
            return
        }
    }

    private fun answered(): Set<Long> = store.setting(ANSWERED)?.split(' ')?.mapNotNull(String::toLongOrNull).orEmpty().toSet()

    /** The server keeps a routine until it hears that there was an answer. What was told stays known here until the server no longer gives it. */
    private suspend fun tellAnswers() {
        val answered = answered()
        if (answered.isNotEmpty()) call("routine_close") { putJsonArray("ids") { answered.forEach { add(JsonPrimitive(it)) } } }
    }

    // Groups

    fun group(id: String): Group? = state.value?.groups?.firstOrNull { it.id == id }

    /** Returns the id of the new group. */
    @Throws(Exception::class)
    suspend fun createGroup(name: String, people: Set<String>): String {
        val made = call("group_create") { put("name", name.trim()); people(people) }
        load()
        return json.parseToJsonElement(made).jsonPrimitive.content
    }

    @Throws(Exception::class)
    suspend fun invite(group: String, people: Set<String>) = act("group_invite") { put("circle", group); people(people) }

    /** Joins, declines or leaves. */
    @Throws(Exception::class)
    suspend fun answerGroup(group: String, joins: Boolean) = act("group_answer") { put("circle", group); put("joins", joins) }

    @Throws(Exception::class)
    suspend fun renameGroup(group: String, name: String) = act("group_rename") { put("circle", group); put("name", name.trim()) }

    @Throws(Exception::class)
    suspend fun changePerson(group: String, person: String, change: GroupChange) =
        act("group_person") { put("circle", group); put("person", person); put("change", json.encodeToJsonElement(change)) }

    // Posts

    private val feeds = mutableMapOf<Audience, Feed>()

    /** The same one every time, so that a screen that comes back shows what was loaded before. */
    fun feed(audience: Audience = Audience()): Feed = feeds.getOrPut(audience) {
        Feed(this, audience, keptPosts().filter { (audience.group == null || it.group == audience.group) && (audience.challenge == null || it.challenge == audience.challenge) })
    }

    private fun changed(post: Post): Post = post.also { feeds.values.forEach { feed -> feed.put(it) } }

    /** The newest posts that were loaded, also without a connection. */
    fun keptPosts(): List<Post> = store.setting(POSTS)?.let { runCatching { json.decodeFromString<List<Post>>(it) }.getOrNull() }.orEmpty()

    /** Twenty posts, or fewer at the end. Older ones come after the last post of the previous page. */
    @Throws(Exception::class)
    suspend fun posts(audience: Audience = Audience(), after: Post? = null): List<Post> {
        val text = call("social_feed") { put("before", after?.at); put("circle", audience.group); put("challenge", audience.challenge) }
        val posts = decode<List<Post>>(text)
        if (after == null && audience == Audience()) store.putSetting(POSTS, text)
        return posts
    }

    /** The post as far as a list already showed it. */
    fun knownPost(id: String): Post? = feeds.values.firstNotNullOfOrNull { feed -> feed.posts.value.firstOrNull { it.id == id } }

    /** A post with everything said about it, or null when it is gone. */
    @Throws(Exception::class)
    suspend fun post(id: String): Post? = decode<Post?>(call("post_open") { put("post", id) }).also { found -> if (found == null) feeds.values.forEach { it.drop(id) } else changed(found) }

    /** Returns the id of the new post. */
    @Throws(Exception::class)
    suspend fun publish(body: String, card: PostCard?, media: MediaFile?, audience: Audience): String {
        val file = media?.let { send(it) }
        val made = call("post_create") {
            put("body", body.trim().take(1000))
            put("card", card?.let { json.encodeToJsonElement(it) } ?: JsonNull)
            put("media", file)
            put("width", media?.width)
            put("height", media?.height)
            put("circle", audience.group)
            put("challenge", audience.challenge)
        }
        return json.parseToJsonElement(made).jsonPrimitive.content
    }

    @Throws(Exception::class)
    suspend fun delete(post: Post) {
        call("post_delete") { put("post", post.id) }
        feeds.values.forEach { it.drop(post.id) }
        post.media?.takeIf { it.startsWith("${state.value?.me?.id}/") }?.let { cloud.removeFiles(listOf(it)) }
    }

    /** Returns the post as it is after the reaction. The same reaction again takes it back. */
    @Throws(Exception::class)
    suspend fun react(post: Post, kind: ReactionKind): Post {
        val next = kind.takeIf { it != post.reacted }
        call("post_react") { put("post", post.id); put("kind", next?.let { json.encodeToJsonElement(it) } ?: JsonNull) }
        val counts = post.reactions.toMutableMap()
        post.reacted?.let { counts[it] = (counts[it] ?: 1) - 1 }
        next?.let { counts[it] = (counts[it] ?: 0) + 1 }
        return changed(post.copy(reacted = next, reactions = counts.filterValues { it > 0 }))
    }

    @Throws(Exception::class)
    suspend fun comment(post: String, body: String): Post? {
        call("comment_add") { put("post", post); put("body", body.trim().take(500)) }
        return post(post)
    }

    @Throws(Exception::class)
    suspend fun deleteComment(post: String, comment: Long): Post? {
        call("comment_delete") { put("comment", comment) }
        return post(post)
    }

    @Throws(Exception::class)
    suspend fun reportContent(post: String?, comment: Long?, reason: ReportReason, note: String) {
        call("content_report") { put("post", post); put("comment", comment); put("reason", json.encodeToJsonElement(reason)); put("note", note.trim().take(1000)) }
    }

    // Photos and videos

    /** Photos that were opened, newest last. A person who scrolls back does not load them again. */
    private val photos = LinkedHashMap<String, ByteArray>()

    @Throws(Exception::class)
    suspend fun photo(media: String): ByteArray {
        photos.remove(media)?.let { kept -> return kept.also { photos[media] = it } }
        val bytes = cloud.file(media)
        photos[media] = bytes
        while (photos.size > 1 && photos.values.sumOf { it.size } > MOST_PHOTO_MEMORY) photos.remove(photos.keys.first())
        return bytes
    }

    @Throws(Exception::class)
    suspend fun videoAddress(media: String): String = cloud.fileAddress(media)

    private suspend fun send(media: MediaFile): String {
        if (media.bytes.size > MediaFile.MOST_BYTES) throw CloudException(CloudProblem.StorageFull)
        val name = "${checkNotNull(state.value?.me).id}/${Uuid.random()}.${if (media.video) "mp4" else "jpg"}"
        cloud.sendFile(name, media.bytes, if (media.video) ContentType.Video.MP4 else ContentType.Image.JPEG)
        if (!media.video) photos[name] = media.bytes
        return name
    }

    /** Removes every file of this person from the server. An account can only go after its files. */
    internal suspend fun removeFiles() {
        cloud.removeFiles(decode<List<String>>(call("media_left") { put("everything", true) }))
    }

    /** Files of posts and proof that no longer exist, for example because a group was removed. */
    private suspend fun tidyFiles() {
        val day = today.toString()
        if (store.setting(TIDIED) == day) return
        cloud.removeFiles(decode<List<String>>(call("media_left") { put("everything", false) }))
        store.putSetting(TIDIED, day)
    }

    // News

    @Throws(Exception::class)
    suspend fun seenNews() {
        val newest = state.value?.news?.maxOfOrNull { it.id } ?: return
        act("notices_seen") { put("until", newest) }
    }

    /** Whether the phone shows news outside the app. */
    var notifies: Boolean
        get() = store.setting(NOTIFIES) != "no"
        set(value) = store.putSetting(NOTIFIES, if (value) null else "no")

    /** News that this device did not show a notification for yet, in a sentence each and the newest first. Asking for it counts as shown. */
    fun freshNews(): List<String> {
        val t = texts()
        val notices = fresh(SHOWN, state.value?.news.orEmpty()) { it.id }.map { it.at to t.text(it) }
        val calls = fresh(CALLED, calls()) { it.id }.map { it.at to say(it) }
        val routines = fresh(OFFERED, offers()) { it.id }.map { it.at to t.text(it) }
        return (notices + calls + routines).sortedByDescending { Instant.parse(it.first) }.map { it.second }.distinct()
    }

    private fun <A> fresh(setting: String, all: List<A>, id: (A) -> Long): List<A> {
        val shown = store.setting(setting)?.toLongOrNull() ?: 0
        val fresh = all.filter { id(it) > shown }
        fresh.maxOfOrNull(id)?.let { store.putSetting(setting, it.toString()) }
        return fresh
    }

    // Calls: somebody else did it already, or sends a few words

    /** What others let know today about the challenges in which this person still has something to do. */
    fun calls(): List<ChallengeCall> {
        val open = on(today).filter { it.waits }.map { it.challenge.id }.toSet()
        // Somebody who fills in yesterday just after midnight says nothing about today.
        return state.value?.calls.orEmpty().filter { it.challenge in open && (it.day ?: today) == today && store.now.dayOf(Instant.parse(it.at).toEpochMilliseconds()) == today }
    }

    fun nameOf(call: ChallengeCall): String = state.value?.challenges?.firstOrNull { it.id == call.challenge }?.let { texts().title(it) }.orEmpty()

    /** A call in words. Somebody who did a part of a goal of more days is not done with it. */
    fun say(call: ChallengeCall): String = texts().text(call, nameOf(call), whole = state.value?.challenges?.firstOrNull { it.id == call.challenge }?.daily != false)

    /** Who can use a few words, in a challenge that was opened. Empty when the server does not know this yet. */
    fun idle(challenge: String): List<ChallengePerson> {
        if ((state.value?.level ?: 0) < CALLING || challenge !in opened) return emptyList()
        return challenge(challenge)?.takeIf { it.phase == ChallengePhase.Running }?.idle.orEmpty()
    }

    fun nudged(challenge: String, person: String): Boolean = state.value?.nudged.orEmpty().any { it.challenge == challenge && it.person == person }

    /** Once a day for everybody in every challenge. */
    @Throws(Exception::class)
    suspend fun nudge(challenge: String, person: String, words: Nudge) =
        act("challenge_nudge") { put("challenge", challenge); put("person", person); put("words", words.ordinal) }

    // Challenges

    /** Returns the id of the new challenge. */
    @Throws(Exception::class)
    suspend fun create(draft: ChallengeDraft): String {
        val ready = draft.tidy(minor)
        val made = call("challenge_create") {
            putJsonObject("plan") {
                put("measure", json.encodeToJsonElement(if (ready.measure == Measure.Seconds) Measure.Reps else ready.measure))
                if (ready.measure == Measure.Seconds) put("timed", true)
                put("what", ready.what.trim().takeIf { ready.measure.entered })
                put("title", ready.title.trim().ifEmpty { null })
                put("mode", json.encodeToJsonElement(ready.mode))
                put("target", if (ready.mode == ChallengeMode.Most) null else ready.target)
                put("starts", ready.starts.toString())
                put("period", json.encodeToJsonElement(ready.period))
                put("periods", ready.periods)
                putJsonArray("rest_days") { ready.restDays.sorted().forEach { add(JsonPrimitive(it)) } }
                put("misses", ready.misses)
                put("breaks", json.encodeToJsonElement(ready.breaks))
                put("proof", json.encodeToJsonElement(ready.proof))
                put("confirmations", ready.confirmations)
                if (ready.teams.isNotEmpty()) putJsonArray("teams") { ready.teams.forEach { add(JsonPrimitive(it.trim())) } }
                put("repeats", ready.repeats)
                put("circle", ready.group)
                ready.growth?.let {
                    put("step", it.step)
                    put("step_every", it.every)
                    put("step_top", it.top)
                }
            }
            people(ready.people)
        }
        refresh()
        return json.parseToJsonElement(made).jsonPrimitive.content
    }

    @Throws(Exception::class)
    suspend fun inviteTo(challenge: String, people: Set<String>) = change(challenge, "challenge_invite") { people(people) }

    /** Joins, declines or leaves. */
    @Throws(Exception::class)
    suspend fun respond(challenge: String, joins: Boolean, team: Int? = null) {
        call("challenge_answer") { put("challenge", challenge); put("joins", joins); put("team", team) }
        opened.remove(challenge)
        refresh()
    }

    /** What somebody did on a day: repetitions, or a habit that is done. With [media] as proof when the challenge asks for it. */
    @Throws(Exception::class)
    suspend fun enter(challenge: String, day: LocalDate, amount: Int, camera: Boolean = false, note: String = "", media: MediaFile? = null) {
        val file = media?.let { send(it) }
        change(challenge, "challenge_entry") {
            put("day", day.toString())
            put("amount", amount)
            put("camera", camera)
            put("note", note.trim().take(200))
            put("media", file)
        }
    }

    @Throws(Exception::class)
    suspend fun confirm(challenge: String, person: String, day: LocalDate, agrees: Boolean) =
        change(challenge, "challenge_vote") { put("person", person); put("day", day.toString()); put("agrees", agrees) }

    @Throws(Exception::class)
    suspend fun takeBreak(challenge: String, from: LocalDate, to: LocalDate, reason: BreakReason, note: String) =
        change(challenge, "challenge_break") { put("first_day", from.toString()); put("last_day", to.toString()); put("reason", json.encodeToJsonElement(reason)); put("note", note.trim().take(200)) }

    @Throws(Exception::class)
    suspend fun cancelBreak(challenge: String, id: Long) {
        call("break_cancel") { put("break", id) }
        reload(challenge)
    }

    @Throws(Exception::class)
    suspend fun answerBreak(challenge: String, id: Long, agrees: Boolean) {
        call("break_answer") { put("break", id); put("agrees", agrees) }
        reload(challenge)
    }

    /** No new round after the current one. */
    @Throws(Exception::class)
    suspend fun stopRepeating(challenge: String) = change(challenge, "challenge_stop") {}

    @Throws(Exception::class)
    suspend fun removeFrom(challenge: String, person: String) = change(challenge, "challenge_remove") { put("person", person) }

    private suspend fun change(challenge: String, function: String, arguments: JsonObjectBuilder.() -> Unit) {
        call(function) { put("challenge", challenge); arguments() }
        reload(challenge)
    }

    private suspend fun reload(challenge: String) {
        load()
        open(challenge)
    }

    @Throws(Exception::class)
    suspend fun seen(decision: Long) {
        val state = decode<SocialState>(store.setting(KEPT) ?: return)
        val suspended = state.me?.suspended == true
        // Several suspensions that ended are one message, so they go together.
        val now = state.decisions.filter { it.id == decision || isOver(it, suspended) }
        now.forEach { call("decision_seen") { put("decision", it.id) } }
        store.putSetting(READ, (read() + now.map(::mark)).joinToString(" "))
        load()
    }

    @Throws(Exception::class)
    suspend fun appeal(decision: Long, note: String) = act("decision_appeal") { put("decision", decision); put("note", note.trim().take(1000)) }

    /** Whether the server can take the address along with feedback, for an answer. */
    val canReply: Boolean get() = (state.value?.level ?: 0) >= AdminBook.LEVEL

    /** Works for everybody with an account, also without taking part. With [reply] the address goes along. */
    @Throws(Exception::class)
    suspend fun feedback(kind: FeedbackKind, message: String, about: String, reply: Boolean) {
        call("send_feedback") {
            put("kind", json.encodeToJsonElement(kind))
            put("message", message.trim().take(2000))
            put("about", about.take(200))
            if (canReply) put("reply", reply)
        }
    }

    /** Finds out what this account may do, for somebody who never opened the part with friends. */
    @Throws(Exception::class)
    suspend fun look() {
        if (signedIn && state.value?.me == null && loading.tryLock()) {
            try {
                load()
            } finally {
                loading.unlock()
            }
        }
    }

    fun forget() {
        listOf(KEPT, POSTS, SHOWN, CALLED, MARK, LOADED, TIDIED, READ, OFFERED, ANSWERED).forEach { store.putSetting(it, null) }
        sent = emptyList()
        opened.clear()
        photos.clear()
        feeds.clear()
        mutable.value = null
    }

    private suspend fun act(function: String, arguments: JsonObjectBuilder.() -> Unit) {
        try {
            call(function, arguments)
        } catch (e: CloudException) {
            // So that the reason stands there at once.
            if (e.problem == CloudProblem.Suspended) load()
            throw e
        }
        load()
    }

    private inline fun <reified A> decode(text: String): A = runCatching { json.decodeFromString<A>(text) }.getOrElse { throw CloudException(CloudProblem.Server, "unreadable answer: ${it.message}") }

    private fun JsonObjectBuilder.people(people: Set<String>) {
        putJsonArray("people") { people.forEach { add(JsonPrimitive(it)) } }
    }

    private suspend fun load() {
        val text = call("social_state") {}
        val fresh = decode<SocialState>(text)
        store.putSetting(KEPT, text)
        store.putSetting(LOADED, store.now.ms().toString())
        store.putSetting(ANSWERED, answered().intersect(fresh.routines.map { it.id }.toSet()).joinToString(" ").ifEmpty { null })
        mutable.value = unread(fresh)
        keepOwnWork(fresh)
    }

    /** Only what this person did. What the others did stays on the page of the challenge. */
    private fun keepOwnWork(state: SocialState) {
        val me = state.me?.id ?: return
        val counted = state.challenges.filter { it.joined && it.measure.counted && it.what != null }
        training.keep(
            counted.flatMap { c ->
                c.people.filter { it.id == me }.flatMap { it.scores }.map { ChallengeWork("${c.id}:${it.day}", it.day, c.what.orEmpty(), it.extra, c.id, c.title, c.measure == Measure.Seconds) }
            },
        )
    }

    private suspend fun call(function: String, arguments: JsonObjectBuilder.() -> Unit): String = cloud.call(function, buildJsonObject(arguments))

    /** Workouts that a watch recorded as well appear once. */
    private fun moved(from: LocalDate, to: LocalDate): List<Moved> {
        val workouts = training.history().filter { store.now.dayOf(it.startedAtMs) in from..to }
        val activities = health.activities(from, to)
        val copies = copies(store.now, workouts, activities)
        return workouts.map { Moved(it.id, STRENGTH, store.now.dayOf(it.startedAtMs), copies.lasted(it), it.byHand && !copies.has(it)) } +
            activities.filter { it !in copies }.map { Moved(it.id, it.type.name, it.day, it.minutes, it.source == DataSource.Manual) }
    }

    private fun moments(): JsonArray = buildJsonArray {
        moved(Days.shift(today, -13), today).filter { it.minutes in 1..1440 }.sortedByDescending { it.day }.take(100).forEach { m ->
            // Not the id itself, so that nothing on the server can be linked to the encrypted data.
            item { put("key", m.id.hashCode().toUInt().toString(16).padStart(8, '0')); put("kind", m.kind); put("minutes", m.minutes); put("day", m.day.toString()); put("by_hand", m.byHand) }
        }
    }

    private fun scores(): JsonArray = buildJsonArray {
        // The round before is open for three more days. Older days of a long challenge were sent before.
        val open = boards().filter { it.challenge.joined && !it.challenge.measure.entered }
            .flatMap { board -> listOf(board, ChallengeBoard(board.challenge, today, null, board.round - 1)).distinctBy { it.round } }
            .filter { today >= it.starts && today <= Days.shift(it.ends, 3) }
        for (board in open.take(20)) {
            val until = minOf(today, board.ends)
            val days = generateSequence(maxOf(board.starts, Days.shift(until, -MOST_DAYS))) { Days.shift(it, 1) }.takeWhile { it <= until }
            val values = values(board.challenge.measure, days.first(), until)
            for (day in days) item {
                val (value, byHand) = values[day] ?: (0 to false)
                put("challenge", board.challenge.id)
                put("day", day.toString())
                put("value", value.coerceIn(0, board.challenge.measure.perDay))
                put("by_hand", byHand)
            }
        }
    }

    private fun values(measure: Measure, from: LocalDate, to: LocalDate): Map<LocalDate, Pair<Int, Boolean>> = when (measure) {
        Measure.Steps -> {
            val byHand = health.entries(Metric.Steps, from, to).filter { it.source == DataSource.Manual }.map { store.now.dayOf(it.atMs) }.toSet()
            health.daily(Metric.Steps, from, to).associate { it.day to (it.value.toInt() to (it.day in byHand)) }
        }
        else -> moved(from, to).filter { measure == Measure.Minutes || it.minutes >= SHORTEST_WORKOUT }.groupBy { it.day }
            .mapValues { (_, list) -> (if (measure == Measure.Minutes) list.sumOf { it.minutes } else list.size) to list.any { it.byHand } }
    }

    private fun JsonArrayBuilder.item(build: JsonObjectBuilder.() -> Unit) {
        addJsonObject(build)
    }

    private data class Moved(val id: String, val kind: String, val day: LocalDate, val minutes: Int, val byHand: Boolean)

    private data class Outgoing(val function: String, val items: JsonArray)

    companion object {
        /** The [app.cadans.social.Moment.kind] of a strength workout. All others are names of an activity type. */
        const val STRENGTH = "Strength"
        const val SHORTEST_WORKOUT = 10
        private const val GROWING = 4
        private const val TIMING = 6

        /** The number of the file in backend/migrations with calls, products and what waits for an admin. */
        internal const val CALLING = 7

        /** The number of the file in backend/migrations with routines for friends. */
        private const val SENDING = 8
        private const val HOUR = 3_600_000L
        private const val KEPT = "social"
        private const val POSTS = "social_posts"
        private const val SHOWN = "social_news_shown"
        private const val CALLED = "social_calls_shown"
        private const val OFFERED = "social_routines_shown"
        private const val ANSWERED = "social_routines_answered"
        private const val MARK = "social_mark"
        private const val LOADED = "social_loaded"
        private const val READ = "social_decisions_read"
        private const val NOTIFIES = "social_news_notify"
        private const val TIDIED = "social_files_tidied"
        private const val MOST_PHOTO_MEMORY = 24 * 1024 * 1024
        private const val MOST_DAYS = 41
    }
}
