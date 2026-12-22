package app.cadans.android.ui.food

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.live
import app.cadans.android.ui.onboarding.Label
import app.cadans.android.ui.parts.Button
import app.cadans.android.ui.parts.Chart
import app.cadans.android.ui.parts.Flush
import app.cadans.android.ui.parts.Line
import app.cadans.android.ui.parts.NumberField
import app.cadans.android.ui.parts.Panel
import app.cadans.android.ui.parts.Point
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Reference
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.Section
import app.cadans.android.ui.parts.SoftButton
import app.cadans.android.ui.parts.Stepper
import app.cadans.app.DayValue
import app.cadans.model.Nutrient
import app.cadans.model.NutritionTarget
import app.cadans.nutrition.TargetProposal
import app.cadans.nutrition.Targets
import app.cadans.text.T
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus

private data class TargetData(val target: NutritionTarget, val proposal: TargetProposal?, val minor: Boolean, val energy: List<DayValue>, val below: Boolean)

@Composable
fun TargetsScreen(go: Navigator) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val data = live { c ->
        val today = c.store.now.today()
        TargetData(c.profiles.target(), c.profiles.suggestedTarget(), c.profiles.profile()?.ageBandOn(today)?.isMinor ?: true, c.nutrition.trend(Nutrient.Energy, today.minus(29, DateTimeUnit.DAY), today), c.profiles.targetWarning() != null)
    }
    Screen(t[T.Targets], go::back) {
        if (data == null) return@Screen
        val target = data.target
        item {
            if (target.energyKcal != null) {
                Quiet(t[if (target.manual) T.TargetManual else T.TargetSuggested])
                Line(t.of(Nutrient.Energy), t.kcal(target.energyKcal!!.toDouble()), t.of(target.aim).takeIf { !target.manual })
                if (data.below) Below(data.proposal)
            }
            listOf(Nutrient.Protein to target.proteinG, Nutrient.Carbs to target.carbsG, Nutrient.Fat to target.fatG, Nutrient.Fiber to target.fiberG).forEach { (n, v) -> if (v != null) Line(t.of(n), "$v g") }
        }
        data.proposal?.let { p ->
            item {
                Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    p.notes.forEach { Quiet(t.of(it)) }
                    if (p.restingKcal != null && p.maintenanceKcal != null) Quiet(t.with(T.TargetHow, p.restingKcal!!, p.maintenanceKcal!!))
                    if (target.manual) SoftButton(core.profiles::useSuggestedTarget) { Text(t[T.UseSuggested]) }
                }
            }
        }
        if (!data.minor) item { Manual(target, data.proposal) }
        item { Section(t[T.WaterGoal]) { Stepper("ml", target.waterMl, 500..6000, 250) { core.profiles.setWaterGoal(it) } } }
        if (data.energy.size > 1) item {
            Section(t.of(Nutrient.Energy)) {
                val byDay = data.energy.associateBy { it.day }
                val first = data.energy.first().day
                val days = generateSequence(first) { d -> kotlinx.datetime.LocalDate.fromEpochDays(d.toEpochDays() + 1) }.takeWhile { it <= data.energy.last().day }.toList()
                Chart(days.mapIndexed { i, d -> Point(i.toDouble(), t.date(d), byDay[d]?.value) }, t::kcal, t.of(Nutrient.Energy), bars = true, reference = target.energyKcal?.let { Reference(it.toDouble(), t.with(T.GoalValue, t.number(it.toDouble()))) })
            }
        }
    }
}

/** For a target that somebody set lower than the advice. It says so once and keeps the reasons at hand. */
@Composable
private fun Below(proposal: TargetProposal?) {
    val core = LocalCore.current
    val t = LocalTexts.current
    var why by remember { mutableStateOf(false) }
    Quiet(t[T.BelowAdvice])
    if (why) t.whyNotLower(proposal, core.profiles.lowestAdvised()).forEach { Text(it, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyLarge) }
    Flush({ why = !why }) { Text(t[if (why) T.Close else T.InsistTitle]) }
}

@Composable
private fun Manual(target: NutritionTarget, proposal: TargetProposal?) {
    val core = LocalCore.current
    val t = LocalTexts.current
    var energy by remember(target) { mutableStateOf(target.energyKcal?.toString() ?: "") }
    var protein by remember(target) { mutableStateOf(target.proteinG?.toString() ?: "") }
    var carbs by remember(target) { mutableStateOf(target.carbsG?.toString() ?: "") }
    var fat by remember(target) { mutableStateOf(target.fatG?.toString() ?: "") }
    var problem by remember(target) { mutableStateOf<Targets.ManualProblem?>(null) }
    var warned by remember(target) { mutableStateOf(false) }

    fun save(insist: Boolean) {
        problem = core.profiles.setManualTarget(target.copy(energyKcal = energy.toIntOrNull(), proteinG = protein.toIntOrNull(), carbsG = carbs.toIntOrNull(), fatG = fat.toIntOrNull(), manual = true), insist)
    }
    Column {
        Label(T.TargetManual)
        NumberField(t.of(Nutrient.Energy), energy, { energy = it; problem = null; warned = false }, Modifier.fillMaxWidth(), "kcal", whole = true, error = problem?.let(t::of))
        listOf(Triple(Nutrient.Protein, protein) { v: String -> protein = v }, Triple(Nutrient.Carbs, carbs) { v: String -> carbs = v }, Triple(Nutrient.Fat, fat) { v: String -> fat = v }).forEach { (nutrient, value, change) ->
            NumberField(t.of(nutrient), value, change, Modifier.fillMaxWidth(), "g", whole = true, last = nutrient == Nutrient.Fat)
        }
        if (problem?.mayInsist == true && warned) Panel(Modifier.padding(top = 12.dp)) {
            // The decision is theirs, but only after reading what speaks against it.
            Text(t[T.InsistTitle], Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            t.whyNotLower(proposal, core.profiles.lowestAdvised()).forEach { Text(it, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyLarge) }
            FlowRow(Modifier.padding(top = 16.dp), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
                core.profiles.lowestAdvised()?.let { lowest -> Button({ energy = "$lowest"; save(false) }) { Text(t.with(T.InsistInstead, t.kcal(lowest.toDouble()))) } }
                SoftButton({ save(true) }) { Text(t.with(T.InsistConfirm, t.kcal((energy.toIntOrNull() ?: 0).toDouble()))) }
            }
        } else FlowRow(Modifier.padding(top = 12.dp), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
            Button({ save(false) }, enabled = energy.toIntOrNull() != null) { Text(t[T.Save]) }
            if (problem?.mayInsist == true) SoftButton({ warned = true }) { Text(t[T.Insist]) }
        }
    }
}
