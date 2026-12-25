package com.prismplay.data.update

import android.content.Context
import com.prismplay.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Checks GitHub for a newer PrismPlay release. It only reads the public "latest release" of
 * the PrismPlay repository; nothing about the user or the device is sent.
 */
object UpdateChecker {
    const val REPO = "mirahtisham13/PrismPlay"
    const val RELEASES_URL = "https://github.com/$REPO/releases"
    private const val API_LATEST = "https://api.github.com/repos/$REPO/releases/latest"

    /** Automatic checks run at most this often. */
    private const val AUTO_CHECK_INTERVAL_MS = 6L * 60 * 60 * 1000

    private const val PREFS = "updates"
    private const val KEY_AUTO = "auto_check"
    private const val KEY_LAST_CHECK = "last_check"
    private const val KEY_SKIPPED = "skipped_version"

    data class UpdateInfo(
        val version: String,
        val notes: String,
        val pageUrl: String,
        val apkUrl: String?
    )

    sealed class Result {
        data object UpToDate : Result()
        data class Available(val info: UpdateInfo) : Result()
        data class Failed(val message: String) : Result()
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isAutoCheckEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_AUTO, true)

    fun setAutoCheckEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_AUTO, enabled).apply()
    }

    fun skippedVersion(context: Context): String? = prefs(context).getString(KEY_SKIPPED, null)

    fun skipVersion(context: Context, version: String) {
        prefs(context).edit().putString(KEY_SKIPPED, version).apply()
    }

    /** True when automatic checks are on and the last check was long enough ago. */
    fun isAutoCheckDue(context: Context): Boolean {
        if (!isAutoCheckEnabled(context)) return false
        val last = prefs(context).getLong(KEY_LAST_CHECK, 0L)
        return System.currentTimeMillis() - last >= AUTO_CHECK_INTERVAL_MS
    }

    suspend fun check(context: Context): Result = withContext(Dispatchers.IO) {
        try {
            val connection = (URL(API_LATEST).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "PrismPlay-Android")
            }
            try {
                val code = connection.responseCode
                if (code != HttpURLConnection.HTTP_OK) {
                    return@withContext Result.Failed(
                        if (code == HttpURLConnection.HTTP_NOT_FOUND) "No releases found" else "GitHub returned error $code"
                    )
                }
                val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
                prefs(context).edit().putLong(KEY_LAST_CHECK, System.currentTimeMillis()).apply()

                val version = json.optString("tag_name").removePrefix("v").removePrefix("V")
                if (version.isBlank() || !isNewer(version, BuildConfig.VERSION_NAME)) {
                    return@withContext Result.UpToDate
                }
                val assets = json.optJSONArray("assets")
                var apkUrl: String? = null
                if (assets != null) {
                    val apks = (0 until assets.length()).map { assets.getJSONObject(it) }
                        .filter { it.optString("name").endsWith(".apk", ignoreCase = true) }
                    apkUrl = (apks.firstOrNull { it.optString("name").contains("arm64", ignoreCase = true) } ?: apks.firstOrNull())
                        ?.optString("browser_download_url")
                }
                Result.Available(
                    UpdateInfo(
                        version = version,
                        notes = json.optString("body"),
                        pageUrl = json.optString("html_url").ifBlank { RELEASES_URL },
                        apkUrl = apkUrl
                    )
                )
            } finally {
                connection.disconnect()
            }
        } catch (e: Exception) {
            Result.Failed("Couldn't reach GitHub. Check your internet connection.")
        }
    }

    /** Compares dotted versions like "1.10" and "1.2"; ignores suffixes such as "-debug". */
    fun isNewer(remote: String, local: String): Boolean {
        fun parts(v: String) = v.substringBefore('-').split('.').map { it.trim().toIntOrNull() ?: 0 }
        val r = parts(remote)
        val l = parts(local)
        for (i in 0 until maxOf(r.size, l.size)) {
            val a = r.getOrElse(i) { 0 }
            val b = l.getOrElse(i) { 0 }
            if (a != b) return a > b
        }
        return false
    }
}
