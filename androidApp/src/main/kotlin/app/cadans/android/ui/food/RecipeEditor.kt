package app.cadans.android.ui.food

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.cadans.android.R
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.parts.Action
import app.cadans.android.ui.parts.Confirm
import app.cadans.android.ui.parts.Entry
import app.cadans.android.ui.parts.Field
import app.cadans.android.ui.parts.Glyph
import app.cadans.android.ui.parts.Go
import app.cadans.android.ui.parts.Line
import app.cadans.android.ui.parts.NumberField
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Rule
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.Section
import app.cadans.android.ui.parts.SoftButton
import app.cadans.android.ui.parts.TextButton
import app.cadans.app.RecipeDraft
import app.cadans.app.RecipePart
import app.cadans.app.RecipeTrouble
import app.cadans.model.Ingredient
import app.cadans.model.Nutrient
import app.cadans.model.Recipe
import app.cadans.nutrition.NutritionMath
import app.cadans.text.T
import kotlinx.coroutines.launch

/** A recipe as somebody makes or changes it. With [link] it starts with a page on the internet, or with ingredients from somewhere else. */
@Composable
fun RecipeEditorScreen(go: Navigator, id: String?, link: Boolean = false) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val old = remember { core.nutrition.recipes().firstOrNull { it.id == id } }
    var name by remember { mutableStateOf(old?.name ?: "") }
    var parts by remember { mutableStateOf(old?.ingredients?.map { RecipePart(it) } ?: emptyList()) }
    var servings by remember { mutableStateOf(t.number(old?.servings ?: 1.0, 1)) }
    var cooked by remember { mutableStateOf(old?.cookedGrams?.let { t.number(it) } ?: "") }
    var read by remember { mutableStateOf<RecipeDraft?>(null) }
    var missing by remember { mutableStateOf(emptyList<String>()) }
    var page by remember { mutableStateOf(old?.link) }
    var adding by remember { mutableStateOf(false) }
    var choosing by remember { mutableStateOf<String?>(null) }
    var replacing by remember { mutableStateOf<Int?>(null) }
    var editing by remember { mutableStateOf<Int?>(null) }
    var deleting by remember { mutableStateOf(false) }
    val links = LocalUriHandler.current
    val count = t.parse(servings)?.takeIf { it > 0 && it <= 100 }
    val ingredients = parts.map { it.ingredient }
    Screen(t[if (link) T.RecipeLink_Title else if (old == null) T.NewRecipe else T.Edit], go::back, actions = {
        if (old != null) Action(R.drawable.ic_delete, t[T.Delete]) { deleting = true }
        if (!link || read != null) TextButton({ core.nutrition.saveRecipe(id, name.trim(), ingredients, count!!, t.parse(cooked)?.takeIf { it > 0 }, page); go.back() }, enabled = name.isNotBlank() && ingredients.isNotEmpty() && count != null) { Text(t[T.Save]) }
    }) {
        val draft = read
        if (link && draft == null) {
            item {
                LinkPart { found ->
                    read = found
                    name = found.name.orEmpty()
                    parts = found.parts
                    missing = found.missing
                    page = found.link
                    found.servings?.let { servings = t.number(it, 1) }
                }
            }
            return@Screen
        }
        if (draft != null) item {
            Text(t[T.RecipeLink_Done], Modifier.padding(bottom = 12.dp).semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.titleMedium)
        }
        item { Field(name, { name = it }, Modifier.fillMaxWidth(), label = { Text(t[T.NameLabel]) }, singleLine = true) }
        item {
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                NumberField(t[T.Servings], servings, { servings = it }, Modifier.weight(1f), error = t[T.CheckNumber].takeIf { count == null })
                NumberField(t[T.CookedWeight], cooked, { cooked = it }, Modifier.weight(1f), "g", last = true)
            }
            if (draft != null && draft.servings == null) Quiet(t[T.RecipeLink_NoServings], Modifier.padding(top = 8.dp))
        }
        if (missing.isNotEmpty()) item {
            Section(t[T.RecipeLink_Missing]) {
                Quiet(t[T.RecipeLink_MissingNote], Modifier.padding(bottom = 4.dp))
                missing.forEachIndexed { index, line ->
                    if (index > 0) Rule()
                    Entry(line) { choosing = line }
                }
            }
        }
        item {
            Section(t[T.Ingredients]) {
                parts.forEachIndexed { index, part ->
                    val text = part.text
                    val note = if (text == null) part.ingredient.food.brand else if (part.check) t.with(T.RecipeLink_Check, text) else text
                    Line(part.ingredient.food.name, "${t.number(part.ingredient.grams, if (part.ingredient.grams < 10) 1 else 0)} g", note, onClick = { editing = index })
                }
                if (draft != null && draft.left.isNotEmpty()) Quiet(t.with(T.RecipeLink_Left, draft.left.joinToString()), Modifier.padding(top = 8.dp))
                SoftButton({ adding = true }, Modifier.padding(top = 8.dp)) { Text(t[T.AddIngredient]) }
            }
        }
        if (ingredients.isNotEmpty() && count != null) item {
            Section(t[T.Portion]) {
                val food = NutritionMath.asFood(Recipe("", name, ingredients, count, t.parse(cooked)?.takeIf { it > 0 }))
                val grams = food.servingGrams ?: 100.0
                Nutrient.macros.forEach { n -> Line(t.of(n), food.per100g[n]?.let { t.amount(n, it * grams / 100) } ?: t[T.UnknownValue]) }
                draft?.kcal?.let { Quiet(t.with(T.RecipeLink_Kcal, t.kcal(it)), Modifier.padding(top = 4.dp)) }
            }
        }
        page?.let { address ->
            item {
                SoftButton({
                    try {
                        links.openUri(address)
                    } catch (_: IllegalArgumentException) {
                        // This device has no browser.
                    }
                }, Modifier.padding(top = 20.dp)) {
                    Glyph(R.drawable.ic_link)
                    Text(t[T.RecipeLink_Open], Modifier.padding(start = 10.dp))
                }
            }
        }
    }
    if (adding || choosing != null || replacing != null) {
        val line = choosing
        val other = replacing

        fun close() {
            adding = false
            choosing = null
            replacing = null
        }
        Dialog(::close, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
            Surface {
                FoodSearch(line ?: other?.let { parts[it].text } ?: t[T.AddIngredient], t[T.Add], ::close) { food, grams ->
                    if (other != null) parts = parts.toMutableList().also { it[other] = RecipePart(Ingredient(food, grams), it[other].text) } else parts = parts + RecipePart(Ingredient(food, grams), line)
                    if (line != null) missing = missing - line
                    close()
                }
            }
        }
    }
    editing?.let { index ->
        val part = parts[index]
        val item = part.ingredient
        val another = if (part.text != null) ({ editing = null; replacing = index }) else null
        PortionSheet(item.food, item.grams, t[T.Save], { editing = null }, onDelete = { editing = null; parts = parts.filterIndexed { i, _ -> i != index } }, onOther = another) { grams ->
            editing = null
            parts = parts.toMutableList().also { it[index] = part.copy(ingredient = item.copy(grams = grams), check = false) }
        }
    }
    if (deleting) Confirm(t[T.Delete], t[T.DiscardWorkoutBody], t[T.Delete], { deleting = false }) { core.nutrition.deleteRecipe(id!!); go.back() }
}

/** The place for a link, or for ingredients when a site does not let the app read along. */
@Composable
private fun LinkPart(onRead: (RecipeDraft) -> Unit) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val focus = LocalFocusManager.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var typed by rememberSaveable { mutableStateOf("") }
    var reading by remember { mutableStateOf(false) }
    var trouble by remember { mutableStateOf<RecipeTrouble?>(null) }

    fun read() {
        focus.clearFocus()
        reading = true
        trouble = null
        scope.launch {
            val result = core.recipeLinks.read(typed)
            reading = false
            val draft = result.draft
            haptics.performHapticFeedback(if (draft == null) HapticFeedbackType.Reject else HapticFeedbackType.Confirm)
            if (draft == null) trouble = result.trouble else onRead(draft)
        }
    }
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
        Field(typed, { typed = it }, Modifier.fillMaxWidth(), label = { Text(t[T.RecipeLink_Field]) }, minLines = 3, enabled = !reading)
        val said = if (reading) t[T.RecipeLink_Reading] else trouble?.let(t::of)
        if (said != null) Text(said, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.titleMedium)
        Go(t[T.RecipeLink_Read], ::read, enabled = typed.isNotBlank() && !reading)
        Quiet(t[T.RecipeLink_Privacy])
    }
}
