package app.cadans

import app.cadans.app.CoachStep
import app.cadans.app.MilestoneBook
import app.cadans.app.Reminder
import app.cadans.app.WeekPart
import app.cadans.coach.Amount
import app.cadans.coach.Fact
import app.cadans.coach.Insight
import app.cadans.coach.InsightKind
import app.cadans.coach.Topic
import app.cadans.health.Confidence
import app.cadans.health.LinkStrength
import app.cadans.health.PatternKind
import app.cadans.health.Phase
import app.cadans.health.RecoveryBand
import app.cadans.health.RecoveryFactor
import app.cadans.health.Vital
import app.cadans.health.VitalState
import app.cadans.home.HomeCard
import app.cadans.model.ActivityLevel
import app.cadans.model.ActivityType
import app.cadans.model.CoachPermission
import app.cadans.model.DataSource
import app.cadans.model.EnergyAim
import app.cadans.model.EnergySex
import app.cadans.model.Equipment
import app.cadans.model.Experience
import app.cadans.model.FoodSource
import app.cadans.model.GoalType
import app.cadans.model.Meal
import app.cadans.model.Metric
import app.cadans.model.MilestoneKind
import app.cadans.model.MovementPattern
import app.cadans.model.Muscle
import app.cadans.model.Nutrient
import app.cadans.model.Repeat
import app.cadans.model.SetKind
import app.cadans.nutrition.TargetNote
import app.cadans.nutrition.Targets
import app.cadans.social.BreakReason
import app.cadans.social.BreakRule
import app.cadans.social.BreakState
import app.cadans.social.Challenge
import app.cadans.social.ChallengeMode
import app.cadans.social.DecisionKind
import app.cadans.social.FeedbackKind
import app.cadans.social.Measure
import app.cadans.social.Move
import app.cadans.social.Notice
import app.cadans.social.NoticeKind
import app.cadans.social.Nudge
import app.cadans.social.Period
import app.cadans.social.PeriodState
import app.cadans.social.ProofRule
import app.cadans.social.ReactionKind
import app.cadans.social.ReportReason
import app.cadans.social.ScoreState
import app.cadans.social.ServerProblem
import app.cadans.store.Days
import app.cadans.store.Now
import app.cadans.sync.CloudProblem
import app.cadans.text.T
import app.cadans.text.Texts
import app.cadans.training.PlannedState
import app.cadans.training.ProgressStep
import app.cadans.training.RecordKind
import app.cadans.training.Split
import app.cadans.training.VolumeVerdict
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TextsTest {
    private val clock = object : Now {
        override fun ms() = 1_797_940_000_000 // Tuesday 22 December 2026
        override fun zone() = TimeZone.UTC
    }
    private val all = Texts.SUPPORTED.map { Texts(it, clock) }
    private fun lang(code: String) = Texts(code, clock)

    @Test
    fun everyChoiceHasANameInEveryLanguage() {
        for (t in all) {
            val names = GoalType.entries.map(t::of) + Experience.entries.map(t::of) + EnergySex.entries.map(t::of) + ActivityLevel.entries.map(t::of) +
                Equipment.entries.map(t::of) + ActivityType.entries.map(t::of) + Muscle.entries.map(t::of) + HomeCard.entries.map(t::of) + SetKind.entries.map(t::of) +
                RecordKind.entries.map(t::of) + VolumeVerdict.entries.map(t::of) + ProgressStep.entries.map(t::of) + Meal.entries.map(t::of) + FoodSource.entries.map(t::of) +
                Nutrient.entries.map(t::of) + EnergyAim.entries.map(t::of) + TargetNote.entries.map(t::of) + Targets.ManualProblem.entries.map(t::of) + Metric.entries.map(t::of) +
                RecoveryBand.entries.map(t::of) + Confidence.entries.map(t::of) + RecoveryFactor.entries.map(t::of) + Phase.entries.map(t::of) + Vital.entries.map(t::of) + VitalState.entries.map(t::of) + LinkStrength.entries.map(t::of) + PatternKind.entries.map(t::of) + PatternKind.entries.map(t::measured) + WeekPart.entries.map(t::of) + DataSource.entries.map(t::of) +
                CoachPermission.entries.map(t::of) + CoachPermission.entries.map(t::about) + CloudProblem.entries.map(t::of) +
                ReportReason.entries.map(t::of) + FeedbackKind.entries.map(t::of) + ChallengeMode.entries.map(t::of) + DecisionKind.entries.map(t::of) + Measure.entries.map(t::of) + Measure.entries.map(t::rule) + PeriodState.entries.map(t::of) +
                Period.entries.map(t::of) + BreakRule.entries.map(t::of) + ProofRule.entries.map(t::of) + BreakReason.entries.map(t::of) + BreakState.entries.map(t::of) + ScoreState.entries.map(t::of) + ReactionKind.entries.map(t::of) +
                Topic.entries.map(t::of) + CoachStep.entries.map(t::of) + Repeat.entries.map(t::of) + PlannedState.entries.map(t::of) + MilestoneKind.entries.map(t::of) + MilestoneBook.Problem.entries.map(t::of) + Reminder.entries.map(t::of) + (Reminder.entries - Reminder.Challenge).map(t::message) + Nudge.entries.map(t::of) + ServerProblem.entries.map(t::of) +
                Split.entries.flatMap { s -> (0..5).map { t.planDay(s, it) } } + MovementPattern.entries.flatMap(t::cues)
            assertTrue(names.all { it.isNotBlank() && '{' !in it })
        }
    }

    @Test
    fun aSentenceEndsWithOneFullStop() {
        val t = lang("de")
        assertEquals("Du hast 7 Std. 18 Min. geschlafen, knapp unter deinem Ziel von 8 Std.", t.with(T.NightSay_Almost, t.duration(438), t.duration(480)))
    }

    @Test
    fun aChallengeSaysWhatItIs() {
        fun challenge(measure: Measure, target: Int?, period: Period, mode: ChallengeMode = ChallengeMode.Each, what: String? = null) =
            Challenge("c", kind = measure, what = what, mode = mode, target = target, starts = clock.today(), period = period, periods = 2, joined = true)
        val t = lang("en")
        assertEquals("100 × Push-ups a day", t.title(challenge(Measure.Reps, 100, Period.Day, what = "Push-ups")))
        assertEquals("Cold shower, every day", t.title(challenge(Measure.Done, 1, Period.Day, what = "Cold shower")))
        assertEquals("Cold shower, 5 days a week", t.title(challenge(Measure.Done, 5, Period.Week, what = "Cold shower")))
        assertEquals("1 workout a day", t.title(challenge(Measure.Workouts, 1, Period.Day)))
        assertEquals("Who does the most: steps", t.title(challenge(Measure.Steps, null, Period.Week, ChallengeMode.Most)))
        assertEquals("50.000 stappen per week", lang("nl").title(challenge(Measure.Steps, 50_000, Period.Week)))
        assertEquals("Plank 60\u00A0s a day", t.title(challenge(Measure.Seconds, 60, Period.Day, what = "Plank")))
        assertEquals(listOf("Plank", "Plank, seconds", "Squats"), listOf(t.of(Move.Plank, Measure.Seconds), t.of(Move.Plank, Measure.Reps), t.of(Move.Squats, Measure.Reps)))
        assertEquals("Planken 5:00 per week", lang("nl").title(challenge(Measure.Seconds, 300, Period.Week, what = "Planken")))
        assertEquals("Ours", t.title(challenge(Measure.Steps, 5, Period.Week).copy(title = "Ours")))
        for (lang in all) for (kind in NoticeKind.entries) assertTrue("Anna" in lang.text(Notice(1, kind, "Anna", at = "2026-12-22T08:00:00Z")))
    }

    @Test
    fun insightsReadAsSentences() {
        for (t in all) for (kind in InsightKind.entries) {
            val insight = Insight(kind, listOf(Fact("weeks_flat", Amount.Count, 4.0, "Quads")))
            assertFalse('{' in t.title(insight) + t.body(insight))
        }
        assertEquals("Quadriceps: weinig getraind", lang("nl").title(Insight(InsightKind.MuscleBehind, listOf(Fact("sets_per_week", Amount.Count, 3.0, "Quads")))))
    }

    @Test
    fun numbersFollowTheLanguage() {
        assertEquals("1,234.5", lang("en").number(1234.5, 2))
        assertEquals("1.234,5", lang("nl").number(1234.5, 2))
        assertEquals("1\u202F234,5", lang("fr").number(1234.5, 2))
        assertEquals("−0,75", lang("de").number(-0.75, 2))
        assertEquals("0", lang("nl").number(-0.2))
        assertEquals("1.000.000", lang("nl").number(999_999.7))
        assertEquals("0,05", lang("nl").number(0.05, 2))
    }

    @Test
    fun typedNumbersAcceptBothSeparators() {
        assertEquals(72.5, lang("nl").parse(" 72,5 "))
        assertEquals(72.5, lang("nl").parse("72.5"))
        for (bad in listOf("", "abc", "-3", "NaN", "1e999", "1,2,3")) assertNull(lang("en").parse(bad), bad)
    }

    @Test
    fun datesAreRelativeWhenClose() {
        val t = lang("nl")
        assertEquals("Vandaag", t.relative(Days.of(2026, 12, 22)))
        assertEquals("Gisteren", t.relative(Days.of(2026, 12, 21)))
        assertEquals("vrijdag", t.relative(Days.of(2026, 12, 18)))
        assertEquals("do 10 dec", t.relative(Days.of(2026, 12, 10)))
        assertEquals("wo 10 dec 2025", t.relative(Days.of(2025, 12, 10)))
        assertEquals("za 2 jan", t.relative(Days.of(2027, 1, 2)))
        assertEquals("wo 3 mrt 2027", t.relative(Days.of(2027, 3, 3)))
        assertEquals("Do, 10. Dez.", lang("de").relative(Days.of(2026, 12, 10)))
        val (sunday, yesterday) = Days.of(2026, 12, 20) to Days.of(2026, 12, 21)
        assertEquals(listOf("Sunday", "zondag", "dimanche", "Sonntag"), listOf("en", "nl", "fr", "de").map { lang(it).inLine(sunday) })
        assertEquals(listOf("yesterday", "gisteren", "hier", "gestern"), listOf("en", "nl", "fr", "de").map { lang(it).inLine(yesterday) })
        assertEquals("heute", lang("de").soon(Days.of(2026, 12, 22)))
    }

    @Test
    fun listsOfDaysAndMonthsAreComplete() {
        for (t in all) {
            assertEquals(listOf(7, 7, 7, 12, 12), listOf(T.WeekdaysShort, T.WeekdaysLetter, T.WeekdaysLong, T.MonthsShort, T.MonthsLong).map { t[it].split(',').size })
        }
    }

    @Test
    fun timesAndPaces() {
        assertEquals("1 u 5 min", lang("nl").duration(65))
        assertEquals("2 h", lang("en").duration(120))
        assertEquals("1:02:09", lang("en").clock(3729))
        assertEquals("5:30 /km", lang("en").pace(ActivityType.Running, 10_000.0, 55))
        assertEquals("30 km/u", lang("nl").pace(ActivityType.Cycling, 30_000.0, 60))
        assertNull(lang("nl").pace(ActivityType.Running, 0.0, 60))
    }

    @Test
    fun platesAreGrouped() {
        assertEquals("Per kant: 2×25 + 1,25", lang("nl").plates(listOf(25.0, 25.0, 1.25), 0.0))
        assertTrue("0,5 kg" in lang("nl").plates(listOf(20.0), 0.5))
    }

    @Test
    fun unknownLanguagesFallBackToEnglish() = assertEquals("Save", Texts("xx", clock)[T.Save])
}
