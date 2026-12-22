package app.cadans

import app.cadans.app.AccountStep
import app.cadans.app.AppCore
import app.cadans.model.ActivityType
import app.cadans.model.Metric
import app.cadans.social.ChallengeMode
import app.cadans.social.FeedbackKind
import app.cadans.social.ReportReason
import app.cadans.social.WeekState
import app.cadans.store.Days
import app.cadans.sync.CloudConfig
import app.cadans.sync.CloudException
import app.cadans.sync.CloudItem
import app.cadans.sync.CloudProblem
import app.cadans.sync.SyncState
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assume
import org.junit.Before
import java.net.URI
import java.net.URLEncoder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.uuid.Uuid

/** The same client code against real Supabase Auth, PostgREST and Postgres. Start it with backend/local.sh up. */
class CloudLiveTest {
    private val server: String? = System.getenv("CADANS_TEST_SERVER")
    private val now = TestNow(System.currentTimeMillis())
    private val email = "t-${Uuid.random()}@example.com"
    private val password = "a-long-test-password"

    @Before
    fun onlyWithAServer() = Assume.assumeTrue("CADANS_TEST_SERVER is not set", server != null)

    private fun device(): AppCore =
        core(now, TestPlatform(OkHttp.create(), CloudConfig(server!!, "local"), platformName = "android")).also { it.profiles.save(lifter()) }

    private val AppCore.me get() = checkNotNull(account)
    private val AppCore.api get() = checkNotNull(cloud)

    /** Reads the code from the newest e-mail to [address], after waiting for e-mail [number]. */
    private suspend fun mail(address: String, heading: String, number: Int = 1): String {
        val inbox = System.getenv("CADANS_TEST_MAIL") ?: "http://localhost:54325"
        repeat(50) {
            val found = Json.parseToJsonElement(URI("$inbox/api/v1/search?query=${URLEncoder.encode("to:\"$address\"", "UTF-8")}").toURL().readText())
                .jsonObject.getValue("messages").jsonArray
            if (found.size >= number) {
                val id = found.first().jsonObject.getValue("ID").jsonPrimitive.content
                val text = Json.parseToJsonElement(URI("$inbox/api/v1/message/$id").toURL().readText()).jsonObject.getValue("HTML").jsonPrimitive.content
                assertTrue(heading in text, text)
                return checkNotNull(Regex(">(\\d{6,10})<").find(text)) { text }.groupValues[1]
            }
            delay(100)
        }
        error("No e-mail arrived for $address")
    }

    private suspend fun newAccount(): Pair<AppCore, String> {
        val a = device()
        assertEquals(AccountStep.ConfirmEmail, a.me.signUp(email, password))
        val step = assertIs<AccountStep.SaveRecoveryCode>(a.me.confirmEmail(email, mail(email, "Confirm your e-mail address")))
        return a to step.code
    }

    private suspend fun secondDevice(code: String): AppCore {
        val b = device()
        assertEquals(AccountStep.EnterRecoveryCode, b.me.signIn(email, password))
        assertEquals(AccountStep.Ready, b.me.unlock(code))
        return b
    }

    @Test
    fun aWholeAccountFromSignUpToDeletion() = runBlocking {
        val (a, code) = newAccount()
        a.health.add(Metric.Weight, 81.25, now.today())
        a.me.sync()
        assertIs<SyncState.Done>(a.me.syncState)

        val b = secondDevice(code)
        now.time += 1000
        b.me.sync()
        assertIs<SyncState.Done>(b.me.syncState)
        assertEquals(81.25, b.profiles.latestWeight())
        assertEquals(setOf(a.me.thisDeviceId, b.me.thisDeviceId), a.me.devices().map { it.id }.toSet())

        a.me.signOut(everywhere = true)
        assertEquals(81.25, a.profiles.latestWeight(), "Signing out keeps the data on the device")

        b.me.signIn(email, password)
        b.me.deleteAccount()
        assertEquals(CloudProblem.WrongCredentials, assertFailsWith<CloudException> { b.me.signIn(email, password) }.problem)
        assertEquals(81.25, b.profiles.latestWeight())
    }

    /** The simplest server has no mail service of its own. Start the backend with CADANS_AUTOCONFIRM=true for this one. */
    @Test
    fun withoutConfirmationByMailAnAccountIsReadyAtOnce(): Unit = runBlocking {
        Assume.assumeTrue("The server sends confirmations", System.getenv("CADANS_AUTOCONFIRM") == "true")
        val a = device()
        val step = assertIs<AccountStep.SaveRecoveryCode>(a.me.signUp(email, password))
        a.health.add(Metric.Weight, 81.25, now.today())
        a.me.sync()
        val b = secondDevice(step.code)
        b.me.sync()
        assertEquals(81.25, b.profiles.latestWeight())
        assertEquals(CloudProblem.EmailTaken, assertFailsWith<CloudException> { device().me.signUp(email, password) }.problem)
    }

    @Test
    fun problemsAreReportedByName() = runBlocking {
        newAccount()
        assertEquals(AccountStep.ConfirmEmail, device().me.signUp(email, password), "The server does not tell strangers who has an account")
        assertEquals(CloudProblem.WeakPassword, assertFailsWith<CloudException> { device().me.signUp("x$email", "short") }.problem)
        assertEquals(CloudProblem.WrongCredentials, assertFailsWith<CloudException> { device().me.signIn(email, "wrong-password") }.problem)
    }

    @Test
    fun aForgottenPasswordIsReplacedWithACode() = runBlocking {
        val (a, _) = newAccount()
        assertEquals(AccountStep.NewPassword, a.me.requestPasswordReset(email))
        val code = mail(email, "Choose a new password")
        assertEquals(CloudProblem.WeakPassword, assertFailsWith<CloudException> { device().me.choosePassword(email, code, "short") }.problem)
        assertEquals(CloudProblem.WrongCode, assertFailsWith<CloudException> { device().me.choosePassword(email, "000000", "a-new-long-password") }.problem)
        assertEquals(AccountStep.EnterRecoveryCode, device().me.choosePassword(email, " $code ", "a-new-long-password"))
        assertEquals(CloudProblem.WrongCredentials, assertFailsWith<CloudException> { device().me.signIn(email, password) }.problem)
        assertEquals(AccountStep.EnterRecoveryCode, device().me.signIn(email, "a-new-long-password"))
    }

    @Test
    fun signingInBeforeConfirmingAsksForTheCodeInTheLanguageOfTheApp(): Unit = runBlocking {
        val a = core(now, TestPlatform(OkHttp.create(), CloudConfig(server!!, "local"), lang = "nl", platformName = "ios"))
        assertEquals(AccountStep.ConfirmEmail, a.me.signUp(email, password))
        mail(email, "Bevestig je e-mailadres")
        delay(1100) // The server sends at most one e-mail a second to the same person.
        assertEquals(AccountStep.ConfirmEmail, a.me.signIn(email, password))
        assertIs<AccountStep.SaveRecoveryCode>(a.me.confirmEmail(email, mail(email, "Bevestig je e-mailadres", number = 2)))
    }

    @Test
    fun anotherAccountDoesNotGetThisDevicesData() = runBlocking {
        val (a, _) = newAccount()
        a.health.add(Metric.Weight, 81.25, now.today())
        a.me.signOut(everywhere = false)
        a.me.signUp("other-$email", password)
        assertEquals(AccountStep.OtherAccountsData, a.me.confirmEmail("other-$email", mail("other-$email", "Confirm")))
        assertIs<AccountStep.SaveRecoveryCode>(a.me.replaceOtherAccountsData())
        assertNull(a.profiles.latestWeight())
        a.me.sync()
        assertTrue(a.api.pull(0, 100).isEmpty(), "Nothing of the first account may be uploaded")
    }

    @Test
    fun refusedVersionsAndStorageErrorsComeThrough() = runBlocking {
        val (a, _) = newAccount()
        val key = "ab".repeat(32)
        assertEquals(emptyList(), a.api.push(listOf(CloudItem(key, "000000000000020-0000-aaaaaaaa", "new"))))
        assertEquals(listOf(key), a.api.push(listOf(CloudItem(key, "000000000000010-0000-aaaaaaaa", "old"))))
        assertEquals("new", a.api.pull(0, 10).single().body)
        val large = "x".repeat(262_000)
        val problem = assertFailsWith<CloudException> {
            repeat(3) { batch -> a.api.push((0 until 40).map { CloudItem("%064x".format(batch * 100 + it), "000000000000020-0000-aaaaaaaa", large) }) }
        }.problem
        assertEquals(CloudProblem.StorageFull, problem)
    }

    /** A reader that remembers the highest number it saw must never miss an item that was written at the same time. */
    @Test
    fun parallelUploadsNeverHideAnItemFromAReader() = runBlocking(Dispatchers.IO) {
        val (a, _) = newAccount()
        val seen = mutableSetOf<String>()
        var done = false
        val reader = launch {
            var cursor = 0L
            while (true) {
                val last = done
                val page = a.api.pull(cursor, 1000)
                page.forEach { seen += it.key; cursor = it.seq }
                if (last && page.isEmpty()) break
                delay(2)
            }
        }
        (0 until 6).map { writer ->
            async { repeat(25) { n -> a.api.push((0 until 10).map { CloudItem("%064x".format(writer * 10_000 + n * 10 + it), "000000000000020-0000-aaaaaaaa", "body") }) } }
        }.awaitAll()
        done = true
        reader.join()
        assertEquals(6 * 25 * 10, seen.size)
    }

    @Test
    fun aYearOfDataUploadsInReasonableTime() = runBlocking {
        val (a, code) = newAccount()
        repeat(365) { d -> repeat(8) { a.nutrition.addWater(250, Days.shift(now.today(), -d)) } }
        val start = System.nanoTime()
        a.me.sync()
        val upload = (System.nanoTime() - start) / 1_000_000
        assertIs<SyncState.Done>(a.me.syncState)
        val b = secondDevice(code)
        val again = System.nanoTime()
        b.me.sync()
        val download = (System.nanoTime() - again) / 1_000_000
        assertEquals(2000, b.nutrition.water(Days.shift(now.today(), -200)))
        println("2920 records: upload $upload ms, download $download ms")
        assertTrue(upload < 30_000 && download < 30_000)
    }

    private val AppCore.friends get() = checkNotNull(social)
    private val AppCore.seen get() = checkNotNull(friends.state.value)

    private suspend fun person(name: String, born: Int = 1992): AppCore {
        val core = device()
        core.profiles.save(lifter().copy(birthDate = Days.of(born, 3, 4)))
        val address = "$name-$email"
        core.me.signUp(address, password)
        core.me.confirmEmail(address, mail(address, "Confirm your e-mail address"))
        core.friends.refresh()
        assertNull(core.seen.me)
        core.friends.join(name)
        return core
    }

    private suspend fun befriend(a: AppCore, b: AppCore) {
        b.friends.ask(a.friends.code().lowercase())
        a.friends.refresh()
        a.friends.answer(a.seen.asking.single().id, true)
        b.friends.refresh()
    }

    @Test
    fun friendsSeeWhatIsSharedAndDoAChallenge() = runBlocking {
        val anna = person("Anna")
        val bram = person("Bram")
        assertEquals(CloudProblem.UnknownFriendCode, assertFailsWith<CloudException> { bram.friends.ask("AAAAA-AAAAA") }.problem)
        befriend(anna, bram)
        assertEquals("Anna", bram.seen.accepted.single().name)

        val today = now.today()
        anna.health.addActivity(ActivityType.Running, today, now.ms() - 3_600_000, 40, 6000.0, null, "secret note")
        anna.friends.refresh()
        bram.friends.refresh()
        assertEquals(emptyList(), bram.seen.moments)
        anna.friends.update("Anna", shares = true)
        bram.friends.refresh()
        val moment = bram.seen.moments.single()
        assertEquals("Running, 40 min · Today · Entered by hand", bram.texts().text(moment))
        bram.friends.cheer(moment.id, true)
        anna.friends.refresh()
        assertEquals(1, anna.seen.moments.single().cheers)

        val draft = anna.friends.draft().copy(people = setOf(anna.seen.accepted.single().id))
        val id = anna.friends.create(draft)
        bram.friends.refresh()
        assertEquals("Anna", bram.seen.invitations.single().by)
        bram.friends.respond(id, true)
        assertEquals("3 workouts a week", bram.texts().title(checkNotNull(bram.friends.challenge(id)).challenge))
        val board = checkNotNull(bram.friends.challenge(id))
        assertEquals(listOf("Bram" to 0, "Anna" to 1), board.standings.map { it.person.name to it.total })
        assertTrue(board.standings.last().byHand)
        bram.friends.excuse(id, 0, true)
        assertEquals(WeekState.Excused, bram.friends.challenge(id)?.mine?.weeks?.first()?.state)

        // Something removed in the app disappears for the others too.
        anna.health.deleteActivity(anna.health.activities(today, today).single().id)
        anna.friends.refresh()
        bram.friends.refresh()
        assertEquals(emptyList(), bram.seen.moments)
        assertEquals(0, bram.friends.challenge(id)?.standings?.last()?.total)

        assertEquals(CloudProblem.WrongGroup, assertFailsWith<CloudException> { anna.friends.create(draft.copy(target = 7)) }.problem)
        bram.friends.report(bram.seen.accepted.single().id, ReportReason.Harassment, "test", block = true)
        assertEquals("Anna", bram.seen.blocked.single().name)
        assertEquals(emptyList(), bram.seen.challenges)
        bram.friends.feedback(FeedbackKind.Idea, "A test message", "test")
        anna.friends.refresh()
        assertEquals(emptyList(), anna.seen.friends)
        anna.friends.leave()
        assertNull(anna.seen.me)
        anna.me.signOut(everywhere = false)
        assertNull(anna.friends.state.value)
    }

    @Test
    fun somebodyUnder18IsProtected() = runBlocking {
        val anna = person("Anna")
        val emma = person("Emma", born = 2010)
        val bram = person("Bram")
        befriend(anna, emma)
        befriend(anna, bram)
        assertTrue(checkNotNull(emma.seen.me).minor)
        val people = anna.seen.accepted.map { it.id }.toSet()
        val draft = anna.friends.draft().copy(people = people)
        assertEquals(CloudProblem.WrongGroup, assertFailsWith<CloudException> { anna.friends.create(draft.copy(mode = ChallengeMode.Most)) }.problem)
        val id = anna.friends.create(draft)
        emma.friends.refresh()
        emma.friends.respond(id, true)
        bram.friends.refresh()
        bram.friends.respond(id, true)
        assertEquals(listOf("Anna", "Bram", null), checkNotNull(bram.friends.challenge(id)).standings.map { it.person.name }.sortedBy { it ?: "~" })
        anna.friends.refresh()
        assertEquals(listOf("Anna", "Bram", "Emma"), checkNotNull(anna.friends.challenge(id)).standings.map { it.person.name }.sortedBy { it ?: "~" })
    }
}
