package com.jorvis.ai.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class OpenAiCompatibleClient(private val store: SecureStore) {
    suspend fun reply(prompt: String, history: List<ChatMessage>): String = withContext(Dispatchers.IO) {
        val provider = store.get("provider")?.trim()?.lowercase().orEmpty().ifBlank { "openai" }
        val apiKey = store.get("api_key")?.trim()?.takeIf { it.isNotBlank() }
            ?: error("Settings-এ $provider API Key যোগ করো।")
        val model = store.get("model")?.trim()?.takeIf { it.isNotBlank() }
            ?: if (provider == "gemini") DEFAULT_GEMINI_MODEL else DEFAULT_OPENAI_MODEL

        val endpoint = if (provider == "gemini") {
            "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent"
        } else {
            store.get("endpoint")?.trim()?.takeIf { it.isNotBlank() } ?: DEFAULT_OPENAI_ENDPOINT
        }
        val endpointUrl = runCatching { URL(endpoint) }.getOrElse {
            error("সেটিংসে সঠিক HTTPS API Endpoint দাও।")
        }
        if (endpointUrl.protocol != "https") error("নিরাপত্তার জন্য API Endpoint অবশ্যই https:// হতে হবে।")

        val connection = (endpointUrl.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15000
            readTimeout = 45000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            if (provider == "gemini") setRequestProperty("x-goog-api-key", apiKey)
            else setRequestProperty("Authorization", "Bearer $apiKey")
        }
        try {
            val body = if (provider == "gemini") {
                val contents = JSONArray()
                history.takeLast(20).forEach { msg ->
                    contents.put(JSONObject()
                        .put("role", if (msg.role == "assistant") "model" else "user")
                        .put("parts", JSONArray().put(JSONObject().put("text", msg.content))))
                }
                contents.put(JSONObject().put("role", "user")
                    .put("parts", JSONArray().put(JSONObject().put("text", prompt))))
                JSONObject().put("contents", contents)
            } else {
                val messages = JSONArray()
                history.takeLast(20).forEach {
                    messages.put(JSONObject().put("role", it.role).put("content", it.content))
                }
                messages.put(JSONObject().put("role", "user").put("content", prompt))
                JSONObject().put("model", model).put("messages", messages)
            }
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty().take(100000)
            if (code !in 200..299) {
                when (code) {
                    400 -> error("API request ভুল (400)। Model name ও request settings পরীক্ষা করো।")
                    401, 403 -> error("API Key গ্রহণ করা হয়নি ($code)। সঠিক $provider Key বসাও এবং API access পরীক্ষা করো।")
                    404 -> error("Model বা API endpoint পাওয়া যায়নি (404)। Model name পরীক্ষা করো।")
                    429 -> error("API limit বা quota শেষ (429)। Google AI Studio usage ও quota পরীক্ষা করো।")
                    in 500..599 -> error("AI Provider সাময়িকভাবে সমস্যা করছে ($code)। পরে আবার চেষ্টা করো।")
                    else -> error("Provider request ব্যর্থ ($code).")
                }
            }
            val json = JSONObject(raw)
            val answer = if (provider == "gemini") {
                val candidates = json.optJSONArray("candidates")
                    ?: error("Gemini response-এ candidate নেই। Safety feedback বা model settings পরীক্ষা করো।")
                val parts = candidates.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")
                buildString {
                    if (parts != null) for (i in 0 until parts.length()) {
                        append(parts.optJSONObject(i)?.optString("text").orEmpty())
                    }
                }
            } else {
                json.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")?.optString("content").orEmpty()
            }
            answer.takeIf { it.isNotBlank() } ?: error("AI থেকে খালি উত্তর এসেছে। Model ও Provider settings পরীক্ষা করো।")
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        const val DEFAULT_OPENAI_ENDPOINT = "https://api.openai.com/v1/chat/completions"
        const val DEFAULT_OPENAI_MODEL = "gpt-4o-mini"
        const val DEFAULT_GEMINI_MODEL = "gemini-2.5-flash"
        const val DEFAULT_ENDPOINT = DEFAULT_OPENAI_ENDPOINT
        const val DEFAULT_MODEL = DEFAULT_OPENAI_MODEL
    }
}
