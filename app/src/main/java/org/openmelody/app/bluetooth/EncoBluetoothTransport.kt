package org.openmelody.app.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.openmelody.app.protocol.AncMode
import org.openmelody.app.protocol.DeviceCatalog
import org.openmelody.app.protocol.EncoFrame
import org.openmelody.app.protocol.EncoLinkCodec
import org.openmelody.app.protocol.EncoLinkOpcodes
import org.openmelody.app.protocol.EncoStreamDecoder
import org.openmelody.app.protocol.FeatureSwitch
import org.openmelody.app.protocol.HeyMelodyDeviceModel
import java.io.IOException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

data class DiscoveredDevice(
    val name: String,
    val address: String,
    val matchedModel: HeyMelodyDeviceModel?,
    val isDemo: Boolean = false
)

data class PacketLogEntry(
    val direction: String, // "TX" or "RX"
    val summary: String,
    val hex: String
)

interface EncoTransport {
    val isConnected: StateFlow<Boolean>
    val notifications: SharedFlow<EncoFrame>
    val packetLogs: StateFlow<List<PacketLogEntry>>
    suspend fun request(opcode: Int, payload: ByteArray = ByteArray(0), timeoutMs: Long = 3000): EncoFrame?
    fun disconnect()
}

/**
 * Native Android Bluetooth Classic RFCOMM SPP transport for OPPO / OnePlus `enco_link` devices.
 *
 * Uses the exact SDP UUID extracted from OnePlus Buds 4 v108 (`0x2c225ec4` -> "enco link"):
 *   `0000079a-d102-11e1-9b23-00025b00a5a5`
 * with automatic fallback to standard SPP (`00001101-0000-1000-8000-00805f9b34fb`).
 */
class EncoBluetoothTransport(
    private val context: Context
) : EncoTransport {
    companion object {
        val UUID_ENCO_LINK: UUID = UUID.fromString("0000079a-d102-11e1-9b23-00025b00a5a5")
        val UUID_STANDARD_SPP: UUID = UUID.fromString("00001101-0000-1000-8000-00805f9b34fb")
        private const val MAX_LOG_ENTRIES = 80
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val seqCounter = AtomicInteger(1)
    private val writeMutex = Mutex()
    private val pending = ConcurrentHashMap<Long, CompletableDeferred<EncoFrame>>()
    private val decoder = EncoStreamDecoder()

    private var socket: BluetoothSocket? = null
    private var readerJob: Job? = null
    private var demoMode = false
    private val demoEmulator = DemoEarbudsEmulator()

    private val _isConnected = MutableStateFlow(false)
    override val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val _notifications = MutableSharedFlow<EncoFrame>(extraBufferCapacity = 32)
    override val notifications: SharedFlow<EncoFrame> = _notifications.asSharedFlow()

    private val _packetLogs = MutableStateFlow<List<PacketLogEntry>>(emptyList())
    override val packetLogs: StateFlow<List<PacketLogEntry>> = _packetLogs.asStateFlow()

    private fun adapter(): BluetoothAdapter? =
        context.getSystemService(BluetoothManager::class.java)?.adapter

    @SuppressLint("MissingPermission")
    fun listBondedDevices(): List<DiscoveredDevice> {
        val bonded = runCatching { adapter()?.bondedDevices.orEmpty() }.getOrDefault(emptySet())
        val mapped = bonded.map { dev ->
            val name = dev.name ?: dev.address
            DiscoveredDevice(
                name = name,
                address = dev.address,
                matchedModel = DeviceCatalog.matchByName(name)
            )
        }.sortedWith(
            compareByDescending<DiscoveredDevice> { DeviceCatalog.isLikelyHeyMelodyDevice(it.name) }
                .thenBy { it.name.lowercase() }
        )
        return mapped
    }

    @SuppressLint("MissingPermission")
    suspend fun connect(address: String): Result<Unit> = withContext(Dispatchers.IO) {
        disconnect()
        if (address == DemoEarbudsEmulator.DEMO_ADDRESS) {
            demoMode = true
            _isConnected.value = true
            appendLog("RX", "Conectado a emulador virtual OnePlus Buds 4 (OpenFW)", "")
            return@withContext Result.success(Unit)
        }

        val btAdapter = adapter() ?: return@withContext Result.failure(
            IllegalStateException("Bluetooth no disponible en este dispositivo")
        )
        val device: BluetoothDevice = try {
            btAdapter.getRemoteDevice(address)
        } catch (e: IllegalArgumentException) {
            return@withContext Result.failure(e)
        }

        val uuidsToTry = listOf(UUID_ENCO_LINK, UUID_STANDARD_SPP)
        var lastError: Throwable? = null
        for (uuid in uuidsToTry) {
            try {
                runCatching { btAdapter.cancelDiscovery() }
                val s = device.createRfcommSocketToServiceRecord(uuid)
                s.connect()
                socket = s
                demoMode = false
                decoder.reset()
                _isConnected.value = true
                appendLog("RX", "RFCOMM conectado vía $uuid", "")
                startReaderLoop(s)
                return@withContext Result.success(Unit)
            } catch (e: Exception) {
                lastError = e
            }
        }
        Result.failure(lastError ?: IOException("No se pudo abrir socket RFCOMM enco_link"))
    }

    override suspend fun request(opcode: Int, payload: ByteArray, timeoutMs: Long): EncoFrame? {
        if (!_isConnected.value) return null
        val seq = seqCounter.getAndIncrement() and 0xFF
        val wire = EncoLinkCodec.encode(opcode, seq, payload)
        appendLog("TX", "${EncoLinkOpcodes.nameOf(opcode)} seq=$seq (${payload.size}B)", EncoLinkCodec.toHex(wire))

        if (demoMode) {
            delay(if (opcode == EncoLinkOpcodes.OTA_UPGRADE_DATA) 2L else 35L)
            val rsp = demoEmulator.handle(EncoFrame(opcode, seq, payload)) { notif ->
                scope.launch {
                    delay(2000L)
                    if (demoMode && _isConnected.value) {
                        appendLog("RX", "${EncoLinkOpcodes.nameOf(notif.opcode)} seq=${notif.seq} (${notif.payload.size}B)", EncoLinkCodec.toHex(notif.payload))
                        _notifications.tryEmit(notif)
                    }
                }
            }
            val rspWire = EncoLinkCodec.encode(rsp.opcode, rsp.seq, rsp.payload)
            appendLog("RX", "${EncoLinkOpcodes.nameOf(rsp.opcode)} seq=${rsp.seq} (${rsp.payload.size}B)", EncoLinkCodec.toHex(rspWire))
            return rsp
        }

        val expectedOpcode = opcode or EncoLinkOpcodes.RESPONSE_FLAG
        val key = keyOf(expectedOpcode, seq)
        val deferred = CompletableDeferred<EncoFrame>()
        pending[key] = deferred

        try {
            writeMutex.withLock {
                withContext(Dispatchers.IO) {
                    val out = socket?.outputStream ?: throw IOException("Socket desconectado")
                    out.write(wire)
                    out.flush()
                }
            }
            return withTimeoutOrNull(timeoutMs) { deferred.await() }
        } catch (_: Exception) {
            return null
        } finally {
            pending.remove(key)
        }
    }

    override fun disconnect() {
        readerJob?.cancel()
        readerJob = null
        runCatching { socket?.close() }
        socket = null
        demoMode = false
        _isConnected.value = false
        pending.values.forEach { it.cancel() }
        pending.clear()
        decoder.reset()
    }

    private fun startReaderLoop(activeSocket: BluetoothSocket) {
        readerJob = scope.launch {
            val buf = ByteArray(1024)
            val input = activeSocket.inputStream
            try {
                while (isActive && _isConnected.value) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    val frames = decoder.feed(buf, read)
                    for (frame in frames) {
                        appendLog(
                            "RX",
                            "${EncoLinkOpcodes.nameOf(frame.opcode)} seq=${frame.seq} (${frame.payload.size}B)",
                            EncoLinkCodec.toHex(frame.payload)
                        )
                        val exactKey = keyOf(frame.opcode, frame.seq)
                        val waiter = pending.remove(exactKey)
                        if (waiter != null) {
                            waiter.complete(frame)
                        } else {
                            _notifications.tryEmit(frame)
                        }
                    }
                }
            } catch (_: IOException) {
                // Socket closed
            } finally {
                _isConnected.value = false
            }
        }
    }

    private fun keyOf(opcode: Int, seq: Int): Long =
        ((opcode.toLong() and 0xFFFFL) shl 8) or (seq.toLong() and 0xFFL)

    private fun appendLog(dir: String, summary: String, hex: String) {
        val next = (_packetLogs.value + PacketLogEntry(dir, summary, hex)).takeLast(MAX_LOG_ENTRIES)
        _packetLogs.value = next
    }
}

/**
 * In-app virtual OnePlus Buds 4 (OpenFW) device so every UI control, `0xAA` frame, and manual
 * OTA flow can be verified end-to-end even without physical earbuds paired.
 */
private class DemoEarbudsEmulator {
    companion object {
        const val DEMO_ADDRESS = "DE:M0:0B:04:01:08"
    }

    private var ancMask = AncMode.ANC_DEEP_SMART.mask
    private var eqId = 0
    private var bassLevel = 0
    private var promptVolume = 4
    private var hasGoldenSoundProfile = true
    private val customEqSlots = linkedMapOf(
        4 to org.openmelody.app.protocol.CustomEqProfile(
            id = 4,
            name = "Estudio",
            bands = listOf(
                org.openmelody.app.protocol.CustomEqBand(62, 2),
                org.openmelody.app.protocol.CustomEqBand(250, 1),
                org.openmelody.app.protocol.CustomEqBand(1000, 0),
                org.openmelody.app.protocol.CustomEqBand(4000, 2),
                org.openmelody.app.protocol.CustomEqBand(8000, 3),
                org.openmelody.app.protocol.CustomEqBand(16000, 1)
            )
        )
    )
    private val touchKeys = linkedMapOf(
        (1 to 1) to 0x01, // Left single tap -> Play/Pause
        (2 to 1) to 0x01, // Right single tap -> Play/Pause
        (1 to 2) to 0x06, // Left double tap -> Next track
        (2 to 2) to 0x06, // Right double tap -> Next track
        (1 to 3) to 0x05, // Left triple tap -> Previous track
        (2 to 3) to 0x05, // Right triple tap -> Previous track
        (1 to 4) to 0x08, // Left hold -> Noise control
        (2 to 4) to 0x08, // Right hold -> Noise control
        (1 to 5) to 0x07, // Left slide -> Volume
        (2 to 5) to 0x07  // Right slide -> Volume
    )
    private val features = mutableMapOf(
        FeatureSwitch.IN_EAR_DETECTION.id to true,
        FeatureSwitch.GAME_MODE.id to false,
        FeatureSwitch.PERSONAL_ANC.id to true,
        FeatureSwitch.CAMERA_SHUTTER.id to false,
        FeatureSwitch.GOLDEN_SOUND.id to false,
        FeatureSwitch.DUAL_CONNECTION.id to true,
        FeatureSwitch.HI_RES_LHDC.id to true,
        FeatureSwitch.SPATIAL_AUDIO.id to false,
        FeatureSwitch.BASS_ENGINE.id to true
    )

    fun handle(req: EncoFrame, emitAsyncNotif: (EncoFrame) -> Unit = {}): EncoFrame {
        val rspOp = req.opcode or EncoLinkOpcodes.RESPONSE_FLAG
        val payload = when (req.baseOpcode) {
            EncoLinkOpcodes.GET_REMOTE_BATTERY_LEVEL -> byteArrayOf(
                0x00, 0x03,
                0x01, 90.toByte(),            // Left 90%
                0x02, 85.toByte(),            // Right 85%
                0x03, (70 or 0x80).toByte()   // Case 70% charging
            )
            EncoLinkOpcodes.GET_REMOTE_VERSION -> byteArrayOf(0x00, 0x04) +
                "1,2,108,2,2,108,3,1,01,3,2,108".encodeToByteArray()
            EncoLinkOpcodes.GET_REMOTE_PRODUCT_ID -> byteArrayOf(0x00, 0x10, 0x8C.toByte(), 0x06)
            EncoLinkOpcodes.GET_KEY_FUNCTION -> {
                val out = mutableListOf<Byte>(0x00, touchKeys.size.toByte())
                touchKeys.forEach { (key, wireAction) ->
                    out.add(key.first.toByte())
                    out.add(0x01) // key_type = 1 (touch)
                    out.add(key.second.toByte())
                    out.add(wireAction.toByte())
                }
                out.toByteArray()
            }
            EncoLinkOpcodes.SET_KEY_FUNCTIONS -> {
                val count = req.payload.firstOrNull()?.toInt()?.and(0xFF) ?: 0
                var ok = count > 0
                var idx = 1
                repeat(count) {
                    if (idx + 3 >= req.payload.size) {
                        ok = false
                        return@repeat
                    }
                    val side = req.payload[idx].toInt() and 0xFF
                    val keyType = req.payload[idx + 1].toInt() and 0xFF
                    val gesture = req.payload[idx + 2].toInt() and 0xFF
                    val wireAction = req.payload[idx + 3].toInt() and 0xFF
                    idx += 4
                    if (side !in listOf(1, 2, 4) || keyType != 1 || gesture !in 1..6) {
                        ok = false
                    } else if (side == 4) {
                        touchKeys[1 to gesture] = wireAction
                        touchKeys[2 to gesture] = wireAction
                    } else {
                        touchKeys[side to gesture] = wireAction
                    }
                }
                byteArrayOf(if (ok) 0x00 else 0x02)
            }
            EncoLinkOpcodes.GET_NOISE_REDUCTION_INFO -> byteArrayOf(
                0x00, 0x01, 0x01,
                (ancMask and 0xFF).toByte(),
                ((ancMask ushr 8) and 0xFF).toByte()
            )
            EncoLinkOpcodes.SET_NOISE_REDUCTION_INFO -> {
                if (req.payload.size >= 4) {
                    ancMask = (req.payload[2].toInt() and 0xFF) or ((req.payload[3].toInt() and 0xFF) shl 8)
                }
                byteArrayOf(0x00)
            }
            EncoLinkOpcodes.GET_FEATURE_SWITCH -> {
                val count = req.payload.firstOrNull()?.toInt()?.and(0xFF) ?: 0
                val out = mutableListOf<Byte>(0x00, 0x00)
                var written = 0
                for (i in 0 until count) {
                    if (1 + i >= req.payload.size) break
                    val id = req.payload[1 + i].toInt() and 0xFF
                    if (features.containsKey(id)) {
                        out.add(id.toByte())
                        out.add(if (features[id] == true) 1 else 0)
                        written++
                    }
                }
                out[1] = written.toByte()
                out.toByteArray()
            }
            EncoLinkOpcodes.SET_FEATURE_SWITCH -> {
                if (req.payload.size >= 2) {
                    features[req.payload[0].toInt() and 0xFF] = (req.payload[1].toInt() and 0xFF) != 0
                }
                byteArrayOf(0x00)
            }
            EncoLinkOpcodes.GET_EQ_ID -> byteArrayOf(0x00, eqId.toByte())
            EncoLinkOpcodes.SET_EQ_ID -> {
                if (req.payload.isNotEmpty()) eqId = req.payload[0].toInt() and 0xFF
                byteArrayOf(0x00)
            }
            EncoLinkOpcodes.GET_PERSONALIZED_EQ -> {
                val out = mutableListOf<Byte>(0x00, customEqSlots.size.toByte())
                customEqSlots.values.forEach { prof ->
                    val nameBytes = prof.name.encodeToByteArray()
                    out.add(if (eqId == prof.id) 1 else 0)
                    out.add(prof.meta0.toByte())
                    out.add(prof.meta1.toByte())
                    out.add(prof.id.toByte())
                    out.add(nameBytes.size.toByte())
                    nameBytes.forEach { out.add(it) }
                    out.add(prof.bands.size.toByte())
                    prof.bands.forEach { b ->
                        out.add((b.freqHz and 0xFF).toByte())
                        out.add(((b.freqHz ushr 8) and 0xFF).toByte())
                        out.add(b.gainDb.coerceIn(-6, 6).toByte())
                    }
                }
                out.toByteArray()
            }
            EncoLinkOpcodes.SET_PERSONALIZED_EQ_CMD -> {
                val op = req.payload.firstOrNull()?.toInt()?.and(0xFF) ?: 0
                if (op == 5) {
                    customEqSlots.clear()
                    if (eqId >= 4) eqId = 0
                    byteArrayOf(0x00, 0x00)
                } else if (req.payload.size >= 6) {
                    val meta0 = req.payload[1].toInt() and 0xFF
                    val meta1 = req.payload[2].toInt() and 0xFF
                    var slotId = req.payload[3].toInt() and 0xFF
                    val nameLen = req.payload[4].toInt() and 0xFF
                    val nameEnd = minOf(5 + nameLen, req.payload.size)
                    val name = req.payload.copyOfRange(5, nameEnd).decodeToString().ifEmpty { "Personalizado" }
                    val bands = mutableListOf<org.openmelody.app.protocol.CustomEqBand>()
                    if (nameEnd < req.payload.size) {
                        val bCount = req.payload[nameEnd].toInt() and 0xFF
                        var p = nameEnd + 1
                        repeat(bCount) {
                            if (p + 2 < req.payload.size) {
                                val f = (req.payload[p].toInt() and 0xFF) or ((req.payload[p + 1].toInt() and 0xFF) shl 8)
                                val g = req.payload[p + 2].toInt().coerceIn(-6, 6)
                                bands.add(org.openmelody.app.protocol.CustomEqBand(f, g))
                                p += 3
                            }
                        }
                    }
                    when (op) {
                        1 -> {
                            slotId = listOf(4, 5, 6).firstOrNull { it !in customEqSlots } ?: 4
                            customEqSlots[slotId] = org.openmelody.app.protocol.CustomEqProfile(slotId, name, bands, false, meta0, meta1)
                        }
                        2 -> {
                            if (slotId !in 4..6) slotId = listOf(4, 5, 6).firstOrNull { it !in customEqSlots } ?: 4
                            customEqSlots[slotId] = org.openmelody.app.protocol.CustomEqProfile(slotId, name, bands, true, meta0, meta1)
                            eqId = slotId
                        }
                        3 -> {
                            customEqSlots.remove(slotId)
                            if (eqId == slotId) eqId = 0
                        }
                        4 -> {
                            if (slotId in 4..6) {
                                customEqSlots[slotId] = org.openmelody.app.protocol.CustomEqProfile(slotId, name, bands, eqId == slotId, meta0, meta1)
                            }
                        }
                    }
                    byteArrayOf(0x00, slotId.toByte())
                } else {
                    byteArrayOf(0x02, 0x00)
                }
            }
            EncoLinkOpcodes.GET_MULTI_CONNECT_INFO -> {
                fun encodeDev(mac: ByteArray, connected: Boolean, isCurrent: Boolean, name: String): ByteArray {
                    val nb = name.encodeToByteArray()
                    return mac + byteArrayOf(
                        (nb.size + 3).toByte(),
                        if (connected) 0x02 else 0x00,
                        if (isCurrent) 0x01 else 0x00,
                        nb.size.toByte()
                    ) + nb
                }
                byteArrayOf(0x00, 0x02) +
                    encodeDev(byteArrayOf(0xAA.toByte(), 0xBB.toByte(), 0xCC.toByte(), 0x11, 0x22, 0x33), true, true, "Pixel / Android") +
                    encodeDev(byteArrayOf(0xDE.toByte(), 0xAD.toByte(), 0xBE.toByte(), 0xEF.toByte(), 0x01, 0x02), true, false, "Portátil Linux")
            }
            EncoLinkOpcodes.START_COMPACTNESS_DETECTION -> {
                val start = (req.payload.firstOrNull()?.toInt()?.and(0xFF) ?: 0) != 0
                if (start) {
                    emitAsyncNotif(
                        EncoFrame(
                            opcode = EncoLinkOpcodes.NOTIFICATION_EVENT,
                            seq = req.seq,
                            payload = byteArrayOf(0x04, 0x01, 0x01, 0x02, 0x01) // Left=Good, Right=Good
                        )
                    )
                }
                byteArrayOf(0x00)
            }
            EncoLinkOpcodes.HE_GET_RESULT -> byteArrayOf(if (hasGoldenSoundProfile) 0x00 else 0x01, 0x03)
            EncoLinkOpcodes.SET_HE -> {
                val mode = req.payload.firstOrNull()?.toInt()?.and(0xFF) ?: 0
                val on = (req.payload.getOrNull(1)?.toInt()?.and(0xFF) ?: 0) != 0
                if ((mode == 4 || mode == 2) && on) hasGoldenSoundProfile = true
                byteArrayOf(0x00)
            }
            EncoLinkOpcodes.REGISTER_ALL_NOTIFICATION -> byteArrayOf(0x00)
            EncoLinkOpcodes.GET_BASS_ENGINE_STATUS -> byteArrayOf(0x00, bassLevel.toByte())
            EncoLinkOpcodes.SET_BASS_ENGINE_VALUE -> {
                if (req.payload.isNotEmpty()) bassLevel = req.payload[0].toInt()
                byteArrayOf(0x00)
            }
            EncoLinkOpcodes.GET_PROMPT_VOLUME -> byteArrayOf(0x00, promptVolume.toByte())
            EncoLinkOpcodes.SET_PROMPT_VOLUME -> {
                if (req.payload.isNotEmpty()) promptVolume = (req.payload[0].toInt() and 0xFF).coerceIn(1, 10)
                byteArrayOf(0x00, promptVolume.toByte())
            }
            EncoLinkOpcodes.SET_FIND_MODE -> byteArrayOf(0x00)
            EncoLinkOpcodes.OPENFW_GET_INFO -> byteArrayOf(0x00, 0x01, 0x00, 0x0F)
            EncoLinkOpcodes.OPENFW_SET_EQ_BAND,
            EncoLinkOpcodes.OPENFW_SET_ANC_PROFILE,
            EncoLinkOpcodes.OPENFW_SET_POWER_POLICY -> byteArrayOf(0x00)
            EncoLinkOpcodes.OTA_UPGRADE_SYS -> byteArrayOf(
                0x00, 0x00, 0x00, 0x01, 0x80.toByte(), 0x8E.toByte(), 0x00, 0x00, 0xD0.toByte(), 0x11,
                0x00, 0x00, 0x00, 0x00
            )
            EncoLinkOpcodes.OTA_UPGRADE_START -> byteArrayOf(0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00)
            EncoLinkOpcodes.OTA_UPGRADE_DATA -> byteArrayOf(0x00, 0x00, 0x00)
            EncoLinkOpcodes.OTA_UPGRADE_BLOCK_VERIFY -> byteArrayOf(0x00)
            EncoLinkOpcodes.OTA_UPGRADE_IS_VALIDATION_DONE -> byteArrayOf(0x00, 0x00, 0x00)
            EncoLinkOpcodes.OTA_UPGRADE_COMMIT,
            EncoLinkOpcodes.OTA_UPGRADE_ABORT -> byteArrayOf(0x00)
            else -> byteArrayOf(0x00)
        }
        return EncoFrame(opcode = rspOp, seq = req.seq, payload = payload)
    }
}
