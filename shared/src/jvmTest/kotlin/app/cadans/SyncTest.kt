package app.cadans

import app.cadans.app.AccountStep
import app.cadans.app.AppCore
import app.cadans.model.Metric
import app.cadans.sync.CloudConfig
import app.cadans.sync.CloudException
import app.cadans.sync.CloudProblem
import app.cadans.sync.SyncState
import app.cadans.sync.WrongSecretException
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Behaves like the SQL functions in backend/, which have their own tests against real Postgres. */
private class FakeServer {
    data class Row(val key: String, val clock: String, val body: String, val seq: Long)

    val rows = mutableMapOf<String, Row>()
    var envelope: JsonObject? = null
    var seq = 0L
    var refreshes = 0
    var expiresIn = 3600
    var failNext = 0
    var loseNextPushResponse = false
    var loseNextEnvelopeResponse = false
    var offline = false
    var emptyPulls = 0
    var refused = 0

    /** Whether 0006_code.sql has run on it, and whether it holds a copy of the key. */
    var knowsCode = false
    var kept = false

    val engine = MockEngine { handle(it) }

    private fun MockRequestHandleScope.json(text: String, status: HttpStatusCode = HttpStatusCode.OK) =
        respond(text, status, headersOf("Content-Type", "application/json"))

    private fun session() = """{"access_token":"t$refreshes","refresh_token":"r$refreshes","expires_in":$expiresIn,"user":{"id":"u","email":"a@b.be"}}"""

    private fun MockRequestHandleScope.handle(request: HttpRequestData): HttpResponseData {
        if (offline) throw IOException("no route to host")
        if (failNext > 0) {
            failNext--
            return json("{}", HttpStatusCode.BadGateway)
        }
        val body = (request.body as? TextContent)?.text?.let { Json.parseToJsonElement(it) }
        return when (request.url.encodedPath.substringAfter("/")) {
            "auth/v1/token" -> {
                if ("refresh_token" in request.url.parameters["grant_type"]!!) {
                    if (body!!.jsonObject["refresh_token"]!!.jsonPrimitive.content != "r$refreshes") return json("""{"error_code":"refresh_token_already_used"}""", HttpStatusCode.BadRequest)
                    refreshes++
                } else if (body!!.jsonObject["password"]!!.jsonPrimitive.content != "secret-password") {
                    return json("""{"error_code":"invalid_credentials"}""", HttpStatusCode.BadRequest)
                }
                json(session())
            }
            "auth/v1/logout", "rest/v1/rpc/register_device" -> json("")
            "rest/v1/rpc/key_kept", "rest/v1/rpc/key_keep", "rest/v1/rpc/key_open" -> {
                if (!knowsCode) return json("""{"code":"PGRST202","message":"Could not find the function"}""", HttpStatusCode.NotFound)
                if ("key_keep" in request.url.encodedPath) kept = true
                json(if ("key_kept" in request.url.encodedPath) "$kept" else "null")
            }
            "rest/v1/key_envelope" -> if (request.method.value == "GET") json(JsonArray(listOfNotNull(envelope)).toString()) else {
                if (envelope != null) return json("""{"code":"23505"}""", HttpStatusCode.Conflict)
                envelope = body!!.jsonObject
                if (loseNextEnvelopeResponse) {
                    loseNextEnvelopeResponse = false
                    throw IOException("connection reset")
                }
                json("", HttpStatusCode.Created)
            }
            "rest/v1/rpc/push_items" -> {
                val rejected = body!!.jsonObject["items"]!!.jsonArray.map { it.jsonObject }.mapNotNull { item ->
                    val (key, clock, content) = listOf("key", "clock", "body").map { item[it]!!.jsonPrimitive.content }
                    val old = rows[key]
                    if (old != null && old.clock > clock) {
                        refused++
                        return@mapNotNull "\"$key\""
                    }
                    if (old?.clock != clock) rows[key] = Row(key, clock, content, ++seq)
                    null
                }
                if (loseNextPushResponse) {
                    loseNextPushResponse = false
                    throw IOException("connection reset")
                }
                json(rejected.toString())
            }
            "rest/v1/rpc/pull_items" -> {
                if (emptyPulls-- > 0) return json("[]")
                val after = body!!.jsonObject["after_seq"]!!.jsonPrimitive.content.toLong()
                val max = body.jsonObject["max_items"]!!.jsonPrimitive.content.toInt()
                json(rows.values.filter { it.seq > after }.sortedBy { it.seq }.take(max).joinToString(",", "[", "]") { """{"key":"${it.key}","clock":"${it.clock}","body":"${it.body}","seq":${it.seq}}""" })
            }
            else -> json("{}", HttpStatusCode.NotFound)
        }
    }
}

private val AppCore.engine get() = checkNotNull(sync)
private val AppCore.api get() = checkNotNull(cloud)

class SyncTest {
    private val server = FakeServer()
    private val now = TestNow()

    private fun device() = core(now, TestPlatform(server.engine, CloudConfig("https://cloud.test", "public")))

    @Test
    fun theAddressWorksInEveryWayTheDashboardShowsIt() {
        val plain = CloudConfig("https://abc.supabase.co", "sb_publishable_x")
        for (shown in listOf("", "/", "/rest/v1", "/rest/v1/", "/auth/v1/", "/storage/v1")) {
            assertEquals(plain, CloudConfig.orNull(" https://abc.supabase.co$shown ", "sb_publishable_x\n"))
        }
        assertEquals("http://localhost:54321", CloudConfig.orNull("http://localhost:54321/", "local")?.url)
        for (nothing in listOf(null, "", " ", "abc")) assertNull(CloudConfig.orNull(nothing, "key"))
        assertNull(CloudConfig.orNull(plain.url, " "))
    }

    private suspend fun pair(): Triple<AppCore, AppCore, String> {
        val a = device()
        a.api.signIn("a@b.be", "secret-password")
        val code = assertNotNull(a.engine.setUp())
        val b = device()
        b.api.signIn("a@b.be", "secret-password")
        assertNull(b.engine.setUp(), "An account keeps its first key")
        b.engine.unlock(code)
        return Triple(a, b, code)
    }

    private fun weight(core: AppCore) = core.profiles.latestWeight()

    @Test
    fun dataReachesASecondDeviceAndTheServerCannotReadIt() = runTest {
        val (a, b) = pair()
        a.health.add(Metric.Weight, 81.25, now.today())
        a.engine.sync()
        assertIs<SyncState.Done>(a.engine.state.value)
        b.engine.sync()
        assertEquals(81.25, weight(b))
        assertEquals(0, a.store.pendingCount())
        assertEquals(0, b.store.pendingCount(), "Received data must not be sent back")
        val stored = server.rows.values.joinToString { it.key + it.body } + server.envelope
        assertFalse("measurement" in stored || "Weight" in stored || "81.25" in stored)
    }

    /** The app is newer than the server. Everything goes as it did before, until somebody runs the new file. */
    @Test
    fun aServerWithoutTheNewFileStillGivesARecoveryCode() = runTest {
        val a = device()
        val me = checkNotNull(a.account)
        a.health.add(Metric.Weight, 81.25, now.today())
        val step = assertIs<AccountStep.SaveRecoveryCode>(me.signIn("a@b.be", "secret-password"))
        assertIs<SyncState.Done>(me.syncState)
        assertFalse(me.canMail || me.asksAboutMail())
        assertNull(me.codeByMail)
        val b = device()
        val other = checkNotNull(b.account)
        assertEquals(AccountStep.EnterRecoveryCode, other.signIn("a@b.be", "secret-password"))
        assertEquals(AccountStep.Ready, other.unlock(step.code))
        assertEquals(81.25, weight(b), "The data comes along at once")
        assertFalse(other.canMail || other.asksAboutMail())

        server.knowsCode = true
        assertTrue(me.asksAboutMail(), "Somebody who wrote down a recovery code is asked first")
        assertFalse(server.kept)
        me.setCodeByMail(true)
        assertTrue(server.kept)
        assertEquals(AccountStep.Ready, other.proceed())
        assertEquals(true, other.codeByMail)
        assertFalse(other.asksAboutMail())
    }

    @Test
    fun deletionsTravel() = runTest {
        val (a, b) = pair()
        val m = a.health.add(Metric.Weight, 80.0, now.today())
        a.engine.sync()
        b.engine.sync()
        b.health.delete(m.id)
        b.engine.sync()
        a.engine.sync()
        assertNull(weight(a))
        assertEquals(1, a.store.trash().size, "A deletion from elsewhere stays recoverable here")
    }

    @Test
    fun theNewestEditWinsAndTheOtherIsKept() = runTest {
        val (a, b) = pair()
        a.profiles.save(lifter().copy(displayName = "start"))
        a.engine.sync()
        b.engine.sync()
        now.time += 1000
        a.profiles.save(lifter().copy(displayName = "older"))
        now.time += 1000
        b.profiles.save(lifter().copy(displayName = "newer"))
        b.engine.sync()
        a.engine.sync()
        b.engine.sync()
        assertEquals("newer", a.profiles.profile()?.displayName)
        assertEquals("newer", b.profiles.profile()?.displayName)
        assertTrue(a.store.conflictHistory("profile", "me").any { "older" in it.payload })
    }

    @Test
    fun anEditThatLosesDuringTheUploadIsStillKept() = runTest {
        val (a, b) = pair()
        a.profiles.save(lifter().copy(displayName = "start"))
        a.engine.sync()
        b.engine.sync()
        now.time += 1000
        a.profiles.save(lifter().copy(displayName = "older"))
        now.time += 1000
        b.profiles.save(lifter().copy(displayName = "newer"))
        b.engine.sync()
        // A's first download comes a moment too early to see B's version, so A's upload is refused.
        server.emptyPulls = 1
        a.engine.sync()
        assertEquals(1, server.refused)
        assertEquals("newer", a.profiles.profile()?.displayName)
        assertTrue(a.store.conflictHistory("profile", "me").any { "older" in it.payload })
        assertEquals(0, a.store.pendingCount())
    }

    @Test
    fun aLostResponseDoesNotDuplicateAnything() = runTest {
        val (a, b) = pair()
        a.nutrition.addWater(250, now.today())
        server.loseNextPushResponse = true
        a.engine.sync()
        a.engine.sync()
        b.engine.sync()
        assertEquals(250, b.nutrition.water(now.today()))
        assertEquals(0, a.store.pendingCount())
    }

    @Test
    fun offlineChangesWaitAndArriveLater() = runTest {
        val (a, b) = pair()
        server.offline = true
        repeat(3) { a.nutrition.addWater(200, now.today()) }
        a.engine.sync()
        assertEquals(SyncState.Failed(CloudProblem.Offline), a.engine.state.value)
        assertTrue(a.store.pendingCount() >= 3)
        assertEquals(600, a.nutrition.water(now.today()))
        server.offline = false
        a.engine.sync()
        b.engine.sync()
        assertEquals(600, b.nutrition.water(now.today()))
    }

    @Test
    fun shortServerFailuresAreRetried() = runTest {
        val (a, _) = pair()
        a.nutrition.addWater(200, now.today())
        server.failNext = 2
        a.engine.sync()
        assertIs<SyncState.Done>(a.engine.state.value)
    }

    @Test
    fun manyRecordsSyncInPages() = runTest {
        val (a, b) = pair()
        repeat(1203) { a.nutrition.addWater(1, now.today()) }
        a.engine.sync()
        b.engine.sync()
        assertEquals(1203, b.nutrition.water(now.today()))
    }

    @Test
    fun aWrongRecoveryCodeUnlocksNothing() = runTest {
        val (_, _, code) = pair()
        val c = device()
        c.api.signIn("a@b.be", "secret-password")
        c.engine.sync()
        assertEquals(SyncState.Locked, c.engine.state.value)
        val wrong = (if (code[0] == '0') "1" else "0") + code.drop(1)
        assertFailsWith<WrongSecretException> { c.engine.unlock(wrong) }
        assertFalse(c.engine.hasKey)
    }

    @Test
    fun aLostReplyWhileCreatingTheKeyDoesNotLockTheAccount() = runTest {
        val a = device()
        a.api.signIn("a@b.be", "secret-password")
        server.loseNextEnvelopeResponse = true
        assertFailsWith<CloudException> { a.engine.setUp() }
        assertFalse(a.engine.hasKey)
        val code = assertNotNull(a.engine.setUp(), "The second attempt recognises its own key")
        assertEquals(code, a.engine.recoveryCode)
        a.nutrition.addWater(250, now.today())
        a.engine.sync()
        val b = device()
        b.api.signIn("a@b.be", "secret-password")
        b.engine.unlock(code)
        b.engine.sync()
        assertEquals(250, b.nutrition.water(now.today()))
    }

    @Test
    fun expiredSessionsRenewOnceAndRefusedOnesSignOut() = runTest {
        server.expiresIn = 30
        val a = device()
        a.api.signIn("a@b.be", "secret-password")
        a.api.envelope()
        assertEquals(1, server.refreshes)
        server.refreshes = 9
        assertEquals(CloudProblem.SignedOut, assertFailsWith<CloudException> { a.api.envelope() }.problem)
        assertNull(a.api.session)
    }

    @Test
    fun aWrongPasswordIsReportedAsSuch() = runTest {
        val error = assertFailsWith<CloudException> { device().api.signIn("a@b.be", "nope") }
        assertEquals(CloudProblem.WrongCredentials, error.problem)
    }
}
