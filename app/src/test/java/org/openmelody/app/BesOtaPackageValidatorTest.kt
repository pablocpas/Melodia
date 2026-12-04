package org.openmelody.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.openmelody.app.ota.BesOtaPackageValidator
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.zip.CRC32

class BesOtaPackageValidatorTest {

    @Test
    fun validatesSyntheticBesOtaPackage() {
        val body = ByteArray(2048) { 0x42 }
        body[0] = 0xFF.toByte()
        body[1] = 0xFF.toByte()
        body[2] = 0xFF.toByte()
        body[3] = 0xFF.toByte()
        val footerHead = "\nCHIP=best1502p\nKERNEL=RTX5\nSW_VER=108\nHW_VER=002\nPID=0x068C10\nCRC32_OF_IMAGE=0x"
            .toByteArray(StandardCharsets.US_ASCII)
        val prefix = body + footerHead
        val crc = CRC32().apply { update(prefix) }.value
        val footerTail = "%08X\nBUILD_DATE=Test\nREV_INFO=openfw\n".format(crc).toByteArray(StandardCharsets.US_ASCII)
        val full = prefix + footerTail

        val info = BesOtaPackageValidator.inspect("test_openfw.bin", full, connectedPid = 0x068C10)
        assertTrue(info.isStructurallyValid)
        assertTrue(info.crcMatches)
        assertEquals("best1502p", info.chip)
        assertEquals("108", info.swVersion)
        assertEquals(0x068C10, info.pidInt)
        assertTrue(info.warnings.isEmpty())

        // Corrupt 1 byte -> CRC must fail
        val corrupted = full.copyOf()
        corrupted[100] = (corrupted[100].toInt() xor 0x01).toByte()
        val badInfo = BesOtaPackageValidator.inspect("corrupted.bin", corrupted, connectedPid = 0x068C10)
        assertFalse(badInfo.crcMatches)
        assertFalse(badInfo.isStructurallyValid)
    }

    @Test
    fun validatesRealOnePlusBuds4V108OtaIfPresent() {
        val candidates = listOf(
            File("../1_all_108_0.bin"),
            File("../../1_all_108_0.bin")
        )
        val otaFile = candidates.firstOrNull { it.isFile } ?: return
        val bytes = otaFile.readBytes()
        val info = BesOtaPackageValidator.inspect(otaFile.name, bytes, connectedPid = 0x068C10)
        assertTrue("Real v108 OTA should validate cleanly: ${info.warnings}", info.isStructurallyValid)
        assertEquals(0xB7A83376L, info.computedCrc32)
        assertEquals(18, info.lzmaBlockCount)
        assertEquals("best1502p", info.chip)
        assertEquals("108", info.swVersion)
        assertEquals(0x068C10, info.pidInt)
    }
}
