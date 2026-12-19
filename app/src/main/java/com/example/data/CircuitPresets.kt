package com.example.data

import com.example.model.CircuitBlueprint
import com.example.model.CircuitComponent
import com.example.model.ComponentType
import com.example.model.LedColor
import com.example.model.MultimeterMode
import com.example.model.WireColor
import com.example.model.WireConnection

enum class CircuitTopic(val title: String, val shortTitle: String, val subtitle: String) {
    BASICS("Basics & Ohm's Law", "Ohm's Law", "Closed loops, current, voltage & resistance fundamentals"),
    SERIES_PARALLEL("Series & Parallel", "Series/Parallel", "How voltage and current split across multiple loads"),
    SEMICONDUCTORS("LEDs & Diodes", "Semiconductors", "Current limiting, forward drop & polarity protection"),
    ANALOG_RC("Analog & Capacitors", "Analog & RC", "Voltage dividers, potentiometers & RC charging curves"),
    POWER_PROTECTION("Power & Protection", "Power & Loads", "Fuses, DC motors, buzzers & practical load wiring")
}

enum class LabDifficulty(val label: String) {
    BEGINNER("Beginner"),
    INTERMEDIATE("Intermediate"),
    ADVANCED("Advanced")
}

data class CircuitPreset(
    val id: String,
    val title: String,
    val subtitle: String,
    val badge: String,
    val topic: CircuitTopic,
    val difficulty: LabDifficulty,
    val formula: String,
    val designGoal: String,
    val wiringSteps: List<String>,
    val targetComponentId: String?, // Component that must be energized to mark goal met
    val blueprint: CircuitBlueprint
) {
    /** Returns the same components laid out cleanly WITHOUT wires so the user can design it hands-on. */
    fun unwiredBlueprint(): CircuitBlueprint = blueprint.copy(
        name = "${blueprint.name} (Lab)",
        wires = emptyList()
    )
}

object CircuitPresets {
    val all: List<CircuitPreset> = listOf(
        // === BASICS & OHM'S LAW ===
        CircuitPreset(
            id = "preset_bulb_switch",
            title = "Simple Bulb & Switch",
            subtitle = "9V battery, knife switch, glowing bulb with ammeter & voltmeter",
            badge = "Basics",
            topic = CircuitTopic.BASICS,
            difficulty = LabDifficulty.BEGINNER,
            formula = "I = V / R",
            designGoal = "Wire a closed loop through SW1, A1, and L1, then place V1 across L1.",
            wiringSteps = listOf(
                "Connect B1 (+) → SW1 (1) and SW1 (2) → A1 (+)",
                "Connect A1 (−) → L1 (2) and L1 (1) → B1 (−)",
                "Connect V1 (+) and V1 (−) across L1 to measure bulb voltage"
            ),
            targetComponentId = "l1",
            blueprint = CircuitBlueprint(
                name = "Simple Bulb & Switch",
                description = "A classic practical DC loop. Tap the brass switch to turn the bulb on/off and observe current & voltage.",
                components = listOf(
                    CircuitComponent("b1", ComponentType.BATTERY_9V, "B1", x = 144f, y = 432f, voltage = 9.0),
                    CircuitComponent("sw1", ComponentType.SWITCH, "SW1", x = 336f, y = 240f, switchClosed = true),
                    CircuitComponent("a1", ComponentType.AMMETER, "A1", x = 528f, y = 240f),
                    CircuitComponent("l1", ComponentType.BULB, "L1", x = 528f, y = 432f, resistance = 24.0, ratedPowerW = 5.0),
                    CircuitComponent("v1", ComponentType.VOLTMETER, "V1", x = 528f, y = 600f),
                    CircuitComponent("g1", ComponentType.GROUND, "GND", x = 240f, y = 600f)
                ),
                wires = listOf(
                    WireConnection("w1", "b1", "pos", "sw1", "a", WireColor.RED),
                    WireConnection("w2", "sw1", "b", "a1", "pos", WireColor.RED),
                    WireConnection("w3", "a1", "neg", "l1", "b", WireColor.ORANGE),
                    WireConnection("w4", "l1", "a", "b1", "neg", WireColor.BLACK),
                    WireConnection("w5", "l1", "b", "v1", "pos", WireColor.YELLOW),
                    WireConnection("w6", "l1", "a", "v1", "neg", WireColor.BLUE),
                    WireConnection("w7", "b1", "neg", "g1", "gnd", WireColor.BLACK)
                )
            )
        ),
        CircuitPreset(
            id = "preset_breadboard_led",
            title = "Breadboard LED Circuit",
            subtitle = "Power a white solderless breadboard's +/− rails to light an LED",
            badge = "Breadboard",
            topic = CircuitTopic.BASICS,
            difficulty = LabDifficulty.BEGINNER,
            formula = "I = (Vs − Vf) / R",
            designGoal = "Feed B1 into the breadboard's top + and − power rails, then wire R1 and D1 off the rails.",
            wiringSteps = listOf(
                "Connect B1 (+) → BB1 top red rail (+) hole 1, and B1 (−) → top blue rail (−) hole 1",
                "Jump top red rail hole 3 → R1 (1) and R1 (2) → D1 Anode (+)",
                "Return D1 Cathode (−) → top blue rail hole 6 (internally linked to B1 −!)"
            ),
            targetComponentId = "led1",
            blueprint = CircuitBlueprint(
                name = "Breadboard LED Circuit",
                description = "A real solderless breadboard with internally connected + and − power rails feeding a protected LED.",
                components = listOf(
                    CircuitComponent("b1", ComponentType.BATTERY_9V, "B1", x = 120f, y = 408f, voltage = 9.0),
                    CircuitComponent("bb1", ComponentType.BREADBOARD, "BB1", x = 408f, y = 408f),
                    CircuitComponent("r1", ComponentType.RESISTOR, "R1", x = 360f, y = 216f, resistance = 330.0),
                    CircuitComponent("led1", ComponentType.LED, "D1", x = 528f, y = 216f, ledColor = LedColor.GREEN)
                ),
                wires = listOf(
                    WireConnection("w1", "b1", "pos", "bb1", "tp0", WireColor.RED),
                    WireConnection("w2", "b1", "neg", "bb1", "tn0", WireColor.BLACK),
                    WireConnection("w3", "bb1", "tp2", "r1", "a", WireColor.RED),
                    WireConnection("w4", "r1", "b", "led1", "anode", WireColor.ORANGE),
                    WireConnection("w5", "led1", "cathode", "bb1", "tn5", WireColor.BLUE)
                )
            )
        ),
        CircuitPreset(
            id = "preset_ohms_law_lab",
            title = "Ohm's Law Verification",
            subtitle = "Verify V = I × R across a 100Ω resistor with live meters",
            badge = "Lab",
            topic = CircuitTopic.BASICS,
            difficulty = LabDifficulty.BEGINNER,
            formula = "V = I × R",
            designGoal = "Connect PSU1 in series with A1 and R1, and attach V1 in parallel with R1.",
            wiringSteps = listOf(
                "Wire PSU1 (+) → A1 (+) → R1 (1)",
                "Return R1 (2) → PSU1 (−) and connect GND",
                "Place V1 across R1 and adjust PSU1 voltage to verify V/I = 100Ω"
            ),
            targetComponentId = "r1",
            blueprint = CircuitBlueprint(
                name = "Ohm's Law Verification",
                description = "A fundamental physics bench setup showing exact linear proportionality between voltage and current.",
                components = listOf(
                    CircuitComponent("psu1", ComponentType.POWER_SUPPLY, "PSU1", x = 144f, y = 408f, voltage = 10.0),
                    CircuitComponent("a1", ComponentType.AMMETER, "A1", x = 360f, y = 240f),
                    CircuitComponent("r1", ComponentType.RESISTOR, "R1", x = 552f, y = 360f, rotationDeg = 90, resistance = 100.0),
                    CircuitComponent("v1", ComponentType.VOLTMETER, "V1", x = 360f, y = 480f),
                    CircuitComponent("g1", ComponentType.GROUND, "GND", x = 192f, y = 576f)
                ),
                wires = listOf(
                    WireConnection("w1", "psu1", "pos", "a1", "pos", WireColor.RED),
                    WireConnection("w2", "a1", "neg", "r1", "a", WireColor.ORANGE),
                    WireConnection("w3", "r1", "b", "psu1", "neg", WireColor.BLACK),
                    WireConnection("w4", "r1", "a", "v1", "pos", WireColor.YELLOW),
                    WireConnection("w5", "r1", "b", "v1", "neg", WireColor.BLUE),
                    WireConnection("w6", "psu1", "neg", "g1", "gnd", WireColor.BLACK)
                )
            )
        ),

        // === SERIES & PARALLEL ===
        CircuitPreset(
            id = "preset_series_divider",
            title = "Series Resistor Divider",
            subtitle = "Split 12V across two resistors and verify V1 + V2 = 12V",
            badge = "Divider",
            topic = CircuitTopic.SERIES_PARALLEL,
            difficulty = LabDifficulty.BEGINNER,
            formula = "Vout = Vin × R2 / (R1 + R2)",
            designGoal = "Connect R1 and R2 in series across the 12V supply and probe R2 with V1.",
            wiringSteps = listOf(
                "Connect B1 (+) → R1 (1) and R1 (2) → R2 (1)",
                "Connect R2 (2) → B1 (−)",
                "Probe across R2 using V1 to verify voltage division (≈8V)"
            ),
            targetComponentId = "r2",
            blueprint = CircuitBlueprint(
                name = "Series Resistor Divider",
                description = "Two unequal resistors (1kΩ and 2kΩ) divide a 12V source into 4V and 8V.",
                components = listOf(
                    CircuitComponent("b1", ComponentType.BATTERY_9V, "B1", x = 144f, y = 408f, voltage = 12.0),
                    CircuitComponent("r1", ComponentType.RESISTOR, "R1", x = 360f, y = 240f, resistance = 1000.0),
                    CircuitComponent("r2", ComponentType.RESISTOR, "R2", x = 552f, y = 384f, rotationDeg = 90, resistance = 2000.0),
                    CircuitComponent("v1", ComponentType.VOLTMETER, "V_R2", x = 360f, y = 456f),
                    CircuitComponent("g1", ComponentType.GROUND, "GND", x = 192f, y = 576f)
                ),
                wires = listOf(
                    WireConnection("w1", "b1", "pos", "r1", "a", WireColor.RED),
                    WireConnection("w2", "r1", "b", "r2", "a", WireColor.ORANGE),
                    WireConnection("w3", "r2", "b", "b1", "neg", WireColor.BLACK),
                    WireConnection("w4", "r2", "a", "v1", "pos", WireColor.YELLOW),
                    WireConnection("w5", "r2", "b", "v1", "neg", WireColor.BLUE),
                    WireConnection("w6", "b1", "neg", "g1", "gnd", WireColor.BLACK)
                )
            )
        ),
        CircuitPreset(
            id = "preset_parallel_bulbs",
            title = "Parallel Lamps Lab",
            subtitle = "Dual bulbs sharing 9V with branch & total ammeters",
            badge = "Parallel",
            topic = CircuitTopic.SERIES_PARALLEL,
            difficulty = LabDifficulty.INTERMEDIATE,
            formula = "I_total = I₁ + I₂",
            designGoal = "Feed both L1 and L2 in parallel from SW1 and measure total vs branch current.",
            wiringSteps = listOf(
                "Connect B1 (+) → A_TOT (+) → SW1 (1)",
                "Branch SW1 (2) to both L1 (1) and L2 (1)",
                "Return L1 (2) → B1 (−) and L2 (2) → A_L2 (+) → B1 (−)"
            ),
            targetComponentId = "l2",
            blueprint = CircuitBlueprint(
                name = "Parallel Lamps Lab",
                description = "Compare branch currents in a parallel load circuit using two real panel ammeters.",
                components = listOf(
                    CircuitComponent("b1", ComponentType.BATTERY_9V, "B1", x = 120f, y = 408f, voltage = 9.0),
                    CircuitComponent("a1", ComponentType.AMMETER, "A_TOT", x = 312f, y = 216f),
                    CircuitComponent("sw1", ComponentType.SWITCH, "SW1", x = 480f, y = 216f, switchClosed = true),
                    CircuitComponent("l1", ComponentType.BULB, "L1", x = 360f, y = 408f, resistance = 36.0, ratedPowerW = 4.0),
                    CircuitComponent("l2", ComponentType.BULB, "L2", x = 576f, y = 408f, resistance = 72.0, ratedPowerW = 4.0),
                    CircuitComponent("a2", ComponentType.AMMETER, "A_L2", x = 576f, y = 576f)
                ),
                wires = listOf(
                    WireConnection("w1", "b1", "pos", "a1", "pos", WireColor.RED),
                    WireConnection("w2", "a1", "neg", "sw1", "a", WireColor.RED),
                    WireConnection("w3", "sw1", "b", "l1", "a", WireColor.ORANGE),
                    WireConnection("w4", "sw1", "b", "l2", "a", WireColor.YELLOW),
                    WireConnection("w5", "l1", "b", "b1", "neg", WireColor.BLACK),
                    WireConnection("w6", "l2", "b", "a2", "pos", WireColor.BLUE),
                    WireConnection("w7", "a2", "neg", "b1", "neg", WireColor.BLACK)
                )
            )
        ),

        // === SEMICONDUCTORS (LEDs & DIODES) ===
        CircuitPreset(
            id = "preset_led_resistor",
            title = "LED Current Limiter",
            subtitle = "Bench supply, 220Ω resistor, 5mm LED & digital multimeter",
            badge = "LED",
            topic = CircuitTopic.SEMICONDUCTORS,
            difficulty = LabDifficulty.BEGINNER,
            formula = "R = (Vs − Vf) / I",
            designGoal = "Protect green LED D1 in series with R1 so it glows safely (~13mA).",
            wiringSteps = listOf(
                "Connect PSU1 (+) → R1 (1) and R1 (2) → D1 Anode (+)",
                "Connect D1 Cathode (−) → SW1 (2) → SW1 (1) → PSU1 (−)",
                "Attach DMM1 probes across D1 to read its forward voltage"
            ),
            targetComponentId = "led1",
            blueprint = CircuitBlueprint(
                name = "LED Current Limiter",
                description = "Use a 220Ω axial resistor to safely limit LED current from a 5V bench power supply.",
                components = listOf(
                    CircuitComponent("psu1", ComponentType.POWER_SUPPLY, "PSU1", x = 144f, y = 408f, voltage = 5.0),
                    CircuitComponent("r1", ComponentType.RESISTOR, "R1", x = 360f, y = 240f, resistance = 220.0),
                    CircuitComponent("led1", ComponentType.LED, "D1", x = 552f, y = 312f, rotationDeg = 90, ledColor = LedColor.GREEN),
                    CircuitComponent("sw1", ComponentType.SWITCH, "SW1", x = 360f, y = 552f, switchClosed = true),
                    CircuitComponent("dmm1", ComponentType.MULTIMETER, "DMM1", x = 672f, y = 504f, meterMode = MultimeterMode.VOLTS),
                    CircuitComponent("g1", ComponentType.GROUND, "GND", x = 192f, y = 600f)
                ),
                wires = listOf(
                    WireConnection("w1", "psu1", "pos", "r1", "a", WireColor.RED),
                    WireConnection("w2", "r1", "b", "led1", "anode", WireColor.ORANGE),
                    WireConnection("w3", "led1", "cathode", "sw1", "b", WireColor.GREEN),
                    WireConnection("w4", "sw1", "a", "psu1", "neg", WireColor.BLACK),
                    WireConnection("w5", "led1", "anode", "dmm1", "pos", WireColor.YELLOW),
                    WireConnection("w6", "led1", "cathode", "dmm1", "neg", WireColor.BLUE),
                    WireConnection("w7", "psu1", "neg", "g1", "gnd", WireColor.BLACK)
                )
            )
        ),
        CircuitPreset(
            id = "preset_diode_guard",
            title = "Diode Polarity Guard",
            subtitle = "Forward-bias a 1N4007 diode to safely drive a lamp load",
            badge = "Diode",
            topic = CircuitTopic.SEMICONDUCTORS,
            difficulty = LabDifficulty.INTERMEDIATE,
            formula = "Vf ≈ 0.7 V (Si)",
            designGoal = "Connect D1 anode toward B1 (+) so current passes through L1; flip D1 to test blocking.",
            wiringSteps = listOf(
                "Connect B1 (+) → D1 (A) anode",
                "Connect D1 (K) cathode → L1 (1) and L1 (2) → B1 (−)",
                "Attach V1 across D1 to inspect the ~0.7V silicon forward drop"
            ),
            targetComponentId = "l1",
            blueprint = CircuitBlueprint(
                name = "Diode Polarity Guard",
                description = "A silicon rectifier diode allows current in only one direction to protect sensitive loads.",
                components = listOf(
                    CircuitComponent("b1", ComponentType.BATTERY_9V, "B1", x = 144f, y = 408f, voltage = 9.0),
                    CircuitComponent("d1", ComponentType.DIODE, "D1", x = 360f, y = 240f),
                    CircuitComponent("l1", ComponentType.BULB, "L1", x = 552f, y = 408f, resistance = 30.0, ratedPowerW = 5.0),
                    CircuitComponent("v1", ComponentType.VOLTMETER, "V_D1", x = 360f, y = 408f)
                ),
                wires = listOf(
                    WireConnection("w1", "b1", "pos", "d1", "anode", WireColor.RED),
                    WireConnection("w2", "d1", "cathode", "l1", "a", WireColor.ORANGE),
                    WireConnection("w3", "l1", "b", "b1", "neg", WireColor.BLACK),
                    WireConnection("w4", "d1", "anode", "v1", "pos", WireColor.YELLOW),
                    WireConnection("w5", "d1", "cathode", "v1", "neg", WireColor.BLUE)
                )
            )
        ),

        // === ANALOG & CAPACITORS ===
        CircuitPreset(
            id = "preset_pot_dimmer",
            title = "Potentiometer Divider",
            subtitle = "Turn the rotary knob to sweep output voltage on the voltmeter",
            badge = "Analog",
            topic = CircuitTopic.ANALOG_RC,
            difficulty = LabDifficulty.INTERMEDIATE,
            formula = "Vw = Vs × (α)",
            designGoal = "Wire VR1 outer pins across PSU1 and feed the center wiper (W) to V_OUT and the LED.",
            wiringSteps = listOf(
                "Connect PSU1 (+) → VR1 (L) and VR1 (R) → PSU1 (−)",
                "Connect center wiper VR1 (W) → V_OUT (+) and R1 (1)",
                "Complete R1 (2) → D1 (+) → D1 (−) → PSU1 (−)"
            ),
            targetComponentId = "led1",
            blueprint = CircuitBlueprint(
                name = "Potentiometer Divider",
                description = "A 3-terminal rotary potentiometer acting as a real voltage divider feeding a voltmeter and LED.",
                components = listOf(
                    CircuitComponent("psu1", ComponentType.POWER_SUPPLY, "PSU1", x = 144f, y = 408f, voltage = 9.0),
                    CircuitComponent("pot1", ComponentType.POTENTIOMETER, "VR1", x = 384f, y = 264f, resistance = 1000.0, potPosition = 0.65f),
                    CircuitComponent("v1", ComponentType.VOLTMETER, "V_OUT", x = 576f, y = 264f),
                    CircuitComponent("r1", ComponentType.RESISTOR, "R1", x = 384f, y = 480f, resistance = 220.0),
                    CircuitComponent("led1", ComponentType.LED, "D1", x = 576f, y = 480f, ledColor = LedColor.BLUE),
                    CircuitComponent("g1", ComponentType.GROUND, "GND", x = 312f, y = 624f)
                ),
                wires = listOf(
                    WireConnection("w1", "psu1", "pos", "pot1", "a", WireColor.RED),
                    WireConnection("w2", "pot1", "b", "psu1", "neg", WireColor.BLACK),
                    WireConnection("w3", "pot1", "w", "v1", "pos", WireColor.YELLOW),
                    WireConnection("w4", "v1", "neg", "psu1", "neg", WireColor.BLUE),
                    WireConnection("w5", "pot1", "w", "r1", "a", WireColor.ORANGE),
                    WireConnection("w6", "r1", "b", "led1", "anode", WireColor.ORANGE),
                    WireConnection("w7", "led1", "cathode", "psu1", "neg", WireColor.BLACK),
                    WireConnection("w8", "psu1", "neg", "g1", "gnd", WireColor.BLACK)
                )
            )
        ),
        CircuitPreset(
            id = "preset_rc_timer",
            title = "RC Capacitor Charge",
            subtitle = "Watch a 1000µF electrolytic capacitor charge through 1kΩ",
            badge = "Transient",
            topic = CircuitTopic.ANALOG_RC,
            difficulty = LabDifficulty.ADVANCED,
            formula = "τ = R × C",
            designGoal = "Wire SW1 and R1 in series with capacitor C1, and monitor charge voltage with V_CAP.",
            wiringSteps = listOf(
                "Connect B1 (+) → SW1 (1) → SW1 (2) → R1 (1)",
                "Connect R1 (2) → C1 (+) and C1 (−) → B1 (−)",
                "Attach V_CAP across C1 to watch the exponential curve charge to 9V"
            ),
            targetComponentId = "c1",
            blueprint = CircuitBlueprint(
                name = "RC Capacitor Charge",
                description = "Close SW1 to charge the capacitor through R1 and observe its voltage climb smoothly on the voltmeter.",
                components = listOf(
                    CircuitComponent("b1", ComponentType.BATTERY_9V, "B1", x = 144f, y = 408f, voltage = 9.0),
                    CircuitComponent("sw1", ComponentType.SWITCH, "SW1", x = 312f, y = 240f, switchClosed = true),
                    CircuitComponent("r1", ComponentType.RESISTOR, "R1", x = 504f, y = 240f, resistance = 1000.0),
                    CircuitComponent("c1", ComponentType.CAPACITOR, "C1", x = 504f, y = 408f, capacitanceUf = 1000.0),
                    CircuitComponent("v1", ComponentType.VOLTMETER, "V_CAP", x = 504f, y = 576f)
                ),
                wires = listOf(
                    WireConnection("w1", "b1", "pos", "sw1", "a", WireColor.RED),
                    WireConnection("w2", "sw1", "b", "r1", "a", WireColor.ORANGE),
                    WireConnection("w3", "r1", "b", "c1", "pos", WireColor.YELLOW),
                    WireConnection("w4", "c1", "neg", "b1", "neg", WireColor.BLACK),
                    WireConnection("w5", "c1", "pos", "v1", "pos", WireColor.GREEN),
                    WireConnection("w6", "c1", "neg", "v1", "neg", WireColor.BLUE)
                )
            )
        ),

        // === POWER & PROTECTION ===
        CircuitPreset(
            id = "preset_motor_buzzer",
            title = "Motor, Fuse & Buzzer",
            subtitle = "Protected DC motor drive with glass fuse, diode & piezo alert",
            badge = "Power",
            topic = CircuitTopic.POWER_PROTECTION,
            difficulty = LabDifficulty.INTERMEDIATE,
            formula = "P = V × I",
            designGoal = "Route PSU1 (+) through fuse F1 and diode D1 to power motor M1 and buzzer BZ1.",
            wiringSteps = listOf(
                "Connect PSU1 (+) → F1 (1) and F1 (2) → D1 (A)",
                "Feed D1 (K) to both M1 (+) and BZ1 (+)",
                "Return M1 (−) and BZ1 (−) through SW1 back to PSU1 (−)"
            ),
            targetComponentId = "m1",
            blueprint = CircuitBlueprint(
                name = "Motor, Fuse & Buzzer",
                description = "A practical load panel with a 1A glass fuse, 1N4007 polarity diode, spinning DC motor, and buzzer.",
                components = listOf(
                    CircuitComponent("psu1", ComponentType.POWER_SUPPLY, "PSU1", x = 144f, y = 408f, voltage = 9.0),
                    CircuitComponent("f1", ComponentType.FUSE, "F1", x = 336f, y = 216f, ratedCurrentA = 1.0),
                    CircuitComponent("d1", ComponentType.DIODE, "D1", x = 528f, y = 216f),
                    CircuitComponent("m1", ComponentType.DC_MOTOR, "M1", x = 528f, y = 384f, resistance = 18.0),
                    CircuitComponent("bz1", ComponentType.BUZZER, "BZ1", x = 528f, y = 552f, resistance = 180.0),
                    CircuitComponent("sw1", ComponentType.SWITCH, "SW1", x = 312f, y = 552f, switchClosed = true)
                ),
                wires = listOf(
                    WireConnection("w1", "psu1", "pos", "f1", "a", WireColor.RED),
                    WireConnection("w2", "f1", "b", "d1", "anode", WireColor.RED),
                    WireConnection("w3", "d1", "cathode", "m1", "pos", WireColor.ORANGE),
                    WireConnection("w4", "d1", "cathode", "bz1", "pos", WireColor.PURPLE),
                    WireConnection("w5", "m1", "neg", "sw1", "b", WireColor.BLUE),
                    WireConnection("w6", "bz1", "neg", "sw1", "b", WireColor.BLACK),
                    WireConnection("w7", "sw1", "a", "psu1", "neg", WireColor.BLACK)
                )
            )
        ),
        CircuitPreset(
            id = "preset_series_cells",
            title = "Series AA Battery Pack",
            subtitle = "Stack two 1.5V AA cells to boost supply voltage to 3.0V",
            badge = "Cells",
            topic = CircuitTopic.POWER_PROTECTION,
            difficulty = LabDifficulty.BEGINNER,
            formula = "V_total = V₁ + V₂",
            designGoal = "Wire B1 and B2 head-to-tail in series to power the buzzer and yellow LED.",
            wiringSteps = listOf(
                "Connect B1 (+) → B2 (−) so cell voltages add to 3.0V",
                "Connect B2 (+) → PB1 (1) → PB1 (2) → BZ1 (+)",
                "Return BZ1 (−) → B1 (−) and measure pack voltage on V1"
            ),
            targetComponentId = "bz1",
            blueprint = CircuitBlueprint(
                name = "Series AA Battery Pack",
                description = "Two 1.5V AA cells stacked in series deliver 3.0V to trigger an active piezo buzzer.",
                components = listOf(
                    CircuitComponent("b1", ComponentType.BATTERY_AA, "B1", x = 192f, y = 264f, voltage = 1.5),
                    CircuitComponent("b2", ComponentType.BATTERY_AA, "B2", x = 408f, y = 264f, voltage = 1.5),
                    CircuitComponent("pb1", ComponentType.PUSH_BUTTON, "PB1", x = 552f, y = 408f, switchClosed = true),
                    CircuitComponent("bz1", ComponentType.BUZZER, "BZ1", x = 360f, y = 504f, resistance = 120.0),
                    CircuitComponent("v1", ComponentType.VOLTMETER, "V_PK", x = 144f, y = 456f)
                ),
                wires = listOf(
                    WireConnection("w1", "b1", "pos", "b2", "neg", WireColor.ORANGE),
                    WireConnection("w2", "b2", "pos", "pb1", "a", WireColor.RED),
                    WireConnection("w3", "pb1", "b", "bz1", "pos", WireColor.RED),
                    WireConnection("w4", "bz1", "neg", "b1", "neg", WireColor.BLACK),
                    WireConnection("w5", "b2", "pos", "v1", "pos", WireColor.YELLOW),
                    WireConnection("w6", "b1", "neg", "v1", "neg", WireColor.BLUE)
                )
            )
        )
    )
}
