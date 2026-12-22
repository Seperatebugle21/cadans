package app.cadans.model

import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

@Serializable
enum class MilestoneKind { Weight, Lift, Distance }

/** Something with a number to reach, and a last day if the user wants one. Weights are in kg, distances in metres. */
@Serializable
data class Milestone(
    val id: String,
    val kind: MilestoneKind,
    val target: Double,
    val setOn: LocalDate,
    /** Where it began. Null when nothing was measured yet. */
    val start: Double? = null,
    val by: LocalDate? = null,
    val exerciseId: String? = null,
    val exerciseName: String? = null,
    val activity: ActivityType? = null,
)
