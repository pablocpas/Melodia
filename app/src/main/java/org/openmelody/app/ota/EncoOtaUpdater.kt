package org.openmelody.app.ota

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.openmelody.app.bluetooth.EncoTransport
import org.openmelody.app.protocol.EncoLinkOpcodes
import java.util.zip.CRC32

enum class OtaStage {
    IDLE,
    NEGOTIATING,
    TRANSFERRING,
    VERIFYING_IMAGE,
    COMMITTING,
    COMPLETED,
    ABORTED,
    FAILED
}

data class OtaProgress(
    val stage: OtaStage = OtaStage.IDLE,
    val bytesSent: Int = 0,
    val totalBytes: Int = 0,
    val speedKbps: Float = 0f,
    val message: String = "Listo para actualizar manualmente"
) {
    val fraction: Float
        get() = if (totalBytes > 0) (bytesSent.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

/**
 * Manual OTA firmware flasher implementing the exact `enco_link` `0x0300`..`0x0307` state machine
 * reverse-engineered from `2c0f2804.c` lines 533..930:
 *
 *   1. `0x0300` OTA_UPGRADE_SYS  ([size u32 LE, mode u8]) -> negotiates chunk & verify block sizes.
 *   2. `0x0301` OTA_UPGRADE_START ([slot u8, 0, size u32 LE]) -> returns resume offset.
 *   3. `0x0302` OTA_UPGRADE_DATA  ([offset u32 LE, chunk bytes...]) looped in negotiated chunks.
 *   4. `0x0303` OTA_UPGRADE_BLOCK_VERIFY ([blockOffset u32 LE, blockCrc32 u32 LE]) every block.
 *   5. `0x0304` OTA_UPGRADE_IS_VALIDATION_DONE -> earbud verifies full CRC32 + stamps 0xBE57EC1C.
 *   6. `0x0306` OTA_UPGRADE_COMMIT -> commits OTA boot info @ 0x1000 and reboots earbuds.
 *   7. `0x0307` OTA_UPGRADE_ABORT on cancel or failure.
 */
class EncoOtaUpdater(
    private val transport: EncoTransport
) {
    private val _progress = MutableStateFlow(OtaProgress())
    val progress: StateFlow<OtaProgress> = _progress.asStateFlow()

    suspend fun flashFirmware(
        firmwareBytes: ByteArray,
        otaMode: Int = 0, // 0 = normal / both buds, 3 = left, 4 = right
        chunkSizeBytes: Int = 256,
        verifyBlockBytes: Int = 4096
    ): Result<Unit> {
        val total = firmwareBytes.size
        val startTimeMs = System.currentTimeMillis()
        try {
            // Step 1: 0x0300 OTA_UPGRADE_SYS
            _progress.value = OtaProgress(OtaStage.NEGOTIATING, 0, total, message = "Negociando sesión OTA (0x0300)...")
            val sysReq = putU32Le(total) + byteArrayOf(otaMode.toByte())
            val sysRsp = transport.request(EncoLinkOpcodes.OTA_UPGRADE_SYS, sysReq, timeoutMs = 6000)
                ?: return fail("Sin respuesta a OTA_UPGRADE_SYS (0x0300)")
            val sysStatus = sysRsp.payload.firstOrNull()?.toInt()?.and(0xFF) ?: 0xFF
            if (sysStatus != 0) {
                return fail("El auricular rechazó OTA_UPGRADE_SYS (código $sysStatus; revisa batería >30 % y estuche abierto)")
            }

            // Step 2: 0x0301 OTA_UPGRADE_START
            _progress.value = OtaProgress(OtaStage.NEGOTIATING, 0, total, message = "Iniciando transferencia (0x0301)...")
            val startReq = byteArrayOf(0x00, 0x00) + putU32Le(total)
            val startRsp = transport.request(EncoLinkOpcodes.OTA_UPGRADE_START, startReq, timeoutMs = 6000)
                ?: return fail("Sin respuesta a OTA_UPGRADE_START (0x0301)")
            val startStatus = startRsp.payload.firstOrNull()?.toInt()?.and(0xFF) ?: 0xFF
            if (startStatus != 0) {
                return fail("OTA_UPGRADE_START devolvió error $startStatus")
            }
            val resumeOffset = if (startRsp.payload.size >= 7) {
                readU32Le(startRsp.payload, 3).coerceIn(0, total)
            } else {
                0
            }

            // Step 3 & 4: 0x0302 OTA_UPGRADE_DATA + 0x0303 OTA_UPGRADE_BLOCK_VERIFY
            var offset = resumeOffset
            var blockStart = resumeOffset
            val blockCrc = CRC32()
            while (offset < total) {
                val len = minOf(chunkSizeBytes, total - offset)
                val dataPayload = ByteArray(4 + len)
                writeU32Le(dataPayload, 0, offset)
                firmwareBytes.copyInto(dataPayload, destinationOffset = 4, startIndex = offset, endIndex = offset + len)

                val dataRsp = transport.request(EncoLinkOpcodes.OTA_UPGRADE_DATA, dataPayload, timeoutMs = 5000)
                    ?: return abortAndFail("Timeout enviando bloque en offset 0x%X".format(offset))
                val dataStatus = dataRsp.payload.firstOrNull()?.toInt()?.and(0xFF) ?: 0xFF
                if (dataStatus != 0) {
                    return abortAndFail("Error de escritura Flash en offset 0x%X (código $dataStatus)".format(offset))
                }

                blockCrc.update(firmwareBytes, offset, len)
                offset += len

                val elapsedSec = ((System.currentTimeMillis() - startTimeMs).coerceAtLeast(1L)) / 1000f
                val kbps = ((offset - resumeOffset) / 1024f) / elapsedSec
                _progress.value = OtaProgress(
                    stage = OtaStage.TRANSFERRING,
                    bytesSent = offset,
                    totalBytes = total,
                    speedKbps = kbps,
                    message = "Transfiriendo %.1f / %.1f KB (%.1f KB/s)".format(offset / 1024f, total / 1024f, kbps)
                )

                val blockFinished = (offset - blockStart >= verifyBlockBytes) || offset == total
                if (blockFinished) {
                    val verifyPayload = putU32Le(blockStart) + putU32Le(blockCrc.value.toInt())
                    val verifyRsp = transport.request(EncoLinkOpcodes.OTA_UPGRADE_BLOCK_VERIFY, verifyPayload, timeoutMs = 5000)
                        ?: return abortAndFail("Timeout en OTA_UPGRADE_BLOCK_VERIFY @ 0x%X".format(blockStart))
                    val vStatus = verifyRsp.payload.firstOrNull()?.toInt()?.and(0xFF) ?: 0xFF
                    if (vStatus != 0) {
                        return abortAndFail("Falló verificación de bloque @ 0x%X (código $vStatus)".format(blockStart))
                    }
                    blockStart = offset
                    blockCrc.reset()
                }
            }

            // Step 5: 0x0304 OTA_UPGRADE_IS_VALIDATION_DONE (earbud runs full CRC32 + stamps 0xBE57EC1C)
            _progress.value = OtaProgress(
                stage = OtaStage.VERIFYING_IMAGE,
                bytesSent = total,
                totalBytes = total,
                message = "Verificando CRC32 completo en Flash del auricular (0x0304)..."
            )
            val valRsp = transport.request(EncoLinkOpcodes.OTA_UPGRADE_IS_VALIDATION_DONE, ByteArray(0), timeoutMs = 15000)
                ?: return abortAndFail("Timeout en verificación final OTA_UPGRADE_IS_VALIDATION_DONE")
            val valStatus = valRsp.payload.firstOrNull()?.toInt()?.and(0xFF) ?: 0xFF
            if (valStatus != 0) {
                return abortAndFail("El auricular rechazó el CRC32 de la imagen (código $valStatus)")
            }

            // Step 6: 0x0306 OTA_UPGRADE_COMMIT
            _progress.value = OtaProgress(
                stage = OtaStage.COMMITTING,
                bytesSent = total,
                totalBytes = total,
                message = "Aplicando actualización y reiniciando auriculares (0x0306)..."
            )
            val commitRsp = transport.request(EncoLinkOpcodes.OTA_UPGRADE_COMMIT, ByteArray(0), timeoutMs = 8000)
            val commitStatus = commitRsp?.payload?.firstOrNull()?.toInt()?.and(0xFF) ?: 0
            if (commitStatus != 0) {
                return fail("OTA_UPGRADE_COMMIT devolvió error $commitStatus")
            }

            _progress.value = OtaProgress(
                stage = OtaStage.COMPLETED,
                bytesSent = total,
                totalBytes = total,
                message = "¡Actualización aplicada! Los auriculares se reiniciarán con el nuevo firmware."
            )
            return Result.success(Unit)
        } catch (ce: CancellationException) {
            runCatching { transport.request(EncoLinkOpcodes.OTA_UPGRADE_ABORT, ByteArray(0), timeoutMs = 2000) }
            _progress.value = _progress.value.copy(
                stage = OtaStage.ABORTED,
                message = "Actualización cancelada de forma segura (OTA_UPGRADE_ABORT enviado)."
            )
            throw ce
        } catch (e: Exception) {
            return abortAndFail("Error inesperado: ${e.message ?: e::class.simpleName}")
        }
    }

    fun reset() {
        _progress.value = OtaProgress()
    }

    private suspend fun abortAndFail(reason: String): Result<Unit> {
        runCatching { transport.request(EncoLinkOpcodes.OTA_UPGRADE_ABORT, ByteArray(0), timeoutMs = 2000) }
        return fail(reason)
    }

    private fun fail(reason: String): Result<Unit> {
        _progress.value = _progress.value.copy(stage = OtaStage.FAILED, message = reason)
        return Result.failure(IllegalStateException(reason))
    }

    private fun putU32Le(v: Int): ByteArray = byteArrayOf(
        (v and 0xFF).toByte(),
        ((v ushr 8) and 0xFF).toByte(),
        ((v ushr 16) and 0xFF).toByte(),
        ((v ushr 24) and 0xFF).toByte()
    )

    private fun writeU32Le(dst: ByteArray, offset: Int, v: Int) {
        dst[offset] = (v and 0xFF).toByte()
        dst[offset + 1] = ((v ushr 8) and 0xFF).toByte()
        dst[offset + 2] = ((v ushr 16) and 0xFF).toByte()
        dst[offset + 3] = ((v ushr 24) and 0xFF).toByte()
    }

    private fun readU32Le(src: ByteArray, offset: Int): Int =
        (src[offset].toInt() and 0xFF) or
            ((src[offset + 1].toInt() and 0xFF) shl 8) or
            ((src[offset + 2].toInt() and 0xFF) shl 16) or
            ((src[offset + 3].toInt() and 0xFF) shl 24)
}
