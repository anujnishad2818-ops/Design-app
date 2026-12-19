package com.example.chip

/**
 * Cycle-safe digital logic evaluation engine for Chip Lab.
 * Supports combinational gates, cross-coupled latches (SR/NOR),
 * edge-triggered D flip-flops, 7-segment hex decoding, and live truth tables.
 */
class ChipEngine {
    private val storedLatchQ = mutableMapOf<String, Boolean>()
    private val prevClockValues = mutableMapOf<String, Boolean>()

    fun resetMemory() {
        storedLatchQ.clear()
        prevClockValues.clear()
    }

    fun evaluate(
        nodes: List<ChipNode>,
        wires: List<ChipWire>,
        persistMemory: Boolean = true
    ): ChipSimulationState {
        if (nodes.isEmpty()) return ChipSimulationState()

        val nodeIds = nodes.mapTo(mutableSetOf()) { it.id }
        if (persistMemory) {
            storedLatchQ.keys.retainAll(nodeIds)
            prevClockValues.keys.retainAll(nodeIds)
        }

        // Map each input pin to the list of source output pins wired to it
        val incoming = mutableMapOf<ChipPinRef, MutableList<ChipPinRef>>()
        wires.forEach { w ->
            val dst = ChipPinRef(w.toNodeId, w.toPinId)
            val src = ChipPinRef(w.fromNodeId, w.fromPinId)
            incoming.getOrPut(dst) { mutableListOf() }.add(src)
        }

        // Seed state from previous latch Q values so feedback loops settle realistically
        val pinValues = mutableMapOf<ChipPinRef, Boolean>()
        nodes.forEach { n ->
            n.type.pins.forEach { p ->
                pinValues[ChipPinRef(n.id, p.id)] = false
            }
            if (n.type == ChipNodeType.INPUT_PIN || n.type == ChipNodeType.CLOCK) {
                pinValues[ChipPinRef(n.id, "out")] = n.inputValue
            }
            if (n.type == ChipNodeType.SR_LATCH || n.type == ChipNodeType.D_FLIP_FLOP) {
                val q = storedLatchQ[n.id] ?: false
                pinValues[ChipPinRef(n.id, "q")] = q
                pinValues[ChipPinRef(n.id, "qn")] = !q
            }
            if (n.type == ChipNodeType.NOR || n.type == ChipNodeType.NAND) {
                val q = storedLatchQ[n.id] ?: false
                pinValues[ChipPinRef(n.id, "y")] = q
            }
        }

        // Iterative relaxation (handles deep combinational chains and feedback loops cleanly)
        for (pass in 0 until 10) {
            var changed = false

            // 1. Propagate wires (wired-OR when multiple outputs connect)
            nodes.forEach { n ->
                n.type.pins.filter { !it.isOutput }.forEach { p ->
                    val ref = ChipPinRef(n.id, p.id)
                    val sources = incoming[ref]
                    val nextVal = if (sources.isNullOrEmpty()) false else sources.any { pinValues[it] == true }
                    if (pinValues[ref] != nextVal) {
                        pinValues[ref] = nextVal
                        changed = true
                    }
                }
            }

            // 2. Evaluate each node
            nodes.forEach { n ->
                fun inp(pinId: String): Boolean = pinValues[ChipPinRef(n.id, pinId)] == true
                fun setOut(pinId: String, value: Boolean) {
                    val ref = ChipPinRef(n.id, pinId)
                    if (pinValues[ref] != value) {
                        pinValues[ref] = value
                        changed = true
                    }
                }

                when (n.type) {
                    ChipNodeType.INPUT_PIN, ChipNodeType.CLOCK -> setOut("out", n.inputValue)
                    ChipNodeType.OUTPUT_LED, ChipNodeType.SEVEN_SEG -> Unit
                    ChipNodeType.AND -> setOut("y", inp("a") && inp("b"))
                    ChipNodeType.OR -> setOut("y", inp("a") || inp("b"))
                    ChipNodeType.NOT -> setOut("y", !inp("a"))
                    ChipNodeType.NAND -> {
                        val y = !(inp("a") && inp("b"))
                        setOut("y", y)
                        if (persistMemory && pass == 9) storedLatchQ[n.id] = y
                    }
                    ChipNodeType.NOR -> {
                        val y = !(inp("a") || inp("b"))
                        setOut("y", y)
                        if (persistMemory && pass == 9) storedLatchQ[n.id] = y
                    }
                    ChipNodeType.XOR -> setOut("y", inp("a") xor inp("b"))
                    ChipNodeType.HALF_ADDER -> {
                        val a = inp("a")
                        val b = inp("b")
                        setOut("s", a xor b)
                        setOut("c", a && b)
                    }
                    ChipNodeType.FULL_ADDER -> {
                        val a = inp("a")
                        val b = inp("b")
                        val cin = inp("cin")
                        val sum = (a xor b) xor cin
                        val cout = (a && b) || (cin && (a xor b))
                        setOut("s", sum)
                        setOut("cout", cout)
                    }
                    ChipNodeType.MUX_2TO1 -> {
                        val y = if (inp("s")) inp("i1") else inp("i0")
                        setOut("y", y)
                    }
                    ChipNodeType.SR_LATCH -> {
                        val s = inp("s")
                        val r = inp("r")
                        val prevQ = storedLatchQ[n.id] ?: false
                        val q = when {
                            s && !r -> true
                            !s && r -> false
                            s && r -> false // invalid / reset dominant
                            else -> prevQ
                        }
                        setOut("q", q)
                        setOut("qn", !q)
                        if (persistMemory) storedLatchQ[n.id] = q
                    }
                    ChipNodeType.D_FLIP_FLOP -> {
                        val clk = inp("clk")
                        val d = inp("d")
                        val prevClk = prevClockValues[n.id] ?: false
                        var q = storedLatchQ[n.id] ?: false
                        if (persistMemory && pass == 0 && clk && !prevClk) {
                            q = d
                            storedLatchQ[n.id] = q
                        }
                        setOut("q", q)
                        setOut("qn", !q)
                    }
                }
            }

            if (!changed && pass >= 2) break
        }

        if (persistMemory) {
            nodes.filter { it.type == ChipNodeType.D_FLIP_FLOP }.forEach { n ->
                prevClockValues[n.id] = pinValues[ChipPinRef(n.id, "clk")] == true
            }
            nodes.filter { it.type == ChipNodeType.NOR || it.type == ChipNodeType.NAND }.forEach { n ->
                storedLatchQ[n.id] = pinValues[ChipPinRef(n.id, "y")] == true
            }
        }

        val wireValues = HashMap<String, Boolean>(wires.size)
        wires.forEach { w ->
            wireValues[w.id] = pinValues[ChipPinRef(w.fromNodeId, w.fromPinId)] == true
        }

        val hexValues = HashMap<String, Int>()
        nodes.filter { it.type == ChipNodeType.SEVEN_SEG }.forEach { n ->
            val v = (if (pinValues[ChipPinRef(n.id, "d3")] == true) 8 else 0) +
                (if (pinValues[ChipPinRef(n.id, "d2")] == true) 4 else 0) +
                (if (pinValues[ChipPinRef(n.id, "d1")] == true) 2 else 0) +
                (if (pinValues[ChipPinRef(n.id, "d0")] == true) 1 else 0)
            hexValues[n.id] = v
        }

        return ChipSimulationState(pinValues, wireValues, hexValues)
    }

    /** Computes exact combinational truth table (up to 4 INPUT_PINs = 16 rows). */
    fun generateTruthTable(nodes: List<ChipNode>, wires: List<ChipWire>): TruthTable {
        val inputs = nodes.filter { it.type == ChipNodeType.INPUT_PIN }.take(4)
        val outputs = nodes.filter { it.type == ChipNodeType.OUTPUT_LED }
        if (inputs.isEmpty() || outputs.isEmpty()) {
            return TruthTable(emptyList(), emptyList(), emptyList())
        }

        val currentBits = inputs.map { it.inputValue }
        val rowCount = 1 shl inputs.size
        val tempEngine = ChipEngine()
        val rows = ArrayList<TruthTableRow>(rowCount)

        for (mask in 0 until rowCount) {
            val bits = inputs.indices.map { idx ->
                val shift = inputs.size - 1 - idx
                ((mask shr shift) and 1) == 1
            }
            val overridden = nodes.map { n ->
                val inIdx = inputs.indexOfFirst { it.id == n.id }
                if (inIdx >= 0) n.copy(inputValue = bits[inIdx]) else n
            }
            val res = tempEngine.evaluate(overridden, wires, persistMemory = false)
            val outs = outputs.map { outNode -> res.isHigh(outNode.id, "in") }
            rows.add(
                TruthTableRow(
                    inputs = bits,
                    outputs = outs,
                    isCurrent = bits == currentBits
                )
            )
        }

        return TruthTable(
            inputLabels = inputs.map { it.label },
            outputLabels = outputs.map { it.label },
            rows = rows
        )
    }
}
