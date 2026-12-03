package com.horizon.launcher

import android.app.ActivityManager
import android.content.Context
import android.os.Build

/**
 * Tells a flagship (Pixel 11 Pro XL) from a budget phone (Moto G Power), so Horizon can turn
 * down the heaviest effects where they'd stutter.
 */
object DeviceProfile {
    /** Phones that don't declare a media performance class, or have little memory. */
    fun isModest(context: Context): Boolean {
        val pc = if (Build.VERSION.SDK_INT >= 31) Build.VERSION.MEDIA_PERFORMANCE_CLASS else 0
        val am = context.getSystemService(ActivityManager::class.java)
        val totalGb = runCatching {
            ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }.totalMem / (1024.0 * 1024 * 1024)
        }.getOrDefault(8.0)
        return am?.isLowRamDevice == true || pc < Build.VERSION_CODES.S || totalGb < 6.5
    }

    /** "Motorola moto g power - 2026" → shown in Settings so you know what Horizon tuned for. */
    fun name(): String = listOf(Build.MANUFACTURER.replaceFirstChar { it.uppercase() }, Build.MODEL)
        .distinct().joinToString(" ")
}

/**
 * Sizes that depend on the screen: small phones get 4 columns, regular phones 5, and the tablet
 * edition (or any big screen) 6 columns with an 8-app dock. Picked once, on first launch, so
 * your layout never shifts afterwards.
 */
object DeviceLayout {
    var cols = 5
        private set
    var rows = 5
        private set
    var dock = 5
        private set
    /** Tablet layout: the tablet edition, or the phone edition on a big screen (foldable inside). */
    var tablet = false
        private set

    fun init(context: Context) {
        val sw = context.resources.configuration.smallestScreenWidthDp
        tablet = BuildConfig.TABLET || sw >= 600
        val prefs = context.getSharedPreferences("horizon", Context.MODE_PRIVATE)
        val saved = prefs.getString("grid_size", null)
        if (saved != null) {
            val p = saved.split('x').mapNotNull { it.toIntOrNull() }
            if (p.size == 3) { cols = p[0]; rows = p[1]; dock = p[2]; return }
        }
        // First launch on this device. A phone that already has a layout keeps the old 5×5.
        val hadLayout = prefs.contains("home_items")
        when {
            tablet && !hadLayout -> { cols = 6; rows = 5; dock = 8 }
            !hadLayout && sw in 1..359 -> { cols = 4; rows = 5; dock = 4 }
            else -> { cols = 5; rows = 5; dock = 5 }
        }
        prefs.edit().putString("grid_size", "${cols}x${rows}x$dock").apply()
    }

    /** App drawer columns for the current width. */
    fun drawerColumns(widthDp: Int): Int = when {
        !tablet -> if (cols == 4) 4 else 5
        else -> (widthDp / 110).coerceIn(5, 9)
    }
}
