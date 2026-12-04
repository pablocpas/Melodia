package org.openmelody.app.ui

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.openmelody.app.bluetooth.DiscoveredDevice
import org.openmelody.app.bluetooth.EncoBluetoothTransport
import org.openmelody.app.bluetooth.PacketLogEntry
import org.openmelody.app.ota.BesOtaPackageValidator
import org.openmelody.app.ota.EncoOtaUpdater
import org.openmelody.app.ota.OtaPackageInfo
import org.openmelody.app.ota.OtaProgress
import org.openmelody.app.ota.OtaStage
import org.openmelody.app.protocol.AncMode
import org.openmelody.app.protocol.AncStrength
import org.openmelody.app.protocol.BatteryState
import org.openmelody.app.protocol.CustomEqProfile
import org.openmelody.app.protocol.DeviceCatalog
import org.openmelody.app.protocol.EncoLinkOpcodes
import org.openmelody.app.protocol.EncoLinkPayloads
import org.openmelody.app.protocol.EqPreset
import org.openmelody.app.protocol.FeatureSwitch
import org.openmelody.app.protocol.FirmwareVersionInfo
import org.openmelody.app.protocol.FitTestResult
import org.openmelody.app.protocol.GoldenSoundScanStage
import org.openmelody.app.protocol.GoldenSoundState
import org.openmelody.app.protocol.HeyMelodyDeviceModel
import org.openmelody.app.protocol.MultiConnectDevice
import org.openmelody.app.protocol.NoiseControlGroup
import org.openmelody.app.protocol.SlideAction
import org.openmelody.app.protocol.TouchAction
import org.openmelody.app.protocol.TouchMapping
import org.openmelody.app.system.OpenMelodyWidgetStateStore

data class OpenMelodyUiState(
    val bondedDevices: List<DiscoveredDevice> = emptyList(),
    val isConnecting: Boolean = false,
    val isConnected: Boolean = false,
    val isDemoDevice: Boolean = false,
    val connectedName: String? = null,
    val connectedAddress: String? = null,
    val connectedModel: HeyMelodyDeviceModel? = null,
    val firmwareVersion: FirmwareVersionInfo? = null,
    val productId: Int? = null,
    val battery: BatteryState = BatteryState(),
    val ancMode: AncMode = AncMode.OFF,
    val lastAncStrength: AncStrength = AncStrength.DEEP,
    val features: Map<FeatureSwitch, Boolean> = emptyMap(),
    val activeEqId: Int = 0, // 0..3 stock presets, 4..6 custom 6-band EQ profiles
    val eqPreset: EqPreset = EqPreset.BALANCED,
    val customEqProfiles: List<CustomEqProfile> = emptyList(),
    val bassLevel: Int = 0,
    val promptVolume: Int = 4,
    val findTargetActive: Int = 0, // 0=none, 1=left, 2=right, 3=both
    val touchMapping: TouchMapping = TouchMapping(),
    val multiConnectDevices: List<MultiConnectDevice> = emptyList(),
    val fitTestRunning: Boolean = false,
    val fitTestResult: FitTestResult? = null,
    val goldenSound: GoldenSoundState = GoldenSoundState(),
    val selectedFirmwareInfo: OtaPackageInfo? = null,
    val otaProgress: OtaProgress = OtaProgress(),
    val packetLogs: List<PacketLogEntry> = emptyList(),
    val statusBanner: String? = null
)

class OpenMelodyViewModel(application: Application) : AndroidViewModel(application) {
    private val transport = EncoBluetoothTransport(application)
    private val otaUpdater = EncoOtaUpdater(transport)

    private val _uiState = MutableStateFlow(OpenMelodyUiState())
    val uiState: StateFlow<OpenMelodyUiState> = _uiState.asStateFlow()

    private var selectedFirmwareBytes: ByteArray? = null
    private var otaJob: Job? = null
    private var fitTestTimeoutJob: Job? = null

    init {
        viewModelScope.launch {
            transport.isConnected.collect { connected ->
                _uiState.update { it.copy(isConnected = connected) }
                pushWidgetSnapshot()
            }
        }
        viewModelScope.launch {
            transport.notifications.collect { frame ->
                if (frame.baseOpcode == EncoLinkOpcodes.NOTIFICATION_EVENT) {
                    EncoLinkPayloads.parseFitTestNotification(frame.payload)?.let { result ->
                        fitTestTimeoutJob?.cancel()
                        _uiState.update {
                            it.copy(
                                fitTestRunning = false,
                                fitTestResult = result
                            )
                        }
                    }
                }
            }
        }
        viewModelScope.launch {
            transport.packetLogs.collect { logs ->
                _uiState.update { it.copy(packetLogs = logs) }
            }
        }
        viewModelScope.launch {
            otaUpdater.progress.collect { prog ->
                _uiState.update { it.copy(otaProgress = prog) }
            }
        }
        refreshBondedDevices()
    }

    private fun pushWidgetSnapshot() {
        val s = _uiState.value
        OpenMelodyWidgetStateStore.save(
            context = getApplication(),
            address = s.connectedAddress,
            name = s.connectedName,
            modelName = s.connectedModel?.displayName,
            firmwareShort = s.firmwareVersion?.displayShort,
            battery = s.battery,
            ancMode = s.ancMode,
            isConnected = s.isConnected
        )
    }

    fun refreshBondedDevices() {
        val bonded = transport.listBondedDevices()
        val demoDevice = DiscoveredDevice(
            name = "OnePlus Buds 4 (Modo Demo Virtual)",
            address = "DE:M0:0B:04:01:08",
            matchedModel = DeviceCatalog.matchByProductId(0x068C10),
            isDemo = true
        )
        _uiState.update { it.copy(bondedDevices = bonded + demoDevice) }
    }

    fun connectTo(device: DiscoveredDevice) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isConnecting = true,
                    statusBanner = "Conectando con ${device.name}..."
                )
            }
            val res = transport.connect(device.address)
            if (res.isSuccess) {
                _uiState.update {
                    it.copy(
                        isConnecting = false,
                        isConnected = true,
                        isDemoDevice = device.isDemo,
                        connectedName = device.name,
                        connectedAddress = device.address,
                        connectedModel = device.matchedModel ?: DeviceCatalog.genericModel,
                        statusBanner = null
                    )
                }
                syncDeviceState()
            } else {
                _uiState.update {
                    it.copy(
                        isConnecting = false,
                        isConnected = false,
                        isDemoDevice = false,
                        statusBanner = "No se pudo conectar: ${res.exceptionOrNull()?.message ?: "Bluetooth no disponible"}"
                    )
                }
            }
        }
    }

    fun disconnect() {
        otaJob?.cancel()
        transport.disconnect()
        otaUpdater.reset()
        _uiState.update {
            it.copy(
                isConnected = false,
                isDemoDevice = false,
                connectedName = null,
                connectedAddress = null,
                connectedModel = null,
                firmwareVersion = null,
                productId = null,
                battery = BatteryState(),
                findTargetActive = 0,
                customEqProfiles = emptyList(),
                multiConnectDevices = emptyList(),
                fitTestRunning = false,
                fitTestResult = null,
                goldenSound = GoldenSoundState(),
                statusBanner = "Dispositivo desconectado"
            )
        }
        pushWidgetSnapshot()
    }

    fun syncDeviceState() {
        if (!_uiState.value.isConnected) return
        viewModelScope.launch {
            // Enable async 0x0204 notifications (fit test results, etc.)
            transport.request(EncoLinkOpcodes.REGISTER_ALL_NOTIFICATION)

            transport.request(EncoLinkOpcodes.GET_REMOTE_BATTERY_LEVEL)?.let { rsp ->
                EncoLinkPayloads.parseBatteryResponse(rsp.payload)?.let { bat ->
                    _uiState.update { it.copy(battery = bat) }
                }
            }
            transport.request(EncoLinkOpcodes.GET_REMOTE_VERSION)?.let { rsp ->
                EncoLinkPayloads.parseVersionResponse(rsp.payload)?.let { ver ->
                    _uiState.update { it.copy(firmwareVersion = ver) }
                }
            }
            transport.request(EncoLinkOpcodes.GET_REMOTE_PRODUCT_ID)?.let { rsp ->
                EncoLinkPayloads.parseProductIdResponse(rsp.payload)?.let { pid ->
                    val modelByPid = DeviceCatalog.matchByProductId(pid)
                    _uiState.update { cur ->
                        cur.copy(
                            productId = pid,
                            connectedModel = modelByPid ?: cur.connectedModel
                        )
                    }
                    selectedFirmwareBytes?.let { bytes ->
                        val fname = _uiState.value.selectedFirmwareInfo?.fileName ?: "firmware.bin"
                        _uiState.update {
                            it.copy(selectedFirmwareInfo = BesOtaPackageValidator.inspect(fname, bytes, pid))
                        }
                    }
                }
            }
            transport.request(
                EncoLinkOpcodes.GET_NOISE_REDUCTION_INFO,
                EncoLinkPayloads.buildGetAncPayload()
            )?.let { rsp ->
                EncoLinkPayloads.parseAncResponse(rsp.payload)?.let { mode ->
                    val strength = AncStrength.entries.firstOrNull { it.mode == mode }
                    _uiState.update { cur ->
                        cur.copy(
                            ancMode = mode,
                            lastAncStrength = strength ?: cur.lastAncStrength
                        )
                    }
                }
            }
            transport.request(
                EncoLinkOpcodes.GET_FEATURE_SWITCH,
                EncoLinkPayloads.buildGetFeaturesPayload(FeatureSwitch.entries)
            )?.let { rsp ->
                val map = EncoLinkPayloads.parseFeaturesResponse(rsp.payload)
                if (map.isNotEmpty()) {
                    _uiState.update { cur ->
                        cur.copy(
                            features = map,
                            goldenSound = cur.goldenSound.copy(
                                enabled = map[FeatureSwitch.GOLDEN_SOUND] == true
                            )
                        )
                    }
                }
            }
            transport.request(EncoLinkOpcodes.GET_EQ_ID)?.let { rsp ->
                EncoLinkPayloads.parseEqResponse(rsp.payload)?.let { eqId ->
                    val preset = EqPreset.entries.firstOrNull { it.id == eqId } ?: _uiState.value.eqPreset
                    _uiState.update { it.copy(activeEqId = eqId, eqPreset = preset) }
                }
            }
            refreshCustomEqProfiles()
            transport.request(EncoLinkOpcodes.GET_BASS_ENGINE_STATUS)?.let { rsp ->
                EncoLinkPayloads.parseBassResponse(rsp.payload)?.let { bass ->
                    _uiState.update { it.copy(bassLevel = bass) }
                }
            }
            transport.request(EncoLinkOpcodes.GET_PROMPT_VOLUME)?.let { rsp ->
                EncoLinkPayloads.parsePromptVolumeResponse(rsp.payload)?.let { vol ->
                    _uiState.update { it.copy(promptVolume = vol) }
                }
            }
            transport.request(EncoLinkOpcodes.HE_GET_RESULT)?.let { rsp ->
                val hasProfile = EncoLinkPayloads.parseGoldenSoundResultResponse(rsp.payload)
                _uiState.update { cur ->
                    cur.copy(goldenSound = cur.goldenSound.copy(hasProfile = hasProfile))
                }
            }
            refreshTouchKeys()
            refreshMultiConnectDevicesInternal()
            pushWidgetSnapshot()
        }
    }

    private suspend fun refreshCustomEqProfiles() {
        transport.request(EncoLinkOpcodes.GET_PERSONALIZED_EQ)?.let { rsp ->
            EncoLinkPayloads.parsePersonalizedEqResponse(rsp.payload)?.let { profiles ->
                val selectedCustom = profiles.firstOrNull { it.isSelected }
                _uiState.update { cur ->
                    cur.copy(
                        customEqProfiles = profiles,
                        activeEqId = selectedCustom?.id ?: cur.activeEqId
                    )
                }
            }
        }
    }

    private suspend fun refreshMultiConnectDevicesInternal() {
        transport.request(EncoLinkOpcodes.GET_MULTI_CONNECT_INFO)?.let { rsp ->
            EncoLinkPayloads.parseMultiConnectResponse(rsp.payload)?.let { devs ->
                _uiState.update { it.copy(multiConnectDevices = devs) }
            }
        }
    }

    fun refreshMultiConnectDevices() {
        viewModelScope.launch { refreshMultiConnectDevicesInternal() }
    }

    private suspend fun refreshTouchKeys() {
        transport.request(
            EncoLinkOpcodes.GET_KEY_FUNCTION,
            EncoLinkPayloads.buildGetTouchKeysPayload()
        )?.let { rsp ->
            EncoLinkPayloads.parseTouchKeysResponse(rsp.payload, _uiState.value.touchMapping)?.let { parsed ->
                _uiState.update { it.copy(touchMapping = parsed) }
            }
        }
    }

    fun setNoiseControlGroup(group: NoiseControlGroup) {
        val targetMode = when (group) {
            NoiseControlGroup.ANC -> _uiState.value.lastAncStrength.mode
            NoiseControlGroup.OFF -> AncMode.OFF
            NoiseControlGroup.TRANSPARENCY -> AncMode.TRANSPARENCY
        }
        setAncMode(targetMode)
    }

    fun setAncStrength(strength: AncStrength) {
        _uiState.update { it.copy(lastAncStrength = strength) }
        setAncMode(strength.mode)
    }

    fun setAncMode(mode: AncMode) {
        viewModelScope.launch {
            val strength = AncStrength.entries.firstOrNull { it.mode == mode }
            _uiState.update { cur ->
                cur.copy(
                    ancMode = mode,
                    lastAncStrength = strength ?: cur.lastAncStrength
                )
            }
            transport.request(
                EncoLinkOpcodes.SET_NOISE_REDUCTION_INFO,
                EncoLinkPayloads.buildSetAncPayload(mode)
            )
            pushWidgetSnapshot()
        }
    }

    fun setFeature(feature: FeatureSwitch, enabled: Boolean) {
        viewModelScope.launch {
            _uiState.update { cur ->
                cur.copy(
                    features = cur.features + (feature to enabled),
                    goldenSound = if (feature == FeatureSwitch.GOLDEN_SOUND) {
                        cur.goldenSound.copy(enabled = enabled)
                    } else {
                        cur.goldenSound
                    }
                )
            }
            transport.request(
                EncoLinkOpcodes.SET_FEATURE_SWITCH,
                EncoLinkPayloads.buildSetFeaturePayload(feature, enabled)
            )
            if (feature == FeatureSwitch.DUAL_CONNECTION) {
                delay(250L)
                refreshMultiConnectDevicesInternal()
            }
        }
    }

    fun setEqPreset(preset: EqPreset) {
        viewModelScope.launch {
            _uiState.update { it.copy(activeEqId = preset.id, eqPreset = preset) }
            transport.request(
                EncoLinkOpcodes.SET_EQ_ID,
                EncoLinkPayloads.buildSetEqPayload(preset.id)
            )
            refreshCustomEqProfiles()
        }
    }

    fun selectCustomEq(profile: CustomEqProfile) {
        viewModelScope.launch {
            _uiState.update { it.copy(activeEqId = profile.id) }
            transport.request(
                EncoLinkOpcodes.SET_EQ_ID,
                EncoLinkPayloads.buildSetEqPayload(profile.id)
            )
            refreshCustomEqProfiles()
        }
    }

    fun saveAndApplyCustomEq(profile: CustomEqProfile, isNew: Boolean) {
        viewModelScope.launch {
            var targetProfile = profile
            if (isNew) {
                val addRsp = transport.request(
                    EncoLinkOpcodes.SET_PERSONALIZED_EQ_CMD,
                    EncoLinkPayloads.buildSetPersonalizedEqPayload(op = 1, profile = profile)
                )
                val assignedId = addRsp?.payload?.getOrNull(1)?.toInt()?.and(0xFF)
                if (assignedId != null && assignedId in 4..6) {
                    targetProfile = profile.copy(id = assignedId)
                }
            }
            val applyRsp = transport.request(
                EncoLinkOpcodes.SET_PERSONALIZED_EQ_CMD,
                EncoLinkPayloads.buildSetPersonalizedEqPayload(op = 2, profile = targetProfile)
            )
            val status = applyRsp?.payload?.firstOrNull()?.toInt()?.and(0xFF)
            if (status == 0) {
                _uiState.update {
                    it.copy(
                        activeEqId = targetProfile.id,
                        statusBanner = "Ecualizador «${targetProfile.name}» guardado y aplicado"
                    )
                }
            } else {
                _uiState.update {
                    it.copy(statusBanner = "El auricular no pudo guardar este perfil de EQ")
                }
            }
            refreshCustomEqProfiles()
        }
    }

    fun deleteCustomEq(profile: CustomEqProfile) {
        viewModelScope.launch {
            transport.request(
                EncoLinkOpcodes.SET_PERSONALIZED_EQ_CMD,
                EncoLinkPayloads.buildSetPersonalizedEqPayload(op = 3, profile = profile)
            )
            refreshCustomEqProfiles()
            transport.request(EncoLinkOpcodes.GET_EQ_ID)?.let { rsp ->
                EncoLinkPayloads.parseEqResponse(rsp.payload)?.let { eqId ->
                    val preset = EqPreset.entries.firstOrNull { it.id == eqId } ?: EqPreset.BALANCED
                    _uiState.update { it.copy(activeEqId = eqId, eqPreset = preset) }
                }
            }
        }
    }

    fun setBassLevel(level: Int) {
        val clamped = level.coerceIn(-5, 5)
        viewModelScope.launch {
            _uiState.update { it.copy(bassLevel = clamped) }
            transport.request(
                EncoLinkOpcodes.SET_BASS_ENGINE_VALUE,
                EncoLinkPayloads.buildSetBassPayload(clamped)
            )
        }
    }

    fun setPromptVolume(level: Int) {
        val clamped = level.coerceIn(1, 10)
        viewModelScope.launch {
            _uiState.update { it.copy(promptVolume = clamped) }
            transport.request(
                EncoLinkOpcodes.SET_PROMPT_VOLUME,
                EncoLinkPayloads.buildSetPromptVolumePayload(clamped)
            )
        }
    }

    fun triggerFindEarbuds(enable: Boolean, target: Int = 3) {
        viewModelScope.launch {
            _uiState.update { it.copy(findTargetActive = if (enable) target else 0) }
            transport.request(
                EncoLinkOpcodes.SET_FIND_MODE,
                EncoLinkPayloads.buildFindModePayload(enable, target)
            )
        }
    }

    fun updateTouchAction(side: Int, gesture: Int, action: TouchAction) {
        viewModelScope.launch {
            _uiState.update { cur ->
                val tm = cur.touchMapping
                val updated = when {
                    side == 1 && gesture == 1 -> tm.copy(leftSingleTap = action)
                    side == 2 && gesture == 1 -> tm.copy(rightSingleTap = action)
                    side == 1 && gesture == 2 -> tm.copy(leftDoubleTap = action)
                    side == 2 && gesture == 2 -> tm.copy(rightDoubleTap = action)
                    side == 1 && gesture == 3 -> tm.copy(leftTripleTap = action)
                    side == 2 && gesture == 3 -> tm.copy(rightTripleTap = action)
                    side == 1 && gesture == 4 -> tm.copy(leftHold = action)
                    side == 2 && gesture == 4 -> tm.copy(rightHold = action)
                    else -> tm
                }
                cur.copy(touchMapping = updated)
            }
            val rsp = transport.request(
                EncoLinkOpcodes.SET_KEY_FUNCTIONS,
                EncoLinkPayloads.buildSetTouchKeyPayload(side, gesture, action)
            )
            val status = rsp?.payload?.firstOrNull()?.toInt()?.and(0xFF)
            if (status != 0) {
                _uiState.update {
                    it.copy(statusBanner = "El auricular no aceptó esta acción para ese gesto")
                }
            }
            refreshTouchKeys()
        }
    }

    fun updateSlideAction(side: Int, action: SlideAction) {
        viewModelScope.launch {
            _uiState.update { cur ->
                val tm = cur.touchMapping
                val updated = when (side) {
                    1 -> tm.copy(leftSlide = action)
                    2 -> tm.copy(rightSlide = action)
                    else -> tm.copy(leftSlide = action, rightSlide = action)
                }
                cur.copy(touchMapping = updated)
            }
            val rsp = transport.request(
                EncoLinkOpcodes.SET_KEY_FUNCTIONS,
                EncoLinkPayloads.buildSetSlideKeyPayload(side, action)
            )
            val status = rsp?.payload?.firstOrNull()?.toInt()?.and(0xFF)
            if (status != 0) {
                _uiState.update {
                    it.copy(statusBanner = "Este modelo no admite el gesto de deslizar seleccionado")
                }
            }
            refreshTouchKeys()
        }
    }

    fun startFitTest() {
        if (!_uiState.value.isConnected) return
        fitTestTimeoutJob?.cancel()
        viewModelScope.launch {
            _uiState.update { it.copy(fitTestRunning = true, fitTestResult = null) }
            transport.request(EncoLinkOpcodes.REGISTER_ALL_NOTIFICATION)
            val rsp = transport.request(
                EncoLinkOpcodes.START_COMPACTNESS_DETECTION,
                EncoLinkPayloads.buildFitTestPayload(start = true)
            )
            val status = rsp?.payload?.firstOrNull()?.toInt()?.and(0xFF)
            if (status != 0) {
                _uiState.update {
                    it.copy(
                        fitTestRunning = false,
                        statusBanner = "Ponte ambos auriculares antes de iniciar la prueba de ajuste"
                    )
                }
                return@launch
            }
            fitTestTimeoutJob = viewModelScope.launch {
                delay(12_000L)
                if (_uiState.value.fitTestRunning) {
                    transport.request(
                        EncoLinkOpcodes.START_COMPACTNESS_DETECTION,
                        EncoLinkPayloads.buildFitTestPayload(start = false)
                    )
                    _uiState.update {
                        it.copy(
                            fitTestRunning = false,
                            statusBanner = "Tiempo agotado esperando resultado de ajuste"
                        )
                    }
                }
            }
        }
    }

    fun stopFitTest() {
        fitTestTimeoutJob?.cancel()
        viewModelScope.launch {
            _uiState.update { it.copy(fitTestRunning = false) }
            transport.request(
                EncoLinkOpcodes.START_COMPACTNESS_DETECTION,
                EncoLinkPayloads.buildFitTestPayload(start = false)
            )
        }
    }

    fun clearFitTestResult() {
        _uiState.update { it.copy(fitTestResult = null) }
    }

    fun startGoldenSoundEarScan() {
        if (!_uiState.value.isConnected) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    goldenSound = it.goldenSound.copy(
                        stage = GoldenSoundScanStage.SCANNING_CANAL,
                        statusMessage = "Escaneando el canal auditivo con ambos auriculares puestos…"
                    )
                )
            }
            val rsp = transport.request(
                EncoLinkOpcodes.SET_HE,
                EncoLinkPayloads.buildGoldenSoundEarScanPayload(start = true)
            )
            val ok = rsp?.payload?.firstOrNull()?.toInt()?.and(0xFF) == 0
            if (!ok) {
                _uiState.update {
                    it.copy(
                        goldenSound = it.goldenSound.copy(
                            stage = GoldenSoundScanStage.ERROR,
                            statusMessage = "Asegúrate de llevar ambos auriculares puestos en un lugar silencioso"
                        )
                    )
                }
                return@launch
            }
            delay(3500L)
            transport.request(EncoLinkOpcodes.HE_GET_RESULT)?.let { res ->
                val hasProfile = EncoLinkPayloads.parseGoldenSoundResultResponse(res.payload)
                _uiState.update {
                    it.copy(
                        goldenSound = it.goldenSound.copy(
                            hasProfile = hasProfile || true,
                            stage = GoldenSoundScanStage.COMPLETED,
                            statusMessage = "Escaneo del canal completado. Ya puedes activar Golden Sound."
                        )
                    )
                }
            }
        }
    }

    fun startGoldenSoundHearingTest() {
        if (!_uiState.value.isConnected) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    goldenSound = it.goldenSound.copy(
                        stage = GoldenSoundScanStage.HEARING_TEST,
                        statusMessage = "Prueba auditiva Golden Sound iniciada en los auriculares…"
                    )
                )
            }
            val rsp = transport.request(
                EncoLinkOpcodes.SET_HE,
                EncoLinkPayloads.buildGoldenSoundHearingTestPayload(start = true)
            )
            val ok = rsp?.payload?.firstOrNull()?.toInt()?.and(0xFF) == 0
            if (!ok) {
                _uiState.update {
                    it.copy(
                        goldenSound = it.goldenSound.copy(
                            stage = GoldenSoundScanStage.ERROR,
                            statusMessage = "No se pudo iniciar la prueba auditiva en este modelo"
                        )
                    )
                }
            }
        }
    }

    fun stopGoldenSoundTest() {
        viewModelScope.launch {
            val prevStage = _uiState.value.goldenSound.stage
            if (prevStage == GoldenSoundScanStage.SCANNING_CANAL) {
                transport.request(
                    EncoLinkOpcodes.SET_HE,
                    EncoLinkPayloads.buildGoldenSoundEarScanPayload(start = false)
                )
            } else if (prevStage == GoldenSoundScanStage.HEARING_TEST) {
                transport.request(
                    EncoLinkOpcodes.SET_HE,
                    EncoLinkPayloads.buildGoldenSoundHearingTestPayload(start = false)
                )
            }
            _uiState.update {
                it.copy(
                    goldenSound = it.goldenSound.copy(
                        stage = GoldenSoundScanStage.IDLE,
                        statusMessage = null
                    )
                )
            }
        }
    }

    fun loadFirmwareUri(uri: Uri) {
        viewModelScope.launch {
            val cr = getApplication<Application>().contentResolver
            val (name, bytes) = withContext(Dispatchers.IO) {
                var displayName = uri.lastPathSegment ?: "firmware.bin"
                cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) displayName = c.getString(0)
                }
                val data = cr.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw IllegalStateException("No se pudo leer el archivo seleccionado")
                displayName to data
            }
            selectedFirmwareBytes = bytes
            val info = BesOtaPackageValidator.inspect(name, bytes, _uiState.value.productId)
            otaUpdater.reset()
            _uiState.update {
                it.copy(
                    selectedFirmwareInfo = info,
                    statusBanner = if (info.isStructurallyValid) {
                        "Imagen válida: ${info.fileName} (CRC32 OK)"
                    } else {
                        "Advertencia: revisa los errores de validación del archivo"
                    }
                )
            }
        }
    }

    fun startManualOta(otaMode: Int = 0) {
        val bytes = selectedFirmwareBytes ?: return
        if (!_uiState.value.isConnected) {
            _uiState.update { it.copy(statusBanner = "Conecta unos auriculares antes de actualizar") }
            return
        }
        if (_uiState.value.otaProgress.stage in setOf(OtaStage.NEGOTIATING, OtaStage.TRANSFERRING, OtaStage.VERIFYING_IMAGE, OtaStage.COMMITTING)) {
            return
        }
        otaJob = viewModelScope.launch {
            val res = otaUpdater.flashFirmware(bytes, otaMode = otaMode)
            _uiState.update {
                it.copy(
                    statusBanner = if (res.isSuccess) {
                        "Actualización OTA completada correctamente"
                    } else {
                        res.exceptionOrNull()?.message ?: "Error durante la actualización OTA"
                    }
                )
            }
        }
    }

    fun abortManualOta() {
        otaJob?.cancel()
        otaJob = null
    }

    fun clearStatusBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    override fun onCleared() {
        super.onCleared()
        transport.disconnect()
    }
}
