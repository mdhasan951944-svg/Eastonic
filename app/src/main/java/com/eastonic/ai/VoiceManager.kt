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
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject
import org.json.JSONArray
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Base64

/** Android SpeechRecognizer + TextToSpeech. Bengali voice quality depends on the TTS engine installed on the phone. */
class VoiceManager(private val ctx: Context, private val settings: SettingsManager) {
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var recognizer: SpeechRecognizer? = null
    var onSpeakDone: (() -> Unit)? = null
    var onNotice: ((String) -> Unit)? = null
    private var player: MediaPlayer? = null
    private val main = Handler(Looper.getMainLooper())
    fun voiceList(): List<String> = try {
        tts?.voices?.filter { it.locale.language == "bn" || it.locale.language == "en" }?.map { it.name }?.sorted() ?: emptyList()
    } catch (e: Exception) { emptyList() }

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
    fun speakPhone(text: String): String? {
        val t = tts ?: return "TTS not ready"
        if (!ttsReady) return "TTS not ready"
        val loc = if (isBengali(text)) Locale("bn", "BD") else Locale.US
        val r = t.setLanguage(loc)
        settings.ttsVoice.takeIf { it.isNotBlank() }?.let { n ->
            t.voices?.firstOrNull { it.name == n && it.locale.language == loc.language }?.let { t.voice = it }
        }
        t.setSpeechRate(settings.speed)
        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED)
            return "Voice for ${loc.displayLanguage} is not installed. Install Google Speech Services Bengali voice in phone settings."
        t.speak(text, TextToSpeech.QUEUE_FLUSH, null, "u")
        return null
    }
    /** Uses ElevenLabs when key + voice ID are set, otherwise the phone voice. */
    fun speak(text: String): String? {
        if (settings.elevenKey.isNotBlank() && settings.elevenVoice.isNotBlank()) { speakEleven(text); return null }
        if (settings.geminiKey.isNotBlank() && settings.useGeminiVoice) { speakGemini(text); return null }
        return speakPhone(text)
    }
    private var track: AudioTrack? = null
    private fun speakGemini(text: String) {
        Thread {
            try {
                val body = JSONObject()
                    .put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", "Say warmly and gently: $text")))))
                    .put("generationConfig", JSONObject().put("responseModalities", JSONArray().put("AUDIO"))
                        .put("speechConfig", JSONObject().put("voiceConfig", JSONObject().put("prebuiltVoiceConfig",
                            JSONObject().put("voiceName", settings.geminiVoice)))))
                val c = URL("https://generativelanguage.googleapis.com/v1beta/models/${settings.geminiTtsModel}:generateContent")
                    .openConnection() as HttpURLConnection
                c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 15000; c.readTimeout = 60000
                c.setRequestProperty("Content-Type", "application/json"); c.setRequestProperty("x-goog-api-key", settings.geminiKey)
                c.outputStream.use { it.write(body.toString().toByteArray()) }
                val code = c.responseCode
                val resp = (if (code in 200..299) c.inputStream else c.errorStream).bufferedReader().readText()
                if (code !in 200..299) {
                    val m = try { JSONObject(resp).getJSONObject("error").getString("message") } catch (e: Exception) { resp.take(150) }
                    throw Exception("Gemini voice HTTP $code: $m")
                }
                val b64 = JSONObject(resp).getJSONArray("candidates").getJSONObject(0).getJSONObject("content")
                    .getJSONArray("parts").getJSONObject(0).getJSONObject("inlineData").getString("data")
                val pcm = Base64.decode(b64, Base64.DEFAULT)
                main.post {
                    try {
                        track?.release()
                        val tr = AudioTrack.Builder()
                            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                            .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setSampleRate(24000).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                            .setBufferSizeInBytes(pcm.size).setTransferMode(AudioTrack.MODE_STATIC).build()
                        tr.write(pcm, 0, pcm.size)
                        tr.setNotificationMarkerPosition(pcm.size / 2)
                        tr.setPlaybackPositionUpdateListener(object : AudioTrack.OnPlaybackPositionUpdateListener {
                            override fun onMarkerReached(t: AudioTrack?) { onSpeakDone?.invoke() }
                            override fun onPeriodicNotification(t: AudioTrack?) {}
                        })
                        track = tr
                        tr.play()
                    } catch (e: Exception) { onNotice?.invoke("Audio play error: ${e.message}"); onSpeakDone?.invoke() }
                }
            } catch (e: Exception) {
                main.post { onNotice?.invoke("${e.message} - using phone voice"); speakPhone(text)?.let { onNotice?.invoke(it) } }
            }
        }.start()
    }
    private fun speakEleven(text: String) {
        Thread {
            try {
                val c = URL("https://api.elevenlabs.io/v1/text-to-speech/${settings.elevenVoice}?output_format=mp3_44100_128")
                    .openConnection() as HttpURLConnection
                c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 15000; c.readTimeout = 60000
                c.setRequestProperty("xi-api-key", settings.elevenKey); c.setRequestProperty("Content-Type", "application/json")
                val body = JSONObject().put("text", text).put("model_id", settings.elevenModel)
                c.outputStream.use { it.write(body.toString().toByteArray()) }
                if (c.responseCode !in 200..299) {
                    val e = c.errorStream?.bufferedReader()?.readText()?.take(200) ?: ""
                    throw Exception("ElevenLabs HTTP ${c.responseCode}: $e")
                }
                val f = java.io.File(ctx.cacheDir, "tts.mp3")
                c.inputStream.use { i -> f.outputStream().use { o -> i.copyTo(o) } }
                main.post {
                    try {
                        player?.release()
                        player = MediaPlayer().apply {
                            setDataSource(f.path)
                            setOnCompletionListener { onSpeakDone?.invoke() }
                            setOnErrorListener { _, _, _ -> onSpeakDone?.invoke(); true }
                            prepare(); start()
                        }
                    } catch (e: Exception) { onNotice?.invoke("Audio play error: ${e.message}"); onSpeakDone?.invoke() }
                }
            } catch (e: Exception) {
                main.post { onNotice?.invoke("${e.message} - using phone voice"); speakPhone(text)?.let { onNotice?.invoke(it) } }
            }
        }.start()
    }
    fun stopSpeaking() { tts?.stop(); try { player?.stop() } catch (e: Exception) {}; try { track?.stop() } catch (e: Exception) {} }

    fun listen(onResult: (String) -> Unit, onFail: (String) -> Unit, onState: (String) -> Unit) {
        if (!SpeechRecognizer.isRecognitionAvailable(ctx)) { onFail("Speech recognition is not available on this device."); return }
        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(ctx).also { r ->
            r.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(p: Bundle?) = onState("Listening…")
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(v: Float) {}
                override fun onBufferReceived(b: ByteArray?) {}
                override fun onEndOfSpeech() = onState("Processing…")
                override fun onError(e: Int) { onFail("Speech error code $e") }
                override fun onResults(b: Bundle?) {
                    val t = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    if (t.isNullOrBlank()) onFail("Didn't catch that") else onResult(t)
                }
                override fun onPartialResults(b: Bundle?) {}
                override fun onEvent(t: Int, b: Bundle?) {}
            })
            val lang = when (settings.lang) { "en" -> "en-US"; else -> "bn-BD" }
            val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang)
                if (settings.lang == "auto" && Build.VERSION.SDK_INT >= 33)
                    putExtra("android.speech.extra.ADDITIONAL_LANGUAGES", arrayOf("en-US"))
            }
            r.startListening(i)
        }
    }
    fun stopListening() { recognizer?.stopListening() }
    fun release() { recognizer?.destroy(); tts?.shutdown(); player?.release(); track?.release() }
}
