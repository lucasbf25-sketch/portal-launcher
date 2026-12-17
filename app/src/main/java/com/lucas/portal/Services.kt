package com.lucas.portal

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Build
import android.service.notification.NotificationListenerService
import android.view.KeyEvent
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.max
import kotlin.math.roundToInt

// =====================================================================
// CLIMA (Open-Meteo: grátis, sem chave e sem pedir localização)
// =====================================================================

data class Weather(val temp: Int, val code: Int, val isDay: Boolean, val time: Long)

object WeatherRepo {
    private fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 8000
        c.readTimeout = 8000
        return try {
            c.inputStream.bufferedReader().use { it.readText() }
        } finally {
            c.disconnect()
        }
    }

    suspend fun current(lat: Double, lon: Double): Weather? = withContext(Dispatchers.IO) {
        runCatching {
            val json = get("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code,is_day&timezone=auto")
            val cur = JSONObject(json).getJSONObject("current")
            Weather(
                temp = cur.getDouble("temperature_2m").roundToInt(),
                code = cur.getInt("weather_code"),
                isDay = cur.optInt("is_day", 1) == 1,
                time = System.currentTimeMillis(),
            )
        }.getOrNull()
    }

    /** Procura a cidade pelo nome (o que vem antes da vírgula). */
    suspend fun geocode(label: String): Pair<Double, Double>? = withContext(Dispatchers.IO) {
        runCatching {
            val name = URLEncoder.encode(label.substringBefore(",").trim(), "UTF-8")
            val json = get("https://geocoding-api.open-meteo.com/v1/search?name=$name&count=1&language=pt&format=json")
            val r = JSONObject(json).getJSONArray("results").getJSONObject(0)
            r.getDouble("latitude") to r.getDouble("longitude")
        }.getOrNull()
    }
}

// =====================================================================
// MÚSICA: lê o que está tocando (com acesso a notificações) e controla
// =====================================================================

/** Serviço vazio: só existe para o Android liberar a leitura do player. */
class MediaListener : NotificationListenerService()

data class MusicInfo(val title: String?, val artist: String?, val playing: Boolean)

object Music {
    fun hasAccess(ctx: Context): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)

    private fun controller(ctx: Context): MediaController? {
        if (!hasAccess(ctx)) return null
        return runCatching {
            val msm = ctx.getSystemService(MediaSessionManager::class.java)
            val list = msm.getActiveSessions(ComponentName(ctx, MediaListener::class.java))
            list.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: list.firstOrNull()
        }.getOrNull()
    }

    fun read(ctx: Context): MusicInfo? {
        val c = controller(ctx) ?: return null
        val md = c.metadata
        val title = md?.getString(MediaMetadata.METADATA_KEY_TITLE)
        if (title.isNullOrBlank()) return null
        return MusicInfo(title, md?.getString(MediaMetadata.METADATA_KEY_ARTIST), c.playbackState?.state == PlaybackState.STATE_PLAYING)
    }

    fun playPause(ctx: Context) {
        val c = controller(ctx)
        if (c == null) {
            key(ctx, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        } else if (c.playbackState?.state == PlaybackState.STATE_PLAYING) {
            c.transportControls.pause()
        } else {
            c.transportControls.play()
        }
    }

    fun next(ctx: Context) {
        controller(ctx)?.transportControls?.skipToNext() ?: key(ctx, KeyEvent.KEYCODE_MEDIA_NEXT)
    }

    fun previous(ctx: Context) {
        controller(ctx)?.transportControls?.skipToPrevious() ?: key(ctx, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
    }

    /** Abre o app que está tocando. */
    fun openPlayer(ctx: Context): Boolean {
        val c = controller(ctx) ?: return false
        val pi = c.sessionActivity
        if (pi != null && runCatching { pi.send() }.isSuccess) return true
        val launch = ctx.packageManager.getLaunchIntentForPackage(c.packageName) ?: return false
        return AppRepository.safeStart(ctx, launch.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK), "Não deu para abrir o player")
    }

    private fun key(ctx: Context, code: Int) {
        val am = ctx.getSystemService(AudioManager::class.java)
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
    }
}

// =====================================================================
// WALLPAPER: copia a imagem escolhida para dentro do app
// =====================================================================

object WallpaperStore {
    private fun file(ctx: Context) = File(ctx.filesDir, "wallpaper.jpg")

    suspend fun save(ctx: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val maxSide = 2400
            val bmp: Bitmap = if (Build.VERSION.SDK_INT >= 28) {
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver, uri)) { decoder, info, _ ->
                    val s = max(info.size.width, info.size.height)
                    if (s > maxSide) decoder.setTargetSampleSize(max(1, s / maxSide))
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                val s = max(bounds.outWidth, bounds.outHeight)
                val opts = BitmapFactory.Options().apply { inSampleSize = max(1, s / maxSide) }
                ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                    ?: error("imagem inválida")
            }
            file(ctx).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }
            true
        }.getOrDefault(false)
    }

    suspend fun load(ctx: Context): Bitmap? = withContext(Dispatchers.IO) {
        val f = file(ctx)
        if (f.exists()) runCatching { BitmapFactory.decodeFile(f.absolutePath) }.getOrNull() else null
    }

    fun clear(ctx: Context) {
        file(ctx).delete()
    }
}

// =====================================================================
// INTENSIDADE DA MÚSICA: lê o som que está saindo do celular (não grava nada)
// =====================================================================

/**
 * Usa o Visualizer do Android na saída de áudio geral. Devolve volume e graves
 * de 0 a 1. O Android exige a permissão de "microfone" para isso, mas nada é
 * gravado: só se mede o som que já está tocando.
 */
class MusicEnergy {
    private var viz: android.media.audiofx.Visualizer? = null
    private var fft = ByteArray(0)
    private var level = 0f
    private var bass = 0f
    private var bassAvg = 0.1f

    fun start(): Boolean = runCatching {
        val v = android.media.audiofx.Visualizer(0)
        v.enabled = false
        v.captureSize = android.media.audiofx.Visualizer.getCaptureSizeRange()[0].coerceAtLeast(128)
        v.scalingMode = android.media.audiofx.Visualizer.SCALING_MODE_NORMALIZED
        v.measurementMode = android.media.audiofx.Visualizer.MEASUREMENT_MODE_PEAK_RMS
        v.enabled = true
        fft = ByteArray(v.captureSize)
        viz = v
        true
    }.getOrElse {
        release()
        false
    }

    /** volume (0..1) e batida de grave (0..1, pula nas pancadas). */
    fun sample(): Pair<Float, Float> {
        val v = viz ?: return 0f to 0f
        runCatching {
            val m = android.media.audiofx.Visualizer.MeasurementPeakRms()
            v.getMeasurementPeakRms(m)
            // mRms em milibéis: -9600 (silêncio) .. 0 (máximo)
            val raw = ((m.mRms + 5000) / 5000f).coerceIn(0f, 1f)
            level = if (raw > level) raw else level * 0.9f + raw * 0.1f

            v.getFft(fft)
            var e = 0f
            for (k in 1..4) {
                val re = fft[2 * k].toFloat()
                val im = fft[2 * k + 1].toFloat()
                e += kotlin.math.sqrt(re * re + im * im)
            }
            e /= 4f * 128f
            // batida = grave acima da média recente
            bassAvg = bassAvg * 0.95f + e * 0.05f
            val hit = ((e - bassAvg * 1.15f) / (bassAvg + 0.05f)).coerceIn(0f, 1f)
            bass = if (hit > bass) hit else bass * 0.82f
        }
        return level to bass
    }

    fun release() {
        runCatching { viz?.enabled = false }
        runCatching { viz?.release() }
        viz = null
    }
}
