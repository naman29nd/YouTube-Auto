package com.example.youtubeauto.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

sealed interface UpdateCheckResult {
    data class UpToDate(val currentVersion: String, val message: String) : UpdateCheckResult
    data class UpdateAvailable(
        val currentVersion: String,
        val latestVersion: String,
        val releaseTitle: String,
        val changelog: String,
        val downloadUrl: String,
        val apkFileName: String,
        val fileSizeBytes: Long
    ) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

sealed interface DownloadUpdateResult {
    data class Success(val apkFile: File, val savedToDownloads: Boolean) : DownloadUpdateResult
    data class Error(val message: String) : DownloadUpdateResult
}

sealed interface InstallResult {
    data object LaunchedInstaller : InstallResult
    data object NeedsInstallPermission : InstallResult
    data class Error(val message: String) : InstallResult
}

data class ChangelogEntry(
    val title: String,
    val description: String
)

object AppUpdateManager {
    private const val GITHUB_LATEST_RELEASE_API =
        "https://api.github.com/repos/naman29nd/YouTube-Auto/releases/latest"

    fun getInstalledPackageInfo(context: Context): PackageInfo? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun getInstalledVersionName(context: Context): String {
        return getInstalledPackageInfo(context)?.versionName ?: "1.0"
    }

    fun getInstalledVersionCode(context: Context): Long {
        val info = getInstalledPackageInfo(context) ?: return 1L
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }
    }

    /**
     * Compares semantic version tags (e.g. "v1.2.0" vs "1.1") cleanly.
     */
    internal fun isNewerVersion(latestTag: String, currentVersion: String): Boolean {
        val latestParts = parseVersionParts(latestTag)
        val currentParts = parseVersionParts(currentVersion)
        val maxLen = maxOf(latestParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val l = latestParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (l > c) return true
            if (l < c) return false
        }
        return false
    }

    private fun parseVersionParts(version: String): List<Int> {
        val cleaned = version.trim().removePrefix("v").removePrefix("V").substringBefore("-")
        if (cleaned.isEmpty()) return emptyList()
        return cleaned.split(".").map { segment ->
            segment.filter { it.isDigit() }.toIntOrNull() ?: 0
        }
    }

    suspend fun checkForUpdate(context: Context): UpdateCheckResult = withContext(Dispatchers.IO) {
        val currentVersion = getInstalledVersionName(context)
        try {
            val connection = (URL(GITHUB_LATEST_RELEASE_API).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "YouTube-Auto-Android/$currentVersion")
            }

            try {
                val code = connection.responseCode
                if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                    return@withContext UpdateCheckResult.UpToDate(
                        currentVersion = currentVersion,
                        message = "You are up to date (v$currentVersion). No GitHub releases published yet."
                    )
                }
                if (code !in 200..299) {
                    return@withContext UpdateCheckResult.Error("GitHub returned HTTP $code while checking updates.")
                }

                val jsonText = connection.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(jsonText)

                val tagName = json.optString("tag_name", "").trim()
                if (tagName.isEmpty()) {
                    return@withContext UpdateCheckResult.UpToDate(
                        currentVersion = currentVersion,
                        message = "You are up to date (v$currentVersion)."
                    )
                }

                if (!isNewerVersion(tagName, currentVersion)) {
                    return@withContext UpdateCheckResult.UpToDate(
                        currentVersion = currentVersion,
                        message = "You are up to date (v$currentVersion)."
                    )
                }

                val assets = json.optJSONArray("assets")
                var apkUrl = ""
                var apkName = "YT-Auto-$tagName.apk"
                var apkSize = 0L

                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        val name = asset.optString("name", "")
                        if (name.endsWith(".apk", ignoreCase = true)) {
                            apkUrl = asset.optString("browser_download_url", "")
                            apkName = name
                            apkSize = asset.optLong("size", 0L)
                            if (!name.contains("debug", ignoreCase = true) &&
                                !name.contains("latest", ignoreCase = true)
                            ) {
                                break
                            }
                        }
                    }
                }

                if (apkUrl.isEmpty()) {
                    return@withContext UpdateCheckResult.Error(
                        "Release $tagName was found on GitHub, but no .apk file is attached yet."
                    )
                }

                val releaseTitle = json.optString("name", tagName).ifBlank { tagName }
                val changelog = json.optString("body", "").ifBlank { "No changelog provided for this release." }

                UpdateCheckResult.UpdateAvailable(
                    currentVersion = currentVersion,
                    latestVersion = tagName,
                    releaseTitle = releaseTitle,
                    changelog = changelog,
                    downloadUrl = apkUrl,
                    apkFileName = apkName,
                    fileSizeBytes = apkSize
                )
            } finally {
                connection.disconnect()
            }
        } catch (e: Exception) {
            UpdateCheckResult.Error("Could not reach GitHub: ${e.message ?: "Network error"}")
        }
    }

    suspend fun downloadUpdate(
        context: Context,
        downloadUrl: String,
        apkFileName: String,
        onProgress: (Int) -> Unit
    ): DownloadUpdateResult = withContext(Dispatchers.IO) {
        try {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            updatesDir.listFiles()?.forEach { it.delete() }

            val safeName = apkFileName.replace(Regex("[^a-zA-Z0-9._ -]"), "_")
            val targetFile = File(updatesDir, safeName)

            var totalBytes = -1L
            var downloadedBytes = 0L
            val connection = openFollowingRedirects(downloadUrl, getInstalledVersionName(context))
            try {
                val code = connection.responseCode
                if (code !in 200..299) {
                    return@withContext DownloadUpdateResult.Error("Download failed with HTTP $code.")
                }

                totalBytes = connection.contentLengthLong
                var lastProgress = -1

                connection.inputStream.use { input ->
                    FileOutputStream(targetFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloadedBytes += read
                            if (totalBytes > 0) {
                                val progress = ((downloadedBytes * 100) / totalBytes).toInt().coerceIn(0, 100)
                                if (progress != lastProgress) {
                                    lastProgress = progress
                                    withContext(Dispatchers.Main) { onProgress(progress) }
                                }
                            }
                        }
                    }
                }
            } finally {
                connection.disconnect()
            }

            if (!targetFile.exists() || targetFile.length() == 0L) {
                targetFile.delete()
                return@withContext DownloadUpdateResult.Error("Downloaded APK file was empty.")
            }
            if (totalBytes > 0L && downloadedBytes != totalBytes) {
                targetFile.delete()
                return@withContext DownloadUpdateResult.Error("Download incomplete ($downloadedBytes of $totalBytes bytes). Please retry.")
            }

            // Mirror to Downloads on Android 10+ so user can also pick it in King Installer if needed
            val savedToDownloads = copyApkToDownloads(context, targetFile, safeName)
            DownloadUpdateResult.Success(targetFile, savedToDownloads)
        } catch (e: Exception) {
            DownloadUpdateResult.Error("Download failed: ${e.message ?: "Unknown error"}")
        }
    }

    private fun openFollowingRedirects(startUrl: String, userAgentVersion: String): HttpURLConnection {
        var currentUrl = startUrl
        repeat(5) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "YouTube-Auto-Android/$userAgentVersion")
            }
            val code = conn.responseCode
            if (code in listOf(
                    HttpURLConnection.HTTP_MOVED_PERM,
                    HttpURLConnection.HTTP_MOVED_TEMP,
                    HttpURLConnection.HTTP_SEE_OTHER,
                    307,
                    308
                )
            ) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw IllegalStateException("Redirect missing Location header")
                }
                currentUrl = URL(URL(currentUrl), location).toString()
            } else {
                return conn
            }
        }
        throw IllegalStateException("Too many redirects while downloading APK")
    }

    private fun copyApkToDownloads(context: Context, apkFile: File, fileName: String): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        val resolver = context.contentResolver
        var insertedUri: Uri? = null
        return try {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "application/vnd.android.package-archive")
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/YT Auto")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return false
            insertedUri = uri
            val outputStream = resolver.openOutputStream(uri)
                ?: throw IllegalStateException("Could not open Downloads output stream")
            outputStream.use { out ->
                apkFile.inputStream().use { input -> input.copyTo(out) }
            }
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            true
        } catch (_: Exception) {
            insertedUri?.let { uri -> runCatching { resolver.delete(uri, null, null) } }
            false
        }
    }

    fun installApk(context: Context, apkFile: File): InstallResult {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            return try {
                val permIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(permIntent)
                InstallResult.NeedsInstallPermission
            } catch (e: Exception) {
                InstallResult.Error("Cannot open install permission settings: ${e.message}")
            }
        }

        return try {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            InstallResult.LaunchedInstaller
        } catch (e: Exception) {
            InstallResult.Error("Failed to launch installer: ${e.message}")
        }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return ""
        val mb = bytes / (1024.0 * 1024.0)
        return String.format(java.util.Locale.US, "%.1f MB", mb)
    }

    /**
     * Converts raw GitHub Markdown release notes into clean, readable items without raw symbols.
     */
    fun parseChangelogEntries(rawMarkdown: String): List<ChangelogEntry> {
        val linkRegex = Regex("\\[([^\\]]+)]\\([^)]+\\)")
        val bulletPrefixRegex = Regex("^([-*•]|\\d+\\.)\\s+")
        val boldColonRegex = Regex("^\\*\\*([^*]+?):\\*\\*\\s*(.*)$")
        val plainColonRegex = Regex("^([^:]{2,40}):\\s+(.+)$")

        return rawMarkdown.lines().mapNotNull { rawLine ->
            var line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#") || line.startsWith("---")) {
                return@mapNotNull null
            }

            line = line.removePrefix(">").trim()
            line = bulletPrefixRegex.replace(line, "").trim()
            line = linkRegex.replace(line, "$1")
            line = line.replace("`", "")

            if (line.isEmpty()) return@mapNotNull null

            val boldMatch = boldColonRegex.matchEntire(line)
            if (boldMatch != null) {
                val title = boldMatch.groupValues[1].trim().trimEnd(':')
                val desc = boldMatch.groupValues[2].replace("**", "").trim()
                return@mapNotNull ChangelogEntry(title = title, description = desc)
            }

            val clean = line.replace("**", "").trim()
            val colonMatch = plainColonRegex.matchEntire(clean)
            if (colonMatch != null) {
                ChangelogEntry(
                    title = colonMatch.groupValues[1].trim(),
                    description = colonMatch.groupValues[2].trim()
                )
            } else {
                ChangelogEntry(title = "", description = clean)
            }
        }
    }
}
