@file:OptIn(ExperimentalFoundationApi::class)

package com.lucas.portal

import android.content.Intent
import android.provider.AlarmClock
import android.provider.Settings
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.random.Random

private val ptBR: Locale = Locale.forLanguageTag("pt-BR")

private fun shapeFor(theme: LauncherTheme) = RoundedCornerShape(
    when (theme.style) {
        PanelStyle.PIXEL -> 0.dp
        PanelStyle.NEON -> 12.dp
        PanelStyle.COSMIC -> 16.dp
    },
)

private fun greeting(hour: Int) = when (hour) {
    in 5..11 -> "Bom dia"
    in 12..17 -> "Boa tarde"
    else -> "Boa noite"
}

// =====================================================================
// TELA INICIAL
// =====================================================================

@Composable
fun HomeScreen(
    theme: LauncherTheme,
    now: LocalDateTime,
    userName: String,
    isDefaultLauncher: Boolean,
    favorites: List<AppInfo>,
    tasks: List<Task>,
    onToggleTask: (Task) -> Unit,
    onDeleteTask: (Task) -> Unit,
    onAddTask: () -> Unit,
    onOpenDrawer: (focusSearch: Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    onLaunch: (AppInfo) -> Unit,
    onToggleFav: (AppInfo) -> Unit,
) {
    val context = LocalContext.current
    val openDrawer by rememberUpdatedState(onOpenDrawer)
    val pixel = theme.style == PanelStyle.PIXEL

    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.systemBars)
            .padding(horizontal = 16.dp)
            .pointerInput(Unit) {
                var total = 0f
                detectVerticalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = { if (total < -120f) openDrawer(false) },
                ) { _, dy -> total += dy }
            },
    ) {
        // --- topo: data + engrenagem ---
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            val date = now.format(DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", ptBR))
                .replaceFirstChar { it.uppercase() }
            TText(if (pixel) date.uppercase() else date, theme, size = 13.sp, color = theme.textDim, modifier = Modifier.weight(1f), maxLines = 1)
            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Filled.Settings, contentDescription = "Configurações", tint = theme.text)
            }
        }

        // --- relógio (toque abre os alarmes) ---
        TText(
            now.format(DateTimeFormatter.ofPattern("HH:mm")),
            theme,
            size = if (pixel) 68.sp else 76.sp,
            glow = true,
            maxLines = 1,
            modifier = Modifier.clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                AppRepository.safeStart(
                    context,
                    Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    "Não achei o app de alarmes",
                )
            },
        )
        val name = userName.ifBlank { theme.nickname }
        TText("${greeting(now.hour)}, $name!", theme, size = 18.sp, color = theme.accent, maxLines = 1)

        if (!isDefaultLauncher) {
            Spacer(Modifier.height(12.dp))
            ThemedPanel(theme, Modifier.fillMaxWidth().clickable { openHomeSettings(context) }) {
                TText("Toque aqui para tornar o Portal sua tela inicial", theme, size = 13.sp, color = theme.accent2)
            }
        }

        Spacer(Modifier.height(16.dp))

        // --- curiosidade (toque mostra outra) ---
        var idx by remember(theme.id) { mutableIntStateOf(Random.nextInt(theme.curiosities.size)) }
        ThemedPanel(
            theme,
            Modifier
                .fillMaxWidth()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                    idx = (idx + 1) % theme.curiosities.size
                },
        ) {
            SectionTitle(theme.curiosityTitle, theme)
            Spacer(Modifier.height(6.dp))
            TText(theme.curiosities[idx], theme, size = 13.sp, lineHeight = 18.sp, maxLines = 4)
        }

        Spacer(Modifier.height(14.dp))

        // --- tarefas do dia ---
        val done = tasks.count { it.done }
        ThemedPanel(theme, Modifier.fillMaxWidth().weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionTitle(theme.tasksTitle, theme, Modifier.weight(1f))
                TText("${theme.progressLabel} $done/${tasks.size}", theme, size = 12.sp, color = theme.accent2)
                Spacer(Modifier.width(6.dp))
                SquareButton(theme, onAddTask) {
                    Icon(Icons.Filled.Add, contentDescription = "Adicionar", tint = theme.text, modifier = Modifier.size(20.dp))
                }
            }
            Spacer(Modifier.height(8.dp))
            ProgressBar(theme, if (tasks.isEmpty()) 0f else done.toFloat() / tasks.size, Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            if (tasks.isEmpty()) {
                TText(theme.emptyTasks, theme, size = 13.sp, color = theme.textDim)
            } else {
                LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false)) {
                    items(tasks, key = { it.id }) { task ->
                        TaskRow(theme, task, onToggle = { onToggleTask(task) }, onDelete = { onDeleteTask(task) })
                    }
                }
            }
            if (tasks.isNotEmpty() && done == tasks.size) {
                Spacer(Modifier.height(4.dp))
                val win = when (theme.style) {
                    PanelStyle.PIXEL -> "LEVEL UP! Todas as missões concluídas."
                    PanelStyle.NEON -> "Show completo! A plateia pede bis."
                    PanelStyle.COSMIC -> "Rota concluída. Pouso perfeito."
                }
                TText(win, theme, size = 12.sp, color = theme.accent)
            }
        }

        Spacer(Modifier.height(12.dp))

        // --- barra de busca (abre a gaveta já digitando) ---
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { onOpenDrawer(true) }
                .themedPanel(theme, dark = true),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Search, contentDescription = null, tint = theme.textDim, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            TText("Buscar apps…", theme, size = 14.sp, color = theme.textDim)
        }

        Spacer(Modifier.height(10.dp))

        // --- dock de favoritos ---
        ThemedPanel(theme, Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (favorites.isEmpty()) {
                    TText(
                        "Segure um app na gaveta para fixar aqui",
                        theme,
                        size = 12.sp,
                        color = theme.textDim,
                        modifier = Modifier.weight(1f),
                    )
                }
                favorites.forEach { app ->
                    AppCell(app, theme, isFavorite = true, iconSize = 46.dp, showLabel = false, onLaunch = { onLaunch(app) }, onToggleFav = { onToggleFav(app) })
                }
                SquareButton(theme, { onOpenDrawer(false) }, size = 46.dp) {
                    Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Todos os apps", tint = theme.text)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun TaskRow(theme: LauncherTheme, task: Task, onToggle: () -> Unit, onDelete: () -> Unit) {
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
                .padding(vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val shape = if (theme.style == PanelStyle.PIXEL) RoundedCornerShape(0.dp) else RoundedCornerShape(6.dp)
            Box(
                Modifier
                    .size(22.dp)
                    .clip(shape)
                    .background(if (task.done) theme.accent2 else Color.Transparent)
                    .border(2.dp, if (task.done) theme.accent2 else theme.accent, shape),
                contentAlignment = Alignment.Center,
            ) {
                if (task.done) Icon(Icons.Filled.Check, contentDescription = null, tint = Color(0xFF07050F), modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.width(12.dp))
            TText(
                task.text,
                theme,
                size = 14.sp,
                color = if (task.done) theme.textDim else theme.text,
                decoration = if (task.done) TextDecoration.LineThrough else null,
                maxLines = 2,
                modifier = Modifier.weight(1f),
            )
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(
                text = { TText("Excluir", theme) },
                onClick = {
                    menu = false
                    onDelete()
                },
            )
        }
    }
}

@Composable
fun SquareButton(theme: LauncherTheme, onClick: () -> Unit, size: Dp = 32.dp, content: @Composable () -> Unit) {
    val shape = shapeFor(theme)
    Box(
        Modifier
            .size(size)
            .clip(shape)
            .background(theme.accent.copy(alpha = 0.18f))
            .border(2.dp, theme.accent, shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

// =====================================================================
// CÉLULA DE APP (toque abre, segurar mostra o menu)
// =====================================================================

@Composable
fun AppCell(
    app: AppInfo,
    theme: LauncherTheme,
    isFavorite: Boolean,
    iconSize: Dp,
    showLabel: Boolean,
    onLaunch: () -> Unit,
    onToggleFav: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var menu by remember { mutableStateOf(false) }
    Box(modifier) {
        Column(
            Modifier
                .combinedClickable(
                    onClick = onLaunch,
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        menu = true
                    },
                )
                .padding(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AppIcon(app, theme, iconSize)
            if (showLabel) AppLabel(app, theme)
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(
                text = { TText(if (isFavorite) "Tirar dos favoritos" else "Fixar nos favoritos", theme) },
                onClick = {
                    menu = false
                    onToggleFav()
                },
            )
            DropdownMenuItem(
                text = { TText("Informações do app", theme) },
                onClick = {
                    menu = false
                    AppRepository.openInfo(context, app)
                },
            )
            DropdownMenuItem(
                text = { TText("Desinstalar", theme, color = theme.accent) },
                onClick = {
                    menu = false
                    AppRepository.uninstall(context, app)
                },
            )
        }
    }
}

// =====================================================================
// GAVETA DE APPS COM BUSCA
// =====================================================================

@Composable
fun AppDrawer(
    theme: LauncherTheme,
    apps: List<AppInfo>,
    favoriteKeys: List<String>,
    focusSearch: Boolean,
    onClose: () -> Unit,
    onLaunch: (AppInfo) -> Unit,
    onToggleFav: (AppInfo) -> Unit,
) {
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

    Column(
        Modifier
            .fillMaxSize()
            .background(theme.bgBottom.copy(alpha = 0.97f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }
            .windowInsetsPadding(WindowInsets.systemBars)
            .imePadding()
            .padding(horizontal = 16.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            SectionTitle("${theme.drawerTitle} (${apps.size})", theme, Modifier.weight(1f))
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Fechar", tint = theme.text)
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .themedPanel(theme, dark = true),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Search, contentDescription = null, tint = theme.accent, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            ThemedField(
                value = query,
                onChange = { query = it },
                placeholder = "Buscar apps…",
                theme = theme,
                modifier = Modifier.weight(1f).focusRequester(focus),
                imeAction = ImeAction.Go,
                onAction = { filtered.firstOrNull()?.let(onLaunch) },
            )
            if (query.isNotEmpty()) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = "Limpar",
                    tint = theme.textDim,
                    modifier = Modifier.size(20.dp).clickable { query = "" },
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        if (filtered.isEmpty()) {
            TText("Nenhum app encontrado.", theme, color = theme.textDim, modifier = Modifier.padding(8.dp))
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            items(filtered, key = { it.key }) { app ->
                AppCell(
                    app,
                    theme,
                    isFavorite = app.key in favoriteKeys,
                    iconSize = 54.dp,
                    showLabel = true,
                    onLaunch = { onLaunch(app) },
                    onToggleFav = { onToggleFav(app) },
                )
            }
        }
    }
}

@Composable
fun ThemedField(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    theme: LauncherTheme,
    modifier: Modifier = Modifier,
    imeAction: ImeAction = ImeAction.Done,
    onAction: () -> Unit = {},
) {
    Box(modifier, contentAlignment = Alignment.CenterStart) {
        if (value.isEmpty()) TText(placeholder, theme, size = 15.sp, color = theme.textDim, maxLines = 1)
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = TextStyle(color = theme.text, fontSize = 15.sp, fontFamily = theme.font, fontWeight = theme.weight),
            cursorBrush = SolidColor(theme.accent),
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
fun AddTaskDialog(theme: LauncherTheme, onAdd: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(150)
        runCatching { focus.requestFocus() }
    }
    val title = when (theme.style) {
        PanelStyle.PIXEL -> "NOVA MISSÃO"
        PanelStyle.NEON -> "NOVA FAIXA"
        PanelStyle.COSMIC -> "NOVA ROTA"
    }
    fun submit() {
        if (text.isNotBlank()) onAdd(text.trim())
    }
    Dialog(onDismissRequest = onDismiss) {
        ThemedPanel(theme, Modifier.fillMaxWidth(), dark = true) {
            SectionTitle(title, theme)
            Spacer(Modifier.height(12.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(shapeFor(theme))
                    .border(2.dp, theme.accent.copy(alpha = 0.6f), shapeFor(theme))
                    .padding(12.dp),
            ) {
                ThemedField(
                    value = text,
                    onChange = { text = it },
                    placeholder = "O que precisa fazer hoje?",
                    theme = theme,
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    onAction = { submit() },
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PanelButton("Cancelar", theme, Modifier.weight(1f), onDismiss)
                PanelButton("Adicionar", theme, Modifier.weight(1f)) { submit() }
            }
        }
    }
}

@Composable
fun SettingsDialog(
    theme: LauncherTheme,
    userName: String,
    onPickTheme: (String) -> Unit,
    onNameChange: (String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    Dialog(onDismissRequest = onClose) {
        ThemedPanel(theme, Modifier.fillMaxWidth(), dark = true) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                SectionTitle("CONFIGURAÇÕES", theme)
                Spacer(Modifier.height(14.dp))
                TText("Tema", theme, size = 12.sp, color = theme.textDim)
                Spacer(Modifier.height(6.dp))
                Themes.all.forEach { t ->
                    ThemeOption(t, selected = t.id == theme.id) { onPickTheme(t.id) }
                    Spacer(Modifier.height(8.dp))
                }
                Spacer(Modifier.height(8.dp))
                TText("Seu nome na saudação", theme, size = 12.sp, color = theme.textDim)
                Spacer(Modifier.height(6.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(shapeFor(theme))
                        .border(2.dp, theme.accent.copy(alpha = 0.6f), shapeFor(theme))
                        .padding(12.dp),
                ) {
                    ThemedField(userName, onNameChange, "Em branco: \"${theme.nickname}\"", theme)
                }
                Spacer(Modifier.height(16.dp))
                PanelButton("Definir como tela inicial", theme, Modifier.fillMaxWidth()) { openHomeSettings(context) }
                Spacer(Modifier.height(8.dp))
                PanelButton("Configurações do Android", theme, Modifier.fillMaxWidth()) {
                    AppRepository.safeStart(context, Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), "Não deu para abrir")
                }
                Spacer(Modifier.height(8.dp))
                PanelButton("Fechar", theme, Modifier.fillMaxWidth(), onClose)
                Spacer(Modifier.height(10.dp))
                TText("Portal Launcher 1.0", theme, size = 11.sp, color = theme.textDim)
            }
        }
    }
}

@Composable
private fun ThemeOption(t: LauncherTheme, selected: Boolean, onClick: () -> Unit) {
    val shape = shapeFor(t)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(t.bgTop)
            .border(if (selected) 3.dp else 1.dp, if (selected) t.accent else Color.White.copy(alpha = 0.2f), shape)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            listOf(t.border, t.accent, t.accent2).forEach { c ->
                Box(Modifier.size(width = 22.dp, height = 7.dp).clip(RoundedCornerShape(if (t.style == PanelStyle.PIXEL) 0.dp else 4.dp)).background(c))
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            TText(t.name + if (selected) "  ✓" else "", t, size = 15.sp, color = t.text)
            TText(t.description, t, size = 11.sp, color = t.textDim, maxLines = 2)
        }
    }
}

@Composable
fun PanelButton(label: String, theme: LauncherTheme, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = shapeFor(theme)
    Box(
        modifier
            .clip(shape)
            .background(theme.accent.copy(alpha = 0.16f))
            .border(2.dp, theme.accent, shape)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        TText(label, theme, size = 14.sp, color = theme.text, maxLines = 1)
    }
}

fun openHomeSettings(context: android.content.Context) {
    val ok = AppRepository.safeStart(
        context,
        Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        "Abrindo as configurações gerais…",
    )
    if (!ok) {
        AppRepository.safeStart(context, Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), "Não deu para abrir")
    }
}
