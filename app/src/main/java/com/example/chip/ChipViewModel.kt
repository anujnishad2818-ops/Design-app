package com.example.chip

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.roundToInt

data class ChipSnapshot(val nodes: List<ChipNode>, val wires: List<ChipWire>)

data class ChipUiState(
    val chipName: String = "1-Bit Half Adder",
    val nodes: List<ChipNode> = emptyList(),
    val wires: List<ChipWire> = emptyList(),
    val simulation: ChipSimulationState = ChipSimulationState(),
    val selectedNodeId: String? = null,
    val selectedWireId: String? = null,
    val toolMode: ChipToolMode = ChipToolMode.MOVE,
    val isRunning: Boolean = true,
    val canUndo: Boolean = false,
    val fitToken: Int = 0
)

class ChipViewModel : ViewModel() {
    private val engine = ChipEngine()
    private val undoStack = ArrayDeque<ChipSnapshot>()
    private val _uiState = MutableStateFlow(ChipUiState())
    val uiState: StateFlow<ChipUiState> = _uiState.asStateFlow()

    val presets: List<ChipPreset> = ChipPresets.all

    init {
        loadPreset(ChipPresets.all.first(), pushHistory = false)
        startClockLoop()
    }

    private fun startClockLoop() {
        viewModelScope.launch {
            var tickMs = 0L
            val clockLastFlip = mutableMapOf<String, Long>()
            while (true) {
                delay(100L)
                tickMs += 100L
                val state = _uiState.value
                if (!state.isRunning) continue
                val clocks = state.nodes.filter { it.type == ChipNodeType.CLOCK }
                if (clocks.isEmpty()) continue

                var flipped = false
                val updatedNodes = state.nodes.map { n ->
                    if (n.type == ChipNodeType.CLOCK) {
                        val halfPeriodMs = (500f / n.clockHz.coerceIn(0.25f, 4f)).toLong()
                        val last = clockLastFlip[n.id] ?: 0L
                        if (tickMs - last >= halfPeriodMs) {
                            clockLastFlip[n.id] = tickMs
                            flipped = true
                            n.copy(inputValue = !n.inputValue)
                        } else n
                    } else n
                }
                if (flipped) {
                    val sim = engine.evaluate(updatedNodes, state.wires)
                    _uiState.update { it.copy(nodes = updatedNodes, simulation = sim) }
                }
            }
        }
    }

    private fun pushUndo() {
        if (undoStack.size >= 25) undoStack.removeFirst()
        val s = _uiState.value
        undoStack.addLast(ChipSnapshot(s.nodes, s.wires))
        _uiState.update { it.copy(canUndo = true) }
    }

    fun undo() {
        val prev = undoStack.removeLastOrNull() ?: return
        val sim = engine.evaluate(prev.nodes, prev.wires)
        _uiState.update {
            it.copy(
                nodes = prev.nodes,
                wires = prev.wires,
                simulation = sim,
                selectedNodeId = null,
                selectedWireId = null,
                canUndo = undoStack.isNotEmpty()
            )
        }
    }

    fun loadPreset(preset: ChipPreset, pushHistory: Boolean = true) {
        if (pushHistory) pushUndo()
        engine.resetMemory()
        val sim = engine.evaluate(preset.nodes, preset.wires)
        _uiState.update {
            it.copy(
                chipName = preset.title,
                nodes = preset.nodes,
                wires = preset.wires,
                simulation = sim,
                selectedNodeId = null,
                selectedWireId = null,
                fitToken = it.fitToken + 1
            )
        }
    }

    fun clearChip() {
        if (_uiState.value.nodes.isEmpty()) return
        pushUndo()
        engine.resetMemory()
        _uiState.update {
            it.copy(
                chipName = "Custom IC Design",
                nodes = emptyList(),
                wires = emptyList(),
                simulation = ChipSimulationState(),
                selectedNodeId = null,
                selectedWireId = null
            )
        }
    }

    fun toggleRunning() {
        _uiState.update { it.copy(isRunning = !it.isRunning) }
    }

    fun setToolMode(mode: ChipToolMode) {
        _uiState.update { it.copy(toolMode = mode) }
    }

    fun requestFitView() {
        _uiState.update { it.copy(fitToken = it.fitToken + 1) }
    }

    fun addNode(type: ChipNodeType, worldX: Float, worldY: Float) {
        pushUndo()
        val count = _uiState.value.nodes.count { it.type == type } + 1
        val sx = (worldX / 20f).roundToInt() * 20f
        val sy = (worldY / 20f).roundToInt() * 20f
        val newNode = ChipNode(
            id = "n_${UUID.randomUUID().toString().take(8)}",
            type = type,
            label = "${type.defaultPrefix}$count",
            x = sx,
            y = sy
        )
        val next = _uiState.value.nodes + newNode
        val sim = engine.evaluate(next, _uiState.value.wires)
        _uiState.update {
            it.copy(nodes = next, simulation = sim, selectedNodeId = newNode.id, selectedWireId = null)
        }
    }

    fun selectNode(id: String?) {
        _uiState.update { it.copy(selectedNodeId = id, selectedWireId = null) }
    }

    fun selectWire(id: String?) {
        _uiState.update { it.copy(selectedWireId = id, selectedNodeId = null) }
    }

    fun beginDragNode(id: String) {
        pushUndo()
        _uiState.update { it.copy(selectedNodeId = id, selectedWireId = null) }
    }

    fun moveNodeTo(id: String, worldX: Float, worldY: Float) {
        val sx = (worldX / 20f).roundToInt() * 20f
        val sy = (worldY / 20f).roundToInt() * 20f
        _uiState.update { s ->
            s.copy(nodes = s.nodes.map { if (it.id == id) it.copy(x = sx, y = sy) else it })
        }
    }

    fun toggleInputNode(id: String) {
        pushUndo()
        val next = _uiState.value.nodes.map {
            if (it.id == id && it.type == ChipNodeType.INPUT_PIN) it.copy(inputValue = !it.inputValue) else it
        }
        val sim = engine.evaluate(next, _uiState.value.wires)
        _uiState.update { it.copy(nodes = next, simulation = sim) }
    }

    fun setClockSpeed(id: String, hz: Float) {
        val next = _uiState.value.nodes.map {
            if (it.id == id && it.type == ChipNodeType.CLOCK) it.copy(clockHz = hz) else it
        }
        _uiState.update { it.copy(nodes = next) }
    }

    fun addTrace(fromNodeId: String, fromPinId: String, toNodeId: String, toPinId: String) {
        if (fromNodeId == toNodeId) return
        val fromNode = _uiState.value.nodes.find { it.id == fromNodeId } ?: return
        val toNode = _uiState.value.nodes.find { it.id == toNodeId } ?: return
        val fromPin = fromNode.type.pins.find { it.id == fromPinId } ?: return
        val toPin = toNode.type.pins.find { it.id == toPinId } ?: return
        if (fromPin.isOutput == toPin.isOutput) return // Must connect output -> input

        val srcNode = if (fromPin.isOutput) fromNodeId else toNodeId
        val srcPin = if (fromPin.isOutput) fromPinId else toPinId
        val dstNode = if (fromPin.isOutput) toNodeId else fromNodeId
        val dstPin = if (fromPin.isOutput) toPinId else fromPinId

        val exists = _uiState.value.wires.any {
            it.fromNodeId == srcNode && it.fromPinId == srcPin && it.toNodeId == dstNode && it.toPinId == dstPin
        }
        if (exists) return

        pushUndo()
        val w = ChipWire("cw_${UUID.randomUUID().toString().take(8)}", srcNode, srcPin, dstNode, dstPin)
        val nextWires = _uiState.value.wires + w
        val sim = engine.evaluate(_uiState.value.nodes, nextWires)
        _uiState.update { it.copy(wires = nextWires, simulation = sim, selectedWireId = w.id, selectedNodeId = null) }
    }

    fun duplicateSelectedNode() {
        val id = _uiState.value.selectedNodeId ?: return
        val orig = _uiState.value.nodes.find { it.id == id } ?: return
        pushUndo()
        val count = _uiState.value.nodes.count { it.type == orig.type } + 1
        val copy = orig.copy(
            id = "n_${UUID.randomUUID().toString().take(8)}",
            label = "${orig.type.defaultPrefix}$count",
            x = orig.x + 60f,
            y = orig.y + 60f
        )
        val next = _uiState.value.nodes + copy
        val sim = engine.evaluate(next, _uiState.value.wires)
        _uiState.update { it.copy(nodes = next, simulation = sim, selectedNodeId = copy.id) }
    }

    fun deleteSelection() {
        val s = _uiState.value
        val nId = s.selectedNodeId
        val wId = s.selectedWireId
        if (nId == null && wId == null) return
        pushUndo()
        val nextNodes = if (nId != null) s.nodes.filterNot { it.id == nId } else s.nodes
        val nextWires = when {
            nId != null -> s.wires.filterNot { it.fromNodeId == nId || it.toNodeId == nId }
            wId != null -> s.wires.filterNot { it.id == wId }
            else -> s.wires
        }
        val sim = engine.evaluate(nextNodes, nextWires)
        _uiState.update { it.copy(nodes = nextNodes, wires = nextWires, simulation = sim, selectedNodeId = null, selectedWireId = null) }
    }

    fun buildTruthTable(): TruthTable = engine.generateTruthTable(_uiState.value.nodes, _uiState.value.wires)
}
