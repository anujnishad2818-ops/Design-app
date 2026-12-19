package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.chip.ChipCategory
import com.example.chip.ChipNode
import com.example.chip.ChipNodeType
import com.example.chip.ChipPinRef
import com.example.chip.ChipPreset
import com.example.chip.ChipSimulationState
import com.example.chip.ChipToolMode
import com.example.chip.ChipViewModel
import com.example.chip.TruthTable
import com.example.chip.distanceTo
import com.example.chip.distanceToChipTrace
import com.example.chip.drawChipNode
import com.example.chip.drawChipTrace
import com.example.ui.theme.BrassGold
import com.example.ui.theme.CopperAmber
import com.example.ui.theme.DangerRed
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.SafeGreen
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceContainerHigh
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min

private val SiliconBg = Color(0xFF090F17)
private val SiliconGrid = Color(0xFF132234)
private val SiliconGridMajor = Color(0xFF1C324B)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChipLabScreen(
    chipViewModel: ChipViewModel = viewModel(),
    modifier: Modifier = Modifier
) {
    val state by chipViewModel.uiState.collectAsStateWithLifecycle()

    var showPresets by remember { mutableStateOf(false) }
    var showTruthTable by remember { mutableStateOf(false) }
    var drawerExpanded by remember { mutableStateOf(true) }
    var activeCategory by remember { mutableStateOf(ChipCategory.GATES) }
    var viewportCenterX by remember { mutableFloatStateOf(300f) }
    var viewportCenterY by remember { mutableFloatStateOf(300f) }

    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var pendingPinStart by remember { mutableStateOf<ChipPinRef?>(null) }
    var pendingPointerWorld by remember { mutableStateOf<Offset?>(null) }
    var hoveredPin by remember { mutableStateOf<ChipPinRef?>(null) }

    val latestState by rememberUpdatedState(state)
    val latestPan by rememberUpdatedState(panOffset)
    val latestZoom by rememberUpdatedState(zoom)

    // Auto-fit chip layout cleanly when a preset loads or Fit button tapped
    LaunchedEffect(state.fitToken, canvasSize) {
        if (canvasSize.width <= 0 || canvasSize.height <= 0) return@LaunchedEffect
        val nodes = state.nodes
        if (nodes.isEmpty()) {
            zoom = 1f
            panOffset = Offset(canvasSize.width / 2f - 300f, canvasSize.height / 2f - 300f)
            viewportCenterX = 300f
            viewportCenterY = 300f
            return@LaunchedEffect
        }
        val minX = nodes.minOf { it.x - it.type.halfWidth - 24f }
        val maxX = nodes.maxOf { it.x + it.type.halfWidth + 24f }
        val minY = nodes.minOf { it.y - it.type.halfHeight - 24f }
        val maxY = nodes.maxOf { it.y + it.type.halfHeight + 36f }
        val bw = (maxX - minX).coerceAtLeast(180f)
        val bh = (maxY - minY).coerceAtLeast(180f)
        val fitZ = min((canvasSize.width * 0.9f) / bw, (canvasSize.height * 0.8f) / bh).coerceIn(0.45f, 1.45f)
        val cx = (minX + maxX) / 2f
        val cy = (minY + maxY) / 2f
        zoom = fitZ
        panOffset = Offset(canvasSize.width / 2f - cx * fitZ, canvasSize.height / 2f - cy * fitZ)
        viewportCenterX = cx
        viewportCenterY = cy
    }

    fun screenToWorld(s: Offset) = Offset((s.x - latestPan.x) / latestZoom, (s.y - latestPan.y) / latestZoom)

    fun findPinAt(world: Offset, radius: Float = 28f): ChipPinRef? {
        var best: ChipPinRef? = null
        var bestD = radius
        for (n in latestState.nodes.asReversed()) {
            for (p in n.type.pins) {
                val d = p.distanceTo(world.x, world.y, n)
                if (d <= bestD) {
                    bestD = d
                    best = ChipPinRef(n.id, p.id)
                }
            }
        }
        return best
    }

    fun findNodeAt(world: Offset): ChipNode? {
        return latestState.nodes.asReversed().firstOrNull { n ->
            abs(world.x - n.x) <= n.type.halfWidth + 8f && abs(world.y - n.y) <= n.type.halfHeight + 10f
        }
    }

    fun findTraceAt(world: Offset): String? {
        val byId = latestState.nodes.associateBy { it.id }
        var bestId: String? = null
        var bestD = 20f / latestZoom.coerceAtLeast(0.5f)
        for (w in latestState.wires) {
            val f = byId[w.fromNodeId] ?: continue
            val t = byId[w.toNodeId] ?: continue
            val p1 = f.getPinWorldPos(w.fromPinId)
            val p2 = t.getPinWorldPos(w.toPinId)
            val d = distanceToChipTrace(world, Offset(p1.first, p1.second), Offset(p2.first, p2.second))
            if (d < bestD) {
                bestD = d
                bestId = w.id
            }
        }
        return bestId
    }

    val selectedNode = remember(state.selectedNodeId, state.nodes) {
        state.nodes.find { it.id == state.selectedNodeId }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Top Toolbar
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = SurfaceDark.copy(alpha = 0.96f),
            tonalElevation = 4.dp
        ) {
            Column(modifier = Modifier.statusBarsPadding()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .padding(start = 6.dp)
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(BrassGold.copy(alpha = 0.16f))
                            .border(1.dp, BrassGold.copy(alpha = 0.6f), RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Memory, contentDescription = null, tint = BrassGold, modifier = Modifier.size(20.dp))
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Chip Lab",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = state.chipName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = chipViewModel::toggleRunning) {
                        Icon(
                            imageVector = if (state.isRunning) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (state.isRunning) "Pause clock" else "Run clock",
                            tint = if (state.isRunning) SafeGreen else CopperAmber
                        )
                    }
                    IconButton(onClick = { showTruthTable = true }, modifier = Modifier.testTag("chip_truth_table_btn")) {
                        Icon(Icons.Filled.TableChart, contentDescription = "Truth table", tint = ElectricCyan)
                    }
                    IconButton(onClick = chipViewModel::undo, enabled = state.canUndo) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo")
                    }
                    IconButton(onClick = { showPresets = true }, modifier = Modifier.testTag("chip_presets_btn")) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = "Chip templates", tint = BrassGold)
                    }
                }
                HorizontalDivider(color = SurfaceBorder.copy(alpha = 0.7f))
            }
        }

        // Silicon Die Interactive Canvas
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(SiliconBg)
                .onSizeChanged { canvasSize = it }
                .testTag("chip_canvas")
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startWorld = screenToWorld(down.position)
                        val hitPin = findPinAt(startWorld, if (latestState.toolMode == ChipToolMode.TRACE) 34f else 24f)
                        val hitNode = if (hitPin == null) findNodeAt(startWorld) else null
                        val hitWireId = if (hitPin == null && hitNode == null) findTraceAt(startWorld) else null

                        var draggingNode = false
                        var dragOffset = Offset.Zero
                        var drawingTrace = false
                        var moved = 0f

                        if (hitPin != null) {
                            drawingTrace = true
                            pendingPinStart = hitPin
                            pendingPointerWorld = startWorld
                            hoveredPin = hitPin
                            down.consume()
                        } else if (hitNode != null && latestState.toolMode == ChipToolMode.MOVE) {
                            dragOffset = Offset(hitNode.x - startWorld.x, hitNode.y - startWorld.y)
                            chipViewModel.selectNode(hitNode.id)
                            down.consume()
                        }

                        while (true) {
                            val ev = awaitPointerEvent()
                            val pressed = ev.changes.filter { it.pressed }
                            if (pressed.isEmpty()) break

                            if (pressed.size >= 2) {
                                drawingTrace = false
                                pendingPinStart = null
                                pendingPointerWorld = null
                                hoveredPin = null
                                val zChange = ev.calculateZoom()
                                val pChange = ev.calculatePan()
                                val centroid = pressed.fold(Offset.Zero) { a, c -> a + c.position } / pressed.size.toFloat()
                                val oldZ = zoom
                                val newZ = (oldZ * zChange).coerceIn(0.42f, 2.5f)
                                val wAt = (centroid - panOffset) / oldZ
                                zoom = newZ
                                panOffset = centroid - wAt * newZ + pChange
                                if (canvasSize.width > 0) {
                                    val c = screenToWorld(Offset(canvasSize.width / 2f, canvasSize.height / 2f))
                                    viewportCenterX = c.x
                                    viewportCenterY = c.y
                                }
                                ev.changes.forEach { it.consume() }
                                continue
                            }

                            val ch = pressed.first()
                            val d = ch.position - ch.previousPosition
                            moved += hypot(d.x, d.y)

                            if (drawingTrace) {
                                val wp = screenToWorld(ch.position)
                                pendingPointerWorld = wp
                                hoveredPin = findPinAt(wp, 36f)
                                ch.consume()
                            } else if (hitNode != null && latestState.toolMode == ChipToolMode.MOVE) {
                                if (!draggingNode && moved > 8f) {
                                    draggingNode = true
                                    chipViewModel.beginDragNode(hitNode.id)
                                }
                                if (draggingNode) {
                                    val wp = screenToWorld(ch.position)
                                    chipViewModel.moveNodeTo(hitNode.id, wp.x + dragOffset.x, wp.y + dragOffset.y)
                                }
                                ch.consume()
                            } else if (ch.positionChanged()) {
                                panOffset += d
                                if (canvasSize.width > 0) {
                                    val c = screenToWorld(Offset(canvasSize.width / 2f, canvasSize.height / 2f))
                                    viewportCenterX = c.x
                                    viewportCenterY = c.y
                                }
                                ch.consume()
                            }
                        }

                        if (drawingTrace) {
                            val st = pendingPinStart
                            val en = hoveredPin
                            if (st != null && en != null && st != en) {
                                chipViewModel.addTrace(st.nodeId, st.pinId, en.nodeId, en.pinId)
                            }
                            pendingPinStart = null
                            pendingPointerWorld = null
                            hoveredPin = null
                        } else if (moved < 12f) {
                            when {
                                hitNode != null -> {
                                    chipViewModel.selectNode(hitNode.id)
                                    if (hitNode.type == ChipNodeType.INPUT_PIN) {
                                        chipViewModel.toggleInputNode(hitNode.id)
                                    }
                                }
                                hitWireId != null -> chipViewModel.selectWire(hitWireId)
                                else -> chipViewModel.selectNode(null)
                            }
                        }
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val minor = 20f * zoom
                val major = 100f * zoom
                if (minor >= 8f) {
                    var gx = ((panOffset.x % minor) + minor) % minor
                    while (gx < size.width) {
                        drawLine(SiliconGrid, Offset(gx, 0f), Offset(gx, size.height), 1f)
                        gx += minor
                    }
                    var gy = ((panOffset.y % minor) + minor) % minor
                    while (gy < size.height) {
                        drawLine(SiliconGrid, Offset(0f, gy), Offset(size.width, gy), 1f)
                        gy += minor
                    }
                }
                if (major >= 24f) {
                    var gx = ((panOffset.x % major) + major) % major
                    while (gx < size.width) {
                        drawLine(SiliconGridMajor, Offset(gx, 0f), Offset(gx, size.height), 1.4f)
                        gx += major
                    }
                    var gy = ((panOffset.y % major) + major) % major
                    while (gy < size.height) {
                        drawLine(SiliconGridMajor, Offset(0f, gy), Offset(size.width, gy), 1.4f)
                        gy += major
                    }
                }

                withTransform({
                    translate(left = panOffset.x, top = panOffset.y)
                    scale(scaleX = zoom, scaleY = zoom, pivot = Offset.Zero)
                }) {
                    val byId = state.nodes.associateBy { it.id }

                    // Draw silicon metal signal traces underneath gates
                    state.wires.forEach { w ->
                        val f = byId[w.fromNodeId] ?: return@forEach
                        val t = byId[w.toNodeId] ?: return@forEach
                        val p1 = f.getPinWorldPos(w.fromPinId)
                        val p2 = t.getPinWorldPos(w.toPinId)
                        drawChipTrace(
                            start = Offset(p1.first, p1.second),
                            end = Offset(p2.first, p2.second),
                            isHigh = state.simulation.wireValues[w.id] == true,
                            isSelected = w.id == state.selectedWireId
                        )
                    }

                    // Active trace preview
                    val pStart = pendingPinStart
                    val ptr = pendingPointerWorld
                    if (pStart != null && ptr != null) {
                        val sNode = byId[pStart.nodeId]
                        if (sNode != null) {
                            val sp = sNode.getPinWorldPos(pStart.pinId)
                            val ep = hoveredPin?.let { ref ->
                                byId[ref.nodeId]?.getPinWorldPos(ref.pinId)?.let { Offset(it.first, it.second) }
                            } ?: ptr
                            drawChipTrace(Offset(sp.first, sp.second), ep, isHigh = false, isSelected = false, isPreview = true)
                        }
                    }

                    // Draw logic gates, I/O pads, 7-seg displays, and DIP IC chips
                    state.nodes.forEach { node ->
                        drawChipNode(
                            node = node,
                            sim = state.simulation,
                            isSelected = node.id == state.selectedNodeId,
                            hoveredPin = hoveredPin,
                            isTraceMode = state.toolMode == ChipToolMode.TRACE || pendingPinStart != null
                        )
                    }
                }
            }

            // Floating Fit + Clear buttons
            Column(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SmallFloatingActionButton(
                    onClick = chipViewModel::requestFitView,
                    containerColor = SurfaceElevated.copy(alpha = 0.92f),
                    contentColor = BrassGold,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Filled.CenterFocusStrong, contentDescription = "Fit chip view")
                }
                SmallFloatingActionButton(
                    onClick = chipViewModel::clearChip,
                    containerColor = SurfaceElevated.copy(alpha = 0.92f),
                    contentColor = DangerRed,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear die")
                }
            }

            // Selected Gate / Trace quick bar
            androidx.compose.animation.AnimatedVisibility(
                visible = selectedNode != null || state.selectedWireId != null,
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SurfaceElevated.copy(alpha = 0.96f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .border(1.dp, SurfaceBorder, RoundedCornerShape(16.dp))
                ) {
                    if (selectedNode != null) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${selectedNode.label} · ${selectedNode.type.displayName}", style = MaterialTheme.typography.titleSmall)
                                if (selectedNode.type == ChipNodeType.CLOCK) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf(0.5f, 1.0f, 2.0f).forEach { hz ->
                                            FilterChip(
                                                selected = selectedNode.clockHz == hz,
                                                onClick = { chipViewModel.setClockSpeed(selectedNode.id, hz) },
                                                label = { Text("${hz}Hz") },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = CopperAmber.copy(alpha = 0.22f),
                                                    selectedLabelColor = CopperAmber
                                                )
                                            )
                                        }
                                    }
                                } else {
                                    val hint = if (selectedNode.type == ChipNodeType.INPUT_PIN) "Tap pad to toggle 0/1" else "Drag pin to route trace"
                                    Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            if (selectedNode.type == ChipNodeType.INPUT_PIN) {
                                Button(
                                    onClick = { chipViewModel.toggleInputNode(selectedNode.id) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (selectedNode.inputValue) SafeGreen else SurfaceContainerHigh
                                    )
                                ) {
                                    Text(if (selectedNode.inputValue) "1" else "0")
                                }
                            }
                            IconButton(onClick = chipViewModel::duplicateSelectedNode) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = "Duplicate")
                            }
                            IconButton(onClick = chipViewModel::deleteSelection) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = DangerRed)
                            }
                            IconButton(onClick = { chipViewModel.selectNode(null) }) {
                                Icon(Icons.Filled.Close, contentDescription = "Close")
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val wireHigh = state.simulation.wireValues[state.selectedWireId] == true
                            Text(
                                text = "Signal Trace · Logic ${if (wireHigh) "HIGH (1)" else "LOW (0)"}",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (wireHigh) SafeGreen else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = chipViewModel::deleteSelection) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete trace", tint = DangerRed)
                            }
                            IconButton(onClick = { chipViewModel.selectWire(null) }) {
                                Icon(Icons.Filled.Close, contentDescription = "Close")
                            }
                        }
                    }
                }
            }
        }

        // Bottom Chip Gate & IC Palette Drawer
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = SurfaceDark.copy(alpha = 0.96f),
            tonalElevation = 8.dp
        ) {
            Column {
                HorizontalDivider(color = SurfaceBorder)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ChipModeChip("Move", Icons.Filled.PanTool, state.toolMode == ChipToolMode.MOVE, ElectricCyan) {
                        chipViewModel.setToolMode(ChipToolMode.MOVE)
                    }
                    ChipModeChip("Trace", Icons.Filled.Cable, state.toolMode == ChipToolMode.TRACE, SafeGreen) {
                        chipViewModel.setToolMode(ChipToolMode.TRACE)
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    IconButton(onClick = { drawerExpanded = !drawerExpanded }) {
                        Icon(
                            imageVector = if (drawerExpanded) Icons.Filled.KeyboardArrowDown else Icons.Filled.KeyboardArrowUp,
                            contentDescription = "Toggle chip palette"
                        )
                    }
                }
                AnimatedVisibility(visible = drawerExpanded) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ChipCategory.entries.forEach { cat ->
                                val sel = cat == activeCategory
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (sel) BrassGold.copy(alpha = 0.18f) else Color.Transparent,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { activeCategory = cat }
                                ) {
                                    Text(
                                        text = cat.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (sel) BrassGold else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }
                        LazyRow(
                            modifier = Modifier.padding(bottom = 8.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(ChipNodeType.entries.filter { it.category == activeCategory }, key = { it.name }) { type ->
                                ChipPaletteCard(type) {
                                    val idx = state.nodes.size % 5
                                    chipViewModel.addNode(type, viewportCenterX + (idx - 2) * 24f, viewportCenterY + (idx - 2) * 24f)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPresets) {
        ModalBottomSheet(
            onDismissRequest = { showPresets = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = SurfaceDark
        ) {
            Text(
                text = "Chip Designs Library",
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(400.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(chipViewModel.presets, key = { it.id }) { preset ->
                    ChipPresetCard(preset) {
                        chipViewModel.loadPreset(preset)
                        showPresets = false
                    }
                }
            }
        }
    }

    if (showTruthTable) {
        val table = remember(state.nodes, state.wires) { chipViewModel.buildTruthTable() }
        TruthTableSheet(table = table, onDismiss = { showTruthTable = false })
    }
}

@Composable
private fun ChipModeChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) accent.copy(alpha = 0.18f) else SurfaceElevated,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(1.2.dp, if (selected) accent else SurfaceBorder, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = label, tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = if (selected) accent else MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun ChipPaletteCard(type: ChipNodeType, onClick: () -> Unit) {
    val previewNode = remember(type) { ChipNode("pv_${type.name}", type, "", 0f, 0f) }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = SurfaceContainerHigh,
        modifier = Modifier
            .width(86.dp)
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, SurfaceBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("add_chip_${type.name.lowercase()}")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(width = 74.dp, height = 44.dp)) {
                    val maxDim = maxOf(type.halfWidth * 2f, type.halfHeight * 2f).coerceAtLeast(48f)
                    val s = minOf(size.width / (maxDim * 1.15f), size.height / (maxDim * 1.1f)).coerceAtMost(0.68f)
                    withTransform({
                        translate(left = size.width / 2f, top = size.height / 2f)
                        scale(scaleX = s, scaleY = s, pivot = Offset.Zero)
                    }) {
                        drawChipNode(previewNode, ChipSimulationState(), false, null, false)
                    }
                }
                Icon(Icons.Filled.Add, contentDescription = null, tint = BrassGold.copy(alpha = 0.7f), modifier = Modifier.align(Alignment.TopEnd).size(14.dp))
            }
            Text(type.shortName, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun ChipPresetCard(preset: ChipPreset, onClick: () -> Unit) {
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
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(BrassGold.copy(alpha = 0.14f))
                    .border(1.dp, BrassGold.copy(alpha = 0.5f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Memory, contentDescription = null, tint = BrassGold)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(preset.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Surface(shape = RoundedCornerShape(6.dp), color = ElectricCyan.copy(alpha = 0.15f)) {
                        Text(preset.badge, style = MaterialTheme.typography.labelSmall, color = ElectricCyan, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(preset.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TruthTableSheet(table: TruthTable, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SurfaceDark
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Text("Live Truth Table", style = MaterialTheme.typography.headlineSmall)
            Spacer(modifier = Modifier.height(4.dp))
            if (table.rows.isEmpty()) {
                Text(
                    "Add at least one Logic Input and one Output LED to generate a live truth table.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 32.dp)
                )
            } else {
                Text(
                    "Highlighted row shows your chip's current input state (up to 4 inputs).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                // Header row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(SurfaceContainerHigh)
                        .padding(vertical = 8.dp, horizontal = 6.dp)
                ) {
                    table.inputLabels.forEach {
                        Text(it, style = MaterialTheme.typography.labelSmall, color = ElectricCyan, textAlign = TextAlign.Center, modifier = Modifier.weight(1f), maxLines = 1)
                    }
                    table.outputLabels.forEach {
                        Text(it, style = MaterialTheme.typography.labelSmall, color = SafeGreen, textAlign = TextAlign.Center, modifier = Modifier.weight(1f), maxLines = 1)
                    }
                }
                LazyColumn(modifier = Modifier.height(280.dp)) {
                    items(table.rows) { row ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (row.isCurrent) SafeGreen.copy(alpha = 0.16f) else Color.Transparent)
                                .padding(vertical = 7.dp, horizontal = 6.dp)
                        ) {
                            row.inputs.forEach { b ->
                                Text(
                                    if (b) "1" else "0",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (b) FontWeight.Bold else FontWeight.Normal,
                                    color = if (b) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            row.outputs.forEach { b ->
                                Text(
                                    if (b) "1" else "0",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (b) FontWeight.Bold else FontWeight.Normal,
                                    color = if (b) SafeGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        HorizontalDivider(color = SurfaceBorder.copy(alpha = 0.35f))
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
