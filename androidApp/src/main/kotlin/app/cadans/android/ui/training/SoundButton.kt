package app.cadans.android.ui.training

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.cadans.android.R
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.parts.Round
import app.cadans.android.workout.Sounds
import app.cadans.android.workout.Voice
import app.cadans.text.T

/** Plays one of the small sounds, unless somebody turned them off. */
@Composable
fun rememberSounds(): (Sounds.Cue) -> Unit {
    val book = LocalCore.current.training
    val context = LocalContext.current
    return remember(book, context) {
        val sounds = Sounds.of(context)
        return@remember { cue -> sounds.play(book, cue) }
    }
}

/** Says a sentence out loud, unless somebody turned the sounds off. */
@Composable
fun rememberVoice(): (String) -> Unit {
    val book = LocalCore.current.training
    val voice = rememberSpeaker()
    return remember(voice) { { text -> voice.say(book, text) } }
}

@Composable
fun rememberSpeaker(): Voice {
    val context = LocalContext.current
    val language = LocalTexts.current.language
    val voice = remember(context, language) { Voice(context, language) }
    DisposableEffect(voice) { onDispose { voice.close() } }
    return voice
}

/** Turns the small sounds of a training off and on. The choice is remembered. */
@Composable
fun SoundButton() {
    val t = LocalTexts.current
    val book = LocalCore.current.training
    val play = rememberSounds()
    val on by book.sounds.collectAsStateWithLifecycle()
    Round(if (on) R.drawable.ic_volume_up else R.drawable.ic_volume_off, t[if (on) T.SoundOff else T.SoundOn], {
        book.hasSounds = !on
        play(Sounds.Cue.Tick)
    })
}
