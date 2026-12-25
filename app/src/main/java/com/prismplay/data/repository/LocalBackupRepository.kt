package com.prismplay.data.repository

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream
import java.io.OutputStream

/** Local JSON backup for app preferences. */
class LocalBackupRepository(context: Context) {
    private val appContext = context.applicationContext
    private val preferenceFiles = listOf(
        "ui_customization", "playback_settings", "view_settings", "player_settings_prefs",
        "feed_settings_prefs", "subtitle_scan"
    )

    suspend fun export(output: OutputStream) = withContext(Dispatchers.IO) {
        val preferences = JSONObject()
        preferenceFiles.forEach { name ->
            val values = appContext.getSharedPreferences(name, Context.MODE_PRIVATE).all
            val objectValues = JSONObject()
            values.forEach { (key, value) -> if (value != null) objectValues.put(key, encodePreference(value)) }
            preferences.put(name, objectValues)
        }

        val backup = JSONObject()
            .put("format", "prismplay-local-backup")
            .put("version", 1)
            .put("preferences", preferences)
        output.bufferedWriter(Charsets.UTF_8).use { it.write(backup.toString(2)) }
    }

    suspend fun import(input: InputStream) = withContext(Dispatchers.IO) {
        val raw = input.bufferedReader(Charsets.UTF_8).use { it.readText() }
        require(raw.length <= MAX_BACKUP_BYTES) { "Backup file is too large" }
        val backup = JSONObject(raw)
        require(backup.optString("format") == "prismplay-local-backup") { "This is not a PrismPlay backup" }
        require(backup.optInt("version", -1) == 1) { "Unsupported backup version" }

        val preferences = backup.getJSONObject("preferences")
        val parsedPreferences = preferenceFiles.associateWith { name ->
            preferences.optJSONObject(name)?.let(::decodePreferences) ?: emptyMap()
        }
        // Older backups may still contain a "playlists" array; playlists were removed, so it is ignored.
        parsedPreferences.forEach { (name, values) ->
            val prefs = appContext.getSharedPreferences(name, Context.MODE_PRIVATE)
            prefs.edit().clear().applyValues(values).apply()
        }
    }

    private fun encodePreference(value: Any): JSONObject = when (value) {
        is Boolean -> JSONObject().put("type", "boolean").put("value", value)
        is Int -> JSONObject().put("type", "int").put("value", value)
        is Long -> JSONObject().put("type", "long").put("value", value)
        is Float -> JSONObject().put("type", "float").put("value", value.toDouble())
        is String -> JSONObject().put("type", "string").put("value", value)
        is Set<*> -> JSONObject().put("type", "strings").put("value", JSONArray(value.filterIsInstance<String>().sorted()))
        else -> JSONObject().put("type", "unsupported")
    }

    private fun decodePreferences(values: JSONObject): Map<String, Any> = buildMap {
        val keys = values.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val entry = values.optJSONObject(key) ?: continue
            val value: Any? = when (entry.optString("type")) {
                "boolean" -> entry.optBoolean("value")
                "int" -> entry.optInt("value")
                "long" -> entry.optLong("value")
                "float" -> entry.optDouble("value").toFloat()
                "string" -> entry.optString("value")
                "strings" -> entry.optJSONArray("value")?.let { array ->
                    (0 until array.length()).mapNotNull { array.optString(it).takeIf(String::isNotEmpty) }.toSet()
                }
                else -> null
            }
            if (value != null) put(key, value)
        }
    }

    private fun SharedPreferences.Editor.applyValues(values: Map<String, Any>): SharedPreferences.Editor {
        values.forEach { (key, value) ->
            when (value) {
                is Boolean -> putBoolean(key, value)
                is Int -> putInt(key, value)
                is Long -> putLong(key, value)
                is Float -> putFloat(key, value)
                is String -> putString(key, value)
                is Set<*> -> putStringSet(key, value.filterIsInstance<String>().toSet())
            }
        }
        return this
    }

    private companion object {
        const val MAX_BACKUP_BYTES = 20 * 1024 * 1024
    }
}
