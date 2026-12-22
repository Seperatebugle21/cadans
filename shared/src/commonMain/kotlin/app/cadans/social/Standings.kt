package app.cadans.social

import app.cadans.store.Days
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil

enum class ChallengePhase { Coming, Running, Done }

enum class WeekState { Coming, Running, Reached, Missed, Excused }

class ChallengeWeek(val index: Int, val total: Int, val state: WeekState)

class Standing(val person: ChallengePerson, val me: Boolean, val total: Int, val weeks: List<ChallengeWeek>, val rank: Int, val byHand: Boolean) {
    /** Reached weeks in a row until now. An excused week does not break the row, but does not add to it. */
    val streak: Int = weeks.filter { it.state != WeekState.Coming && it.state != WeekState.Running && it.state != WeekState.Excused }
        .takeLastWhile { it.state == WeekState.Reached }.size
    val reached: Int = weeks.count { it.state == WeekState.Reached }
}

/** How a challenge stands today. */
class ChallengeBoard(val challenge: Challenge, today: LocalDate, meId: String?) {
    val ends: LocalDate = Days.shift(challenge.starts, challenge.weeks * 7 - 1)
    val phase: ChallengePhase = when {
        today < challenge.starts -> ChallengePhase.Coming
        today > ends -> ChallengePhase.Done
        else -> ChallengePhase.Running
    }

    /** The current week from 0, or null outside the challenge. */
    val week: Int? = if (phase == ChallengePhase.Running) challenge.starts.daysUntil(today) / 7 else null
    val daysLeft: Int = if (phase == ChallengePhase.Running) today.daysUntil(ends) + 1 else 0

    /** The person who looks is first, except in a ranking. */
    val standings: List<Standing> = run {
        val joined = challenge.people.filter { it.joined }
        val totals = joined.associateWith { p -> p.scores.sumOf { it.value } }
        val list = joined.map { p ->
            Standing(p, p.id != null && p.id == meId, totals.getValue(p), weeksOf(p, today), 1 + totals.values.count { it > totals.getValue(p) }, p.scores.any { it.byHand })
        }
        if (challenge.mode == ChallengeMode.Most) list.sortedWith(compareBy({ it.rank }, { it.person.name ?: "~" })) else list.sortedWith(compareBy({ !it.me }, { it.person.name ?: "~" }))
    }
    val mine: Standing? = standings.firstOrNull { it.me }

    /** From 0 to 1: this week's own goal, or the goal of the group. */
    val progress: Double? = challenge.target?.let { target ->
        when (challenge.mode) {
            ChallengeMode.Each -> (mine?.weeks?.getOrNull(week ?: -1)?.total ?: 0).toDouble() / target
            else -> challenge.total.toDouble() / target
        }.coerceIn(0.0, 1.0)
    }

    private fun weeksOf(person: ChallengePerson, today: LocalDate): List<ChallengeWeek> = (0 until challenge.weeks).map { index ->
        val first = Days.shift(challenge.starts, index * 7)
        val last = Days.shift(first, 6)
        val total = person.scores.filter { it.day in first..last }.sumOf { it.value }
        val state = when {
            challenge.mode == ChallengeMode.Each && challenge.target != null && total >= challenge.target -> WeekState.Reached
            index in person.excused -> WeekState.Excused
            today < first -> WeekState.Coming
            today <= last || challenge.mode != ChallengeMode.Each -> WeekState.Running
            else -> WeekState.Missed
        }
        ChallengeWeek(index, total, state)
    }
}
