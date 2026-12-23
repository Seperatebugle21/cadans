package app.cadans.android.workout

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.SoundPool
import androidx.annotation.RawRes
import androidx.core.content.getSystemService
import app.cadans.android.R
import app.cadans.app.TrainingBook

/**
 * The small sounds of a training. They play along with music. On a phone that is on silent they stay away, unless
 * headphones are connected: then nobody else hears them.
 */
class Sounds internal constructor(context: Context) {
    enum class Cue(@param:RawRes internal val file: Int) {
        /** The last seconds before something starts. */
        Tick(R.raw.tick),

        /** Begin: the rest is over, or the seconds start to run. */
        Go(R.raw.go),

        /** The goal is reached. */
        Done(R.raw.done),

        /** One more repetition. */
        Rep(R.raw.rep),

        /** Seen, but not counted. */
        Miss(R.raw.miss),
    }

    private val audio = context.getSystemService<AudioManager>()
    internal val pool: SoundPool = SoundPool.Builder().setMaxStreams(2)
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build()
    private val loaded = Cue.entries.associateWith { pool.load(context, it.file, 1) }

    fun play(book: TrainingBook, cue: Cue) {
        if (book.hasSounds && audible()) pool.play(loaded.getValue(cue), 1f, 1f, 1, 0, 1f)
    }

    internal fun audible(): Boolean = audio == null || audio.ringerMode == AudioManager.RINGER_MODE_NORMAL ||
        audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { it.type in HEADPHONES }

    companion object {
        private var made: Sounds? = null

        /** Stays ready once it is made, because a sound that still has to be read comes too late. */
        fun of(context: Context): Sounds = synchronized(this) { made ?: Sounds(context.applicationContext).also { made = it } }

        private val HEADPHONES = setOf(
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_HEARING_AID,
        )
    }
}
