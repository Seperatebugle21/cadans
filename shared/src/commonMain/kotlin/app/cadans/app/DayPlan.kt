package app.cadans.app

import app.cadans.model.Activity
import app.cadans.model.NutritionTarget
import app.cadans.model.Workout
import app.cadans.social.Challenge
import app.cadans.training.PlannedState
import app.cadans.training.PlannedTraining
import kotlinx.datetime.LocalDate

/** A training on one day, about how long it takes, and what was done of it. */
data class DayTraining(val planned: PlannedTraining, val minutes: Int, val workout: Workout?)

/** What a challenge asks on one day. A [goal] of a week or month belongs to all its days. */
data class DayChallenge(val challenge: Challenge, val goal: Int?, val done: Int, val state: PlannedState)

/** Everything of one day: what there is to do, and what was done besides. */
data class DayPlan(
    val day: LocalDate,
    val trainings: List<DayTraining>,
    val challenges: List<DayChallenge>,
    /** Workouts that were not on the plan. */
    val others: List<Workout>,
    val activities: List<Activity>,
    val target: NutritionTarget,
    val sleepGoalMinutes: Int,
) {
    /** What is still open or to come, in minutes of training. */
    val minutesLeft: Int = trainings.filter { it.planned.state == PlannedState.Open || it.planned.state == PlannedState.Coming }.sumOf { it.minutes }

    /** How many things can still be done. */
    val left: Int = trainings.count { it.planned.state == PlannedState.Open || it.planned.state == PlannedState.Coming } +
        challenges.count { it.state == PlannedState.Open || it.state == PlannedState.Coming }
}
