package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CircuitComponent
import com.example.model.ComponentTelemetry
import com.example.model.ComponentType
import com.example.model.InstrumentCategory
import com.example.model.ToolMode
import com.example.model.WireColor
import com.example.ui.canvas.drawInstrument
import com.example.ui.theme.CopperAmber
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceContainerHigh
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated

@Composable
fun InstrumentDrawer(
    toolMode: ToolMode,
    selectedWireColor: WireColor,
    schematicMode: Boolean,
    onToolModeChange: (ToolMode) -> Unit,
    onWireColorChange: (WireColor) -> Unit,
    onAddInstrument: (ComponentType) -> Unit,
    modifier: Modifier = Modifier,
    applyBottomInsets: Boolean = false
) {
    var expanded by remember { mutableStateOf(true) }
    var activeCategory by remember { mutableStateOf(InstrumentCategory.POWER) }
    val itemsInCategory = remember(activeCategory) {
        ComponentType.entries.filter { it.category == activeCategory }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = SurfaceDark.copy(alpha = 0.96f),
        tonalElevation = 8.dp
    ) {
        Column(
            modifier = if (applyBottomInsets) Modifier.navigationBarsPadding() else Modifier
        ) {
            HorizontalDivider(color = SurfaceBorder, thickness = 1.dp)

            // Tool Mode Bar (Move / Wire) + Collapse handle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ModeToggleChip(
                    label = stringResource(R.string.mode_move),
                    icon = Icons.Filled.PanTool,
                    selected = toolMode == ToolMode.MOVE,
                    accent = ElectricCyan,
                    testTag = "mode_move_button",
                    onClick = { onToolModeChange(ToolMode.MOVE) }
                )
                ModeToggleChip(
                    label = stringResource(R.string.mode_wire),
                    icon = Icons.Filled.Cable,
                    selected = toolMode == ToolMode.WIRE,
                    accent = CopperAmber,
                    testTag = "mode_wire_button",
                    onClick = { onToolModeChange(ToolMode.WIRE) }
                )

                Spacer(modifier = Modifier.weight(1f))

                IconButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier.testTag("drawer_toggle_button")
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Filled.KeyboardArrowDown else Icons.Filled.KeyboardArrowUp,
                        contentDescription = stringResource(R.string.label_instruments),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Wire color swatch row when Wire mode is selected
            AnimatedVisibility(visible = toolMode == ToolMode.WIRE) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Wire:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 4.dp)
                    )
                    WireColor.entries.forEach { wc ->
                        val isSelected = wc == selectedWireColor
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { onWireColorChange(wc) }
                                .testTag("wire_color_${wc.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (isSelected) 28.dp else 22.dp)
                                    .clip(CircleShape)
                                    .background(wc.color)
                                    .border(
                                        width = if (isSelected) 3.dp else 1.5.dp,
                                        color = if (isSelected) Color.White else SurfaceBorder,
                                        shape = CircleShape
                                    )
                            )
                        }
                    }
                }
            }

            // Collapsible Parts Kit Tray
            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Category Tabs
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        InstrumentCategory.entries.forEach { cat ->
                            val selected = cat == activeCategory
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) CopperAmber.copy(alpha = 0.18f) else Color.Transparent,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { activeCategory = cat }
                                    .testTag("category_${cat.name.lowercase()}")
                            ) {
                                Text(
                                    text = cat.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) CopperAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }

                    // Scrollable miniature rendered instrument cards
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(itemsInCategory, key = { it.name }) { type ->
                            InstrumentPartCard(
                                type = type,
                                schematicMode = schematicMode,
                                onClick = { onAddInstrument(type) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeToggleChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) accent.copy(alpha = 0.18f) else SurfaceElevated,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(
                width = 1.2.dp,
                color = if (selected) accent else SurfaceBorder,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) accent else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun InstrumentPartCard(
    type: ComponentType,
    schematicMode: Boolean,
    onClick: () -> Unit
) {
    val previewComp = remember(type) {
        CircuitComponent(
            id = "preview_${type.name}",
            type = type,
            label = "",
            x = 0f,
            y = 0f,
            switchClosed = type == ComponentType.SWITCH
        )
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = SurfaceContainerHigh,
        modifier = Modifier
            .width(88.dp)
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, SurfaceBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("add_instrument_${type.name.lowercase()}")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(width = 76.dp, height = 46.dp)) {
                    val maxDim = maxOf(type.halfWidth * 2f, type.halfHeight * 2f).coerceAtLeast(40f)
                    val s = minOf(size.width / (maxDim * 1.18f), size.height / (maxDim * 1.05f)).coerceAtMost(0.66f)
                    withTransform({
                        translate(left = size.width / 2f, top = size.height / 2f)
                        scale(scaleX = s, scaleY = s, pivot = Offset.Zero)
                    }) {
                        drawInstrument(
                            component = previewComp,
                            telemetry = ComponentTelemetry(brightness = if (type == ComponentType.LED || type == ComponentType.BULB) 0.55f else 0f),
                            isSelected = false,
                            hoveredTerminal = null,
                            isWireMode = false,
                            schematicMode = schematicMode,
                            motorAngleDeg = 20f,
                            buzzerPulse = 0.4f
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = null,
                    tint = CopperAmber.copy(alpha = 0.7f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(14.dp)
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = type.shortName,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
