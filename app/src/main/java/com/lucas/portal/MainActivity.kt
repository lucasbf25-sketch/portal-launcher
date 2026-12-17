@file:OptIn(ExperimentalFoundationApi::class)

package com.lucas.portal

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDateTime

class MainActivity : ComponentActivity() {

    private var resumeTick by mutableIntStateOf(0)
    private var homeTick by mutableIntStateOf(0)
    private var shown by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        val prefs = Prefs(this)
        G.theme = PortalThemes.byId(prefs.themeId)
        setContent {
            CompositionLocalProvider(LocalGothic provides rememberGothicImages()) {
                LauncherApp(prefs, resumeTick, homeTick, shown)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        shown = true
    }

    override fun onResume() {
        super.onResume()
        resumeTick++
    }

    // continua acompanhando a música enquanto o launcher estiver visível,
    // mesmo com um diálogo por cima
    override fun onStop() {
        super.onStop()
        shown = false
    }

    // Botão "home" com o Portal já aberto: volta para a primeira tela, limpa.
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
fun LauncherApp(prefs: Prefs, resumeTick: Int, homeTick: Int, visible: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val g = LocalGothic.current

    // ---------- estado ----------
    var apps by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
    var isDefault by remember { mutableStateOf(true) }
    var pins by remember { mutableStateOf(prefs.favorites) }
    var monoIcons by remember { mutableStateOf(prefs.monoIcons) }
    var dim by remember { mutableFloatStateOf(prefs.dim) }
    var wallVersion by remember { mutableIntStateOf(prefs.wallpaperVersion) }
    var wallpaper by remember { mutableStateOf<Bitmap?>(null) }
    var cityLabel by remember { mutableStateOf(prefs.cityLabel) }
    var weather by remember { mutableStateOf(prefs.cachedWeather) }
    var music by remember { mutableStateOf<MusicInfo?>(null) }
    var musicAccess by remember { mutableStateOf(false) }
    var lockEnabled by remember { mutableStateOf(prefs.lockEnabled) }
    var effects by remember { mutableStateOf(prefs.effects) }
    fun hasMic() = androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED
    var fireReactive by remember { mutableStateOf(prefs.fireReactive && hasMic()) }
    val energy = remember { mutableFloatStateOf(-1f) }
    val micAsk = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        fireReactive = ok
        prefs.fireReactive = ok
        if (!ok) Toast.makeText(context, "Sem a permissão, o fogo segue o ritmo normal", Toast.LENGTH_SHORT).show()
    }
    var audioActive by remember { mutableStateOf(false) }
    val smoke = rememberSmoke()

    var drawerOpen by remember { mutableStateOf(false) }
    var focusSearch by remember { mutableStateOf(false) }
    var settingsOpen by remember { mutableStateOf(false) }
    var addTaskOpen by remember { mutableStateOf(false) }
    var weatherOpen by remember { mutableStateOf(false) }
    var tipsOpen by remember { mutableStateOf(!prefs.tipsShown) }
    var useAccess by remember { mutableStateOf(false) }
    var dayUse by remember { mutableStateOf<DayUse?>(null) }
    var screenLimit by remember { mutableIntStateOf(prefs.screenLimitMin) }
    val pager = rememberPagerState(pageCount = { 3 })

    // ---------- relógio ----------
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(1000)
        }
    }

    // ---------- tarefas ----------
    val today = now.toLocalDate().toString()
    var tasks by remember(today) { mutableStateOf(prefs.tasks(today)) }
    fun saveTasks(list: List<Task>) {
        tasks = list
        prefs.saveTasks(today, list)
    }

    // ---------- apps (recarrega ao voltar para a tela) ----------
    LaunchedEffect(resumeTick) {
        LockControl.sync(context, prefs)
        apps = AppRepository.load(context)
        isDefault = isDefaultLauncher(context)
        musicAccess = Music.hasAccess(context)
    }

    // ---------- wallpaper ----------
    LaunchedEffect(wallVersion) { wallpaper = WallpaperStore.load(context) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                if (WallpaperStore.save(context, uri)) {
                    wallVersion += 1
                    prefs.wallpaperVersion = wallVersion
                } else {
                    Toast.makeText(context, "Não deu para usar essa imagem", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // ---------- clima (atualiza a cada 30 min) ----------
    var autoLoc by remember { mutableStateOf(prefs.autoLocation) }
    suspend fun refreshWeather(force: Boolean) {
        val w = weather
        if (!force && w != null && System.currentTimeMillis() - w.time < 30 * 60 * 1000L) return
        // localização automática: atualiza a cidade junto com o clima
        if (autoLoc && WhereAmI.hasPermission(context)) {
            WhereAmI.position(context)?.let { (lat, lon) ->
                prefs.lat = lat
                prefs.lon = lon
                WhereAmI.cityName(context, lat, lon)?.let {
                    prefs.cityLabel = it
                    cityLabel = it
                }
            }
        }
        WeatherRepo.current(prefs.lat, prefs.lon)?.let {
            weather = it
            prefs.cachedWeather = it
        }
    }
    val locAsk = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) {
            autoLoc = true
            prefs.autoLocation = true
            scope.launch { refreshWeather(true) }
        } else if (autoLoc) {
            Toast.makeText(context, "Sem a localização, o clima usa a cidade escolhida", Toast.LENGTH_SHORT).show()
        }
    }
    // primeira vez: pede a localização aproximada para o clima
    LaunchedEffect(Unit) {
        if (autoLoc && !WhereAmI.hasPermission(context) && !prefs.locationAsked) {
            prefs.locationAsked = true
            delay(1500)
            locAsk.launch(android.Manifest.permission.ACCESS_COARSE_LOCATION)
        }
    }
    LaunchedEffect(visible) {
        while (visible) {
            refreshWeather(false)
            delay(5 * 60 * 1000L)
        }
    }

    // ---------- música (só enquanto a tela está visível) ----------
    LaunchedEffect(visible, musicAccess) {
        while (visible) {
            music = Music.read(context)
            audioActive = runCatching { context.getSystemService(android.media.AudioManager::class.java).isMusicActive }.getOrDefault(false)
            delay(1200)
        }
    }

    // ---------- botões home / voltar ----------
    LaunchedEffect(homeTick) {
        drawerOpen = false
        settingsOpen = false
        addTaskOpen = false
        weatherOpen = false
        if (homeTick > 0) pager.animateScrollToPage(0)
    }
    BackHandler {
        when {
            drawerOpen -> drawerOpen = false
            pager.currentPage != 0 -> scope.launch { pager.animateScrollToPage(0) }
        }
        settingsOpen = false
        addTaskOpen = false
        weatherOpen = false
    }

    fun setCity(label: String) {
        if (label.isBlank()) return
        scope.launch {
            val pos = WeatherRepo.geocode(label)
            if (pos == null) {
                Toast.makeText(context, "Cidade não encontrada (precisa de internet)", Toast.LENGTH_SHORT).show()
            } else {
                prefs.lat = pos.first
                prefs.lon = pos.second
                prefs.cityLabel = label
                cityLabel = label
                autoLoc = false
                prefs.autoLocation = false
                refreshWeather(true)
                Toast.makeText(context, "Clima de $label", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun togglePin(app: AppInfo) {
        val cur = pins.toMutableList()
        val idx = cur.indexOf(app.key)
        if (idx >= 0) {
            cur[idx] = ""
        } else {
            val free = cur.indexOfFirst { it.isBlank() }
            if (free < 0) {
                Toast.makeText(context, "O dock já tem 5 apps. Tire um antes.", Toast.LENGTH_SHORT).show()
                return
            }
            cur[free] = app.key
        }
        pins = cur
        prefs.favorites = cur
    }

    fun launch(app: AppInfo) {
        AppRepository.launch(context, app)
        drawerOpen = false
    }

    val pinnedApps: List<AppInfo?> = pins.map { key -> if (key.isBlank()) null else apps.firstOrNull { it.key == key } }

    val playing = music?.playing ?: audioActive

    CompositionLocalProvider(LocalEffects provides effects) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = G.Red,
            surface = G.Panel,
            surfaceContainer = G.Panel,
            onSurface = G.Silver,
            background = G.Ink,
        ),
    ) {
        Box(Modifier.fillMaxSize()) {
            // com a gaveta aberta por cima, os efeitos da tela inicial ficam pausados (busca leve)
            CompositionLocalProvider(LocalEffects provides (effects && !drawerOpen)) {
            GothicBackground(wallpaper, dim)
            Fog(smoke, if (playing) 0.32f else 0.2f)
            Fire(
                on = playing,
                reactive = fireReactive && effects,
                onEnergy = { energy.floatValue = it },
            )
            Embers(heat = if (playing) 1f else 0f)

            // estandarte vermelho atrás da cruz da moldura
            Image(
                g.banner,
                null,
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth(0.30f)
                    .offset(y = (-10).dp)
                    .sway(),
                contentScale = ContentScale.FillWidth,
                filterQuality = FilterQuality.High,
                alpha = 0.95f,
                colorFilter = G.theme.imageFilter,
            )

            Box(
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.systemBars)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            ) {
                GothicFrame()
                Column(Modifier.fillMaxSize()) {
                    HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { page ->
                        if (page == 0) {
                            HomePage(
                                now = now,
                                weather = weather,
                                cityLabel = cityLabel,
                                isDefaultLauncher = isDefault,
                                favorites = pinnedApps,
                                monoIcons = monoIcons,
                                onRefreshWeather = { weatherOpen = true },
                                onOpenDrawer = { f ->
                                    focusSearch = f
                                    drawerOpen = true
                                },
                                onOpenSettings = { settingsOpen = true },
                                onLaunch = { launch(it) },
                                onUnpin = { i ->
                                    val cur = pins.toMutableList()
                                    cur[i] = ""
                                    pins = cur
                                    prefs.favorites = cur
                                },
                            )
                        } else if (page == 2) {
                            LaunchedEffect(resumeTick, now.minute) {
                                useAccess = ScreenTime.hasAccess(context)
                                dayUse = ScreenTime.today(context, apps)
                            }
                            SoulsPage(
                                now = now,
                                use = dayUse,
                                hasAccess = useAccess,
                                limitMin = screenLimit,
                                onGrant = { ScreenTime.openAccessSettings(context) },
                                onLimit = {
                                    val opts = listOf(0, 60, 120, 180, 240, 300)
                                    screenLimit = opts[(opts.indexOf(screenLimit) + 1) % opts.size]
                                    prefs.screenLimitMin = screenLimit
                                },
                            )
                        } else {
                            MissionsPage(
                                now = now,
                                tasks = tasks,
                                onToggle = { t -> saveTasks(tasks.map { if (it.id == t.id) it.copy(done = !it.done) else it }) },
                                onDelete = { t -> saveTasks(tasks.filterNot { it.id == t.id }) },
                                onAdd = { addTaskOpen = true },
                            )
                        }
                    }
                    BottomHud(
                        pager = pager,
                        music = music,
                        playing = playing,
                        energy = { if (fireReactive && effects && playing) energy.floatValue else -1f },
                        onSettings = { settingsOpen = true },
                        onPrev = { Music.previous(context) },
                        onPlay = { Music.playPause(context) },
                        onNext = { Music.next(context) },
                        onTapTitle = {
                        },
                    )
                }
            }

            }

            AnimatedVisibility(
                visible = drawerOpen,
                enter = slideInVertically { it / 4 } + fadeIn(),
                exit = slideOutVertically { it / 4 } + fadeOut(),
            ) {
                AppDrawer(
                    apps = apps,
                    pinnedKeys = pins,
                    monoIcons = monoIcons,
                    focusSearch = focusSearch,
                    onClose = { drawerOpen = false },
                    onLaunch = { launch(it) },
                    onTogglePin = { togglePin(it) },
                    onOpenSettings = { settingsOpen = true },
                )
            }

            if (settingsOpen) {
                SettingsDialog(
                    prefs = prefs,
                    hasWallpaper = wallpaper != null,
                    dim = dim,
                    monoIcons = monoIcons,
                    cityLabel = cityLabel,
                    musicAccess = musicAccess,
                    fireReactive = fireReactive,
                    onFireReactive = { on ->
                        if (!on) {
                            fireReactive = false
                            prefs.fireReactive = false
                        } else if (hasMic()) {
                            fireReactive = true
                            prefs.fireReactive = true
                        } else {
                            micAsk.launch(android.Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    onTips = {
                        settingsOpen = false
                        tipsOpen = true
                    },
                    onTheme = {
                        G.theme = it
                        prefs.themeId = it.id
                    },
                    effects = effects,
                    onEffects = {
                        effects = it
                        prefs.effects = it
                    },
                    lockEnabled = lockEnabled,
                    onLock = { on ->
                        lockEnabled = on
                        prefs.lockEnabled = on
                        if (on && !LockControl.canShowOverApps(context)) {
                            Toast.makeText(context, "Ative \"Sobrepor a outros apps\" para o Portal e volte", Toast.LENGTH_LONG).show()
                            LockControl.openOverlayPermission(context)
                        }
                        LockControl.sync(context, prefs)
                    },
                    onPickWallpaper = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onClearWallpaper = {
                        WallpaperStore.clear(context)
                        wallVersion += 1
                        prefs.wallpaperVersion = wallVersion
                    },
                    onDim = {
                        dim = it
                        prefs.dim = it
                    },
                    onMono = {
                        monoIcons = it
                        prefs.monoIcons = it
                    },
                    onCity = { setCity(it) },
                    onClose = { settingsOpen = false },
                )
            }

            if (tipsOpen) {
                TipsDialog(onClose = {
                    tipsOpen = false
                    prefs.tipsShown = true
                })
            }

            if (weatherOpen) {
                WeatherDialog(
                    weather = weather,
                    cityLabel = cityLabel,
                    auto = autoLoc,
                    onUseLocation = {
                        if (WhereAmI.hasPermission(context)) {
                            autoLoc = true
                            prefs.autoLocation = true
                            scope.launch { refreshWeather(true) }
                            Toast.makeText(context, "Buscando sua localização…", Toast.LENGTH_SHORT).show()
                        } else {
                            autoLoc = true
                            prefs.autoLocation = true
                            locAsk.launch(android.Manifest.permission.ACCESS_COARSE_LOCATION)
                        }
                        weatherOpen = false
                    },
                    onRefresh = {
                        scope.launch { refreshWeather(true) }
                        Toast.makeText(context, "Atualizando o clima…", Toast.LENGTH_SHORT).show()
                    },
                    onCity = {
                        setCity(it)
                        weatherOpen = false
                    },
                    onDismiss = { weatherOpen = false },
                )
            }

            if (addTaskOpen) {
                AddTaskDialog(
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
}
