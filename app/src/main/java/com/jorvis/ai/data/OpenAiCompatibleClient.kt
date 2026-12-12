package com.jorvis.ai.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class OpenAiCompatibleClient(private val store: SecureStore) {
    suspend fun reply(prompt: String, history: List<ChatMessage>): String = withContext(Dispatchers.IO) {
        val endpoint = store.get("endpoint")?.takeIf { it.startsWith("https://") } ?: error("Set a valid HTTPS endpoint")
        val apiKey = store.get("api_key")?.takeIf { it.isNotBlank() } ?: error("Add your API key in Settings")
        val model = store.get("model")?.takeIf { it.isNotBlank() } ?: error("Set a model in Settings")
        val messages = JSONArray()
        history.takeLast(20).forEach { messages.put(JSONObject().put("role", it.role).put("content", it.content)) }
        messages.put(JSONObject().put("role", "user").put("content", prompt))
        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; connectTimeout = 15000; readTimeout = 45000; doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Authorization", "Bearer $apiKey")
        }
        try {
            val body = JSONObject().put("model", model).put("messages", messages)
            connection.outputStream.use { it.write(body.toString().toByteArray()) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty().take(1000000)
            if (code !in 200..299) error("Provider HTTP $code: $raw")
            JSONObject(raw).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
        } finally { connection.disconnect() }
    }
}
