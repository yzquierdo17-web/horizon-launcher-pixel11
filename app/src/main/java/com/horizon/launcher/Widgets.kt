package com.horizon.launcher

import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.key
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetProviderInfo
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.border
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val RESIZE_OPTIONS = listOf(2 to 1, 2 to 2, 3 to 2, 4 to 1, 4 to 2, 4 to 3, 5 to 2, 5 to 3)

@Composable
fun WidgetTile(
    item: HomeItem,
    vm: LauncherViewModel,
    drag: DragController,
    cellWidth: Dp,
    cellHeight: Dp,
    onDrop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val info = remember(item.widgetId) { vm.widgetManager.getAppWidgetInfo(item.widgetId) }
    var menuOpen by remember { mutableStateOf(false) }
    var resizeOpen by remember { mutableStateOf(false) }
    // Drag-the-corner resizing.
    var resizing by remember { mutableStateOf(false) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val currentItem by rememberUpdatedState(item)
    val dropped by rememberUpdatedState(onDrop)
    val payload = DragPayload.FromHome(item.id)
    val hidden = drag.payload == payload

    Box(
        modifier
            .alpha(if (hidden) 0.25f else 1f)
            .padding(4.dp)
            .onGloballyPositioned { origin = it.positionInRoot() }
            .launcherGestures(
                drag = drag,
                onTap = null, // taps go to the widget itself
                onLongPress = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    menuOpen = true
                },
                onDragStart = { local ->
                    menuOpen = false
                    val it0 = currentItem
                    val size = DpSize(cellWidth * it0.spanX, cellHeight * it0.spanY)
                    drag.start(DragPayload.FromHome(it0.id), origin + local, size, it0.spanX, it0.spanY) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(24.dp))
                                .background(LocalInk.current.copy(alpha = 0.22f)),
                        )
                    }
                },
                onDrag = { drag.move(it) },
                onDragEnd = { dropped() },
            ),
    ) {
        val ids = remember(item.widgetId, item.stack) { listOf(item.widgetId) + item.stack }
        val stackState = rememberPagerState { ids.size }
        if (ids.size == 1) {
            HostedWidget(vm, item.widgetId)
        } else {
            // A stack: swipe up and down to switch widgets; dots on the side show where you are.
            Box(Modifier.fillMaxSize()) {
                VerticalPager(
                    state = stackState,
                    beyondViewportPageCount = 1,
                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(24.dp)),
                ) { p -> HostedWidget(vm, ids[p]) }
                Column(
                    Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    ids.indices.forEach { i ->
                        Box(
                            Modifier
                                .size(width = 3.dp, height = if (i == stackState.currentPage) 12.dp else 5.dp)
                                .clip(CircleShape)
                                .background(LocalInk.current.copy(alpha = if (i == stackState.currentPage) 0.9f else 0.4f)),
                        )
                    }
                }
            }
        }

        val canResize = info != null && info.resizeMode != AppWidgetProviderInfo.RESIZE_NONE
        val shownId = ids.getOrElse(stackState.currentPage) { item.widgetId }
        val shownLabel = remember(shownId) {
            runCatching { vm.widgetManager.getAppWidgetInfo(shownId)?.loadLabel(vm.getApplication<android.app.Application>().packageManager) }.getOrNull()
        }
        if (resizing) ResizeFrame(item, cellWidth, cellHeight, onDone = { sx, sy ->
            resizing = false
            if (sx != item.spanX || sy != item.spanY) vm.resizeWidget(item.id, sx, sy)
        })
        ItemMenu(
            expanded = menuOpen,
            onDismiss = { menuOpen = false },
            actions = listOfNotNull(
                MenuAction("Add widget to stack") { vm.startAddingToStack(item.id) },
                if (ids.size > 1) MenuAction("Remove ${shownLabel ?: "this widget"} from stack") { vm.removeFromStack(item.id, shownId) } else null,
                if (canResize) MenuAction("Resize") { resizing = true } else null,
                if (canResize) MenuAction("Pick a size") { resizeOpen = true } else null,
                MenuAction(if (ids.size > 1) "Remove stack" else "Remove") { vm.removeItem(item.id) },
            ),
        )
        ItemMenu(
            expanded = resizeOpen,
            onDismiss = { resizeOpen = false },
            actions = RESIZE_OPTIONS.map { (sx, sy) ->
                MenuAction("$sx × $sy", enabled = !(sx == item.spanX && sy == item.spanY)) {
                    vm.resizeWidget(item.id, sx, sy)
                }
            },
        )
    }
}

private fun AppWidgetHostView.updateSizeCompat(widthDp: Float, heightDp: Float) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        updateAppWidgetSize(Bundle(), listOf(SizeF(widthDp, heightDp)))
    } else {
        @Suppress("DEPRECATION")
        updateAppWidgetSize(null, widthDp.toInt(), heightDp.toInt(), widthDp.toInt(), heightDp.toInt())
    }
}

@Composable
fun WidgetPicker(
    vm: LauncherViewModel,
    apps: List<AppEntry>,
    onPick: (AppWidgetProviderInfo) -> Unit,
    onClose: () -> Unit,
) {
    val providers = remember {
        runCatching { vm.widgetManager.installedProviders }.getOrDefault(emptyList())
    }
    val groups = remember(providers, apps) {
        providers
            .groupBy { it.provider.packageName }
            .map { (pkg, list) -> (apps.firstOrNull { it.packageName == pkg }?.label ?: pkg) to list }
            .sortedBy { it.first.lowercase() }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(LocalThemeSurface.current.copy(alpha = 0.97f))
            .swallowTouches()
            .statusBarsPadding(),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Widgets",
                color = LocalInk.current,
                fontSize = 24.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Close", tint = LocalInk.current)
            }
        }

        if (groups.isEmpty()) {
            Text(
                "No widgets found",
                color = LocalInk.current.copy(alpha = 0.7f),
                modifier = Modifier.padding(20.dp),
            )
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.navigationBarsPadding(),
        ) {
            // Two apps can share a name (two "Weather" apps), so keys include the position.
            groups.forEachIndexed { gi, (appLabel, list) ->
                item(key = "h-$gi-$appLabel") {
                    Text(
                        appLabel,
                        color = LocalInk.current.copy(alpha = 0.75f),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(top = 16.dp, bottom = 4.dp, start = 4.dp),
                    )
                }
                items(list, key = { "w-$gi-" + it.provider.flattenToString() + it.profile.hashCode() }) { info ->
                    WidgetRow(vm, info) { onPick(info) }
                }
            }
        }
    }
}

@Composable
private fun WidgetRow(vm: LauncherViewModel, info: AppWidgetProviderInfo, onClick: () -> Unit) {
    val context = LocalContext.current
    val preview by produceState<ImageBitmap?>(null, info) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val d = info.loadPreviewImage(context, 0) ?: info.loadIcon(context, 0)
                val w = d.intrinsicWidth.takeIf { it > 0 } ?: 256
                val h = d.intrinsicHeight.takeIf { it > 0 } ?: 256
                val scale = minOf(1f, 480f / maxOf(w, h))
                d.toBitmap((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1)).asImageBitmap()
            }.getOrNull()
        }
    }
    val label = remember(info) { runCatching { info.loadLabel(context.packageManager) }.getOrNull() ?: "Widget" }
    val (sx, sy) = vm.spansFor(info)

    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(LocalInk.current.copy(alpha = 0.07f))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(96.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(LocalInk.current.copy(alpha = 0.06f)),
            contentAlignment = Alignment.Center,
        ) {
            preview?.let {
                Image(bitmap = it, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(6.dp))
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(label, color = LocalInk.current, fontSize = 16.sp, maxLines = 2)
            Spacer(Modifier.height(2.dp))
            Text("$sx × $sy", color = LocalInk.current.copy(alpha = 0.6f), fontSize = 13.sp)
        }
    }
}


/** One app widget, sized so Android 12+ widgets pick the right layout. */
@Composable
private fun HostedWidget(vm: LauncherViewModel, widgetId: Int) {
    val info = remember(widgetId) { vm.widgetManager.getAppWidgetInfo(widgetId) }
    if (info == null) {
        Box(
            Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(24.dp))
                .background(LocalInk.current.copy(alpha = 0.1f)),
            contentAlignment = Alignment.Center,
        ) {
            Text("Widget unavailable", color = LocalInk.current.copy(alpha = 0.7f), fontSize = 12.sp)
        }
        return
    }
    BoxWithConstraints(Modifier.fillMaxSize().clip(RoundedCornerShape(24.dp))) {
        val w = maxWidth.value
        val h = maxHeight.value
        key(widgetId) {
            AndroidView(
                factory = { ctx ->
                    vm.widgetHost.createView(ctx, widgetId, info).apply { setPadding(0, 0, 0, 0) }
                },
                update = { view -> view.updateSizeCompat(w, h) },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}


/**
 * Resize by dragging the round handle at the corner: the outline snaps to whole cells and shows
 * the size. Let go to apply; tap the outline to cancel.
 */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.ResizeFrame(
    item: HomeItem,
    cellWidth: Dp,
    cellHeight: Dp,
    onDone: (Int, Int) -> Unit,
) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val primary = androidx.compose.material3.MaterialTheme.colorScheme.primary
    var dx by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    var dy by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    val cw = with(density) { cellWidth.toPx() }
    val ch = with(density) { cellHeight.toPx() }
    val sx = (item.spanX + kotlin.math.round(dx / cw).toInt()).coerceIn(1, GRID_COLS - item.x)
    val sy = (item.spanY + kotlin.math.round(dy / ch).toInt()).coerceIn(1, GRID_ROWS - item.y)
    val latest by rememberUpdatedState(sx to sy)
    val done by rememberUpdatedState(onDone)
    Box(
        Modifier
            .matchParentSize()
            .wrapContentSize(Alignment.TopStart, unbounded = true)
            .requiredSize(cellWidth * sx - 8.dp, cellHeight * sy - 8.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(primary.copy(alpha = 0.14f))
            .border(2.dp, primary, RoundedCornerShape(24.dp))
            .clickable { done(item.spanX, item.spanY) },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "$sx × $sy",
            color = androidx.compose.material3.MaterialTheme.colorScheme.onPrimary,
            fontSize = 14.sp,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
            modifier = Modifier.clip(CircleShape).background(primary).padding(horizontal = 12.dp, vertical = 6.dp),
        )
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .padding(6.dp)
                .size(30.dp)
                .clip(CircleShape)
                .background(primary)
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragEnd = { done(latest.first, latest.second); dx = 0f; dy = 0f },
                        onDragCancel = { dx = 0f; dy = 0f },
                    ) { change, amount ->
                        change.consume()
                        dx += amount.x
                        dy += amount.y
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.material3.Icon(
                androidx.compose.material.icons.Icons.Outlined.OpenInFull, "Resize",
                tint = androidx.compose.material3.MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}
