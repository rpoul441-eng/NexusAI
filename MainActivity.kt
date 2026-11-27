package com.nexusai.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch
import java.util.Locale

private val Bg = Color(0xFF070B14)
private val Panel = Color(0xFF101C2D)
private val Cyan = Color(0xFF45D5FF)
private val Muted = Color(0xFF91A9C2)

class MainActivity : ComponentActivity(), TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        setContent { NexusApp(this) }
    }
    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) tts?.language = Locale.getDefault()
    }
    fun speak(text: String) { tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "nexus") }
    override fun onDestroy() { tts?.shutdown(); super.onDestroy() }
}

@Composable
fun NexusApp(activity: MainActivity) {
    var page by remember { mutableStateOf("Home") }
    var prompt by remember { mutableStateOf("") }
    var result by remember { mutableStateOf("NEXUS systems are standing by.") }
    var busy by remember { mutableStateOf(false) }
    var memory by remember { mutableStateOf(activity.getPreferences(0).getString("memory", "") ?: "") }
    var memories by remember { mutableStateOf(memory.lines().filter { it.isNotBlank() }) }
    val scope = rememberCoroutineScope()
    val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) {
            val spoken = r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
            prompt = spoken
            if (spoken.isNotBlank()) activity.speak("I heard: $spoken")
        }
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        result = if (r.resultCode == Activity.RESULT_OK) "Image captured. Connect your vision endpoint to analyze the photo." else "Camera capture cancelled."
    }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Cyan, background = Bg, surface = Panel,
        onPrimary = Bg, onBackground = Color.White, onSurface = Color.White
    )) {
        Scaffold(containerColor = Bg, bottomBar = {
            NavigationBar(containerColor = Color(0xFF0B1422), contentColor = Cyan) {
                listOf("Home", "Assistant", "Studio", "Vision", "Memory").forEach { item ->
                    NavigationBarItem(
                        selected = page == item, onClick = { page = item },
                        icon = { Icon(when(item) {
                            "Home" -> Icons.Default.Dashboard
                            "Assistant" -> Icons.Default.Mic
                            "Studio" -> Icons.Default.AutoAwesome
                            "Vision" -> Icons.Default.CameraAlt
                            else -> Icons.Default.Psychology
                        }, contentDescription = item) },
                        label = { Text(item, fontSize = 10.sp) },
                        colors = NavigationBarItemDefaults.colors(selectedIconColor = Cyan, selectedTextColor = Cyan,
                            indicatorColor = Color(0xFF18334A), unselectedIconColor = Muted, unselectedTextColor = Muted)
                    )
                }
            }
        }) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).background(
                Brush.verticalGradient(listOf(Color(0xFF0A1423), Bg))
            ).padding(horizontal = 18.dp)) {
                TopBar()
                when(page) {
                    "Home" -> HomeScreen(
                        onNavigate = { page = it },
                        onSpeak = { activity.speak("NEXUS online. All primary systems are ready.") }
                    )
                    "Assistant" -> AssistantScreen(prompt, { prompt = it }, result, busy,
                        onVoice = {
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to NEXUS")
                            }
                            runCatching { voiceLauncher.launch(intent) }.onFailure { result = "Speech recognition is not available on this device." }
                        },
                        onSend = {
                            val q = prompt.trim()
                            if (q.isNotEmpty()) {
                                busy = true
                                scope.launch {
                                    result = NexusApi.ask(q)
                                    busy = false
                                    activity.speak(result.take(240))
                                }
                            }
                        })
                    "Studio" -> StudioScreen(prompt, { prompt = it }, result, busy, onGenerate = { kind ->
                        if (prompt.isBlank()) result = "Enter a prompt first."
                        else {
                            busy = true
                            scope.launch {
                                result = NexusApi.generate(kind, prompt)
                                busy = false
                            }
                        }
                    })
                    "Vision" -> VisionScreen(result, onCamera = {
                        val intent = Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE)
                        runCatching { cameraLauncher.launch(intent) }.onFailure { result = "No camera app found." }
                    }, onSearch = { page = "Assistant"; prompt = "Analyze this: " })
                    else -> MemoryScreen(memories, onSave = { value ->
                        val updated = (memories + value).filter { it.isNotBlank() }.distinct()
                        memories = updated
                        memory = updated.joinToString("\n")
                        activity.getPreferences(0).edit().putString("memory", memory).apply()
                    }, onDelete = { value ->
                        memories = memories - value
                        memory = memories.joinToString("\n")
                        activity.getPreferences(0).edit().putString("memory", memory).apply()
                    })
                }
            }
        }
    }
}

@Composable
fun TopBar() {
    Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF12304A)), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Hub, null, tint = Cyan, modifier = Modifier.size(25.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("N E X U S", color = Color.White, fontWeight = FontWeight.Bold, letterSpacing = 3.sp, fontSize = 17.sp)
            Text("PERSONAL AI SYSTEM", color = Cyan, fontSize = 9.sp, letterSpacing = 2.sp)
        }
        Surface(color = Color(0xFF123629), shape = CircleShape) {
            Text("● ONLINE", color = Color(0xFF69E6B1), fontSize = 9.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp))
        }
    }
}

@Composable
fun HomeScreen(onNavigate: (String) -> Unit, onSpeak: () -> Unit) {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(12.dp))
        Text("PERSONAL AI CORE", color = Cyan, fontSize = 10.sp, letterSpacing = 3.sp)
        Spacer(Modifier.height(14.dp))
        ArcReactor()
        Spacer(Modifier.height(14.dp))
        Text("Good day, Creator.", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.SemiBold)
        Text("All systems are ready for your command.", color = Muted, fontSize = 12.sp)
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            StatusChip("VOICE", "READY")
            StatusChip("VISION", "READY")
            StatusChip("AI CORE", "READY")
        }
        Spacer(Modifier.height(24.dp))
        Text("QUICK ACCESS", color = Muted, fontSize = 10.sp, letterSpacing = 2.sp, modifier = Modifier.align(Alignment.Start))
        Spacer(Modifier.height(10.dp))
        val tiles = listOf(
            Triple("Voice assistant", Icons.Default.Mic, "Assistant"),
            Triple("AI image & video", Icons.Default.AutoAwesome, "Studio"),
            Triple("Camera vision", Icons.Default.CameraAlt, "Vision"),
            Triple("Personal memory", Icons.Default.Psychology, "Memory")
        )
        tiles.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { tile ->
                    Card(Modifier.weight(1f).padding(bottom = 10.dp).clickable { onNavigate(tile.third) },
                        colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(16.dp)) {
                        Column(Modifier.fillMaxWidth().padding(15.dp)) {
                            Icon(tile.second, null, tint = Cyan, modifier = Modifier.size(25.dp))
                            Spacer(Modifier.height(12.dp))
                            Text(tile.first, color = Color.White, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                            Text("Open module  →", color = Muted, fontSize = 10.sp)
                        }
                    }
                }
            }
        }
        OutlinedButton(onClick = onSpeak, modifier = Modifier.fillMaxWidth(), border = androidx.compose.foundation.BorderStroke(1.dp, Cyan)) {
            Icon(Icons.Default.VolumeUp, null, tint = Cyan)
            Spacer(Modifier.width(8.dp))
            Text("ACTIVATE NEXUS VOICE", color = Cyan)
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
fun ArcReactor() {
    val transition = rememberInfiniteTransition(label = "reactor")
    val rotation by transition.animateFloat(0f, 360f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "rotation")
    Box(Modifier.size(190.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(180.dp).rotate(rotation).border(1.dp, Cyan.copy(alpha = .65f), CircleShape).padding(13.dp).border(1.dp, Cyan.copy(alpha = .35f), CircleShape))
        Box(Modifier.size(130.dp).border(2.dp, Cyan, CircleShape).padding(12.dp).border(1.dp, Color(0xFF24749A), CircleShape).background(Color(0xFF102C43), CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.AllInclusive, null, tint = Cyan, modifier = Modifier.size(66.dp))
        }
        Box(Modifier.size(8.dp).offset(y = (-88).dp).background(Color.White, CircleShape))
    }
}

@Composable
fun StatusChip(name: String, state: String) {
    Surface(color = Color(0xFF102A2B), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(name, color = Muted, fontSize = 8.sp)
            Text(state, color = Color(0xFF65E5B0), fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun AssistantScreen(prompt: String, onPrompt: (String) -> Unit, result: String, busy: Boolean, onVoice: () -> Unit, onSend: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        SectionTitle("VOICE COMMAND CENTER", "Talk naturally with your AI assistant.")
        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.GraphicEq, null, tint = Cyan, modifier = Modifier.size(55.dp))
                Text("LISTENING INTERFACE", color = Cyan, fontSize = 10.sp, letterSpacing = 2.sp)
                Spacer(Modifier.height(12.dp))
                Button(onClick = onVoice, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF17445C))) {
                    Icon(Icons.Default.Mic, null); Spacer(Modifier.width(8.dp)); Text("TAP TO SPEAK")
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        OutlinedTextField(prompt, onPrompt, Modifier.fillMaxWidth(), label = { Text("Type a command") }, placeholder = { Text("Ask NEXUS anything...") })
        Spacer(Modifier.height(8.dp))
        Button(onClick = onSend, Modifier.fillMaxWidth(), enabled = !busy) {
            if (busy) CircularProgressIndicator(Modifier.size(18.dp), color = Bg, strokeWidth = 2.dp)
            else Icon(Icons.Default.Send, null)
            Spacer(Modifier.width(8.dp)); Text(if (busy) "PROCESSING" else "SEND COMMAND")
        }
        Spacer(Modifier.height(14.dp))
        ResultCard(result)
        Text("Tip: Voice recognition uses the speech service installed on your phone.", color = Muted, fontSize = 10.sp)
    }
}

@Composable
fun StudioScreen(prompt: String, onPrompt: (String) -> Unit, result: String, busy: Boolean, onGenerate: (String) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        SectionTitle("GENERATIVE STUDIO", "Create images and videos using text prompts.")
        OutlinedTextField(prompt, onPrompt, Modifier.fillMaxWidth(), minLines = 4, label = { Text("Describe your creation") }, placeholder = { Text("A futuristic city at sunset...") })
        Spacer(Modifier.height(12.dp))
        Button(onClick = { onGenerate("image") }, Modifier.fillMaxWidth(), enabled = !busy) {
            Icon(Icons.Default.Image, null); Spacer(Modifier.width(8.dp)); Text("GENERATE IMAGE")
        }
        OutlinedButton(onClick = { onGenerate("video") }, Modifier.fillMaxWidth(), enabled = !busy) {
            Icon(Icons.Default.Movie, null); Spacer(Modifier.width(8.dp)); Text("GENERATE VIDEO")
        }
        Spacer(Modifier.height(12.dp))
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        ResultCard(result)
        Text("Image/video creation requires a connected generation backend. The app does not contain paid model credentials.", color = Muted, fontSize = 10.sp)
    }
}

@Composable
fun VisionScreen(result: String, onCamera: () -> Unit, onSearch: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        SectionTitle("COMPUTER VISION", "Use your phone camera as NEXUS's eyes.")
        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.CameraAlt, null, tint = Cyan, modifier = Modifier.size(64.dp))
                Spacer(Modifier.height(12.dp))
                Text("CAMERA MODULE", color = Color.White, fontWeight = FontWeight.Bold)
                Text("Capture an image for AI analysis", color = Muted, fontSize = 11.sp)
                Spacer(Modifier.height(16.dp))
                Button(onClick = onCamera, Modifier.fillMaxWidth()) { Text("OPEN CAMERA") }
            }
        }
        Spacer(Modifier.height(12.dp))
        ResultCard(result)
        Text("This starter captures through the phone's camera app. Live camera streaming and image upload need a configured vision API.", color = Muted, fontSize = 10.sp)
        Spacer(Modifier.height(10.dp))
        OutlinedButton(onClick = onSearch, Modifier.fillMaxWidth()) { Text("ASK NEXUS ABOUT AN IMAGE") }
    }
}

@Composable
fun MemoryScreen(memories: List<String>, onSave: (String) -> Unit, onDelete: (String) -> Unit) {
    var value by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize()) {
        SectionTitle("PERSONAL MEMORY", "Save useful notes locally on this device.")
        OutlinedTextField(value, { value = it }, Modifier.fillMaxWidth(), label = { Text("Remember something...") })
        Spacer(Modifier.height(8.dp))
        Button(onClick = { if (value.isNotBlank()) { onSave(value.trim()); value = "" } }, Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Save, null); Spacer(Modifier.width(8.dp)); Text("SAVE MEMORY")
        }
        Spacer(Modifier.height(16.dp))
        Text("SAVED NOTES  •  ${memories.size}", color = Cyan, fontSize = 11.sp, letterSpacing = 2.sp)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(memories) { item ->
                Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(item, Modifier.weight(1f), color = Color.White, fontSize = 13.sp)
                        IconButton(onClick = { onDelete(item) }) { Icon(Icons.Default.Delete, null, tint = Color(0xFFFF7185)) }
                    }
                }
            }
        }
        Text("Memory is stored in app preferences. It is not synced or encrypted in this starter build.", color = Muted, fontSize = 10.sp)
    }
}

@Composable
fun SectionTitle(title: String, subtitle: String) {
    Column(Modifier.padding(vertical = 12.dp)) {
        Text(title, color = Cyan, fontSize = 11.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, color = Muted, fontSize = 12.sp)
    }
}

@Composable
fun ResultCard(text: String) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Text("NEXUS RESPONSE", color = Cyan, fontSize = 9.sp, letterSpacing = 2.sp)
            Spacer(Modifier.height(7.dp))
            Text(text, color = Color.White, fontSize = 13.sp)
        }
    }
}
