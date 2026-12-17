package com.lucas.portal

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// Ícones desenhados em código, no traço fino prateado do exemplo.

private fun cloudPath(left: Float, top: Float, w: Float, h: Float): Path {
    fun oval(cx: Float, cy: Float, r: Float) = Path().apply { addOval(Rect(Offset(cx, cy), r)) }
    var p = Path().apply {
        addRoundRect(
            androidx.compose.ui.geometry.RoundRect(
                Rect(left, top + h * 0.48f, left + w, top + h),
                androidx.compose.ui.geometry.CornerRadius(h * 0.26f),
            ),
        )
    }
    listOf(
        oval(left + w * 0.28f, top + h * 0.60f, h * 0.28f),
        oval(left + w * 0.52f, top + h * 0.40f, h * 0.40f),
        oval(left + w * 0.76f, top + h * 0.62f, h * 0.26f),
    ).forEach { o ->
        val out = Path()
        out.op(p, o, PathOperation.Union)
        p = out
    }
    return p
}

@Composable
fun WeatherIcon(code: Int, isDay: Boolean, size: Dp = 46.dp) {
    Canvas(Modifier.size(size)) {
        val s = this.size.width
        val stroke = Stroke(width = s * 0.04f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val silver = G.Silver
        val clear = code == 0
        val partly = code == 1 || code == 2
        if (clear || partly) {
            val c = if (clear) Offset(s * 0.5f, s * 0.5f) else Offset(s * 0.34f, s * 0.36f)
            val r = if (clear) s * 0.2f else s * 0.15f
            if (isDay) {
                drawCircle(silver, r, c, style = stroke)
                for (i in 0 until 8) {
                    val a = (i * PI / 4).toFloat()
                    drawLine(
                        silver,
                        Offset(c.x + cos(a) * r * 1.45f, c.y + sin(a) * r * 1.45f),
                        Offset(c.x + cos(a) * r * 1.9f, c.y + sin(a) * r * 1.9f),
                        strokeWidth = s * 0.04f,
                        cap = StrokeCap.Round,
                    )
                }
            } else {
                val moon = Path().apply { addOval(Rect(c, r * 1.3f)) }
                val bite = Path().apply { addOval(Rect(Offset(c.x + r * 0.7f, c.y - r * 0.5f), r * 1.15f)) }
                val crescent = Path().apply { op(moon, bite, PathOperation.Difference) }
                drawPath(crescent, silver, style = stroke)
            }
            if (clear) return@Canvas
        }
        val cloud = if (partly) cloudPath(s * 0.18f, s * 0.30f, s * 0.78f, s * 0.48f) else cloudPath(s * 0.06f, s * 0.14f, s * 0.88f, s * 0.54f)
        if (partly) drawPath(cloud, Color(0xFF151313))
        drawPath(cloud, silver, style = stroke)

        val bottom = if (partly) s * 0.80f else s * 0.70f
        when (code) {
            45, 48 -> for (i in 0..1) {
                val y = bottom + s * 0.08f + i * s * 0.1f
                drawLine(silver, Offset(s * 0.18f, y), Offset(s * 0.82f, y), strokeWidth = s * 0.035f, cap = StrokeCap.Round)
            }
            in 51..67, in 80..82 -> for (i in 0..2) {
                val x = s * (0.3f + i * 0.2f)
                drawLine(silver, Offset(x, bottom + s * 0.06f), Offset(x - s * 0.06f, bottom + s * 0.2f), strokeWidth = s * 0.04f, cap = StrokeCap.Round)
            }
            in 71..77, 85, 86 -> for (i in 0..2) {
                drawCircle(silver, s * 0.03f, Offset(s * (0.3f + i * 0.2f), bottom + s * 0.13f))
            }
            in 95..99 -> {
                val bolt = Path().apply {
                    moveTo(s * 0.54f, bottom + s * 0.02f)
                    lineTo(s * 0.42f, bottom + s * 0.16f)
                    lineTo(s * 0.52f, bottom + s * 0.16f)
                    lineTo(s * 0.44f, bottom + s * 0.3f)
                }
                drawPath(bolt, G.Red, style = Stroke(width = s * 0.05f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}

/**
 * Barrinhas vermelhas do equalizador. Animam quando tem música tocando;
 * com o fogo reagindo à música, seguem a intensidade real ([energy]).
 */
@Composable
fun Equalizer(playing: Boolean, size: Dp = 30.dp, energy: () -> Float = { -1f }) {
    val t = rememberInfiniteTransition(label = "eq")
    val phase = t.animateFloat(
        0f,
        (2 * PI).toFloat(),
        infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart),
        label = "eqp",
    )
    Canvas(Modifier.size(size)) {
        val s = this.size.width
        val base = listOf(0.35f, 0.6f, 0.95f, 0.7f)
        val bw = s * 0.17f
        val e = energy()
        base.forEachIndexed { i, h0 ->
            val wobble = (sin(phase.value + i * 1.7f) + 1f) / 2f
            val h = when {
                !playing -> h0
                e >= 0f -> (0.15f + (e * (0.6f + 0.4f * h0)) + wobble * 0.15f).coerceIn(0.12f, 1f)
                else -> 0.25f + 0.75f * wobble
            }
            val top = s * (1f - h)
            drawRect(
                Brush.verticalGradient(listOf(Color(0xFFE5232B), Color(0xFF8E0C12)), startY = top, endY = s),
                topLeft = Offset(i * s * 0.26f, top),
                size = Size(bw, s - top),
            )
        }
    }
}

private fun DrawScope.metalFill(path: Path) {
    drawPath(path, Brush.verticalGradient(listOf(Color(0xFFF0EAE0), Color(0xFF9C958A))))
    drawPath(path, Color(0xFF2A2725), style = Stroke(width = size.width * 0.04f, join = StrokeJoin.Round))
}

/** Voltar/avançar em metal; o play em vermelho. kind: -1 voltar, 0 play/pause, 1 avançar. */
@Composable
fun PlayerGlyph(kind: Int, playing: Boolean, size: Dp) {
    Canvas(Modifier.size(size)) {
        val s = this.size.width
        when (kind) {
            0 -> if (playing) {
                listOf(0.24f, 0.56f).forEach { x ->
                    val bar = Path().apply { addRect(Rect(s * x, s * 0.16f, s * (x + 0.2f), s * 0.84f)) }
                    drawPath(bar, Brush.verticalGradient(listOf(Color(0xFFF0262F), Color(0xFF9B0D13))))
                }
            } else {
                val tri = Path().apply {
                    moveTo(s * 0.2f, s * 0.12f)
                    lineTo(s * 0.9f, s * 0.5f)
                    lineTo(s * 0.2f, s * 0.88f)
                    close()
                }
                drawPath(tri, Brush.verticalGradient(listOf(Color(0xFFF0262F), Color(0xFF9B0D13))))
                drawPath(tri, Color(0xFF3A0508), style = Stroke(width = s * 0.03f, join = StrokeJoin.Round))
            }
            else -> {
                val back = kind < 0
                fun x(v: Float) = if (back) s - v else v
                val tri = Path().apply {
                    moveTo(x(s * 0.18f), s * 0.2f)
                    lineTo(x(s * 0.7f), s * 0.5f)
                    lineTo(x(s * 0.18f), s * 0.8f)
                    close()
                }
                val bar = Path().apply {
                    val l = if (back) s - s * 0.86f else s * 0.74f
                    addRect(Rect(l, s * 0.2f, l + s * 0.12f, s * 0.8f))
                }
                metalFill(tri)
                metalFill(bar)
            }
        }
    }
}
