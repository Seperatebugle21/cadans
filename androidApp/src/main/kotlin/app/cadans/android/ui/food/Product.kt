package app.cadans.android.ui.food

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalGround
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.Painted
import app.cadans.android.ui.Route
import app.cadans.android.ui.coach.Ask
import app.cadans.android.ui.live
import app.cadans.android.ui.onboarding.Toggle
import app.cadans.android.ui.parts.Button
import app.cadans.android.ui.parts.Empty
import app.cadans.android.ui.parts.Entry
import app.cadans.android.ui.parts.Flush
import app.cadans.android.ui.parts.Headline
import app.cadans.android.ui.parts.Line
import app.cadans.android.ui.parts.Panel
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.Section
import app.cadans.android.ui.parts.Segments
import app.cadans.android.ui.parts.SoftButton
import app.cadans.android.ui.parts.rows
import app.cadans.app.FoodWishes
import app.cadans.app.Lookup
import app.cadans.app.ProductCard
import app.cadans.app.ProductFound
import app.cadans.coach.Diet
import app.cadans.home.Place
import app.cadans.product.Allergen
import app.cadans.store.Days
import app.cadans.text.ProductLine
import app.cadans.text.T
import app.cadans.text.perPortion
import app.cadans.text.productAllergens
import app.cadans.text.productFit
import app.cadans.text.productMore
import app.cadans.text.productScores
import app.cadans.text.productValues
import app.cadans.text.wishes
import kotlinx.coroutines.launch

/** Everything about one product, and questions about it. */
@Composable
fun ProductScreen(go: Navigator, code: String) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val haptics = LocalHapticFeedback.current
    var online by remember { mutableStateOf(core.products.online) }
    var again by remember { mutableIntStateOf(0) }
    var found by remember { mutableStateOf(core.products.known(code)?.let { ProductFound(Lookup.Found, it) }) }
    var looking by remember { mutableStateOf(true) }
    var perPortion by rememberSaveable { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }
    var portion by remember { mutableStateOf<T?>(null) }
    var added by remember { mutableStateOf<T?>(null) }
    val scope = rememberCoroutineScope()
    val wishes = live { it.products.wishes() }
    LaunchedEffect(code, online, again) {
        looking = true
        found = core.products.find(code)
        looking = false
    }
    val product = found?.product
    Screen(product?.food?.name ?: t[T.ScanProduct], go::back) {
        if (product == null) {
            item { if (looking) Looking() else Nothing(code, online, found?.lookup == Lookup.Failed, { again++ }) { creating = true } }
            if (!looking && !online) item { AskOnline { core.products.online = true; online = true } }
            return@Screen
        }
        listOfNotNull(product.food.brand, product.quantity).joinToString(" · ").takeIf { it.isNotEmpty() }?.let { item { Quiet(it, Modifier.padding(bottom = 14.dp)) } }
        item { Verdict(remember(product, wishes, t) { core.talk.product.card(product) }) }
        item {
            FlowRow(Modifier.padding(vertical = 14.dp), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
                Button({ portion = T.ProductToday }) { Text(t[if (added == T.ProductToday) T.ProductAdded else T.ProductToday]) }
                SoftButton({ portion = T.ProductTomorrow }) { Text(t[if (added == T.ProductTomorrow) T.ProductAdded else T.ProductTomorrow]) }
            }
        }
        when {
            !online -> item { AskOnline { core.products.online = true; online = true } }
            looking -> item { Looking() }
            found?.lookup == Lookup.Partly -> item {
                Column {
                    Quiet(t[T.ProductOffline])
                    Flush({ again++ }) { Text(t[T.Retry]) }
                }
            }
        }
        item { Ask(emptyList(), go, product) }
        item {
            Section(t[T.ProductValues]) {
                val lines = t.productValues(product, perPortion)
                if (lines.isEmpty()) {
                    Quiet(t[T.ProductNoValues])
                    SoftButton({ creating = true }, Modifier.padding(top = 10.dp)) { Text(t[T.CreateFood]) }
                } else {
                    Segments(listOf(false, true), perPortion, { if (it) t.perPortion(product) else t[if (product.liquid) T.Per100ml else T.Per100g] }) { perPortion = it }
                    Lines(lines)
                }
            }
        }
        product.facts?.let { facts ->
            item {
                Section(t[T.ProductIngredients]) {
                    facts.ingredients?.let { SelectionContainer { Text(it, style = MaterialTheme.typography.bodyLarge) } } ?: Quiet(t[T.ProductNoIngredients])
                }
            }
            item { Section(t[T.ProductAllergens]) { Lines(t.productAllergens(facts)) } }
            if (facts.ingredients != null || facts.additives.isNotEmpty()) item {
                Section(t[T.ProductAdditives]) {
                    if (facts.additives.isEmpty()) Quiet(t[T.ProductAdditivesNone])
                    facts.additives.forEach { Text(it, Modifier.padding(vertical = 4.dp), style = MaterialTheme.typography.bodyLarge) }
                }
            }
            t.productScores(facts).takeIf { it.isNotEmpty() }?.let { item { Section(t[T.ProductScores]) { Lines(it) } } }
            t.productFit(facts).takeIf { it.isNotEmpty() }?.let { item { Section(t[T.ProductFit]) { Lines(it) } } }
            item { Section(t[T.ProductMore]) { Lines(t.productMore(product)) } }
        }
        item {
            Column(Modifier.padding(top = 20.dp)) {
                wishes?.let { Entry(t[T.AvoidTitle], t.wishes(it)) { go.open(Route.Avoid) } }
                Quiet(t[T.ProductFrom], Modifier.padding(top = 14.dp))
                product.facts?.changedAtMs?.let { Quiet(t.with(T.ProductChanged, t.dateLong(core.store.now.dayOf(it)))) }
            }
        }
    }
    portion?.let { day ->
        PortionSheet(product?.food ?: return@let, product.portion, t[day], { portion = null }) { grams ->
            val today = core.store.now.today()
            core.nutrition.log(product.food, grams, core.nutrition.mealNow(), if (day == T.ProductToday) today else Days.shift(today, 1))
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            added = day
            portion = null
        }
    }
    if (creating) FoodForm(t[T.CreateFood], code, full = true, { creating = false }, product?.food ?: core.products.nameOnly(code)) { typed ->
        val food = core.nutrition.createFood(typed.name, typed.brand, typed.barcode, typed.nutrients, typed.serving)
        if (typed.share) scope.launch { core.products.share(food) }
        creating = false
        again++
    }
}

/** The colour changes when there is something in it that this person does not eat, and the text says so too. */
@Composable
private fun Verdict(card: ProductCard) = Painted(if (card.warning) Place.Blush else Place.Health) {
    Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).background(LocalGround.current.field).padding(24.dp).semantics(mergeDescendants = true) {}, Arrangement.spacedBy(10.dp)) {
        Headline(card.title, style = MaterialTheme.typography.headlineLarge)
        card.lines.forEach { Text(it, style = MaterialTheme.typography.bodyLarge) }
    }
}

/** Nothing leaves the phone before somebody chose that. */
@Composable
internal fun AskOnline(onYes: () -> Unit) {
    val t = LocalTexts.current
    Panel {
        Text(t[T.ProductOnlineTitle], style = MaterialTheme.typography.titleLarge)
        Text(t[T.ProductOnlineBody], Modifier.padding(vertical = 10.dp), style = MaterialTheme.typography.bodyLarge)
        Button(onYes) { Text(t[T.ProductOnlineYes]) }
    }
}

@Composable
internal fun Looking() = Row(Modifier.semantics(mergeDescendants = true) {}.padding(vertical = 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
    CircularProgressIndicator(Modifier.size(22.dp), LocalGround.current.ink, strokeWidth = 3.dp)
    Quiet(LocalTexts.current[T.ProductLoading])
}

@Composable
private fun Nothing(code: String, online: Boolean, failed: Boolean, onRetry: () -> Unit, onCreate: () -> Unit) {
    val t = LocalTexts.current
    if (online && failed) Empty(null, t[T.ProductNowhere], t[T.Retry], onRetry) else Empty(t[T.ProductUnknown], "${t[T.ProductUnknownBody]} ($code)", t[T.CreateFood], onCreate)
}

@Composable
private fun Lines(lines: List<ProductLine>) = lines.forEach { Line(it.label, it.value, it.note) }

/** What somebody does not eat, for the coach. */
@Composable
fun AvoidScreen(go: Navigator) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val wishes = live { it.products.wishes() }

    fun save(wishes: FoodWishes) = core.products.saveWishes(wishes.avoids, wishes.diet)
    Screen(t[T.AvoidTitle], go::back) {
        if (wishes == null) return@Screen
        item { Quiet(t[T.AvoidBody], Modifier.padding(bottom = 8.dp)) }
        item { Segments(Diet.entries, wishes.diet, { t.of(it) }) { save(wishes.copy(diet = it)) } }
        item { Section(t[T.ProductAllergens]) {} }
        rows(Allergen.entries, { it }) { allergen ->
            val on = allergen in wishes.avoids
            Toggle(t.of(allergen), null, on) { save(wishes.copy(avoids = if (on) wishes.avoids - allergen else wishes.avoids + allergen)) }
        }
        item { Quiet(t[T.ProductFrom], Modifier.padding(top = 14.dp)) }
    }
}
