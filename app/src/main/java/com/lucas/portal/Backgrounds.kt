package com.lucas.portal

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin
import kotlin.random.Random

private data class Star(val x: Float, val y: Float, val r: Float, val phase: Float, val tint: Int)

@Composable
fun ThemeBackground(theme: LauncherTheme) {
    val stars = remember(theme.id) {
        val rnd = Random(if (theme.style == PanelStyle.COSMIC) 42 else 7)
        List(150) { Star(rnd.nextFloat(), rnd.nextFloat(), rnd.nextFloat(), rnd.nextFloat() * 2f * PI.toFloat(), rnd.nextInt(10)) }
    }
    val transition = rememberInfiniteTransition(label = "bg")
    val t by transition.animateFloat(
        initialValue = 0f,
        targetValue = 2f * PI.toFloat(),
        animationSpec = infiniteRepeatable(tween(6000, easing = LinearEasing), RepeatMode.Restart),
        label = "twinkle",
    )
    Canvas(Modifier.fillMaxSize()) {
        when (theme.style) {
            PanelStyle.PIXEL -> drawPixelVillage(stars, t)
            PanelStyle.NEON -> drawNeonStage(t)
            PanelStyle.COSMIC -> drawCosmos(stars, t)
        }
    }
}

// ---------- PIXEL RPG: céu noturno, lua, colinas e castelo em blocos ----------
private fun DrawScope.drawPixelVillage(stars: List<Star>, t: Float) {
    val px = (size.width / 90f).coerceAtLeast(4f) // tamanho do "pixel"
    fun snap(v: Float) = floor(v / px) * px

    // céu em faixas (sem degradê suave, para parecer pixel art)
    val bands = listOf(Color(0xFF140C2C), Color(0xFF1B1036), Color(0xFF261848), Color(0xFF34205A), Color(0xFF452A66))
    val bandH = size.height * 0.62f / bands.size
    bands.forEachIndexed { i, c ->
        drawRect(c, Offset(0f, snap(i * bandH)), Size(size.width, snap(bandH) + px))
    }
    drawRect(Color(0xFF452A66), Offset(0f, snap(bands.size * bandH)), Size(size.width, size.height))

    // estrelas quadradas piscando
    stars.take(70).forEach { s ->
        val a = (0.45f + 0.55f * ((sin(t + s.phase) + 1f) / 2f)).coerceIn(0f, 1f)
        val sz = if (s.r > 0.85f) px * 2 else px
        drawRect(
            Color(0xFFF3EBD3).copy(alpha = a),
            Offset(snap(s.x * size.width), snap(s.y * size.height * 0.55f)),
            Size(sz, sz),
        )
    }

    // lua em blocos
    val moonCx = size.width * 0.8f
    val moonCy = size.height * 0.12f
    val moonR = px * 7
    var yy = -moonR
    while (yy <= moonR) {
        val half = kotlin.math.sqrt((moonR * moonR - yy * yy).coerceAtLeast(0f))
        drawRect(Color(0xFFF6E7B0), Offset(snap(moonCx - half), snap(moonCy + yy)), Size(snap(half * 2) + px, px))
        yy += px
    }
    drawRect(Color(0xFFE0C98A), Offset(snap(moonCx - px * 2), snap(moonCy - px)), Size(px * 2, px * 2))
    drawRect(Color(0xFFE0C98A), Offset(snap(moonCx + px * 2), snap(moonCy + px * 2)), Size(px * 3, px * 2))

    // colinas distantes + castelo
    val farBase = size.height * 0.66f
    drawBlockHills(farBase, px * 6, 0.013f, Color(0xFF2B2550), px)
    drawCastle(size.width * 0.18f, farBase - px * 4, px)
    // colinas próximas
    drawBlockHills(size.height * 0.76f, px * 5, 0.021f, Color(0xFF1F3A2E), px)
    drawBlockHills(size.height * 0.86f, px * 3, 0.034f, Color(0xFF16291F), px)
}

private fun DrawScope.drawBlockHills(base: Float, amp: Float, freq: Float, color: Color, px: Float) {
    var x = 0f
    while (x < size.width) {
        val h = base - (sin(x * freq) * 0.6f + sin(x * freq * 2.3f + 1f) * 0.4f) * amp
        val top = floor(h / px) * px
        drawRect(color, Offset(x, top), Size(px, size.height - top))
        x += px
    }
}

private fun DrawScope.drawCastle(left: Float, base: Float, px: Float) {
    val c = Color(0xFF120E24)
    val win = Color(0xFFF2C14E)
    fun block(cx: Float, cy: Float, w: Int, h: Int) =
        drawRect(c, Offset(left + cx * px, base - cy * px), Size(w * px, h * px))
    // corpo
    block(0f, 10f, 22, 12)
    // torres
    block(-2f, 18f, 6, 20)
    block(18f, 18f, 6, 20)
    block(8f, 15f, 6, 17)
    // ameias
    for (i in 0 until 3) {
        block(-2f + i * 2f, 20f, 1, 2)
        block(18f + i * 2f, 20f, 1, 2)
        block(8f + i * 2f, 17f, 1, 2)
    }
    for (i in 0 until 11) block(i * 2f, 12f, 1, 2)
    // janelas acesas
    listOf(0f to 14f, 20f to 14f, 10f to 11f, 5f to 6f, 15f to 6f).forEach { (wx, wy) ->
        drawRect(win, Offset(left + wx * px, base - wy * px), Size(px, px * 2))
    }
    // portão
    drawRect(Color(0xFF07050F), Offset(left + 9f * px, base - 4f * px), Size(px * 4, px * 6))
}

// ---------- ROCK NEON: palco com refletores e grade neon ----------
private fun DrawScope.drawNeonStage(t: Float) {
    drawRect(Brush.verticalGradient(listOf(Color(0xFF0B0612), Color(0xFF050308))))
    val sway = sin(t) * size.width * 0.06f
    val lights = listOf(
        Triple(size.width * 0.15f + sway, Color(0xFFFF2E93), 0.30f),
        Triple(size.width * 0.5f, Color(0xFFB026FF), 0.26f),
        Triple(size.width * 0.85f - sway, Color(0xFFFF2E93), 0.30f),
    )
    lights.forEach { (x, c, a) ->
        drawCircle(
            Brush.radialGradient(listOf(c.copy(alpha = a), Color.Transparent), center = Offset(x, 0f), radius = size.height * 0.55f),
            radius = size.height * 0.55f,
            center = Offset(x, 0f),
        )
    }
    // chão do palco com grade em perspectiva
    val horizon = size.height * 0.78f
    drawRect(
        Brush.verticalGradient(listOf(Color(0x33B026FF), Color(0x00000000)), startY = horizon, endY = size.height),
        topLeft = Offset(0f, horizon),
        size = Size(size.width, size.height - horizon),
    )
    val grid = Color(0xFFFF2E93)
    drawLine(grid.copy(alpha = 0.9f), Offset(0f, horizon), Offset(size.width, horizon), strokeWidth = 3f)
    drawLine(grid.copy(alpha = 0.25f), Offset(0f, horizon), Offset(size.width, horizon), strokeWidth = 14f)
    val cx = size.width / 2
    for (i in -8..8) {
        val bx = cx + i * size.width * 0.16f
        drawLine(grid.copy(alpha = 0.35f), Offset(cx + i * size.width * 0.03f, horizon), Offset(bx, size.height), strokeWidth = 2f)
    }
    var y = horizon
    var step = 8f
    while (y < size.height) {
        drawLine(grid.copy(alpha = 0.3f), Offset(0f, y), Offset(size.width, y), strokeWidth = 2f)
        y += step
        step *= 1.45f
    }
    // raio estilizado ao fundo
    val bolt = androidx.compose.ui.graphics.Path().apply {
        val bx = size.width * 0.72f
        val by = size.height * 0.30f
        val s = size.width * 0.09f
        moveTo(bx, by)
        lineTo(bx - s * 0.9f, by + s * 1.6f)
        lineTo(bx - s * 0.2f, by + s * 1.6f)
        lineTo(bx - s * 0.7f, by + s * 3.0f)
        lineTo(bx + s * 0.6f, by + s * 1.1f)
        lineTo(bx - s * 0.1f, by + s * 1.1f)
        lineTo(bx + s * 0.4f, by)
        close()
    }
    val glow = (0.10f + 0.06f * sin(t * 2)).coerceAtLeast(0f)
    drawPath(bolt, Color(0xFFB026FF).copy(alpha = glow), style = Stroke(width = 18f))
    drawPath(bolt, Color(0xFFB026FF).copy(alpha = glow * 2.5f), style = Stroke(width = 3f))
}

// ---------- COSMIC EXPLORER: estrelas, nebulosa e planeta com anel ----------
private fun DrawScope.drawCosmos(stars: List<Star>, t: Float) {
    drawRect(Brush.verticalGradient(listOf(Color(0xFF050A24), Color(0xFF0D1B4A), Color(0xFF16306B))))
    drawCircle(
        Brush.radialGradient(
            listOf(Color(0x557A3CC8), Color.Transparent),
            center = Offset(size.width * 0.75f, size.height * 0.35f),
            radius = size.width * 0.7f,
        ),
        radius = size.width * 0.7f,
        center = Offset(size.width * 0.75f, size.height * 0.35f),
    )
    drawCircle(
        Brush.radialGradient(
            listOf(Color(0x333FD0E0), Color.Transparent),
            center = Offset(size.width * 0.15f, size.height * 0.6f),
            radius = size.width * 0.5f,
        ),
        radius = size.width * 0.5f,
        center = Offset(size.width * 0.15f, size.height * 0.6f),
    )
    stars.forEach { s ->
        val color = when (s.tint) {
            0 -> Color(0xFFE8B84A)
            1, 2 -> Color(0xFF3FD0E0)
            else -> Color.White
        }
        val a = (0.35f + 0.65f * ((sin(t + s.phase) + 1f) / 2f)).coerceIn(0f, 1f)
        drawCircle(color.copy(alpha = a), radius = 1f + s.r * 2.2f, center = Offset(s.x * size.width, s.y * size.height))
    }
    // planeta com anel
    val pc = Offset(size.width * 0.12f, size.height * 0.88f)
    val pr = size.width * 0.32f
    rotate(-18f, pivot = pc) {
        drawOval(
            Color(0xFFE8B84A).copy(alpha = 0.35f),
            topLeft = Offset(pc.x - pr * 1.7f, pc.y - pr * 0.28f),
            size = Size(pr * 3.4f, pr * 0.56f),
            style = Stroke(width = 6f),
        )
    }
    drawCircle(
        Brush.radialGradient(
            listOf(Color(0xFF3FD0E0), Color(0xFF1E4FA0), Color(0xFF0A1640)),
            center = Offset(pc.x + pr * 0.35f, pc.y - pr * 0.35f),
            radius = pr * 1.4f,
        ),
        radius = pr,
        center = pc,
    )
    rotate(-18f, pivot = pc) {
        // metade da frente do anel
        drawArc(
            Color(0xFFE8B84A).copy(alpha = 0.8f),
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(pc.x - pr * 1.7f, pc.y - pr * 0.28f),
            size = Size(pr * 3.4f, pr * 0.56f),
            style = Stroke(width = 6f),
        )
    }
    // pequena lua dourada
    drawCircle(Color(0xFFE8B84A), radius = size.width * 0.018f, center = Offset(size.width * 0.86f, size.height * 0.16f))
    drawCircle(Color(0x44E8B84A), radius = size.width * 0.04f, center = Offset(size.width * 0.86f, size.height * 0.16f))
}
