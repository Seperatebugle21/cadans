package app.cadans.app

import app.cadans.model.DataSource
import app.cadans.model.Metric
import app.cadans.social.Challenge
import app.cadans.social.ChallengeBoard
import app.cadans.social.ChallengeMode
import app.cadans.social.ChallengePhase
import app.cadans.social.Decision
import app.cadans.social.FeedbackKind
import app.cadans.social.Measure
import app.cadans.social.ReportReason
import app.cadans.social.SocialState
import app.cadans.store.Days
import app.cadans.store.RecordStore
import app.cadans.sync.Cloud
import app.cadans.sync.CloudException
import app.cadans.sync.CloudProblem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonArrayBuilder
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlin.time.Instant

/** A new challenge while it is being put together. */
data class ChallengeDraft(val measure: Measure, val mode: ChallengeMode, val target: Int, val weeks: Int, val starts: LocalDate, val people: Set<String>) {
    /** Between which goals the person can choose, and how big one step is. */
    fun range(minor: Boolean): IntRange = measure.weekly(minor).let { if (mode == ChallengeMode.Together) it.first..it.last * weeks * size else it }
    val step: Int get() = if (mode == ChallengeMode.Together) measure.step * 2 else measure.step
    private val size get() = people.size + 1

    /** The goal follows the number of people and weeks, until the person chooses one. */
    fun suggested(): ChallengeDraft = copy(target = if (mode == ChallengeMode.Together) measure.suggestion * weeks * size else measure.suggestion)
}

/**
 * Friends and challenges. Unlike everything else in the app this lives on the server, because other
 * people have to see it. The last known state is kept, so it can be read without a connection.
 */
class SocialBook internal constructor(
    private val store: RecordStore,
    private val cloud: Cloud,
    private val profiles: ProfileBook,
    private val training: TrainingBook,
    private val health: HealthBook,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val loading = Mutex()
    private val mutable = MutableStateFlow(store.setting(KEPT)?.let { runCatching { json.decodeFromString<SocialState>(it) }.getOrNull() })

    /** Null until it was loaded once. */
    val state: StateFlow<SocialState?> = mutable.asStateFlow()

    /** What the server already has, so the same is not sent on every start. */
    private var sent: List<Outgoing> = emptyList()

    val signedIn: Boolean get() = cloud.session != null
    private val today get() = store.now.today()
    private val minor: Boolean get() = profiles.profile()?.ageBandOn(today)?.isMinor ?: true

    fun until(decision: Decision): LocalDate? = decision.until?.let { store.now.dayOf(Instant.parse(it).toEpochMilliseconds()) }

    fun board(challenge: Challenge): ChallengeBoard = ChallengeBoard(challenge, today, state.value?.me?.id)

    fun challenge(id: String): ChallengeBoard? = state.value?.challenges?.firstOrNull { it.id == id }?.let(::board)

    /** Running and coming challenges first, then what ended. */
    fun boards(): List<ChallengeBoard> = state.value?.challenges.orEmpty().map(::board).sortedWith(compareBy({ it.phase == ChallengePhase.Done }, { it.challenge.starts }))

    fun draft(): ChallengeDraft = ChallengeDraft(Measure.Workouts, ChallengeMode.Each, Measure.Workouts.suggestion, 4, today, emptySet())

    /** Loads the current state and sends what friends and challenges may know. */
    @Throws(Exception::class)
    suspend fun refresh() {
        if (!signedIn || !loading.tryLock()) return
        try {
            load()
            val me = state.value?.me ?: return
            if (me.suspended) return
            if (me.minor != minor) call("social_update") { put("name", me.name); put("minor", minor); put("shares", me.shares) }
            val outgoing = listOfNotNull(
                if (me.shares) Outgoing("share_moments", moments()) else null,
                Outgoing("challenge_scores", scores()).takeIf { it.items.isNotEmpty() },
            )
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
        if (state.value?.me == null) return
        try {
            refresh()
        } catch (_: CloudException) {
            return
        }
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
    suspend fun leave() = act("social_leave") {}

    /** A new code that works once, for seven days. The previous one stops working. */
    @Throws(Exception::class)
    suspend fun code(): String = json.parseToJsonElement(call("friend_code") {}).jsonPrimitive.content.chunked(5).joinToString("-")

    @Throws(Exception::class)
    suspend fun ask(code: String) {
        call("friend_attempt") {}
        act("friend_ask") { put("code", code) }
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

    /** Returns the id of the new challenge. */
    @Throws(Exception::class)
    suspend fun create(draft: ChallengeDraft): String {
        val made = call("challenge_create") {
            put("measure", json.encodeToJsonElement(draft.measure))
            put("mode", json.encodeToJsonElement(draft.mode))
            put("target", if (draft.mode == ChallengeMode.Most) null else draft.target)
            put("starts", draft.starts.toString())
            put("weeks", draft.weeks)
            putJsonArray("people") { draft.people.forEach { add(JsonPrimitive(it)) } }
        }
        refresh()
        return json.parseToJsonElement(made).jsonPrimitive.content
    }

    /** Joins, declines or leaves. */
    @Throws(Exception::class)
    suspend fun respond(challenge: String, joins: Boolean) {
        call("challenge_answer") { put("challenge", challenge); put("joins", joins) }
        refresh()
    }

    @Throws(Exception::class)
    suspend fun excuse(challenge: String, week: Int, active: Boolean) = act("challenge_excuse") { put("challenge", challenge); put("week", week); put("active", active) }

    @Throws(Exception::class)
    suspend fun seen(decision: Long) = act("decision_seen") { put("decision", decision) }

    @Throws(Exception::class)
    suspend fun appeal(decision: Long, note: String) = act("decision_appeal") { put("decision", decision); put("note", note.trim().take(1000)) }

    /** Works for everybody with an account, also without taking part. */
    @Throws(Exception::class)
    suspend fun feedback(kind: FeedbackKind, message: String, about: String) {
        call("send_feedback") { put("kind", json.encodeToJsonElement(kind)); put("message", message.trim().take(2000)); put("about", about.take(200)) }
    }

    fun forget() {
        store.putSetting(KEPT, null)
        sent = emptyList()
        mutable.value = null
    }

    private suspend fun act(function: String, arguments: JsonObjectBuilder.() -> Unit) {
        call(function, arguments)
        load()
    }

    private suspend fun load() {
        val text = call("social_state") {}
        val fresh = runCatching { json.decodeFromString<SocialState>(text) }.getOrElse { throw CloudException(CloudProblem.Server, "unreadable social state") }
        store.putSetting(KEPT, text)
        mutable.value = fresh
    }

    private suspend fun call(function: String, arguments: JsonObjectBuilder.() -> Unit): String = cloud.call(function, buildJsonObject(arguments))

    /** Workouts that a watch recorded as well appear once. */
    private fun moved(from: LocalDate, to: LocalDate): List<Moved> {
        val workouts = training.history().filter { store.now.dayOf(it.startedAtMs) in from..to }
        val activities = health.activities(from, to).filter { a -> workouts.none { health.overlaps(it.startedAtMs, it.endedAtMs, a) } }
        return workouts.map { Moved(it.id, STRENGTH, store.now.dayOf(it.startedAtMs), it.minutes, false) } +
            activities.map { Moved(it.id, it.type.name, it.day, it.minutes, it.source == DataSource.Manual) }
    }

    private fun moments(): JsonArray = buildJsonArray {
        moved(Days.shift(today, -13), today).filter { it.minutes in 1..1440 }.sortedByDescending { it.day }.take(100).forEach { m ->
            // Not the id itself, so that nothing on the server can be linked to the encrypted data.
            item { put("key", m.id.hashCode().toUInt().toString(16).padStart(8, '0')); put("kind", m.kind); put("minutes", m.minutes); put("day", m.day.toString()); put("by_hand", m.byHand) }
        }
    }

    private fun scores(): JsonArray = buildJsonArray {
        val open = boards().filter { it.challenge.joined && today >= it.challenge.starts && today <= Days.shift(it.ends, 3) }
        for (board in open.take(10)) {
            val until = minOf(today, board.ends)
            val days = generateSequence(board.challenge.starts) { Days.shift(it, 1) }.takeWhile { it <= until }
            val values = values(board.challenge.measure, board.challenge.starts, until)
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
        private const val KEPT = "social"
    }
}
