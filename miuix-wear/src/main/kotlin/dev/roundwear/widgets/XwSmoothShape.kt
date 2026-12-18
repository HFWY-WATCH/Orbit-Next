package dev.roundwear.widgets

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.*

/** Equal-radius variant of SmoothPathProvider, including collapse on a short edge. */
data class XwSmoothShape(val radius: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val r = with(density) { radius.toPx() }.coerceIn(0f, size.minDimension / 2)
        if (r == 0f) return Outline.Rectangle(Rect(Offset.Zero, size))
        val horizontal = shoulder(size.width, r)
        val vertical = shoulder(size.height, r)
        val path = Path()
        for (i in 0..3) {
            val a = if (i % 2 == 0) horizontal else vertical
            val b = if (i % 2 == 0) vertical else horizontal
            fun point(u: Float, v: Float) = when (i) {
                0 -> Offset(size.width - u, v)
                1 -> Offset(size.width - v, size.height - u)
                2 -> Offset(u, size.height - v)
                else -> Offset(v, u)
            }
            fun curve(p: Offset, q: Offset, end: Offset) = path.cubicTo(p.x, p.y, q.x, q.y, end.x, end.y)
            val start = point(a.flatEnd, 0f)
            if (i == 0) path.moveTo(start.x, start.y) else path.lineTo(start.x, start.y)
            curve(point(a.control, 0f), point(a.tangent, 0f), point(a.arcAlong, a.arcAcross))
            val center = point(r, r)
            path.arcTo(Rect(center, r), 270f + 90f * i + a.degrees, 90f - a.degrees - b.degrees, false)
            curve(point(0f, b.tangent), point(0f, b.control), point(0f, b.flatEnd))
        }
        path.close()
        return Outline.Generic(path)
    }

    private data class Shoulder(val tangent: Float, val control: Float, val flatEnd: Float,
                                val arcAlong: Float, val arcAcross: Float, val degrees: Float)

    private fun shoulder(side: Float, radius: Float): Shoulder {
        val ksi = .46
        val smooth = min(.6, ((side / (2 * radius) - 1) / ksi).coerceAtLeast(0.0))
        val theta = smooth * PI / 4
        val halfTan = tan(theta / 2)
        val tangent = (1 - halfTan) * radius
        val x = 1.5 * radius * halfTan / (cos(theta) + 1)
        val k = if (theta == 0.0) 0.0 else 2 * (cos(theta) + 1) * (halfTan + smooth * ksi * ksi) / (3 * halfTan) - 1
        return Shoulder(tangent.toFloat(), (tangent + x).toFloat(), (tangent + x + k * x).toFloat(),
            ((1 - sin(theta)) * radius).toFloat(), ((1 - cos(theta)) * radius).toFloat(), Math.toDegrees(theta).toFloat())
    }
}
