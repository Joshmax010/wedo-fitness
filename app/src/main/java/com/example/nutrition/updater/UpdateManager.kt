package com.example.nutrition.updater

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import androidx.core.content.edit
import androidx.core.net.toUri
import com.example.nutrition.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale

@Serializable
data class VersionInfo(
    @SerialName("versionCode") val versionCode: Int = 0,
    @SerialName("versionName") val versionName: String = "",
    @SerialName("changelog") val changelog: String = "",
    @SerialName("downloadUrl") val downloadUrl: String = "",
    @SerialName("releaseUrl") val releaseUrl: String = "",
    @SerialName("sha256") val sha256: String = ""
)

@Serializable
private data class GitHubRelease(
    @SerialName("tag_name") val tagName: String = "",
    @SerialName("name") val name: String? = null,
    @SerialName("body") val body: String? = null,
    @SerialName("html_url") val htmlUrl: String? = null,
    @SerialName("assets") val assets: List<GitHubAsset> = emptyList()
)

@Serializable
private data class GitHubAsset(
    @SerialName("name") val name: String = "",
    @SerialName("browser_download_url") val browserDownloadUrl: String = ""
)

sealed interface UpdateResult {
    data object Disabled : UpdateResult
    data object UpToDate : UpdateResult
    data class NewVersionAvailable(val info: VersionInfo) : UpdateResult
    data class Error(val message: String) : UpdateResult
}

sealed interface DownloadState {
    data object Idle : DownloadState
    data class Downloading(
        val versionName: String,
        val downloadedBytes: Long,
        val totalBytes: Long,
        val speedBytesPerSec: Long
    ) : DownloadState {
        val progress: Float?
            get() = UpdateDownloadHelper.computeProgress(downloadedBytes, totalBytes)
    }
    data class ReadyToInstall(
        val versionName: String,
        val filePath: String,
        val fileSize: Long
    ) : DownloadState
    data class Failed(
        val versionName: String,
        val message: String
    ) : DownloadState
}

enum class InstallLaunchResult {
    LAUNCHED,
    NEEDS_PERMISSION,
    FILE_MISSING,
    ERROR
}

class UpdateManager(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val checkMutex = Mutex()
    private val downloadScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var downloadJob: Job? = null

    var autoCheckEnabled: Boolean by mutableStateOf(prefs.getBoolean(KEY_AUTO_CHECK, true))
        private set

    var updateAvailable: Boolean by mutableStateOf(false)
        private set

    var latestInfo: VersionInfo? by mutableStateOf(null)
        private set

    var isChecking: Boolean by mutableStateOf(false)
        private set

    var lastCheckResult: UpdateResult? by mutableStateOf(null)
        private set

    var downloadState: DownloadState by mutableStateOf(DownloadState.Idle)
        private set

    var dismissedBannerVersion: String by mutableStateOf(prefs.getString(KEY_DISMISSED_BANNER, "").orEmpty())
        private set

    val shouldShowUpdateBanner: Boolean
        get() = downloadState is DownloadState.Downloading ||
            downloadState is DownloadState.ReadyToInstall ||
            (updateAvailable && latestInfo != null && dismissedBannerVersion != latestInfo?.versionName)

    fun dismissUpdateBanner(versionName: String) {
        prefs.edit { putString(KEY_DISMISSED_BANNER, versionName) }
        dismissedBannerVersion = versionName
    }

    fun setAutoCheck(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_AUTO_CHECK, enabled) }
        autoCheckEnabled = enabled
        if (!enabled) {
            cancelDownload()
            updateAvailable = false
            latestInfo = null
            lastCheckResult = null
        }
    }

    suspend fun checkUpdate(force: Boolean = false): UpdateResult = checkMutex.withLock {
        if (!force && !autoCheckEnabled) {
            return UpdateResult.Disabled
        }

        isChecking = true
        return withContext(Dispatchers.IO) {
            try {
                // Node 1: GitHub Pages version.json
                val infoFromPages = probePrimary()
                val candidate = infoFromPages ?: probeGitHubApi()

                if (!force && !autoCheckEnabled) {
                    updateAvailable = false
                    latestInfo = null
                    lastCheckResult = UpdateResult.Disabled
                    return@withContext UpdateResult.Disabled
                }

                val result = if (candidate == null) {
                    UpdateResult.Error("无法获取更新信息")
                } else if (isNewer(candidate)) {
                    latestInfo = candidate
                    updateAvailable = true
                    if (downloadState is DownloadState.Failed &&
                        (downloadState as DownloadState.Failed).versionName != candidate.versionName
                    ) {
                        downloadState = DownloadState.Idle
                    }
                    UpdateResult.NewVersionAvailable(candidate)
                } else {
                    updateAvailable = false
                    UpdateResult.UpToDate
                }

                lastCheckResult = result
                result
            } catch (c: CancellationException) {
                throw c
            } catch (_: Exception) {
                val errorResult = UpdateResult.Error("检测更新失败，请稍后重试")
                lastCheckResult = errorResult
                errorResult
            } finally {
                isChecking = false
            }
        }
    }

    /**
     * 在应用内下载指定版本 APK，实时更新 downloadState（进度与速度）。
     */
    fun startDownload(info: VersionInfo) {
        val cleanUrl = sanitizeHttpUrl(info.downloadUrl)
        if (cleanUrl.isBlank()) {
            downloadState = DownloadState.Failed(info.versionName, "下载地址无效，请尝试浏览器下载")
            return
        }
        if (downloadJob?.isActive == true &&
            (downloadState as? DownloadState.Downloading)?.versionName == info.versionName
        ) {
            return
        }

        downloadJob?.cancel()
        downloadState = DownloadState.Downloading(
            versionName = info.versionName,
            downloadedBytes = 0L,
            totalBytes = -1L,
            speedBytesPerSec = 0L
        )

        downloadJob = downloadScope.launch {
            val updatesDir = File(appContext.cacheDir, UPDATES_SUBDIR).apply { mkdirs() }
            val targetFile = File(updatesDir, UpdateDownloadHelper.safeApkFileName(info.versionName))
            val partFile = File(updatesDir, "${targetFile.name}.part")

            try {
                // 若目标 APK 已完整缓存且校验通过，直接进入可安装状态
                if (targetFile.isFile && targetFile.length() > 0L) {
                    val expectedSha = info.sha256.trim()
                    val cacheOk = expectedSha.isBlank() ||
                        UpdateDownloadHelper.sha256Matches(UpdateDownloadHelper.sha256File(targetFile), expectedSha)
                    if (cacheOk) {
                        withContext(Dispatchers.Main) {
                            downloadState = DownloadState.ReadyToInstall(
                                versionName = info.versionName,
                                filePath = targetFile.absolutePath,
                                fileSize = targetFile.length()
                            )
                        }
                        return@launch
                    } else {
                        targetFile.delete()
                    }
                }

                if (partFile.exists()) partFile.delete()

                val conn = openConnectionWithRedirects(cleanUrl, MAX_REDIRECTS)
                try {
                    val code = conn.responseCode
                    if (code != HttpURLConnection.HTTP_OK) {
                        withContext(Dispatchers.Main) {
                            downloadState = DownloadState.Failed(info.versionName, "下载失败（HTTP $code），请重试")
                        }
                        return@launch
                    }

                    val totalBytes = conn.contentLengthLong
                    val buffer = ByteArray(16 * 1024)
                    var downloaded = 0L
                    var lastEmitTime = System.currentTimeMillis()
                    var lastEmitBytes = 0L
                    var smoothedSpeed = 0L

                    conn.inputStream.use { input ->
                        FileOutputStream(partFile).use { output ->
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                downloaded += read

                                val now = System.currentTimeMillis()
                                val elapsed = now - lastEmitTime
                                if (elapsed >= 120L) {
                                    val instantSpeed = ((downloaded - lastEmitBytes) * 1000L) / elapsed.coerceAtLeast(1L)
                                    smoothedSpeed = if (smoothedSpeed == 0L) instantSpeed else (smoothedSpeed * 6 + instantSpeed * 4) / 10
                                    lastEmitTime = now
                                    lastEmitBytes = downloaded
                                    val snapDownloaded = downloaded
                                    val snapSpeed = smoothedSpeed
                                    withContext(Dispatchers.Main) {
                                        downloadState = DownloadState.Downloading(
                                            versionName = info.versionName,
                                            downloadedBytes = snapDownloaded,
                                            totalBytes = totalBytes,
                                            speedBytesPerSec = snapSpeed
                                        )
                                    }
                                }
                            }
                            output.flush()
                        }
                    }

                    if (downloaded <= 0L) {
                        partFile.delete()
                        withContext(Dispatchers.Main) {
                            downloadState = DownloadState.Failed(info.versionName, "下载文件为空，请重试")
                        }
                        return@launch
                    }

                    val expectedSha = info.sha256.trim()
                    if (expectedSha.isNotBlank()) {
                        val actualSha = UpdateDownloadHelper.sha256File(partFile)
                        if (!UpdateDownloadHelper.sha256Matches(actualSha, expectedSha)) {
                            partFile.delete()
                            withContext(Dispatchers.Main) {
                                downloadState = DownloadState.Failed(info.versionName, "安装包校验失败，请重试")
                            }
                            return@launch
                        }
                    }

                    // 清理旧版本缓存 APK，再原子重命名
                    updatesDir.listFiles()?.forEach { old ->
                        if (old.isFile && old.name != partFile.name && old.name.endsWith(".apk")) {
                            old.delete()
                        }
                    }
                    if (targetFile.exists()) targetFile.delete()
                    if (!partFile.renameTo(targetFile)) {
                        partFile.copyTo(targetFile, overwrite = true)
                        partFile.delete()
                    }

                    withContext(Dispatchers.Main) {
                        downloadState = DownloadState.ReadyToInstall(
                            versionName = info.versionName,
                            filePath = targetFile.absolutePath,
                            fileSize = targetFile.length()
                        )
                    }
                } finally {
                    conn.disconnect()
                }
            } catch (c: CancellationException) {
                partFile.delete()
                throw c
            } catch (_: Exception) {
                partFile.delete()
                withContext(Dispatchers.Main) {
                    downloadState = DownloadState.Failed(info.versionName, "网络异常，下载中断")
                }
            }
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        downloadScope.launch {
            val dir = File(appContext.cacheDir, UPDATES_SUBDIR)
            dir.listFiles()?.forEach { f ->
                if (f.isFile && f.name.endsWith(".part")) f.delete()
            }
        }
        downloadState = DownloadState.Idle
    }

    fun resetDownloadAndRetry(info: VersionInfo) {
        downloadJob?.cancel()
        downloadJob = null
        val targetFile = File(File(appContext.cacheDir, UPDATES_SUBDIR), UpdateDownloadHelper.safeApkFileName(info.versionName))
        if (targetFile.exists()) targetFile.delete()
        downloadState = DownloadState.Idle
        startDownload(info)
    }

    fun installDownloadedApk(context: Context): InstallLaunchResult {
        val ready = downloadState as? DownloadState.ReadyToInstall ?: return InstallLaunchResult.FILE_MISSING
        val apkFile = File(ready.filePath)
        if (!apkFile.isFile || apkFile.length() <= 0L) {
            downloadState = DownloadState.Idle
            return InstallLaunchResult.FILE_MISSING
        }
        return try {
            if (!context.packageManager.canRequestPackageInstalls()) {
                val permIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    "package:${context.packageName}".toUri()
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(permIntent)
                return InstallLaunchResult.NEEDS_PERMISSION
            }

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            InstallLaunchResult.LAUNCHED
        } catch (_: Exception) {
            InstallLaunchResult.ERROR
        }
    }

    private fun openConnectionWithRedirects(initialUrl: String, maxRedirects: Int): HttpURLConnection {
        var currentUrl = initialUrl
        var redirects = 0
        while (true) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = DOWNLOAD_CONNECT_TIMEOUT_MS
                readTimeout = DOWNLOAD_READ_TIMEOUT_MS
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "application/vnd.android.package-archive,application/octet-stream,*/*")
            }
            val code = conn.responseCode
            if (code in setOf(
                    HttpURLConnection.HTTP_MOVED_PERM,
                    HttpURLConnection.HTTP_MOVED_TEMP,
                    HttpURLConnection.HTTP_SEE_OTHER,
                    307,
                    308
                )
            ) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank() || redirects >= maxRedirects) {
                    throw IllegalStateException("Too many redirects")
                }
                val resolved = URL(URL(currentUrl), location).toString()
                val safe = sanitizeHttpUrl(resolved)
                if (safe.isBlank()) throw IllegalStateException("Unsupported redirect URL")
                currentUrl = safe
                redirects++
                continue
            }
            return conn
        }
    }

    private fun probePrimary(): VersionInfo? {
        var conn: HttpURLConnection? = null
        return try {
            val url = URL(PRIMARY_URL)
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "application/json")
            }
            if (conn.responseCode == HttpURLConnection.HTTP_OK) {
                val jsonStr = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val info = jsonParser.decodeFromString<VersionInfo>(jsonStr)
                if (info.versionName.isBlank() && info.versionCode <= 0) return null
                info.copy(
                    versionName = info.versionName.trim(),
                    downloadUrl = sanitizeHttpUrl(info.downloadUrl),
                    releaseUrl = sanitizeHttpUrl(info.releaseUrl).ifEmpty { DEFAULT_RELEASES_URL },
                    sha256 = info.sha256.trim().lowercase(Locale.US)
                )
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun probeGitHubApi(): VersionInfo? {
        var conn: HttpURLConnection? = null
        return try {
            val url = URL(FALLBACK_URL)
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "application/vnd.github.v3+json")
            }
            if (conn.responseCode == HttpURLConnection.HTTP_OK) {
                val jsonStr = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val release = jsonParser.decodeFromString<GitHubRelease>(jsonStr)
                val rawTag = release.tagName.removePrefix("v").removePrefix("V").trim()
                if (rawTag.isBlank()) return null
                val apkAsset = release.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
                val cleanReleaseUrl = sanitizeHttpUrl(release.htmlUrl).ifEmpty { DEFAULT_RELEASES_URL }
                val downloadUrl = sanitizeHttpUrl(apkAsset?.browserDownloadUrl).ifEmpty { cleanReleaseUrl }
                VersionInfo(
                    versionCode = 0,
                    versionName = rawTag,
                    changelog = release.body.orEmpty(),
                    downloadUrl = downloadUrl,
                    releaseUrl = cleanReleaseUrl
                )
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun sanitizeHttpUrl(raw: String?): String {
        val trimmed = raw?.trim().orEmpty()
        return if (trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("http://", ignoreCase = true)
        ) trimmed else ""
    }

    fun isNewer(remote: VersionInfo): Boolean {
        return UpdateManagerComparisonHelper.isNewer(
            remoteCode = remote.versionCode,
            remoteName = remote.versionName,
            currentCode = BuildConfig.VERSION_CODE,
            currentName = BuildConfig.VERSION_NAME
        )
    }

    companion object {
        const val PREFS_NAME = "app_update"
        private const val KEY_AUTO_CHECK = "auto_check_update"
        private const val KEY_DISMISSED_BANNER = "dismissed_banner_version"
        private const val UPDATES_SUBDIR = "updates"
        private const val MAX_REDIRECTS = 5
        private const val PRIMARY_URL = "https://joshmax010.github.io/wedo-fitness/version.json"
        private const val FALLBACK_URL = "https://api.github.com/repos/Joshmax010/wedo-fitness/releases/latest"
        private const val DEFAULT_RELEASES_URL = "https://github.com/Joshmax010/wedo-fitness/releases/latest"
        private const val TIMEOUT_MS = 2500
        private const val DOWNLOAD_CONNECT_TIMEOUT_MS = 10_000
        private const val DOWNLOAD_READ_TIMEOUT_MS = 20_000
        private const val USER_AGENT = "WeDo-Fitness-Android"

        private val jsonParser = Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

        @Volatile
        private var instance: UpdateManager? = null

        fun getInstance(context: Context): UpdateManager {
            return instance ?: synchronized(this) {
                instance ?: UpdateManager(context.applicationContext).also { instance = it }
            }
        }
    }
}

object UpdateDownloadHelper {
    fun safeApkFileName(versionName: String): String {
        val clean = versionName.trim().removePrefix("v").removePrefix("V")
            .replace(Regex("[^0-9A-Za-z._-]"), "_")
            .trim('_')
            .ifBlank { "latest" }
        return "wedo-fitness-v$clean.apk"
    }

    fun computeProgress(downloadedBytes: Long, totalBytes: Long): Float? {
        if (totalBytes <= 0L) return null
        return (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 0L) return "0 B"
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
            else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
        }
    }

    fun formatSpeed(bytesPerSec: Long): String {
        if (bytesPerSec <= 0L) return "计算中..."
        return "${formatBytes(bytesPerSec)}/s"
    }

    fun sha256Matches(actualHex: String, expectedHex: String): Boolean {
        val a = actualHex.trim().lowercase(Locale.US)
        val e = expectedHex.trim().lowercase(Locale.US)
        return a.isNotBlank() && e.isNotBlank() && a == e
    }

    fun sha256Bytes(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun sha256File(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(16 * 1024)
        FileInputStream(file).use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                md.update(buffer, 0, read)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}

object UpdateManagerComparisonHelper {
    fun isNewer(
        remoteCode: Int,
        remoteName: String,
        currentCode: Int,
        currentName: String
    ): Boolean {
        if (remoteCode > 0 && currentCode > 0) {
            return remoteCode > currentCode
        }
        val remoteVer = remoteName.removePrefix("v").removePrefix("V").trim()
        val currentVer = currentName.removePrefix("v").removePrefix("V").trim()
        return compareVersions(remoteVer, currentVer) > 0
    }

    fun compareVersions(v1: String, v2: String): Int {
        val parts1 = parseVersionParts(v1)
        val parts2 = parseVersionParts(v2)
        val maxLen = maxOf(parts1.size, parts2.size)
        for (i in 0 until maxLen) {
            val p1 = parts1.getOrElse(i) { 0 }
            val p2 = parts2.getOrElse(i) { 0 }
            if (p1 != p2) return p1.compareTo(p2)
        }
        return 0
    }

    private fun parseVersionParts(version: String): List<Int> {
        val core = version.substringBefore('-').substringBefore('+').trim()
        return core.split('.').mapNotNull { part ->
            part.takeWhile { it.isDigit() }.toIntOrNull()
        }
    }
}
