package com.horizon.launcher

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Message
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ---------- Guest mode ----------

/**
 * Hand your phone over: only the apps you picked show, and leaving takes your fingerprint or
 * screen lock. (Android still lets anyone pull down notifications; for full lockdown use
 * Android's own guest user or app pinning.)
 */
@Composable
fun GuestScreen(vm: LauncherViewModel) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsState()
    val apps by vm.apps.collectAsState()
    val guestApps = remember(settings.guestApps, apps) {
        settings.guestApps.mapNotNull { k -> apps.firstOrNull { it.key == k } }
    }
    BackHandler { /* stays until unlocked */ }
    Box(Modifier.fillMaxSize().swallowTouches().background(Color(0xFF0B0E14))) {
        Column(Modifier.readableWidth().statusBarsPadding().navigationBarsPadding().padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Guest mode", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Medium)
                    Text("Only these apps are available", color = Color.White.copy(alpha = 0.6f), fontSize = 14.sp)
                }
                Row(
                    Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.12f))
                        .clickable { unlockWithBiometrics(context, "Leave guest mode") { vm.setGuest(false) } }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.Lock, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Exit", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                }
            }
            Spacer(Modifier.height(28.dp))
            if (guestApps.isEmpty()) {
                Text(
                    "No apps picked yet. Exit, then choose guest apps in Settings → Privacy.",
                    color = Color.White.copy(alpha = 0.7f), fontSize = 15.sp,
                )
            }
            LazyVerticalGrid(columns = GridCells.Adaptive(92.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                items(guestApps, key = { it.key }) { app ->
                    Column(
                        Modifier.clip(RoundedCornerShape(18.dp)).clickable { vm.launch(app) }.padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        AppImage(app, 64.dp)
                        Spacer(Modifier.height(6.dp))
                        Text(app.label, color = Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

// ---------- Car mode ----------

/** Big, simple buttons for the road: maps, music, calls, messages, and a voice button. */
@Composable
fun CarScreen(vm: LauncherViewModel, onClose: () -> Unit) {
    val context = LocalContext.current
    val media by IslandHub.media.collectAsState()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(10_000) } }
    val is24 = android.text.format.DateFormat.is24HourFormat(context)
    Box(Modifier.fillMaxSize().swallowTouches().background(Color(0xFF05070C))) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    SimpleDateFormat(if (is24) "HH:mm" else "h:mm", Locale.getDefault()).format(Date(now)),
                    color = Color.White, fontSize = 64.sp, fontWeight = FontWeight.Light, modifier = Modifier.weight(1f),
                )
                Icon(
                    Icons.Outlined.Close, "Leave car mode", tint = Color.White.copy(alpha = 0.7f),
                    modifier = Modifier.clip(CircleShape).clickable(onClick = onClose).padding(14.dp).size(28.dp),
                )
            }
            media?.let { m ->
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Color.White.copy(alpha = 0.08f)).padding(20.dp),
                ) {
                    Text(m.title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(m.artist, color = Color.White.copy(alpha = 0.6f), fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(14.dp))
                    val ctl = m.controller.transportControls
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                        CarRound(Icons.Filled.SkipPrevious, 64) { runCatching { ctl.skipToPrevious() } }
                        CarRound(if (m.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, 84, filled = true) {
                            runCatching { if (m.playing) ctl.pause() else ctl.play() }
                        }
                        CarRound(Icons.Filled.SkipNext, 64) { runCatching { ctl.skipToNext() } }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    CarTile("Maps", Icons.Outlined.Map, Color(0xFF34A853), Modifier.weight(1f)) {
                        context.startSafely(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=")))
                    }
                    CarTile("Music", Icons.Outlined.MusicNote, Color(0xFFFF5C8A), Modifier.weight(1f)) {
                        context.startSafely(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC))
                    }
                }
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    CarTile("Phone", Icons.Outlined.Call, Color(0xFF4285F4), Modifier.weight(1f)) {
                        context.startSafely(Intent(Intent.ACTION_DIAL))
                    }
                    CarTile("Messages", Icons.AutoMirrored.Outlined.Message, Color(0xFFFBBC04), Modifier.weight(1f)) {
                        context.startSafely(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING))
                    }
                }
                CarTile("Ask Assistant", Icons.Outlined.Mic, Color(0xFF8AB4F8), Modifier.fillMaxWidth().height(96.dp)) {
                    context.startSafely(Intent(Intent.ACTION_VOICE_COMMAND))
                }
            }
        }
    }
}

@Composable
private fun CarTile(label: String, icon: ImageVector, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.fillMaxSize().clip(RoundedCornerShape(28.dp)).background(color.copy(alpha = 0.18f)).clickable(onClick = onClick).padding(18.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(44.dp))
        Spacer(Modifier.height(8.dp))
        Text(label, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun CarRound(icon: ImageVector, sizeDp: Int, filled: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.size(sizeDp.dp).aspectRatio(1f).clip(CircleShape)
            .background(if (filled) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.1f)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = if (filled) MaterialTheme.colorScheme.onPrimary else Color.White, modifier = Modifier.size((sizeDp * 0.5f).dp))
    }
}

// ---------- Routines ----------

object Routines {
    /** True inside your bedtime window (it can cross midnight). */
    fun isBedtime(s: LauncherSettings, minuteOfDay: Int = java.time.LocalTime.now().let { it.hour * 60 + it.minute }): Boolean {
        if (!s.bedtimeOn) return false
        val a = s.bedtimeStart
        val b = s.bedtimeEnd
        return if (a <= b) minuteOfDay in a until b else minuteOfDay >= a || minuteOfDay < b
    }

    fun clock(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        val h12 = if (h % 12 == 0) 12 else h % 12
        return String.format(Locale.getDefault(), "%d:%02d %s", h12, m, if (h < 12) "AM" else "PM")
    }

    /** Names of paired Bluetooth devices (needs the nearby-devices permission). */
    @android.annotation.SuppressLint("MissingPermission")
    fun pairedDevices(context: Context): List<String> = runCatching {
        val bt = context.getSystemService(android.bluetooth.BluetoothManager::class.java)?.adapter ?: return emptyList()
        bt.bondedDevices.mapNotNull { it.name }.sorted()
    }.getOrDefault(emptyList())
}

// ---------- Sync between your phones and tablet ----------

/**
 * One small file you keep in Google Drive (or anywhere the file picker can save). Each device
 * reads it when Horizon opens and writes its changes back: notes, followed topics, teams,
 * stocks and your emoji battery style.
 */
object SyncFile {
    fun read(context: Context, uri: Uri): JSONObject? = runCatching {
        context.contentResolver.openInputStream(uri)?.use { it.bufferedReader().readText() }?.takeIf { it.isNotBlank() }?.let(::JSONObject)
    }.getOrNull()

    fun write(context: Context, uri: Uri, data: JSONObject): Boolean = runCatching {
        context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(data.toString(2).toByteArray()) }
        true
    }.getOrDefault(false)

    fun build(s: LauncherSettings, notes: List<Note>, emoji: EmojiBatteryStyle, device: String): JSONObject = JSONObject()
        .put("app", "Horizon sync")
        .put("updated", System.currentTimeMillis())
        .put("device", device)
        .put("notes", JSONArray(notes.map { JSONObject().put("id", it.id).put("text", it.text).put("time", it.time) }))
        .put("newsKeywords", JSONArray(s.newsKeywords))
        .put("sports", JSONArray(s.sportsTeams))
        .put("stocks", JSONArray(s.stocks))
        .put("newsSaved", JSONArray(s.newsSaved.map { storyToJson(it) }))
        .put("emoji", emoji.toJson())

    fun notesOf(o: JSONObject): List<Note> = o.optJSONArray("notes")?.let { a ->
        (0 until a.length()).map { a.getJSONObject(it) }.map { Note(it.optLong("id"), it.optString("text"), it.optLong("time")) }
    }.orEmpty()

    fun strings(o: JSONObject, key: String): List<String> =
        o.optJSONArray(key)?.let { a -> (0 until a.length()).map { a.optString(it) }.filter { it.isNotEmpty() } }.orEmpty()
}

// ---------- Controller mode ----------

/**
 * Lets a game controller or keyboard move between icons: the D-pad moves focus, A / Enter opens,
 * Y / Menu opens the long-press menu. The focused icon gets a bright ring.
 */
@Composable
fun Modifier.controllerFocus(enabled: Boolean, onActivate: () -> Unit, onMenu: () -> Unit): Modifier {
    if (!enabled) return this
    var focused by remember { androidx.compose.runtime.mutableStateOf(false) }
    val ring = MaterialTheme.colorScheme.primary
    return this
        .onFocusChanged { focused = it.isFocused }
        .then(
            if (focused) Modifier
                .background(ring.copy(alpha = 0.18f), RoundedCornerShape(18.dp))
                .border(2.dp, ring, RoundedCornerShape(18.dp))
            else Modifier,
        )
        .onKeyEvent { e ->
            if (e.type != KeyEventType.KeyUp) return@onKeyEvent false
            when (e.key) {
                Key.ButtonA, Key.Enter, Key.NumPadEnter, Key.DirectionCenter -> { onActivate(); true }
                Key.ButtonY, Key.Menu, Key.ButtonX -> { onMenu(); true }
                else -> false
            }
        }
        .focusable()
}
