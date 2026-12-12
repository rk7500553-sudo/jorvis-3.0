package com.jorvis.ai

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.jorvis.ai.data.ChatMessage
import com.jorvis.ai.data.OpenAiCompatibleClient
import com.jorvis.ai.data.SecureStore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private lateinit var store: SecureStore
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = SecureStore(this)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFF9AA8FF), background = Color(0xFF0A1020), surface = Color(0xFF17223A))) {
                JorvisScreen(store, { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) { prompt, history, done ->
                    lifecycleScope.launch {
                        done(runCatching { OpenAiCompatibleClient(store).reply(prompt, history) }
                            .getOrElse { "সমস্যা হয়েছে: ${it.message ?: "Request failed"}" })
                    }
                }
            }
        }
    }
}

@Composable
private fun JorvisScreen(store: SecureStore, onAccessibility: () -> Unit,
    onSend: (String, List<ChatMessage>, (String) -> Unit) -> Unit) {
    var messages by remember { mutableStateOf(listOf(ChatMessage("assistant", "আমি JORVIS 3.0। Settings থেকে AI provider ও API key যোগ করো।"))) }
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    Surface(Modifier.fillMaxSize(), color = Color(0xFF0A1020)) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column { Text("JORVIS 3.0", style = MaterialTheme.typography.headlineSmall, color = Color.White); Text("Your private AI companion", color = Color.LightGray) }
                IconButton(onClick = { settings = !settings }) { Icon(Icons.Default.Settings, "Settings", tint = Color.White) }
            }
            Spacer(Modifier.height(14.dp))
            if (settings) {
                ProviderSettings(store) { settings = false }
            } else {
                LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(messages) { msg ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = if (msg.role == "user") Arrangement.End else Arrangement.Start) {
                            Text(msg.content, color = Color.White, modifier = Modifier.widthIn(max = 320.dp)
                                .background(if (msg.role == "user") Color(0xFF344A86) else Color(0xFF1B2943), RoundedCornerShape(16.dp)).padding(13.dp))
                        }
                    }
                }
                OutlinedButton(onClick = onAccessibility, modifier = Modifier.fillMaxWidth()) { Text("Optional accessibility settings") }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(input, { input = it }, Modifier.weight(1f), placeholder = { Text("JORVIS-কে কিছু জিজ্ঞেস করো…") }, enabled = !busy, maxLines = 4)
                    Spacer(Modifier.width(8.dp))
                    Button(enabled = input.isNotBlank() && !busy, onClick = {
                        val prompt = input.trim(); input = ""; val old = messages
                        messages = old + ChatMessage("user", prompt); busy = true
                        onSend(prompt, old.takeLast(12)) { answer -> messages = messages + ChatMessage("assistant", answer); busy = false }
                    }) { Text(if (busy) "…" else "Send") }
                }
            }
        }
    }
}

@Composable
private fun ProviderSettings(store: SecureStore, onBack: () -> Unit) {
    var provider by remember { mutableStateOf(store.get("provider") ?: "openai") }
    var endpoint by remember { mutableStateOf(store.get("endpoint")?.takeIf { it.isNotBlank() } ?: OpenAiCompatibleClient.DEFAULT_ENDPOINT) }
    var model by remember { mutableStateOf(store.get("model")?.takeIf { it.isNotBlank() } ?: if (provider == "gemini") OpenAiCompatibleClient.DEFAULT_GEMINI_MODEL else OpenAiCompatibleClient.DEFAULT_OPENAI_MODEL) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var key by remember { mutableStateOf(store.get("api_key") ?: "") }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("AI Provider Settings", style = MaterialTheme.typography.titleLarge, color = Color.White)
        OutlinedTextField(provider, { provider = it.trim().lowercase() }, label = { Text("Provider: openai অথবা gemini") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Text("Gemini নির্বাচন করলে Google Gemini API ব্যবহার হবে; OpenAI Key লাগবে না।", color = Color.LightGray)
        OutlinedTextField(endpoint, { endpoint = it }, label = { Text("OpenAI HTTPS URL (Gemini-তে প্রয়োজন নেই)") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(model, { model = it }, label = { Text("Model") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(key, { key = it }, label = { Text("API key") }, modifier = Modifier.fillMaxWidth(), visualTransformation = PasswordVisualTransformation(), singleLine = true)
        Text("API key Android Keystore দিয়ে encrypted থাকে।", color = Color.LightGray)
        Button(onClick = {
            val cleanEndpoint = endpoint.trim()
            val selectedProvider = provider.trim().lowercase()
            if (selectedProvider != "openai" && selectedProvider != "gemini") {
                validationError = "Provider হিসেবে openai অথবা gemini লিখো।"
            } else if (selectedProvider == "openai" && !cleanEndpoint.startsWith("https://", ignoreCase = true)) {
                validationError = "OpenAI Endpoint অবশ্যই https:// দিয়ে শুরু হতে হবে।"
            } else if (model.isBlank()) {
                validationError = "Model name লিখো।"
            } else if (key.isBlank() && store.get("api_key").isNullOrBlank()) {
                validationError = "API Key লিখো।"
            } else {
                store.put("provider", selectedProvider)
                if (selectedProvider == "openai") store.put("endpoint", cleanEndpoint)
                store.put("model", model.trim())
                if (key.isNotBlank()) store.put("api_key", key.trim())
                validationError = null
                onBack()
            }
        }, modifier = Modifier.fillMaxWidth()) { Text("Save") }
        validationError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        TextButton(onClick = onBack) { Text("Back") }
    }
}
