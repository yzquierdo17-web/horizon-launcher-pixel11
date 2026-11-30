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
