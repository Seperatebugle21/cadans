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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.cadans.android.R
import app.cadans.android.ui.Figure
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.live
import app.cadans.android.ui.onboarding.Toggle
import app.cadans.android.ui.parts.Arrow
import app.cadans.android.ui.parts.Confirm
import app.cadans.android.ui.parts.Empty
import app.cadans.android.ui.parts.Entry
import app.cadans.android.ui.parts.Field
import app.cadans.android.ui.parts.Flush
import app.cadans.android.ui.parts.Glyph
import app.cadans.android.ui.parts.Go
import app.cadans.android.ui.parts.NumberField
import app.cadans.android.ui.parts.Panel
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.Section
import app.cadans.android.ui.parts.Sheet
import app.cadans.android.ui.parts.SoftButton
import app.cadans.android.ui.parts.TextButton
import app.cadans.android.ui.parts.rows
import app.cadans.app.Scanned
import app.cadans.model.Food
import app.cadans.model.FoodSource
import app.cadans.model.Meal
import app.cadans.model.Nutrient
import app.cadans.model.Nutrients
import app.cadans.nutrition.LabelReading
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
    var plate by remember { mutableStateOf(false) }

    fun done() {
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        go.back()
    }
    FoodSearch(t.of(meal), t[T.Add], go::back, first = {
        PlateButton { plate = true }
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
    if (plate) PlateDialog(meal, { plate = false }) { items ->
        core.nutrition.logPlate(items, meal, day)
        plate = false
        done()
    }
    if (quick) FoodForm(t[T.QuickAdd], barcode = null, full = false, { quick = false }) { typed ->
        core.nutrition.quickAdd(typed.name.ifBlank { t[T.QuickAdd] }, typed.nutrients, meal, day)
        quick = false
        done()
    }
}

@Composable
private fun PlateButton(onClick: () -> Unit) {
    val t = LocalTexts.current
    Panel(Modifier.padding(top = 16.dp), onClick) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Glyph(R.drawable.ic_photo_camera, modifier = Modifier.size(28.dp))
            Column(Modifier.weight(1f)) {
                Text(t[T.Plate_Open], style = MaterialTheme.typography.titleMedium)
                Quiet(t[T.Plate_OpenNote])
            }
            Arrow()
        }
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
    // The barcode that was scanned, and what came out of it once that is known.
    var scanned by remember { mutableStateOf<Pair<String, Scanned?>?>(null) }
    var creating by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    // Otherwise the keyboard comes back for the search field when the amount is filled in, and stays over the next page.
    LaunchedEffect(chosen == null) { if (chosen != null) focus.clearFocus() }

    fun look(code: String) {
        scanned = code to null
        scope.launch {
            val answer = core.products.scan(code)
            if (scanned?.first != code) return@launch
            val food = answer.food
            scanned = if (food == null) code to answer else null
            if (food != null) chosen = food to null
        }
    }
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
        look(code)
    }
    scanned?.let { (code, answer) ->
        Sheet({ scanned = null }) {
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
                if (answer == null) return@Column Looking()
                val known = answer.start
                if (known != null) Empty(listOfNotNull(known.name, known.brand).joinToString(" · "), "${t[T.ProductAlmostBody]} ($code)", t[T.CreateFood]) { creating = true }
                else Empty(t[T.ProductUnknown], "${t[T.ProductUnknownBody]} ($code)", t[T.CreateFood]) { creating = true }
                if (answer.offline) {
                    Quiet(t[T.ProductNowhere])
                    Flush({ look(code) }) { Text(t[T.Retry]) }
                }
                if (!core.products.online) AskOnline { core.products.online = true; look(code) }
            }
        }
    }
    if (creating) FoodForm(t[T.CreateFood], scanned?.first, full = true, { creating = false }, scanned?.second?.start) { typed ->
        val food = core.nutrition.createFood(typed.name, typed.brand, typed.barcode, typed.nutrients, typed.serving)
        if (typed.share) scope.launch { core.products.share(food) }
        chosen = food to null
        creating = false
        scanned = null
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
fun PortionSheet(food: Food, initial: Double, action: String, onDismiss: () -> Unit, onDelete: (() -> Unit)? = null, asks: Boolean = false, onOther: (() -> Unit)? = null, onDone: (Double) -> Unit) {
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
            if (onOther != null) SoftButton(onOther, Modifier.fillMaxWidth()) { Text(t[T.RecipeLink_Other]) }
            if (onDelete != null) TextButton({ if (asks) asking = true else onDelete() }, Modifier.fillMaxWidth()) { Text(t[T.Delete], color = MaterialTheme.colorScheme.error) }
        }
    }
    if (asking && onDelete != null) Confirm("${t[T.Delete]}: ${food.name}", t[T.DeleteBody], t[T.Delete], { asking = false }, onDelete)
}

/** What somebody typed into [FoodForm]. With [share] it goes to the people who run the app, for everybody. */
internal class TypedFood(val name: String, val brand: String?, val barcode: String?, val nutrients: Nutrients, val serving: Double?, val share: Boolean)

/** With [full] a food per 100 g for the own list, otherwise only the numbers of one meal. [start] is what is known already. */
@Composable
internal fun FoodForm(
    title: String,
    barcode: String?,
    full: Boolean,
    onDismiss: () -> Unit,
    start: Food? = null,
    label: @Composable (() -> Unit, (LabelReading) -> Unit) -> Unit = { close, read -> LabelDialog(close, read) },
    onSave: (TypedFood) -> Unit,
) {
    val core = LocalCore.current
    val t = LocalTexts.current
    var name by remember { mutableStateOf(start?.name.orEmpty()) }
    var brand by remember { mutableStateOf(start?.brand.orEmpty()) }
    var code by remember { mutableStateOf(barcode ?: "") }
    var serving by remember { mutableStateOf(start?.servingGrams?.let { t.number(it, 1) }.orEmpty()) }
    var share by remember { mutableStateOf(true) }
    var photo by remember { mutableStateOf(false) }
    var reading by remember { mutableStateOf<LabelReading?>(null) }
    val values = remember { mutableStateMapOf<Nutrient, String>().apply { start?.per100g?.amounts?.forEach { (nutrient, amount) -> put(nutrient, t.number(amount, 1)) } } }
    val fields = if (full) Nutrient.macros + listOf(Nutrient.SaturatedFat, Nutrient.Sugar, Nutrient.Fiber, Nutrient.Sodium) else Nutrient.macros
    val amounts = values.mapNotNull { (nutrient, text) -> t.parse(text)?.let { nutrient to it } }.toMap()
    // Nothing contains more than 100 g of protein, carbs or fat per 100 g, or more energy than pure fat.
    val admin = core.admin?.allowed == true
    // An admin who looks at a product of somebody else shares it by approving it.
    val canShare = full && core.products.canShare && core.products.isBarcode(code) && start?.source != FoodSource.Custom
    val wrong = if (!full) emptySet() else amounts.filter { (n, v) -> (n == Nutrient.Energy && v > 900) || (n.unit == "g" && v > 100) }.keys
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface {
            Screen(title, onDismiss, actions = {
                TextButton({ onSave(TypedFood(name.trim(), brand.trim().ifEmpty { null }, code.trim().ifEmpty { null }, Nutrients(amounts), t.parse(serving)?.takeIf { it > 0 }, canShare && share)) }, enabled = (name.isNotBlank() || !full) && Nutrient.Energy in amounts && wrong.isEmpty()) { Text(t[T.Save]) }
            }) {
                item { Field(name, { name = it }, Modifier.fillMaxWidth(), label = { Text(t[T.NameLabel]) }, singleLine = true) }
                if (full) item {
                    Field(brand, { brand = it }, Modifier.padding(top = 8.dp).fillMaxWidth(), label = { Text("${t[T.BrandLabel]} (${t[T.Optional]})") }, singleLine = true)
                    NumberField("${t[T.BarcodeLabel]} (${t[T.Optional]})", code, { code = it }, Modifier.padding(top = 8.dp).fillMaxWidth(), whole = true)
                    NumberField("${t[T.ServingWeight]} (${t[T.Optional]})", serving, { serving = it }, Modifier.padding(top = 8.dp).fillMaxWidth(), "g")
                    Text(t[T.Per100g], Modifier.padding(top = 16.dp), style = MaterialTheme.typography.titleMedium)
                    SoftButton({ photo = true }, Modifier.padding(vertical = 8.dp).fillMaxWidth()) {
                        Glyph(R.drawable.ic_document_scanner)
                        Text(t[T.Label_Title], Modifier.padding(start = 10.dp))
                    }
                    reading?.let { read -> Text(t[if (read.sure) T.Label_Sure else T.Label_Unsure], Modifier.padding(bottom = 4.dp).semantics { liveRegion = LiveRegionMode.Polite }) }
                    if (reading?.per100g?.get(Nutrient.Sodium) != null) Quiet(t[T.Label_Salt])
                    Quiet(t[T.UnknownExplained])
                }
                items(fields.size) { index ->
                    val nutrient = fields[index]
                    NumberField(t.of(nutrient), values[nutrient] ?: "", { values[nutrient] = it }, Modifier.padding(top = 8.dp).fillMaxWidth(), nutrient.unit, error = t[T.CheckNumber].takeIf { nutrient in wrong }, last = index == fields.lastIndex)
                }
                if (canShare) item { Toggle(t[T.ProductShare], t[if (admin) T.ProductShareNow else T.ProductShareBody], share) { share = !share } }
            }
        }
    }
    if (photo) label({ photo = false }) { read ->
        photo = false
        reading = read
        read.per100g.amounts.forEach { (nutrient, amount) -> if (nutrient in fields) values[nutrient] = t.number(amount, if (nutrient.unit == "g") 2 else 0) }
    }
}
