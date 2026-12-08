package com.eastonic.ai
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Gemini REST (generateContent). The Gemini Live realtime API is NOT implemented. */
class GeminiManager(private val settings: SettingsManager) {
    private val system = "You are Eastonic AI, a friendly, professional female assistant. " +
        "Reply in the same language the user used (Bengali or English). Keep replies short and conversational for speech."

    suspend fun ask(history: List<Msg>, text: String): Result<String> = withContext(Dispatchers.IO) {
        val key = settings.geminiKey
        if (key.isBlank()) return@withContext Result.failure(Exception("Gemini API key is not set. Open Settings."))
        try {
            val contents = JSONArray()
            (history.takeLast(12) + Msg(true, text)).forEach {
                contents.put(JSONObject().put("role", if (it.fromUser) "user" else "model")
                    .put("parts", JSONArray().put(JSONObject().put("text", it.text))))
            }
            val body = JSONObject().put("contents", contents)
                .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
            val c = URL("https://generativelanguage.googleapis.com/v1beta/models/${settings.model}:generateContent")
                .openConnection() as HttpURLConnection
            c.requestMethod = "POST"; c.connectTimeout = 15000; c.readTimeout = 45000; c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json"); c.setRequestProperty("x-goog-api-key", key)
            c.outputStream.use { it.write(body.toString().toByteArray()) }
            val code = c.responseCode
            val resp = (if (code in 200..299) c.inputStream else c.errorStream).bufferedReader().readText()
            if (code !in 200..299) {
                val msg = try { JSONObject(resp).getJSONObject("error").getString("message") } catch (e: Exception) { resp.take(200) }
                return@withContext Result.failure(Exception("HTTP $code: $msg"))
            }
            val out = JSONObject(resp).getJSONArray("candidates").getJSONObject(0)
                .getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text")
            Result.success(out.trim())
        } catch (e: Exception) { Result.failure(Exception("Connection error: ${e.message}")) }
    }
    suspend fun test(): Result<String> = ask(emptyList(), "Reply with the single word: OK")
}
