package com.lucas.portal

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer

data class AppInfo(
    val label: String,
    val packageName: String,
    val activityName: String,
    val icon: ImageBitmap?,
) {
    val key: String get() = "$packageName/$activityName"
    val searchKey: String = normalize(label)
}

fun normalize(s: String): String =
    Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")

object AppRepository {
    private const val ICON_PX = 144

    suspend fun load(context: Context): List<AppInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = if (Build.VERSION.SDK_INT >= 33) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
        resolved
            .filter { it.activityInfo.packageName != context.packageName }
            .map { ri ->
                AppInfo(
                    label = ri.loadLabel(pm).toString(),
                    packageName = ri.activityInfo.packageName,
                    activityName = ri.activityInfo.name,
                    icon = runCatching { ri.loadIcon(pm).toBitmap(ICON_PX, ICON_PX).asImageBitmap() }.getOrNull(),
                )
            }
            .distinctBy { it.key }
            .sortedBy { it.searchKey }
    }

    fun launch(context: Context, app: AppInfo) {
        val intent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(ComponentName(app.packageName, app.activityName))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        safeStart(context, intent, "Não deu para abrir ${app.label}")
    }

    fun openInfo(context: Context, app: AppInfo) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${app.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        safeStart(context, intent, "Não deu para abrir as informações")
    }

    fun uninstall(context: Context, app: AppInfo) {
        val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        safeStart(context, intent, "Não deu para desinstalar ${app.label}")
    }

    fun safeStart(context: Context, intent: Intent, error: String): Boolean =
        try {
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            Toast.makeText(context, error, Toast.LENGTH_SHORT).show()
            false
        }
}

data class Task(val id: Long, val text: String, val done: Boolean)

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("portal", Context.MODE_PRIVATE)

    /** Favoritos: 5 posições fixas no dock ("" = vazio). */
    var favorites: List<String>
        get() {
            val raw = (sp.getString("favs2", null) ?: "|||||").split("|")
            return List(5) { i -> raw.getOrElse(i) { "" } }
        }
        set(v) = sp.edit().putString("favs2", v.joinToString("|")).apply()

    var wallpaperVersion: Int
        get() = sp.getInt("wall_v", 0)
        set(v) = sp.edit().putInt("wall_v", v).apply()

    /** 0 = wallpaper pouco escurecido, 1 = quase preto. */
    var dim: Float
        get() = sp.getFloat("dim", 0.55f)
        set(v) = sp.edit().putFloat("dim", v).apply()

    var lockEnabled: Boolean
        get() = sp.getBoolean("lock", false)
        set(v) = sp.edit().putBoolean("lock", v).apply()

    var effects: Boolean
        get() = sp.getBoolean("fx", true)
        set(v) = sp.edit().putBoolean("fx", v).apply()

    var fireReactive: Boolean
        get() = sp.getBoolean("fire_react", false)
        set(v) = sp.edit().putBoolean("fire_react", v).apply()

    var themeId: String
        get() = sp.getString("theme_color", "sangue") ?: "sangue"
        set(v) = sp.edit().putString("theme_color", v).apply()

    var screenLimitMin: Int
        get() = sp.getInt("screen_limit", 0)
        set(v) = sp.edit().putInt("screen_limit", v).apply()

    var autoLocation: Boolean
        get() = sp.getBoolean("auto_loc", true)
        set(v) = sp.edit().putBoolean("auto_loc", v).apply()

    var locationAsked: Boolean
        get() = sp.getBoolean("loc_asked", false)
        set(v) = sp.edit().putBoolean("loc_asked", v).apply()

    var tipsShown: Boolean
        get() = sp.getBoolean("tips_shown", false)
        set(v) = sp.edit().putBoolean("tips_shown", v).apply()

    var monoIcons: Boolean
        get() = sp.getBoolean("mono", false)
        set(v) = sp.edit().putBoolean("mono", v).apply()

    var cityLabel: String
        get() = sp.getString("city", "Sapiranga, RS") ?: "Sapiranga, RS"
        set(v) = sp.edit().putString("city", v).apply()

    var lat: Double
        get() = sp.getFloat("lat", -29.6383f).toDouble()
        set(v) = sp.edit().putFloat("lat", v.toFloat()).apply()

    var lon: Double
        get() = sp.getFloat("lon", -51.0069f).toDouble()
        set(v) = sp.edit().putFloat("lon", v.toFloat()).apply()

    var cachedWeather: Weather?
        get() {
            if (!sp.contains("w_temp")) return null
            return Weather(sp.getInt("w_temp", 0), sp.getInt("w_code", 0), sp.getBoolean("w_day", true), sp.getLong("w_time", 0L))
        }
        set(v) {
            if (v == null) {
                sp.edit().remove("w_temp").apply()
            } else {
                sp.edit().putInt("w_temp", v.temp).putInt("w_code", v.code).putBoolean("w_day", v.isDay).putLong("w_time", v.time).apply()
            }
        }

    fun tasks(date: String): List<Task> {
        val raw = sp.getString("tasks_$date", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                Task(o.getLong("id"), o.getString("text"), o.optBoolean("done", false))
            }
        }.getOrDefault(emptyList())
    }

    fun saveTasks(date: String, tasks: List<Task>) {
        val arr = JSONArray()
        tasks.forEach { t -> arr.put(JSONObject().put("id", t.id).put("text", t.text).put("done", t.done)) }
        sp.edit().putString("tasks_$date", arr.toString()).apply()
    }
}
