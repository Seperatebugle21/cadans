package app.cadans.training

import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

/** A weight that somebody lifted and wrote down, apart from a training. */
@Serializable
data class Lift(
    val id: String,
    val exerciseId: String,
    val name: String,
    val kg: Double,
    val reps: Int = 1,
    val day: LocalDate,
    val atMs: Long,
)

/** A weight on one day. [id] is null when it comes from a training, because then it changes there. */
data class LiftMark(val id: String?, val kg: Double, val reps: Int, val day: LocalDate, val atMs: Long) {
    /** What this says about one repetition, or null when it was one, or too many to tell. */
    val estimatedMax: Double? get() = if (reps < 2) null else Strength.estimatedMax(kg, reps)
}

/** The heaviest weight of one exercise, with everything that led to it, newest first. */
data class LiftBest(val exerciseId: String, val name: String, val marks: List<LiftMark>) {
    /** Who lifts as much again has not lost the day on which it was done first. */
    val best: LiftMark? = marks.sortedBy { it.atMs }.maxWithOrNull(compareBy<LiftMark> { it.kg }.thenBy { it.reps })

    /** Whether one of them was written down by hand. */
    val written: Boolean get() = marks.any { it.id != null }
}
