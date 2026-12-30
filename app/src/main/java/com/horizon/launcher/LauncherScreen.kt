package com.horizon.launcher

import androidx.compose.runtime.mutableFloatStateOf

import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.border
import androidx.compose.ui.draw.shadow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.runtime.produceState
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Settings
import android.annotation.SuppressLint
import android.app.ActivityOptions
import android.app.AlarmManager
import android.appwidget.AppWidgetProviderInfo
import android.content.IntentFilter
import android.os.BatteryManager
import android.view.HapticFeedbackConstants
import android.view.View
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.Settings
import android.text.format.DateFormat
import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.layout.onSizeChanged
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.outlined.DoNotDisturbOn
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Shop
import androidx.compose.material.icons.outlined.TravelExplore
import androidx.compose.material3.Checkbox
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.Work
import androidx.compose.material.icons.outlined.WorkOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import java.time.Instant
import java.time.ZoneId
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.lifecycle.compose.currentStateAsState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private val ClockShadow = Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 2f), 10f)

@Composable
fun LauncherScreen(
    vm: LauncherViewModel,
    onAddWidget: (AppWidgetProviderInfo) -> Unit,
    onBlur: (Float) -> Unit,
    onBackup: () -> Unit,
    onRestore: () -> Unit,
) {
    val settings by vm.settings.collectAsState()
    val shortcuts = remember(vm) { { app: AppEntry -> vm.shortcutsFor(app) } }
    val focusActive by vm.focusActive.collectAsState()
    val focusKeys = if (focusActive) settings.focusApps else emptySet()
    val font = if (settings.appFont == "system") null else InterFamily
    // Automatic theme: the day look after sunrise, the night look after sunset.
    val daytime by vm.daytime.collectAsState()
    val bedtime by vm.bedtime.collectAsState()
    val themeId = when {
        bedtime -> settings.nightTheme
        settings.autoTheme -> if (daytime) settings.dayTheme else settings.nightTheme
        else -> settings.theme
    }
    val look = HorizonLook.of(themeId)
    val baseColors = MaterialTheme.colorScheme
    val themeContext = LocalContext.current
    val colors = remember(look, baseColors) { colorSchemeFor(look, themeContext, baseColors) }
    CompositionLocalProvider(
        LocalSettings provides settings.copy(theme = themeId),
        LocalAppShortcuts provides shortcuts,
        LocalFocusKeys provides focusKeys,
        LocalAppFont provides font,
        LocalThemeSurface provides look.surface,
        LocalSurfaceInk provides look.ink,
    ) {
        MaterialTheme(colorScheme = colors, typography = typographyFor(font)) {
            LauncherContent(vm, settings, onAddWidget, onBlur, onBackup, onRestore)
        }
    }
}

@Composable
private fun LauncherContent(
    vm: LauncherViewModel,
    settings: LauncherSettings,
    onAddWidget: (AppWidgetProviderInfo) -> Unit,
    onBlur: (Float) -> Unit,
    onBackup: () -> Unit,
    onRestore: () -> Unit,
) {
    val apps by vm.apps.collectAsState()
    val index by vm.appIndex.collectAsState()
    val items by vm.items.collectAsState()
    val dockKeys by vm.dock.collectAsState()
    val drawerOpen by vm.drawerOpen.collectAsState()
    val searchFocus by vm.searchFocus.collectAsState()
    val openFolderId by vm.openFolder.collectAsState()
    val pickerOpen by vm.widgetPicker.collectAsState()
    val homeSignal by vm.homeSignal.collectAsState()
    val settingsOpen by vm.settingsOpen.collectAsState()
    val overlay by vm.overlay.collectAsState()

    val drag = remember { DragController() }
    val lockNow by rememberUpdatedState(settings.homeLocked)
    drag.isLocked = { lockNow }
    drag.onLocked = { vm.toast("Home screen is locked · Settings → Look to unlock") }
    val view = LocalView.current

    // Light panels (Paper theme) need dark status-bar icons; everything else keeps white ones.
    val lightPanel = HorizonLook.of(LocalSettings.current.theme).isLight &&
        (drawerOpen || settingsOpen || openFolderId != null || pickerOpen ||
            (overlay != null && overlay != LauncherViewModel.Overlay.Wheel))
    SideEffect {
        (view.context as? android.app.Activity)?.window?.let { w ->
            androidx.core.view.WindowCompat.getInsetsController(w, view).isAppearanceLightStatusBars = lightPanel
        }
    }
    val scope = rememberCoroutineScope()
    val visibleApps = remember(apps, settings.hidden) { apps.filter { it.key !in settings.hidden } }

    val pageCount = (items.maxOfOrNull { it.page } ?: 0) + 1 + (if (drag.active) 1 else 0)
    val pageCountState = rememberUpdatedState(pageCount)
    val pager = rememberPagerState { pageCountState.value }

    // The wallpaper glides sideways as you swipe pages (visible with wide or live wallpapers).
    LaunchedEffect(pager, settings.parallax) {
        val wm = android.app.WallpaperManager.getInstance(view.context)
        snapshotFlow { (pager.currentPage + pager.currentPageOffsetFraction) to pageCountState.value }
            .collect { (pos, count) ->
                val token = view.windowToken ?: return@collect
                val steps = if (count > 1) 1f / (count - 1) else 0f
                val x = if (!settings.parallax || count <= 1) 0.5f else (pos / (count - 1)).coerceIn(0f, 1f)
                runCatching {
                    wm.setWallpaperOffsetSteps(steps, 1f)
                    wm.setWallpaperOffsets(token, x, 0.5f)
                }
            }
    }

    var lastPage by remember { mutableStateOf(-1) }
    LaunchedEffect(pager.currentPage) {
        vm.currentPage = pager.currentPage
        if (lastPage != -1 && lastPage != pager.currentPage) view.tick()
        lastPage = pager.currentPage
    }
    LaunchedEffect(homeSignal) { if (homeSignal > 0) pager.animateScrollToPage(0) }

    // The drawer position: follows your finger while swiping, springs open or closed after.
    val drawer = remember { Animatable(0f) }
    LaunchedEffect(drawerOpen) {
        drawer.animateTo(if (drawerOpen) 1f else 0f, spring(dampingRatio = 0.85f, stiffness = 420f))
    }
    val progress = drawer.value
    val screenHeightPx = with(LocalDensity.current) { LocalConfiguration.current.screenHeightDp.dp.toPx() }
    val density = LocalDensity.current
    // Sensitivity: how far and how fast you have to swipe (Settings → Gestures).
    val k = GestureTuning.factor
    val deadZone = with(density) { 14.dp.toPx() } * k
    var swept by remember { mutableStateOf(0f) }
    val onSwipe: (Float) -> Unit = { dy ->
        swept += dy
        // Small, accidental moves don't drag the drawer up at all.
        if (!drawerOpen && kotlin.math.abs(swept) > deadZone) {
            scope.launch { drawer.snapTo((drawer.value - dy / (screenHeightPx * 0.6f * k)).coerceIn(0f, 1f)) }
        }
    }
    val onSwipeEnd: (Float, Float) -> Unit = { velocityY, totalDy ->
        swept = 0f
        when {
            drawer.value > (0.3f * k).coerceAtMost(0.5f) || (velocityY < -1200f * k && drawer.value > 0.04f * k) -> {
                if (!drawerOpen) view.tick()
                vm.openDrawer()
                scope.launch { drawer.animateTo(1f, spring(dampingRatio = 0.85f, stiffness = 420f, visibilityThreshold = 0.001f)) }
            }
            else -> {
                scope.launch { drawer.animateTo(0f, spring(dampingRatio = 0.9f, stiffness = 500f)) }
                if (totalDy > with(density) { 60.dp.toPx() } * k && drawer.value < 0.05f) runGesture(view.context, vm, settings.gestureSwipeDown)
            }
        }
    }
    val folderAlpha by animateFloatAsState(
        targetValue = if (openFolderId != null) 1f else 0f,
        animationSpec = tween(160),
        label = "folder",
    )

    LaunchedEffect(settings.wallpaperBlur) {
        if (!settings.wallpaperBlur) {
            onBlur(0f)
            return@LaunchedEffect
        }
        snapshotFlow { maxOf(drawer.value, folderAlpha) }
            .distinctUntilChanged()
            .collect { onBlur(it) }
    }

    // A light tick each time the drop spot moves to a new cell while dragging
    LaunchedEffect(drag.active) {
        if (!drag.active) return@LaunchedEffect
        snapshotFlow { if (drag.overGrid()) drag.cellAt() else null }
            .distinctUntilChanged()
            .collect { if (it != null) view.tick() }
    }

    // Today page: swipe right on the first Home page.
    val todayScope = rememberCoroutineScope()
    val today = remember { TodayController(todayScope) }
    val todaySignal by vm.todaySignal.collectAsState()
    val emojiWidget by vm.emojiWidgetSignal.collectAsState()
    val widgetContext = LocalContext.current
    LaunchedEffect(emojiWidget) {
        if (emojiWidget > 0) {
            val mine = android.content.ComponentName(widgetContext, EmojiBatteryWidget::class.java)
            android.appwidget.AppWidgetManager.getInstance(widgetContext).installedProviders
                .firstOrNull { it.provider == mine }
                ?.let { onAddWidget(it) }
        }
    }
    LaunchedEffect(todaySignal) { if (todaySignal > 0) today.open() }
    LaunchedEffect(drawerOpen) { if (drawerOpen) today.close() }

    BackHandler(enabled = drawerOpen || openFolderId != null || pickerOpen || settingsOpen || overlay != null || today.visible) {
        when {
            overlay != null -> vm.showOverlay(null)
            today.visible && !drawerOpen && !settingsOpen -> today.close()
            settingsOpen -> vm.openSettings(false)
            pickerOpen -> { vm.cancelAddingToStack(); vm.showWidgetPicker(false) }
            openFolderId != null -> vm.closeFolder()
            else -> vm.closeDrawer()
        }
    }

    val launch: (AppEntry) -> Unit = { app ->
        val b = drag.lastTapBounds
        val rect = if (b.width > 0f) {
            android.graphics.Rect(b.left.roundToInt(), b.top.roundToInt(), b.right.roundToInt(), b.bottom.roundToInt())
        } else {
            null
        }
        val opts = rect?.let {
            runCatching {
                ActivityOptions.makeScaleUpAnimation(view, it.left, it.top, it.width(), it.height()).toBundle()
            }.getOrNull()
        }
        vm.launch(app, rect, opts)
        vm.closeDrawer()
        vm.closeFolder()
    }

    // Work out where the dragged thing landed and hand it to the view model.
    val finishDrag: () -> Unit = {
        val dockCount = dockKeys.size
        drag.end()?.let { (payload, pos) ->
            val target = when {
                payload !is DragPayload.FromDrawer && drag.removeBounds.contains(pos) -> DropTarget.Remove
                drag.dockBounds.contains(pos) -> {
                    val b = drag.dockBounds
                    val i = ((pos.x - b.left) / b.width * dockCount).roundToInt().coerceIn(0, dockCount)
                    DropTarget.Dock(i)
                }
                drag.gridBounds.contains(pos) -> {
                    val cell = drag.cellAt(pos)
                    DropTarget.Home(pager.currentPage, cell.x, cell.y)
                }
                else -> DropTarget.None
            }
            view.confirm()
            vm.drop(payload, target)
        }
    }

    // Hold an item at the left or right edge to move between pages.
    val edgePx = with(LocalDensity.current) { 28.dp.toPx() }
    LaunchedEffect(drag.active) {
        if (!drag.active) return@LaunchedEffect
        var held = 0L
        var lastEdge = 0
        while (true) {
            delay(100)
            val p = drag.position
            val b = drag.gridBounds
            val edge = when {
                p.y !in b.top..b.bottom -> 0
                p.x < b.left + edgePx -> -1
                p.x > b.right - edgePx -> 1
                else -> 0
            }
            if (edge != 0 && edge == lastEdge) held += 100 else held = 0
            lastEdge = edge
            if (edge != 0 && held >= 500) {
                val targetPage = pager.currentPage + edge
                if (targetPage in 0 until pager.pageCount) pager.animateScrollToPage(targetPage)
                held = 0
            }
        }
    }

    val deep = depthOn()
    Box(Modifier.fillMaxSize()) {
        HomeScreen(
            vm = vm,
            today = today,
            drag = drag,
            pager = pager,
            pageCount = pageCount,
            items = items,
            index = index,
            dockKeys = dockKeys,
            onLaunch = launch,
            onDrop = finishDrag,
            onSwipe = onSwipe,
            onSwipeEnd = onSwipeEnd,
            modifier = Modifier.graphicsLayer {
                alpha = 1f - progress
                // The home screen tips back as the drawer comes up.
                val s = 1f - (if (deep) 0.09f else 0.06f) * progress
                scaleX = s
                scaleY = s
                if (deep) {
                    rotationX = 10f * progress
                    cameraDistance = 12f * this.density
                }
            },
        )

        if (today.visible) {
            OnSurface {
                TodayPage(
                    vm = vm,
                    today = today,
                    apps = visibleApps,
                    onLaunch = launch,
                    modifier = Modifier.graphicsLayer { translationX = (today.progress - 1f) * size.width },
                )
            }
        }

        if (progress > 0.001f || drag.payload is DragPayload.FromDrawer) {
            OnSurface {
                AppDrawer(
                    apps = visibleApps,
                    vm = vm,
                    drag = drag,
                    autoFocus = searchFocus,
                    onLaunch = launch,
                    onDrop = finishDrag,
                    blurOn = settings.wallpaperBlur,
                    modifier = Modifier.graphicsLayer {
                        translationY = (1f - progress) * size.height * 0.4f
                        alpha = (progress * 1.6f).coerceAtMost(1f)
                        if (deep) {
                            // The drawer rises from below with a little perspective.
                            rotationX = -14f * (1f - progress)
                            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
                            cameraDistance = 12f * this.density
                        }
                    },
                )
            }
        }

        val folderId = openFolderId ?: (drag.payload as? DragPayload.FromFolder)?.folderId
        val folder = folderId?.let { id -> items.firstOrNull { it.id == id && it.type == TYPE_FOLDER } }
        if (folder != null) {
            OnSurface {
                FolderOverlay(
                    folder = folder,
                    index = index,
                    vm = vm,
                    drag = drag,
                    onLaunch = launch,
                    onDrop = finishDrag,
                    modifier = Modifier.graphicsLayer { alpha = folderAlpha },
                )
            }
        }

        if (pickerOpen) {
            OnSurface {
                WidgetPicker(
                    vm = vm,
                    apps = apps,
                    onPick = { info ->
                        vm.showWidgetPicker(false)
                        onAddWidget(info)
                    },
                    onClose = {
                        vm.cancelAddingToStack()
                        vm.showWidgetPicker(false)
                    },
                )
            }
        }

        if (settingsOpen) {
            OnSurface {
                SettingsScreen(
                    vm = vm,
                    apps = apps,
                    onBackup = onBackup,
                    onRestore = onRestore,
                    onClose = { vm.openSettings(false) },
                )
            }
        }

        when (overlay) {
            LauncherViewModel.Overlay.Wheel -> AddWheel(vm) { vm.showOverlay(null) }
            LauncherViewModel.Overlay.AddApp -> OnSurface {
                AddAppScreen(vm, visibleApps) { vm.showOverlay(null) }
            }
            LauncherViewModel.Overlay.IconStyle -> OnSurface {
                IconStyleScreen(vm, visibleApps) { vm.showOverlay(null) }
            }
            LauncherViewModel.Overlay.HiddenApps -> OnSurface {
                HiddenAppsScreen(vm, apps.filter { it.key in settings.hidden }) { vm.showOverlay(null) }
            }
            LauncherViewModel.Overlay.FocusApps -> OnSurface {
                AppChecklistScreen(
                    title = "Distracting apps",
                    subtitle = "Greyed out with no dots while Focus is on",
                    apps = visibleApps,
                    selected = settings.focusApps,
                    onToggle = { app, on ->
                        vm.updateSettings { it.copy(focusApps = if (on) it.focusApps + app.key else it.focusApps - app.key) }
                    },
                ) { vm.showOverlay(null) }
            }
            LauncherViewModel.Overlay.ClockFaces -> OnSurface {
                ClockFacePicker(vm) { vm.showOverlay(null) }
            }
            LauncherViewModel.Overlay.Radar -> OnSurface {
                FlightRadarScreen(vm) { vm.showOverlay(null) }
            }
            LauncherViewModel.Overlay.Customize -> OnSurface {
                AppCustomizeScreen(vm) { vm.showOverlay(null) }
            }
            LauncherViewModel.Overlay.EmojiBattery -> OnSurface {
                EmojiBatteryScreen(vm) { vm.showOverlay(null) }
            }
            LauncherViewModel.Overlay.Compass -> OnSurface {
                CompassScreen(vm) { vm.showOverlay(null) }
            }
            LauncherViewModel.Overlay.Note -> OnSurface {
                NoteScreen(vm) { vm.showOverlay(null) }
            }
            LauncherViewModel.Overlay.Clipboard -> OnSurface {
                ClipboardScreen(vm) { vm.showOverlay(null) }
            }
            LauncherViewModel.Overlay.Car -> CarScreen(vm) { vm.showOverlay(null) }
            LauncherViewModel.Overlay.GuestApps -> OnSurface {
                AppChecklistScreen(
                    title = "Guest apps",
                    subtitle = "The only apps shown in guest mode",
                    apps = visibleApps,
                    selected = settings.guestApps.toSet(),
                    onToggle = { app, on ->
                        vm.updateSettings { it.copy(guestApps = if (on) (it.guestApps + app.key).distinct() else it.guestApps - app.key) }
                    },
                ) { vm.showOverlay(null) }
            }
            LauncherViewModel.Overlay.Favorites -> OnSurface {
                AppChecklistScreen(
                    title = "Favourites",
                    subtitle = "The apps listed on Home in minimal mode",
                    apps = visibleApps,
                    selected = settings.minimalFavorites.ifEmpty { vm.defaultFavorites() }.toSet(),
                    onToggle = { app, on ->
                        vm.updateSettings { s ->
                            val base = s.minimalFavorites.ifEmpty { vm.defaultFavorites() }
                            s.copy(minimalFavorites = if (on) (base + app.key).distinct() else base - app.key)
                        }
                    },
                ) { vm.showOverlay(null) }
            }
            null -> Unit
        }
        val guestOn by vm.guest.collectAsState()
        if (guestOn) GuestScreen(vm)
        // Undo for 10 seconds after removing something or resetting.
        UndoBar(
            vm,
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 120.dp),
        )
        // Emoji battery is on by default; ask for its one switch right here on the home screen.
        val askHelper by vm.helperPrompt.collectAsState()
        if (askHelper && overlay == null) {
            val ctx = LocalContext.current
            var helperOn by remember { mutableStateOf(IslandOverlayService.isEnabled(ctx)) }
            LaunchedEffect(Unit) {
                while (true) {
                    helperOn = IslandOverlayService.isEnabled(ctx)
                    delay(800)
                }
            }
            OnSurface { HelperSetup(helperOn, onClose = { vm.closeHelperPrompt() }) }
        }

        // "Remove" target at the top while dragging something off the home screen or dock
        if (drag.active && drag.payload !is DragPayload.FromDrawer) {
            val over = drag.overRemove()
            Box(
                Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { drag.removeBounds = it.boundsInRoot() }
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = if (over) 0.55f else 0.35f), Color.Transparent),
                        ),
                    )
                    .statusBarsPadding()
                    .height(88.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    Modifier
                        .clip(CircleShape)
                        .background(if (over) Color(0xFFE5484D) else Color.White.copy(alpha = 0.18f))
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Close, contentDescription = null, tint = Color.White)
                    Spacer(Modifier.width(8.dp))
                    Text("Remove", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                }
            }
        }

        // The item following your finger
        if (drag.active) {
            val size = drag.previewSize
            Box(
                Modifier
                    .offset {
                        IntOffset(
                            (drag.position.x - size.width.toPx() / 2).roundToInt(),
                            (drag.position.y - size.height.toPx() / 2).roundToInt(),
                        )
                    }
                    .size(size)
                    .graphicsLayer {
                        scaleX = 1.1f
                        scaleY = 1.1f
                        alpha = 0.95f
                    },
                contentAlignment = Alignment.Center,
            ) {
                drag.preview?.invoke()
            }
        }
    }
}

@Composable
private fun HomeScreen(
    vm: LauncherViewModel,
    today: TodayController,
    drag: DragController,
    pager: PagerState,
    pageCount: Int,
    items: List<HomeItem>,
    index: Map<String, AppEntry>,
    dockKeys: List<String>,
    onLaunch: (AppEntry) -> Unit,
    onDrop: () -> Unit,
    onSwipe: (Float) -> Unit,
    onSwipeEnd: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val settings = LocalSettings.current
    // Read inside the long-lived gesture handler, so keep it current.
    val gestures by rememberUpdatedState(settings)
    var dragTotal by remember { mutableStateOf(0f) }
    val tracker = remember { VelocityTracker() }
    val swipe by rememberUpdatedState(onSwipe)
    val swipeEnd by rememberUpdatedState(onSwipeEnd)

    Box(
        modifier
            .fillMaxSize()
            .twoFingerGestures(
                onPinch = { runGesture(context, vm, gestures.gesturePinch) },
                onTwoDown = { runGesture(context, vm, gestures.gestureTwoDown) },
                onTwoUp = { runGesture(context, vm, gestures.gestureTwoUp) },
            )
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = {
                        dragTotal = 0f
                        tracker.resetTracking()
                    },
                    onDragEnd = {
                        swipeEnd(tracker.calculateVelocity().y, dragTotal)
                        dragTotal = 0f
                    },
                    onDragCancel = {
                        swipeEnd(0f, 0f)
                        dragTotal = 0f
                    },
                ) { change, dy ->
                    tracker.addPosition(change.uptimeMillis, change.position)
                    dragTotal += dy
                    swipe(dy)
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = {
                        if (!drag.itemPressed) runGesture(context, vm, gestures.gestureDoubleTap)
                    },
                    onLongPress = {
                        if (!drag.itemPressed) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            vm.showOverlay(LauncherViewModel.Overlay.Wheel)
                        }
                    },
                )
            },
    ) {
        // Live weather behind the icons: rain, snow, sun rays, stars, fog.
        if (settings.liveWeather && !settings.smoothMode) {
            val wx by vm.weather.collectAsState()
            val drawerShown by vm.drawerOpen.collectAsState()
            val overlayShown by vm.overlay.collectAsState()
            val settingsShown by vm.settingsOpen.collectAsState()
            // Only animates while Home itself is showing, to save battery.
            LiveWeatherLayer(wx, Modifier.fillMaxSize(), running = !drawerShown && overlayShown == null && !settingsShown)
        }
        // A soft tick as each page settles.
        val pageView = LocalView.current
        LaunchedEffect(pager) {
            snapshotFlow { pager.settledPage }.drop(1).collect { Feedback.play(pageView, Feel.Page) }
        }
        // Soft scrim at the bottom so the dock stays readable on bright wallpapers
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(260.dp)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.35f)))),
        )

        // Living depth: the home screen floats and leans a touch as you move the phone.
        val drawerUp by vm.drawerOpen.collectAsState()
        val overlayNow by vm.overlay.collectAsState()
        val settingsUp by vm.settingsOpen.collectAsState()
        val lifecycle by androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle.currentStateAsState()
        val tilt = rememberTilt(
            active = settings.livingDepth && depthOn() && !drawerUp && !settingsUp && overlayNow == null && !today.visible &&
                lifecycle.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED),
        )
        Column(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    if (tilt.x != 0f || tilt.y != 0f) {
                        translationX = tilt.x * 7.dp.toPx()
                        translationY = tilt.y * 6.dp.toPx()
                        rotationY = tilt.x * 4f
                        rotationX = -tilt.y * 3f
                        cameraDistance = 16f * density
                    }
                }
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Spacer(Modifier.height(if (settings.compactClock) 20.dp else 32.dp))
            // The clock belongs to the first page: it slides away with it as you swipe to other pages.
            ClockHeader(
                vm = vm,
                compact = settings.clockFace == "compact",
                modifier = Modifier
                    .graphicsLayer {
                        val pos = pager.currentPage + pager.currentPageOffsetFraction
                        translationX = -pos * size.width
                        alpha = (1f - kotlin.math.abs(pos)).coerceIn(0f, 1f)
                    }
                    .padding(horizontal = 24.dp),
            )
            Spacer(Modifier.height(12.dp))

            if (settings.minimalMode) {
                val favorites = remember(settings.minimalFavorites, index, dockKeys, items) {
                    settings.minimalFavorites.ifEmpty { vm.defaultFavorites() }
                        .mapNotNull { index[it] }
                        .filter { it.key !in settings.hidden }
                }
                MinimalHome(
                    vm = vm,
                    favorites = favorites,
                    dockKeys = dockKeys,
                    onLaunch = onLaunch,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            } else {
            HorizontalPager(
                state = pager,
                userScrollEnabled = !drag.active,
                // Pages settle with a soft spring instead of a flat stop.
                flingBehavior = PagerDefaults.flingBehavior(
                    state = pager,
                    snapAnimationSpec = spring(dampingRatio = 0.78f, stiffness = 360f),
                    // How far a slow swipe must go before the page turns.
                    snapPositionalThreshold = (0.5f * GestureTuning.factor).coerceIn(0.4f, 0.75f),
                ),
                modifier = Modifier
                    .onSizeChanged { today.width = it.width.toFloat() }
                    .nestedScroll(remember(pager) { today.pagerConnection { pager.currentPage == 0 && pager.currentPageOffsetFraction == 0f } })
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .onGloballyPositioned { drag.gridBounds = it.boundsInRoot() },
            ) { page ->
                // 3D page turn (Settings → Look → Page effect). Flat while dragging an icon.
                val effect = if (depthOn() && !drag.active) PageEffect.of(LocalSettings.current.pageEffect) else PageEffect.Flat
                Box(Modifier.fillMaxSize().pageTurn(effect) { (pager.currentPage - page) + pager.currentPageOffsetFraction }) {
                    HomePage(
                        page = page,
                        isCurrent = pager.currentPage == page,
                        items = items,
                        index = index,
                        vm = vm,
                        drag = drag,
                        onLaunch = onLaunch,
                        onDrop = onDrop,
                    )
                }
            }

            PageDots(count = pageCount, current = pager.currentPage)
            Spacer(Modifier.height(8.dp))
            Dock(
                keys = dockKeys,
                index = index,
                vm = vm,
                drag = drag,
                onLaunch = onLaunch,
                onDrop = onDrop,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            }
            if (settings.showSearch) {
                Spacer(Modifier.height(12.dp))
                SearchPill(Modifier.padding(horizontal = 16.dp)) { vm.openDrawer(focusSearch = true) }
            }
            Spacer(Modifier.height(14.dp))
        }

    }
}

@Composable
private fun HomePage(
    page: Int,
    isCurrent: Boolean,
    items: List<HomeItem>,
    index: Map<String, AppEntry>,
    vm: LauncherViewModel,
    drag: DragController,
    onLaunch: (AppEntry) -> Unit,
    onDrop: () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val cellW: Dp = maxWidth / GRID_COLS
        val cellH: Dp = maxHeight / GRID_ROWS
        SideEffect {
            vm.cellWidthDp = cellW.value
            vm.cellHeightDp = cellH.value
        }

        val pageItems = items.filter { it.page == page }

        if (page == 0 && items.isEmpty() && !drag.active) {
            Text(
                "Long-press any app in the drawer to add it here,\nor long-press the home screen for widgets.",
                color = Color.White.copy(alpha = 0.75f),
                style = TextStyle(fontFamily = LocalAppFont.current, fontSize = 14.sp, textAlign = TextAlign.Center, shadow = LabelShadow),
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
            )
        }

        // Where the dragged item will land
        if (isCurrent && drag.overGrid()) {
            val cell = drag.cellAt()
            Box(
                Modifier
                    .offset(cellW * cell.x, cellH * cell.y)
                    .size(cellW * drag.spanX, cellH * drag.spanY)
                    .padding(4.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color.White.copy(alpha = 0.16f)),
            )
        }

        pageItems.forEach { item ->
            androidx.compose.runtime.key(item.id) {
                Box(
                    Modifier
                        .offset(cellW * item.x, cellH * item.y)
                        .size(cellW * item.spanX, cellH * item.spanY),
                    contentAlignment = Alignment.Center,
                ) {
                    when (item.type) {
                        TYPE_APP -> {
                            val app = item.apps.firstOrNull()?.let { index[it] }
                            if (app != null) {
                                LauncherIcon(
                                    app = app,
                                    label = if (LocalSettings.current.homeLabels && app.showLabel) app.label else null,
                                    drag = drag,
                                    payload = DragPayload.FromHome(item.id),
                                    onTap = { onLaunch(app) },
                                    menu = listOf(
                                        MenuAction("Customize") { vm.customizeApp(app) },
                                        MenuAction("Remove") { vm.removeItem(item.id) },
                                        MenuAction("App info") { vm.openAppInfo(app) },
                                    ),
                                    onDrop = onDrop,
                                    labelShadow = true,
                                ) { AppImage(app) }
                            }
                        }
                        TYPE_FOLDER -> {
                            val folderApps = item.apps.mapNotNull { index[it] }
                            LauncherIcon(
                                label = if (LocalSettings.current.homeLabels) item.name.ifBlank { "Folder" } else null,
                                drag = drag,
                                payload = DragPayload.FromHome(item.id),
                                onTap = { vm.openFolder(item.id) },
                                menu = listOf(
                                    MenuAction("Open") { vm.openFolder(item.id) },
                                    MenuAction("Remove folder") { vm.removeItem(item.id) },
                                ),
                                onDrop = onDrop,
                                labelShadow = true,
                            ) { FolderPreview(folderApps) }
                        }
                        TYPE_WIDGET -> WidgetTile(
                            item = item,
                            vm = vm,
                            drag = drag,
                            cellWidth = cellW,
                            cellHeight = cellH,
                            onDrop = onDrop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PageDots(count: Int, current: Int) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (count > 1) {
            repeat(count) { i ->
                Box(
                    Modifier
                        .padding(horizontal = 3.dp)
                        .size(if (i == current) 7.dp else 6.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = if (i == current) 0.95f else 0.4f)),
                )
            }
        }
    }
}

@Composable
private fun ClockHeader(vm: LauncherViewModel, compact: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val settings = LocalSettings.current
    val meeting by vm.meeting.collectAsState()
    val workTime by vm.workTime.collectAsState()
    val work by vm.workProfile.collectAsState()
    var calendarGranted by remember { mutableStateOf(vm.calendar.hasPermission()) }
    val calendarPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        calendarGranted = granted
        vm.updateSettings { it.copy(showMeetings = granted, meetingPromptDone = true) }
        vm.refreshMeetings()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { calendarGranted = vm.calendar.hasPermission() }
    val weather by vm.weather.collectAsState()
    val focusActive by vm.focusActive.collectAsState()
    val update by vm.update.collectAsState()
    val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        vm.updateSettings { it.copy(weatherPromptDone = true, showWeather = granted || it.weatherCity.isNotBlank()) }
        vm.refreshWeather(force = true)
    }
    val weatherText = weather?.takeIf { settings.showWeather }?.short
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(60_000L - (System.currentTimeMillis() % 60_000L))
        }
    }
    val timePattern = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm"
    val time = now.format(DateTimeFormatter.ofPattern(timePattern))
    val dateOnly = now.format(DateTimeFormatter.ofPattern(if (compact) "EEE, MMM d" else "EEEE, MMMM d"))
    val date = if (weatherText != null) "$dateOnly   \u00B7   $weatherText" else dateOnly
    val openClock = { context.startSafely(Intent(AlarmClock.ACTION_SHOW_ALARMS)) }
    val openCalendar = {
        context.startSafely(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR))
    }

    Column(modifier) {
        val face = ClockFace.of(settings.clockFace)
        val variant = face.dialVariant
        if (face == ClockFace.Stacked) {
            StackedClock(now, DateFormat.is24HourFormat(context), weatherText, openClock, openCalendar)
        } else if (face == ClockFace.Words) {
            WordsClock(now, weatherText, openClock, openCalendar)
        } else if (variant != null) {
            DialClock(
                weather = weatherText,
                variant = variant,
                is24h = DateFormat.is24HourFormat(context),
                onOpenClock = openClock,
                onOpenCalendar = openCalendar,
            )
        } else if (compact) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = time,
                    color = Color.White,
                    style = TextStyle(fontFamily = LocalAppFont.current, fontSize = 44.sp, fontWeight = FontWeight.Normal, letterSpacing = (-1).sp, shadow = ClockShadow),
                    modifier = Modifier.clickable(onClick = openClock),
                )
                Spacer(Modifier.width(14.dp))
                Text(
                    text = date,
                    color = Color.White.copy(alpha = 0.92f),
                    style = TextStyle(fontFamily = LocalAppFont.current, fontSize = 17.sp, fontWeight = FontWeight.Medium, shadow = ClockShadow),
                    modifier = Modifier.padding(bottom = 8.dp).clickable(onClick = openCalendar),
                )
            }
        } else {
            Text(
                text = time,
                color = Color.White,
                style = TextStyle(fontFamily = LocalAppFont.current, fontSize = 80.sp, fontWeight = FontWeight.Light, letterSpacing = (-2.5).sp, shadow = ClockShadow),
                modifier = Modifier.clickable(onClick = openClock),
            )
            Text(
                text = date,
                color = Color.White.copy(alpha = 0.92f),
                style = TextStyle(fontFamily = LocalAppFont.current, fontSize = 18.sp, fontWeight = FontWeight.Medium, shadow = ClockShadow),
                modifier = Modifier.clickable(onClick = openCalendar),
            )
        }
        Spacer(Modifier.height(4.dp))
        AtAGlance(vm, ClockShadow)

        // Weather needs a location (or a city in Settings); offer it once.
        if (settings.showWeather && weather == null && !settings.weatherPromptDone &&
            settings.weatherCity.isBlank() && !vm.weatherRepo.hasLocationPermission()
        ) {
            Spacer(Modifier.height(8.dp))
            GlanceChip(
                "Show the weather",
                Icons.Outlined.WbSunny,
                onClick = { locationPermission.launch(Manifest.permission.ACCESS_COARSE_LOCATION) },
                onDismiss = { vm.updateSettings { it.copy(weatherPromptDone = true) } },
            )
        }
        // A newer Horizon is on GitHub: one tap to install.
        when (val st = update) {
            is UpdateState.Available -> {
                Spacer(Modifier.height(8.dp))
                GlanceChip(
                    "Horizon update ready \u00B7 Install",
                    Icons.Outlined.SystemUpdate,
                    onClick = { vm.installUpdate() },
                )
            }
            is UpdateState.Downloading -> {
                Spacer(Modifier.height(8.dp))
                GlanceChip("Updating Horizon \u00B7 ${(st.progress * 100).toInt()}%", Icons.Outlined.SystemUpdate)
            }
            else -> Unit
        }

        if (focusActive) {
            Spacer(Modifier.height(8.dp))
            if (settings.focusOn) {
                GlanceChip("Focus on \u00B7 Turn off", Icons.Outlined.DoNotDisturbOn, onClick = { vm.setFocus(false) })
            } else {
                GlanceChip(
                    "Focus until ${formatMinute(settings.workEnd, DateFormat.is24HourFormat(context))}",
                    Icons.Outlined.DoNotDisturbOn,
                )
            }
        }

        // Next meeting, then work status.
        val m = meeting
        if (m != null && settings.showMeetings) {
            Spacer(Modifier.height(8.dp))
            MeetingLine(m, now, onOpen = { vm.calendar.openEvent(m) }, onJoin = { vm.calendar.join(m) })
        } else if (settings.showMeetings && !calendarGranted && !settings.meetingPromptDone) {
            Spacer(Modifier.height(8.dp))
            GlanceChip(
                "Show your next meeting",
                Icons.Outlined.Event,
                onClick = { calendarPermission.launch(Manifest.permission.READ_CALENDAR) },
                onDismiss = { vm.updateSettings { it.copy(meetingPromptDone = true) } },
            )
        }
        val w = work
        if (w != null && w.paused) {
            Spacer(Modifier.height(8.dp))
            GlanceChip("Work apps paused \u00B7 Turn on", Icons.Outlined.WorkOff, onClick = { vm.setWorkPaused(false) })
        } else if (workTime) {
            Spacer(Modifier.height(8.dp))
            GlanceChip(
                "Work hours \u00B7 until ${formatMinute(settings.workEnd, DateFormat.is24HourFormat(context))}",
                Icons.Outlined.Work,
            )
        }
    }
}

/** [now] is passed so the "in N min" text recomposes every minute with the clock. */
@Suppress("UNUSED_PARAMETER")
@Composable
private fun MeetingLine(meeting: Meeting, now: LocalDateTime, onOpen: () -> Unit, onJoin: () -> Unit) {
    val context = LocalContext.current
    val zone = ZoneId.systemDefault()
    val clock = DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a")
    fun fmt(ms: Long) = Instant.ofEpochMilli(ms).atZone(zone).format(clock)
    val minutes = ((meeting.begin - System.currentTimeMillis()) / 60_000L).toInt()
    val whenText = when {
        meeting.begin <= System.currentTimeMillis() -> "now \u00B7 until ${fmt(meeting.end)}"
        minutes < 1 -> "starting now"
        minutes < 60 -> "in $minutes min"
        else -> "at ${fmt(meeting.begin)}"
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f, fill = false).clickable(onClick = onOpen),
        ) {
            Box(
                Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(meeting.color?.let { Color(it) } ?: Color(0xFF8AB4F8)),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "${meeting.title} \u00B7 $whenText",
                color = Color.White,
                style = TextStyle(fontFamily = LocalAppFont.current, fontSize = 15.sp, fontWeight = FontWeight.Medium, shadow = ClockShadow),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        // Join shows from 15 minutes before until the meeting ends, when the event has a link.
        if (meeting.joinUrl != null && minutes <= 15) {
            Spacer(Modifier.width(10.dp))
            Row(
                Modifier
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .clickable(onClick = onJoin)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Videocam, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Join", color = MaterialTheme.colorScheme.onPrimaryContainer, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun GlanceChip(text: String, icon: ImageVector, onClick: (() -> Unit)? = null, onDismiss: (() -> Unit)? = null) {
    Row(
        Modifier
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.28f))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(start = 12.dp, end = if (onDismiss != null) 4.dp else 12.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        if (onDismiss != null) {
            Icon(
                Icons.Filled.Close,
                contentDescription = "Not now",
                tint = Color.White.copy(alpha = 0.8f),
                modifier = Modifier.padding(start = 6.dp).size(18.dp).clip(CircleShape).clickable(onClick = onDismiss),
            )
        }
    }
}

@Composable
private fun Dock(
    keys: List<String>,
    index: Map<String, AppEntry>,
    vm: LauncherViewModel,
    drag: DragController,
    onLaunch: (AppEntry) -> Unit,
    onDrop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val highlight = drag.active && drag.dockBounds.contains(drag.position)
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 76.dp)
            .onGloballyPositioned { drag.dockBounds = it.boundsInRoot() }
            .glass(RoundedCornerShape(34.dp), highlight)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (keys.isEmpty()) {
            Text(
                "Drag apps here",
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 13.sp,
                modifier = Modifier.padding(vertical = 24.dp),
            )
        }
        keys.forEachIndexed { i, key ->
            val app = index[key] ?: return@forEachIndexed
            LauncherIcon(
                app = app,
                label = null,
                drag = drag,
                payload = DragPayload.FromDock(i),
                onTap = { onLaunch(app) },
                menu = listOf(
                    MenuAction("Customize") { vm.customizeApp(app) },
                    MenuAction("Remove from dock") { vm.removeFromDock(i) },
                    MenuAction("App info") { vm.openAppInfo(app) },
                ),
                onDrop = onDrop,
            ) { AppImage(app) }
        }
    }
}

@Composable
private fun SearchPill(modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier
            .fillMaxWidth()
            .height(52.dp)
            .glass(CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Search, contentDescription = null, tint = Color.White)
        Spacer(Modifier.width(12.dp))
        Text("Search apps", color = Color.White.copy(alpha = 0.85f), fontSize = 16.sp)
    }
}

@Composable
private fun AppDrawer(
    apps: List<AppEntry>,
    vm: LauncherViewModel,
    drag: DragController,
    autoFocus: Boolean,
    onLaunch: (AppEntry) -> Unit,
    onDrop: () -> Unit,
    blurOn: Boolean,
    modifier: Modifier = Modifier,
) {
    // Icon shadows stay on the home screen and dock; the drawer scrolls lighter without them.
    CompositionLocalProvider(LocalIconShadow provides false) {
        AppDrawerBody(apps, vm, drag, autoFocus, onLaunch, onDrop, blurOn, modifier)
    }
}

@Composable
private fun AppDrawerBody(
    apps: List<AppEntry>,
    vm: LauncherViewModel,
    drag: DragController,
    autoFocus: Boolean,
    onLaunch: (AppEntry) -> Unit,
    onDrop: () -> Unit,
    blurOn: Boolean,
    modifier: Modifier = Modifier,
) {
    val settings = LocalSettings.current
    val dockKeys by vm.dock.collectAsState()
    val work by vm.workProfile.collectAsState()
    val workTime by vm.workTime.collectAsState()
    val usage by vm.usage.collectAsState()
    var query by remember { mutableStateOf("") }

    // Work and Personal tabs. Work holds work-profile apps plus any app you add yourself.
    // Opens on Work during work hours. Search always covers both.
    var workTab by remember(workTime) { mutableStateOf(workTime) }
    var choosingWorkApps by remember { mutableStateOf(false) }
    val workKeys = settings.workApps
    fun AppEntry.onWork() = isWork || key in workKeys
    val showTabs = query.isBlank()
    val hasProfile = work != null
    val paused = work?.paused == true
    // Drawer groups (Social, Media, Games…) for the Personal tab.
    var group by remember { mutableStateOf<String?>(null) }
    val baseTab = remember(apps, showTabs, workTab, workKeys) {
        if (!showTabs) apps else apps.filter { it.onWork() == workTab }
    }
    val groups = remember(baseTab, settings.drawerGroups, workTab, settings.minimalMode) {
        if (!settings.drawerGroups || workTab || settings.minimalMode) emptyList()
        else baseTab.groupingBy { it.group }.eachCount().filter { it.value >= 2 }.keys
            .map { AppGroup.byId(it) }.sortedBy { it.ordinal }
            .takeIf { it.size >= 2 }.orEmpty()
    }
    if (group != null && groups.none { it.id == group }) group = null
    val tabApps = remember(baseTab, showTabs, group) {
        if (!showTabs || group == null) baseTab else baseTab.filter { it.group == group }
    }
    val filtered = remember(tabApps, query) { searchApps(tabApps, query) }

    // Search everything: a quick answer (math or units), then apps, contacts and phone settings.
    val context = LocalContext.current
    val view = LocalView.current
    val minimal = settings.minimalMode
    val answer = remember(query) { calculate(query) ?: convertUnits(query) }
    val settingsHits = remember(query) { searchSettings(query).distinctBy { it.label } }
    var contactsGranted by remember { mutableStateOf(hasContactsPermission(context)) }
    val contactHits by produceState(emptyList<ContactHit>(), query, contactsGranted) {
        if (query.isBlank()) { value = emptyList(); return@produceState }
        delay(120)
        value = withContext(Dispatchers.IO) { searchContacts(context, query) }
    }
    val contactsPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        contactsGranted = granted
        vm.updateSettings { it.copy(contactsPromptDone = true) }
    }
    val eventHits by produceState(emptyList<Meeting>(), query) {
        if (query.trim().length < 2) { value = emptyList(); return@produceState }
        delay(150)
        value = withContext(Dispatchers.IO) { vm.calendar.search(query) }
    }
    val webHits by produceState(emptyList<String>(), query, settings.webSuggestions) {
        value = emptyList()
        if (settings.webSuggestions && query.trim().length >= 2) {
            delay(250)
            value = withContext(Dispatchers.IO) { webSuggestions(query).distinctBy { it.lowercase() } }
        }
    }
    var mediaGranted by remember { mutableStateOf(hasMediaPermission(context)) }
    val mediaPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        mediaGranted = r.values.any { it } || hasMediaPermission(context)
    }
    val mediaHits by produceState(emptyList<MediaHit>(), query, mediaGranted, settings.searchMedia) {
        if (!settings.searchMedia || query.trim().length < 2) { value = emptyList(); return@produceState }
        delay(180)
        value = withContext(Dispatchers.IO) { searchMedia(context, query) }
    }
    val hiddenCount = settings.hidden.size
    // When the drawer opens, apps ripple in one after another (only on open, not while scrolling).
    val openedAt = remember { System.currentTimeMillis() }

    // Most-opened apps on top.
    val byKey = remember(apps) { apps.associateBy { it.key } }
    val hourly by vm.hourlyUsage.collectAsState()
    val hourNow = remember { java.time.LocalTime.now().hour }
    val suggested = remember(byKey, usage, hourly, showTabs, workTab, settings.suggestions, workKeys) {
        if (!settings.suggestions) emptyList()
        else usage.keys.sortedByDescending { suggestionScore(it, usage, hourly, hourNow) }
            .mapNotNull { byKey[it] }
            .filter { !it.isPaused && (!showTabs || it.onWork() == workTab) }
            .take(5)
    }
    val showSuggestions = query.isBlank() && suggested.isNotEmpty() && group == null
    val commands = remember(query) { SmartSearch.parse(context, query) }
    LaunchedEffect(apps.size) { vm.refreshRecent() }
    val recentAll by vm.recent.collectAsState()
    val recent = if (!showSuggestions) emptyList() else recentAll.filter { r -> suggested.none { it.key == r.key } }
    val showGroups = query.isBlank() && groups.isNotEmpty()
    val headerCount = (if (showSuggestions) 2 else 0) + (if (showGroups) 1 else 0)
    val letterIndex = remember(filtered, query, headerCount) {
        if (query.isNotBlank()) emptyMap()
        else buildMap { filtered.forEachIndexed { i, app -> putIfAbsent(app.sectionLetter(), i + headerCount) } }
    }

    val grid = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val close by rememberUpdatedState {
        keyboard?.hide()
        vm.closeDrawer()
    }

    LaunchedEffect(autoFocus) {
        if (autoFocus) {
            delay(120)
            runCatching { focus.requestFocus() }
        }
    }
    LaunchedEffect(query) { if (grid.firstVisibleItemIndex > 0) grid.scrollToItem(0) }
    LaunchedEffect(grid.isScrollInProgress) { if (grid.isScrollInProgress) keyboard?.hide() }

    // Pulling down when the list is already at the top closes the drawer.
    val pullToClose = remember {
        object : NestedScrollConnection {
            var pulled = 0f
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y > 0f) {
                    pulled += available.y
                    if (pulled > 180f) {
                        pulled = 0f
                        close()
                    }
                } else if (available.y < 0f) {
                    pulled = 0f
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                pulled = 0f
                return Velocity.Zero
            }
        }
    }

    Column(
        modifier
            .fillMaxSize()
            .swallowTouches()
            .background(LocalThemeSurface.current.copy(alpha = if (blurOn) 0.72f else 0.94f))
            .statusBarsPadding()
            .imePadding(),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(28.dp)
                .pointerInput(Unit) {
                    detectVerticalDragGestures { _, dy -> if (dy > 20f) close() }
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .width(36.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(LocalInk.current.copy(alpha = 0.35f)),
            )
        }

        TextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search apps") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = "Clear search",
                        modifier = Modifier.clip(CircleShape).clickable { query = "" }.padding(8.dp),
                    )
                } else if (hiddenCount > 0) {
                    // Hidden apps, behind fingerprint / screen lock.
                    Icon(
                        Icons.Outlined.Lock,
                        contentDescription = "Hidden apps",
                        modifier = Modifier.clip(CircleShape).clickable {
                            val open = {
                                vm.setHiddenUnlocked(true)
                                vm.showOverlay(LauncherViewModel.Overlay.HiddenApps)
                            }
                            if (settings.lockHidden && !vm.hiddenUnlocked.value) {
                                unlockWithBiometrics(context, "Hidden apps", open)
                            } else {
                                open()
                            }
                        }.padding(8.dp),
                    )
                }
            },
            singleLine = true,
            shape = CircleShape,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = LocalInk.current.copy(alpha = 0.10f),
                unfocusedContainerColor = LocalInk.current.copy(alpha = 0.10f),
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                focusedTextColor = LocalInk.current,
                unfocusedTextColor = LocalInk.current,
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = {
                val first = filtered.firstOrNull()
                when {
                    first != null -> onLaunch(first)
                    settingsHits.isNotEmpty() -> openSettingsPage(context, settingsHits.first())
                    contactHits.isNotEmpty() -> context.startSafely(Intent(Intent.ACTION_VIEW, contactHits.first().lookupUri))
                }
            }),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .focusRequester(focus),
        )

        Spacer(Modifier.height(12.dp))

        if (showTabs) {
            ProfileTabs(workTab = workTab, onSelect = { workTab = it })
            if (workTab && paused) PausedBanner(onTurnOn = { vm.setWorkPaused(false) })
            if (workTab) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (filtered.isEmpty()) "No apps on Work yet" else "${filtered.size} work apps",
                        color = LocalInk.current.copy(alpha = 0.6f),
                        fontSize = 13.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Row(
                        Modifier
                            .clip(CircleShape)
                            .background(LocalInk.current.copy(alpha = 0.10f))
                            .clickable { choosingWorkApps = true }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.Edit, null, tint = LocalInk.current, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Choose apps", color = LocalInk.current, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            val showScroller = letterIndex.size > 5
            LazyVerticalGrid(
                columns = GridCells.Fixed(if (minimal) 1 else DeviceLayout.drawerColumns(LocalConfiguration.current.screenWidthDp)),
                state = grid,
                contentPadding = PaddingValues(start = 12.dp, end = if (showScroller) 30.dp else 12.dp, bottom = 32.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(pullToClose)
                    .navigationBarsPadding(),
            ) {
                if (answer != null) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "answer") {
                        AnswerCard(query = query, answer = answer)
                    }
                }
                commands.forEachIndexed { ci, cmd ->
                    item(span = { GridItemSpan(maxLineSpan) }, key = "cmd-$ci-${cmd.title}") {
                        ResultRow(cmd.icon, cmd.title, cmd.subtitle ?: "Do it") {
                            Feedback.play(view, Feel.Success)
                            close()
                            cmd.run(context)
                        }
                    }
                }
                if (settings.clipboardHistory && query.trim().length >= 3 && listOf("clipboard", "copied", "paste", "clips").any {
                        it.startsWith(query.trim().lowercase()) || query.trim().lowercase().startsWith(it)
                    }) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "clipboard") {
                        ResultRow(Icons.Outlined.ContentPaste, "Clipboard history", "Things you copied lately") {
                            close()
                            vm.showOverlay(LauncherViewModel.Overlay.Clipboard)
                        }
                    }
                }
                if (query.trim().length >= 3 && listOf("car mode", "driving", "car").any {
                        it.startsWith(query.trim().lowercase()) || query.trim().lowercase().startsWith(it)
                    }) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "car") {
                        ResultRow(Icons.Outlined.DirectionsCar, "Car mode", "Big buttons for the road") {
                            close()
                            vm.showOverlay(LauncherViewModel.Overlay.Car)
                        }
                    }
                }
                if (query.trim().length >= 4 && listOf("guest mode", "guest").any {
                        it.startsWith(query.trim().lowercase()) || query.trim().lowercase().startsWith(it)
                    }) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "guest") {
                        ResultRow(Icons.Outlined.PersonOutline, "Guest mode", "Hand over your phone safely") {
                            close()
                            vm.setGuest(true)
                        }
                    }
                }
                if (query.trim().length >= 3 && listOf("note", "notes", "memo", "jot").any {
                        it.startsWith(query.trim().lowercase()) || query.trim().lowercase().startsWith(it)
                    }) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "note") {
                        ResultRow(Icons.Outlined.Edit, "New note", "Saved on your Today page") {
                            close()
                            vm.newNote()
                        }
                    }
                }
                if (query.trim().length >= 3 && listOf("compass", "north", "direction", "heading", "level").any {
                        it.startsWith(query.trim().lowercase()) || query.trim().lowercase().startsWith(it)
                    }) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "compass") {
                        ResultRow(Icons.Outlined.Explore, "Compass", "Heading, true north and a bubble level") {
                            close()
                            vm.showOverlay(LauncherViewModel.Overlay.Compass)
                        }
                    }
                }
                if (query.trim().length >= 3 && listOf("emoji", "battery", "status bar", "notch").any {
                        it.startsWith(query.trim().lowercase()) || query.trim().lowercase().startsWith(it)
                    }) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "emoji-battery") {
                        ResultRow(Icons.Outlined.BatteryChargingFull, "Emoji battery", "Fun battery and status bar") {
                            close()
                            vm.showOverlay(LauncherViewModel.Overlay.EmojiBattery)
                        }
                    }
                }
                if (query.trim().length >= 3 && listOf("radar", "flight", "plane", "aircraft", "airplane").any {
                        it.startsWith(query.trim().lowercase()) || query.trim().lowercase().startsWith(it)
                    }) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "radar") {
                        ResultRow(Icons.Outlined.Flight, "Flight radar", "Live planes around you") {
                            close()
                            vm.showOverlay(LauncherViewModel.Overlay.Radar)
                        }
                    }
                }
                if (showGroups) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "groups") {
                        GroupChips(groups, group) { group = it }
                    }
                }
                if (showSuggestions && !minimal) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "suggested") {
                        Row(Modifier.fillMaxWidth()) {
                            suggested.forEach { app ->
                                Box(Modifier.weight(1f)) {
                                    DrawerAppIcon(app, vm, drag, dockKeys, onLaunch, close, onDrop)
                                }
                            }
                            repeat(5 - suggested.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                    if (recent.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "recent-h") {
                            Text(
                                "New this week",
                                color = LocalInk.current.copy(alpha = 0.6f), fontSize = 13.sp, fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(start = 14.dp, top = 6.dp, bottom = 2.dp),
                            )
                        }
                        item(span = { GridItemSpan(maxLineSpan) }, key = "recent") {
                            Row(Modifier.fillMaxWidth()) {
                                recent.take(5).forEach { app ->
                                    Box(Modifier.weight(1f)) { DrawerAppIcon(app, vm, drag, dockKeys, onLaunch, close, onDrop) }
                                }
                                repeat(5 - recent.take(5).size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                    item(span = { GridItemSpan(maxLineSpan) }, key = "divider") {
                        Box(
                            Modifier
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(LocalInk.current.copy(alpha = 0.12f)),
                        )
                    }
                }
                itemsIndexed(filtered, key = { _, app -> app.key }) { i, app ->
                    Box(Modifier.entrance(i, openedAt)) {
                        if (minimal) MinimalAppRow(app, vm, dockKeys, onLaunch, fontSize = 22.sp)
                        else DrawerAppIcon(app, vm, drag, dockKeys, onLaunch, close, onDrop)
                    }
                }
                if (query.isNotBlank()) {
                    if (contactHits.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "contacts-h") { ResultHeader("Contacts") }
                        items(contactHits, key = { "c-" + it.lookupUri }, span = { GridItemSpan(maxLineSpan) }) { c ->
                            ContactRow(c)
                        }
                    } else if (!contactsGranted && !settings.contactsPromptDone && query.trim().length >= 2) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "contacts-ask") {
                            ResultRow(Icons.Outlined.Person, "Search your contacts too", "Tap to allow", onDismiss = {
                                vm.updateSettings { it.copy(contactsPromptDone = true) }
                            }) { contactsPermission.launch(Manifest.permission.READ_CONTACTS) }
                        }
                    }
                    if (settingsHits.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "settings-h") { ResultHeader("Settings") }
                        items(settingsHits, key = { "s-" + it.label }, span = { GridItemSpan(maxLineSpan) }) { p ->
                            ResultRow(Icons.Outlined.Settings, p.label, "Phone settings") { openSettingsPage(context, p) }
                        }
                    }
                    if (eventHits.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "events-h") { ResultHeader("Calendar") }
                        items(eventHits, key = { "e-${it.eventId}-${it.begin}-${it.end}" }, span = { GridItemSpan(maxLineSpan) }) { m ->
                            ResultRow(Icons.Outlined.Event, m.title, eventWhen(m, context)) { vm.calendar.openEvent(m) }
                        }
                    }
                    if (mediaHits.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "media-h") { ResultHeader("Photos, videos & music") }
                        items(mediaHits, key = { "m-" + it.uri }, span = { GridItemSpan(maxLineSpan) }) { m ->
                            ResultRow(
                                when {
                                    m.kind.startsWith("Photo") -> Icons.Outlined.Image
                                    m.kind.startsWith("Video") -> Icons.Outlined.Movie
                                    else -> Icons.Outlined.MusicNote
                                },
                                m.name, m.kind,
                            ) { openMedia(context, m) }
                        }
                    } else if (settings.searchMedia && !mediaGranted && query.trim().length >= 2) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "media-ask") {
                            ResultRow(Icons.Outlined.Image, "Search your photos, videos and music too", "Tap to allow", onDismiss = {
                                vm.updateSettings { it.copy(searchMedia = false) }
                            }) { mediaPermission.launch(mediaPermissions()) }
                        }
                    }
                    item(span = { GridItemSpan(maxLineSpan) }, key = "web-h") { ResultHeader("Web") }
                    item(span = { GridItemSpan(maxLineSpan) }, key = "web") {
                        ResultRow(Icons.Filled.Search, "Search the web for \u201C${query.trim()}\u201D", null) {
                            context.startSafely(Intent(Intent.ACTION_WEB_SEARCH).putExtra(android.app.SearchManager.QUERY, query.trim()))
                        }
                    }
                    items(webHits, key = { "w-$it" }, span = { GridItemSpan(maxLineSpan) }) { w ->
                        ResultRow(Icons.Outlined.TravelExplore, w, null) {
                            context.startSafely(Intent(Intent.ACTION_WEB_SEARCH).putExtra(android.app.SearchManager.QUERY, w))
                        }
                    }
                    item(span = { GridItemSpan(maxLineSpan) }, key = "play") {
                        ResultRow(Icons.Outlined.Shop, "Search Play Store for \u201C${query.trim()}\u201D", null) {
                            val q = Uri.encode(query.trim())
                            if (!context.tryStart(Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=$q&c=apps")))) {
                                context.startSafely(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/search?q=$q&c=apps")))
                            }
                        }
                    }
                }
                if (showTabs && workTab && filtered.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "work-empty") {
                        Text(
                            "Tap Choose apps, or long-press any app and pick Add to Work tab.",
                            color = LocalInk.current.copy(alpha = 0.6f),
                            fontSize = 14.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 24.dp),
                        )
                    }
                }
            }

            if (showTabs && workTab && hasProfile && !paused) {
                Row(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(end = 36.dp, bottom = 16.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .clickable { vm.setWorkPaused(true) }
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.WorkOff, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Pause work apps", color = MaterialTheme.colorScheme.onPrimaryContainer, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
            }

            if (showScroller) {
                FastScroller(
                    letters = letterIndex.keys.toList(),
                    onSelect = { letter -> letterIndex[letter]?.let { scope.launch { grid.scrollToItem(it) } } },
                    modifier = Modifier.align(Alignment.CenterEnd).padding(end = 4.dp),
                )
            }
        }
    }

    if (choosingWorkApps) {
        BackHandler { choosingWorkApps = false }
        OnSurface {
            WorkAppsPicker(
                apps = apps.filter { !it.isWork },
                selected = workKeys,
                onToggle = { app, on -> vm.setWorkApp(app.key, on) },
                onDone = { choosingWorkApps = false },
            )
        }
    }
}

/** Checklist of your apps: tick the ones that belong on the Work tab. */
@Composable
private fun WorkAppsPicker(
    apps: List<AppEntry>,
    selected: Set<String>,
    onToggle: (AppEntry, Boolean) -> Unit,
    onDone: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val shown = remember(apps, query) { searchApps(apps, query) }
    Column(
        Modifier
            .fillMaxSize()
            .swallowTouches()
            .background(LocalThemeSurface.current.copy(alpha = 0.98f))
            .statusBarsPadding()
            .imePadding(),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Work tab apps", color = LocalInk.current, fontSize = 22.sp, fontWeight = FontWeight.Medium)
                Text("${selected.count { k -> apps.any { it.key == k } }} selected", color = LocalInk.current.copy(alpha = 0.6f), fontSize = 13.sp)
            }
            Text(
                "Done",
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .clickable(onClick = onDone)
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            )
        }
        TextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search apps") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            shape = CircleShape,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = LocalInk.current.copy(alpha = 0.10f),
                unfocusedContainerColor = LocalInk.current.copy(alpha = 0.10f),
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                focusedTextColor = LocalInk.current,
                unfocusedTextColor = LocalInk.current,
            ),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
        )
        LazyColumn(
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 32.dp),
            modifier = Modifier.weight(1f).navigationBarsPadding(),
        ) {
            items(shown, key = { "work-pick-" + it.key }) { app ->
                val on = app.key in selected
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onToggle(app, !on) }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppImage(app, 40.dp)
                    Spacer(Modifier.width(14.dp))
                    Text(app.label, color = LocalInk.current, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    Checkbox(checked = on, onCheckedChange = { onToggle(app, it) })
                }
            }
        }
    }
}

@Composable
private fun DrawerAppIcon(
    app: AppEntry,
    vm: LauncherViewModel,
    drag: DragController,
    dockKeys: List<String>,
    onLaunch: (AppEntry) -> Unit,
    close: () -> Unit,
    onDrop: () -> Unit,
) {
    val context = LocalContext.current
    val inDock = app.key in dockKeys
    val onWorkTab = app.isWork || app.key in LocalSettings.current.workApps
    LauncherIcon(
        app = app,
        label = if (app.showLabel) app.label else "",
        drag = drag,
        payload = DragPayload.FromDrawer(app.key),
        onTap = { onLaunch(app) },
        menu = listOf(
            MenuAction("Add to home screen") { vm.addToHome(app) },
            MenuAction(
                if (inDock) "Remove from dock" else "Add to dock",
                enabled = inDock || dockKeys.size < MAX_DOCK,
            ) { vm.toggleDock(app.key) },
            MenuAction(if (onWorkTab) "Remove from Work tab" else "Add to Work tab", enabled = !app.isWork) {
                vm.setWorkApp(app.key, !onWorkTab)
            },
            MenuAction("Customize") { vm.customizeApp(app) },
            MenuAction("Hide app") { vm.hideApp(app) },
            MenuAction("App info") { vm.openAppInfo(app) },
            MenuAction("Uninstall") {
                context.startSafely(Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.packageName}")))
            },
        ),
        onDragStarted = close,
        onDrop = onDrop,
        modifier = Modifier.fillMaxWidth(),
    ) { AppImage(app) }
}

@Composable
private fun ProfileTabs(workTab: Boolean, onSelect: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 10.dp)
            .clip(CircleShape)
            .background(LocalInk.current.copy(alpha = 0.08f))
            .padding(4.dp),
    ) {
        TabPill("Personal", Icons.Outlined.Person, selected = !workTab, Modifier.weight(1f)) { onSelect(false) }
        TabPill("Work", Icons.Outlined.Work, selected = workTab, Modifier.weight(1f)) { onSelect(true) }
    }
}

@Composable
private fun TabPill(label: String, icon: ImageVector, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val bg = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
    val fg = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else LocalInk.current.copy(alpha = 0.75f)
    Row(
        modifier
            .height(40.dp)
            .clip(CircleShape)
            .background(bg)
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = fg, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = fg, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun PausedBanner(onTurnOn: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(LocalInk.current.copy(alpha = 0.08f))
            .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.WorkOff, null, tint = LocalInk.current.copy(alpha = 0.8f))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Work apps are paused", color = LocalInk.current, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text("You won't get work notifications", color = LocalInk.current.copy(alpha = 0.6f), fontSize = 13.sp)
        }
        Text(
            "Turn on",
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
                .clickable(onClick = onTurnOn)
                .padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}

/** A–Z rail: touch or slide to jump, with a letter bubble and a haptic tick per letter. */
@Composable
private fun FastScroller(letters: List<String>, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    val view = LocalView.current
    var active by remember { mutableStateOf<String?>(null) }
    var heightPx by remember { mutableIntStateOf(1) }
    var fingerY by remember { mutableFloatStateOf(0f) }
    val currentLetters by rememberUpdatedState(letters)
    val currentOnSelect by rememberUpdatedState(onSelect)

    fun pick(y: Float) {
        fingerY = y.coerceIn(0f, heightPx.toFloat())
        val list = currentLetters
        if (list.isEmpty()) return
        val letter = list[((y / heightPx) * list.size).toInt().coerceIn(0, list.lastIndex)]
        if (letter != active) {
            active = letter
            view.tick()
            currentOnSelect(letter)
        }
    }

    Box(modifier) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .width(24.dp)
                .clip(CircleShape)
                .background(if (active != null) LocalInk.current.copy(alpha = 0.12f) else Color.Transparent)
                .padding(vertical = 6.dp)
                .onSizeChanged { heightPx = it.height.coerceAtLeast(1) }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        pick(down.position.y)
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull() ?: break
                            if (!change.pressed) break
                            change.consume()
                            pick(change.position.y)
                        }
                        active = null
                    }
                },
        ) {
            letters.forEach { letter ->
                Text(
                    letter,
                    color = if (letter == active) MaterialTheme.colorScheme.primary else LocalInk.current.copy(alpha = 0.6f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(vertical = 1.dp),
                )
            }
        }
        active?.let { letter ->
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset { IntOffset((-80).dp.roundToPx(), (fingerY - 36.dp.toPx()).roundToInt()) }
                    .size(72.dp)
                    .shadow(12.dp, RoundedCornerShape(topStartPercent = 50, bottomStartPercent = 50, topEndPercent = 50, bottomEndPercent = 12))
                    .clip(RoundedCornerShape(topStartPercent = 50, bottomStartPercent = 50, topEndPercent = 50, bottomEndPercent = 12))
                    .background(
                        Brush.linearGradient(
                            listOf(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)),
                        ),
                    ),
            ) {
                Text(letter, color = MaterialTheme.colorScheme.onPrimaryContainer, fontSize = 28.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

private fun AppEntry.sectionLetter(): String {
    val c = label.trim().firstOrNull()?.uppercaseChar() ?: return "#"
    return if (c.isLetter()) c.toString() else "#"
}

/**
 * Ranked search: name starts with it > a word starts with it > initials ("gm" → Google Maps) > anywhere.
 * Accents are ignored ("cafe" finds "Café"). Alphabetical order is kept within each rank.
 */
internal fun searchApps(apps: List<AppEntry>, query: String): List<AppEntry> {
    val q = query.trim().normalizeForSearch()
    if (q.isEmpty()) return apps
    return apps.mapNotNull { app ->
        val label = app.label.normalizeForSearch()
        val words = label.split(' ', '-', '_', '.', ':').filter { it.isNotEmpty() }
        val rank = when {
            label.startsWith(q) -> 0
            words.any { it.startsWith(q) } -> 1
            q.length >= 2 && words.joinToString("") { it.take(1) }.startsWith(q) -> 2
            label.contains(q) -> 3
            else -> return@mapNotNull null
        }
        rank to app
    }.sortedBy { it.first }.map { it.second }
}

private fun String.normalizeForSearch(): String =
    java.text.Normalizer.normalize(this, java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
        .lowercase()

fun Context.startSafely(intent: Intent) {
    runCatching { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

/** Like [startSafely], but says whether anything opened. */
fun Context.tryStart(intent: Intent): Boolean =
    runCatching { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess


internal fun View.tick() {
    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
}

private fun View.confirm() {
    performHapticFeedback(
        if (android.os.Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY,
    )
}



/**
 * Frosted-glass surface for the dock and search bar: a soft light-to-clear fill, a hairline
 * rim that catches the light on top, and a faint shadow so it floats above the wallpaper.
 */
private fun Modifier.glass(shape: androidx.compose.ui.graphics.Shape, highlight: Boolean = false): Modifier = this
    .shadow(elevation = 10.dp, shape = shape, ambientColor = Color.Black.copy(alpha = 0.25f), spotColor = Color.Black.copy(alpha = 0.35f))
    .clip(shape)
    .background(
        Brush.verticalGradient(
            if (highlight) listOf(Color.White.copy(alpha = 0.34f), Color.White.copy(alpha = 0.22f))
            else listOf(Color.White.copy(alpha = 0.20f), Color.White.copy(alpha = 0.09f)),
        ),
    )
    .border(
        width = 1.dp,
        brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.38f), Color.White.copy(alpha = 0.06f))),
        shape = shape,
    )
    // A thin lit edge along the top, like light catching real glass.
    .drawWithContent {
        drawContent()
        drawLine(
            Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.55f), Color.Transparent)),
            start = androidx.compose.ui.geometry.Offset(size.width * 0.12f, 1.2f),
            end = androidx.compose.ui.geometry.Offset(size.width * 0.88f, 1.2f),
            strokeWidth = 1.5f,
        )
    }


/**
 * Ripple-in for drawer items: each one fades up and settles a few milliseconds after the one
 * before it, but only right after the drawer opens (items scrolled into view later just appear).
 */
@Composable
private fun Modifier.entrance(index: Int, openedAt: Long): Modifier {
    // Smooth mode skips the ripple-in, so the drawer opens instantly on slower phones.
    if (LocalSettings.current.smoothMode) return this
    val fresh = remember { System.currentTimeMillis() - openedAt < 350 }
    if (!fresh) return this
    val progress = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(minOf(index, 25) * 12L)
        progress.animateTo(1f, spring(dampingRatio = 0.82f, stiffness = 320f))
    }
    return this.graphicsLayer {
        val p = progress.value
        alpha = p.coerceIn(0f, 1f)
        translationY = (1f - p) * 22.dp.toPx()
        val s = 0.94f + 0.06f * p
        scaleX = s
        scaleY = s
    }
}
