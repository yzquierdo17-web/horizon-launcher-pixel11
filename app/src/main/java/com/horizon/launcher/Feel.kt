package com.horizon.launcher

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.view.HapticFeedbackConstants
import android.view.View
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/** The moments Horizon gives feedback for. */
enum class Feel { Open, Close, Drop, Toggle, Page, Success }

/** One place for vibration and sound, following your settings. */
object Feedback {
    @Volatile var hapticsOn = true
    @Volatile var soundTheme = "off"
    /** Horizon's own window, so feedback works from anywhere (set by MainActivity). */
    @Volatile var host: java.lang.ref.WeakReference<View>? = null

    fun play(feel: Feel) = play(null, feel)

    private fun confirm() = if (android.os.Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.LONG_PRESS

    fun play(viewOrNull: View?, feel: Feel) {
        val view = viewOrNull ?: host?.get()
        if (hapticsOn && view != null) {
            val type = when (feel) {
                Feel.Open, Feel.Close -> HapticFeedbackConstants.CONTEXT_CLICK
                Feel.Drop -> confirm()
                Feel.Toggle -> HapticFeedbackConstants.CLOCK_TICK
                Feel.Page -> if (android.os.Build.VERSION.SDK_INT >= 34) HapticFeedbackConstants.SEGMENT_FREQUENT_TICK else HapticFeedbackConstants.CLOCK_TICK
                Feel.Success -> confirm()
            }
            runCatching { view.performHapticFeedback(type) }
        }
        if (soundTheme != "off") Sounds.play(feel, soundTheme == "crisp")
    }
}

/** Tiny UI sounds made on the fly (no sound files): soft wooden taps, or crisp glassy clicks. */
private object Sounds {
    private const val RATE = 44_100
    private val cache = HashMap<String, AudioTrack>()

    fun play(feel: Feel, crisp: Boolean) {
        runCatching {
            val key = feel.name + crisp
            val track = cache.getOrPut(key) { build(feel, crisp) }
            track.stop()
            track.reloadStaticData()
            track.play()
        }
    }

    private fun build(feel: Feel, crisp: Boolean): AudioTrack {
        // Frequencies (Hz) and length for each moment; Success is a little two-note chime.
        val (notes, ms) = when (feel) {
            Feel.Open -> listOf(660f) to 70
            Feel.Close -> listOf(520f) to 60
            Feel.Drop -> listOf(440f) to 80
            Feel.Toggle -> listOf(880f) to 40
            Feel.Page -> listOf(1200f) to 25
            Feel.Success -> listOf(784f, 1046f) to 220
        }
        val n = RATE * ms / 1000
        val pcm = ShortArray(n)
        val per = n / notes.size
        for (i in 0 until n) {
            val note = notes[(i / per).coerceAtMost(notes.lastIndex)]
            val local = (i % per).toFloat() / RATE
            val decay = exp(-local * (if (crisp) 55f else 35f))
            val tone = sin(2 * PI * note * local) + (if (crisp) 0.35 * sin(2 * PI * note * 3 * local) else 0.0)
            pcm[i] = (tone * decay * 0.18 * Short.MAX_VALUE).toInt().toShort()
        }
        val t = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setBufferSizeInBytes(n * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        t.write(pcm, 0, n)
        return t
    }
}

/** One-tap looks: a whole style at once. Your layout, apps and data are never touched. */
enum class Look(val label: String, val blurb: String, val apply: (LauncherSettings) -> LauncherSettings, val emoji: (EmojiBatteryStyle) -> EmojiBatteryStyle) {
    Glass(
        "Glass", "Clear glass, gloss icons, depth turns",
        { it.copy(theme = "wallpaper", depth3d = true, iconGloss = true, livingDepth = true, pageEffect = "depth", clockFace = "stacked", autoTheme = false) },
        { it.copy(bar = BarMode.Sticker.id, theme = BatteryTheme.Faces.id) },
    ),
    Neon(
        "Neon", "Black, glowing green, cube turns",
        { it.copy(theme = "amoled", depth3d = true, iconGloss = true, livingDepth = true, pageEffect = "cube", clockFace = "dial_bold", autoTheme = false) },
        { BarPreset.Neon.apply(it) },
    ),
    Minimal(
        "Minimal", "Quiet and flat: no effects, simple clock",
        { it.copy(theme = "graphite", depth3d = false, iconGloss = false, livingDepth = false, pageEffect = "flat", clockFace = "words", autoTheme = false) },
        { it.copy(bar = BarMode.Off.id) },
    ),
    Paper(
        "Paper", "Light and soft, carousel turns",
        { it.copy(theme = "paper", depth3d = true, iconGloss = true, livingDepth = false, pageEffect = "carousel", clockFace = "stacked", autoTheme = false) },
        { BarPreset.Kawaii.apply(it) },
    ),
    Night(
        "Night", "Deep blue, moon battery, slow depth",
        { it.copy(theme = "midnight", depth3d = true, iconGloss = true, livingDepth = true, pageEffect = "depth", clockFace = "dial_min", autoTheme = false) },
        { BarPreset.Night.apply(it) },
    ),
    Nature(
        "Nature", "Forest greens, plant battery",
        { it.copy(theme = "forest", depth3d = true, iconGloss = true, livingDepth = true, pageEffect = "depth", clockFace = "stacked", autoTheme = false) },
        { BarPreset.Forest.apply(it) },
    ),
    DayNight(
        "Day & night", "Light by day, dark after sunset",
        { it.copy(autoTheme = true, dayTheme = "paper", nightTheme = "midnight", depth3d = true, iconGloss = true, pageEffect = "depth") },
        { it },
    ),
}
