package app.cadans.android

import android.provider.Settings
import androidx.compose.ui.semantics.text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import app.cadans.android.ui.Route
import app.cadans.home.HomeCard
import app.cadans.social.Challenge
import app.cadans.text.T
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What somebody with friends sees without a connection. The requests themselves are tested against a real server. */
class SocialFlowTest : AppTest() {
    @Test
    fun friendsAndChallengesStayReadableWithoutAConnection() {
        val app = Harness(social = true).apply { fill() }
        val t = app.core.texts()
        app.show(Route.Friends)
        see(t[T.SocialOffline])
        ui.onNodeWithText("Dries").assertIsDisplayed()
        shoot("friends")
        scrollTo(t[T.SocialSettings])
        shoot("friends-2")
        scrollTo("Bram")
        tap("Bram")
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
    fun aChallengeShowsWhoReachedWhat() {
        val app = Harness(theme = "dark", social = true).apply { fill() }
        val t = app.core.texts()
        app.show(Route.Challenge("c1"))
        see("3 workouts a week")
        see(t.with(T.ChallengeStreak, 2))
        see(t[T.SomebodyElse])
        shoot("challenge")
        assertTrue(HomeCard.Friends in app.core.homeCards(workoutActive = false, coachHasNews = false))
    }

    @Test
    fun aNewChallengeNeedsSomebodyAndSuggestsAGoal() {
        val app = Harness(social = true).apply { fill() }
        val t = app.core.texts()
        app.show(Route.NewChallenge)
        scrollTo(t[T.ChallengeSend])
        ui.onNodeWithText(t[T.ChallengeSend]).assertIsNotEnabled()
        scrollTo("Bram")
        tap("Bram")
        tap(t[T.Mode_Together])
        see("24")
        shoot("challenge-new")
        scrollTo(t[T.ChallengeSend])
        tap(t[T.ChallengeSend])
        see(t[T.SocialOffline])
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

    private fun see(text: String) {
        ui.waitUntil(5000) { ui.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun scrollTo(text: String) {
        ui.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText(text))
    }
}
