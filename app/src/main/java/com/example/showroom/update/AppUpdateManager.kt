package com.example.showroom.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class AvailableUpdate(
    val tagName: String,
    val versionName: String,
    val buildNumber: Int,
    val releaseNotes: String,
    val apkName: String,
    val downloadUrl: String,
    val sizeBytes: Long
)

sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data class Available(val update: AvailableUpdate) : UpdateUiState
    data class Downloading(
        val update: AvailableUpdate,
        val progress: Float,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : UpdateUiState
    data class NeedsInstallPermission(val update: AvailableUpdate, val apkFile: File) : UpdateUiState
    data class ReadyToInstall(val update: AvailableUpdate, val apkFile: File) : UpdateUiState
    data class Error(val update: AvailableUpdate, val isInstallerError: Boolean = false) : UpdateUiState
}

/**
 * Discreet GitHub Releases auto-updater:
 * - Checks releases/latest silently in the background without blocking startup.
 * - Compares both build number (versionCode) and semantic versionName.
 * - Downloads APK directly into app-private cache/updates (zero storage permissions).
 * - Hands off cleanly to Android's package installer via FileProvider.
 */
class AppUpdateManager(
    context: Context,
    private val scope: CoroutineScope
) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val checkClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val downloadClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val _state = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)
    val state: StateFlow<UpdateUiState> = _state.asStateFlow()

    private var downloadJob: Job? = null
    @Volatile private var activeCall: Call? = null
    private var waitingForInstallPermission = false
    private var hasCheckedThisSession = false

    fun checkForUpdatesSilently() {
        if (hasCheckedThisSession) return
        hasCheckedThisSession = true
        scope.launch {
            val update = withContext(Dispatchers.IO) { fetchLatestUpdateOrNull() } ?: return@launch
            if (_state.value is UpdateUiState.Idle) {
                _state.value = UpdateUiState.Available(update)
            }
        }
    }

    fun ignoreUpdate(update: AvailableUpdate) {
        prefs.edit().putString(KEY_IGNORED_TAG, update.tagName).apply()
        waitingForInstallPermission = false
        _state.value = UpdateUiState.Idle
    }

    fun dismiss() {
        cancelDownload()
        waitingForInstallPermission = false
        _state.value = UpdateUiState.Idle
    }

    fun cancelDownload() {
        activeCall?.cancel()
        activeCall = null
        downloadJob?.cancel()
        downloadJob = null
        cleanUpdatesDir(keepFile = null)
        val current = _state.value
        if (current is UpdateUiState.Downloading) {
            _state.value = UpdateUiState.Available(current.update)
        }
    }

    fun startDownload(update: AvailableUpdate) {
        if (downloadJob?.isActive == true) return
        if (!isAllowedDownloadUrl(update.downloadUrl)) {
            _state.value = UpdateUiState.Error(update)
            return
        }

        _state.value = UpdateUiState.Downloading(
            update = update,
            progress = 0f,
            downloadedBytes = 0L,
            totalBytes = update.sizeBytes
        )

        downloadJob = scope.launch {
            val apkFile = try {
                withContext(Dispatchers.IO) { downloadApkFile(update) }
            } catch (_: CancellationException) {
                return@launch
            } catch (_: Throwable) {
                null
            }

            if (apkFile == null || !apkFile.exists() || apkFile.length() < MIN_APK_BYTES) {
                cleanUpdatesDir(keepFile = null)
                _state.value = UpdateUiState.Error(update)
                return@launch
            }

            proceedToInstall(update, apkFile)
        }
    }

    fun openInstallPermissionSettings() {
        waitingForInstallPermission = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val intent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${appContext.packageName}")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                appContext.startActivity(intent)
            } catch (_: Throwable) {
                waitingForInstallPermission = false
            }
        }
    }

    fun onHostResume() {
        if (!waitingForInstallPermission) return
        val current = _state.value
        if (current is UpdateUiState.NeedsInstallPermission && canInstallPackages()) {
            waitingForInstallPermission = false
            launchInstaller(current.update, current.apkFile)
        }
    }

    fun triggerInstall(update: AvailableUpdate, apkFile: File) {
        proceedToInstall(update, apkFile)
    }

    private fun proceedToInstall(update: AvailableUpdate, apkFile: File) {
        if (!canInstallPackages()) {
            _state.value = UpdateUiState.NeedsInstallPermission(update, apkFile)
            return
        }
        launchInstaller(update, apkFile)
    }

    private fun canInstallPackages(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            appContext.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    private fun launchInstaller(update: AvailableUpdate, apkFile: File) {
        try {
            val contentUri = FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, APK_MIME_TYPE)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            _state.value = UpdateUiState.ReadyToInstall(update, apkFile)
            appContext.startActivity(installIntent)
        } catch (_: Throwable) {
            _state.value = UpdateUiState.Error(update, isInstallerError = true)
        }
    }

    private fun fetchLatestUpdateOrNull(): AvailableUpdate? {
        return try {
            val request = Request.Builder()
                .url(RELEASES_API_URL)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "ApexGarage-Android/${BuildConfig.VERSION_NAME}")
                .build()

            checkClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string() ?: return null
                val json = JSONObject(body)
                if (json.optBoolean("draft", false) || json.optBoolean("prerelease", false)) {
                    return null
                }

                val tagName = json.optString("tag_name").trim()
                if (tagName.isEmpty()) return null
                if (prefs.getString(KEY_IGNORED_TAG, null) == tagName) return null

                val (verName, buildNum) = parseTagVersion(tagName)
                if (!isNewerVersion(verName, buildNum)) return null

                val assets = json.optJSONArray("assets") ?: return null
                var apkName = ""
                var downloadUrl = ""
                var sizeBytes = 0L
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name")
                    val url = asset.optString("browser_download_url")
                    if (name.endsWith(".apk", ignoreCase = true) && isAllowedDownloadUrl(url)) {
                        apkName = name
                        downloadUrl = url
                        sizeBytes = asset.optLong("size", 0L)
                        break
                    }
                }
                if (downloadUrl.isEmpty()) return null

                val rawNotes = json.optString("body").trim()
                AvailableUpdate(
                    tagName = tagName,
                    versionName = verName,
                    buildNumber = buildNum,
                    releaseNotes = rawNotes.ifEmpty { "Melhorias gerais, desempenho e correções." },
                    apkName = apkName,
                    downloadUrl = downloadUrl,
                    sizeBytes = sizeBytes
                )
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun downloadApkFile(update: AvailableUpdate): File? {
        val dir = File(appContext.cacheDir, UPDATES_DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        cleanUpdatesDir(keepFile = null)

        val safeTag = update.tagName.replace(Regex("[^0-9A-Za-z._-]"), "_")
        val partFile = File(dir, "update-$safeTag.apk.part")
        val finalFile = File(dir, "update-$safeTag.apk")

        val request = Request.Builder()
            .url(update.downloadUrl)
            .header("User-Agent", "ApexGarage-Android/${BuildConfig.VERSION_NAME}")
            .build()

        val call = downloadClient.newCall(request)
        activeCall = call
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body ?: return null
                val total = body.contentLength().takeIf { it > 0L } ?: update.sizeBytes
                var downloaded = 0L
                var lastEmitMs = 0L
                val buffer = ByteArray(16 * 1024)

                body.byteStream().use { input ->
                    FileOutputStream(partFile).use { output ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read

                            val now = System.currentTimeMillis()
                            if (now - lastEmitMs >= 80L || (total > 0L && downloaded >= total)) {
                                lastEmitMs = now
                                val progress = if (total > 0L) {
                                    (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                                } else {
                                    0f
                                }
                                _state.value = UpdateUiState.Downloading(
                                    update = update,
                                    progress = progress,
                                    downloadedBytes = downloaded,
                                    totalBytes = total
                                )
                            }
                        }
                        output.flush()
                    }
                }
            }
            if (finalFile.exists()) finalFile.delete()
            return if (partFile.renameTo(finalFile)) finalFile else null
        } finally {
            activeCall = null
        }
    }

    private fun cleanUpdatesDir(keepFile: File?) {
        val dir = File(appContext.cacheDir, UPDATES_DIR_NAME)
        if (!dir.exists()) return
        dir.listFiles()?.forEach { file ->
            if (keepFile == null || file.absolutePath != keepFile.absolutePath) {
                runCatching { file.delete() }
            }
        }
    }

    private fun parseTagVersion(tag: String): Pair<String, Int> {
        val match = TAG_REGEX.find(tag) ?: return tag.removePrefix("v") to 0
        val version = match.groupValues.getOrNull(1).orEmpty().ifEmpty { "0.0.0" }
        val build = match.groupValues.getOrNull(2)?.toIntOrNull() ?: 0
        return version to build
    }

    private fun isNewerVersion(remoteVersion: String, remoteBuild: Int): Boolean {
        val localBuild = BuildConfig.VERSION_CODE
        val localVersion = BuildConfig.VERSION_NAME
        return if (remoteBuild > 0) {
            remoteBuild > localBuild ||
                (remoteBuild == localBuild && compareSemVer(remoteVersion, localVersion) > 0)
        } else {
            compareSemVer(remoteVersion, localVersion) > 0
        }
    }

    private fun compareSemVer(a: String, b: String): Int {
        val partsA = a.split('.').map { it.toIntOrNull() ?: 0 }
        val partsB = b.split('.').map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(partsA.size, partsB.size)
        for (i in 0 until maxLen) {
            val va = partsA.getOrElse(i) { 0 }
            val vb = partsB.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }

    private fun isAllowedDownloadUrl(url: String): Boolean {
        return try {
            val uri = Uri.parse(url)
            val host = uri.host?.lowercase().orEmpty()
            uri.scheme.equals("https", ignoreCase = true) && (
                host == "github.com" ||
                    host.endsWith(".github.com") ||
                    host.endsWith(".githubusercontent.com")
                )
        } catch (_: Throwable) {
            false
        }
    }

    private companion object {
        const val GITHUB_OWNER = "tecwagnerti-hub"
        const val GITHUB_REPO = "Combat-Road-2---Super"
        const val RELEASES_API_URL =
            "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"
        const val PREFS_NAME = "apex_updater"
        const val KEY_IGNORED_TAG = "ignored_tag"
        const val UPDATES_DIR_NAME = "updates"
        const val APK_MIME_TYPE = "application/vnd.android.package-archive"
        const val MIN_APK_BYTES = 100L * 1024L
        val TAG_REGEX = Regex(
            "^v?([0-9]+(?:\\.[0-9]+)*)(?:[-_.]?build[-_.]?([0-9]+))?",
            RegexOption.IGNORE_CASE
        )
    }
}
