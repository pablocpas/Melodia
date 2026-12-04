package org.openmelody.app

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.openmelody.app.protocol.AncMode
import org.openmelody.app.protocol.CustomEqBand
import org.openmelody.app.protocol.CustomEqProfile
import org.openmelody.app.protocol.DeviceCatalog
import org.openmelody.app.protocol.EncoLinkCodec
import org.openmelody.app.protocol.EncoLinkOpcodes
import org.openmelody.app.protocol.EncoLinkPayloads
import org.openmelody.app.protocol.EncoStreamDecoder
import org.openmelody.app.protocol.FeatureSwitch
import org.openmelody.app.protocol.FitSealStatus
import org.openmelody.app.protocol.NoiseControlGroup
import org.openmelody.app.protocol.SlideAction
import org.openmelody.app.protocol.TouchAction

class EncoLinkCodecTest {

    @Test
    fun shortFrameEncodesAndDecodesExactWireHeader() {
        val payload = EncoLinkPayloads.buildSetAncPayload(AncMode.ANC_DEEP_SMART)
        val wire = EncoLinkCodec.encode(EncoLinkOpcodes.SET_NOISE_REDUCTION_INFO, seq = 3, payload = payload)
        val expected = byteArrayOf(
            0xAA.toByte(), 0x0B, 0x00, 0x00,
            0x04, 0x04, 0x03, 0x04, 0x00,
            0x01, 0x01, 0x40, 0x00
        )
        assertArrayEquals(expected, wire)

        val decoded = EncoLinkCodec.decodeOne(wire)
        assertNotNull(decoded)
        assertEquals(EncoLinkOpcodes.SET_NOISE_REDUCTION_INFO, decoded!!.first.opcode)
        assertEquals(3, decoded.first.seq)
        assertEquals(13, decoded.second)
        assertArrayEquals(payload, decoded.first.payload)
    }

    @Test
    fun longFrameUsesTwoByteLeb128Header() {
        val bigPayload = ByteArray(256) { (it and 0xFF).toByte() }
        val wire = EncoLinkCodec.encode(EncoLinkOpcodes.OTA_UPGRADE_DATA, seq = 42, payload = bigPayload)
        assertEquals(266, wire.size)
        assertTrue((wire[1].toInt() and 0x80) != 0)

        val decoded = EncoLinkCodec.decodeOne(wire)
        assertNotNull(decoded)
        assertEquals(EncoLinkOpcodes.OTA_UPGRADE_DATA, decoded!!.first.opcode)
        assertEquals(42, decoded.first.seq)
        assertArrayEquals(bigPayload, decoded.first.payload)
    }

    @Test
    fun streamDecoderHandlesFragmentedAndNoisyReads() {
        val f1 = EncoLinkCodec.encode(EncoLinkOpcodes.GET_REMOTE_BATTERY_LEVEL or 0x8000, 7, byteArrayOf(0, 1, 1, 80))
        val f2 = EncoLinkCodec.encode(EncoLinkOpcodes.GET_EQ_ID or 0x8000, 8, byteArrayOf(0, 2))
        val noisyStream = byteArrayOf(0x00, 0x55) + f1 + f2

        val decoder = EncoStreamDecoder()
        val out = mutableListOf<org.openmelody.app.protocol.EncoFrame>()
        var pos = 0
        while (pos < noisyStream.size) {
            val end = minOf(pos + 3, noisyStream.size)
            out += decoder.feed(noisyStream.copyOfRange(pos, end))
            pos = end
        }

        assertEquals(2, out.size)
        assertTrue(out[0].isResponse)
        assertEquals(EncoLinkOpcodes.GET_REMOTE_BATTERY_LEVEL, out[0].baseOpcode)
        assertEquals(EncoLinkOpcodes.GET_EQ_ID, out[1].baseOpcode)
    }

    @Test
    fun batteryAncFeatureBassAndTouchPayloadsParseAccurately() {
        val bat = EncoLinkPayloads.parseBatteryResponse(
            byteArrayOf(0x00, 0x03, 0x01, 90, 0x02, (85 or 0x80).toByte(), 0x03, 60)
        )
        assertNotNull(bat)
        assertEquals(90, bat!!.left?.percent)
        assertFalse(bat.left!!.isCharging)
        assertEquals(85, bat.right?.percent)
        assertTrue(bat.right!!.isCharging)
        assertEquals(60, bat.case?.percent)

        val parsedAnc = EncoLinkPayloads.parseAncResponse(byteArrayOf(0x00, 0x01, 0x01, 0x04, 0x00))
        assertEquals(AncMode.TRANSPARENCY, parsedAnc)
        assertEquals(NoiseControlGroup.TRANSPARENCY, parsedAnc!!.group)

        val featMap = EncoLinkPayloads.parseFeaturesResponse(
            byteArrayOf(0x00, 0x02, FeatureSwitch.GAME_MODE.id.toByte(), 0x01, FeatureSwitch.SPATIAL_AUDIO.id.toByte(), 0x00)
        )
        assertEquals(true, featMap[FeatureSwitch.GAME_MODE])
        assertEquals(false, featMap[FeatureSwitch.SPATIAL_AUDIO])

        assertEquals(-3, EncoLinkPayloads.parseBassResponse(byteArrayOf(0x00, (-3).toByte())))

        // Exact FUN_2c0bb95c tuple: [count=1, side, key_type=1, gesture, wire_action]
        val touchNext = EncoLinkPayloads.buildSetTouchKeyPayload(side = 2, gesture = 2, action = TouchAction.NEXT_TRACK)
        assertArrayEquals(byteArrayOf(0x01, 0x02, 0x01, 0x02, 0x06), touchNext)

        val touchNone = EncoLinkPayloads.buildSetTouchKeyPayload(side = 1, gesture = 2, action = TouchAction.NONE)
        assertArrayEquals(byteArrayOf(0x01, 0x01, 0x01, 0x02, 0x00), touchNone)

        val parsedKeys = EncoLinkPayloads.parseTouchKeysResponse(
            byteArrayOf(
                0x00, 0x04,
                0x01, 0x01, 0x02, 0x00, // Left double tap -> None
                0x02, 0x01, 0x02, 0x06, // Right double tap -> Next track
                0x01, 0x01, 0x04, 0x08, // Left hold -> Noise control
                0x01, 0x06, 0x02, 0x01  // Call key (key_type=6) must be ignored
            )
        )
        assertNotNull(parsedKeys)
        assertEquals(TouchAction.NONE, parsedKeys!!.leftDoubleTap)
        assertEquals(TouchAction.NEXT_TRACK, parsedKeys.rightDoubleTap)
        assertEquals(TouchAction.NOISE_CONTROL, parsedKeys.leftHold)
        assertTrue(2 in parsedKeys.reportedGestures)
        assertTrue(4 in parsedKeys.reportedGestures)
    }

    @Test
    fun versionResponseParsesTripletsAndPlainStringsCleanly() {
        val rawTriplets = "1,2,138,2,2,138,3,1,02,3,2,138"
        val parsed = EncoLinkPayloads.parseVersionResponse(byteArrayOf(0x00, 0x04) + rawTriplets.encodeToByteArray())
        assertNotNull(parsed)
        assertEquals("v138", parsed!!.displayShort)
        assertEquals("Izq v138 · Der v138 · Estuche v138", parsed.displayBreakdown)
        assertEquals("02", parsed.caseHw)

        val noCaseSw = EncoLinkPayloads.parseVersionResponse(
            byteArrayOf(0x00, 0x03) + "1,2,138,2,2,138,3,1,02".encodeToByteArray()
        )
        assertEquals("v138", noCaseSw!!.displayShort)
        assertEquals("Izq v138 · Der v138 · Estuche HW 02", noCaseSw.displayBreakdown)

        val plain = EncoLinkPayloads.parseVersionResponse(byteArrayOf(0x00, 0x01) + "1.0.8".encodeToByteArray())
        assertEquals("1.0.8", plain!!.displayShort)
    }

    @Test
    fun deviceCatalogMatchesLongestModelNameAndPid() {
        assertEquals("oneplus_buds_pro_3", DeviceCatalog.matchByName("OnePlus Buds Pro 3")?.id)
        assertEquals("oneplus_buds_4", DeviceCatalog.matchByProductId(0x068C10)?.id)
        assertEquals("oppo_enco_x3", DeviceCatalog.matchByName("OPPO Enco X3")?.id)
    }

    @Test
    fun slideGestureCustomEqDualConnectFitTestAndGoldenSoundWireFormats() {
        // Slide gesture (gesture=5): [1, side, key_type=1, 5, wireAction]
        val slideVol = EncoLinkPayloads.buildSetSlideKeyPayload(side = 2, action = SlideAction.VOLUME)
        assertArrayEquals(byteArrayOf(0x01, 0x02, 0x01, 0x05, 0x07), slideVol)
        val slideTrack = EncoLinkPayloads.buildSetSlideKeyPayload(side = 1, action = SlideAction.TRACK)
        assertArrayEquals(byteArrayOf(0x01, 0x01, 0x01, 0x05, 0x0A), slideTrack)

        val parsedSlide = EncoLinkPayloads.parseTouchKeysResponse(
            byteArrayOf(0x00, 0x02, 0x01, 0x01, 0x05, 0x0A, 0x02, 0x01, 0x05, 0x07)
        )
        assertEquals(SlideAction.TRACK, parsedSlide!!.leftSlide)
        assertEquals(SlideAction.VOLUME, parsedSlide.rightSlide)
        assertTrue(5 in parsedSlide.reportedGestures)

        // Custom 6-band EQ (0x0418 build + 0x0122 parse)
        val custom = CustomEqProfile(
            id = 4,
            name = "Rock",
            bands = listOf(
                CustomEqBand(62, 4),
                CustomEqBand(250, 2),
                CustomEqBand(1000, -1),
                CustomEqBand(4000, 3),
                CustomEqBand(8000, 5),
                CustomEqBand(16000, 2)
            ),
            isSelected = true
        )
        val eqWire = EncoLinkPayloads.buildSetPersonalizedEqPayload(op = 2, profile = custom)
        assertEquals(0x02, eqWire[0].toInt() and 0xFF) // APPLY op
        assertEquals(4, eqWire[3].toInt() and 0xFF)    // eqId=4
        assertEquals(4, eqWire[4].toInt() and 0xFF)    // "Rock".length
        assertEquals(6, eqWire[9].toInt() and 0xFF)    // 6 bands

        // Build matching 0x0122 response: [status=0, count=1, isSelected=1, meta0, meta1, eqId, nameLen, name, bandCount, bands...]
        val rspEq = byteArrayOf(0x00, 0x01, 0x01) + eqWire.copyOfRange(1, eqWire.size)
        val parsedEqs = EncoLinkPayloads.parsePersonalizedEqResponse(rspEq)
        assertNotNull(parsedEqs)
        assertEquals(1, parsedEqs!!.size)
        assertEquals("Rock", parsedEqs[0].name)
        assertTrue(parsedEqs[0].isSelected)
        assertEquals(-1, parsedEqs[0].bands[2].gainDb)
        assertEquals(8000, parsedEqs[0].bands[4].freqHz)

        // Multi-connect list (0x0112)
        val devName = "Pixel 9".encodeToByteArray()
        val multiPayload = byteArrayOf(
            0x00, 0x01,
            0x11, 0x22, 0x33, 0x44, 0x55, 0x66,
            (devName.size + 3).toByte(),
            0x02, // connected
            0x01, // current phone
            devName.size.toByte()
        ) + devName
        val devs = EncoLinkPayloads.parseMultiConnectResponse(multiPayload)
        assertNotNull(devs)
        assertEquals(1, devs!!.size)
        assertEquals("11:22:33:44:55:66", devs[0].macAddress)
        assertEquals("Pixel 9", devs[0].name)
        assertTrue(devs[0].isConnected)
        assertTrue(devs[0].isCurrentDevice)

        // Fit test notification (0x0204 event 0x04)
        val fitRes = EncoLinkPayloads.parseFitTestNotification(byteArrayOf(0x04, 0x01, 0x01, 0x02, 0x02))
        assertNotNull(fitRes)
        assertEquals(FitSealStatus.GOOD, fitRes!!.left)
        assertEquals(FitSealStatus.ADJUST, fitRes.right)

        // Golden Sound (0x040D + 0x0115)
        assertArrayEquals(byteArrayOf(0x04, 0x01, 0x00, 0x00, 0x00, 0x00), EncoLinkPayloads.buildGoldenSoundEarScanPayload(true))
        assertArrayEquals(byteArrayOf(0x02, 0x01), EncoLinkPayloads.buildGoldenSoundHearingTestPayload(true))
        assertTrue(EncoLinkPayloads.parseGoldenSoundResultResponse(byteArrayOf(0x00, 0x03)))
        assertFalse(EncoLinkPayloads.parseGoldenSoundResultResponse(byteArrayOf(0x01)))
    }
}
