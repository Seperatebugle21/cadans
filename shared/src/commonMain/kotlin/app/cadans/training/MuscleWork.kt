package app.cadans.training

import app.cadans.model.Muscle
import app.cadans.model.SetEntry
import kotlinx.datetime.LocalDate

/** How much a muscle did, for its colour on the map. */
enum class WorkLevel { Light, Solid, Heavy }

/** What one exercise did for a muscle. When it only [helps], its sets count half. An activity such as cycling has [minutes] instead of sets. */
data class MusclePart(val name: String, val sets: Double, val minutes: Int, val kg: Double, val top: SetEntry?, val helps: Boolean)

/** What one muscle did on a day or in a few weeks. */
data class MuscleWork(
    val muscle: Muscle,
    /** Hard sets. Those of an exercise in which the muscle only helps count half. */
    val sets: Double,
    /** In activities such as running and cycling. */
    val minutes: Int,
    /** Lifted in the exercises that are meant for this muscle. */
    val kg: Double,
    /** The heaviest set of those exercises. */
    val top: SetEntry?,
    /** How hard the trainings were on average, from 1 to 10, or null when nobody said so. */
    val effort: Int?,
    val parts: List<MusclePart>,
    val last: LocalDate,
    val level: WorkLevel,
    /** Whether somebody only pointed at it, so that nobody knows how much it was. */
    val pointed: Boolean,
)
