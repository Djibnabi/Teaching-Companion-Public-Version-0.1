package com.teacher.companion

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Blue boy / pink girl pictogram. Faded when not selected. */
@Composable
fun GenderIcon(girl: Boolean, selected: Boolean, box: Dp = 26.dp, onClick: (() -> Unit)? = null) {
    val col = if (girl) GirlColor else BoyColor
    var mod = Modifier.size(box).clip(CircleShape)
    if (onClick != null) mod = mod.clickable { onClick() }
    Canvas(mod) {
        val w = this.size.width
        val h = this.size.height
        val c = col.copy(alpha = if (selected) 1f else 0.28f)
        if (selected) drawCircle(col.copy(alpha = 0.18f))
        drawCircle(c, radius = w * 0.14f, center = Offset(w / 2f, h * 0.27f))
        if (girl) {
            val p = Path()
            p.moveTo(w / 2f, h * 0.44f)
            p.lineTo(w * 0.24f, h * 0.86f)
            p.lineTo(w * 0.76f, h * 0.86f)
            p.close()
            drawPath(p, c)
        } else {
            drawRoundRect(c, topLeft = Offset(w * 0.3f, h * 0.45f), size = Size(w * 0.4f, h * 0.42f), cornerRadius = CornerRadius(w * 0.1f, w * 0.1f))
        }
    }
}

/** Sun is shown while the app is dark (tap = go light); moon while it is light (tap = go dark). */
@Composable
fun ThemeIcon(dark: Boolean, tint: Color) {
    Canvas(Modifier.size(24.dp)) {
        val c = center
        val m = this.size.minDimension
        if (dark) {
            val r = m * 0.2f
            drawCircle(tint, r, c)
            for (i in 0 until 8) {
                val a = i * PI / 4
                val dx = cos(a).toFloat()
                val dy = sin(a).toFloat()
                drawLine(tint, Offset(c.x + dx * r * 1.6f, c.y + dy * r * 1.6f), Offset(c.x + dx * r * 2.3f, c.y + dy * r * 2.3f), strokeWidth = 2.5f)
            }
        } else {
            val p1 = Path().apply { addOval(Rect(c, m * 0.36f)) }
            val p2 = Path().apply { addOval(Rect(Offset(c.x + m * 0.18f, c.y - m * 0.14f), m * 0.32f)) }
            val moon = Path.combine(PathOperation.Difference, p1, p2)
            drawPath(moon, tint)
        }
    }
}

/** Same pictogram for the PDF exports. */
fun drawGenderPdf(c: android.graphics.Canvas, girl: Boolean, x: Float, y: Float, s: Float) {
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.color = if (girl) 0xFFEC407A.toInt() else 0xFF1E88E5.toInt()
    c.drawCircle(x + s / 2f, y + s * 0.25f, s * 0.16f, p)
    if (girl) {
        val path = android.graphics.Path()
        path.moveTo(x + s / 2f, y + s * 0.42f)
        path.lineTo(x + s * 0.2f, y + s * 0.95f)
        path.lineTo(x + s * 0.8f, y + s * 0.95f)
        path.close()
        c.drawPath(path, p)
    } else {
        c.drawRoundRect(x + s * 0.28f, y + s * 0.45f, x + s * 0.72f, y + s * 0.95f, s * 0.1f, s * 0.1f, p)
    }
}

val StarColor = Color(0xFFFFB300)

/** Five stars, always visible. Tap star n to rate n; tap the same star again to clear. */
@Composable
fun StarRating(value: Int, box: Dp = 22.dp, onChange: ((Int) -> Unit)? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        for (i in 1..5) {
            var mod = Modifier.size(box)
            if (onChange != null) mod = mod.clip(CircleShape).clickable { onChange(if (value == i) 0 else i) }
            Canvas(mod) {
                val w = this.size.width
                val h = this.size.height
                val p = Path()
                for (k in 0 until 10) {
                    val a = -PI / 2 + k * PI / 5
                    val rad = if (k % 2 == 0) w * 0.46f else w * 0.19f
                    val x = w / 2f + rad * cos(a).toFloat()
                    val y = h * 0.53f + rad * sin(a).toFloat()
                    if (k == 0) p.moveTo(x, y) else p.lineTo(x, y)
                }
                p.close()
                if (i <= value) drawPath(p, StarColor)
                else drawPath(p, Color.Gray.copy(alpha = 0.7f), style = Stroke(width = 2f))
            }
        }
    }
}

fun drawStarsPdf(c: android.graphics.Canvas, value: Int, x: Float, y: Float, s: Float) {
    for (i in 1..5) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val path = android.graphics.Path()
        val cx = x + (i - 1) * s + s / 2f
        val cy = y + s * 0.53f
        for (k in 0 until 10) {
            val a = -PI / 2 + k * PI / 5
            val rad = if (k % 2 == 0) s * 0.46f else s * 0.19f
            val px = cx + rad * cos(a).toFloat()
            val py = cy + rad * sin(a).toFloat()
            if (k == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        if (i <= value) { p.style = Paint.Style.FILL; p.color = 0xFFFFB300.toInt() }
        else { p.style = Paint.Style.STROKE; p.strokeWidth = 0.6f; p.color = 0xFF9E9E9E.toInt() }
        c.drawPath(path, p)
    }
}
