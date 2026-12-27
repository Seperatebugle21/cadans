package app.cadans.android

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import app.cadans.android.ui.Route
import app.cadans.app.postCards
import app.cadans.home.HomeCard
import app.cadans.text.T
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What somebody with friends sees without a connection. The requests themselves are tested against a real server. */
class SocialFlowTest : AppTest() {
    @Test
    fun friendsAndPostsStayReadableWithoutAConnection() {
        val app = Harness(social = true).apply { fill() }
        val t = app.core.texts()
        app.show(Route.Friends)
        see(t[T.SocialOffline])
        ui.onNodeWithText("Dries").assertIsDisplayed()
        shoot("friends")
        scrollTo("Finally over the 100. Thanks for the push, Bram!")
        shoot("friends-posts")
        val challenges = hasText(t[T.Challenges]) and hasClickAction()
        reach(challenges)
        ui.onNode(challenges).performClick()
        scrollTo("100 × Push-ups a day")
        shoot("friends-challenges")
        val people = hasText(t[T.Friends]) and hasClickAction()
        reach(people)
        ui.onNode(people).performClick()
        scrollTo(t[T.Groups])
        shoot("friends-people")
        scrollTo("Bram")
        ui.onAllNodesWithText("Bram").onFirst().performClick()
        tap(t[T.ReportPerson])
        scrollTo(t[T.Send])
        ui.onNodeWithText(t[T.Send]).assertIsNotEnabled()
        scrollTo(t[T.ReportReason_Harassment])
        tap(t[T.ReportReason_Harassment])
        shoot("friend-report")
        scrollTo(t[T.Send])
        tap(t[T.Send])
        see(t[T.SocialOffline])
    }

    @Test
    fun aPostKeepsItsCardAndAsksBeforeItGoes() {
        val app = Harness(social = true).apply { fill() }
        val t = app.core.texts()
        app.show(Route.Post("p1"))
        see("Squat")
        see("102.5 kg × 5 · Yesterday")
        see(t[T.SocialOffline]) // this line moves everything below it, so a tap has to wait for it
        shoot("post")
        ui.onAllNodesWithContentDescription(t[T.More]).onFirst().performClick()
        tap(t[T.PostDelete])
        see(t[T.PostDeleteBody])
        tap(t[T.Cancel])
    }

    @Test
    fun aNewPostCanShowAWorkout() {
        val app = Harness(theme = "dark", social = true).apply { fill() }
        val t = app.core.texts()
        app.show(Route.NewPost())
        ui.onNodeWithText(t[T.PostSend]).assertIsNotEnabled()
        tap(t[T.PostWorkout])
        val card = app.core.postCards().first()
        see(card.title)
        shoot("post-cards")
        ui.onAllNodesWithText(card.title).onFirst().performClick()
        see(t[T.PostShows])
        shoot("post-new")
        ui.onNodeWithText(t[T.PostSend]).assertIsEnabled()
        tap(t[T.PostSend])
        see(t[T.SocialOffline])
    }

    @Test
    fun theNewsLeadsToWhatItIsAbout() {
        val app = Harness(social = true).apply { fill() }
        val t = app.core.texts()
        app.show(Route.News)
        shoot("news")
        tap(t.with(T.Notice_Proof, "Hanne"))
        see("100 × Push-ups a day")
    }

    @Test
    fun aGroupHasItsOwnPeople() {
        val app = Harness(social = true).apply { fill() }
        val t = app.core.texts()
        app.show(Route.Group("g1"))
        see(t.with(T.GroupPeople, 4))
        shoot("group")
        // Without a connection the posts that the general list showed are there.
        reach(hasText("Cold but worth it. Who joins on Sunday?"))
        ui.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToIndex(0)
        tap(t.with(T.GroupPeople, 4))
        see(t[T.GroupOrganizer])
        shoot("group-people")
        tap("Hanne")
        see(t[T.GroupMakeOrganizer])
        tap(t[T.GroupRemove])
        see(t.with(T.GroupRemoveBody, "Hanne"))
    }

    @Test
    fun aChallengeShowsWhoReachedWhat() {
        val app = Harness(theme = "dark", social = true).apply { fill() }
        val t = app.core.texts()
        app.show(Route.Challenge("c1"))
        see("3 workouts a week")
        see(t.with(T.ChallengeStreak, 2))
        shoot("challenge")
        assertTrue(HomeCard.Friends in app.core.homeCards(workoutActive = false, coachHasNews = false))
    }

    @Test
    fun repetitionsAreEnteredAndConfirmed() {
        val app = Harness(social = true).apply { fill() }
        val t = app.core.texts()
        app.show(Route.Challenge("c4"))
        see(t[T.EntryToday])
        ui.onNodeWithText(t[T.Save]).assertIsNotEnabled()
        tap("+25")
        // Nothing can be saved while the page still asks for the latest state.
        ui.waitUntil(5000) { ui.onAllNodes(hasText(t[T.Save]) and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        shoot("challenge-enter")
        scrollTo(t[T.ConfirmYes])
        shoot("challenge-confirm")
        scrollTo(t.with(T.BreakAnswer, "Hanne"))
        see("A weekend in the Ardennes")
        scrollTo(t[T.BreakAskFor])
        shoot("challenge-people")
        tap(t[T.BreakAskFor])
        see(t[T.BreakBody])
        shoot("challenge-break")
    }

    @Test
    fun teamsAreComparedByTheirAverage() {
        val app = Harness(social = true).apply { fill() }
        val t = app.core.texts()
        app.show(Route.Challenge("c5"))
        see(t.with(T.ChallengeRank, 3))
        see("1. Home")
        shoot("challenge-teams")
    }

    @Test
    fun aNewChallengeStartsFromAnExampleAndSuggestsAGoal() {
        val app = Harness(social = true).apply { fill() }
        val t = app.core.texts()
        app.show(Route.NewChallenge())
        see("100 × Push-ups a day")
        shoot("challenge-ready")
        scrollTo("3 workouts a week")
        tap("3 workouts a week")
        scrollTo("Bram")
        tap("Bram")
        scrollTo(t[T.Mode_Together])
        tap(t[T.Mode_Together])
        shoot("challenge-new")
        scrollTo(t[T.More])
        tap(t[T.More])
        scrollTo(t[T.ChallengeProof])
        shoot("challenge-rules")
        scrollTo(t[T.ChallengeSend])
        tap(t[T.ChallengeSend])
        see(t[T.SocialOffline])
    }

    @Test
    fun aChallengeThatIsOpenStandsOnTopOfToday() {
        val app = Harness(social = true).apply { fill() }
        val t = app.core.texts()
        assertEquals(HomeCard.Friends, app.core.homeCards(workoutActive = false, coachHasNews = false)[1])
        app.show(Route.Today)
        scrollTo("Push-ups: 1 more every day")
        see(t[T.ChallengeLeft_Day])
        shoot("today-friends")
        tap(t.with(T.EntryAll, 9))
        see(t[T.SocialOffline])
    }

    @Test
    fun aSentenceBecomesAChallenge() {
        val app = Harness("nl", social = true).apply { fill() }
        val t = app.core.texts()
        app.show(Route.NewChallenge())
        ui.onNodeWithText(t[T.SayMake]).assertIsNotEnabled()
        shoot("challenge-say")
        ui.onNode(hasSetTextAction()).performTextInput("iets leuks doen")
        tap(t[T.SayMake])
        see(t[T.SayUnclear])
        ui.onNode(hasSetTextAction()).performTextReplacement("een jaar lang elke dag 1 push-up meer met Bram")
        tap(t[T.SayMake])
        see(t[T.SayCheck])
        ui.onAllNodesWithText("Push-ups: elke dag 1 meer").onFirst().assertIsDisplayed()
        scrollTo("Dag 365")
        shoot("challenge-grows")
        see("365")
        scrollTo(t[T.ChallengeSend])
        ui.onNodeWithText(t[T.ChallengeSend]).assertIsEnabled()
    }

    @Test
    fun aPlankCountsInSeconds() {
        val app = Harness("nl", social = true).apply { fill() }
        val t = app.core.texts()
        app.show(Route.Challenge("c8"))
        see("Plank 60\u00A0s per dag")
        // There is no server here. Saying so moves everything below it, and a tap at that moment goes next to the button.
        see(t[T.SocialOffline])
        reach(hasText("+30 s"))
        shoot("challenge-seconds")
        ui.onNodeWithText("+30 s").performClick()
        ui.onNode(hasSetTextAction()).assertTextContains("95")
        ui.onNodeWithContentDescription(t[T.CountWithCamera]).assertDoesNotExist()
        ui.onNodeWithContentDescription(t[T.HoldTimer]).performClick()
        see(t[T.HoldStop])
    }

    @Test
    fun secondsCanBeChosenAndSaid() {
        val app = Harness("nl", social = true).apply { fill() }
        val t = app.core.texts()
        app.show(Route.NewChallenge())
        ui.onNode(hasSetTextAction()).performTextInput("30 dagen planken, begin met 30 seconden en elke dag 5 seconden meer")
        tap(t[T.SayMake])
        see(t[T.SayCheck])
        shoot("challenge-seconds-new")
        scrollTo("Planken: elke dag 5\u00A0s meer")
        scrollTo("Dag 30")
        see("2:55")
    }

    @Test
    fun withoutACloudProjectNothingSocialIsOffered() {
        val app = Harness().apply { fill() }
        val t = app.core.texts()
        assertEquals(null, app.core.social)
        app.show(Route.Settings)
        ui.onNodeWithText(t[T.Friends]).assertDoesNotExist()
        tap(t[T.FeedbackTitle])
        ui.onNodeWithText(t[T.FeedbackPublic]).assertIsDisplayed()
    }
}
