package org.openmelody.app.system

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.openmelody.app.MainActivity
import org.openmelody.app.protocol.NoiseControlGroup

/**
 * Android Quick Settings Tile to cycle ANC -> Transparency -> Off directly from the notification shade.
 */
class OpenMelodyAncTileService : TileService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onStartListening() {
        super.onStartListening()
        refreshTileUi()
    }

    override fun onClick() {
        super.onClick()
        val snap = OpenMelodyWidgetStateStore.read(this)
        if (snap.address.isNullOrBlank()) {
            openApp()
            return
        }
        val nextMode = OpenMelodyWidgetStateStore.nextCycleMode(snap.ancMode)
        OpenMelodyWidgetStateStore.updateAncOnly(this, nextMode)
        refreshTileUi()

        serviceScope.launch {
            OpenMelodyQuickCommand.setAncMode(applicationContext, nextMode)
            refreshTileUi()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    private fun refreshTileUi() {
        val tile = qsTile ?: return
        val snap = OpenMelodyWidgetStateStore.read(this)
        tile.label = when (snap.ancMode.group) {
            NoiseControlGroup.ANC -> "ANC activo"
            NoiseControlGroup.TRANSPARENCY -> "Ambiente"
            NoiseControlGroup.OFF -> "ANC desactivado"
        }
        tile.state = when {
            snap.address.isNullOrBlank() -> Tile.STATE_UNAVAILABLE
            snap.ancMode.group == NoiseControlGroup.OFF -> Tile.STATE_INACTIVE
            else -> Tile.STATE_ACTIVE
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val batSummary = buildList {
                snap.leftBattery?.let { add("L $it%") }
                snap.rightBattery?.let { add("R $it%") }
            }.joinToString(" · ")
            tile.subtitle = when {
                snap.address.isNullOrBlank() -> "Abre Melodia"
                batSummary.isNotEmpty() -> batSummary
                else -> snap.modelName ?: snap.name ?: "Melodia"
            }
        }
        tile.updateTile()
    }

    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pi = PendingIntent.getActivity(
                this,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
