package org.openmelody.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.openmelody.app.bluetooth.DiscoveredDevice
import org.openmelody.app.protocol.DeviceCatalog
import org.openmelody.app.ui.OpenMelodyUiState
import org.openmelody.app.ui.components.GroupPosition
import org.openmelody.app.ui.components.SectionLabel
import org.openmelody.app.ui.components.TonalIconBadge
import org.openmelody.app.ui.components.expressiveGroupShape

/**
 * Full-screen Material You welcome / connection view shown when no earbuds are connected.
 */
@Composable
fun DisconnectedHomeView(
    state: OpenMelodyUiState,
    hasBluetoothPermission: Boolean,
    onRequestPermissions: () -> Unit,
    onRefresh: () -> Unit,
    onConnect: (DiscoveredDevice) -> Unit
) {
    val realDevices = state.bondedDevices.filterNot { it.isDemo }
    val demoDevice = state.bondedDevices.firstOrNull { it.isDemo }
    var showCatalog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Editorial hero welcome card
        item {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Headphones,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "Conecta tus auriculares",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Compatible con OnePlus Buds y OPPO Enco sin cuenta ni telemetría. Abre el estuche cerca del teléfono y elige tu dispositivo.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                        textAlign = TextAlign.Center
                    )
                    if (!hasBluetoothPermission) {
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = onRequestPermissions) {
                            Icon(Icons.Rounded.Bluetooth, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Permitir acceso Bluetooth")
                        }
                    }
                }
            }
        }

        // Bonded devices list
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SectionLabel("Dispositivos emparejados")
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Actualizar")
                }
            }
        }

        if (realDevices.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (hasBluetoothPermission) {
                            "No se encontraron auriculares emparejados en Ajustes de Android. Emparéjalos primero desde Bluetooth y pulsa actualizar."
                        } else {
                            "Concede el permiso Bluetooth para mostrar tus auriculares emparejados."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        } else {
            itemsIndexed(realDevices, key = { _, d -> d.address }) { index, device ->
                val pos = when {
                    realDevices.size == 1 -> GroupPosition.SINGLE
                    index == 0 -> GroupPosition.TOP
                    index == realDevices.lastIndex -> GroupPosition.BOTTOM
                    else -> GroupPosition.MIDDLE
                }
                DeviceRow(
                    device = device,
                    isConnecting = state.isConnecting,
                    isCurrent = false,
                    position = pos,
                    onConnect = { onConnect(device) },
                    onDisconnect = {}
                )
            }
        }

        // Demo preview option
        if (demoDevice != null) {
            item {
                SectionLabel("Vista previa sin auriculares")
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !state.isConnecting) { onConnect(demoDevice) }
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TonalIconBadge(icon = Icons.Rounded.PlayCircleOutline, highlighted = false)
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Probar modo demo",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Explora controles, ecualizador y validador de firmware simulando unos OnePlus Buds 4",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Expandable supported models list
        item {
            Spacer(Modifier.height(4.dp))
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${DeviceCatalog.models.size} modelos HeyMelody compatibles",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "OnePlus Buds, Nord Buds y OPPO Enco",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { showCatalog = !showCatalog }) {
                            Text(if (showCatalog) "Ocultar" else "Ver lista")
                        }
                    }
                    if (showCatalog) {
                        Spacer(Modifier.height(8.dp))
                        DeviceCatalog.models.forEach { m ->
                            Text(
                                text = "• ${m.displayName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Material 3 ModalBottomSheet for switching devices from the top bar pill at any time.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DevicePickerSheet(
    state: OpenMelodyUiState,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit,
    onConnect: (DiscoveredDevice) -> Unit,
    onDisconnect: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Cambiar dispositivo",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Actualizar")
                }
            }

            state.bondedDevices.forEachIndexed { index, device ->
                val isCurrent = state.isConnected && state.connectedAddress == device.address
                val pos = when {
                    state.bondedDevices.size == 1 -> GroupPosition.SINGLE
                    index == 0 -> GroupPosition.TOP
                    index == state.bondedDevices.lastIndex -> GroupPosition.BOTTOM
                    else -> GroupPosition.MIDDLE
                }
                DeviceRow(
                    device = device,
                    isConnecting = state.isConnecting,
                    isCurrent = isCurrent,
                    position = pos,
                    onConnect = {
                        onConnect(device)
                        onDismiss()
                    },
                    onDisconnect = {
                        onDisconnect()
                        onDismiss()
                    }
                )
            }
        }
    }
}

@Composable
private fun DeviceRow(
    device: DiscoveredDevice,
    isConnecting: Boolean,
    isCurrent: Boolean,
    position: GroupPosition,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit
) {
    Surface(
        shape = expressiveGroupShape(position),
        color = if (isCurrent) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = !isConnecting && !isCurrent, onClick = onConnect)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TonalIconBadge(
                icon = when {
                    isCurrent -> Icons.Rounded.BluetoothConnected
                    device.matchedModel != null -> Icons.Rounded.Headphones
                    else -> Icons.Rounded.Bluetooth
                },
                highlighted = isCurrent || device.matchedModel != null
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = device.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isCurrent) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = when {
                        device.isDemo -> "Simulación local para pruebas"
                        device.matchedModel != null -> device.matchedModel.brand.displayName
                        else -> device.address
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isCurrent) {
                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
            Spacer(Modifier.width(8.dp))
            when {
                isConnecting -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                isCurrent -> OutlinedButton(onClick = onDisconnect) { Text("Desconectar") }
                else -> FilledTonalButton(onClick = onConnect) { Text("Conectar") }
            }
        }
    }
}
