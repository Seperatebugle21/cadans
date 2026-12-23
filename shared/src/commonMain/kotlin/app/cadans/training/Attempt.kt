package app.cadans.training

import app.cadans.social.Move
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

/** One try to do as many as possible in one go, or to hold on as long as possible. */
@Serializable
data class Attempt(
    val id: String,
    val move: Move,
    /** How many times, or how many seconds when the [move] is held. */
    val value: Int,
    val day: LocalDate,
    val atMs: Long,
    /** Counted by the camera and not filled in. */
    val byCamera: Boolean = false,
)

/** The record of one exercise, with every try that led to it, newest first. */
data class Best(val move: Move, val exerciseId: String, val best: Attempt?, val attempts: List<Attempt>) {
    /** How the camera counts it, or null for something that is held. */
    val counted: CountedMove? get() = when (move) {
        Move.PushUps -> CountedMove.PushUp
        Move.Squats -> CountedMove.Squat
        Move.PullUps -> CountedMove.Elbow
        else -> null
    }
}
