package app.cadans.android.ui.parts

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.cadans.android.R
import app.cadans.android.ui.LocalGround
import app.cadans.android.ui.LocalReducedMotion
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Painted
import app.cadans.android.ui.groundOf
import app.cadans.android.ui.training.rememberSounds
import app.cadans.android.workout.Sounds
import app.cadans.home.Place
import app.cadans.text.T
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** A broken record is worth a moment: a banner, paper in the air, a sound and a tap. It takes no touch away from the page. */
@Stable
class Party internal constructor(private val onBegin: () -> Unit) {
    internal var cheer by mutableStateOf<Cheer?>(null)

    /** [text] says which record it is. */
    fun begin(text: String) {
        cheer = Cheer(text)
        onBegin()
    }
}

/** Not a data class: the same record twice is two parties. */
internal class Cheer(val text: String)

@Composable
fun rememberParty(): Party {
    val haptics = LocalHapticFeedback.current
    val play = rememberSounds()
    return remember(haptics, play) {
        Party {
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            play(Sounds.Cue.Done)
        }
    }
}

/** Where the party shows, on top of everything else of a page. */
@Composable
fun BoxScope.Celebration(party: Party) {
    val cheer = party.cheer
    val still = LocalReducedMotion.current
    LaunchedEffect(cheer) {
        if (cheer == null) return@LaunchedEffect
        delay(SHOWN)
        party.cheer = null
    }
    if (cheer != null && !still) Confetti(cheer)
    // What it said stays readable while it leaves.
    var last by remember { mutableStateOf("") }
    if (cheer != null) last = cheer.text
    AnimatedVisibility(
        cheer != null, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 68.dp, start = 16.dp, end = 16.dp),
        enter = if (still) fadeIn() else slideInVertically(bounce()) { -it } + fadeIn(), exit = if (still) fadeOut() else slideOutVertically(settle()) { -it } + fadeOut(),
    ) {
        Painted(Place.Night) {
            val ground = LocalGround.current
            Row(
                Modifier.widthIn(max = 520.dp).fillMaxWidth().clip(MaterialTheme.shapes.large).background(ground.field).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Assertive }.padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(48.dp).background(ground.pop, CircleShape), contentAlignment = Alignment.Center) { Glyph(R.drawable.ic_trophy, ground.onPop, Modifier.size(26.dp)) }
                Column(Modifier.padding(start = 14.dp)) {
                    Text(LocalTexts.current[T.BestNew], color = ground.ink, style = MaterialTheme.typography.titleLarge)
                    Text(last, color = ground.ink, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

private const val SHOWN = 4_500L
private const val FLIGHT = 2_600

private class Piece(val angle: Double, val speed: Float, val colour: Int, val wide: Float, val tall: Float, val turns: Float, val sway: Float)

/** Pieces of paper that jump up from below and fall down again, in the colours of the app. */
@Composable
private fun Confetti(cheer: Cheer) {
    val colours = listOf(Place.Training, Place.Food, Place.Health, Place.Sky, Place.Blush, Place.Friends).map { groundOf(it).field } + Color(0xFFFFC62E)
    val pieces = remember(cheer) {
        val random = Random(cheer.hashCode())
        List(70) { Piece(PI * (1.18 + 0.64 * random.nextDouble()), 0.55f + 0.75f * random.nextFloat(), it % colours.size, 7f + 6f * random.nextFloat(), 11f + 9f * random.nextFloat(), (random.nextFloat() - 0.5f) * 6, random.nextFloat() * 6) }
    }
    val time = remember(cheer) { Animatable(0f) }
    LaunchedEffect(cheer) { time.animateTo(1f, tween(FLIGHT, easing = LinearEasing)) }
    Canvas(Modifier.fillMaxSize().clearAndSetSemantics { }) {
        val t = time.value
        if (t <= 0f || t >= 1f) return@Canvas
        pieces.forEach { piece ->
            // Up with its own speed, and down with the same weight for all.
            val x = size.width / 2 + (cos(piece.angle) * piece.speed * size.width * 0.95f * t).toFloat() + sin(t * 9 + piece.sway) * 10.dp.toPx()
            val y = size.height * (0.92f + (sin(piece.angle) * piece.speed * 1.9f * t).toFloat() + 1.75f * t * t)
            val box = Size(piece.wide.dp.toPx(), piece.tall.dp.toPx() * (0.35f + 0.65f * kotlin.math.abs(cos(t * 11 + piece.sway))))
            rotate(360 * piece.turns * t, Offset(x, y)) {
                drawRoundRect(colours[piece.colour], Offset(x - box.width / 2, y - box.height / 2), box, CornerRadius(2.dp.toPx()), alpha = ((1 - t) * 4).coerceIn(0f, 1f))
            }
        }
    }
}
