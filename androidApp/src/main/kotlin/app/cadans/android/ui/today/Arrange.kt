package app.cadans.android.ui.today

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.cadans.android.R
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalGround
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.Painted
import app.cadans.android.ui.groundOf
import app.cadans.android.ui.live
import app.cadans.android.ui.parts.Fitted
import app.cadans.android.ui.parts.Flush
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Round
import app.cadans.android.ui.parts.Screen
import app.cadans.home.Home
import app.cadans.home.Place
import app.cadans.text.T

/** Buttons instead of dragging, so it works the same with a screen reader or a keyboard. */
@Composable
fun ArrangeScreen(go: Navigator) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val haptics = LocalHapticFeedback.current
    val state = live { it.homeArrangement() }
    Screen(t[T.CustomizeHome], go::back) {
        if (state == null) return@Screen
        item { Quiet(t[T.CustomizeHomeBody], Modifier.padding(bottom = 8.dp)) }
        items(state.order.size, key = { state.order[it] }) { at ->
            val card = state.order[at]
            val index = at
            fun move(by: Int) {
                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                val order = state.order.toMutableList()
                order.add(index + by, order.removeAt(index))
                core.profiles.saveHomeLayout(order, state.hidden)
            }
            val shown = card !in state.hidden
            Painted(card.place) {
                val ground = LocalGround.current
                val color by animateColorAsState(ground.field.copy(alpha = if (shown) 1f else 0.25f).compositeOver(groundOf(Place.Home).field), label = "card")
                val ink = if (shown) ground.ink else groundOf(Place.Home).quiet
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp).background(color, MaterialTheme.shapes.large).then(if (card.place == Place.Home) Modifier.border(2.dp, ground.rule, MaterialTheme.shapes.large) else Modifier).padding(start = 20.dp, end = 12.dp).heightIn(min = 68.dp),
                    Arrangement.spacedBy(6.dp), Alignment.CenterVertically,
                ) {
                    Fitted(t.of(card), Modifier.weight(1f), MaterialTheme.typography.titleMedium, ink)
                    Round(R.drawable.ic_keyboard_arrow_up, "${t[T.MoveUp]}: ${t.of(card)}", { move(-1) }, enabled = index > 0)
                    Round(R.drawable.ic_keyboard_arrow_down, "${t[T.MoveDown]}: ${t.of(card)}", { move(1) }, enabled = index < state.order.lastIndex)
                    Switch(shown, { on -> core.profiles.saveHomeLayout(state.order, if (on) state.hidden - card else state.hidden + card) }, Modifier.semantics { contentDescription = "${t[T.ShowCard]}: ${t.of(card)}" })
                }
            }
        }
        item { Flush(core.profiles::resetHomeLayout, Modifier.padding(top = 12.dp)) { Text(t[T.LetAppDecide]) } }
    }
}
