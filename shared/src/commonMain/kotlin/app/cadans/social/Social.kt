package app.cadans.social

import kotlinx.datetime.LocalDate
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Everything social that the server lets this person see, as one document. */
@Serializable
data class SocialState(
    val me: SocialMe? = null,
    val moderator: Boolean = false,
    val decisions: List<Decision> = emptyList(),
    val friends: List<Friend> = emptyList(),
    val blocked: List<Person> = emptyList(),
    val moments: List<Moment> = emptyList(),
    val challenges: List<Challenge> = emptyList(),
) {
    /** People who used this person's code and wait for an answer. */
    val asking: List<Friend> get() = friends.filter { it.state == FriendState.Asks }
    val accepted: List<Friend> get() = friends.filter { it.state == FriendState.Friend }
    val waiting: List<Friend> get() = friends.filter { it.state == FriendState.Waiting }
    val invitations: List<Challenge> get() = challenges.filter { !it.joined }
}

@Serializable
data class SocialMe(val id: String, val name: String, val minor: Boolean, val shares: Boolean, val suspended: Boolean = false)

@Serializable
data class Person(val id: String, val name: String)

@Serializable
enum class FriendState {
    @SerialName("friend")
    Friend,

    @SerialName("waiting")
    Waiting,

    @SerialName("asks")
    Asks,
}

@Serializable
data class Friend(val id: String, val name: String, val state: FriendState, val muted: Boolean = false)

/** One workout or activity: what, how long and when. Never weights, places or health data. */
@Serializable
data class Moment(
    val id: Long,
    val person: String,
    val name: String,
    val kind: String,
    val minutes: Int,
    val day: LocalDate,
    @SerialName("by_hand") val byHand: Boolean,
    val cheers: Int = 0,
    val cheered: Boolean = false,
)

@Serializable
enum class DecisionKind {
    @SerialName("warning")
    Warning,

    @SerialName("rename")
    Rename,

    @SerialName("suspension")
    Suspension,
}

/** What a moderator decided about this person, with the reason and a way to object. */
@Serializable
data class Decision(
    val id: Long,
    val kind: DecisionKind,
    val reason: String,
    val until: String? = null,
    val appealed: Boolean = false,
    val answer: String? = null,
    val overturned: Boolean? = null,
)

@Serializable
enum class ReportReason {
    @SerialName("name")
    BadName,

    @SerialName("harassment")
    Harassment,

    @SerialName("minor")
    Minor,

    @SerialName("cheating")
    Cheating,

    @SerialName("other")
    Other,
}

@Serializable
enum class FeedbackKind {
    @SerialName("problem")
    Problem,

    @SerialName("idea")
    Idea,

    @SerialName("other")
    Other,
}

@Serializable
enum class Measure(val perDay: Int, private val perWeek: IntRange, private val minorPerWeek: Int, val step: Int, val suggestion: Int) {
    @SerialName("workouts")
    Workouts(3, 1..6, 5, 1, 3),

    @SerialName("minutes")
    Minutes(180, 30..900, 600, 30, 150),

    @SerialName("steps")
    Steps(30_000, 5_000..140_000, 100_000, 5_000, 50_000),
    ;

    /** The server checks the same limits, and the lower one as soon as anybody in the group is under 18. */
    fun weekly(minor: Boolean): IntRange = if (minor) perWeek.first..minorPerWeek else perWeek
}

@Serializable
enum class ChallengeMode {
    /** Everybody reaches the goal for themselves, every week. */
    @SerialName("each")
    Each,

    /** One goal for the whole group. */
    @SerialName("together")
    Together,

    /** A ranking. Not possible with somebody under 18. */
    @SerialName("most")
    Most,
}

@Serializable
data class Score(val day: LocalDate, val value: Int, @SerialName("by_hand") val byHand: Boolean = false)

/** [id] and [name] are null for somebody under 18 who is not a friend. */
@Serializable
data class ChallengePerson(val id: String? = null, val name: String? = null, val joined: Boolean = false, val excused: List<Int> = emptyList(), val scores: List<Score> = emptyList())

@Serializable
data class Challenge(
    val id: String,
    val mine: Boolean? = false,
    val by: String? = null,
    val measure: Measure,
    val mode: ChallengeMode,
    val target: Int? = null,
    val starts: LocalDate,
    val weeks: Int,
    val joined: Boolean,
    val total: Int = 0,
    val people: List<ChallengePerson> = emptyList(),
)
