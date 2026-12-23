package app.cadans.android.ui.health

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.cadans.android.ui.Ground
import app.cadans.android.ui.LocalGround
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.live
import app.cadans.android.ui.parts.Panel
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.rows
import app.cadans.model.Muscle
import app.cadans.text.T
import app.cadans.training.BodyMap
import app.cadans.training.BodyPart
import app.cadans.training.MuscleState
import app.cadans.training.Readiness

/** The more a muscle has to recover, the more it stands out. That also works without seeing the colours. */
private fun Ground.of(readiness: Readiness?): Color = when (readiness) {
    Readiness.Tired -> Color(0xFFFFC62E)
    Readiness.Recovering -> ink.copy(alpha = 0.62f)
    else -> ink.copy(alpha = 0.2f)
}

private fun path(parts: List<BodyPart>): Path = Path().apply {
    parts.forEach { part ->
        val c = part.curve.map(Double::toFloat)
        moveTo(c[0], c[1])
        for (i in 2 until c.size step 6) cubicTo(c[i], c[i + 1], c[i + 2], c[i + 3], c[i + 4], c[i + 5])
        close()
    }
}

private val whole by lazy { BodyMap.outline.map { path(listOf(it)) } }
private val front by lazy { BodyMap.front.groupBy { it.muscle!! }.mapValues { path(it.value) } }
private val back by lazy { BodyMap.back.groupBy { it.muscle!! }.mapValues { path(it.value) } }

/** The front and the back of the body next to each other, with the state of every muscle. */
@Composable
private fun Bodies(states: List<MuscleState>, modifier: Modifier = Modifier, chosen: Muscle? = null, onPick: ((Muscle) -> Unit)? = null) {
    val ground = LocalGround.current
    val by = remember(states) { states.associate { it.muscle to it.readiness } }
    val haptic = LocalHapticFeedback.current
    Row(modifier.clearAndSetSemantics { }, Arrangement.spacedBy(20.dp)) {
        for (behind in listOf(false, true)) {
            val touch = if (onPick == null) Modifier else Modifier.pointerInput(behind) {
                detectTapGestures { at ->
                    val scale = size.width / BodyMap.WIDTH
                    BodyMap.at(at.x / scale, at.y / scale, behind)?.let {
                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        onPick(it)
                    }
                }
            }
            Canvas(Modifier.weight(1f).aspectRatio((BodyMap.WIDTH / BodyMap.HEIGHT).toFloat()).then(touch)) {
                scale(size.width / BodyMap.WIDTH.toFloat(), Offset.Zero) {
                    // The head and the body overlap, and what is see-through may not add up there.
                    whole.forEach { drawPath(it, ground.panel) }
                    (if (behind) back else front).forEach { (muscle, path) ->
                        drawPath(path, ground.of(by[muscle]))
                        if (muscle == chosen) drawPath(path, ground.ink, style = Stroke(1.4f))
                    }
                }
            }
        }
    }
}

@Composable
private fun Legend(modifier: Modifier = Modifier) {
    val t = LocalTexts.current
    val ground = LocalGround.current
    FlowRow(modifier, Arrangement.spacedBy(16.dp), Arrangement.spacedBy(4.dp)) {
        Readiness.entries.forEach { readiness ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.padding(end = 8.dp).size(12.dp).clip(CircleShape).background(ground.of(readiness)))
                Quiet(t.of(readiness))
            }
        }
    }
}

/** The muscle map on the page about health. It opens the page with everything about it. */
@Composable
fun BodyCard(states: List<MuscleState>, onOpen: () -> Unit) {
    val t = LocalTexts.current
    Panel(Modifier.padding(vertical = 8.dp), onOpen) {
        Text(t[T.Body_Title], Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
        Bodies(states, Modifier.padding(vertical = 14.dp).widthIn(max = 420.dp).align(Alignment.CenterHorizontally))
        t.tired(states).forEach { Text(it, Modifier.padding(top = 2.dp), style = MaterialTheme.typography.bodyLarge) }
        Legend(Modifier.padding(top = 12.dp))
    }
}

@Composable
fun BodyScreen(go: Navigator) {
    val t = LocalTexts.current
    val ground = LocalGround.current
    val states = live { it.training.muscles() }
    var chosen by rememberSaveable { mutableStateOf<Muscle?>(null) }
    Screen(t[T.Body_Title], go::back) {
        if (states == null) return@Screen
        item {
            Column {
                Bodies(states, Modifier.padding(vertical = 8.dp).widthIn(max = 520.dp).align(Alignment.CenterHorizontally), chosen) { chosen = if (chosen == it) null else it }
                Row(Modifier.fillMaxWidth().clearAndSetSemantics { }) {
                    for (side in listOf(T.Body_Front, T.Body_Back)) Quiet(t[side], Modifier.weight(1f), TextAlign.Center)
                }
                Legend(Modifier.padding(top = 14.dp))
                val state = states.firstOrNull { it.muscle == chosen }
                Panel(Modifier.padding(top = 14.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
                    if (state == null) Text(t[T.Body_Tap], style = MaterialTheme.typography.bodyLarge) else {
                        Text("${t.of(state.muscle)}: ${t.of(state.readiness).replaceFirstChar(Char::lowercase)}", style = MaterialTheme.typography.titleMedium)
                        Quiet(t.about(state), Modifier.padding(top = 2.dp))
                    }
                }
            }
        }
        rows(states.sortedBy { -it.tired }, { it.muscle }) { state ->
            val on = state.muscle == chosen
            Row(
                Modifier.fillMaxWidth().clickable(role = Role.Button) { chosen = if (on) null else state.muscle }.semantics { selected = on }.heightIn(min = 64.dp).padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.padding(end = 14.dp).size(16.dp).clip(CircleShape).background(ground.of(state.readiness)))
                Column(Modifier.weight(1f)) {
                    Text(t.of(state.muscle), style = MaterialTheme.typography.titleMedium)
                    Quiet(listOf(t.of(state.readiness), t.about(state)).joinToString(" · "))
                }
            }
        }
        item { Quiet(t[T.Body_How], Modifier.padding(top = 16.dp)) }
    }
}
