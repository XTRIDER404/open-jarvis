package com.openjarvis.ui.dashboard

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.Color
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openjarvis.agent.AgentCore
import com.openjarvis.agent.AgentState
import com.openjarvis.ui.theme.VoidColor

data class LauncherApp(val label: String, val packageName: String)

object LocalCommands {

    fun installedApps(ctx: Context): List<LauncherApp> {
        val pm = ctx.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(intent, 0)
            .map { LauncherApp(it.loadLabel(pm).toString(), it.activityInfo.packageName) }
            .filter { it.packageName != ctx.packageName }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    fun launch(ctx: Context, pkg: String): Boolean {
        val i = ctx.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(i)
        return true
    }

    private fun launchByLabel(ctx: Context, name: String): String? {
        val n = name.lowercase().trim()
        val apps = installedApps(ctx)
        val hit = apps.firstOrNull { it.label.lowercase() == n }
            ?: apps.firstOrNull { it.label.lowercase().contains(n) }
            ?: apps.firstOrNull { n.contains(it.label.lowercase()) && it.label.length > 2 }
        if (hit == null) return null
        return if (launch(ctx, hit.packageName)) hit.label else null
    }

    private fun view(ctx: Context, url: String) {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Returns a status message if handled locally, or null to hand the command to the AI. */
    fun tryRun(ctx: Context, text: String): String? {
        val t = text.trim()
        val low = t.lowercase()

        val openPre = Regex("^(open|launch|start|kholo|khol do|khol|chalu karo)\\s+(.+)$").find(low)
        val openPost = Regex("^(.+?)\\s+(kholo|khol do|khol|open karo|open kar do|chalu karo|chalu kar do|open)$").find(low)
        val appName = openPre?.groupValues?.get(2) ?: openPost?.groupValues?.get(1)
        if (appName != null) {
            val done = launchByLabel(ctx, appName)
            return if (done != null) "$done khul raha hai" else "App nahi mila: $appName"
        }

        val call = Regex("^(call|dial|phone)\\s+([+0-9][0-9\\s-]{4,})$").find(low)
        if (call != null) {
            val number = call.groupValues[2].replace(" ", "").replace("-", "")
            ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return "Dialer khul gaya, hare button dabao"
        }

        val yt = Regex("^(youtube|play on youtube|youtube par|youtube pe)\\s+(.+)$").find(low)
        if (yt != null) {
            view(ctx, "https://www.youtube.com/results?search_query=" + Uri.encode(yt.groupValues[2]))
            return "YouTube search: ${yt.groupValues[2]}"
        }

        val search = Regex("^(search|google|search for|dhundo|search karo)\\s+(.+)$").find(low)
        if (search != null) {
            view(ctx, "https://www.google.com/search?q=" + Uri.encode(search.groupValues[2]))
            return "Google search: ${search.groupValues[2]}"
        }
        return null
    }
}

@Composable
fun CommandBar(agentCore: AgentCore, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    var text by remember { mutableStateOf("") }
    var localStatus by remember { mutableStateOf("") }
    val state by agentCore.state.collectAsState()

    fun run(cmd: String) {
        if (cmd.isBlank()) return
        localStatus = ""
        try {
            val handled = LocalCommands.tryRun(ctx, cmd)
            if (handled != null) {
                localStatus = handled
            } else {
                agentCore.executeTask(cmd)
                localStatus = "AI ko bheja..."
            }
        } catch (e: Exception) {
            localStatus = "Error: " + (e.message ?: "pata nahi")
        }
        text = ""
    }

    val speech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) {
            val heard = r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!heard.isNullOrBlank()) {
                text = heard
                run(heard)
            }
        }
    }


    var listening by remember { mutableStateOf(false) }
    var voiceStatus by remember { mutableStateOf("") }
    var recognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }

    DisposableEffect(Unit) {
        onDispose { recognizer?.destroy(); recognizer = null }
    }

    fun errorText(code: Int): String = when (code) {
        SpeechRecognizer.ERROR_NO_MATCH -> "Samajh nahi aaya, dobara bolo"
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Kuch sunai nahi diya, mic dabake jaldi bolo"
        SpeechRecognizer.ERROR_AUDIO -> "Mic me problem hai"
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Mic permission chahiye (Settings > Apps > OpenJarvis > Permissions)"
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Internet nahi hai, voice ke liye net chahiye. Type karo"
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Voice engine busy hai, 2 second baad try karo"
        SpeechRecognizer.ERROR_CLIENT -> "Voice band ho gaya, dobara mic dabao"
        else -> "Voice error ($code), type karke try karo"
    }

    fun stopListening() {
        try { recognizer?.stopListening() } catch (_: Exception) {}
        voiceStatus = "Processing..."
    }

    fun startListening() {
        localStatus = ""
        if (!SpeechRecognizer.isRecognitionAvailable(ctx)) {
            // fall back to the system speech dialog
            try {
                speech.launch(
                    Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
                )
            } catch (e: ActivityNotFoundException) {
                voiceStatus = "Is phone me voice engine nahi mila. Google app install/update karo, ya type karo"
            }
            return
        }
        try {
            recognizer?.destroy()
            val r = SpeechRecognizer.createSpeechRecognizer(ctx)
            recognizer = r
            r.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) { listening = true; voiceStatus = "Sun raha hun... bolo" }
                override fun onBeginningOfSpeech() { voiceStatus = "Sun raha hun..." }
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() { listening = false; voiceStatus = "Processing..." }
                override fun onError(error: Int) { listening = false; localStatus = ""; voiceStatus = errorText(error) }
                override fun onPartialResults(partialResults: Bundle?) {
                    val p = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    if (!p.isNullOrBlank()) { text = p; voiceStatus = "Sun raha hun: $p" }
                }
                override fun onResults(results: Bundle?) {
                    listening = false
                    val heard = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    if (heard.isNullOrBlank()) {
                        voiceStatus = "Samajh nahi aaya, dobara bolo"
                    } else {
                        voiceStatus = "Suna: \"$heard\""
                        text = heard
                        run(heard)
                    }
                }
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            voiceStatus = "Mic shuru ho raha hai..."
            listening = true
            r.startListening(
                Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "hi-IN")
                    .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                    .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, ctx.packageName)
            )
        } catch (e: Exception) {
            listening = false
            voiceStatus = "Voice start nahi hua: " + (e.message ?: "pata nahi")
        }
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startListening() else voiceStatus = "Mic permission nahi mili. Bina iske voice nahi chalega, type kar sakte ho"
    }

    fun onMicClick() {
        if (listening) { stopListening(); return }
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            startListening()
        } else {
            permLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val aiStatus = when (val s = state) {
        is AgentState.Running -> "AI: " + s.step
        is AgentState.Done -> "AI: " + s.result
        is AgentState.Error -> "AI error: " + s.message
        else -> ""
    }
    val shown = if (voiceStatus.isNotEmpty() && (listening || localStatus.isEmpty())) voiceStatus
        else if (aiStatus.isNotEmpty() && localStatus == "AI ko bheja...") aiStatus
        else if (localStatus.isNotEmpty()) localStatus else aiStatus

    Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(88.dp)
                .clip(CircleShape)
                .background(if (listening) Color(0xFFE53935) else VoidColor.Violet)
                .clickable { onMicClick() },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Mic, contentDescription = "Mic", tint = VoidColor.TextPrimary, modifier = Modifier.size(40.dp))
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(if (listening) "Sun raha hun... (rokne ke liye dubara dabao)" else "Mic dabao aur bolo", style = TextStyle(fontSize = 12.sp, color = VoidColor.TextDisabled))
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Command likho: open YouTube, call 98..., search ...") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { run(text) }),
            trailingIcon = {
                Icon(
                    Icons.Filled.Send,
                    contentDescription = "Send",
                    tint = VoidColor.Violet,
                    modifier = Modifier.clickable { run(text) }
                )
            }
        )
        if (shown.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(shown, style = TextStyle(fontSize = 12.sp, color = VoidColor.TextSecondary))
        }
    }
}

@Composable
fun HomeQuickApps(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val apps = remember { LocalCommands.installedApps(ctx) }
    val preferred = listOf("whatsapp", "youtube", "chrome", "camera", "phone", "gmail", "maps", "photos", "settings", "gpay", "phonepe", "instagram")
    val picked = remember(apps) {
        val first = preferred.mapNotNull { key -> apps.firstOrNull { it.label.lowercase().contains(key) } }
        (first + apps.filter { it !in first }).distinctBy { it.packageName }.take(8)
    }
    Column(modifier = modifier) {
        Text(
            "QUICK APPS",
            style = TextStyle(fontWeight = FontWeight(600), fontSize = 10.sp, letterSpacing = 3.sp, color = VoidColor.TextDisabled)
        )
        Spacer(modifier = Modifier.height(10.dp))
        if (picked.isEmpty()) {
            Text("Koi app nahi mila", style = TextStyle(fontSize = 12.sp, color = VoidColor.TextDisabled))
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.height(190.dp)
            ) {
                items(picked) { app ->
                    Surface(
                        modifier = Modifier.clickable { LocalCommands.launch(ctx, app.packageName) },
                        shape = RoundedCornerShape(16.dp),
                        color = VoidColor.Void900,
                        border = BorderStroke(1.dp, VoidColor.BorderSubtle)
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier.size(36.dp).clip(CircleShape).background(VoidColor.Violet.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    app.label.take(1).uppercase(),
                                    style = TextStyle(fontWeight = FontWeight(700), fontSize = 16.sp, color = VoidColor.Violet)
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                app.label,
                                maxLines = 1,
                                style = TextStyle(fontSize = 10.sp, color = VoidColor.TextSecondary)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HomeBottomBar(onSettingsClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(modifier = modifier.fillMaxWidth(), color = VoidColor.Void900) {
        Row(
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            NavItem(Icons.Filled.Home, "Home", true) { }
            NavItem(Icons.Filled.Settings, "Settings", false, onSettingsClick)
        }
    }
}

@Composable
private fun NavItem(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    val tint = if (selected) VoidColor.Violet else VoidColor.TextDisabled
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 24.dp, vertical = 4.dp)
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(24.dp))
        Text(label, style = TextStyle(fontSize = 11.sp, color = tint))
    }
}
