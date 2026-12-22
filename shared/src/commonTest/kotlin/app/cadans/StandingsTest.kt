package app.cadans

import app.cadans.social.BreakState
import app.cadans.social.Challenge
import app.cadans.social.ChallengeBoard
import app.cadans.social.ChallengeBreak
import app.cadans.social.ChallengeDraft
import app.cadans.social.ChallengeMode
import app.cadans.social.ChallengePerson
import app.cadans.social.ChallengePhase
import app.cadans.social.ChallengePreset
import app.cadans.social.Measure
import app.cadans.social.Period
import app.cadans.social.PeriodState
import app.cadans.social.ProofRule
import app.cadans.social.Score
import app.cadans.social.ScoreState
import app.cadans.store.Days
import app.cadans.store.Now
import app.cadans.text.T
import app.cadans.text.Texts
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StandingsTest {
    private val start = LocalDate(2026, 11, 30) // A Monday.

    private fun day(n: Int) = Days.shift(start, n)

    private fun scores(vararg days: Pair<Int, Int>, byHand: Boolean = false, state: ScoreState = ScoreState.Counts) = days.map { (d, v) -> Score(day(d), v, byHand, state = state) }

    private fun challenge(mode: ChallengeMode, target: Int?, total: Int = 0, vararg people: ChallengePerson) =
        Challenge("c", measure = Measure.Workouts, mode = mode, target = target, starts = start, periods = 4, joined = true, total = total, people = people.toList())

    private fun person(id: String?, scores: List<Score>, breaks: List<ChallengeBreak> = emptyList(), joined: Boolean = true, team: Int? = null) =
        ChallengePerson(id, id?.uppercase(), joined, team, breaks = breaks, scores = scores)

    private fun pause(from: Int, to: Int, state: BreakState = BreakState.Yes) = ChallengeBreak(1, day(from), day(to), state)

    @Test
    fun weeksCountFromTheFirstDayAndABreakKeepsTheRow() {
        val me = person("b", scores(0 to 1, 1 to 1, 6 to 1, 7 to 1, 14 to 2, 16 to 1), listOf(pause(9, 12)))
        val board = ChallengeBoard(challenge(ChallengeMode.Each, 3, 0, person("a", scores(0 to 3), listOf(pause(7, 9), pause(7, 13, BreakState.Asked))), me), day(16), "b")
        assertEquals(ChallengePhase.Running, board.phase)
        assertEquals(2, board.period)
        assertEquals(12, board.daysLeft)
        assertEquals("B", board.standings.first().person.name)
        val mine = checkNotNull(board.mine)
        assertEquals(listOf(PeriodState.Reached, PeriodState.Excused, PeriodState.Reached, PeriodState.Coming), mine.periods.map { it.state })
        assertEquals(2, mine.streak)
        assertEquals(1.0, board.progress)
        val other = board.standings[1]
        assertEquals(listOf(PeriodState.Reached, PeriodState.Missed, PeriodState.Running, PeriodState.Coming), other.periods.map { it.state }, "Three days of a week are not enough")
        assertEquals(0, other.streak)
        assertEquals(1, board.breaksToAnswer.size)
    }

    @Test
    fun theProgressFitsTheKindOfChallenge() {
        val clock = object : Now {
            override fun ms() = day(15).atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds()
            override fun zone() = TimeZone.UTC
        }
        val t = Texts("en", clock)
        fun text(challenge: Challenge) = t.progress(ChallengeBoard(challenge, day(15), "a"))
        val mine = person("a", scores(0 to 3, 14 to 1))
        assertEquals("1 of 3 workouts", text(challenge(ChallengeMode.Each, 3, 4, mine)))
        assertEquals("24 of 20 workouts", text(challenge(ChallengeMode.Together, 20, 24, mine)), "The group may pass its goal")
        assertEquals(t.with(T.ChallengeStreak, 3), text(challenge(ChallengeMode.Each, 1, 3, person("a", scores(12 to 1, 13 to 1, 14 to 1))).copy(period = Period.Day, periods = 28)))
        val most = challenge(ChallengeMode.Most, null, 4, mine)
        assertEquals(t.period(ChallengeBoard(most, day(15), "a")), text(most))
    }

    @Test
    fun aRunningWeekDoesNotBreakTheRow() {
        val board = ChallengeBoard(challenge(ChallengeMode.Each, 3, 0, person("a", scores(0 to 3, 8 to 3, 14 to 1))), day(15), "a")
        assertEquals(2, board.mine?.streak)
        assertEquals(1.0 / 3, checkNotNull(board.progress), 1e-9)
    }

    @Test
    fun aHundredPushUpsADayWithRestAndALimit() {
        val done = scores(0 to 100, 1 to 120, 2 to 60, 4 to 100, 5 to 100, 7 to 40)
        val challenge = Challenge(
            "c", measure = Measure.Reps, what = "Push-ups", mode = ChallengeMode.Each, target = 100, starts = start, period = Period.Day, periods = 90,
            restDays = listOf(7), misses = 1, joined = true, people = listOf(person("a", done)),
        )
        val board = ChallengeBoard(challenge, day(7), "a")
        val mine = checkNotNull(board.mine)
        assertEquals("RRMMRR-r", mine.periods.take(8).joinToString("") { mapOf(PeriodState.Reached to "R", PeriodState.Missed to "M", PeriodState.Rest to "-", PeriodState.Running to "r").getValue(it.state) })
        assertEquals(2, mine.streak, "Sunday is a day of rest")
        assertTrue(mine.out, "Two days were missed and one is allowed")
        assertEquals(0.4, board.progress)
        assertEquals(40, board.mineOn(day(7))?.value)
        assertTrue(board.open(day(7)) && !board.open(day(8)))
        assertEquals(LocalDate(2027, 2, 27), board.ends)
    }

    @Test
    fun aRankingSharesPlacesAndShowsWhatWasTypedIn() {
        val board = ChallengeBoard(
            challenge(ChallengeMode.Most, null, 0, person("a", scores(0 to 2)), person("b", scores(1 to 5, byHand = true)), person("c", scores(3 to 2)), person("d", emptyList(), joined = false)),
            day(4), "a",
        )
        assertEquals(listOf("B" to 1, "A" to 2, "C" to 2), board.standings.map { it.person.name to it.rank })
        assertEquals(listOf(true, false, false), board.standings.map { it.byHand })
        assertNull(board.progress)
    }

    @Test
    fun teamsAreComparedByTheirAverage() {
        val people = arrayOf(person("a", scores(0 to 2), team = 0), person("b", scores(0 to 3), team = 0), person("c", scores(0 to 4), team = 1))
        val board = ChallengeBoard(challenge(ChallengeMode.Most, null, 0, *people).copy(teams = listOf("Reds", "Blues", "Nobody")), day(1), "a")
        assertEquals(listOf("Blues" to 4.0, "Reds" to 2.5, "Nobody" to 0.0), board.teams.map { it.name to it.average })
        assertEquals(listOf(1, 2, 3), board.teams.map { it.rank })
    }

    @Test
    fun onlyWhatIsConfirmedCounts() {
        val people = arrayOf(person("a", scores(0 to 2)), person("b", scores(0 to 1) + scores(1 to 1, state = ScoreState.Waiting) + scores(2 to 1, state = ScoreState.Refused)))
        val board = ChallengeBoard(challenge(ChallengeMode.Each, 3, 0, *people), day(2), "a")
        assertEquals(1, board.standings[1].total)
        assertEquals(listOf(day(1)), board.toConfirm.map { it.score.day })
        assertEquals(emptyList(), ChallengeBoard(challenge(ChallengeMode.Each, 3, 0, *people), day(2), "b").toConfirm, "Nobody confirms their own")
    }

    @Test
    fun aNumberFarAboveTheUsualStandsOut() {
        val normal = scores(0 to 20, 1 to 25, 2 to 20, 3 to 30, 4 to 25)
        fun unusual(more: List<Score>) = ChallengeBoard(challenge(ChallengeMode.Most, null, 0, person("a", normal + more)), day(6), "a").standings.single().unusual
        assertFalse(unusual(scores(5 to 60, byHand = true)))
        assertTrue(unusual(scores(5 to 400, byHand = true)))
        assertFalse(unusual(scores(5 to 400)), "What a watch measured is not a mistake in typing")
    }

    @Test
    fun aGroupGoalCountsEverybodyAlsoWhoIsNotShown() {
        val board = ChallengeBoard(challenge(ChallengeMode.Together, 40, 30, person("a", scores(0 to 2))), day(28), "a")
        assertEquals(0.75, board.progress)
        assertEquals(ChallengePhase.Done, board.phase)
        assertEquals(day(27), board.ends)
        assertEquals(ChallengePhase.Coming, ChallengeBoard(challenge(ChallengeMode.Together, 40), day(-1), "a").phase)
    }

    @Test
    fun roundsFollowEachOther() {
        val me = person("a", scores(0 to 3, 8 to 2, 15 to 1))
        val weekly = challenge(ChallengeMode.Most, null, 0, me).copy(periods = 1, repeats = true)
        val now = ChallengeBoard(weekly, day(15), "a")
        assertEquals(2, now.round)
        assertEquals(day(14) to day(20), now.starts to now.ends)
        assertEquals(1, now.standings.single().total)
        val before = ChallengeBoard(weekly, day(15), "a", round = 1)
        assertEquals(2, before.standings.single().total)
        assertEquals(ChallengePhase.Done, before.phase)
        assertTrue(before.open(day(13)) && !ChallengeBoard(weekly, day(17), "a", round = 1).open(day(13)), "Three days to correct something")
        assertEquals(2, ChallengeBoard(weekly.copy(stopped = day(20)), day(40), "a").round, "After the last round nothing follows")

        val monthly = weekly.copy(period = Period.Month, starts = LocalDate(2026, 1, 28))
        for ((date, round) in listOf(LocalDate(2026, 2, 27) to 0, LocalDate(2026, 2, 28) to 1, LocalDate(2027, 1, 27) to 11, LocalDate(2027, 1, 28) to 12)) assertEquals(round, monthly.round(date))
        assertEquals(LocalDate(2026, 2, 27), ChallengeBoard(monthly, LocalDate(2026, 2, 3), "a").ends)
    }

    @Test
    fun aGoalLeavesRoomForRestAndLessForMinors() {
        val draft = ChallengeDraft(Measure.Workouts, ChallengeMode.Each, 3, Period.Week, 4, start, setOf("a", "b"))
        assertEquals(6, draft.goals(minor = false).most)
        assertEquals(5, draft.goals(minor = true).most)
        val together = draft.copy(mode = ChallengeMode.Together)
        assertEquals(72, together.goals(minor = false).most)
        assertEquals(36, together.suggested().target)
        for (measure in Measure.entries) for (period in Period.entries) assertTrue(measure.goals(period, minor = true).let { it.suggestion in it.least..it.most })
    }

    @Test
    fun aDraftIsMadePossible() {
        val daily = ChallengeDraft(Measure.Workouts, ChallengeMode.Most, 9, Period.Day, 30, LocalDate(2026, 1, 31), proof = ProofRule.Photo, teams = listOf("A", "B"), misses = 2)
        val adult = daily.tidy(minor = false)
        assertEquals(setOf(7), adult.restDays)
        assertEquals(1, adult.target)
        assertNull(adult.misses)
        val minor = daily.tidy(minor = true)
        assertEquals(ChallengeMode.Each, minor.mode)
        assertEquals(ProofRule.None, minor.proof)
        assertEquals(emptyList(), minor.teams)
        assertEquals(LocalDate(2026, 1, 28), daily.copy(period = Period.Month).tidy(false).starts, "Every month has this day")
        assertFalse(daily.copy(measure = Measure.Reps).complete)
        assertTrue(daily.copy(measure = Measure.Reps, what = "Push-ups").complete)
        val pushUps = ChallengePreset.PushUps.draft(start, "Push-ups")
        assertEquals(pushUps, pushUps.tidy(minor = false))
    }
}
