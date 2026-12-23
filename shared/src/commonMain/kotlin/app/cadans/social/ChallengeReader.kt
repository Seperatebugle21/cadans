package app.cadans.social

import app.cadans.coach.Questions
import app.cadans.store.Days
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.plus

/** Things that people often count, by the words for them in four languages. */
enum class Move(words: String, val seconds: Boolean = false) {
    PushUps("push ups?|pushups?|opdruk\\w*|pompes?|liegestutze?n?"),
    Squats("squats?|kniebuiging\\w*|kniebeugen?"),
    SitUps("sit ups?|situps?|redressements? assis"),
    Crunches("crunch\\w*|buikspieroefening\\w*"),
    PullUps("pull ups?|pullups?|optrek\\w*|chin ups?|tractions?|klimmzuge?n?|klimmzug"),
    Burpees("burpees?"),
    Lunges("lunges?|uitvalspas\\w*|fentes?|ausfallschritte?n?"),
    Dips("dips?"),
    JumpingJacks("jumping jacks?|hampelmann|hampelmanner\\w*"),
    RopeJumps("touwtje\\w*|touwspring\\w*|rope jumps?|jump rope|skipping rope|corde a sauter|sauts? a la corde|seilspring\\w*|seilsprunge?"),
    Plank("plank\\w*|planche|gainage|unterarmstutz", seconds = true),
    WallSit("wall sits?|muurzit\\w*|muurzitten|chaise au mur|wandsitz\\w*", seconds = true),
    ;

    internal val pattern = Regex("\\b(?:$words)\\b")
}

/** What the app understood. [limited] when the wish went further than the app allows. */
class Reading(val draft: ChallengeDraft, val move: Move?, val limited: Boolean)

/** A goal in plain values, for a model that reads the sentence when the rules below cannot. */
data class Wish(
    val measure: Measure,
    val what: String = "",
    val goal: Int = 0,
    val period: Period = Period.Day,
    val periods: Int = 0,
    val step: Int = 0,
    val every: Int = 1,
    val top: Int? = null,
    val mode: ChallengeMode = ChallengeMode.Each,
)

/**
 * Turns a sentence such as "a year long one more push-up every day" into a challenge. It knows words and patterns in
 * the four languages of the app at the same time. There is no language model in it, and what comes out is only a
 * proposal: the person sees every value before anything starts.
 */
class ChallengeReader(private val today: LocalDate, private val minor: Boolean, private val timed: Boolean, private val friends: List<Person> = emptyList(), private val nameOf: (Move, Measure) -> String) {

    fun read(typed: String): Reading? = Sentence(if (timed) inSeconds(typed) else typed).let { if (it.isEmpty) null else read(it) }

    /** The same checks for what a model made of it. */
    fun read(wish: Wish): Reading? {
        val move = Move.entries.firstOrNull { it.pattern.containsMatchIn(Questions.plain(wish.what)) }
        val measure = if (!wish.measure.counted) wish.measure else if (timed && (wish.measure == Measure.Seconds || move?.seconds == true)) Measure.Seconds else Measure.Reps
        val what = move?.takeIf { measure.counted }?.let { nameOf(it, measure) } ?: wish.what.trim().take(MOST_WORDS)
        if (measure.entered && what.length < 2) return null
        val growth = if (wish.step > 0) Growth(wish.step, wish.every.coerceAtLeast(1), wish.top) else null
        val draft = ChallengeDraft(measure, wish.mode, wish.goal, wish.period, if (wish.periods > 0) wish.periods.coerceAtMost(wish.period.most) else wish.period.suggestion, today, what = what, growth = growth)
        return finished(draft, if (wish.goal > 0) wish.goal else null, move)
    }

    /** What somebody holds counts in seconds, so "from 30 seconds to 2 minutes" gets one unit. */
    private fun inSeconds(typed: String): String {
        val plain = Questions.plain(typed)
        if (!Regex("\\b(?:$SECONDS)\\b").containsMatchIn(plain) && Move.entries.none { it.seconds && it.pattern.containsMatchIn(plain) }) return typed
        val words = typed.replace(Regex("(\\d)(?=(?:min|sec|sek)[a-z]*\\b)", RegexOption.IGNORE_CASE), "$1 ").split(Regex("\\s+")).toMutableList()
        for (i in 1 until words.size) {
            if (!Regex("minuut|minuten|minutes?|min").matches(Questions.plain(words[i]).trim())) continue
            val count = Questions.plain(words[i - 1]).trim().let { NUMBERS[it] ?: it }.toIntOrNull() ?: continue
            words[i - 1] = "${count.coerceAtMost(1_000) * 60}"
            words[i] = "sec"
        }
        return words.joinToString(" ")
    }

    private class Span(val count: Int, val unit: Unit)

    private enum class Unit { Day, Week, Month, Year }

    private fun read(s: Sentence): Reading? {
        // The order matters: what is taken out of the sentence cannot be read as something else any more.
        val people = people(s)
        val proof = when {
            s.take("(?:met|with|avec|mit)? ?(?:een |a |une |1 )?video(?:s)?(?: als bewijs| as proof| comme preuve| als beweis| bewijs| proof)?") != null -> ProofRule.Video
            s.take("(?:met|with|avec|mit)? ?(?:een |a |une |1 )?(?:foto|photo|fotos|photos)(?: als bewijs| as proof| comme preuve| als beweis| bewijs| proof)?") != null -> ProofRule.Photo
            else -> ProofRule.None
        }
        val strict = s.take("zonder (?:1 )?(?:dag |enkele dag )?(?:over te slaan|te missen)|nooit (?:missen|overslaan)|without (?:missing|skipping)(?: 1| a)?(?: day)?|never (?:miss|skip)|sans (?:manquer|rater|sauter)(?: 1)?(?: jour)?|ohne (?:auszulassen|auslassen|aussetzen|pause)") != null
        val rest = restDays(s)
        val starts = starts(s)
        val points = points(s)
        val often = s.take("(\\d+) (?:keer|x|maal|times?|fois|mal|dagen|dag|days?|jours?|tagen?|tage) (?:per|a|par|pro|elke|iedere|each|every|chaque|jede|in de|in der|in 1|im) ($UNITS)")?.let { it.number(1) to unit(it.groupValues[2]) }
        var length = length(s)
        val rhythms = rhythms(s)
        length = length ?: s.take("(\\d+) ($UNITS)")?.let { Span(it.number(1), unit(it.groupValues[2])) }
        // Only the words for "the most" go, because what somebody does stands between them.
        val most = s.first("(?:wie|who|qui|wer)\\b[^|\\d]{0,30}?\\b(?:meeste?|most|le plus(?: de| d)?|am meisten|meisten?)")?.also { s.drop(it.range.first..it.range.first + 2); s.take("(?:het |de |the |les |die )?(?:meeste?|most)|le plus(?: de| d)?|am meisten|meisten") } != null || s.take("wedstrijd|contest|competition|concours|wettkampf|wettbewerb") != null
        val together = !most && s.take("(?:met zijn allen|allemaal samen|als groep|in totaal|as a group|altogether|in total|en groupe|au total|als gruppe|insgesamt)|(?:samen|together|ensemble|zusammen|gemeinsam)(?= \\d)|(?<=\\d )(?:samen|together|ensemble|zusammen|gemeinsam)") != null
        val move = Move.entries.firstOrNull { it.pattern.containsMatchIn(s.text) }

        // How it grows
        val span = s.take("(?:van|from|de|von) (\\d+)(?: [a-z]+){0,2}? (?:naar|tot|to|a|auf|bis|zu)(?: de)? (\\d+)")
        val added = s.take("(?:plus|voeg|add|adding|ajoute\\w*|verhoog\\w* met|stijg\\w* met|omhoog met|increas\\w* by|up by|goes up by|augmente\\w* de|steiger\\w* um|erhoh\\w* um) (\\d+)")
            ?: s.first("(\\d+)((?: [a-z]+){0,4}?) (?:meer|erbij|extra|bij|langer|more|additional|longer|de plus|en plus|plus longtemps|supplementaires?|mehr|dazu|zusatzlich)")?.also { s.drop(it.groups[1]!!.range); s.dropLast(it) }
        val step = added?.number(1)
        val start = s.take("(?:beginn?\\w*|start\\w*|commen\\w*|fang\\w*|anfang\\w*|debut\\w*)(?: [a-z]+)?? (?:met|bij|op|with|at|from|a|avec|par|de|mit|bei|an mit) (\\d+)")?.number(1)
        val top = s.take("(?:tot|until|up to|till|jusqu a|jusque|bis|max|maximum|maximaal|hoogstens|au maximum|hochstens)(?: aan| zu| maximaal| a)? (\\d+)")?.number(1)

        // How much, and of what
        val time = s.take("(\\d+) ?(uur|uren|hours?|heures?|stunden?|minuut|minuten|minutes?|min|$SECONDS)\\b")
        val minutes = time?.let { if (it.groupValues[2].matches(Regex("uur|uren|hour.*|heure.*|stunde.*"))) it.number(1) * 60 else it.number(1) }
        val isSeconds = time?.groupValues?.get(2)?.startsWith("sec") == true || time?.groupValues?.get(2)?.startsWith("sek") == true
        // What grows leaves the word behind that belonged to its numbers.
        val held = timed && generateSequence { s.take(SECONDS) }.count() > 0
        val steps = s.take("(\\d+) (?:stappen|steps|pas|schritte)|stappen|steps|\\bschritte\\b")
        val sports = SPORT.containsMatchIn(s.text)
        val amount = steps?.groupValues?.get(1)?.toIntOrNull() ?: if (steps == null && time == null) s.first("(\\d+)(?! (?:$MEASURED)\\b)")?.also { s.drop(it.range) }?.number(1) else null
        val measured = s.first("\\d+ (?:$MEASURED)\\b") != null
        val structure = most || often != null || length != null || rhythms.isNotEmpty() || step != null || span != null || points != null
        val words = s.words()
        val measure = when {
            steps != null -> Measure.Steps
            // "50 push-ups in 60 seconds" is something else.
            timed && (move?.seconds == true || ((isSeconds || held) && s.first("\\d+") == null)) && (move != null || words.isNotEmpty()) -> Measure.Seconds
            move != null && (move.seconds || time == null) -> Measure.Reps
            time != null && !isSeconds && MOVES.containsMatchIn(s.text) -> Measure.Minutes
            time != null || measured -> Measure.Done
            amount != null && !sports && words.isNotEmpty() -> Measure.Reps
            step != null && !sports && words.isNotEmpty() -> Measure.Reps
            sports && !NEVER.containsMatchIn(s.text) -> Measure.Workouts
            words.isNotEmpty() && structure -> Measure.Done
            else -> return null
        }
        if (!structure && amount == null && time == null) return null
        val what = when (measure) {
            Measure.Reps, Measure.Seconds -> move?.let { nameOf(it, measure) } ?: words
            Measure.Done -> listOfNotNull(time?.let { s.original(it) }, words).joinToString(" ").trim()
            else -> ""
        }.take(MOST_WORDS).trim().replaceFirstChar(Char::uppercase)
        if (measure.entered && what.length < 2) return null

        val number = when {
            measure == Measure.Minutes -> minutes
            (move?.seconds == true || measure == Measure.Seconds) && time != null -> if (isSeconds) time.number(1) else minutes!! * 60
            measure == Measure.Done || measure == Measure.Workouts -> often?.first
            // "3 times a week 50 push-ups" is a goal for a day, and the rest is a matter of days of rest.
            else -> amount
        }
        val grows = step != null || span != null || points != null
        val mode = if (most) ChallengeMode.Most else if (together) ChallengeMode.Together else ChallengeMode.Each
        // Something for a group is with all friends, unless the sentence names some.
        val group = people.ifEmpty { if (mode == ChallengeMode.Each) people else friends.take(49).map { it.id }.toSet() }
        val shortest = rhythms.minByOrNull { it.unit.ordinal }
        val longest = rhythms.maxByOrNull { it.unit.ordinal }
        val period = when {
            points != null -> points.unit.period
            often != null && !(measure.counted || measure == Measure.Steps) -> often.second.period
            // "Every week 5 more" is about what somebody does in a day, for things that people do every day.
            grows && rhythms.size == 1 && (measure.counted || measure == Measure.Steps || measure == Measure.Minutes) -> Period.Day
            shortest != null -> shortest.unit.period
            measure == Measure.Workouts || mode != ChallengeMode.Each -> if (length?.unit == Unit.Day && mode != ChallengeMode.Each) Period.Day else Period.Week
            else -> Period.Day
        }
        val periods = length?.let { periods(it, period, starts) }
        val growth = when {
            mode != ChallengeMode.Each || !grows -> null
            points != null -> points.growth
            step != null -> Growth(step, longest?.let { every(it, period) } ?: 1, top ?: span?.number(2))
            else -> span?.let { between(it.number(1), it.number(2), periods ?: period.suggestion) }
        }
        val goals = measure.goals(period, minor)
        val first = start ?: points?.first ?: span?.takeIf { grows }?.number(1) ?: number
            ?: if (growth != null && measure.counted) growth.step else if (measure == Measure.Done || (measure == Measure.Workouts && period == Period.Day)) 1 else null
        val long = periods ?: growth?.top?.let { t -> ((t - (first ?: 0)).coerceAtLeast(0) + growth.step - 1) / growth.step * growth.every + 1 } ?: period.suggestion
        val draft = ChallengeDraft(
            measure, mode, first ?: goals.suggestion, period, long.coerceIn(1, period.most), starts, group, what,
            restDays = rest, misses = if (strict) 0 else null, proof = proof, growth = growth,
        )
        // Without a number for the whole group the app suggests one.
        return finished(if (mode == ChallengeMode.Together && first == null) draft.suggested() else draft, first, move)
    }

    private fun finished(draft: ChallengeDraft, wished: Int?, move: Move?): Reading {
        val ready = draft.tidy(minor)
        val end = draft.copy(periods = ready.periods).lastGoal
        val limited = (wished != null && ready.target != wished && ready.mode != ChallengeMode.Most) || (draft.growth != null && (ready.growth == null || ready.lastGoal < end)) || ready.mode != draft.mode || ready.proof != draft.proof
        return Reading(ready, move, limited)
    }

    private class Points(val unit: Unit, val first: Int, val growth: Growth)

    /** "On day 1 one push-up and on day 20 twenty push-ups". */
    private fun points(s: Sentence): Points? {
        val pattern = "($UNITS) (\\d+)[^|\\d]{1,20}?(\\d+)(?! (?:$UNITS)\\b)"
        val one = s.first(pattern) ?: return null
        val two = s.first(pattern, one.range.last + 1) ?: return null
        val unit = unit(one.groupValues[1])
        val (x1, y1) = one.number(2) to one.number(3)
        val (x2, y2) = two.number(2) to two.number(3)
        if (x2 <= x1 || y2 <= y1 || unit != unit(two.groupValues[1])) return null
        s.drop(one.range)
        s.drop(two.range)
        val growth = between(y1, y2, x2 - x1 + 1) ?: return null
        return Points(unit, (y1 - growth.step * ((x1 - 1) / growth.every)).coerceAtLeast(1), growth.copy(top = null))
    }

    /** The step that goes from one number to another in so many days. */
    private fun between(first: Int, last: Int, periods: Int): Growth? {
        val more = last - first
        val times = periods - 1
        if (more <= 0 || times <= 0) return null
        return if (more >= times) Growth(((more + times - 1) / times).coerceAtLeast(1), 1, last) else Growth(1, times / more, last)
    }

    private fun people(s: Sentence): Set<String> {
        if (s.take("(?:met|with|avec|mit) (?:al )?(?:iedereen|everybody|everyone|tout le monde|allen|al mijn vrienden|mijn vrienden|(?:all )?my friends|(?:tous )?mes amis|(?:allen |all )?meinen freunden)") != null) return friends.map { it.id }.toSet()
        return friends.filter { friend -> Questions.plain(friend.name).takeIf { it.length > 1 }?.let { s.take("(?:met |with |avec |mit |en |and |et |und )?\\b${Regex.escape(it)}\\b") } != null }.map { it.id }.toSet()
    }

    private fun restDays(s: Sentence): Set<Int> {
        if (s.take("(?:op |on |en |an )?(?:werkdagen|weekdagen|weekdays|workdays|jours ouvrables|en semaine|werktagen|werktags|unter der woche)|(?:van |from |du |von )?(?:maandag|monday|lundi|montag) (?:tot|to|through|tot en met|au|bis) (?:vrijdag|friday|vendredi|freitag)") != null) return setOf(6, 7)
        val link = "(?:op |in |het |de |on |the |at |le |les |am |an |im |pas |jour |jours |dag |day |tag )*"
        val found = s.take("(?:behalve|niet|rust|rustdag|rusten|vrij|except|not|rest|resting|off|sauf|repos|pas|ausser|nicht|frei|ruhe|ruhetag) $link(?:$DAYS|$WEEKEND)(?: (?:en|and|et|und|of|or|ou|oder) $link(?:$DAYS|$WEEKEND))*")?.value ?: return emptySet()
        return (WEEKDAYS.indices.filter { Regex("\\b(?:${WEEKDAYS[it]})").containsMatchIn(found) }.map { it + 1 } + if (Regex(WEEKEND).containsMatchIn(found)) listOf(6, 7) else emptyList()).toSet()
    }

    private fun starts(s: Sentence): LocalDate {
        // "Every morning" is about the time of the day, and not about tomorrow.
        val from = "(?:vanaf|from|starting(?: on| from)?|start(?:end)?(?: op| on)?|begin(?:nend|ning)?(?: op| on)?|a partir de|a partir du|des|ab|op|on|am|le)?"
        val monday = Days.shift(today, 8 - today.dayOfWeek.isoDayNumber)
        val found = when {
            s.take("(?:vanaf|from|starting|a partir d|des|ab)? ?(?:vandaag|today|aujourd hui|heute)") != null -> today
            s.take("$from ?(?:overmorgen|ubermorgen|apres demain|the day after tomorrow)") != null -> Days.shift(today, 2)
            s.take("(?<!elke )(?<!iedere )(?<!jeden )$from ?(?:morgen|tomorrow|demain)\\b") != null -> Days.shift(today, 1)
            s.take("$from ?(?:volgende week|next week|la semaine prochaine|semaine prochaine|nachste woche|nachster woche)") != null -> monday
            s.take("$from ?(?:volgende maand|next month|le mois prochain|mois prochain|nachsten monat|nachstem monat)") != null -> LocalDate(today.year, today.month, 1).plus(DatePeriod(months = 1))
            s.take("$from ?(?:nieuwjaar|new year(?: s day)?|nouvel an|neujahr|1 januari|january 1(?:st)?|1 january|1er janvier|1 janvier|1 januar)") != null -> LocalDate(today.year + 1, 1, 1)
            else -> s.take("(?:vanaf|from|starting(?: on)?|start op|begin op|beginning on|a partir de|a partir du|des|ab)(?: volgende| next| nachsten| nachstem)? ($DAYS)")?.let { m ->
                val day = WEEKDAYS.indexOfFirst { Regex("^(?:$it)").containsMatchIn(m.groupValues[1]) } + 1
                Days.shift(today, (day - today.dayOfWeek.isoDayNumber + 7) % 7)
            }
        }
        return found?.takeIf { today.daysUntil(it) in 0..60 } ?: today
    }

    private fun length(s: Sentence): Span? {
        val one = "(\\d+|a|an)"
        s.take("(?:de rest van |the rest of |le reste de |den rest |tot het einde van |until the end of |jusqu a la fin de |bis ende )?(?:dit jaar|this year|cette annee|l annee|dieses jahr(?:es)?)")?.let { return Span((today.daysUntil(LocalDate(today.year, 12, 31)) + 1), Unit.Day) }
        s.take("(?:(?:voor |gedurende |for )?(?:heel het|het hele|1 heel|a whole|the whole|a full|toute l|toute 1|1 ganzes|das ganze|ein ganzes)) (?:jaar|year|annee|jahr)(?: lang| long)?")?.let { return Span(1, Unit.Year) }
        val found = s.take("$one ($UNITS) (?:lang|long|durant)\\b") ?: s.take("$one ($UNITS)(?= (?:of|van|de|d|mit|met|avec|with)\\b)") ?: s.take("(?:for|during|gedurende|pendant|durant|sur|fur|voor|over|in|within|binnen|tijdens|en|innerhalb von)(?: the next| the coming| de komende| de volgende| les prochaine?s| les| die nachsten| den nachsten)? $one ($UNITS)") ?: return null
        return Span(found.groupValues[1].toIntOrNull() ?: 1, unit(found.groupValues[2]))
    }

    /** "Every day", "every 3 days", "weekly". There can be two: "every week 5 more a day". */
    private fun rhythms(s: Sentence): List<Span> {
        val list = mutableListOf<Span>()
        while (true) {
            val found = s.take("(?:elke|elk|iedere|ieder|per|every|each|chaque|tous les|toutes les|par|jeden|jede|jedes|pro|alle|om de|om het|am|a|in der|im)(?: (\\d+))? ($UNITS)\\b") ?: break
            list += Span(found.groupValues[1].toIntOrNull() ?: 1, unit(found.groupValues[2]))
        }
        if (s.take("dagelijkse?|daily|taglich\\w*|quotidien\\w*|(?:elke|iedere|every|each|chaque|jeden|tous les|s) (?:ochtend|morgen|avond|morning|evening|night|matins?|soirs?|abend|nacht)(?:en|s)?") != null) list += Span(1, Unit.Day)
        if (s.take("wekelijkse?|weekly|wochentlich\\w*|hebdomadaires?") != null) list += Span(1, Unit.Week)
        if (s.take("maandelijkse?|monthly|monatlich\\w*|mensuel\\w*") != null) list += Span(1, Unit.Month)
        return list
    }

    private val Unit.period: Period get() = when (this) {
        Unit.Day -> Period.Day
        Unit.Week -> Period.Week
        else -> Period.Month
    }

    private fun periods(length: Span, period: Period, starts: LocalDate): Int {
        val end = when (length.unit) {
            Unit.Day -> Days.shift(starts, length.count)
            Unit.Week -> Days.shift(starts, length.count * 7)
            Unit.Month -> starts.plus(DatePeriod(months = length.count.coerceAtMost(24)))
            Unit.Year -> starts.plus(DatePeriod(years = length.count.coerceAtMost(3)))
        }
        val days = starts.daysUntil(end)
        return when (period) {
            Period.Day -> days
            Period.Week -> (days + 3) / 7
            Period.Month -> (days + 14) / 30
        }.coerceIn(1, period.most)
    }

    private fun every(rhythm: Span, period: Period): Int {
        val days = when (rhythm.unit) {
            Unit.Day -> 1
            Unit.Week -> 7
            Unit.Month -> 30
            Unit.Year -> 365
        } * rhythm.count
        return when (period) {
            Period.Day -> days
            Period.Week -> days / 7
            Period.Month -> days / 30
        }.coerceAtLeast(1)
    }

    private fun MatchResult.number(group: Int): Int = groupValues[group].toIntOrNull() ?: MOST

    private fun unit(word: String): Unit = when {
        word.startsWith("we") || word.startsWith("sem") || word.startsWith("wo") -> Unit.Week
        word.startsWith("ma") || word.startsWith("mo") -> Unit.Month
        word.startsWith("jaa") || word.startsWith("jar") || word.startsWith("y") || word.startsWith("an") || word.startsWith("jah") -> Unit.Year
        else -> Unit.Day
    }

    /** The sentence in plain words. What was understood is painted over, so that places stay the same. */
    private class Sentence(typed: String) {
        private val originals: List<String>
        private val tokens: List<Pair<IntRange, Int>>
        var text: String
            private set

        init {
            val clean = typed.take(300)
                .replace(Regex("(?<=\\d)[.,'\u00a0\u202f ](?=\\d{3}(?!\\d))"), "")
                .replace(Regex("(\\d+) ?k\\b", RegexOption.IGNORE_CASE)) { it.groupValues[1] + "000" }
                .replace(Regex("(\\d+|een|one|a|un|eine) (?:miljoen|million|millionen)\\b", RegexOption.IGNORE_CASE)) { (it.groupValues[1].toIntOrNull() ?: 1).coerceAtMost(100).toString() + "000000" }
                .replace(Regex("(\\d)x\\b", RegexOption.IGNORE_CASE), "$1 x").replace("+", " plus ")
            originals = clean.split(Regex("\\s+")).filter { it.isNotEmpty() }
            val places = mutableListOf<Pair<IntRange, Int>>()
            val out = StringBuilder()
            originals.forEachIndexed { index, word ->
                for (part in Questions.plain(word).split(' ').filter { it.isNotEmpty() }) {
                    if (out.isNotEmpty()) out.append(' ')
                    val value = NUMBERS[part] ?: part
                    places += (out.length until out.length + value.length) to index
                    out.append(value)
                }
            }
            tokens = places
            text = out.toString()
        }

        val isEmpty: Boolean get() = tokens.isEmpty()

        fun first(pattern: String, from: Int = 0): MatchResult? = if (from > text.length) null else Regex("(?<![a-z0-9])(?:$pattern)(?![a-z0-9])").find(text, from)?.takeIf { it.value.isNotBlank() }

        fun take(pattern: String): MatchResult? = first(pattern)?.also { drop(it.range) }

        fun drop(range: IntRange) {
            text = text.replaceRange(range, "|".repeat(range.last - range.first + 1))
        }

        /** Paints over the last word of what was found, such as "more". */
        fun dropLast(found: MatchResult) {
            val word = Regex("(?:de plus|en plus|[a-z]+)$").find(found.value) ?: return
            drop(found.range.first + word.range.first..found.range.last)
        }

        fun original(found: MatchResult): String = tokens.filter { it.first.first in found.range }.map { it.second }.distinct().joinToString(" ") { originals[it] }

        /** What is left that means something, as the person wrote it. */
        fun words(): String {
            val left = tokens.filter { (range, _) -> text.substring(range).let { '|' !in it && it !in FILLER } }.map { it.second }.distinct()
            return left.joinToString(" ") { originals[it].trim { c -> !c.isLetterOrDigit() } }.trim()
        }
    }

    private companion object {
        const val MOST_WORDS = 60
        const val MOST = 9_999_999
        const val UNITS = "dagen|dag|days?|jours?|tagen?|tage|weken|week|weeks|semaines?|wochen?|maanden|maand|months?|mois|monate?n?|jaren|jaar|years?|ans?|annees?|jahre?n?"
        const val DAYS = "maandag\\w*|dinsdag\\w*|woensdag\\w*|donderdag\\w*|vrijdag\\w*|zaterdag\\w*|zondag\\w*|mondays?|tuesdays?|wednesdays?|thursdays?|fridays?|saturdays?|sundays?|lundis?|mardis?|mercredis?|jeudis?|vendredis?|samedis?|dimanches?|montags?|dienstags?|mittwochs?|donnerstags?|freitags?|samstags?|sonntags?"
        const val WEEKEND = "weekends?|week ends?|wochenenden?"
        val WEEKDAYS = listOf("maandag|monday|lundi|montag", "dinsdag|tuesday|mardi|dienstag", "woensdag|wednesday|mercredi|mittwoch", "donderdag|thursday|jeudi|donnerstag", "vrijdag|friday|vendredi|freitag", "zaterdag|saturday|samedi|samstag", "zondag|sunday|dimanche|sonntag")

        const val SECONDS = "seconden?|seconds?|secondes?|sec|sekunden?"

        /** Amounts of something that nobody counts one by one. */
        const val MEASURED = "liters?|litres?|l|cl|ml|km|kilometers?|kilometres?|kilometern?|m|meters?|metres?|kg|kilos?|gram|grams|grammes?|gramm|g|kcal|calorie\\w*|kalorien|euros?|procent|percent"
        val SPORT = Regex("\\b(?:sport\\w*|train\\w*|workouts?|work out|working out|gym\\w*|fitness\\w*|entrain\\w*|seances?|trainier\\w*)\\b")
        val MOVES = Regex("\\b(?:beweg\\w*|beweeg\\w*|sport\\w*|train\\w*|wandel\\w*|fiets\\w*|lopen|loop|hardlo\\w*|zwem\\w*|move|moving|movement|exercis\\w*|walk\\w*|run\\w*|cycl\\w*|bik\\w*|swim\\w*|workouts?|work out|boug\\w*|mouvement|march\\w*|cour\\w*|velo|nag\\w*|entrain\\w*|lauf\\w*|gehen|spazier\\w*|radfahr\\w*|schwimm\\w*|yoga|dans\\w*|danc\\w*)\\b")
        val NEVER = Regex("\\b(?:niet|geen|not|no|never|nooit|pas de|sans|nicht|kein\\w*)\\b")

        val NUMBERS = (
            "een:1 één:1 one:1 un:1 une:1 ein:1 eine:1 einen:1 einem:1 einer:1 eins:1 twee:2 two:2 deux:2 zwei:2 drie:3 three:3 trois:3 drei:3 vier:4 four:4 quatre:4 vijf:5 five:5 cinq:5 funf:5 " +
                "zes:6 six:6 sechs:6 zeven:7 seven:7 sept:7 sieben:7 acht:8 eight:8 huit:8 negen:9 nine:9 neuf:9 neun:9 tien:10 ten:10 dix:10 zehn:10 elf:11 eleven:11 onze:11 twaalf:12 twelve:12 douze:12 zwolf:12 " +
                "vijftien:15 fifteen:15 quinze:15 funfzehn:15 twintig:20 twenty:20 vingt:20 zwanzig:20 dertig:30 thirty:30 trente:30 dreissig:30 veertig:40 forty:40 quarante:40 vierzig:40 vijftig:50 fifty:50 cinquante:50 funfzig:50 " +
                "honderd:100 hundred:100 cent:100 hundert:100 duizend:1000 thousand:1000 mille:1000 tausend:1000 tienduizend:10000 zehntausend:10000"
            ).split(' ').associate { it.substringBefore(':') to it.substringAfter(':') }

        val FILLER = (
            "ik wil wilt willen graag zou zouden we wij gaan ga doe doen doet maak maken eens de het een 1 1e van voor met en dat die dit waarbij waar waarin je jij jullie u kan kunt kunnen aub alsjeblieft challenge uitdaging uitdagingen keer maal x als er is zijn dan om te telkens steeds bij aan op in elke elk mij me mijn lang dus ook nog moet moeten samen iedereen " +
                "i i m want would like to let s lets us do make create please challenge the a an of for with and that which where you your my me each every time times is are then so be day by at on in should must we ll together everyone " +
                "je j veux voudrais aimerais on nous faire fais fait fasse cree creer defi un une le la les l de des du d pour avec et que qui ou tu ton mon ma mes fois a au aux en par est sont puis il faut s te plait ensemble " +
                "ich mochte will wollen wir lass uns mach mache machen erstelle bitte eine ein einen einem der die das den dem von fur mit und dass wo du dein mein meine mal jeweils immer soll sollen ist sind dann zu zum zur an im am auf herausforderung zusammen"
            ).split(' ').toSet()
    }
}
