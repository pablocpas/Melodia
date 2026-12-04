package org.openmelody.app.system

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.TileService
import org.openmelody.app.protocol.AncMode
import org.openmelody.app.protocol.BatteryState
import org.openmelody.app.protocol.NoiseControlGroup

data class CachedDeviceSnapshot(
    val address: String?,
    val name: String?,
    val modelName: String?,
    val firmwareShort: String?,
    val leftBattery: Int?,
    val rightBattery: Int?,
    val caseBattery: Int?,
    val ancMode: AncMode,
    val isConnected: Boolean
)

/**
 * Shared lightweight state store bridging the main app, Quick Settings Tile, and Home Screen Widget.
 */
object OpenMelodyWidgetStateStore {
    private const val PREFS_NAME = "openmelody_widget_state"
    private const val KEY_ADDRESS = "last_address"
    private const val KEY_NAME = "last_name"
    private const val KEY_MODEL = "last_model"
    private const val KEY_FW = "last_fw"
    private const val KEY_LEFT_BAT = "left_bat"
    private const val KEY_RIGHT_BAT = "right_bat"
    private const val KEY_CASE_BAT = "case_bat"
    private const val KEY_ANC_MASK = "anc_mask"
    private const val KEY_CONNECTED = "is_connected"

    fun save(
        context: Context,
        address: String?,
        name: String?,
        modelName: String?,
        firmwareShort: String?,
        battery: BatteryState,
        ancMode: AncMode,
        isConnected: Boolean
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        if (!address.isNullOrBlank()) editor.putString(KEY_ADDRESS, address)
        if (!name.isNullOrBlank()) editor.putString(KEY_NAME, name)
        if (!modelName.isNullOrBlank()) editor.putString(KEY_MODEL, modelName)
        if (!firmwareShort.isNullOrBlank()) editor.putString(KEY_FW, firmwareShort)
        editor.putInt(KEY_LEFT_BAT, battery.left?.percent ?: -1)
        editor.putInt(KEY_RIGHT_BAT, battery.right?.percent ?: -1)
        editor.putInt(KEY_CASE_BAT, battery.case?.percent ?: -1)
        editor.putInt(KEY_ANC_MASK, ancMode.mask)
        editor.putBoolean(KEY_CONNECTED, isConnected)
        editor.apply()

        notifySystemSurfaces(context)
    }

    fun updateAncOnly(context: Context, ancMode: AncMode) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putInt(KEY_ANC_MASK, ancMode.mask).apply()
        notifySystemSurfaces(context)
    }

    fun read(context: Context): CachedDeviceSnapshot {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val left = prefs.getInt(KEY_LEFT_BAT, -1).takeIf { it >= 0 }
        val right = prefs.getInt(KEY_RIGHT_BAT, -1).takeIf { it >= 0 }
        val caseBat = prefs.getInt(KEY_CASE_BAT, -1).takeIf { it >= 0 }
        return CachedDeviceSnapshot(
            address = prefs.getString(KEY_ADDRESS, null),
            name = prefs.getString(KEY_NAME, null),
            modelName = prefs.getString(KEY_MODEL, null),
            firmwareShort = prefs.getString(KEY_FW, null),
            leftBattery = left,
            rightBattery = right,
            caseBattery = caseBat,
            ancMode = AncMode.fromMask(prefs.getInt(KEY_ANC_MASK, AncMode.OFF.mask)),
            isConnected = prefs.getBoolean(KEY_CONNECTED, false)
        )
    }

    fun nextCycleMode(current: AncMode): AncMode = when (current.group) {
        NoiseControlGroup.ANC -> AncMode.TRANSPARENCY
        NoiseControlGroup.TRANSPARENCY -> AncMode.OFF
        NoiseControlGroup.OFF -> AncMode.ANC_DEEP_SMART
    }

    fun notifySystemSurfaces(context: Context) {
        // Refresh both Home Screen Widgets (4x2 Full & 4x1 Compact)
        val appWidgetManager = AppWidgetManager.getInstance(context)
        val providers = listOf(
            OpenMelodyWidgetProvider::class.java,
            OpenMelodyCompactWidgetProvider::class.java
        )
        for (cls in providers) {
            val ids = appWidgetManager.getAppWidgetIds(ComponentName(context, cls))
            if (ids.isNotEmpty()) {
                val intent = Intent(context, cls).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
                context.sendBroadcast(intent)
            }
        }
        // Request Quick Settings Tile refresh
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            runCatching {
                TileService.requestListeningState(
                    context,
                    ComponentName(context, OpenMelodyAncTileService::class.java)
                )
            }
        }
    }
}
