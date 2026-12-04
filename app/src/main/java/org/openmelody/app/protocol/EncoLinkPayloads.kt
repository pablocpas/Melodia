package org.openmelody.app.protocol

/**
 * Real, verified wire payload encoders/decoders for OPPO & OnePlus HeyMelody `enco_link` devices.
 * Derived directly from OnePlus Buds 4 v108 (`2c0f2804.c` & `ela_set_feature` @ `0x2c0bc5f4`).
 */

enum class NoiseControlGroup(val label: String) {
    ANC("Cancelación"),
    OFF("Desactivado"),
    TRANSPARENCY("Transparencia")
}

enum class AncStrength(val mode: AncMode, val label: String, val description: String) {
    MILD(AncMode.ANC_MILD, "Ligero", "Ruido suave de oficina o casa"),
    MODERATE(AncMode.ANC_MODERATE, "Moderado", "Cafeterías y calles con tráfico"),
    DEEP(AncMode.ANC_DEEP_SMART, "Profundo", "Avión, metro y ruido intenso")
}

enum class AncMode(val mask: Int, val label: String, val group: NoiseControlGroup) {
    OFF(0x0008, "Desactivado", NoiseControlGroup.OFF),
    TRANSPARENCY(0x0004, "Transparencia", NoiseControlGroup.TRANSPARENCY),
    ANC_MILD(0x0010, "Cancelación ligera", NoiseControlGroup.ANC),
    ANC_MODERATE(0x0020, "Cancelación moderada", NoiseControlGroup.ANC),
    ANC_DEEP_SMART(0x0040, "Cancelación profunda", NoiseControlGroup.ANC);

    companion object {
        fun fromMask(mask: Int): AncMode = entries.firstOrNull { it.mask == mask } ?: OFF
    }
}

/**
 * Verified feature switch IDs from `ela_set_feature` (`0x2c0bc5f4`) — only safe, user-facing API controls.
 */
enum class FeatureSwitch(val id: Int, val title: String, val subtitle: String) {
    IN_EAR_DETECTION(0x04, "Detección en oído", "Pausa la música al quitarte un auricular y la reanuda al ponértelo"),
    GAME_MODE(0x06, "Modo de baja latencia", "Reduce el retardo de audio en juegos y vídeo"),
    PERSONAL_ANC(0x0C, "Cancelación adaptativa", "Ajusta automáticamente la intensidad según el ruido ambiental"),
    CAMERA_SHUTTER(0x0D, "Control de cámara", "Usa un toque doble para hacer una foto con la cámara abierta"),
    GOLDEN_SOUND(0x11, "Golden Sound", "Compensación auditiva personalizada según tu canal auditivo"),
    DUAL_CONNECTION(0x16, "Conexión dual", "Mantén dos dispositivos conectados a la vez y cambia sin desconectar"),
    HI_RES_LHDC(0x18, "Audio de alta resolución (LHDC)", "Permite mayor tasa de bits en dispositivos compatibles"),
    SPATIAL_AUDIO(0x1B, "Audio espacial", "Escena sonora envolvente para música y películas"),
    BASS_ENGINE(0x1D, "BassWave", "Realce dinámico de graves ajustable")
}

enum class EqPreset(
    val id: Int,
    val label: String,
    val description: String,
    val curvePoints: List<Float> // Normalized 7-band visual curve (-1f..1f)
) {
    BALANCED(
        0,
        "Equilibrado",
        "Respuesta neutra y natural para todo tipo de música",
        listOf(0.05f, 0.05f, 0.0f, 0.0f, 0.05f, 0.08f, 0.05f)
    ),
    SERENADE(
        1,
        "Serenata",
        "Realza voces e instrumentos acústicos con mayor nitidez",
        listOf(-0.20f, -0.05f, 0.30f, 0.45f, 0.35f, 0.15f, 0.0f)
    ),
    BASS(
        2,
        "Graves",
        "Subgraves profundos con mayor pegada en ritmos electrónicos",
        listOf(0.75f, 0.60f, 0.25f, -0.05f, 0.0f, 0.05f, 0.0f)
    ),
    CLEAR(
        3,
        "Claro",
        "Mayor aire y detalle en frecuencias altas",
        listOf(-0.10f, 0.0f, 0.05f, 0.20f, 0.45f, 0.65f, 0.55f)
    )
}

/**
 * Verified wire action codes for `GET_KEY_FUNCTION` (`0x0108`) and `SET_KEY_FUNCTIONS` (`0x0401`).
 * Extracted directly from `FUN_2c0bb95c` (`0x2c0bb95c`), lookup table `0x2c21ff40`,
 * `FUN_2c0b3bf4` (`0x2c0b3bf4`), and AVRCP dispatcher `FUN_2c1408b8` (`0x2c1408b8`).
 */
enum class TouchAction(val wireCode: Int, val label: String) {
    NONE(0x00, "Ninguna"),
    PLAY_PAUSE(0x01, "Reproducir / Pausar"),
    NEXT_TRACK(0x06, "Siguiente canción"),
    PREVIOUS_TRACK(0x05, "Canción anterior"),
    VOICE_ASSISTANT(0x03, "Asistente de voz"),
    NOISE_CONTROL(0x08, "Cambiar control de ruido"),
    VOLUME_UP(0x0B, "Subir volumen"),
    VOLUME_DOWN(0x0C, "Bajar volumen"),
    GAME_MODE(0x11, "Modo baja latencia");

    companion object {
        fun fromWireCode(code: Int): TouchAction? = when (code) {
            0x00 -> NONE
            0x01 -> PLAY_PAUSE
            0x03, 0x04 -> VOICE_ASSISTANT
            0x05 -> PREVIOUS_TRACK
            0x06 -> NEXT_TRACK
            0x08 -> NOISE_CONTROL
            0x0B -> VOLUME_UP
            0x0C -> VOLUME_DOWN
            0x11 -> GAME_MODE
            else -> null
        }
    }
}

/**
 * Verified slide gesture (`gesture = 5`) wire actions from `FUN_2c0bb95c` (`0x2c0bb9c0..0x2c0bba07`).
 */
enum class SlideAction(val wireCode: Int, val label: String) {
    NONE(0x00, "Ninguna"),
    VOLUME(0x07, "Subir / Bajar volumen"),
    TRACK(0x0A, "Cambiar canción");

    companion object {
        fun fromWireCode(code: Int): SlideAction? = entries.firstOrNull { it.wireCode == code }
    }
}

data class TouchMapping(
    val leftSingleTap: TouchAction = TouchAction.PLAY_PAUSE,
    val rightSingleTap: TouchAction = TouchAction.PLAY_PAUSE,
    val leftDoubleTap: TouchAction = TouchAction.NEXT_TRACK,
    val rightDoubleTap: TouchAction = TouchAction.NEXT_TRACK,
    val leftTripleTap: TouchAction = TouchAction.PREVIOUS_TRACK,
    val rightTripleTap: TouchAction = TouchAction.PREVIOUS_TRACK,
    val leftHold: TouchAction = TouchAction.NOISE_CONTROL,
    val rightHold: TouchAction = TouchAction.NOISE_CONTROL,
    val leftSlide: SlideAction = SlideAction.VOLUME,
    val rightSlide: SlideAction = SlideAction.VOLUME,
    val reportedGestures: Set<Int> = emptySet() // 1=single, 2=double, 3=triple, 4=hold, 5=slide
)

data class CustomEqBand(
    val freqHz: Int,
    val gainDb: Int // signed -6..+6 dB
)

data class CustomEqProfile(
    val id: Int, // 4, 5, or 6 in stock firmware NV slots 0x67..0x69
    val name: String,
    val bands: List<CustomEqBand>,
    val isSelected: Boolean = false,
    val meta0: Int = 1,
    val meta1: Int = 0
) {
    companion object {
        val DEFAULT_FREQUENCIES_HZ = listOf(62, 250, 1000, 4000, 8000, 16000)

        fun defaultFlat(id: Int = 4, name: String = "Personalizado"): CustomEqProfile =
            CustomEqProfile(
                id = id,
                name = name,
                bands = DEFAULT_FREQUENCIES_HZ.map { CustomEqBand(it, 0) }
            )
    }
}

data class MultiConnectDevice(
    val macAddress: String,
    val name: String,
    val isConnected: Boolean,
    val isCurrentDevice: Boolean
)

enum class FitSealStatus(val code: Int, val label: String, val isGood: Boolean) {
    GOOD(1, "Buen ajuste", true),
    ADJUST(2, "Ajusta o cambia la almohadilla", false),
    NOT_DETECTED(0, "No detectado en oído", false),
    RETRY(3, "No concluyente · Reintenta", false);

    companion object {
        fun fromWireCode(code: Int): FitSealStatus = when (code) {
            1 -> GOOD
            2 -> ADJUST
            0 -> NOT_DETECTED
            else -> RETRY
        }
    }
}

data class FitTestResult(
    val left: FitSealStatus,
    val right: FitSealStatus
)

enum class GoldenSoundScanStage {
    IDLE,
    SCANNING_CANAL,
    HEARING_TEST,
    COMPLETED,
    ERROR
}

data class GoldenSoundState(
    val enabled: Boolean = false,
    val hasProfile: Boolean = false,
    val stage: GoldenSoundScanStage = GoldenSoundScanStage.IDLE,
    val statusMessage: String? = null
)

data class FirmwareVersionInfo(
    val primarySw: String? = null,
    val leftSw: String? = null,
    val rightSw: String? = null,
    val caseSw: String? = null,
    val leftHw: String? = null,
    val rightHw: String? = null,
    val caseHw: String? = null,
    val raw: String
) {
    val displayShort: String
        get() = primarySw ?: raw

    val displayBreakdown: String
        get() {
            val parts = buildList {
                leftSw?.let { add("Izq v$it") }
                rightSw?.let { add("Der v$it") }
                caseSw?.let { add("Estuche v$it") }
                if (caseSw == null && caseHw != null) add("Estuche HW $caseHw")
            }
            return if (parts.isNotEmpty()) parts.joinToString(" · ") else raw
        }
}

data class PartBattery(
    val percent: Int,
    val isCharging: Boolean
)

data class BatteryState(
    val left: PartBattery? = null,
    val right: PartBattery? = null,
    val case: PartBattery? = null
)

object EncoLinkPayloads {
    // --- Battery (0x0106 -> 0x8106) ---
    fun parseBatteryResponse(payload: ByteArray): BatteryState? {
        if (payload.size < 2) return null
        val status = payload[0].toInt() and 0xFF
        if (status != 0) return null
        val count = payload[1].toInt() and 0xFF
        var left: PartBattery? = null
        var right: PartBattery? = null
        var caseBat: PartBattery? = null
        var idx = 2
        repeat(count) {
            if (idx + 1 >= payload.size) return@repeat
            val partId = payload[idx].toInt() and 0xFF
            val raw = payload[idx + 1].toInt() and 0xFF
            val charging = (raw and 0x80) != 0
            val pct = (raw and 0x7F).coerceIn(0, 100)
            when (partId) {
                1 -> left = PartBattery(pct, charging)
                2 -> right = PartBattery(pct, charging)
                3 -> caseBat = PartBattery(pct, charging)
            }
            idx += 2
        }
        return BatteryState(left = left, right = right, case = caseBat)
    }

    // --- Version (0x0105 -> 0x8105) ---
    // Real format from 2c0f2804.c (0x2c0ee730..0x2c0ee85c):
    //   [status(u8=0), count(u8), ASCII comma-separated triplets: component,type,value,...]
    //   component: 1=Left, 2=Right, 3=Case
    //   type: 1=HW version, 2=SW firmware version, 3=Secondary/DSP, 4=Sub-version
    fun parseVersionResponse(payload: ByteArray): FirmwareVersionInfo? {
        if (payload.size < 3) return null
        if ((payload[0].toInt() and 0xFF) != 0) return null
        val textBytes = payload.copyOfRange(2, payload.size)
        val raw = textBytes.decodeToString().trim('\u0000', ' ', '\n', '\r')
        if (raw.isEmpty()) return null
        return parseVersionString(raw)
    }

    fun parseVersionString(raw: String): FirmwareVersionInfo {
        val tokens = raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        if (tokens.size >= 3 && tokens.size % 3 == 0) {
            var leftSw: String? = null
            var rightSw: String? = null
            var caseSw: String? = null
            var leftHw: String? = null
            var rightHw: String? = null
            var caseHw: String? = null
            var validTriplets = true

            var i = 0
            while (i + 2 < tokens.size) {
                val component = tokens[i].toIntOrNull()
                val type = tokens[i + 1].toIntOrNull()
                val value = tokens[i + 2]
                if (component == null || type == null || component !in 1..5 || type !in 1..6) {
                    validTriplets = false
                    break
                }
                when (component) {
                    1 -> when (type) {
                        1 -> leftHw = value
                        2 -> leftSw = value
                    }
                    2 -> when (type) {
                        1 -> rightHw = value
                        2 -> rightSw = value
                    }
                    3 -> when (type) {
                        1 -> caseHw = value
                        2 -> caseSw = value
                    }
                }
                i += 3
            }

            if (validTriplets && (leftSw != null || rightSw != null || caseSw != null)) {
                val primary = when {
                    leftSw != null && rightSw != null && leftSw == rightSw -> "v$leftSw"
                    leftSw != null && rightSw != null -> "v$leftSw / v$rightSw"
                    leftSw != null -> "v$leftSw"
                    rightSw != null -> "v$rightSw"
                    caseSw != null -> "v$caseSw"
                    else -> null
                }
                return FirmwareVersionInfo(
                    primarySw = primary,
                    leftSw = leftSw,
                    rightSw = rightSw,
                    caseSw = caseSw,
                    leftHw = leftHw,
                    rightHw = rightHw,
                    caseHw = caseHw,
                    raw = raw
                )
            }
        }
        return FirmwareVersionInfo(raw = raw)
    }

    // --- Product ID (0x010E -> 0x810E) ---
    fun parseProductIdResponse(payload: ByteArray): Int? {
        if (payload.size < 4) return null
        val b0 = payload[1].toInt() and 0xFF
        val b1 = payload[2].toInt() and 0xFF
        val b2 = payload[3].toInt() and 0xFF
        return b0 or (b1 shl 8) or (b2 shl 16)
    }

    // --- Noise Reduction / ANC (0x010C GET, 0x0404 SET) ---
    fun buildGetAncPayload(type: Int = 1): ByteArray = byteArrayOf(type.toByte(), 1)

    fun buildSetAncPayload(mode: AncMode, type: Int = 1): ByteArray = byteArrayOf(
        type.toByte(),
        1,
        (mode.mask and 0xFF).toByte(),
        ((mode.mask ushr 8) and 0xFF).toByte()
    )

    fun parseAncResponse(payload: ByteArray): AncMode? {
        if (payload.size < 5) return null
        if ((payload[0].toInt() and 0xFF) != 0) return null
        val mask = (payload[3].toInt() and 0xFF) or ((payload[4].toInt() and 0xFF) shl 8)
        return AncMode.fromMask(mask)
    }

    // --- Feature Switches (0x010D GET, 0x0403 SET) ---
    fun buildGetFeaturesPayload(features: List<FeatureSwitch>): ByteArray {
        val out = ByteArray(1 + features.size)
        out[0] = features.size.toByte()
        features.forEachIndexed { idx, f -> out[idx + 1] = f.id.toByte() }
        return out
    }

    fun parseFeaturesResponse(payload: ByteArray): Map<FeatureSwitch, Boolean> {
        if (payload.size < 2) return emptyMap()
        if ((payload[0].toInt() and 0xFF) != 0) return emptyMap()
        val count = payload[1].toInt() and 0xFF
        val result = mutableMapOf<FeatureSwitch, Boolean>()
        var idx = 2
        repeat(count) {
            if (idx + 1 >= payload.size) return@repeat
            val id = payload[idx].toInt() and 0xFF
            val value = (payload[idx + 1].toInt() and 0xFF) != 0
            FeatureSwitch.entries.firstOrNull { it.id == id }?.let { result[it] = value }
            idx += 2
        }
        return result
    }

    fun buildSetFeaturePayload(feature: FeatureSwitch, enabled: Boolean): ByteArray =
        byteArrayOf(feature.id.toByte(), if (enabled) 1 else 0)

    // --- EQ Preset (0x010F GET, 0x0406 SET) ---
    fun buildSetEqPayload(presetId: Int): ByteArray = byteArrayOf((presetId and 0xFF).toByte())

    fun parseEqResponse(payload: ByteArray): Int? {
        if (payload.size < 2) return null
        if ((payload[0].toInt() and 0xFF) != 0) return null
        return payload[1].toInt() and 0xFF
    }

    // --- Bass Engine (0x0124 GET, 0x041B SET) ---
    fun buildSetBassPayload(level: Int): ByteArray = byteArrayOf(level.coerceIn(-5, 5).toByte())

    fun parseBassResponse(payload: ByteArray): Int? {
        if (payload.size < 2) return null
        if ((payload[0].toInt() and 0xFF) != 0) return null
        return payload[1].toInt().coerceIn(-5, 5)
    }

    // --- Prompt Volume (0x0130 GET, 0x0427 SET) ---
    fun buildSetPromptVolumePayload(level: Int): ByteArray = byteArrayOf(level.coerceIn(1, 10).toByte())

    fun parsePromptVolumeResponse(payload: ByteArray): Int? {
        if (payload.size < 2) return null
        if ((payload[0].toInt() and 0xFF) != 0) return null
        return (payload[1].toInt() and 0xFF).coerceIn(1, 10)
    }

    // --- Find My Earbuds (0x0400 SET) ---
    fun buildFindModePayload(enable: Boolean, target: Int = 3): ByteArray =
        byteArrayOf(if (enable) 1 else 0, target.toByte())

    // --- Touch / Key Functions (0x0108 GET, 0x0401 SET) ---
    // Verified in 2c0f2804.c (case 0x108 & case 0x401) + FUN_2c0bb95c (0x2c0bb95c):
    //   0x0108 request:  [0x00]
    //   0x0108 response: [status(u8=0), count(u8), (side, key_type, gesture, wire_action) * count]
    //   0x0401 request:  [count(u8), (side, key_type, gesture, wire_action) * count]
    //   0x0401 response: [status(u8): 0=OK, 1=unsupported, 2=invalid]
    //   side: 1=Left, 2=Right, 4=Both
    //   key_type: 1=Touch stem gesture (6=call key, 2/3=slide)
    //   gesture: 1=Single tap, 2=Double tap, 3=Triple tap, 4=Long press, 5=Slide, 6=Super long press
    fun buildGetTouchKeysPayload(): ByteArray = byteArrayOf(0x00)

    fun buildSetTouchKeyPayload(
        side: Int,
        gesture: Int,
        action: TouchAction,
        keyType: Int = 1
    ): ByteArray = byteArrayOf(
        1,
        side.toByte(),
        keyType.toByte(),
        gesture.toByte(),
        (action.wireCode and 0xFF).toByte()
    )

    fun buildSetSlideKeyPayload(
        side: Int,
        action: SlideAction
    ): ByteArray = byteArrayOf(
        1,
        side.toByte(),
        0x01, // key_type = 1
        0x05, // gesture = 5 (Slide)
        (action.wireCode and 0xFF).toByte()
    )

    fun parseTouchKeysResponse(payload: ByteArray, base: TouchMapping = TouchMapping()): TouchMapping? {
        if (payload.size < 2) return null
        if ((payload[0].toInt() and 0xFF) != 0) return null
        val count = payload[1].toInt() and 0xFF
        var current = base
        val gestures = mutableSetOf<Int>()
        var idx = 2
        repeat(count) {
            if (idx + 3 >= payload.size) return@repeat
            val side = payload[idx].toInt() and 0xFF
            val keyType = payload[idx + 1].toInt() and 0xFF
            val gesture = payload[idx + 2].toInt() and 0xFF
            val wireAction = payload[idx + 3].toInt() and 0xFF
            idx += 4

            if (keyType != 1) return@repeat
            if (gesture in 1..5) gestures.add(gesture)
            if (gesture == 5) {
                val slide = SlideAction.fromWireCode(wireAction) ?: return@repeat
                current = when (side) {
                    1 -> current.copy(leftSlide = slide)
                    2 -> current.copy(rightSlide = slide)
                    4 -> current.copy(leftSlide = slide, rightSlide = slide)
                    else -> current
                }
                return@repeat
            }
            val action = TouchAction.fromWireCode(wireAction) ?: return@repeat
            current = when {
                side == 1 && gesture == 1 -> current.copy(leftSingleTap = action)
                side == 2 && gesture == 1 -> current.copy(rightSingleTap = action)
                side == 1 && gesture == 2 -> current.copy(leftDoubleTap = action)
                side == 2 && gesture == 2 -> current.copy(rightDoubleTap = action)
                side == 1 && gesture == 3 -> current.copy(leftTripleTap = action)
                side == 2 && gesture == 3 -> current.copy(rightTripleTap = action)
                side == 1 && gesture == 4 -> current.copy(leftHold = action)
                side == 2 && gesture == 4 -> current.copy(rightHold = action)
                else -> current
            }
        }
        return current.copy(reportedGestures = gestures)
    }

    // --- Custom 6-Band Graphic EQ (0x0122 GET, 0x0418 SET) ---
    // Verified in FUN_2c0bbdf4 (0x2c0bbdf4) & ela_set_personalized_eq_handler (0x2c0bcbf0):
    //   0x0122 rsp: [status=0, count, (isSelected, meta0, meta1, eqId(4..6), nameLen, name[], bandCount, (freqLo, freqHi, gainI8)*bandCount)*]
    //   0x0418 req: [op(1=ADD, 2=APPLY, 3=DELETE, 4=REVERT, 5=DELETE_ALL), meta0, meta1, eqId, nameLen, name[], bandCount, (freqLo, freqHi, gainI8)*]
    fun parsePersonalizedEqResponse(payload: ByteArray): List<CustomEqProfile>? {
        if (payload.size < 2) return null
        if ((payload[0].toInt() and 0xFF) != 0) return null
        val count = payload[1].toInt() and 0xFF
        val out = mutableListOf<CustomEqProfile>()
        var idx = 2
        repeat(count) {
            if (idx + 5 >= payload.size) return@repeat
            val isSelected = (payload[idx].toInt() and 0xFF) != 0
            val meta0 = payload[idx + 1].toInt() and 0xFF
            val meta1 = payload[idx + 2].toInt() and 0xFF
            val eqId = payload[idx + 3].toInt() and 0xFF
            val nameLen = payload[idx + 4].toInt() and 0xFF
            idx += 5
            if (idx + nameLen >= payload.size) return@repeat
            val name = payload.copyOfRange(idx, idx + nameLen)
                .decodeToString()
                .trim('\u0000', ' ')
                .ifEmpty { "Personalizado ${eqId - 3}" }
            idx += nameLen
            if (idx >= payload.size) return@repeat
            val bandCount = payload[idx].toInt() and 0xFF
            idx += 1
            val bands = mutableListOf<CustomEqBand>()
            repeat(bandCount) {
                if (idx + 2 >= payload.size) return@repeat
                val freq = (payload[idx].toInt() and 0xFF) or ((payload[idx + 1].toInt() and 0xFF) shl 8)
                val gain = payload[idx + 2].toInt().coerceIn(-6, 6)
                bands.add(CustomEqBand(freqHz = freq, gainDb = gain))
                idx += 3
            }
            if (bands.isNotEmpty()) {
                out.add(
                    CustomEqProfile(
                        id = eqId,
                        name = name,
                        bands = bands,
                        isSelected = isSelected,
                        meta0 = meta0,
                        meta1 = meta1
                    )
                )
            }
        }
        return out
    }

    fun buildSetPersonalizedEqPayload(
        op: Int, // 1=ADD, 2=APPLY, 3=DELETE, 4=REVERT, 5=DELETE_ALL
        profile: CustomEqProfile
    ): ByteArray {
        if (op == 5) return byteArrayOf(0x05)
        val nameBytes = profile.name.encodeToByteArray().take(32).toByteArray()
        val bands = profile.bands
        val out = ByteArray(6 + nameBytes.size + bands.size * 3)
        var pos = 0
        out[pos++] = (op and 0xFF).toByte()
        out[pos++] = (profile.meta0 and 0xFF).toByte()
        out[pos++] = (profile.meta1 and 0xFF).toByte()
        out[pos++] = (profile.id and 0xFF).toByte()
        out[pos++] = nameBytes.size.toByte()
        nameBytes.copyInto(out, pos)
        pos += nameBytes.size
        out[pos++] = bands.size.toByte()
        for (band in bands) {
            out[pos++] = (band.freqHz and 0xFF).toByte()
            out[pos++] = ((band.freqHz ushr 8) and 0xFF).toByte()
            out[pos++] = band.gainDb.coerceIn(-6, 6).toByte()
        }
        return out
    }

    // --- Dual Connection / Multi-Connect Device List (0x0112 -> 0x8112) ---
    // Verified in FUN_2c0bb430 (0x2c0bb430):
    //   [status=0, count, (mac[6], entryLen=nameLen+3, connState(2=connected,0=disconnected), isCurrent(1/0), nameLen, name[nameLen])*]
    fun parseMultiConnectResponse(payload: ByteArray): List<MultiConnectDevice>? {
        if (payload.size < 2) return null
        if ((payload[0].toInt() and 0xFF) != 0) return null
        val count = payload[1].toInt() and 0xFF
        val devices = mutableListOf<MultiConnectDevice>()
        var idx = 2
        repeat(count) {
            if (idx + 10 > payload.size) return@repeat
            val mac = (0 until 6).joinToString(":") { b ->
                "%02X".format(payload[idx + b].toInt() and 0xFF)
            }
            val connState = payload[idx + 7].toInt() and 0xFF
            val isCurrent = (payload[idx + 8].toInt() and 0xFF) != 0
            val nameLen = payload[idx + 9].toInt() and 0xFF
            idx += 10
            val safeLen = minOf(nameLen, payload.size - idx)
            val name = if (safeLen > 0) {
                payload.copyOfRange(idx, idx + safeLen).decodeToString().trim('\u0000', ' ')
            } else {
                ""
            }
            idx += safeLen
            devices.add(
                MultiConnectDevice(
                    macAddress = mac,
                    name = name.ifEmpty { mac },
                    isConnected = connState != 0,
                    isCurrentDevice = isCurrent
                )
            )
        }
        return devices
    }

    // --- Earbud Fit Test / Compactness Detection (0x0405 + 0x0204 event 0x04) ---
    // Verified in case 0x405 + FUN_2c0f1374 (0x2c0f1374) + table 0x2c224050:
    //   0x0405 req: [0x01] = start, [0x00] = stop
    //   0x0204 notif: [0x04, 0x01, leftCode, 0x02, rightCode]
    fun buildFitTestPayload(start: Boolean): ByteArray = byteArrayOf(if (start) 0x01 else 0x00)

    fun parseFitTestNotification(payload: ByteArray): FitTestResult? {
        if (payload.size < 5) return null
        if ((payload[0].toInt() and 0xFF) != 0x04) return null
        var leftCode = 0
        var rightCode = 0
        if ((payload[1].toInt() and 0xFF) == 1) leftCode = payload[2].toInt() and 0xFF
        if ((payload[3].toInt() and 0xFF) == 2) rightCode = payload[4].toInt() and 0xFF
        return FitTestResult(
            left = FitSealStatus.fromWireCode(leftCode),
            right = FitSealStatus.fromWireCode(rightCode)
        )
    }

    // --- Golden Sound / Hearing Enhancement & Ear Canal Scan (0x0115, 0x040D, 0x040E) ---
    // Verified in case 0x40d & case 0x115:
    //   0x040D [0x04, 0x01/0x00] = Ear Canal Scan start/stop (enco_adapt_eq_ecd_toggle)
    //   0x040D [0x02, 0x01/0x00] = Hearing Enhancement test start/stop (enco_hearing_detect_toggle)
    //   0x040D [0x05, 0x01/0x00] = Golden Sound apply/status toggle
    //   0x0115 rsp: [status(0=has profile/ok), ...]
    fun buildGoldenSoundEarScanPayload(start: Boolean): ByteArray =
        byteArrayOf(0x04, if (start) 0x01 else 0x00, 0x00, 0x00, 0x00, 0x00)

    fun buildGoldenSoundHearingTestPayload(start: Boolean): ByteArray =
        byteArrayOf(0x02, if (start) 0x01 else 0x00)

    fun parseGoldenSoundResultResponse(payload: ByteArray): Boolean {
        if (payload.isEmpty()) return false
        return (payload[0].toInt() and 0xFF) == 0
    }
}
