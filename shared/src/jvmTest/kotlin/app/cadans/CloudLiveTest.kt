package app.cadans

import app.cadans.app.AccountStep
import app.cadans.app.AppCore
import app.cadans.app.Shared
import app.cadans.model.ActivityType
import app.cadans.model.Metric
import app.cadans.model.Nutrient
import app.cadans.model.Nutrients
import app.cadans.social.Asks
import app.cadans.social.Audience
import app.cadans.social.BreakReason
import app.cadans.social.BreakRule
import app.cadans.social.CardKind
import app.cadans.social.ChallengeMode
import app.cadans.social.ChallengePreset
import app.cadans.social.DecisionKind
import app.cadans.social.FeedbackKind
import app.cadans.social.Measure
import app.cadans.social.MediaFile
import app.cadans.social.NoticeKind
import app.cadans.social.Nudge
import app.cadans.social.PeriodState
import app.cadans.social.PostCard
import app.cadans.social.ProofRule
import app.cadans.social.ReactionKind
import app.cadans.social.ReportReason
import app.cadans.social.ScoreState
import app.cadans.store.Days
import app.cadans.sync.CloudConfig
import app.cadans.sync.CloudException
import app.cadans.sync.CloudItem
import app.cadans.sync.CloudProblem
import app.cadans.sync.SignInWay
import app.cadans.sync.SyncState
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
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
import java.net.InetSocketAddress
import java.net.URI
import java.net.URLEncoder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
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

    private fun inbox(address: String): Int {
        val inbox = System.getenv("CADANS_TEST_MAIL") ?: "http://localhost:54325"
        return Json.parseToJsonElement(URI("$inbox/api/v1/search?query=${URLEncoder.encode("to:\"$address\"", "UTF-8")}").toURL().readText()).jsonObject.getValue("messages").jsonArray.size
    }

    /** With a code from an e-mail, as somebody has to do it. */
    private suspend fun AppCore.deleteForGood() {
        val address = checkNotNull(me.email)
        val before = inbox(address)
        delay(1100)
        me.mailDeleteCode()
        assertFailsWith<CloudException> { me.deleteAccount("000000") }
        assertTrue(me.signedIn, "A wrong code changes nothing")
        me.deleteAccount(mail(address, CODE, before + 1))
        assertFalse(me.signedIn)
    }

    private suspend fun newAccount(): AppCore {
        val a = device()
        assertEquals(AccountStep.ConfirmEmail, a.me.signUp(email, password))
        assertEquals(AccountStep.Ready, a.me.confirmEmail(email, mail(email, "Welcome to Cadans")))
        assertEquals(true, a.me.codeByMail)
        return a
    }

    /** The server sends at most one e-mail a second to the same person. */
    private suspend fun secondDevice(number: Int = 2): AppCore {
        delay(1100)
        val b = device()
        assertEquals(AccountStep.EnterMailCode(email, null), b.me.signIn(email, password))
        assertEquals(AccountStep.Ready, b.me.openWithMailCode(mail(email, CODE, number)))
        return b
    }

    /** What an account looks like that was made before the server could keep the key: it got a recovery code and no question yet. */
    private suspend fun AppCore.asBefore(): String {
        api.forgetKey()
        store.putSetting("new_phone_way", null)
        return checkNotNull(me.recoveryCode)
    }

    @Test
    fun aWholeAccountFromSignUpToDeletion() = runBlocking {
        val a = newAccount()
        a.health.add(Metric.Weight, 81.25, now.today())
        a.me.sync()
        assertIs<SyncState.Done>(a.me.syncState)

        val b = secondDevice()
        now.time += 1000
        b.me.sync()
        assertIs<SyncState.Done>(b.me.syncState)
        assertEquals(81.25, b.profiles.latestWeight())
        assertEquals(setOf(a.me.thisDeviceId, b.me.thisDeviceId), a.me.devices().map { it.id }.toSet())

        a.me.signOut(everywhere = true)
        assertEquals(81.25, a.profiles.latestWeight(), "Signing out keeps the data on the device")

        b.me.signIn(email, password)
        b.deleteForGood()
        assertEquals(CloudProblem.WrongCredentials, assertFailsWith<CloudException> { b.me.signIn(email, password) }.problem)
        assertEquals(81.25, b.profiles.latestWeight())
    }

    /** The simplest server has no mail service of its own. Start the backend with CADANS_AUTOCONFIRM=true for this one. */
    @Test
    fun withoutConfirmationByMailAnAccountIsReadyAtOnce(): Unit = runBlocking {
        Assume.assumeTrue("The server sends confirmations", System.getenv("CADANS_AUTOCONFIRM") == "true")
        val a = device()
        assertEquals(AccountStep.Ready, a.me.signUp(email, password))
        a.health.add(Metric.Weight, 81.25, now.today())
        a.me.sync()
        val b = secondDevice(number = 1)
        b.me.sync()
        assertEquals(81.25, b.profiles.latestWeight())
        assertEquals(CloudProblem.EmailTaken, assertFailsWith<CloudException> { device().me.signUp(email, password) }.problem)
    }

    /** Plays the other company: everybody who arrives is [address] and agrees at once. */
    private fun <T> withGitHub(address: String, test: suspend () -> T): T {
        fun HttpExchange.answer(body: String) = use {
            responseHeaders.add("Content-Type", "application/json")
            sendResponseHeaders(200, body.length.toLong())
            responseBody.write(body.toByteArray())
        }
        val gitHub = HttpServer.create(InetSocketAddress(54330), 0)
        val id = address.hashCode() and 0xFFFFFF
        gitHub.createContext("/login/oauth/access_token") { it.answer("""{"access_token":"x","token_type":"bearer","scope":"user:email"}""") }
        gitHub.createContext("/api/v3/user") {
            it.answer(if (it.requestURI.path.endsWith("emails")) """[{"email":"$address","primary":true,"verified":true}]""" else """{"id":$id,"login":"anna","name":"Anna","email":"$address"}""")
        }
        gitHub.start()
        try {
            return runBlocking { test() }
        } finally {
            gitHub.stop(0)
        }
    }

    /** What the browser does: it opens the page, agrees, and follows the way back until that leads to the app. */
    private fun browse(page: String): String {
        val client = java.net.http.HttpClient.newHttpClient()
        fun next(address: String) = client.send(java.net.http.HttpRequest.newBuilder(URI(address)).build(), java.net.http.HttpResponse.BodyHandlers.ofString())
            .let { answer -> answer.headers().firstValue("Location").orElseThrow { AssertionError("${answer.statusCode()} ${answer.body()}") } }
        val company = next(page)
        assertTrue("54330" in company, company)
        val state = checkNotNull(Regex("[?&]state=([^&]+)").find(company)).groupValues[1]
        return next("$server/auth/v1/callback?code=agreed&state=$state")
    }

    @Test
    fun signingInWithAnotherCompany(): Unit = withGitHub(email) {
        val a = device()
        assertEquals(listOf(SignInWay.GitHub), a.me.signInWays())

        // Somebody without an account, on the page for people who have one.
        assertEquals(CloudProblem.NoAccountYet, assertFailsWith<CloudException> { a.me.finishSignIn(browse(a.me.signInPage(SignInWay.GitHub)), onlyExisting = true) }.problem)
        assertFalse(a.me.signedIn)

        val back = browse(a.me.signInPage(SignInWay.GitHub))
        assertTrue(back.startsWith("cadans://login?code="), back)
        assertNull(device().me.finishSignIn(back, onlyExisting = false), "Another device did not ask for this code")
        assertEquals(AccountStep.Ready, a.me.finishSignIn(back, onlyExisting = false))
        assertEquals(email, a.me.email)
        a.health.add(Metric.Weight, 81.25, now.today())
        a.me.sync()

        val b = device()
        assertEquals(AccountStep.EnterMailCode(email, null), b.me.finishSignIn(browse(b.me.signInPage(SignInWay.GitHub)), onlyExisting = true))
        assertEquals(AccountStep.Ready, b.me.openWithMailCode(mail(email, CODE)))
        b.me.sync()
        assertEquals(81.25, b.profiles.latestWeight())

        b.me.signInPage(SignInWay.GitHub)
        assertNull(b.me.finishSignIn("cadans://login?error=access_denied&error_description=The+user+changed+their+mind", onlyExisting = false))
        a.deleteForGood()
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
        val a = newAccount()
        a.health.add(Metric.Weight, 81.25, now.today())
        a.me.sync()
        delay(1100)
        assertEquals(AccountStep.NewPassword, a.me.requestPasswordReset(email))
        val code = mail(email, "Choose a new password", number = 2)
        assertEquals(CloudProblem.WeakPassword, assertFailsWith<CloudException> { device().me.choosePassword(email, code, "short") }.problem)
        assertEquals(CloudProblem.WrongCode, assertFailsWith<CloudException> { device().me.choosePassword(email, "000000", "a-new-long-password") }.problem)
        // That code also came by e-mail, so it opens the data at once.
        val b = device()
        assertEquals(AccountStep.Ready, b.me.choosePassword(email, " $code ", "a-new-long-password"))
        b.me.sync()
        assertEquals(81.25, b.profiles.latestWeight())
        assertEquals(CloudProblem.WrongCredentials, assertFailsWith<CloudException> { device().me.signIn(email, password) }.problem)
        delay(1100)
        assertEquals(AccountStep.EnterMailCode(email, null), device().me.signIn(email, "a-new-long-password"))
    }

    @Test
    fun signingInBeforeConfirmingAsksForTheCodeInTheLanguageOfTheApp(): Unit = runBlocking {
        val a = core(now, TestPlatform(OkHttp.create(), CloudConfig(server!!, "local"), lang = "nl", platformName = "ios"))
        assertEquals(AccountStep.ConfirmEmail, a.me.signUp(email, password))
        mail(email, "Welkom bij Cadans")
        delay(1100) // The server sends at most one e-mail a second to the same person.
        assertEquals(AccountStep.ConfirmEmail, a.me.signIn(email, password))
        assertEquals(AccountStep.Ready, a.me.confirmEmail(email, mail(email, "Welkom bij Cadans", number = 2)))
        delay(1100)
        assertEquals(AccountStep.EnterMailCode(email, null), device().me.signIn(email, password))
        mail(email, "Je code voor Cadans", number = 3)
    }

    @Test
    fun aCodeByMailOpensTheDataOnANewPhone() = runBlocking {
        val a = newAccount()
        a.health.add(Metric.Weight, 81.25, now.today())
        a.me.sync()
        delay(1100)
        val b = device()
        assertEquals(AccountStep.EnterMailCode(email, null), b.me.signIn(email, password))
        assertEquals(SyncState.Locked, b.me.also { it.sync() }.syncState)
        assertNull(b.api.keptKey(), "A password alone does not get the key")
        assertEquals(CloudProblem.WrongCode, assertFailsWith<CloudException> { b.me.openWithMailCode("000000") }.problem)
        assertEquals(AccountStep.EnterMailCode(email, null), b.me.proceed(), "Opening the page again sends nothing")
        val first = mail(email, CODE, number = 2)
        delay(1100)
        assertEquals(AccountStep.EnterMailCode(email, null), b.me.sendCodeAgain())
        val second = mail(email, CODE, number = 3)
        if (first != second) assertEquals(CloudProblem.WrongCode, assertFailsWith<CloudException> { b.me.openWithMailCode(first) }.problem)
        assertEquals(AccountStep.Ready, b.me.openWithMailCode(" $second "))
        assertEquals(81.25, b.profiles.latestWeight(), "The data comes along at once")
        assertEquals(a.me.recoveryCode, b.me.recoveryCode, "The recovery code can be looked up on the new phone too")

        // It still works for who gets no e-mail.
        delay(1100)
        val c = device()
        c.me.signIn(email, password)
        assertFailsWith<Exception> { c.me.unlock("AAAA-BBBB") }
        assertEquals(AccountStep.Ready, c.me.unlock(checkNotNull(a.me.recoveryCode)))
        c.me.sync()
        assertEquals(81.25, c.profiles.latestWeight())
    }

    @Test
    fun whoHadARecoveryCodeChoosesOnce() = runBlocking {
        val a = newAccount()
        a.health.add(Metric.Weight, 81.25, now.today())
        a.me.sync()
        assertFalse(a.me.asksAboutMail(), "A new account is not asked")
        val code = a.asBefore()
        val b = device()
        assertEquals(AccountStep.EnterRecoveryCode, b.me.signIn(email, password))
        assertEquals(AccountStep.Ready, b.me.unlock(code))
        assertTrue(b.me.canMail && b.me.codeByMail == null && b.me.asksAboutMail())

        b.me.setCodeByMail(false)
        assertEquals(false, b.me.codeByMail)
        assertFalse(b.me.asksAboutMail())
        assertEquals(false, b.api.keepsKey())
        assertEquals(AccountStep.EnterRecoveryCode, device().me.signIn(email, password))

        b.me.setCodeByMail(true)
        assertEquals(true, b.api.keepsKey())
        assertFalse(a.me.asksAboutMail(), "The other phone sees that it was chosen")
        assertEquals(true, a.me.codeByMail)
        val c = secondDevice()
        c.me.sync()
        assertEquals(81.25, c.profiles.latestWeight())
        assertEquals(code, c.me.recoveryCode)

        // Turned off again, the server has nothing left.
        c.me.setCodeByMail(false)
        assertEquals(AccountStep.EnterRecoveryCode, device().me.signIn(email, password))
    }

    @Test
    fun anotherAccountDoesNotGetThisDevicesData() = runBlocking {
        val a = newAccount()
        a.health.add(Metric.Weight, 81.25, now.today())
        a.me.signOut(everywhere = false)
        a.me.signUp("other-$email", password)
        assertEquals(AccountStep.OtherAccountsData, a.me.confirmEmail("other-$email", mail("other-$email", "Welcome to Cadans")))
        assertEquals(AccountStep.Ready, a.me.replaceOtherAccountsData())
        assertNull(a.profiles.latestWeight())
        a.me.sync()
        assertTrue(a.api.pull(0, 100).isEmpty(), "Nothing of the first account may be uploaded")
    }

    @Test
    fun refusedVersionsAndStorageErrorsComeThrough() = runBlocking {
        val a = newAccount()
        val key = "ab".repeat(32)
        assertEquals(emptyList(), a.api.push(listOf(CloudItem(key, "000000000000020-0000-aaaaaaaa", "new"))))
        assertEquals(listOf(key), a.api.push(listOf(CloudItem(key, "000000000000010-0000-aaaaaaaa", "old"))))
        assertEquals("new", a.api.pull(0, 10).single { it.key == key }.body)
        val large = "x".repeat(262_000)
        val problem = assertFailsWith<CloudException> {
            repeat(3) { batch -> a.api.push((0 until 40).map { CloudItem("%064x".format(batch * 100 + it), "000000000000020-0000-aaaaaaaa", large) }) }
        }.problem
        assertEquals(CloudProblem.StorageFull, problem)
    }

    /** A reader that remembers the highest number it saw must never miss an item that was written at the same time. */
    @Test
    fun parallelUploadsNeverHideAnItemFromAReader() = runBlocking(Dispatchers.IO) {
        val a = newAccount()
        val own = a.api.pull(0, 1000).maxOf { it.seq }
        val seen = mutableSetOf<String>()
        var done = false
        val reader = launch {
            var cursor = own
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
        val a = newAccount()
        repeat(365) { d -> repeat(8) { a.nutrition.addWater(250, Days.shift(now.today(), -d)) } }
        val start = System.nanoTime()
        a.me.sync()
        val upload = (System.nanoTime() - start) / 1_000_000
        assertIs<SyncState.Done>(a.me.syncState)
        val again = System.nanoTime()
        val b = secondDevice()
        val download = (System.nanoTime() - again) / 1_000_000
        assertEquals(2000, b.nutrition.water(Days.shift(now.today(), -200)))
        println("2920 records: upload $upload ms, signing in and download $download ms")
        assertTrue(upload < 30_000 && download < 30_000)
    }

    private val AppCore.friends get() = checkNotNull(social)
    private val AppCore.seen get() = checkNotNull(friends.state.value)

    private suspend fun person(name: String, born: Int = 1992): AppCore {
        val core = device()
        core.profiles.save(lifter().copy(birthDate = Days.of(born, 3, 4)))
        val address = "$name-$email"
        core.me.signUp(address, password)
        core.me.confirmEmail(address, mail(address, "Welcome to Cadans"))
        core.friends.refresh()
        assertNull(core.seen.me)
        core.friends.join(name)
        return core
    }

    private suspend fun befriend(a: AppCore, b: AppCore) {
        b.friends.ask(a.friends.code().link)
        a.friends.refresh()
        a.friends.answer(a.seen.asking.single().id, true)
        b.friends.refresh()
    }

    @Test
    fun aRoutineGoesToAFriendAndIsTakenOver() = runBlocking {
        val anna = person("Anna")
        val bram = person("Bram")
        val made = anna.training.newRoutine("Push day").copy(exercises = listOf(anna.training.planned(anna.training.exercises().first())))
        assertEquals(CloudProblem.Server, assertFailsWith<CloudException> { anna.friends.send(made, setOf(checkNotNull(bram.seen.me).id)) }.problem)
        befriend(anna, bram)
        bram.friends.peek()
        anna.friends.send(made, setOf(anna.seen.accepted.single().id))
        bram.friends.peek()
        val offer = bram.friends.offers().single()
        assertEquals("Anna sent you a routine: Push day", bram.texts().text(offer))
        assertEquals(made.exercises.map { it.exerciseId }, bram.friends.take(offer).exercises.map { it.exerciseId })
        bram.friends.refresh()
        assertEquals(emptyList(), bram.seen.routines)
        assertEquals("Push day", bram.training.routines().single { it.exercises.size == 1 }.name)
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
        val board = checkNotNull(bram.friends.open(id))
        assertEquals(listOf("Bram" to 0, "Anna" to 1), board.standings.map { it.person.name to it.total })
        assertTrue(board.standings.last().byHand)
        bram.friends.takeBreak(id, today, Days.shift(today, 6), BreakReason.Holiday, "")
        assertEquals(PeriodState.Excused, bram.friends.challenge(id)?.mine?.periods?.first()?.state)

        // Something removed in the app disappears for the others too.
        anna.health.deleteActivity(anna.health.activities(today, today).single().id)
        anna.friends.refresh()
        bram.friends.refresh()
        assertEquals(emptyList(), bram.seen.moments)
        bram.friends.open(id)
        assertEquals(0, bram.friends.challenge(id)?.standings?.last()?.total)

        bram.friends.report(bram.seen.accepted.single().id, ReportReason.Harassment, "test", block = true)
        assertEquals("Anna", bram.seen.blocked.single().name)
        assertEquals(emptyList(), bram.seen.challenges)
        bram.friends.feedback(FeedbackKind.Idea, "A test message", "test", reply = false)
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

    @Test
    fun postsWithAPhotoCommentsAndAGroup() = runBlocking {
        val anna = person("Anna")
        val bram = person("Bram")
        val cleo = person("Cleo")
        befriend(anna, bram)
        befriend(anna, cleo)
        val picture = ByteArray(40_000) { (it % 251).toByte() }
        val card = PostCard(CardKind.Workout, "Push day", now.today(), 52, 18, 6240.0)
        anna.friends.publish("First post", null, null, Audience())
        val id = anna.friends.publish(" Look at this ", card, MediaFile(picture, false, 1200, 900), Audience())

        val posts = bram.friends.posts()
        assertEquals(listOf("Look at this", "First post"), posts.map { it.body })
        assertEquals("52 min · 18 sets · 6,240 kg · Today", bram.texts().text(checkNotNull(posts.first().card)))
        val media = checkNotNull(posts.first().media)
        assertTrue(picture.contentEquals(bram.friends.photo(media)))
        assertTrue(picture.contentEquals(URI(bram.friends.videoAddress(media)).toURL().readBytes()), "A signed address works without signing in")
        assertEquals(posts, bram.friends.keptPosts())
        assertEquals(listOf("First post"), bram.friends.posts(after = posts.first()).map { it.body })

        val liked = bram.friends.react(posts.first(), ReactionKind.Strong)
        assertEquals(mapOf(ReactionKind.Strong to 1), liked.reactions)
        val feed = bram.friends.feed()
        assertEquals(posts, feed.posts.value, "Kept from the last time")
        feed.load()
        assertEquals(liked, feed.posts.value.first())
        assertEquals(false, feed.hasOlder)
        val talk = checkNotNull(bram.friends.comment(id, "Great")).talk
        assertEquals(1, feed.posts.value.first().comments, "A comment shows in the list too")
        assertEquals(emptyList(), feed.posts.value.first().talk)
        assertEquals("Great", talk.single().body)
        assertEquals(liked.reactions, checkNotNull(anna.friends.post(id)).reactions)
        anna.friends.refresh()
        assertEquals(setOf(NoticeKind.FriendAsk, NoticeKind.Reaction, NoticeKind.Comment), anna.seen.news.map { it.kind }.toSet())
        assertEquals(4, anna.friends.freshNews().size)
        assertEquals(0, anna.friends.freshNews().size, "News is shown once")
        anna.friends.seenNews()
        assertEquals(emptyList(), anna.seen.news)

        val group = anna.friends.createGroup("Runners", setOf(bram.seen.me!!.id))
        anna.friends.publish("Only for the group", null, null, Audience(group = group))
        assertEquals(2, bram.friends.posts().size)
        bram.friends.refresh()
        bram.friends.answerGroup(bram.seen.groupInvitations.single().id, true)
        assertEquals(listOf("Only for the group"), bram.friends.posts(Audience(group = group)).map { it.body })
        assertEquals(3, bram.friends.posts().size)
        assertEquals(2, cleo.friends.posts().size)

        // A file goes with its post, and an account with everything that it sent.
        bram.friends.reportContent(id, null, ReportReason.Content, "test")
        anna.friends.delete(anna.friends.posts().first { it.id == id })
        assertNull(bram.friends.post(id))
        assertTrue(bram.friends.feed().posts.value.none { it.id == id })
        val again = MediaFile(picture, false, 1200, 900)
        val second = anna.friends.publish("", null, again, Audience())
        val file = checkNotNull(cleo.friends.post(second)?.media)
        assertTrue(cleo.friends.photo(file).isNotEmpty())
        anna.deleteForGood()
        assertEquals(emptyList(), bram.friends.posts())
        assertEquals(CloudProblem.Server, assertFailsWith<CloudException> { bram.friends.photo(file) }.problem)
    }

    @Test
    fun aChallengeWithProofThatOthersConfirm() = runBlocking {
        val anna = person("Anna")
        val bram = person("Bram")
        befriend(anna, bram)
        val today = now.today()
        val draft = ChallengePreset.PushUps.draft(today, "Push-ups").copy(people = setOf(bram.seen.me!!.id), proof = ProofRule.Photo, confirmations = 1, breaks = BreakRule.Ask)
        assertEquals("100 × Push-ups a day", anna.texts().title(draft))
        val id = anna.friends.create(draft)
        bram.friends.refresh()
        bram.friends.respond(id, true)
        assertEquals(CloudProblem.Server, assertFailsWith<CloudException> { anna.friends.enter(id, today, 2001) }.problem)
        anna.friends.enter(id, today, 100, camera = true, note = "Before breakfast")
        assertEquals(ScoreState.Proof, anna.friends.challenge(id)?.mineOn(today)?.state)
        anna.friends.enter(id, today, 100, camera = true, note = "Before breakfast", media = MediaFile(ByteArray(5_000) { 7 }, false, 100, 100))
        assertEquals(ScoreState.Waiting, anna.friends.challenge(id)?.mineOn(today)?.state)

        val waiting = checkNotNull(bram.friends.open(id)).toConfirm.single()
        assertEquals("Before breakfast", waiting.score.note)
        assertTrue(waiting.score.camera && !waiting.score.byHand)
        assertEquals(5_000, bram.friends.photo(checkNotNull(waiting.score.media)).size)
        bram.friends.confirm(id, checkNotNull(waiting.person.id), today, true)
        assertEquals(PeriodState.Reached, checkNotNull(bram.friends.challenge(id)).standings.last().periods.first().state)

        bram.friends.takeBreak(id, Days.shift(today, 1), Days.shift(today, 2), BreakReason.Illness, "The flu")
        val (person, request) = checkNotNull(anna.friends.open(id)).breaksToAnswer.single()
        assertEquals("Bram" to "The flu", person.name to request.note)
        anna.friends.answerBreak(id, request.id, true)
        assertEquals(listOf(PeriodState.Running, PeriodState.Excused, PeriodState.Excused, PeriodState.Coming), checkNotNull(bram.friends.open(id)).mine?.periods?.take(4)?.map { it.state })
    }

    /** Only possible in the database itself, just as on the real server. */
    private fun makeAdmin(core: AppCore) = database("insert into app.moderator values ('${core.api.session!!.user.id}')")

    private fun database(command: String) {
        val psql = ProcessBuilder("docker", "compose", "-f", "../backend/compose.yml", "exec", "-T", "-e", "PGPASSWORD=local-test-only", "db", "psql", "-h", "localhost", "-U", "postgres", "-d", "postgres", "-c", command)
            .redirectErrorStream(true).start()
        val said = psql.inputStream.bufferedReader().readText()
        assertEquals(0, psql.waitFor(), said)
    }

    @Test
    fun anAdminDeletesWhatWasReported() = runBlocking {
        val anna = person("Anna")
        val bram = person("Bram")
        befriend(anna, bram)
        bram.friends.feedback(FeedbackKind.Problem, "It does not open. $email", "test", reply = true)
        anna.friends.feedback(FeedbackKind.Idea, "A darker night. $email", "test", reply = false)
        val insult = "Something rude $email"
        val post = anna.friends.publish(insult, null, null, Audience())
        assertTrue(bram.friends.posts().any { it.id == post })
        bram.friends.reportContent(post, null, ReportReason.Harassment, "Not nice")

        val desk = checkNotNull(bram.admin)
        assertFalse(desk.allowed)
        assertFailsWith<CloudException> { desk.refresh() }
        assertFailsWith<CloudException> { desk.people("", 0) }
        makeAdmin(bram)
        bram.friends.refresh()
        assertTrue(desk.allowed && desk.ready)
        desk.refresh()
        val open = desk.state.value!!
        assertEquals(listOf("Bram-$email".lowercase(), null), open.feedback.filter { email in it.message }.map { it.email })
        assertTrue(open.numbers.people >= 2 && open.numbers.dataBytes > 0)
        val report = open.reports.first { it.quote?.contains(insult) == true }
        assertEquals("Anna", report.name)
        assertEquals(DecisionKind.Removal, report.choices.first())
        desk.decide(report.id, DecisionKind.Removal, bram.texts().reason(DecisionKind.Removal), 0)
        assertFalse(desk.state.value!!.reports.any { it.id == report.id })
        assertFalse(anna.friends.posts().any { it.id == post }, "The message is gone for everybody")
        anna.friends.refresh()
        val decision = anna.seen.decisions.single()
        assertEquals(DecisionKind.Removal, decision.kind)
        anna.friends.appeal(decision.id, "It was a joke between friends")
        desk.refresh()
        val appeal = desk.state.value!!.appeals.first { it.id == decision.id }
        desk.answer(appeal.id, overturn = false, "It stays as it is")
        assertFalse(desk.state.value!!.appeals.any { it.id == appeal.id })
        val idea = open.feedback.first { email in it.message }
        desk.close(idea.id)
        assertFalse(desk.state.value!!.feedback.any { it.id == idea.id })

        val member = checkNotNull(desk.find(" ANNA-$email "))
        val paused = desk.pause(member, "You did not keep to the rules", 3)
        assertTrue(paused.paused != null && desk.known(member.id) == paused)
        anna.friends.refresh()
        val suspension = anna.seen.decisions.first { it.kind == DecisionKind.Suspension }
        assertTrue(anna.seen.me!!.suspended && !anna.friends.isOver(suspension))
        assertNull(desk.resume(paused).paused)
        anna.friends.peek()
        assertTrue(!anna.seen.me!!.suspended && anna.friends.isOver(anna.seen.decisions.first { it.id == suspension.id }), "She hears at once that it ended")
        anna.friends.seen(suspension.id)
        assertFalse(anna.seen.decisions.any { it.id == suspension.id })
    }

    @Test
    fun anAdminLetsSomebodyInWhoLostTheCode() = runBlocking {
        val anna = person("Anna")
        val bram = person("Bram")
        befriend(anna, bram)
        anna.nutrition.addWater(250, now.today())
        checkNotNull(anna.sync).sync()
        makeAdmin(bram)
        val desk = checkNotNull(bram.admin)
        val address = "Anna-$email"
        val member = checkNotNull(desk.find(address))
        assertTrue(member.locked && member.confirmed && member.bytes > 0 && !member.helper && member.kept)
        assertNull(desk.find("nobody-$email"))
        assertFailsWith<CloudException> { desk.letIn(desk.find("Bram-$email")!!) }

        // No e-mail arrives. One time, a new phone gets in without a code, and nothing is lost.
        desk.letIn(member)
        val helped = device()
        assertEquals(AccountStep.Ready, helped.me.signIn(address, password))
        helped.me.sync()
        assertEquals(250, helped.nutrition.water(now.today()))
        assertIs<AccountStep.EnterMailCode>(device().me.signIn(address, password), "It works once")

        // Somebody who chose the recovery code and lost it starts again.
        helped.me.setCodeByMail(false)
        val phone = device()
        assertEquals(AccountStep.EnterRecoveryCode, phone.me.signIn(address, password))
        val alone = checkNotNull(desk.find(address))
        assertFalse(alone.kept)
        val free = desk.letIn(alone)
        assertFalse(free.locked)
        assertEquals(0, free.bytes)
        val again = device()
        assertEquals(AccountStep.Ready, again.me.signIn(address, password))
        assertTrue(checkNotNull(again.me.recoveryCode).length > 10)
        assertEquals(0, again.nutrition.water(now.today()), "What the old code locked is gone")
        again.friends.refresh()
        assertEquals(listOf("Bram"), again.seen.accepted.map { it.name }, "Friends stay")
        assertTrue(checkNotNull(desk.find(address)).locked)
    }

    @Test
    fun whoGetsNoMailWaitsBeforeAnAccountGoes() = runBlocking {
        newAccount().me.signOut(everywhere = false)
        // Somebody who knows the password, but does not get the e-mail.
        delay(1100)
        val a = device()
        a.me.signIn(email, password)
        assertEquals(CloudProblem.NeedsCode, assertFailsWith<CloudException> { a.me.deleteAccount(null) }.problem)
        assertNull(a.me.leavingAtMs)
        val from = a.me.deleteLater()
        assertEquals(3.0, (from - now.time) / 86_400_000.0, 0.01)
        assertEquals(from, a.me.deleteLater(), "Asking again does not start over")
        assertFalse(a.me.canLeaveNow)
        assertEquals(CloudProblem.NeedsCode, assertFailsWith<CloudException> { a.me.deleteAccount(null) }.problem)
        database("update app.leaving set asked_at = now() - interval '3 days 1 minute' where user_id = '${a.api.session!!.user.id}'")
        now.time = from + 1000
        assertTrue(a.me.canLeaveNow)
        a.me.deleteAccount(null)
        assertFalse(a.me.signedIn)
        assertNull(a.me.leavingAtMs)
    }

    @Test
    fun friendsHearThatSomebodyDidItAndSendAFewWords() = runBlocking {
        val anna = person("Anna")
        val bram = person("Bram")
        befriend(anna, bram)
        val today = now.today()
        val id = anna.friends.create(checkNotNull(anna.friends.read("elke dag 20 push-ups met Bram")).draft)
        bram.friends.refresh()
        bram.friends.respond(id, true)
        bram.friends.seenNews()
        bram.friends.freshNews()
        assertEquals(emptyList(), bram.friends.calls())

        // Anna is done, and Bram is not yet.
        anna.friends.enter(id, today, 20)
        bram.friends.peek()
        val done = bram.friends.calls().single()
        assertEquals(listOf("Anna already did “${bram.friends.nameOf(done)}” today. Your turn!"), bram.friends.freshNews())
        assertEquals(emptyList(), bram.friends.freshNews(), "Once is enough")

        anna.friends.open(id)
        val who = checkNotNull(anna.friends.idle(id).single().id)
        assertFalse(anna.friends.nudged(id, who))
        anna.friends.nudge(id, who, Nudge.Streak)
        assertTrue(anna.friends.nudged(id, who))
        anna.friends.nudge(id, who, Nudge.Go)
        bram.friends.peek()
        assertTrue(bram.friends.freshNews().single().startsWith("Anna: “Do not break your streak!”"), "The second one of a day is not sent")

        // Once it is done, nobody has to say anything any more.
        bram.friends.enter(id, today, 20)
        assertEquals(emptyList(), bram.friends.calls())
        anna.friends.open(id)
        assertEquals(emptyList(), anna.friends.idle(id))
    }

    /** A barcode that no other run used, with the right last digit. */
    private fun freshBarcode(): String {
        val digits = "49" + List(10) { kotlin.random.Random.nextInt(10) }.joinToString("")
        val sum = digits.withIndex().sumOf { (i, c) -> (c - '0') * if (i % 2 == 0) 1 else 3 }
        return digits + (10 - sum % 10) % 10
    }

    @Test
    fun anUnknownProductGoesToAnAdminAndThenToEverybody() = runBlocking {
        val anna = person("Anna")
        val bram = person("Bram")
        val values = Nutrients(mapOf(Nutrient.Energy to 250.0, Nutrient.Protein to 7.5))
        val code = freshBarcode()
        assertTrue(anna.products.canShare)
        assertNull(anna.products.scan(code).food)
        val soup = anna.nutrition.createFood("Soep van de bakker", "Bakker", code, values, 300.0)
        assertEquals(Shared.Asked, anna.products.share(soup))
        now.time += 120_000
        assertNull(bram.products.scan(code).food, "Nobody looked at it yet")

        makeAdmin(bram)
        bram.friends.refresh()
        val desk = checkNotNull(bram.admin)
        assertTrue(checkNotNull(desk.waiting()).products >= 1)
        assertTrue(checkNotNull(desk.alert()).products >= 1)
        assertNull(desk.alert(), "One notification")
        val asked = checkNotNull(desk.products()).single { it.code == code }
        assertEquals(soup.per100g, asked.nutrients)
        desk.approve(asked, "Soep", "Bakker", Nutrients(values.amounts + (Nutrient.Fat to 3.0)), 300.0)
        assertTrue(checkNotNull(desk.products()).none { it.code == code })

        // Also on a phone without an account, when it may look on the internet.
        val other = device()
        other.products.keepUp()
        assertNull(other.nutrition.byBarcode(code))
        other.products.online = true
        other.products.keepUp()
        assertEquals("Soep" to 3.0, checkNotNull(other.nutrition.byBarcode(code)).let { it.name to it.per100g[Nutrient.Fat] })
        assertEquals("Soep van de bakker", anna.nutrition.byBarcode(code)?.name, "Somebody's own numbers stay")

        // An admin adds something for everybody at once, and can take it away again.
        val own = freshBarcode()
        assertEquals(Shared.Added, bram.products.share(bram.nutrition.createFood("Taart", null, own, values, null)))
        now.advanceDays(1)
        other.products.keepUp()
        assertEquals("Taart", other.nutrition.byBarcode(own)?.name)
        desk.removeProduct(own)
        now.advanceDays(1)
        other.products.keepUp()
        assertNull(other.nutrition.byBarcode(own))
    }

    @Test
    fun aChallengeInSeconds() = runBlocking {
        val anna = person("Anna")
        val bram = person("Bram")
        befriend(anna, bram)
        val today = now.today()
        assertTrue(Measure.Seconds in anna.friends.measures, "backend/migrations/0006_code.sql was run")
        val read = checkNotNull(anna.friends.read("elke dag 1 minuut planken met Bram"))
        assertEquals(Measure.Seconds, read.draft.measure)
        val id = anna.friends.create(read.draft)
        anna.friends.enter(id, today, 45)
        assertEquals(15, anna.friends.challenge(id)?.left)
        anna.friends.enter(id, today, 70)
        assertEquals(Asks.Done, anna.friends.asks())
        bram.friends.refresh()
        bram.friends.respond(id, true)
        val board = checkNotNull(bram.friends.challenge(id))
        assertEquals(listOf(Measure.Seconds, 60), listOf(board.challenge.measure, board.left))
    }

    @Test
    fun aChallengeThatGoesUpEveryDay() = runBlocking {
        val anna = person("Anna")
        val bram = person("Bram")
        befriend(anna, bram)
        val today = now.today()
        assertTrue(anna.friends.canGrow, "backend/migrations/0004_growing.sql was run")
        val read = checkNotNull(anna.friends.read("een jaar lang elke dag 1 push-up meer met Bram"))
        assertEquals(setOf(bram.seen.me!!.id), read.draft.people)
        val id = anna.friends.create(read.draft.copy(starts = Days.shift(today, -19)))
        val board = checkNotNull(anna.friends.challenge(id))
        assertEquals(listOf(20, 20, 365), listOf(board.goal, board.finish, board.challenge.goal(364)))
        assertEquals(Asks.Something, anna.friends.asks())
        anna.friends.enter(id, today, checkNotNull(board.finish))
        assertEquals(Asks.Done, anna.friends.asks())
        bram.friends.refresh()
        assertEquals(Asks.Something, bram.friends.asks(), "An invitation waits for an answer")
        bram.friends.respond(id, true)
        assertEquals(20, bram.friends.challenge(id)?.left)
        // The same with a top, and the whole way within the limits.
        val short = anna.friends.create(anna.friends.tidy(checkNotNull(anna.friends.read("van 100 naar 480 squats in 60 dagen")).draft))
        assertEquals(480, checkNotNull(anna.friends.challenge(short)).challenge.goal(59))
    }

    @Test
    fun olderPostsFollowPageByPage() = runBlocking {
        val anna = person("Anna")
        val bram = person("Bram")
        befriend(anna, bram)
        repeat(23) { anna.friends.publish("Post $it", null, null, Audience()) }
        val feed = bram.friends.feed()
        feed.load()
        assertEquals(20, feed.posts.value.size)
        assertEquals(true, feed.hasOlder)
        feed.older()
        assertEquals((22 downTo 0).map { "Post $it" }, feed.posts.value.map { it.body })
        assertEquals(false, feed.hasOlder)
        anna.friends.publish("Newest", null, null, Audience())
        feed.load()
        assertEquals(24, feed.posts.value.size, "What was loaded further down stays")
        assertEquals("Newest", feed.posts.value.first().body)
        assertEquals(false, feed.hasOlder)
    }

    private companion object {
        const val CODE = "Your code for Cadans"
    }
}
