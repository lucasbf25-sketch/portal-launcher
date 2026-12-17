package com.lucas.portal

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Texto já com a fonte, peso e espaçamento do tema. */
@Composable
fun TText(
    text: String,
    theme: LauncherTheme,
    size: TextUnit = 14.sp,
    color: Color = theme.text,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    align: TextAlign? = null,
    glow: Boolean = false,
    lineHeight: TextUnit = TextUnit.Unspecified,
    decoration: TextDecoration? = null,
) {
    val shadow = when {
        !glow -> null
        theme.style == PanelStyle.PIXEL -> Shadow(Color(0xFF07050F), Offset(5f, 5f), 0f)
        else -> Shadow(theme.accent.copy(alpha = 0.85f), Offset.Zero, 28f)
    }
    Text(
        text = text,
        modifier = modifier,
        color = color,
        fontSize = size,
        fontFamily = theme.font,
        fontWeight = theme.weight,
        letterSpacing = theme.letterSpacing,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        textAlign = align,
        lineHeight = lineHeight,
        textDecoration = decoration,
        style = TextStyle(shadow = shadow),
    )
}

/** Moldura dos painéis: janela de RPG, placa neon ou vidro espacial. */
fun Modifier.themedPanel(theme: LauncherTheme, dark: Boolean = false): Modifier = when (theme.style) {
    PanelStyle.PIXEL -> this
        .drawBehind {
            val b = 3.dp.toPx()
            // sombra dura deslocada
            drawRect(Color(0xAA07050F), Offset(b * 2, b * 2), size)
            drawRect(
                Brush.verticalGradient(
                    if (dark) listOf(theme.panelDark, Color(0xFF0B0F33)) else listOf(theme.panel, theme.panelDark),
                ),
            )
            // borda externa clara + linha interna escura (janela clássica de RPG)
            drawRect(theme.border, style = Stroke(width = b), topLeft = Offset(b / 2, b / 2), size = Size(size.width - b, size.height - b))
            drawRect(
                Color(0xFF0B0F33),
                style = Stroke(width = b / 2),
                topLeft = Offset(b * 1.6f, b * 1.6f),
                size = Size(size.width - b * 3.2f, size.height - b * 3.2f),
            )
            // cantos "rebitados"
            val r = b * 1.3f
            listOf(
                Offset(0f, 0f), Offset(size.width - r, 0f),
                Offset(0f, size.height - r), Offset(size.width - r, size.height - r),
            ).forEach { drawRect(theme.accent, it, Size(r, r)) }
        }
        .padding(horizontal = 16.dp, vertical = 14.dp)

    PanelStyle.NEON -> this
        .drawBehind {
            val cr = CornerRadius(16.dp.toPx())
            drawRoundRect(if (dark) theme.panelDark else theme.panel, cornerRadius = cr)
            // brilho externo + linha neon em degradê
            drawRoundRect(theme.accent.copy(alpha = 0.18f), cornerRadius = cr, style = Stroke(width = 10.dp.toPx()))
            drawRoundRect(
                Brush.linearGradient(listOf(theme.accent, theme.accent2)),
                cornerRadius = cr,
                style = Stroke(width = 2.dp.toPx()),
            )
        }
        .padding(horizontal = 16.dp, vertical = 14.dp)

    PanelStyle.COSMIC -> this
        .drawBehind {
            val cr = CornerRadius(22.dp.toPx())
            drawRoundRect(if (dark) theme.panelDark else theme.panel, cornerRadius = cr)
            drawRoundRect(theme.border.copy(alpha = 0.55f), cornerRadius = cr, style = Stroke(width = 1.dp.toPx()))
            // pontinhos dourados nos cantos, como instrumentos de navegação
            val d = 3.dp.toPx()
            val m = 10.dp.toPx()
            listOf(Offset(m, m), Offset(size.width - m, m), Offset(m, size.height - m), Offset(size.width - m, size.height - m))
                .forEach { drawCircle(theme.accent2, radius = d / 2, center = it) }
        }
        .padding(horizontal = 18.dp, vertical = 16.dp)
}

@Composable
fun ThemedPanel(
    theme: LauncherTheme,
    modifier: Modifier = Modifier,
    dark: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.themedPanel(theme, dark), content = content)
}

/** Título de seção (com marcador diferente em cada tema). */
@Composable
fun SectionTitle(text: String, theme: LauncherTheme, modifier: Modifier = Modifier) {
    val prefix = when (theme.style) {
        PanelStyle.PIXEL -> "▶ "
        PanelStyle.NEON -> "// "
        PanelStyle.COSMIC -> "✦ "
    }
    TText(prefix + text, theme, size = 12.sp, color = theme.accent, modifier = modifier, maxLines = 1)
}

/** Barra de progresso: blocos de XP no RPG, barra contínua nos outros. */
@Composable
fun ProgressBar(theme: LauncherTheme, progress: Float, modifier: Modifier = Modifier) {
    val p = progress.coerceIn(0f, 1f)
    when (theme.style) {
        PanelStyle.PIXEL -> Row(modifier.height(12.dp)) {
            val blocks = 10
            val filled = (p * blocks + 0.001f).toInt()
            repeat(blocks) { i ->
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(end = 2.dp)
                        .background(if (i < filled) theme.accent2 else Color(0xFF0B0F33))
                        .border(1.dp, Color(0xFF07050F)),
                )
            }
        }
        else -> Box(
            modifier
                .height(6.dp)
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.12f)),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(p)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(theme.accent, theme.accent2))),
            )
        }
    }
}

/** Ícone do app; no tema RPG vira pixel art dentro de um "slot" de inventário. */
@Composable
fun AppIcon(app: AppInfo, theme: LauncherTheme, size: Dp) {
    val pixel = theme.style == PanelStyle.PIXEL
    val bmp = if (pixel) app.pixelIcon else app.icon
    val inner = if (pixel) size - 10.dp else size
    Box(
        modifier = if (pixel) {
            Modifier
                .size(size)
                .background(Color(0xFF0B0F33))
                .border(2.dp, theme.border.copy(alpha = 0.7f))
        } else {
            Modifier.size(size)
        },
        contentAlignment = Alignment.Center,
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = app.label,
                modifier = Modifier.size(inner),
                filterQuality = if (pixel) FilterQuality.None else FilterQuality.Medium,
            )
        } else {
            Box(
                Modifier
                    .size(inner)
                    .clip(RoundedCornerShape(if (pixel) 0.dp else 12.dp))
                    .background(theme.accent2),
                contentAlignment = Alignment.Center,
            ) {
                TText(app.label.take(1).uppercase(), theme, size = 18.sp, color = Color.White)
            }
        }
    }
}

@Composable
fun AppLabel(app: AppInfo, theme: LauncherTheme, modifier: Modifier = Modifier) {
    TText(
        app.label,
        theme,
        size = if (theme.style == PanelStyle.PIXEL) 10.sp else 11.sp,
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        maxLines = 1,
        align = TextAlign.Center,
    )
}
