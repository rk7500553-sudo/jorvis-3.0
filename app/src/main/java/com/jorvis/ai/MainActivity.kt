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
import com.jorvis.ai.data.GeminiClient
import com.jorvis.ai.data.SecureStore
import com.jorvis.ai.data.UpdateManager
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private lateinit var store: SecureStore
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = SecureStore(this)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFF9AA8FF), background = Color(0xFF0A1020), surface = Color(0xFF17223A))) {
                JorvisScreen(store, { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
                    { prompt, history, done ->
                        lifecycleScope.launch {
                            done(runCatching { GeminiClient(store).reply(prompt, history) }
                                .getOrElse { "সমস্যা হয়েছে: " + (it.message ?: "Request failed") })
                        }
                    },
                    { done ->
                        lifecycleScope.launch {
                            runCatching {
                                val manager = UpdateManager(this@MainActivity)
                                val update = manager.check()
                                if (update == null) done("তুমি সর্বশেষ ভার্সন ব্যবহার করছো।")
                                else {
                                    done("নতুন ভার্সন " + update.version + " পাওয়া গেছে। APK ডাউনলোড হচ্ছে…")
                                    val apk = manager.download(update)
                                    manager.install(apk)
                                    done("APK ডাউনলোড হয়েছে। Android Installer-এ Install চাপো।")
                                }
                            }.onFailure { done(it.message ?: "Update check ব্যর্থ হয়েছে।") }
                        }
                    })
            }
        }
    }
}

@Composable
private fun JorvisScreen(store: SecureStore, onAccessibility: () -> Unit,
    onSend: (String, List<ChatMessage>, (String) -> Unit) -> Unit,
    onCheckUpdate: ((String) -> Unit) -> Unit) {
    var messages by remember { mutableStateOf(listOf(ChatMessage("assistant", "আমি JORVIS 3.0। Settings থেকে Gemini API Key যোগ করো।"))) }
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    var updateStatus by remember { mutableStateOf("") }
    var checkingUpdate by remember { mutableStateOf(false) }
    Surface(Modifier.fillMaxSize(), color = Color(0xFF0A1020)) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column { Text("JORVIS 3.0", style = MaterialTheme.typography.headlineSmall, color = Color.White); Text("Your private AI companion", color = Color.LightGray) }
                IconButton(onClick = { settings = !settings }) { Icon(Icons.Default.Settings, "Settings", tint = Color.White) }
            }
            Spacer(Modifier.height(14.dp))
            if (settings) {
                GeminiSettings(store) { settings = false }
            } else {
                LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(messages) { msg ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = if (msg.role == "user") Arrangement.End else Arrangement.Start) {
                            Text(msg.content, color = Color.White, modifier = Modifier.widthIn(max = 320.dp)
                                .background(if (msg.role == "user") Color(0xFF344A86) else Color(0xFF1B2943), RoundedCornerShape(16.dp)).padding(13.dp))
                        }
                    }
                }
                OutlinedButton(onClick = {
                    checkingUpdate = true
                    onCheckUpdate { result -> updateStatus = result; checkingUpdate = false }
                }, enabled = !checkingUpdate, modifier = Modifier.fillMaxWidth()) {
                    Text(if (checkingUpdate) "Checking for updates…" else "Check for Updates")
                }
                if (updateStatus.isNotBlank()) Text(updateStatus, color = Color.LightGray)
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
private fun GeminiSettings(store: SecureStore, onBack: () -> Unit) {
    var model by remember { mutableStateOf(store.get("model")?.takeIf { it.isNotBlank() } ?: GeminiClient.DEFAULT_MODEL) }
    var key by remember { mutableStateOf(store.get("api_key") ?: "") }
    var validationError by remember { mutableStateOf<String?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Gemini API Settings", style = MaterialTheme.typography.titleLarge, color = Color.White)
        Text("JORVIS শুধু Google Gemini API ব্যবহার করবে।", color = Color.LightGray)
        OutlinedTextField(model, { model = it }, label = { Text("Gemini Model") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(key, { key = it }, label = { Text("Gemini API Key") }, modifier = Modifier.fillMaxWidth(), visualTransformation = PasswordVisualTransformation(), singleLine = true)
        Text("API Key Android Keystore দিয়ে encrypted থাকে।", color = Color.LightGray)
        Button(onClick = {
            if (model.isBlank()) validationError = "Gemini Model লিখো।"
            else if (key.isBlank() && store.get("api_key").isNullOrBlank()) validationError = "Gemini API Key লিখো।"
            else {
                store.put("provider", "gemini")
                store.put("model", model.trim())
                if (key.isNotBlank()) store.put("api_key", key.trim())
                store.put("endpoint", "")
                validationError = null
                onBack()
            }
        }, modifier = Modifier.fillMaxWidth()) { Text("Save Gemini Settings") }
        validationError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        TextButton(onClick = onBack) { Text("Back") }
    }
}
