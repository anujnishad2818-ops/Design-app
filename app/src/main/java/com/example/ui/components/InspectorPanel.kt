package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CircuitComponent
import com.example.model.ComponentTelemetry
import com.example.model.ComponentType
import com.example.model.ElectronicsFormat
import com.example.model.LedColor
import com.example.model.MultimeterMode
import com.example.model.WireColor
import com.example.model.WireConnection
import com.example.ui.theme.CopperAmber
import com.example.ui.theme.DangerRed
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.SafeGreen
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceElevated
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

@Composable
fun ComponentInspectorCard(
    component: CircuitComponent,
    telemetry: ComponentTelemetry,
    onRotate: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
    onToggleSwitch: () -> Unit,
    onReplaceBlown: () -> Unit,
    onVoltageChange: (Double) -> Unit,
    onResistanceChange: (Double) -> Unit,
    onCapacitanceChange: (Double) -> Unit,
    onPotChange: (Float) -> Unit,
    onFuseRatingChange: (Double) -> Unit,
    onLedColorChange: (LedColor) -> Unit,
    onMeterModeChange: (MultimeterMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("inspector_card"),
        shape = RoundedCornerShape(18.dp),
        color = SurfaceElevated.copy(alpha = 0.96f),
        tonalElevation = 10.dp,
        shadowElevation = 6.dp
    ) {
        Column(
            modifier = Modifier
                .border(1.dp, SurfaceBorder, RoundedCornerShape(18.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            // Header + Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${component.label} · ${component.type.displayName}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TelemetryBadge("V", ElectronicsFormat.formatVoltage(telemetry.voltageDrop), ElectricCyan)
                        TelemetryBadge("I", ElectronicsFormat.formatCurrent(telemetry.currentA), CopperAmber)
                        if (component.type != ComponentType.VOLTMETER && component.type != ComponentType.GROUND) {
                            TelemetryBadge("P", ElectronicsFormat.formatPower(telemetry.powerW), SafeGreen)
                        }
                    }
                }
                IconButton(onClick = onRotate, modifier = Modifier.testTag("inspector_rotate_button")) {
                    Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = stringResource(R.string.action_rotate))
                }
                IconButton(onClick = onDuplicate, modifier = Modifier.testTag("inspector_duplicate_button")) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = stringResource(R.string.action_duplicate))
                }
                IconButton(onClick = onDelete, modifier = Modifier.testTag("inspector_delete_button")) {
                    Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.action_delete), tint = DangerRed)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_close))
                }
            }

            // Warning or status banner when overloaded / blown
            if (telemetry.isShorted || telemetry.isOverloaded || telemetry.isBlown || component.blown) {
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(DangerRed.copy(alpha = 0.16f))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = DangerRed, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = telemetry.statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = DangerRed
                        )
                    }
                    if (component.blown || telemetry.isBlown) {
                        Button(
                            onClick = onReplaceBlown,
                            colors = ButtonDefaults.buttonColors(containerColor = CopperAmber),
                            modifier = Modifier.testTag("replace_blown_button")
                        ) {
                            Icon(Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.action_replace_fuse))
                        }
                    }
                }
            }

            // Instrument-specific real controls
            when (component.type) {
                ComponentType.BATTERY_9V, ComponentType.BATTERY_AA, ComponentType.POWER_SUPPLY -> {
                    val maxV = if (component.type == ComponentType.POWER_SUPPLY) 30f else 24f
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Voltage: ${String.format("%.1f V", component.voltage)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = CopperAmber
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Slider(
                            value = component.voltage.toFloat(),
                            onValueChange = { onVoltageChange((it * 2).roundToInt() / 2.0) },
                            valueRange = 0f..maxV,
                            colors = SliderDefaults.colors(thumbColor = CopperAmber, activeTrackColor = CopperAmber),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    PresetChipsRow(listOf(1.5, 3.0, 5.0, 9.0, 12.0, 24.0).filter { it <= maxV }, { "${it}V" }) {
                        onVoltageChange(it)
                    }
                }

                ComponentType.RESISTOR -> {
                    Spacer(modifier = Modifier.height(4.dp))
                    val logVal = log10(component.resistance.coerceIn(10.0, 100_000.0)).toFloat()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "R: ${ElectronicsFormat.formatResistance(component.resistance)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = ElectricCyan
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        // Live color code strip preview!
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            ElectronicsFormat.resistorColorBands(component.resistance).forEach { band ->
                                Box(
                                    modifier = Modifier
                                        .size(width = 8.dp, height = 16.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(band)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Slider(
                            value = logVal,
                            onValueChange = { onResistanceChange(10.0.pow(it.toDouble()).roundToInt().toDouble()) },
                            valueRange = 1f..5f,
                            colors = SliderDefaults.colors(thumbColor = ElectricCyan, activeTrackColor = ElectricCyan),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    PresetChipsRow(
                        listOf(47.0, 100.0, 220.0, 470.0, 1000.0, 4700.0, 10000.0),
                        { ElectronicsFormat.formatResistance(it) }
                    ) { onResistanceChange(it) }
                }

                ComponentType.POTENTIOMETER -> {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Wiper ${(component.potPosition * 100).toInt()}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = CopperAmber
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Slider(
                            value = component.potPosition,
                            onValueChange = onPotChange,
                            valueRange = 0.01f..0.99f,
                            colors = SliderDefaults.colors(thumbColor = CopperAmber, activeTrackColor = CopperAmber),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                ComponentType.SWITCH, ComponentType.PUSH_BUTTON -> {
                    Spacer(modifier = Modifier.height(6.dp))
                    Button(
                        onClick = onToggleSwitch,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (component.switchClosed) SafeGreen else CopperAmber
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("inspector_switch_toggle")
                    ) {
                        Icon(Icons.Filled.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (component.switchClosed) "Switch Closed (Tap to Open)" else "Switch Open (Tap to Close)")
                    }
                }

                ComponentType.FUSE -> {
                    Spacer(modifier = Modifier.height(4.dp))
                    PresetChipsRow(listOf(0.25, 0.5, 1.0, 2.0, 5.0), { "${it}A" }) { onFuseRatingChange(it) }
                }

                ComponentType.CAPACITOR -> {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Stored: ${ElectronicsFormat.formatVoltage(telemetry.capacitorVoltage)} · ${ElectronicsFormat.formatCapacitance(component.capacitanceUf)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricCyan
                    )
                    PresetChipsRow(listOf(100.0, 220.0, 470.0, 1000.0, 2200.0), { ElectronicsFormat.formatCapacitance(it) }) {
                        onCapacitanceChange(it)
                    }
                }

                ComponentType.LED -> {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Color:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LedColor.entries.forEach { lc ->
                            val selected = lc == component.ledColor
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable { onLedColorChange(lc) },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(Color(lc.colorHex))
                                        .border(if (selected) 3.dp else 1.dp, if (selected) Color.White else SurfaceBorder, CircleShape)
                                )
                            }
                        }
                    }
                }

                ComponentType.MULTIMETER -> {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MultimeterMode.entries.forEach { mode ->
                            FilterChip(
                                selected = component.meterMode == mode,
                                onClick = { onMeterModeChange(mode) },
                                label = { Text(mode.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CopperAmber.copy(alpha = 0.22f),
                                    selectedLabelColor = CopperAmber
                                ),
                                modifier = Modifier.testTag("dmm_mode_${mode.name.lowercase()}")
                            )
                        }
                    }
                }

                else -> {
                    if (telemetry.statusText.isNotEmpty() && !telemetry.isOverloaded && !telemetry.isBlown) {
                        Text(
                            text = telemetry.statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun WireInspectorCard(
    wire: WireConnection,
    currentA: Double,
    onColorChange: (WireColor) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("wire_inspector_card"),
        shape = RoundedCornerShape(16.dp),
        color = SurfaceElevated.copy(alpha = 0.96f),
        tonalElevation = 8.dp
    ) {
        Column(
            modifier = Modifier
                .border(1.dp, SurfaceBorder, RoundedCornerShape(16.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Jumper Wire (${wire.color.label})",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Current: ${ElectronicsFormat.formatCurrent(currentA)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = CopperAmber
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.testTag("delete_wire_button")) {
                    Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.action_delete), tint = DangerRed)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_close))
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                WireColor.entries.forEach { wc ->
                    val selected = wc == wire.color
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { onColorChange(wc) },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(if (selected) 26.dp else 20.dp)
                                .clip(CircleShape)
                                .background(wc.color)
                                .border(if (selected) 3.dp else 1.dp, if (selected) Color.White else SurfaceBorder, CircleShape)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryBadge(symbol: String, value: String, color: Color) {
    Text(
        text = "$symbol $value",
        style = MaterialTheme.typography.labelSmall,
        color = color
    )
}

@Composable
private fun <T> PresetChipsRow(
    values: List<T>,
    labelFor: (T) -> String,
    onSelect: (T) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        values.forEach { v ->
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = SurfaceBorder.copy(alpha = 0.55f),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onSelect(v) }
            ) {
                Text(
                    text = labelFor(v),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                )
            }
        }
    }
}
