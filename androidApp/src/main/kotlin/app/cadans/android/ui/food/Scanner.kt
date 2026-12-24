package app.cadans.android.ui.food

import androidx.camera.core.ImageProxy
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.text
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.cadans.android.camera.CameraPicture
import app.cadans.android.camera.Watcher
import app.cadans.android.camera.WithCamera
import app.cadans.android.camera.hasCamera
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.parts.Button
import app.cadans.android.ui.parts.Confirm
import app.cadans.android.ui.parts.NumberField
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Screen
import app.cadans.text.T
import zxingcpp.BarcodeReader

/** Reads product barcodes, or the [square] code of a friend, on the device. No image is stored or sent anywhere. */
@Composable
fun ScannerDialog(onDismiss: () -> Unit, square: Boolean = false, onCode: (String) -> Unit) {
    val t = LocalTexts.current
    val hasCamera = hasCamera()
    var typed by remember { mutableStateOf("") }
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize()) {
            Screen(t[if (square) T.FriendScan else T.ScanBarcode], onDismiss) {
                if (hasCamera) item {
                    WithCamera(T.CameraDenied) {
                        Column {
                            BarcodeCamera(square, onCode)
                            Quiet(t[if (square) T.FriendScanHint else T.ScanHint], Modifier.padding(vertical = 12.dp))
                        }
                    }
                }
                // The code of a friend is typed on the page itself.
                if (!square) item {
                    Column {
                        NumberField(t[T.TypeBarcode], typed, { typed = it }, Modifier.fillMaxWidth(), whole = true, last = true)
                        Button({ onCode(typed) }, Modifier.padding(top = 8.dp), enabled = typed.length >= 8) { Text(t[T.Search]) }
                    }
                }
            }
        }
    }
}

@Composable
private fun BarcodeCamera(square: Boolean, onCode: (String) -> Unit) {
    val haptics = LocalHapticFeedback.current
    var found by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(found) {
        found?.let {
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            onCode(it)
        }
    }
    Box(Modifier.fillMaxWidth().aspectRatio(if (square) 1f else 4f / 3f).clip(MaterialTheme.shapes.large), contentAlignment = Alignment.Center) {
        CameraPicture(front = false, Modifier.fillMaxSize()) {
            object : Watcher {
                val formats = if (square) setOf(BarcodeReader.Format.QR_CODE) else setOf(BarcodeReader.Format.EAN_13, BarcodeReader.Format.EAN_8, BarcodeReader.Format.UPC_A, BarcodeReader.Format.UPC_E)
                val reader = BarcodeReader(BarcodeReader.Options(formats = formats, tryHarder = true, tryRotate = true))
                var last: String? = null

                override fun see(image: ImageProxy) {
                    val code = reader.read(image).firstOrNull()?.text
                    // The same number twice in a row, because one blurred frame can give a wrong digit.
                    if (code != null && code == last) found = code
                    last = code
                }
            }
        }
        Box(Modifier.fillMaxWidth(if (square) 0.68f else 0.8f).aspectRatio(if (square) 1f else 2.2f).border(3.dp, Color.White, MaterialTheme.shapes.medium))
    }
}
