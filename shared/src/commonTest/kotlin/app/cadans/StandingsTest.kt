package app.cadans

import app.cadans.app.ChallengeDraft
import app.cadans.social.Challenge
import app.cadans.social.ChallengeBoard
import app.cadans.social.ChallengeMode
import app.cadans.social.ChallengePerson
import app.cadans.social.ChallengePhase
import app.cadans.social.Measure
import app.cadans.social.Score
import app.cadans.social.WeekState
import app.cadans.store.Days
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StandingsTest {
    private val start = LocalDate(2026, 11, 30)

    private fun day(n: Int) = Days.shift(start, n)

    private fun scores(vararg days: Pair<Int, Int>, byHand: Boolean = false) = days.map { (d, v) -> Score(day(d), v, byHand) }

    private fun challenge(mode: ChallengeMode, target: Int?, total: Int = 0, vararg people: ChallengePerson) =
        Challenge("c", measure = Measure.Workouts, mode = mode, target = target, starts = start, weeks = 4, joined = true, total = total, people = people.toList())

    private fun person(id: String?, scores: List<Score>, excused: List<Int> = emptyList(), joined: Boolean = true) = ChallengePerson(id, id?.uppercase(), joined, excused, scores)

    @Test
    fun weeksCountFromTheFirstDayAndAnExcusedWeekKeepsTheRow() {
        val me = person("b", scores(0 to 1, 1 to 1, 6 to 1, 7 to 1, 14 to 2, 16 to 1), excused = listOf(1))
        val board = ChallengeBoard(challenge(ChallengeMode.Each, 3, 0, person("a", scores(0 to 3)), me), day(16), "b")
        assertEquals(ChallengePhase.Running, board.phase)
        assertEquals(2, board.week)
        assertEquals(12, board.daysLeft)
        assertEquals("B", board.standings.first().person.name)
        val mine = checkNotNull(board.mine)
        assertEquals(listOf(WeekState.Reached, WeekState.Excused, WeekState.Reached, WeekState.Coming), mine.weeks.map { it.state })
        assertEquals(2, mine.streak)
        assertEquals(1.0, board.progress)
        val other = board.standings[1]
        assertEquals(listOf(WeekState.Reached, WeekState.Missed, WeekState.Running, WeekState.Coming), other.weeks.map { it.state })
        assertEquals(0, other.streak)
    }

    @Test
    fun aRunningWeekDoesNotBreakTheRow() {
        val board = ChallengeBoard(challenge(ChallengeMode.Each, 3, 0, person("a", scores(0 to 3, 8 to 3, 14 to 1))), day(15), "a")
        assertEquals(2, board.mine?.streak)
        assertEquals(1.0 / 3, checkNotNull(board.progress), 1e-9)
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
    fun aGroupGoalCountsEverybodyAlsoWhoIsNotShown() {
        val board = ChallengeBoard(challenge(ChallengeMode.Together, 40, 30, person("a", scores(0 to 2))), day(28), "a")
        assertEquals(0.75, board.progress)
        assertEquals(ChallengePhase.Done, board.phase)
        assertEquals(day(27), board.ends)
        assertEquals(ChallengePhase.Coming, ChallengeBoard(challenge(ChallengeMode.Together, 40), day(-1), "a").phase)
    }

    @Test
    fun aGoalLeavesRoomForRestAndLessForMinors() {
        val draft = ChallengeDraft(Measure.Workouts, ChallengeMode.Each, 3, 4, start, setOf("a", "b"))
        assertEquals(1..6, draft.range(minor = false))
        assertEquals(1..5, draft.range(minor = true))
        val together = draft.copy(mode = ChallengeMode.Together)
        assertEquals(72, together.range(minor = false).last)
        assertEquals(36, together.suggested().target)
        for (measure in Measure.entries) assertTrue(measure.suggestion in measure.weekly(minor = true))
    }
}
