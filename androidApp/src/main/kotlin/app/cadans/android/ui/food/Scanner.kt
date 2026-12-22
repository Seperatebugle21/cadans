package app.cadans.android.ui.food

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.compose.CameraXViewfinder
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceRequest
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.parts.Empty
import app.cadans.android.ui.parts.NumberField
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.openFirst
import app.cadans.text.T
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.withContext
import zxingcpp.BarcodeReader

/** Reads product barcodes on the device. No image is stored or sent anywhere. */
@Composable
fun ScannerDialog(onDismiss: () -> Unit, onCode: (String) -> Unit) {
    val t = LocalTexts.current
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    var asked by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = it; asked = true }
    val hasCamera = remember { context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY) }
    LaunchedEffect(Unit) { if (!allowed && hasCamera) ask.launch(Manifest.permission.CAMERA) }
    var typed by remember { mutableStateOf("") }
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize()) {
            Screen(t[T.ScanBarcode], onDismiss) {
                if (allowed && hasCamera) item {
                    Camera(onCode)
                    Quiet(t[T.ScanHint], Modifier.padding(vertical = 12.dp))
                }
                if (asked && !allowed) item {
                    Empty(null, t[T.CameraDenied], t[T.OpenSettings]) { context.openFirst(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))) }
                }
                item {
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
private fun Camera(onCode: (String) -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current
    var request by remember { mutableStateOf<SurfaceRequest?>(null) }
    var found by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(found) {
        found?.let {
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            onCode(it)
        }
    }
    LaunchedEffect(owner) {
        val provider = ProcessCameraProvider.awaitInstance(context)
        val preview = Preview.Builder().build().apply { setSurfaceProvider { request = it } }
        val reader = BarcodeReader(BarcodeReader.Options(formats = setOf(BarcodeReader.Format.EAN_13, BarcodeReader.Format.EAN_8, BarcodeReader.Format.UPC_A, BarcodeReader.Format.UPC_E), tryHarder = true, tryRotate = true))
        var last: String? = null
        val analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build().apply {
            setAnalyzer(Dispatchers.Default.limitedParallelism(1).asExecutor()) { image ->
                val code = image.use { reader.read(it).firstOrNull()?.text }
                // The same number twice in a row, because one blurred frame can give a wrong digit.
                if (code != null && code == last) found = code
                last = code
            }
        }
        try {
            provider.unbindAll()
            provider.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
            awaitCancellation()
        } finally {
            withContext(Dispatchers.Main.immediate + kotlinx.coroutines.NonCancellable) { provider.unbindAll() }
        }
    }
    Box(Modifier.fillMaxWidth().aspectRatio(4f / 3f).clip(MaterialTheme.shapes.large), contentAlignment = Alignment.Center) {
        request?.let { CameraXViewfinder(it, Modifier.fillMaxSize()) }
        Box(Modifier.fillMaxWidth(0.8f).aspectRatio(2.2f).border(3.dp, Color.White, MaterialTheme.shapes.medium))
    }
}
