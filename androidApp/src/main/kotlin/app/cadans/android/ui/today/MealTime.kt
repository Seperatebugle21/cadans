package app.cadans.android.ui.today

import app.cadans.model.Meal
import java.time.LocalTime

/** The meal someone most likely wants to log at this moment. */
fun mealNow(hour: Int = LocalTime.now().hour): Meal = when (hour) {
    in 4..10 -> Meal.Breakfast
    in 11..14 -> Meal.Lunch
    in 17..21 -> Meal.Dinner
    else -> Meal.Snack
}
