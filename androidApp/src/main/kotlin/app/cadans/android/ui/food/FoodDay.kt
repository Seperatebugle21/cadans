package app.cadans.android.ui.food

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.cadans.android.R
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalDomains
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.Route
import app.cadans.android.ui.live
import app.cadans.android.ui.parts.Action
import app.cadans.android.ui.parts.DayPicker
import app.cadans.android.ui.parts.Entry
import app.cadans.android.ui.parts.Flush
import app.cadans.android.ui.parts.Line
import app.cadans.android.ui.parts.Meter
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Rule
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.Section
import app.cadans.android.ui.today.EnergyLine
import app.cadans.android.ui.today.WaterBlock
import app.cadans.model.FoodLog
import app.cadans.model.FoodSource
import app.cadans.model.Meal
import app.cadans.model.Nutrient
import app.cadans.model.NutritionTarget
import app.cadans.nutrition.DayNutrition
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Action(R.drawable.ic_chevron_left, t.relative(day.minus(1, DateTimeUnit.DAY))) { dayText = day.minus(1, DateTimeUnit.DAY).toString() }
                TextButton({ picking = true }, Modifier.weight(1f)) { Text(t.relative(day), style = MaterialTheme.typography.titleMedium) }
                IconButton({ dayText = day.plus(1, DateTimeUnit.DAY).toString() }, enabled = day < core.nutrition.lastPlanDay) { Icon(painterResource(R.drawable.ic_chevron_right), t.relative(day.plus(1, DateTimeUnit.DAY))) }
            }
            if (data != null) {
                Column(Modifier.padding(vertical = 8.dp)) {
                    if (day > today) Column(Modifier.padding(bottom = 12.dp)) {
                        Text(t[T.Planned], color = LocalDomains.current.fuel, style = MaterialTheme.typography.titleMedium)
                        Quiet(t[T.PlannedBody])
                    }
                    EnergyLine(data.summary, data.target)
                    Macros(data.summary, data.target)
                    Flush({ go.open(Route.Nutrients(day.toString())) }) { Text(t[T.AllNutrients]) }
                }
            }
        },
        trail = {
            if (data != null && day <= today) Section(t[T.Card_Water], R.drawable.ic_water_drop, LocalDomains.current.recover) { WaterBlock(day, data.water, data.target.waterMl) }
        },
    ) {
        if (data == null) return@Screen
        Meal.entries.forEach { meal ->
            item {
                Rule()
                MealBlock(meal, data.logs.filter { it.meal == meal }, data.planned.filter { it.meal == meal }, data.summary.byMeal[meal] ?: 0.0, day, go, onEdit = { editing = it }, onDelete = ::delete)
            }
        }
    }
    if (picking) DayPicker(day, core.nutrition.lastPlanDay, { picking = false }) { dayText = it.toString() }
    editing?.let { log ->
        PortionSheet(log.food, log.grams, t[T.Save], { editing = null }, onDelete = { editing = null; delete(log) }) { grams ->
            core.nutrition.update(log.copy(grams = grams))
            editing = null
        }
    }
}

@Composable
private fun Macros(food: DayNutrition, target: NutritionTarget) {
    val t = LocalTexts.current
    val color = LocalDomains.current.fuel
    val gap = Arrangement.spacedBy(16.dp)
    val all = @Composable { width: Modifier ->
        listOf(Nutrient.Protein to target.proteinG, Nutrient.Carbs to target.carbsG, Nutrient.Fat to target.fatG).forEach { (nutrient, goal) ->
            val amount = food.totals[nutrient]?.amount ?: 0.0
            Column(width.semantics(mergeDescendants = true) { }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(t.of(nutrient), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(if (goal != null) "${t.number(amount)} / $goal g" else "${t.number(amount)} g", style = MaterialTheme.typography.titleMedium)
                if (goal != null) Meter(amount, goal.toDouble(), color, "")
            }
        }
    }
    // Three columns are too narrow for large text.
    if (LocalDensity.current.fontScale > 1.3f) Column(Modifier.padding(top = 16.dp), gap) { all(Modifier.fillMaxWidth()) }
    else Row(Modifier.fillMaxWidth().padding(top = 16.dp), gap) { all(Modifier.weight(1f)) }
}

@Composable
private fun MealBlock(meal: Meal, logs: List<FoodLog>, planned: List<FoodLog>, energy: Double, day: LocalDate, go: Navigator, onEdit: (FoodLog) -> Unit, onDelete: (FoodLog) -> Unit) {
    val core = LocalCore.current
    val t = LocalTexts.current
    var naming by remember { mutableStateOf(false) }
    Column(Modifier.padding(vertical = 8.dp)) {
        Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(t.of(meal), Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            if (energy > 0) Text(t.kcal(energy), Modifier.padding(end = 4.dp), style = MaterialTheme.typography.bodyLarge)
            IconButton({ go.open(Route.AddFood(day.toString(), meal.name)) }) { Icon(painterResource(R.drawable.ic_add), "${t[T.AddFood]}: ${t.of(meal)}", tint = MaterialTheme.colorScheme.primary) }
        }
        logs.forEach { LogLine(it, onEdit) }
        val coming = day > core.store.now.today()
        planned.forEach { log ->
            if (coming) LogLine(log, onEdit) else Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { LogLine(log, onEdit, t[T.Planned]) }
                OutlinedIconButton({ core.nutrition.markEaten(log.id) }, Modifier.padding(start = 12.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                    Icon(painterResource(R.drawable.ic_check), "${t[T.MarkEaten]}: ${log.food.name}", Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                }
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
        text = { OutlinedTextField(field, label = { Text(t[T.NameLabel]) }, lineLimits = TextFieldLineLimits.SingleLine) },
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
        items(recipes.size) { index ->
            val recipe = recipes[index]
            if (index > 0) Rule()
            Entry(recipe.name, recipe.ingredients.joinToString { it.food.name }) { go.open(Route.RecipeEditor(recipe.id)) }
        }
        if (meals.isNotEmpty()) item {
            Section(t[T.SavedMeals]) {
                meals.forEach { meal -> Entry(meal.name, meal.items.joinToString { it.food.name }, trailing = { Action(R.drawable.ic_delete, "${t[T.Delete]}: ${meal.name}") { core.nutrition.deleteMeal(meal.id) } }) { } }
            }
        }
    }
}
