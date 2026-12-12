package com.jorvis.ai.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class AppUpdate(val version: String, val downloadUrl: String, val notes: String)

class UpdateManager(private val context: Context) {
    suspend fun check(): AppUpdate? = withContext(Dispatchers.IO) {
        val connection = (URL(RELEASES_URL).openConnection() as HttpURLConnection).apply {
            connectTimeout = 12000
            readTimeout = 15000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "JORVIS-Android")
        }
        try {
            if (connection.responseCode !in 200..299) error("Update server পাওয়া যায়নি (" + connection.responseCode + ")")
            val release = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
            val tag = release.optString("tag_name")
            val assets = release.optJSONArray("assets") ?: error("এই release-এ APK asset নেই।")
            var apkUrl: String? = null
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                if (asset.optString("name").endsWith(".apk", true)) {
                    apkUrl = asset.optString("browser_download_url")
                    break
                }
            }
            val url = apkUrl ?: error("এই release-এ APK পাওয়া যায়নি।")
            val latest = tag.removePrefix("v")
            if (latest == BuildConfigVersion.name(context)) null
            else AppUpdate(latest, url, release.optString("body").take(500))
        } finally { connection.disconnect() }
    }

    suspend fun download(update: AppUpdate): File = withContext(Dispatchers.IO) {
        val connection = (URL(update.downloadUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000
            readTimeout = 60000
            setRequestProperty("User-Agent", "JORVIS-Android")
        }
        try {
            if (connection.responseCode !in 200..299) error("APK download ব্যর্থ (" + connection.responseCode + ")")
            val file = File(context.cacheDir, "jorvis-update.apk")
            connection.inputStream.use { input -> file.outputStream().use { output -> input.copyTo(output) } }
            if (file.length() < 100_000) { file.delete(); error("ডাউনলোড করা APK অসম্পূর্ণ।") }
            file
        } finally { connection.disconnect() }
    }

    fun install(file: File) {
        if (Build.VERSION.SDK_INT >= 26 && !context.packageManager.canRequestPackageInstalls()) {
            val permission = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:" + context.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(permission)
            error("JORVIS-এর জন্য Install unknown apps অনুমতি দাও, তারপর Update আবার চাপো।")
        }
        val uri: Uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    private object BuildConfigVersion {
        fun name(context: Context): String = context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "0"
    }
    companion object {
        const val RELEASES_URL = "https://api.github.com/repos/rk7500553-sudo/jorvis-3.0/releases/latest"
    }
}
