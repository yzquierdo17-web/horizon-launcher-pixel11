package com.horizon.launcher

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.roundToInt

/** Current conditions for the line next to the date. */
data class Weather(
    val temp: Int,
    val unit: String,
    val label: String,
    val isDay: Boolean,
    val place: String?,
    val code: Int = 0,
    val high: Int? = null,
    val low: Int? = null,
    /** The next few hours, for the Today page. */
    val hourly: List<HourWeather> = emptyList(),
    /** Today's sunrise and sunset (epoch millis), for the automatic day/night theme. */
    val sunrise: Long? = null,
    val sunset: Long? = null,
) {
    /** "41° Clear" */
    val short: String get() = "$temp° $label"
}

/**
 * Weather from Open-Meteo (free, no account, no API key).
 * Uses your approximate location if allowed, otherwise a city you type in Settings.
 */
class WeatherRepository(private val context: Context) {

    fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** Network call: run on a background thread. Null if offline or nothing to go on. */
    suspend fun fetch(city: String, fahrenheit: Boolean): Weather? {
        val (lat, lon, place) = coordinates(city) ?: return null
        val unit = if (fahrenheit) "fahrenheit" else "celsius"
        val json = get(
            "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                "&current=temperature_2m,weather_code,is_day" +
                "&hourly=temperature_2m,weather_code,is_day,precipitation_probability&daily=temperature_2m_max,temperature_2m_min,sunrise,sunset" +
                "&forecast_days=2&timezone=auto&temperature_unit=$unit",
        ) ?: return null
        val root = JSONObject(json)
        val cur = root.optJSONObject("current") ?: return null
        val nowStamp = cur.optString("time") // e.g. 2026-11-21T19:15, in the place's own time
        val hourly = root.optJSONObject("hourly")?.let { h ->
            val times = h.optJSONArray("time")
            val temps = h.optJSONArray("temperature_2m")
            val codes = h.optJSONArray("weather_code")
            val days = h.optJSONArray("is_day")
            val rain = h.optJSONArray("precipitation_probability")
            if (times == null || temps == null || codes == null) emptyList()
            else (0 until times.length())
                .filter { times.getString(it) > nowStamp }
                .take(6)
                .map { i ->
                    HourWeather(
                        hour = times.getString(i).substringAfter('T').substringBefore(':').toIntOrNull() ?: 0,
                        temp = temps.optDouble(i).roundToInt(),
                        code = codes.optInt(i),
                        isDay = (days?.optInt(i, 1) ?: 1) == 1,
                        rain = rain?.optInt(i, 0) ?: 0,
                    )
                }
        }.orEmpty()
        val daily = root.optJSONObject("daily")
        return Weather(
            temp = cur.optDouble("temperature_2m").roundToInt(),
            unit = if (fahrenheit) "°F" else "°C",
            label = describe(cur.optInt("weather_code"), cur.optInt("is_day", 1) == 1),
            isDay = cur.optInt("is_day", 1) == 1,
            place = place,
            code = cur.optInt("weather_code"),
            high = daily?.optJSONArray("temperature_2m_max")?.optDouble(0)?.takeIf { !it.isNaN() }?.roundToInt(),
            low = daily?.optJSONArray("temperature_2m_min")?.optDouble(0)?.takeIf { !it.isNaN() }?.roundToInt(),
            hourly = hourly,
            sunrise = daily?.optJSONArray("sunrise")?.optString(0)?.let(::localTime),
            sunset = daily?.optJSONArray("sunset")?.optString(0)?.let(::localTime),
        )
    }

    /** Your city if you typed one, otherwise your approximate position (about 1 km). */
    suspend fun coordinates(city: String): Triple<Double, Double, String?>? {
        if (city.isNotBlank()) {
            val json = get(
                "https://geocoding-api.open-meteo.com/v1/search?count=1&language=" +
                    Locale.getDefault().language + "&name=" + URLEncoder.encode(city.trim(), "UTF-8"),
            ) ?: return null
            val r = JSONObject(json).optJSONArray("results")?.optJSONObject(0) ?: return null
            return Triple(r.optDouble("latitude"), r.optDouble("longitude"), r.optString("name"))
        }
        val loc = lastLocation() ?: return null
        return Triple(round(loc.latitude), round(loc.longitude), null)
    }

    /** Rounded to ~1 km: plenty for weather, and less precise than your real position. */
    private fun round(v: Double) = (v * 100).roundToInt() / 100.0

    @SuppressLint("MissingPermission")
    private suspend fun lastLocation(): Location? {
        if (!hasLocationPermission()) return null
        val lm = context.getSystemService(LocationManager::class.java) ?: return null
        val known = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER, LocationManager.GPS_PROVIDER)
            .mapNotNull { p -> runCatching { lm.getLastKnownLocation(p) }.getOrNull() }
            .maxByOrNull { it.time }
        if (known != null) return known
        if (Build.VERSION.SDK_INT < 30) return null
        // Nothing cached: ask once for a fresh network fix.
        return withTimeoutOrNull(10_000) {
            suspendCancellableCoroutine { cont ->
                runCatching {
                    lm.getCurrentLocation(LocationManager.NETWORK_PROVIDER, null, context.mainExecutor) { cont.resume(it) }
                }.onFailure { cont.resume(null) }
            }
        }
    }

    private fun get(url: String): String? = runCatching {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 8000
        c.readTimeout = 8000
        c.setRequestProperty("User-Agent", "Horizon-Launcher")
        try {
            if (c.responseCode != 200) null else c.inputStream.bufferedReader().use { it.readText() }
        } finally {
            c.disconnect()
        }
    }.getOrNull()

    companion object {
        /** US, Liberia and Myanmar use Fahrenheit; everyone else Celsius. */
        fun defaultFahrenheit(): Boolean = Locale.getDefault().country in setOf("US", "LR", "MM", "BS", "BZ", "KY", "PW")

        /** WMO weather codes → a short word or two. */
        fun describe(code: Int, day: Boolean): String = when (code) {
            0 -> if (day) "Sunny" else "Clear"
            1 -> if (day) "Mostly sunny" else "Mostly clear"
            2 -> "Partly cloudy"
            3 -> "Cloudy"
            45, 48 -> "Fog"
            51, 53, 55, 56, 57 -> "Drizzle"
            61, 63, 66 -> "Rain"
            65, 67 -> "Heavy rain"
            71, 73, 77 -> "Snow"
            75 -> "Heavy snow"
            80, 81 -> "Showers"
            82 -> "Heavy showers"
            85, 86 -> "Snow showers"
            95 -> "Thunderstorms"
            96, 99 -> "Hail storms"
            else -> "—"
        }
    }
}

/** One hour of the forecast. */
data class HourWeather(
    val hour: Int,
    val temp: Int,
    val code: Int,
    val isDay: Boolean,
    /** Chance of rain or snow, 0–100. */
    val rain: Int = 0,
)


/** "2026-12-10T07:12" (local time at that place) → epoch millis on this phone's clock. */
private fun localTime(s: String): Long? = runCatching {
    java.time.LocalDateTime.parse(s).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
}.getOrNull()

/** A severe weather warning from the US National Weather Service. */
data class WeatherAlert(
    val id: String,
    /** "Winter Storm Warning" */
    val event: String,
    val headline: String,
    /** "Extreme", "Severe", "Moderate", "Minor" */
    val severity: String,
    val ends: Long?,
    val description: String,
    val instruction: String,
) {
    val serious: Boolean get() = severity == "Extreme" || severity == "Severe"
}

/** Active alerts for a point (US only; elsewhere the service just has none). */
object WeatherAlerts {
    fun fetch(lat: Double, lon: Double): List<WeatherAlert>? = runCatching {
        val url = java.net.URL(String.format(java.util.Locale.US, "https://api.weather.gov/alerts/active?point=%.4f,%.4f", lat, lon))
        val c = url.openConnection() as java.net.HttpURLConnection
        c.connectTimeout = 8000
        c.readTimeout = 8000
        // The weather service asks every app to say who it is.
        c.setRequestProperty("User-Agent", "Horizon launcher (github.com/yzquierdo17-web/horizon-launcher-pixel11)")
        c.setRequestProperty("Accept", "application/geo+json")
        val body = try {
            when (c.responseCode) {
                in 200..299 -> c.inputStream.bufferedReader().use { it.readText() }
                400, 404 -> return emptyList() // outside the US
                else -> return null
            }
        } finally {
            c.disconnect()
        }
        val features = org.json.JSONObject(body).optJSONArray("features") ?: return emptyList()
        (0 until features.length()).mapNotNull { i ->
            val p = features.getJSONObject(i).optJSONObject("properties") ?: return@mapNotNull null
            if (p.optString("status") != "Actual" || p.optString("messageType") == "Cancel") return@mapNotNull null
            val ends = (p.optString("ends").ifBlank { p.optString("expires") }).let { t ->
                runCatching { java.time.OffsetDateTime.parse(t).toInstant().toEpochMilli() }.getOrNull()
            }
            WeatherAlert(
                id = p.optString("id"),
                event = p.optString("event"),
                headline = p.optString("headline"),
                severity = p.optString("severity"),
                ends = ends,
                description = p.optString("description").trim(),
                instruction = p.optString("instruction").takeIf { it != "null" }.orEmpty().trim(),
            )
        }.filter { it.ends == null || it.ends > System.currentTimeMillis() }
            .sortedBy { listOf("Extreme", "Severe", "Moderate", "Minor").indexOf(it.severity).let { r -> if (r < 0) 9 else r } }
    }.getOrNull()
}
