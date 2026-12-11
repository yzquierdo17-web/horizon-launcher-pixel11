package com.horizon.launcher

import android.app.AppOpsManager
import android.app.WallpaperManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.BitmapFactory
import android.os.BatteryManager
import android.os.Build
import android.os.Process
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.ZoneId

// ---------- Screen time ----------

data class ScreenTime(val totalMs: Long, val top: List<Pair<String, Long>>)

object ScreenTimeReader {
    fun hasAccess(context: Context): Boolean {
        val ops = context.getSystemService(AppOpsManager::class.java) ?: return false
        val mode = ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /** Time on screen today (since midnight), and the three apps you used most. Home screen time not counted. */
    fun today(context: Context): ScreenTime? {
        if (!hasAccess(context)) return null
        val usm = context.getSystemService(UsageStatsManager::class.java) ?: return null
        val start = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val now = System.currentTimeMillis()
        val events = usm.queryEvents(start, now)
        val open = HashMap<String, Long>()
        val used = HashMap<String, Long>()
        val e = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            val pkg = e.packageName ?: continue
            when (e.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> open[pkg] = e.timeStamp
                UsageEvents.Event.ACTIVITY_PAUSED, UsageEvents.Event.ACTIVITY_STOPPED -> {
                    open.remove(pkg)?.let { t -> used[pkg] = (used[pkg] ?: 0L) + (e.timeStamp - t) }
                }
            }
        }
        // Still open right now.
        open.forEach { (pkg, t) -> used[pkg] = (used[pkg] ?: 0L) + (now - t) }
        used.remove(context.packageName)
        val total = used.values.sum()
        return ScreenTime(total, used.entries.sortedByDescending { it.value }.take(3).map { it.key to it.value })
    }

    fun format(ms: Long): String {
        val m = ms / 60_000
        return if (m >= 60) "${m / 60} h ${m % 60} min" else "$m min"
    }
}

// ---------- Battery health ----------

data class BatteryHealth(
    val level: Int,
    val charging: Boolean,
    /** "Good", "Overheating"… */
    val health: String,
    val tempC: Float,
    val voltage: Float,
    /** Android 14+, when the phone reports it. */
    val cycles: Int?,
    /** Charging or draining power in watts (positive = charging), when known. */
    val watts: Float?,
)

object BatteryHealthReader {
    fun read(context: Context): BatteryHealth? {
        val i = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return null
        val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) * 100 / i.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val health = when (i.getIntExtra(BatteryManager.EXTRA_HEALTH, 0)) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Too hot"
            BatteryManager.BATTERY_HEALTH_COLD -> "Too cold"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Worn out"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over voltage"
            else -> "Unknown"
        }
        val volts = i.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0).let { if (it > 100) it / 1000f else it.toFloat() }
        val cycles = if (Build.VERSION.SDK_INT >= 34) i.getIntExtra(BatteryManager.EXTRA_CYCLE_COUNT, -1).takeIf { it >= 0 } else null
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val bm = context.getSystemService(BatteryManager::class.java)
        val microAmps = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)?.takeIf { it != Int.MIN_VALUE && it != 0 }
        // Phones disagree on the sign and on µA vs mA; make it sensible.
        val amps = microAmps?.let { ua -> kotlin.math.abs(ua).let { if (it > 20_000) it / 1_000_000f else it / 1000f } }
        val watts = amps?.let { a -> (a * volts).let { w -> if (charging) w else -w } }?.takeIf { kotlin.math.abs(it) in 0.05f..150f }
        return BatteryHealth(
            level = level,
            charging = charging,
            health = health,
            tempC = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f,
            voltage = volts,
            cycles = cycles,
            watts = watts,
        )
    }
}

// ---------- Quick notes ----------

data class Note(val id: Long, val text: String, val time: Long)

object NotesStore {
    fun load(context: Context): List<Note> = runCatching {
        val a = JSONArray(context.getSharedPreferences("horizon", Context.MODE_PRIVATE).getString("notes", "[]"))
        (0 until a.length()).map { a.getJSONObject(it) }.map { Note(it.optLong("id"), it.optString("text"), it.optLong("time")) }
    }.getOrDefault(emptyList())

    fun save(context: Context, notes: List<Note>) {
        val a = JSONArray(notes.map { JSONObject().put("id", it.id).put("text", it.text).put("time", it.time) })
        context.getSharedPreferences("horizon", Context.MODE_PRIVATE).edit().putString("notes", a.toString()).apply()
    }
}

// ---------- Daily wallpaper ----------

object DailyWallpaper {
    /** Sets Bing's picture of the day as your wallpaper, once a day. Returns its title, or null. */
    fun applyIfDue(context: Context, lockToo: Boolean, force: Boolean = false): String? {
        val prefs = context.getSharedPreferences("horizon", Context.MODE_PRIVATE)
        val today = LocalDate.now().toString()
        if (!force && prefs.getString("daily_wall_date", null) == today) return null
        return runCatching {
            val market = java.util.Locale.getDefault().let { "${it.language}-${it.country.ifBlank { "US" }}" }
            val json = get("https://www.bing.com/HPImageArchive.aspx?format=js&idx=0&n=1&mkt=$market") ?: return null
            val img = JSONObject(String(json)).getJSONArray("images").getJSONObject(0)
            // A tall version fits phones; tablets get the wide one.
            val path = img.getString("url").let { u -> if (DeviceLayout.tablet) u else u.replace("1920x1080", "1080x1920") }
            val bytes = get("https://www.bing.com$path") ?: return null
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
            val wm = WallpaperManager.getInstance(context)
            val which = WallpaperManager.FLAG_SYSTEM or if (lockToo) WallpaperManager.FLAG_LOCK else 0
            wm.setBitmap(bmp, null, true, which)
            val title = img.optString("title").ifBlank { img.optString("copyright") }
            prefs.edit().putString("daily_wall_date", today).putString("daily_wall_title", title).apply()
            title
        }.getOrNull()
    }

    fun lastTitle(context: Context): String? =
        context.getSharedPreferences("horizon", Context.MODE_PRIVATE).getString("daily_wall_title", null)

    private fun get(url: String): ByteArray? = runCatching {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 20_000
        try {
            if (c.responseCode !in 200..299) null else c.inputStream.use { it.readBytes() }
        } finally {
            c.disconnect()
        }
    }.getOrNull()
}
