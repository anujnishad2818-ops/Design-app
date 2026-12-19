package com.example

import com.example.chip.ChipEngine
import com.example.chip.ChipNode
import com.example.chip.ChipNodeType
import com.example.chip.ChipPresets
import com.example.chip.ChipWire
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChipEngineTest {

    @Test
    fun halfAdderComputesSumAndCarry() {
        val engine = ChipEngine()
        val preset = ChipPresets.all.first { it.id == "chip_half_adder" }
        // Default preset has A=1, B=1 -> SUM=0, CRY=1
        val res = engine.evaluate(preset.nodes, preset.wires)
        assertFalse(res.isHigh("sum", "in"))
        assertTrue(res.isHigh("car", "in"))

        val table = engine.generateTruthTable(preset.nodes, preset.wires)
        assertEquals(4, table.rows.size)
        // Row 01 (A=0, B=1) -> SUM=1, CRY=0
        assertEquals(listOf(true, false), table.rows[1].outputs)
        // Row 11 (A=1, B=1) -> SUM=0, CRY=1
        assertEquals(listOf(false, true), table.rows[3].outputs)
    }

    @Test
    fun fullAdderPresetComputesCorrectly() {
        val engine = ChipEngine()
        val preset = ChipPresets.all.first { it.id == "chip_full_adder" }
        // A=1, B=0, Cin=1 -> SUM=0, Cout=1
        val res = engine.evaluate(preset.nodes, preset.wires)
        assertFalse(res.isHigh("s", "in"))
        assertTrue(res.isHigh("co", "in"))
    }

    @Test
    fun hexDisplayDecodesBinary() {
        val engine = ChipEngine()
        val preset = ChipPresets.all.first { it.id == "chip_hex_display" }
        // D3=1(8), D2=0(0), D1=1(2), D0=0(0) -> 10 (A)
        val res = engine.evaluate(preset.nodes, preset.wires)
        assertEquals(10, res.hexDisplayValues["hex"])
    }

    @Test
    fun dFlipFlopLatchesOnRisingClockEdge() {
        val engine = ChipEngine()
        val baseNodes = listOf(
            ChipNode("d", ChipNodeType.INPUT_PIN, "D", 0f, 0f, inputValue = true),
            ChipNode("clk", ChipNodeType.CLOCK, "CLK", 0f, 100f, inputValue = false),
            ChipNode("ff", ChipNodeType.D_FLIP_FLOP, "FF1", 100f, 50f)
        )
        val wires = listOf(
            ChipWire("w1", "d", "out", "ff", "d"),
            ChipWire("w2", "clk", "out", "ff", "clk")
        )
        // Clock LOW -> Q still 0
        val r0 = engine.evaluate(baseNodes, wires)
        assertFalse(r0.isHigh("ff", "q"))

        // Rising edge: CLK goes HIGH with D=1 -> Q becomes 1
        val rising = baseNodes.map { if (it.id == "clk") it.copy(inputValue = true) else it }
        val r1 = engine.evaluate(rising, wires)
        assertTrue(r1.isHigh("ff", "q"))

        // D drops to 0 while CLK stays HIGH -> Q holds 1
        val hold = rising.map { if (it.id == "d") it.copy(inputValue = false) else it }
        val r2 = engine.evaluate(hold, wires)
        assertTrue(r2.isHigh("ff", "q"))
    }
}
