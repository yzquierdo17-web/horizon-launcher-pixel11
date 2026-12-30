package com.horizon.launcher

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import android.speech.tts.TextToSpeech
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Message
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Directions
import androidx.compose.material.icons.outlined.FlashlightOn
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Nfc
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalTime
import java.util.Locale

// ---------- Smart search ----------

/** Something you typed that Horizon can just do: "timer 10 min", "call mom", "wifi"… */
data class SmartCommand(val icon: ImageVector, val title: String, val subtitle: String?, val run: (Context) -> Unit)

object SmartSearch {
    fun parse(context: Context, raw: String): List<SmartCommand> {
        val q = raw.trim()
        val l = q.lowercase(Locale.getDefault())
        if (l.length < 3) return emptyList()
        val out = mutableListOf<SmartCommand>()

        // Timer: "timer 10 min", "set a timer for 90 seconds", "5 min timer"
        Regex("""(?:set (?:a )?)?timer(?: for)? (\d+)\s*(s|sec|secs|seconds?|m|min|mins|minutes?|h|hr|hrs|hours?)?|(\d+)\s*(s|sec|secs|seconds?|m|min|mins|minutes?|h|hr|hrs|hours?) timer""")
            .find(l)?.let { m ->
                val n = (m.groupValues[1].ifEmpty { m.groupValues[3] }).toIntOrNull() ?: return@let
                val unit = m.groupValues[2].ifEmpty { m.groupValues[4] }.ifEmpty { "m" }
                val secs = when (unit.first()) { 's' -> n; 'h' -> n * 3600; else -> n * 60 }
                val label = when (unit.first()) { 's' -> "$n seconds"; 'h' -> "$n hours"; else -> "$n minutes" }
                out += SmartCommand(Icons.Outlined.Timer, "Start a $label timer", null) {
                    it.startSafely(Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, secs).putExtra(AlarmClock.EXTRA_SKIP_UI, false))
                }
            }

        // Alarm: "alarm 7", "alarm at 6:45 am", "wake me at 7:30"
        Regex("""(?:alarm|wake me)(?: up)?(?: at| for)? (\d{1,2})(?::(\d{2}))?\s*(am|pm|a\.m\.|p\.m\.)?""").find(l)?.let { m ->
            var h = m.groupValues[1].toIntOrNull() ?: return@let
            val min = m.groupValues[2].toIntOrNull() ?: 0
            val ap = m.groupValues[3]
            if (ap.startsWith("p") && h < 12) h += 12
            if (ap.startsWith("a") && h == 12) h = 0
            if (h > 23 || min > 59) return@let
            val shown = LocalTime.of(h, min).format(java.time.format.DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()))
            out += SmartCommand(Icons.Outlined.Alarm, "Set an alarm for $shown", null) {
                it.startSafely(
                    Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR, h).putExtra(AlarmClock.EXTRA_MINUTES, min)
                        .putExtra(AlarmClock.EXTRA_SKIP_UI, false),
                )
            }
        }

        // Call / text someone
        Regex("""^(call|ring|phone) (.+)$""").find(l)?.let { m ->
            val who = q.substring(m.groupValues[1].length).trim()
            numberFor(context, who)?.let { (name, number) ->
                out += SmartCommand(Icons.Outlined.Call, "Call $name", number) { it.startSafely(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(number)))) }
            }
        }
        Regex("""^(text|message|sms) (\S+(?: \S+)?)(?: (.*))?$""").find(l)?.let { m ->
            val rest = q.substring(m.groupValues[1].length).trim()
            // Try two-word names first ("text Mary Ann hello"), then one word.
            val words = rest.split(' ')
            val pick = listOf(2, 1).firstNotNullOfOrNull { n ->
                if (words.size < n) null else numberFor(context, words.take(n).joinToString(" "))?.let { it to words.drop(n).joinToString(" ") }
            }
            pick?.let { (contact, body) ->
                val (name, number) = contact
                out += SmartCommand(Icons.AutoMirrored.Outlined.Message, "Text $name", body.ifBlank { number }) {
                    it.startSafely(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(number))).putExtra("sms_body", body))
                }
            }
        }

        // Directions and music
        Regex("""^(?:navigate|directions|drive|take me) (?:to )?(.+)$""").find(l)?.let { m ->
            val place = q.substring(q.length - m.groupValues[1].length)
            out += SmartCommand(Icons.Outlined.Directions, "Directions to $place", "Opens Maps") {
                it.startSafely(Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=" + Uri.encode(place))))
            }
        }
        Regex("""^play (.+)$""").find(l)?.let { m ->
            val what = q.substring(q.length - m.groupValues[1].length)
            out += SmartCommand(Icons.Outlined.MusicNote, "Play $what", "In your music app") {
                it.startSafely(Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).putExtra(android.app.SearchManager.QUERY, what))
            }
        }

        // Quick settings by name
        fun setting(words: List<String>, icon: ImageVector, title: String, intent: () -> Intent) {
            if (words.any { l == it || l.startsWith("$it ") || l.endsWith(" $it") }) out += SmartCommand(icon, title, "Quick setting") { it.startSafely(intent()) }
        }
        setting(listOf("wifi", "wi-fi", "internet"), Icons.Outlined.Wifi, "Wi-Fi") { Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY) }
        setting(listOf("bluetooth"), Icons.Outlined.Bluetooth, "Bluetooth") { Intent(Settings.ACTION_BLUETOOTH_SETTINGS) }
        setting(listOf("dark mode", "dark theme", "display", "brightness"), Icons.Outlined.DarkMode, "Display and dark mode") { Intent(Settings.ACTION_DISPLAY_SETTINGS) }
        setting(listOf("volume", "sound", "ringer"), Icons.AutoMirrored.Outlined.VolumeUp, "Volume") { Intent(Settings.Panel.ACTION_VOLUME) }
        setting(listOf("nfc", "tap to pay"), Icons.Outlined.Nfc, "NFC") { Intent(Settings.Panel.ACTION_NFC) }
        setting(listOf("battery", "battery saver"), Icons.Outlined.BatteryStd, "Battery") { Intent(Intent.ACTION_POWER_USAGE_SUMMARY) }
        if (listOf("flashlight", "torch", "flash light").any { l.startsWith(it) }) {
            out += SmartCommand(Icons.Outlined.FlashlightOn, "Flashlight on / off", null) { Torch.toggle(it) }
        }
        return out.take(3)
    }

    /** First phone number for a contact whose name matches (needs contacts access). */
    private fun numberFor(context: Context, name: String): Pair<String, String>? {
        val n = name.trim()
        if (n.isEmpty()) return null
        if (n.all { it.isDigit() || it in "+-() " } && n.count { it.isDigit() } >= 3) return n to n
        if (!hasContactsPermission(context)) return null
        return runCatching {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER),
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?",
                arrayOf("%$n%"),
                "${ContactsContract.CommonDataKinds.Phone.STARRED} DESC",
            )?.use { c -> if (c.moveToFirst()) c.getString(0) to c.getString(1) else null }
        }.getOrNull()
    }
}

// ---------- Clipboard history ----------

data class Clip(val text: String, val time: Long, val pinned: Boolean)

/**
 * The last things you copied. Android only lets Horizon read the clipboard while it's on
 * screen, so each new copy is saved the next time you come back to the home screen.
 * Passwords and other copies marked private are never saved.
 */
object ClipboardHistory {
    private const val KEY = "clips"

    fun load(context: Context): List<Clip> = runCatching {
        val a = JSONArray(context.getSharedPreferences("horizon", Context.MODE_PRIVATE).getString(KEY, "[]"))
        (0 until a.length()).map { a.getJSONObject(it) }.map { Clip(it.optString("t"), it.optLong("time"), it.optBoolean("pin")) }
    }.getOrDefault(emptyList())

    fun save(context: Context, list: List<Clip>) {
        val a = JSONArray(list.map { JSONObject().put("t", it.text).put("time", it.time).put("pin", it.pinned) })
        context.getSharedPreferences("horizon", Context.MODE_PRIVATE).edit().putString(KEY, a.toString()).apply()
    }

    /** Reads the clipboard now (only works while Horizon is in front). Returns the new list if it changed. */
    fun capture(context: Context): List<Clip>? = runCatching {
        val cm = context.getSystemService(ClipboardManager::class.java) ?: return null
        // Reading the clip makes Android show "Horizon pasted from your clipboard", so only read
        // when the description says something new was copied since last time.
        val prefs = context.getSharedPreferences("horizon", Context.MODE_PRIVATE)
        val stamp = cm.primaryClipDescription?.timestamp ?: return null
        if (stamp <= prefs.getLong("clip_stamp", 0L)) return null
        prefs.edit().putLong("clip_stamp", stamp).apply()
        if (cm.primaryClipDescription?.hasMimeType("text/*") != true) return null
        val clip = cm.primaryClip ?: return null
        val desc = clip.description
        if (android.os.Build.VERSION.SDK_INT >= 33 && desc.extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE) == true) return null
        val text = clip.getItemAt(0)?.coerceToText(context)?.toString()?.trim().orEmpty()
        if (text.isEmpty() || text.length > 5000) return null
        val list = load(context)
        if (list.firstOrNull()?.text == text) return null
        val existing = list.firstOrNull { it.text == text }
        val next = (listOf(Clip(text, System.currentTimeMillis(), existing?.pinned == true)) + list.filter { it.text != text })
        val trimmed = next.filter { it.pinned } + next.filter { !it.pinned }.take(25)
        save(context, trimmed)
        trimmed
    }.getOrNull()

    fun copy(context: Context, text: String) {
        context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Horizon", text))
    }
}

@Composable
fun ClipboardScreen(vm: LauncherViewModel, onClose: () -> Unit) {
    val context = LocalContext.current
    val clips by vm.clips.collectAsState()
    Box(Modifier.fillMaxSize().swallowTouches().background(LocalThemeSurface.current.copy(alpha = 0.98f))) {
        Column(Modifier.readableWidth().statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 12.dp)) {
                Icon(
                    Icons.AutoMirrored.Outlined.ArrowBack, "Back", tint = LocalInk.current,
                    modifier = Modifier.clip(CircleShape).clickable(onClick = onClose).padding(8.dp).size(24.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text("Clipboard", color = LocalInk.current, fontSize = 24.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                if (clips.any { !it.pinned }) Text(
                    "Clear", color = MaterialTheme.colorScheme.primary, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.clip(CircleShape).clickable { vm.clearClips() }.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
            Text(
                "Tap to copy again, long-press to pin. Saved when you come back to Horizon; passwords are skipped.",
                color = LocalInk.current.copy(alpha = 0.55f), fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp),
            )
            if (clips.isEmpty()) {
                Text("Nothing yet. Copy something, then come back home.", color = LocalInk.current.copy(alpha = 0.7f), fontSize = 15.sp, modifier = Modifier.padding(top = 20.dp))
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(clips, key = { it.time.toString() + it.text.hashCode() }) { c ->
                    Row(
                        Modifier.fillMaxWidth().card3d(RoundedCornerShape(18.dp))
                            .combinedClickableCompat(
                                onClick = { ClipboardHistory.copy(context, c.text); vm.toast("Copied") },
                                onLongClick = { vm.togglePinClip(c) },
                            )
                            .padding(start = 14.dp, top = 12.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(c.text, color = LocalInk.current, fontSize = 15.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
                            if (c.pinned) Text("Pinned", color = MaterialTheme.colorScheme.primary, fontSize = 11.sp)
                        }
                        Icon(
                            Icons.Outlined.Close, "Remove", tint = LocalInk.current.copy(alpha = 0.5f),
                            modifier = Modifier.clip(CircleShape).clickable { vm.removeClip(c) }.padding(10.dp).size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
private fun Modifier.combinedClickableCompat(onClick: () -> Unit, onLongClick: () -> Unit): Modifier =
    this.combinedClickable(onClick = onClick, onLongClick = onLongClick)

// ---------- Morning briefing ----------

/** Weather, your first event, last night's scores and the top headlines, readable out loud. */
@Composable
fun BriefingCard(vm: LauncherViewModel) {
    val hour = remember { LocalTime.now().hour }
    if (hour !in 5..11) return
    val context = LocalContext.current
    val weather by vm.weather.collectAsState()
    val games by vm.games.collectAsState()
    val news by vm.news.collectAsState()
    val events = remember { runCatching { vm.calendar.eventsToday() }.getOrDefault(emptyList()) }
    val now = System.currentTimeMillis()
    val first = events.firstOrNull { it.begin > now && !it.allDay }
    val finals = games.filter { it.state == "post" && now - it.start < 20 * 3600_000L }
    val headlines = news.take(3)
    val lines = buildList {
        weather?.let { w ->
            add("It's ${w.temp}° and ${weatherWords(w.code)}" + (w.high?.let { h -> w.low?.let { lo -> ", with a high of $h° and a low of $lo°" } } ?: "") + ".")
        }
        if (first != null) add("Your first event is ${first.title} at ${eventWhen(first, context).substringAfter("· ")}.")
        else if (events.isEmpty()) add("Nothing on your calendar today.")
        finals.forEach { g -> add("${g.us.name} ${g.us.score ?: ""}, ${g.them.name} ${g.them.score ?: ""}.") }
        if (headlines.isNotEmpty()) add("In the news: " + headlines.joinToString(". ") { it.title } + ".")
    }
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    var speaking by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { tts?.stop(); tts?.shutdown() } }
    Column(Modifier.fillMaxWidth().card3d().padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.WbSunny, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Your morning briefing", color = MaterialTheme.colorScheme.primary, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            Row(
                Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                    .clickable {
                        if (speaking) { tts?.stop(); speaking = false; return@clickable }
                        val text = "Good morning. " + lines.joinToString(" ")
                        val t = tts
                        if (t != null) {
                            t.speak(text, TextToSpeech.QUEUE_FLUSH, null, "brief"); speaking = true
                        } else {
                            var engine: TextToSpeech? = null
                            engine = TextToSpeech(context) { status ->
                                if (status == TextToSpeech.SUCCESS) {
                                    engine?.language = Locale.getDefault()
                                    engine?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "brief")
                                    speaking = true
                                }
                            }
                            tts = engine
                        }
                    }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(if (speaking) Icons.Outlined.Stop else Icons.AutoMirrored.Outlined.VolumeUp, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (speaking) "Stop" else "Read it to me", color = MaterialTheme.colorScheme.primary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }
        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            lines.forEach { Text(it, color = LocalInk.current, fontSize = 15.sp, lineHeight = 21.sp) }
            if (lines.isEmpty()) Text("Good morning!", color = LocalInk.current, fontSize = 15.sp)
        }
    }
}

private fun weatherWords(code: Int): String = when (code) {
    0 -> "clear"
    1, 2 -> "partly cloudy"
    3 -> "cloudy"
    45, 48 -> "foggy"
    in 51..57 -> "drizzly"
    in 61..67, in 80..82 -> "rainy"
    in 71..77, 85, 86 -> "snowy"
    in 95..99 -> "stormy"
    else -> "mild"
}
