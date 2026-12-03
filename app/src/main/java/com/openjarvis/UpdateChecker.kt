package com.openjarvis

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Checks the GitHub Releases page of this app and offers the newer APK (online update). */
object UpdateChecker {
    private const val LATEST = "https://api.github.com/repos/XTRIDER404/open-jarvis/releases/latest"

    fun check(activity: Activity) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val c = URL(LATEST).openConnection() as HttpURLConnection
                c.connectTimeout = 8000; c.readTimeout = 8000
                c.setRequestProperty("Accept", "application/vnd.github+json")
                if (c.responseCode != 200) return@launch
                val j = JSONObject(c.inputStream.bufferedReader().readText())
                val tag = j.optString("tag_name").removePrefix("v")
                val assets = j.optJSONArray("assets")
                var apk = ""
                if (assets != null) for (i in 0 until assets.length()) {
                    val u = assets.getJSONObject(i).optString("browser_download_url")
                    if (u.endsWith(".apk")) { apk = u; break }
                }
                val cur = BuildConfig.VERSION_NAME
                if (tag.isNotEmpty() && apk.isNotEmpty() && newer(tag, cur)) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(activity, "UPDATE FOUND: v$tag. Download ho raha hai...", Toast.LENGTH_LONG).show()
                        activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(apk)))
                    }
                }
            } catch (e: Exception) { }
        }
    }

    private fun newer(a: String, b: String): Boolean {
        val x = a.split('.').map { it.toIntOrNull() ?: 0 }
        val y = b.split('.').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(x.size, y.size)) {
            val p = x.getOrElse(i) { 0 }; val q = y.getOrElse(i) { 0 }
            if (p != q) return p > q
        }
        return false
    }
}
