@file:OptIn(ExperimentalFoundationApi::class)

package com.lucas.portal

import android.content.Intent
import android.provider.AlarmClock
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ptBR: Locale = Locale.forLanguageTag("pt-BR")
private val noRipple: MutableInteractionSource
    @Composable get() = remember { MutableInteractionSource() }

/** Margem interna da moldura (onde o conteúdo começa). */
private val FrameSide = 30.dp

// =====================================================================
// TOPO: relógio à esquerda, clima à direita (igual ao exemplo)
// =====================================================================

@Composable
fun TopHud(now: LocalDateTime, weather: Weather?, cityLabel: String, onRefreshWeather: () -> Unit) {
    val context = LocalContext.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = FrameSide + 6.dp, end = FrameSide, top = 44.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.clickable(noRipple, null) {
                AppRepository.safeStart(
                    context,
                    Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    "Não achei o app de alarmes",
                )
            },
        ) {
            StoneText(now.format(DateTimeFormatter.ofPattern("HH:mm")), size = 56.sp, spacing = (-1).sp)
            val d = now.format(DateTimeFormatter.ofPattern("EEE, d 'de' MMM", ptBR))
                .replace(".", "")
                .split(" ")
                .joinToString(" ") { w -> if (w == "de") w else w.replaceFirstChar { it.uppercase() } }
            GText(d, size = 17.sp, color = G.Silver)
            Spacer(Modifier.height(6.dp))
            StarDivider(width = 150.dp, height = 20.dp)
        }
        Spacer(Modifier.weight(1f))
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .padding(top = 6.dp)
                .clickable(noRipple, null) { onRefreshWeather() },
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                WeatherIcon(weather?.code ?: 3, weather?.isDay ?: true, 44.dp)
                Spacer(Modifier.width(8.dp))
                GText(if (weather != null) "${weather.temp}°C" else "--°C", size = 27.sp, family = G.Garamond)
            }
            Spacer(Modifier.height(4.dp))
            GText("$cityLabel ▾", size = 16.sp, color = G.Silver, modifier = Modifier.width(140.dp), align = TextAlign.Center)
            GText("toque para mudar", size = 11.sp, color = G.SilverDark)
            Spacer(Modifier.height(6.dp))
            StarDivider(width = 140.dp, height = 20.dp)
        }
    }
}

// =====================================================================
// PÁGINA 1: tela inicial limpa (wallpaper + favoritos)
// =====================================================================

@Composable
fun HomePage(
    now: LocalDateTime,
    weather: Weather?,
    cityLabel: String,
    isDefaultLauncher: Boolean,
    favorites: List<AppInfo?>,
    monoIcons: Boolean,
    onRefreshWeather: () -> Unit,
    onOpenDrawer: (Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    onLaunch: (AppInfo) -> Unit,
    onUnpin: (Int) -> Unit,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val openDrawer by rememberUpdatedState(onOpenDrawer)
    Column(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                var total = 0f
                detectVerticalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = { if (total < -70f) openDrawer(false) },
                ) { _, dy -> total += dy }
            }
            .combinedClickable(
                interactionSource = noRipple,
                indication = null,
                onClick = {},
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onOpenSettings()
                },
            ),
    ) {
        TopHud(now, weather, cityLabel, onRefreshWeather)
        Spacer(Modifier.weight(1f))
        if (!isDefaultLauncher) {
            Box(
                Modifier
                    .padding(horizontal = FrameSide + 8.dp)
                    .fillMaxWidth()
                    .gothicPanel(LocalGothic.current, variant = 1)
                    .clickable { openHomeSettings(context) }
                    .padding(horizontal = 18.dp, vertical = 14.dp),
            ) {
                GText("Toque para definir o Portal como tela inicial", size = 15.sp, maxLines = 2, align = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(18.dp))
        }
        // dock de favoritos: 5 encaixes
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = FrameSide + 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            favorites.forEachIndexed { i, app ->
                if (app != null) {
                    AppSlot(app, monoIcons, size = 58.dp, showLabel = false, onLaunch = { onLaunch(app) }, menuFavoriteLabel = "Tirar do dock", onFavorite = { onUnpin(i) })
                } else {
                    EmptySlot(58.dp) {
                        Toast.makeText(context, "Segure um app e escolha \"Fixar no dock\"", Toast.LENGTH_SHORT).show()
                        onOpenDrawer(false)
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
    }
}

// =====================================================================
// PÁGINA 2: missões do dia
// =====================================================================

@Composable
fun MissionsPage(now: LocalDateTime, tasks: List<Task>, onToggle: (Task) -> Unit, onDelete: (Task) -> Unit, onAdd: () -> Unit) {
    val g = LocalGothic.current
    val done = tasks.count { it.done }
    Column(
        Modifier
            .fillMaxSize()
            .padding(start = FrameSide, end = FrameSide, top = 56.dp, bottom = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        GText("MISSÕES DO DIA", size = 24.sp, family = G.Cinzel, weight = FontWeight.Bold, spacing = 2.sp)
        val d = now.format(DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", ptBR)).replaceFirstChar { it.uppercase() }
        GText(d, size = 15.sp, color = G.SilverDim)
        Spacer(Modifier.height(8.dp))
        StarDivider(width = 220.dp, height = 18.dp, metal = true)
        Spacer(Modifier.height(16.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .gothicPanel(g, variant = 2, corner = 16.dp)
                .padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GText("$done de ${tasks.size} concluídas", size = 15.sp, color = G.SilverDim, modifier = Modifier.weight(1f))
                Box(
                    Modifier
                        .size(38.dp)
                        .clickable(onClick = onAdd),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(g.slotRed, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds, filterQuality = FilterQuality.High, colorFilter = G.theme.imageFilter)
                    GText("+", size = 24.sp, family = G.Cinzel, weight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(10.dp))
            RedProgress(if (tasks.isEmpty()) 0f else done.toFloat() / tasks.size)
            Spacer(Modifier.height(10.dp))
            if (tasks.isEmpty()) {
                GText("Nenhuma missão hoje. Toque em + para criar.", size = 16.sp, color = G.SilverDim, maxLines = 2)
            } else {
                LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false)) {
                    items(tasks, key = { it.id }) { t -> TaskRow(t, { onToggle(t) }, { onDelete(t) }) }
                }
            }
            if (tasks.isNotEmpty() && done == tasks.size) {
                Spacer(Modifier.height(8.dp))
                GText("Todas as missões cumpridas.", size = 15.sp, color = G.Red, weight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun RedProgress(p: Float) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(6.dp)
            .background(Color(0xFF050505))
            .background(Brush.verticalGradient(listOf(Color(0x22FFFFFF), Color.Transparent))),
    ) {
        Box(
            Modifier
                .fillMaxWidth(p.coerceIn(0f, 1f))
                .fillMaxHeight()
                .background(Brush.horizontalGradient(listOf(G.RedDark, G.Red))),
        )
    }
}

@Composable
private fun TaskRow(task: Task, onToggle: () -> Unit, onDelete: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    var menu by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = onToggle,
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        menu = true
                    },
                )
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // losango: contorno prata = pendente, vermelho cheio = cumprida
            Box(
                Modifier
                    .padding(horizontal = 4.dp)
                    .size(14.dp)
                    .rotate(45f)
                    .background(if (task.done) G.Red else G.SilverDim)
                    .padding(2.dp)
                    .background(if (task.done) G.Red else G.Ink),
            )
            Spacer(Modifier.width(14.dp))
            GText(
                task.text,
                size = 18.sp,
                color = if (task.done) G.SilverDark else G.Silver,
                decoration = if (task.done) TextDecoration.LineThrough else null,
                maxLines = 2,
                modifier = Modifier.weight(1f),
            )
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(text = { GText("Excluir missão") }, onClick = {
                menu = false
                onDelete()
            })
        }
    }
}

// =====================================================================
// PARTE DE BAIXO FIXA: indicador de página + player + ornamento
// =====================================================================

@Composable
fun BottomHud(pager: PagerState, music: MusicInfo?, playing: Boolean, energy: () -> Float, onSettings: () -> Unit, onPrev: () -> Unit, onPlay: () -> Unit, onNext: () -> Unit, onTapTitle: () -> Unit) {
    val g = LocalGothic.current
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            repeat(pager.pageCount) { i ->
                val sel = pager.currentPage == i
                Box(
                    Modifier
                        .size(8.dp)
                        .rotate(45f)
                        .background(if (sel) G.Red else G.SilverDark),
                )
            }
            Spacer(Modifier.width(6.dp))
            // engrenagem: abre os ajustes (tema, wallpaper, efeitos…)
            Box(
                Modifier.size(28.dp).clickable(noRipple, null, onClick = onSettings),
                contentAlignment = Alignment.Center,
            ) { GText("⚙", size = 18.sp, color = G.SilverDim) }
        }
        Spacer(Modifier.height(12.dp))
        MusicBar(music, playing, energy, onPrev, onPlay, onNext, onTapTitle, Modifier.padding(horizontal = FrameSide - 6.dp))
        Spacer(Modifier.height(12.dp))
        StarDivider(width = 300.dp, height = 18.dp)
        Spacer(Modifier.height(22.dp))
    }
}


/** Barra do player (tela inicial e tela de bloqueio). */
@Composable
fun MusicBar(
    music: MusicInfo?,
    playing: Boolean,
    energy: () -> Float,
    onPrev: () -> Unit,
    onPlay: () -> Unit,
    onNext: () -> Unit,
    onTapTitle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val g = LocalGothic.current
    Row(
        modifier
            .fillMaxWidth()
                .height(50.dp)
                .musicBarBackground(g)
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Equalizer(playing = playing, size = 24.dp, energy = energy)
            Spacer(Modifier.width(14.dp))
            Column(
                Modifier
                    .weight(1f)
                    .clickable(noRipple, null) { onTapTitle() },
            ) {
                GText(music?.title ?: if (playing) "Tocando agora" else "Nenhuma música", size = 17.sp)
                music?.artist?.let { GText(it, size = 12.sp, color = G.SilverDim) }
            }
            PlayerButton(-1, false, 22.dp, onPrev)
            Spacer(Modifier.width(10.dp))
            PlayerButton(0, playing, 26.dp, onPlay)
            Spacer(Modifier.width(10.dp))
            PlayerButton(1, false, 22.dp, onNext)
        }
}

@Composable
private fun PlayerButton(kind: Int, playing: Boolean, size: Dp, onClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    Box(
        Modifier
            .size(40.dp)
            .clickable(noRipple, null) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) { PlayerGlyph(kind, playing, size) }
}

// =====================================================================
// ENCAIXES DE APP
// =====================================================================

@Composable
fun EmptySlot(size: Dp, onClick: () -> Unit) {
    val g = LocalGothic.current
    Box(Modifier.size(size).clickable(noRipple, null, onClick = onClick), contentAlignment = Alignment.Center) {
        Image(g.slot, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds, filterQuality = FilterQuality.High, alpha = 0.75f)
        GText("+", size = 20.sp, color = G.SilverDark, family = G.Cinzel)
    }
}

@Composable
fun AppSlot(
    app: AppInfo,
    monoIcons: Boolean,
    size: Dp,
    showLabel: Boolean,
    onLaunch: () -> Unit,
    menuFavoriteLabel: String,
    onFavorite: () -> Unit,
) {
    val g = LocalGothic.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var menu by remember { mutableStateOf(false) }
    Box {
        Column(
            Modifier.combinedClickable(
                interactionSource = noRipple,
                indication = null,
                onClick = onLaunch,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    menu = true
                },
            ),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(size), contentAlignment = Alignment.Center) {
                Image(if (menu) g.slotRed else g.slot, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds, filterQuality = FilterQuality.High, colorFilter = G.theme.imageFilter)
                val icon = app.icon
                if (icon != null) {
                    Image(
                        icon,
                        app.label,
                        Modifier.size(size * 0.58f),
                        colorFilter = if (monoIcons) G.grayscale(1.1f) else null,
                        filterQuality = FilterQuality.Medium,
                    )
                } else {
                    GText(app.label.take(1).uppercase(), size = 20.sp, family = G.Cinzel)
                }
            }
            if (showLabel) {
                GText(app.label, size = 13.sp, color = G.Silver, align = TextAlign.Center, shadow = false, modifier = Modifier.width(size + 18.dp).padding(top = 4.dp))
            }
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(text = { GText(menuFavoriteLabel) }, onClick = {
                menu = false
                onFavorite()
            })
            DropdownMenuItem(text = { GText("Informações do app") }, onClick = {
                menu = false
                AppRepository.openInfo(context, app)
            })
            DropdownMenuItem(text = { GText("Desinstalar", color = G.Red) }, onClick = {
                menu = false
                AppRepository.uninstall(context, app)
            })
        }
    }
}

// =====================================================================
// GAVETA DE APPS
// =====================================================================

@Composable
fun AppDrawer(
    apps: List<AppInfo>,
    pinnedKeys: List<String>,
    monoIcons: Boolean,
    focusSearch: Boolean,
    onClose: () -> Unit,
    onLaunch: (AppInfo) -> Unit,
    onTogglePin: (AppInfo) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val g = LocalGothic.current
    var query by remember { mutableStateOf("") }
    val filtered = remember(query, apps) {
        val q = normalize(query.trim())
        if (q.isEmpty()) apps else apps.filter { it.searchKey.contains(q) }
    }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(focusSearch) {
        if (focusSearch) {
            delay(250)
            runCatching { focus.requestFocus() }
            keyboard?.show()
        }
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(G.Ink)
            .clickable(noRipple, null) { },
    ) {
        // sem moldura: a gaveta fica leve para buscar e rolar
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars).padding(horizontal = 6.dp, vertical = 4.dp)) {
            Column(
                Modifier
                    .fillMaxSize()
                    .imePadding()
                    .padding(start = 18.dp, end = 18.dp, top = 24.dp, bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.width(36.dp))
                    GText("GRIMÓRIO", size = 26.sp, family = G.Cinzel, weight = FontWeight.Bold, spacing = 3.sp, modifier = Modifier.weight(1f), align = TextAlign.Center)
                    Box(Modifier.size(36.dp).clickable(noRipple, null, onClick = onOpenSettings), contentAlignment = Alignment.Center) {
                        GText("⚙", size = 22.sp, color = G.SilverDim)
                    }
                }
                GText("${apps.size} aplicativos", size = 14.sp, color = G.SilverDim)
                Spacer(Modifier.height(6.dp))
                StarDivider(width = 200.dp, height = 16.dp, metal = true)
                Spacer(Modifier.height(14.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .gothicPanel(g, variant = 1)
                        .padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GothicField(
                        value = query,
                        onChange = { query = it },
                        placeholder = "Buscar aplicativo…",
                        modifier = Modifier.weight(1f).focusRequester(focus),
                        imeAction = ImeAction.Go,
                        onAction = { filtered.firstOrNull()?.let(onLaunch) },
                    )
                    if (query.isNotEmpty()) {
                        Box(Modifier.size(30.dp).clickable(noRipple, null) { query = "" }, contentAlignment = Alignment.Center) {
                            GText("✕", size = 16.sp, color = G.SilverDim)
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                if (filtered.isEmpty()) {
                    GText("Nenhum aplicativo encontrado.", size = 16.sp, color = G.SilverDim)
                }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(bottom = 16.dp),
                ) {
                    itemsIndexed(filtered, key = { _, a -> a.key }) { index, app ->
                        // cascata só ao abrir a gaveta; durante a busca os ícones aparecem direto
                        Box(if (query.isEmpty()) Modifier.appear(index) else Modifier, contentAlignment = Alignment.TopCenter) {
                            AppSlot(
                                app,
                                monoIcons,
                                size = 56.dp,
                                showLabel = true,
                                onLaunch = { onLaunch(app) },
                                menuFavoriteLabel = if (app.key in pinnedKeys) "Tirar do dock" else "Fixar no dock",
                                onFavorite = { onTogglePin(app) },
                            )
                        }
                    }
                }
                Box(Modifier.clickable(noRipple, null, onClick = onClose).padding(8.dp)) {
                    GText("▼  fechar", size = 14.sp, color = G.SilverDim)
                }
            }
        }
    }
}

@Composable
fun GothicField(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    imeAction: ImeAction = ImeAction.Done,
    onAction: () -> Unit = {},
) {
    Box(modifier, contentAlignment = Alignment.CenterStart) {
        if (value.isEmpty()) GText(placeholder, size = 17.sp, color = G.SilverDim)
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = TextStyle(color = G.Silver, fontSize = 17.sp, fontFamily = G.Garamond),
            cursorBrush = SolidColor(G.Red),
            keyboardOptions = KeyboardOptions(imeAction = imeAction),
            keyboardActions = KeyboardActions(onAny = { onAction() }),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

// =====================================================================
// DIÁLOGOS
// =====================================================================

@Composable
private fun GothicDialog(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val g = LocalGothic.current
    Dialog(onDismissRequest = onDismiss) {
        Box(Modifier.fillMaxWidth()) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .gothicPanel(g, variant = 2, corner = 16.dp)
                    .padding(horizontal = 24.dp, vertical = 26.dp),
            ) { content() }
            OrnateCorners(44.dp)
        }
    }
}

@Composable
fun GothicButton(label: String, modifier: Modifier = Modifier, red: Boolean = false, onClick: () -> Unit) {
    val g = LocalGothic.current
    Box(
        modifier
            .height(48.dp)
            .gothicPanel(g, variant = if (red) 1 else 0, corner = 12.dp)
            .clickable(noRipple, null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        GText(label, size = 16.sp, family = G.Cinzel, weight = FontWeight.Bold, spacing = 1.sp)
    }
}

/** Tela "Como usar": aparece na primeira vez e pelos ajustes. */
@Composable
fun TipsDialog(onClose: () -> Unit) {
    val tips = listOf(
        "Deslize para cima" to "abre o Grimório: todos os apps e a busca",
        "Deslize para os lados" to "Missões do dia e Almas consumidas",
        "⚙ ao lado das bolinhas" to "Ajustes: tema de cor, wallpaper, efeitos, bloqueio",
        "Toque na temperatura" to "muda a cidade ou usa sua localização",
        "Segure um app" to "fixa no dock, informações ou desinstalar",
        "Toque no relógio" to "abre os alarmes",
        "Player" to "voltar, tocar e passar música, até no bloqueio",
    )
    GothicDialog(onClose) {
        Column(Modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
            GText("COMO USAR", size = 20.sp, family = G.Cinzel, weight = FontWeight.Bold, spacing = 2.sp)
            Spacer(Modifier.height(6.dp))
            StarDivider(width = 160.dp, height = 14.dp)
            Spacer(Modifier.height(12.dp))
            tips.forEach { (a, b) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.Top) {
                    Box(Modifier.padding(top = 7.dp).size(8.dp).rotate(45f).background(G.Red))
                    Spacer(Modifier.width(12.dp))
                    Column {
                        GText(a, size = 16.sp, weight = FontWeight.SemiBold)
                        GText(b, size = 14.sp, color = G.SilverDim, maxLines = 2)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            GothicButton("Entendi", Modifier.fillMaxWidth(), red = true, onClick = onClose)
        }
    }
}

@Composable
fun WeatherDialog(
    weather: Weather?,
    cityLabel: String,
    auto: Boolean,
    onUseLocation: () -> Unit,
    onRefresh: () -> Unit,
    onCity: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val g = LocalGothic.current
    var city by remember { mutableStateOf(cityLabel) }
    GothicDialog(onDismiss) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            GText("CLIMA", size = 20.sp, family = G.Cinzel, weight = FontWeight.Bold, spacing = 2.sp)
            Spacer(Modifier.height(6.dp))
            StarDivider(width = 160.dp, height = 14.dp)
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                WeatherIcon(weather?.code ?: 3, weather?.isDay ?: true, 40.dp)
                Spacer(Modifier.width(10.dp))
                GText(if (weather != null) "${weather.temp}°C" else "--°C", size = 26.sp)
            }
            GText(cityLabel, size = 16.sp, color = G.SilverDim)
            GText(if (auto) "Localização automática" else "Cidade escolhida", size = 12.sp, color = G.SilverDark)
            Spacer(Modifier.height(14.dp))
            GothicButton("Usar minha localização", Modifier.fillMaxWidth(), red = !auto, onClick = onUseLocation)
            Spacer(Modifier.height(14.dp))
            Label("Ou digite uma cidade")
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .gothicPanel(g, variant = 1, corner = 12.dp)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                GothicField(city, { city = it }, "Ex.: Porto Alegre, RS", Modifier.fillMaxWidth()) { onCity(city.trim()) }
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GothicButton("Atualizar", Modifier.weight(1f), onClick = onRefresh)
                GothicButton("Salvar", Modifier.weight(1f), red = true) { onCity(city.trim()) }
            }
        }
    }
}

@Composable
fun AddTaskDialog(onAdd: (String) -> Unit, onDismiss: () -> Unit) {
    val g = LocalGothic.current
    var text by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(150)
        runCatching { focus.requestFocus() }
    }
    GothicDialog(onDismiss) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            GText("NOVA MISSÃO", size = 20.sp, family = G.Cinzel, weight = FontWeight.Bold, spacing = 2.sp)
            Spacer(Modifier.height(6.dp))
            StarDivider(width = 160.dp, height = 14.dp)
            Spacer(Modifier.height(16.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .gothicPanel(g, variant = 1, corner = 12.dp)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                GothicField(text, { text = it }, "O que precisa fazer hoje?", Modifier.fillMaxWidth().focusRequester(focus)) {
                    if (text.isNotBlank()) onAdd(text.trim())
                }
            }
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GothicButton("Cancelar", Modifier.weight(1f), onClick = onDismiss)
                GothicButton("Criar", Modifier.weight(1f), red = true) {
                    if (text.isNotBlank()) onAdd(text.trim())
                }
            }
        }
    }
}

@Composable
fun SettingsDialog(
    prefs: Prefs,
    hasWallpaper: Boolean,
    dim: Float,
    monoIcons: Boolean,
    cityLabel: String,
    musicAccess: Boolean,
    onTheme: (PortalTheme) -> Unit,
    onTips: () -> Unit,
    effects: Boolean,
    onEffects: (Boolean) -> Unit,
    fireReactive: Boolean,
    onFireReactive: (Boolean) -> Unit,
    lockEnabled: Boolean,
    onLock: (Boolean) -> Unit,
    onPickWallpaper: () -> Unit,
    onClearWallpaper: () -> Unit,
    onDim: (Float) -> Unit,
    onMono: (Boolean) -> Unit,
    onCity: (String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val g = LocalGothic.current
    var city by remember { mutableStateOf(cityLabel) }
    GothicDialog(onClose) {
        Column(Modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
            GText("AJUSTES", size = 22.sp, family = G.Cinzel, weight = FontWeight.Bold, spacing = 3.sp)
            Spacer(Modifier.height(6.dp))
            StarDivider(width = 170.dp, height = 14.dp)
            Spacer(Modifier.height(18.dp))

            GText("TEMA", size = 14.sp, family = G.Cinzel, weight = FontWeight.Bold, color = G.Red, spacing = 1.sp, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                PortalThemes.all.forEach { t ->
                    val sel = t.id == G.theme.id
                    Column(
                        Modifier.clickable(noRipple, null) { onTheme(t) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            Modifier
                                .size(if (sel) 36.dp else 30.dp)
                                .rotate(45f)
                                .background(if (sel) G.Silver else G.SilverDark)
                                .padding(2.dp)
                                .background(Brush.linearGradient(listOf(t.bright, t.accentDark))),
                        )
                        Spacer(Modifier.height(6.dp))
                        GText(t.name, size = 12.sp, color = if (sel) G.Silver else G.SilverDim)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Label("Wallpaper (fica sempre acinzentado)")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GothicButton("Escolher", Modifier.weight(1f), red = true, onClick = onPickWallpaper)
                if (hasWallpaper) GothicButton("Remover", Modifier.weight(1f), onClick = onClearWallpaper)
            }
            Spacer(Modifier.height(14.dp))
            Label("Escurecer o wallpaper")
            Slider(
                value = dim,
                onValueChange = onDim,
                valueRange = 0f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = G.Red,
                    activeTrackColor = G.Red,
                    inactiveTrackColor = G.SilverDark,
                ),
            )

            Spacer(Modifier.height(6.dp))
            Row(
                Modifier.fillMaxWidth().clickable(noRipple, null) { onMono(!monoIcons) }.padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GText("Ícones em tons de cinza", size = 17.sp, modifier = Modifier.weight(1f))
                Switch(
                    checked = monoIcons,
                    onCheckedChange = onMono,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = G.Silver,
                        checkedTrackColor = G.Red,
                        uncheckedThumbColor = G.SilverDim,
                        uncheckedTrackColor = Color(0xFF1C1A1A),
                        uncheckedBorderColor = G.SilverDark,
                    ),
                )
            }

            Row(
                Modifier.fillMaxWidth().clickable(noRipple, null) { onEffects(!effects) }.padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GText("Efeitos visuais (brasas, fogo, névoa)", size = 17.sp, maxLines = 2, modifier = Modifier.weight(1f))
                Switch(
                    checked = effects,
                    onCheckedChange = onEffects,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = G.Silver,
                        checkedTrackColor = G.Red,
                        uncheckedThumbColor = G.SilverDim,
                        uncheckedTrackColor = Color(0xFF1C1A1A),
                        uncheckedBorderColor = G.SilverDark,
                    ),
                )
            }

            Row(
                Modifier.fillMaxWidth().clickable(noRipple, null) { onFireReactive(!fireReactive) }.padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GText("Fogo reage à música", size = 17.sp, modifier = Modifier.weight(1f))
                Switch(
                    checked = fireReactive,
                    onCheckedChange = onFireReactive,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = G.Silver,
                        checkedTrackColor = G.Red,
                        uncheckedThumbColor = G.SilverDim,
                        uncheckedTrackColor = Color(0xFF1C1A1A),
                        uncheckedBorderColor = G.SilverDark,
                    ),
                )
            }
            Label("O Android chama de permissão de microfone, mas o Portal só mede o som que já está tocando. Nada é gravado.")

            Spacer(Modifier.height(14.dp))
            Label("Cidade do clima")
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier
                        .weight(1f)
                        .height(48.dp)
                        .gothicPanel(g, variant = 0, corner = 12.dp)
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    GothicField(city, { city = it }, "Ex.: Sapiranga, RS") { onCity(city.trim()) }
                }
                GothicButton("OK", Modifier.width(64.dp), red = true) { onCity(city.trim()) }
            }

            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.fillMaxWidth().clickable(noRipple, null) { onLock(!lockEnabled) }.padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GText("Tela de bloqueio Portal", size = 17.sp, modifier = Modifier.weight(1f))
                Switch(
                    checked = lockEnabled,
                    onCheckedChange = onLock,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = G.Silver,
                        checkedTrackColor = G.Red,
                        uncheckedThumbColor = G.SilverDim,
                        uncheckedTrackColor = Color(0xFF1C1A1A),
                        uncheckedBorderColor = G.SilverDark,
                    ),
                )
            }
            Label("Aparece ao ligar a tela; sua senha do Android continua valendo depois.")
            GothicButton("Ver a tela de bloqueio", Modifier.fillMaxWidth()) { LockControl.show(context) }

            Spacer(Modifier.height(14.dp))
            GothicButton("Definir como tela inicial", Modifier.fillMaxWidth()) { openHomeSettings(context) }
            Spacer(Modifier.height(10.dp))
            GothicButton("Ajustes do Android", Modifier.fillMaxWidth()) {
                AppRepository.safeStart(context, Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), "Não deu para abrir")
            }
            Spacer(Modifier.height(10.dp))
            GothicButton("Fechar", Modifier.fillMaxWidth(), red = true, onClick = onClose)
            Spacer(Modifier.height(10.dp))
            val version = remember {
                runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "?"
            }
            GothicButton("Como usar", Modifier.fillMaxWidth(), onClick = onTips)
            Spacer(Modifier.height(10.dp))
            GText("Portal Launcher versão $version", size = 13.sp, color = G.SilverDim, maxLines = 1, align = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun Label(text: String) {
    GText(text, size = 14.sp, color = G.SilverDim, maxLines = 2, modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp))
}

fun openHomeSettings(context: android.content.Context) {
    val ok = AppRepository.safeStart(
        context,
        Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        "Abrindo os ajustes gerais…",
    )
    if (!ok) AppRepository.safeStart(context, Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), "Não deu para abrir")
}

