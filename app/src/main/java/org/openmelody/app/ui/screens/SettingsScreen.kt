package org.openmelody.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Earbuds
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.openmelody.app.protocol.FeatureSwitch
import org.openmelody.app.protocol.FitSealStatus
import org.openmelody.app.ui.OpenMelodyUiState
import org.openmelody.app.ui.components.ExpressiveActionRow
import org.openmelody.app.ui.components.ExpressiveSlider
import org.openmelody.app.ui.components.ExpressiveSwitchRow
import org.openmelody.app.ui.components.GroupPosition
import org.openmelody.app.ui.components.SectionLabel
import org.openmelody.app.ui.components.TonalIconBadge
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: OpenMelodyUiState,
    onToggleFeature: (FeatureSwitch, Boolean) -> Unit,
    onPromptVolumeChange: (Int) -> Unit,
    onStartFitTest: () -> Unit,
    onStopFitTest: () -> Unit,
    onClearFitTest: () -> Unit,
    onOpenTouchControls: () -> Unit,
    onOpenDualConnection: () -> Unit,
    onOpenDeviceSwitcher: () -> Unit,
    onOpenFirmware: () -> Unit
) {
    var volPreview by remember(state.promptVolume) { mutableIntStateOf(state.promptVolume) }
    var showFitTestSheet by remember { mutableStateOf(false) }

    // Earbud Fit Test interactive ModalBottomSheet (0x0405 + 0x0204)
    if (showFitTestSheet) {
        ModalBottomSheet(
            onDismissRequest = {
                if (state.fitTestRunning) onStopFitTest()
                showFitTestSheet = false
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
            ) {
                Text(
                    text = "Prueba de ajuste de almohadillas",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Colócate ambos auriculares bien ajustados. Se reproducirá un breve tono para medir el sellado acústico en cada oído.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(16.dp))

                if (state.fitTestRunning) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Analizando sellado acústico…",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(16.dp))
                    OutlinedButton(
                        onClick = onStopFitTest,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Detener prueba") }
                } else {
                    state.fitTestResult?.let { res ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FitResultCard("Izquierdo (L)", res.left, Modifier.weight(1f))
                            FitResultCard("Derecho (R)", res.right, Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(16.dp))
                    }
                    Button(
                        onClick = {
                            onClearFitTest()
                            onStartFitTest()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (state.fitTestResult == null) "Iniciar prueba" else "Repetir prueba")
                    }
                }
            }
        }
    }

    val dualOn = state.features[FeatureSwitch.DUAL_CONNECTION] == true
    val dualSubtitle = when {
        dualOn && state.multiConnectDevices.isNotEmpty() -> {
            val activeCount = state.multiConnectDevices.count { it.isConnected }
            "Activada · $activeCount de ${state.multiConnectDevices.size} conectados"
        }
        dualOn -> "Activada · Gestionar dispositivos"
        else -> "Desactivada"
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Primary progressive-disclosure destinations
        item {
            SectionLabel("Auriculares")
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                ExpressiveActionRow(
                    icon = Icons.Rounded.TouchApp,
                    title = "Controles táctiles",
                    subtitle = "Toques, pulsación larga y deslizar por auricular",
                    position = GroupPosition.TOP,
                    onClick = onOpenTouchControls
                )
                ExpressiveActionRow(
                    icon = Icons.Rounded.Devices,
                    title = "Conexión dual",
                    subtitle = dualSubtitle,
                    position = GroupPosition.MIDDLE,
                    onClick = onOpenDualConnection
                )
                ExpressiveActionRow(
                    icon = Icons.Rounded.Earbuds,
                    title = "Prueba de ajuste",
                    subtitle = state.fitTestResult?.let {
                        "Izq: ${it.left.label} · Der: ${it.right.label}"
                    } ?: "Comprueba el sellado acústico de las almohadillas",
                    position = GroupPosition.BOTTOM,
                    onClick = { showFitTestSheet = true }
                )
            }
        }

        // Behavior & Audio Cues
        item {
            SectionLabel("Comportamiento y avisos")
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                ExpressiveSwitchRow(
                    icon = Icons.Rounded.Hearing,
                    title = FeatureSwitch.IN_EAR_DETECTION.title,
                    subtitle = FeatureSwitch.IN_EAR_DETECTION.subtitle,
                    checked = state.features[FeatureSwitch.IN_EAR_DETECTION] == true,
                    position = GroupPosition.TOP,
                    onCheckedChange = { onToggleFeature(FeatureSwitch.IN_EAR_DETECTION, it) }
                )
                ExpressiveSwitchRow(
                    icon = Icons.Rounded.CameraAlt,
                    title = FeatureSwitch.CAMERA_SHUTTER.title,
                    subtitle = FeatureSwitch.CAMERA_SHUTTER.subtitle,
                    checked = state.features[FeatureSwitch.CAMERA_SHUTTER] == true,
                    position = GroupPosition.MIDDLE,
                    onCheckedChange = { onToggleFeature(FeatureSwitch.CAMERA_SHUTTER, it) }
                )
                Surface(
                    shape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 24.dp, bottomEnd = 24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TonalIconBadge(icon = Icons.AutoMirrored.Rounded.VolumeUp, highlighted = true)
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Volumen de tonos de aviso",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Nivel $volPreview de 10",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        ExpressiveSlider(
                            value = state.promptVolume.toFloat(),
                            valueRange = 1f..10f,
                            steps = 8,
                            onValueChangePreview = { volPreview = it.roundToInt() },
                            onValueChangeFinished = {
                                val v = it.roundToInt()
                                volPreview = v
                                onPromptVolumeChange(v)
                            }
                        )
                    }
                }
            }
        }

        // System, Firmware & Device Info
        item {
            SectionLabel("Sistema")
            val fw = state.firmwareVersion
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                ExpressiveActionRow(
                    icon = Icons.Rounded.SystemUpdate,
                    title = "Actualización de firmware",
                    subtitle = buildString {
                        append(fw?.displayShort?.let { "Versión $it" } ?: "Opciones avanzadas")
                        append(" · Instalación manual (.bin)")
                    },
                    position = GroupPosition.TOP,
                    onClick = onOpenFirmware
                )
                ExpressiveActionRow(
                    icon = Icons.Rounded.Bluetooth,
                    title = "Cambiar o desconectar auricular",
                    subtitle = state.connectedName ?: "Sin dispositivo",
                    position = GroupPosition.MIDDLE,
                    onClick = onOpenDeviceSwitcher
                )
                Surface(
                    shape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 24.dp, bottomEnd = 24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TonalIconBadge(icon = Icons.Rounded.Info, highlighted = false)
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text(
                                text = state.connectedModel?.displayName ?: "Auricular compatible",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = buildString {
                                    append("Firmware ${fw?.displayShort ?: "desconocido"}")
                                    state.productId?.let { append(" · PID 0x%06X".format(it)) }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (fw != null && fw.displayBreakdown != fw.displayShort) {
                                Text(
                                    text = fw.displayBreakdown,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun FitResultCard(label: String, status: FitSealStatus, modifier: Modifier = Modifier) {
    val bg = if (status.isGood) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.errorContainer
    }
    val fg = if (status.isGood) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onErrorContainer
    }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = bg,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (status.isGood) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = fg
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = status.label,
                style = MaterialTheme.typography.bodySmall,
                color = fg.copy(alpha = 0.9f)
            )
        }
    }
}
