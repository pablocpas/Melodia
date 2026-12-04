package org.openmelody.app.system

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.openmelody.app.MainActivity
import org.openmelody.app.R
import org.openmelody.app.protocol.AncMode
import org.openmelody.app.protocol.NoiseControlGroup

/**
 * Material You Expressive Home Screen Widget (4x2):
 * 3 floating anti-aliased circular battery rings + 3 clean pill ANC controls.
 */
class OpenMelodyWidgetProvider : AppWidgetProvider() {
    companion object {
        const val ACTION_SET_ANC = "org.melodia.app.widget.ACTION_SET_ANC"
        const val EXTRA_ANC_MASK = "extra_anc_mask"
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val snap = OpenMelodyWidgetStateStore.read(context)
        for (id in appWidgetIds) {
            appWidgetManager.updateAppWidget(id, buildRemoteViews(context, snap))
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_SET_ANC) {
            val mask = intent.getIntExtra(EXTRA_ANC_MASK, AncMode.OFF.mask)
            val targetMode = AncMode.fromMask(mask)
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    OpenMelodyQuickCommand.setAncMode(context.applicationContext, targetMode)
                    OpenMelodyWidgetStateStore.notifySystemSurfaces(context.applicationContext)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    private fun buildRemoteViews(context: Context, snap: CachedDeviceSnapshot): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_openmelody)

        val title = snap.modelName ?: snap.name ?: "Melodia"
        views.setTextViewText(R.id.widget_device_name, title)
        views.setTextViewText(R.id.widget_status_line, snap.ancMode.label)

        // High-DPI circular battery rings rendered via Canvas
        views.setImageViewBitmap(
            R.id.widget_ring_left,
            WidgetRingRenderer.renderBatteryRing(context, snap.leftBattery, "L")
        )
        views.setImageViewBitmap(
            R.id.widget_ring_right,
            WidgetRingRenderer.renderBatteryRing(context, snap.rightBattery, "R")
        )
        views.setImageViewBitmap(
            R.id.widget_ring_case,
            WidgetRingRenderer.renderBatteryRing(context, snap.caseBattery, "Caja")
        )

        val activeFg = ContextCompat.getColor(context, R.color.widget_on_pill_active)
        val idleFg = ContextCompat.getColor(context, R.color.widget_on_surface_variant)

        fun stylePill(
            group: NoiseControlGroup,
            containerId: Int,
            iconId: Int,
            textId: Int
        ) {
            val active = snap.ancMode.group == group
            val fg = if (active) activeFg else idleFg
            views.setInt(
                containerId,
                "setBackgroundResource",
                if (active) R.drawable.widget_pill_active else R.drawable.widget_pill_idle
            )
            views.setTextColor(textId, fg)
            views.setInt(iconId, "setColorFilter", fg)
        }

        stylePill(NoiseControlGroup.ANC, R.id.widget_btn_anc, R.id.widget_icon_anc, R.id.widget_text_anc)
        stylePill(NoiseControlGroup.OFF, R.id.widget_btn_off, R.id.widget_icon_off, R.id.widget_text_off)
        stylePill(NoiseControlGroup.TRANSPARENCY, R.id.widget_btn_trans, R.id.widget_icon_trans, R.id.widget_text_trans)

        // Tap header or rings to open Melodia
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPi = PendingIntent.getActivity(
            context,
            100,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_header_container, openPi)
        views.setOnClickPendingIntent(R.id.widget_ring_left, openPi)
        views.setOnClickPendingIntent(R.id.widget_ring_right, openPi)
        views.setOnClickPendingIntent(R.id.widget_ring_case, openPi)

        // Direct ANC buttons
        views.setOnClickPendingIntent(R.id.widget_btn_anc, ancPendingIntent(context, 101, AncMode.ANC_DEEP_SMART))
        views.setOnClickPendingIntent(R.id.widget_btn_off, ancPendingIntent(context, 102, AncMode.OFF))
        views.setOnClickPendingIntent(R.id.widget_btn_trans, ancPendingIntent(context, 103, AncMode.TRANSPARENCY))

        return views
    }

    private fun ancPendingIntent(context: Context, reqCode: Int, mode: AncMode): PendingIntent {
        val intent = Intent(context, OpenMelodyWidgetProvider::class.java).apply {
            action = ACTION_SET_ANC
            putExtra(EXTRA_ANC_MASK, mode.mask)
        }
        return PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
