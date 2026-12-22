package app.cadans.home

import app.cadans.model.GoalType
import app.cadans.model.Profile
import app.cadans.social.Asks
import kotlinx.serialization.Serializable

/** Every part of the app fills the screen with its own colour, and a card on Today has the colour of the part it opens. */
enum class Place { Home, Training, Food, Health, Friends, Sky, Blush, Night }

@Serializable
enum class HomeCard(val place: Place) {
    Training(Place.Training), Nutrition(Place.Food), Recovery(Place.Health), Sleep(Place.Sky), CheckIn(Place.Blush), Activity(Place.Friends), Water(Place.Sky),
    Weight(Place.Home), Muscles(Place.Blush), Coach(Place.Night), Friends(Place.Friends), Milestones(Place.Sky),
}

/** The user's own arrangement. An empty [order] means the app decides from the goals. */
@Serializable
data class HomeLayout(val order: List<HomeCard> = emptyList(), val hidden: Set<HomeCard> = emptySet())

/** Facts that can move a card up for today. */
data class HomeSituation(
    val workoutActive: Boolean = false,
    val checkedIn: Boolean = false,
    val recoveryLow: Boolean = false,
    val hasSleepData: Boolean = false,
    val coachHasNews: Boolean = false,
    /** Whether this build has a server for friends. */
    val hasFriends: Boolean = false,
    /** What friends and challenges ask today. Null when nothing goes on. */
    val friendsAsk: Asks? = null,
    val hasMilestones: Boolean = false,
) {
    /** Some cards only make sense once there is something to show. */
    fun offers(card: HomeCard): Boolean = when (card) {
        HomeCard.Friends -> hasFriends
        HomeCard.Milestones -> hasMilestones
        else -> true
    }
}

object Home {
    fun cards(profile: Profile, layout: HomeLayout, situation: HomeSituation): List<HomeCard> {
        val base = if (layout.order.isNotEmpty()) {
            layout.order + HomeCard.entries.filter { it !in layout.order }
        } else {
            val points = points(profile, situation)
            HomeCard.entries.sortedByDescending { points[it] ?: 0 }
        }
        val visible = base.filter { it !in layout.hidden && situation.offers(it) }
        // A running workout is what the user came for, whatever the layout says.
        val led = if (situation.workoutActive) listOf(HomeCard.Training) + (visible - HomeCard.Training) else visible
        return friendsMoved(led, situation, own = layout.order.isNotEmpty())
    }

    /**
     * A challenge that still asks something stands at the top, right after the training when that comes first. Once it is
     * done the card goes back to its own place, or to the lower half when the app decides.
     */
    private fun friendsMoved(cards: List<HomeCard>, situation: HomeSituation, own: Boolean): List<HomeCard> {
        if (HomeCard.Friends !in cards) return cards
        val others = cards - HomeCard.Friends
        val place = when (situation.friendsAsk) {
            Asks.Something -> if (others.firstOrNull() == HomeCard.Training) 1 else 0
            Asks.Done -> if (own) return cards else maxOf(cards.indexOf(HomeCard.Friends), (others.size + 1) / 2)
            else -> return cards
        }
        return others.take(place) + HomeCard.Friends + others.drop(place)
    }

    private fun points(profile: Profile, s: HomeSituation): Map<HomeCard, Int> {
        val points = mutableMapOf<HomeCard, Int>()
        fun add(card: HomeCard, value: Int) {
            points[card] = (points[card] ?: 0) + value
        }
        BASE.forEachIndexed { index, card -> add(card, BASE.size - index) }
        profile.goals.forEachIndexed { rank, goal ->
            // The first goal counts most; each next goal half as much.
            val weight = 48 shr rank.coerceAtMost(4)
            wants(goal.type).forEachIndexed { index, card -> add(card, weight / (index + 1)) }
        }
        if (!s.checkedIn) add(HomeCard.CheckIn, 20)
        if (s.recoveryLow) add(HomeCard.Recovery, 40)
        if (s.coachHasNews) add(HomeCard.Coach, 25)
        if (!s.hasSleepData) add(HomeCard.Sleep, -20)
        return points
    }

    private val BASE = listOf(
        HomeCard.Training, HomeCard.Nutrition, HomeCard.Recovery, HomeCard.Activity, HomeCard.Coach,
        HomeCard.CheckIn, HomeCard.Milestones, HomeCard.Friends, HomeCard.Sleep, HomeCard.Water, HomeCard.Weight, HomeCard.Muscles,
    )

    private fun wants(goal: GoalType): List<HomeCard> = when (goal) {
        GoalType.BuildMuscle -> listOf(HomeCard.Training, HomeCard.Nutrition, HomeCard.Muscles, HomeCard.Recovery)
        GoalType.GetStronger -> listOf(HomeCard.Training, HomeCard.Recovery, HomeCard.Muscles)
        GoalType.LoseFat -> listOf(HomeCard.Nutrition, HomeCard.Activity, HomeCard.Training, HomeCard.Weight)
        GoalType.GeneralHealth -> listOf(HomeCard.Sleep, HomeCard.Activity, HomeCard.CheckIn, HomeCard.Nutrition)
        GoalType.SleepBetter -> listOf(HomeCard.Sleep, HomeCard.CheckIn, HomeCard.Recovery)
        GoalType.CardioFitness, GoalType.RunFurther, GoalType.CycleFurther -> listOf(HomeCard.Activity, HomeCard.Recovery, HomeCard.Sleep)
        GoalType.Mobility -> listOf(HomeCard.Activity, HomeCard.CheckIn)
        GoalType.Recover -> listOf(HomeCard.Recovery, HomeCard.Sleep, HomeCard.CheckIn)
        GoalType.BuildHabit -> listOf(HomeCard.Activity, HomeCard.Training, HomeCard.CheckIn)
    }
}
