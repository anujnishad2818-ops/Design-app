package com.example.ui.screens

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CircuitPreset
import com.example.data.CircuitTopic
import com.example.data.LabDifficulty
import com.example.model.CircuitBlueprint
import com.example.model.ComponentTelemetry
import com.example.model.FlowMode
import com.example.ui.canvas.drawInstrument
import com.example.ui.canvas.drawJumperWire
import com.example.ui.theme.BenchBackground
import com.example.ui.theme.CopperAmber
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.SafeGreen
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceContainerHigh
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import kotlin.math.min

@Composable
fun TopicsScreen(
    presets: List<CircuitPreset>,
    completedTopicIds: Set<String>,
    onStartDesign: (CircuitPreset) -> Unit,
    onOpenSolved: (CircuitPreset) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTopic by remember { mutableStateOf<CircuitTopic?>(null) }

    val filteredPresets = remember(presets, selectedTopic) {
        if (selectedTopic == null) presets else presets.filter { it.topic == selectedTopic }
    }

    val groupedPresets = remember(filteredPresets) {
        filteredPresets.groupBy { it.topic }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BenchBackground)
    ) {
        // Header bar matching precision dark workbench aesthetic
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = SurfaceDark.copy(alpha = 0.96f),
            tonalElevation = 4.dp
        ) {
            Column(modifier = Modifier.statusBarsPadding()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(ElectricCyan.copy(alpha = 0.16f))
                            .border(1.dp, ElectricCyan.copy(alpha = 0.5f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.School,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Topic-Wise Circuits",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Pick a topic to wire hands-on or explore solved examples",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = SafeGreen.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "${completedTopicIds.size}/${presets.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = SafeGreen,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }

                // Topic Filter Chips Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TopicFilterChip(
                        label = "All (${presets.size})",
                        selected = selectedTopic == null,
                        testTag = "topic_filter_all",
                        onClick = { selectedTopic = null }
                    )
                    CircuitTopic.entries.forEach { topic ->
                        val count = presets.count { it.topic == topic }
                        TopicFilterChip(
                            label = "${topic.shortTitle} ($count)",
                            selected = selectedTopic == topic,
                            testTag = "topic_filter_${topic.name.lowercase()}",
                            onClick = { selectedTopic = topic }
                        )
                    }
                }
                HorizontalDivider(color = SurfaceBorder.copy(alpha = 0.7f), thickness = 1.dp)
            }
        }

        // Grouped Topic-Wise Circuit Cards
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("topics_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            groupedPresets.forEach { (topic, topicCircuits) ->
                item(key = "header_${topic.name}") {
                    Column(modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.ElectricBolt,
                                contentDescription = null,
                                tint = CopperAmber,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = topic.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = CopperAmber
                            )
                        }
                        Text(
                            text = topic.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 24.dp, top = 2.dp)
                        )
                    }
                }

                items(topicCircuits, key = { it.id }) { preset ->
                    TopicCircuitCard(
                        preset = preset,
                        isCompleted = preset.id in completedTopicIds,
                        onStartDesign = { onStartDesign(preset) },
                        onOpenSolved = { onOpenSolved(preset) }
                    )
                }
            }
        }
    }
}

@Composable
private fun TopicFilterChip(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) CopperAmber.copy(alpha = 0.2f) else SurfaceElevated,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(
                width = 1.dp,
                color = if (selected) CopperAmber else SurfaceBorder,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 14.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) CopperAmber else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun TopicCircuitCard(
    preset: CircuitPreset,
    isCompleted: Boolean,
    onStartDesign: () -> Unit,
    onOpenSolved: () -> Unit
) {
    val diffColor = when (preset.difficulty) {
        LabDifficulty.BEGINNER -> SafeGreen
        LabDifficulty.INTERMEDIATE -> CopperAmber
        LabDifficulty.ADVANCED -> ElectricCyan
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SurfaceElevated,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = if (isCompleted) SafeGreen.copy(alpha = 0.6f) else SurfaceBorder,
                shape = RoundedCornerShape(18.dp)
            )
            .testTag("topic_card_${preset.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                // Live miniature blueprint preview
                Box(
                    modifier = Modifier
                        .size(width = 96.dp, height = 74.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(BenchBackground)
                        .border(1.dp, SurfaceBorder, RoundedCornerShape(12.dp))
                ) {
                    BlueprintMiniPreview(blueprint = preset.blueprint)
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = preset.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (isCompleted) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Completed",
                                tint = SafeGreen,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = preset.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = diffColor.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = preset.difficulty.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = diffColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = SurfaceContainerHigh
                        ) {
                            Text(
                                text = preset.formula,
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricCyan,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Goal: ${preset.designGoal}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onStartDesign,
                    colors = ButtonDefaults.buttonColors(containerColor = CopperAmber),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("design_it_${preset.id}")
                ) {
                    Icon(Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Design It")
                }

                OutlinedButton(
                    onClick = onOpenSolved,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("view_solved_${preset.id}")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("View Solved", color = ElectricCyan)
                }
            }
        }
    }
}

@Composable
private fun BlueprintMiniPreview(blueprint: CircuitBlueprint) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val comps = blueprint.components
        if (comps.isEmpty()) return@Canvas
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
