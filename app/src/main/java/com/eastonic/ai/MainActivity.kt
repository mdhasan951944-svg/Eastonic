package com.eastonic.ai
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.core.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

val Navy = Color(0xFF050B1F); val Cyan = Color(0xFF22D3EE); val Purple = Color(0xFF8B5CF6); val Blue = Color(0xFF3B82F6)
val Glass = Color(0x33FFFFFF)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme(colorScheme = darkColorScheme(primary = Cyan, background = Navy, surface = Navy)) { EastonicApp() } }
    }
}

@Composable
fun EastonicApp() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val settings = remember { SettingsManager(ctx) }
    val repo = remember { ConversationRepository(ctx) }
    val gemini = remember { GeminiManager(settings) }
    val voice = remember { VoiceManager(ctx, settings) }
    val launcher = remember { AppLauncher(ctx) }
    val msgs = remember { mutableStateListOf<Msg>().apply { addAll(repo.load()) } }
    var status by remember { mutableStateOf("Ready") }
    var listening by remember { mutableStateOf(false) }
    var continuous by remember { mutableStateOf(false) }
    var screen by remember { mutableStateOf("home") }
    var charUri by remember { mutableStateOf(settings.characterUri) }
    var input by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }

    fun add(m: Msg) { msgs.add(m); repo.save(msgs) }
    lateinit var startListen: () -> Unit
    fun process(text: String) {
        add(Msg(true, text))
        launcher.handle(text)?.let { add(Msg(false, it)); status = it; voice.speak(it); return }
        status = "Thinking…"
        scope.launch {
            gemini.ask(msgs.dropLast(1), text).fold(
                { r -> add(Msg(false, r)); status = "Speaking…"; voice.speak(r)?.let { status = it } },
                { e -> status = "Error: ${e.message}"; add(Msg(false, "⚠ ${e.message}")) })
        }
    }
    startListen = {
        listening = true
        voice.listen({ t -> listening = false; process(t) },
            { e -> listening = false; continuous = false; status = e }, { status = it })
    }
    DisposableEffect(Unit) {
        voice.init { status = it }
        voice.onNotice = { status = it }
        voice.onSpeakDone = { android.os.Handler(android.os.Looper.getMainLooper()).post { status = "Ready"; if (continuous) startListen() }; Unit }
        onDispose { voice.release() }
    }
    val micPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) startListen() else status = "Microphone permission denied"
    }
    val camPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val notifPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        if (u != null) {
            ctx.contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            settings.characterUri = u.toString(); charUri = u.toString()
        }
    }
    fun micTap() {
        if (listening) { continuous = false; voice.stopListening(); listening = false; status = "Ready"; return }
        voice.stopSpeaking()
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) startListen()
        else micPerm.launch(Manifest.permission.RECORD_AUDIO)
    }

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Navy, Color(0xFF0B1240), Color(0xFF1B1055))))) {
        if (screen == "settings") SettingsScreen(settings, gemini, voice, ctx, { charUri = settings.characterUri }, { pick.launch(arrayOf("image/*")) },
            { repo.clear(); msgs.clear() }, { notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS) },
            { camPerm.launch(Manifest.permission.CAMERA) }, { micPerm.launch(Manifest.permission.RECORD_AUDIO) }) { screen = "home" }
        else Column(Modifier.fillMaxSize().systemBarsPadding().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("EASTONIC AI", color = Cyan, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton({ screen = "settings" }) { Text("Settings", color = Color.White) }
            }
            Character(charUri, listening)
            Text(status, color = Color(0xFFB4C0FF), fontSize = 13.sp, modifier = Modifier.padding(vertical = 4.dp))
            val ls = rememberLazyListState()
            LaunchedEffect(msgs.size) { if (msgs.isNotEmpty()) ls.animateScrollToItem(msgs.size - 1) }
            LazyColumn(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Glass).padding(8.dp), state = ls) {
                items(msgs) { m ->
                    Row(Modifier.fillMaxWidth().padding(2.dp), horizontalArrangement = if (m.fromUser) Arrangement.End else Arrangement.Start) {
                        Text(m.text, color = Color.White, modifier = Modifier.clip(RoundedCornerShape(14.dp))
                            .background(if (m.fromUser) Blue.copy(alpha = .6f) else Purple.copy(alpha = .5f)).padding(10.dp).widthIn(max = 280.dp))
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(input, { input = it }, Modifier.weight(1f), placeholder = { Text("Type or tap the mic") }, singleLine = true)
                TextButton({ if (input.isNotBlank()) { process(input.trim()); input = "" } }) { Text("Send") }
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                Chip("Camera") { launcher.handle("open camera") }
                Chip("Apps") { confirm = null; process("open chrome") }
                MicButton(listening) { micTap() }
                Chip(if (continuous) "Chat: ON" else "Chat: OFF") { continuous = !continuous; if (continuous && !listening) micTap() }
                Chip("Call") { confirm = Pair("Open the phone dialer?", { launcher.dial(""); Unit }) }
            }
        }
        confirm?.let { (q, act) ->
            AlertDialog(onDismissRequest = { confirm = null }, title = { Text("Confirm") }, text = { Text(q) },
                confirmButton = { TextButton({ act(); confirm = null }) { Text("Yes") } },
                dismissButton = { TextButton({ confirm = null }) { Text("Cancel") } })
        }
    }
}

@Composable fun Chip(label: String, onClick: () -> Unit) =
    OutlinedButton(onClick, shape = RoundedCornerShape(16.dp), contentPadding = PaddingValues(horizontal = 8.dp)) { Text(label, fontSize = 12.sp, color = Color.White) }

@Composable fun MicButton(active: Boolean, onClick: () -> Unit) {
    val t = rememberInfiniteTransition(label = "m")
    val s by t.animateFloat(1f, if (active) 1.25f else 1.05f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "s")
    Box(Modifier.size(72.dp).scale(s).clip(CircleShape).background(Brush.radialGradient(listOf(Cyan, Purple))), contentAlignment = Alignment.Center) {
        TextButton(onClick) { Text(if (active) "■" else "🎤", fontSize = 26.sp, color = Color.White) }
    }
}

@Composable fun Character(uri: String, active: Boolean) {
    val t = rememberInfiniteTransition(label = "c")
    val glow by t.animateFloat(.3f, if (active) 1f else .6f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "g")
    Box(Modifier.fillMaxWidth().height(230.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(220.dp).clip(RoundedCornerShape(28.dp)).background(Brush.verticalGradient(listOf(Purple.copy(alpha = glow), Blue.copy(alpha = glow), Cyan.copy(alpha = glow * .6f))))
            .padding(3.dp).clip(RoundedCornerShape(26.dp)).background(Navy), contentAlignment = Alignment.Center) {
            if (uri.isNotBlank()) AsyncImage(Uri.parse(uri), "Character", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else Canvas(Modifier.fillMaxSize()) {   // simple stylized placeholder; replace via Settings > Character image
                val c = Offset(size.width / 2, size.height * .45f)
                drawCircle(Color(0xFF0A0F2C), size.width * .42f, Offset(c.x, c.y + 20f))          // long dark hair
                drawCircle(Color(0xFFF1D9C8), size.width * .26f, c)                                // face
                drawCircle(Color(0xFF0A0F2C), size.width * .26f, Offset(c.x, c.y - size.width * .12f), alpha = 1f)
                drawCircle(Color(0xFFF1D9C8), size.width * .22f, Offset(c.x, c.y + 6f))
                drawCircle(Cyan, 7f, Offset(c.x - 28f, c.y + 4f)); drawCircle(Cyan, 7f, Offset(c.x + 28f, c.y + 4f)) // glowing eyes
                drawArc(Color(0xFFB5475E), 20f, 140f, false, Offset(c.x - 22f, c.y + 22f), androidx.compose.ui.geometry.Size(44f, 24f), style = androidx.compose.ui.graphics.drawscope.Stroke(4f))
                drawRect(Brush.verticalGradient(listOf(Purple, Blue)), Offset(c.x - size.width * .3f, c.y + size.width * .27f), androidx.compose.ui.geometry.Size(size.width * .6f, size.height))
            }
        }
    }
}

@Composable
fun SettingsScreen(s: SettingsManager, g: GeminiManager, v: VoiceManager, ctx: android.content.Context, onChar: () -> Unit, pickImg: () -> Unit,
                   clear: () -> Unit, reqNotif: () -> Unit, reqCam: () -> Unit, reqMic: () -> Unit, back: () -> Unit) {
    val scope = rememberCoroutineScope()
    var key by remember { mutableStateOf(s.geminiKey) }; var el by remember { mutableStateOf(s.elevenKey) }
    var vid by remember { mutableStateOf(s.elevenVoice) }; var emodel by remember { mutableStateOf(s.elevenModel) }; var model by remember { mutableStateOf(s.model) }
    var speed by remember { mutableStateOf(s.speed) }; var lang by remember { mutableStateOf(s.lang) }
    var result by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row { Text("Settings", fontSize = 22.sp, color = Cyan, modifier = Modifier.weight(1f)); TextButton(back) { Text("Back") } }
        OutlinedTextField(key, { key = it }, Modifier.fillMaxWidth(), label = { Text("Gemini API key") }, singleLine = true,
            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
        OutlinedTextField(model, { model = it }, Modifier.fillMaxWidth(), label = { Text("Gemini model") }, singleLine = true)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({ s.geminiKey = key; s.model = model; result = "Saved (encrypted)" }) { Text("Save") }
            Button({ s.geminiKey = key; s.model = model; result = "Testing…"
                scope.launch { g.test().fold({ result = "✓ Connected: $it" }, { result = "✗ ${it.message}" }) } }) { Text("Test connection") }
        }
        Text(result, color = Color.White)
        Divider()
        OutlinedTextField(el, { el = it }, Modifier.fillMaxWidth(), label = { Text("ElevenLabs API key") }, singleLine = true,
            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
        OutlinedTextField(vid, { vid = it }, Modifier.fillMaxWidth(), label = { Text("ElevenLabs Voice ID") }, singleLine = true)
        OutlinedTextField(emodel, { emodel = it }, Modifier.fillMaxWidth(), label = { Text("ElevenLabs model (e.g. eleven_v3)") }, singleLine = true)
        Button({ s.elevenKey = el; s.elevenVoice = vid; s.elevenModel = emodel; result = "ElevenLabs saved. Press Voice preview to test." }) { Text("Save ElevenLabs") }
        Divider()
        Text("Voice speed: ${"%.1f".format(speed)}", color = Color.White)
        Slider(speed, { speed = it; s.speed = it }, valueRange = 0.5f..1.5f)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("auto" to "Auto", "bn" to "বাংলা", "en" to "English").forEach { (k, l) ->
                FilterChip(lang == k, { lang = k; s.lang = k }, { Text(l) }) }
        }
        Button({ val e = v.speak("আমি ইস্টোনিক এআই। আপনি কেমন আছেন?"); result = e ?: "Playing preview" }) { Text("Voice preview (Bengali)") }
        var voices by remember { mutableStateOf(v.voiceList()) }
        Text("Phone voices (used when ElevenLabs is not set). Tap one to choose and hear it:", color = Color.White, fontSize = 12.sp)
        Button({ voices = v.voiceList() }) { Text("Refresh voice list (${voices.size})") }
        voices.forEach { n ->
            OutlinedButton({
                s.ttsVoice = n
                result = v.speakPhone(if (n.startsWith("bn")) "আমি ইস্টোনিক এআই। আপনি কেমন আছেন?" else "Hello, I am Eastonic AI.") ?: "Selected: $n"
            }, Modifier.fillMaxWidth()) { Text(n, fontSize = 12.sp) }
        }
        Button(pickImg) { Text("Choose character image from gallery") }
        Divider()
        Text("Permissions & background", color = Cyan)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(reqMic) { Text("Mic") }; OutlinedButton(reqCam) { Text("Camera") }; OutlinedButton(reqNotif) { Text("Notif.") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Button({ BackgroundService.start(ctx) }) { Text("Start service") }
            Button({ BackgroundService.stop(ctx) }) { Text("Stop service") }
        }
        OutlinedButton({
            val pm = ctx.getSystemService(android.content.Context.POWER_SERVICE) as PowerManager
            ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }) { Text("Battery optimization settings") }
        Text("The service keeps the app alive with a visible notification. It does not listen to the microphone in the background.", color = Color(0xFFB4C0FF), fontSize = 12.sp)
        Button(clear) { Text("Clear conversation history") }
        Text("Eastonic AI 1.0 — package com.eastonic.ai", color = Color(0xFFB4C0FF), fontSize = 12.sp)
    }
}
