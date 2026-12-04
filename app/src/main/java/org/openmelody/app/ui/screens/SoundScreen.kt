package org.openmelody.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.SpatialAudio
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.openmelody.app.protocol.CustomEqBand
import org.openmelody.app.protocol.CustomEqProfile
import org.openmelody.app.protocol.EqPreset
import org.openmelody.app.protocol.FeatureSwitch
import org.openmelody.app.protocol.GoldenSoundScanStage
import org.openmelody.app.ui.OpenMelodyUiState
import org.openmelody.app.ui.components.EqCurvePreview
import org.openmelody.app.ui.components.ExpressiveActionRow
import org.openmelody.app.ui.components.ExpressiveSlider
import org.openmelody.app.ui.components.ExpressiveSwitchRow
import org.openmelody.app.ui.components.GroupPosition
import org.openmelody.app.ui.components.SectionLabel
import kotlin.math.roundToInt

private fun formatFreqLabel(hz: Int): String =
    if (hz >= 1000) {
        val khz = hz / 1000f
        if (hz % 1000 == 0) "${hz / 1000} kHz" else "%.1f kHz".format(khz)
    } else {
        "$hz Hz"
    }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SoundScreen(
    state: OpenMelodyUiState,
    onSelectEqPreset: (EqPreset) -> Unit,
    onSelectCustomEq: (CustomEqProfile) -> Unit,
    onSaveCustomEq: (CustomEqProfile, Boolean) -> Unit,
    onDeleteCustomEq: (CustomEqProfile) -> Unit,
    onBassChange: (Int) -> Unit,
    onToggleFeature: (FeatureSwitch, Boolean) -> Unit,
    onStartGoldenSoundEarScan: () -> Unit,
    onStartGoldenSoundHearingTest: () -> Unit,
    onStopGoldenSoundTest: () -> Unit
) {
    val bassOn = state.features[FeatureSwitch.BASS_ENGINE] == true
    val spatialOn = state.features[FeatureSwitch.SPATIAL_AUDIO] == true
    val lhdcOn = state.features[FeatureSwitch.HI_RES_LHDC] == true
    val gs = state.goldenSound

    var bassPreview by remember(state.bassLevel) { mutableIntStateOf(state.bassLevel) }
    var editingProfile by remember { mutableStateOf<Pair<CustomEqProfile, Boolean>?>(null) }
    var showGoldenSoundSheet by remember { mutableStateOf(false) }

    val activeCustom = state.customEqProfiles.firstOrNull { it.id == state.activeEqId }
    val activeTitle = activeCustom?.name ?: state.eqPreset.label
    val activeDesc = if (activeCustom != null) {
        "Perfil personalizado de ${activeCustom.bands.size} bandas guardado en el auricular"
    } else {
        state.eqPreset.description
    }
    val activeCurvePoints = if (activeCustom != null) {
        activeCustom.bands.map { (it.gainDb / 6f).coerceIn(-1f, 1f) }
    } else {
        state.eqPreset.curvePoints
    }

    // Custom 6-Band Graphic EQ Editor Sheet
    editingProfile?.let { (initialProfile, isNew) ->
        var nameText by remember(initialProfile) { mutableStateOf(initialProfile.name) }
        val bandGains = remember(initialProfile) {
            mutableStateListOf<Int>().apply {
                val src = if (initialProfile.bands.size >= 6) {
                    initialProfile.bands.take(6)
                } else {
                    CustomEqProfile.defaultFlat(initialProfile.id, initialProfile.name).bands
                }
                addAll(src.map { it.gainDb.coerceIn(-6, 6) })
            }
        }
        val freqs = remember(initialProfile) {
            if (initialProfile.bands.size >= 6) {
                initialProfile.bands.take(6).map { it.freqHz }
            } else {
                CustomEqProfile.DEFAULT_FREQUENCIES_HZ
            }
        }

        ModalBottomSheet(onDismissRequest = { editingProfile = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isNew) "Nuevo ecualizador" else "Editar ecualizador",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    TextButton(
                        onClick = { for (i in bandGains.indices) bandGains[i] = 0 }
                    ) { Text("Restablecer") }
                }

                Spacer(Modifier.height(10.dp))
                EqCurvePreview(
                    points = bandGains.map { (it / 6f).coerceIn(-1f, 1f) },
                    bassOffset = 0
                )
                Spacer(Modifier.height(14.dp))

                OutlinedTextField(
                    value = nameText,
                    onValueChange = { if (it.length <= 24) nameText = it },
                    label = { Text("Nombre del perfil") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(14.dp))

                freqs.forEachIndexed { idx, hz ->
                    val gain = bandGains[idx]
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = formatFreqLabel(hz),
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.width(62.dp)
                        )
                        ExpressiveSlider(
                            value = gain.toFloat(),
                            valueRange = -6f..6f,
                            steps = 11,
                            onValueChangePreview = { bandGains[idx] = it.roundToInt() },
                            onValueChangeFinished = { bandGains[idx] = it.roundToInt() },
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = if (gain > 0) "+$gain dB" else "$gain dB",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (gain != 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(52.dp)
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!isNew) {
                        OutlinedButton(
                            onClick = {
                                onDeleteCustomEq(initialProfile)
                                editingProfile = null
                            }
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Eliminar")
                        }
                    }
                    Button(
                        onClick = {
                            val built = initialProfile.copy(
                                name = nameText.trim().ifEmpty { "Personalizado" },
                                bands = freqs.mapIndexed { i, hz -> CustomEqBand(hz, bandGains[i]) }
                            )
                            onSaveCustomEq(built, isNew)
                            editingProfile = null
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Guardar y aplicar")
                    }
                }
            }
        }
    }

    // Golden Sound Dedicated ModalBottomSheet
    if (showGoldenSoundSheet) {
        val isScanning = gs.stage == GoldenSoundScanStage.SCANNING_CANAL ||
            gs.stage == GoldenSoundScanStage.HEARING_TEST
        ModalBottomSheet(
            onDismissRequest = {
                if (isScanning) onStopGoldenSoundTest()
                showGoldenSoundSheet = false
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Golden Sound",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Adapta la curva de frecuencias a la acústica de tu canal auditivo y a tu sensibilidad auditiva.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                ExpressiveSwitchRow(
                    icon = Icons.Rounded.AutoAwesome,
                    title = "Activar Golden Sound",
                    subtitle = if (gs.hasProfile) "Perfil auditivo listo en el auricular" else "Calibra tu perfil abajo para mejores resultados",
                    checked = gs.enabled,
                    position = GroupPosition.SINGLE,
                    onCheckedChange = { onToggleFeature(FeatureSwitch.GOLDEN_SOUND, it) }
                )

                gs.statusMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (isScanning) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    OutlinedButton(
                        onClick = onStopGoldenSoundTest,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Detener calibración")
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onStartGoldenSoundEarScan,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Hearing, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Escanear oído", maxLines = 1)
                        }
                        FilledTonalButton(
                            onClick = onStartGoldenSoundHearingTest,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Test auditivo", maxLines = 1)
                        }
                    }
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Sound Master EQ Card
        item {
            SectionLabel("Ecualizador")
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = activeTitle,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = if (activeCustom != null) "6 bandas" else "Preajuste",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = activeDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(14.dp))
                    EqCurvePreview(
                        points = activeCurvePoints,
                        bassOffset = if (bassOn) bassPreview else 0
                    )
                    Spacer(Modifier.height(16.dp))

                    // 2x2 Stock Preset Grid
                    val rows = EqPreset.entries.chunked(2)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        rows.forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                pair.forEach { preset ->
                                    val selected = activeCustom == null && state.eqPreset == preset
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerHigh
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable { onSelectEqPreset(preset) }
                                    ) {
                                        Text(
                                            text = preset.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    Spacer(Modifier.height(12.dp))

                    if (state.customEqProfiles.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            state.customEqProfiles.forEach { prof ->
                                val isSelected = state.activeEqId == prof.id
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        if (isSelected) editingProfile = prof to false
                                        else onSelectCustomEq(prof)
                                    },
                                    label = { Text(prof.name) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Tune,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }

                    // Single clean primary/tonal CTA for Custom 6-Band EQ
                    FilledTonalButton(
                        onClick = {
                            if (activeCustom != null) {
                                editingProfile = activeCustom to false
                            } else if (state.customEqProfiles.size < 3) {
                                val nextId = listOf(4, 5, 6).firstOrNull { id ->
                                    state.customEqProfiles.none { it.id == id }
                                } ?: 4
                                editingProfile = CustomEqProfile.defaultFlat(
                                    id = nextId,
                                    name = "Mi EQ ${state.customEqProfiles.size + 1}"
                                ) to true
                            } else {
                                editingProfile = state.customEqProfiles.first() to false
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = if (activeCustom != null) Icons.Rounded.Tune else Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (activeCustom != null) {
                                "Editar bandas de «${activeCustom.name}»"
                            } else {
                                "Crear ecualizador personalizado (6 bandas)"
                            }
                        )
                    }
                }
            }
        }

        // BassWave Expressive Group
        item {
            SectionLabel("Graves dinámicos")
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                ExpressiveSwitchRow(
                    icon = Icons.Rounded.GraphicEq,
                    title = FeatureSwitch.BASS_ENGINE.title,
                    subtitle = FeatureSwitch.BASS_ENGINE.subtitle,
                    checked = bassOn,
                    position = if (bassOn) GroupPosition.TOP else GroupPosition.SINGLE,
                    onCheckedChange = { onToggleFeature(FeatureSwitch.BASS_ENGINE, it) }
                )
                AnimatedVisibility(
                    visible = bassOn,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Surface(
                        shape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 24.dp, bottomEnd = 24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Intensidad BassWave",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = if (bassPreview > 0) "+$bassPreview" else "$bassPreview",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            ExpressiveSlider(
                                value = state.bassLevel.toFloat(),
                                valueRange = -5f..5f,
                                steps = 9,
                                onValueChangePreview = { bassPreview = it.roundToInt() },
                                onValueChangeFinished = {
                                    val v = it.roundToInt()
                                    bassPreview = v
                                    onBassChange(v)
                                }
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Más suave (-5)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Neutro", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Máximo (+5)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        // Unified Audio Enhancements group (Golden Sound + Spatial + LHDC)
        item {
            SectionLabel("Mejoras de audio")
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                ExpressiveActionRow(
                    icon = Icons.Rounded.AutoAwesome,
                    title = FeatureSwitch.GOLDEN_SOUND.title,
                    subtitle = when {
                        gs.enabled && gs.hasProfile -> "Activado · Perfil auditivo calibrado"
                        gs.enabled -> "Activado · Pulsa para calibrar"
                        gs.hasProfile -> "Desactivado · Perfil guardado"
                        else -> "Personaliza el sonido según tu oído"
                    },
                    position = GroupPosition.TOP,
                    onClick = { showGoldenSoundSheet = true }
                )
                ExpressiveSwitchRow(
                    icon = Icons.Rounded.SpatialAudio,
                    title = FeatureSwitch.SPATIAL_AUDIO.title,
                    subtitle = FeatureSwitch.SPATIAL_AUDIO.subtitle,
                    checked = spatialOn,
                    position = GroupPosition.MIDDLE,
                    onCheckedChange = { onToggleFeature(FeatureSwitch.SPATIAL_AUDIO, it) }
                )
                ExpressiveSwitchRow(
                    icon = Icons.Rounded.HighQuality,
                    title = FeatureSwitch.HI_RES_LHDC.title,
                    subtitle = FeatureSwitch.HI_RES_LHDC.subtitle,
                    checked = lhdcOn,
                    position = GroupPosition.BOTTOM,
                    onCheckedChange = { onToggleFeature(FeatureSwitch.HI_RES_LHDC, it) }
                )
            }
        }

        item { Spacer(Modifier.height(8.dp)) }
    }
}
