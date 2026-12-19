package com.example.engine

import com.example.model.CircuitComponent
import com.example.model.ComponentTelemetry
import com.example.model.ComponentType
import com.example.model.MultimeterMode
import com.example.model.SimulationResult
import com.example.model.TerminalRef
import com.example.model.WireConnection
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Real-time Modified Nodal Analysis (MNA) circuit solver supporting:
 * - Multiple DC voltage sources with realistic internal resistance
 * - Resistors, 3-terminal potentiometers, switches, push buttons, fuses
 * - Non-linear diodes & LEDs (iterative piecewise-linear model)
 * - Incandescent filament bulbs with thermal resistance & burnout detection
 * - Brushed DC motors & piezo buzzers
 * - Electrolytic capacitors via Backward Euler transient stepping
 * - Ammeters, voltmeters, and multi-mode digital multimeters (V / mA / Ω)
 * - Copper jumper wires (0.01 Ω) for accurate per-wire current readouts
 */
class CircuitSolver {
    private val capacitorStates = mutableMapOf<String, Double>() // componentId -> voltage across cap (V_pos - V_neg)

    companion object {
        private const val WIRE_RESISTANCE = 0.01
        private const val SWITCH_CLOSED_R = 0.02
        private const val SWITCH_OPEN_R = 1e8
        private const val AMMETER_SHUNT_R = 0.05
        private const val VOLTMETER_R = 1e7
        private const val G_MIN = 1e-11
        private const val MAX_NONLINEAR_ITERS = 16
        private const val DIODE_ON_R = 2.0
        private const val LED_ON_R = 6.0
        private const val DIODE_VF = 0.68
        private const val OHMMETER_TEST_V = 1.0
        private const val OHMMETER_SERIES_R = 1000.0
    }

    fun resetTransients() {
        capacitorStates.clear()
    }

    fun solve(
        components: List<CircuitComponent>,
        wires: List<WireConnection>,
        dtSeconds: Double = 0.033,
        isRunning: Boolean = true
    ): SimulationResult {
        if (components.isEmpty()) return SimulationResult()

        // Drop stale capacitor states
        val compIds = components.mapTo(mutableSetOf()) { it.id }
        capacitorStates.keys.retainAll(compIds)

        // Build unique list of terminal nodes
        val nodeIndexMap = mutableMapOf<TerminalRef, Int>()
        val nodeList = mutableListOf<TerminalRef>()
        components.forEach { comp ->
            comp.type.terminalDefs.forEach { t ->
                val ref = TerminalRef(comp.id, t.id)
                if (ref !in nodeIndexMap) {
                    nodeIndexMap[ref] = nodeList.size
                    nodeList.add(ref)
                }
            }
        }

        val numNodes = nodeList.size
        if (numNodes == 0) return SimulationResult()

        // Reference (0V) node selection: prefer GROUND component, else negative terminal of first source, else 0
        val refNodeIndex = run {
            val gnd = components.firstOrNull { it.type == ComponentType.GROUND }
            if (gnd != null) {
                nodeIndexMap[TerminalRef(gnd.id, "gnd")] ?: 0
            } else {
                val src = components.firstOrNull {
                    it.type == ComponentType.POWER_SUPPLY ||
                        it.type == ComponentType.BATTERY_9V ||
                        it.type == ComponentType.BATTERY_AA
                }
                if (src != null) {
                    nodeIndexMap[TerminalRef(src.id, "neg")] ?: 0
                } else 0
            }
        }

        // Track piecewise-linear conduction states for diodes/LEDs across iterations
        val diodeConducting = mutableMapOf<String, Boolean>()
        val bulbResistance = mutableMapOf<String, Double>()
        components.forEach { comp ->
            if (comp.type == ComponentType.DIODE || comp.type == ComponentType.LED) {
                diodeConducting[comp.id] = false
            }
            if (comp.type == ComponentType.BULB) {
                // Cold filament starts at 40% of rated resistance
                bulbResistance[comp.id] = max(2.0, comp.resistance * 0.45)
            }
        }

        val effectiveDt = dtSeconds.coerceIn(0.005, 0.1)
        var voltages = DoubleArray(numNodes)
        var converged = true

        // Iterative solve for non-linear diodes, LEDs, and incandescent bulb filaments
        for (iter in 0 until MAX_NONLINEAR_ITERS) {
            val mna = assembleAndSolve(
                numNodes = numNodes,
                refNodeIndex = refNodeIndex,
                nodeIndexMap = nodeIndexMap,
                components = components,
                wires = wires,
                diodeConducting = diodeConducting,
                bulbResistance = bulbResistance,
                dtSeconds = effectiveDt,
                isRunning = isRunning
            ) ?: run {
                converged = false
                break
            }

            voltages = mna

            var stateChanged = false
            for (comp in components) {
                when (comp.type) {
                    ComponentType.DIODE, ComponentType.LED -> {
                        val va = voltages[nodeIndexMap[TerminalRef(comp.id, "anode")] ?: continue]
                        val vk = voltages[nodeIndexMap[TerminalRef(comp.id, "cathode")] ?: continue]
                        val vf = if (comp.type == ComponentType.LED) comp.ledColor.forwardVoltage else DIODE_VF
                        val wasOn = diodeConducting[comp.id] == true
                        val nowOn = if (wasOn) {
                            // Stay on unless reverse biased below Vf - hysteresis
                            (va - vk) > (vf - 0.03)
                        } else {
                            (va - vk) >= vf
                        }
                        if (nowOn != wasOn) {
                            diodeConducting[comp.id] = nowOn
                            stateChanged = true
                        }
                    }
                    ComponentType.BULB -> {
                        val va = voltages[nodeIndexMap[TerminalRef(comp.id, "a")] ?: continue]
                        val vb = voltages[nodeIndexMap[TerminalRef(comp.id, "b")] ?: continue]
                        val vDrop = abs(va - vb)
                        val oldR = bulbResistance[comp.id] ?: comp.resistance
                        val power = (vDrop * vDrop) / max(1.0, oldR)
                        val heatRatio = (power / max(0.5, comp.ratedPowerW)).coerceIn(0.0, 2.0)
                        // Tungsten resistance rises smoothly with temperature
                        val targetR = comp.resistance * (0.45 + 0.55 * sqrt(heatRatio))
                        val nextR = oldR + (targetR - oldR) * 0.4
                        if (abs(nextR - oldR) > 0.25) {
                            bulbResistance[comp.id] = nextR
                            stateChanged = true
                        }
                    }
                    else -> Unit
                }
            }
            if (!stateChanged && iter >= 1) break
        }

        // Update capacitor voltages after convergence
        if (isRunning) {
            components.filter { it.type == ComponentType.CAPACITOR }.forEach { cap ->
                val vp = voltages[nodeIndexMap[TerminalRef(cap.id, "pos")] ?: return@forEach]
                val vn = voltages[nodeIndexMap[TerminalRef(cap.id, "neg")] ?: return@forEach]
                capacitorStates[cap.id] = vp - vn
            }
        }

        // Compute telemetry for every component & wire
        val nodeVoltagesMap = HashMap<TerminalRef, Double>(nodeList.size)
        nodeList.forEachIndexed { idx, ref -> nodeVoltagesMap[ref] = voltages[idx] }

        val wireCurrents = HashMap<String, Double>(wires.size)
        wires.forEach { w ->
            val iFrom = nodeIndexMap[TerminalRef(w.fromComponentId, w.fromTerminalId)] ?: return@forEach
            val iTo = nodeIndexMap[TerminalRef(w.toComponentId, w.toTerminalId)] ?: return@forEach
            val current = (voltages[iFrom] - voltages[iTo]) / WIRE_RESISTANCE
            wireCurrents[w.id] = if (abs(current) < 1e-6) 0.0 else current
        }

        val telemetryMap = HashMap<String, ComponentTelemetry>(components.size)
        val newlyBlown = mutableSetOf<String>()
        var hasShort = false
        var shortMessage: String? = null
        var totalPower = 0.0
        var maxSourceCurrent = 0.0

        for (comp in components) {
            val t = computeComponentTelemetry(
                comp = comp,
                voltages = voltages,
                nodeIndexMap = nodeIndexMap,
                diodeConducting = diodeConducting,
                bulbResistance = bulbResistance,
                dtSeconds = effectiveDt,
                isRunning = isRunning
            )
            telemetryMap[comp.id] = t
            if (t.isShorted) {
                hasShort = true
                if (shortMessage == null) shortMessage = t.statusText
            }
            if (t.isBlown && !comp.blown) {
                newlyBlown.add(comp.id)
            }
            when (comp.type) {
                ComponentType.BATTERY_9V, ComponentType.BATTERY_AA, ComponentType.POWER_SUPPLY -> {
                    totalPower += abs(t.powerW)
                    maxSourceCurrent = max(maxSourceCurrent, abs(t.currentA))
                }
                else -> Unit
            }
        }

        return SimulationResult(
            nodeVoltages = nodeVoltagesMap,
            componentTelemetry = telemetryMap,
            wireCurrents = wireCurrents,
            hasShortCircuit = hasShort,
            shortWarning = shortMessage,
            newlyBlownIds = newlyBlown,
            totalPowerW = totalPower,
            activeCurrentA = maxSourceCurrent,
            isConverged = converged
        )
    }

    private fun assembleAndSolve(
        numNodes: Int,
        refNodeIndex: Int,
        nodeIndexMap: Map<TerminalRef, Int>,
        components: List<CircuitComponent>,
        wires: List<WireConnection>,
        diodeConducting: Map<String, Boolean>,
        bulbResistance: Map<String, Double>,
        dtSeconds: Double,
        isRunning: Boolean
    ): DoubleArray? {
        // Matrix indices exclude refNodeIndex
        val mapToMat = IntArray(numNodes) { -1 }
        var dim = 0
        for (i in 0 until numNodes) {
            if (i != refNodeIndex) {
                mapToMat[i] = dim++
            }
        }
        if (dim == 0) return DoubleArray(numNodes)

        val g = Array(dim) { DoubleArray(dim) }
        val rhs = DoubleArray(dim)

        fun stampConductance(n1: Int, n2: Int, conductance: Double) {
            if (n1 == n2 || conductance <= 0.0) return
            val m1 = mapToMat[n1]
            val m2 = mapToMat[n2]
            if (m1 >= 0) g[m1][m1] += conductance
            if (m2 >= 0) g[m2][m2] += conductance
            if (m1 >= 0 && m2 >= 0) {
                g[m1][m2] -= conductance
                g[m2][m1] -= conductance
            }
        }

        fun stampCurrentSource(fromNode: Int, toNode: Int, currentAmps: Double) {
            // Current leaves fromNode and enters toNode
            val mFrom = mapToMat[fromNode]
            val mTo = mapToMat[toNode]
            if (mFrom >= 0) rhs[mFrom] -= currentAmps
            if (mTo >= 0) rhs[mTo] += currentAmps
        }

        fun stampNortonVoltageSource(posNode: Int, negNode: Int, voltage: Double, internalR: Double) {
            val rSafe = max(0.02, internalR)
            val cond = 1.0 / rSafe
            stampConductance(posNode, negNode, cond)
            stampCurrentSource(negNode, posNode, voltage * cond)
        }

        // Tiny leakage conductance from every node to ground to prevent floating singular matrices
        for (i in 0 until dim) {
            g[i][i] += G_MIN
        }

        // Stamp copper jumper wires
        wires.forEach { w ->
            val n1 = nodeIndexMap[TerminalRef(w.fromComponentId, w.fromTerminalId)] ?: return@forEach
            val n2 = nodeIndexMap[TerminalRef(w.toComponentId, w.toTerminalId)] ?: return@forEach
            stampConductance(n1, n2, 1.0 / WIRE_RESISTANCE)
        }

        // Stamp components
        for (comp in components) {
            fun idx(tid: String): Int? = nodeIndexMap[TerminalRef(comp.id, tid)]
            when (comp.type) {
                ComponentType.GROUND -> {
                    val ng = idx("gnd") ?: continue
                    val mg = mapToMat[ng]
                    if (mg >= 0) g[mg][mg] += 1e6
                }

                ComponentType.BATTERY_9V, ComponentType.BATTERY_AA, ComponentType.POWER_SUPPLY -> {
                    val np = idx("pos") ?: continue
                    val nn = idx("neg") ?: continue
                    val rInt = max(0.05, comp.resistance)
                    stampNortonVoltageSource(np, nn, comp.voltage, rInt)
                }

                ComponentType.RESISTOR -> {
                    val na = idx("a") ?: continue
                    val nb = idx("b") ?: continue
                    stampConductance(na, nb, 1.0 / max(0.1, comp.resistance))
                }

                ComponentType.POTENTIOMETER -> {
                    val na = idx("a") ?: continue
                    val nw = idx("w") ?: continue
                    val nb = idx("b") ?: continue
                    val totalR = max(10.0, comp.resistance)
                    val ratio = comp.potPosition.coerceIn(0.01f, 0.99f).toDouble()
                    val rAW = max(0.5, totalR * ratio)
                    val rWB = max(0.5, totalR * (1.0 - ratio))
                    stampConductance(na, nw, 1.0 / rAW)
                    stampConductance(nw, nb, 1.0 / rWB)
                }

                ComponentType.SWITCH, ComponentType.PUSH_BUTTON -> {
                    val na = idx("a") ?: continue
                    val nb = idx("b") ?: continue
                    val r = if (comp.switchClosed) SWITCH_CLOSED_R else SWITCH_OPEN_R
                    stampConductance(na, nb, 1.0 / r)
                }

                ComponentType.FUSE -> {
                    val na = idx("a") ?: continue
                    val nb = idx("b") ?: continue
                    val r = if (comp.blown) SWITCH_OPEN_R else 0.04
                    stampConductance(na, nb, 1.0 / r)
                }

                ComponentType.CAPACITOR -> {
                    val np = idx("pos") ?: continue
                    val nn = idx("neg") ?: continue
                    val capFarads = max(1e-7, comp.capacitanceUf * 1e-6)
                    val vPrev = capacitorStates[comp.id] ?: 0.0
                    if (isRunning) {
                        val gEq = capFarads / dtSeconds
                        val iEq = gEq * vPrev
                        stampConductance(np, nn, gEq)
                        stampCurrentSource(nn, np, iEq)
                    } else {
                        // Hold steady open-circuit when paused
                        stampConductance(np, nn, 1.0 / 1e6)
                    }
                }

                ComponentType.BREADBOARD -> {
                    // Internal horizontal copper bus strips along all 4 power rails
                    val railPrefixes = listOf("tp", "tn", "bn", "bp")
                    for (prefix in railPrefixes) {
                        for (i in 0 until 5) {
                            val n1 = idx("$prefix$i") ?: continue
                            val n2 = idx("$prefix${i + 1}") ?: continue
                            stampConductance(n1, n2, 1.0 / WIRE_RESISTANCE)
                        }
                    }
                }

                ComponentType.BULB -> {
                    val na = idx("a") ?: continue
                    val nb = idx("b") ?: continue
                    val r = if (comp.blown) SWITCH_OPEN_R else (bulbResistance[comp.id] ?: comp.resistance)
                    stampConductance(na, nb, 1.0 / max(1.0, r))
                }

                ComponentType.DC_MOTOR, ComponentType.BUZZER -> {
                    val np = idx("pos") ?: continue
                    val nn = idx("neg") ?: continue
                    stampConductance(np, nn, 1.0 / max(1.0, comp.resistance))
                }

                ComponentType.DIODE, ComponentType.LED -> {
                    val na = idx("anode") ?: continue
                    val nk = idx("cathode") ?: continue
                    if (comp.blown) {
                        stampConductance(na, nk, 1.0 / SWITCH_OPEN_R)
                    } else if (diodeConducting[comp.id] == true) {
                        val vf = if (comp.type == ComponentType.LED) comp.ledColor.forwardVoltage else DIODE_VF
                        val rOn = if (comp.type == ComponentType.LED) LED_ON_R else DIODE_ON_R
                        stampNortonVoltageSource(na, nk, vf, rOn)
                    } else {
                        // Reverse / sub-threshold leakage
                        stampConductance(na, nk, 1.0 / 1e7)
                    }
                }

                ComponentType.AMMETER -> {
                    val np = idx("pos") ?: continue
                    val nn = idx("neg") ?: continue
                    stampConductance(np, nn, 1.0 / AMMETER_SHUNT_R)
                }

                ComponentType.VOLTMETER -> {
                    val np = idx("pos") ?: continue
                    val nn = idx("neg") ?: continue
                    stampConductance(np, nn, 1.0 / VOLTMETER_R)
                }

                ComponentType.MULTIMETER -> {
                    val np = idx("pos") ?: continue
                    val nn = idx("neg") ?: continue
                    when (comp.meterMode) {
                        MultimeterMode.VOLTS -> stampConductance(np, nn, 1.0 / VOLTMETER_R)
                        MultimeterMode.AMPS -> stampConductance(np, nn, 1.0 / AMMETER_SHUNT_R)
                        MultimeterMode.OHMS -> {
                            // Inject small test voltage via 1kΩ series resistor for live resistance readout
                            stampNortonVoltageSource(np, nn, OHMMETER_TEST_V, OHMMETER_SERIES_R)
                        }
                    }
                }
            }
        }

        val solved = gaussianElimination(g, rhs) ?: return null
        val fullVoltages = DoubleArray(numNodes)
        for (i in 0 until numNodes) {
            val m = mapToMat[i]
            fullVoltages[i] = if (m >= 0) solved[m] else 0.0
        }
        return fullVoltages
    }

    private fun computeComponentTelemetry(
        comp: CircuitComponent,
        voltages: DoubleArray,
        nodeIndexMap: Map<TerminalRef, Int>,
        diodeConducting: Map<String, Boolean>,
        bulbResistance: Map<String, Double>,
        dtSeconds: Double,
        isRunning: Boolean
    ): ComponentTelemetry {
        fun v(tid: String): Double {
            val i = nodeIndexMap[TerminalRef(comp.id, tid)] ?: return 0.0
            return voltages[i]
        }

        return when (comp.type) {
            ComponentType.GROUND -> ComponentTelemetry(statusText = "0.00 V Reference")

            ComponentType.BATTERY_9V, ComponentType.BATTERY_AA, ComponentType.POWER_SUPPLY -> {
                val vd = v("pos") - v("neg")
                val rInt = max(0.05, comp.resistance)
                val current = (comp.voltage - vd) / rInt
                val power = comp.voltage * abs(current)
                val shortThresh = if (comp.type == ComponentType.POWER_SUPPLY) 6.0 else 4.5
                val shorted = abs(current) > shortThresh || (comp.voltage > 1.0 && abs(vd) < comp.voltage * 0.25)
                val status = when {
                    shorted -> "SHORT CIRCUIT on ${comp.label}!"
                    abs(current) > 0.001 -> "Supplying ${String.format("%.2f", vd)} V"
                    else -> "Open circuit"
                }
                ComponentTelemetry(
                    voltageDrop = vd,
                    currentA = current,
                    powerW = power,
                    isShorted = shorted,
                    isOverloaded = shorted,
                    statusText = status
                )
            }

            ComponentType.RESISTOR -> {
                val vd = v("a") - v("b")
                val r = max(0.1, comp.resistance)
                val i = vd / r
                val p = abs(vd * i)
                val overloaded = p > comp.ratedPowerW * 1.5
                ComponentTelemetry(
                    voltageDrop = vd,
                    currentA = i,
                    powerW = p,
                    isOverloaded = overloaded,
                    statusText = if (overloaded) "Overheating (${String.format("%.2f", p)} W)" else "Normal"
                )
            }

            ComponentType.POTENTIOMETER -> {
                val va = v("a")
                val vw = v("w")
                val vb = v("b")
                val totalR = max(10.0, comp.resistance)
                val ratio = comp.potPosition.coerceIn(0.01f, 0.99f).toDouble()
                val rAW = max(0.5, totalR * ratio)
                val rWB = max(0.5, totalR * (1.0 - ratio))
                val i1 = (va - vw) / rAW
                val i2 = (vw - vb) / rWB
                val vd = va - vb
                val iAvg = (i1 + i2) / 2.0
                val p = abs((va - vw) * i1) + abs((vw - vb) * i2)
                ComponentTelemetry(
                    voltageDrop = vd,
                    currentA = iAvg,
                    powerW = p,
                    statusText = "Wiper ${(comp.potPosition * 100).toInt()}%"
                )
            }

            ComponentType.SWITCH, ComponentType.PUSH_BUTTON -> {
                val vd = v("a") - v("b")
                val r = if (comp.switchClosed) SWITCH_CLOSED_R else SWITCH_OPEN_R
                val i = vd / r
                ComponentTelemetry(
                    voltageDrop = vd,
                    currentA = i,
                    powerW = abs(vd * i),
                    statusText = if (comp.switchClosed) "Closed (ON)" else "Open (OFF)"
                )
            }

            ComponentType.FUSE -> {
                val vd = v("a") - v("b")
                val r = if (comp.blown) SWITCH_OPEN_R else 0.04
                val i = vd / r
                val willBlow = !comp.blown && abs(i) > comp.ratedCurrentA * 1.15 && isRunning
                ComponentTelemetry(
                    voltageDrop = vd,
                    currentA = if (comp.blown) 0.0 else i,
                    powerW = abs(vd * i),
                    isBlown = comp.blown || willBlow,
                    isOverloaded = comp.blown || willBlow,
                    statusText = if (comp.blown || willBlow) "BLOWN! Tap to replace" else "Intact (${comp.ratedCurrentA} A)"
                )
            }

            ComponentType.CAPACITOR -> {
                val vd = capacitorStates[comp.id] ?: (v("pos") - v("neg"))
                val nodeV = v("pos") - v("neg")
                val capFarads = max(1e-7, comp.capacitanceUf * 1e-6)
                val i = (nodeV - vd) * (capFarads / dtSeconds)
                val pct = (abs(vd) / 12.0).coerceIn(0.0, 1.0)
                ComponentTelemetry(
                    voltageDrop = nodeV,
                    currentA = if (isRunning) i else 0.0,
                    powerW = abs(nodeV * i),
                    capacitorVoltage = vd,
                    brightness = pct.toFloat(),
                    statusText = "Charge: ${String.format("%.2f", vd)} V"
                )
            }

            ComponentType.BREADBOARD -> {
                val topRailDiff = v("tp0") - v("tn0")
                val botRailDiff = v("bp0") - v("bn0")
                val railV = if (abs(topRailDiff) >= abs(botRailDiff)) topRailDiff else botRailDiff
                ComponentTelemetry(
                    voltageDrop = railV,
                    statusText = "Top rail: ${String.format("%.2f", topRailDiff)} V · Bot rail: ${String.format("%.2f", botRailDiff)} V"
                )
            }

            ComponentType.BULB -> {
                val vd = v("a") - v("b")
                val r = if (comp.blown) SWITCH_OPEN_R else (bulbResistance[comp.id] ?: comp.resistance)
                val i = vd / max(1.0, r)
                val p = abs(vd * i)
                val ratio = (p / max(0.5, comp.ratedPowerW)).coerceIn(0.0, 2.5)
                val bright = if (comp.blown) 0f else (1.0 - exp(-ratio * 1.8)).toFloat().coerceIn(0f, 1f)
                val overloaded = p > comp.ratedPowerW * 2.1
                val blownNow = comp.blown || (isRunning && p > comp.ratedPowerW * 3.8)
                ComponentTelemetry(
                    voltageDrop = vd,
                    currentA = if (blownNow) 0.0 else i,
                    powerW = p,
                    brightness = if (blownNow) 0f else bright,
                    isOverloaded = overloaded,
                    isBlown = blownNow,
                    statusText = when {
                        blownNow -> "Burned out! Tap to replace"
                        overloaded -> "Overpowered! Dimming needed"
                        bright > 0.1f -> "Lit (${(bright * 100).toInt()}%)"
                        else -> "Off"
                    }
                )
            }

            ComponentType.LED -> {
                val vd = v("anode") - v("cathode")
                val on = diodeConducting[comp.id] == true && !comp.blown
                val i = if (on) max(0.0, (vd - comp.ledColor.forwardVoltage) / LED_ON_R) else 0.0
                val p = abs(vd * i)
                val overcurrent = i > 0.032 // > 32mA typical LED warning
                val blownNow = comp.blown || (isRunning && i > 0.12) // > 120mA pops LED without resistor!
                val bright = if (blownNow) 0f else (i / 0.020).coerceIn(0.0, 1.0).toFloat()
                ComponentTelemetry(
                    voltageDrop = vd,
                    currentA = if (blownNow) 0.0 else i,
                    powerW = p,
                    brightness = bright,
                    isOverloaded = overcurrent,
                    isBlown = blownNow,
                    statusText = when {
                        blownNow -> "LED burned out! Add a resistor"
                        overcurrent -> "Overcurrent! (>30mA)"
                        on -> "Forward biased (${String.format("%.1f", i * 1000)} mA)"
                        vd < -0.5 -> "Reverse biased (blocked)"
                        else -> "Below Vf (${comp.ledColor.forwardVoltage} V)"
                    }
                )
            }

            ComponentType.DIODE -> {
                val vd = v("anode") - v("cathode")
                val on = diodeConducting[comp.id] == true
                val i = if (on) max(0.0, (vd - DIODE_VF) / DIODE_ON_R) else 0.0
                ComponentTelemetry(
                    voltageDrop = vd,
                    currentA = i,
                    powerW = abs(vd * i),
                    statusText = when {
                        on -> "Conducting (Vf ≈ 0.7V)"
                        vd < -0.2 -> "Blocking (reverse biased)"
                        else -> "Off"
                    }
                )
            }

            ComponentType.DC_MOTOR -> {
                val vd = v("pos") - v("neg")
                val i = vd / max(1.0, comp.resistance)
                val p = abs(vd * i)
                val speed = (i / 0.5).coerceIn(-1.5, 1.5).toFloat()
                ComponentTelemetry(
                    voltageDrop = vd,
                    currentA = i,
                    powerW = p,
                    motorSpeed = speed,
                    brightness = abs(speed).coerceIn(0f, 1f),
                    statusText = when {
                        abs(i) < 0.015 -> "Stopped"
                        i > 0 -> "Spinning CW (${(abs(speed) * 100).toInt()}%)"
                        else -> "Spinning CCW (${(abs(speed) * 100).toInt()}%)"
                    }
                )
            }

            ComponentType.BUZZER -> {
                val vd = v("pos") - v("neg")
                val i = vd / max(1.0, comp.resistance)
                val p = abs(vd * i)
                val active = vd > 1.8 // Active buzzer triggers forward voltage > 1.8V
                ComponentTelemetry(
                    voltageDrop = vd,
                    currentA = i,
                    powerW = p,
                    brightness = if (active) (vd / 9.0).coerceIn(0.2, 1.0).toFloat() else 0f,
                    statusText = if (active) "Sounding tone!" else "Silent"
                )
            }

            ComponentType.AMMETER -> {
                val vd = v("pos") - v("neg")
                val i = vd / AMMETER_SHUNT_R
                ComponentTelemetry(
                    voltageDrop = vd,
                    currentA = i,
                    powerW = abs(vd * i),
                    statusText = "Current: ${String.format("%.3f", i)} A"
                )
            }

            ComponentType.VOLTMETER -> {
                val vd = v("pos") - v("neg")
                val i = vd / VOLTMETER_R
                ComponentTelemetry(
                    voltageDrop = vd,
                    currentA = i,
                    powerW = abs(vd * i),
                    statusText = "Voltage: ${String.format("%.2f", vd)} V"
                )
            }

            ComponentType.MULTIMETER -> {
                val vd = v("pos") - v("neg")
                when (comp.meterMode) {
                    MultimeterMode.VOLTS -> ComponentTelemetry(
                        voltageDrop = vd,
                        currentA = vd / VOLTMETER_R,
                        statusText = "DC Voltage mode"
                    )
                    MultimeterMode.AMPS -> {
                        val i = vd / AMMETER_SHUNT_R
                        ComponentTelemetry(
                            voltageDrop = vd,
                            currentA = i,
                            statusText = "DC Current mode"
                        )
                    }
                    MultimeterMode.OHMS -> {
                        val ratio = vd / OHMMETER_TEST_V
                        val rx = if (ratio > 0.996 || ratio < 0.0) {
                            null // Open loop
                        } else {
                            (OHMMETER_SERIES_R * (ratio / (1.0 - ratio))).coerceAtLeast(0.0)
                        }
                        ComponentTelemetry(
                            voltageDrop = vd,
                            currentA = (OHMMETER_TEST_V - vd) / OHMMETER_SERIES_R,
                            ohmmeterReading = rx,
                            statusText = if (rx == null) "Resistance: OL" else "Resistance: ${String.format("%.1f", rx)} Ω"
                        )
                    }
                }
            }
        }
    }

    /** Gaussian elimination with partial pivoting for linear system A * x = b. */
    private fun gaussianElimination(a: Array<DoubleArray>, b: DoubleArray): DoubleArray? {
        val n = b.size
        val mat = Array(n) { r -> DoubleArray(n + 1) { c -> if (c < n) a[r][c] else b[r] } }

        for (col in 0 until n) {
            var pivotRow = col
            var maxAbs = abs(mat[col][col])
            for (r in col + 1 until n) {
                val v = abs(mat[r][col])
                if (v > maxAbs) {
                    maxAbs = v
                    pivotRow = r
                }
            }
            if (maxAbs < 1e-18 || maxAbs.isNaN()) continue
            if (pivotRow != col) {
                val tmp = mat[col]
                mat[col] = mat[pivotRow]
                mat[pivotRow] = tmp
            }
            val pivot = mat[col][col]
            for (r in col + 1 until n) {
                val factor = mat[r][col] / pivot
                if (factor == 0.0) continue
                mat[r][col] = 0.0
                for (c in col + 1..n) {
                    mat[r][c] -= factor * mat[col][c]
                }
            }
        }

        val x = DoubleArray(n)
        for (r in n - 1 downTo 0) {
            var sum = mat[r][n]
            for (c in r + 1 until n) {
                sum -= mat[r][c] * x[c]
            }
            val diag = mat[r][r]
            x[r] = if (abs(diag) < 1e-18) 0.0 else sum / diag
            if (x[r].isNaN() || x[r].isInfinite()) return null
        }
        return x
    }
}
