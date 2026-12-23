package app.cadans.app

import app.cadans.social.AdminState
import app.cadans.social.DecisionKind
import app.cadans.social.Member
import app.cadans.sync.Cloud
import app.cadans.sync.CloudException
import app.cadans.sync.CloudProblem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.put

/**
 * For the people who run the app. The server checks at every call that the caller is one of them, so hiding the pages
 * from others is only for tidiness. Nothing that comes in here is stored on the phone.
 */
class AdminBook internal constructor(private val cloud: Cloud, private val social: SocialBook) {
    private val json = Json { ignoreUnknownKeys = true }

    /** Whether this person runs the app. */
    val allowed: Boolean get() = social.signedIn && social.state.value?.moderator == true

    /** False when the server still misses the file that this needs. */
    val ready: Boolean get() = (social.state.value?.level ?: 0) >= LEVEL

    private val waiting = MutableStateFlow<AdminState?>(null)

    /** What waits for an answer. Null until [refresh]. */
    val state: StateFlow<AdminState?> = waiting

    private val met = mutableMapOf<String, Member>()

    @Throws(Exception::class)
    suspend fun refresh() {
        waiting.value = decode(call("admin_state") {})
    }

    /** Fifty people at a time, newest first. [search] is a part of the address or of the name. */
    @Throws(Exception::class)
    suspend fun people(search: String, skip: Int): List<Member> =
        decode<List<Member>>(call("admin_people") { put("search", search.trim()); put("skip", skip) }).also { found -> found.forEach { met[it.id] = it } }

    /** Exactly this address, or null when nobody has it. */
    @Throws(Exception::class)
    suspend fun find(email: String): Member? = people(email, 0).firstOrNull { it.email.equals(email.trim(), ignoreCase = true) }

    @Throws(Exception::class)
    suspend fun person(id: String): Member? = people(id, 0).firstOrNull { it.id == id }

    /** Somebody who was on the screen before, so that a page does not open empty. */
    fun known(id: String): Member? = met[id]

    fun isMe(member: Member): Boolean = member.id == cloud.session?.user?.id

    /** Null as [kind] means that nothing is wrong. Otherwise the person reads the [reason]. */
    @Throws(Exception::class)
    suspend fun decide(report: Long, kind: DecisionKind?, reason: String, days: Int) = settle("moderate") {
        put("report", report)
        if (kind == null) put("kind", "") else put("kind", json.encodeToJsonElement(kind))
        put("reason", reason.trim())
        put("days", days)
    }

    @Throws(Exception::class)
    suspend fun answer(appeal: Long, overturn: Boolean, answer: String) =
        settle("answer_appeal") { put("decision", appeal); put("overturn", overturn); put("answer", answer.trim()) }

    @Throws(Exception::class)
    suspend fun close(feedback: Long) = settle("close_feedback") { put("feedback", feedback) }

    private suspend fun settle(function: String, arguments: JsonObjectBuilder.() -> Unit) {
        call(function, arguments)
        refresh()
    }

    /**
     * For somebody who cannot get in on a new phone. When the server keeps the key, signing in works one time without a
     * code, and nothing is lost. Otherwise the old key and what it locked go away, because nobody can open that any more,
     * and the phone makes a new key at the next sign-in. Friends and challenges stay.
     */
    @Throws(Exception::class)
    suspend fun letIn(member: Member): Member = change(member, "admin_let_in") {}

    /** For somebody whose message with the code never arrived. */
    @Throws(Exception::class)
    suspend fun confirm(member: Member): Member = change(member, "admin_confirm") {}

    /** The usual message for a new password. It goes to the address of that person. */
    @Throws(Exception::class)
    suspend fun mailPassword(member: Member) = cloud.requestPasswordReset(member.email.orEmpty())

    @Throws(Exception::class)
    suspend fun pause(member: Member, reason: String, days: Int): Member = change(member, "admin_pause") { put("reason", reason.trim()); put("days", days) }

    @Throws(Exception::class)
    suspend fun resume(member: Member): Member = change(member, "admin_resume") {}

    private suspend fun change(member: Member, function: String, arguments: JsonObjectBuilder.() -> Unit): Member {
        call(function) { put("person", member.id); arguments() }
        return person(member.id) ?: member
    }

    private inline fun <reified A> decode(text: String): A = runCatching { json.decodeFromString<A>(text) }.getOrElse { throw CloudException(CloudProblem.Server, "unreadable answer: ${it.message}") }

    private suspend fun call(function: String, arguments: JsonObjectBuilder.() -> Unit): String = cloud.call(function, buildJsonObject(arguments))

    companion object {
        /** The number of the file in backend/migrations with these functions. */
        const val LEVEL = 5

        /** The shortest reason that the server takes. Somebody has to understand what it is about. */
        const val SHORTEST_REASON = 10
    }
}
