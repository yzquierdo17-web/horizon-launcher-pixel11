package com.horizon.launcher

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.HapticFeedbackConstants
import android.view.Surface
import android.view.WindowManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** What the phone's sensors say: where it points, how it's tilted, and how sure it is. */
private data class CompassReading(
    /** Degrees from magnetic north, 0–360. */
    val azimuth: Float,
    /** Front-to-back tilt, degrees. */
    val pitch: Float,
    /** Side-to-side tilt, degrees. */
    val roll: Float,
    /** SensorManager.SENSOR_STATUS_* */
    val accuracy: Int,
)

/**
 * Compass: live heading with a smooth dial, true or magnetic north, a bubble level, a heading
 * you can lock onto, and a little tick as you pass N, E, S and W.
 */
@Composable
fun CompassScreen(vm: LauncherViewModel, onClose: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val primary = MaterialTheme.colorScheme.primary
    var reading by remember { mutableStateOf<CompassReading?>(null) }
    var noSensor by remember { mutableStateOf(false) }
    var trueNorth by remember { mutableStateOf(true) }
    var declination by remember { mutableFloatStateOf(0f) }
    var place by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var locked by remember { mutableStateOf<Float?>(null) }
    var lastCardinal by remember { mutableIntStateOf(-1) }
    // Bumped by Reset: the sensors start over (fresh smoothing, fresh calibration state).
    var restart by remember { mutableIntStateOf(0) }

    // Magnetic → true north needs your rough position (same one the weather uses).
    LaunchedEffect(Unit) {
        val c = runCatching { vm.weatherRepo.coordinates(vm.settings.value.weatherCity) }.getOrNull()
        if (c != null) {
            place = c.first to c.second
            declination = GeomagneticField(c.first.toFloat(), c.second.toFloat(), 0f, System.currentTimeMillis()).declination
        }
    }

    // Keep the screen on while the compass is open.
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    DisposableEffect(restart) {
        val sm = context.getSystemService(SensorManager::class.java)
        val rotation = sm?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accel = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val mag = sm?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        if (sm == null || (rotation == null && (accel == null || mag == null))) {
            noSensor = true
            return@DisposableEffect onDispose { }
        }
        val gravity = FloatArray(3)
        val geo = FloatArray(3)
        var haveG = false
        var haveM = false
        var accuracy = SensorManager.SENSOR_STATUS_ACCURACY_HIGH
        var smooth = Float.NaN
        val r = FloatArray(9)
        val remapped = FloatArray(9)
        val angles = FloatArray(3)

        fun publish() {
            // Hold the phone any way up: follow the screen's rotation (tablets in landscape).
            val disp = runCatching {
                @Suppress("DEPRECATION")
                (context.getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay.rotation
            }.getOrDefault(Surface.ROTATION_0)
            val (ax, ay) = when (disp) {
                Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
            }
            SensorManager.remapCoordinateSystem(r, ax, ay, remapped)
            SensorManager.getOrientation(remapped, angles)
            val raw = ((Math.toDegrees(angles[0].toDouble()).toFloat() + 360f) % 360f)
            // Smooth it, taking the short way round past north.
            smooth = if (smooth.isNaN()) raw else {
                var d = raw - smooth
                if (d > 180) d -= 360
                if (d < -180) d += 360
                (smooth + d * 0.15f + 360f) % 360f
            }
            reading = CompassReading(
                azimuth = smooth,
                pitch = Math.toDegrees(angles[1].toDouble()).toFloat(),
                roll = Math.toDegrees(angles[2].toDouble()).toFloat(),
                accuracy = accuracy,
            )
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                when (e.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(r, e.values)
                        publish()
                    }
                    Sensor.TYPE_ACCELEROMETER -> {
                        for (i in 0..2) gravity[i] = gravity[i] * 0.8f + e.values[i] * 0.2f
                        haveG = true
                    }
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        for (i in 0..2) geo[i] = geo[i] * 0.8f + e.values[i] * 0.2f
                        haveM = true
                        if (rotation == null && haveG && haveM && SensorManager.getRotationMatrix(r, null, gravity, geo)) publish()
                    }
                }
            }

            override fun onAccuracyChanged(s: Sensor, a: Int) {
                if (s.type == Sensor.TYPE_MAGNETIC_FIELD || s.type == Sensor.TYPE_ROTATION_VECTOR) accuracy = a
            }
        }
        rotation?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_GAME) }
        accel?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_GAME) }
        mag?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_GAME) }
        onDispose { sm.unregisterListener(listener) }
    }

    val rd = reading
    val heading = rd?.let { ((it.azimuth + if (trueNorth) declination else 0f) + 360f) % 360f } ?: 0f
    // A small tick each time you pass N, E, S or W.
    val cardinal = ((heading + 45f) / 90f).toInt() % 4
    LaunchedEffect(cardinal) {
        if (rd != null && lastCardinal != -1 && lastCardinal != cardinal) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        lastCardinal = cardinal
    }

    Box(Modifier.fillMaxSize().swallowTouches().background(LocalThemeSurface.current.copy(alpha = 0.98f))) {
        Column(
            Modifier.readableWidth().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.AutoMirrored.Outlined.ArrowBack, "Back", tint = LocalInk.current,
                    modifier = Modifier.clip(CircleShape).clickable(onClick = onClose).padding(8.dp).size(24.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text("Compass", color = LocalInk.current, fontSize = 24.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            }

            if (noSensor) {
                Spacer(Modifier.height(40.dp))
                Text("This device doesn't have a compass sensor.", color = LocalInk.current.copy(alpha = 0.7f), fontSize = 16.sp)
                return@Column
            }

            Spacer(Modifier.height(16.dp))
            Text(
                "${heading.roundToInt() % 360}°",
                color = LocalInk.current, fontSize = 64.sp, fontWeight = FontWeight.Light,
            )
            Text(
                directionName(heading),
                color = primary, fontSize = 20.sp, fontWeight = FontWeight.Medium,
            )
            locked?.let { target ->
                var off = heading - target
                if (off > 180) off -= 360
                if (off < -180) off += 360
                val onTrack = abs(off) < 3
                Text(
                    if (onTrack) "On course · ${target.roundToInt()}°"
                    else "${abs(off).roundToInt()}° ${if (off > 0) "left" else "right"} to ${target.roundToInt()}°",
                    color = if (onTrack) Color(0xFF4CD964) else LocalInk.current.copy(alpha = 0.75f),
                    fontSize = 15.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            Spacer(Modifier.height(20.dp))
            CompassDial(heading, locked, primary, Modifier.fillMaxWidth().widthIn(max = 420.dp).aspectRatio(1f))

            if (rd != null && rd.accuracy <= SensorManager.SENSOR_STATUS_ACCURACY_LOW) {
                Spacer(Modifier.height(14.dp))
                Text(
                    "Needs calibrating: wave your phone in a figure 8 a few times, away from metal and magnets.",
                    color = Color(0xFFFFB300), fontSize = 14.sp,
                    modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(Color(0xFFFFB300).copy(alpha = 0.12f)).padding(12.dp),
                )
            }

            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Pill(if (locked == null) "Lock this heading" else "Unlock", locked != null) {
                    locked = if (locked == null) heading else null
                }
                Pill(if (trueNorth) "True north" else "Magnetic north", trueNorth) { trueNorth = !trueNorth }
            }
            Spacer(Modifier.height(10.dp))
            Pill("Reset", false) {
                locked = null
                trueNorth = true
                reading = null
                lastCardinal = -1
                restart++
                view.performHapticFeedback(if (android.os.Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.LONG_PRESS)
            }

            Spacer(Modifier.height(22.dp))
            rd?.let { Level(it.pitch, it.roll, primary) }

            Spacer(Modifier.height(16.dp))
            place?.let { (la, lo) ->
                Text(
                    String.format(Locale.US, "%.3f° %s, %.3f° %s", abs(la), if (la >= 0) "N" else "S", abs(lo), if (lo >= 0) "E" else "W") +
                        if (trueNorth && abs(declination) > 0.1f) String.format(Locale.US, " · %.1f° %s declination", abs(declination), if (declination >= 0) "E" else "W") else "",
                    color = LocalInk.current.copy(alpha = 0.55f), fontSize = 13.sp,
                )
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}

private fun directionName(deg: Float): String {
    val names = listOf("North", "Northeast", "East", "Southeast", "South", "Southwest", "West", "Northwest")
    return names[((deg + 22.5f) / 45f).toInt() % 8]
}

@Composable
private fun Pill(label: String, on: Boolean, onClick: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    Text(
        label,
        color = if (on) MaterialTheme.colorScheme.onPrimary else LocalInk.current.copy(alpha = 0.85f),
        fontSize = 14.sp, fontWeight = FontWeight.Medium,
        modifier = Modifier.clip(CircleShape).background(if (on) primary else LocalInk.current.copy(alpha = 0.08f))
            .clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
    )
}

/** The rose turns so north always points north; the red pointer at the top is where you face. */
@Composable
private fun CompassDial(heading: Float, locked: Float?, accent: Color, modifier: Modifier) {
    val ink = LocalInk.current
    val measurer = rememberTextMeasurer()
    Canvas(modifier) {
        val c = Offset(size.width / 2, size.height / 2)
        val r = size.minDimension / 2 * 0.92f
        drawCircle(ink.copy(alpha = 0.05f), r, c)
        drawCircle(ink.copy(alpha = 0.18f), r, c, style = Stroke(1.5.dp.toPx()))
        rotate(-heading, c) {
            // Ticks every 5°, longer every 30°
            for (d in 0 until 360 step 5) {
                val major = d % 30 == 0
                val len = if (major) r * 0.1f else r * 0.05f
                val a = Math.toRadians(d.toDouble())
                val o = Offset(c.x + r * sin(a).toFloat(), c.y - r * cos(a).toFloat())
                val i = Offset(c.x + (r - len) * sin(a).toFloat(), c.y - (r - len) * cos(a).toFloat())
                drawLine(ink.copy(alpha = if (major) 0.7f else 0.3f), i, o, (if (major) 2 else 1).dp.toPx())
            }
            // Letters and numbers
            val letters = mapOf(0 to "N", 90 to "E", 180 to "S", 270 to "W")
            for (d in 0 until 360 step 30) {
                val label = letters[d] ?: d.toString()
                val big = d in letters
                val style = TextStyle(
                    color = if (d == 0) Color(0xFFFF453A) else ink.copy(alpha = if (big) 0.95f else 0.55f),
                    fontSize = if (big) 22.sp else 12.sp,
                    fontWeight = if (big) FontWeight.SemiBold else FontWeight.Normal,
                )
                val l = measurer.measure(label, style)
                val a = Math.toRadians(d.toDouble())
                val rr = r * (if (big) 0.74f else 0.78f)
                val p = Offset(c.x + rr * sin(a).toFloat(), c.y - rr * cos(a).toFloat())
                rotate(d.toFloat(), p) { drawText(l, topLeft = Offset(p.x - l.size.width / 2f, p.y - l.size.height / 2f)) }
            }
            // Locked heading marker
            locked?.let { t ->
                val a = Math.toRadians(t.toDouble())
                val p = Offset(c.x + (r + 2.dp.toPx()) * sin(a).toFloat(), c.y - (r + 2.dp.toPx()) * cos(a).toFloat())
                drawCircle(accent, 6.dp.toPx(), p)
            }
            // Needle: red to north, light to south
            val n = Path().apply {
                moveTo(c.x, c.y - r * 0.52f); lineTo(c.x + r * 0.06f, c.y); lineTo(c.x - r * 0.06f, c.y); close()
            }
            val s = Path().apply {
                moveTo(c.x, c.y + r * 0.52f); lineTo(c.x + r * 0.06f, c.y); lineTo(c.x - r * 0.06f, c.y); close()
            }
            drawPath(n, Color(0xFFFF453A))
            drawPath(s, ink.copy(alpha = 0.35f))
        }
        drawCircle(ink, r * 0.04f, c)
        // Where you're facing: fixed at the top.
        val tri = Path().apply {
            moveTo(c.x, c.y - r - 2.dp.toPx())
            lineTo(c.x - 9.dp.toPx(), c.y - r - 16.dp.toPx())
            lineTo(c.x + 9.dp.toPx(), c.y - r - 16.dp.toPx())
            close()
        }
        drawPath(tri, accent)
    }
}

/** Bubble level: the dot sits in the middle when the phone is flat. */
@Composable
private fun Level(pitch: Float, roll: Float, accent: Color) {
    val ink = LocalInk.current
    val flat = abs(pitch) < 2 && abs(roll) < 2
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(64.dp)) {
            val c = Offset(size.width / 2, size.height / 2)
            val r = size.minDimension / 2
            drawCircle(ink.copy(alpha = 0.2f), r, c, style = Stroke(1.5.dp.toPx()))
            drawCircle(ink.copy(alpha = 0.2f), r * 0.3f, c, style = Stroke(1.dp.toPx()))
            val k = r / 30f
            val x = (roll * k).coerceIn(-r * 0.8f, r * 0.8f)
            val y = (-pitch * k).coerceIn(-r * 0.8f, r * 0.8f)
            drawCircle(if (flat) Color(0xFF4CD964) else accent, r * 0.18f, Offset(c.x + x, c.y + y))
        }
        Spacer(Modifier.width(14.dp))
        Column {
            Text(if (flat) "Level" else "Tilt", color = LocalInk.current, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text(
                "${abs(pitch).roundToInt()}° front-back · ${abs(roll).roundToInt()}° side",
                color = LocalInk.current.copy(alpha = 0.6f), fontSize = 13.sp,
            )
        }
    }
}
