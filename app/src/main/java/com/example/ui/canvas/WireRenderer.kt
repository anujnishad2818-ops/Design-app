package com.example.ui.canvas

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.model.FlowMode
import com.example.model.WireColor
import com.example.ui.theme.BrassGold
import com.example.ui.theme.CopperAmber
import com.example.ui.theme.DangerRed
import com.example.ui.theme.ElectricCyan
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min

/** Compute natural catenary-like cubic Bezier control points for realistic jumper wires. */
fun computeWireControlPoints(
    start: Offset,
    end: Offset,
    schematicMode: Boolean
): Pair<Offset, Offset> {
    val dx = end.x - start.x
    val dy = end.y - start.y
    val dist = hypot(dx, dy).coerceAtLeast(1f)
    if (schematicMode) {
        // Crisp orthogonal-feel routing in schematic mode
        val midX = start.x + dx * 0.5f
        return Offset(midX, start.y) to Offset(midX, end.y)
    }
    // Realistic gentle gravity sag proportional to span
    val sag = min(90f, dist * 0.24f) + 14f
    val c1 = Offset(start.x + dx * 0.25f, start.y + dy * 0.25f + sag)
    val c2 = Offset(start.x + dx * 0.75f, start.y + dy * 0.75f + sag)
    return c1 to c2
}

fun evalCubicBezier(p0: Offset, p1: Offset, p2: Offset, p3: Offset, t: Float): Offset {
    val u = 1f - t
    val tt = t * t
    val uu = u * u
    val uuu = uu * u
    val ttt = tt * t
    return Offset(
        x = uuu * p0.x + 3f * uu * t * p1.x + 3f * u * tt * p2.x + ttt * p3.x,
        y = uuu * p0.y + 3f * uu * t * p1.y + 3f * u * tt * p2.y + ttt * p3.y
    )
}

/** Distance from a point to a curved wire for accurate tap selection. */
fun distanceToWire(
    point: Offset,
    start: Offset,
    end: Offset,
    schematicMode: Boolean
): Float {
    val (c1, c2) = computeWireControlPoints(start, end, schematicMode)
    var best = Float.MAX_VALUE
    val steps = 20
    var prev = start
    for (i in 1..steps) {
        val t = i.toFloat() / steps
        val cur = evalCubicBezier(start, c1, c2, end, t)
        val d = pointToSegmentDistance(point, prev, cur)
        if (d < best) best = d
        prev = cur
    }
    return best
}

private fun pointToSegmentDistance(p: Offset, a: Offset, b: Offset): Float {
    val abx = b.x - a.x
    val aby = b.y - a.y
    val lenSq = abx * abx + aby * aby
    if (lenSq < 1e-4f) return hypot(p.x - a.x, p.y - a.y)
    val t = (((p.x - a.x) * abx + (p.y - a.y) * aby) / lenSq).coerceIn(0f, 1f)
    val px = a.x + t * abx
    val py = a.y + t * aby
    return hypot(p.x - px, p.y - py)
}

fun DrawScope.drawJumperWire(
    start: Offset,
    end: Offset,
    color: WireColor,
    currentA: Double,
    isSelected: Boolean,
    isShorted: Boolean,
    isPreview: Boolean = false,
    flowMode: FlowMode = FlowMode.CONVENTIONAL,
    flowPhase: Float = 0f,
    schematicMode: Boolean = false
) {
    val (c1, c2) = computeWireControlPoints(start, end, schematicMode)
    val path = Path().apply {
        moveTo(start.x, start.y)
        cubicTo(c1.x, c1.y, c2.x, c2.y, end.x, end.y)
    }

    val absI = abs(currentA)

    // Drop shadow underneath cable on ESD mat (practical mode only)
    if (!schematicMode && !isPreview) {
        val shadowPath = Path().apply {
            moveTo(start.x, start.y + 7f)
            cubicTo(c1.x, c1.y + 12f, c2.x, c2.y + 12f, end.x, end.y + 7f)
        }
        drawPath(
            path = shadowPath,
            color = Color.Black.copy(alpha = 0.42f),
            style = Stroke(width = 9f, cap = StrokeCap.Round)
        )
    }

    // Selection or short-circuit outer glow
    if (isSelected) {
        drawPath(
            path = path,
            color = ElectricCyan.copy(alpha = 0.55f),
            style = Stroke(width = 16f, cap = StrokeCap.Round)
        )
    } else if (isShorted && absI > 2.5) {
        drawPath(
            path = path,
            color = DangerRed.copy(alpha = 0.48f),
            style = Stroke(width = 16f, cap = StrokeCap.Round)
        )
    }

    val baseStroke = if (schematicMode) 3.5f else 7.2f
    val wireAlpha = if (isPreview) 0.72f else 1f
    val jacketColor = if (schematicMode) {
        if (isShorted && absI > 2.5) DangerRed else color.highlightColor
    } else {
        color.color
    }

    // Outer insulation jacket
    drawPath(
        path = path,
        color = jacketColor.copy(alpha = wireAlpha),
        style = Stroke(width = baseStroke, cap = StrokeCap.Round)
    )

    // Glossy PVC insulation specular highlight ridge
    if (!schematicMode) {
        drawPath(
            path = path,
            color = color.highlightColor.copy(alpha = 0.48f * wireAlpha),
            style = Stroke(width = 2.2f, cap = StrokeCap.Round)
        )
    }

    // Live animated current/electron flow markers along the cable
    if (!isPreview && flowMode != FlowMode.OFF && absI > 0.001) {
        val span = hypot(end.x - start.x, end.y - start.y)
        val dotCount = (span / 48f).toInt().coerceIn(2, 12)
        // Conventional flows + -> -, Electron flows - -> +
        val dirSign = when (flowMode) {
            FlowMode.CONVENTIONAL -> if (currentA >= 0) 1f else -1f
            FlowMode.ELECTRON -> if (currentA >= 0) -1f else 1f
            FlowMode.OFF -> 0f
        }
        val speedFactor = (0.35 + (absI * 2.2)).coerceIn(0.35, 3.6).toFloat()
        val rawPhase = (flowPhase * speedFactor * dirSign)
        val dotColor = when {
            isShorted && absI > 2.5 -> DangerRed
            flowMode == FlowMode.ELECTRON -> ElectricCyan
            else -> CopperAmber
        }

        for (i in 0 until dotCount) {
            val baseT = i.toFloat() / dotCount
            var t = (baseT + rawPhase) % 1f
            if (t < 0f) t += 1f
            val pt = evalCubicBezier(start, c1, c2, end, t)
            // Soft outer halo
            drawCircle(
                color = dotColor.copy(alpha = 0.45f),
                radius = 6.2f,
                center = pt
            )
            // Bright core bead
            drawCircle(
                color = Color.White.copy(alpha = 0.92f),
                radius = 2.6f,
                center = pt
            )
        }
    }

    // Metallic connector boots / banana plugs at both ends
    if (!schematicMode) {
        drawConnectorBoot(start, jacketColor)
        drawConnectorBoot(end, jacketColor)
    } else {
        drawCircle(color = jacketColor, radius = 4.5f, center = start)
        drawCircle(color = jacketColor, radius = 4.5f, center = end)
    }
}

private fun DrawScope.drawConnectorBoot(pt: Offset, jacketColor: Color) {
    drawCircle(color = Color.Black.copy(alpha = 0.5f), radius = 8.5f, center = Offset(pt.x, pt.y + 1.5f))
    drawCircle(color = BrassGold, radius = 6.8f, center = pt)
    drawCircle(color = jacketColor, radius = 4.2f, center = pt)
    drawCircle(color = Color.White.copy(alpha = 0.5f), radius = 1.6f, center = Offset(pt.x - 1.2f, pt.y - 1.2f))
}
