package com.horizon.launcher

import android.content.Intent
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.StickyNote2
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.HourglassBottom
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val Warn = Color(0xFFFF6B35)

@Composable
private fun ExtraCard(
    title: String,
    icon: ImageVector,
    tint: Color = MaterialTheme.colorScheme.primary,
    background: Color? = null,
    action: Pair<String, () -> Unit>? = null,
    content: @Composable () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth()
            .then(if (background != null) Modifier.clip(RoundedCornerShape(24.dp)).background(background) else Modifier.card3d())
            .padding(18.dp).animateContentSize(),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(title, color = tint, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            action?.let { (label, go) ->
                Text(
                    label, color = MaterialTheme.colorScheme.primary, fontSize = 13.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.clip(CircleShape).clickable(onClick = go).padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        content()
    }
}

private fun clock(ms: Long, context: android.content.Context): String =
    Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(
        DateTimeFormatter.ofPattern(if (android.text.format.DateFormat.is24HourFormat(context)) "EEE HH:mm" else "EEE h:mm a", Locale.getDefault()),
    )

// ---------- Severe weather ----------

@Composable
fun AlertsCard(vm: LauncherViewModel) {
    val context = LocalContext.current
    val alerts by vm.alerts.collectAsState()
    if (alerts.isEmpty()) return
    var open by remember { mutableStateOf<String?>(null) }
    ExtraCard("Weather alert", Icons.Outlined.Warning, tint = Warn, background = Warn.copy(alpha = 0.14f)) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            alerts.take(3).forEach { a ->
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { open = if (open == a.id) null else a.id }) {
                    Text(a.event, color = LocalInk.current, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        listOfNotNull(a.severity.takeIf { it.isNotBlank() }, a.ends?.let { "until " + clock(it, context) }).joinToString(" · "),
                        color = LocalInk.current.copy(alpha = 0.65f), fontSize = 13.sp,
                    )
                    if (open == a.id) {
                        Spacer(Modifier.height(8.dp))
                        if (a.instruction.isNotBlank()) {
                            Text(a.instruction, color = LocalInk.current, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            Spacer(Modifier.height(6.dp))
                        }
                        Text(a.description, color = LocalInk.current.copy(alpha = 0.8f), fontSize = 13.sp)
                    } else {
                        Text("Tap for details", color = Warn, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
                    }
                }
            }
        }
    }
}

// ---------- Screen time ----------

@Composable
fun ScreenTimeCard(vm: LauncherViewModel) {
    val context = LocalContext.current
    val st by vm.screenTime.collectAsState()
    val apps by vm.apps.collectAsState()
    var access by remember { mutableStateOf(ScreenTimeReader.hasAccess(context)) }
    // Check again every few seconds while you might be in Android's settings granting it.
    LaunchedEffect(access) {
        while (!access) {
            delay(2000)
            access = ScreenTimeReader.hasAccess(context)
            if (access) vm.refreshScreenTime()
        }
    }
    LaunchedEffect(Unit) { vm.refreshScreenTime() }
    ExtraCard("Screen time today", Icons.Outlined.HourglassBottom) {
        if (!access) {
            Text("See how long you spend on your phone and in which apps.", color = LocalInk.current.copy(alpha = 0.7f), fontSize = 14.sp)
            Spacer(Modifier.height(10.dp))
            Text(
                "Allow usage access",
                color = MaterialTheme.colorScheme.onPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                modifier = Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.primary)
                    .clickable { context.startSafely(Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            )
            return@ExtraCard
        }
        val s = st ?: run {
            Text("Adding it up…", color = LocalInk.current.copy(alpha = 0.6f), fontSize = 14.sp)
            return@ExtraCard
        }
        Text(ScreenTimeReader.format(s.totalMs), color = LocalInk.current, fontSize = 28.sp, fontWeight = FontWeight.Medium)
        if (s.top.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            val max = s.top.first().second.coerceAtLeast(1)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                s.top.forEach { (pkg, ms) ->
                    val app = apps.firstOrNull { it.packageName == pkg }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (app != null) AppImage(app, 26.dp) else Spacer(Modifier.size(26.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(app?.label ?: pkg, color = LocalInk.current, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Box(
                                Modifier.fillMaxWidth(ms.toFloat() / max).height(4.dp).clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)),
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(ScreenTimeReader.format(ms), color = LocalInk.current.copy(alpha = 0.7f), fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

// ---------- Battery health ----------

@Composable
fun BatteryHealthCard() {
    val context = LocalContext.current
    val b by produceState(BatteryHealthReader.read(context)) {
        while (true) {
            delay(5000)
            value = BatteryHealthReader.read(context)
        }
    }
    val h = b ?: return
    val fahrenheit = Locale.getDefault().country in setOf("US", "LR", "MM")
    val temp = if (fahrenheit) "${(h.tempC * 9 / 5 + 32).toInt()}°F" else "${h.tempC.toInt()}°C"
    val hot = h.tempC >= 40f
    ExtraCard(
        "Battery health", Icons.Outlined.BatteryStd,
        action = "Battery settings" to { context.startSafely(Intent(Intent.ACTION_POWER_USAGE_SUMMARY)) },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Fact("Health", h.health, if (h.health == "Good") Color(0xFF4CC38A) else Warn)
            Fact("Temperature", temp, if (hot) Warn else null)
            h.cycles?.let { Fact("Charge cycles", "$it", null) }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Fact("Level", "${h.level}%", null)
            Fact("Voltage", String.format(Locale.US, "%.2f V", h.voltage), null)
            h.watts?.let { w -> Fact(if (w >= 0) "Charging at" else "Using", String.format(Locale.US, "%.1f W", kotlin.math.abs(w)), null) }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            when {
                hot -> "It's warm. Take it off the charger or out of the sun for a while."
                h.charging && h.level >= 80 -> "Tip: stopping at 80% keeps the battery healthy for longer. Turn on Charging optimization in battery settings."
                else -> "Tip: keeping it between 20% and 80% and away from heat helps the battery last for years."
            },
            color = LocalInk.current.copy(alpha = 0.6f), fontSize = 13.sp,
        )
    }
}

@Composable
private fun Fact(label: String, value: String, color: Color?) {
    Column {
        Text(label, color = LocalInk.current.copy(alpha = 0.5f), fontSize = 12.sp)
        Text(value, color = color ?: LocalInk.current, fontSize = 16.sp, fontWeight = FontWeight.Medium)
    }
}

// ---------- Notes ----------

@Composable
fun NotesCard(vm: LauncherViewModel) {
    val context = LocalContext.current
    val notes by vm.notes.collectAsState()
    ExtraCard("Notes", Icons.AutoMirrored.Outlined.StickyNote2, action = "+ New" to { vm.newNote() }) {
        if (notes.isEmpty()) {
            Text(
                "Jot something down. You can also set a gesture to New note.",
                color = LocalInk.current.copy(alpha = 0.6f), fontSize = 14.sp,
                modifier = Modifier.clickable { vm.newNote() },
            )
            return@ExtraCard
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            notes.take(5).forEach { n ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(LocalInk.current.copy(alpha = 0.05f))
                        .clickable { vm.editNote(n) }.padding(start = 12.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(n.text, color = LocalInk.current, fontSize = 15.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        Text(clock(n.time, context), color = LocalInk.current.copy(alpha = 0.45f), fontSize = 11.sp)
                    }
                    Icon(
                        Icons.Outlined.Close, "Delete note", tint = LocalInk.current.copy(alpha = 0.5f),
                        modifier = Modifier.clip(CircleShape).clickable { vm.deleteNote(n) }.padding(10.dp).size(18.dp),
                    )
                }
            }
            if (notes.size > 5) Text("+ ${notes.size - 5} more", color = LocalInk.current.copy(alpha = 0.5f), fontSize = 12.sp)
        }
    }
}

/** Write a quick note; saved when you go back or tap Save. Empty notes aren't kept. */
@Composable
fun NoteScreen(vm: LauncherViewModel, onClose: () -> Unit) {
    val editing by vm.editingNote.collectAsState()
    val start = remember { editing }
    var text by remember { mutableStateOf(start?.text.orEmpty()) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    fun saveAndClose() {
        vm.saveNote(start?.id, text)
        onClose()
    }
    Box(Modifier.fillMaxSize().swallowTouches().background(LocalThemeSurface.current.copy(alpha = 0.98f))) {
        Column(Modifier.readableWidth().statusBarsPadding().navigationBarsPadding().imePadding().padding(horizontal = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 12.dp)) {
                Icon(
                    Icons.AutoMirrored.Outlined.ArrowBack, "Save and go back", tint = LocalInk.current,
                    modifier = Modifier.clip(CircleShape).clickable { saveAndClose() }.padding(8.dp).size(24.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(if (start == null) "New note" else "Note", color = LocalInk.current, fontSize = 24.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                Text(
                    "Save",
                    color = MaterialTheme.colorScheme.onPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.primary)
                        .clickable { saveAndClose() }.padding(horizontal = 18.dp, vertical = 10.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            TextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text("Write something…") },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = LocalInk.current.copy(alpha = 0.05f),
                    unfocusedContainerColor = LocalInk.current.copy(alpha = 0.05f),
                    focusedTextColor = LocalInk.current,
                    unfocusedTextColor = LocalInk.current,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 17.sp, lineHeight = 24.sp),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 220.dp).weight(1f, fill = false).focusRequester(focus),
            )
        }
    }
}

// ---------- Undo ----------

/** "App removed · Undo" for 10 seconds after a change you might regret. */
@Composable
fun UndoBar(vm: LauncherViewModel, modifier: Modifier = Modifier) {
    val u by vm.undo.collectAsState()
    val offer = u ?: return
    Row(
        modifier
            .widthIn(max = 480.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xF0202124))
            .padding(start = 18.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(offer.message, color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f, fill = false))
        Spacer(Modifier.width(16.dp))
        Text(
            "Undo",
            color = Color(0xFF8AB4F8), fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clip(CircleShape).clickable { vm.undoLast() }.padding(horizontal = 14.dp, vertical = 10.dp),
        )
    }
}
