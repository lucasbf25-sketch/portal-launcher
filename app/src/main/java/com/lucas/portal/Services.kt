package com.lucas.portal

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Build
import android.view.KeyEvent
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

data class MusicInfo(val title: String?, val artist: String?, val playing: Boolean)

object Music {
    /**
     * Sem acesso às notificações (o Play Protect bloqueia apps baixados que pedem isso),
     * o Portal não lê o nome da música: controla o player pelas teclas de mídia do Android.
     */
    fun hasAccess(ctx: Context): Boolean = false

    private fun controller(ctx: Context): MediaController? = null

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

// =====================================================================
// LOCALIZAÇÃO AUTOMÁTICA DO CLIMA (aproximada, só a cidade)
// =====================================================================

object WhereAmI {
    private val UF = mapOf(
        "Acre" to "AC", "Alagoas" to "AL", "Amapá" to "AP", "Amazonas" to "AM", "Bahia" to "BA", "Ceará" to "CE",
        "Distrito Federal" to "DF", "Espírito Santo" to "ES", "Goiás" to "GO", "Maranhão" to "MA", "Mato Grosso" to "MT",
        "Mato Grosso do Sul" to "MS", "Minas Gerais" to "MG", "Pará" to "PA", "Paraíba" to "PB", "Paraná" to "PR",
        "Pernambuco" to "PE", "Piauí" to "PI", "Rio de Janeiro" to "RJ", "Rio Grande do Norte" to "RN",
        "Rio Grande do Sul" to "RS", "Rondônia" to "RO", "Roraima" to "RR", "Santa Catarina" to "SC",
        "São Paulo" to "SP", "Sergipe" to "SE", "Tocantins" to "TO",
    )

    fun hasPermission(ctx: Context): Boolean =
        androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.ACCESS_COARSE_LOCATION) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED

    @android.annotation.SuppressLint("MissingPermission")
    suspend fun position(ctx: Context): Pair<Double, Double>? {
        if (!hasPermission(ctx)) return null
        val lm = ctx.getSystemService(android.location.LocationManager::class.java)
        val last = withContext(Dispatchers.IO) {
            runCatching {
                lm.getProviders(true).mapNotNull { p -> runCatching { lm.getLastKnownLocation(p) }.getOrNull() }.maxByOrNull { it.time }
            }.getOrNull()
        }
        if (last != null && System.currentTimeMillis() - last.time < 60 * 60 * 1000L) return last.latitude to last.longitude
        if (Build.VERSION.SDK_INT >= 30) {
            val provider = when {
                runCatching { lm.isProviderEnabled(android.location.LocationManager.NETWORK_PROVIDER) }.getOrDefault(false) -> android.location.LocationManager.NETWORK_PROVIDER
                runCatching { lm.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER) }.getOrDefault(false) -> android.location.LocationManager.GPS_PROVIDER
                else -> null
            }
            if (provider != null) {
                val fresh = kotlinx.coroutines.withTimeoutOrNull(10_000L) {
                    kotlinx.coroutines.suspendCancellableCoroutine<android.location.Location?> { cont ->
                        val cancel = android.os.CancellationSignal()
                        cont.invokeOnCancellation { cancel.cancel() }
                        runCatching {
                            lm.getCurrentLocation(provider, cancel, ctx.mainExecutor) { loc -> if (cont.isActive) cont.resumeWith(Result.success(loc)) }
                        }.onFailure { if (cont.isActive) cont.resumeWith(Result.success(null)) }
                    }
                }
                if (fresh != null) return fresh.latitude to fresh.longitude
            }
        }
        return last?.let { it.latitude to it.longitude }
    }

    /** Nome da cidade com a sigla do estado (ex.: "Sapiranga, RS"). */
    suspend fun cityName(ctx: Context, lat: Double, lon: Double): String? = withContext(Dispatchers.IO) {
        runCatching {
            @Suppress("DEPRECATION")
            val a = android.location.Geocoder(ctx, java.util.Locale.forLanguageTag("pt-BR")).getFromLocation(lat, lon, 1)?.firstOrNull()
                ?: return@runCatching null
            val city = a.locality ?: a.subAdminArea ?: return@runCatching null
            val state = a.adminArea?.let { UF[it] ?: it }
            listOfNotNull(city, state).joinToString(", ")
        }.getOrNull()
    }
}
