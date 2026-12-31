package app.cadans.text

import app.cadans.app.ExerciseChart
import app.cadans.app.ExerciseTrend
import app.cadans.app.GirthLine
import app.cadans.app.LogLine
import app.cadans.app.Measured
import app.cadans.app.RecordCard
import app.cadans.app.RecordMark
import app.cadans.app.RoutineFit
import app.cadans.model.Girth
import app.cadans.model.SetEntry
import app.cadans.training.MusclePart
import app.cadans.training.MuscleWork
import app.cadans.training.PersonalRecord
import app.cadans.training.RecordKind
import kotlin.math.abs
import kotlin.math.roundToInt

// The parameters have their own names, because on the iPhone functions with the same name are told apart by them.

fun Texts.cm(value: Double): String = "${number(value, 1)} cm"

/** What broke, for the party: "Bench press 82,5 kg, was 80 kg". */
fun Texts.cheer(records: List<PersonalRecord>): String = records.take(3).joinToString("\n") { r -> listOfNotNull("${r.name}: ${record(r)}", recordBefore(r)).joinToString(", ") }

fun Texts.cheer(card: RecordCard): String = listOfNotNull(card.name, score(card)).joinToString(": ") + (card.reps?.takeIf { card.kind == RecordKind.HeaviestWeight && it > 1 }?.let { " × $it" }.orEmpty())

/** Where one time comes from. */
fun Texts.source(mark: RecordMark): String = this[if (mark.workoutId != null) T.LiftTrained else if (mark.byCamera) T.BestByCamera else T.RecordWritten]

/** "3 × 8 · 60 kg", or "8, 8, 6 · 60 kg" when the sets are not the same. */
fun Texts.about(entry: LogLine): String {
    if (!entry.complete) return this[T.LogFill]
    val counts = entry.sets.map { entry.count(it) ?: 0 }
    fun much(count: Int) = if (entry.timed) held(count) else "$count"
    val same = counts.distinct().singleOrNull()
    val weights = entry.sets.map { it.weightKg ?: 0.0 }.distinct()
    val kg = if (weights.size == 1) weights.first().takeIf { it > 0 }?.let(::kg) else "${number(weights.min(), 2)}–${kg(weights.max())}"
    return listOfNotNull(if (same != null) "${counts.size} × ${much(same)}" else counts.joinToString { much(it) }, kg).joinToString(" · ")
}

/** "7,5 sets · 2.400 kg getild · zwaarste 80 × 8". */
fun Texts.about(work: MuscleWork): String = if (work.pointed) this[T.LogPointed] else listOfNotNull(
    work.sets.takeIf { it > 0 }?.let(::count), work.minutes.takeIf { it > 0 }?.let(::duration), work.kg.takeIf { it > 0 }?.let { with(T.Map_Lifted, kg(it.roundToInt().toDouble())) }, work.top?.takeIf { (it.weightKg ?: 0.0) > 0 }?.let { with(T.Map_Top, top(it)) },
    work.effort?.let { with(T.EffortValue, it) },
).joinToString(" · ")

fun Texts.name(part: MusclePart): String = if (part.helps) with(T.Map_Helps, part.name) else part.name

/** "4 sets · 80 kg × 8". What only helps has just its sets. */
fun Texts.about(exercise: MusclePart): String = listOfNotNull(exercise.sets.takeIf { it > 0 }?.let(::count), exercise.minutes.takeIf { it > 0 }?.let(::duration), exercise.top?.let(::top)).joinToString(" · ").ifEmpty { this[T.LogPointed] }

private fun Texts.count(sets: Double): String = if (sets == 1.0) this[T.OneSet] else with(T.SetCount, number(sets, 1))

private fun Texts.top(set: SetEntry): String {
    val kg = set.weightKg?.takeIf { it > 0 }?.let(::kg)
    val reps = set.reps
    return if (kg != null && reps != null) "$kg × $reps" else listOfNotNull(kg, reps?.let { with(T.RepsCount, it) }, set.seconds?.let(::held)).joinToString(" · ")
}

fun Texts.about(fit: RoutineFit): String = if (fit.ready) this[T.Train_Fits] else with(T.Train_NotYet, and(fit.tired.take(3).map { within(of(it)) }))

/** The number of a record, large: "100 kg", "42" or "1:35". */
fun Texts.score(card: RecordCard): String? = if (card.day == null) null else when (card.kind) {
    RecordKind.HeaviestWeight, RecordKind.EstimatedMax -> kg((card.value * 10).roundToInt() / 10.0)
    RecordKind.MostReps -> number(card.value)
    RecordKind.LongestHold -> clock(card.value.roundToInt())
}

/** What stands below that number: how many times for a weight, and when. */
fun Texts.about(card: RecordCard): String =
    card.day?.let { day -> listOfNotNull(card.reps?.takeIf { card.kind == RecordKind.HeaviestWeight && it > 1 }?.let { "× $it" }, date(day)).joinToString(" · ") } ?: this[T.BestNone]

fun Texts.mark(mark: RecordMark): String = listOfNotNull(mark.kg?.let(::kg), if (mark.timed) held(mark.count) else if (mark.kg == null) with(T.RepsCount, mark.count) else null).joinToString(" · ").let { if (mark.kg != null && !mark.timed && mark.count > 1) "$it × ${mark.count}" else it }

/** "82,5 kg", "12 herhalingen" or "1:35". */
fun Texts.measured(measure: Measured, value: Double): String = when (measure) {
    Measured.Weight -> kg(value)
    Measured.Volume -> "${number(value)} kg"
    Measured.Reps, Measured.Total -> with(T.RepsCount, number(value))
    Measured.Seconds -> held(value.roundToInt())
}

fun Measured.scale(): ChartScale = when (this) {
    Measured.Weight -> ChartScale.Tenths
    Measured.Seconds -> ChartScale.Seconds
    Measured.Reps, Measured.Volume, Measured.Total -> ChartScale.Whole
}

/** "+12%" or "−3%". */
fun Texts.change(percent: Double): String = percent.roundToInt().let { if (it == 0) percent(0.0) else "${if (it > 0) "+" else "−"}${percent(abs(it).toDouble())}" }

/** "+12% sinds 3 okt." under a chart, or null when there is too little to compare. */
fun Texts.change(chart: ExerciseChart): String? = chart.change?.let { with(T.ChartChange, change(it), date(chart.steps.first().day)) }

fun Texts.goal(chart: ExerciseChart): String? = chart.goal?.let { with(T.ChartGoal, measured(chart.measure, it)) }

/** The newest value of an exercise with how much it changed, for a screen reader and next to the small line. */
fun Texts.about(trend: ExerciseTrend): String = listOfNotNull(measured(trend.measure, trend.values.last()), this[T.RecordPinned].takeIf { trend.pinned }).joinToString(" · ")

fun Texts.about(girths: GirthLine): String {
    val latest = girths.latest ?: return this[T.GirthNone]
    val change = girths.change?.takeIf { abs(it) >= 0.05 }?.let { "${if (it > 0) "+" else "−"}${cm(abs(it))}" }
    return listOfNotNull(relative(latest.day), change).joinToString(" · ")
}

fun Texts.about(girth: Girth): String = "${of(girth.spot)}: ${cm(girth.cm)}"
