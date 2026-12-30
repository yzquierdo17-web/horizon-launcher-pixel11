package com.horizon.launcher

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.Looper
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle as JTextStyle
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// ---------- Live wallpaper ----------

/**
 * "Horizon Aurora": slow, glowing colour fields that drift on their own and lean with the
 * phone's tilt, to match Living depth. Pauses whenever it isn't on screen.
 */
class AuroraWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = AuroraEngine()

    inner class AuroraEngine : Engine(), SensorEventListener {
        private val handler = Handler(Looper.getMainLooper())
        private var visible = false
        private var tx = 0f
        private var ty = 0f
        private var start = System.currentTimeMillis()
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val sensors by lazy { getSystemService(SensorManager::class.java) }
        private val r = FloatArray(9)
        private val o = FloatArray(3)
        private var base = FloatArray(2) { Float.NaN }

        // Deep blue base with teal, violet and rose light.
        private val colors = intArrayOf(0xFF2EE6C9.toInt(), 0xFF7B5CFF.toInt(), 0xFFFF5C9A.toInt(), 0xFF3DA5FF.toInt())

        private val frame = object : Runnable {
            override fun run() {
                draw()
                if (visible) handler.postDelayed(this, 33)
            }
        }

        override fun onVisibilityChanged(v: Boolean) {
            visible = v
            handler.removeCallbacks(frame)
            if (v) {
                sensors?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)?.let {
                    sensors?.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
                }
                handler.post(frame)
            } else {
                sensors?.unregisterListener(this)
            }
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            visible = false
            handler.removeCallbacks(frame)
            sensors?.unregisterListener(this)
            super.onSurfaceDestroyed(holder)
        }

        override fun onSensorChanged(e: SensorEvent) {
            SensorManager.getRotationMatrixFromVector(r, e.values)
            SensorManager.getOrientation(r, o)
            if (base[0].isNaN()) { base[0] = o[1]; base[1] = o[2] }
            base[0] += (o[1] - base[0]) * 0.01f
            base[1] += (o[2] - base[1]) * 0.01f
            tx += (((o[2] - base[1]) / 0.4f).coerceIn(-1f, 1f) - tx) * 0.1f
            ty += (((o[1] - base[0]) / 0.4f).coerceIn(-1f, 1f) - ty) * 0.1f
        }

        override fun onAccuracyChanged(s: Sensor, a: Int) {}

        private fun draw() {
            val holder = surfaceHolder
            val c: Canvas = runCatching { holder.lockCanvas() }.getOrNull() ?: return
            try {
                val w = c.width.toFloat()
                val h = c.height.toFloat()
                c.drawColor(0xFF070B1E.toInt())
                val t = (System.currentTimeMillis() - start) / 1000f
                colors.forEachIndexed { i, col ->
                    val phase = i * 1.7f
                    val x = w * (0.5f + 0.32f * sin(t * 0.07f + phase)) - tx * w * 0.06f * (i + 1)
                    val y = h * (0.35f + 0.25f * cos(t * 0.05f + phase * 1.3f)) - ty * h * 0.04f * (i + 1)
                    val radius = w * (0.55f + 0.12f * sin(t * 0.11f + phase))
                    paint.shader = RadialGradient(x, y, radius, col and 0x00FFFFFF or (0x88 shl 24), 0x00000000, Shader.TileMode.CLAMP)
                    c.drawCircle(x, y, radius, paint)
                }
            } finally {
                runCatching { holder.unlockCanvasAndPost(c) }
            }
        }
    }
}

// ---------- Live weather over the wallpaper ----------

/** Rain, snow or soft sun rays drawn over the wallpaper, behind your icons. */
@Composable
fun LiveWeatherLayer(weather: Weather?, modifier: Modifier = Modifier, running: Boolean = true) {
    val w = weather ?: return
    val kind = when (w.code) {
        in 51..67, in 80..82 -> "rain"
        in 95..99 -> "storm"
        in 71..77, 85, 86 -> "snow"
        0, 1 -> if (w.isDay) "sun" else "stars"
        45, 48 -> "fog"
        else -> return
    }
    var t by remember { mutableLongStateOf(0L) }
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(kind, running) {
        if (!running) return@LaunchedEffect
        val power = context.getSystemService(android.os.PowerManager::class.java)
        val start = System.currentTimeMillis() - t
        // ~30 fps is plenty for drifting particles and halves the work; stop in Battery Saver.
        while (true) {
            withFrameMillis { t = System.currentTimeMillis() - start }
            if (power?.isPowerSaveMode == true) break
            kotlinx.coroutines.delay(28)
        }
    }
    // Fixed random-looking drops, so nothing is allocated each frame.
    val seeds = remember { List(70) { i -> ((i * 7919) % 1000) / 1000f to ((i * 104729) % 1000) / 1000f } }
    ComposeCanvas(modifier.fillMaxSize()) {
        val secs = t / 1000f
        when (kind) {
            "rain", "storm" -> {
                val speed = if (kind == "storm") 1.6f else 1.1f
                seeds.forEach { (sx, sy) ->
                    val y = ((sy + secs * speed * (0.6f + sx * 0.6f)) % 1f) * size.height
                    val x = sx * size.width + y * 0.08f
                    drawLine(
                        Color.White.copy(alpha = 0.18f + sx * 0.14f),
                        Offset(x, y), Offset(x + 6f, y + 34f + sx * 20f),
                        strokeWidth = 2f, cap = StrokeCap.Round,
                    )
                }
                if (kind == "storm" && (secs % 7f) in 0f..0.12f) drawRect(Color.White.copy(alpha = 0.12f))
            }
            "snow" -> seeds.forEach { (sx, sy) ->
                val y = ((sy + secs * 0.06f * (0.5f + sx)) % 1f) * size.height
                val x = (sx + 0.03f * sin(secs * 0.8f + sy * 10f)) * size.width
                drawCircle(Color.White.copy(alpha = 0.35f + sy * 0.3f), 2.5f + sx * 4f, Offset(x, y))
            }
            "sun" -> rotate(secs * 2f, Offset(size.width * 0.85f, -size.height * 0.05f)) {
                for (i in 0 until 6) {
                    val a = (i / 6f) * 2 * PI.toFloat() * 0.25f + 1.6f
                    val c = Offset(size.width * 0.85f, -size.height * 0.05f)
                    drawLine(
                        Brush.linearGradient(
                            listOf(Color(0x33FFF3C4), Color.Transparent),
                            start = c,
                            end = Offset(c.x + cos(a) * size.height, c.y + sin(a) * size.height),
                        ),
                        c, Offset(c.x + cos(a) * size.height, c.y + sin(a) * size.height),
                        strokeWidth = 90f,
                    )
                }
            }
            "stars" -> seeds.take(40).forEach { (sx, sy) ->
                val twinkle = 0.25f + 0.35f * (0.5f + 0.5f * sin(secs * (1f + sx * 2f) + sy * 20f))
                drawCircle(Color.White.copy(alpha = twinkle), 1.5f + sx * 2f, Offset(sx * size.width, sy * size.height * 0.55f))
            }
            "fog" -> for (i in 0 until 3) {
                val x = ((secs * 0.01f * (i + 1) + i * 0.3f) % 1.4f - 0.2f) * size.width
                drawCircle(
                    Brush.radialGradient(listOf(Color.White.copy(alpha = 0.10f), Color.Transparent), Offset(x, size.height * (0.3f + i * 0.2f)), size.width * 0.7f),
                    size.width * 0.7f, Offset(x, size.height * (0.3f + i * 0.2f)),
                )
            }
        }
    }
}

// ---------- Live icons ----------

private val clockPackages = setOf("com.google.android.deskclock", "com.android.deskclock", "com.motorola.timeweatherwidget", "com.sec.android.app.clockpackage")
private val calendarPackages = setOf("com.google.android.calendar", "com.android.calendar", "com.motorola.calendar", "com.samsung.android.calendar")

fun liveIconKind(pkg: String): String? = when (pkg) {
    in clockPackages -> "clock"
    in calendarPackages -> "calendar"
    else -> null
}

/** Clock hands that show the real time, or a calendar page with today's date, drawn over the icon. */
@Composable
fun LiveIconFace(kind: String, modifier: Modifier) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(kind) {
        while (true) {
            now = System.currentTimeMillis()
            kotlinx.coroutines.delay(if (kind == "clock") 1000 else 60_000)
        }
    }
    val measurer = rememberTextMeasurer()
    ComposeCanvas(modifier) {
        val s = size.minDimension
        val c = Offset(size.width / 2, size.height / 2)
        if (kind == "clock") {
            @Suppress("UNUSED_VARIABLE") val tick = now
            val time = LocalTime.now()
            drawCircle(Color.White, s * 0.42f, c)
            for (i in 0 until 12) {
                val a = i * PI.toFloat() / 6
                drawCircle(Color(0xFF5F6368), s * 0.018f, Offset(c.x + sin(a) * s * 0.34f, c.y - cos(a) * s * 0.34f))
            }
            fun hand(angleDeg: Float, len: Float, width: Float, color: Color) {
                val a = Math.toRadians(angleDeg.toDouble()).toFloat()
                drawLine(color, c, Offset(c.x + sin(a) * len, c.y - cos(a) * len), strokeWidth = width, cap = StrokeCap.Round)
            }
            hand((time.hour % 12 + time.minute / 60f) * 30f, s * 0.2f, s * 0.06f, Color(0xFF202124))
            hand((time.minute + time.second / 60f) * 6f, s * 0.3f, s * 0.045f, Color(0xFF202124))
            hand(time.second * 6f, s * 0.32f, s * 0.02f, Color(0xFF1A73E8))
            drawCircle(Color(0xFF1A73E8), s * 0.035f, c)
        } else {
            val today = LocalDate.now()
            drawCircle(Color.White, s * 0.42f, c)
            val day = measurer.measure(
                today.dayOfMonth.toString(),
                TextStyle(color = Color(0xFF1A73E8), fontSize = (s * 0.36f / density).sp, fontWeight = FontWeight.Bold),
            )
            val wd = measurer.measure(
                today.dayOfWeek.getDisplayName(JTextStyle.SHORT, Locale.getDefault()).uppercase(),
                TextStyle(color = Color(0xFF5F6368), fontSize = (s * 0.12f / density).sp, fontWeight = FontWeight.Medium),
            )
            drawText(wd, topLeft = Offset(c.x - wd.size.width / 2f, c.y - s * 0.3f))
            drawText(day, topLeft = Offset(c.x - day.size.width / 2f, c.y - day.size.height / 2f + s * 0.05f))
        }
    }
}
