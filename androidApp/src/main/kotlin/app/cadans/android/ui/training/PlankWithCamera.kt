package app.cadans.android.ui.training

import android.os.SystemClock
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import app.cadans.android.R
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.parts.Go
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.SoftButton
import app.cadans.android.workout.Sounds
import app.cadans.text.T
import app.cadans.training.PlankCue
import app.cadans.training.PlankPhase
import app.cadans.training.PlankTimer
import kotlinx.coroutines.delay

/** Holding a plank in front of the camera, which sees when it is over. */
@Composable
fun PlankDialog(
    name: String,
    onDismiss: () -> Unit,
    onUse: (Int) -> Unit,
    picture: @Composable (Boolean, Modifier, See) -> Unit = { front, modifier, see -> PoseCamera(front, modifier, see) },
) {
    val t = LocalTexts.current
    val plank = remember { PlankTimer() }
    var phase by remember { mutableStateOf(plank.phase) }
    var seconds by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf(plank.message) }
    val play = rememberSounds()
    val say = rememberVoice()

    fun show(cue: PlankCue = PlankCue.Nothing) {
        phase = plank.phase
        seconds = plank.seconds
        message = plank.message
        when (cue) {
            PlankCue.Tick -> play(Sounds.Cue.Tick)
            PlankCue.Go -> play(Sounds.Cue.Go)
            PlankCue.Slip -> play(Sounds.Cue.Miss)
            PlankCue.Over -> {
                play(Sounds.Cue.Done)
                // Who is on the floor does not see the screen.
                say("${t[plank.message]}. ${t.with(T.SecondsCount, plank.seconds)}.")
            }
            PlankCue.Nothing -> Unit
        }
    }
    LaunchedEffect(phase) {
        while (phase == PlankPhase.Countdown) {
            show(plank.tick(SystemClock.elapsedRealtime()))
            delay(50)
        }
    }
    WatchDialog(name, onDismiss, picture, { ms, left, right -> show(plank.see(ms, left, right)) }) {
        val over = phase == PlankPhase.Over
        fun correct(by: Int) {
            plank.correct(by)
            show()
        }
        Counted(if (seconds < 120) "$seconds" else t.clock(seconds), t[T.Seconds], if (over) ({ correct(-1) }) else null, if (over) ({ correct(1) }) else null)
        Text(t[message], Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.titleMedium)
        when (phase) {
            PlankPhase.Ready -> {
                Quiet("${t[T.PlankPlace]} ${t[T.CountPrivacy]}")
                Go(t[T.Begin], { plank.start(SystemClock.elapsedRealtime()); show(PlankCue.Tick) }, icon = R.drawable.ic_play_arrow)
            }
            PlankPhase.Countdown, PlankPhase.Holding -> Go(t[T.HoldStop], { plank.stop(); show() }, icon = R.drawable.ic_close)
            PlankPhase.Over -> {
                SoftButton({ plank.again(); show() }) { Text(t[T.Retry]) }
                Go(t.with(T.BestSave, t.held(seconds)), { onUse(seconds) }, enabled = seconds > 0, icon = R.drawable.ic_check)
            }
        }
    }
}
