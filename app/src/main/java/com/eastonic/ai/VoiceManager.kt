package com.eastonic.ai
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/** Android SpeechRecognizer + TextToSpeech. Bengali voice quality depends on the TTS engine installed on the phone. */
class VoiceManager(private val ctx: Context, private val settings: SettingsManager) {
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var recognizer: SpeechRecognizer? = null
    var onSpeakDone: (() -> Unit)? = null

    fun init(onStatus: (String) -> Unit) {
        tts = TextToSpeech(ctx) { s ->
            ttsReady = s == TextToSpeech.SUCCESS
            if (!ttsReady) onStatus("Text-to-speech failed to start")
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) {}
                override fun onDone(id: String?) { onSpeakDone?.invoke() }
                @Deprecated("") override fun onError(id: String?) { onSpeakDone?.invoke() }
            })
        }
    }
    private fun isBengali(t: String) = t.any { it in '\u0980'..'\u09FF' }

    /** Returns an error message, or null if speech started. */
    fun speak(text: String): String? {
        val t = tts ?: return "TTS not ready"
        if (!ttsReady) return "TTS not ready"
        val loc = if (isBengali(text)) Locale("bn", "BD") else Locale.US
        val r = t.setLanguage(loc)
        t.setSpeechRate(settings.speed)
        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED)
            return "Voice for ${loc.displayLanguage} is not installed. Install Google Speech Services Bengali voice in phone settings."
        t.speak(text, TextToSpeech.QUEUE_FLUSH, null, "u")
        return null
    }
    fun stopSpeaking() { tts?.stop() }

    fun listen(onResult: (String) -> Unit, onError: (String) -> Unit, onState: (String) -> Unit) {
        if (!SpeechRecognizer.isRecognitionAvailable(ctx)) { onError("Speech recognition is not available on this device."); return }
        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(ctx).also { r ->
            r.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(p: Bundle?) = onState("Listening…")
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(v: Float) {}
                override fun onBufferReceived(b: ByteArray?) {}
                override fun onEndOfSpeech() = onState("Processing…")
                override fun onError(e: Int) = onError("Speech error code $e")
                override fun onResults(b: Bundle?) {
                    val t = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    if (t.isNullOrBlank()) onError("Didn't catch that") else onResult(t)
                }
                override fun onPartialResults(b: Bundle?) {}
                override fun onEvent(t: Int, b: Bundle?) {}
            })
            val lang = when (settings.lang) { "en" -> "en-US"; else -> "bn-BD" }
            val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang)
                if (settings.lang == "auto" && Build.VERSION.SDK_INT >= 33)
                    putExtra(RecognizerIntent.EXTRA_ADDITIONAL_LANGUAGES, arrayOf("en-US"))
            }
            r.startListening(i)
        }
    }
    fun stopListening() { recognizer?.stopListening() }
    fun release() { recognizer?.destroy(); tts?.shutdown() }
}
