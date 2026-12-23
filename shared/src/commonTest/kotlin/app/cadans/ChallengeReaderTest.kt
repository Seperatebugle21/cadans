package app.cadans

import app.cadans.social.ChallengeDraft
import app.cadans.social.ChallengeMode
import app.cadans.social.ChallengeReader
import app.cadans.social.Growth
import app.cadans.social.Measure
import app.cadans.social.Period
import app.cadans.social.Person
import app.cadans.social.ProofRule
import app.cadans.social.Reading
import app.cadans.social.Wish
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChallengeReaderTest {
    // A Wednesday
    private val today = LocalDate(2026, 3, 11)
    private val friends = listOf(Person("1", "Bram"), Person("2", "Cléo"))

    private fun reader(minor: Boolean = false, timed: Boolean = true) = ChallengeReader(today, minor, timed, friends) { move, _ -> move.name }
    private fun read(text: String, minor: Boolean = false): Reading = assertNotNull(reader(minor).read(text), text)

    private fun ChallengeDraft.short(): String = listOfNotNull(
        measure.name, mode.name.takeIf { mode != ChallengeMode.Each }, target.toString(), "/$period", "x$periods", what.takeIf { it.isNotEmpty() },
        growth?.let { "+${it.step}" + (if (it.every > 1) "/${it.every}" else "") + (it.top?.let { t -> "<$t" } ?: "") },
        restDays.takeIf { it.isNotEmpty() }?.sorted()?.joinToString(",", "rest "),
        people.takeIf { it.isNotEmpty() }?.sorted()?.joinToString(",", "with "),
        starts.takeIf { it != today }?.toString(), proof.name.takeIf { proof != ProofRule.None }, misses?.let { "misses $it" },
    ).joinToString(" ")

    private fun check(expected: String, vararg sentences: String) {
        val wrong = sentences.mapNotNull { text -> reader().read(text)?.draft?.short().takeIf { it != expected }?.let { "$text -> $it" } ?: text.takeIf { reader().read(it) == null }?.let { "$it -> not understood" } }
        assertTrue(wrong.isEmpty(), "expected $expected\n" + wrong.joinToString("\n"))
    }

    @Test
    fun oneMoreEveryDay() {
        check(
            "Reps 1 /Day x365 PushUps +1",
            "Een jaar lang elke dag 1 push-up meer", "elke dag een push up meer voor een jaar", "voor een jaar lang elke dag 1 push up meer doen dus op dag 1 1 push up en dag 20 20 push ups",
            "Ik wil een jaar lang elke dag één opdrukoefening extra doen", "One more push-up every day for a year", "a year of push-ups, every day 1 more", "Une pompe de plus chaque jour pendant un an",
            "Ein Jahr lang jeden Tag 1 Liegestütz mehr", "op dag 1 1 push-up en op dag 20 20 push-ups, een heel jaar", "Je veux faire une pompe de plus tous les jours pendant 1 an",
        )
        check("Reps 10 /Day x30 Squats +5", "Begin met 10 squats en elke dag 5 meer, 30 dagen lang", "start with 10 squats and add 5 every day for 30 days", "commence par 10 squats et ajoute 5 chaque jour pendant 30 jours", "Beginne mit 10 Kniebeugen und jeden Tag 5 mehr, 30 Tage lang")
        check("Reps 20 /Day x56 SitUps +5/7", "20 sit-ups per dag, elke week 5 meer, 8 weken lang", "20 sit-ups a day and 5 more every week for 8 weeks")
        check("Reps 5 /Day x31 PullUps +1/2", "van 5 naar 20 pull-ups in een maand", "from 5 to 20 pull ups in a month")
        check("Steps 5000 /Day x31 +500<10000", "elke dag 500 stappen meer, begin met 5000 tot 10.000, een maand lang")
    }

    @Test
    fun theSameEveryDay() {
        check("Reps 50 /Day x30 Squats", "50 squats per dag voor 30 dagen", "30 dagen lang 50 squats per dag", "50 squats a day for 30 days", "vijftig kniebuigingen elke dag, 30 dagen", "50 squats par jour pendant 30 jours", "30 Tage lang 50 Kniebeugen am Tag")
        check("Reps 100 /Day x90 PushUps", "elke dag 100 push-ups, 90 dagen lang", "honderd pompes par jour pendant 90 jours")
        check("Steps 10000 /Day x30", "10.000 stappen per dag", "10k steps a day", "tienduizend stappen elke dag", "10 000 pas par jour", "jeden Tag 10.000 Schritte")
        check("Minutes 30 /Day x30 rest 7", "elke dag 30 minuten wandelen", "walk 30 minutes every day", "30 minutes de marche par jour", "jeden Tag 30 Minuten spazieren")
        check("Workouts 3 /Week x8", "3 keer per week trainen, 8 weken lang", "work out 3 times a week for 8 weeks", "3x per week sporten gedurende 8 weken", "s'entraîner 3 fois par semaine pendant 8 semaines", "8 Wochen lang 3 mal pro Woche trainieren")
        check("Done 1 /Day x30 Geen suiker", "geen suiker elke dag", "geen suiker, elke dag")
        check("Done 1 /Day x30 2 liter water drinken", "elke dag 2 liter water drinken", "30 dagen lang 2 liter water drinken")
        check("Done 1 /Day x14 Mediteren", "2 weken lang elke dag mediteren", "elke dag mediteren voor 14 dagen")
        check("Done 4 /Week x4 Lezen", "4 keer per week lezen, 4 weken")
    }

    @Test
    fun whatIsHeldCountsInSeconds() {
        check("Seconds 60 /Day x30 Plank", "elke dag 1 minuut planken", "60 seconds plank every day", "jeden Tag 60 Sekunden Plank", "une minute de gainage par jour", "elke dag een minuut planken", "plank 60 per dag", "60sec planken per dag")
        check("Seconds 90 /Day x14 WallSit", "2 weken lang elke dag 90 seconden wall sit", "90 seconds wall sit a day for 2 weeks", "90 secondes de chaise au mur par jour pendant 2 semaines", "2 Wochen lang jeden Tag 90 Sekunden Wandsitz")
        check(
            "Seconds 30 /Day x30 Plank +5", "30 dagen lang planken, begin met 30 seconden en elke dag 5 seconden meer", "plank for 30 days, start with 30 seconds and add 5 seconds every day",
            "30 dagen planken, start met 30 seconden, elke dag 5 seconden langer", "gainage pendant 30 jours, commence par 30 secondes et ajoute 5 secondes chaque jour", "30 Tage lang Plank, beginne mit 30 Sekunden und jeden Tag 5 Sekunden mehr",
        )
        check("Seconds 30 /Day x31 Plank +3", "van 30 seconden naar 2 minuten planken in een maand", "from 30 seconds to 2 minutes plank in a month")
        check("Seconds 30 /Day x30 Koud douchen", "elke dag 30 seconden koud douchen")
        check("Seconds 45 /Day x30 Squats", "elke dag 45 seconden squats")
        check("Seconds 300 /Week x8 Plank", "300 seconden planken per week, 8 weken lang")
        // Minutes of something else stay what they were, and so does a time that something has to be done in.
        check("Done 1 /Day x30 10 minuten mediteren", "elke dag 10 minuten mediteren")
        assertEquals(Measure.Done, read("elke dag 50 push-ups in 60 seconden").draft.measure)
        assertTrue(read("elke dag 15 minuten planken").let { it.limited && it.draft.target == 600 })
        assertTrue(read("elke dag 5 minuten planken", minor = true).let { it.limited && it.draft.target == 180 })
        // A server that does not know seconds gets the same number as before.
        val old = reader(timed = false)
        for (text in listOf("elke dag 1 minuut planken", "60 seconds plank every day")) assertEquals("Reps 60 /Day x30 Plank", old.read(text)?.draft?.short(), text)
        assertEquals("Reps 45 /Day x30 Plank", old.read(Wish(Measure.Seconds, "planking", 45, Period.Day, 30))?.draft?.short())
        assertEquals("Seconds 45 /Day x30 Plank", reader().read(Wish(Measure.Reps, "planken", 45, Period.Day, 30))?.draft?.short())
        assertEquals("Seconds 45 /Day x30 Hang", reader().read(Wish(Measure.Seconds, "Hang", 45, Period.Day, 30))?.draft?.short())
    }

    @Test
    fun everythingAroundIt() {
        check("Reps 50 /Day x30 Squats with 1", "50 squats per dag met Bram")
        check("Reps 50 /Day x30 Squats with 1,2", "50 squats per dag met al mijn vrienden", "50 squats a day with Bram and Cleo")
        check("Reps 50 /Day x30 Squats 2026-03-12", "vanaf morgen 50 squats per dag", "50 squats a day starting tomorrow", "50 squats par jour à partir de demain", "ab morgen 50 Kniebeugen pro Tag")
        check("Reps 50 /Day x30 Squats 2026-03-16", "vanaf maandag 50 squats per dag", "volgende week 50 squats per dag", "starting monday 50 squats a day")
        check("Reps 50 /Day x30 Squats", "elke morgen 50 squats", "50 squats every morning")
        check("Reps 50 /Day x30 Squats rest 7", "50 squats per dag behalve op zondag", "50 squats a day except sundays", "50 squats par jour sauf le dimanche", "50 Kniebeugen pro Tag ausser sonntags")
        check("Reps 50 /Day x30 Squats rest 6,7", "50 squats per dag, niet in het weekend", "op weekdagen 50 squats")
        check("Reps 50 /Day x30 Squats Photo", "50 squats per dag met foto als bewijs", "50 squats a day with a photo as proof")
        check("Reps 50 /Day x30 Squats misses 0", "50 squats per dag zonder een dag over te slaan")
        check("Workouts Most 3 /Week x4 with 1,2", "wie traint het meest in 4 weken", "who trains most in 4 weeks")
        check("Steps Together 1000000 /Week x4 with 1,2", "samen 1.000.000 stappen in 4 weken", "samen een miljoen stappen in 4 weken", "together 1,000,000 steps in 4 weeks")
        assertEquals("Reps 50 /Day x296 Squats", read("tot het einde van dit jaar 50 squats per dag").draft.short())
    }

    @Test
    fun staysWithinWhatIsSensible() {
        assertTrue(read("elke dag 5000 push-ups").let { it.limited && it.draft.target == 500 })
        assertTrue(!read("elke dag 50 push-ups").limited)
        val year = "een jaar lang elke dag 1 push-up meer"
        assertEquals(365, read(year).draft.lastGoal)
        assertEquals(150, read(year, minor = true).draft.lastGoal)
        assertTrue(read(year, minor = true).limited)
        assertEquals(ChallengeMode.Each, read("wie doet de meeste stappen", minor = true).draft.mode)
        assertTrue(read("een jaar lang elke dag 10 push-ups meer").let { it.limited && it.draft.lastGoal == 500 })
    }

    @Test
    fun saysWhenItIsNotClear() {
        for (text in listOf("", "   ", "hallo", "?!", "iets leuks", "I want a challenge", "maak een uitdaging voor mij", "12", "5 dagen")) assertNull(reader().read(text), text)
        // Whatever somebody types, nothing breaks.
        for (text in listOf("9999999999999 squats 99999999999 dagen", "elke elke elke dag dag 0 0 0", "van 9 naar 3 squats", "-5 push-ups per dag", "0 push-ups per dag", "||| 5 |||", "op dag 0 0 push-ups en op dag 0 0", "x".repeat(5000))) {
            reader().read(text)?.draft?.let { assertTrue(it.target >= 1 && it.periods in 1..it.period.most, text) }
        }
    }

    @Test
    fun whatAModelReadsIsCheckedToo() {
        val read = assertNotNull(reader().read(Wish(Measure.Reps, "push ups", 1, Period.Day, 9_999, step = 1)))
        assertEquals("PushUps", read.draft.what)
        assertEquals(366, read.draft.periods)
        assertEquals(Growth(1), read.draft.growth)
        assertNull(reader().read(Wish(Measure.Done, " ")))
        assertTrue(assertNotNull(reader().read(Wish(Measure.Steps, goal = 900_000))).let { it.limited && it.draft.target == 25_000 })
    }
}
