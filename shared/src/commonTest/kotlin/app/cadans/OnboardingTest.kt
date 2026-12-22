package app.cadans

import app.cadans.home.Home
import app.cadans.home.HomeCard
import app.cadans.home.HomeLayout
import app.cadans.home.HomeSituation
import app.cadans.model.ActivityType
import app.cadans.model.CoachPermission
import app.cadans.model.ConsentLog
import app.cadans.model.Goal
import app.cadans.model.GoalType
import app.cadans.model.Profile
import app.cadans.onboarding.Onboarding
import app.cadans.onboarding.OnboardingAnswers
import app.cadans.onboarding.OnboardingStep
import app.cadans.social.Asks
import app.cadans.store.Days
import app.cadans.sync.RecoveryCode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OnboardingTest {
    private val flow = Onboarding(Days.of(2026, 12, 22))
    private val adult = OnboardingAnswers(birthDate = Days.of(1995, 5, 1))

    @Test
    fun childrenUnderThirteenStopAtOnce() {
        val child = OnboardingAnswers(birthDate = Days.of(2013, 12, 23))
        assertEquals(OnboardingStep.TooYoung, flow.steps(child).last())
        assertFalse(flow.canContinue(OnboardingStep.TooYoung, child))
        assertEquals(OnboardingStep.Goals, flow.steps(child.copy(birthDate = Days.of(2013, 12, 22))).last())
    }

    @Test
    fun minorsAreNotOfferedFatLossOrAskedForBodyData() {
        val teen = OnboardingAnswers(birthDate = Days.of(2011, 1, 1), goals = listOf(GoalType.BuildMuscle))
        assertFalse(GoalType.LoseFat in flow.goalChoices(teen))
        assertFalse(OnboardingStep.Body in flow.steps(teen))
        assertTrue(GoalType.LoseFat in flow.goalChoices(adult))
    }

    @Test
    fun questionsFollowTheAnswers() {
        val sleeper = flow.steps(adult.copy(goals = listOf(GoalType.SleepBetter)))
        assertTrue(listOf(OnboardingStep.Experience, OnboardingStep.Schedule, OnboardingStep.Equipment, OnboardingStep.Body).none { it in sleeper })
        val lifter = flow.steps(adult.copy(goals = listOf(GoalType.BuildMuscle)))
        assertTrue(lifter.containsAll(listOf(OnboardingStep.Experience, OnboardingStep.Equipment, OnboardingStep.Body)))
        val runner = flow.steps(adult.copy(goals = listOf(GoalType.RunFurther), activities = setOf(ActivityType.Running)))
        assertTrue(OnboardingStep.Schedule in runner && OnboardingStep.Equipment !in runner)
    }

    @Test
    fun nextAndPreviousWalkTheSamePath() {
        val answers = adult.copy(goals = listOf(GoalType.BuildMuscle, GoalType.SleepBetter))
        val steps = flow.steps(answers)
        for ((a, b) in steps.zipWithNext()) {
            assertEquals(b, flow.next(a, answers))
            assertEquals(a, flow.previous(b, answers))
        }
        assertNull(flow.next(OnboardingStep.Ready, answers))
    }

    @Test
    fun permissionsStartOffAndKeepTheirHistory() {
        var log = ConsentLog()
        assertTrue(CoachPermission.entries.none(log::allows))
        log = log.record(CoachPermission.Sleep, true, 1).record(CoachPermission.Sleep, true, 2).record(CoachPermission.Sleep, false, 3)
        assertFalse(log.allows(CoachPermission.Sleep))
        assertEquals(listOf(1L, 3L), log.entries.map { it.atEpochMs })
    }

    @Test
    fun homeFollowsGoalsUntilTheUserDecides() {
        fun cards(goal: GoalType, layout: HomeLayout = HomeLayout(), s: HomeSituation = HomeSituation(checkedIn = true, hasSleepData = true)) =
            Home.cards(Profile(Days.of(1990, 1, 1), goals = listOf(Goal(goal))), layout, s)
        assertEquals(HomeCard.Training, cards(GoalType.BuildMuscle).first())
        assertEquals(HomeCard.Nutrition, cards(GoalType.LoseFat).first())
        assertEquals(HomeCard.Sleep, cards(GoalType.SleepBetter).first())
        assertEquals(HomeCard.Activity, cards(GoalType.RunFurther).first())
        val own = HomeLayout(listOf(HomeCard.Water, HomeCard.Weight), setOf(HomeCard.Nutrition))
        assertEquals(listOf(HomeCard.Water, HomeCard.Weight), cards(GoalType.BuildMuscle, own).take(2))
        assertFalse(HomeCard.Nutrition in cards(GoalType.BuildMuscle, own))
        assertEquals(HomeCard.Training, cards(GoalType.SleepBetter, own, HomeSituation(workoutActive = true)).first())
    }

    @Test
    fun aChallengeStandsOnTopUntilItIsDone() {
        fun cards(asks: Asks?, layout: HomeLayout = HomeLayout(), goal: GoalType = GoalType.SleepBetter, active: Boolean = false) =
            Home.cards(Profile(Days.of(1990, 1, 1), goals = listOf(Goal(goal))), layout, HomeSituation(checkedIn = true, hasSleepData = true, hasFriends = true, friendsAsk = asks, workoutActive = active))
        assertEquals(HomeCard.Friends, cards(Asks.Something).first())
        assertEquals(1, cards(Asks.Something, goal = GoalType.BuildMuscle).indexOf(HomeCard.Friends), "The training leads for who wants to get stronger")
        assertEquals(1, cards(Asks.Something, active = true).indexOf(HomeCard.Friends))
        val done = cards(Asks.Done)
        assertTrue(done.indexOf(HomeCard.Friends) >= done.size / 2, "$done")
        assertTrue(HomeCard.Friends in cards(null), "Without a challenge there is a way to start one")
        // Who chose an order keeps it. Only an open challenge comes up, and a hidden card stays away.
        val own = HomeLayout(listOf(HomeCard.Water, HomeCard.Friends, HomeCard.Weight))
        assertEquals(HomeCard.Friends, cards(Asks.Something, own).first())
        assertEquals(1, cards(Asks.Done, own).indexOf(HomeCard.Friends))
        assertFalse(HomeCard.Friends in cards(Asks.Something, HomeLayout(hidden = setOf(HomeCard.Friends))))
    }

    @Test
    fun recoveryCodesForgiveTypingButNotErrors() {
        val code = RecoveryCode.generate()
        assertEquals(29, code.length)
        assertEquals(code.replace("-", ""), RecoveryCode.normalize(" " + code.lowercase().replace('-', ' ')))
        assertEquals("0011".repeat(6), RecoveryCode.normalize("OoIl".repeat(6)))
        assertNull(RecoveryCode.normalize("ABCD"))
        assertNull(RecoveryCode.normalize("U".repeat(24)))
    }
}
