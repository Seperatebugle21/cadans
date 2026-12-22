package app.cadans.android.ui.parts

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.cadans.android.ui.LocalReducedMotion
import app.cadans.text.T
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

/** Everything moves on two springs: [bounce] for what a finger touches, [settle] for what takes a new place. */
fun <T> bounce() = spring<T>(dampingRatio = 0.58f, stiffness = 420f)
fun <T> settle() = spring<T>(dampingRatio = 0.84f, stiffness = 260f)

/** Whatever can be touched gives way under the finger. With a keyboard the focus shows as a line around it. */
object SpringPress : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = PressNode(interactionSource)
    override fun equals(other: Any?) = other === this
    override fun hashCode() = 7
}

private class PressNode(private val source: InteractionSource) :
    Modifier.Node(),
    DrawModifierNode {
    private val pressed = Animatable(1f)
    private var focused by mutableStateOf(false)

    override fun onAttach() {
        coroutineScope.launch {
            source.interactions.collect { now ->
                when (now) {
                    is PressInteraction.Press -> launch { pressed.animateTo(0.955f, spring(1f, 1200f)) }
                    is PressInteraction.Release, is PressInteraction.Cancel -> launch { pressed.animateTo(1f, spring(0.42f, 520f)) }
                    is FocusInteraction.Focus -> focused = true
                    is FocusInteraction.Unfocus -> focused = false
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        scale(pressed.value) { this@draw.drawContent() }
        if (focused) drawRoundRect(Color.Black, cornerRadius = CornerRadius(20.dp.toPx()), style = Stroke(6.dp.toPx()))
        if (focused) drawRoundRect(Color.White, cornerRadius = CornerRadius(20.dp.toPx()), style = Stroke(2.dp.toPx()))
    }
}

/** What stands on a screen when it opens comes up one after the other. What is scrolled to later is simply there. */
@Stable
class Arrival {
    var over by mutableStateOf(false)
}

val LocalArrival = compositionLocalOf<Arrival?> { null }

@Composable
fun rememberArrival(ready: Boolean = true): Arrival {
    val arrival = remember { Arrival() }
    LaunchedEffect(ready) {
        if (!ready) return@LaunchedEffect
        delay(500)
        arrival.over = true
    }
    return arrival
}

@Composable
fun Modifier.arrive(index: Int, far: Dp = 56.dp, fades: Boolean = true): Modifier {
    val arrival = LocalArrival.current
    if (LocalReducedMotion.current || arrival == null) return this
    val left = remember { Animatable(if (arrival.over) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (left.value == 0f) return@LaunchedEffect
        delay(index.coerceAtMost(9) * 50L)
        left.animateTo(0f, settle())
    }
    return graphicsLayer {
        translationY = left.value * far.toPx()
        if (fades) alpha = (1f - left.value * 1.2f).coerceIn(0f, 1f)
    }
}

/** From 0 to 1 when something appears, for bars that grow and lines that draw themselves. */
@Composable
fun rememberGrowth(vararg keys: Any?, order: Int = 0): () -> Float {
    if (LocalReducedMotion.current) return { 1f }
    val grown = remember(*keys) { Animatable(0f) }
    LaunchedEffect(*keys) {
        delay(120L + order * 45L)
        grown.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 170f))
    }
    return { grown.value }
}

/**
 * Slow, for water. It moves for a while when it appears or when [keys] change, and then lies still: for ever would only
 * cost battery. Whole rounds of [ms], so that it always ends in the same place.
 */
@Composable
fun rememberDrift(ms: Int = 5200, vararg keys: Any?): () -> Float {
    if (LocalReducedMotion.current) return { 0f }
    val rounds = remember { Animatable(0f) }
    LaunchedEffect(*keys) {
        val more = (12_000f / ms).roundToInt().coerceAtLeast(1)
        rounds.animateTo(ceil(rounds.value) + more, tween((more * ms * 1.35f).toInt(), easing = CubicBezierEasing(0.3f, 0.4f, 0.6f, 1f)))
    }
    return { rounds.value.mod(1f) }
}

private class Wheels {
    /** One wheel for each digit, counted from the right, so that 999 and 1000 share the last three. */
    val all = mutableStateMapOf<Int, Animatable<Float, *>>()

    suspend fun turn(text: String, still: Boolean) = coroutineScope {
        text.filter { it in '0'..'9' }.reversed().forEachIndexed { place, digit ->
            val wheel = all.getOrPut(place) { Animatable(if (still) (digit - '0').toFloat() else 0f) }
            // The short way round, so 9 becomes 0 with one step.
            val now = wheel.value
            val steps = (digit - '0' - now + 5f).mod(10f) - 5f
            val target = if (now == 0f) (digit - '0').toFloat() else (now + steps).roundToInt().toFloat()
            launch { if (still) wheel.snapTo((digit - '0').toFloat()) else wheel.animateTo(target, spring(0.72f, 190f - place * 22f)) }
        }
    }
}

private class Fit(var scale: Float = 1f)

/** A number whose digits turn like the wheels of a counter. It becomes smaller when there is no room. */
@Composable
fun Rolling(text: String, style: TextStyle, modifier: Modifier = Modifier, color: Color = LocalContentColor.current) {
    val measurer = rememberTextMeasurer(32)
    val still = LocalReducedMotion.current
    val wheels = remember { Wheels() }
    val fit = remember { Fit() }
    val ink = style.copy(color = color)
    LaunchedEffect(text, still) { wheels.turn(text, still) }
    fun glyph(c: Char) = measurer.measure(c.toString(), ink, softWrap = false, maxLines = 1)
    Layout(
        {},
        modifier.clearAndSetSemantics { this.text = AnnotatedString(text) }.drawBehind {
            scale(fit.scale, pivot = Offset.Zero) {
                var x = 0f
                val digits = text.count { it in '0'..'9' }
                var seen = 0
                text.forEach { c ->
                    val shape = glyph(c)
                    if (c in '0'..'9') {
                        val place = digits - ++seen
                        val turned = wheels.all[place]?.value ?: (if (still) (c - '0').toFloat() else 0f)
                        val low = floor(turned)
                        val part = turned - low
                        val height = shape.size.height.toFloat()
                        clipRect(x, 0f, x + shape.size.width, height) {
                            drawText(glyph('0' + low.toInt().mod(10)), topLeft = Offset(x, -part * height))
                            if (part > 0.001f) drawText(glyph('0' + (low.toInt() + 1).mod(10)), topLeft = Offset(x, (1 - part) * height))
                        }
                    } else {
                        drawText(shape, topLeft = Offset(x, 0f))
                    }
                    x += shape.size.width
                }
            }
        },
    ) { _, constraints ->
        val shapes = text.map(::glyph)
        val width = shapes.sumOf { it.size.width }
        fit.scale = if (width > constraints.maxWidth) constraints.maxWidth.toFloat() / width else 1f
        val height = ((shapes.maxOfOrNull { it.size.height } ?: 0) * fit.scale).roundToInt()
        val base = ((shapes.firstOrNull()?.firstBaseline ?: 0f) * fit.scale).roundToInt()
        layout((width * fit.scale).roundToInt().coerceIn(constraints.minWidth, constraints.maxWidth), height.coerceAtLeast(constraints.minHeight), mapOf(FirstBaseline to base)) { }
    }
}

/** The scopes in which a card can grow into a screen. */
val LocalStage = compositionLocalOf<SharedTransitionScope?> { null }
val LocalScreenScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/** Marks a card, and the screen that it grows into, with the same [key]. */
@Composable
fun Modifier.grows(key: String?, corner: Int = 38): Modifier {
    val stage = LocalStage.current ?: return this
    val screen = LocalScreenScope.current ?: return this
    if (key == null || LocalReducedMotion.current) return this
    return with(stage) {
        this@grows.sharedBounds(
            rememberSharedContentState(key), screen,
            enter = fadeIn(tween(180, 60)), exit = fadeOut(tween(200)),
            boundsTransform = { _, _ -> spring(dampingRatio = 0.8f, stiffness = 330f) },
            resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(ContentScale.FillWidth, Alignment.TopCenter),
            clipInOverlayDuringTransition = OverlayClip(RoundedCornerShape(corner.dp)),
        )
    }
}

/** A new part of the app floods the screen from the place that was touched. */
@Composable
fun Modifier.flood(from: Offset?): Modifier {
    val screen = LocalScreenScope.current
    if (from == null || screen == null || LocalReducedMotion.current) return this
    val share by screen.transition.animateFloat({ tween(560, easing = FastOutSlowInEasing) }, "flood") { if (it == EnterExitState.PreEnter) 0f else 1f }
    val circle = remember { Path() }
    return drawWithContent {
        if (share >= 1f) return@drawWithContent drawContent()
        val far = hypot(max(from.x, size.width - from.x), max(from.y, size.height - from.y))
        circle.reset()
        circle.addOval(Rect(from, far * share))
        clipPath(circle) { this@drawWithContent.drawContent() }
    }
}

/** Shakes its head when something cannot be done yet. */
@Composable
fun rememberShake(): Pair<() -> Float, suspend () -> Unit> {
    val still = LocalReducedMotion.current
    var kick by remember { mutableFloatStateOf(0f) }
    val shake = remember { Animatable(0f) }
    return remember(still) {
        val run: suspend () -> Unit = {
            if (!still) {
                kick = 1f
                shake.snapTo(1f)
                shake.animateTo(0f, spring(Spring.DampingRatioHighBouncy, 900f))
            }
        }
        ({ shake.value * kick }) to run
    }
}
