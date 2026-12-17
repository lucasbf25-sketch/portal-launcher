package com.lucas.portal

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.imageResource
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** Liga/desliga todos os efeitos (Ajustes → Efeitos visuais). */
val LocalEffects = compositionLocalOf { true }

/**
 * Relógio de animação em segundos, limitado a ~30 quadros por segundo.
 * Leia .value dentro do desenho: assim só a camada do efeito é redesenhada.
 * Para sozinho quando a tela não está visível.
 */
@Composable
fun rememberClock(): State<Float> = produceState(0f) {
    val start = withFrameNanos { it }
    var last = 0L
    while (true) {
        withFrameNanos { now ->
            if (now - last >= 33_000_000L) {
                last = now
                value = (now - start) / 1_000_000_000f
            }
        }
    }
}

private fun frac(x: Float) = x - kotlin.math.floor(x)
private fun hash(i: Int, k: Int): Float = frac(sin(i * 12.9898f + k * 78.233f) * 43758.547f)

/** Bolinha de brilho branca pronta (desenhada uma vez só). */
private fun glowSprite(): ImageBitmap {
    val n = 64
    val bmp = android.graphics.Bitmap.createBitmap(n, n, android.graphics.Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(bmp)
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        shader = android.graphics.RadialGradient(
            n / 2f, n / 2f, n / 2f,
            intArrayOf(0xFFFFFFFF.toInt(), 0x59FFFFFF, 0x00FFFFFF),
            floatArrayOf(0f, 0.4f, 1f),
            android.graphics.Shader.TileMode.CLAMP,
        )
    }
    c.drawCircle(n / 2f, n / 2f, n / 2f, paint)
    return bmp.asImageBitmap()
}

private val EmberRed = ColorFilter.tint(Color(0xFFFF3B1F), BlendMode.SrcIn)
private val EmberGold = ColorFilter.tint(Color(0xFFFFB347), BlendMode.SrcIn)
private val EmberCore = ColorFilter.tint(Color(0xFFFFE2B0), BlendMode.SrcIn)

/**
 * Brasas vermelhas subindo. [heat] 0..1: com música tocando ficam mais
 * numerosas, rápidas e brilhantes.
 */
@Composable
fun Embers(heat: Float) {
    if (!LocalEffects.current) return
    val clock = rememberClock()
    val sprite = remember { glowSprite() }
    val heatNow by animateFloatAsState(heat, tween(1200), label = "heat")
    Canvas(Modifier.fillMaxSize()) {
        val t = clock.value
        val h0 = heatNow
        val w = size.width
        val h = size.height
        val count = 22 + (h0 * 34).toInt()
        val src = IntSize(sprite.width, sprite.height)
        for (i in 0 until count) {
            val speed = (0.035f + hash(i, 1) * 0.06f) * (1f + h0 * 1.6f)
            val life = frac(hash(i, 2) + t * speed)
            val y = h * (1.05f - life * 1.1f)
            val x = w * hash(i, 3) + sin(t * (0.6f + hash(i, 4)) + i) * w * 0.035f
            val fade = sin(life * PI.toFloat()).coerceAtLeast(0f)
            val flicker = 0.65f + 0.35f * sin(t * 9f + i * 3f)
            val a = ((0.25f + 0.55f * h0) * fade * flicker).coerceIn(0f, 1f)
            if (a < 0.02f) continue
            val r = (1.2f + hash(i, 5) * 2.2f) * density * (1f + h0 * 0.4f)
            val glow = (r * 8f).toInt().coerceAtLeast(2)
            drawImage(
                sprite, IntOffset.Zero, src,
                dstOffset = IntOffset((x - glow / 2f).toInt(), (y - glow / 2f).toInt()),
                dstSize = IntSize(glow, glow),
                alpha = a,
                colorFilter = if (hash(i, 6) > 0.7f) EmberGold else EmberRed,
                blendMode = BlendMode.Plus,
            )
            val core = (r * 1.6f).toInt().coerceAtLeast(2)
            drawImage(
                sprite, IntOffset.Zero, src,
                dstOffset = IntOffset((x - core / 2f).toInt(), (y - core / 2f).toInt()),
                dstSize = IntSize(core, core),
                alpha = a,
                colorFilter = EmberCore,
                blendMode = BlendMode.Plus,
            )
        }
    }
}

/** Labaredas na parte de baixo da tela (aparecem com a música). */
@Composable
fun Fire(on: Boolean) {
    if (!LocalEffects.current) return
    val level by animateFloatAsState(if (on) 1f else 0f, tween(if (on) 900 else 1400), label = "fire")
    if (level <= 0.01f) return
    val clock = rememberClock()
    Canvas(Modifier.fillMaxSize()) {
        val t = clock.value
        val w = size.width
        val base = size.height
        val maxH = size.height * 0.26f * level
        drawRect(
            Brush.verticalGradient(
                listOf(Color.Transparent, Color(0xFF8E0C12).copy(alpha = 0.3f * level), Color(0xFFE63C14).copy(alpha = 0.35f * level)),
                startY = base - maxH * 1.3f,
                endY = base,
            ),
            topLeft = Offset(0f, base - maxH * 1.3f),
            size = androidx.compose.ui.geometry.Size(w, maxH * 1.3f),
            blendMode = BlendMode.Plus,
        )
        val p = Path()
        listOf(
            Triple(14, 1.0f, listOf(Color(0x8C960C14), Color(0x59D3161F), Color.Transparent)),
            Triple(18, 0.6f, listOf(Color(0x8CFFAA50), Color(0x73FF641A), Color(0x4DD3161F), Color.Transparent)),
        ).forEachIndexed { layer, (n, hk, colors) ->
            val tw = w / n * 1.9f
            // um degradê por camada (do chão até a altura máxima), reaproveitado por todas as línguas
            val brush = Brush.verticalGradient(colors, startY = base, endY = base - maxH * hk)
            for (i in 0 until n) {
                val k = i + layer * 50
                val noise = 0.5f * sin(t * (2.6f + hash(k, 1)) + k * 1.7f) + 0.5f * sin(t * (4.9f + hash(k, 2) * 2f) + k * 0.9f)
                val fh = maxH * hk * (0.45f + 0.55f * abs(noise))
                val cx = (i + 0.5f) / n * w + sin(t * 1.3f + k) * tw * 0.12f
                val sway = sin(t * 4.2f + k * 2.1f) * tw * 0.35f
                p.reset()
                p.moveTo(cx - tw / 2, base)
                p.quadraticBezierTo(cx - tw * 0.55f, base - fh * 0.55f, cx + sway, base - fh)
                p.quadraticBezierTo(cx + tw * 0.55f, base - fh * 0.55f, cx + tw / 2, base)
                p.close()
                drawPath(p, brush, alpha = level, blendMode = BlendMode.Plus)
            }
        }
    }
}

/** Névoa vermelha bem leve passando pela parte de baixo. */
@Composable
fun BoxScope.Fog(smoke: ImageBitmap, strength: Float = 0.22f) {
    if (!LocalEffects.current) return
    val x by rememberInfiniteTransition(label = "fog").animateFloat(
        -0.08f, 0.08f, infiniteRepeatable(tween(18000, easing = LinearEasing), RepeatMode.Reverse), label = "fx",
    )
    Image(
        smoke, null,
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .fillMaxHeight(0.3f)
            .graphicsLayer {
                scaleX = 1.25f
                translationX = size.width * x
                alpha = strength
            },
        contentScale = ContentScale.FillBounds,
        filterQuality = FilterQuality.Medium,
    )
}

/** Balanço leve de pano (estandartes). */
fun Modifier.sway(seconds: Int = 6): Modifier = composed {
    if (!LocalEffects.current) return@composed this
    val a by rememberInfiniteTransition(label = "sway").animateFloat(
        -1f, 1f, infiniteRepeatable(tween(seconds * 1000), RepeatMode.Reverse), label = "sw",
    )
    graphicsLayer {
        transformOrigin = TransformOrigin(0.5f, 0f)
        rotationZ = a * 0.8f
        scaleY = 1f + (a + 1f) * 0.012f
    }
}

/** Brilho vermelho pulsando como batida de coração (atrás da caveira). */
@Composable
fun BoxScope.HeartGlow() {
    if (!LocalEffects.current) return
    val p = rememberInfiniteTransition(label = "hb").animateFloat(
        0f, 1f, infiniteRepeatable(tween(1600, easing = LinearEasing)), label = "hbp",
    )
    Canvas(Modifier.matchParentSize()) {
        // duas batidas rápidas e uma pausa
        val beat = maxOf(pulse(p.value, 0.0f), pulse(p.value, 0.18f) * 0.7f)
        drawCircle(
            Brush.radialGradient(
                listOf(Color(0xFFD3161F).copy(alpha = 0.18f + 0.32f * beat), Color.Transparent),
                center = center,
                radius = size.minDimension * 0.55f,
            ),
            radius = size.minDimension * 0.55f,
            center = center,
            blendMode = BlendMode.Plus,
        )
    }
}

private fun pulse(p: Float, at: Float): Float {
    val d = p - at
    return if (d < 0f || d > 0.25f) 0f else sin(d / 0.25f * PI.toFloat())
}

/** Faz um item entrar subindo e aparecendo, com atraso pela posição (cascata). */
fun Modifier.appear(index: Int): Modifier = composed {
    val on = LocalEffects.current
    val a = remember { Animatable(if (on) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (on) {
            delay((index.coerceAtMost(24) * 22).toLong())
            a.animateTo(1f, tween(260))
        }
    }
    graphicsLayer {
        alpha = a.value
        translationY = (1f - a.value) * 18f * density
    }
}

@Composable
fun rememberSmoke(): ImageBitmap = ImageBitmap.imageResource(R.drawable.g_smoke)
