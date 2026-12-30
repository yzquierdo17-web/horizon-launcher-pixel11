package com.horizon.launcher

import android.Manifest
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.DateFormat
import java.util.Date

/** Settings for 0.30: looks, live visuals, feel, routines, guest mode, sync and controllers. */
fun LazyListScope.newSettings(vm: LauncherViewModel, s: LauncherSettings) {
    // ---------- Looks ----------
    item { NHeader("One-tap looks") }
    item { NNote("Each look sets the theme, 3D effects, page turn, clock and emoji battery together. Change anything after.") }
    item {
        val context = LocalContext.current
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Look.entries.forEach { look ->
                Column(
                    Modifier.width(150.dp).card3d(RoundedCornerShape(20.dp))
                        .clickable {
                            vm.updateSettings(look.apply)
                            val face = ClockFace.entries.firstOrNull { it.id == look.apply(s).clockFace }
                            if (face != null && look != Look.DayNight) vm.setClockFace(face)
                            EmojiBatteryPrefs.update(context, look.emoji)
                            Feedback.play(Feel.Success)
                            vm.toast("${look.label} look on")
                        }
                        .padding(14.dp),
                ) {
                    Text(look.label, color = LocalInk.current, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.size(4.dp))
                    Text(look.blurb, color = LocalInk.current.copy(alpha = 0.6f), fontSize = 12.sp, lineHeight = 16.sp)
                }
            }
        }
    }

    // ---------- Live visuals ----------
    item { NHeader("Live visuals") }
    item {
        val context = LocalContext.current
        NAction("Aurora live wallpaper", "Slow glowing colour that drifts and leans as you tilt the phone. Tap to preview and set.") {
            val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).putExtra(
                WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                ComponentName(context, AuroraWallpaperService::class.java),
            )
            if (!context.tryStart(intent)) context.startSafely(Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER))
        }
    }
    item {
        NToggle(
            "Live weather on Home",
            if (s.smoothMode) "Paused while Smooth mode is on" else "Rain, snow, sun rays, stars or fog drifting behind your icons, matching the weather outside",
            s.liveWeather,
        ) { v -> vm.updateSettings { it.copy(liveWeather = v) } }
    }
    item { NToggle("Live icons", "The clock icon shows the real time and the calendar icon shows today's date", s.liveIcons) { v -> vm.updateSettings { it.copy(liveIcons = v) } } }
    item { NNote("Horizon widgets: long-press Home → Widgets → Horizon for the glass Glance widget (time, weather, next event) and the Photo frame.") }

    // ---------- Feel ----------
    item { NHeader("Feel and sound") }
    item { NToggle("Haptics", "Soft ticks as pages turn, the drawer opens and icons drop", s.haptics) { v -> vm.updateSettings { it.copy(haptics = v) } } }
    item {
        NChips(
            "Sounds",
            listOf("off" to "Off", "soft" to "Soft wood", "crisp" to "Crisp glass"),
            s.sounds,
        ) { id ->
            vm.updateSettings { it.copy(sounds = id) }
            Feedback.soundTheme = id
            Feedback.play(Feel.Success)
        }
    }

    // ---------- Smart ----------
    item { NHeader("Smart extras") }
    item { NToggle("Morning briefing", "Weather, your first event, last night's scores and headlines at the top of Today until noon, with Read it to me", s.briefing) { v -> vm.updateSettings { it.copy(briefing = v) } } }
    item {
        NToggle(
            "Clipboard history",
            "Keeps your last 25 copies (passwords are skipped). Android only lets Horizon save a copy when you come back to the home screen.",
            s.clipboardHistory,
        ) { v -> vm.updateSettings { it.copy(clipboardHistory = v) } }
    }
    if (s.clipboardHistory) item {
        NAction("Open clipboard", "Or search \"clipboard\", or set it as a gesture") { vm.openSettings(false); vm.showOverlay(LauncherViewModel.Overlay.Clipboard) }
    }
    item { NNote("Search can also do things: try \"timer 10 min\", \"alarm 6:30 am\", \"call mom\", \"text Alex on my way\", \"navigate to the airport\", \"play lofi\", \"wifi\" or \"flashlight\".") }

    // ---------- Routines ----------
    item { NHeader("Routines") }
    item {
        NToggle(
            "Bedtime",
            "Between ${Routines.clock(s.bedtimeStart)} and ${Routines.clock(s.bedtimeEnd)}: your night theme, Focus on, and no news",
            s.bedtimeOn,
        ) { v -> vm.updateSettings { it.copy(bedtimeOn = v) } }
    }
    if (s.bedtimeOn) {
        item { NTimeSlider("Starts", s.bedtimeStart, 18 * 60, 26 * 60) { m -> vm.updateSettings { it.copy(bedtimeStart = m % (24 * 60)) } } }
        item { NTimeSlider("Ends", s.bedtimeEnd, 4 * 60, 11 * 60) { m -> vm.updateSettings { it.copy(bedtimeEnd = m) } } }
    }
    item {
        val context = LocalContext.current
        var devices by remember { mutableStateOf<List<String>?>(null) }
        val btPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
            if (ok) devices = Routines.pairedDevices(context)
        }
        Column {
            NAction(
                "Car mode",
                if (s.carDevice.isBlank()) "Big buttons for driving. Pick your car's Bluetooth to open it on its own when you connect."
                else "Opens when \"${s.carDevice}\" connects, closes when it disconnects. Tap to change.",
            ) {
                if (android.os.Build.VERSION.SDK_INT >= 31 &&
                    androidx.core.content.ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != android.content.pm.PackageManager.PERMISSION_GRANTED
                ) btPerm.launch(Manifest.permission.BLUETOOTH_CONNECT)
                else devices = Routines.pairedDevices(context)
            }
            devices?.let { list ->
                if (list.isEmpty()) NNote("No paired Bluetooth devices found.")
                (listOf("") + list).forEach { name ->
                    Text(
                        if (name.isEmpty()) "None (open car mode myself)" else name,
                        color = if (name == s.carDevice) MaterialTheme.colorScheme.primary else LocalInk.current,
                        fontSize = 15.sp,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .clickable { vm.updateSettings { it.copy(carDevice = name) }; devices = null }
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                    )
                }
            }
            NAction("Open car mode now", "Or search \"car\", or set it as a gesture") { vm.openSettings(false); vm.showOverlay(LauncherViewModel.Overlay.Car) }
        }
    }

    // ---------- Privacy ----------
    item { NHeader("Guest mode and private space") }
    item {
        NAction("Guest apps", if (s.guestApps.isEmpty()) "Pick the apps a guest can use" else "${s.guestApps.size} apps picked") {
            vm.openSettings(false); vm.showOverlay(LauncherViewModel.Overlay.GuestApps)
        }
    }
    item {
        NAction("Start guest mode", "Only your guest apps show. Leaving takes your fingerprint or screen lock.") {
            vm.openSettings(false); vm.setGuest(true)
        }
    }
    item { NNote("Private space: apps you hide can be locked behind your fingerprint. Open the drawer and tap the lock at the top, or use Hidden apps above.") }

    // ---------- Controller ----------
    item { NHeader("Controller") }
    item {
        NToggle(
            "Controller mode",
            "Move around Home and the drawer with a gamepad or keyboard. D-pad moves, A opens, Y opens the menu.",
            s.controllerMode,
        ) { v -> vm.updateSettings { it.copy(controllerMode = v) } }
    }

    // ---------- Sync ----------
    item { NHeader("Sync your phones and tablet") }
    item {
        val context = LocalContext.current
        fun keep(uri: android.net.Uri) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
            vm.updateSettings { it.copy(syncUri = uri.toString()) }
        }
        val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { it?.let(::keep) }
        val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(::keep) }
        Column {
            NNote("Keep one small sync file in Google Drive. Every Horizon that uses it shares notes, followed topics, teams, stocks, saved stories and your emoji battery style.")
            if (s.syncUri.isBlank()) {
                NAction("Create a sync file", "On your first device: save it in Google Drive") { create.launch("horizon-sync.json") }
                NAction("Use an existing sync file", "On your other devices: pick the same file") { open.launch(arrayOf("application/json", "text/plain", "*/*")) }
            } else {
                val at = vm.lastSyncTime()
                NAction(
                    "Sync now",
                    if (at > 0) "Last synced " + DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(at)) else "Syncs every time Horizon opens",
                ) { vm.syncNow(force = true); vm.toast("Syncing…") }
                NAction("Stop syncing", "The file stays where it is") { vm.updateSettings { it.copy(syncUri = "") } }
            }
        }
    }
}

// ---------- Building blocks ----------

@Composable
private fun NHeader(title: String) {
    Text(
        title, color = MaterialTheme.colorScheme.primary, fontSize = 14.sp, fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(start = 8.dp, top = 22.dp, bottom = 6.dp),
    )
}

@Composable
private fun NNote(text: String) {
    Text(text, color = LocalInk.current.copy(alpha = 0.55f), fontSize = 13.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp))
}

@Composable
private fun NToggle(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { Feedback.play(Feel.Toggle); onChange(!checked) }
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = LocalInk.current, fontSize = 16.sp)
            if (subtitle != null) Text(subtitle, color = LocalInk.current.copy(alpha = 0.6f), fontSize = 13.sp)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = { Feedback.play(Feel.Toggle); onChange(it) })
    }
}

@Composable
private fun NAction(title: String, subtitle: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 10.dp)) {
        Text(title, color = LocalInk.current, fontSize = 16.sp)
        Text(subtitle, color = LocalInk.current.copy(alpha = 0.6f), fontSize = 13.sp)
    }
}

@Composable
private fun NChips(title: String, options: List<Pair<String, String>>, selected: String, onPick: (String) -> Unit) {
    Column(Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
        Text(title, color = LocalInk.current, fontSize = 16.sp)
        Spacer(Modifier.size(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { (id, label) ->
                val on = id == selected
                Text(
                    label,
                    color = if (on) MaterialTheme.colorScheme.primary else LocalInk.current,
                    fontSize = 13.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.clip(CircleShape)
                        .background(if (on) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else LocalInk.current.copy(alpha = 0.06f))
                        .clickable { onPick(id) }.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun NTimeSlider(label: String, minutes: Int, from: Int, to: Int, onChange: (Int) -> Unit) {
    // Values past midnight (for a late start) are shown as the next day's time.
    val shown = if (minutes < from) minutes + 24 * 60 else minutes
    var v by remember(minutes) { mutableStateOf(shown.coerceIn(from, to).toFloat()) }
    Column(Modifier.padding(horizontal = 8.dp)) {
        Text("$label  ${Routines.clock(v.toInt() % (24 * 60))}", color = LocalInk.current, fontSize = 15.sp)
        Slider(
            value = v,
            onValueChange = { v = (it / 15).toInt() * 15f },
            onValueChangeFinished = { onChange(v.toInt()) },
            valueRange = from.toFloat()..to.toFloat(),
        )
    }
}
