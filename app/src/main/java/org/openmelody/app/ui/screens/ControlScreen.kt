package org.openmelody.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.NoiseControlOff
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.openmelody.app.protocol.AncStrength
import org.openmelody.app.protocol.FeatureSwitch
import org.openmelody.app.protocol.NoiseControlGroup
import org.openmelody.app.ui.OpenMelodyUiState
import org.openmelody.app.ui.components.BatteryRingCard
import org.openmelody.app.ui.components.ExpressiveSwitchRow
import org.openmelody.app.ui.components.GroupPosition
import org.openmelody.app.ui.components.SectionLabel
import org.openmelody.app.ui.components.TonalIconBadge

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ControlScreen(
    state: OpenMelodyUiState,
    onRefresh: () -> Unit,
    onSelectNoiseGroup: (NoiseControlGroup) -> Unit,
    onSelectAncStrength: (AncStrength) -> Unit,
    onToggleFeature: (FeatureSwitch, Boolean) -> Unit,
    onFindEarbuds: (Boolean, Int) -> Unit
) {
    val activeGroup = state.ancMode.group
    val gameModeOn = state.features[FeatureSwitch.GAME_MODE] == true
    val adaptiveAncOn = state.features[FeatureSwitch.PERSONAL_ANC] == true
    val model = state.connectedModel

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Battery Hero Section
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SectionLabel("Batería")
                IconButton(onClick = onRefresh) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Actualizar batería",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BatteryRingCard(
                    label = "Izquierdo",
                    badgeLetter = "L",
                    battery = state.battery.left,
                    modifier = Modifier.weight(1f)
                )
                BatteryRingCard(
                    label = "Derecho",
                    badgeLetter = "R",
                    battery = state.battery.right,
                    modifier = Modifier.weight(1f)
                )
                BatteryRingCard(
                    label = "Estuche",
                    badgeLetter = "E",
                    battery = state.battery.case,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Noise Control Section (only shown if model supports ANC/Transparency)
        if (model == null || model.supportsAnc || model.supportsTransparency) {
            item {
                SectionLabel("Control de ruido")
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        val groups = NoiseControlGroup.entries
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            groups.forEachIndexed { index, group ->
                                val icon = when (group) {
                                    NoiseControlGroup.ANC -> Icons.Rounded.SurroundSound
                                    NoiseControlGroup.OFF -> Icons.Rounded.NoiseControlOff
                                    NoiseControlGroup.TRANSPARENCY -> Icons.Rounded.Hearing
                                }
                                SegmentedButton(
                                    selected = activeGroup == group,
                                    onClick = { onSelectNoiseGroup(group) },
                                    shape = SegmentedButtonDefaults.itemShape(index, groups.size),
                                    icon = {
                                        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                                    }
                                ) {
                                    Text(
                                        text = when (group) {
                                            NoiseControlGroup.ANC -> "ANC"
                                            NoiseControlGroup.OFF -> "Off"
                                            NoiseControlGroup.TRANSPARENCY -> "Ambiente"
                                        },
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(
                            visible = activeGroup == NoiseControlGroup.ANC,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            Column(modifier = Modifier.padding(top = 14.dp)) {
                                Text(
                                    text = "Intensidad de cancelación",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    AncStrength.entries.forEach { strength ->
                                        val selected = state.ancMode == strength.mode
                                        FilterChip(
                                            selected = selected,
                                            onClick = { onSelectAncStrength(strength) },
                                            label = { Text(strength.label) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = state.lastAncStrength.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            item {
                AnimatedVisibility(
                    visible = activeGroup == NoiseControlGroup.ANC,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    ExpressiveSwitchRow(
                        icon = Icons.Rounded.AutoAwesome,
                        title = FeatureSwitch.PERSONAL_ANC.title,
                        subtitle = FeatureSwitch.PERSONAL_ANC.subtitle,
                        checked = adaptiveAncOn,
                        position = GroupPosition.SINGLE,
                        onCheckedChange = { onToggleFeature(FeatureSwitch.PERSONAL_ANC, it) }
                    )
                }
            }
        }

        // Quick Actions (Low Latency & Find My Earbuds)
        item {
            SectionLabel("Accesos rápidos")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Low Latency quick tile
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = if (gameModeOn) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onToggleFeature(FeatureSwitch.GAME_MODE, !gameModeOn) }
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        TonalIconBadge(icon = Icons.Rounded.SportsEsports, highlighted = gameModeOn)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Baja latencia",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (gameModeOn) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (gameModeOn) "Activado" else "Desactivado",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (gameModeOn) {
                                MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }

                // Find My Earbuds quick tile
                val ringing = state.findTargetActive != 0
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = if (ringing) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onFindEarbuds(!ringing, 3) }
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        TonalIconBadge(
                            icon = if (ringing) Icons.Rounded.Stop else Icons.Rounded.NotificationsActive,
                            highlighted = ringing
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Buscar",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (ringing) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (ringing) "Sonando… pulsa para parar" else "Hacer sonar ambos",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (ringing) {
                                MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f)
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
        }

        // Individual Left / Right ring controls when Find is active
        item {
            AnimatedVisibility(visible = state.findTargetActive != 0) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Tono individual:",
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(onClick = { onFindEarbuds(true, 1) }) { Text("Izq") }
                        FilledTonalButton(onClick = { onFindEarbuds(true, 2) }) { Text("Der") }
                        OutlinedButton(onClick = { onFindEarbuds(false, 3) }) { Text("Parar") }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(8.dp)) }
    }
}
