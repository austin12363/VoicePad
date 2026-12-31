package com.voicepad.app.update

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.voicepad.app.BuildConfig
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request

data class ReleaseInfo(
    val tagName: String,
    val versionName: String,
    val title: String,
    val bodyMarkdown: String,
    val publishedAt: String,
    val htmlUrl: String,
    val isPreRelease: Boolean,
    val apkAssetName: String?,
    val apkDownloadUrl: String?,
    val apkSizeBytes: Long,
    val apkSha256: String?,
)

sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data class UpToDate(val currentVersion: String) : UpdateUiState
    data class UpdateAvailable(val release: ReleaseInfo) : UpdateUiState
    data class Downloading(
        val release: ReleaseInfo,
        val downloadedBytes: Long,
        val totalBytes: Long,
    ) : UpdateUiState
    data class Verifying(val release: ReleaseInfo) : UpdateUiState
    data class ReadyToInstall(
        val release: ReleaseInfo,
        val apkFile: File,
    ) : UpdateUiState
    data class Error(val message: String) : UpdateUiState
}

/**
 * Checks GitHub Releases for newer VoicePad APKs, retrieves changelogs,
 * downloads updates into `cacheDir/updates/`, verifies SHA-256 checksums,
 * and launches the Android package installer via [FileProvider].
 */
class AppUpdateManager(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val json = Json { ignoreUnknownKeys = true }
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val updatesDir: File
        get() = File(appContext.cacheDir, UPDATES_DIR_NAME)

    suspend fun fetchReleases(): Result<List<ReleaseInfo>> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "https://api.github.com/repos/${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO}/releases?per_page=10"
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "VoicePad/${BuildConfig.VERSION_NAME}")
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("GitHub returned HTTP ${response.code}")
                }
                val body = response.body.string()
                val dtoList = json.decodeFromString<List<GitHubReleaseDto>>(body)
                dtoList
                    .filterNot { it.draft }
                    .map { dto ->
                        val apkAsset = dto.assets.firstOrNull { asset ->
                            asset.name.endsWith(".apk", ignoreCase = true)
                        }
                        val normalizedSha = apkAsset?.digest
                            ?.removePrefix("sha256:")
                            ?.trim()
                            ?.lowercase()
                            ?.takeIf { it.length == 64 }
                        ReleaseInfo(
                            tagName = dto.tagName,
                            versionName = dto.tagName.removePrefix("v").removePrefix("V"),
                            title = dto.name?.takeIf { it.isNotBlank() } ?: dto.tagName,
                            bodyMarkdown = dto.body.orEmpty().trim(),
                            publishedAt = dto.publishedAt.orEmpty(),
                            htmlUrl = dto.htmlUrl.orEmpty(),
                            isPreRelease = dto.prerelease,
                            apkAssetName = apkAsset?.name,
                            apkDownloadUrl = apkAsset?.browserDownloadUrl,
                            apkSizeBytes = apkAsset?.size ?: 0L,
                            apkSha256 = normalizedSha,
                        )
                    }
            }
        }
    }

    suspend fun downloadApk(
        release: ReleaseInfo,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val assetName = release.apkAssetName
                ?: throw IOException("Release ${release.tagName} does not include an APK asset.")
            val downloadUrl = release.apkDownloadUrl
                ?: throw IOException("Release ${release.tagName} is missing an APK download URL.")

            val dir = updatesDir
            if (!dir.exists() && !dir.mkdirs()) {
                throw IOException("Unable to create update cache directory.")
            }
            cleanupOldApks(keepFileName = assetName)

            val targetFile = File(dir, assetName)
            val partFile = File(dir, "$assetName.part")
            if (partFile.exists()) partFile.delete()

            val request = Request.Builder()
                .url(downloadUrl)
                .header("User-Agent", "VoicePad/${BuildConfig.VERSION_NAME}")
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("Download failed (HTTP ${response.code}).")
                }
                val body = response.body
                val totalBytes = if (body.contentLength() > 0L) body.contentLength() else release.apkSizeBytes
                var downloaded = 0L

                body.byteStream().use { input ->
                    FileOutputStream(partFile).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var lastEmitMs = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            val now = System.currentTimeMillis()
                            if (now - lastEmitMs >= 100L || (totalBytes > 0L && downloaded >= totalBytes)) {
                                lastEmitMs = now
                                onProgress(downloaded, totalBytes.coerceAtLeast(downloaded))
                            }
                        }
                        output.flush()
                    }
                }
            }

            if (release.apkSizeBytes > 0L && partFile.length() != release.apkSizeBytes) {
                partFile.delete()
                throw IOException("Downloaded APK size mismatch. Please retry.")
            }

            val expectedSha = release.apkSha256
            if (!expectedSha.isNullOrBlank()) {
                val actualSha = computeSha256(partFile)
                if (!actualSha.equals(expectedSha, ignoreCase = true)) {
                    partFile.delete()
                    throw IOException("APK checksum verification failed. Please retry.")
                }
            }

            if (targetFile.exists()) targetFile.delete()
            if (!partFile.renameTo(targetFile)) {
                partFile.copyTo(targetFile, overwrite = true)
                partFile.delete()
            }
            targetFile
        }
    }

    fun canRequestPackageInstalls(): Boolean =
        appContext.packageManager.canRequestPackageInstalls()

    fun createInstallIntent(apkFile: File): Intent {
        val uri = FileProvider.getUriForFile(
            appContext,
            "${BuildConfig.APPLICATION_ID}.fileprovider",
            apkFile,
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, APK_MIME_TYPE)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    private fun cleanupOldApks(keepFileName: String) {
        updatesDir.listFiles()?.forEach { file ->
            if (file.name != keepFileName) {
                runCatching { file.delete() }
            }
        }
    }

    private fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered(64 * 1024).use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    @Serializable
    private data class GitHubReleaseDto(
        @SerialName("tag_name") val tagName: String,
        val name: String? = null,
        val body: String? = null,
        val draft: Boolean = false,
        val prerelease: Boolean = false,
        @SerialName("published_at") val publishedAt: String? = null,
        @SerialName("html_url") val htmlUrl: String? = null,
        val assets: List<GitHubAssetDto> = emptyList(),
    )

    @Serializable
    private data class GitHubAssetDto(
        val name: String,
        val size: Long = 0L,
        val digest: String? = null,
        @SerialName("browser_download_url") val browserDownloadUrl: String,
    )

    companion object {
        private const val UPDATES_DIR_NAME = "updates"
        private const val APK_MIME_TYPE = "application/vnd.android.package-archive"
    }
}
