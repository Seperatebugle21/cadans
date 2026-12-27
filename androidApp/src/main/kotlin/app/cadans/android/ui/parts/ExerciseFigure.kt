package app.cadans.android.ui.parts

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import app.cadans.android.ui.Ground
import app.cadans.android.ui.LocalGround
import app.cadans.android.ui.LocalReducedMotion
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Painted
import app.cadans.home.Place
import app.cadans.model.Exercise
import app.cadans.text.T
import app.cadans.training.Drawing
import app.cadans.training.FigureShape
import app.cadans.training.Ink
import app.cadans.training.ShapeKind

/** The muscles that work have a colour that nothing else in the drawing has. */
private val Ground.muscle: Color get() = Color(if (dark) 0xFFF0441A else 0xFFFFC62E)

private fun Ground.of(ink: Ink): Color = when (ink) {
    Ink.Far -> lerp(this.ink, field, 0.52f)
    Ink.Body -> this.ink
    Ink.Gap -> field
    Ink.Gear -> if (dark) Color(0xFFFFC62E) else Color.White
    Ink.Prop -> lerp(this.ink, field, 0.78f)
    Ink.Muscle -> muscle
}

/**
 * How an exercise is done, as a figure that moves. For somebody who prefers no movement the first and the last pose
 * stand next to each other. With [pose] it is only that last pose.
 */
@Composable
fun ExerciseFigure(drawing: Drawing, modifier: Modifier = Modifier, pose: Boolean = false) {
    val ground = LocalGround.current
    val still = LocalReducedMotion.current
    var time by remember(drawing) { mutableDoubleStateOf(0.0) }
    var seen by remember { mutableStateOf(true) }
    // Drawing it time after time where nobody sees it only costs battery. It goes on from the pose in which it stopped.
    val runs = !still && !pose && drawing.moves && seen && uncovered()
    LaunchedEffect(drawing, runs) {
        if (!runs) return@LaunchedEffect
        var last = withInfiniteAnimationFrameNanos { it }
        while (true) withInfiniteAnimationFrameNanos {
            time += (it - last) / 1e9
            last = it
        }
    }
    val path = remember { Path() }
    Canvas(modifier.onGloballyPositioned { seen = !it.boundsInWindow().isEmpty }.graphicsLayer { alpha = if (still || pose) 1f else drawing.at(time).opacity.toFloat() }) {
        if (pose) figure(drawing, drawing.end(), Rect(Offset.Zero, size), ground, path)
        else if (still && drawing.moves) {
            val half = Size((size.width - 16.dp.toPx()) / 2, size.height)
            figure(drawing, drawing.start(), Rect(Offset.Zero, half), ground, path)
            figure(drawing, drawing.end(), Rect(Offset(size.width - half.width, 0f), half), ground, path)
        } else figure(drawing, drawing.at(time).shapes, Rect(Offset.Zero, size), ground, path)
    }
}

/** False while a dialog or a sheet lies over this page. Next to another app the page stays in sight when that app is used. */
@Composable
private fun uncovered(): Boolean = LocalWindowInfo.current.isWindowFocused || LocalActivity.current?.isInMultiWindowMode == true

private fun DrawScope.figure(drawing: Drawing, shapes: List<FigureShape>, room: Rect, ground: Ground, path: Path) {
    // Somebody who lies down does not become larger than somebody who stands.
    val scale = minOf(room.width / maxOf(drawing.width, 1.1), room.height / maxOf(drawing.height, 1.1))
    val middle = drawing.left + drawing.width / 2
    val low = if (drawing.floor) room.bottom.toDouble() else room.center.y + drawing.height * scale / 2
    fun x(metres: Double) = (room.center.x + (metres - middle) * scale).toFloat()
    fun y(metres: Double) = (low - (metres - drawing.bottom) * scale).toFloat()
    if (drawing.floor) minOf(y(0.0), room.bottom - 1.dp.toPx()).let { drawLine(ground.of(Ink.Prop), Offset(room.left, it), Offset(room.right, it), 2.dp.toPx()) }
    for (shape in shapes) {
        val color = ground.of(shape.ink)
        val wide = (shape.width * scale).toFloat()
        val at = shape.points
        val round = Stroke(wide, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (shape.kind) {
            ShapeKind.Dot -> drawCircle(color, wide, Offset(x(at[0]), y(at[1])))
            ShapeKind.Ring -> drawCircle(color, wide, Offset(x(at[0]), y(at[1])), style = Stroke(maxOf((0.035 * scale).toFloat(), 1.5.dp.toPx())))
            ShapeKind.Line, ShapeKind.Area -> {
                path.rewind()
                path.moveTo(x(at[0]), y(at[1]))
                for (i in 2 until at.size - 1 step 2) path.lineTo(x(at[i]), y(at[i + 1]))
                if (shape.kind == ShapeKind.Area) {
                    path.close()
                    drawPath(path, color)
                }
                drawPath(path, color, style = round)
            }
        }
    }
}

/** The figure on the page of an exercise, with the muscles below it in the colour that they have in the drawing. */
@Composable
fun ExercisePicture(exercise: Exercise, drawing: Drawing) {
    val t = LocalTexts.current
    val label = t.with(T.ExerciseDrawing, exercise.name)
    Column(Modifier.padding(vertical = 12.dp).clearAndSetSemantics { contentDescription = label; role = Role.Image }, Arrangement.spacedBy(12.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val tall = maxWidth * (drawing.height / maxOf(drawing.width, 1.1)).toFloat()
            ExerciseFigure(drawing, Modifier.fillMaxWidth().height(tall.coerceIn(120.dp, 280.dp)))
        }
        Row(Modifier.padding(bottom = 4.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Box(Modifier.size(12.dp).background(LocalGround.current.muscle, CircleShape))
            Text(exercise.primary.joinToString { t.of(it) }, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** The figure on a small tile in the colour of the place, next to the name of an exercise. */
@Composable
fun ExerciseTile(drawing: Drawing, modifier: Modifier = Modifier) = Painted(Place.Training) {
    Box(modifier.size(104.dp).clip(RoundedCornerShape(28.dp)).background(LocalGround.current.field).padding(10.dp).clearAndSetSemantics { }) {
        ExerciseFigure(drawing, Modifier.fillMaxSize())
    }
}
