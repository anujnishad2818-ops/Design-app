package com.example.chip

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
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import com.example.ui.theme.BrassGold
import com.example.ui.theme.CopperAmber
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MetalSilver
import com.example.ui.theme.SafeGreen
import kotlin.math.abs

private val TraceHigh = Color(0xFF22C55E)
private val TraceLow = Color(0xFF3A4E63)
private val DiePackageDark = Color(0xFF131A24)
private val DiePackageEdge = Color(0xFF2E4054)

fun DrawScope.drawChipTrace(
    start: Offset,
    end: Offset,
    isHigh: Boolean,
    isSelected: Boolean,
    isPreview: Boolean = false
) {
    // Orthogonal Manhattan silicon metal routing
    val midX = start.x + (end.x - start.x) * 0.5f
    val path = Path().apply {
        moveTo(start.x, start.y)
        lineTo(midX, start.y)
        lineTo(midX, end.y)
        lineTo(end.x, end.y)
    }

    if (isSelected) {
        drawPath(path, ElectricCyan.copy(alpha = 0.45f), style = Stroke(12f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    } else if (isHigh && !isPreview) {
        drawPath(path, TraceHigh.copy(alpha = 0.34f), style = Stroke(11f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }

    val strokeColor = when {
        isPreview -> CopperAmber.copy(alpha = 0.8f)
        isSelected -> ElectricCyan
        isHigh -> TraceHigh
        else -> TraceLow
    }
    drawPath(path, strokeColor, style = Stroke(width = if (isHigh || isSelected) 4.4f else 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))

    // Gold via dots at bends
    drawCircle(strokeColor, if (isHigh) 4.2f else 3.0f, Offset(midX, start.y))
    drawCircle(strokeColor, if (isHigh) 4.2f else 3.0f, Offset(midX, end.y))
}

fun distanceToChipTrace(point: Offset, start: Offset, end: Offset): Float {
    val midX = start.x + (end.x - start.x) * 0.5f
    val p1 = Offset(midX, start.y)
    val p2 = Offset(midX, end.y)
    return minOf(
        segDist(point, start, p1),
        segDist(point, p1, p2),
        segDist(point, p2, end)
    )
}

private fun segDist(p: Offset, a: Offset, b: Offset): Float {
    val abx = b.x - a.x
    val aby = b.y - a.y
    val lenSq = abx * abx + aby * aby
    if (lenSq < 1e-4f) return kotlin.math.hypot(p.x - a.x, p.y - a.y)
    val t = (((p.x - a.x) * abx + (p.y - a.y) * aby) / lenSq).coerceIn(0f, 1f)
    return kotlin.math.hypot(p.x - (a.x + t * abx), p.y - (a.y + t * aby))
}

fun DrawScope.drawChipNode(
    node: ChipNode,
    sim: ChipSimulationState,
    isSelected: Boolean,
    hoveredPin: ChipPinRef?,
    isTraceMode: Boolean
) {
    translate(left = node.x, top = node.y) {
        val hw = node.type.halfWidth
        val hh = node.type.halfHeight

        if (isSelected) {
            drawRoundRect(
                color = ElectricCyan.copy(alpha = 0.14f),
                topLeft = Offset(-hw - 8f, -hh - 8f),
                size = Size((hw + 8f) * 2, (hh + 8f) * 2),
                cornerRadius = CornerRadius(12f, 12f)
            )
            drawRoundRect(
                color = ElectricCyan,
                topLeft = Offset(-hw - 8f, -hh - 8f),
                size = Size((hw + 8f) * 2, (hh + 8f) * 2),
                cornerRadius = CornerRadius(12f, 12f),
                style = Stroke(2.2f)
            )
        }

        when (node.type) {
            ChipNodeType.INPUT_PIN -> drawInputPad(node, sim.isHigh(node.id, "out"))
            ChipNodeType.CLOCK -> drawClockPad(node, sim.isHigh(node.id, "out"))
            ChipNodeType.OUTPUT_LED -> drawOutputLed(sim.isHigh(node.id, "in"))
            ChipNodeType.SEVEN_SEG -> drawSevenSegment(sim.hexDisplayValues[node.id] ?: 0)
            ChipNodeType.AND -> drawAndGate(sim.isHigh(node.id, "y"))
            ChipNodeType.OR -> drawOrGate(sim.isHigh(node.id, "y"), xorBar = false, negated = false)
            ChipNodeType.NOT -> drawNotGate(sim.isHigh(node.id, "y"))
            ChipNodeType.NAND -> {
                drawAndGate(sim.isHigh(node.id, "y"), negated = true)
            }
            ChipNodeType.NOR -> drawOrGate(sim.isHigh(node.id, "y"), xorBar = false, negated = true)
            ChipNodeType.XOR -> drawOrGate(sim.isHigh(node.id, "y"), xorBar = true, negated = false)
            ChipNodeType.HALF_ADDER,
            ChipNodeType.FULL_ADDER,
            ChipNodeType.MUX_2TO1,
            ChipNodeType.SR_LATCH,
            ChipNodeType.D_FLIP_FLOP -> drawDipIcPackage(node, sim)
        }

        // Draw crisp silicon input/output pins
        node.type.pins.forEach { p ->
            val ref = ChipPinRef(node.id, p.id)
            val high = sim.pinValues[ref] == true
            val isHover = hoveredPin == ref
            val pos = Offset(p.offsetX, p.offsetY)
            if (isHover || isTraceMode) {
                drawCircle(
                    color = (if (p.isOutput) CopperAmber else ElectricCyan).copy(alpha = if (isHover) 0.45f else 0.18f),
                    radius = if (isHover) 14f else 10.5f,
                    center = pos
                )
            }
            drawCircle(color = Color(0xFF070C12), radius = 7.8f, center = pos)
            drawCircle(
                color = when {
                    high -> TraceHigh
                    p.isOutput -> CopperAmber
                    else -> ElectricCyan
                },
                radius = 5.6f,
                center = pos
            )
            drawCircle(color = Color.White.copy(alpha = 0.7f), radius = 1.9f, center = pos)
        }

        // Label below node
        drawChipText(node.label, 0f, hh + 20f, if (isSelected) ElectricCyan else Color(0xFFCBD5E1), 15f, bold = true)
    }
}

private fun DrawScope.drawInputPad(node: ChipNode, isHigh: Boolean) {
    val hw = node.type.halfWidth
    val hh = node.type.halfHeight
    drawRoundRect(
        color = if (isHigh) TraceHigh.copy(alpha = 0.2f) else DiePackageDark,
        topLeft = Offset(-hw, -hh),
        size = Size(hw * 2 - 4f, hh * 2),
        cornerRadius = CornerRadius(10f, 10f)
    )
    drawRoundRect(
        color = if (isHigh) TraceHigh else DiePackageEdge,
        topLeft = Offset(-hw, -hh),
        size = Size(hw * 2 - 4f, hh * 2),
        cornerRadius = CornerRadius(10f, 10f),
        style = Stroke(2.2f)
    )
    drawChipText(
        if (isHigh) "1" else "0",
        -2f,
        8f,
        if (isHigh) TraceHigh else Color(0xFF94A3B8),
        24f,
        bold = true
    )
}

private fun DrawScope.drawClockPad(node: ChipNode, isHigh: Boolean) {
    val hw = node.type.halfWidth
    val hh = node.type.halfHeight
    drawRoundRect(
        color = if (isHigh) CopperAmber.copy(alpha = 0.2f) else DiePackageDark,
        topLeft = Offset(-hw, -hh),
        size = Size(hw * 2 - 4f, hh * 2),
        cornerRadius = CornerRadius(10f, 10f)
    )
    drawRoundRect(
        color = if (isHigh) CopperAmber else DiePackageEdge,
        topLeft = Offset(-hw, -hh),
        size = Size(hw * 2 - 4f, hh * 2),
        cornerRadius = CornerRadius(10f, 10f),
        style = Stroke(2.2f)
    )
    // Square-wave clock icon
    val waveColor = if (isHigh) CopperAmber else ElectricCyan
    val p = Path().apply {
        moveTo(-24f, 8f); lineTo(-24f, -8f); lineTo(-10f, -8f); lineTo(-10f, 8f)
        lineTo(4f, 8f); lineTo(4f, -8f); lineTo(18f, -8f); lineTo(18f, 8f)
    }
    drawPath(p, waveColor, style = Stroke(2.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawChipText("${node.clockHz}Hz", -2f, 20f, Color(0xFF94A3B8), 9f)
}

private fun DrawScope.drawOutputLed(isHigh: Boolean) {
    if (isHigh) {
        drawCircle(
            brush = Brush.radialGradient(listOf(TraceHigh.copy(0.75f), TraceHigh.copy(0.18f), Color.Transparent), Offset(4f, 0f), 42f),
            radius = 42f,
            center = Offset(4f, 0f)
        )
    }
    drawLine(MetalSilver, Offset(-34f, 0f), Offset(-14f, 0f), strokeWidth = 3f)
    drawCircle(DiePackageEdge, 22f, Offset(4f, 0f))
    drawCircle(if (isHigh) TraceHigh else Color(0xFF1F2937), 18f, Offset(4f, 0f))
    drawChipText(if (isHigh) "1" else "0", 4f, 7f, if (isHigh) Color(0xFF04220F) else Color(0xFF94A3B8), 19f, bold = true)
}

private fun DrawScope.drawSevenSegment(value: Int) {
    val hw = 46f
    val hh = 62f
    drawRoundRect(DiePackageDark, Offset(-hw + 4f, -hh), Size(hw * 2 - 4f, hh * 2), CornerRadius(10f, 10f))
    drawRoundRect(DiePackageEdge, Offset(-hw + 4f, -hh), Size(hw * 2 - 4f, hh * 2), CornerRadius(10f, 10f), style = Stroke(2f))
    // 7-segment table for 0..F (bits: a,b,c,d,e,f,g)
    val segs = arrayOf(
        booleanArrayOf(true, true, true, true, true, true, false),     // 0
        booleanArrayOf(false, true, true, false, false, false, false), // 1
        booleanArrayOf(true, true, false, true, true, false, true),    // 2
        booleanArrayOf(true, true, true, true, false, false, true),    // 3
        booleanArrayOf(false, true, true, false, false, true, true),   // 4
        booleanArrayOf(true, false, true, true, false, true, true),    // 5
        booleanArrayOf(true, false, true, true, true, true, true),     // 6
        booleanArrayOf(true, true, true, false, false, false, false),  // 7
        booleanArrayOf(true, true, true, true, true, true, true),      // 8
        booleanArrayOf(true, true, true, true, false, true, true),     // 9
        booleanArrayOf(true, true, true, false, true, true, true),     // A
        booleanArrayOf(false, false, true, true, true, true, true),    // b
        booleanArrayOf(true, false, false, true, true, true, false),   // C
        booleanArrayOf(false, true, true, true, true, false, true),    // d
        booleanArrayOf(true, false, false, true, true, true, true),    // E
        booleanArrayOf(true, false, false, false, true, true, true)    // F
    )[value.coerceIn(0, 15)]

    val onCol = Color(0xFF38BDF8)
    val offCol = Color(0xFF1F2B38)
    val cx = 4f
    // a, b, c, d, e, f, g
    drawLine(if (segs[0]) onCol else offCol, Offset(cx - 14f, -34f), Offset(cx + 14f, -34f), strokeWidth = 6f, cap = StrokeCap.Round)
    drawLine(if (segs[1]) onCol else offCol, Offset(cx + 18f, -29f), Offset(cx + 18f, -4f), strokeWidth = 6f, cap = StrokeCap.Round)
    drawLine(if (segs[2]) onCol else offCol, Offset(cx + 18f, 4f), Offset(cx + 18f, 29f), strokeWidth = 6f, cap = StrokeCap.Round)
    drawLine(if (segs[3]) onCol else offCol, Offset(cx - 14f, 34f), Offset(cx + 14f, 34f), strokeWidth = 6f, cap = StrokeCap.Round)
    drawLine(if (segs[4]) onCol else offCol, Offset(cx - 18f, 4f), Offset(cx - 18f, 29f), strokeWidth = 6f, cap = StrokeCap.Round)
    drawLine(if (segs[5]) onCol else offCol, Offset(cx - 18f, -29f), Offset(cx - 18f, -4f), strokeWidth = 6f, cap = StrokeCap.Round)
    drawLine(if (segs[6]) onCol else offCol, Offset(cx - 14f, 0f), Offset(cx + 14f, 0f), strokeWidth = 6f, cap = StrokeCap.Round)
    // Pin numerals on left edge
    drawChipText("8", -33f, -31f, Color(0xFF64748B), 9f)
    drawChipText("4", -33f, -8f, Color(0xFF64748B), 9f)
    drawChipText("2", -33f, 16f, Color(0xFF64748B), 9f)
    drawChipText("1", -33f, 40f, Color(0xFF64748B), 9f)
}

private fun DrawScope.drawAndGate(high: Boolean, negated: Boolean = false) {
    val bodyStroke = if (high) TraceHigh else Color(0xFFCBD5E1)
    val endX = if (negated) 24f else 30f
    // Leads
    drawLine(MetalSilver, Offset(-44f, -14f), Offset(-26f, -14f), strokeWidth = 2.8f)
    drawLine(MetalSilver, Offset(-44f, 14f), Offset(-26f, 14f), strokeWidth = 2.8f)
    drawLine(bodyStroke, Offset(if (negated) 36f else endX, 0f), Offset(if (negated) 46f else 44f, 0f), strokeWidth = 2.8f)

    val p = Path().apply {
        moveTo(-26f, -24f)
        lineTo(0f, -24f)
        cubicTo(endX, -24f, endX, 24f, 0f, 24f)
        lineTo(-26f, 24f)
        close()
    }
    drawPath(p, if (high) TraceHigh.copy(alpha = 0.16f) else DiePackageDark)
    drawPath(p, bodyStroke, style = Stroke(3f, join = StrokeJoin.Round))
    if (negated) {
        drawCircle(DiePackageDark, 6f, Offset(30f, 0f))
        drawCircle(bodyStroke, 6f, Offset(30f, 0f), style = Stroke(2.6f))
    }
    drawChipText(if (negated) "NAND" else "AND", -8f, 5f, Color(0xFF94A3B8), 10f, bold = true)
}

private fun DrawScope.drawOrGate(high: Boolean, xorBar: Boolean, negated: Boolean) {
    val bodyStroke = if (high) TraceHigh else Color(0xFFCBD5E1)
    val hw = if (xorBar || negated) 46f else 44f
    val tipX = if (negated) 24f else 30f
    drawLine(MetalSilver, Offset(-hw, -14f), Offset(-20f, -14f), strokeWidth = 2.8f)
    drawLine(MetalSilver, Offset(-hw, 14f), Offset(-20f, 14f), strokeWidth = 2.8f)
    drawLine(bodyStroke, Offset(if (negated) 36f else tipX, 0f), Offset(hw, 0f), strokeWidth = 2.8f)

    if (xorBar) {
        val bar = Path().apply {
            moveTo(-31f, -24f)
            quadraticTo(-18f, 0f, -31f, 24f)
        }
        drawPath(bar, bodyStroke, style = Stroke(3f, cap = StrokeCap.Round))
    }

    val p = Path().apply {
        moveTo(-24f, -24f)
        quadraticTo(6f, -24f, tipX, 0f)
        quadraticTo(6f, 24f, -24f, 24f)
        quadraticTo(-11f, 0f, -24f, -24f)
        close()
    }
    drawPath(p, if (high) TraceHigh.copy(alpha = 0.16f) else DiePackageDark)
    drawPath(p, bodyStroke, style = Stroke(3f, join = StrokeJoin.Round))
    if (negated) {
        drawCircle(DiePackageDark, 6f, Offset(30f, 0f))
        drawCircle(bodyStroke, 6f, Offset(30f, 0f), style = Stroke(2.6f))
    }
    drawChipText(when {
        xorBar -> "XOR"
        negated -> "NOR"
        else -> "OR"
    }, -4f, 5f, Color(0xFF94A3B8), 10f, bold = true)
}

private fun DrawScope.drawNotGate(high: Boolean) {
    val bodyStroke = if (high) TraceHigh else Color(0xFFCBD5E1)
    drawLine(MetalSilver, Offset(-38f, 0f), Offset(-22f, 0f), strokeWidth = 2.8f)
    drawLine(bodyStroke, Offset(24f, 0f), Offset(38f, 0f), strokeWidth = 2.8f)
    val p = Path().apply {
        moveTo(-22f, -18f)
        lineTo(12f, 0f)
        lineTo(-22f, 18f)
        close()
    }
    drawPath(p, if (high) TraceHigh.copy(alpha = 0.16f) else DiePackageDark)
    drawPath(p, bodyStroke, style = Stroke(3f, join = StrokeJoin.Round))
    drawCircle(DiePackageDark, 6f, Offset(18f, 0f))
    drawCircle(bodyStroke, 6f, Offset(18f, 0f), style = Stroke(2.6f))
}

private fun DrawScope.drawDipIcPackage(node: ChipNode, sim: ChipSimulationState) {
    val hw = node.type.halfWidth - 6f
    val hh = node.type.halfHeight
    // Metallic gold/silver DIP lead legs
    node.type.pins.forEach { p ->
        val xStart = if (p.isOutput) hw else -hw
        drawLine(MetalSilver, Offset(xStart, p.offsetY), Offset(p.offsetX, p.offsetY), strokeWidth = 4f)
    }
    // Shadow
    drawRoundRect(Color.Black.copy(0.5f), Offset(-hw + 3f, -hh + 6f), Size(hw * 2, hh * 2), CornerRadius(6f, 6f))
    // Black epoxy silicon IC package
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF232C3A), Color(0xFF141A24), Color(0xFF0D1117))),
        topLeft = Offset(-hw, -hh),
        size = Size(hw * 2, hh * 2),
        cornerRadius = CornerRadius(6f, 6f)
    )
    drawRoundRect(BrassGold.copy(alpha = 0.45f), Offset(-hw, -hh), Size(hw * 2, hh * 2), CornerRadius(6f, 6f), style = Stroke(1.8f))
    // Iconic top Pin-1 half-moon notch
    drawCircle(Color(0xFF090F17), 7f, Offset(0f, -hh))
    drawCircle(BrassGold, 2.8f, Offset(-hw + 9f, -hh + 9f))

    // Center chip silkscreen name
    drawChipText(node.type.shortName.uppercase(), 0f, 4f, BrassGold, 11f, bold = true)

    // Pin labels inside the package
    node.type.pins.forEach { p ->
        val lx = if (p.isOutput) hw - 14f else -hw + 14f
        val high = sim.pinValues[ChipPinRef(node.id, p.id)] == true
        drawChipText(p.label, lx, p.offsetY + 4f, if (high) TraceHigh else Color(0xFF94A3B8), 9.5f, bold = high)
    }
}

private fun DrawScope.drawChipText(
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
        typeface = if (bold) Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) else Typeface.MONOSPACE
    }
    drawContext.canvas.nativeCanvas.drawText(text, x, y, paint)
}
