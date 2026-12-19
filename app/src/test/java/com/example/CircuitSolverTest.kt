package com.example

import com.example.engine.CircuitSolver
import com.example.model.CircuitComponent
import com.example.model.ComponentType
import com.example.model.LedColor
import com.example.model.WireConnection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class CircuitSolverTest {

    @Test
    fun ohmsLawSeriesLoopIsAccurate() {
        val solver = CircuitSolver()
        val comps = listOf(
            CircuitComponent("b1", ComponentType.BATTERY_9V, "B1", 0f, 0f, voltage = 9.0, resistance = 0.5),
            CircuitComponent("r1", ComponentType.RESISTOR, "R1", 100f, 0f, resistance = 89.5),
            CircuitComponent("a1", ComponentType.AMMETER, "A1", 200f, 0f),
            CircuitComponent("v1", ComponentType.VOLTMETER, "V1", 100f, 100f)
        )
        val wires = listOf(
            WireConnection("w1", "b1", "pos", "a1", "pos"),
            WireConnection("w2", "a1", "neg", "r1", "a"),
            WireConnection("w3", "r1", "b", "b1", "neg"),
            WireConnection("w4", "r1", "a", "v1", "pos"),
            WireConnection("w5", "r1", "b", "v1", "neg")
        )
        val res = solver.solve(comps, wires, dtSeconds = 0.033, isRunning = true)
        val i = res.componentTelemetry["a1"]!!.currentA
        val vLoad = res.componentTelemetry["v1"]!!.voltageDrop

        assertEquals(0.10, i, 0.003)
        assertEquals(8.95, vLoad, 0.05)
        assertFalse(res.hasShortCircuit)
    }

    @Test
    fun diodeBlocksReverseCurrent() {
        val solver = CircuitSolver()
        val comps = listOf(
            CircuitComponent("b1", ComponentType.BATTERY_9V, "B1", 0f, 0f, voltage = 9.0),
            CircuitComponent("r1", ComponentType.RESISTOR, "R1", 100f, 0f, resistance = 220.0),
            CircuitComponent("d1", ComponentType.DIODE, "D1", 200f, 0f)
        )
        // Reverse-bias: battery + connects to cathode
        val wires = listOf(
            WireConnection("w1", "b1", "pos", "d1", "cathode"),
            WireConnection("w2", "d1", "anode", "r1", "a"),
            WireConnection("w3", "r1", "b", "b1", "neg")
        )
        val res = solver.solve(comps, wires)
        assertTrue(abs(res.componentTelemetry["r1"]!!.currentA) < 0.001)
    }

    @Test
    fun ledWithResistorLightsSafely() {
        val solver = CircuitSolver()
        val comps = listOf(
            CircuitComponent("psu", ComponentType.POWER_SUPPLY, "PSU1", 0f, 0f, voltage = 5.0),
            CircuitComponent("r1", ComponentType.RESISTOR, "R1", 100f, 0f, resistance = 220.0),
            CircuitComponent("led1", ComponentType.LED, "D1", 200f, 0f, ledColor = LedColor.RED)
        )
        val wires = listOf(
            WireConnection("w1", "psu", "pos", "r1", "a"),
            WireConnection("w2", "r1", "b", "led1", "anode"),
            WireConnection("w3", "led1", "cathode", "psu", "neg")
        )
        val res = solver.solve(comps, wires)
        val ledT = res.componentTelemetry["led1"]!!
        // Expected I ≈ (5 - 1.9) / (220 + 6 + 0.05) ≈ 13.7 mA
        assertTrue(ledT.currentA in 0.011..0.016)
        assertTrue(ledT.brightness > 0.5f)
        assertFalse(ledT.isBlown)
    }

    @Test
    fun fuseBlowsOnOvercurrent() {
        val solver = CircuitSolver()
        val comps = listOf(
            CircuitComponent("psu", ComponentType.POWER_SUPPLY, "PSU1", 0f, 0f, voltage = 12.0),
            CircuitComponent("f1", ComponentType.FUSE, "F1", 100f, 0f, ratedCurrentA = 0.5),
            CircuitComponent("r1", ComponentType.RESISTOR, "R1", 200f, 0f, resistance = 4.0) // 3A load!
        )
        val wires = listOf(
            WireConnection("w1", "psu", "pos", "f1", "a"),
            WireConnection("w2", "f1", "b", "r1", "a"),
            WireConnection("w3", "r1", "b", "psu", "neg")
        )
        val res = solver.solve(comps, wires)
        assertTrue("f1" in res.newlyBlownIds)
    }

    @Test
    fun breadboardPowerRailsConductInternally() {
        val solver = CircuitSolver()
        val comps = listOf(
            CircuitComponent("b1", ComponentType.BATTERY_9V, "B1", 0f, 0f, voltage = 9.0, resistance = 0.5),
            CircuitComponent("bb1", ComponentType.BREADBOARD, "BB1", 200f, 0f),
            CircuitComponent("r1", ComponentType.RESISTOR, "R1", 200f, -150f, resistance = 100.0)
        )
        // Connect battery at left edge (tp0, tn0) and resistor at right edge (tp5, tn5) via internal copper rails
        val wires = listOf(
            WireConnection("w1", "b1", "pos", "bb1", "tp0"),
            WireConnection("w2", "b1", "neg", "bb1", "tn0"),
            WireConnection("w3", "bb1", "tp5", "r1", "a"),
            WireConnection("w4", "r1", "b", "bb1", "tn5")
        )
        val res = solver.solve(comps, wires)
        val i = abs(res.componentTelemetry["r1"]!!.currentA)
        assertEquals(0.089, i, 0.005)
        assertFalse(res.hasShortCircuit)
    }
}
