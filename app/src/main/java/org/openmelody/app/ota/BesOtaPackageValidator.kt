package org.openmelody.app.ota

import java.nio.charset.StandardCharsets
import java.util.zip.CRC32

/**
 * Pre-flight validator for BES / HeyMelody manual OTA packages (`.bin`).
 *
 * Verified against OnePlus Buds 4 v108 (`FUN_2c0df300` / `FUN_2c0e1edc` in `ota_and_memory_map.md`):
 * - Package starts with 4-byte header `0xFFFFFFFF` (pre-staging) or `0xBE57EC1C` (BES magic).
 * - Tail (`last 0x400 bytes`) contains ASCII key=value metadata including `CRC32_OF_IMAGE=0xXXXXXXXX`.
 * - Outer IEEE CRC32 covers `[0 .. indexOf("CRC32_OF_IMAGE=0x") + 17)` inclusive of prefix.
 */
data class OtaPackageInfo(
    val fileName: String,
    val sizeBytes: Int,
    val headerMagicHex: String,
    val validHeaderMagic: Boolean,
    val declaredCrc32: Long?,
    val computedCrc32: Long?,
    val crcMatches: Boolean,
    val chip: String?,
    val kernel: String?,
    val swVersion: String?,
    val hwVersion: String?,
    val pidHex: String?,
    val pidInt: Int?,
    val buildDate: String?,
    val revInfo: String?,
    val lzmaBlockCount: Int,
    val warnings: List<String>
) {
    val isStructurallyValid: Boolean
        get() = validHeaderMagic && crcMatches && sizeBytes >= 1024
}

object BesOtaPackageValidator {
    private val CRC_PREFIX = "CRC32_OF_IMAGE=0x".toByteArray(StandardCharsets.US_ASCII)
    private const val MAGIC_FF = 0xFFFFFFFFL
    private const val MAGIC_BES = 0xBE57EC1CL

    fun inspect(fileName: String, data: ByteArray, connectedPid: Int? = null): OtaPackageInfo {
        val warnings = mutableListOf<String>()
        if (data.size < 64) {
            return OtaPackageInfo(
                fileName = fileName,
                sizeBytes = data.size,
                headerMagicHex = "N/A",
                validHeaderMagic = false,
                declaredCrc32 = null,
                computedCrc32 = null,
                crcMatches = false,
                chip = null,
                kernel = null,
                swVersion = null,
                hwVersion = null,
                pidHex = null,
                pidInt = null,
                buildDate = null,
                revInfo = null,
                lzmaBlockCount = 0,
                warnings = listOf("Archivo demasiado pequeño (${data.size} B).")
            )
        }

        val magic = ((data[0].toLong() and 0xFF)) or
            ((data[1].toLong() and 0xFF) shl 8) or
            ((data[2].toLong() and 0xFF) shl 16) or
            ((data[3].toLong() and 0xFF) shl 24)
        val validMagic = magic == MAGIC_FF || magic == MAGIC_BES
        if (!validMagic) {
            warnings.add("Cabecera inesperada 0x%08X (se esperaba 0xFFFFFFFF o 0xBE57EC1C).".format(magic))
        }

        // Locate CRC32_OF_IMAGE=0x in the tail
        val searchStart = maxOf(0, data.size - 2048)
        val prefixIdx = indexOfBytes(data, CRC_PREFIX, searchStart)
        var declaredCrc: Long? = null
        var computedCrc: Long? = null
        var crcOk = false
        var metaMap = emptyMap<String, String>()

        if (prefixIdx >= 0 && prefixIdx + CRC_PREFIX.size + 8 <= data.size) {
            val hexStr = String(
                data,
                prefixIdx + CRC_PREFIX.size,
                8,
                StandardCharsets.US_ASCII
            )
            declaredCrc = hexStr.toLongOrNull(16)
            val crc = CRC32()
            crc.update(data, 0, prefixIdx + CRC_PREFIX.size)
            computedCrc = crc.value
            crcOk = declaredCrc != null && declaredCrc == computedCrc
            if (!crcOk) {
                warnings.add(
                    "CRC32 no coincide: declarado=0x%08X vs calculado=0x%08X.".format(
                        declaredCrc ?: 0L,
                        computedCrc
                    )
                )
            }
            val tailStart = maxOf(0, prefixIdx - 512)
            val tailText = String(data, tailStart, data.size - tailStart, StandardCharsets.ISO_8859_1)
            metaMap = parseKeyValueFooter(tailText)
        } else {
            warnings.add("No se encontró el marcador ASCII CRC32_OF_IMAGE=0x en el pie del paquete.")
        }

        // Count LZMA blocks starting at offset 4 (4-byte BE compressed len + 0x5D LZMA-Alone props)
        val lzmaBlocks = countLzmaBlocks(data, if (prefixIdx > 0) prefixIdx else data.size)

        val pidHex = metaMap["PID"]
        val pidInt = pidHex?.removePrefix("0x")?.removePrefix("0X")?.toIntOrNull(16)
        if (connectedPid != null && pidInt != null && connectedPid != pidInt) {
            warnings.add(
                "¡ATENCIÓN! El PID del archivo (%s) no coincide con el auricular conectado (0x%06X)."
                    .format(pidHex, connectedPid)
            )
        }

        return OtaPackageInfo(
            fileName = fileName,
            sizeBytes = data.size,
            headerMagicHex = "0x%08X".format(magic),
            validHeaderMagic = validMagic,
            declaredCrc32 = declaredCrc,
            computedCrc32 = computedCrc,
            crcMatches = crcOk,
            chip = metaMap["CHIP"],
            kernel = metaMap["KERNEL"],
            swVersion = metaMap["SW_VER"],
            hwVersion = metaMap["HW_VER"],
            pidHex = pidHex,
            pidInt = pidInt,
            buildDate = metaMap["BUILD_DATE"],
            revInfo = metaMap["REV_INFO"],
            lzmaBlockCount = lzmaBlocks,
            warnings = warnings
        )
    }

    private fun countLzmaBlocks(data: ByteArray, limit: Int): Int {
        var pos = 4
        var blocks = 0
        while (pos + 9 < limit && blocks < 128) {
            val compLen = ((data[pos].toInt() and 0xFF) shl 24) or
                ((data[pos + 1].toInt() and 0xFF) shl 16) or
                ((data[pos + 2].toInt() and 0xFF) shl 8) or
                (data[pos + 3].toInt() and 0xFF)
            if (compLen <= 13 || pos + 4 + compLen > limit) break
            // Standard LZMA-Alone properties byte (usually 0x5D = lc3,lp0,pb2)
            if ((data[pos + 4].toInt() and 0xFF) != 0x5D) break
            pos += 4 + compLen
            blocks++
        }
        return blocks
    }

    private fun parseKeyValueFooter(text: String): Map<String, String> {
        val map = mutableMapOf<String, String>()
        val keys = setOf(
            "CHIP", "KERNEL", "SW_VER", "HW_VER", "PID", "MFR_ID",
            "FLASH_SIZE", "OTA_CODE_OFFSET", "BUILD_DATE", "REV_INFO"
        )
        text.split('\n', '\r', '\u0000').forEach { rawLine ->
            val line = rawLine.trim()
            val eq = line.indexOf('=')
            if (eq > 0) {
                val k = line.substring(0, eq).trim()
                val v = line.substring(eq + 1).trim()
                if (k in keys && v.isNotEmpty()) {
                    map[k] = v
                }
            }
        }
        return map
    }

    private fun indexOfBytes(haystack: ByteArray, needle: ByteArray, startIndex: Int): Int {
        if (needle.isEmpty()) return startIndex
        val max = haystack.size - needle.size
        outer@ for (i in startIndex..max) {
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) continue@outer
            }
            return i
        }
        return -1
    }
}
