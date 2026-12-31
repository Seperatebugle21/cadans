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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.cadans.android.ui.Ground
import app.cadans.android.ui.LocalGround
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.parts.Panel
import app.cadans.android.ui.parts.Quiet
import app.cadans.model.Muscle
import app.cadans.text.T
import app.cadans.training.BodyMap
import app.cadans.training.BodyPart
import app.cadans.training.MuscleState
import app.cadans.training.Readiness
import app.cadans.training.WorkLevel

private val Loud = Color(0xFFFFC62E)

/** The more a muscle has to recover, the more it stands out. That also works without seeing the colours. */
fun Ground.of(readiness: Readiness?): Color = when (readiness) {
    Readiness.Tired -> Loud
    Readiness.Recovering -> ink.copy(alpha = 0.62f)
    else -> ink.copy(alpha = 0.2f)
}

/** The same for how much a muscle did. */
fun Ground.of(level: WorkLevel?): Color = when (level) {
    WorkLevel.Heavy -> Loud
    WorkLevel.Solid -> ink.copy(alpha = 0.72f)
    WorkLevel.Light -> ink.copy(alpha = 0.42f)
    null -> ink.copy(alpha = 0.14f)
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

/**
 * The front and the back of the body next to each other. [colour] says how a muscle looks and [chosen] which ones have a
 * line around them. With [spoken] a screen reader can choose every muscle by its name, else a list below has to do that.
 */
@Composable
fun Bodies(colour: (Muscle) -> Color, modifier: Modifier = Modifier, chosen: Set<Muscle> = emptySet(), spoken: String? = null, onPick: ((Muscle) -> Unit)? = null) {
    val t = LocalTexts.current
    val ground = LocalGround.current
    val haptic = LocalHapticFeedback.current
    val pick by rememberUpdatedState(onPick)
    val words = Modifier.clearAndSetSemantics {
        if (spoken == null) return@clearAndSetSemantics
        contentDescription = spoken
        stateDescription = chosen.joinToString { t.of(it) }
        customActions = Muscle.entries.map { muscle -> CustomAccessibilityAction(t.of(muscle)) { pick?.invoke(muscle); true } }
    }
    Row(modifier.then(words), Arrangement.spacedBy(20.dp)) {
        for (behind in listOf(false, true)) {
            val touch = if (onPick == null) Modifier else Modifier.pointerInput(behind) {
                detectTapGestures { at ->
                    val scale = size.width / BodyMap.WIDTH
                    BodyMap.at(at.x / scale, at.y / scale, behind)?.let {
                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        pick?.invoke(it)
                    }
                }
            }
            Canvas(Modifier.weight(1f).aspectRatio((BodyMap.WIDTH / BodyMap.HEIGHT).toFloat()).then(touch)) {
                scale(size.width / BodyMap.WIDTH.toFloat(), Offset.Zero) {
                    // The head and the body overlap, and what is see-through may not add up there.
                    whole.forEach { drawPath(it, ground.panel) }
                    (if (behind) back else front).forEach { (muscle, path) ->
                        drawPath(path, colour(muscle))
                        if (muscle in chosen) drawPath(path, ground.ink, style = Stroke(1.4f))
                    }
                }
            }
        }
    }
}

/** With the state of every muscle. */
@Composable
fun Bodies(states: List<MuscleState>, modifier: Modifier = Modifier, chosen: Muscle? = null, onPick: ((Muscle) -> Unit)? = null) {
    val ground = LocalGround.current
    val by = remember(states) { states.associate { it.muscle to it.readiness } }
    Bodies({ ground.of(by[it]) }, modifier, setOfNotNull(chosen), onPick = onPick)
}

/** Which side is which, below the two bodies. */
@Composable
fun Sides() {
    val t = LocalTexts.current
    Row(Modifier.fillMaxWidth().clearAndSetSemantics { }) {
        for (side in listOf(T.Body_Front, T.Body_Back)) Quiet(t[side], Modifier.weight(1f), TextAlign.Center)
    }
}

/** What the colours mean. */
@Composable
fun Legend(names: List<Pair<String, Color>>, modifier: Modifier = Modifier) = FlowRow(modifier, Arrangement.spacedBy(16.dp), Arrangement.spacedBy(4.dp)) {
    names.forEach { (name, colour) ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Dot(colour, 12.dp, 8.dp)
            Quiet(name)
        }
    }
}

@Composable
private fun Dot(colour: Color, size: Dp, room: Dp) = Box(Modifier.padding(end = room).size(size).clip(CircleShape).background(colour))

@Composable
fun ReadinessLegend(modifier: Modifier = Modifier) {
    val t = LocalTexts.current
    val ground = LocalGround.current
    Legend(Readiness.entries.map { t.of(it) to ground.of(it) }, modifier)
}

@Composable
fun WorkLegend(modifier: Modifier = Modifier) {
    val t = LocalTexts.current
    val ground = LocalGround.current
    Legend(WorkLevel.entries.map { t.of(it) to ground.of(it) }, modifier)
}

/** A muscle in the list below the map, with the colour that it has there. */
@Composable
fun MuscleRow(name: String, note: String, colour: Color, on: Boolean, onPick: () -> Unit) = Row(
    Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onPick).semantics { selected = on }.heightIn(min = 64.dp).padding(vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Dot(colour, 16.dp, 14.dp)
    Column(Modifier.weight(1f)) {
        Text(name, style = MaterialTheme.typography.titleMedium)
        Quiet(note)
    }
}

/** The muscle map on the page about health. It opens the page with everything about it. */
@Composable
fun BodyCard(states: List<MuscleState>, onOpen: () -> Unit) {
    val t = LocalTexts.current
    Panel(Modifier.padding(vertical = 8.dp), onOpen) {
        Text(t[T.MuscleMap], Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
        Bodies(states, Modifier.padding(vertical = 14.dp).widthIn(max = 420.dp).align(Alignment.CenterHorizontally))
        t.tired(states).forEach { Text(it, Modifier.padding(top = 2.dp), style = MaterialTheme.typography.bodyLarge) }
        ReadinessLegend(Modifier.padding(top = 12.dp))
    }
}
