package com.ieum.modualert

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * App-wide TextToSpeech instance. A captured notification is processed from
 * a background service with no Activity around, so this can't live on an
 * Activity's lifecycle the way a normal TTS usage would -- it's a singleton
 * that outlives any single screen, initialized lazily on first use.
 */
object VoiceReader {
    private var tts: TextToSpeech? = null
    private var ready = false
    private val pendingUtterances = mutableListOf<String>()

    /** Call early (e.g. app startup) so the TTS engine is already warm by the time the first alert needs reading. */
    fun warmUp(context: Context) = ensureInitialized(context)

    @Synchronized
    private fun ensureInitialized(context: Context) {
        if (tts != null) return
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.KOREAN
                ready = true
                synchronized(this) {
                    pendingUtterances.forEach { speakNow(it, flush = false) }
                    pendingUtterances.clear()
                }
            }
        }
    }

    /** Reads [text] aloud. [flush] cuts off anything currently speaking (used for the manual "읽어주기" button); automatic reads queue instead so back-to-back alerts don't clobber each other. */
    @Synchronized
    fun speak(context: Context, text: String, flush: Boolean = false) {
        ensureInitialized(context)
        if (ready) {
            speakNow(text, flush)
        } else {
            pendingUtterances.add(text)
        }
    }

    private fun speakNow(text: String, flush: Boolean) {
        val mode = if (flush) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
        tts?.speak(text, mode, null, "modu_alert_${System.nanoTime()}")
    }
}
