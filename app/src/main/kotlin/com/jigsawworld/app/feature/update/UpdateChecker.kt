package com.jigsawworld.app.feature.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** In-app update via GitHub Releases (Bishal's standing app rule). */
data class UpdateInfo(
    val version: String,
    val tag: String,
    val notes: String,
    val apkUrl: String?,
    val apkName: String,
    val releaseUrl: String,
)

sealed interface UpdateResult {
    data class Available(val info: UpdateInfo) : UpdateResult
    data object UpToDate : UpdateResult
    data object NoReleaseYet : UpdateResult
    data class Failed(val message: String) : UpdateResult
}

object UpdateChecker {
    private const val LATEST_URL =
        "https://api.github.com/repos/arybishal/Jigsaw-World/releases/latest"
    private const val PREFS = "jigsaw_updates"
    private const val KEY_LAST_CHECK = "last_check_ms"
    private const val KEY_DISMISSED = "dismissed_version"
    const val AUTO_CHECK_INTERVAL_MS = 12L * 60 * 60 * 1000

    fun currentVersion(context: Context): String = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0.0"
    } catch (error: Exception) {
        "1.0.0"
    }

    fun shouldAutoCheck(context: Context): Boolean {
        val last = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getLong(KEY_LAST_CHECK, 0L)
        return System.currentTimeMillis() - last >= AUTO_CHECK_INTERVAL_MS
    }

    fun isDismissed(context: Context, version: String): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_DISMISSED, null) == version

    fun dismiss(context: Context, version: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_DISMISSED, version).apply()
    }

    suspend fun check(context: Context): UpdateResult = withContext(Dispatchers.IO) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putLong(KEY_LAST_CHECK, System.currentTimeMillis()).apply()
        try {
            val connection = (URL(LATEST_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 12_000
                readTimeout = 12_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "JigsawWorld-Android")
            }
            when (connection.responseCode) {
                HttpURLConnection.HTTP_NOT_FOUND -> UpdateResult.NoReleaseYet
                HttpURLConnection.HTTP_OK -> {
                    val body = connection.inputStream.bufferedReader().use { it.readText() }
                    parseRelease(body, currentVersion(context))
                }
                else -> UpdateResult.Failed(
                    "Update check failed (server ${connection.responseCode}). Try again later.",
                )
            }
        } catch (error: Exception) {
            UpdateResult.Failed("Could not check for updates. Check your internet and try again.")
        }
    }

    internal fun parseRelease(body: String, currentVersion: String): UpdateResult {
        val json = JSONObject(body)
        val tag = json.optString("tag_name").trim()
        val version = tag.removePrefix("v").removePrefix("V").trim()
        if (version.isEmpty()) return UpdateResult.NoReleaseYet
        if (compareVersions(version, currentVersion) <= 0) return UpdateResult.UpToDate
        var apkUrl: String? = null
        var apkName = "Jigsaw-World_V$version.apk"
        val assets = json.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name")
                if (name.endsWith(".apk", ignoreCase = true)) {
                    apkUrl = asset.optString("browser_download_url").ifEmpty { null }
                    apkName = name
                    break
                }
            }
        }
        return UpdateResult.Available(
            UpdateInfo(
                version = version,
                tag = tag,
                notes = json.optString("body").trim(),
                apkUrl = apkUrl,
                apkName = apkName,
                releaseUrl = json.optString("html_url"),
            ),
        )
    }

    /** Numeric dotted-version compare: 1.10.0 > 1.9.9, suffixes ignored. */
    internal fun compareVersions(a: String, b: String): Int {
        fun parts(v: String): List<Int> = v.split(".").map { part ->
            part.takeWhile { it.isDigit() }.toIntOrNull() ?: 0
        }
        val pa = parts(a)
        val pb = parts(b)
        for (i in 0 until maxOf(pa.size, pb.size)) {
            val diff = (pa.getOrElse(i) { 0 }).compareTo(pb.getOrElse(i) { 0 })
            if (diff != 0) return diff
        }
        return 0
    }

    suspend fun downloadApk(
        context: Context,
        info: UpdateInfo,
        onProgress: (Int) -> Unit,
    ): File? = withContext(Dispatchers.IO) {
        val url = info.apkUrl ?: return@withContext null
        try {
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            val target = File(dir, info.apkName)
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 60_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "JigsawWorld-Android")
            }
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return@withContext null
            val total = connection.contentLengthLong
            var done = 0L
            connection.inputStream.use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        done += read
                        if (total > 0) {
                            withContext(Dispatchers.Main) {
                                onProgress(((done * 100) / total).toInt().coerceIn(0, 100))
                            }
                        }
                    }
                }
            }
            if (target.length() > 0) target else null
        } catch (error: Exception) {
            null
        }
    }

    fun canInstall(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            context.packageManager.canRequestPackageInstalls()

    fun openInstallPermissionSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }

    fun installApk(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
