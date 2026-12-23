package app.cadans.android.ui.food

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.cadans.android.R
import app.cadans.android.ui.Figure
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.live
import app.cadans.android.ui.parts.Confirm
import app.cadans.android.ui.parts.Empty
import app.cadans.android.ui.parts.Entry
import app.cadans.android.ui.parts.Field
import app.cadans.android.ui.parts.Flush
import app.cadans.android.ui.parts.Glyph
import app.cadans.android.ui.parts.Go
import app.cadans.android.ui.parts.NumberField
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.Section
import app.cadans.android.ui.parts.Sheet
import app.cadans.android.ui.parts.SoftButton
import app.cadans.android.ui.parts.TextButton
import app.cadans.android.ui.parts.rows
import app.cadans.model.Food
import app.cadans.model.Meal
import app.cadans.model.Nutrient
import app.cadans.model.Nutrients
import app.cadans.nutrition.MealIdeas
import app.cadans.nutrition.NutritionMath
import app.cadans.text.T
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

@Composable
fun AddFoodScreen(go: Navigator, day: LocalDate, meal: Meal) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val haptics = LocalHapticFeedback.current
    var quick by remember { mutableStateOf(false) }

    fun done() {
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        go.back()
    }
    FoodSearch(t.of(meal), t[T.Add], go::back, first = {
        val ideas = live(day, meal) { it.mealIdeas(day, meal) }.orEmpty()
        if (ideas.isNotEmpty()) Section(t[if (day > core.store.now.today()) T.MealIdeasPlan else T.MealIdeas]) {
            Quiet(t[T.MealIdeasNote], Modifier.padding(bottom = 8.dp))
            ideas.forEach { idea -> Entry(idea.name, t.about(idea), trailing = { Glyph(R.drawable.ic_add) }) { core.nutrition.logIdea(idea, meal, day); done() } }
        }
    }, extra = { onChoose ->
        val own = live { it.nutrition.savedMeals() to it.nutrition.recipes() }
        own?.let { (meals, recipes) ->
            if (meals.isNotEmpty()) Section(t[T.SavedMeals]) {
                meals.forEach { saved -> Entry(saved.name, saved.items.joinToString { it.food.name }, trailing = { Glyph(R.drawable.ic_add) }) { core.nutrition.logMeal(saved, meal, day); done() } }
            }
            if (recipes.isNotEmpty()) Section(t[T.Recipes]) { recipes.forEach { recipe -> Entry(recipe.name) { onChoose(NutritionMath.asFood(recipe)) } } }
        }
        Flush({ quick = true }) { Text(t[T.QuickAdd]) }
    }) { food, grams ->
        core.nutrition.log(food, grams, meal, day)
        done()
    }
    if (quick) FoodForm(t[T.QuickAdd], barcode = null, full = false, { quick = false }) { name, _, _, nutrients, _ ->
        core.nutrition.quickAdd(name.ifBlank { t[T.QuickAdd] }, nutrients, meal, day)
        quick = false
        done()
    }
}

/** Search, scan or create a food and choose the amount. Used for meals and for recipes. */
@Composable
fun FoodSearch(
    title: String,
    action: String,
    onBack: () -> Unit,
    first: @Composable () -> Unit = {},
    extra: @Composable (onChoose: (Food) -> Unit) -> Unit = {},
    onPick: (Food, Double) -> Unit,
) {
    val core = LocalCore.current
    val t = LocalTexts.current
    var text by rememberSaveable { mutableStateOf("") }
    var chosen by remember { mutableStateOf<Pair<Food, Double?>?>(null) }
    var scanning by remember { mutableStateOf(false) }
    var unknown by remember { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val recent = live { it.nutrition.recent() }
    val found = live(text) { if (text.isBlank()) emptyList() else it.nutrition.search(text) }

    Screen(title, onBack) {
        item {
            Field(
                text, { text = it }, Modifier.fillMaxWidth(), placeholder = { Text(t[T.SearchFood]) }, singleLine = true,
                leadingIcon = { Glyph(R.drawable.ic_search) },
                trailingIcon = { IconButton({ scanning = true }) { Icon(painterResource(R.drawable.ic_barcode_scanner), t[T.ScanBarcode]) } },
            )
        }
        if (text.isBlank()) {
            if (recent == null) return@Screen
            item { first() }
            item { Section(t[T.RecentFoods]) { if (recent.isEmpty()) Quiet(t[T.RecentEmpty]) } }
            rows(recent, { it.id }) { log -> FoodRow(log.food, "${t.number(log.grams)} g") { chosen = log.food to log.grams } }
            item { extra { chosen = it to null } }
        } else if (found != null) {
            rows(found, { it.code }) { food -> FoodRow(food, null) { chosen = food to null } }
            if (found.isEmpty()) item { Empty(null, t.with(T.SearchFoodEmpty, text.trim())) }
        }
        item { Flush({ creating = true }) { Text(t[T.CreateFood]) } }
    }
    chosen?.let { (food, grams) -> PortionSheet(food, grams ?: food.servingGrams ?: 100.0, action, { chosen = null }) { chosen = null; onPick(food, it) } }
    if (scanning) ScannerDialog({ scanning = false }) { code ->
        scanning = false
        scope.launch {
            // What the app does not know by itself is looked up when that is allowed.
            val food = core.nutrition.byBarcode(code) ?: if (core.products.online) core.products.find(code).product?.food else null
            if (food != null) chosen = food to null else unknown = code
        }
    }
    unknown?.let { code ->
        Sheet({ unknown = null }) {
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
                Empty(t[T.ProductUnknown], "${t[T.ProductUnknownBody]} ($code)", t[T.CreateFood]) { creating = true }
            }
        }
    }
    if (creating) FoodForm(t[T.CreateFood], unknown, full = true, { creating = false }) { name, brand, barcode, nutrients, serving ->
        chosen = core.nutrition.createFood(name, brand, barcode, nutrients, serving) to null
        creating = false
        unknown = null
    }
}

@Composable
private fun FoodRow(food: Food, amount: String?, onClick: () -> Unit) {
    val t = LocalTexts.current
    val energy = food.per100g[Nutrient.Energy]?.let { "${t.kcal(it)} / 100 g" }
    Entry(food.name, listOfNotNull(food.brand, amount, energy).joinToString(" · "), onClick = onClick)
}

/** The amount, with what it adds up to while typing. */
@Composable
fun PortionSheet(food: Food, initial: Double, action: String, onDismiss: () -> Unit, onDelete: (() -> Unit)? = null, asks: Boolean = false, onDone: (Double) -> Unit) {
    val t = LocalTexts.current
    var asking by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf(t.number(initial, 1)) }
    val grams = t.parse(text)?.takeIf { it > 0 && it <= 10_000 }
    Sheet(onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column {
                Text(food.name, style = MaterialTheme.typography.titleLarge)
                Quiet(listOfNotNull(food.brand, t.of(food.source)).joinToString(" · "))
            }
            NumberField(t[T.AmountGrams], text, { text = it }, Modifier.fillMaxWidth(), "g", error = t[T.CheckNumber].takeIf { grams == null }, last = true)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                food.servingGrams?.let { serving -> listOf(1, 2).forEach { n -> SoftButton({ text = t.number(serving * n, 1) }) { Text("$n × ${t.serving(food.servingLabel)} (${t.number(serving * n, 1)} g)") } } }
                SoftButton({ text = "100" }) { Text("100 g") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.Bottom) {
                Nutrient.macros.forEach { nutrient ->
                    Column {
                        Text(food.per100g[nutrient]?.let { v -> t.number(v * (grams ?: 0.0) / 100) } ?: "–", style = Figure.small)
                        Quiet(if (nutrient == Nutrient.Energy) "kcal" else t.of(nutrient))
                    }
                }
            }
            if (Nutrient.macros.any { food.per100g[it] == null }) Quiet(t[T.UnknownExplained])
            Go(action, { grams?.let(onDone) }, enabled = grams != null, icon = R.drawable.ic_check)
            if (onDelete != null) TextButton({ if (asks) asking = true else onDelete() }, Modifier.fillMaxWidth()) { Text(t[T.Delete], color = MaterialTheme.colorScheme.error) }
        }
    }
    if (asking && onDelete != null) Confirm("${t[T.Delete]}: ${food.name}", t[T.DeleteBody], t[T.Delete], { asking = false }, onDelete)
}

/** With [full] a food per 100 g for the own list, otherwise only the numbers of one meal. */
@Composable
internal fun FoodForm(title: String, barcode: String?, full: Boolean, onDismiss: () -> Unit, onSave: (String, String?, String?, Nutrients, Double?) -> Unit) {
    val t = LocalTexts.current
    var name by remember { mutableStateOf("") }
    var brand by remember { mutableStateOf("") }
    var code by remember { mutableStateOf(barcode ?: "") }
    var serving by remember { mutableStateOf("") }
    val values = remember { mutableStateMapOf<Nutrient, String>() }
    val fields = if (full) Nutrient.macros + listOf(Nutrient.SaturatedFat, Nutrient.Sugar, Nutrient.Fiber, Nutrient.Sodium) else Nutrient.macros
    val amounts = values.mapNotNull { (nutrient, text) -> t.parse(text)?.let { nutrient to it } }.toMap()
    // Nothing contains more than 100 g of protein, carbs or fat per 100 g, or more energy than pure fat.
    val wrong = if (!full) emptySet() else amounts.filter { (n, v) -> (n == Nutrient.Energy && v > 900) || (n.unit == "g" && v > 100) }.keys
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface {
            Screen(title, onDismiss, actions = {
                TextButton({ onSave(name.trim(), brand.trim().ifEmpty { null }, code.trim().ifEmpty { null }, Nutrients(amounts), t.parse(serving)?.takeIf { it > 0 }) }, enabled = (name.isNotBlank() || !full) && Nutrient.Energy in amounts && wrong.isEmpty()) { Text(t[T.Save]) }
            }) {
                item { Field(name, { name = it }, Modifier.fillMaxWidth(), label = { Text(t[T.NameLabel]) }, singleLine = true) }
                if (full) item {
                    Field(brand, { brand = it }, Modifier.fillMaxWidth(), label = { Text("${t[T.BrandLabel]} (${t[T.Optional]})") }, singleLine = true)
                    NumberField("${t[T.BarcodeLabel]} (${t[T.Optional]})", code, { code = it }, Modifier.fillMaxWidth(), whole = true)
                    NumberField("${t[T.ServingWeight]} (${t[T.Optional]})", serving, { serving = it }, Modifier.fillMaxWidth(), "g")
                    Text(t[T.Per100g], Modifier.padding(top = 16.dp), style = MaterialTheme.typography.titleMedium)
                    Quiet(t[T.UnknownExplained])
                }
                items(fields.size) { index ->
                    val nutrient = fields[index]
                    NumberField(t.of(nutrient), values[nutrient] ?: "", { values[nutrient] = it }, Modifier.fillMaxWidth(), nutrient.unit, error = t[T.CheckNumber].takeIf { nutrient in wrong }, last = index == fields.lastIndex)
                }
            }
        }
    }
}
