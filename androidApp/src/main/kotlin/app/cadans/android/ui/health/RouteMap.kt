package app.cadans.android.ui.health

import android.content.Intent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.net.toUri
import app.cadans.android.R
import app.cadans.android.platform.MapTile
import app.cadans.android.platform.MapTiles
import app.cadans.android.ui.Ground
import app.cadans.android.ui.LocalDevice
import app.cadans.android.ui.LocalGround
import app.cadans.android.ui.LocalReducedMotion
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Round
import app.cadans.android.ui.parts.SoftButton
import app.cadans.android.ui.parts.openFirst
import app.cadans.health.FlatMap
import app.cadans.health.TrackPoint
import app.cadans.text.T
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToInt

/** Where the squares of the map come from. A test gives its own. */
val LocalMapTiles = staticCompositionLocalOf<MapTiles?> { null }

/** Which part of the flat map of the world is seen: the middle of it, and how many pixels wide the whole world would be. */
internal data class MapSight(val x: Double, val y: Double, val world: Double) {
    fun place(point: TrackPoint, size: IntSize) = place(FlatMap.x(point.longitude), FlatMap.y(point.latitude), size)

    fun place(x: Double, y: Double, size: IntSize) = Offset(((x - this.x) * world + size.width / 2.0).toFloat(), ((y - this.y) * world + size.height / 2.0).toFloat())

    /** The squares that cover this part, large enough that their names can be read. */
    fun tiles(size: IntSize): List<MapTile> {
        val zoom = floor(log2(world / SQUARE)).toInt().coerceIn(1, MapTiles.DEEPEST)
        val count = 1 shl zoom
        fun range(middle: Double, room: Int) = floor((middle - room / 2.0 / world) * count).toInt().coerceIn(0, count - 1)..floor((middle + room / 2.0 / world) * count).toInt().coerceIn(0, count - 1)
        return range(y, size.height).flatMap { row -> range(x, size.width).map { MapTile(zoom, it, row) } }
    }

    fun moved(centre: Offset, pan: Offset, zoom: Float, size: IntSize): MapSight {
        val next = (world * zoom).coerceIn(256.0 * 16, 256.0 * 2.0.pow(MapTiles.DEEPEST + 1))
        // The place under the fingers stays under the fingers.
        val dx = centre.x - size.width / 2.0
        val dy = centre.y - size.height / 2.0
        return MapSight((x + dx / world - (dx + pan.x) / next).coerceIn(0.0, 1.0), (y + dy / world - (dy + pan.y) / next).coerceIn(0.0, 1.0), next)
    }

    companion object {
        private const val SQUARE = 360.0
        private const val EARTH_M = 40_075_016.0

        fun around(route: List<TrackPoint>, size: IntSize): MapSight {
            val xs = route.map { FlatMap.x(it.longitude) }
            val ys = route.map { FlatMap.y(it.latitude) }
            // Someone who ran around a field still wants to see a street.
            val least = 250 / (EARTH_M * cos(route.first().latitude * PI / 180))
            val wide = maxOf((xs.max() - xs.min()) * 1.3, least)
            val high = maxOf((ys.max() - ys.min()) * 1.3, least)
            return MapSight((xs.min() + xs.max()) / 2, (ys.min() + ys.max()) / 2, minOf(size.width / wide, size.height / high))
        }
    }
}

/**
 * The way of an activity on a map in the colours of the place. Before somebody chose to see the map there is only the way
 * itself, because the squares of a map have to be asked from OpenStreetMap, who then knows which part of the world is looked at.
 */
@Composable
fun RouteMap(route: List<TrackPoint>, label: String, modifier: Modifier = Modifier) {
    val t = LocalTexts.current
    val device = LocalDevice.current
    val context = LocalContext.current
    var size by remember { mutableStateOf(IntSize.Zero) }
    var missing by remember { mutableStateOf(false) }
    var again by remember { mutableIntStateOf(0) }
    var whole by remember { mutableStateOf(false) }
    val open = if (device.showsMaps) Modifier.clickable(role = Role.Button) { whole = true } else Modifier
    Column(modifier, Arrangement.spacedBy(10.dp)) {
        Box(
            Modifier.fillMaxWidth().height(320.dp).clip(MaterialTheme.shapes.extraLarge).background(LocalGround.current.panel)
                .onSizeChanged { size = it }.then(open).semantics { contentDescription = label },
        ) {
            if (size.width > 0) MapDrawing(route, remember(route, size) { MapSight.around(route, size) }, size, device.showsMaps, again) { missing = it }
        }
        when {
            !device.showsMaps -> {
                Quiet(t[T.MapAskOsm])
                SoftButton({ device.showsMaps = true }) { Text(t[T.MapShow]) }
            }
            missing -> {
                Quiet(t[T.MapMissing])
                SoftButton({ again++ }) { Text(t[T.Retry]) }
            }
            else -> Quiet(t[T.MapByOsm], Modifier.clickable { context.openFirst(Intent(Intent.ACTION_VIEW, "https://www.openstreetmap.org/copyright".toUri())) })
        }
    }
    if (whole) WholeMap(route, label) { whole = false }
}

/** The same way on a map that can be moved and enlarged. */
@Composable
private fun WholeMap(route: List<TrackPoint>, label: String, onDismiss: () -> Unit) {
    val t = LocalTexts.current
    val ground = LocalGround.current
    var size by remember { mutableStateOf(IntSize.Zero) }
    var sight by remember(size) { mutableStateOf(if (size.width > 0) MapSight.around(route, size) else null) }
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(ground.panel).onSizeChanged { size = it }) {
            Box(
                Modifier.fillMaxSize().semantics { contentDescription = label }
                    .pointerInput(size) { detectTransformGestures { centre, pan, zoom, _ -> sight = sight?.moved(centre, pan, zoom, size) } },
            ) { sight?.let { MapDrawing(route, it, size, true, 0) { } } }
            Box(Modifier.safeDrawingPadding().padding(12.dp).background(ground.field, CircleShape)) { Round(R.drawable.ic_close, t[T.Close], onDismiss) }
            Quiet(t[T.MapByOsm], Modifier.align(Alignment.BottomEnd).safeDrawingPadding().padding(12.dp).background(ground.field, CircleShape).padding(horizontal = 12.dp, vertical = 4.dp))
        }
    }
}

@Composable
private fun MapDrawing(route: List<TrackPoint>, sight: MapSight, size: IntSize, shown: Boolean, again: Int, onMissing: (Boolean) -> Unit) {
    val ground = LocalGround.current
    val context = LocalContext.current
    val given = LocalMapTiles.current
    val tiles = given ?: remember { MapTiles(File(context.cacheDir, "map")) }
    val needed = if (shown) sight.tiles(size) else emptyList()
    var loaded by remember { mutableIntStateOf(0) }
    LaunchedEffect(needed, again) {
        var lacking = 0
        val work = needed.map { tile -> launch { if (tiles.load(tile) == null) lacking++ else loaded++ } }
        work.forEach { it.join() }
        onMissing(lacking > 0 && lacking == needed.size)
    }
    val still = LocalReducedMotion.current
    var to by remember { mutableFloatStateOf(if (still) 1f else 0f) }
    LaunchedEffect(Unit) { to = 1f }
    val grown by animateFloatAsState(to, tween(1400, 250), label = "way")
    val colours = remember(ground) { twoColours(ground) }
    Canvas(Modifier.fillMaxSize()) {
        // Read here, so that a square that arrives is drawn.
        if (loaded >= 0) needed.forEach { tile -> square(tiles, tile, sight, size, colours) }
        val points = route.map { sight.place(it, size) }
        val whole = Path().apply { points.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) } }
        val measure = PathMeasure().apply { setPath(whole, false) }
        val part = Path().also { measure.getSegment(0f, measure.length * grown, it, true) }
        drawPath(part, ground.field, style = Stroke(10.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(part, ground.mark, style = Stroke(5.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        dot(points.first(), ground.field, ground.mark)
        if (grown >= 1f) dot(points.last(), ground.pop, ground.field)
    }
}

private fun DrawScope.dot(at: Offset, inside: Color, around: Color) {
    drawCircle(around, 10.dp.toPx(), at)
    drawCircle(inside, 6.dp.toPx(), at)
}

/** One square, or as long as it is not here the part of a larger one that shows the same place. */
private fun DrawScope.square(tiles: MapTiles, tile: MapTile, sight: MapSight, size: IntSize, colours: ColorFilter) {
    val count = 2.0.pow(tile.zoom)
    val from = sight.place(tile.x / count, tile.y / count, size)
    val to = sight.place((tile.x + 1) / count, (tile.y + 1) / count, size)
    val at = IntOffset(from.x.roundToInt(), from.y.roundToInt())
    val large = IntSize(to.x.roundToInt() - at.x, to.y.roundToInt() - at.y)
    for (up in 0..minOf(4, tile.zoom)) {
        val image = tiles.known(MapTile(tile.zoom - up, tile.x shr up, tile.y shr up)) ?: continue
        val side = image.width shr up
        val within = (1 shl up) - 1
        return drawImage(image, IntOffset((tile.x and within) * side, (tile.y and within) * side), IntSize(side, side), at, large, colorFilter = colours)
    }
}

/**
 * Turns the many colours of the map into two of the place: what is light becomes the ground and what is dark the ink. Land and
 * streets are all nearly white, so the light end gets most of the room. Otherwise nothing would stand out.
 */
private fun twoColours(ground: Ground): ColorFilter {
    val (light, dark) = if (ground.dark) ground.panel to ground.quiet else ground.field to ground.ink
    fun row(light: Float, dark: Float): List<Float> {
        val each = (light - dark) / (1 - DARKEST)
        return listOf(each * 0.299f, each * 0.587f, each * 0.114f, 0f, (dark - each * DARKEST) * 255)
    }
    return ColorFilter.colorMatrix(ColorMatrix((row(light.red, dark.red) + row(light.green, dark.green) + row(light.blue, dark.blue) + listOf(0f, 0f, 0f, 1f, 0f)).toFloatArray()))
}

private const val DARKEST = 0.35f
