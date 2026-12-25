package app.cadans

import app.cadans.health.NightJudge
import app.cadans.health.NightLine
import app.cadans.health.NightNote
import app.cadans.health.NightRemark
import app.cadans.health.Nights
import app.cadans.health.Phase
import app.cadans.health.PhaseSpan
import app.cadans.health.Rating
import app.cadans.health.Signal
import app.cadans.health.SignalReading
import app.cadans.health.Vital
import app.cadans.health.VitalState
import app.cadans.model.DataSource
import app.cadans.model.NightVitals
import app.cadans.model.SleepNight
import app.cadans.store.Days
import app.cadans.store.Now
import app.cadans.text.Texts
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NightTest {
    private val minute = 60_000L

    /** 23:00 on a clock of ten minutes. */
    private val start = 1_765_494_000_000L
    private val end = start + 480 * minute
    private val today = LocalDate(2025, 12, 12)

    private fun span(phase: Phase, from: Int, to: Int, seconds: Int = 0) = PhaseSpan(phase, start + from * minute + seconds * 1000L, start + to * minute + seconds * 1000L)
    private fun night(phases: String? = null, vitals: NightVitals? = null, asleep: Int = 440, day: LocalDate = today) =
        SleepNight("n", day, start, end, asleep, 80, 100, 260, 40, DataSource.HealthKit, "x", phases, vitals)

    @Test
    fun phasesAreKeptInAFewLetters() {
        val spans = listOf(span(Phase.Light, 0, 24), span(Phase.Deep, 24, 59), span(Phase.Awake, 70, 73), span(Phase.Rem, 73, 95))
        assertEquals("L24D35G11A3R22", Nights.write(spans.shuffled(), start))
        assertEquals(spans, Nights.read(night("L24D35G11A3R22")))
        assertEquals("L20D15", Nights.write(listOf(span(Phase.Light, 0, 12), span(Phase.Light, 12, 20), span(Phase.Deep, 15, 35)), start), "What overlaps counts once")
        assertNull(Nights.write(listOf(span(Phase.Light, 0, 200), span(Phase.Awake, 200, 210)), start), "Asleep or awake alone are no phases")
        assertNull(Nights.write(emptyList(), start))
        // Thirty seconds more in every piece may not make the night an hour longer.
        val halves = List(100) { PhaseSpan(if (it % 2 == 0) Phase.Light else Phase.Rem, start + it * 150_000L, start + (it + 1) * 150_000L) }
        assertEquals(250, Nights.read(night(Nights.write(halves, start))).sumOf { it.minutes })
        // A letter that this version does not know is a gap, and nonsense is nothing.
        assertEquals(listOf(span(Phase.Rem, 10, 15)), Nights.read(night("X10R5")))
        assertTrue(Nights.read(night("hello 12")).isEmpty() && Nights.read(night(null)).isEmpty())
    }

    private fun reading(signal: Signal, at: Int, value: Double) = SignalReading(signal, start + at * minute, value)

    @Test
    fun whatWasMeasuredBelongsToTheNightItWasMeasuredIn() {
        val found = assertNotNull(
            Nights.vitals(
                start + 5 * minute, end,
                listOf(
                    reading(Signal.Heart, 0, 60.0), reading(Signal.Heart, 12, 50.0), reading(Signal.Heart, 18, 53.0), reading(Signal.Heart, 480, 58.0), reading(Signal.Heart, -30, 120.0), reading(Signal.Heart, 30, 900.0),
                    reading(Signal.Breathing, 60, 14.0), reading(Signal.Breathing, 90, 15.0), reading(Signal.Breathing, 700, 30.0),
                    reading(Signal.Oxygen, 60, 97.0), reading(Signal.Oxygen, 61, 93.0), reading(Signal.Variability, 60, 61.0), reading(Signal.Temperature, 240, 34.56),
                ),
            ),
        )
        assertEquals(listOf(60, 52, 0), found.heart.take(3))
        assertEquals(49, found.heart.size)
        assertEquals(58, found.heart.last())
        assertEquals(NightVitals(found.heart, 61.0, 14.5, 95.0, 93.0, 34.56), found)
        assertNull(Nights.vitals(start, end, listOf(reading(Signal.Oxygen, 900, 97.0))))
    }

    private val past = List(14) { night(vitals = NightVitals(listOf(54, 50 + it % 3, 56), 60.0 + it % 5, 14.5, 96.0, 92.0, 34.5), asleep = 430 + it, day = Days.shift(today, -1 - it)) }

    @Test
    fun aNightIsComparedWithTheSamePerson() {
        val now = night("A5L30D30A4L20R25A2R10L30A10", NightVitals(listOf(62, 58, 0, 60), 48.0, 14.7, 96.0, 90.0, 35.2))
        val report = Nights.report(now, past, 480)
        assertEquals(2, report.timesAwake, "Lying awake at both ends is not waking up")
        assertEquals(480 to 437, report.minutes to report.usualMinutes)
        assertEquals(1.0, report.parts.sumOf { it.share }, 1e-9)
        assertEquals(listOf(Phase.Awake, Phase.Rem, Phase.Light, Phase.Deep), report.parts.map { it.phase })
        assertEquals(
            mapOf(Vital.HeartAverage to VitalState.Higher, Vital.HeartLow to VitalState.Higher, Vital.Variability to VitalState.Lower, Vital.Breathing to VitalState.Usual, Vital.Oxygen to VitalState.Usual, Vital.Temperature to VitalState.Higher),
            report.vitals.associate { it.vital to it.state },
        )
        assertEquals(listOf(62, 58, null, 60), report.heart.map { it.beats })
        assertEquals(58, report.heartAt(start + 15 * minute))
        assertEquals(Phase.Deep, report.spanAt(start + 40 * minute)?.phase)
        assertNull(report.spanAt(end + minute))
        val few = Nights.report(now, past.take(3), 480)
        assertTrue(few.vitals.all { it.state == null } && few.usualMinutes == null, "Three nights do not say what is usual")
        val typed = Nights.report(SleepNight("m", today, start, end, 480), past, 480)
        assertTrue(typed.spans.isEmpty() && typed.vitals.isEmpty() && typed.heart.isEmpty() && typed.parts.isEmpty() && typed.timesAwake == null)
    }

    @Test
    fun aNightReadsWell() {
        val clock = object : Now {
            override fun ms() = end
            override fun zone() = TimeZone.UTC
        }
        val nl = Texts("nl", clock)
        val report = Nights.report(night("L30D30R25", NightVitals(listOf(62, 58, 0, 60, 0, 0, 60, 60), 48.0, 14.7, 96.0, 90.0, 35.2)), past, 480)
        assertEquals("Afgelopen nacht", nl.nightOf(today))
        assertEquals("Gisteren", nl.nightOf(Days.shift(today, -1)))
        assertEquals("30 min", nl.duration(report.spans[1].minutes))
        assertEquals("23:30 – 0:00 · 30 min", nl.at(report.spans[1], report))
        assertEquals("0:00 – 0:25 · 25 min · 60 bpm", nl.at(report.spans[2], report))
        assertEquals("17% · gewoonlijk 1 u 20 min", nl.about(report.parts.last()))
        val shown = report.vitals.associate { it.vital to "${nl.of(it.vital)} ${nl.vital(it.vital, it.value)} ${nl.about(it, report)}" }
        assertEquals("Ademhaling 14,7 /min Zoals gewoonlijk (14 tot 15)", shown[Vital.Breathing])
        assertEquals("Zuurstof in het bloed 96% Zoals gewoonlijk (95 tot 97) · laagste 90%", shown[Vital.Oxygen])
        assertEquals("Huidtemperatuur 35,2 °C Hoger dan gewoonlijk (34,3 tot 34,7)", shown[Vital.Temperature])
        assertEquals(listOf("Lengte van de nacht" to "8 u", "Deel daarvan geslapen" to "92%", "Keer wakker geworden" to "0", "Slaap je gewoonlijk" to "7 u 17 min"), nl.figures(report))
        for (language in listOf("en", "nl", "fr", "de")) Texts(language, clock).let { t -> report.vitals.forEach { assertTrue('{' !in "${t.of(it.vital)}${t.vital(it.vital, it.value)}${t.about(it, report)}") } }
    }

    /** The clock of this person is UTC. */
    private fun judge(night: SleepNight, before: List<SleepNight> = past, goal: Int = 480) =
        NightJudge.judge(Nights.report(night, before, goal), before) { ((it / minute) % 1440).toInt() }

    @Test
    fun theCoachSaysInAFewLinesHowANightWas() {
        val usual = NightVitals(listOf(54, 51, 56), 62.0, 14.5, 96.0, 92.0, 34.5)
        judge(night("L30D45L30R50L30D35L60R50L150", usual, 470)).let {
            assertEquals(Rating.Good, it.rating)
            assertEquals(NightRemark.Enough, it.lines.first().kind)
            assertTrue(it.lines.none { line -> line.kind in setOf(NightRemark.BedAt, NightRemark.Calm, NightRemark.EasyDay) }, "A good night needs no advice")
        }
        // Half past one instead of eleven o'clock.
        assertEquals(
            NightNote(Rating.Poor, false, listOf(NightLine(NightRemark.Short, 330.0, 150.0), NightLine(NightRemark.LateToBed, 150.0), NightLine(NightRemark.BedAt, 22 * 60 + 45.0))),
            judge(night(asleep = 330).copy(startMs = start + 150 * minute)),
        )
        judge(night("L60A30D60R60L80A35R40L115", usual, 440).copy(awakeMinutes = 65)).let {
            assertEquals(Rating.Fair to true, it.rating to it.restless)
            assertEquals(listOf(NightRemark.Almost, NightRemark.Restless, NightRemark.Calm), it.lines.map { line -> line.kind })
        }
        judge(night(vitals = NightVitals(listOf(64, 60, 66), 62.0, 14.5, 96.0, 92.0, 34.5), asleep = 470)).let {
            assertEquals(Rating.Fair, it.rating)
            assertEquals(listOf(NightRemark.Enough, NightRemark.HeartHigh, NightRemark.EasyDay), it.lines.map { line -> line.kind })
        }
    }

    @Test
    fun aFirstNightIsNotComparedWithAnything() {
        val first = judge(night(vitals = NightVitals(listOf(90, 88), 20.0, 14.5, 96.0, 92.0, 34.5), asleep = 460).copy(awakeMinutes = 20), emptyList())
        assertEquals(NightNote(Rating.Good, false, listOf(NightLine(NightRemark.Enough, 460.0))), first)
        // Somebody who works at night hears that it was short, but not that midnight is the time to go to bed.
        val byDay = night(asleep = 300).copy(startMs = start + 600 * minute, endMs = start + 960 * minute, awakeMinutes = 20)
        assertEquals(listOf(NightRemark.Short), judge(byDay, emptyList()).lines.map { it.kind })
    }

    @Test
    fun everyWordAboutANightIsThereInFourLanguages() {
        val clock = object : Now {
            override fun ms() = end
            override fun zone() = TimeZone.UTC
        }
        for (language in listOf("en", "nl", "fr", "de")) {
            val t = Texts(language, clock)
            for (kind in NightRemark.entries) t.about(NightLine(kind, 75.0, 60.0)).let { assertTrue(it.length > 5 && '{' !in it, "$language $kind: $it") }
            for (rating in Rating.entries) for (restless in listOf(true, false)) assertTrue(t.title(NightNote(rating, restless, emptyList())).length > 3)
        }
        assertEquals("Lig vanavond rond 22:45 in bed om je doel te halen.", Texts("nl", clock).about(NightLine(NightRemark.BedAt, 22 * 60 + 45.0)))
    }
}
