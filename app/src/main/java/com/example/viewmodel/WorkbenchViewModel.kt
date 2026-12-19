package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CircuitDatabase
import com.example.data.CircuitPreset
import com.example.data.CircuitPresets
import com.example.data.CircuitRepository
import com.example.data.SavedCircuit
import com.example.engine.CircuitSolver
import com.example.model.CircuitBlueprint
import com.example.model.CircuitComponent
import com.example.model.ComponentType
import com.example.model.FlowMode
import com.example.model.LedColor
import com.example.model.MultimeterMode
import com.example.model.SimulationResult
import com.example.model.ToolMode
import com.example.model.WireColor
import com.example.model.WireConnection
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.roundToInt

enum class AppSection {
    FREE_LAB,
    TOPICS,
    CHIP_LAB
}

data class CircuitSnapshot(
    val components: List<CircuitComponent>,
    val wires: List<WireConnection>
)

data class WorkbenchUiState(
    val activeSection: AppSection = AppSection.FREE_LAB,
    val circuitName: String = "Simple Bulb & Switch",
    val circuitDescription: String = "",
    val currentSavedId: Long = 0L,
    val components: List<CircuitComponent> = emptyList(),
    val wires: List<WireConnection> = emptyList(),
    val simulation: SimulationResult = SimulationResult(),
    val selectedComponentId: String? = null,
    val selectedWireId: String? = null,
    val toolMode: ToolMode = ToolMode.MOVE,
    val selectedWireColor: WireColor = WireColor.RED,
    val flowMode: FlowMode = FlowMode.CONVENTIONAL,
    val schematicMode: Boolean = false,
    val snapToGrid: Boolean = true,
    val isRunning: Boolean = true,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val fitViewRequestToken: Int = 0,
    val toastMessage: String? = null,
    val activeTopicChallenge: CircuitPreset? = null,
    val completedTopicIds: Set<String> = emptySet()
)

class WorkbenchViewModel(application: Application) : AndroidViewModel(application) {
    private val solver = CircuitSolver()
    private val repository = CircuitRepository(CircuitDatabase.getInstance(application).circuitDao())

    private val undoStack = ArrayDeque<CircuitSnapshot>()
    private val redoStack = ArrayDeque<CircuitSnapshot>()
    private val maxHistory = 30

    private val _uiState = MutableStateFlow(WorkbenchUiState())
    val uiState: StateFlow<WorkbenchUiState> = _uiState.asStateFlow()

    val savedCircuits: StateFlow<List<SavedCircuit>> = repository.savedCircuits
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val presets: List<CircuitPreset> = CircuitPresets.all

    init {
        loadPreset(CircuitPresets.all.first(), pushHistory = false)
        startSimulationLoop()
    }

    private fun startSimulationLoop() {
        viewModelScope.launch {
            var lastNs = System.nanoTime()
            while (true) {
                delay(40L) // ~25 Hz real-time physics & RC transient tick
                val nowNs = System.nanoTime()
                val dt = ((nowNs - lastNs) / 1_000_000_000.0).coerceIn(0.01, 0.08)
                lastNs = nowNs

                val state = _uiState.value
                if (state.components.isEmpty()) continue

                val hasCapacitor = state.components.any { it.type == ComponentType.CAPACITOR }
                if (state.isRunning || hasCapacitor) {
                    val result = solver.solve(
                        components = state.components,
                        wires = state.wires,
                        dtSeconds = dt,
                        isRunning = state.isRunning
                    )
                    val updatedComponents = if (result.newlyBlownIds.isNotEmpty()) {
                        state.components.map { c ->
                            if (c.id in result.newlyBlownIds) c.copy(blown = true) else c
                        }
                    } else {
                        state.components
                    }
                    val newlyCompleted = checkChallengeCompleted(state, result)
                    _uiState.update {
                        val updatedCompleted = if (newlyCompleted != null) it.completedTopicIds + newlyCompleted else it.completedTopicIds
                        it.copy(
                            components = updatedComponents,
                            simulation = result,
                            completedTopicIds = updatedCompleted,
                            toastMessage = if (newlyCompleted != null && newlyCompleted !in it.completedTopicIds) {
                                "Goal met! \"${it.activeTopicChallenge?.title}\" is working."
                            } else {
                                it.toastMessage
                            }
                        )
                    }
                }
            }
        }
    }

    private fun checkChallengeCompleted(state: WorkbenchUiState, result: SimulationResult): String? {
        val challenge = state.activeTopicChallenge ?: return null
        if (result.hasShortCircuit || state.wires.size < 2) return null
        val targetId = challenge.targetComponentId ?: return null
        val tel = result.componentTelemetry[targetId] ?: return null
        val isActive = kotlin.math.abs(tel.currentA) > 0.002 || kotlin.math.abs(tel.capacitorVoltage) > 0.4
        return if (isActive && !tel.isBlown) challenge.id else null
    }

    fun selectSection(section: AppSection) {
        _uiState.update { it.copy(activeSection = section) }
    }

    fun startTopicChallenge(preset: CircuitPreset, solved: Boolean) {
        pushUndo(currentSnapshot())
        solver.resetTransients()
        val bp = if (solved) preset.blueprint else preset.unwiredBlueprint()
        val sim = reSolveImmediate(bp.components, bp.wires)
        _uiState.update {
            it.copy(
                activeSection = AppSection.FREE_LAB,
                circuitName = bp.name,
                circuitDescription = bp.description,
                currentSavedId = 0L,
                components = bp.components,
                wires = bp.wires,
                simulation = sim,
                selectedComponentId = null,
                selectedWireId = null,
                toolMode = if (solved) ToolMode.MOVE else ToolMode.WIRE,
                activeTopicChallenge = preset,
                fitViewRequestToken = it.fitViewRequestToken + 1
            )
        }
    }

    fun revealChallengeSolution() {
        val challenge = _uiState.value.activeTopicChallenge ?: return
        startTopicChallenge(challenge, solved = true)
    }

    fun dismissTopicChallenge() {
        _uiState.update { it.copy(activeTopicChallenge = null) }
    }

    private fun pushUndo(snapshot: CircuitSnapshot) {
        if (undoStack.size >= maxHistory) undoStack.removeFirst()
        undoStack.addLast(snapshot)
        redoStack.clear()
        updateHistoryFlags()
    }

    private fun updateHistoryFlags() {
        _uiState.update {
            it.copy(canUndo = undoStack.isNotEmpty(), canRedo = redoStack.isNotEmpty())
        }
    }

    private fun currentSnapshot(): CircuitSnapshot {
        val s = _uiState.value
        return CircuitSnapshot(s.components, s.wires)
    }

    private fun reSolveImmediate(
        components: List<CircuitComponent> = _uiState.value.components,
        wires: List<WireConnection> = _uiState.value.wires,
        isRunning: Boolean = _uiState.value.isRunning
    ): SimulationResult {
        return solver.solve(components, wires, dtSeconds = 0.033, isRunning = isRunning)
    }

    fun undo() {
        val prev = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(currentSnapshot())
        val sim = reSolveImmediate(prev.components, prev.wires)
        _uiState.update {
            it.copy(
                components = prev.components,
                wires = prev.wires,
                simulation = sim,
                selectedComponentId = null,
                selectedWireId = null,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(currentSnapshot())
        val sim = reSolveImmediate(next.components, next.wires)
        _uiState.update {
            it.copy(
                components = next.components,
                wires = next.wires,
                simulation = sim,
                selectedComponentId = null,
                selectedWireId = null,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    fun loadPreset(preset: CircuitPreset, pushHistory: Boolean = true) {
        if (pushHistory) pushUndo(currentSnapshot())
        solver.resetTransients()
        val bp = preset.blueprint
        val sim = reSolveImmediate(bp.components, bp.wires)
        _uiState.update {
            it.copy(
                circuitName = bp.name,
                circuitDescription = bp.description,
                currentSavedId = 0L,
                components = bp.components,
                wires = bp.wires,
                simulation = sim,
                selectedComponentId = null,
                selectedWireId = null,
                activeSection = AppSection.FREE_LAB,
                activeTopicChallenge = null,
                fitViewRequestToken = it.fitViewRequestToken + 1
            )
        }
    }

    fun loadSavedCircuit(saved: SavedCircuit) {
        pushUndo(currentSnapshot())
        solver.resetTransients()
        val bp = saved.blueprint
        val sim = reSolveImmediate(bp.components, bp.wires)
        _uiState.update {
            it.copy(
                circuitName = saved.name,
                circuitDescription = saved.description,
                currentSavedId = saved.id,
                components = bp.components,
                wires = bp.wires,
                simulation = sim,
                selectedComponentId = null,
                selectedWireId = null,
                fitViewRequestToken = it.fitViewRequestToken + 1,
                toastMessage = "Loaded \"${saved.name}\""
            )
        }
    }

    fun saveCurrentCircuit(name: String, description: String = "") {
        val trimmed = name.trim().ifEmpty { "Untitled Circuit" }
        val state = _uiState.value
        val blueprint = CircuitBlueprint(
            name = trimmed,
            description = description.trim(),
            components = state.components,
            wires = state.wires
        )
        viewModelScope.launch {
            val savedId = repository.saveCircuit(blueprint, existingId = 0L)
            _uiState.update {
                it.copy(
                    circuitName = trimmed,
                    circuitDescription = description.trim(),
                    currentSavedId = savedId,
                    toastMessage = "Saved \"$trimmed\""
                )
            }
        }
    }

    fun deleteSavedCircuit(id: Long) {
        viewModelScope.launch {
            repository.deleteCircuit(id)
            _uiState.update { it.copy(toastMessage = "Circuit deleted") }
        }
    }

    fun clearBench() {
        if (_uiState.value.components.isEmpty()) return
        pushUndo(currentSnapshot())
        solver.resetTransients()
        _uiState.update {
            it.copy(
                circuitName = "New Workbench",
                circuitDescription = "",
                currentSavedId = 0L,
                components = emptyList(),
                wires = emptyList(),
                simulation = SimulationResult(),
                selectedComponentId = null,
                selectedWireId = null
            )
        }
    }

    fun toggleRunning() {
        val next = !_uiState.value.isRunning
        val sim = reSolveImmediate(isRunning = next)
        _uiState.update { it.copy(isRunning = next, simulation = sim) }
    }

    fun setToolMode(mode: ToolMode) {
        _uiState.update { it.copy(toolMode = mode) }
    }

    fun setWireColor(color: WireColor) {
        _uiState.update { state ->
            val selectedWire = state.selectedWireId
            if (selectedWire != null) {
                pushUndo(currentSnapshot())
                val updatedWires = state.wires.map { w ->
                    if (w.id == selectedWire) w.copy(color = color) else w
                }
                state.copy(selectedWireColor = color, wires = updatedWires)
            } else {
                state.copy(selectedWireColor = color)
            }
        }
    }

    fun cycleFlowMode() {
        val modes = FlowMode.entries
        val next = modes[(modes.indexOf(_uiState.value.flowMode) + 1) % modes.size]
        _uiState.update { it.copy(flowMode = next) }
    }

    fun toggleSchematicMode() {
        _uiState.update { it.copy(schematicMode = !it.schematicMode) }
    }

    fun toggleSnapToGrid() {
        _uiState.update { it.copy(snapToGrid = !it.snapToGrid) }
    }

    fun requestFitView() {
        _uiState.update { it.copy(fitViewRequestToken = it.fitViewRequestToken + 1) }
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    fun addComponent(type: ComponentType, worldX: Float, worldY: Float) {
        pushUndo(currentSnapshot())
        val existingCount = _uiState.value.components.count { it.type == type } + 1
        val snappedX = maybeSnap(worldX)
        val snappedY = maybeSnap(worldY)
        val newComp = CircuitComponent(
            id = "c_${UUID.randomUUID().toString().take(8)}",
            type = type,
            label = "${type.defaultLabelPrefix}$existingCount",
            x = snappedX,
            y = snappedY,
            switchClosed = false
        )
        val nextComps = _uiState.value.components + newComp
        val sim = reSolveImmediate(components = nextComps)
        _uiState.update {
            it.copy(
                components = nextComps,
                simulation = sim,
                selectedComponentId = newComp.id,
                selectedWireId = null
            )
        }
    }

    fun selectComponent(id: String?) {
        _uiState.update {
            it.copy(selectedComponentId = id, selectedWireId = null)
        }
    }

    fun selectWire(id: String?) {
        _uiState.update {
            it.copy(selectedWireId = id, selectedComponentId = null)
        }
    }

    fun beginDragComponent(id: String) {
        pushUndo(currentSnapshot())
        _uiState.update { it.copy(selectedComponentId = id, selectedWireId = null) }
    }

    fun moveComponentTo(id: String, worldX: Float, worldY: Float) {
        val sx = maybeSnap(worldX)
        val sy = maybeSnap(worldY)
        _uiState.update { state ->
            val updated = state.components.map { c ->
                if (c.id == id) c.copy(x = sx, y = sy) else c
            }
            state.copy(components = updated)
        }
    }

    fun addWire(
        fromComponentId: String,
        fromTerminalId: String,
        toComponentId: String,
        toTerminalId: String
    ) {
        if (fromComponentId == toComponentId && fromTerminalId == toTerminalId) return
        val existing = _uiState.value.wires.any { w ->
            (w.fromComponentId == fromComponentId && w.fromTerminalId == fromTerminalId &&
                w.toComponentId == toComponentId && w.toTerminalId == toTerminalId) ||
                (w.fromComponentId == toComponentId && w.fromTerminalId == toTerminalId &&
                    w.toComponentId == fromComponentId && w.toTerminalId == fromTerminalId)
        }
        if (existing) return

        pushUndo(currentSnapshot())
        val wire = WireConnection(
            id = "w_${UUID.randomUUID().toString().take(8)}",
            fromComponentId = fromComponentId,
            fromTerminalId = fromTerminalId,
            toComponentId = toComponentId,
            toTerminalId = toTerminalId,
            color = _uiState.value.selectedWireColor
        )
        val nextWires = _uiState.value.wires + wire
        val sim = reSolveImmediate(wires = nextWires)
        _uiState.update {
            it.copy(
                wires = nextWires,
                simulation = sim,
                selectedWireId = wire.id,
                selectedComponentId = null
            )
        }
    }

    fun rotateSelectedComponent() {
        val id = _uiState.value.selectedComponentId ?: return
        pushUndo(currentSnapshot())
        val updated = _uiState.value.components.map { c ->
            if (c.id == id) c.copy(rotationDeg = (c.rotationDeg + 90) % 360) else c
        }
        val sim = reSolveImmediate(components = updated)
        _uiState.update { it.copy(components = updated, simulation = sim) }
    }

    fun duplicateSelectedComponent() {
        val id = _uiState.value.selectedComponentId ?: return
        val original = _uiState.value.components.find { it.id == id } ?: return
        pushUndo(currentSnapshot())
        val count = _uiState.value.components.count { it.type == original.type } + 1
        val copy = original.copy(
            id = "c_${UUID.randomUUID().toString().take(8)}",
            label = "${original.type.defaultLabelPrefix}$count",
            x = original.x + 72f,
            y = original.y + 72f,
            blown = false
        )
        val updated = _uiState.value.components + copy
        val sim = reSolveImmediate(components = updated)
        _uiState.update {
            it.copy(
                components = updated,
                simulation = sim,
                selectedComponentId = copy.id
            )
        }
    }

    fun deleteSelection() {
        val state = _uiState.value
        val compId = state.selectedComponentId
        val wireId = state.selectedWireId
        if (compId == null && wireId == null) return
        pushUndo(currentSnapshot())
        val nextComps = if (compId != null) state.components.filterNot { it.id == compId } else state.components
        val nextWires = when {
            compId != null -> state.wires.filterNot { it.fromComponentId == compId || it.toComponentId == compId }
            wireId != null -> state.wires.filterNot { it.id == wireId }
            else -> state.wires
        }
        val sim = reSolveImmediate(nextComps, nextWires)
        _uiState.update {
            it.copy(
                components = nextComps,
                wires = nextWires,
                simulation = sim,
                selectedComponentId = null,
                selectedWireId = null
            )
        }
    }

    fun toggleSwitch(componentId: String) {
        pushUndo(currentSnapshot())
        val updated = _uiState.value.components.map { c ->
            if (c.id == componentId) c.copy(switchClosed = !c.switchClosed) else c
        }
        val sim = reSolveImmediate(components = updated)
        _uiState.update { it.copy(components = updated, simulation = sim) }
    }

    fun replaceBlownComponent(componentId: String) {
        pushUndo(currentSnapshot())
        val updated = _uiState.value.components.map { c ->
            if (c.id == componentId) c.copy(blown = false) else c
        }
        val sim = reSolveImmediate(components = updated)
        _uiState.update {
            it.copy(
                components = updated,
                simulation = sim,
                toastMessage = "Replaced component"
            )
        }
    }

    fun updateComponent(id: String, transform: (CircuitComponent) -> CircuitComponent) {
        val updated = _uiState.value.components.map { c ->
            if (c.id == id) transform(c) else c
        }
        val sim = reSolveImmediate(components = updated)
        _uiState.update { it.copy(components = updated, simulation = sim) }
    }

    fun setComponentVoltage(id: String, voltage: Double) =
        updateComponent(id) { it.copy(voltage = voltage.coerceIn(0.0, 30.0)) }

    fun setComponentResistance(id: String, resistance: Double) =
        updateComponent(id) { it.copy(resistance = resistance.coerceIn(1.0, 100_000.0)) }

    fun setComponentCapacitance(id: String, uf: Double) =
        updateComponent(id) { it.copy(capacitanceUf = uf.coerceIn(10.0, 4700.0)) }

    fun setComponentPotPosition(id: String, pos: Float) =
        updateComponent(id) { it.copy(potPosition = pos.coerceIn(0.0f, 1.0f)) }

    fun setComponentFuseRating(id: String, amps: Double) =
        updateComponent(id) { it.copy(ratedCurrentA = amps.coerceIn(0.1, 10.0), blown = false) }

    fun setComponentLedColor(id: String, color: LedColor) =
        updateComponent(id) { it.copy(ledColor = color) }

    fun setComponentMeterMode(id: String, mode: MultimeterMode) =
        updateComponent(id) { it.copy(meterMode = mode) }

    private fun maybeSnap(v: Float): Float {
        return if (_uiState.value.snapToGrid) {
            ((v / 24f).roundToInt() * 24f)
        } else v
    }
}
