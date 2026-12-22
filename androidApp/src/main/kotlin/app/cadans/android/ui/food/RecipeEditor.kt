package app.cadans.android.ui.food

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.cadans.android.R
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.parts.Action
import app.cadans.android.ui.parts.Confirm
import app.cadans.android.ui.parts.Line
import app.cadans.android.ui.parts.NumberField
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.Section
import app.cadans.model.Ingredient
import app.cadans.model.Nutrient
import app.cadans.model.Recipe
import app.cadans.nutrition.NutritionMath
import app.cadans.text.T

@Composable
fun RecipeEditorScreen(go: Navigator, id: String?) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val old = remember { core.nutrition.recipes().firstOrNull { it.id == id } }
    var name by remember { mutableStateOf(old?.name ?: "") }
    var ingredients by remember { mutableStateOf(old?.ingredients ?: emptyList()) }
    var servings by remember { mutableStateOf(t.number(old?.servings ?: 1.0, 1)) }
    var cooked by remember { mutableStateOf(old?.cookedGrams?.let { t.number(it) } ?: "") }
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Int?>(null) }
    var deleting by remember { mutableStateOf(false) }
    val count = t.parse(servings)?.takeIf { it > 0 && it <= 100 }
    Screen(t[if (old == null) T.NewRecipe else T.Edit], go::back, actions = {
        if (old != null) Action(R.drawable.ic_delete, t[T.Delete]) { deleting = true }
        TextButton({ core.nutrition.saveRecipe(id, name.trim(), ingredients, count!!, t.parse(cooked)?.takeIf { it > 0 }); go.back() }, enabled = name.isNotBlank() && ingredients.isNotEmpty() && count != null) { Text(t[T.Save]) }
    }) {
        item { OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text(t[T.NameLabel]) }, singleLine = true) }
        item {
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                NumberField(t[T.Servings], servings, { servings = it }, Modifier.weight(1f), error = t[T.CheckNumber].takeIf { count == null })
                NumberField(t[T.CookedWeight], cooked, { cooked = it }, Modifier.weight(1f), "g", last = true)
            }
        }
        item {
            Section(t[T.Ingredients]) {
                ingredients.forEachIndexed { index, item -> Line(item.food.name, "${t.number(item.grams)} g", item.food.brand, onClick = { editing = index }) }
                FilledTonalButton({ adding = true }, Modifier.padding(top = 8.dp)) { Text(t[T.AddIngredient]) }
            }
        }
        if (ingredients.isNotEmpty() && count != null) item {
            Section(t[T.Portion]) {
                val food = NutritionMath.asFood(Recipe("", name, ingredients, count, t.parse(cooked)?.takeIf { it > 0 }))
                val grams = food.servingGrams ?: 100.0
                Nutrient.macros.forEach { n -> Line(t.of(n), food.per100g[n]?.let { t.amount(n, it * grams / 100) } ?: t[T.UnknownValue]) }
            }
        }
    }
    if (adding) Dialog({ adding = false }, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface { FoodSearch(t[T.AddIngredient], t[T.Add], { adding = false }) { food, grams -> ingredients = ingredients + Ingredient(food, grams); adding = false } }
    }
    editing?.let { index ->
        val item = ingredients[index]
        PortionSheet(item.food, item.grams, t[T.Save], { editing = null }, onDelete = { editing = null; ingredients = ingredients - item }) { grams ->
            editing = null
            ingredients = ingredients.toMutableList().also { it[index] = item.copy(grams = grams) }
        }
    }
    if (deleting) Confirm(t[T.Delete], t[T.DiscardWorkoutBody], t[T.Delete], { deleting = false }) { core.nutrition.deleteRecipe(id!!); go.back() }
}
