package org.openmelody.app.system

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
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
 * Material You Expressive Home Screen Widget with live L/R/Case battery bars
 * and a unified segmented ANC / Off / Ambient dock.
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
                    val mgr = AppWidgetManager.getInstance(context)
                    val ids = mgr.getAppWidgetIds(ComponentName(context, OpenMelodyWidgetProvider::class.java))
                    val snap = OpenMelodyWidgetStateStore.read(context)
                    for (id in ids) {
                        mgr.updateAppWidget(id, buildRemoteViews(context, snap))
                    }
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

        if (!snap.firmwareShort.isNullOrBlank()) {
            views.setViewVisibility(R.id.widget_fw_badge, View.VISIBLE)
            views.setTextViewText(R.id.widget_fw_badge, snap.firmwareShort)
        } else {
            views.setViewVisibility(R.id.widget_fw_badge, View.GONE)
        }

        // Battery percentages + real progress bars
        views.setTextViewText(R.id.widget_bat_left, snap.leftBattery?.let { "$it%" } ?: "—")
        views.setTextViewText(R.id.widget_bat_right, snap.rightBattery?.let { "$it%" } ?: "—")
        views.setTextViewText(R.id.widget_bat_case, snap.caseBattery?.let { "$it%" } ?: "—")

        views.setProgressBar(R.id.widget_prog_left, 100, snap.leftBattery ?: 0, false)
        views.setProgressBar(R.id.widget_prog_right, 100, snap.rightBattery ?: 0, false)
        views.setProgressBar(R.id.widget_prog_case, 100, snap.caseBattery ?: 0, false)

        val activeFg = ContextCompat.getColor(context, R.color.widget_on_pill_active)
        val idleFg = ContextCompat.getColor(context, R.color.widget_on_surface_variant)

        fun styleSegment(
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

        styleSegment(NoiseControlGroup.ANC, R.id.widget_btn_anc, R.id.widget_icon_anc, R.id.widget_text_anc)
        styleSegment(NoiseControlGroup.OFF, R.id.widget_btn_off, R.id.widget_icon_off, R.id.widget_text_off)
        styleSegment(NoiseControlGroup.TRANSPARENCY, R.id.widget_btn_trans, R.id.widget_icon_trans, R.id.widget_text_trans)

        // Open main app when tapping header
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

        // Direct ANC dock buttons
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
