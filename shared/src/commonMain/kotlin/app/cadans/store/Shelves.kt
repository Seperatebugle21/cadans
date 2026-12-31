package app.cadans.store

import app.cadans.app.FoodWishes
import app.cadans.coach.CoachMemory
import app.cadans.coach.Proposal
import app.cadans.home.HomeLayout
import app.cadans.model.Activity
import app.cadans.model.Bought
import app.cadans.model.ChallengeWork
import app.cadans.model.CheckIn
import app.cadans.model.ConsentLog
import app.cadans.model.Exercise
import app.cadans.model.ExtraWork
import app.cadans.model.Feat
import app.cadans.model.Food
import app.cadans.model.FoodLog
import app.cadans.model.Girth
import app.cadans.model.Measurement
import app.cadans.model.Milestone
import app.cadans.model.NutritionTarget
import app.cadans.model.Pin
import app.cadans.model.Postponed
import app.cadans.model.Profile
import app.cadans.model.Recipe
import app.cadans.model.Routine
import app.cadans.model.SavedMeal
import app.cadans.model.Skip
import app.cadans.model.SleepNight
import app.cadans.model.WaterLog
import app.cadans.model.Workout
import app.cadans.training.Attempt
import app.cadans.training.Lift
import app.cadans.training.Programme
import kotlinx.serialization.KSerializer

/** Every kind of user data in one place. The names are part of the sync format: never rename them. */
class Shelves(now: Now) {
    val profile = single("profile", Profile.serializer())
    val consents = single("consents", ConsentLog.serializer())
    val target = single("nutrition_target", NutritionTarget.serializer())
    val home = single("home_layout", HomeLayout.serializer())

    val routines = Shelf("routine", Routine.serializer(), { it.id })
    val skips = Shelf("routine_skip", Skip.serializer(), { it.id }, { it.day })
    val postponed = Shelf("routine_move", Postponed.serializer(), { it.id }, { it.day })
    val exercises = Shelf("exercise", Exercise.serializer(), { it.id })
    val workouts = Shelf("workout", Workout.serializer(), { it.id }, { now.dayOf(it.startedAtMs) })
    val challengeWork = Shelf("challenge_work", ChallengeWork.serializer(), { it.id }, { it.day })
    val extras = Shelf("extra_work", ExtraWork.serializer(), { it.id }, { it.day })
    val programmes = Shelf("programme", Programme.serializer(), { it.id })
    val lifts = Shelf("lift", Lift.serializer(), { it.id }, { it.day })
    val feats = Shelf("feat", Feat.serializer(), { it.id }, { it.day })
    val pins = Shelf("pin", Pin.serializer(), { it.id })
    val girths = Shelf("girth", Girth.serializer(), { it.id }, { it.day })
    val attempts = Shelf("attempt", Attempt.serializer(), { it.id }, { it.day })

    val foodLogs = Shelf("food_log", FoodLog.serializer(), { it.id }, { it.day })
    val foods = Shelf("food", Food.serializer(), { it.code })
    val recipes = Shelf("recipe", Recipe.serializer(), { it.id })
    val savedMeals = Shelf("saved_meal", SavedMeal.serializer(), { it.id })
    val bought = single("shopping", Bought.serializer())
    val foodWishes = single("food_wishes", FoodWishes.serializer())
    val water = Shelf("water_log", WaterLog.serializer(), { it.id }, { it.day })

    val measurements = Shelf("measurement", Measurement.serializer(), { it.id }, { it.day })
    val nights = Shelf("sleep_night", SleepNight.serializer(), { it.id }, { it.day })
    val checkIns = Shelf("check_in", CheckIn.serializer(), { it.id }, { it.day })
    val activities = Shelf("activity", Activity.serializer(), { it.id }, { it.day })

    val milestones = Shelf("milestone", Milestone.serializer(), { it.id })

    val memories = Shelf("coach_memory", CoachMemory.serializer(), { it.id })
    val proposals = Shelf("coach_proposal", Proposal.serializer(), { it.id })

    private fun <T : Any> single(name: String, serializer: KSerializer<T>) = Shelf(name, serializer, { ONLY })

    companion object {
        const val ONLY = "me"
    }
}
