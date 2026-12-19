package com.example.ui.canvas

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import com.example.model.CircuitComponent
import com.example.model.ComponentTelemetry
import com.example.model.ComponentType
import com.example.model.ElectronicsFormat
import com.example.model.MultimeterMode
import com.example.model.TerminalPolarity
import com.example.model.TerminalRef
import com.example.ui.theme.BrassGold
import com.example.ui.theme.CopperAmber
import com.example.ui.theme.DangerRed
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.LcdBacklightDark
import com.example.ui.theme.LcdBacklightGreen
import com.example.ui.theme.LcdCyanText
import com.example.ui.theme.LcdInkDark
import com.example.ui.theme.MetalDark
import com.example.ui.theme.MetalSilver
import com.example.ui.theme.SafeGreen
import com.example.ui.theme.WarningYellow
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

fun DrawScope.drawInstrument(
    component: CircuitComponent,
    telemetry: ComponentTelemetry,
    isSelected: Boolean,
    hoveredTerminal: TerminalRef?,
    isWireMode: Boolean,
    schematicMode: Boolean,
    motorAngleDeg: Float,
    buzzerPulse: Float
) {
    translate(left = component.x, top = component.y) {
        rotate(degrees = component.rotationDeg.toFloat(), pivot = Offset.Zero) {
            // Selection halo behind body
            if (isSelected) {
                val pad = 10f
                drawRoundRect(
                    color = ElectricCyan.copy(alpha = 0.14f),
                    topLeft = Offset(-component.type.halfWidth - pad, -component.type.halfHeight - pad),
                    size = Size((component.type.halfWidth + pad) * 2, (component.type.halfHeight + pad) * 2),
                    cornerRadius = CornerRadius(14f, 14f)
                )
                drawRoundRect(
                    color = ElectricCyan.copy(alpha = 0.85f),
                    topLeft = Offset(-component.type.halfWidth - pad, -component.type.halfHeight - pad),
                    size = Size((component.type.halfWidth + pad) * 2, (component.type.halfHeight + pad) * 2),
                    cornerRadius = CornerRadius(14f, 14f),
                    style = Stroke(width = 2.4f)
                )
            }

            // Overload / blown alert ring
            if (telemetry.isShorted || telemetry.isBlown) {
                drawRoundRect(
                    color = DangerRed.copy(alpha = 0.7f),
                    topLeft = Offset(-component.type.halfWidth - 6f, -component.type.halfHeight - 6f),
                    size = Size((component.type.halfWidth + 6f) * 2, (component.type.halfHeight + 6f) * 2),
                    cornerRadius = CornerRadius(12f, 12f),
                    style = Stroke(width = 2.8f)
                )
            }

            if (schematicMode) {
                drawSchematicSymbol(component, telemetry, motorAngleDeg)
            } else {
                drawPracticalInstrument(component, telemetry, motorAngleDeg, buzzerPulse)
            }

            // Draw brass/metallic terminals (square spring-clip sockets on breadboard!)
            val hoveredPrefix = if (hoveredTerminal?.componentId == component.id && component.type == ComponentType.BREADBOARD) {
                hoveredTerminal.terminalId.takeWhile { it.isLetter() }
            } else null

            component.type.terminalDefs.forEach { t ->
                val isExactHover = hoveredTerminal?.componentId == component.id && hoveredTerminal.terminalId == t.id
                val isSameRailHover = hoveredPrefix in listOf("tp", "tn", "bn", "bp") && t.id.startsWith(hoveredPrefix!!)
                val pos = Offset(t.offsetX, t.offsetY)
                if (component.type == ComponentType.BREADBOARD) {
                    drawBreadboardHole(pos, t.polarity, isExactHover, isSameRailHover || isWireMode)
                } else {
                    drawTerminalPost(pos, t.polarity, isExactHover || isWireMode)
                }
            }
        }

        // Crisp upright label under component
        drawMonoText(
            text = component.label,
            x = 0f,
            y = if (component.rotationDeg % 180 == 0) component.type.halfHeight + 22f else component.type.halfWidth + 22f,
            color = if (isSelected) Color(0xFF38BDF8) else Color(0xFFCBD5E1),
            sizePx = 18f,
            bold = true
        )
    }
}

private fun DrawScope.drawTerminalPost(
    pos: Offset,
    polarity: TerminalPolarity,
    emphasize: Boolean
) {
    val ringColor = when (polarity) {
        TerminalPolarity.POSITIVE -> Color(0xFFEF4444)
        TerminalPolarity.NEGATIVE -> Color(0xFF3B82F6)
        TerminalPolarity.NEUTRAL -> BrassGold
    }
    if (emphasize) {
        drawCircle(color = ElectricCyan.copy(alpha = 0.35f), radius = 14f, center = pos)
    }
    drawCircle(color = Color(0xFF0A0F14), radius = 9.5f, center = pos)
    drawCircle(color = ringColor, radius = 7.6f, center = pos)
    drawCircle(color = MetalSilver, radius = 3.6f, center = pos)
    drawCircle(color = Color(0xFF1E293B), radius = 1.6f, center = pos)
}

private fun DrawScope.drawPracticalInstrument(
    c: CircuitComponent,
    t: ComponentTelemetry,
    motorAngleDeg: Float,
    buzzerPulse: Float
) {
    when (c.type) {
        ComponentType.BATTERY_9V -> drawBattery9V(c)
        ComponentType.BATTERY_AA -> drawBatteryAA(c)
        ComponentType.POWER_SUPPLY -> drawBenchPowerSupply(c, t)
        ComponentType.GROUND -> drawGroundStake()
        ComponentType.RESISTOR -> drawResistor(c)
        ComponentType.POTENTIOMETER -> drawPotentiometer(c)
        ComponentType.SWITCH -> drawKnifeSwitch(c)
        ComponentType.PUSH_BUTTON -> drawPushButton(c)
        ComponentType.FUSE -> drawGlassFuse(c, t)
        ComponentType.CAPACITOR -> drawElectrolyticCapacitor(c, t)
        ComponentType.BREADBOARD -> drawBreadboard(c, t, hoveredRailPrefix = null)
        ComponentType.BULB -> drawIncandescentBulb(c, t)
        ComponentType.LED -> drawDomeLed(c, t)
        ComponentType.DIODE -> drawSiliconDiode()
        ComponentType.DC_MOTOR -> drawDcMotor(t, motorAngleDeg)
        ComponentType.BUZZER -> drawPiezoBuzzer(t, buzzerPulse)
        ComponentType.AMMETER -> drawPanelMeter(isAmmeter = true, valueText = ElectronicsFormat.formatCurrentShort(t.currentA))
        ComponentType.VOLTMETER -> drawPanelMeter(isAmmeter = false, valueText = String.format("%.2fV", t.voltageDrop))
        ComponentType.MULTIMETER -> drawHandheldMultimeter(c, t)
    }
}

private fun DrawScope.drawBattery9V(c: CircuitComponent) {
    val hw = c.type.halfWidth
    val hh = c.type.halfHeight
    // Shadow
    drawRoundRect(Color.Black.copy(0.45f), Offset(-hw + 3f, -hh + 6f), Size(hw * 2 - 8f, hh * 2), CornerRadius(9f, 9f))
    // Main black/slate casing
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF2D3748), Color(0xFF1A202C), Color(0xFF0F172A))),
        topLeft = Offset(-hw, -hh),
        size = Size(hw * 2 - 8f, hh * 2),
        cornerRadius = CornerRadius(9f, 9f)
    )
    // Iconic Copper-top Duracell-style band
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFFD9934C), Color(0xFFB36829), Color(0xFF7D4518))),
        topLeft = Offset(hw - 42f, -hh + 2f),
        size = Size(32f, hh * 2 - 4f),
        cornerRadius = CornerRadius(4f, 4f)
    )
    // Chrome edge trim
    drawRoundRect(
        color = Color(0xFF94A3B8).copy(alpha = 0.35f),
        topLeft = Offset(-hw, -hh),
        size = Size(hw * 2 - 8f, hh * 2),
        cornerRadius = CornerRadius(9f, 9f),
        style = Stroke(1.8f)
    )
    // Snap terminal caps
    drawCircle(MetalSilver, 7.5f, Offset(hw - 3f, -14f))
    drawCircle(Color(0xFF475569), 7.5f, Offset(hw - 3f, 14f))
    // Polarity symbols & rating
    drawMonoText("${String.format("%.1f", c.voltage)}V", -18f, 6f, Color(0xFFF8FAFC), 21f, bold = true)
    drawMonoText("ALKALINE", -18f, 22f, Color(0xFF94A3B8), 10f)
    drawMonoText("+", hw - 26f, -9f, Color(0xFF1A202C), 16f, bold = true)
    drawMonoText("−", hw - 26f, 19f, Color(0xFF1A202C), 16f, bold = true)
}

private fun DrawScope.drawBatteryAA(c: CircuitComponent) {
    val hw = c.type.halfWidth
    val hh = c.type.halfHeight
    // Holder cradle
    drawRoundRect(Color(0xFF1E293B), Offset(-hw + 4f, -hh), Size(hw * 2 - 8f, hh * 2), CornerRadius(7f, 7f))
    // Battery cylinder
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF475569), Color(0xFF1E293B), Color(0xFF0F172A))),
        topLeft = Offset(-hw + 12f, -hh + 5f),
        size = Size(hw * 2 - 28f, hh * 2 - 10f),
        cornerRadius = CornerRadius(5f, 5f)
    )
    // Copper positive shoulder
    drawRect(
        brush = Brush.verticalGradient(listOf(Color(0xFFE5A04A), Color(0xFFB56E22))),
        topLeft = Offset(hw - 36f, -hh + 5f),
        size = Size(20f, hh * 2 - 10f)
    )
    // Brass nub
    drawRoundRect(BrassGold, Offset(hw - 16f, -7f), Size(10f, 14f), CornerRadius(2f, 2f))
    // Negative spring clip
    drawLine(MetalSilver, Offset(-hw + 4f, 0f), Offset(-hw + 12f, 0f), strokeWidth = 4f)
    drawMonoText("${String.format("%.1f", c.voltage)}V", -12f, 5f, Color.White, 16f, bold = true)
}

private fun DrawScope.drawBenchPowerSupply(c: CircuitComponent, t: ComponentTelemetry) {
    val hw = c.type.halfWidth
    val hh = c.type.halfHeight
    // Shadow
    drawRoundRect(Color.Black.copy(0.5f), Offset(-hw + 4f, -hh + 7f), Size(hw * 2 - 6f, hh * 2), CornerRadius(10f, 10f))
    // Brushed metal bench chassis
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF334155), Color(0xFF1E293B), Color(0xFF111827))),
        topLeft = Offset(-hw, -hh),
        size = Size(hw * 2 - 6f, hh * 2),
        cornerRadius = CornerRadius(10f, 10f)
    )
    drawRoundRect(Color(0xFF64748B), Offset(-hw, -hh), Size(hw * 2 - 6f, hh * 2), CornerRadius(10f, 10f), style = Stroke(2f))
    // Recessed dark LCD panel
    drawRoundRect(LcdBacklightDark, Offset(-hw + 10f, -hh + 10f), Size(86f, 44f), CornerRadius(5f, 5f))
    drawRoundRect(Color(0xFF334155), Offset(-hw + 10f, -hh + 10f), Size(86f, 44f), CornerRadius(5f, 5f), style = Stroke(1.5f))
    drawMonoText(String.format("%5.2f V", c.voltage), -hw + 53f, -hh + 28f, LcdCyanText, 16f, bold = true)
    drawMonoText(
        ElectronicsFormat.formatCurrentShort(abs(t.currentA)),
        -hw + 53f,
        -hh + 47f,
        if (t.isShorted) DangerRed else CopperAmber,
        14f,
        bold = true
    )
    // Rotary adjustment knob
    val knobCenter = Offset(-hw + 32f, 24f)
    drawCircle(Color(0xFF0F172A), 14f, knobCenter)
    drawCircle(Color(0xFF475569), 11f, knobCenter)
    val angle = (-135.0 + (c.voltage / 30.0) * 270.0) * PI / 180.0
    drawLine(
        CopperAmber,
        knobCenter,
        Offset(knobCenter.x + (cos(angle) * 9).toFloat(), knobCenter.y + (sin(angle) * 9).toFloat()),
        strokeWidth = 2.6f,
        cap = StrokeCap.Round
    )
    // Status LED
    drawCircle(if (t.isShorted) DangerRed else SafeGreen, 4.5f, Offset(-hw + 68f, 24f))
    drawMonoText(if (t.isShorted) "CC" else "CV", -hw + 86f, 28f, if (t.isShorted) DangerRed else SafeGreen, 11f, bold = true)
    // Output binding post labels
    drawMonoText("+", hw - 22f, -13f, Color(0xFFEF4444), 15f, bold = true)
    drawMonoText("−", hw - 22f, 23f, Color(0xFF3B82F6), 15f, bold = true)
}

private fun DrawScope.drawGroundStake() {
    drawLine(BrassGold, Offset(0f, -24f), Offset(0f, 0f), strokeWidth = 4.5f, cap = StrokeCap.Round)
    drawLine(SafeGreen, Offset(-20f, 0f), Offset(20f, 0f), strokeWidth = 4f, cap = StrokeCap.Round)
    drawLine(SafeGreen, Offset(-13f, 9f), Offset(13f, 9f), strokeWidth = 3.5f, cap = StrokeCap.Round)
    drawLine(SafeGreen, Offset(-6f, 18f), Offset(6f, 18f), strokeWidth = 3f, cap = StrokeCap.Round)
}

private fun DrawScope.drawResistor(c: CircuitComponent) {
    // Axial tinned copper leads
    drawLine(MetalSilver, Offset(-60f, 0f), Offset(60f, 0f), strokeWidth = 4.5f, cap = StrokeCap.Round)
    // Shadow
    drawRoundRect(Color.Black.copy(0.35f), Offset(-36f, -9f), Size(72f, 24f), CornerRadius(11f, 11f))
    // Ceramic beige body
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFFF3DDB3), Color(0xFFD6B47B), Color(0xFF9C7B47))),
        topLeft = Offset(-36f, -13f),
        size = Size(72f, 26f),
        cornerRadius = CornerRadius(11f, 11f)
    )
    // Accurate 4-band color code
    val bands = ElectronicsFormat.resistorColorBands(c.resistance)
    val bandX = floatArrayOf(-24f, -11f, 2f, 19f)
    bands.forEachIndexed { idx, bandColor ->
        drawRect(
            color = bandColor,
            topLeft = Offset(bandX[idx], -12.5f),
            size = Size(6.5f, 25f)
        )
    }
    // Gloss specular highlight
    drawLine(Color.White.copy(0.45f), Offset(-28f, -8f), Offset(28f, -8f), strokeWidth = 2.5f, cap = StrokeCap.Round)
    // Compact ohmic readout pill above
    drawMonoText(ElectronicsFormat.formatResistance(c.resistance), 0f, -18f, Color(0xFFE2E8F0), 13f, bold = true)
}

private fun DrawScope.drawPotentiometer(c: CircuitComponent) {
    // Mounting plate
    drawRoundRect(Color.Black.copy(0.45f), Offset(-44f, -40f), Size(88f, 76f), CornerRadius(10f, 10f))
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF1E3A5F), Color(0xFF0F2540))),
        topLeft = Offset(-46f, -42f),
        size = Size(92f, 74f),
        cornerRadius = CornerRadius(10f, 10f)
    )
    drawRoundRect(Color(0xFF60A5FA).copy(0.35f), Offset(-46f, -42f), Size(92f, 74f), CornerRadius(10f, 10f), style = Stroke(1.8f))
    // 3 Brass pin legs
    drawLine(BrassGold, Offset(-48f, 36f), Offset(-30f, 24f), strokeWidth = 4f)
    drawLine(BrassGold, Offset(0f, 48f), Offset(0f, 30f), strokeWidth = 4f)
    drawLine(BrassGold, Offset(48f, 36f), Offset(30f, 24f), strokeWidth = 4f)
    // Track ticks around dial
    val center = Offset(0f, -8f)
    for (i in 0..8) {
        val a = (-225.0 + i * 33.75) * PI / 180.0
        drawCircle(
            color = if (i / 8f <= c.potPosition) CopperAmber else Color(0xFF475569),
            radius = 2.4f,
            center = Offset(center.x + (cos(a) * 28).toFloat(), center.y + (sin(a) * 28).toFloat())
        )
    }
    // Knurled rotary knob
    drawCircle(Color(0xFF0A0F14), 22f, center)
    drawCircle(
        brush = Brush.radialGradient(listOf(Color(0xFF64748B), Color(0xFF1E293B)), center),
        radius = 19f,
        center = center
    )
    val knobAngle = (-225.0 + c.potPosition * 270.0) * PI / 180.0
    drawLine(
        color = CopperAmber,
        start = center,
        end = Offset(center.x + (cos(knobAngle) * 15).toFloat(), center.y + (sin(knobAngle) * 15).toFloat()),
        strokeWidth = 3.5f,
        cap = StrokeCap.Round
    )
    drawMonoText("${(c.potPosition * 100).toInt()}%", 0f, 25f, Color(0xFFE2E8F0), 12f, bold = true)
}

private fun DrawScope.drawKnifeSwitch(c: CircuitComponent) {
    // Phenolic insulated base block
    drawRoundRect(Color.Black.copy(0.42f), Offset(-48f, -4f), Size(96f, 28f), CornerRadius(6f, 6f))
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF3F2B21), Color(0xFF241610))),
        topLeft = Offset(-50f, -6f),
        size = Size(100f, 26f),
        cornerRadius = CornerRadius(6f, 6f)
    )
    drawRoundRect(Color(0xFF78513C), Offset(-50f, -6f), Size(100f, 26f), CornerRadius(6f, 6f), style = Stroke(1.5f))
    // Brass pivot & jaw posts
    drawRoundRect(BrassGold, Offset(-42f, -4f), Size(12f, 16f), CornerRadius(2f, 2f))
    drawRoundRect(BrassGold, Offset(30f, -4f), Size(12f, 16f), CornerRadius(2f, 2f))
    // Pivoted copper knife blade
    val pivot = Offset(-36f, 2f)
    val bladeEnd = if (c.switchClosed) Offset(36f, 2f) else Offset(20f, -28f)
    drawLine(Color(0xFFD9822B), pivot, bladeEnd, strokeWidth = 6f, cap = StrokeCap.Round)
    // Insulated red handle grip
    val handleEnd = if (c.switchClosed) Offset(50f, 2f) else Offset(32f, -38f)
    drawLine(Color(0xFFDC2626), bladeEnd, handleEnd, strokeWidth = 10f, cap = StrokeCap.Round)
    drawMonoText(
        if (c.switchClosed) "ON" else "OFF",
        0f,
        12f,
        if (c.switchClosed) SafeGreen else Color(0xFF94A3B8),
        12f,
        bold = true
    )
}

private fun DrawScope.drawPushButton(c: CircuitComponent) {
    drawRoundRect(Color(0xFF1E293B), Offset(-36f, -20f), Size(72f, 40f), CornerRadius(7f, 7f))
    drawRoundRect(MetalSilver.copy(0.4f), Offset(-36f, -20f), Size(72f, 40f), CornerRadius(7f, 7f), style = Stroke(1.8f))
    // Corner screws
    listOf(Offset(-26f, -11f), Offset(26f, -11f), Offset(-26f, 11f), Offset(26f, 11f)).forEach {
        drawCircle(MetalSilver, 3.2f, it)
    }
    // Tactile plunger
    val btnColor = if (c.switchClosed) SafeGreen else Color(0xFFEF4444)
    drawCircle(Color.Black.copy(0.4f), 14f, Offset(0f, 2f))
    drawCircle(btnColor, if (c.switchClosed) 11f else 13f, Offset.Zero)
    drawCircle(Color.White.copy(0.35f), 5f, Offset(-3f, -3f))
}

private fun DrawScope.drawGlassFuse(c: CircuitComponent, t: ComponentTelemetry) {
    // Leads
    drawLine(MetalSilver, Offset(-54f, 0f), Offset(54f, 0f), strokeWidth = 4f)
    // Clear glass cartridge
    drawRoundRect(
        color = Color(0xFF38BDF8).copy(alpha = 0.14f),
        topLeft = Offset(-36f, -12f),
        size = Size(72f, 24f),
        cornerRadius = CornerRadius(4f, 4f)
    )
    drawRoundRect(
        color = Color(0xFFE2E8F0).copy(alpha = 0.55f),
        topLeft = Offset(-36f, -12f),
        size = Size(72f, 24f),
        cornerRadius = CornerRadius(4f, 4f),
        style = Stroke(1.8f)
    )
    // Brass end caps
    drawRoundRect(BrassGold, Offset(-42f, -13f), Size(18f, 26f), CornerRadius(3f, 3f))
    drawRoundRect(BrassGold, Offset(24f, -13f), Size(18f, 26f), CornerRadius(3f, 3f))
    // Fuse filament wire
    if (c.blown || t.isBlown) {
        drawLine(Color(0xFF475569), Offset(-24f, 0f), Offset(-6f, -4f), strokeWidth = 2.4f)
        drawLine(Color(0xFF475569), Offset(6f, 4f), Offset(24f, 0f), strokeWidth = 2.4f)
        // Char mark inside blown glass
        drawCircle(Color.Black.copy(0.55f), 9f, Offset.Zero)
        drawMonoText("BLOWN", 0f, -18f, DangerRed, 11f, bold = true)
    } else {
        drawLine(Color(0xFFFDE68A), Offset(-24f, 0f), Offset(24f, 0f), strokeWidth = 2.2f)
        drawMonoText("${c.ratedCurrentA}A", 0f, -18f, Color(0xFFE2E8F0), 12f, bold = true)
    }
}

private fun DrawScope.drawElectrolyticCapacitor(c: CircuitComponent, t: ComponentTelemetry) {
    drawLine(MetalSilver, Offset(-52f, 0f), Offset(-34f, 0f), strokeWidth = 4f)
    drawLine(MetalSilver, Offset(34f, 0f), Offset(52f, 0f), strokeWidth = 4f)
    // Blue cylindrical can
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF2563EB), Color(0xFF1D4ED8), Color(0xFF1E3A8A))),
        topLeft = Offset(-36f, -24f),
        size = Size(72f, 48f),
        cornerRadius = CornerRadius(7f, 7f)
    )
    // Negative polarity silver stripe
    drawRect(Color(0xFFCBD5E1).copy(alpha = 0.85f), Offset(18f, -24f), Size(14f, 48f))
    drawMonoText("−", 25f, 6f, Color(0xFF0F172A), 18f, bold = true)
    drawMonoText("+", -25f, 4f, Color.White, 16f, bold = true)
    // Charge bar gauge
    val pct = t.brightness.coerceIn(0f, 1f)
    drawRoundRect(Color(0xFF0F172A), Offset(-18f, 10f), Size(32f, 8f), CornerRadius(3f, 3f))
    drawRoundRect(ElectricCyan, Offset(-17f, 11f), Size(30f * pct, 6f), CornerRadius(2f, 2f))
    drawMonoText(ElectronicsFormat.formatCapacitance(c.capacitanceUf), -4f, -4f, Color.White, 12f, bold = true)
}

private fun DrawScope.drawIncandescentBulb(c: CircuitComponent, t: ComponentTelemetry) {
    val bright = t.brightness.coerceIn(0f, 1f)
    val globeCenter = Offset(0f, -12f)
    // Ceramic socket base with terminals
    drawRoundRect(Color(0xFF334155), Offset(-36f, 12f), Size(72f, 22f), CornerRadius(6f, 6f))
    drawLine(MetalSilver, Offset(-44f, 24f), Offset(-36f, 24f), strokeWidth = 4f)
    drawLine(MetalSilver, Offset(36f, 24f), Offset(44f, 24f), strokeWidth = 4f)
    // Edison screw brass neck
    drawRoundRect(BrassGold, Offset(-14f, 0f), Size(28f, 18f), CornerRadius(4f, 4f))
    drawLine(Color(0xFF926A27), Offset(-13f, 5f), Offset(13f, 5f), strokeWidth = 2f)
    drawLine(Color(0xFF926A27), Offset(-13f, 10f), Offset(13f, 10f), strokeWidth = 2f)

    // Radiant light halo when lit!
    if (bright > 0.04f && !c.blown && !t.isBlown) {
        drawCircle(
            brush = Brush.radialGradient(
                listOf(
                    Color(0xFFFFF7C2).copy(alpha = 0.78f * bright),
                    Color(0xFFF5A524).copy(alpha = 0.42f * bright),
                    Color.Transparent
                ),
                center = globeCenter,
                radius = 48f + bright * 46f
            ),
            radius = 48f + bright * 46f,
            center = globeCenter
        )
    }

    // Glass globe
    drawCircle(
        brush = Brush.radialGradient(
            colors = if (bright > 0.08f && !c.blown && !t.isBlown) {
                listOf(
                    Color(0xFFFFFCEB).copy(alpha = 0.85f * bright + 0.15f),
                    Color(0xFFFBBF24).copy(alpha = 0.5f * bright + 0.08f),
                    Color(0xFF94A3B8).copy(alpha = 0.25f)
                )
            } else {
                listOf(Color(0xFFCBD5E1).copy(0.22f), Color(0xFF475569).copy(0.22f))
            },
            center = globeCenter
        ),
        radius = 27f,
        center = globeCenter
    )
    drawCircle(Color(0xFFE2E8F0).copy(0.55f), 27f, globeCenter, style = Stroke(2f))
    // Tungsten coil filament
    val filamentColor = when {
        c.blown || t.isBlown -> Color(0xFF334155)
        bright > 0.08f -> Color(0xFFFFFBEB)
        else -> Color(0xFF94A3B8)
    }
    val fPath = Path().apply {
        moveTo(-8f, 2f)
        lineTo(-8f, -15f)
        if (!c.blown && !t.isBlown) {
            lineTo(-4f, -20f)
            lineTo(0f, -13f)
            lineTo(4f, -20f)
            lineTo(8f, -15f)
        } else {
            moveTo(8f, -15f)
        }
        lineTo(8f, 2f)
    }
    drawPath(fPath, filamentColor, style = Stroke(width = 2.6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    // Glass glare crescent
    drawCircle(Color.White.copy(0.45f), 4f, Offset(-11f, -23f))
}

private fun DrawScope.drawDomeLed(c: CircuitComponent, t: ComponentTelemetry) {
    val ledBase = Color(c.ledColor.colorHex)
    val bright = t.brightness.coerceIn(0f, 1f)
    // Anode / Cathode metallic legs
    drawLine(MetalSilver, Offset(-46f, 0f), Offset(-18f, 0f), strokeWidth = 4f)
    drawLine(MetalSilver, Offset(18f, 0f), Offset(46f, 0f), strokeWidth = 4f)
    // Glow halo when forward biased
    if (bright > 0.05f && !c.blown && !t.isBlown) {
        drawCircle(
            brush = Brush.radialGradient(
                listOf(ledBase.copy(alpha = 0.85f * bright), ledBase.copy(alpha = 0.25f * bright), Color.Transparent),
                center = Offset.Zero,
                radius = 40f + bright * 34f
            ),
            radius = 40f + bright * 34f,
            center = Offset.Zero
        )
    }
    // Epoxy rim & dome (flat cathode edge on right!)
    drawRoundRect(
        color = ledBase.copy(alpha = if (bright > 0.1f) 0.95f else 0.42f),
        topLeft = Offset(-22f, -20f),
        size = Size(42f, 40f),
        cornerRadius = CornerRadius(19f, 19f)
    )
    // Flat cathode indicator bar
    drawRect(ledBase.copy(alpha = 0.85f), Offset(16f, -18f), Size(6f, 36f))
    // Internal bright emitter core
    if (bright > 0.1f && !c.blown && !t.isBlown) {
        drawCircle(Color.White.copy(alpha = 0.82f * bright), 9f, Offset(-2f, 0f))
    }
    drawRoundRect(
        color = if (t.isOverloaded) DangerRed else Color.White.copy(alpha = 0.5f),
        topLeft = Offset(-22f, -20f),
        size = Size(42f, 40f),
        cornerRadius = CornerRadius(19f, 19f),
        style = Stroke(if (t.isOverloaded) 3f else 1.8f)
    )
    drawMonoText("+", -32f, -10f, Color(0xFFEF4444), 13f, bold = true)
    drawMonoText("−", 32f, -10f, Color(0xFF3B82F6), 13f, bold = true)
}

private fun DrawScope.drawBreadboardHole(
    pos: Offset,
    polarity: TerminalPolarity,
    exactHover: Boolean,
    emphasize: Boolean
) {
    val accent = when (polarity) {
        TerminalPolarity.POSITIVE -> Color(0xFFEF4444)
        TerminalPolarity.NEGATIVE -> Color(0xFF2563EB)
        TerminalPolarity.NEUTRAL -> Color(0xFF334155)
    }
    if (exactHover) {
        drawCircle(color = ElectricCyan.copy(alpha = 0.45f), radius = 15f, center = pos)
    } else if (emphasize) {
        drawCircle(color = ElectricCyan.copy(alpha = 0.22f), radius = 11f, center = pos)
    }
    // Outer plastic bevel recess
    drawRoundRect(
        color = Color(0xFF94A3B8).copy(alpha = 0.55f),
        topLeft = Offset(pos.x - 9f, pos.y - 9f),
        size = Size(18f, 18f),
        cornerRadius = CornerRadius(3f, 3f)
    )
    // Inner dark socket aperture
    drawRoundRect(
        color = if (exactHover) Color(0xFF0B2F44) else Color(0xFF1A222C),
        topLeft = Offset(pos.x - 6.5f, pos.y - 6.5f),
        size = Size(13f, 13f),
        cornerRadius = CornerRadius(2f, 2f)
    )
    // Metallic spring-clip pincers glint inside hole
    drawRect(
        color = if (exactHover) ElectricCyan else accent.copy(alpha = 0.85f),
        topLeft = Offset(pos.x - 4.5f, pos.y - 4.5f),
        size = Size(9f, 1.8f)
    )
    drawRect(
        color = MetalSilver.copy(alpha = 0.72f),
        topLeft = Offset(pos.x - 4.5f, pos.y + 2.7f),
        size = Size(9f, 1.8f)
    )
}

private fun DrawScope.drawBreadboard(
    c: CircuitComponent,
    t: ComponentTelemetry,
    hoveredRailPrefix: String?
) {
    val hw = c.type.halfWidth
    val hh = c.type.halfHeight

    // Soft drop shadow on ESD workbench mat
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.48f),
        topLeft = Offset(-hw + 5f, -hh + 8f),
        size = Size(hw * 2, hh * 2),
        cornerRadius = CornerRadius(14f, 14f)
    )

    // White/ivory ABS solderless breadboard body
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFFF1F4F7), Color(0xFFE3E8EE), Color(0xFFD2DAE3))),
        topLeft = Offset(-hw, -hh),
        size = Size(hw * 2, hh * 2),
        cornerRadius = CornerRadius(12f, 12f)
    )
    // Subtle molded outer rim
    drawRoundRect(
        color = Color(0xFF94A3B8),
        topLeft = Offset(-hw, -hh),
        size = Size(hw * 2, hh * 2),
        cornerRadius = CornerRadius(12f, 12f),
        style = Stroke(2.2f)
    )

    // Interlocking dovetail tabs on side edges for authentic look
    for (ty in listOf(-48f, 48f)) {
        drawRoundRect(Color(0xFFD2DAE3), Offset(-hw - 5f, ty - 10f), Size(7f, 20f), CornerRadius(2f, 2f))
        drawRoundRect(Color(0xFFD2DAE3), Offset(hw - 2f, ty - 10f), Size(7f, 20f), CornerRadius(2f, 2f))
    }

    // Power rail colored stripes (top red +, top blue −, bottom blue −, bottom red +)
    val railColorRed = Color(0xFFDC2626)
    val railColorBlue = Color(0xFF2563EB)
    val energized = abs(t.voltageDrop) > 0.2

    // Internal horizontal copper rail conductor hints
    listOf(-98f to railColorRed, -68f to railColorBlue, 68f to railColorBlue, 98f to railColorRed).forEach { (ry, col) ->
        drawLine(
            color = if (energized) col.copy(alpha = 0.28f) else Color(0xFFCBD5E1),
            start = Offset(-114f, ry),
            end = Offset(114f, ry),
            strokeWidth = 6f,
            cap = StrokeCap.Round
        )
    }

    // Classic painted silkscreen power bus lines
    drawLine(railColorRed, Offset(-hw + 14f, -112f), Offset(hw - 14f, -112f), strokeWidth = 2.6f, cap = StrokeCap.Round)
    drawLine(railColorBlue, Offset(-hw + 14f, -54f), Offset(hw - 14f, -54f), strokeWidth = 2.6f, cap = StrokeCap.Round)
    drawLine(railColorBlue, Offset(-hw + 14f, 54f), Offset(hw - 14f, 54f), strokeWidth = 2.6f, cap = StrokeCap.Round)
    drawLine(railColorRed, Offset(-hw + 14f, 112f), Offset(hw - 14f, 112f), strokeWidth = 2.6f, cap = StrokeCap.Round)

    // + and − polarity markings on left and right margins
    for (mx in listOf(-135f, 135f)) {
        drawMonoText("+", mx, -93f, railColorRed, 14f, bold = true)
        drawMonoText("−", mx, -63f, railColorBlue, 14f, bold = true)
        drawMonoText("−", mx, 73f, railColorBlue, 14f, bold = true)
        drawMonoText("+", mx, 103f, railColorRed, 14f, bold = true)
    }

    // Subtle divider groove separating power rails from central terminal strips
    drawLine(Color(0xFFB8C2CE), Offset(-hw + 8f, -49f), Offset(hw - 8f, -49f), strokeWidth = 1.2f)
    drawLine(Color(0xFFB8C2CE), Offset(-hw + 8f, 49f), Offset(hw - 8f, 49f), strokeWidth = 1.2f)

    // Central DIP IC channel / recessed trench
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFFB8C3D0), Color(0xFFDDE3EA), Color(0xFFC5CFD9))),
        topLeft = Offset(-hw + 10f, -9f),
        size = Size(hw * 2 - 20f, 18f),
        cornerRadius = CornerRadius(4f, 4f)
    )

    // Column markings (1–6) and small decorative auxiliary pin holes above/below active tie-points
    val cols = floatArrayOf(-110f, -66f, -22f, 22f, 66f, 110f)
    cols.forEachIndexed { idx, cx ->
        // Subtle vertical column silkscreen pill behind upper & lower tie-point
        drawRoundRect(
            color = Color(0xFFD0D7E0).copy(alpha = 0.65f),
            topLeft = Offset(cx - 12f, -44f),
            size = Size(24f, 28f),
            cornerRadius = CornerRadius(5f, 5f)
        )
        drawRoundRect(
            color = Color(0xFFD0D7E0).copy(alpha = 0.65f),
            topLeft = Offset(cx - 12f, 16f),
            size = Size(24f, 28f),
            cornerRadius = CornerRadius(5f, 5f)
        )
        // Column number inside central trench
        drawMonoText("${idx + 1}", cx, 4.5f, Color(0xFF475569), 11f, bold = true)
    }

    // Silkscreen brand badge on margin
    drawMonoText("PWR", -135f, 4f, Color(0xFF64748B), 8.5f, bold = true)
    drawMonoText(if (energized) "ON" else "BB", 135f, 4f, if (energized) SafeGreen else Color(0xFF64748B), 8.5f, bold = true)
    if (hoveredRailPrefix != null) Unit
}

private fun DrawScope.drawSiliconDiode() {
    drawLine(MetalSilver, Offset(-54f, 0f), Offset(54f, 0f), strokeWidth = 4.2f)
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF334155), Color(0xFF0F172A))),
        topLeft = Offset(-28f, -11f),
        size = Size(56f, 22f),
        cornerRadius = CornerRadius(4f, 4f)
    )
    // Iconic silver cathode band
    drawRect(MetalSilver, Offset(13f, -11f), Size(8f, 22f))
    drawMonoText("1N4007", -6f, -16f, Color(0xFF94A3B8), 10f)
}

private fun DrawScope.drawDcMotor(t: ComponentTelemetry, motorAngleDeg: Float) {
    drawLine(MetalSilver, Offset(-50f, 0f), Offset(-36f, 0f), strokeWidth = 4.5f)
    drawLine(MetalSilver, Offset(36f, 0f), Offset(50f, 0f), strokeWidth = 4.5f)
    // Outer brushed aluminum housing
    drawCircle(Color.Black.copy(0.45f), 38f, Offset(0f, 4f))
    drawCircle(
        brush = Brush.radialGradient(listOf(Color(0xFF94A3B8), Color(0xFF475569), Color(0xFF1E293B)), Offset(-6f, -6f)),
        radius = 36f,
        center = Offset.Zero
    )
    drawCircle(Color(0xFF0F172A), 29f, Offset.Zero)
    // Spinning 4-blade propeller rotor!
    rotate(degrees = motorAngleDeg, pivot = Offset.Zero) {
        val bladeColor = if (abs(t.motorSpeed) > 0.05f) CopperAmber else Color(0xFF64748B)
        for (i in 0 until 4) {
            rotate(degrees = i * 90f, pivot = Offset.Zero) {
                drawRoundRect(
                    color = bladeColor,
                    topLeft = Offset(-5f, -26f),
                    size = Size(10f, 22f),
                    cornerRadius = CornerRadius(5f, 5f)
                )
            }
        }
    }
    // Central brass shaft hub
    drawCircle(BrassGold, 8f, Offset.Zero)
    drawCircle(Color(0xFF1E293B), 3f, Offset.Zero)
    drawMonoText("M", 0f, -38f, Color(0xFFE2E8F0), 12f, bold = true)
}

private fun DrawScope.drawPiezoBuzzer(t: ComponentTelemetry, buzzerPulse: Float) {
    val active = t.brightness > 0.1f
    drawLine(MetalSilver, Offset(-44f, 18f), Offset(-28f, 18f), strokeWidth = 4f)
    drawLine(MetalSilver, Offset(28f, 18f), Offset(44f, 18f), strokeWidth = 4f)
    // Expanding acoustic sound wave rings when energized
    if (active) {
        for (i in 0..1) {
            val p = (buzzerPulse + i * 0.5f) % 1f
            drawCircle(
                color = ElectricCyan.copy(alpha = (1f - p) * 0.65f),
                radius = 30f + p * 32f,
                center = Offset(0f, -4f),
                style = Stroke(2.5f)
            )
        }
    }
    // Black piezo housing
    drawCircle(Color.Black.copy(0.45f), 32f, Offset(0f, 0f))
    drawCircle(Color(0xFF111827), 30f, Offset(0f, -4f))
    drawCircle(Color(0xFF334155), 30f, Offset(0f, -4f), style = Stroke(2f))
    // Inner brass diaphragm aperture
    drawCircle(Color(0xFF1E293B), 13f, Offset(0f, -4f))
    drawCircle(if (active) CopperAmber else BrassGold, 7.5f, Offset(0f, -4f))
    drawMonoText("+", -24f, -18f, Color(0xFFEF4444), 13f, bold = true)
}

private fun DrawScope.drawPanelMeter(isAmmeter: Boolean, valueText: String) {
    drawLine(MetalSilver, Offset(-52f, 14f), Offset(-42f, 14f), strokeWidth = 4f)
    drawLine(MetalSilver, Offset(42f, 14f), Offset(52f, 14f), strokeWidth = 4f)
    // Rugged square housing
    drawRoundRect(Color.Black.copy(0.45f), Offset(-42f, -34f), Size(86f, 70f), CornerRadius(9f, 9f))
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF283546), Color(0xFF141C25))),
        topLeft = Offset(-44f, -36f),
        size = Size(88f, 68f),
        cornerRadius = CornerRadius(9f, 9f)
    )
    drawRoundRect(if (isAmmeter) CopperAmber.copy(0.65f) else ElectricCyan.copy(0.65f), Offset(-44f, -36f), Size(88f, 68f), CornerRadius(9f, 9f), style = Stroke(2f))
    // Recessed LCD window
    drawRoundRect(LcdBacklightDark, Offset(-36f, -26f), Size(72f, 34f), CornerRadius(4f, 4f))
    drawMonoText(
        valueText,
        0f,
        -3f,
        if (isAmmeter) CopperAmber else LcdCyanText,
        16f,
        bold = true
    )
    drawMonoText(
        if (isAmmeter) "DC AMMETER" else "DC VOLTMETER",
        0f,
        22f,
        Color(0xFF94A3B8),
        9.5f,
        bold = true
    )
}

private fun DrawScope.drawHandheldMultimeter(c: CircuitComponent, t: ComponentTelemetry) {
    val hw = c.type.halfWidth
    val hh = c.type.halfHeight
    // Yellow protective rubber boot
    drawRoundRect(Color.Black.copy(0.5f), Offset(-hw + 3f, -hh + 6f), Size(hw * 2, hh * 2), CornerRadius(14f, 14f))
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFFFACC15), Color(0xFFEAB308), Color(0xFFCA8A04))),
        topLeft = Offset(-hw, -hh),
        size = Size(hw * 2, hh * 2),
        cornerRadius = CornerRadius(14f, 14f)
    )
    // Inner dark bezel
    drawRoundRect(Color(0xFF1E293B), Offset(-hw + 7f, -hh + 7f), Size(hw * 2 - 14f, hh * 2 - 14f), CornerRadius(9f, 9f))
    // Green-tinted backlit LCD screen
    drawRoundRect(LcdBacklightGreen, Offset(-36f, -52f), Size(72f, 36f), CornerRadius(4f, 4f))
    val reading = when (c.meterMode) {
        MultimeterMode.VOLTS -> String.format("%.2fV", t.voltageDrop)
        MultimeterMode.AMPS -> ElectronicsFormat.formatCurrentShort(t.currentA)
        MultimeterMode.OHMS -> t.ohmmeterReading?.let { ElectronicsFormat.formatResistance(it) } ?: "OL"
    }
    drawMonoText(reading, 0f, -29f, LcdInkDark, 15.5f, bold = true)
    drawMonoText(c.meterMode.label, 0f, -43f, LcdInkDark.copy(alpha = 0.7f), 9f, bold = true)

    // Mode dial selector
    val dialCenter = Offset(0f, 14f)
    drawCircle(Color(0xFF0F172A), 25f, dialCenter)
    drawCircle(Color(0xFF334155), 21f, dialCenter)
    val dialAngle = when (c.meterMode) {
        MultimeterMode.VOLTS -> -140.0
        MultimeterMode.AMPS -> -90.0
        MultimeterMode.OHMS -> -40.0
    } * PI / 180.0
    drawLine(
        WarningYellow,
        Offset(dialCenter.x - (cos(dialAngle) * 14).toFloat(), dialCenter.y - (sin(dialAngle) * 14).toFloat()),
        Offset(dialCenter.x + (cos(dialAngle) * 18).toFloat(), dialCenter.y + (sin(dialAngle) * 18).toFloat()),
        strokeWidth = 4.5f,
        cap = StrokeCap.Round
    )
    drawMonoText("V", -26f, -1f, Color(0xFF94A3B8), 10f, bold = true)
    drawMonoText("A", 0f, -13f, Color(0xFF94A3B8), 10f, bold = true)
    drawMonoText("Ω", 26f, -1f, Color(0xFF94A3B8), 10f, bold = true)
    // Jack labels
    drawMonoText("VΩ", -20f, 54f, Color(0xFFEF4444), 9f, bold = true)
    drawMonoText("COM", 20f, 54f, Color(0xFF94A3B8), 9f, bold = true)
}

private fun DrawScope.drawSchematicSymbol(
    c: CircuitComponent,
    t: ComponentTelemetry,
    motorAngleDeg: Float
) {
    val stroke = Stroke(width = 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val ink = Color(0xFFE2F1FF)
    when (c.type) {
        ComponentType.BATTERY_9V, ComponentType.BATTERY_AA, ComponentType.POWER_SUPPLY -> {
            val hw = c.type.halfWidth
            val p1 = c.type.terminalDefs[0]
            val p2 = c.type.terminalDefs[1]
            drawLine(ink, Offset(p1.offsetX, p1.offsetY), Offset(18f, p1.offsetY), strokeWidth = 3f)
            drawLine(ink, Offset(p2.offsetX, p2.offsetY), Offset(18f, p2.offsetY), strokeWidth = 3f)
            drawCircle(ink, 24f, Offset(-6f, 0f), style = stroke)
            drawLine(ink, Offset(-6f, -10f), Offset(-6f, 0f), strokeWidth = 3f)
            drawLine(ink, Offset(-11f, -5f), Offset(-1f, -5f), strokeWidth = 3f)
            drawLine(ink, Offset(-11f, 8f), Offset(-1f, 8f), strokeWidth = 3f)
            drawMonoText("${String.format("%.1f", c.voltage)}V", -6f, -32f, CopperAmber, 12f, bold = true)
            if (hw > 1000f) Unit // keep lint calm
        }
        ComponentType.GROUND -> drawGroundStake()
        ComponentType.RESISTOR -> {
            val p = Path().apply {
                moveTo(-60f, 0f); lineTo(-32f, 0f)
                lineTo(-26f, -12f); lineTo(-15f, 12f); lineTo(-5f, -12f)
                lineTo(5f, 12f); lineTo(15f, -12f); lineTo(26f, 12f); lineTo(32f, 0f); lineTo(60f, 0f)
            }
            drawPath(p, ink, style = stroke)
            drawMonoText(ElectronicsFormat.formatResistance(c.resistance), 0f, -18f, ink, 12f, bold = true)
        }
        ComponentType.POTENTIOMETER -> {
            val p = Path().apply {
                moveTo(-48f, 36f); lineTo(-48f, 0f); lineTo(-30f, 0f)
                lineTo(-24f, -12f); lineTo(-12f, 12f); lineTo(0f, -12f); lineTo(12f, 12f); lineTo(24f, -12f); lineTo(30f, 0f)
                lineTo(48f, 0f); lineTo(48f, 36f)
            }
            drawPath(p, ink, style = stroke)
            drawLine(CopperAmber, Offset(0f, 48f), Offset(0f, 12f), strokeWidth = 3f)
            drawMonoText("${(c.potPosition * 100).toInt()}%", 0f, -20f, CopperAmber, 12f, bold = true)
        }
        ComponentType.SWITCH, ComponentType.PUSH_BUTTON -> {
            val y = if (c.type == ComponentType.SWITCH) 6f else 0f
            val hw = c.type.halfWidth
            drawLine(ink, Offset(-hw, y), Offset(-20f, y), strokeWidth = 3f)
            drawLine(ink, Offset(20f, y), Offset(hw, y), strokeWidth = 3f)
            drawLine(
                if (c.switchClosed) SafeGreen else CopperAmber,
                Offset(-20f, y),
                if (c.switchClosed) Offset(20f, y) else Offset(14f, y - 22f),
                strokeWidth = 3.5f,
                cap = StrokeCap.Round
            )
            drawCircle(ink, 4.5f, Offset(-20f, y))
            drawCircle(ink, 4.5f, Offset(20f, y))
        }
        ComponentType.FUSE -> {
            drawLine(ink, Offset(-54f, 0f), Offset(54f, 0f), strokeWidth = 2.5f)
            drawRect(if (c.blown || t.isBlown) DangerRed else ink, Offset(-24f, -10f), Size(48f, 20f), style = stroke)
            drawMonoText(if (c.blown || t.isBlown) "OPEN" else "${c.ratedCurrentA}A", 0f, -16f, ink, 11f, bold = true)
        }
        ComponentType.CAPACITOR -> {
            drawLine(ink, Offset(-52f, 0f), Offset(-7f, 0f), strokeWidth = 3f)
            drawLine(ink, Offset(7f, 0f), Offset(52f, 0f), strokeWidth = 3f)
            drawLine(ink, Offset(-7f, -20f), Offset(-7f, 20f), strokeWidth = 4f)
            drawLine(ink, Offset(7f, -20f), Offset(7f, 20f), strokeWidth = 4f)
            drawMonoText(ElectronicsFormat.formatCapacitance(c.capacitanceUf), 0f, -24f, ElectricCyan, 11f, bold = true)
        }
        ComponentType.BREADBOARD -> {
            val hw = c.type.halfWidth
            val hh = c.type.halfHeight
            drawRoundRect(ink.copy(alpha = 0.75f), Offset(-hw, -hh), Size(hw * 2, hh * 2), CornerRadius(10f, 10f), style = stroke)
            // Internal horizontal bus rails
            drawLine(Color(0xFFEF4444), Offset(-114f, -98f), Offset(114f, -98f), strokeWidth = 2.4f)
            drawLine(ElectricCyan, Offset(-114f, -68f), Offset(114f, -68f), strokeWidth = 2.4f)
            drawLine(ElectricCyan, Offset(-114f, 68f), Offset(114f, 68f), strokeWidth = 2.4f)
            drawLine(Color(0xFFEF4444), Offset(-114f, 98f), Offset(114f, 98f), strokeWidth = 2.4f)
            // Center DIP trench divider
            drawLine(ink.copy(alpha = 0.4f), Offset(-hw + 12f, 0f), Offset(hw - 12f, 0f), strokeWidth = 1.6f)
            drawMonoText("BREADBOARD", 0f, -44f, ink, 11f, bold = true)
        }
        ComponentType.BULB -> {
            drawLine(ink, Offset(-44f, 24f), Offset(-20f, 24f), strokeWidth = 3f)
            drawLine(ink, Offset(20f, 24f), Offset(44f, 24f), strokeWidth = 3f)
            drawLine(ink, Offset(-20f, 24f), Offset(-14f, 12f), strokeWidth = 3f)
            drawLine(ink, Offset(20f, 24f), Offset(14f, 12f), strokeWidth = 3f)
            drawCircle(if (t.brightness > 0.1f) CopperAmber.copy(0.35f) else Color.Transparent, 22f, Offset(0f, -4f))
            drawCircle(ink, 22f, Offset(0f, -4f), style = stroke)
            drawLine(ink, Offset(-15f, -19f), Offset(15f, 11f), strokeWidth = 2.8f)
            drawLine(ink, Offset(-15f, 11f), Offset(15f, -19f), strokeWidth = 2.8f)
        }
        ComponentType.LED, ComponentType.DIODE -> {
            val hw = c.type.halfWidth
            drawLine(ink, Offset(-hw, 0f), Offset(hw, 0f), strokeWidth = 3f)
            val tri = Path().apply { moveTo(-14f, -15f); lineTo(-14f, 15f); lineTo(14f, 0f); close() }
            drawPath(tri, if (c.type == ComponentType.LED && t.brightness > 0.1f) Color(c.ledColor.colorHex) else Color.Transparent)
            drawPath(tri, ink, style = stroke)
            drawLine(ink, Offset(14f, -15f), Offset(14f, 15f), strokeWidth = 3.5f)
        }
        ComponentType.DC_MOTOR -> {
            drawLine(ink, Offset(-50f, 0f), Offset(-26f, 0f), strokeWidth = 3f)
            drawLine(ink, Offset(26f, 0f), Offset(50f, 0f), strokeWidth = 3f)
            drawCircle(ink, 26f, Offset.Zero, style = stroke)
            drawMonoText("M", 0f, 7f, if (abs(t.motorSpeed) > 0.05f) CopperAmber else ink, 22f, bold = true)
            if (motorAngleDeg < -9999f) Unit
        }
        ComponentType.BUZZER -> {
            drawLine(ink, Offset(-44f, 18f), Offset(-18f, 18f), strokeWidth = 3f)
            drawLine(ink, Offset(18f, 18f), Offset(44f, 18f), strokeWidth = 3f)
            drawCircle(ink, 22f, Offset(0f, -4f), style = stroke)
            drawMonoText("BZ", 0f, 3f, if (t.brightness > 0.1f) ElectricCyan else ink, 16f, bold = true)
        }
        ComponentType.AMMETER, ComponentType.VOLTMETER -> {
            val isA = c.type == ComponentType.AMMETER
            drawLine(ink, Offset(-52f, 14f), Offset(-24f, 14f), strokeWidth = 3f)
            drawLine(ink, Offset(24f, 14f), Offset(52f, 14f), strokeWidth = 3f)
            drawCircle(if (isA) CopperAmber else ElectricCyan, 24f, Offset.Zero, style = stroke)
            drawMonoText(if (isA) "A" else "V", 0f, 7f, if (isA) CopperAmber else ElectricCyan, 20f, bold = true)
            val txt = if (isA) ElectronicsFormat.formatCurrentShort(t.currentA) else String.format("%.2fV", t.voltageDrop)
            drawMonoText(txt, 0f, -32f, ink, 12f, bold = true)
        }
        ComponentType.MULTIMETER -> {
            drawRoundRect(WarningYellow, Offset(-34f, -42f), Size(68f, 84f), CornerRadius(8f, 8f), style = stroke)
            drawLine(ink, Offset(-20f, 42f), Offset(-20f, 68f), strokeWidth = 3f)
            drawLine(ink, Offset(20f, 42f), Offset(20f, 68f), strokeWidth = 3f)
            drawMonoText("DMM", 0f, -14f, WarningYellow, 13f, bold = true)
            val reading = when (c.meterMode) {
                MultimeterMode.VOLTS -> String.format("%.2fV", t.voltageDrop)
                MultimeterMode.AMPS -> ElectronicsFormat.formatCurrentShort(t.currentA)
                MultimeterMode.OHMS -> t.ohmmeterReading?.let { ElectronicsFormat.formatResistance(it) } ?: "OL"
            }
            drawMonoText(reading, 0f, 12f, ink, 14f, bold = true)
        }
    }
}

private fun DrawScope.drawMonoText(
    text: String,
    x: Float,
    y: Float,
    color: Color,
    sizePx: Float,
    bold: Boolean = false
) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = android.graphics.Color.argb(
            (color.alpha * 255).toInt(),
            (color.red * 255).toInt(),
            (color.green * 255).toInt(),
            (color.blue * 255).toInt()
        )
        textSize = sizePx
        textAlign = Paint.Align.CENTER
        typeface = if (bold) Typeface.MONOSPACE.let { Typeface.create(it, Typeface.BOLD) } else Typeface.MONOSPACE
    }
    drawContext.canvas.nativeCanvas.drawText(text, x, y, paint)
}
