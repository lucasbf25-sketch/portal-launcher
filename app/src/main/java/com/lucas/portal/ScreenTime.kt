package com.lucas.portal

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// =====================================================================
// TEMPO DE TELA ("almas consumidas"): lido só no próprio celular
// =====================================================================

data class AppUse(val label: String, val ms: Long, val icon: ImageBitmap?)
data class DayUse(val totalMs: Long, val unlocks: Int, val top: List<AppUse>)

object ScreenTime {
    fun hasAccess(ctx: Context): Boolean {
        val ops = ctx.getSystemService(AppOpsManager::class.java)
        val mode = if (Build.VERSION.SDK_INT >= 29) {
            ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        } else {
            @Suppress("DEPRECATION")
            ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun openAccessSettings(ctx: Context) {
        AppRepository.safeStart(
            ctx,
            Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            "Não deu para abrir o acesso ao uso",
        )
    }

    /** Soma o tempo de cada app em primeiro plano desde a meia-noite. */
    suspend fun today(ctx: Context, apps: List<AppInfo>): DayUse? = withContext(Dispatchers.IO) {
        if (!hasAccess(ctx)) return@withContext null
        runCatching {
            val usm = ctx.getSystemService(UsageStatsManager::class.java)
            val start = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val end = System.currentTimeMillis()
            val events = usm.queryEvents(start, end)
            val e = UsageEvents.Event()
            val total = HashMap<String, Long>()
            var unlocks = 0
            var current: String? = null
            var since = 0L
            fun close(at: Long) {
                current?.let { total[it] = (total[it] ?: 0L) + (at - since).coerceAtLeast(0L) }
                current = null
            }
            while (events.hasNextEvent()) {
                events.getNextEvent(e)
                when (e.eventType) {
                    1 -> { // app foi para a frente
                        close(e.timeStamp)
                        current = e.packageName
                        since = e.timeStamp
                    }
                    2 -> if (e.packageName == current) close(e.timeStamp) // app saiu da frente
                    16 -> close(e.timeStamp) // tela apagou
                    18 -> unlocks++ // desbloqueio
                }
            }
            close(end)

            // não conta o próprio Portal, outras telas iniciais e a interface do sistema
            val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            @Suppress("DEPRECATION")
            val homes = ctx.packageManager.queryIntentActivities(homeIntent, 0).map { it.activityInfo.packageName }.toSet()
            val skip = homes + ctx.packageName + "com.android.systemui"
            val counted = total.filterKeys { it !in skip }.filterValues { it >= 1000L }

            val byPkg = apps.associateBy { it.packageName }
            val top = counted.entries.sortedByDescending { it.value }.take(5).map { (pkg, ms) ->
                val app = byPkg[pkg]
                val label = app?.label ?: runCatching {
                    ctx.packageManager.getApplicationLabel(ctx.packageManager.getApplicationInfo(pkg, PackageManager.GET_META_DATA)).toString()
                }.getOrDefault(pkg)
                AppUse(label, ms, app?.icon)
            }
            DayUse(counted.values.sum(), unlocks, top)
        }.getOrNull()
    }
}

fun formatUse(ms: Long): String {
    val min = ms / 60000
    val h = min / 60
    val m = min % 60
    return when {
        h == 0L -> "${m}min"
        m == 0L -> "${h}h"
        else -> "${h}h${m.toString().padStart(2, '0')}"
    }
}

/** Uma alma: espírito com cauda ondulada; acesa brilha na cor do tema. */
private fun soulPath(cx: Float, top: Float, w: Float, h: Float): Path = Path().apply {
    val r = w / 2
    moveTo(cx - r, top + r)
    arcTo(Rect(cx - r, top, cx + r, top + 2 * r), 180f, 180f, false)
    lineTo(cx + r, top + h * 0.82f)
    val step = w / 3
    var x = cx + r
    var up = true
    for (i in 0 until 3) {
        val nx = x - step
        quadraticBezierTo(x - step / 2, top + if (up) h else h * 0.7f, nx, top + h * 0.82f)
        x = nx
        up = !up
    }
    close()
}

@Composable
private fun Souls(totalMs: Long, modifier: Modifier = Modifier) {
    val lit = ((totalMs / 60000) / 15).toInt()
    Canvas(modifier) {
        val cols = 8
        val rows = 3
        val cw = size.width / cols
        val ch = size.height / rows
        val w = cw * 0.52f
        val h = ch * 0.72f
        for (i in 0 until cols * rows) {
            val cx = cw * (i % cols + 0.5f)
            val top = ch * (i / cols) + (ch - h) / 2
            val p = soulPath(cx, top, w, h)
            if (i < lit) {
                drawCircle(
                    Brush.radialGradient(listOf(G.Red.copy(alpha = 0.45f), Color.Transparent), Offset(cx, top + h * 0.45f), w * 1.1f),
                    radius = w * 1.1f,
                    center = Offset(cx, top + h * 0.45f),
                    blendMode = BlendMode.Plus,
                )
                drawPath(p, Brush.verticalGradient(listOf(Color(0xFFF3EEE6), G.theme.bright, G.Red.copy(alpha = 0.2f)), startY = top, endY = top + h))
                // olhos
                drawOval(Color(0xFF1A0E0E), Offset(cx - w * 0.26f, top + h * 0.3f), androidx.compose.ui.geometry.Size(w * 0.17f, h * 0.17f))
                drawOval(Color(0xFF1A0E0E), Offset(cx + w * 0.09f, top + h * 0.3f), androidx.compose.ui.geometry.Size(w * 0.17f, h * 0.17f))
            } else {
                drawPath(p, G.SilverDark.copy(alpha = 0.45f), style = Stroke(width = 1.2f * density))
            }
        }
        if (lit > cols * rows) {
            // passou de 6h: a última alma ganha um brilho extra
            drawCircle(G.Red.copy(alpha = 0.35f), cw * 0.45f, Offset(size.width - cw / 2, size.height - ch / 2), blendMode = BlendMode.Plus)
        }
    }
}

@Composable
fun SoulsPage(
    now: LocalDateTime,
    use: DayUse?,
    hasAccess: Boolean,
    limitMin: Int,
    onGrant: () -> Unit,
    onLimit: () -> Unit,
) {
    val g = LocalGothic.current
    val noRipple = remember { MutableInteractionSource() }
    Column(
        Modifier
            .fillMaxSize()
            .padding(start = 30.dp, end = 30.dp, top = 56.dp, bottom = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        GText("ALMAS CONSUMIDAS", size = 22.sp, family = G.Cinzel, weight = FontWeight.Bold, spacing = 2.sp)
        val d = now.format(DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", Locale.forLanguageTag("pt-BR"))).replaceFirstChar { it.uppercase() }
        GText(d, size = 15.sp, color = G.SilverDim)
        Spacer(Modifier.height(8.dp))
        StarDivider(width = 220.dp, height = 18.dp, metal = true)
        Spacer(Modifier.height(10.dp))

        if (!hasAccess) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .gothicPanel(g, variant = 2, corner = 16.dp)
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Souls(0L, Modifier.fillMaxWidth().height(90.dp))
                Spacer(Modifier.height(14.dp))
                GText(
                    "Para contar o tempo de tela, o Android pede o \"Acesso ao uso\". Os dados ficam só no seu celular.",
                    size = 16.sp, maxLines = 4, align = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
                GothicButton("Liberar acesso ao uso", Modifier.fillMaxWidth(), red = true, onClick = onGrant)
            }
            return
        }

        val total = use?.totalMs ?: 0L
        StoneText(formatUse(total), size = 52.sp, spacing = (-1).sp)
        GText("almas consumidas hoje", size = 15.sp, color = G.SilverDim)
        Spacer(Modifier.height(8.dp))
        Souls(total, Modifier.fillMaxWidth().height(96.dp))
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            GText("Portais abertos: ${use?.unlocks ?: 0}", size = 14.sp, color = G.SilverDim, modifier = Modifier.weight(1f))
            val limitText = when {
                limitMin <= 0 -> "Sem limite"
                total >= limitMin * 60000L -> "Limite de ${formatUse(limitMin * 60000L)} ultrapassado"
                else -> "Faltam ${formatUse(limitMin * 60000L - total)}"
            }
            GText(
                limitText,
                size = 14.sp,
                color = if (limitMin > 0 && total >= limitMin * 60000L) G.Red else G.SilverDim,
                modifier = Modifier.clickable(noRipple, null, onClick = onLimit),
            )
        }
        Spacer(Modifier.height(10.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .gothicPanel(g, variant = 2, corner = 16.dp)
                .padding(horizontal = 18.dp, vertical = 14.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            GText("QUEM MAIS DEVOROU", size = 14.sp, family = G.Cinzel, weight = FontWeight.Bold, color = G.Red, spacing = 1.sp)
            Spacer(Modifier.height(8.dp))
            val top = use?.top.orEmpty()
            if (top.isEmpty()) GText("Nenhuma alma perdida ainda hoje.", size = 15.sp, color = G.SilverDim)
            val max = top.maxOfOrNull { it.ms }?.coerceAtLeast(1L) ?: 1L
            top.forEach { a ->
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (a.icon != null) {
                        Image(a.icon, null, Modifier.size(26.dp), filterQuality = FilterQuality.Medium)
                    } else {
                        Box(Modifier.size(26.dp).background(G.SilverDark))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Row {
                            GText(a.label, size = 15.sp, modifier = Modifier.weight(1f))
                            GText(formatUse(a.ms), size = 14.sp, color = G.SilverDim)
                        }
                        Box(Modifier.fillMaxWidth().height(4.dp).background(Color(0xFF050505))) {
                            Box(
                                Modifier
                                    .fillMaxWidth((a.ms.toFloat() / max).coerceIn(0.03f, 1f))
                                    .fillMaxHeight()
                                    .background(Brush.horizontalGradient(listOf(G.RedDark, G.Red))),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            GText(
                if (limitMin > 0) "Toque no limite para mudar (1h a 5h ou sem limite)." else "Toque em \"Sem limite\" para definir um limite diário.",
                size = 12.sp, color = G.SilverDark, maxLines = 2,
            )
        }
    }
}
