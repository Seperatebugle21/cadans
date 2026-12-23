package app.cadans.social

import app.cadans.store.Days
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil

enum class ChallengePhase { Coming, Running, Done }

/** What a challenge asks today of the person who looks. */
enum class Asks { Something, Done, Nothing }

enum class PeriodState { Coming, Running, Reached, Missed, Excused, Rest }

/** One day, week or month of a round. */
class ChallengePeriod(val index: Int, val from: LocalDate, val to: LocalDate, val total: Int, val state: PeriodState)

class Standing(val person: ChallengePerson, val me: Boolean, val total: Int, val periods: List<ChallengePeriod>, val rank: Int, val byHand: Boolean, val unusual: Boolean, misses: Int?) {
    /** Reached periods in a row until now. A break or day of rest does not end the row, but does not add to it. */
    val streak: Int = periods.filter { it.state == PeriodState.Reached || it.state == PeriodState.Missed }.takeLastWhile { it.state == PeriodState.Reached }.size
    val reached: Int = periods.count { it.state == PeriodState.Reached }
    val missed: Int = periods.count { it.state == PeriodState.Missed }

    /** The periods to draw. Of a long challenge only what is around now, because a year does not fit on a screen. */
    val near: List<ChallengePeriod> = if (periods.size <= 100) periods else {
        val now = periods.indexOfLast { it.state != PeriodState.Coming }.coerceAtLeast(0)
        periods.drop((now - 34).coerceIn(0, periods.size - 42)).take(42)
    }

    /** More missed than the challenge allows. */
    val out: Boolean = misses != null && missed > misses
}

/** Teams are compared by their average, so a bigger team has no advantage. */
class TeamStanding(val index: Int, val name: String, val people: Int, val average: Double, val rank: Int)

/** A day of somebody else that the person who looks can confirm or refuse. */
class ToConfirm(val person: ChallengePerson, val score: Score)

/** How one round of a challenge stands today. Without [round] it is the current one. */
class ChallengeBoard(val challenge: Challenge, private val today: LocalDate, meId: String?, round: Int? = null) {
    val currentRound: Int = challenge.round(challenge.ends?.let { minOf(today, it) } ?: today)
    val round: Int = (round ?: currentRound).coerceIn(0, currentRound)
    val starts: LocalDate = challenge.roundStart(this.round)
    val ends: LocalDate = Days.shift(challenge.roundStart(this.round + 1), -1)
    val phase: ChallengePhase = when {
        today < starts -> ChallengePhase.Coming
        today > ends -> ChallengePhase.Done
        else -> ChallengePhase.Running
    }

    /** The current day, week or month of the round from 0, or null outside it. */
    val period: Int? = if (phase == ChallengePhase.Running) (0 until challenge.periods).first { today < challenge.period.after(starts, it + 1) } else null

    /** What everybody has to reach now, or first when it did not start yet. */
    val goal: Int? = challenge.goal(period ?: if (today < starts) 0 else challenge.periods - 1)
    val daysLeft: Int = if (phase == ChallengePhase.Running) today.daysUntil(ends) + 1 else 0

    /** Whether something can still be entered for this day: until three days after the end. */
    fun open(day: LocalDate): Boolean = challenge.joined && day in starts..minOf(ends, today) && today <= Days.shift(ends, 3)

    /** The person who looks is first, except in a ranking. */
    val standings: List<Standing> = run {
        val joined = challenge.people.filter { it.joined }
        val totals = joined.associateWith(::totalOf)
        val list = joined.map { p ->
            val own = p.scores.filter { it.day in starts..ends }
            Standing(p, p.id != null && p.id == meId, totals.getValue(p), periodsOf(p), 1 + totals.values.count { it > totals.getValue(p) }, own.any { it.byHand }, unusual(own), challenge.misses)
        }
        val named = compareBy<Standing> { it.person.name ?: "~" }
        if (challenge.mode == ChallengeMode.Most) list.sortedWith(compareBy<Standing> { it.rank }.then(named)) else list.sortedWith(compareBy<Standing> { !it.me }.then(named))
    }
    val mine: Standing? = standings.firstOrNull { it.me }

    /** The same day of the person who looks, when something was entered or measured. */
    fun mineOn(day: LocalDate): Score? = mine?.person?.scores?.firstOrNull { it.day == day }

    val teams: List<TeamStanding> = run {
        val names = challenge.teams.orEmpty()
        val averages = names.indices.map { t -> standings.filter { it.person.team == t }.let { if (it.isEmpty()) 0.0 else it.sumOf { s -> s.total }.toDouble() / it.size } }
        names.indices.map { t -> TeamStanding(t, names[t], standings.count { it.person.team == t }, averages[t], 1 + averages.count { it > averages[t] }) }.sortedBy { it.rank }
    }

    val toConfirm: List<ToConfirm> = challenge.people.filter { it.id != null && it.id != meId }
        .flatMap { p -> p.scores.filter { it.state == ScoreState.Waiting && it.voted == null }.map { ToConfirm(p, it) } }.sortedByDescending { it.score.day }

    /** Requests for a break that wait for the person who looks. */
    val breaksToAnswer: List<Pair<ChallengePerson, ChallengeBreak>> = challenge.people.filter { it.id != meId }.flatMap { p -> p.breaks.filter { it.state == BreakState.Asked }.map { p to it } }

    /** Whether somebody else waits for an answer. */
    val waitsForMe: Boolean get() = challenge.waiting > 0 || breaksToAnswer.isNotEmpty()

    /** What somebody did today, also when others still have to confirm it. */
    private fun doneToday(who: Standing?): Int = who?.person?.scores?.firstOrNull { it.day == today }?.takeIf { it.state == ScoreState.Counts || it.state == ScoreState.Waiting }?.value ?: 0

    /**
     * A day with a goal asks until it is reached. A week or month asks every day until something was done that day, or
     * until the goal is reached. What the app measures for a whole group goes by itself.
     */
    private fun asks(who: Standing?): Asks {
        val now = who?.periods?.getOrNull(period ?: -1)
        val away = who?.person?.breaks.orEmpty().any { it.state == BreakState.Yes && today in it.from..it.to }
        val doneToday = doneToday(who)
        return when {
            now == null || away || challenge.rests(today) || now.state == PeriodState.Excused -> Asks.Nothing
            challenge.mode != ChallengeMode.Each -> if (!challenge.measure.entered) Asks.Nothing else if (doneToday > 0) Asks.Done else Asks.Something
            now.state == PeriodState.Reached -> Asks.Done
            challenge.period == Period.Day -> if (doneToday >= (goal ?: 1)) Asks.Done else Asks.Something
            else -> if (doneToday > 0) Asks.Done else Asks.Something
        }
    }

    val asks: Asks = asks(mine)

    /** Who else still has something to do today. Only right after the challenge was opened, because before that only the own days are known. */
    val idle: List<ChallengePerson> = standings.filter { !it.me && it.person.id != null && asks(it) == Asks.Something }.map { it.person }

    /** What is left of the own goal of this day, week or month. */
    val left: Int? = if (challenge.mode != ChallengeMode.Each) null else goal?.let { it - maxOf(mine?.periods?.getOrNull(period ?: -1)?.total ?: 0, if (challenge.period == Period.Day) doneToday(mine) else 0) }?.takeIf { it > 0 }

    /** How far somebody is, from 0 to 1: towards the goal of this period, or next to who has the most. */
    fun share(standing: Standing?): Double = when {
        standing == null -> 0.5
        goal != null && challenge.mode == ChallengeMode.Each -> (standing.periods.getOrNull(period ?: -1)?.total ?: 0).toDouble() / maxOf(goal, 1)
        else -> standing.total.toDouble() / maxOf(standings.maxOf { it.total }, 1)
    }

    /** What to enter for today to be done with it in one go, when nothing has to be proven. */
    val finish: Int? = if (asks != Asks.Something || challenge.proof != ProofRule.None) null else when {
        challenge.measure == Measure.Done -> 1
        challenge.measure.counted && challenge.mode == ChallengeMode.Each && challenge.period == Period.Day -> goal
        else -> null
    }

    /** From 0 to 1: the own goal of this period, or the goal of the group. */
    val progress: Double? = challenge.target?.let { target ->
        when (challenge.mode) {
            ChallengeMode.Each -> (mine?.periods?.getOrNull(period ?: -1)?.total ?: 0).toDouble() / (goal ?: target)
            else -> groupTotal().toDouble() / target
        }.coerceIn(0.0, 1.0)
    }

    private fun groupTotal() = if (round == currentRound) challenge.total else challenge.people.sumOf(::totalOf)

    private fun totalOf(person: ChallengePerson): Int =
        if (person.scores.isEmpty() && round == currentRound) person.total else person.scores.filter { it.day in starts..ends && it.state == ScoreState.Counts }.sumOf { it.value }

    /** Something typed in that is far more than what the same person usually has. Only a hint for the group. */
    private fun unusual(scores: List<Score>): Boolean {
        val usual = scores.map { it.value }.sorted()
        return usual.size >= 5 && challenge.measure != Measure.Done && scores.any { it.byHand && it.value > 3 * maxOf(1, usual[usual.size / 2]) }
    }

    private fun periodsOf(person: ChallengePerson): List<ChallengePeriod> {
        val counted = person.scores.filter { it.state == ScoreState.Counts }.groupBy { it.day }.mapValues { (_, list) -> list.sumOf { it.value } }
        val free = person.breaks.filter { it.state == BreakState.Yes }
        return (0 until challenge.periods).map { index ->
            val from = challenge.period.after(starts, index)
            val to = Days.shift(challenge.period.after(starts, index + 1), -1)
            val days = generateSequence(from) { Days.shift(it, 1) }.takeWhile { it <= to }.toList()
            val total = days.sumOf { counted[it] ?: 0 }
            val state = when {
                challenge.mode == ChallengeMode.Each && total >= (challenge.goal(index) ?: Int.MAX_VALUE) -> PeriodState.Reached
                // A break takes away the goal of a period when it covers at least half of it.
                days.count { d -> free.any { d in it.from..it.to } } * 2 >= days.size -> PeriodState.Excused
                challenge.rests(from) -> PeriodState.Rest
                today < from -> PeriodState.Coming
                today <= to || challenge.mode != ChallengeMode.Each -> PeriodState.Running
                else -> PeriodState.Missed
            }
            ChallengePeriod(index, from, to, total, state)
        }
    }
}
