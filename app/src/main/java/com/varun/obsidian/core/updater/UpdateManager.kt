package com.varun.obsidian.core.updater

import android.content.Context
import com.google.gson.Gson
import com.varun.obsidian.core.utils.ObsidianLog
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

data class ChangelogItem(
    val title: String,
    val description: String? = null
)

internal fun Gson.parseUpdateInfo(json: String): UpdateInfo {
    // Gson may bypass Kotlin constructor defaults for missing or null JSON fields.
    val info = requireNotNull(fromJson(json, UpdateInfo::class.java))
    require(info.versionCode > 0 && !info.versionName.isNullOrBlank() && !info.downloadUrl.isNullOrBlank())
    return info.copy(
        releaseNotes = info.releaseNotes.orEmpty(),
        changelog = info.changelog?.filterNotNull()?.filter { !it.title.isNullOrBlank() }
    )
}

data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val releaseNotes: String? = "",
    val downloadUrl: String,
    val sha256: String? = null,
    val bannerUrl: String? = null,
    val size: String? = null,
    val releaseDate: String? = null,
    val changelog: List<ChangelogItem>? = null,
    val additionalNotes: String? = null
)

fun parseReleaseNotesToChangelog(notes: String?): List<ChangelogItem> {
    if (notes.isNullOrBlank()) return emptyList()
    val lines = notes.lines().map { it.trim() }.filter { it.isNotEmpty() }
    val items = mutableListOf<ChangelogItem>()

    var currentTitle: String? = null
    val currentDesc = StringBuilder()

    fun flush() {
        if (currentTitle != null) {
            items.add(ChangelogItem(currentTitle!!, currentDesc.toString().trim().ifEmpty { null }))
            currentDesc.clear()
            currentTitle = null
        }
    }

    for (line in lines) {
        if (line.startsWith("#")) {
            flush()
            currentTitle = line.trimStart('#').trim()
        } else if (line.contains(":") && (line.startsWith("•") || line.startsWith("-") || !line.contains("\n"))) {
            flush()
            val colonIdx = line.indexOf(":")
            val titlePart = line.substring(0, colonIdx).removePrefix("•").removePrefix("-").trim()
            val descPart = line.substring(colonIdx + 1).trim()
            items.add(ChangelogItem(titlePart, descPart.ifEmpty { null }))
        } else if (line.startsWith("•") || line.startsWith("-")) {
            flush()
            currentTitle = line.removePrefix("•").removePrefix("-").trim()
        } else {
            if (currentTitle != null) {
                if (currentDesc.isNotEmpty()) currentDesc.append("\n")
                currentDesc.append(line)
            } else {
                if (line.contains(":")) {
                    val colonIdx = line.indexOf(":")
                    val titlePart = line.substring(0, colonIdx).trim()
                    val descPart = line.substring(colonIdx + 1).trim()
                    items.add(ChangelogItem(titlePart, descPart.ifEmpty { null }))
                } else {
                    items.add(ChangelogItem(line, null))
                }
            }
        }
    }
    flush()
    return items
}

sealed class UpdateState {
    object Idle : UpdateState()
    data class UpdateAvailable(val info: UpdateInfo) : UpdateState()
    data class Downloading(val progress: Float) : UpdateState() // 0.0 to 1.0
    data class Downloaded(val info: UpdateInfo, val file: File) : UpdateState()
    data class Error(val message: String) : UpdateState()
}

sealed class CheckResult {
    object UpToDate : CheckResult()
    data class UpdateFound(val info: UpdateInfo) : CheckResult()
    data class Error(val message: String) : CheckResult()
}

@Singleton
class UpdateManager @Inject constructor(
    @ApplicationContext private val context: Context,
    val bannerManager: UpdateBannerManager
) {
    companion object {
        private const val PREFS_NAME = "obsidian_updater_prefs"
        private const val KEY_CACHED_UPDATE_INFO = "cached_update_info_json"
        private const val KEY_DOWNLOADED_APK_VERSION_CODE = "downloaded_apk_version_code"
        private const val KEY_DOWNLOADED_APK_SHA256 = "downloaded_apk_sha256"
    }

    private val gson = Gson()
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _updateState = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val updateState: StateFlow<UpdateState> = _updateState.asStateFlow()

    private val _latestInfo = MutableStateFlow<UpdateInfo?>(null)
    val latestInfo: StateFlow<UpdateInfo?> = _latestInfo.asStateFlow()

    private val _isChecking = MutableStateFlow(false)
    val isChecking: StateFlow<Boolean> = _isChecking.asStateFlow()

    fun getDownloadedApkFile(): File {
        // Internal storage: other apps must not be able to swap the APK after it is verified.
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        return File(updatesDir, "update.apk")
    }

    fun isDownloadedApkReady(targetVersionCode: Int, expectedSha: String? = null): Boolean {
        val apkFile = getDownloadedApkFile()
        if (!apkFile.exists() || apkFile.length() <= 0) return false
        val recordedCode = prefs.getInt(KEY_DOWNLOADED_APK_VERSION_CODE, -1)
        if (recordedCode != targetVersionCode) return false
        val requiredSha = UpdateVerification.normalizeSha256(expectedSha) ?: return false
        val actualSha = sha256OfFile(apkFile) ?: return false
        if (actualSha != requiredSha) {
            apkFile.delete()
            return false
        }
        return true
    }

    fun cleanupInstalledApk(currentVersionCode: Int) {
        try {
            // Older versions staged the APK in external cache.
            context.externalCacheDir?.let { File(it, "update.apk").delete() }
            val downloadedCode = prefs.getInt(KEY_DOWNLOADED_APK_VERSION_CODE, -1)
            if (downloadedCode != -1 && currentVersionCode >= downloadedCode) {
                val apkFile = getDownloadedApkFile()
                if (apkFile.exists()) {
                    apkFile.delete()
                    ObsidianLog.d("UpdateManager", "Cleaned up downloaded update.apk for installed version $currentVersionCode")
                }
                prefs.edit()
                    .remove(KEY_DOWNLOADED_APK_VERSION_CODE)
                    .remove(KEY_DOWNLOADED_APK_SHA256)
                    .apply()
            }
        } catch (e: Exception) {
            ObsidianLog.w("UpdateManager", "Failed to clean up installed APK: ${e.message}")
        }
    }

    init {
        // Discard any cached metadata/APK left by the upstream updater.
        try {
            prefs.edit()
                .remove(KEY_CACHED_UPDATE_INFO)
                .remove(KEY_DOWNLOADED_APK_VERSION_CODE)
                .remove(KEY_DOWNLOADED_APK_SHA256)
                .apply()
            getDownloadedApkFile().delete()
            _latestInfo.value = null
            _updateState.value = UpdateState.Idle
        } catch (_: Exception) {
            // A stale updater cache must never block application startup.
        }
    }

    fun resetState() {
        _updateState.value = UpdateState.Idle
    }

    /**
     * Upstream update checks are intentionally disabled in this independent fork.
     * Future releases will be distributed and announced by this project's maintainer.
     */
    suspend fun checkForUpdates(
        currentVersionCode: Int,
        postNotificationOnFound: Boolean = true
    ): CheckResult {
        _isChecking.value = false
        _updateState.value = UpdateState.Error(
            "Updates are managed independently by the developer."
        )
        return CheckResult.Error("Updates are managed independently by the developer.")
    }

    /** Upstream APK downloads are disabled; this app never installs upstream releases. */
    suspend fun downloadAndInstallUpdate(updateInfo: UpdateInfo) {
        _updateState.value = UpdateState.Error(
            "Automatic downloads are disabled. Install releases published by this project's maintainer."
        )
    }

    fun installDownloadedApk() {
        _updateState.value = UpdateState.Error(
            "Automatic APK installation is disabled in this independent fork."
        )
    }

    private fun signerDigests(info: android.content.pm.PackageInfo): Set<String> {
        @Suppress("DEPRECATION")
        val signatures = info.signatures ?: return emptySet()
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        return signatures.mapNotNull { signature ->
            signature?.let { digest.digest(it.toByteArray()).joinToString("") { b -> "%02x".format(b) } }
        }.toSet()
    }

    private fun sha256OfFile(file: File): String? {
        return try {
            val digest = java.security.MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(64 * 1024)
                var read: Int
                while (input.read(buffer).also { read = it } != -1) {
                    digest.update(buffer, 0, read)
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        } catch (e: Exception) {
            ObsidianLog.w("UpdateManager", "Checksum computation failed: ${ObsidianLog.describe(e)}")
            null
        }
    }

    /** Direct APK installation is disabled for upstream and cached update packages. */
    fun installApk(apkFile: File) {
        _updateState.value = UpdateState.Error(
            "Automatic APK installation is disabled in this independent fork."
        )
    }

    // Upstream update notifications are intentionally disabled.

}
