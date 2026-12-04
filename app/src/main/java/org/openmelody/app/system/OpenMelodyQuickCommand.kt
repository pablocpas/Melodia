package org.openmelody.app.system

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.openmelody.app.bluetooth.EncoBluetoothTransport
import org.openmelody.app.protocol.AncMode
import org.openmelody.app.protocol.EncoLinkOpcodes
import org.openmelody.app.protocol.EncoLinkPayloads

/**
 * Performs a short-lived background `enco_link` command (used by the Quick Settings Tile
 * and the Home Screen Widget when the main app UI is closed).
 */
object OpenMelodyQuickCommand {
    suspend fun setAncMode(context: Context, targetMode: AncMode): Boolean = withContext(Dispatchers.IO) {
        val snap = OpenMelodyWidgetStateStore.read(context)
        val address = snap.address ?: return@withContext false

        // Always update UI optimistically so tile/widget feels instant
        OpenMelodyWidgetStateStore.updateAncOnly(context, targetMode)

        val transport = EncoBluetoothTransport(context.applicationContext)
        try {
            val connected = transport.connect(address)
            if (connected.isFailure) return@withContext false

            transport.request(
                EncoLinkOpcodes.SET_NOISE_REDUCTION_INFO,
                EncoLinkPayloads.buildSetAncPayload(targetMode),
                timeoutMs = 2500L
            )
            // Refresh battery while the RFCOMM socket is already open
            val batRsp = transport.request(
                EncoLinkOpcodes.GET_REMOTE_BATTERY_LEVEL,
                timeoutMs = 2000L
            )
            val parsedBat = batRsp?.let { EncoLinkPayloads.parseBatteryResponse(it.payload) }
            if (parsedBat != null) {
                OpenMelodyWidgetStateStore.save(
                    context = context,
                    address = address,
                    name = snap.name,
                    modelName = snap.modelName,
                    firmwareShort = snap.firmwareShort,
                    battery = parsedBat,
                    ancMode = targetMode,
                    isConnected = true
                )
            }
            true
        } catch (_: Exception) {
            false
        } finally {
            transport.disconnect()
        }
    }
}
