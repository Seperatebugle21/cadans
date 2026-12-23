package app.cadans.android.camera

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
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceRequest
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.parts.Empty
import app.cadans.android.ui.parts.openFirst
import app.cadans.text.T
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.withContext

/** Something that looks at the pictures of the camera, on a thread of its own. */
interface Watcher : AutoCloseable {
    fun see(image: ImageProxy)
    override fun close() = Unit
}

/** Asks for the camera and shows [allowed], or else explains with [denied] why it is needed. */
@Composable
fun WithCamera(denied: T, allowed: @Composable () -> Unit) {
    val t = LocalTexts.current
    val context = LocalContext.current
    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    var asked by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it; asked = true }
    LaunchedEffect(Unit) { if (!granted) ask.launch(Manifest.permission.CAMERA) }
    if (granted) {
        allowed()
    } else if (asked) {
        Empty(null, t[denied], t[T.OpenSettings]) { context.openFirst(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))) }
    }
}

/** Shows the camera and lets a watcher look at each picture. No picture is stored or sent anywhere. */
@Composable
fun CameraPicture(front: Boolean, modifier: Modifier = Modifier, watcher: () -> Watcher) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var request by remember { mutableStateOf<SurfaceRequest?>(null) }
    LaunchedEffect(owner, front) {
        val provider = ProcessCameraProvider.awaitInstance(context)
        val wanted = if (front) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
        val selector = if (provider.hasCamera(wanted)) wanted else CameraSelector.Builder().build()
        val preview = Preview.Builder().build().apply { setSurfaceProvider { request = it } }
        val thread = Dispatchers.Default.limitedParallelism(1)
        val eyes = withContext(thread) { watcher() }
        val analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build().apply {
            setAnalyzer(thread.asExecutor()) { image -> image.use(eyes::see) }
        }
        try {
            provider.unbindAll()
            provider.bindToLifecycle(owner, selector, preview, analysis)
            awaitCancellation()
        } finally {
            withContext(Dispatchers.Main.immediate + NonCancellable) { provider.unbindAll() }
            withContext(thread + NonCancellable) { eyes.close() }
        }
    }
    request?.let { CameraXViewfinder(it, modifier) }
}

/** Shows the camera, and [capture] can take a photo of it. The photo stays in the memory of the app. */
@Composable
fun CameraPhoto(capture: ImageCapture, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var request by remember { mutableStateOf<SurfaceRequest?>(null) }
    LaunchedEffect(owner, capture) {
        val provider = ProcessCameraProvider.awaitInstance(context)
        val selector = if (provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) CameraSelector.DEFAULT_BACK_CAMERA else CameraSelector.Builder().build()
        val preview = Preview.Builder().build().apply { setSurfaceProvider { request = it } }
        try {
            provider.unbindAll()
            provider.bindToLifecycle(owner, selector, preview, capture)
            awaitCancellation()
        } finally {
            withContext(Dispatchers.Main.immediate + NonCancellable) { provider.unbindAll() }
        }
    }
    request?.let { CameraXViewfinder(it, modifier) }
}

/** False on a device without a camera, where nothing should offer one. */
@Composable
fun hasCamera(): Boolean {
    val context = LocalContext.current
    return remember { context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY) }
}
