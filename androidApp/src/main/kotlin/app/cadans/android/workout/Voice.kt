package app.cadans.android.workout

import android.content.Context
import android.media.AudioAttributes
import android.speech.tts.TextToSpeech
import app.cadans.app.TrainingBook
import java.util.Locale

/**
 * Says a short sentence with the voice that the phone already has, for somebody who cannot see the screen during an
 * exercise. It works without a connection. A phone without a voice for this language just stays silent.
 */
class Voice(private val context: Context, language: String) : AutoCloseable {
    private var ready = false

    /** What had to be said while the voice was still starting. */
    private var waiting: String? = null
    private var speaker: TextToSpeech? = null

    init {
        speaker = TextToSpeech(context.applicationContext) { status ->
            val speaker = speaker
            if (status == TextToSpeech.SUCCESS && speaker != null) {
                speaker.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                ready = speaker.setLanguage(Locale.forLanguageTag(language)) >= TextToSpeech.LANG_AVAILABLE
                waiting?.let(::speak)
                waiting = null
            }
        }
    }

    fun say(book: TrainingBook, text: String) {
        if (!book.hasSounds || !Sounds.of(context).audible()) return
        if (ready) speak(text) else waiting = text
    }

    /** Reads something that somebody asked for. Only a phone that is silent keeps it to itself. */
    fun tell(text: String) {
        if (!Sounds.of(context).audible()) return
        if (ready) speak(text) else waiting = text
    }

    /** Stops in the middle of a sentence. */
    fun hush() {
        waiting = null
        if (ready) speaker?.stop()
    }

    private fun speak(text: String) {
        if (ready) speaker?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "cadans")
    }

    override fun close() {
        speaker?.shutdown()
        speaker = null
    }
}
