package org.openmelody.app.system

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.ContextCompat
import org.openmelody.app.R

/**
 * Renders crisp, high-DPI Material 3 Expressive circular battery rings onto a transparent Bitmap
 * for native Android home screen widgets (Pixel Battery Widget aesthetic).
 */
object WidgetRingRenderer {
    fun renderBatteryRing(
        context: Context,
        percent: Int?,
        label: String,
        sizePx: Int = 216
    ): Bitmap {
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val accentColor = when {
            percent == null -> ContextCompat.getColor(context, R.color.widget_progress_track)
            percent <= 20 -> ContextCompat.getColor(context, R.color.widget_low_battery)
            else -> ContextCompat.getColor(context, R.color.widget_accent)
        }
        val trackColor = ContextCompat.getColor(context, R.color.widget_progress_track)
        val textColor = ContextCompat.getColor(context, R.color.widget_on_surface)
        val labelColor = ContextCompat.getColor(context, R.color.widget_on_surface_variant)

        val stroke = sizePx * 0.082f
        val pad = stroke / 2f + sizePx * 0.04f
        val oval = RectF(pad, pad, sizePx - pad, sizePx - pad)

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            color = trackColor
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawArc(oval, 0f, 360f, false, trackPaint)

        if (percent != null && percent > 0) {
            val sweep = (percent.coerceIn(0, 100) / 100f) * 360f
            val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = stroke
                color = accentColor
                strokeCap = Paint.Cap.ROUND
            }
            canvas.drawArc(oval, -90f, sweep, false, arcPaint)
        }

        val cx = sizePx / 2f
        val cy = sizePx / 2f

        val valueText = percent?.let { "$it%" } ?: "—"
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = sizePx * 0.24f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = labelColor
            textSize = sizePx * 0.135f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }

        val valueBaseline = cy + (valuePaint.textSize * 0.12f)
        val labelBaseline = cy + (valuePaint.textSize * 0.12f) + (labelPaint.textSize * 1.35f)
        canvas.drawText(valueText, cx, valueBaseline, valuePaint)
        canvas.drawText(label, cx, labelBaseline, labelPaint)

        return bmp
    }
}
