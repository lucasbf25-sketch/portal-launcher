@file:OptIn(ExperimentalTextApi::class)

package com.lucas.portal

import android.graphics.Bitmap
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

// =====================================================================
// IDENTIDADE: cores, fontes e peças visuais
// =====================================================================

// =====================================================================
// TEMAS DE COR: o mesmo visual gótico, trocando só a cor de destaque.
// As peças vermelhas das imagens giram de cor; prata e cinza continuam iguais.
// =====================================================================

/** Matriz de rotação de matiz (igual ao hue-rotate do CSS): cinzas não mudam. */
fun hueMatrix(deg: Float): ColorMatrix {
    val r = Math.toRadians(deg.toDouble())
    val c = kotlin.math.cos(r).toFloat()
    val sn = kotlin.math.sin(r).toFloat()
    return ColorMatrix(
        floatArrayOf(
            0.213f + c * 0.787f - sn * 0.213f, 0.715f - c * 0.715f - sn * 0.715f, 0.072f - c * 0.072f + sn * 0.928f, 0f, 0f,
            0.213f - c * 0.213f + sn * 0.143f, 0.715f + c * 0.285f + sn * 0.140f, 0.072f - c * 0.072f - sn * 0.283f, 0f, 0f,
            0.213f - c * 0.213f - sn * 0.787f, 0.715f - c * 0.715f + sn * 0.715f, 0.072f + c * 0.928f + sn * 0.072f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        ),
    )
}

/** Corvo aquecido: sombras quase pretas, brilhos na cor do tema. */
private fun bloodMatrix() = ColorMatrix(
    floatArrayOf(
        0.36f, 1.08f, 0.12f, 0f, 5f,
        0.03f, 0.08f, 0.01f, 0f, 0f,
        0.03f, 0.08f, 0.01f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    ),
)

/** Metal incandescente: a faixa na frente do calor. */
private fun hotMatrix() = ColorMatrix(
    floatArrayOf(
        0.5f, 1.3f, 0.2f, 0f, 25f,
        0.2f, 0.6f, 0.08f, 0f, 5f,
        0.05f, 0.15f, 0.02f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    ),
)

class PortalTheme(val id: String, val name: String, val hue: Float) {
    private fun rot(c: Color): Color {
        if (hue == 0f) return c
        val m = hueMatrix(hue).values
        val r = c.red * m[0] + c.green * m[1] + c.blue * m[2]
        val g = c.red * m[5] + c.green * m[6] + c.blue * m[7]
        val b = c.red * m[10] + c.green * m[11] + c.blue * m[12]
        return Color(r.coerceIn(0f, 1f), g.coerceIn(0f, 1f), b.coerceIn(0f, 1f), c.alpha)
    }
    val accent = rot(Color(0xFFD3161F))
    val accentDark = rot(Color(0xFF6B0A10))
    val bright = rot(Color(0xFFF0262F))
    val deep = rot(Color(0xFF9B0D13))
    val edge = rot(Color(0xFF3A0508))
    /** Filtro para as imagens (moldura, estandartes, divisores, fogo…). */
    val imageFilter: ColorFilter? = if (hue == 0f) null else ColorFilter.colorMatrix(hueMatrix(hue))
    val blood: ColorFilter = ColorFilter.colorMatrix(hueMatrix(hue).apply { timesAssign(bloodMatrix()) })
    val hot: ColorFilter = ColorFilter.colorMatrix(hueMatrix(hue).apply { timesAssign(hotMatrix()) })
    val emberA = ColorFilter.tint(rot(Color(0xFFFF3B1F)), androidx.compose.ui.graphics.BlendMode.SrcIn)
    val emberB = ColorFilter.tint(rot(Color(0xFFFFB347)), androidx.compose.ui.graphics.BlendMode.SrcIn)
    val emberCore = ColorFilter.tint(rot(Color(0xFFFFE2B0)), androidx.compose.ui.graphics.BlendMode.SrcIn)
}

object PortalThemes {
    val all = listOf(
        PortalTheme("sangue", "Sangue", 0f),
        PortalTheme("ametista", "Ametista", -75f),
        PortalTheme("veneno", "Veneno", 110f),
        PortalTheme("ouro", "Ouro", 40f),
        PortalTheme("gelo", "Gelo", -165f),
    )
    fun byId(id: String) = all.firstOrNull { it.id == id } ?: all[0]
}

object G {
    /** Tema atual: trocar recompõe e redesenha tudo que usa as cores abaixo. */
    var theme by androidx.compose.runtime.mutableStateOf(PortalThemes.all[0])

    val Silver = Color(0xFFDDD6C9)
    val SilverDim = Color(0xFF9C968C)
    val SilverDark = Color(0xFF5E5A55)
    val Red: Color get() = theme.accent
    val RedDark: Color get() = theme.accentDark
    val Ink = Color(0xFF0B0A0A)
    val Panel = Color(0xFF141212)

    val Cinzel = FontFamily(
        Font(R.font.cinzel_regular, FontWeight.Normal),
        Font(R.font.cinzel_bold, FontWeight.Bold),
    )
    val Garamond = FontFamily(
        Font(R.font.garamond_regular, FontWeight.Normal),
        Font(R.font.garamond_semibold, FontWeight.SemiBold),
    )

    val TextShadow = Shadow(Color(0xE6000000), Offset(0f, 3f), 8f)

    /** Deixa ícones e imagens em tons de cinza. */
    fun grayscale(brightness: Float = 1f): ColorFilter {
        val b = brightness
        return ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    0.2126f * b, 0.7152f * b, 0.0722f * b, 0f, 0f,
                    0.2126f * b, 0.7152f * b, 0.0722f * b, 0f, 0f,
                    0.2126f * b, 0.7152f * b, 0.0722f * b, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f,
                ),
            ),
        )
    }
}

class GothicImages(
    val frame: ImageBitmap,
    val banner: ImageBitmap,
    val arch: ImageBitmap,
    val divRedStar: ImageBitmap,
    val divMetalStar: ImageBitmap,
    val lineRed: ImageBitmap,
    val cornerTL: ImageBitmap,
    val cornerTR: ImageBitmap,
    val cornerBL: ImageBitmap,
    val cornerBR: ImageBitmap,
    val panel: ImageBitmap,
    val panelRed: ImageBitmap,
    val panelBig: ImageBitmap,
    val musicBar: ImageBitmap,
    val slot: ImageBitmap,
    val slotRed: ImageBitmap,
    val skull: ImageBitmap,
    val texDark: ImageBitmap,
    val texStone: ImageBitmap,
)

val LocalGothic = staticCompositionLocalOf<GothicImages> { error("GothicImages não fornecido") }

@Composable
fun rememberGothicImages(): GothicImages = GothicImages(
    frame = ImageBitmap.imageResource(R.drawable.g_frame),
    banner = ImageBitmap.imageResource(R.drawable.g_banner),
    arch = ImageBitmap.imageResource(R.drawable.g_arch),
    divRedStar = ImageBitmap.imageResource(R.drawable.g_div_red_star),
    divMetalStar = ImageBitmap.imageResource(R.drawable.g_div_metal_star),
    lineRed = ImageBitmap.imageResource(R.drawable.g_line_red),
    cornerTL = ImageBitmap.imageResource(R.drawable.g_corner_tl),
    cornerTR = ImageBitmap.imageResource(R.drawable.g_corner_tr),
    cornerBL = ImageBitmap.imageResource(R.drawable.g_corner_bl),
    cornerBR = ImageBitmap.imageResource(R.drawable.g_corner_br),
    panel = ImageBitmap.imageResource(R.drawable.g_panel),
    panelRed = ImageBitmap.imageResource(R.drawable.g_panel_red),
    panelBig = ImageBitmap.imageResource(R.drawable.g_panel_big),
    musicBar = ImageBitmap.imageResource(R.drawable.g_music_bar),
    slot = ImageBitmap.imageResource(R.drawable.g_slot),
    slotRed = ImageBitmap.imageResource(R.drawable.g_slot_red),
    skull = ImageBitmap.imageResource(R.drawable.g_skull),
    texDark = ImageBitmap.imageResource(R.drawable.g_tex_dark),
    texStone = ImageBitmap.imageResource(R.drawable.g_tex_stone),
)

// =====================================================================
// FATIAMENTO: estica só as partes lisas e mantém os ornamentos intactos
// =====================================================================

data class Seg(val start: Int, val end: Int, val stretch: Boolean) {
    val len: Int get() = end - start
}

private fun edges(segs: List<Seg>, total: Float, scale: Float): IntArray {
    val fixed = segs.filter { !it.stretch }.sumOf { it.len } * scale
    val stretchSrc = segs.filter { it.stretch }.sumOf { it.len }.toFloat()
    val free = (total - fixed).coerceAtLeast(0f)
    val out = IntArray(segs.size + 1)
    var acc = 0f
    segs.forEachIndexed { i, s ->
        out[i] = acc.roundToInt()
        acc += if (s.stretch) {
            if (stretchSrc > 0f) free * s.len / stretchSrc else 0f
        } else {
            s.len * scale
        }
    }
    out[segs.size] = acc.roundToInt()
    return out
}

fun DrawScope.drawSliced(
    img: ImageBitmap,
    cols: List<Seg>,
    rows: List<Seg>,
    scale: Float,
    alpha: Float = 1f,
    area: androidx.compose.ui.geometry.Size = size,
) {
    val xs = edges(cols, area.width, scale)
    val ys = edges(rows, area.height, scale)
    rows.forEachIndexed { r, rs ->
        cols.forEachIndexed { c, cs ->
            val w = xs[c + 1] - xs[c]
            val h = ys[r + 1] - ys[r]
            if (w > 0 && h > 0 && cs.len > 0 && rs.len > 0) {
                drawImage(
                    image = img,
                    srcOffset = IntOffset(cs.start, rs.start),
                    srcSize = IntSize(cs.len, rs.len),
                    dstOffset = IntOffset(xs[c], ys[r]),
                    dstSize = IntSize(w, h),
                    alpha = alpha,
                    colorFilter = G.theme.imageFilter,
                    filterQuality = FilterQuality.High,
                )
            }
        }
    }
}

private fun whole(n: Int, stretch: Boolean = true) = listOf(Seg(0, n, stretch))

/** Nove fatias com cantos fixos de [c] pixels da imagem original. */
private fun nine(img: ImageBitmap, c: Int): Pair<List<Seg>, List<Seg>> =
    listOf(Seg(0, c, false), Seg(c, img.width - c, true), Seg(img.width - c, img.width, false)) to
        listOf(Seg(0, c, false), Seg(c, img.height - c, true), Seg(img.height - c, img.height, false))

/** Moldura principal (a mesma dos elementos enviados). */
@Composable
fun GothicFrame(modifier: Modifier = Modifier) {
    val g = LocalGothic.current
    Canvas(modifier.fillMaxSize()) {
        val img = g.frame
        val rows = listOf(
            Seg(0, 160, false),
            Seg(160, 335, true),
            Seg(335, 380, false),
            Seg(380, 502, true),
            Seg(502, 535, false),
            Seg(535, 650, true),
            Seg(650, img.height, false),
        )
        // escala pela largura, mas nunca maior do que cabe na altura: a moldura sempre aparece inteira
        val fixed = rows.filter { !it.stretch }.sumOf { it.len }
        val scale = minOf(size.width / img.width, size.height * 0.8f / fixed)
        // colunas: cantos e cruz fixos, só as linhas retas esticam
        val w = img.width
        val cols = listOf(
            Seg(0, 80, false),
            Seg(80, 135, true),
            Seg(135, 300, false),
            Seg(300, w - 80, true),
            Seg(w - 80, w, false),
        )
        // sobe a moldura: a linha de cima fica logo abaixo da barra de status
        // (a ponta da cruz entra na área do status, sem espaço sobrando)
        val raise = 48f * scale
        translate(top = -raise) {
            drawSliced(img, cols, rows, scale, area = androidx.compose.ui.geometry.Size(size.width, size.height + raise))
        }
    }
}

/** Painel escuro com borda de metal. variant: 0 = normal, 1 = borda vermelha, 2 = grande. */
fun Modifier.gothicPanel(images: GothicImages, variant: Int = 0, corner: Dp = 14.dp): Modifier = drawBehind {
    val img = when (variant) {
        1 -> images.panelRed
        2 -> images.panelBig
        else -> images.panel
    }
    val c = if (variant == 2) 26 else 30
    val (cols, rows) = nine(img, c)
    drawSliced(img, cols, rows, corner.toPx() / c)
}

/** Barra do player (com os losangos no meio de cima e de baixo). */
fun Modifier.musicBarBackground(images: GothicImages): Modifier = drawBehind {
    val img = images.musicBar
    val cols = listOf(
        Seg(0, 40, false),
        Seg(40, 299, true),
        Seg(299, 331, false),
        Seg(331, img.width - 40, true),
        Seg(img.width - 40, img.width, false),
    )
    drawSliced(img, cols, whole(img.height), size.height / img.height)
}

/** Divisor com estrela no centro: vermelho ou metal. */
@Composable
fun StarDivider(width: Dp, height: Dp = 16.dp, metal: Boolean = false, modifier: Modifier = Modifier) {
    val g = LocalGothic.current
    val img = if (metal) g.divMetalStar else g.divRedStar
    Canvas(modifier.width(width).height(height)) {
        val cols = listOf(Seg(0, 102, true), Seg(102, 152, false), Seg(152, img.width, true))
        drawSliced(img, cols, whole(img.height), size.height / img.height)
    }
}

/** Cantos ornamentados por cima de um painel (diálogos). */
@Composable
fun BoxScope.OrnateCorners(size: Dp = 34.dp) {
    val g = LocalGothic.current
    val m = Modifier.size(size)
    Image(g.cornerTL, null, m.align(Alignment.TopStart), contentScale = ContentScale.Fit, filterQuality = FilterQuality.High)
    Image(g.cornerTR, null, m.align(Alignment.TopEnd), contentScale = ContentScale.Fit, filterQuality = FilterQuality.High)
    Image(g.cornerBL, null, m.align(Alignment.BottomStart), contentScale = ContentScale.Fit, filterQuality = FilterQuality.High)
    Image(g.cornerBR, null, m.align(Alignment.BottomEnd), contentScale = ContentScale.Fit, filterQuality = FilterQuality.High)
}

// =====================================================================
// FUNDO: qualquer wallpaper, sempre acinzentado + textura + vinheta
// =====================================================================

@Composable
fun GothicBackground(wallpaper: Bitmap?, dim: Float) {
    val g = LocalGothic.current
    val wall = remember(wallpaper) { wallpaper?.asImageBitmap() }
    Box(Modifier.fillMaxSize()) {
        if (wall != null) {
            Image(
                bitmap = wall,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                colorFilter = G.grayscale(brightness = 1.05f - dim * 0.85f),
                filterQuality = FilterQuality.Medium,
            )
        } else {
            Image(
                bitmap = g.texDark,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.FillBounds,
                filterQuality = FilterQuality.High,
            )
        }
        Canvas(Modifier.fillMaxSize()) {
            // textura de pedra escura por cima para manter a identidade
            drawImage(
                g.texDark,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(g.texDark.width, g.texDark.height),
                dstOffset = IntOffset.Zero,
                dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                alpha = if (wall != null) 0.35f else 0f,
                filterQuality = FilterQuality.High,
            )
            // escurece topo e base (relógio e player sempre legíveis)
            drawRect(
                Brush.verticalGradient(
                    0f to Color(0xD9000000),
                    0.28f to Color(0x55000000),
                    0.62f to Color(0x22000000),
                    1f to Color(0xE6000000),
                ),
            )
            // vinheta
            drawRect(
                Brush.radialGradient(
                    0.55f to Color.Transparent,
                    1f to Color(0xCC000000),
                    center = center,
                    radius = size.maxDimension * 0.72f,
                ),
            )
        }
    }
}

// =====================================================================
// TEXTO
// =====================================================================

@Composable
fun GText(
    text: String,
    modifier: Modifier = Modifier,
    size: TextUnit = 16.sp,
    color: Color = G.Silver,
    family: FontFamily = G.Garamond,
    weight: FontWeight = FontWeight.Normal,
    spacing: TextUnit = 0.sp,
    maxLines: Int = 1,
    align: TextAlign? = null,
    decoration: TextDecoration? = null,
    shadow: Boolean = true,
) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        fontSize = size,
        fontFamily = family,
        fontWeight = weight,
        letterSpacing = spacing,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        textAlign = align,
        textDecoration = decoration,
        style = if (shadow) TextStyle(shadow = G.TextShadow) else TextStyle.Default,
    )
}

/** Texto com textura de pedra (relógio e temperatura): sombra preta separada da textura. */
@Composable
fun StoneText(text: String, size: TextUnit, modifier: Modifier = Modifier, family: FontFamily = G.Cinzel, spacing: TextUnit = 0.sp) {
    val g = LocalGothic.current
    val brush = remember(g.texStone) { ShaderBrush(ImageShader(g.texStone, TileMode.Repeated, TileMode.Repeated)) }
    val base = TextStyle(fontSize = size, fontFamily = family, fontWeight = FontWeight.Bold, letterSpacing = spacing)
    val fx = LocalEffects.current
    val glint = if (fx) {
        androidx.compose.animation.core.rememberInfiniteTransition(label = "glint").animateFloat(
            0f, 1f,
            androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(7000, easing = androidx.compose.animation.core.LinearEasing)),
            label = "g",
        )
    } else {
        null
    }
    Box(modifier) {
        // sombra
        Text(
            text = text,
            maxLines = 1,
            style = base.copy(color = Color(0x99000000), shadow = Shadow(Color.Black, Offset(0f, 6f), 12f)),
        )
        // pedra + brilho que passa por cima só das letras (lido no desenho: não recompõe)
        Text(
            text = text,
            maxLines = 1,
            style = base.copy(brush = brush),
            modifier = if (glint == null) Modifier else Modifier
                .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    val x = -0.4f * this.size.width + glint.value * this.size.width * 3f
                    if (x < this.size.width * 1.3f) {
                        drawRect(
                            Brush.linearGradient(
                                listOf(Color.Transparent, Color(0x99FFF6E6), Color.Transparent),
                                start = Offset(x, 0f),
                                end = Offset(x + this.size.height * 0.7f, this.size.height),
                            ),
                            blendMode = androidx.compose.ui.graphics.BlendMode.SrcAtop,
                        )
                    }
                },
        )
    }
}
