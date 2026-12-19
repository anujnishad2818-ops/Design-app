package com.example.ui.canvas

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import com.example.model.CircuitComponent
import com.example.model.ComponentTelemetry
import com.example.model.ComponentType
import com.example.model.TerminalRef
import com.example.model.ToolMode
import com.example.ui.theme.BenchBackground
import com.example.ui.theme.BenchDot
import com.example.ui.theme.BenchGridMajor
import com.example.ui.theme.BenchGridMinor
import com.example.ui.theme.SchematicBackground
import com.example.ui.theme.SchematicGridMajor
import com.example.ui.theme.SchematicGridMinor
import com.example.viewmodel.WorkbenchUiState
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min

@Composable
fun WorkbenchCanvas(
    state: WorkbenchUiState,
    onSelectComponent: (String?) -> Unit,
    onSelectWire: (String?) -> Unit,
    onBeginDragComponent: (String) -> Unit,
    onMoveComponent: (String, Float, Float) -> Unit,
    onAddWire: (String, String, String, String) -> Unit,
    onToggleSwitch: (String) -> Unit,
    onViewportCenterChanged: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var zoom by remember { mutableFloatStateOf(1f) }

    // Wire creation drag state
    var pendingWireStart by remember { mutableStateOf<TerminalRef?>(null) }
    var pendingWirePointerWorld by remember { mutableStateOf<Offset?>(null) }
    var hoveredTerminal by remember { mutableStateOf<TerminalRef?>(null) }

    // Continuous smooth animation clock for electron flow, motor blades, and buzzer rings
    var flowPhase by remember { mutableFloatStateOf(0f) }
    var buzzerPulse by remember { mutableFloatStateOf(0f) }
    val motorAngles = remember { mutableStateMapOf<String, Float>() }

    val latestState by rememberUpdatedState(state)
    val latestPan by rememberUpdatedState(panOffset)
    val latestZoom by rememberUpdatedState(zoom)

    LaunchedEffect(state.isRunning) {
        var prevNs = 0L
        while (true) {
            withFrameNanos { ns ->
                if (prevNs != 0L && latestState.isRunning) {
                    val dt = ((ns - prevNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    flowPhase = (flowPhase + dt * 0.55f) % 100f
                    buzzerPulse = (buzzerPulse + dt * 1.6f) % 1f
                    latestState.components.forEach { c ->
                        if (c.type == ComponentType.DC_MOTOR) {
                            val speed = latestState.simulation.componentTelemetry[c.id]?.motorSpeed ?: 0f
                            val prevAngle = motorAngles[c.id] ?: 0f
                            motorAngles[c.id] = (prevAngle + speed * dt * 420f) % 360f
                        }
                    }
                }
                prevNs = ns
            }
        }
    }

    // Fit circuit neatly into viewport when requested or preset loads
    LaunchedEffect(state.fitViewRequestToken, canvasSize) {
        if (canvasSize.width <= 0 || canvasSize.height <= 0) return@LaunchedEffect
        val comps = state.components
        if (comps.isEmpty()) {
            zoom = 1f
            panOffset = Offset(canvasSize.width / 2f - 360f, canvasSize.height / 2f - 400f)
            onViewportCenterChanged(360f, 400f)
            return@LaunchedEffect
        }
        var minX = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        comps.forEach { c ->
            val hw = if (c.rotationDeg % 180 == 0) c.type.halfWidth else c.type.halfHeight
            val hh = if (c.rotationDeg % 180 == 0) c.type.halfHeight else c.type.halfWidth
            minX = minOf(minX, c.x - hw - 28f)
            maxX = maxOf(maxX, c.x + hw + 28f)
            minY = minOf(minY, c.y - hh - 32f)
            maxY = maxOf(maxY, c.y + hh + 42f)
        }
        val bw = (maxX - minX).coerceAtLeast(200f)
        val bh = (maxY - minY).coerceAtLeast(200f)
        val fitZoom = min(
            (canvasSize.width * 0.90f) / bw,
            (canvasSize.height * 0.78f) / bh
        ).coerceIn(0.45f, 1.45f)
        val cx = (minX + maxX) / 2f
        val cy = (minY + maxY) / 2f
        zoom = fitZoom
        panOffset = Offset(
            x = canvasSize.width / 2f - cx * fitZoom,
            y = canvasSize.height / 2f - cy * fitZoom
        )
        onViewportCenterChanged(cx, cy)
    }

    fun screenToWorld(screen: Offset): Offset {
        return Offset(
            x = (screen.x - latestPan.x) / latestZoom,
            y = (screen.y - latestPan.y) / latestZoom
        )
    }

    fun findTerminalAt(world: Offset, hitRadius: Float = 30f): TerminalRef? {
        var best: TerminalRef? = null
        var bestDist = hitRadius
        for (comp in latestState.components.asReversed()) {
            val compMaxHit = if (comp.type == ComponentType.BREADBOARD) minOf(hitRadius, 17f) else hitRadius
            for (t in comp.type.terminalDefs) {
                val (tx, ty) = comp.getTerminalWorldPos(t.id)
                val d = hypot(world.x - tx, world.y - ty)
                if (d <= compMaxHit && d <= bestDist) {
                    bestDist = d
                    best = TerminalRef(comp.id, t.id)
                }
            }
        }
        return best
    }

    fun findComponentAt(world: Offset): CircuitComponent? {
        for (comp in latestState.components.asReversed()) {
            val hw = if (comp.rotationDeg % 180 == 0) comp.type.halfWidth else comp.type.halfHeight
            val hh = if (comp.rotationDeg % 180 == 0) comp.type.halfHeight else comp.type.halfWidth
            if (abs(world.x - comp.x) <= hw + 10f && abs(world.y - comp.y) <= hh + 14f) {
                return comp
            }
        }
        return null
    }

    fun findWireAt(world: Offset): String? {
        val compsById = latestState.components.associateBy { it.id }
        var bestId: String? = null
        var bestDist = 22f / latestZoom.coerceAtLeast(0.5f)
        for (w in latestState.wires) {
            val from = compsById[w.fromComponentId] ?: continue
            val to = compsById[w.toComponentId] ?: continue
            val (sx, sy) = from.getTerminalWorldPos(w.fromTerminalId)
            val (ex, ey) = to.getTerminalWorldPos(w.toTerminalId)
            val d = distanceToWire(world, Offset(sx, sy), Offset(ex, ey), latestState.schematicMode)
            if (d < bestDist) {
                bestDist = d
                bestId = w.id
            }
        }
        return bestId
    }

    val bgColor = if (state.schematicMode) SchematicBackground else BenchBackground

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
            .onSizeChanged { canvasSize = it }
            .testTag("workbench_canvas")
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val startWorld = screenToWorld(down.position)
                    val hitTerm = findTerminalAt(
                        startWorld,
                        hitRadius = if (latestState.toolMode == ToolMode.WIRE) 38f else 28f
                    )
                    val hitComp = if (hitTerm == null) findComponentAt(startWorld) else null
                    val hitWireId = if (hitTerm == null && hitComp == null) findWireAt(startWorld) else null

                    var isDraggingComp = false
                    var dragCompOffset = Offset.Zero
                    var isDrawingWire = false
                    var movedTotal = 0f

                    if (hitTerm != null) {
                        isDrawingWire = true
                        pendingWireStart = hitTerm
                        pendingWirePointerWorld = startWorld
                        hoveredTerminal = hitTerm
                        down.consume()
                    } else if (hitComp != null && latestState.toolMode == ToolMode.MOVE) {
                        dragCompOffset = Offset(hitComp.x - startWorld.x, hitComp.y - startWorld.y)
                        onSelectComponent(hitComp.id)
                        down.consume()
                    }

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break

                        if (pressed.size >= 2) {
                            // Two-finger pinch zoom + pan anywhere
                            isDrawingWire = false
                            pendingWireStart = null
                            pendingWirePointerWorld = null
                            hoveredTerminal = null
                            val zChange = event.calculateZoom()
                            val pChange = event.calculatePan()
                            val centroid = pressed.fold(Offset.Zero) { acc, c -> acc + c.position } / pressed.size.toFloat()
                            val oldZoom = zoom
                            val newZoom = (oldZoom * zChange).coerceIn(0.42f, 2.5f)
                            val worldAtCentroid = (centroid - panOffset) / oldZoom
                            zoom = newZoom
                            panOffset = centroid - worldAtCentroid * newZoom + pChange
                            if (canvasSize.width > 0) {
                                val center = screenToWorld(Offset(canvasSize.width / 2f, canvasSize.height / 2f))
                                onViewportCenterChanged(center.x, center.y)
                            }
                            event.changes.forEach { it.consume() }
                            continue
                        }

                        val change = pressed.first()
                        val delta = change.position - change.previousPosition
                        movedTotal += hypot(delta.x, delta.y)

                        if (isDrawingWire) {
                            val wPos = screenToWorld(change.position)
                            pendingWirePointerWorld = wPos
                            hoveredTerminal = findTerminalAt(wPos, hitRadius = 40f)
                            change.consume()
                        } else if (hitComp != null && latestState.toolMode == ToolMode.MOVE) {
                            if (!isDraggingComp && movedTotal > 8f) {
                                isDraggingComp = true
                                onBeginDragComponent(hitComp.id)
                            }
                            if (isDraggingComp) {
                                val wPos = screenToWorld(change.position)
                                onMoveComponent(hitComp.id, wPos.x + dragCompOffset.x, wPos.y + dragCompOffset.y)
                            }
                            change.consume()
                        } else if (change.positionChanged()) {
                            // Pan canvas
                            panOffset += delta
                            if (canvasSize.width > 0) {
                                val center = screenToWorld(Offset(canvasSize.width / 2f, canvasSize.height / 2f))
                                onViewportCenterChanged(center.x, center.y)
                            }
                            change.consume()
                        }
                    }

                    // Pointer released
                    if (isDrawingWire) {
                        val start = pendingWireStart
                        val end = hoveredTerminal
                        if (start != null && end != null && start != end) {
                            onAddWire(start.componentId, start.terminalId, end.componentId, end.terminalId)
                        }
                        pendingWireStart = null
                        pendingWirePointerWorld = null
                        hoveredTerminal = null
                    } else if (movedTotal < 12f) {
                        when {
                            hitComp != null -> {
                                onSelectComponent(hitComp.id)
                                if (hitComp.type == ComponentType.SWITCH || hitComp.type == ComponentType.PUSH_BUTTON) {
                                    onToggleSwitch(hitComp.id)
                                }
                            }
                            hitWireId != null -> onSelectWire(hitWireId)
                            else -> onSelectComponent(null)
                        }
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Subtle precision ESD mat or blueprint grid
            val minorStep = 24f * zoom
            val majorStep = 96f * zoom
            val minorColor = if (state.schematicMode) SchematicGridMinor else BenchGridMinor
            val majorColor = if (state.schematicMode) SchematicGridMajor else BenchGridMajor

            if (minorStep >= 10f) {
                var gx = ((panOffset.x % minorStep) + minorStep) % minorStep
                while (gx < size.width) {
                    drawLine(minorColor, Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 1f)
                    gx += minorStep
                }
                var gy = ((panOffset.y % minorStep) + minorStep) % minorStep
                while (gy < size.height) {
                    drawLine(minorColor, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f)
                    gy += minorStep
                }
            }
            if (majorStep >= 24f) {
                var gx = ((panOffset.x % majorStep) + majorStep) % majorStep
                while (gx < size.width) {
                    drawLine(majorColor, Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 1.4f)
                    gx += majorStep
                }
                var gy = ((panOffset.y % majorStep) + majorStep) % majorStep
                while (gy < size.height) {
                    drawLine(majorColor, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1.4f)
                    gy += majorStep
                }
                // ESD bench crosshair dots at major intersections
                if (!state.schematicMode) {
                    var dx = ((panOffset.x % majorStep) + majorStep) % majorStep
                    while (dx < size.width) {
                        var dy = ((panOffset.y % majorStep) + majorStep) % majorStep
                        while (dy < size.height) {
                            drawCircle(BenchDot, 2f, Offset(dx, dy))
                            dy += majorStep
                        }
                        dx += majorStep
                    }
                }
            }

            withTransform({
                translate(left = panOffset.x, top = panOffset.y)
                scale(scaleX = zoom, scaleY = zoom, pivot = Offset.Zero)
            }) {
                val compsById = state.components.associateBy { it.id }

                // Draw breadboards first so components & wires sit naturally on top of them
                val orderedComponents = state.components.sortedBy { if (it.type == ComponentType.BREADBOARD) 0 else 1 }
                orderedComponents.forEach { comp ->
                    val telemetry = state.simulation.componentTelemetry[comp.id] ?: ComponentTelemetry()
                    drawInstrument(
                        component = comp,
                        telemetry = telemetry,
                        isSelected = comp.id == state.selectedComponentId,
                        hoveredTerminal = hoveredTerminal,
                        isWireMode = state.toolMode == ToolMode.WIRE || pendingWireStart != null,
                        schematicMode = state.schematicMode,
                        motorAngleDeg = motorAngles[comp.id] ?: 0f,
                        buzzerPulse = buzzerPulse
                    )
                }

                // Draw realistic insulated jumper wires with live animated current markers
                state.wires.forEach { wire ->
                    val from = compsById[wire.fromComponentId] ?: return@forEach
                    val to = compsById[wire.toComponentId] ?: return@forEach
                    val (sx, sy) = from.getTerminalWorldPos(wire.fromTerminalId)
                    val (ex, ey) = to.getTerminalWorldPos(wire.toTerminalId)
                    val current = state.simulation.wireCurrents[wire.id] ?: 0.0
                    drawJumperWire(
                        start = Offset(sx, sy),
                        end = Offset(ex, ey),
                        color = wire.color,
                        currentA = current,
                        isSelected = wire.id == state.selectedWireId,
                        isShorted = state.simulation.hasShortCircuit,
                        flowMode = state.flowMode,
                        flowPhase = flowPhase,
                        schematicMode = state.schematicMode
                    )
                }

                // Live preview wire while dragging between terminals
                val startRef = pendingWireStart
                val pointerWorld = pendingWirePointerWorld
                if (startRef != null && pointerWorld != null) {
                    val startComp = compsById[startRef.componentId]
                    if (startComp != null) {
                        val (sx, sy) = startComp.getTerminalWorldPos(startRef.terminalId)
                        val snapEnd = hoveredTerminal?.let { ref ->
                            compsById[ref.componentId]?.getTerminalWorldPos(ref.terminalId)?.let { Offset(it.first, it.second) }
                        } ?: pointerWorld
                        drawJumperWire(
                            start = Offset(sx, sy),
                            end = snapEnd,
                            color = state.selectedWireColor,
                            currentA = 0.0,
                            isSelected = false,
                            isShorted = false,
                            isPreview = true,
                            flowMode = state.flowMode,
                            flowPhase = 0f,
                            schematicMode = state.schematicMode
                        )
                    }
                }
            }
        }
    }
}
