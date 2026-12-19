package com.example.chip

import kotlin.math.abs

enum class ChipCategory(val label: String) {
    IO("I/O"),
    GATES("Gates"),
    ICS("IC Blocks")
}

data class ChipPinDef(
    val id: String,
    val label: String,
    val isOutput: Boolean,
    val offsetX: Float,
    val offsetY: Float
)

enum class ChipNodeType(
    val displayName: String,
    val shortName: String,
    val category: ChipCategory,
    val halfWidth: Float,
    val halfHeight: Float,
    val pins: List<ChipPinDef>,
    val defaultPrefix: String
) {
    INPUT_PIN(
        displayName = "Logic Input",
        shortName = "Input",
        category = ChipCategory.IO,
        halfWidth = 36f,
        halfHeight = 24f,
        pins = listOf(ChipPinDef("out", "OUT", true, 36f, 0f)),
        defaultPrefix = "IN"
    ),
    CLOCK(
        displayName = "Clock Pulse",
        shortName = "Clock",
        category = ChipCategory.IO,
        halfWidth = 40f,
        halfHeight = 24f,
        pins = listOf(ChipPinDef("out", "CLK", true, 40f, 0f)),
        defaultPrefix = "CLK"
    ),
    OUTPUT_LED(
        displayName = "Output LED",
        shortName = "LED Out",
        category = ChipCategory.IO,
        halfWidth = 34f,
        halfHeight = 24f,
        pins = listOf(ChipPinDef("in", "IN", false, -34f, 0f)),
        defaultPrefix = "OUT"
    ),
    SEVEN_SEG(
        displayName = "Hex Display",
        shortName = "7-Seg",
        category = ChipCategory.IO,
        halfWidth = 46f,
        halfHeight = 62f,
        pins = listOf(
            ChipPinDef("d3", "8", false, -46f, -36f),
            ChipPinDef("d2", "4", false, -46f, -12f),
            ChipPinDef("d1", "2", false, -46f, 12f),
            ChipPinDef("d0", "1", false, -46f, 36f)
        ),
        defaultPrefix = "HEX"
    ),
    AND(
        displayName = "AND Gate",
        shortName = "AND",
        category = ChipCategory.GATES,
        halfWidth = 44f,
        halfHeight = 30f,
        pins = listOf(
            ChipPinDef("a", "A", false, -44f, -14f),
            ChipPinDef("b", "B", false, -44f, 14f),
            ChipPinDef("y", "Y", true, 44f, 0f)
        ),
        defaultPrefix = "U"
    ),
    OR(
        displayName = "OR Gate",
        shortName = "OR",
        category = ChipCategory.GATES,
        halfWidth = 44f,
        halfHeight = 30f,
        pins = listOf(
            ChipPinDef("a", "A", false, -44f, -14f),
            ChipPinDef("b", "B", false, -44f, 14f),
            ChipPinDef("y", "Y", true, 44f, 0f)
        ),
        defaultPrefix = "U"
    ),
    NOT(
        displayName = "NOT Inverter",
        shortName = "NOT",
        category = ChipCategory.GATES,
        halfWidth = 38f,
        halfHeight = 24f,
        pins = listOf(
            ChipPinDef("a", "A", false, -38f, 0f),
            ChipPinDef("y", "Y", true, 38f, 0f)
        ),
        defaultPrefix = "U"
    ),
    NAND(
        displayName = "NAND Gate",
        shortName = "NAND",
        category = ChipCategory.GATES,
        halfWidth = 46f,
        halfHeight = 30f,
        pins = listOf(
            ChipPinDef("a", "A", false, -46f, -14f),
            ChipPinDef("b", "B", false, -46f, 14f),
            ChipPinDef("y", "Y", true, 46f, 0f)
        ),
        defaultPrefix = "U"
    ),
    NOR(
        displayName = "NOR Gate",
        shortName = "NOR",
        category = ChipCategory.GATES,
        halfWidth = 46f,
        halfHeight = 30f,
        pins = listOf(
            ChipPinDef("a", "A", false, -46f, -14f),
            ChipPinDef("b", "B", false, -46f, 14f),
            ChipPinDef("y", "Y", true, 46f, 0f)
        ),
        defaultPrefix = "U"
    ),
    XOR(
        displayName = "XOR Gate",
        shortName = "XOR",
        category = ChipCategory.GATES,
        halfWidth = 46f,
        halfHeight = 30f,
        pins = listOf(
            ChipPinDef("a", "A", false, -46f, -14f),
            ChipPinDef("b", "B", false, -46f, 14f),
            ChipPinDef("y", "Y", true, 46f, 0f)
        ),
        defaultPrefix = "U"
    ),
    HALF_ADDER(
        displayName = "Half Adder IC",
        shortName = "H-Add",
        category = ChipCategory.ICS,
        halfWidth = 52f,
        halfHeight = 40f,
        pins = listOf(
            ChipPinDef("a", "A", false, -52f, -16f),
            ChipPinDef("b", "B", false, -52f, 16f),
            ChipPinDef("s", "S", true, 52f, -16f),
            ChipPinDef("c", "C", true, 52f, 16f)
        ),
        defaultPrefix = "HA"
    ),
    FULL_ADDER(
        displayName = "Full Adder IC",
        shortName = "F-Add",
        category = ChipCategory.ICS,
        halfWidth = 54f,
        halfHeight = 48f,
        pins = listOf(
            ChipPinDef("a", "A", false, -54f, -24f),
            ChipPinDef("b", "B", false, -54f, 0f),
            ChipPinDef("cin", "Ci", false, -54f, 24f),
            ChipPinDef("s", "S", true, 54f, -16f),
            ChipPinDef("cout", "Co", true, 54f, 16f)
        ),
        defaultPrefix = "FA"
    ),
    MUX_2TO1(
        displayName = "2:1 MUX IC",
        shortName = "MUX",
        category = ChipCategory.ICS,
        halfWidth = 52f,
        halfHeight = 46f,
        pins = listOf(
            ChipPinDef("i0", "I0", false, -52f, -24f),
            ChipPinDef("i1", "I1", false, -52f, 0f),
            ChipPinDef("s", "SEL", false, -52f, 24f),
            ChipPinDef("y", "Y", true, 52f, 0f)
        ),
        defaultPrefix = "MUX"
    ),
    SR_LATCH(
        displayName = "SR Latch IC",
        shortName = "SR",
        category = ChipCategory.ICS,
        halfWidth = 52f,
        halfHeight = 40f,
        pins = listOf(
            ChipPinDef("s", "S", false, -52f, -16f),
            ChipPinDef("r", "R", false, -52f, 16f),
            ChipPinDef("q", "Q", true, 52f, -16f),
            ChipPinDef("qn", "Q̄", true, 52f, 16f)
        ),
        defaultPrefix = "SR"
    ),
    D_FLIP_FLOP(
        displayName = "D Flip-Flop IC",
        shortName = "D-FF",
        category = ChipCategory.ICS,
        halfWidth = 54f,
        halfHeight = 42f,
        pins = listOf(
            ChipPinDef("d", "D", false, -54f, -16f),
            ChipPinDef("clk", "CLK", false, -54f, 16f),
            ChipPinDef("q", "Q", true, 54f, -16f),
            ChipPinDef("qn", "Q̄", true, 54f, 16f)
        ),
        defaultPrefix = "FF"
    )
}

data class ChipNode(
    val id: String,
    val type: ChipNodeType,
    val label: String,
    val x: Float,
    val y: Float,
    val inputValue: Boolean = false, // Used by INPUT_PIN and CLOCK
    val clockHz: Float = 1.0f
) {
    fun getPinWorldPos(pinId: String): Pair<Float, Float> {
        val pin = type.pins.find { it.id == pinId } ?: return x to y
        return (x + pin.offsetX) to (y + pin.offsetY)
    }
}

data class ChipWire(
    val id: String,
    val fromNodeId: String,
    val fromPinId: String,
    val toNodeId: String,
    val toPinId: String
)

data class ChipPinRef(val nodeId: String, val pinId: String)

data class ChipSimulationState(
    val pinValues: Map<ChipPinRef, Boolean> = emptyMap(),
    val wireValues: Map<String, Boolean> = emptyMap(),
    val hexDisplayValues: Map<String, Int> = emptyMap() // nodeId -> 0..15
) {
    fun isHigh(nodeId: String, pinId: String): Boolean = pinValues[ChipPinRef(nodeId, pinId)] == true
}

data class TruthTableRow(
    val inputs: List<Boolean>,
    val outputs: List<Boolean>,
    val isCurrent: Boolean
)

data class TruthTable(
    val inputLabels: List<String>,
    val outputLabels: List<String>,
    val rows: List<TruthTableRow>
)

data class ChipPreset(
    val id: String,
    val title: String,
    val subtitle: String,
    val badge: String,
    val nodes: List<ChipNode>,
    val wires: List<ChipWire>
)

enum class ChipToolMode {
    MOVE,
    TRACE
}

object ChipPresets {
    val all: List<ChipPreset> = listOf(
        ChipPreset(
            id = "chip_half_adder",
            title = "1-Bit Half Adder",
            subtitle = "Classic ALU gate chip: Sum = A ⊕ B, Carry = A · B",
            badge = "ALU",
            nodes = listOf(
                ChipNode("a", ChipNodeType.INPUT_PIN, "A", 120f, 220f, inputValue = true),
                ChipNode("b", ChipNodeType.INPUT_PIN, "B", 120f, 380f, inputValue = true),
                ChipNode("xor", ChipNodeType.XOR, "XOR1", 320f, 220f),
                ChipNode("and", ChipNodeType.AND, "AND1", 320f, 380f),
                ChipNode("sum", ChipNodeType.OUTPUT_LED, "SUM", 510f, 220f),
                ChipNode("car", ChipNodeType.OUTPUT_LED, "CRY", 510f, 380f)
            ),
            wires = listOf(
                ChipWire("w1", "a", "out", "xor", "a"),
                ChipWire("w2", "b", "out", "xor", "b"),
                ChipWire("w3", "a", "out", "and", "a"),
                ChipWire("w4", "b", "out", "and", "b"),
                ChipWire("w5", "xor", "y", "sum", "in"),
                ChipWire("w6", "and", "y", "car", "in")
            )
        ),
        ChipPreset(
            id = "chip_hex_display",
            title = "4-Bit Hex Decoder",
            subtitle = "Toggle bits 8-4-2-1 to drive a live 7-segment display (0–F)",
            badge = "Display",
            nodes = listOf(
                ChipNode("b3", ChipNodeType.INPUT_PIN, "D3 (8)", 150f, 180f, inputValue = true),
                ChipNode("b2", ChipNodeType.INPUT_PIN, "D2 (4)", 150f, 270f, inputValue = false),
                ChipNode("b1", ChipNodeType.INPUT_PIN, "D1 (2)", 150f, 360f, inputValue = true),
                ChipNode("b0", ChipNodeType.INPUT_PIN, "D0 (1)", 150f, 450f, inputValue = false),
                ChipNode("hex", ChipNodeType.SEVEN_SEG, "HEX0", 420f, 315f)
            ),
            wires = listOf(
                ChipWire("w1", "b3", "out", "hex", "d3"),
                ChipWire("w2", "b2", "out", "hex", "d2"),
                ChipWire("w3", "b1", "out", "hex", "d1"),
                ChipWire("w4", "b0", "out", "hex", "d0")
            )
        ),
        ChipPreset(
            id = "chip_sr_latch",
            title = "SR Latch (Cross-NOR)",
            subtitle = "1-bit static memory built from two cross-coupled NOR gates",
            badge = "Memory",
            nodes = listOf(
                ChipNode("r", ChipNodeType.INPUT_PIN, "RESET", 120f, 210f, inputValue = false),
                ChipNode("s", ChipNodeType.INPUT_PIN, "SET", 120f, 390f, inputValue = true),
                ChipNode("n1", ChipNodeType.NOR, "NOR1", 320f, 210f),
                ChipNode("n2", ChipNodeType.NOR, "NOR2", 320f, 390f),
                ChipNode("q", ChipNodeType.OUTPUT_LED, "Q", 510f, 210f),
                ChipNode("qn", ChipNodeType.OUTPUT_LED, "Q̄", 510f, 390f)
            ),
            wires = listOf(
                ChipWire("w1", "r", "out", "n1", "a"),
                ChipWire("w2", "s", "out", "n2", "b"),
                ChipWire("w3", "n1", "y", "n2", "a"),
                ChipWire("w4", "n2", "y", "n1", "b"),
                ChipWire("w5", "n1", "y", "q", "in"),
                ChipWire("w6", "n2", "y", "qn", "in")
            )
        ),
        ChipPreset(
            id = "chip_dff_clock",
            title = "Clocked D Flip-Flop",
            subtitle = "Edge-triggered register sampling D on every clock pulse",
            badge = "Seq IC",
            nodes = listOf(
                ChipNode("d", ChipNodeType.INPUT_PIN, "DATA", 120f, 240f, inputValue = true),
                ChipNode("clk", ChipNodeType.CLOCK, "CLK", 120f, 380f, clockHz = 1.0f),
                ChipNode("ff", ChipNodeType.D_FLIP_FLOP, "FF1", 320f, 310f),
                ChipNode("q", ChipNodeType.OUTPUT_LED, "Q", 510f, 240f),
                ChipNode("qn", ChipNodeType.OUTPUT_LED, "Q̄", 510f, 380f)
            ),
            wires = listOf(
                ChipWire("w1", "d", "out", "ff", "d"),
                ChipWire("w2", "clk", "out", "ff", "clk"),
                ChipWire("w3", "ff", "q", "q", "in"),
                ChipWire("w4", "ff", "qn", "qn", "in")
            )
        ),
        ChipPreset(
            id = "chip_mux",
            title = "2:1 Multiplexer IC",
            subtitle = "Select input I0 or I1 using the SEL control line",
            badge = "Routing",
            nodes = listOf(
                ChipNode("i0", ChipNodeType.INPUT_PIN, "I0", 120f, 190f, inputValue = false),
                ChipNode("i1", ChipNodeType.INPUT_PIN, "I1", 120f, 300f, inputValue = true),
                ChipNode("sel", ChipNodeType.INPUT_PIN, "SEL", 120f, 410f, inputValue = true),
                ChipNode("mux", ChipNodeType.MUX_2TO1, "MUX1", 330f, 300f),
                ChipNode("y", ChipNodeType.OUTPUT_LED, "OUT", 520f, 300f)
            ),
            wires = listOf(
                ChipWire("w1", "i0", "out", "mux", "i0"),
                ChipWire("w2", "i1", "out", "mux", "i1"),
                ChipWire("w3", "sel", "out", "mux", "s"),
                ChipWire("w4", "mux", "y", "y", "in")
            )
        ),
        ChipPreset(
            id = "chip_full_adder",
            title = "Full Adder Chip",
            subtitle = "Add A + B + Carry-In into Sum & Carry-Out",
            badge = "CPU",
            nodes = listOf(
                ChipNode("a", ChipNodeType.INPUT_PIN, "A", 110f, 190f, inputValue = true),
                ChipNode("b", ChipNodeType.INPUT_PIN, "B", 110f, 300f, inputValue = false),
                ChipNode("ci", ChipNodeType.INPUT_PIN, "Cin", 110f, 410f, inputValue = true),
                ChipNode("fa", ChipNodeType.FULL_ADDER, "FA1", 320f, 300f),
                ChipNode("s", ChipNodeType.OUTPUT_LED, "SUM", 520f, 230f),
                ChipNode("co", ChipNodeType.OUTPUT_LED, "Cout", 520f, 370f)
            ),
            wires = listOf(
                ChipWire("w1", "a", "out", "fa", "a"),
                ChipWire("w2", "b", "out", "fa", "b"),
                ChipWire("w3", "ci", "out", "fa", "cin"),
                ChipWire("w4", "fa", "s", "s", "in"),
                ChipWire("w5", "fa", "cout", "co", "in")
            )
        )
    )
}

fun ChipPinDef.distanceTo(worldX: Float, worldY: Float, node: ChipNode): Float {
    val (px, py) = node.getPinWorldPos(id)
    return kotlin.math.hypot(abs(worldX - px), abs(worldY - py))
}
