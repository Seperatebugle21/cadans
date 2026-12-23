package app.cadans.android.ui.food

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.camera.core.ImageCapture
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.core.takePicture
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.cadans.android.R
import app.cadans.android.camera.CameraPhoto
import app.cadans.android.camera.LabelReader
import app.cadans.android.camera.WithCamera
import app.cadans.android.camera.hasCamera
import app.cadans.android.platform.MediaPrep
import app.cadans.android.ui.LocalGround
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.parts.Action
import app.cadans.android.ui.parts.Glyph
import app.cadans.android.ui.parts.Go
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.SoftButton
import app.cadans.nutrition.LabelReading
import app.cadans.text.T
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Big enough for the small print of a label, and small enough for the memory of an old phone. */
private const val SHARP = 2600

/** Takes or picks a photo of a label and gives back the nutrition values that stand on it. It stays open when there are none. */
@Composable
fun LabelDialog(
    onDismiss: () -> Unit,
    onRead: (LabelReading) -> Unit,
    camera: @Composable (ImageCapture, Modifier) -> Unit = { capture, modifier -> CameraPhoto(capture, modifier) },
) {
    val t = LocalTexts.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val hasCamera = hasCamera()
    val capture = remember {
        val sharp = ResolutionSelector.Builder().setResolutionStrategy(ResolutionStrategy(android.util.Size(SHARP, SHARP * 3 / 4), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER)).build()
        ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY).setResolutionSelector(sharp).build()
    }
    var reading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }

    fun read(photo: suspend () -> Pair<Bitmap, Int>) {
        reading = true
        failed = false
        scope.launch {
            val found = try {
                val (picture, turned) = photo()
                LabelReader(context).read(picture, turned)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // The camera or the file can fail in many ways. For the person that is one thing: there is nothing to read.
                null
            }
            reading = false
            if (found?.found == true) {
                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                onRead(found)
            } else {
                haptics.performHapticFeedback(HapticFeedbackType.Reject)
                failed = true
            }
        }
    }

    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { uri -> if (uri != null) read { MediaPrep(context).picture(uri, SHARP) to 0 } }
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.systemBarsPadding().padding(horizontal = 20.dp, vertical = 8.dp), Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Action(R.drawable.ic_arrow_back, t[T.Close], onDismiss)
                    Text(t[T.Label_Title], Modifier.padding(horizontal = 8.dp), style = MaterialTheme.typography.titleLarge)
                }
                Box(Modifier.weight(1f).fillMaxWidth().clip(MaterialTheme.shapes.large).background(LocalGround.current.panel), Alignment.Center) {
                    if (hasCamera) WithCamera(T.Label_Denied) { camera(capture, Modifier.fillMaxSize()) } else Glyph(R.drawable.ic_document_scanner)
                }
                Text(t[if (reading) T.Label_Reading else if (failed) T.Label_None else T.Label_Hint], Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.titleMedium)
                Quiet(t[T.Label_Privacy])
                if (hasCamera) Go(t[T.Label_Take], { read { capture.takePicture().use { it.toBitmap() to it.imageInfo.rotationDegrees } } }, enabled = !reading, icon = R.drawable.ic_photo_camera)
                SoftButton({ picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) }, Modifier.fillMaxWidth(), enabled = !reading) {
                    Glyph(R.drawable.ic_image)
                    Text(t[T.Label_Choose], Modifier.padding(start = 10.dp))
                }
            }
        }
    }
}
