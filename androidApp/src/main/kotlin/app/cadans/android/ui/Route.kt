package app.cadans.android.ui

import kotlinx.serialization.Serializable

/** Where the app can go. Dates travel as text because navigation stores its arguments. */
sealed interface Route {
    @Serializable data object Today : Route
    @Serializable data object Training : Route
    @Serializable data class Food(val day: String? = null) : Route
    @Serializable data object Health : Route

    @Serializable data object Arrange : Route
    @Serializable data object Coach : Route

    @Serializable data object ActiveWorkout : Route
    @Serializable data class WorkoutDetail(val id: String, val justFinished: Boolean = false) : Route
    @Serializable data class RoutineEditor(val id: String? = null) : Route
    @Serializable data object Plan : Route
    @Serializable data class Proposal(val wish: String) : Route
    @Serializable data object Exercises : Route
    @Serializable data class ExerciseDetail(val id: String) : Route

    /** The muscles: how tired they are, what they did or what they can do today. */
    @Serializable data class Muscles(val view: String) : Route

    /** To fill in a training afterwards, or with [workoutId] to change one. */
    @Serializable data class Log(val day: String? = null, val workoutId: String? = null) : Route
    @Serializable data object Progress : Route
    @Serializable data class Record(val exerciseId: String) : Route
    @Serializable data object Girths : Route
    @Serializable data class Session(val kind: String) : Route
    @Serializable data class SessionRun(val kind: String, val minutes: Int, val turn: Int) : Route
    @Serializable data class Day(val day: String) : Route
    @Serializable data object Programme : Route

    @Serializable data class AddFood(val day: String, val meal: String) : Route
    @Serializable data class Nutrients(val day: String) : Route
    @Serializable data object Targets : Route
    @Serializable data class Product(val code: String) : Route
    @Serializable data object Avoid : Route
    @Serializable data object Recipes : Route
    @Serializable data object Report : Route
    @Serializable data class Week(val back: Int = 0) : Route
    @Serializable data object Shopping : Route
    @Serializable data class RecipeEditor(val id: String? = null, val link: Boolean = false) : Route

    @Serializable data object Recovery : Route
    @Serializable data object Sleep : Route
    @Serializable data class Night(val day: String) : Route
    @Serializable data class MetricDetail(val metric: String) : Route
    @Serializable data object Activities : Route
    @Serializable data class Activity(val id: String) : Route
    @Serializable data class CheckIn(val day: String) : Route
    @Serializable data object Links : Route
    @Serializable data object Milestones : Route

    @Serializable data object Settings : Route
    @Serializable data object ProfileSettings : Route
    @Serializable data object Permissions : Route
    @Serializable data object Reminders : Route
    @Serializable data object HealthData : Route
    @Serializable data object Backup : Route
    @Serializable data object Trash : Route
    @Serializable data object Account : Route
    @Serializable data object About : Route
    @Serializable data object Updates : Route
    @Serializable data object Feedback : Route
    @Serializable data object Developer : Route
    @Serializable data object AdminReports : Route
    @Serializable data object AdminFeedback : Route
    @Serializable data object AdminProducts : Route
    @Serializable data object AdminPeople : Route
    @Serializable data class AdminPerson(val id: String) : Route
    @Serializable data object AdminLetIn : Route
    @Serializable data object AdminServer : Route

    @Serializable data object Friends : Route

    /** [code] comes from a link that somebody opened outside the app. */
    @Serializable data class AddFriend(val code: String? = null) : Route
    @Serializable data class SendRoutine(val id: String) : Route
    @Serializable data class SentRoutine(val id: Long) : Route
    @Serializable data object SocialSettings : Route
    @Serializable data class ReportPerson(val id: String, val name: String) : Route
    @Serializable data class Challenge(val id: String) : Route
    @Serializable data class NewChallenge(val group: String? = null) : Route
    @Serializable data class Group(val id: String) : Route
    @Serializable data class GroupPeople(val id: String) : Route
    @Serializable data object NewGroup : Route
    @Serializable data object News : Route
    @Serializable data class Post(val id: String) : Route
    @Serializable data class Posts(val challenge: String) : Route
    @Serializable data class NewPost(val group: String? = null, val challenge: String? = null, val week: String? = null, val parts: String = "") : Route
    @Serializable data class ReportContent(val post: String, val comment: Long? = null) : Route
}
