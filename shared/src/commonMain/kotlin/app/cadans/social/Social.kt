package app.cadans.social

import kotlinx.datetime.LocalDate
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.experimental.ExperimentalObjCName
import kotlin.native.ObjCName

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
    val groups: List<Group> = emptyList(),
    val notices: List<Notice> = emptyList(),
    /** What others in a challenge let know today and yesterday. */
    val calls: List<ChallengeCall> = emptyList(),
    /** Who this person encouraged today, and in which challenge. */
    val nudged: List<Nudged> = emptyList(),
    /** What friends sent and what waits for an answer, the newest first. */
    val routines: List<SentRoutine> = emptyList(),
    /** Only for the people who run the app. */
    val desk: Desk? = null,
    /** Up to which file in backend/migrations the server is set up. It says so from the fourth on. */
    val level: Int = 3,
) {
    /** People who used this person's code and wait for an answer. */
    val asking: List<Friend> get() = friends.filter { it.state == FriendState.Asks }
    val accepted: List<Friend> get() = friends.filter { it.state == FriendState.Friend }
    val waiting: List<Friend> get() = friends.filter { it.state == FriendState.Waiting }
    val invitations: List<Challenge> get() = challenges.filter { !it.joined }
    val groupInvitations: List<Group> get() = groups.filter { !it.joined }
    val news: List<Notice> get() = notices.filter { !it.seen }
}

/** A private group. [GroupPerson.name] is null for somebody under 18 who is not a friend. SwiftUI has a `Group` of its own. */
@OptIn(ExperimentalObjCName::class)
@ObjCName(swiftName = "FriendGroup")
@Serializable
data class Group(val id: String, val name: String, val organizer: Boolean = false, val joined: Boolean = false, val people: List<GroupPerson> = emptyList())

@Serializable
data class GroupPerson(val id: String? = null, val name: String? = null, val organizer: Boolean = false, val joined: Boolean = false)

@Serializable
enum class GroupChange {
    @SerialName("remove")
    Remove,

    @SerialName("organizer")
    Organizer,

    @SerialName("member")
    Member,
}

@Serializable
enum class NoticeKind {
    @SerialName("friend_ask")
    FriendAsk,

    @SerialName("friend_yes")
    FriendYes,

    @SerialName("group_invite")
    GroupInvite,

    @SerialName("challenge_invite")
    ChallengeInvite,

    @SerialName("reaction")
    Reaction,

    @SerialName("comment")
    Comment,

    @SerialName("proof")
    Proof,

    @SerialName("proof_yes")
    ProofYes,

    @SerialName("proof_no")
    ProofNo,

    @SerialName("break_ask")
    BreakAsk,

    @SerialName("break_yes")
    BreakYes,

    @SerialName("break_no")
    BreakNo,
}

/** Something that [name] did and that this person may want to know. */
@Serializable
data class Notice(
    val id: Long,
    val kind: NoticeKind,
    val name: String,
    val post: String? = null,
    @SerialName("circle") val group: String? = null,
    val challenge: String? = null,
    val at: String,
    val seen: Boolean = false,
)

@Serializable
enum class CallKind {
    /** [ChallengeCall.name] did it today. */
    @SerialName("done")
    Done,

    /** [ChallengeCall.name] sends a few words of encouragement. */
    @SerialName("nudge")
    Nudge,
}

/** Something about a challenge that only matters today, and only as long as this person still has to do something for it. */
@Serializable
data class ChallengeCall(val id: Long, val kind: CallKind, val name: String, val challenge: String, val words: Int = 0, val at: String, val day: LocalDate? = null) {
    val nudge: Nudge get() = Nudge.entries.getOrElse(words) { Nudge.Go }
}

/** The sentences that somebody can send. There are no free words, so nobody can send something mean. The order is that of the server. */
enum class Nudge { Go, Turn, Streak, Together }

@Serializable
data class Nudged(val challenge: String, val person: String)

/** How much waits for the people who run the app. [mark] changes when something new comes in. */
@Serializable
data class Desk(
    val reports: Int = 0,
    val appeals: Int = 0,
    val feedback: Int = 0,
    val products: Int = 0,
    val mark: String = "",
    @SerialName("data_bytes") val dataBytes: Long = 0,
    @SerialName("file_bytes") val fileBytes: Long = 0,
)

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

    @SerialName("removal")
    Removal,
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

    @SerialName("content")
    Content,

    @SerialName("spam")
    Spam,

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
