package com.horizon.launcher

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Off inside the app drawer, where many icons scroll at once. */
val LocalIconShadow = androidx.compose.runtime.staticCompositionLocalOf { true }

/** True when the 3D look is on (and smooth mode isn't asking for less). */
@Composable
fun depthOn(): Boolean = LocalSettings.current.let { it.depth3d && !it.smoothMode }

/**
 * Icons and cards lean toward your finger and sink a little when pressed, then spring back.
 * Watches touches without taking them, so taps, long-presses and drags work as before.
 */
@Composable
fun Modifier.pressDepth(strength: Float = 1f): Modifier {
    if (!depthOn()) return this
    val scope = rememberCoroutineScope()
    val press = remember { Animatable(0f) }
    var tiltX by remember { mutableFloatStateOf(0f) }
    var tiltY by remember { mutableFloatStateOf(0f) }
    return this
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val w = size.width.toFloat().coerceAtLeast(1f)
                val h = size.height.toFloat().coerceAtLeast(1f)
                // Lean toward where you pressed: up to ~14° at the edges.
                tiltY = ((down.position.x / w) - 0.5f) * 28f * strength
                tiltX = -((down.position.y / h) - 0.5f) * 28f * strength
                scope.launch { press.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = 900f)) }
                do {
                    val e = awaitPointerEvent(PointerEventPass.Initial)
                } while (e.changes.any { it.pressed })
                scope.launch { press.animateTo(0f, spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessMediumLow)) }
            }
        }
        .graphicsLayer {
            val p = press.value
            val s = 1f - 0.08f * p * strength
            scaleX = s
            scaleY = s
            rotationX = tiltX * p
            rotationY = tiltY * p
            cameraDistance = 10f * density
        }
}

/** A soft shadow under each icon and a glassy highlight across its top, in the icon's own shape. */
fun Modifier.iconDepth(enabled: Boolean): Modifier {
    if (!enabled) return this
    return this
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            // Light from above: a sheen on the top of the icon only (SrcAtop keeps it inside the icon).
            drawRect(
                Brush.verticalGradient(
                    0f to Color.White.copy(alpha = 0.30f),
                    0.45f to Color.White.copy(alpha = 0.06f),
                    0.46f to Color.Transparent,
                    1f to Color.Black.copy(alpha = 0.10f),
                ),
                blendMode = BlendMode.SrcAtop,
            )
        }
}

/** Raised card: soft shadow, light-to-dark fill and a thin lit edge on top. */
@Composable
fun Modifier.card3d(shape: Shape = RoundedCornerShape(24.dp), base: Float = 0.06f): Modifier {
    val ink = LocalInk.current
    if (!depthOn()) return this.clip(shape).background(ink.copy(alpha = base))
    return this
        .shadow(elevation = 6.dp, shape = shape, ambientColor = Color.Black.copy(alpha = 0.18f), spotColor = Color.Black.copy(alpha = 0.28f))
        .clip(shape)
        .background(Brush.verticalGradient(listOf(ink.copy(alpha = base * 1.6f), ink.copy(alpha = base * 0.7f))))
        .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.16f), Color.Transparent)), shape)
}

/** How the phone is tilted, smoothed, as -1..1 in each direction (for Living depth). */
@Stable
class TiltState {
    var x by mutableFloatStateOf(0f)
    var y by mutableFloatStateOf(0f)
}

/** Reads the motion sensor while the home screen is showing; stops when it isn't. */
@Composable
fun rememberTilt(active: Boolean): TiltState {
    val tilt = remember { TiltState() }
    val context = LocalContext.current
    DisposableEffect(active) {
        if (!active) {
            tilt.x = 0f; tilt.y = 0f
            return@DisposableEffect onDispose { }
        }
        val sm = context.getSystemService(SensorManager::class.java)
        val sensor = sm?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR) ?: sm?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        if (sm == null || sensor == null) return@DisposableEffect onDispose { }
        val r = FloatArray(9)
        val o = FloatArray(3)
        var basePitch = Float.NaN
        var baseRoll = Float.NaN
        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                SensorManager.getRotationMatrixFromVector(r, e.values)
                SensorManager.getOrientation(r, o)
                val pitch = o[1]
                val roll = o[2]
                // Whatever angle you hold it at is "level"; slowly follow so it never gets stuck.
                if (basePitch.isNaN()) { basePitch = pitch; baseRoll = roll }
                basePitch += (pitch - basePitch) * 0.01f
                baseRoll += (roll - baseRoll) * 0.01f
                val tx = ((roll - baseRoll) / 0.35f).coerceIn(-1f, 1f)
                val ty = ((pitch - basePitch) / 0.35f).coerceIn(-1f, 1f)
                tilt.x += (tx - tilt.x) * 0.15f
                tilt.y += (ty - tilt.y) * 0.15f
                if (abs(tilt.x) < 0.002f) tilt.x = 0f
                if (abs(tilt.y) < 0.002f) tilt.y = 0f
            }
            override fun onAccuracyChanged(s: Sensor, a: Int) {}
        }
        sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
        onDispose { sm.unregisterListener(listener) }
    }
    return tilt
}

/** Page-turn styles. */
enum class PageEffect(val id: String, val label: String) {
    Flat("flat", "Flat"),
    Depth("depth", "Depth"),
    Cube("cube", "Cube"),
    Carousel("carousel", "Carousel"),
    Flip("flip", "Flip");

    companion object {
        fun of(id: String) = entries.firstOrNull { it.id == id } ?: Depth
    }
}

/**
 * The 3D page turn. [offset] is how far this page is from the middle: 0 = centred,
 * -1 = one page to the right, 1 = one page to the left.
 */
fun Modifier.pageTurn(effect: PageEffect, offset: () -> Float): Modifier =
    if (effect == PageEffect.Flat) this else graphicsLayer {
        val o = offset().coerceIn(-1f, 1f)
        val a = abs(o)
        cameraDistance = 14f * density
        when (effect) {
            PageEffect.Depth -> {
                val s = 1f - 0.12f * a
                scaleX = s
                scaleY = s
                rotationY = -o * 18f
                alpha = 1f - 0.45f * a
            }
            PageEffect.Cube -> {
                transformOrigin = TransformOrigin(if (o < 0) 0f else 1f, 0.5f)
                rotationY = -o * 80f
                alpha = 1f - 0.25f * a
            }
            PageEffect.Carousel -> {
                val s = 1f - 0.18f * a
                scaleX = s
                scaleY = s
                rotationY = -o * 40f
                translationX = o * size.width * 0.18f
                alpha = 1f - 0.35f * a
            }
            PageEffect.Flip -> {
                rotationY = -o * 180f
                alpha = if (a > 0.5f) 0f else 1f
                translationX = o * size.width
            }
            PageEffect.Flat -> Unit
        }
    }
