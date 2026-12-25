package app.cadans.android.ui.food

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.camera.core.ImageCapture
import androidx.camera.core.takePicture
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.cadans.android.R
import app.cadans.android.camera.CameraPhoto
import app.cadans.android.camera.PlateLooker
import app.cadans.android.camera.WithCamera
import app.cadans.android.camera.hasCamera
import app.cadans.android.platform.Lean
import app.cadans.android.platform.MediaPrep
import app.cadans.android.platform.rememberLean
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalGround
import app.cadans.android.ui.LocalReducedMotion
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.parts.Choices
import app.cadans.android.ui.parts.Glyph
import app.cadans.android.ui.parts.Go
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Rolling
import app.cadans.android.ui.parts.Round
import app.cadans.android.ui.parts.Rule
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.Section
import app.cadans.android.ui.parts.SoftButton
import app.cadans.model.Meal
import app.cadans.nutrition.OnPlate
import app.cadans.nutrition.PlateEdges
import app.cadans.nutrition.PlateItem
import app.cadans.nutrition.PlateShot
import app.cadans.nutrition.PlateSize
import app.cadans.text.T
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.roundToInt

/** Enough for everything that the model can see, and for a nice picture on the screen. */
private const val SHARP = 2000
private const val SQUARE = 1024

/** What a photo that somebody picks was taken from. Most people hold their phone slanted. */
private enum class Angle(val text: T, val tilt: Double) { Above(T.Plate_Above, 0.0), Slanted(T.Plate_Slanted, 0.62), Aside(T.Plate_Aside, 0.95) }

/** The parts that a test replaces: a virtual phone has no camera and no plate in front of it. */
class PlateParts(
    val camera: @Composable (ImageCapture, Modifier) -> Unit = { capture, modifier -> CameraPhoto(capture, modifier) },
    val lean: @Composable () -> Lean? = { rememberLean().value },
    val look: suspend (PlateLooker, Bitmap, PlateShot) -> List<PlateItem> = { looker, square, shot -> looker.look(square, shot) },
    val start: Bitmap? = null,
)

val LocalPlateParts = staticCompositionLocalOf { PlateParts() }

/** Takes or picks a photo of a plate, shows what lies on it, and gives that back once the person went through it. */
@Composable
fun PlateDialog(meal: Meal, onDismiss: () -> Unit, onDone: (List<PlateItem>) -> Unit) {
    val parts = LocalPlateParts.current
    val core = LocalCore.current
    val t = LocalTexts.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val looker = remember { PlateLooker(context, core.nutrition::plateFoods) }
    var picked by remember { mutableStateOf(parts.start) }
    var square by remember { mutableStateOf<Bitmap?>(null) }
    var found by remember { mutableStateOf<List<PlateItem>?>(null) }
    var looking by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }

    fun again() {
        square = null
        picked = null
        found = null
    }

    fun look(shot: PlateShot, photo: suspend () -> Bitmap) {
        looking = true
        failed = false
        scope.launch {
            val items = try {
                val picture = photo()
                square = picture
                parts.look(looker, picture, shot)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // The camera, the file or the model can fail in many ways. For the person that is one thing: nothing was found.
                emptyList()
            }
            looking = false
            if (items.isEmpty()) {
                haptics.performHapticFeedback(HapticFeedbackType.Reject)
                failed = true
                square = null
            } else {
                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                found = items
            }
        }
    }
    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            failed = false
            try {
                picked = MediaPrep(context).picture(uri, SHARP)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed = true
            }
        }
    }
    val pick = { picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) }
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize()) {
            val items = found
            val seen = square
            val photo = picked
            when {
                items != null && seen != null -> PlateResult(seen, items, meal, onDismiss, ::again) { onDone(it) }
                seen != null -> PlatePage(t[T.Plate_Title], onDismiss, { Picture(seen); Scan() }) { Said(T.Plate_Looking) }
                photo != null -> FitPhoto(photo, failed, onDismiss, ::again) { shot, cut -> look(shot) { withContext(Dispatchers.Default) { cut() } } }
                else -> PlateCamera(parts, failed, looking, onDismiss, pick) { shot, take -> look(shot, take) }
            }
        }
    }
}

/** The frame that all steps before the result share: the photo, what to do, and the buttons. */
@Composable
private fun PlatePage(title: String, onDismiss: () -> Unit, photo: @Composable BoxScope.() -> Unit, below: @Composable () -> Unit) {
    val t = LocalTexts.current
    Screen(title, onDismiss) {
        item {
            Box(Modifier.fillMaxWidth(), Alignment.Center) {
                Box(Modifier.widthIn(max = 520.dp).fillMaxWidth().aspectRatio(1f).clip(MaterialTheme.shapes.extraLarge).background(LocalGround.current.panel), Alignment.Center, content = photo)
            }
        }
        item { Column(Modifier.padding(top = 16.dp), Arrangement.spacedBy(12.dp)) { below(); Quiet(t[T.Plate_Privacy]) } }
    }
}

@Composable
private fun Said(text: T) = Text(LocalTexts.current[text], Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.titleMedium)

@Composable
private fun Picture(square: Bitmap) = Image(square.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)

@Composable
private fun PlateCamera(parts: PlateParts, failed: Boolean, looking: Boolean, onDismiss: () -> Unit, onPick: () -> Unit, onShot: (PlateShot, suspend () -> Bitmap) -> Unit) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val hasCamera = hasCamera()
    val capture = remember { ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build() }
    val lean = parts.lean()
    val shot = PlateShot(core.nutrition.plateSize, lean?.tilt ?: 0.0, lean?.way ?: (PI / 2))
    val tilted = shot.tilt > PlateShot.TILTED
    PlatePage(t[T.Plate_Title], onDismiss, {
        if (hasCamera) WithCamera(T.Label_Denied) {
            parts.camera(capture, Modifier.fillMaxSize())
            Ring(shot)
        } else Glyph(R.drawable.ic_photo_camera)
    }) {
        Said(if (failed) T.Plate_None else if (!hasCamera) T.Plate_OpenNote else if (tilted) T.Plate_Tilted else T.Plate_Hint)
        if (hasCamera) Go(t[T.Label_Take], { onShot(shot) { capture.takePicture().use { it.toBitmap() to it.imageInfo.rotationDegrees }.let { (picture, turned) -> middle(picture, turned) } } }, enabled = !looking, icon = R.drawable.ic_photo_camera)
        SoftButton(onPick, Modifier.fillMaxWidth(), enabled = !looking) {
            Glyph(R.drawable.ic_image)
            Text(t[T.Label_Choose], Modifier.padding(start = 10.dp))
        }
    }
}

/** A photo from the phone can show the plate anywhere, so the person puts it on the ring. */
@Composable
private fun FitPhoto(photo: Bitmap, failed: Boolean, onDismiss: () -> Unit, onAgain: () -> Unit, onLook: (PlateShot, () -> Bitmap) -> Unit) {
    val core = LocalCore.current
    val t = LocalTexts.current
    var angle by remember { mutableStateOf(Angle.Slanted) }
    // How many times the smallest size that fills the square, and which point of the photo is in the middle, from 0 to 1.
    var zoom by remember { mutableFloatStateOf(1f) }
    var middle by remember { mutableStateOf(Offset(0.5f, 0.5f)) }
    val short = min(photo.width, photo.height).toFloat()

    fun keep(place: Offset, zoom: Float): Offset {
        val x = short / photo.width / zoom / 2
        val y = short / photo.height / zoom / 2
        return Offset(if (x >= 0.5f) 0.5f else place.x.coerceIn(x, 1 - x), if (y >= 0.5f) 0.5f else place.y.coerceIn(y, 1 - y))
    }
    val edges = PlateEdges.around(middle.x.toDouble(), middle.y.toDouble(), short.toDouble() / zoom, photo.width.toDouble(), photo.height.toDouble())
    val shot = PlateShot(core.nutrition.plateSize, angle.tilt, edges = edges)
    PlatePage(t[T.Plate_Title], onDismiss, {
        BoxWithConstraints(
            Modifier.fillMaxSize().pointerInput(photo) {
                detectTransformGestures { _, pan, pinch, _ ->
                    // Below 1 there is room around the photo, for a plate that was cut off.
                    zoom = (zoom * pinch).coerceIn(0.6f, 6f)
                    val shown = size.width * zoom / short
                    middle = keep(Offset(middle.x - pan.x / shown / photo.width, middle.y - pan.y / shown / photo.height), zoom)
                }
            },
        ) {
            val side = constraints.maxWidth
            Canvas(Modifier.fillMaxSize()) {
                val scale = side * zoom / short
                drawImage(photo.asImageBitmap(), dstOffset = IntOffset((side / 2f - middle.x * photo.width * scale).roundToInt(), (side / 2f - middle.y * photo.height * scale).roundToInt()), dstSize = IntSize((photo.width * scale).roundToInt(), (photo.height * scale).roundToInt()))
            }
        }
        Ring(shot)
    }) {
        Said(if (failed) T.Plate_None else T.Plate_Fit)
        Quiet(t[T.Plate_Angle])
        Choices(Angle.entries, { it == angle }, { t[it.text] }) { angle = it }
        Go(t[T.Plate_Look], { onLook(shot) { cut(photo, middle, short / zoom) } })
        SoftButton(onAgain, Modifier.fillMaxWidth()) { Text(t[T.Plate_Again]) }
    }
}

/** Darkens what is not on the plate and draws where its edge has to be. */
@Composable
private fun Ring(shot: PlateShot) = Canvas(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
    val wide = size.width * PlateShot.RING.toFloat()
    // The direction in which it is flatter is the height of the oval.
    rotate(Math.toDegrees(shot.way).toFloat() - 90) {
        val oval = Size(wide, wide * shot.flatness.toFloat())
        val corner = Offset((size.width - oval.width) / 2, (size.height - oval.height) / 2)
        drawRect(Color.Black.copy(alpha = 0.45f), Offset(-size.width, -size.height), size * 3f)
        drawOval(Color.Black, corner, oval, blendMode = BlendMode.Clear)
        drawOval(Color.White, corner, oval, style = Stroke(3.dp.toPx()))
    }
}

/** A light that goes over the photo while the model looks at it. */
@Composable
private fun Scan() {
    val tint = LocalGround.current.action
    if (LocalReducedMotion.current) return Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.3f)))
    val place by rememberInfiniteTransition(label = "scan").animateFloat(0f, 1f, infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Reverse), label = "scan")
    Canvas(Modifier.fillMaxSize()) {
        drawRect(Color.Black.copy(alpha = 0.25f))
        drawRoundRect(tint, Offset(0f, size.height * place - 3.dp.toPx()), Size(size.width, 6.dp.toPx()), CornerRadius(3.dp.toPx()))
    }
}

@Composable
private fun PlateResult(square: Bitmap, start: List<PlateItem>, meal: Meal, onDismiss: () -> Unit, onAgain: () -> Unit, onDone: (List<PlateItem>) -> Unit) {
    val core = LocalCore.current
    val t = LocalTexts.current
    var items by remember { mutableStateOf(start) }
    var size by remember { mutableStateOf(core.nutrition.plateSize) }
    var editing by remember { mutableStateOf<Int?>(null) }
    var replacing by remember { mutableStateOf<Int?>(null) }
    var adding by remember { mutableStateOf(false) }
    val kcal by remember { derivedStateOf { OnPlate.kcal(items) } }

    fun change(id: Int, by: (PlateItem) -> PlateItem) { items = items.map { if (it.id == id) by(it) else it } }
    Screen(t[T.Plate_Found], onDismiss, lead = {
        Box(Modifier.fillMaxWidth(), Alignment.Center) {
            BoxWithConstraints(Modifier.widthIn(max = 520.dp).fillMaxWidth().aspectRatio(1f).clip(MaterialTheme.shapes.extraLarge)) {
                Picture(square)
                items.forEachIndexed { index, item ->
                    val x = item.x ?: return@forEachIndexed
                    val y = item.y ?: return@forEachIndexed
                    Box(
                        Modifier.offset(maxWidth * x.toFloat() - 24.dp, maxHeight * y.toFloat() - 24.dp).size(48.dp).clip(CircleShape).clickable(onClickLabel = item.food.name, role = Role.Button) { editing = item.id },
                        Alignment.Center,
                    ) { Mark(index + 1) }
                }
            }
        }
    }) {
        item {
            Column(Modifier.padding(top = 16.dp)) {
                Rolling(t.kcal(kcal), MaterialTheme.typography.displayMedium)
                Quiet(t[T.Plate_Check])
            }
        }
        items.forEachIndexed { index, item ->
            item(item.id) {
                if (index > 0) Rule()
                Row(Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(vertical = 10.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                    Row(Modifier.weight(1f).clip(MaterialTheme.shapes.medium).clickable(role = Role.Button) { editing = item.id }.semantics(mergeDescendants = true) { }, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                        Mark(index + 1)
                        Column(Modifier.weight(1f)) {
                            Text(item.food.name, style = MaterialTheme.typography.titleMedium)
                            Quiet(t.about(item))
                        }
                    }
                    Round(R.drawable.ic_remove, t.with(T.Plate_Less, item.food.name), { change(item.id) { it.step(false) } })
                    Round(R.drawable.ic_add, t.with(T.Plate_Plus, item.food.name), { change(item.id) { it.step(true) } })
                }
                if (!item.sure && item.others.isNotEmpty()) Column(Modifier.padding(start = 40.dp, bottom = 8.dp)) {
                    Quiet(t[T.Plate_Maybe])
                    Choices(item.others, { false }, { it.food.name }) { guess -> change(item.id) { it.swap(guess) } }
                }
            }
        }
        item {
            SoftButton({ adding = true }, Modifier.padding(top = 12.dp)) {
                Glyph(R.drawable.ic_add)
                Text(t[T.Plate_More], Modifier.padding(start = 10.dp))
            }
        }
        item {
            Section(t[T.Plate_Size]) {
                Choices(PlateSize.entries, { it == size }, { t.of(it) }) { chosen ->
                    items = OnPlate.resized(items, size, chosen)
                    size = chosen
                    core.nutrition.plateSize = chosen
                }
            }
        }
        item {
            Column(Modifier.padding(top = 20.dp), Arrangement.spacedBy(12.dp)) {
                Go(t.with(T.Plate_Add, t.of(meal)), { onDone(items) }, enabled = items.isNotEmpty(), icon = R.drawable.ic_check)
                SoftButton(onAgain, Modifier.fillMaxWidth()) { Text(t[T.Plate_Again]) }
            }
        }
    }
    items.firstOrNull { it.id == editing }?.let { item ->
        PortionSheet(item.food, item.grams, t[T.Save], { editing = null }, onDelete = { editing = null; items = items - item }, onOther = { editing = null; replacing = item.id }) { grams ->
            editing = null
            change(item.id) { it.weighing(grams) }
        }
    }
    if (adding || replacing != null) {
        val old = items.firstOrNull { it.id == replacing }

        fun close() {
            adding = false
            replacing = null
        }
        Dialog(::close, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
            Surface {
                FoodSearch(old?.food?.name ?: t[T.Plate_More], t[T.Add], ::close) { food, grams ->
                    items = if (old != null) OnPlate.replaced(items, old.id, food, grams) else OnPlate.added(items, food, grams)
                    close()
                }
            }
        }
    }
}

@Composable
private fun Mark(number: Int) {
    val ground = LocalGround.current
    Box(Modifier.size(28.dp).background(ground.action, CircleShape).clearAndSetSemantics { }, Alignment.Center) {
        Text(number.toString(), color = ground.onAction, style = MaterialTheme.typography.labelMedium)
    }
}

/** The square in the middle of a photo from the camera, with its right side up. */
internal fun middle(picture: Bitmap, turned: Int): Bitmap {
    val side = min(picture.width, picture.height)
    val scale = min(1f, SQUARE / side.toFloat())
    return Bitmap.createBitmap(picture, (picture.width - side) / 2, (picture.height - side) / 2, side, side, Matrix().apply { postScale(scale, scale); postRotate(turned.toFloat()) }, true)
}

/** The square of [side] pixels around a place of the photo. What falls outside the photo is grey. */
internal fun cut(photo: Bitmap, middle: Offset, side: Float): Bitmap {
    val out = Bitmap.createBitmap(SQUARE, SQUARE, Bitmap.Config.ARGB_8888)
    val scale = SQUARE / side
    android.graphics.Canvas(out).apply {
        drawColor(android.graphics.Color.GRAY)
        val place = Matrix().apply { postTranslate(-middle.x * photo.width, -middle.y * photo.height); postScale(scale, scale); postTranslate(SQUARE / 2f, SQUARE / 2f) }
        drawBitmap(photo, place, android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
    }
    return out
}
