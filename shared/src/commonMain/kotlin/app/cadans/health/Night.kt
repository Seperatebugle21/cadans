package app.cadans.health

import app.cadans.model.NightVitals
import app.cadans.model.SleepNight
import kotlin.math.roundToInt

/** From awake to deep, which is also the order from top to bottom in the drawing of a night. */
enum class Phase(internal val letter: Char) { Awake('A'), Rem('R'), Light('L'), Deep('D') }

data class PhaseSpan(val phase: Phase, val startMs: Long, val endMs: Long) {
    val minutes: Int get() = ((endMs - startMs) / MINUTE_MS.toDouble()).roundToInt()
}

/** What a watch measures at night. [sensible] keeps out what no body does. */
enum class Signal(internal val sensible: ClosedFloatingPointRange<Double>) {
    /** Beats per minute. */
    Heart(25.0..220.0),

    /** Milliseconds. */
    Variability(1.0..400.0),

    /** Breaths per minute. */
    Breathing(4.0..60.0),

    /** Per cent. */
    Oxygen(50.0..100.0),

    /** Degrees Celsius. */
    Temperature(20.0..43.0),
}

data class SignalReading(val signal: Signal, val atMs: Long, val value: Double)

/** [room] is the least that a value may differ from the average and still be usual. Otherwise a steady sleeper would hear about every small change. */
enum class Vital(internal val room: Double) {
    HeartAverage(2.0), HeartLow(2.0), Variability(5.0), Breathing(0.5), Oxygen(1.0), Temperature(0.2),
}

enum class VitalState { Lower, Usual, Higher }

/** [low] and [high] are where this value is on most nights of this person, once there are enough of them. */
data class VitalSign(val vital: Vital, val value: Double, val low: Double? = null, val high: Double? = null) {
    val state: VitalState? get() = if (low == null || high == null) null else if (value < low) VitalState.Lower else if (value > high) VitalState.Higher else VitalState.Usual
}

/** [share] is a part of the whole night. [usualMinutes] is the average of the weeks before. */
data class PhasePart(val phase: Phase, val minutes: Int, val share: Double, val usualMinutes: Int?)

/** The heart rate in ten minutes. Without a value nothing was measured. */
data class HeartPoint(val atMs: Long, val beats: Int?)

data class NightReport(
    val night: SleepNight,
    val spans: List<PhaseSpan>,
    val parts: List<PhasePart>,
    /** How often this person woke up between falling asleep and the end. Null without phases. */
    val timesAwake: Int?,
    val heart: List<HeartPoint>,
    val vitals: List<VitalSign>,
    val goalMinutes: Int,
    val usualMinutes: Int?,
) {
    /** From the first to the last moment. */
    val minutes: Int get() = ((night.endMs - night.startMs) / MINUTE_MS).toInt()
    val asleepShare: Double get() = if (minutes > 0) (night.asleepMinutes.toDouble() / minutes).coerceIn(0.0, 1.0) else 0.0

    fun spanAt(ms: Long): PhaseSpan? = spans.firstOrNull { ms >= it.startMs && ms < it.endMs }
    fun heartAt(ms: Long): Int? = heart.lastOrNull { it.atMs <= ms }?.takeIf { ms < it.atMs + SLOT_MS }?.beats
}

/** Everything about one night. It compares with the same person, never with other people. */
object Nights {
    /** Four weeks, like the recovery. */
    const val BASELINE_DAYS = Recovery.BASELINE_DAYS
    private const val GAP = 'G'

    /** How many deviations from the average still count as usual. That is about nine out of ten nights. */
    private const val DEVIATIONS = 1.5

    /** Writes phases for [SleepNight.phases]. Two devices or odd pieces can overlap: then the first one counts. */
    fun write(spans: List<PhaseSpan>, startMs: Long): String? {
        // Counted from the start of the night, so that rounding does not add up.
        fun minute(ms: Long) = ((ms - startMs) / MINUTE_MS.toDouble()).roundToInt()
        val parts = mutableListOf<Pair<Char, Int>>()
        fun add(letter: Char, minutes: Int) {
            val last = parts.lastOrNull()
            if (last?.first == letter) parts[parts.lastIndex] = letter to last.second + minutes else parts += letter to minutes
        }
        var at = 0
        spans.sortedBy { it.startMs }.forEach { span ->
            val from = maxOf(minute(span.startMs), at)
            val to = minute(span.endMs)
            if (to <= from) return@forEach
            if (from > at) add(GAP, from - at)
            add(span.phase.letter, to - from)
            at = to
        }
        return parts.joinToString("") { "${it.first}${it.second}" }.takeIf { parts.any { part -> part.first == Phase.Deep.letter || part.first == Phase.Rem.letter } }
    }

    fun read(night: SleepNight): List<PhaseSpan> {
        var at = night.startMs
        return Regex("([A-Z])(\\d{1,4})").findAll(night.phases.orEmpty()).mapNotNull { part ->
            val start = at
            at += part.groupValues[2].toInt() * MINUTE_MS
            Phase.entries.firstOrNull { it.letter == part.groupValues[1].single() }?.let { PhaseSpan(it, start, at) }
        }.toList()
    }

    /** What the readings say about the night from [startMs] to [endMs], or null when none of them belong to it. */
    fun vitals(startMs: Long, endMs: Long, readings: List<SignalReading>): NightVitals? {
        val sound = readings.filter { it.value in it.signal.sensible }.groupBy { it.signal }
        fun during(signal: Signal) = sound[signal].orEmpty().filter { it.atMs in startMs..endMs }.map { it.value }
        fun average(signal: Signal) = during(signal).takeIf { it.isNotEmpty() }?.let { (Statistics.mean(it) * 100).roundToInt() / 100.0 }
        val first = startMs / SLOT_MS
        val count = (endMs / SLOT_MS - first + 1).toInt().coerceIn(0, 200)
        val slots = sound[Signal.Heart].orEmpty().groupBy { it.atMs / SLOT_MS - first }
        val heart = List(count) { slot -> slots[slot.toLong()]?.let { Statistics.mean(it.map { one -> one.value }).roundToInt() } ?: 0 }
        val found = NightVitals(
            heart = if (heart.any { it > 0 }) heart else emptyList(),
            variability = average(Signal.Variability), breathing = average(Signal.Breathing), oxygen = average(Signal.Oxygen),
            oxygenLow = during(Signal.Oxygen).minOrNull(), temperature = average(Signal.Temperature),
        )
        return found.takeIf { it != NightVitals() }
    }

    fun heart(night: SleepNight): List<HeartPoint> =
        night.vitals?.heart.orEmpty().mapIndexed { i, beats -> HeartPoint(maxOf((night.startMs / SLOT_MS + i) * SLOT_MS, night.startMs), beats.takeIf { it > 0 }) }

    private fun value(night: SleepNight, vital: Vital): Double? {
        val vitals = night.vitals ?: return null
        val heart = vitals.heart.filter { it > 0 }
        return when (vital) {
            Vital.HeartAverage -> heart.takeIf { it.isNotEmpty() }?.average()
            Vital.HeartLow -> heart.minOrNull()?.toDouble()
            Vital.Variability -> vitals.variability
            Vital.Breathing -> vitals.breathing
            Vital.Oxygen -> vitals.oxygen
            Vital.Temperature -> vitals.temperature
        }
    }

    private fun minutes(night: SleepNight, phase: Phase): Int? = when (phase) {
        Phase.Awake -> night.awakeMinutes
        Phase.Rem -> night.remMinutes
        Phase.Light -> night.lightMinutes
        Phase.Deep -> night.deepMinutes
    }

    /** [past] are the nights of the weeks before. */
    fun report(night: SleepNight, past: List<SleepNight>, goalMinutes: Int): NightReport {
        val spans = read(night)
        fun usual(values: List<Int>) = values.takeIf { it.size >= Recovery.MIN_BASELINE }?.average()?.roundToInt()
        val known = Phase.entries.mapNotNull { phase -> minutes(night, phase)?.let { phase to it } }
        val whole = known.sumOf { it.second }.coerceAtLeast(1)
        // Lying awake before falling asleep or after waking up is not waking up at night.
        val asleep = spans.dropWhile { it.phase == Phase.Awake }.dropLastWhile { it.phase == Phase.Awake }
        return NightReport(
            night, spans, known.map { (phase, minutes) -> PhasePart(phase, minutes, minutes.toDouble() / whole, usual(past.mapNotNull { minutes(it, phase) })) },
            timesAwake = if (spans.isEmpty()) null else asleep.count { it.phase == Phase.Awake },
            heart = heart(night),
            vitals = Vital.entries.mapNotNull { vital -> value(night, vital)?.let { sign(vital, it, past.mapNotNull { before -> value(before, vital) }) } },
            goalMinutes = goalMinutes, usualMinutes = usual(past.map { it.asleepMinutes }),
        )
    }

    private fun sign(vital: Vital, value: Double, past: List<Double>): VitalSign {
        if (past.size < Recovery.MIN_BASELINE) return VitalSign(vital, value)
        val mean = Statistics.mean(past)
        val room = maxOf(Statistics.deviation(past) * DEVIATIONS, vital.room)
        return VitalSign(vital, value, mean - room, mean + room)
    }
}

private const val MINUTE_MS = 60_000L
private const val SLOT_MS = 10 * MINUTE_MS
