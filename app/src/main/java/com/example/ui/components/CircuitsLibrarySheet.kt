package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CircuitPreset
import com.example.data.SavedCircuit
import com.example.model.CircuitBlueprint
import com.example.model.ComponentTelemetry
import com.example.model.FlowMode
import com.example.ui.canvas.drawInstrument
import com.example.ui.canvas.drawJumperWire
import com.example.ui.theme.BenchBackground
import com.example.ui.theme.CopperAmber
import com.example.ui.theme.DangerRed
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import kotlin.math.min

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CircuitsLibrarySheet(
    presets: List<CircuitPreset>,
    savedCircuits: List<SavedCircuit>,
    onSelectPreset: (CircuitPreset) -> Unit,
    onSelectSaved: (SavedCircuit) -> Unit,
    onDeleteSaved: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceDark
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Circuit Library",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            )
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = SurfaceDark,
                contentColor = CopperAmber,
                indicator = { positions ->
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(positions[selectedTab]),
                        color = CopperAmber
                    )
                }
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text(stringResource(R.string.label_starter_labs)) },
                    modifier = Modifier.testTag("library_tab_presets")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("${stringResource(R.string.label_saved_circuits)} (${savedCircuits.size})") },
                    modifier = Modifier.testTag("library_tab_saved")
                )
            }

            if (selectedTab == 0) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(420.dp),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(presets, key = { it.id }) { preset ->
                        CircuitPreviewCard(
                            title = preset.title,
                            subtitle = preset.subtitle,
                            badge = preset.badge,
                            blueprint = preset.blueprint,
                            onClick = {
                                onSelectPreset(preset)
                                onDismiss()
                            }
                        )
                    }
                }
            } else {
                if (savedCircuits.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp)
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FolderOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.label_empty_saved),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(420.dp),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(savedCircuits, key = { it.id }) { saved ->
                            CircuitPreviewCard(
                                title = saved.name,
                                subtitle = "${saved.componentCount} instruments · ${saved.wireCount} wires",
                                badge = "Saved",
                                blueprint = saved.blueprint,
                                onDelete = { onDeleteSaved(saved.id) },
                                onClick = {
                                    onSelectSaved(saved)
                                    onDismiss()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CircuitPreviewCard(
    title: String,
    subtitle: String,
    badge: String,
    blueprint: CircuitBlueprint,
    onDelete: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = SurfaceElevated,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, SurfaceBorder, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Live miniature schematic thumbnail rendered from the actual blueprint!
            Box(
                modifier = Modifier
                    .size(width = 86.dp, height = 64.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(BenchBackground)
                    .border(1.dp, SurfaceBorder, RoundedCornerShape(10.dp))
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val comps = blueprint.components
                    if (comps.isNotEmpty()) {
                        val minX = comps.minOf { it.x - it.type.halfWidth }
                        val maxX = comps.maxOf { it.x + it.type.halfWidth }
                        val minY = comps.minOf { it.y - it.type.halfHeight }
                        val maxY = comps.maxOf { it.y + it.type.halfHeight }
                        val bw = (maxX - minX).coerceAtLeast(100f)
                        val bh = (maxY - minY).coerceAtLeast(100f)
                        val s = min((size.width * 0.86f) / bw, (size.height * 0.86f) / bh)
                        val cx = (minX + maxX) / 2f
                        val cy = (minY + maxY) / 2f
                        val byId = comps.associateBy { it.id }

                        withTransform({
                            translate(left = size.width / 2f - cx * s, top = size.height / 2f - cy * s)
                            scale(scaleX = s, scaleY = s, pivot = Offset.Zero)
                        }) {
                            blueprint.wires.forEach { w ->
                                val f = byId[w.fromComponentId] ?: return@forEach
                                val t = byId[w.toComponentId] ?: return@forEach
                                val p1 = f.getTerminalWorldPos(w.fromTerminalId)
                                val p2 = t.getTerminalWorldPos(w.toTerminalId)
                                drawJumperWire(
                                    start = Offset(p1.first, p1.second),
                                    end = Offset(p2.first, p2.second),
                                    color = w.color,
                                    currentA = 0.0,
                                    isSelected = false,
                                    isShorted = false,
                                    flowMode = FlowMode.OFF,
                                    schematicMode = true
                                )
                            }
                            comps.forEach { c ->
                                drawInstrument(
                                    component = c,
                                    telemetry = ComponentTelemetry(),
                                    isSelected = false,
                                    hoveredTerminal = null,
                                    isWireMode = false,
                                    schematicMode = true,
                                    motorAngleDeg = 0f,
                                    buzzerPulse = 0f
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = CopperAmber.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = CopperAmber,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
            }

            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.action_delete), tint = DangerRed)
                }
            } else {
                Icon(
                    imageVector = Icons.Filled.Bolt,
                    contentDescription = null,
                    tint = ElectricCyan,
                    modifier = Modifier
                        .padding(start = 4.dp)
                        .size(20.dp)
                )
            }
        }
    }
}
