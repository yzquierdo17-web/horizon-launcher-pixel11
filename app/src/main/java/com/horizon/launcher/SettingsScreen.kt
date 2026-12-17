package com.horizon.launcher

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SettingsScreen(
    vm: LauncherViewModel,
    apps: List<AppEntry>,
    onBackup: () -> Unit,
    onRestore: () -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val s by vm.settings.collectAsState()
    val work by vm.workProfile.collectAsState()
    val update by vm.update.collectAsState()
    val hiddenUnlocked by vm.hiddenUnlocked.collectAsState()
    val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        vm.refreshWeather(force = true)
    }
    val accent = MaterialTheme.colorScheme.primary
    val is24h = android.text.format.DateFormat.is24HourFormat(context)
    var calendarGranted by remember { mutableStateOf(vm.calendar.hasPermission()) }
    val calendarPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        calendarGranted = granted
        vm.updateSettings { it.copy(showMeetings = granted, meetingPromptDone = true) }
        vm.refreshMeetings()
    }

    Column(
        Modifier
            .fillMaxSize()
            .swallowTouches()
            .background(LocalThemeSurface.current.copy(alpha = 0.98f))
            .statusBarsPadding(),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Horizon settings", color = LocalInk.current, fontSize = 24.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Close", tint = LocalInk.current)
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.readableWidth().navigationBarsPadding(),
        ) {
            item { Section("Updates") }
            item {
                val st = update
                val current = vm.updater.currentBuild()
                val subtitle = when (st) {
                    UpdateState.Idle -> "You're on build $current. Horizon checks for new builds by itself"
                    UpdateState.Checking -> "Checking…"
                    UpdateState.UpToDate -> "You're on the newest build ($current)"
                    is UpdateState.Available -> "Build ${st.info.build} is ready (you have $current). Tap to install"
                    is UpdateState.Downloading -> "Downloading build ${st.info.build}… ${(st.progress * 100).toInt()}%"
                    UpdateState.Installing -> "Finishing the install…"
                    is UpdateState.Failed -> st.message
                }
                ActionRow(
                    if (st is UpdateState.Available) "Install update" else "Check for updates",
                    subtitle,
                ) {
                    when (st) {
                        is UpdateState.Available, is UpdateState.Failed -> vm.installUpdate()
                        else -> vm.checkForUpdates(manual = true)
                    }
                }
            }
            (update as? UpdateState.Available)?.info?.notes?.takeIf { it.isNotBlank() }?.let { notes ->
                item {
                    Text(
                        "What's new\n$notes",
                        color = LocalInk.current.copy(alpha = 0.7f),
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp),
                    )
                }
            }

            item { Section("Look") }
            item {
                ChoiceRow(
                    title = "Theme",
                    options = HorizonLook.entries.map { it.label to it.id },
                    selected = s.theme,
                    accent = accent,
                ) { v -> vm.updateSettings { it.copy(theme = v) } }
            }
            item {
                ToggleRow(
                    "Smooth mode",
                    "Lighter effects for faster scrolling on " + DeviceProfile.name() +
                        if (DeviceProfile.isModest(context)) " (on by default for this phone)" else "",
                    s.smoothMode,
                ) { v ->
                    vm.updateSettings {
                        if (v) it.copy(smoothMode = true, wallpaperBlur = false, parallax = false) else it.copy(smoothMode = false)
                    }
                }
            }
            item {
                ToggleRow(
                    "Wallpaper glides with pages",
                    "Moves your wallpaper as you swipe Home pages. Shows with wide or live wallpapers",
                    s.parallax,
                ) { v -> vm.updateSettings { it.copy(parallax = v) } }
            }
            item {
                ChoiceRow(
                    title = "Label size",
                    options = listOf("Small" to "small", "Medium" to "medium", "Large" to "large"),
                    selected = s.labelSize,
                    accent = accent,
                ) { v -> vm.updateSettings { it.copy(labelSize = v) } }
            }
            item {
                ChoiceRow(
                    title = "Font",
                    options = listOf("Inter" to "inter", "Phone default" to "system"),
                    selected = s.appFont,
                    accent = accent,
                ) { v -> vm.updateSettings { it.copy(appFont = v) } }
            }
            item {
                val shape = IconShape.of(s.iconShape).label
                ActionRow("Icon style", if (s.iconPack.isEmpty()) "$shape · no icon pack" else "$shape · icon pack on") {
                    vm.showOverlay(LauncherViewModel.Overlay.IconStyle)
                }
            }
            item {
                ToggleRow("Themed icons", "Tint icons to match your wallpaper", s.themedIcons) { v ->
                    vm.updateSettings { it.copy(themedIcons = v) }
                }
            }
            item {
                ChoiceRow(
                    title = "Icon size",
                    options = listOf("Small" to 0.85f, "Medium" to 1f, "Large" to 1.15f),
                    selected = s.iconScale,
                    accent = accent,
                ) { v -> vm.updateSettings { it.copy(iconScale = v) } }
            }
            item {
                ToggleRow("App names on home screen", null, s.homeLabels) { v ->
                    vm.updateSettings { it.copy(homeLabels = v) }
                }
            }
            item {
                ActionRow("Clock face", ClockFace.of(s.clockFace).label) {
                    vm.showOverlay(LauncherViewModel.Overlay.ClockFaces)
                }
            }
            item {
                ToggleRow(
                    "Notification dots",
                    if (IslandHub.hasAccess(context)) "Dot on apps with unread notifications"
                    else "Needs notification access. Tap to allow",
                    s.notificationDots && IslandHub.hasAccess(context),
                ) { v ->
                    if (v && !IslandHub.hasAccess(context)) {
                        context.startSafely(Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    }
                    vm.updateSettings { it.copy(notificationDots = v) }
                }
            }
            if (s.notificationDots) item {
                ToggleRow("Show numbers", "Show how many notifications instead of a dot", s.dotCounts) { v ->
                    vm.updateSettings { it.copy(dotCounts = v) }
                }
            }
            item {
                ActionRow("Dial on lock screen", "Set the Horizon Dial live wallpaper. Choose Lock screen when Android asks") {
                    // Straight to the Horizon Dial preview; if this phone doesn't support that, the live wallpaper list.
                    runCatching {
                        context.startActivity(DialWallpaperService.previewIntent(context).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }.onFailure {
                        context.startSafely(Intent(android.app.WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER))
                    }
                }
            }
            item {
                var lockDial by remember { mutableStateOf(LockDialPrefs.enabled(context)) }
                val overlayOn by IslandHub.overlay.collectAsState()
                ToggleRow(
                    "Only the dial on the lock screen",
                    if (lockDial && !overlayOn) "Needs Show over all apps (Dynamic Island, step 1) to be on"
                    else "Covers your phone's own clock with Horizon's dial. Swipe up to unlock; pull down for notifications",
                    lockDial,
                ) { v ->
                    lockDial = v
                    LockDialPrefs.set(context, v)
                }
            }
            item {
                ToggleRow("Search bar", "Show the search bar under the dock", s.showSearch) { v ->
                    vm.updateSettings { it.copy(showSearch = v) }
                }
            }
            item {
                ToggleRow("Wallpaper blur", "Blur the wallpaper behind the app drawer and folders", s.wallpaperBlur) { v ->
                    vm.updateSettings { it.copy(wallpaperBlur = v) }
                }
            }

            item { Section("Dynamic Island") }
            item {
                val placement by IslandPrefs.placement.collectAsState()
                val overlayOn by IslandHub.overlay.collectAsState()
                var access by remember { mutableStateOf(IslandHub.hasAccess(context)) }
                var overlayEnabled by remember { mutableStateOf(IslandOverlayService.isEnabled(context)) }
                LaunchedEffect(Unit) { IslandPrefs.load(context) }
                androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                    access = IslandHub.hasAccess(context)
                    overlayEnabled = IslandOverlayService.isEnabled(context)
                }
                val running = overlayOn || overlayEnabled
                Column {
                    ToggleRow(
                        "Dynamic Island",
                        "Calls, timers, music, charging and new notifications around the camera, over every app. Tap to expand, pull down to open, hold to open the app",
                        placement.enabled,
                    ) { v -> IslandPrefs.update(context) { it.copy(enabled = v) } }
                    if (placement.enabled) {
                        ActionRow(
                            "1. Show over all apps",
                            when {
                                overlayOn -> "On · running"
                                overlayEnabled -> "Switched on, but Android isn't running it. Tap, turn it off and on again"
                                else -> "Off · tap, then turn on Horizon Dynamic Island. If it's greyed out: Settings → Apps → Horizon → ⋮ → Allow restricted settings"
                            },
                        ) {
                            val me = android.content.ComponentName(context, IslandOverlayService::class.java)
                            runCatching {
                                context.startActivity(
                                    Intent("android.settings.ACCESSIBILITY_DETAILS_SETTINGS")
                                        .putExtra(Intent.EXTRA_COMPONENT_NAME, me.flattenToString())
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            }.onFailure { context.startSafely(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                        }
                        val listening by IslandHub.connected.collectAsState()
                        ActionRow(
                            "2. Notification access",
                            when {
                                access && listening -> "On · running"
                                access -> "Allowed, but Android isn't running it. Tap, turn it off and on again"
                                else -> "Off · only charging shows. Tap to allow"
                            },
                        ) {
                            val component = android.content.ComponentName(context, IslandListener::class.java)
                            val detail = if (android.os.Build.VERSION.SDK_INT >= 30) {
                                Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                                    .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component.flattenToString())
                            } else {
                                null
                            }
                            runCatching { context.startActivity(detail!!.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                                .onFailure { context.startSafely(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                        }
                        val media by IslandHub.media.collectAsState()
                        ActionRow(
                            "Test the island",
                            if (media != null) "Now playing: ${media?.title} · tap to show a test notification"
                            else "Tap to show a test notification on the island",
                        ) {
                            if (overlayOn) {
                                IslandHub._peek.value = IslandHub.Peek(
                                    key = "horizon-test",
                                    appName = "Horizon",
                                    title = "The Dynamic Island is working",
                                    text = "New notifications drop down like this",
                                    icon = null,
                                    open = null,
                                    postedAt = System.currentTimeMillis(),
                                )
                            } else {
                                android.widget.Toast.makeText(context, "Step 1 isn't running yet", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        }
                        var canHide by remember { mutableStateOf(HeadsUp.canControl(context)) }
                        androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                            canHide = HeadsUp.canControl(context)
                            HeadsUp.sync(context)
                        }
                        ToggleRow(
                            "Notifications only in the island",
                            when {
                                !canHide -> "Needs a one-time permission from a computer. Tap Copy command below"
                                placement.onlyIsland -> "Android's pop-up banner is off, so each notification shows once, in the pill. It comes back if the island stops"
                                else -> "Off · notifications show in the pill and as Android's banner"
                            },
                            placement.onlyIsland && canHide,
                        ) { v ->
                            if (canHide) IslandPrefs.update(context) { it.copy(onlyIsland = v) }
                        }
                        if (!canHide) {
                            ActionRow("Copy command", "Run it once with your phone plugged into a computer (USB debugging on): " + AutoHelper.ADB) {
                                val cm = context.getSystemService(android.content.ClipboardManager::class.java)
                                cm.setPrimaryClip(android.content.ClipData.newPlainText("adb", AutoHelper.ADB))
                                android.widget.Toast.makeText(context, "Copied", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        }
                        ToggleRow(
                            "Resting pill",
                            "Keep a small black pill around the camera when nothing's happening, like iPhone",
                            placement.showIdle,
                        ) { v -> IslandPrefs.update(context) { it.copy(showIdle = v) } }
                        var lastError by remember { mutableStateOf(IslandDiagnostics.lastError(context)) }
                        androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                            lastError = IslandDiagnostics.lastError(context)
                        }
                        lastError?.let { err ->
                            ActionRow("Island problem found", "Tap to copy the details and send them to Claude · " + err.lineSequence().take(2).joinToString(" ")) {
                                val cm = context.getSystemService(android.content.ClipboardManager::class.java)
                                cm.setPrimaryClip(android.content.ClipData.newPlainText("Horizon island error", err))
                                // Copied once is enough; clear it so an old report isn't sent twice.
                                IslandDiagnostics.clear(context)
                                lastError = null
                                android.widget.Toast.makeText(context, "Copied and cleared", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        }
                        ActionRow(
                            "Move and resize",
                            (if (placement.onCamera) "On the camera" else "Custom spot") + " · ${(placement.scale * 100).toInt()}% size",
                        ) {
                            if (overlayOn) {
                                IslandPrefs.setEditing(true)
                            } else {
                                android.widget.Toast.makeText(context, "Turn on Show over all apps first", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
            }

            item { Section("Minimal mode") }
            item {
                ToggleRow(
                    "Minimal mode",
                    "Your favourite apps as a clean text list on Home, and a text-only app list",
                    s.minimalMode,
                ) { v -> vm.updateSettings { it.copy(minimalMode = v) } }
            }
            if (s.minimalMode) item {
                ActionRow("Favourites", "${s.minimalFavorites.ifEmpty { vm.defaultFavorites() }.size} apps on Home") {
                    vm.showOverlay(LauncherViewModel.Overlay.Favorites)
                }
            }

            item { Section("Focus") }
            item {
                ToggleRow("Focus now", "Grey out distracting apps and hide their dots", s.focusOn) { v ->
                    vm.setFocus(v)
                    if (v && s.focusApps.isEmpty()) vm.showOverlay(LauncherViewModel.Overlay.FocusApps)
                }
            }
            item {
                ToggleRow("Focus during work hours", "Turns on by itself when your work hours start", s.focusDuringWork) { v ->
                    vm.updateSettings { it.copy(focusDuringWork = v) }
                }
            }
            item {
                ActionRow("Distracting apps", if (s.focusApps.isEmpty()) "None chosen yet" else "${s.focusApps.size} apps") {
                    vm.showOverlay(LauncherViewModel.Overlay.FocusApps)
                }
            }

            item { Section("Weather") }
            item {
                ToggleRow(
                    "Weather next to the date",
                    if (s.weatherCity.isNotBlank()) "For ${s.weatherCity}"
                    else if (vm.weatherRepo.hasLocationPermission()) "For your approximate location"
                    else "Needs your approximate location, or type a city below",
                    s.showWeather,
                ) { v ->
                    vm.updateSettings { it.copy(showWeather = v) }
                    if (v && s.weatherCity.isBlank() && !vm.weatherRepo.hasLocationPermission()) {
                        locationPermission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                    }
                }
            }
            if (s.showWeather) {
                item {
                    var city by remember(s.weatherCity) { mutableStateOf(s.weatherCity) }
                    androidx.compose.material3.OutlinedTextField(
                        value = city,
                        onValueChange = { city = it },
                        singleLine = true,
                        label = { Text("City (leave empty to use your location)") },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = {
                            vm.updateSettings { it.copy(weatherCity = city.trim()) }
                        }),
                        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                            focusedTextColor = LocalInk.current,
                            unfocusedTextColor = LocalInk.current,
                        ),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                item {
                    ChoiceRow(
                        title = "Units",
                        options = listOf("Auto" to "auto", "°F" to "f", "°C" to "c"),
                        selected = s.weatherUnit,
                        accent = accent,
                    ) { v -> vm.updateSettings { it.copy(weatherUnit = v) } }
                }
            }

            item { Section("Flight radar") }
            item {
                ToggleRow("Flights overhead on the Today page", "Live planes near you, with a mini radar", s.showFlights) { v ->
                    vm.updateSettings { it.copy(showFlights = v) }
                }
            }
            item {
                ActionRow("Open flight radar", "Live map of the planes around you, updated every 5 seconds") {
                    vm.openSettings(false)
                    vm.showOverlay(LauncherViewModel.Overlay.Radar)
                }
            }

            item { Section("News") }
            item {
                ToggleRow("Discover on the Today page", "Picture stories from Google News and top publishers, plus feeds you add", s.showNews) { v ->
                    vm.updateSettings { it.copy(showNews = v) }
                }
            }
            if (s.showNews) {
                item {
                    ToggleRow("Pictures", "Show a picture with each story", s.newsImages) { v ->
                        vm.updateSettings { it.copy(newsImages = v) }
                    }
                }
                NewsTopic.entries.forEach { t ->
                    item(key = "topic-${t.id}") {
                        ToggleRow(t.label, null, t.id in s.newsTopics) { on ->
                            vm.updateSettings { it.copy(newsTopics = if (on) it.newsTopics + t.id else it.newsTopics - t.id) }
                        }
                    }
                }
                s.newsFeeds.forEach { url ->
                    item(key = "feed-$url") {
                        ActionRow(NewsRepository.siteOf(url) ?: url, "Your feed · tap to remove") {
                            vm.updateSettings { it.copy(newsFeeds = it.newsFeeds - url) }
                        }
                    }
                }
                item {
                    var feed by remember { mutableStateOf("") }
                    androidx.compose.material3.OutlinedTextField(
                        value = feed,
                        onValueChange = { feed = it },
                        singleLine = true,
                        label = { Text("Add a site's RSS feed address") },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            imeAction = androidx.compose.ui.text.input.ImeAction.Done,
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Uri,
                        ),
                        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = {
                            var u = feed.trim()
                            if (u.isNotEmpty()) {
                                if (!u.startsWith("http")) u = "https://$u"
                                vm.updateSettings { if (u in it.newsFeeds) it else it.copy(newsFeeds = it.newsFeeds + u) }
                                feed = ""
                            }
                        }),
                        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                            focusedTextColor = LocalInk.current,
                            unfocusedTextColor = LocalInk.current,
                        ),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                if (s.newsLikedSources.isNotEmpty() || s.newsDismissed.isNotEmpty()) item {
                    ActionRow(
                        "Reset what Discover learned",
                        "${s.newsLikedSources.size} favourite sources, ${s.newsDismissed.size} stories you weren't interested in",
                    ) { vm.updateSettings { it.copy(newsLikedSources = emptySet(), newsDismissed = emptyList(), newsHearts = emptyList()) } }
                }
                if (s.newsHidden.isNotEmpty()) item {
                    ActionRow(
                        "Show hidden sources again",
                        "Hidden: " + s.newsHidden.sorted().joinToString(", "),
                    ) { vm.updateSettings { it.copy(newsHidden = emptySet()) } }
                }
            }

            item { Section("Work") }
            item {
                ToggleRow(
                    "Work hours",
                    "During these hours the drawer opens on Work and the clock shows when your day ends",
                    s.workHours,
                ) { v -> vm.updateSettings { it.copy(workHours = v) } }
            }
            if (s.workHours) {
                item {
                    ActionRow("Starts", formatMinute(s.workStart, is24h)) {
                        TimePickerDialog(context, { _, h, m -> vm.updateSettings { it.copy(workStart = h * 60 + m) } },
                            s.workStart / 60, s.workStart % 60, is24h).show()
                    }
                }
                item {
                    ActionRow("Ends", formatMinute(s.workEnd, is24h)) {
                        TimePickerDialog(context, { _, h, m -> vm.updateSettings { it.copy(workEnd = h * 60 + m) } },
                            s.workEnd / 60, s.workEnd % 60, is24h).show()
                    }
                }
                item {
                    val names = listOf("M", "T", "W", "T", "F", "S", "S")
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        (1..7).forEach { day ->
                            val on = day in s.workDays
                            Box(
                                Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .clip(CircleShape)
                                    .background(if (on) accent else LocalInk.current.copy(alpha = 0.08f))
                                    .clickable {
                                        vm.updateSettings { st -> st.copy(workDays = if (on) st.workDays - day else st.workDays + day) }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(names[day - 1], color = if (on) MaterialTheme.colorScheme.onPrimary else LocalInk.current, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
                if (work != null) item {
                    ToggleRow(
                        "Pause work apps after hours",
                        "Turns work apps off when work hours end and back on when they start",
                        s.pauseWorkAfterHours,
                    ) { v -> vm.updateSettings { it.copy(pauseWorkAfterHours = v) } }
                }
            }
            work?.let { w ->
                item {
                    ToggleRow(
                        "Work apps",
                        if (w.paused) "Paused. You won't get work notifications" else "On",
                        !w.paused,
                    ) { v -> vm.setWorkPaused(!v) }
                }
            }
            item {
                ToggleRow(
                    "Next meeting on home screen",
                    if (calendarGranted) "Shows your current or next meeting under the clock, with a Join button"
                    else "Needs access to your calendar",
                    s.showMeetings && calendarGranted,
                ) { v ->
                    if (v && !calendarGranted) calendarPermission.launch(Manifest.permission.READ_CALENDAR)
                    else vm.updateSettings { it.copy(showMeetings = v, meetingPromptDone = true) }
                }
            }
            item {
                ToggleRow("Suggested apps", "Your most-opened apps at the top of the drawer. Counts stay on this phone", s.suggestions) { v ->
                    vm.updateSettings { it.copy(suggestions = v) }
                    if (!v) vm.clearSuggestions()
                }
            }

            newSettings(vm, s)
            moreSettings(vm, s, apps)

            item { Section("Backup") }
            item {
                ActionRow(
                    "Back up now",
                    "Saves your pages, folders, dock, custom icons and settings. Pick Google Drive in the next screen to keep it in the cloud.",
                    onBackup,
                )
            }
            item { ActionRow("Restore from a backup", "From a file on this phone or Google Drive", onRestore) }
            item {
                Text(
                    "Horizon is also part of your phone's automatic Google backup, so a new phone signed in to your account gets your setup back. Widgets need adding again after a restore.",
                    color = LocalInk.current.copy(alpha = 0.55f),
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                )
            }
            item { Section("Reset") }
            item {
                var open by remember { mutableStateOf(false) }
                ActionRow("Reset Horizon", "Start fresh: settings, home layout or suggestions, you choose") { open = true }
                if (open) ResetDialog(onBackup = onBackup, onDismiss = { open = false }) { st, lay, learned ->
                    open = false
                    vm.resetHorizon(st, lay, learned)
                }
            }
            item {
                ActionRow("Default home app", "Make Horizon your home screen") {
                    context.startSafely(Intent(Settings.ACTION_HOME_SETTINGS))
                }
            }

            item { Section("Hidden apps") }
            item {
                Text(
                    "Hidden apps don't show in the app drawer or search.",
                    color = LocalInk.current.copy(alpha = 0.6f),
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
            item {
                ToggleRow("Lock hidden apps", "Ask for your fingerprint or screen lock to see them", s.lockHidden) { v ->
                    if (v) vm.updateSettings { it.copy(lockHidden = true) }
                    else unlockWithBiometrics(context, "Turn off the lock") { vm.updateSettings { it.copy(lockHidden = false) } }
                }
            }
            if (s.lockHidden && !hiddenUnlocked) item {
                ActionRow("Unlock to manage", "${s.hidden.size} hidden") {
                    unlockWithBiometrics(context, "Hidden apps") { vm.setHiddenUnlocked(true) }
                }
            }
            if (!s.lockHidden || hiddenUnlocked) items(apps, key = { "hide-" + it.key }) { app ->
                val hidden = app.key in s.hidden
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            vm.updateSettings { st ->
                                st.copy(hidden = if (hidden) st.hidden - app.key else st.hidden + app.key)
                            }
                        }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppImage(app, 36.dp)
                    Spacer(Modifier.width(14.dp))
                    Text(app.label, color = LocalInk.current, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    Checkbox(checked = hidden, onCheckedChange = null)
                }
            }

            item {
                Text(
                    "Horizon ${BuildConfigVersion.NAME} · " + (if (BuildConfig.TABLET) "Tablet edition" else "Phone edition") +
                        " · build ${vm.updater.currentBuild()} · ${DeviceLayout.cols}×${DeviceLayout.rows} grid",
                    color = LocalInk.current.copy(alpha = 0.4f),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 24.dp, start = 8.dp),
                )
            }
        }
    }
}

object BuildConfigVersion {
    const val NAME = "0.31"
}

@Composable
private fun Section(title: String) {
    Text(
        title,
        color = MaterialTheme.colorScheme.primary,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(start = 8.dp, top = 22.dp, bottom = 6.dp),
    )
}

@Composable
private fun ToggleRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable { onChange(!checked) }
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = LocalInk.current, fontSize = 16.sp)
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, color = LocalInk.current.copy(alpha = 0.6f), fontSize = 13.sp)
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun ActionRow(title: String, subtitle: String, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
    ) {
        Text(title, color = LocalInk.current, fontSize = 16.sp)
        Spacer(Modifier.height(2.dp))
        Text(subtitle, color = LocalInk.current.copy(alpha = 0.6f), fontSize = 13.sp)
    }
}

@Composable
private fun <T> ChoiceRow(
    title: String,
    options: List<Pair<String, T>>,
    selected: T,
    accent: Color,
    onSelect: (T) -> Unit,
) {
    Column(Modifier.padding(horizontal = 8.dp, vertical = 10.dp)) {
        Text(title, color = LocalInk.current, fontSize = 16.sp)
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .clip(CircleShape)
                .background(LocalInk.current.copy(alpha = 0.08f))
                .padding(4.dp),
        ) {
            options.forEach { (label, value) ->
                val on = value == selected
                Text(
                    label,
                    color = if (on) Color.Black else LocalInk.current,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(if (on) accent else Color.Transparent)
                        .clickable { onSelect(value) }
                        .padding(vertical = 9.dp),
                )
            }
        }
    }
}


/** Pick what to reset, with a nudge to back up first. Nothing happens until you confirm. */
@Composable
private fun ResetDialog(onBackup: () -> Unit, onDismiss: () -> Unit, onReset: (Boolean, Boolean, Boolean) -> Unit) {
    var st by remember { mutableStateOf(true) }
    var lay by remember { mutableStateOf(false) }
    var learned by remember { mutableStateOf(false) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Reset Horizon") },
        text = {
            Column {
                ResetCheck("Settings", "Themes, clock, gestures, emoji battery, news topics, teams, stocks… back to how they came. Hidden apps show again.", st) { st = it }
                ResetCheck("Home layout", "Clears your pages, folders and widgets, and puts the starting dock back.", lay) { lay = it }
                ResetCheck("Suggestions", "Forgets which apps you open when, and what Discover learned.", learned) { learned = it }
                Spacer(Modifier.height(6.dp))
                androidx.compose.material3.TextButton(onClick = onBackup) { Text("Back up first") }
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(
                enabled = st || lay || learned,
                onClick = { onReset(st, lay, learned) },
            ) { Text("Reset", color = if (st || lay || learned) Color(0xFFFF5A5F) else Color.Unspecified) }
        },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun ResetCheck(title: String, sub: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 6.dp),
        verticalAlignment = Alignment.Top,
    ) {
        androidx.compose.material3.Checkbox(checked = checked, onCheckedChange = onChange)
        Column(Modifier.padding(top = 12.dp)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(sub, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
