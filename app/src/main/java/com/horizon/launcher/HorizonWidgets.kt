package com.horizon.launcher

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.os.Bundle
import android.widget.RemoteViews
import androidx.activity.ComponentActivity
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import java.io.File

/** Horizon glance: time, date, weather and your next event, in glass. */
class GlanceWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = push(context, manager, ids)

    companion object {
        @Volatile var weatherLine: String = ""
        @Volatile var eventLine: String = ""

        /** Called by Horizon when the weather or your next meeting changes. */
        fun anyPlaced(context: Context): Boolean = runCatching {
            AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, GlanceWidget::class.java)).isNotEmpty()
        }.getOrDefault(false)

        fun update(context: Context, weather: String?, event: String?) {
            weatherLine = weather.orEmpty()
            eventLine = event.orEmpty()
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = runCatching { manager.getAppWidgetIds(ComponentName(context, GlanceWidget::class.java)) }.getOrNull() ?: return
            if (ids.isNotEmpty()) push(context, manager, ids)
        }

        private fun push(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val prefs = context.getSharedPreferences("horizon", Context.MODE_PRIVATE)
            if (weatherLine.isNotEmpty()) prefs.edit().putString("glance_w", weatherLine).putString("glance_e", eventLine).apply()
            val w = weatherLine.ifEmpty { prefs.getString("glance_w", "") ?: "" }
            val e = eventLine.ifEmpty { prefs.getString("glance_e", "") ?: "" }
            ids.forEach { id ->
                runCatching {
                    val v = RemoteViews(context.packageName, R.layout.widget_glance)
                    v.setTextViewText(R.id.glance_weather, w.ifEmpty { "Horizon" })
                    v.setTextViewText(R.id.glance_event, e)
                    val open = android.app.PendingIntent.getActivity(
                        context, 51,
                        Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_OPEN, "today").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT,
                    )
                    v.setOnClickPendingIntent(R.id.glance_root, open)
                    manager.updateAppWidget(id, v)
                }
            }
        }
    }
}

/** Photo frame: tap to choose a photo or sticker; shown with rounded corners and a soft shadow. */
class PhotoWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { draw(context, manager, it) }
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, newOptions: Bundle) =
        draw(context, manager, id)

    override fun onDeleted(context: Context, ids: IntArray) {
        ids.forEach { File(context.filesDir, "photo_widget_$it.png").delete() }
    }

    companion object {
        fun draw(context: Context, manager: AppWidgetManager, id: Int) {
            runCatching {
                val v = RemoteViews(context.packageName, R.layout.widget_photo)
                val file = File(context.filesDir, "photo_widget_$id.png")
                val opts = manager.getAppWidgetOptions(id)
                val d = context.resources.displayMetrics.density
                val wpx = ((opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0).takeIf { it > 0 } ?: 160) * d).toInt()
                val hpx = ((opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0).takeIf { it > 0 } ?: 160) * d).toInt()
                val src = if (file.exists()) BitmapFactory.decodeFile(file.path) else null
                v.setImageViewBitmap(R.id.photo_image, framed(src, wpx.coerceIn(80, 1200), hpx.coerceIn(80, 1200), d))
                val pick = android.app.PendingIntent.getActivity(
                    context, 600 + id,
                    Intent(context, PhotoPickActivity::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT,
                )
                v.setOnClickPendingIntent(R.id.photo_root, pick)
                manager.updateAppWidget(id, v)
            }
        }

        /** The photo cropped to fill, in a rounded card with a soft shadow (or a "tap to choose" card). */
        private fun framed(src: Bitmap?, w: Int, h: Int, d: Float): Bitmap {
            val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val c = Canvas(out)
            val pad = 8 * d
            val rect = RectF(pad, pad * 0.6f, w - pad, h - pad * 1.4f)
            val radius = 26 * d
            val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x00000000
                setShadowLayer(10 * d, 0f, 5 * d, 0x66000000)
            }
            c.drawRoundRect(rect, radius, radius, shadow.apply { color = 0xFF000000.toInt() })
            if (src == null) {
                c.drawRoundRect(rect, radius, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCC202124.toInt() })
                val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); textSize = 15 * d; textAlign = Paint.Align.CENTER }
                c.drawText("Tap to choose a photo", rect.centerX(), rect.centerY(), tp)
                return out
            }
            // Fill the frame, cropping the middle.
            val scale = maxOf(rect.width() / src.width, rect.height() / src.height)
            val m = android.graphics.Matrix().apply {
                setScale(scale, scale)
                postTranslate(rect.centerX() - src.width * scale / 2, rect.centerY() - src.height * scale / 2)
            }
            val shader = BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setLocalMatrix(m) }
            c.drawRoundRect(rect, radius, radius, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { this.shader = shader })
            // A thin lit edge on top.
            c.drawRoundRect(rect, radius, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 1.2f * d; color = 0x40FFFFFF
            })
            return out
        }
    }
}

/** Opens the photo picker for a photo frame widget, saves the choice, and closes. */
class PhotoPickActivity : ComponentActivity() {
    private val pick = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (uri != null && id != AppWidgetManager.INVALID_APPWIDGET_ID) {
            runCatching {
                val bmp = contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                if (bmp != null) {
                    val maxSide = 1400f
                    val k = minOf(1f, maxSide / maxOf(bmp.width, bmp.height))
                    val small = if (k < 1f) Bitmap.createScaledBitmap(bmp, (bmp.width * k).toInt(), (bmp.height * k).toInt(), true) else bmp
                    File(filesDir, "photo_widget_$id.png").outputStream().use { small.compress(Bitmap.CompressFormat.PNG, 95, it) }
                    PhotoWidget.draw(this, AppWidgetManager.getInstance(this), id)
                }
            }
        }
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }
}
