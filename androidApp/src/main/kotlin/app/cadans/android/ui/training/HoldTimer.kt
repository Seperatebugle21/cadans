package app.cadans.android.ui.training

import android.media.AudioManager
import android.media.ToneGenerator
import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.cadans.android.R
import app.cadans.android.ui.Figure
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.parts.Action
import app.cadans.android.ui.parts.Go
import app.cadans.android.ui.parts.Meter
import app.cadans.text.T
import kotlinx.coroutines.delay

/** The seconds that somebody gets to go from the phone to the floor. */
private const val LEAD = 5

/** Counts the seconds of something that is held. It goes on after the [seconds] of the set, until somebody stops it. */
@Composable
fun HoldDialog(name: String, seconds: Int?, onDismiss: () -> Unit, onUse: (Int) -> Unit) {
    val t = LocalTexts.current
    val goal = seconds?.takeIf { it > 0 }
    val started = rememberSaveable { SystemClock.elapsedRealtime() + LEAD * 1000L }
    var second by remember { mutableIntStateOf(-LEAD) }
    val view = LocalView.current
    val tone = remember { runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 80) }.getOrNull() }
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false; tone?.release() }
    }
    LaunchedEffect(Unit) {
        while (true) {
            val now = Math.floorDiv(SystemClock.elapsedRealtime() - started, 1000L).toInt()
            if (now != second) {
                second = now
                if (now in -3..0 || now == goal) tone?.startTone(ToneGenerator.TONE_PROP_BEEP, if (now == 0 || now == goal) 400 else 90)
            }
            delay(50)
        }
    }
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.systemBarsPadding().padding(horizontal = 20.dp, vertical = 8.dp), Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Action(R.drawable.ic_arrow_back, t[T.Close], onDismiss)
                    Text(name, Modifier.weight(1f).padding(horizontal = 8.dp), style = MaterialTheme.typography.titleLarge, maxLines = 1)
                }
                Column(Modifier.weight(1f), Arrangement.Center, Alignment.CenterHorizontally) {
                    Text(if (second < 0) t[T.HoldReady] else goal?.let { t.with(T.HoldGoal, t.held(it)) }.orEmpty(), style = MaterialTheme.typography.titleLarge)
                    // Has to be readable from the floor.
                    Text(if (second < 0) "${-second}" else if (second < 120) "$second" else t.clock(second), style = Figure.giant.copy(fontSize = 140.sp), maxLines = 1, softWrap = false)
                    if (goal != null) Meter(second.coerceIn(0, goal).toDouble(), goal.toDouble(), t[T.Seconds])
                }
                Go(t[T.HoldStop], { onUse(second) }, enabled = second > 0, icon = R.drawable.ic_check)
            }
        }
    }
}
