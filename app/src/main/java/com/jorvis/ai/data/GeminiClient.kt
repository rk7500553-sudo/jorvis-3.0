package com.jorvis.ai.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class GeminiClient(private val store: SecureStore) {
    suspend fun reply(prompt: String, history: List<ChatMessage>): String = withContext(Dispatchers.IO) {
        val apiKey = store.get("api_key")?.trim()?.takeIf { it.isNotBlank() }
            ?: error("Settings-এ Google Gemini API Key যোগ করো।")
        val model = store.get("model")?.trim()?.takeIf { it.isNotBlank() } ?: DEFAULT_MODEL
        val endpoint = URL("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent")
        val connection = (endpoint.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15000
            readTimeout = 45000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("x-goog-api-key", apiKey)
        }
        try {
            val contents = JSONArray()
            history.takeLast(20).forEach { msg ->
                contents.put(JSONObject().put("role", if (msg.role == "assistant") "model" else "user")
                    .put("parts", JSONArray().put(JSONObject().put("text", msg.content))))
            }
            contents.put(JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", prompt))))
            connection.outputStream.use { it.write(JSONObject().put("contents", contents).toString().toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty().take(100000)
            if (code !in 200..299) {
                when (code) {
                    400 -> error("Gemini request ভুল (400)। Model settings পরীক্ষা করো।")
                    401, 403 -> error("Gemini API Key গ্রহণ করা হয়নি ($code)। Google AI Studio থেকে সঠিক Key বসাও।")
                    404 -> error("Gemini model পাওয়া যায়নি (404)। Model name পরীক্ষা করো।")
                    429 -> error("Gemini API quota বা rate limit শেষ (429)। Google AI Studio usage পরীক্ষা করো।")
                    in 500..599 -> error("Gemini সাময়িকভাবে সমস্যা করছে ($code)। পরে আবার চেষ্টা করো।")
                    else -> error("Gemini request ব্যর্থ ($code).")
                }
            }
            val parts = JSONObject(raw).optJSONArray("candidates")?.optJSONObject(0)
                ?.optJSONObject("content")?.optJSONArray("parts")
                ?: error("Gemini থেকে উত্তর পাওয়া যায়নি। Safety বা model settings পরীক্ষা করো।")
            buildString { for (i in 0 until parts.length()) append(parts.optJSONObject(i)?.optString("text").orEmpty()) }
                .takeIf { it.isNotBlank() } ?: error("Gemini খালি উত্তর দিয়েছে।")
        } finally { connection.disconnect() }
    }
    companion object { const val DEFAULT_MODEL = "gemini-2.5-flash" }
}
