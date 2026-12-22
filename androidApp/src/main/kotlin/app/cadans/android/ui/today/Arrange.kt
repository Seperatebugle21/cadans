package app.cadans.android.ui.today

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.cadans.android.R
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.live
import app.cadans.android.ui.parts.Flush
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.rows
import app.cadans.home.HomeCard
import app.cadans.home.HomeLayout
import app.cadans.text.T

/** Buttons instead of dragging, so it works the same with a screen reader or a keyboard. */
@Composable
fun ArrangeScreen(go: Navigator) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val haptics = LocalHapticFeedback.current
    val state = live { c ->
        val layout = c.profiles.homeLayout()
        val shown = c.homeCards(workoutActive = false, coachHasNews = false)
        val order = if (layout.order.isEmpty()) shown + layout.hidden else layout.order + HomeCard.entries.filter { it !in layout.order }
        HomeLayout(order, layout.hidden)
    }
    Screen(t[T.CustomizeHome], go::back) {
        if (state == null) return@Screen
        item { Quiet(t[T.CustomizeHomeBody], Modifier.padding(bottom = 8.dp)) }
        rows(state.order, { it }) { card ->
            val index = state.order.indexOf(card)
            fun move(by: Int) {
                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                val order = state.order.toMutableList()
                order.add(index + by, order.removeAt(index))
                core.profiles.saveHomeLayout(order, state.hidden)
            }
            Row(Modifier.fillMaxWidth().heightIn(min = 60.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(t.of(card), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                IconButton({ move(-1) }, enabled = index > 0) { Icon(painterResource(R.drawable.ic_keyboard_arrow_up), "${t[T.MoveUp]}: ${t.of(card)}") }
                IconButton({ move(1) }, enabled = index < state.order.lastIndex) { Icon(painterResource(R.drawable.ic_keyboard_arrow_down), "${t[T.MoveDown]}: ${t.of(card)}") }
                Switch(card !in state.hidden, { on -> core.profiles.saveHomeLayout(state.order, if (on) state.hidden - card else state.hidden + card) }, Modifier.padding(start = 8.dp).semantics { contentDescription = "${t[T.ShowCard]}: ${t.of(card)}" })
            }
        }
        item { Flush(core.profiles::resetHomeLayout, Modifier.padding(top = 12.dp)) { Text(t[T.LetAppDecide]) } }
    }
}
