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
    private var speaker: TextToSpeech? = null

    init {
        speaker = TextToSpeech(context.applicationContext) { status ->
            val speaker = speaker
            if (status == TextToSpeech.SUCCESS && speaker != null) {
                speaker.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                ready = speaker.setLanguage(Locale.forLanguageTag(language)) >= TextToSpeech.LANG_AVAILABLE
            }
        }
    }

    fun say(book: TrainingBook, text: String) {
        if (ready && book.hasSounds && Sounds.of(context).audible()) speaker?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "cadans")
    }

    override fun close() {
        speaker?.shutdown()
        speaker = null
    }
}
