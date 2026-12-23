package app.cadans

import app.cadans.social.Asks
import app.cadans.social.BreakState
import app.cadans.social.Challenge
import app.cadans.social.ChallengeBoard
import app.cadans.social.ChallengeBreak
import app.cadans.social.ChallengeDraft
import app.cadans.social.ChallengeMode
import app.cadans.social.ChallengePerson
import app.cadans.social.ChallengePhase
import app.cadans.social.ChallengePreset
import app.cadans.social.Growth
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
import kotlinx.serialization.json.Json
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
        Challenge("c", kind = Measure.Workouts, mode = mode, target = target, starts = start, periods = 4, joined = true, total = total, people = people.toList())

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
            "c", kind = Measure.Reps, what = "Push-ups", mode = ChallengeMode.Each, target = 100, starts = start, period = Period.Day, periods = 90,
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

    private fun pushUps(done: List<Score>, step: Int = 1, every: Int = 1, target: Int = 1, periods: Int = 365) = Challenge(
        "c", kind = Measure.Reps, what = "Push-ups", mode = ChallengeMode.Each, target = target, starts = start, period = Period.Day, periods = periods, step = step, stepEvery = every, joined = true, people = listOf(person("a", done)),
    )

    @Test
    fun aGoalGoesUpEveryDay() {
        val board = ChallengeBoard(pushUps(scores(0 to 1, 1 to 2, 2 to 2, 3 to 4)), day(19), "a")
        assertEquals(20, board.goal, "Twenty push-ups on day 20")
        assertEquals("RRMR", checkNotNull(board.mine).periods.take(4).joinToString("") { it.state.name.take(1) })
        assertEquals(20 to 20, board.left to board.finish)
        assertEquals(365, board.challenge.goal(364))
        assertEquals(42, checkNotNull(board.mine).near.size, "A year does not fit on a screen")
        assertTrue(checkNotNull(board.mine).near.any { it.state == PeriodState.Running })
        val half = ChallengeBoard(pushUps(scores(19 to 5)), day(19), "a")
        assertEquals(0.25, half.progress)
        assertEquals(15, half.left)
        assertEquals(listOf(10, 10, 15), listOf(0, 6, 7).map { pushUps(emptyList(), 5, 7, 10).goal(it) })
    }

    @Test
    fun aGoalThatGoesUpStaysSensible() {
        val year = ChallengePreset.PushUpYear.draft(start, "Push-ups")
        assertEquals(year, year.tidy(minor = false))
        assertEquals(365, year.lastGoal)
        val young = year.tidy(minor = true)
        assertEquals(150 to 150, young.growth?.top to young.lastGoal)
        assertEquals(500, year.copy(growth = Growth(50)).tidy(minor = false).lastGoal)
        assertFalse(year.copy(repeats = true).tidy(minor = false).repeats, "A second round would start at the bottom")
        assertNull(year.copy(mode = ChallengeMode.Together).tidy(minor = false).growth)
        assertNull(year.copy(measure = Measure.Done).tidy(minor = false).growth, "Done or not done cannot grow")
        assertNull(year.copy(growth = null).tidy(minor = false).growth)
        assertEquals(5, year.copy(growth = null).tidy(minor = false).target, "Without growth the lowest goal is the usual one")
        // What the form can make always fits what the server accepts.
        for (measure in Measure.entries) for (period in Period.entries) for (minor in listOf(true, false)) for (step in listOf(1, 7, 100_000)) for (periods in listOf(1, 2, period.most)) {
            val draft = ChallengeDraft(measure, ChallengeMode.Each, 1, period, periods, start, growth = Growth(step, 3)).tidy(minor)
            assertTrue(draft.lastGoal <= measure.goals(period, minor).most && (draft.growth?.top ?: Int.MAX_VALUE) >= draft.target, "$measure $period $minor $step $periods")
        }
    }

    @Test
    fun aGrowingGoalIsExplained() {
        val clock = object : Now {
            override fun ms() = day(19).atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds()
            override fun zone() = TimeZone.UTC
        }
        val nl = Texts("nl", clock)
        val draft = ChallengePreset.PushUpYear.draft(start, "Push-ups")
        assertEquals("Push-ups: elke dag 1 meer", nl.title(draft))
        assertEquals("Push-ups: elke week 5 meer", nl.title(draft.copy(growth = Growth(5, 7))))
        assertEquals("Push-ups: om de 3 dagen 5 meer", nl.title(draft.copy(growth = Growth(5, 3))))
        assertEquals(listOf("Dag 1" to "1", "Dag 30" to "30", "Dag 183" to "183", "Dag 365" to "365"), nl.path(draft))
        assertEquals("In totaal 66.795", nl.sum(draft))
        val board = ChallengeBoard(pushUps(scores(0 to 1)), day(19), "a")
        assertEquals("Morgen: 21", nl.next(board))
        assertEquals("Alle 20 gedaan", nl.finish(board))
        assertEquals("0 van 20 keer", nl.progress(board))
    }

    @Test
    fun aGoalInSecondsGoesUpToo() {
        val clock = object : Now {
            override fun ms() = day(4).atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds()
            override fun zone() = TimeZone.UTC
        }
        val nl = Texts("nl", clock)
        val draft = ChallengePreset.Plank.draft(start, "Planken")
        assertEquals(draft, draft.tidy(minor = false))
        assertEquals(180, draft.lastGoal)
        assertEquals(180, draft.tidy(minor = true).lastGoal)
        assertEquals("Planken: elke dag 5\u00A0s meer", nl.title(draft))
        assertEquals("30 s" to "3:00", nl.path(draft).let { it.first().second to it.last().second })
        // This is what the server sends: repetitions with a mark, so that an older app still shows something.
        val sent = pushUps(scores(4 to 20), step = 5, target = 30, periods = 31).copy(what = "Planken")
        val json = Json { ignoreUnknownKeys = true }
        val board = ChallengeBoard(json.decodeFromString<Challenge>(json.encodeToString(sent).replaceFirst("{", "{\"timed\": true, ")), day(4), "a")
        assertEquals(Measure.Seconds, board.challenge.measure)
        assertEquals(50 to 30, board.goal to board.left)
        assertEquals("20 s van 50 s", nl.progress(board))
        assertEquals("Alle 50 s gedaan", nl.finish(board))
        assertEquals("Morgen: 55 s", nl.next(board))
        assertEquals("30 s", nl.amount(board.challenge.measure, checkNotNull(board.left)))
    }

    @Test
    fun aChallengeAsksUntilItIsDone() {
        fun asks(challenge: Challenge, on: Int) = ChallengeBoard(challenge, day(on), "a").asks
        assertEquals(Asks.Something, asks(pushUps(scores(2 to 2)), 2))
        assertEquals(Asks.Done, asks(pushUps(scores(2 to 3)), 2))
        assertEquals(Asks.Done, asks(pushUps(scores(2 to 3, state = ScoreState.Waiting)), 2), "Others who still have to confirm are not a task for me")
        assertEquals(Asks.Something, asks(pushUps(scores(2 to 3, state = ScoreState.Refused)), 2))
        assertEquals(Asks.Nothing, asks(pushUps(emptyList()).copy(restDays = listOf(3)), 2))
        assertEquals(Asks.Nothing, asks(pushUps(emptyList()).copy(people = listOf(person("a", emptyList(), listOf(pause(1, 4))))), 2))
        assertEquals(Asks.Nothing, asks(pushUps(emptyList()), -1), "It has not started")
        // Three workouts a week: not again on a day with a workout, and not when all three are done.
        val week = challenge(ChallengeMode.Each, 3, 0, person("a", scores(0 to 1, 2 to 1)))
        assertEquals(listOf(Asks.Done, Asks.Something, Asks.Done, Asks.Something), (0..3).map { asks(week, it) })
        assertEquals(Asks.Done, asks(challenge(ChallengeMode.Each, 3, 0, person("a", scores(0 to 3))), 3))
        assertEquals(Asks.Nothing, asks(challenge(ChallengeMode.Together, 30, 0, person("a", emptyList())), 3), "The app counts workouts for the group by itself")
        assertNull(ChallengeBoard(pushUps(emptyList()).copy(proof = ProofRule.Photo), day(2), "a").finish, "A photo cannot be sent in one tap")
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
