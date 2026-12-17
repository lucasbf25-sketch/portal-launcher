package com.lucas.portal

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.provider.MediaStore
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

// =====================================================================
// LIGA/DESLIGA
// =====================================================================

object LockControl {
    fun canShowOverApps(ctx: Context): Boolean = Settings.canDrawOverlays(ctx)

    fun openOverlayPermission(ctx: Context) {
        AppRepository.safeStart(
            ctx,
            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:${ctx.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            "Não deu para abrir a permissão",
        )
    }

    /** Liga o serviço que mostra a tela de bloqueio quando a tela apaga. */
    fun sync(ctx: Context, prefs: Prefs) {
        val intent = Intent(ctx, LockService::class.java)
        if (prefs.lockEnabled && canShowOverApps(ctx)) {
            runCatching { ContextCompat.startForegroundService(ctx, intent) }
        } else {
            ctx.stopService(intent)
        }
    }

    fun show(ctx: Context) {
        val i = Intent(ctx, LockActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS)
        runCatching { ctx.startActivity(i) }
    }
}

class LockService : Service() {
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != Intent.ACTION_SCREEN_OFF) return
            // não cobre ligação em andamento (a tela apaga no ouvido)
            val mode = context.getSystemService(AudioManager::class.java).mode
            if (mode == AudioManager.MODE_IN_CALL || mode == AudioManager.MODE_IN_COMMUNICATION || mode == AudioManager.MODE_RINGTONE) return
            LockControl.show(context)
        }
    }

    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("lock", "Tela de bloqueio", NotificationManager.IMPORTANCE_MIN))
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val n: Notification = Notification.Builder(this, "lock")
            .setSmallIcon(R.drawable.ic_fg)
            .setContentTitle("Tela de bloqueio Portal ativa")
            .setContentIntent(open)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, n)
        }
        ContextCompat.registerReceiver(this, receiver, IntentFilter(Intent.ACTION_SCREEN_OFF), ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        runCatching { unregisterReceiver(receiver) }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) LockControl.sync(context, Prefs(context))
    }
}

// =====================================================================
// A TELA
// =====================================================================

class LockActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        val prefs = Prefs(this)
        setContent {
            CompositionLocalProvider(LocalGothic provides rememberGothicImages(), LocalEffects provides prefs.effects) {
                BackHandler { /* voltar não sai da tela de bloqueio */ }
                LockScreen(
                    prefs = prefs,
                    onUnlock = { unlockThen(null) },
                    onPhone = { unlockThen(Intent(Intent.ACTION_DIAL)) },
                    onCamera = {
                        // câmera segura: abre sem pedir a senha
                        AppRepository.safeStart(
                            this,
                            Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA_SECURE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            "Não achei a câmera",
                        )
                        finish()
                    },
                )
            }
        }
    }

    private fun unlockThen(next: Intent?) {
        val km = getSystemService(KeyguardManager::class.java)
        val go = {
            next?.let { AppRepository.safeStart(this, it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), "Não deu para abrir") }
            finish()
            @Suppress("DEPRECATION")
            overridePendingTransition(0, android.R.anim.fade_out)
        }
        if (km.isKeyguardLocked) {
            km.requestDismissKeyguard(
                this,
                object : KeyguardManager.KeyguardDismissCallback() {
                    override fun onDismissSucceeded() = go()
                },
            )
        } else {
            go()
        }
    }
}

private val ptBR: Locale = Locale.forLanguageTag("pt-BR")

@Composable
fun LockScreen(prefs: Prefs, onUnlock: () -> Unit, onPhone: () -> Unit, onCamera: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val g = LocalGothic.current
    val scope = rememberCoroutineScope()
    val digits = List(10) { i -> ImageBitmap.imageResource(digitRes[i]) }
    val lock = ImageBitmap.imageResource(R.drawable.g_lock)
    val phone = ImageBitmap.imageResource(R.drawable.g_phone)
    val camera = ImageBitmap.imageResource(R.drawable.g_camera)
    val slash = ImageBitmap.imageResource(R.drawable.g_slash)
    val handle = ImageBitmap.imageResource(R.drawable.g_handle)
    val smoke = ImageBitmap.imageResource(R.drawable.g_smoke)
    val skull = ImageBitmap.imageResource(R.drawable.g_raven)
    val bannerLong = ImageBitmap.imageResource(R.drawable.g_banner_long)

    var wallpaper by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(Unit) { wallpaper = WallpaperStore.load(context) }

    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(1000)
        }
    }

    // player: controla a música sem desbloquear
    var music by remember { mutableStateOf<MusicInfo?>(null) }
    var audioActive by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            music = Music.read(context)
            audioActive = runCatching { context.getSystemService(AudioManager::class.java).isMusicActive }.getOrDefault(false)
            delay(1000)
        }
    }
    val playing = music?.playing ?: audioActive
    val reactive = prefs.fireReactive && prefs.effects &&
        ContextCompat.checkSelfPermission(context, android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED
    val energy = remember { androidx.compose.runtime.mutableFloatStateOf(-1f) }

    // arrastar para cima: o conteúdo acompanha o dedo
    val drag = remember { Animatable(0f) }
    val pulse by rememberInfiniteTransition(label = "p").animateFloat(
        0.55f, 1f, infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Reverse), label = "pa",
    )

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        scope.launch {
                            if (drag.value < -size.height * 0.18f) {
                                drag.animateTo(-size.height.toFloat(), tween(220))
                                onUnlock()
                                drag.snapTo(0f)
                            } else {
                                drag.animateTo(0f, tween(250))
                            }
                        }
                    },
                ) { _, dy -> scope.launch { drag.snapTo((drag.value + dy).coerceAtMost(0f)) } }
            },
    ) {
        GothicBackground(wallpaper, prefs.dim)
        Fire(on = playing, reactive = reactive, onEnergy = { energy.floatValue = it })
        Embers(heat = if (playing) 0.8f else 0.25f)
        // fumaça vermelha
        Image(
            smoke, null,
            Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.42f)
                .align(Alignment.Center)
                .graphicsLayer { alpha = 0.55f },
            contentScale = ContentScale.FillBounds,
            filterQuality = FilterQuality.High,
        )

        val progress = (-drag.value / 900f).coerceIn(0f, 1f)
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = drag.value * 0.6f
                    alpha = 1f - progress
                },
        ) {
            // estandartes atrás da caveira
            Image(
                bannerLong, null,
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth(0.36f)
                    .fillMaxHeight(0.78f)
                    .sway(7),
                contentScale = ContentScale.FillBounds,
                filterQuality = FilterQuality.High,
                alpha = 0.92f,
            )

            Box(
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.systemBars)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            ) {
                GothicFrame()
                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.height(18.dp))
                    Image(lock, "Bloqueado", Modifier.height(26.dp).aspectRatio(lock.width / lock.height.toFloat()), filterQuality = FilterQuality.High)
                    Spacer(Modifier.height(14.dp))
                    StarDivider(width = 230.dp, height = 18.dp)
                    Spacer(Modifier.height(12.dp))
                    DigitClock(now.format(DateTimeFormatter.ofPattern("HH:mm")), digits, 76.dp)
                    val d = now.format(DateTimeFormatter.ofPattern("EEE, d 'de' MMM", ptBR))
                        .replace(".", "")
                        .split(" ")
                        .joinToString(" ") { w -> if (w == "de") w else w.replaceFirstChar { it.uppercase() } }
                    GText(d, size = 23.sp)
                    Spacer(Modifier.height(10.dp))
                    StarDivider(width = 230.dp, height = 18.dp)

                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        HeartGlow()
                        val ravenMod = Modifier.fillMaxWidth(0.96f).aspectRatio(skull.width / skull.height.toFloat())
                        Image(skull, null, ravenMod, filterQuality = FilterQuality.High)
                        // com música, o corvo esquenta de cima para baixo (20 s), com uma faixa
                        // incandescente na frente; quando ela para, esfria de baixo para cima (4 s)
                        val heat by androidx.compose.animation.core.animateFloatAsState(
                            if (playing && LocalEffects.current) 1f else 0f,
                            tween(if (playing) 20000 else 4000, easing = LinearEasing),
                            label = "corvo",
                        )
                        if (heat > 0.003f) {
                            val front = heat * 1.2f - 0.1f
                            Image(
                                skull, null,
                                ravenMod.heatMask(front - 0.06f, front + 0.06f, band = false),
                                colorFilter = BloodRed,
                                filterQuality = FilterQuality.High,
                            )
                            val glow = (minOf(1f, heat * 8f) * (1f - heat) * 1.6f).coerceIn(0f, 1f)
                            if (glow > 0.01f) {
                                Image(
                                    skull, null,
                                    ravenMod.heatMask(front - 0.09f, front + 0.05f, band = true, peak = front - 0.01f),
                                    alpha = glow,
                                    colorFilter = HotMetal,
                                    filterQuality = FilterQuality.High,
                                )
                            }
                        }
                    }

                    MusicBar(
                        music = music,
                        playing = playing,
                        energy = { if (reactive && playing) energy.floatValue else -1f },
                        onPrev = { Music.previous(context) },
                        onPlay = { Music.playPause(context) },
                        onNext = { Music.next(context) },
                        onTapTitle = {},
                        modifier = Modifier.padding(horizontal = 24.dp),
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 26.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RoundAction(phone, "Telefone", onPhone)
                        Row(
                            Modifier.weight(1f).graphicsLayer { alpha = pulse },
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Image(slash, null, Modifier.size(15.dp), filterQuality = FilterQuality.High)
                            Spacer(Modifier.width(5.dp))
                            GText("Deslize para desbloquear", size = 16.sp)
                            Spacer(Modifier.width(5.dp))
                            Image(slash, null, Modifier.size(15.dp), filterQuality = FilterQuality.High)
                        }
                        RoundAction(camera, "Câmera", onCamera)
                    }
                    Spacer(Modifier.height(12.dp))
                    Image(handle, null, Modifier.width(64.dp).height(10.dp), contentScale = ContentScale.FillBounds, filterQuality = FilterQuality.High)
                    Spacer(Modifier.height(22.dp))
                    StarDivider(width = 260.dp, height = 18.dp)
                    Spacer(Modifier.height(18.dp))
                }
            }
        }
    }
}

/** Leva o corvo para vermelho-sangue: sombras quase pretas, brilhos em carmim. */
private val BloodRed = androidx.compose.ui.graphics.ColorFilter.colorMatrix(
    androidx.compose.ui.graphics.ColorMatrix(
        floatArrayOf(
            0.36f, 1.08f, 0.12f, 0f, 5f,
            0.03f, 0.08f, 0.01f, 0f, 0f,
            0.03f, 0.08f, 0.01f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
)

/** Brilho de metal incandescente (laranja) para a frente do calor. */
private val HotMetal = androidx.compose.ui.graphics.ColorFilter.colorMatrix(
    androidx.compose.ui.graphics.ColorMatrix(
        floatArrayOf(
            0.5f, 1.3f, 0.2f, 0f, 25f,
            0.2f, 0.6f, 0.08f, 0f, 5f,
            0.05f, 0.15f, 0.02f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
)

/**
 * Máscara vertical. band = false: mostra do topo até a frente do calor.
 * band = true: só uma faixa em volta da frente (a parte incandescente).
 */
private fun Modifier.heatMask(from: Float, to: Float, band: Boolean, peak: Float = (from + to) / 2): Modifier =
    this
        .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            // paradas sempre em ordem e dentro de 0..1
            val raw = if (band) {
                listOf(0f to Color.Transparent, from to Color.Transparent, peak to Color.Black, to to Color.Transparent, 1f to Color.Transparent)
            } else {
                listOf(0f to Color.Black, from to Color.Black, to to Color.Transparent, 1f to Color.Transparent)
            }
            var last = 0f
            val stops = raw.map { (x, col) ->
                val v = maxOf(last, x.coerceIn(0f, 1f))
                last = v
                v to col
            }.toTypedArray()
            val brush = Brush.verticalGradient(*stops)
            drawRect(brush, blendMode = androidx.compose.ui.graphics.BlendMode.DstIn)
        }

private val digitRes = intArrayOf(
    R.drawable.g_digit_0, R.drawable.g_digit_1, R.drawable.g_digit_2, R.drawable.g_digit_3, R.drawable.g_digit_4,
    R.drawable.g_digit_5, R.drawable.g_digit_6, R.drawable.g_digit_7, R.drawable.g_digit_8, R.drawable.g_digit_9,
)

@Composable
private fun RoundAction(img: ImageBitmap, label: String, onClick: () -> Unit) {
    Image(
        img, label,
        Modifier
            .size(56.dp)
            .clickable(remember { MutableInteractionSource() }, null, onClick = onClick),
        filterQuality = FilterQuality.High,
    )
}

/** Relógio com os números de pedra enviados. */
@Composable
fun DigitClock(text: String, digits: List<ImageBitmap>, height: Dp) {
    val g = LocalGothic.current
    val stone = remember(g.texStone) { ShaderBrush(ImageShader(g.texStone, TileMode.Repeated, TileMode.Repeated)) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        text.forEach { ch ->
            if (ch.isDigit()) {
                val img = digits[ch - '0']
                Image(
                    img, null,
                    Modifier.height(height).aspectRatio(img.width / img.height.toFloat()),
                    contentScale = ContentScale.FillBounds,
                    filterQuality = FilterQuality.High,
                )
            } else {
                Canvas(Modifier.width(height * 0.32f).height(height)) {
                    val r = size.height * 0.075f
                    listOf(0.42f, 0.78f).forEach { y ->
                        val c = Offset(size.width / 2, size.height * y)
                        drawCircle(Color(0xCC000000), r * 1.15f, c + Offset(0f, r * 0.5f))
                        drawCircle(stone, r, c)
                    }
                }
            }
        }
    }
}
