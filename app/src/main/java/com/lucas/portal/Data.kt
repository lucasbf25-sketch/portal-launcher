package com.lucas.portal

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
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
    val pixelIcon: ImageBitmap?,
) {
    val key: String get() = "$packageName/$activityName"
    val searchKey: String = normalize(label)
}

fun normalize(s: String): String =
    Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")

object AppRepository {
    private const val ICON_PX = 144
    private const val PIXEL_PX = 32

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
                val label = ri.loadLabel(pm)?.toString() ?: ri.activityInfo.packageName
                val full: Bitmap? = runCatching { ri.loadIcon(pm).toBitmap(ICON_PX, ICON_PX) }.getOrNull()
                val small: Bitmap? = full?.let { runCatching { Bitmap.createScaledBitmap(it, PIXEL_PX, PIXEL_PX, true) }.getOrNull() }
                AppInfo(
                    label = label,
                    packageName = ri.activityInfo.packageName,
                    activityName = ri.activityInfo.name,
                    icon = full?.asImageBitmap(),
                    pixelIcon = small?.asImageBitmap(),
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

    var themeId: String
        get() = sp.getString("theme", "pixel") ?: "pixel"
        set(v) = sp.edit().putString("theme", v).apply()

    var userName: String
        get() = sp.getString("name", "") ?: ""
        set(v) = sp.edit().putString("name", v).apply()

    var favorites: List<String>
        get() = (sp.getString("favs", "") ?: "").split("|").filter { it.isNotBlank() }
        set(v) = sp.edit().putString("favs", v.joinToString("|")).apply()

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
        tasks.forEach { t ->
            arr.put(JSONObject().put("id", t.id).put("text", t.text).put("done", t.done))
        }
        sp.edit().putString("tasks_$date", arr.toString()).apply()
    }
}
