package com.varun.obsidian.core.updater

import android.content.Context
import com.varun.obsidian.R
import com.varun.obsidian.core.utils.ObsidianLog
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UpdateBannerManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        private const val TAG = "UpdateBannerManager"
        private const val BANNER_FILE_NAME = "current_banner.png"
        private const val WEBP_BANNER_FILE_NAME = "current_banner.webp"
        internal const val MAX_UNCOMPRESSED_BANNER_BYTES = 900_000L
        private const val MAX_BANNER_DIMENSION_PX = 1440

        internal fun shouldSkipBannerRewrite(matchesHash: Boolean, cachedSizeBytes: Long): Boolean =
            matchesHash && cachedSizeBytes in 1L..MAX_UNCOMPRESSED_BANNER_BYTES

    }

    private val bannerDir = File(context.filesDir, "update_banner").apply { mkdirs() }
    val bannerFile = File(bannerDir, BANNER_FILE_NAME)
    private val webpBannerFile = File(bannerDir, WEBP_BANNER_FILE_NAME)

    private val _bannerFileFlow = MutableStateFlow<File?>(null)
    val bannerFileFlow: StateFlow<File?> = _bannerFileFlow.asStateFlow()

    private val _bannerTimestampFlow = MutableStateFlow<Long>(0L)
    val bannerTimestampFlow: StateFlow<Long> = _bannerTimestampFlow.asStateFlow()

    init {
        // Optimize the bundled/cached artwork during initialization when necessary
        if (!bannerFile.exists() && !webpBannerFile.exists()) {
            try {
                context.resources.openRawResource(R.drawable.update_banner_default).use { input ->
                    FileOutputStream(bannerFile).use { output ->
                        input.copyTo(output)
                    }
                }
            } catch (e: Exception) {
                ObsidianLog.w(TAG, "Pre-seeding default banner failed: ${ObsidianLog.describe(e)}")
            }
        }
        val cached = getCachedBannerFile()
        _bannerFileFlow.value = cached
        _bannerTimestampFlow.value = cached?.lastModified() ?: 0L
    }

    /**
     * Returns the cached banner file if it exists and is valid on disk.
     * This ensures zero-network offline loading on the Profile and Update screens.
     */
    fun getCachedBannerFile(): File? {
        if (webpBannerFile.exists() && webpBannerFile.length() > 0) return webpBannerFile
        return if (bannerFile.exists() && bannerFile.length() > 0) bannerFile else null
    }

    private fun optimizeExistingCachedBannerIfNeeded(): File? {
        val current = getCachedBannerFile() ?: return null
        if (current.length() <= MAX_UNCOMPRESSED_BANNER_BYTES) return current
        val optimized = optimizeOversizedBanner(current) ?: return current
        val target = if (optimized.extension.equals("webp", ignoreCase = true)) webpBannerFile else bannerFile
        if (!optimized.renameTo(target)) {
            optimized.copyTo(target, overwrite = true)
            optimized.delete()
        }
        if (target === webpBannerFile && bannerFile.exists()) bannerFile.delete()
        if (target === bannerFile && webpBannerFile.exists()) webpBannerFile.delete()
        val now = System.currentTimeMillis()
        target.setLastModified(now)
        _bannerTimestampFlow.value = now
        _bannerFileFlow.value = target
        return target
    }



    /**
     * Downloads the banner from the specified URL in the background.
     * Bypasses CDN caching with cache-busting timestamp queries and no-cache headers.
     * If content changed, deletes the old banner, replaces it, and notifies reactive state flows.
     */
    /**
     * Remote update-banner synchronization is disabled in this independent fork.
     * Keep the locally bundled/cached artwork available to the existing UI.
     */
    suspend fun syncBanner(targetUrl: String? = null): File? = getCachedBannerFile()

    private fun optimizeOversizedBanner(sourceFile: File): File? {
        if (sourceFile.length() <= MAX_UNCOMPRESSED_BANNER_BYTES) return null
        return runCatching {
            val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            android.graphics.BitmapFactory.decodeFile(sourceFile.absolutePath, bounds)
            val srcW = bounds.outWidth
            val srcH = bounds.outHeight
            if (srcW <= 0 || srcH <= 0) return@runCatching null

            var sampleSize = 1
            while (maxOf(srcW / sampleSize, srcH / sampleSize) > MAX_BANNER_DIMENSION_PX * 2) {
                sampleSize *= 2
            }
            val decodeOpts = android.graphics.BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = android.graphics.BitmapFactory.decodeFile(sourceFile.absolutePath, decodeOpts)
                ?: return@runCatching null
            val scaled = if (maxOf(decoded.width, decoded.height) > MAX_BANNER_DIMENSION_PX) {
                val scale = MAX_BANNER_DIMENSION_PX.toFloat() / maxOf(decoded.width, decoded.height)
                android.graphics.Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * scale).toInt().coerceAtLeast(1),
                    (decoded.height * scale).toInt().coerceAtLeast(1),
                    true,
                ).also { if (it !== decoded) decoded.recycle() }
            } else decoded

            val optimizedFile = File(bannerDir, "opt_${System.currentTimeMillis()}.webp")
            val format = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                android.graphics.Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                @Suppress("DEPRECATION")
                android.graphics.Bitmap.CompressFormat.WEBP
            }
            FileOutputStream(optimizedFile).use { out ->
                scaled.compress(format, 88, out)
            }
            scaled.recycle()
            if (optimizedFile.exists() && optimizedFile.length() in 1L until sourceFile.length()) {
                optimizedFile
            } else {
                optimizedFile.delete()
                null
            }
        }.getOrNull()
    }
}
