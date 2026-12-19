package com.example.model

import androidx.compose.ui.graphics.Color
import com.squareup.moshi.JsonClass
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

enum class InstrumentCategory(val label: String) {
    POWER("Power"),
    PASSIVE("Passive"),
    LOADS("Loads"),
    METERS("Meters")
}

enum class ComponentType(
    val displayName: String,
    val shortName: String,
    val category: InstrumentCategory,
    val halfWidth: Float,
    val halfHeight: Float,
    val terminalDefs: List<TerminalDef>,
    val defaultLabelPrefix: String
) {
    BATTERY_9V(
        displayName = "9V Battery",
        shortName = "9V Batt",
        category = InstrumentCategory.POWER,
        halfWidth = 60f,
        halfHeight = 36f,
        terminalDefs = listOf(
            TerminalDef("pos", 60f, -14f, "+", TerminalPolarity.POSITIVE),
            TerminalDef("neg", 60f, 14f, "−", TerminalPolarity.NEGATIVE)
        ),
        defaultLabelPrefix = "B"
    ),
    BATTERY_AA(
        displayName = "AA Cell",
        shortName = "AA 1.5V",
        category = InstrumentCategory.POWER,
        halfWidth = 60f,
        halfHeight = 26f,
        terminalDefs = listOf(
            TerminalDef("pos", 60f, 0f, "+", TerminalPolarity.POSITIVE),
            TerminalDef("neg", -60f, 0f, "−", TerminalPolarity.NEGATIVE)
        ),
        defaultLabelPrefix = "B"
    ),
    POWER_SUPPLY(
        displayName = "Bench Supply",
        shortName = "DC PSU",
        category = InstrumentCategory.POWER,
        halfWidth = 76f,
        halfHeight = 48f,
        terminalDefs = listOf(
            TerminalDef("pos", 76f, -18f, "+", TerminalPolarity.POSITIVE),
            TerminalDef("neg", 76f, 18f, "−", TerminalPolarity.NEGATIVE)
        ),
        defaultLabelPrefix = "PSU"
    ),
    GROUND(
        displayName = "Ground",
        shortName = "GND",
        category = InstrumentCategory.POWER,
        halfWidth = 28f,
        halfHeight = 28f,
        terminalDefs = listOf(
            TerminalDef("gnd", 0f, -24f, "⏚", TerminalPolarity.NEUTRAL)
        ),
        defaultLabelPrefix = "GND"
    ),
    RESISTOR(
        displayName = "Resistor",
        shortName = "Resistor",
        category = InstrumentCategory.PASSIVE,
        halfWidth = 60f,
        halfHeight = 22f,
        terminalDefs = listOf(
            TerminalDef("a", -60f, 0f, "1", TerminalPolarity.NEUTRAL),
            TerminalDef("b", 60f, 0f, "2", TerminalPolarity.NEUTRAL)
        ),
        defaultLabelPrefix = "R"
    ),
    POTENTIOMETER(
        displayName = "Potentiometer",
        shortName = "Pot",
        category = InstrumentCategory.PASSIVE,
        halfWidth = 52f,
        halfHeight = 48f,
        terminalDefs = listOf(
            TerminalDef("a", -48f, 36f, "L", TerminalPolarity.NEUTRAL),
            TerminalDef("w", 0f, 48f, "W", TerminalPolarity.NEUTRAL),
            TerminalDef("b", 48f, 36f, "R", TerminalPolarity.NEUTRAL)
        ),
        defaultLabelPrefix = "VR"
    ),
    SWITCH(
        displayName = "Knife Switch",
        shortName = "Switch",
        category = InstrumentCategory.PASSIVE,
        halfWidth = 54f,
        halfHeight = 26f,
        terminalDefs = listOf(
            TerminalDef("a", -54f, 6f, "1", TerminalPolarity.NEUTRAL),
            TerminalDef("b", 54f, 6f, "2", TerminalPolarity.NEUTRAL)
        ),
        defaultLabelPrefix = "SW"
    ),
    PUSH_BUTTON(
        displayName = "Push Button",
        shortName = "Button",
        category = InstrumentCategory.PASSIVE,
        halfWidth = 44f,
        halfHeight = 28f,
        terminalDefs = listOf(
            TerminalDef("a", -44f, 0f, "1", TerminalPolarity.NEUTRAL),
            TerminalDef("b", 44f, 0f, "2", TerminalPolarity.NEUTRAL)
        ),
        defaultLabelPrefix = "PB"
    ),
    FUSE(
        displayName = "Glass Fuse",
        shortName = "Fuse",
        category = InstrumentCategory.PASSIVE,
        halfWidth = 54f,
        halfHeight = 20f,
        terminalDefs = listOf(
            TerminalDef("a", -54f, 0f, "1", TerminalPolarity.NEUTRAL),
            TerminalDef("b", 54f, 0f, "2", TerminalPolarity.NEUTRAL)
        ),
        defaultLabelPrefix = "F"
    ),
    CAPACITOR(
        displayName = "Capacitor",
        shortName = "Cap",
        category = InstrumentCategory.PASSIVE,
        halfWidth = 52f,
        halfHeight = 32f,
        terminalDefs = listOf(
            TerminalDef("pos", -52f, 0f, "+", TerminalPolarity.POSITIVE),
            TerminalDef("neg", 52f, 0f, "−", TerminalPolarity.NEGATIVE)
        ),
        defaultLabelPrefix = "C"
    ),
    BREADBOARD(
        displayName = "Breadboard",
        shortName = "Breadboard",
        category = InstrumentCategory.PASSIVE,
        halfWidth = 152f,
        halfHeight = 122f,
        terminalDefs = buildList {
            val cols = floatArrayOf(-110f, -66f, -22f, 22f, 66f, 110f)
            // Top positive (+) power rail (internally connected horizontally)
            cols.forEachIndexed { i, x -> add(TerminalDef("tp$i", x, -98f, "+", TerminalPolarity.POSITIVE)) }
            // Top negative (−) ground rail (internally connected horizontally)
            cols.forEachIndexed { i, x -> add(TerminalDef("tn$i", x, -68f, "−", TerminalPolarity.NEGATIVE)) }
            // Upper isolated terminal strips (above DIP trench)
            cols.forEachIndexed { i, x -> add(TerminalDef("u$i", x, -32f, "${i + 1}", TerminalPolarity.NEUTRAL)) }
            // Lower isolated terminal strips (below DIP trench)
            cols.forEachIndexed { i, x -> add(TerminalDef("d$i", x, 32f, "${i + 1}", TerminalPolarity.NEUTRAL)) }
            // Bottom negative (−) ground rail (internally connected horizontally)
            cols.forEachIndexed { i, x -> add(TerminalDef("bn$i", x, 68f, "−", TerminalPolarity.NEGATIVE)) }
            // Bottom positive (+) power rail (internally connected horizontally)
            cols.forEachIndexed { i, x -> add(TerminalDef("bp$i", x, 98f, "+", TerminalPolarity.POSITIVE)) }
        },
        defaultLabelPrefix = "BB"
    ),
    BULB(
        displayName = "Light Bulb",
        shortName = "Bulb",
        category = InstrumentCategory.LOADS,
        halfWidth = 44f,
        halfHeight = 46f,
        terminalDefs = listOf(
            TerminalDef("a", -44f, 24f, "1", TerminalPolarity.NEUTRAL),
            TerminalDef("b", 44f, 24f, "2", TerminalPolarity.NEUTRAL)
        ),
        defaultLabelPrefix = "L"
    ),
    LED(
        displayName = "5mm LED",
        shortName = "LED",
        category = InstrumentCategory.LOADS,
        halfWidth = 46f,
        halfHeight = 34f,
        terminalDefs = listOf(
            TerminalDef("anode", -46f, 0f, "+", TerminalPolarity.POSITIVE),
            TerminalDef("cathode", 46f, 0f, "−", TerminalPolarity.NEGATIVE)
        ),
        defaultLabelPrefix = "D"
    ),
    DIODE(
        displayName = "Diode 1N4007",
        shortName = "Diode",
        category = InstrumentCategory.LOADS,
        halfWidth = 54f,
        halfHeight = 20f,
        terminalDefs = listOf(
            TerminalDef("anode", -54f, 0f, "A", TerminalPolarity.POSITIVE),
            TerminalDef("cathode", 54f, 0f, "K", TerminalPolarity.NEGATIVE)
        ),
        defaultLabelPrefix = "D"
    ),
    DC_MOTOR(
        displayName = "DC Motor",
        shortName = "Motor",
        category = InstrumentCategory.LOADS,
        halfWidth = 50f,
        halfHeight = 44f,
        terminalDefs = listOf(
            TerminalDef("pos", -50f, 0f, "+", TerminalPolarity.POSITIVE),
            TerminalDef("neg", 50f, 0f, "−", TerminalPolarity.NEGATIVE)
        ),
        defaultLabelPrefix = "M"
    ),
    BUZZER(
        displayName = "Piezo Buzzer",
        shortName = "Buzzer",
        category = InstrumentCategory.LOADS,
        halfWidth = 44f,
        halfHeight = 42f,
        terminalDefs = listOf(
            TerminalDef("pos", -44f, 18f, "+", TerminalPolarity.POSITIVE),
            TerminalDef("neg", 44f, 18f, "−", TerminalPolarity.NEGATIVE)
        ),
        defaultLabelPrefix = "BZ"
    ),
    AMMETER(
        displayName = "DC Ammeter",
        shortName = "Ammeter",
        category = InstrumentCategory.METERS,
        halfWidth = 52f,
        halfHeight = 40f,
        terminalDefs = listOf(
            TerminalDef("pos", -52f, 14f, "+", TerminalPolarity.POSITIVE),
            TerminalDef("neg", 52f, 14f, "−", TerminalPolarity.NEGATIVE)
        ),
        defaultLabelPrefix = "A"
    ),
    VOLTMETER(
        displayName = "DC Voltmeter",
        shortName = "Voltmeter",
        category = InstrumentCategory.METERS,
        halfWidth = 52f,
        halfHeight = 40f,
        terminalDefs = listOf(
            TerminalDef("pos", -52f, 14f, "+", TerminalPolarity.POSITIVE),
            TerminalDef("neg", 52f, 14f, "−", TerminalPolarity.NEGATIVE)
        ),
        defaultLabelPrefix = "V"
    ),
    MULTIMETER(
        displayName = "Multimeter",
        shortName = "DMM",
        category = InstrumentCategory.METERS,
        halfWidth = 50f,
        halfHeight = 68f,
        terminalDefs = listOf(
            TerminalDef("pos", -20f, 68f, "VΩ", TerminalPolarity.POSITIVE),
            TerminalDef("neg", 20f, 68f, "COM", TerminalPolarity.NEGATIVE)
        ),
        defaultLabelPrefix = "DMM"
    )
}

enum class TerminalPolarity {
    POSITIVE,
    NEGATIVE,
    NEUTRAL
}

data class TerminalDef(
    val id: String,
    val offsetX: Float,
    val offsetY: Float,
    val symbol: String,
    val polarity: TerminalPolarity
)

enum class LedColor(val label: String, val colorHex: Long, val forwardVoltage: Double) {
    RED("Red", 0xFFFF3B30, 1.9),
    GREEN("Green", 0xFF22C55E, 2.2),
    BLUE("Blue", 0xFF38BDF8, 3.0),
    YELLOW("Yellow", 0xFFFACC15, 2.0),
    WHITE("White", 0xFFF1F5F9, 3.1)
}

enum class MultimeterMode(val label: String, val unit: String) {
    VOLTS("DC V", "V"),
    AMPS("DC mA", "mA"),
    OHMS("OHM", "Ω")
}

enum class WireColor(val label: String, val argb: Long, val highlightArgb: Long) {
    RED("Red", 0xFFEF4444, 0xFFFF8A8A),
    BLACK("Black", 0xFF475569, 0xFF94A3B8),
    BLUE("Blue", 0xFF3B82F6, 0xFF93C5FD),
    YELLOW("Yellow", 0xFFFACC15, 0xFFFEF08A),
    GREEN("Green", 0xFF22C55E, 0xFF86EFAC),
    ORANGE("Orange", 0xFFF97316, 0xFFFDBA74),
    PURPLE("Purple", 0xFFA855F7, 0xFFD8B4FE),
    WHITE("White", 0xFFE2E8F0, 0xFFFFFFFF);

    val color: Color get() = Color(argb)
    val highlightColor: Color get() = Color(highlightArgb)
}

enum class FlowMode(val label: String) {
    CONVENTIONAL("Conventional"),
    ELECTRON("Electrons"),
    OFF("Off")
}

enum class ToolMode {
    MOVE,
    WIRE
}

@JsonClass(generateAdapter = true)
data class CircuitComponent(
    val id: String,
    val type: ComponentType,
    val label: String,
    val x: Float,
    val y: Float,
    val rotationDeg: Int = 0, // 0, 90, 180, 270
    // Adjustable electrical parameters
    val voltage: Double = defaultVoltageFor(type),
    val resistance: Double = defaultResistanceFor(type),
    val capacitanceUf: Double = 470.0,
    val ratedCurrentA: Double = 1.0,
    val switchClosed: Boolean = false,
    val blown: Boolean = false,
    val potPosition: Float = 0.5f, // 0..1 wiper ratio
    val ledColor: LedColor = LedColor.RED,
    val meterMode: MultimeterMode = MultimeterMode.VOLTS,
    val ratedPowerW: Double = defaultRatedPowerFor(type)
) {
    companion object {
        fun defaultVoltageFor(type: ComponentType): Double = when (type) {
            ComponentType.BATTERY_9V -> 9.0
            ComponentType.BATTERY_AA -> 1.5
            ComponentType.POWER_SUPPLY -> 5.0
            else -> 0.0
        }

        fun defaultResistanceFor(type: ComponentType): Double = when (type) {
            ComponentType.RESISTOR -> 220.0
            ComponentType.POTENTIOMETER -> 1000.0
            ComponentType.BULB -> 24.0
            ComponentType.DC_MOTOR -> 18.0
            ComponentType.BUZZER -> 120.0
            ComponentType.BATTERY_9V -> 0.5
            ComponentType.BATTERY_AA -> 0.25
            ComponentType.POWER_SUPPLY -> 0.05
            else -> 100.0
        }

        fun defaultRatedPowerFor(type: ComponentType): Double = when (type) {
            ComponentType.BULB -> 6.0
            ComponentType.RESISTOR -> 0.5
            else -> 1.0
        }
    }

    fun getTerminalWorldPos(terminalId: String): Pair<Float, Float> {
        val def = type.terminalDefs.find { it.id == terminalId } ?: return x to y
        return localToWorld(def.offsetX, def.offsetY)
    }

    fun localToWorld(lx: Float, ly: Float): Pair<Float, Float> {
        return when (((rotationDeg % 360) + 360) % 360) {
            90 -> (x - ly) to (y + lx)
            180 -> (x - lx) to (y - ly)
            270 -> (x + ly) to (y - lx)
            else -> (x + lx) to (y + ly)
        }
    }
}

@JsonClass(generateAdapter = true)
data class WireConnection(
    val id: String,
    val fromComponentId: String,
    val fromTerminalId: String,
    val toComponentId: String,
    val toTerminalId: String,
    val color: WireColor = WireColor.RED
)

data class TerminalRef(
    val componentId: String,
    val terminalId: String
)

@JsonClass(generateAdapter = true)
data class CircuitBlueprint(
    val name: String,
    val description: String = "",
    val components: List<CircuitComponent>,
    val wires: List<WireConnection>
)

data class ComponentTelemetry(
    val voltageDrop: Double = 0.0, // V_pos - V_neg or V_a - V_b
    val currentA: Double = 0.0,    // Positive flows from first terminal to second terminal
    val powerW: Double = 0.0,
    val brightness: Float = 0f,    // 0..1 for Bulb/LED
    val isOverloaded: Boolean = false,
    val isShorted: Boolean = false,
    val isBlown: Boolean = false,
    val statusText: String = "",
    val ohmmeterReading: Double? = null, // null = OL (open loop)
    val capacitorVoltage: Double = 0.0,
    val motorSpeed: Float = 0f // signed -1..1
)

data class SimulationResult(
    val nodeVoltages: Map<TerminalRef, Double> = emptyMap(),
    val componentTelemetry: Map<String, ComponentTelemetry> = emptyMap(),
    val wireCurrents: Map<String, Double> = emptyMap(), // positive from -> to
    val hasShortCircuit: Boolean = false,
    val shortWarning: String? = null,
    val newlyBlownIds: Set<String> = emptySet(),
    val totalPowerW: Double = 0.0,
    val activeCurrentA: Double = 0.0,
    val isConverged: Boolean = true
)

object ElectronicsFormat {
    fun formatVoltage(v: Double): String {
        val av = abs(v)
        val sign = if (v < -0.005) "−" else ""
        return when {
            av < 0.001 -> "0.00 V"
            av < 1.0 -> "${sign}${(av * 1000.0).roundToInt()} mV"
            av < 100.0 -> "${sign}${String.format("%.2f", av)} V"
            else -> "${sign}${String.format("%.1f", av)} V"
        }
    }

    fun formatCurrent(iAmps: Double): String {
        val ai = abs(iAmps)
        val sign = if (iAmps < -0.00005) "−" else ""
        return when {
            ai < 0.00001 -> "0.0 mA"
            ai < 0.001 -> "${sign}${String.format("%.1f", ai * 1_000_000.0)} µA"
            ai < 1.0 -> "${sign}${String.format("%.1f", ai * 1000.0)} mA"
            else -> "${sign}${String.format("%.2f", ai)} A"
        }
    }

    fun formatCurrentShort(iAmps: Double): String {
        val ai = abs(iAmps)
        val sign = if (iAmps < -0.0005) "-" else ""
        return when {
            ai < 0.0001 -> "0.00A"
            ai < 1.0 -> "${sign}${String.format("%.1f", ai * 1000.0)}mA"
            else -> "${sign}${String.format("%.2f", ai)}A"
        }
    }

    fun formatResistance(r: Double): String = when {
        r < 1000.0 -> "${if (r % 1.0 == 0.0) r.toInt().toString() else String.format("%.1f", r)} Ω"
        r < 1_000_000.0 -> {
            val k = r / 1000.0
            "${if (k % 1.0 == 0.0) k.toInt().toString() else String.format("%.1f", k)} kΩ"
        }
        else -> "${String.format("%.2f", r / 1_000_000.0)} MΩ"
    }

    fun formatPower(p: Double): String {
        val ap = abs(p)
        return when {
            ap < 0.0005 -> "0 mW"
            ap < 1.0 -> "${(ap * 1000.0).roundToInt()} mW"
            else -> "${String.format("%.2f", ap)} W"
        }
    }

    fun formatCapacitance(uf: Double): String = when {
        uf >= 1000.0 -> "${String.format("%.1f", uf / 1000.0)} mF"
        else -> "${uf.roundToInt()} µF"
    }

    private val bandColors = arrayOf(
        Color(0xFF1C1917), // 0 Black
        Color(0xFF7C3F1C), // 1 Brown
        Color(0xFFDC2626), // 2 Red
        Color(0xFFEA580C), // 3 Orange
        Color(0xFFEAB308), // 4 Yellow
        Color(0xFF16A34A), // 5 Green
        Color(0xFF2563EB), // 6 Blue
        Color(0xFF7C3AED), // 7 Violet
        Color(0xFF64748B), // 8 Gray
        Color(0xFFF8FAFC)  // 9 White
    )

    /** Returns 4 accurate carbon-film resistor color bands (d1, d2, multiplier, gold tolerance). */
    fun resistorColorBands(resistanceOhms: Double): List<Color> {
        val safeR = resistanceOhms.coerceIn(10.0, 990_000.0)
        val exp = floor(log10(safeR)).toInt() - 1
        val normalized = (safeR / 10.0.pow(exp)).roundToInt().coerceIn(10, 99)
        val d1 = (normalized / 10).coerceIn(0, 9)
        val d2 = (normalized % 10).coerceIn(0, 9)
        val mult = exp.coerceIn(0, 6)
        return listOf(bandColors[d1], bandColors[d2], bandColors[mult], Color(0xFFD4A24C))
    }
}
