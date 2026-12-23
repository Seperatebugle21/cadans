package app.cadans.app

import app.cadans.model.Nutrients
import app.cadans.social.AdminState
import app.cadans.social.AskedProduct
import app.cadans.social.DecisionKind
import app.cadans.social.Desk
import app.cadans.social.Member
import app.cadans.social.ServerProblem
import app.cadans.social.Waiting
import app.cadans.store.RecordStore
import app.cadans.sync.Cloud
import app.cadans.sync.CloudException
import app.cadans.sync.CloudProblem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.put

/**
 * For the people who run the app. The server checks at every call that the caller is one of them, so hiding the pages
 * from others is only for tidiness. Nothing that comes in here is stored on the phone.
 */
class AdminBook internal constructor(private val store: RecordStore, private val cloud: Cloud, private val social: SocialBook) {
    private val json = Json { ignoreUnknownKeys = true }

    /** Whether this person runs the app. */
    val allowed: Boolean get() = social.signedIn && social.state.value?.moderator == true

    /** False when the server still misses the file that this needs. */
    val ready: Boolean get() = (social.state.value?.level ?: 0) >= LEVEL

    private val waiting = MutableStateFlow<AdminState?>(null)

    /** What waits for an answer. Null until [refresh]. */
    val state: StateFlow<AdminState?> = waiting

    private val met = mutableMapOf<String, Member>()

    init {
        cloud.onAnswer = ::answered
    }

    // What waits, and the one notification about it

    /** Null for everybody else. */
    fun waiting(): Waiting? {
        if (!allowed) return null
        val now = social.state.value ?: return null
        val desk = now.desk ?: Desk()
        val problems = listOfNotNull(
            ServerProblem.Down.takeIf { failing() },
            ServerProblem.Old.takeIf { now.level < NEWEST },
            ServerProblem.DataFull.takeIf { desk.dataBytes > MOST_DATA * NEARLY },
            ServerProblem.FilesFull.takeIf { desk.fileBytes > MOST_FILES * NEARLY },
        )
        return Waiting(desk.reports, desk.appeals, desk.feedback, desk.products, problems)
    }

    /** Whether the phone tells an admin that something waits. */
    var notifies: Boolean
        get() = store.setting(NOTIFIES) != "no"
        set(value) = store.putSetting(NOTIFIES, if (value) null else "no")

    /**
     * What to show a notification about now, or null. As long as nobody looked, one notification is enough, however much
     * comes in. Only when it was left for [AGAIN_HOURS] hours it comes back, and not at night. Asking counts as shown.
     */
    fun alert(): Waiting? {
        val waiting = waiting()?.takeIf { notifies } ?: return null
        if (waiting.nothing) {
            store.putSetting(TOLD, null)
            return null
        }
        val now = store.now.ms()
        val told = store.setting(TOLD)?.toLongOrNull()
        val wanted = if (told == null) isNew(waiting) else now - told >= AGAIN_HOURS * HOUR && store.now.minuteOfDay(now) / 60 in AWAKE
        if (!wanted) return null
        store.putSetting(TOLD, now.toString())
        return waiting
    }

    /** An admin opened the page with what waits. The next notification is about something that comes in after this. */
    fun looked() {
        val waiting = waiting() ?: return
        store.putSetting(TOLD, null)
        store.putSetting(SEEN, "${mark()}|${waiting.problems.joinToString(",")}")
    }

    private fun mark() = social.state.value?.desk?.mark.orEmpty()

    private fun isNew(waiting: Waiting): Boolean {
        val (mark, problems) = store.setting(SEEN)?.split('|')?.takeIf { it.size == 2 } ?: return true
        return (waiting.total > 0 && mark != mark()) || waiting.problems.any { it.name !in problems.split(',') }
    }

    /** One bad answer is often gone a second later. Three in a row during ten minutes are a problem. */
    private fun answered(works: Boolean) {
        val before = store.setting(FAILING)?.split('/')?.mapNotNull { it.toLongOrNull() }?.takeIf { it.size == 2 }
        if (works) return if (before == null) Unit else store.putSetting(FAILING, null)
        if (allowed) store.putSetting(FAILING, "${before?.first() ?: store.now.ms()}/${(before?.last() ?: 0) + 1}")
    }

    private fun failing(): Boolean {
        val (since, times) = store.setting(FAILING)?.split('/')?.mapNotNull { it.toLongOrNull() }?.takeIf { it.size == 2 } ?: return false
        return times >= 3 && store.now.ms() - since >= 10 * 60_000
    }

    // Products

    /** Products that people typed over and that wait for approval, the oldest first. Null when the server does not know this yet. */
    @Throws(Exception::class)
    suspend fun products(): List<AskedProduct>? =
        if ((social.state.value?.level ?: 0) < SocialBook.CALLING) null else decode<List<AskedProduct>>(call("admin_products") {})

    /** With the corrections of the admin it goes to everybody. */
    @Throws(Exception::class)
    suspend fun approve(product: AskedProduct, name: String, brand: String?, nutrients: Nutrients, serving: Double?) = decideProduct(product, true) {
        put("name", name.trim())
        put("brand", brand?.trim()?.ifEmpty { null })
        put("per100", SharedFoods.json(nutrients))
        put("serving", serving)
    }

    @Throws(Exception::class)
    suspend fun refuse(product: AskedProduct) = decideProduct(product, false) {
        listOf("name", "brand", "per100", "serving").forEach { put(it, JsonNull) }
    }

    private suspend fun decideProduct(product: AskedProduct, agrees: Boolean, arguments: JsonObjectBuilder.() -> Unit) {
        call("admin_product") { put("ask", product.id); put("agrees", agrees); arguments() }
        social.refresh()
    }

    /** Takes a product away for everybody again. */
    @Throws(Exception::class)
    suspend fun removeProduct(code: String) {
        call("admin_product_remove") { put("code", code) }
    }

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

        /** The last file in backend/migrations. With an older one some of the app does nothing yet. */
        const val NEWEST = 7

        /** The first file that the server of [level] still misses, for the name on the page. */
        const val NEWEST_FILE = "0007_products.sql"

        /** After how long nobody looked, the notification comes back. */
        const val AGAIN_HOURS = 6

        /** What the free server of Supabase holds. */
        const val MOST_DATA = 500L * 1024 * 1024
        const val MOST_FILES = 1024L * 1024 * 1024
        private const val NEARLY = 0.8
        private const val HOUR = 3_600_000L
        private val AWAKE = 8..21
        private const val NOTIFIES = "admin_notify"
        private const val TOLD = "admin_told"
        private const val SEEN = "admin_seen"
        private const val FAILING = "server_failing"

        /** The shortest reason that the server takes. Somebody has to understand what it is about. */
        const val SHORTEST_REASON = 10
    }
}
