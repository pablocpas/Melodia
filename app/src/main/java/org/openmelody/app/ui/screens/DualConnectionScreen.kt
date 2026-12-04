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
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Laptop
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.openmelody.app.protocol.FeatureSwitch
import org.openmelody.app.ui.OpenMelodyUiState
import org.openmelody.app.ui.components.ExpressiveSwitchRow
import org.openmelody.app.ui.components.GroupPosition
import org.openmelody.app.ui.components.SectionLabel
import org.openmelody.app.ui.components.TonalIconBadge

@Composable
fun DualConnectionScreen(
    state: OpenMelodyUiState,
    onToggleDualConnection: (Boolean) -> Unit,
    onRefreshDevices: () -> Unit
) {
    val dualOn = state.features[FeatureSwitch.DUAL_CONNECTION] == true

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ExpressiveSwitchRow(
                icon = Icons.Rounded.Devices,
                title = FeatureSwitch.DUAL_CONNECTION.title,
                subtitle = FeatureSwitch.DUAL_CONNECTION.subtitle,
                checked = dualOn,
                position = GroupPosition.SINGLE,
                onCheckedChange = onToggleDualConnection
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SectionLabel("Dispositivos vinculados (${state.multiConnectDevices.size})")
                IconButton(onClick = onRefreshDevices) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Actualizar dispositivos",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (state.multiConnectDevices.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (dualOn) {
                            "No se han encontrado otros dispositivos emparejados todavía. Conecta los auriculares a un segundo equipo (portátil, tablet u otro móvil) para verlo aquí."
                        } else {
                            "Activa la conexión dual para mantener dos dispositivos conectados simultáneamente."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    state.multiConnectDevices.forEachIndexed { idx, dev ->
                        val shape = when {
                            state.multiConnectDevices.size == 1 -> RoundedCornerShape(24.dp)
                            idx == 0 -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
                            idx == state.multiConnectDevices.lastIndex -> RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
                            else -> RoundedCornerShape(4.dp)
                        }
                        Surface(
                            shape = shape,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TonalIconBadge(
                                    icon = if (dev.isCurrentDevice) Icons.Rounded.Smartphone else Icons.Rounded.Laptop,
                                    highlighted = dev.isConnected
                                )
                                Spacer(Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = dev.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = dev.macAddress,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                val badgeBg = when {
                                    dev.isCurrentDevice -> MaterialTheme.colorScheme.primaryContainer
                                    dev.isConnected -> MaterialTheme.colorScheme.secondaryContainer
                                    else -> MaterialTheme.colorScheme.surfaceContainerHighest
                                }
                                val badgeFg = when {
                                    dev.isCurrentDevice -> MaterialTheme.colorScheme.onPrimaryContainer
                                    dev.isConnected -> MaterialTheme.colorScheme.onSecondaryContainer
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = badgeBg
                                ) {
                                    Text(
                                        text = when {
                                            dev.isCurrentDevice -> "Este móvil"
                                            dev.isConnected -> "Conectado"
                                            else -> "Guardado"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = badgeFg,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(8.dp)) }
    }
}
