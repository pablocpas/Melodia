package org.openmelody.app.protocol

import java.io.ByteArrayOutputStream

/**
 * Exact binary wire framing for OPPO / OnePlus HeyMelody `enco_link` protocol.
 *
 * Verified directly against OnePlus Buds 4 v108 (`FUN_2c0f0aa8` and opcode table @ `0x2C22505C`):
 * - Short frame (`payload.size <= 120`):
 *     [0xAA][len = payload.size + 7 (1B)][0x00][0x00][opcode u16 LE][seq u8][payloadLen u16 LE][payload]
 * - Long frame (`payload.size >= 121`):
 *     [0xAA][((len & 0x7F) | 0x80)][(len >> 7) & 0xFF][0x00][0x00][opcode u16 LE][seq u8][payloadLen u16 LE][payload]
 * - Bit 15 (`0x8000`) of opcode indicates a response frame from the earbuds.
 */
object EncoLinkOpcodes {
    const val MAGIC: Byte = 0xAA.toByte()
    const val SHORT_MAX_PAYLOAD = 120
    const val RESPONSE_FLAG = 0x8000

    // Queries (0x01xx)
    const val GET_REMOTE_CAPABILITIES = 0x0100
    const val GET_REMOTE_MTU = 0x0101
    const val GET_REMOTE_VID = 0x0102
    const val GET_REMOTE_DID = 0x0103
    const val GET_PROTOCOL_VERSION = 0x0104
    const val GET_REMOTE_VERSION = 0x0105
    const val GET_REMOTE_BATTERY_LEVEL = 0x0106
    const val GET_UPGRADE_CAPABILITY = 0x0107
    const val GET_KEY_FUNCTION = 0x0108
    const val GET_EARBUDS_STATUS = 0x0109
    const val GET_NOISE_REDUCTION_INFO = 0x010C
    const val GET_FEATURE_SWITCH = 0x010D
    const val GET_REMOTE_PRODUCT_ID = 0x010E
    const val GET_EQ_ID = 0x010F
    const val GET_MULTI_CONNECT_INFO = 0x0112
    const val GET_CODEC_TYPE = 0x0114
    const val HE_GET_RESULT = 0x0115
    const val HE_GET_FILTER = 0x0116
    const val GET_DEVICE_CAPA = 0x011C
    const val GET_EAR_SCAN_RESULT = 0x011E
    const val GET_EAR_SCAN_FILTER = 0x011F
    const val GET_PERSONALIZED_EQ = 0x0122
    const val GET_SUPPORT_CODEC = 0x0123
    const val GET_BASS_ENGINE_STATUS = 0x0124
    const val GET_PROMPT_VOLUME = 0x0130

    // Notifications (0x02xx)
    const val GET_NOTIFICATION_CAPABILITY = 0x0200
    const val REGISTER_NOTIFICATION = 0x0201
    const val NOTIFICATION_EVENT = 0x0204
    const val REGISTER_ALL_NOTIFICATION = 0x0205

    // Manual OTA Update (0x03xx)
    const val OTA_UPGRADE_SYS = 0x0300
    const val OTA_UPGRADE_START = 0x0301
    const val OTA_UPGRADE_DATA = 0x0302
    const val OTA_UPGRADE_BLOCK_VERIFY = 0x0303
    const val OTA_UPGRADE_IS_VALIDATION_DONE = 0x0304
    const val OTA_UPGRADE_TRANSFER_COMPLETE = 0x0305
    const val OTA_UPGRADE_COMMIT = 0x0306
    const val OTA_UPGRADE_ABORT = 0x0307
    const val OTA_UPGRADE_ERROR = 0x0308

    // Configuration Setters (0x04xx)
    const val SET_FIND_MODE = 0x0400
    const val SET_KEY_FUNCTIONS = 0x0401
    const val SET_FEATURE_SWITCH = 0x0403
    const val SET_NOISE_REDUCTION_INFO = 0x0404
    const val START_COMPACTNESS_DETECTION = 0x0405
    const val SET_EQ_ID = 0x0406
    const val SET_RELATED_DEVICE_INFO = 0x0408
    const val SYNC_UTC_TIME = 0x0409
    const val SET_HE = 0x040D
    const val DO_HE_TEST = 0x040E
    const val PROCESS_EAR_SCAN_RESULT_APPLY = 0x0415
    const val SET_PERSONALIZED_EQ_CMD = 0x0418
    const val SET_CODEC_CONFIG = 0x041A
    const val SET_BASS_ENGINE_VALUE = 0x041B
    const val SYNC_DEVICE_TYPE = 0x041F
    const val SET_PROMPT_VOLUME = 0x0427

    // OpenFW custom extensions (unused 0x0Exx range in stock firmware)
    const val OPENFW_GET_INFO = 0x0E00
    const val OPENFW_SET_EQ_BAND = 0x0E01
    const val OPENFW_SET_ANC_PROFILE = 0x0E02
    const val OPENFW_SET_POWER_POLICY = 0x0E03

    fun nameOf(opcode: Int): String {
        val base = opcode and 0x7FFF
        val prefix = if ((opcode and RESPONSE_FLAG) != 0) "RSP_" else ""
        val label = when (base) {
            GET_REMOTE_CAPABILITIES -> "GET_REMOTE_CAPABILITIES"
            GET_REMOTE_MTU -> "GET_REMOTE_MTU"
            GET_REMOTE_VERSION -> "GET_REMOTE_VERSION"
            GET_REMOTE_BATTERY_LEVEL -> "GET_REMOTE_BATTERY_LEVEL"
            GET_KEY_FUNCTION -> "GET_KEY_FUNCTION"
            GET_NOISE_REDUCTION_INFO -> "GET_NOISE_REDUCTION_INFO"
            GET_FEATURE_SWITCH -> "GET_FEATURE_SWITCH"
            GET_REMOTE_PRODUCT_ID -> "GET_REMOTE_PRODUCT_ID"
            GET_EQ_ID -> "GET_EQ_ID"
            GET_MULTI_CONNECT_INFO -> "GET_MULTI_CONNECT_INFO"
            GET_CODEC_TYPE -> "GET_CODEC_TYPE"
            HE_GET_RESULT -> "HE_GET_RESULT"
            GET_DEVICE_CAPA -> "GET_DEVICE_CAPA"
            GET_EAR_SCAN_RESULT -> "GET_EAR_SCAN_RESULT"
            GET_PERSONALIZED_EQ -> "GET_PERSONALIZED_EQ"
            GET_BASS_ENGINE_STATUS -> "GET_BASS_ENGINE_STATUS"
            GET_PROMPT_VOLUME -> "GET_PROMPT_VOLUME"
            NOTIFICATION_EVENT -> "NOTIFICATION_EVENT"
            REGISTER_ALL_NOTIFICATION -> "REGISTER_ALL_NOTIFICATION"
            OTA_UPGRADE_SYS -> "OTA_UPGRADE_SYS"
            OTA_UPGRADE_START -> "OTA_UPGRADE_START"
            OTA_UPGRADE_DATA -> "OTA_UPGRADE_DATA"
            OTA_UPGRADE_BLOCK_VERIFY -> "OTA_UPGRADE_BLOCK_VERIFY"
            OTA_UPGRADE_IS_VALIDATION_DONE -> "OTA_UPGRADE_IS_VALIDATION_DONE"
            OTA_UPGRADE_TRANSFER_COMPLETE -> "OTA_UPGRADE_TRANSFER_COMPLETE"
            OTA_UPGRADE_COMMIT -> "OTA_UPGRADE_COMMIT"
            OTA_UPGRADE_ABORT -> "OTA_UPGRADE_ABORT"
            OTA_UPGRADE_ERROR -> "OTA_UPGRADE_ERROR"
            SET_FIND_MODE -> "SET_FIND_MODE"
            SET_KEY_FUNCTIONS -> "SET_KEY_FUNCTIONS"
            SET_FEATURE_SWITCH -> "SET_FEATURE_SWITCH"
            SET_NOISE_REDUCTION_INFO -> "SET_NOISE_REDUCTION_INFO"
            START_COMPACTNESS_DETECTION -> "START_COMPACTNESS_DETECTION"
            SET_EQ_ID -> "SET_EQ_ID"
            SET_HE -> "SET_HE"
            DO_HE_TEST -> "DO_HE_TEST"
            PROCESS_EAR_SCAN_RESULT_APPLY -> "PROCESS_EAR_SCAN_RESULT_APPLY"
            SET_PERSONALIZED_EQ_CMD -> "SET_PERSONALIZED_EQ_CMD"
            SET_CODEC_CONFIG -> "SET_CODEC_CONFIG"
            SET_BASS_ENGINE_VALUE -> "SET_BASS_ENGINE_VALUE"
            SYNC_DEVICE_TYPE -> "SYNC_DEVICE_TYPE"
            SET_PROMPT_VOLUME -> "SET_PROMPT_VOLUME"
            OPENFW_GET_INFO -> "OPENFW_GET_INFO"
            OPENFW_SET_EQ_BAND -> "OPENFW_SET_EQ_BAND"
            OPENFW_SET_ANC_PROFILE -> "OPENFW_SET_ANC_PROFILE"
            OPENFW_SET_POWER_POLICY -> "OPENFW_SET_POWER_POLICY"
            else -> "OP_0x%04X".format(base)
        }
        return prefix + label
    }
}

data class EncoFrame(
    val opcode: Int,
    val seq: Int,
    val payload: ByteArray,
    val flags: Int = 0
) {
    val baseOpcode: Int get() = opcode and 0x7FFF
    val isResponse: Boolean get() = (opcode and EncoLinkOpcodes.RESPONSE_FLAG) != 0

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is EncoFrame) return false
        return opcode == other.opcode &&
            seq == other.seq &&
            flags == other.flags &&
            payload.contentEquals(other.payload)
    }

    override fun hashCode(): Int {
        var result = opcode
        result = 31 * result + seq
        result = 31 * result + flags
        result = 31 * result + payload.contentHashCode()
        return result
    }
}

object EncoLinkCodec {
    fun encode(opcode: Int, seq: Int, payload: ByteArray = ByteArray(0)): ByteArray {
        val payloadLen = payload.size
        require(payloadLen <= 0x3FF8) { "Payload too large for 2-byte LEB128 framing: $payloadLen" }

        val bodyLen = payloadLen + 7
        val headerLen = if (payloadLen <= EncoLinkOpcodes.SHORT_MAX_PAYLOAD) 9 else 10
        val out = ByteArray(headerLen + payloadLen)
        var pos = 0
        out[pos++] = EncoLinkOpcodes.MAGIC
        if (payloadLen <= EncoLinkOpcodes.SHORT_MAX_PAYLOAD) {
            out[pos++] = (bodyLen and 0x7F).toByte()
        } else {
            out[pos++] = ((bodyLen and 0x7F) or 0x80).toByte()
            out[pos++] = ((bodyLen ushr 7) and 0xFF).toByte()
        }
        // Flags (2 bytes, 0x00 0x00)
        out[pos++] = 0
        out[pos++] = 0
        // Opcode (uint16 LE)
        out[pos++] = (opcode and 0xFF).toByte()
        out[pos++] = ((opcode ushr 8) and 0xFF).toByte()
        // Seq (uint8)
        out[pos++] = (seq and 0xFF).toByte()
        // Payload length (uint16 LE)
        out[pos++] = (payloadLen and 0xFF).toByte()
        out[pos++] = ((payloadLen ushr 8) and 0xFF).toByte()
        payload.copyInto(out, destinationOffset = pos)
        return out
    }

    /**
     * Attempts to decode one frame starting at [offset].
     * Returns `Pair(frame, totalConsumedBytes)` or `null` if more bytes are needed.
     * Throws [IllegalArgumentException] on invalid magic or inconsistent length fields.
     */
    fun decodeOne(buf: ByteArray, offset: Int = 0, length: Int = buf.size - offset): Pair<EncoFrame, Int>? {
        if (length < 9) return null
        if (buf[offset] != EncoLinkOpcodes.MAGIC) {
            throw IllegalArgumentException("Bad magic 0x%02X (expected 0xAA)".format(buf[offset]))
        }
        val b1 = buf[offset + 1].toInt() and 0xFF
        val varintLen: Int
        val headerLen: Int
        if ((b1 and 0x80) == 0) {
            varintLen = b1
            headerLen = 9
        } else {
            if (length < 10) return null
            val b2 = buf[offset + 2].toInt() and 0xFF
            varintLen = (b1 and 0x7F) or (b2 shl 7)
            headerLen = 10
        }

        val flags = ((buf[offset + headerLen - 7].toInt() and 0xFF) shl 8) or
            (buf[offset + headerLen - 6].toInt() and 0xFF)
        val opcode = (buf[offset + headerLen - 5].toInt() and 0xFF) or
            ((buf[offset + headerLen - 4].toInt() and 0xFF) shl 8)
        val seq = buf[offset + headerLen - 3].toInt() and 0xFF
        val payloadLen = (buf[offset + headerLen - 2].toInt() and 0xFF) or
            ((buf[offset + headerLen - 1].toInt() and 0xFF) shl 8)

        if (payloadLen + 7 != varintLen) {
            throw IllegalArgumentException(
                "Frame length mismatch: varint=$varintLen vs payload+7=${payloadLen + 7}"
            )
        }
        val totalLen = headerLen + payloadLen
        if (length < totalLen) return null

        val payload = buf.copyOfRange(offset + headerLen, offset + totalLen)
        return EncoFrame(opcode = opcode, seq = seq, payload = payload, flags = flags) to totalLen
    }

    fun toHex(bytes: ByteArray, maxBytes: Int = 48): String {
        val count = minOf(bytes.size, maxBytes)
        val sb = StringBuilder(count * 3)
        for (i in 0 until count) {
            if (i > 0) sb.append(' ')
            sb.append("%02X".format(bytes[i]))
        }
        if (bytes.size > maxBytes) sb.append(" ...")
        return sb.toString()
    }
}

/**
 * Reassembles complete [EncoFrame]s from arbitrary fragmented Bluetooth RFCOMM byte reads.
 */
class EncoStreamDecoder {
    private val buffer = ByteArrayOutputStream()

    fun feed(chunk: ByteArray, length: Int = chunk.size): List<EncoFrame> {
        if (length <= 0) return emptyList()
        buffer.write(chunk, 0, length)
        val data = buffer.toByteArray()
        val frames = mutableListOf<EncoFrame>()
        var cursor = 0

        while (cursor < data.size) {
            // Re-sync to next 0xAA magic byte if stream noise occurs
            if (data[cursor] != EncoLinkOpcodes.MAGIC) {
                cursor++
                continue
            }
            val remaining = data.size - cursor
            val decoded = try {
                EncoLinkCodec.decodeOne(data, cursor, remaining)
            } catch (_: IllegalArgumentException) {
                // Corrupt header; skip this 0xAA and keep scanning
                cursor++
                continue
            }
            if (decoded == null) break
            frames.add(decoded.first)
            cursor += decoded.second
        }

        buffer.reset()
        if (cursor < data.size) {
            buffer.write(data, cursor, data.size - cursor)
        }
        return frames
    }

    fun reset() {
        buffer.reset()
    }
}
