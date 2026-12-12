package com.jorvis.ai.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class OpenAiCompatibleClient(private val store: SecureStore) {
    suspend fun reply(prompt: String, history: List<ChatMessage>): String = withContext(Dispatchers.IO) {
        val endpoint = store.get("endpoint")
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: DEFAULT_ENDPOINT
        val endpointUrl = runCatching { URL(endpoint) }.getOrElse {
            error("সেটিংসে সঠিক API Endpoint দাও। উদাহরণ: $DEFAULT_ENDPOINT")
        }
        if (endpointUrl.protocol != "https") {
            error("নিরাপত্তার জন্য API Endpoint অবশ্যই https:// দিয়ে শুরু হতে হবে।")
        }
        val apiKey = store.get("api_key")?.trim()?.takeIf { it.isNotBlank() }
            ?: error("Settings-এ API Key যোগ করো।")
        val model = store.get("model")?.trim()?.takeIf { it.isNotBlank() }
            ?: DEFAULT_MODEL

        val messages = JSONArray()
        history.takeLast(20).forEach {
            messages.put(JSONObject().put("role", it.role).put("content", it.content))
        }
        messages.put(JSONObject().put("role", "user").put("content", prompt))

        val connection = (endpointUrl.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15000
            readTimeout = 45000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Authorization", "Bearer $apiKey")
        }
        try {
            val body = JSONObject().put("model", model).put("messages", messages)
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty().take(100000)
            if (code !in 200..299) {
                val providerMessage = runCatching {
                    JSONObject(raw).optJSONObject("error")?.optString("message").orEmpty()
                }.getOrDefault("")
                when (code) {
                    401 -> error("API Key গ্রহণ করা হয়নি (401)। Settings-এ সঠিক Provider-এর নতুন API Key বসাও। Key-এর শুরু/শেষে space রেখো না।")
                    403 -> error("Provider অনুরোধের অনুমতি দেয়নি (403)। API access ও billing/permission পরীক্ষা করো।")
                    404 -> error("Endpoint বা Model পাওয়া যায়নি (404)। Settings-এ Provider-এর সঠিক Chat Completions URL ও Model দাও।")
                    429 -> error("API limit বা quota শেষ (429)। Provider-এর usage, billing ও rate limit পরীক্ষা করো।")
                    in 500..599 -> error("AI Provider সাময়িকভাবে সমস্যা করছে ($code)। কিছুক্ষণ পর আবার চেষ্টা করো।")
                    else -> error("Provider request ব্যর্থ ($code). " + providerMessage.take(240))
                }
            }
            val choices = JSONObject(raw).optJSONArray("choices")
                ?: error("Provider-এর response format সমর্থিত নয়। OpenAI-compatible Chat Completions API ব্যবহার করো।")
            choices.optJSONObject(0)?.optJSONObject("message")?.optString("content")
                ?.takeIf { it.isNotBlank() }
                ?: error("AI থেকে খালি উত্তর এসেছে। Model ও Provider settings পরীক্ষা করো।")
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        const val DEFAULT_ENDPOINT = "https://api.openai.com/v1/chat/completions"
        const val DEFAULT_MODEL = "gpt-4o-mini"
    }
}
