package org.openmelody.app.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SwipeVertical
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import org.openmelody.app.protocol.SlideAction
import org.openmelody.app.protocol.TouchAction
import org.openmelody.app.ui.OpenMelodyUiState
import org.openmelody.app.ui.components.ExpressiveActionRow
import org.openmelody.app.ui.components.GroupPosition
import org.openmelody.app.ui.components.SectionLabel

private data class EarGestureItem(
    val gesture: Int,
    val title: String,
    val current: TouchAction
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TouchControlsScreen(
    state: OpenMelodyUiState,
    onUpdateTouchAction: (Int, Int, TouchAction) -> Unit,
    onUpdateSlideAction: (Int, SlideAction) -> Unit
) {
    // 1 = Left, 2 = Right
    var selectedSide by remember { mutableIntStateOf(1) }
    var editingTap by remember { mutableStateOf<EarGestureItem?>(null) }
    var editingSlide by remember { mutableStateOf(false) }

    val tm = state.touchMapping
    val sideName = if (selectedSide == 1) "Izquierdo" else "Derecho"
    val currentSlide = if (selectedSide == 1) tm.leftSlide else tm.rightSlide

    editingTap?.let { item ->
        ModalBottomSheet(onDismissRequest = { editingTap = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
            ) {
                Text(
                    text = "${item.title} · $sideName",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
                TouchAction.entries.forEach { action ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onUpdateTouchAction(selectedSide, item.gesture, action)
                                editingTap = null
                            }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = action == item.current,
                            onClick = {
                                onUpdateTouchAction(selectedSide, item.gesture, action)
                                editingTap = null
                            }
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(text = action.label, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
    }

    if (editingSlide) {
        ModalBottomSheet(onDismissRequest = { editingSlide = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
            ) {
                Text(
                    text = "Deslizar en vástago · $sideName",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
                SlideAction.entries.forEach { action ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onUpdateSlideAction(selectedSide, action)
                                editingSlide = false
                            }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = action == currentSlide,
                            onClick = {
                                onUpdateSlideAction(selectedSide, action)
                                editingSlide = false
                            }
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(text = action.label, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
    }

    val tapItems = buildList {
        if (1 in tm.reportedGestures) {
            add(EarGestureItem(1, "Un toque", if (selectedSide == 1) tm.leftSingleTap else tm.rightSingleTap))
        }
        add(EarGestureItem(2, "Doble toque", if (selectedSide == 1) tm.leftDoubleTap else tm.rightDoubleTap))
        add(EarGestureItem(3, "Triple toque", if (selectedSide == 1) tm.leftTripleTap else tm.rightTripleTap))
        add(EarGestureItem(4, "Mantener pulsado", if (selectedSide == 1) tm.leftHold else tm.rightHold))
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Left / Right Segmented Switcher
        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = selectedSide == 1,
                    onClick = { selectedSide = 1 },
                    shape = SegmentedButtonDefaults.itemShape(0, 2)
                ) {
                    Text("Izquierdo (L)")
                }
                SegmentedButton(
                    selected = selectedSide == 2,
                    onClick = { selectedSide = 2 },
                    shape = SegmentedButtonDefaults.itemShape(1, 2)
                ) {
                    Text("Derecho (R)")
                }
            }
        }

        // Tap & Hold gestures
        item {
            SectionLabel("Toques y pulsaciones")
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                tapItems.forEachIndexed { idx, item ->
                    val pos = when {
                        tapItems.size == 1 -> GroupPosition.SINGLE
                        idx == 0 -> GroupPosition.TOP
                        idx == tapItems.lastIndex -> GroupPosition.BOTTOM
                        else -> GroupPosition.MIDDLE
                    }
                    ExpressiveActionRow(
                        icon = Icons.Rounded.TouchApp,
                        title = item.title,
                        subtitle = item.current.label,
                        position = pos,
                        onClick = { editingTap = item }
                    )
                }
            }
        }

        // Stem Slide gesture
        item {
            SectionLabel("Deslizar en el vástago")
            ExpressiveActionRow(
                icon = Icons.Rounded.SwipeVertical,
                title = "Deslizar arriba / abajo",
                subtitle = currentSlide.label,
                position = GroupPosition.SINGLE,
                onClick = { editingSlide = true }
            )
        }

        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Los cambios se guardan directamente en la memoria del auricular y se aplican al instante.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }

        item { Spacer(Modifier.height(8.dp)) }
    }
}
