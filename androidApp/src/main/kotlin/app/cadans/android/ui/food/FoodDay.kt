package app.cadans.android.ui.food

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.cadans.android.R
import app.cadans.android.ui.Figure
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalGround
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.Painted
import app.cadans.android.ui.Route
import app.cadans.android.ui.live
import app.cadans.android.ui.parts.Action
import app.cadans.android.ui.parts.DayPicker
import app.cadans.android.ui.parts.Empty
import app.cadans.android.ui.parts.Entry
import app.cadans.android.ui.parts.Field
import app.cadans.android.ui.parts.Flush
import app.cadans.android.ui.parts.Line
import app.cadans.android.ui.parts.Meter
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Ring
import app.cadans.android.ui.parts.Rolling
import app.cadans.android.ui.parts.Round
import app.cadans.android.ui.parts.Rule
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.Section
import app.cadans.android.ui.parts.SoftButton
import app.cadans.android.ui.parts.TextButton
import app.cadans.android.ui.parts.Trash
import app.cadans.android.ui.parts.Tube
import app.cadans.android.ui.parts.Tubes
import app.cadans.android.ui.parts.rising
import app.cadans.android.ui.today.WaterBlock
import app.cadans.android.ui.today.energyLeft
import app.cadans.home.Place
import app.cadans.model.FoodLog
import app.cadans.model.FoodSource
import app.cadans.model.Meal
import app.cadans.model.Nutrient
import app.cadans.model.Nutrients
import app.cadans.model.NutritionTarget
import app.cadans.nutrition.DayNutrition
import app.cadans.nutrition.Targets
import app.cadans.text.T
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

private data class DayData(val logs: List<FoodLog>, val planned: List<FoodLog>, val summary: DayNutrition, val target: NutritionTarget, val water: Int)

@Composable
fun FoodDayScreen(go: Navigator, start: LocalDate?) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val today = core.store.now.today()
    var dayText by rememberSaveable { mutableStateOf((start ?: today).toString()) }
    val day = LocalDate.parse(dayText)
    var picking by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<FoodLog?>(null) }
    var menu by remember { mutableStateOf(false) }
    val messages = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val data = live(day) { DayData(it.nutrition.logs(day), it.nutrition.planned(day), it.nutrition.summary(day), it.profiles.target(), it.nutrition.water(day)) }

    fun delete(log: FoodLog) {
        core.nutrition.delete(log.id)
        scope.launch {
            if (messages.showSnackbar("${log.food.name}: ${t[T.Deleted]}", t[T.Undo]) == SnackbarResult.ActionPerformed) core.nutrition.undoDelete(log.id)
        }
    }
    Screen(
        t[T.TabFood],
        actions = {
            Action(R.drawable.ic_shopping_cart, t[T.ShoppingList]) { go.open(Route.Shopping) }
            Action(R.drawable.ic_menu_book, t[T.Recipes]) { go.open(Route.Recipes) }
            Action(R.drawable.ic_tune, t[T.Targets]) { go.open(Route.Targets) }
            Action(R.drawable.ic_more_vert, t[T.More]) { menu = true }
            DropdownMenu(menu, { menu = false }) {
                DropdownMenuItem({ Text(t[T.CopyFromYesterday]) }, { menu = false; core.nutrition.copyDay(day.minus(1, DateTimeUnit.DAY), day, null) })
                DropdownMenuItem({ Text(t[T.AllNutrients]) }, { menu = false; go.open(Route.Nutrients(day.toString())) })
            }
        },
        snackbar = { SnackbarHost(messages) },
        lead = {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                Round(R.drawable.ic_chevron_left, t.relative(day.minus(1, DateTimeUnit.DAY)), { dayText = day.minus(1, DateTimeUnit.DAY).toString() })
                SoftButton({ picking = true }, Modifier.weight(1f)) { Text(t.relative(day)) }
                Round(R.drawable.ic_chevron_right, t.relative(day.plus(1, DateTimeUnit.DAY)), { dayText = day.plus(1, DateTimeUnit.DAY).toString() }, enabled = day < core.nutrition.lastPlanDay)
            }
            if (data != null) {
                if (day > today) Column(Modifier.padding(top = 20.dp)) {
                    Text(t[T.Planned], style = MaterialTheme.typography.titleLarge)
                    Quiet(t[T.PlannedBody])
                }
                EnergyRing(data.summary, data.target)
                Macros(data.summary, data.target)
                Flush({ go.open(Route.Nutrients(day.toString())) }, Modifier.padding(top = 4.dp)) { Text(t[T.AllNutrients]) }
            }
        },
        trail = {
            if (data != null && day <= today) Painted(Place.Sky) {
                val ground = LocalGround.current
                Box(Modifier.padding(top = 20.dp).fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).background(ground.field).rising(data.water.toDouble() / data.target.waterMl.coerceAtLeast(1), ground.water).padding(24.dp)) {
                    CompositionLocalProvider(LocalGround provides ground.onCard) {
                        Column {
                            Text(t[T.Card_Water], Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                            WaterBlock(day, data.water, data.target.waterMl)
                        }
                    }
                }
            }
        },
    ) {
        if (data == null) return@Screen
        Meal.entries.forEach { meal ->
            item {
                MealBlock(meal, data.logs.filter { it.meal == meal }, data.planned.filter { it.meal == meal }, data.summary.byMeal[meal] ?: 0.0, day, go, onEdit = { editing = it }, onDelete = ::delete)
            }
        }
    }
    if (picking) DayPicker(day, core.nutrition.lastPlanDay, { picking = false }) { dayText = it.toString() }
    editing?.let { log ->
        PortionSheet(log.food, log.grams, t[T.Save], { editing = null }, onDelete = { editing = null; delete(log) }, asks = true) { grams ->
            core.nutrition.update(log.copy(grams = grams))
            editing = null
        }
    }
}

/** The plate of the day: how full it is, and in the middle what is left. */
@Composable
private fun EnergyRing(food: DayNutrition, target: NutritionTarget) {
    val t = LocalTexts.current
    val (left, words) = energyLeft(food, target)
    val large = LocalDensity.current.fontScale > 1.3f
    val energy = food.totals[Nutrient.Energy]?.amount ?: 0.0
    val goal = target.energyKcal?.toDouble()
    val spoken = "${t.number(energy)} ${goal?.let { t.with(T.OfTarget, t.kcal(it)) } ?: t[T.KcalEaten]}"
    Box(Modifier.fillMaxWidth().padding(vertical = 20.dp), Alignment.Center) {
        Ring(if (goal == null) 0.0 else energy / goal, spoken, Modifier.widthIn(max = 300.dp).fillMaxWidth(0.82f), line = 30.dp, track = LocalGround.current.let { if (it.dark) it.panel else it.sheet }) {
            Column(Modifier.padding(44.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Rolling(left, Figure.large)
                Text(words, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleSmall)
                if (goal != null && !large) Quiet(spoken, align = TextAlign.Center)
            }
        }
    }
    if (goal != null && large) Quiet(spoken, Modifier.fillMaxWidth(), TextAlign.Center)
}

@Composable
private fun Macros(food: DayNutrition, target: NutritionTarget) {
    val t = LocalTexts.current
    val tubes = listOf(Nutrient.Protein to target.proteinG, Nutrient.Carbs to target.carbsG, Nutrient.Fat to target.fatG).map { (nutrient, goal) ->
        val amount = food.totals[nutrient]?.amount ?: 0.0
        val of = goal?.let { t.with(T.OfTarget, "$it g") }
        Tube(t.of(nutrient), "${t.number(amount)} g", of, goal?.let { amount / it }, listOfNotNull(t.of(nutrient), "${t.number(amount)} g", of).joinToString(" "))
    }
    // Three glasses next to each other are too narrow for large text.
    if (LocalDensity.current.fontScale > 1.3f) Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { tubes.forEach { Line(it.name, it.amount, it.goal); it.share?.let { share -> Meter(share, 1.0, it.spoken) } } }
    else Tubes(tubes)
}

@Composable
private fun MealBlock(meal: Meal, logs: List<FoodLog>, planned: List<FoodLog>, energy: Double, day: LocalDate, go: Navigator, onEdit: (FoodLog) -> Unit, onDelete: (FoodLog) -> Unit) {
    val core = LocalCore.current
    val t = LocalTexts.current
    var naming by remember { mutableStateOf(false) }
    Column(Modifier.padding(top = 20.dp)) {
        Row(Modifier.heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(t.of(meal), Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            if (energy > 0) Text(t.kcal(energy), Modifier.padding(end = 12.dp), color = LocalGround.current.quiet, style = MaterialTheme.typography.titleSmall)
            Round(R.drawable.ic_add, "${t[T.AddFood]}: ${t.of(meal)}", { go.open(Route.AddFood(day.toString(), meal.name)) }, strong = true)
        }
        logs.forEach { LogLine(it, onEdit) }
        val coming = day > core.store.now.today()
        planned.forEach { log ->
            if (coming) LogLine(log, onEdit) else Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { LogLine(log, onEdit, t[T.Planned]) }
                Round(R.drawable.ic_check, "${t[T.MarkEaten]}: ${log.food.name}", { core.nutrition.markEaten(log.id) }, Modifier.padding(start = 12.dp), strong = true)
            }
        }
        if ((if (coming) planned else logs).size > 1) Flush({ naming = true }) { Text(t[T.SaveAsMeal]) }
    }
    if (naming) NameDialog(t[T.SaveAsMeal], t.of(meal), { naming = false }) { core.nutrition.saveMeal(it, day, meal) }
}

@Composable
private fun LogLine(log: FoodLog, onEdit: (FoodLog) -> Unit, state: String? = null) {
    val t = LocalTexts.current
    val amount = "${t.number(log.grams)} g".takeIf { log.food.source != FoodSource.QuickAdd }
    Line(log.food.name, log.nutrients[Nutrient.Energy]?.let(t::kcal) ?: "–", listOfNotNull(state, log.food.brand, amount).joinToString(" · ").ifEmpty { null }, onClick = { onEdit(log) })
}

@Composable
fun NameDialog(title: String, initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    val t = LocalTexts.current
    val field = rememberTextFieldState(initial)
    val name = field.text.toString().trim()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Field(field, label = { Text(t[T.NameLabel]) }, lineLimits = TextFieldLineLimits.SingleLine) },
        confirmButton = { TextButton({ onSave(name); onDismiss() }, enabled = name.isNotEmpty()) { Text(t[T.Save]) } },
        dismissButton = { TextButton(onDismiss) { Text(t[T.Cancel]) } },
    )
}

@Composable
fun NutrientsScreen(go: Navigator, day: LocalDate) {
    val t = LocalTexts.current
    val summary = live(day) { it.nutrition.summary(day) }
    Screen(t[T.AllNutrients], go::back) {
        if (summary == null) return@Screen
        if (summary.items == 0) item { Quiet(t[T.NothingLoggedYet]) }
        else {
            item { Quiet(t[T.UnknownExplained], Modifier.padding(bottom = 8.dp)) }
            items(Nutrient.entries.size) { index ->
                val nutrient = Nutrient.entries[index]
                val total = summary.totals[nutrient]
                if (index > 0) Rule()
                Line(t.of(nutrient), total?.let { t.amount(nutrient, it.amount) } ?: t[T.UnknownValue], total?.takeIf { !it.complete }?.let { t.with(T.KnownFor, it.knownFor, it.items) })
            }
        }
    }
}

@Composable
fun RecipesScreen(go: Navigator) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val data = live { it.nutrition.recipes() to it.nutrition.savedMeals() }
    Screen(t[T.Recipes], go::back, actions = { Action(R.drawable.ic_add, t[T.NewRecipe]) { go.open(Route.RecipeEditor()) } }) {
        val (recipes, meals) = data ?: return@Screen
        if (recipes.isEmpty()) item { app.cadans.android.ui.parts.Empty(null, t[T.RecipesEmpty], t[T.NewRecipe]) { go.open(Route.RecipeEditor()) } }
        item { Entry(t[T.RecipeLink_Title], t[T.RecipeLink_Hint], R.drawable.ic_link) { go.open(Route.RecipeEditor(link = true)) } }
        items(recipes.size) { index ->
            val recipe = recipes[index]
            Rule()
            Entry(recipe.name, recipe.ingredients.joinToString { it.food.name }) { go.open(Route.RecipeEditor(recipe.id)) }
        }
        if (meals.isNotEmpty()) item {
            Section(t[T.SavedMeals]) {
                meals.forEach { meal -> Entry(meal.name, meal.items.joinToString { it.food.name }, trailing = { Trash(meal.name) { core.nutrition.deleteMeal(meal.id) } }) { } }
            }
        }
    }
}
