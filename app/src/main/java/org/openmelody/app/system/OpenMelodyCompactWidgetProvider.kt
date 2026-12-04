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
 * Minimalist 4x1 Material You Compact Widget:
 * Device name + battery summary on the left, 3 clean circular ANC icon buttons on the right.
 */
class OpenMelodyCompactWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val snap = OpenMelodyWidgetStateStore.read(context)
        for (id in appWidgetIds) {
            appWidgetManager.updateAppWidget(id, buildRemoteViews(context, snap))
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == OpenMelodyWidgetProvider.ACTION_SET_ANC) {
            val mask = intent.getIntExtra(OpenMelodyWidgetProvider.EXTRA_ANC_MASK, AncMode.OFF.mask)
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
        val views = RemoteViews(context.packageName, R.layout.widget_openmelody_compact)
        views.setTextViewText(R.id.compact_device_name, snap.modelName ?: snap.name ?: "Melodia")

        val batParts = buildList {
            snap.leftBattery?.let { add("L $it%") }
            snap.rightBattery?.let { add("R $it%") }
            snap.caseBattery?.let { add("Caja $it%") }
        }
        val batLine = if (batParts.isNotEmpty()) batParts.joinToString(" · ") else snap.ancMode.label
        views.setTextViewText(R.id.compact_battery_line, batLine)

        val activeFg = ContextCompat.getColor(context, R.color.widget_on_pill_active)
        val idleFg = ContextCompat.getColor(context, R.color.widget_on_surface_variant)

        fun styleCircle(group: NoiseControlGroup, containerId: Int, iconId: Int) {
            val active = snap.ancMode.group == group
            views.setInt(
                containerId,
                "setBackgroundResource",
                if (active) R.drawable.widget_circle_active else R.drawable.widget_circle_idle
            )
            views.setInt(iconId, "setColorFilter", if (active) activeFg else idleFg)
        }

        styleCircle(NoiseControlGroup.ANC, R.id.compact_btn_anc, R.id.compact_icon_anc)
        styleCircle(NoiseControlGroup.OFF, R.id.compact_btn_off, R.id.compact_icon_off)
        styleCircle(NoiseControlGroup.TRANSPARENCY, R.id.compact_btn_trans, R.id.compact_icon_trans)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPi = PendingIntent.getActivity(
            context,
            200,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.compact_header, openPi)

        views.setOnClickPendingIntent(R.id.compact_btn_anc, ancPendingIntent(context, 201, AncMode.ANC_DEEP_SMART))
        views.setOnClickPendingIntent(R.id.compact_btn_off, ancPendingIntent(context, 202, AncMode.OFF))
        views.setOnClickPendingIntent(R.id.compact_btn_trans, ancPendingIntent(context, 203, AncMode.TRANSPARENCY))

        return views
    }

    private fun ancPendingIntent(context: Context, reqCode: Int, mode: AncMode): PendingIntent {
        val intent = Intent(context, OpenMelodyCompactWidgetProvider::class.java).apply {
            action = OpenMelodyWidgetProvider.ACTION_SET_ANC
            putExtra(OpenMelodyWidgetProvider.EXTRA_ANC_MASK, mode.mask)
        }
        return PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
