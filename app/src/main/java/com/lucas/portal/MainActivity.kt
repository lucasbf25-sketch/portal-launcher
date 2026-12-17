package com.lucas.portal

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import java.time.LocalDateTime

class MainActivity : ComponentActivity() {

    private var resumeTick by mutableIntStateOf(0)
    private var homeTick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        val prefs = Prefs(this)
        setContent {
            LauncherApp(prefs, resumeTick, homeTick)
        }
    }

    override fun onResume() {
        super.onResume()
        resumeTick++
    }

    // Botão "home" apertado com o Portal já aberto: volta para a tela inicial limpa.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        homeTick++
    }
}

private fun isDefaultLauncher(context: Context): Boolean {
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
    @Suppress("DEPRECATION")
    val info = context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
    return info?.activityInfo?.packageName == context.packageName
}

@Composable
fun LauncherApp(prefs: Prefs, resumeTick: Int, homeTick: Int) {
    val context = LocalContext.current

    var themeId by remember { mutableStateOf(prefs.themeId) }
    val theme = Themes.byId(themeId)
    var userName by remember { mutableStateOf(prefs.userName) }
    var favoriteKeys by remember { mutableStateOf(prefs.favorites) }

    var apps by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
    var isDefault by remember { mutableStateOf(true) }
    LaunchedEffect(resumeTick) {
        apps = AppRepository.load(context)
        isDefault = isDefaultLauncher(context)
    }

    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(1000)
        }
    }

    val today = now.toLocalDate().toString()
    var tasks by remember(today) { mutableStateOf(prefs.tasks(today)) }
    fun saveTasks(list: List<Task>) {
        tasks = list
        prefs.saveTasks(today, list)
    }

    var drawerOpen by remember { mutableStateOf(false) }
    var focusSearch by remember { mutableStateOf(false) }
    var settingsOpen by remember { mutableStateOf(false) }
    var addTaskOpen by remember { mutableStateOf(false) }

    LaunchedEffect(homeTick) {
        drawerOpen = false
        settingsOpen = false
        addTaskOpen = false
    }
    // O botão voltar nunca fecha o launcher: só fecha o que estiver aberto.
    BackHandler {
        drawerOpen = false
        settingsOpen = false
        addTaskOpen = false
    }

    fun toggleFav(app: AppInfo) {
        val cur = favoriteKeys
        val next = when {
            app.key in cur -> cur - app.key
            cur.size >= 5 -> {
                Toast.makeText(context, "Máximo de 5 favoritos", Toast.LENGTH_SHORT).show()
                return
            }
            else -> cur + app.key
        }
        favoriteKeys = next
        prefs.favorites = next
    }

    fun launch(app: AppInfo) {
        AppRepository.launch(context, app)
        drawerOpen = false
    }

    val favorites = favoriteKeys.mapNotNull { key -> apps.firstOrNull { it.key == key } }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = theme.accent,
            secondary = theme.accent2,
            surface = theme.panelDark.copy(alpha = 1f),
            surfaceContainer = theme.panelDark.copy(alpha = 1f),
            onSurface = theme.text,
            background = theme.bgBottom,
        ),
    ) {
        Box(Modifier.fillMaxSize()) {
            ThemeBackground(theme)

            HomeScreen(
                theme = theme,
                now = now,
                userName = userName,
                isDefaultLauncher = isDefault,
                favorites = favorites,
                tasks = tasks,
                onToggleTask = { t -> saveTasks(tasks.map { if (it.id == t.id) it.copy(done = !it.done) else it }) },
                onDeleteTask = { t -> saveTasks(tasks.filterNot { it.id == t.id }) },
                onAddTask = { addTaskOpen = true },
                onOpenDrawer = { focus ->
                    focusSearch = focus
                    drawerOpen = true
                },
                onOpenSettings = { settingsOpen = true },
                onLaunch = { launch(it) },
                onToggleFav = { toggleFav(it) },
            )

            AnimatedVisibility(
                visible = drawerOpen,
                enter = slideInVertically { it / 3 } + fadeIn(),
                exit = slideOutVertically { it / 3 } + fadeOut(),
            ) {
                AppDrawer(
                    theme = theme,
                    apps = apps,
                    favoriteKeys = favoriteKeys,
                    focusSearch = focusSearch,
                    onClose = { drawerOpen = false },
                    onLaunch = { launch(it) },
                    onToggleFav = { toggleFav(it) },
                )
            }

            if (settingsOpen) {
                SettingsDialog(
                    theme = theme,
                    userName = userName,
                    onPickTheme = {
                        themeId = it
                        prefs.themeId = it
                    },
                    onNameChange = {
                        userName = it
                        prefs.userName = it
                    },
                    onClose = { settingsOpen = false },
                )
            }

            if (addTaskOpen) {
                AddTaskDialog(
                    theme = theme,
                    onAdd = { text ->
                        saveTasks(tasks + Task(System.currentTimeMillis(), text, false))
                        addTaskOpen = false
                    },
                    onDismiss = { addTaskOpen = false },
                )
            }
        }
    }
}
