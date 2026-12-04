package org.openmelody.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.openmelody.app.ota.OtaStage
import org.openmelody.app.ui.OpenMelodyUiState
import org.openmelody.app.ui.components.ExpressiveActionRow
import org.openmelody.app.ui.components.GroupPosition
import org.openmelody.app.ui.components.SectionLabel

@Composable
fun FirmwareScreen(
    state: OpenMelodyUiState,
    onPickFirmwareFile: () -> Unit,
    onStartOta: () -> Unit,
    onAbortOta: () -> Unit
) {
    var showConfirmDialog by remember { mutableStateOf(false) }
    var showDiagnostics by remember { mutableStateOf(false) }

    val otaBusy = state.otaProgress.stage in setOf(
        OtaStage.NEGOTIATING,
        OtaStage.TRANSFERRING,
        OtaStage.VERIFYING_IMAGE,
        OtaStage.COMMITTING
    )
    val info = state.selectedFirmwareInfo

    if (showConfirmDialog && info != null) {
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            icon = { Icon(Icons.Rounded.Warning, contentDescription = null) },
            title = { Text("Instalar firmware manualmente") },
            text = {
                Text(
                    buildString {
                        append("Se instalará «${info.fileName}» (${info.sizeBytes / 1024} KB) en ${state.connectedName ?: "tus auriculares"}.\n\n")
                        append("Antes de continuar asegúrate de que:\n")
                        append("• Ambos auriculares tienen más del 30 % de batería.\n")
                        append("• El estuche está abierto y cerca del teléfono.\n")
                        append("• No cerrarás la app durante la transferencia.\n")
                        if (info.warnings.isNotEmpty()) {
                            append("\nAvisos detectados:\n")
                            info.warnings.forEach { append("• $it\n") }
                        }
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmDialog = false
                        onStartOta()
                    }
                ) { Text("Instalar ahora") }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDialog = false }) { Text("Cancelar") }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Android System Update inspired Hero
        item {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SystemUpdate,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = state.connectedModel?.displayName ?: "Actualización de firmware",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(4.dp))
                    val fw = state.firmwareVersion
                    Text(
                        text = "Versión instalada: ${fw?.displayShort ?: "Sin leer"}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (fw != null && fw.displayBreakdown != fw.displayShort) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = fw.displayBreakdown,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                    FilledTonalButton(
                        onClick = onPickFirmwareFile,
                        enabled = !otaBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (info == null) "Seleccionar paquete (.bin)" else "Elegir otro paquete (.bin)")
                    }
                }
            }
        }

        // Pre-flight Verification Card
        if (info != null) {
            item {
                SectionLabel("Verificación del paquete")
                val healthy = info.isStructurallyValid && info.warnings.isEmpty()
                val cardBg = if (healthy) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.errorContainer
                }
                val cardFg = if (healthy) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onErrorContainer
                }

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = cardBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (healthy) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = cardFg
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = if (healthy) "Paquete verificado y listo" else "Revisa los avisos del archivo",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = cardFg
                                )
                                Text(
                                    text = info.fileName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cardFg.copy(alpha = 0.85f)
                                )
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(color = cardFg.copy(alpha = 0.16f))
                        Spacer(Modifier.height(10.dp))

                        MetaLine("Integridad CRC32", if (info.crcMatches) "Correcta" else "Error de suma", cardFg)
                        MetaLine("Tamaño", "${info.sizeBytes / 1024} KB (${info.lzmaBlockCount} bloques)", cardFg)
                        info.chip?.let { MetaLine("Plataforma", it, cardFg) }
                        info.swVersion?.let { MetaLine("Versión destino", "v$it (HW ${info.hwVersion ?: "—"})", cardFg) }
                        info.pidHex?.let { MetaLine("ID de modelo", it, cardFg) }
                        info.buildDate?.let { MetaLine("Compilación", it, cardFg) }

                        if (info.warnings.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            info.warnings.forEach { w ->
                                Text(
                                    text = "• $w",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = cardFg
                                )
                            }
                        }
                    }
                }
            }

            // Transfer & Action Card
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = state.otaProgress.message,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium
                        )
                        if (otaBusy || state.otaProgress.stage == OtaStage.COMPLETED) {
                            Spacer(Modifier.height(12.dp))
                            LinearProgressIndicator(
                                progress = { state.otaProgress.fraction },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        if (otaBusy) {
                            OutlinedButton(
                                onClick = onAbortOta,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Cancelar de forma segura")
                            }
                        } else {
                            Button(
                                onClick = { showConfirmDialog = true },
                                enabled = state.isConnected && info.isStructurallyValid,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    when {
                                        !state.isConnected -> "Conecta un dispositivo primero"
                                        !info.isStructurallyValid -> "Archivo no válido (CRC32 incorrecto)"
                                        else -> "Instalar actualización"
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Collapsible Developer Diagnostics (hidden by default so main UX stays clean)
        item {
            SectionLabel("Avanzado")
            ExpressiveActionRow(
                icon = Icons.Rounded.BugReport,
                title = "Diagnóstico de comunicación",
                subtitle = if (showDiagnostics) "Ocultar registro de tramas Bluetooth" else "Ver registro técnico (${state.packetLogs.size} eventos)",
                position = GroupPosition.SINGLE,
                onClick = { showDiagnostics = !showDiagnostics }
            )
        }

        if (showDiagnostics) {
            items(state.packetLogs.reversed()) { log ->
                Text(
                    text = "[${log.direction}] ${log.summary}" + if (log.hex.isNotEmpty()) "\n  ${log.hex}" else "",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
        }

        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun MetaLine(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = color.copy(alpha = 0.78f))
        Text(text = value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = color)
    }
}
