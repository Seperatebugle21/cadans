package app.cadans.android.ui.coach

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.cadans.android.R
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.Route
import app.cadans.android.ui.parts.Button
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Round
import app.cadans.android.ui.parts.Segments
import app.cadans.android.ui.parts.SoftButton
import app.cadans.coach.WeekMenu
import app.cadans.text.T

/** The menu in an answer of Coach, one day at a time. [onChange] hears about everything that somebody changes in it. */
@Composable
fun MenuBlock(first: WeekMenu, go: Navigator, onChange: (WeekMenu) -> Unit) {
    val core = LocalCore.current
    val t = LocalTexts.current
    var menu by remember { mutableStateOf(first) }
    var picked by rememberSaveable { mutableIntStateOf(0) }
    val goal = remember { core.profiles.target().energyKcal != null }
    val open = menu.added.isEmpty()

    fun show(new: WeekMenu) {
        menu = new
        onChange(new)
    }

    Column(Modifier.fillMaxWidth().animateContentSize()) {
        Segments(menu.days.indices.toList(), picked, { t.weekdayShort(menu.days[it].day) }) { picked = it }
        val day = menu.days[picked]
        Row(Modifier.padding(top = 10.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(t.with(T.DateWithWeekday, t.weekday(day.day).replaceFirstChar { it.uppercase() }, t.date(day.day)), Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            if (goal) Quiet(t.kcal(day.energyKcal))
        }
        day.meals.forEachIndexed { index, meal ->
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    Quiet(if (meal.fixed) "${t.of(meal.meal)} · ${t[T.Menu_Fixed]}" else t.of(meal.meal))
                    Text(meal.idea.name, style = MaterialTheme.typography.titleMedium)
                    Quiet(t.about(meal.idea))
                }
                if (open && !meal.fixed) Round(R.drawable.ic_autorenew, "${t[T.Menu_Swap]}: ${meal.idea.name}", { show(core.menus.swap(menu, day.day, index)) })
            }
        }
        if (!open) Text(t[T.Menu_Added], Modifier.padding(top = 10.dp), style = MaterialTheme.typography.bodyLarge)
        FlowRow(Modifier.padding(top = 14.dp), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
            if (menu.full || !open) Button({ go.open(Route.Shopping) }) { Text(t[T.ShoppingList]) } else Button({ show(core.menus.plan(menu)) }) { Text(t[T.Menu_Plan]) }
            if (!open) SoftButton({ show(core.menus.undo(menu)) }) { Text(t[T.Menu_Undo]) } else if (!menu.full) SoftButton({ show(core.menus.other(menu)) }) { Text(t[T.Menu_Other]) }
        }
    }
}
