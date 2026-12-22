package app.cadans.android.ui.training

import android.media.AudioManager
import android.media.ToneGenerator
import android.os.SystemClock
import androidx.camera.core.ImageProxy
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import app.cadans.android.R
import app.cadans.android.camera.CameraPicture
import app.cadans.android.camera.PoseReader
import app.cadans.android.camera.Watcher
import app.cadans.android.camera.WithCamera
import app.cadans.android.ui.Figure
import app.cadans.android.ui.LocalGround
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.parts.Action
import app.cadans.android.ui.parts.Go
import app.cadans.android.ui.parts.Quiet
import app.cadans.text.T
import app.cadans.training.BodySide
import app.cadans.training.CountState
import app.cadans.training.CountedJoint
import app.cadans.training.Counting
import app.cadans.training.RepCounter

typealias See = (ms: Long, left: BodySide?, right: BodySide?) -> Unit

/** Counts a set through the camera. The person always has the last word about the number. */
@Composable
fun CountDialog(
    name: String,
    joint: CountedJoint,
    onDismiss: () -> Unit,
    onUse: (Int) -> Unit,
    picture: @Composable (Boolean, Modifier, See) -> Unit = { front, modifier, see -> PoseCamera(front, modifier, see) },
) {
    val t = LocalTexts.current
    val counter = remember { RepCounter(joint) }
    var reps by remember { mutableIntStateOf(0) }
    var state by remember { mutableStateOf(counter.state) }
    var front by rememberSaveable { mutableStateOf(true) }
    val view = LocalView.current
    val tone = remember { runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 80) }.getOrNull() }
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false; tone?.release() }
    }

    fun correct(by: Int) {
        counter.correct(by)
        reps = counter.reps
    }
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.systemBarsPadding().padding(horizontal = 20.dp, vertical = 8.dp), Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Action(R.drawable.ic_arrow_back, t[T.Close], onDismiss)
                    Text(name, Modifier.weight(1f).padding(horizontal = 8.dp), style = MaterialTheme.typography.titleLarge, maxLines = 1)
                    Action(R.drawable.ic_flip_camera, t[T.OtherCamera]) { front = !front }
                }
                Box(Modifier.weight(1f).fillMaxWidth().clip(MaterialTheme.shapes.large).background(LocalGround.current.panel), Alignment.Center) {
                    picture(front, Modifier.fillMaxSize()) { ms, left, right ->
                        if (counter.see(ms, left, right)) tone?.startTone(ToneGenerator.TONE_PROP_BEEP, 90)
                        reps = counter.reps
                        state = counter.state
                    }
                }
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Action(R.drawable.ic_remove, "${t[T.Reps]} −1") { correct(-1) }
                    // Has to be readable from a few metres away.
                    Text("$reps", Modifier.semantics { contentDescription = "$reps ${t[T.Reps]}"; liveRegion = LiveRegionMode.Polite }, style = Figure.giant.copy(fontSize = 120.sp), maxLines = 1)
                    Action(R.drawable.ic_add, "${t[T.Reps]} +1") { correct(1) }
                }
                Text(
                    t[
                        when (state) {
                            CountState.NotVisible -> T.CountStepIntoView
                            CountState.HoldStill -> T.CountHoldStill
                            CountState.Counting -> T.CountGoing
                        },
                    ],
                    style = MaterialTheme.typography.titleMedium,
                )
                Quiet("${t[if (joint == CountedJoint.Shoulder) T.CountPlaceShoulder else T.CountPlaceSide]} ${t[T.CountPrivacy]}")
                Go(t.with(T.CountUse, reps), { onUse(reps) }, enabled = reps > 0, icon = R.drawable.ic_check)
            }
        }
    }
}

@Composable
private fun PoseCamera(front: Boolean, modifier: Modifier, see: See) {
    val context = LocalContext.current
    WithCamera(T.CountCameraDenied) {
        CameraPicture(front, modifier) {
            object : Watcher {
                val reader = PoseReader(context)
                override fun see(image: ImageProxy) {
                    val ms = SystemClock.elapsedRealtime()
                    val body = reader.read(image.toBitmap(), image.imageInfo.rotationDegrees)
                    ContextCompat.getMainExecutor(context).execute { see(ms, body?.left, body?.right) }
                }

                override fun close() = reader.close()
            }
        }
    }
}
