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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberUpdatedState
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

/**
 * Fogo de verdade: um ruído fluido que sobe com o tempo é recortado em
 * labaredas pela altura (a mesma técnica dos shaders de fogo), calculado
 * numa imagem pequena e ampliada com suavização.
 */
private object FireSim {
    const val W = 64
    const val H = 72

    private val palette = IntArray(256).also { pal ->
        val stops = listOf(
            0f to intArrayOf(0, 0, 0, 0),
            0.2f to intArrayOf(60, 2, 6, 0),
            0.34f to intArrayOf(110, 6, 12, 110),
            0.5f to intArrayOf(165, 12, 20, 185),
            0.64f to intArrayOf(211, 22, 31, 215),
            0.78f to intArrayOf(245, 70, 26, 235),
            0.9f to intArrayOf(255, 140, 50, 245),
            1f to intArrayOf(255, 215, 140, 255),
        )
        for (i in 0..255) {
            val x = i / 255f
            var k = 0
            while (k < stops.size - 2 && stops[k + 1].first < x) k++
            val (a0, c0) = stops[k]
            val (a1, c1) = stops[k + 1]
            val f = ((x - a0) / (a1 - a0)).coerceIn(0f, 1f)
            val c = IntArray(4) { j -> (c0[j] + (c1[j] - c0[j]) * f).toInt() }
            pal[i] = (c[3] shl 24) or (c[0] shl 16) or (c[1] shl 8) or c[2]
        }
    }

    private fun fr(x: Float) = x - kotlin.math.floor(x)
    private fun h(a: Float, b: Float) = fr(sin(a * 127.1f + b * 311.7f) * 43758.547f)
    private fun nz(x: Float, y: Float): Float {
        val xi = kotlin.math.floor(x)
        val yi = kotlin.math.floor(y)
        val xf = x - xi
        val yf = y - yi
        val u = xf * xf * (3 - 2 * xf)
        val v = yf * yf * (3 - 2 * yf)
        return (h(xi, yi) * (1 - u) + h(xi + 1, yi) * u) * (1 - v) + (h(xi, yi + 1) * (1 - u) + h(xi + 1, yi + 1) * u) * v
    }
    private fun fbm(x: Float, y: Float) =
        nz(x, y) * 0.5f + nz(x * 2.03f, y * 2.03f) * 0.25f + nz(x * 4.01f, y * 4.01f) * 0.125f + nz(x * 8.1f, y * 8.1f) * 0.0625f

    fun render(out: IntArray, t: Float, lv: Float, boost: Float = 0f) {
        for (j in 0 until H) {
            val v = 1f - j / (H - 1f) // 0 = base, 1 = topo
            for (i in 0 until W) {
                val u = i / (W - 1f)
                // o ruído sobe com o tempo; um segundo ruído torce as chamas para os lados
                val warp = fbm(u * 3.5f + t * 0.15f, v * 1.4f - t * 0.8f) - 0.5f
                val n = fbm(u * 7f + warp * 2.2f, v * 2.1f - t * 1.9f)
                val src = 0.55f + 0.45f * nz(u * 5f + t * 0.35f, t * 0.2f) // focos mais fortes andando pela base
                // boost: música alta e batidas deixam as chamas mais altas
                var heat = (1.0f - v * (1.75f - src * 0.75f - boost * 0.55f)) * lv + (n - 0.5f) * 1.9f * lv
                heat -= maxOf(0f, v - 0.6f) * 0.9f // pontas afinando
                heat = heat.coerceIn(0f, 0.92f)
                out[j * W + i] = palette[(heat * 255).toInt()]
            }
        }
    }
}

/** Labaredas subindo da parte de baixo da tela enquanto houver música tocando. */
@Composable
fun Fire(on: Boolean, reactive: Boolean = false, onEnergy: (Float) -> Unit = {}) {
    if (!LocalEffects.current) return
    val level by animateFloatAsState(if (on) 1f else 0f, tween(if (on) 1200 else 1800), label = "fire")
    if (level <= 0.01f) return
    val levelNow = rememberUpdatedState(level)
    val bmp = remember { android.graphics.Bitmap.createBitmap(FireSim.W, FireSim.H, android.graphics.Bitmap.Config.ARGB_8888) }
    val image = remember { bmp.asImageBitmap() }
    val pixels = remember { IntArray(FireSim.W * FireSim.H) }
    val frame = remember { mutableIntStateOf(0) }
    val energy = remember { MusicEnergy() }
    val onEnergyNow = rememberUpdatedState(onEnergy)
    androidx.compose.runtime.DisposableEffect(reactive) {
        if (reactive) energy.start()
        onDispose { energy.release() }
    }
    LaunchedEffect(reactive) {
        // anda junto com os quadros da tela: para sozinho quando o launcher não está visível
        var last = 0L
        var t = 0f
        var boost = 0f
        while (true) {
            withFrameNanos { now ->
                if (last == 0L) last = now
                if (now - last >= 33_000_000L) {
                    val dt = (now - last) / 1_000_000_000f
                    last = now
                    if (reactive) {
                        val (vol, beat) = energy.sample()
                        val target = (vol * 0.6f + beat * 0.9f).coerceIn(0f, 1.2f)
                        boost = if (target > boost) boost + (target - boost) * 0.6f else boost * 0.88f + target * 0.12f
                        onEnergyNow.value(boost)
                        if (frame.intValue % 30 == 0) android.util.Log.d("PortalFx", "energia=%.2f".format(boost))
                    }
                    t += dt * (1f + boost * 0.9f) // batidas aceleram as chamas
                    FireSim.render(pixels, t, levelNow.value * (if (reactive) 0.75f + boost * 0.35f else 1f), boost)
                    bmp.setPixels(pixels, 0, FireSim.W, 0, 0, FireSim.W, FireSim.H)
                    frame.intValue++
                }
            }
        }
    }
    Canvas(Modifier.fillMaxSize()) {
        frame.intValue // redesenha a cada quadro novo do fogo
        val w = size.width
        val fh = size.height * 0.42f
        val y0 = size.height - fh
        val src = IntSize(FireSim.W, FireSim.H)
        // brilho difuso atrás (maior e somado)
        drawImage(
            image, IntOffset.Zero, src,
            dstOffset = IntOffset((-w * 0.06f).toInt(), (y0 - fh * 0.1f).toInt()),
            dstSize = IntSize((w * 1.12f).toInt(), (fh * 1.12f).toInt()),
            alpha = 0.3f * level,
            blendMode = BlendMode.Plus,
            filterQuality = FilterQuality.Medium,
        )
        // chamas
        drawImage(
            image, IntOffset.Zero, src,
            dstOffset = IntOffset((-w * 0.01f).toInt(), y0.toInt()),
            dstSize = IntSize((w * 1.02f).toInt(), fh.toInt() + 2),
            alpha = 0.9f,
            filterQuality = FilterQuality.Medium,
        )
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
