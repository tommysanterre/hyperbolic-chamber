package ca.tommysanterre.snackloop

import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.provider.Settings
import androidx.core.content.IntentCompat
import androidx.core.content.edit
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.security.MessageDigest
import java.util.Locale

internal const val ACTION_PACKAGE_INSTALL_RESULT =
    "ca.tommysanterre.snackloop.ACTION_PACKAGE_INSTALL_RESULT"

private const val UPDATES_DIR = "updates"
private const val PREFS_NAME = "app_update"
private const val KEY_PENDING_VERSION = "pending_install_version"
private const val KEY_PENDING_TIMESTAMP_MS = "pending_install_timestamp_ms"
private const val PENDING_INSTALL_TTL_MS = 10 * 60 * 1000L
private const val MAX_REDIRECTS = 5
private const val MAX_APK_BYTES = 200L * 1024L * 1024L
private const val DOWNLOAD_BUFFER_BYTES = 32 * 1024
private const val PROGRESS_UPDATE_INTERVAL_MS = 100L

sealed interface AppUpdateUiState {
    data object Idle : AppUpdateUiState
    data class Available(val update: AvailableUpdate) : AppUpdateUiState
    data class PermissionNeeded(
        val update: AvailableUpdate,
        val retryAfterSettings: Boolean = false
    ) : AppUpdateUiState
    data class Downloading(
        val update: AvailableUpdate,
        val downloadedBytes: Long,
        val totalBytes: Long?
    ) : AppUpdateUiState
    data class Staging(val update: AvailableUpdate) : AppUpdateUiState
    data class AwaitingConfirmation(
        val update: AvailableUpdate,
        val sessionId: Int
    ) : AppUpdateUiState
    data class Failed(
        val update: AvailableUpdate,
        val message: String,
        val offerLogExport: Boolean = false
    ) : AppUpdateUiState
}

sealed interface PackageInstallResult {
    val sessionId: Int

    data class PendingUserAction(
        override val sessionId: Int,
        val confirmIntent: Intent?
    ) : PackageInstallResult

    data class Success(override val sessionId: Int) : PackageInstallResult

    data class Cancelled(override val sessionId: Int) : PackageInstallResult

    data class Failure(
        override val sessionId: Int,
        val status: Int,
        val message: String
    ) : PackageInstallResult
}

internal fun canRequestPackageInstalls(context: Context): Boolean =
    context.packageManager.canRequestPackageInstalls()

internal fun unknownSourcesSettingsIntent(context: Context): Intent =
    Intent(
        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
        "package:${context.packageName}".toUri()
    )

internal fun markPendingInstallPermission(
    context: Context,
    version: String,
    nowMs: Long = System.currentTimeMillis()
) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
        putString(KEY_PENDING_VERSION, version)
        putLong(KEY_PENDING_TIMESTAMP_MS, nowMs)
    }
}

internal fun consumePendingInstallPermission(
    context: Context,
    version: String,
    nowMs: Long = System.currentTimeMillis()
): Boolean {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val savedVersion = prefs.getString(KEY_PENDING_VERSION, null)
    val savedAt = prefs.getLong(KEY_PENDING_TIMESTAMP_MS, 0L)
    if (savedVersion == null) return false
    prefs.edit {
        remove(KEY_PENDING_VERSION)
        remove(KEY_PENDING_TIMESTAMP_MS)
    }
    val ageMs = nowMs - savedAt
    return savedVersion == version && ageMs in 0..PENDING_INSTALL_TTL_MS
}

internal fun clearPendingInstallPermission(context: Context) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
        remove(KEY_PENDING_VERSION)
        remove(KEY_PENDING_TIMESTAMP_MS)
    }
}

internal fun cleanupCachedUpdateApks(context: Context, keepFileName: String? = null) {
    val dir = File(context.cacheDir, UPDATES_DIR)
    if (!dir.exists()) return
    dir.listFiles()?.forEach { file ->
        if (keepFileName == null || file.name != keepFileName) {
            file.delete()
        }
    }
}

internal fun cachedApkFileName(version: String): String {
    val safeVersion = version.replace(Regex("[^A-Za-z0-9._-]"), "_")
    return "Hyperbolic-Time-Chamber-$safeVersion.apk"
}

internal suspend fun downloadUpdateApk(
    context: Context,
    update: AvailableUpdate,
    onProgress: (downloadedBytes: Long, totalBytes: Long?) -> Unit
): File = withContext(Dispatchers.IO) {
    val apkUrl = update.apkUrl
        ?.takeIf(::isAllowedApkDownloadUrl)
        ?: throw IOException("No valid APK download link found for ${update.version}")

    val updatesDir = File(context.cacheDir, UPDATES_DIR).apply { mkdirs() }
    val targetName = cachedApkFileName(update.version)
    val targetFile = File(updatesDir, targetName)

    if (targetFile.isFile && isCachedApkVerified(targetFile, update)) {
        val length = targetFile.length()
        onProgress(length, length)
        return@withContext targetFile
    }

    cleanupCachedUpdateApks(context)
    val partFile = File(updatesDir, "$targetName.part")
    val connection = openValidatedDownloadConnection(apkUrl)
    try {
        val totalBytes = connection.contentLengthLong.takeIf { it > 0L } ?: update.apkSizeBytes
        if (totalBytes != null && totalBytes > MAX_APK_BYTES) {
            throw IOException("Update file exceeds expected size limit")
        }
        val digest = MessageDigest.getInstance("SHA-256")
        var downloaded = 0L
        var lastReportedMs = 0L
        onProgress(0L, totalBytes)

        connection.inputStream.use { input ->
            FileOutputStream(partFile).use { output ->
                val buffer = ByteArray(DOWNLOAD_BUFFER_BYTES)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val read = input.read(buffer)
                    if (read == -1) break
                    downloaded += read
                    if (downloaded > MAX_APK_BYTES) {
                        throw IOException("Update file exceeds expected size limit")
                    }
                    output.write(buffer, 0, read)
                    digest.update(buffer, 0, read)
                    val now = System.currentTimeMillis()
                    if (now - lastReportedMs >= PROGRESS_UPDATE_INTERVAL_MS) {
                        lastReportedMs = now
                        onProgress(downloaded, totalBytes)
                    }
                }
                output.fd.sync()
            }
        }
        onProgress(downloaded, totalBytes ?: downloaded)

        if (downloaded <= 0L) {
            throw IOException("Downloaded update was empty")
        }
        if (update.apkSizeBytes != null && downloaded != update.apkSizeBytes) {
            throw IOException("Downloaded update was incomplete")
        }
        val expectedSha256 = update.apkSha256
        if (expectedSha256 != null) {
            val actualSha256 = bytesToHex(digest.digest())
            if (!actualSha256.equals(expectedSha256, ignoreCase = true)) {
                throw IOException("Downloaded update failed checksum verification")
            }
        }

        if (targetFile.exists() && !targetFile.delete()) {
            throw IOException("Couldn't replace cached update file")
        }
        if (!partFile.renameTo(targetFile)) {
            throw IOException("Couldn't finalize downloaded update")
        }
        targetFile
    } catch (error: Throwable) {
        partFile.delete()
        throw error
    } finally {
        connection.disconnect()
    }
}

private fun isCachedApkVerified(file: File, update: AvailableUpdate): Boolean {
    val expectedSha256 = update.apkSha256 ?: return false
    if (update.apkSizeBytes != null && file.length() != update.apkSizeBytes) return false
    val actualSha256 = runCatching { sha256File(file) }.getOrNull() ?: return false
    return actualSha256.equals(expectedSha256, ignoreCase = true)
}

private fun openValidatedDownloadConnection(initialUrl: String): HttpURLConnection {
    var currentUrl = initialUrl
    repeat(MAX_REDIRECTS + 1) { attempt ->
        val connection = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = false
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("User-Agent", UPDATE_USER_AGENT)
            setRequestProperty("Accept", "application/octet-stream")
        }
        val code = connection.responseCode
        when (code) {
            HttpURLConnection.HTTP_OK -> return connection
            HttpURLConnection.HTTP_MOVED_PERM,
            HttpURLConnection.HTTP_MOVED_TEMP,
            HttpURLConnection.HTTP_SEE_OTHER,
            307,
            308 -> {
                val location = connection.getHeaderField("Location")
                connection.disconnect()
                if (location.isNullOrBlank() || attempt >= MAX_REDIRECTS) {
                    throw IOException("Too many redirects while downloading update")
                }
                val resolved = runCatching { URI(currentUrl).resolve(location).toString() }
                    .getOrNull()
                    ?: throw IOException("Invalid download redirect URL")
                if (!isAllowedRedirectUrl(resolved)) {
                    throw IOException("Blocked untrusted download redirect")
                }
                currentUrl = resolved
            }
            else -> {
                connection.disconnect()
                throw IOException("Download failed with HTTP $code")
            }
        }
    }
    throw IOException("Too many redirects while downloading update")
}

internal suspend fun commitPackageInstall(context: Context, apkFile: File): Int =
    withContext(Dispatchers.IO) {
        if (!canRequestPackageInstalls(context)) {
            throw SecurityException("Install permission not granted")
        }
        val packageInstaller = context.packageManager.packageInstaller
        packageInstaller.mySessions.forEach { info ->
            runCatching { packageInstaller.abandonSession(info.sessionId) }
        }

        val params = PackageInstaller.SessionParams(
            PackageInstaller.SessionParams.MODE_FULL_INSTALL
        ).apply {
            setAppPackageName(context.packageName)
            setSize(apkFile.length())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                setPackageSource(PackageInstaller.PACKAGE_SOURCE_DOWNLOADED_FILE)
            }
        }

        val sessionId = packageInstaller.createSession(params)
        var committed = false
        val session = packageInstaller.openSession(sessionId)
        try {
            FileInputStream(apkFile).use { input ->
                session.openWrite("base.apk", 0L, apkFile.length()).use { output ->
                    val buffer = ByteArray(DOWNLOAD_BUFFER_BYTES)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                    }
                    session.fsync(output)
                }
            }

            val callbackIntent = Intent(context, MainActivity::class.java).apply {
                action = ACTION_PACKAGE_INSTALL_RESULT
                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            val pendingIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
                    ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_ALWAYS
                } else {
                    @Suppress("DEPRECATION")
                    ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                }
                val options = ActivityOptions.makeBasic()
                    .setPendingIntentCreatorBackgroundActivityStartMode(mode)
                    .toBundle()
                PendingIntent.getActivity(context, sessionId, callbackIntent, pendingFlags, options)
            } else {
                PendingIntent.getActivity(context, sessionId, callbackIntent, pendingFlags)
            }

            session.commit(pendingIntent.intentSender)
            committed = true
            sessionId
        } catch (error: Throwable) {
            if (!committed) {
                runCatching { session.abandon() }
            }
            throw error
        } finally {
            session.close()
        }
    }

internal fun abandonInstallSession(context: Context, sessionId: Int) {
    runCatching {
        context.packageManager.packageInstaller.abandonSession(sessionId)
    }
}

internal fun parsePackageInstallResult(intent: Intent?): PackageInstallResult? {
    if (intent?.action != ACTION_PACKAGE_INSTALL_RESULT) return null
    val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, Int.MIN_VALUE)
    if (status == Int.MIN_VALUE) return null
    val sessionId = intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1)
    return when (status) {
        PackageInstaller.STATUS_PENDING_USER_ACTION -> {
            val confirmIntent = IntentCompat.getParcelableExtra(
                intent,
                Intent.EXTRA_INTENT,
                Intent::class.java
            )
            PackageInstallResult.PendingUserAction(sessionId, confirmIntent)
        }
        PackageInstaller.STATUS_SUCCESS -> PackageInstallResult.Success(sessionId)
        PackageInstaller.STATUS_FAILURE_ABORTED -> PackageInstallResult.Cancelled(sessionId)
        else -> {
            val statusMessage = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
            PackageInstallResult.Failure(
                sessionId = sessionId,
                status = status,
                message = formatInstallFailureMessage(status, statusMessage)
            )
        }
    }
}

internal fun formatInstallFailureMessage(status: Int, statusMessage: String? = null): String =
    when (status) {
        PackageInstaller.STATUS_FAILURE_CONFLICT ->
            "Update conflicts with the installed app (different signing key). Export your log before uninstalling so you don't lose your history."
        PackageInstaller.STATUS_FAILURE_STORAGE ->
            "Not enough free storage space to install the update."
        PackageInstaller.STATUS_FAILURE_INCOMPATIBLE ->
            "This update isn't compatible with your device."
        PackageInstaller.STATUS_FAILURE_INVALID ->
            "The downloaded update package was invalid."
        PackageInstaller.STATUS_FAILURE_BLOCKED ->
            "Installation was blocked by Android."
        else -> {
            val detail = statusMessage?.trim()?.takeIf { it.isNotEmpty() }
            if (detail != null && detail.length <= 100) {
                "Couldn't install the update ($detail)."
            } else {
                "Couldn't install the update."
            }
        }
    }

internal fun formatDownloadFailureMessage(error: Throwable): String =
    when (error) {
        is SecurityException -> "Allow \"Install unknown apps\" to update from inside the app."
        is IOException -> error.message?.takeIf { it.isNotBlank() }
            ?: "Couldn't download the update. Check your connection and try again."
        else -> "Couldn't prepare the update. Try again or open the release page."
    }

internal fun formatBytes(bytes: Long): String {
    if (bytes < 0L) return "0 B"
    val mb = 1024.0 * 1024.0
    val kb = 1024.0
    return when {
        bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
        bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
        else -> "$bytes B"
    }
}

internal fun sha256File(file: File): String {
    val digest = MessageDigest.getInstance("SHA-256")
    FileInputStream(file).use { input ->
        val buffer = ByteArray(DOWNLOAD_BUFFER_BYTES)
        while (true) {
            val read = input.read(buffer)
            if (read == -1) break
            digest.update(buffer, 0, read)
        }
    }
    return bytesToHex(digest.digest())
}

internal fun bytesToHex(bytes: ByteArray): String {
    val chars = CharArray(bytes.size * 2)
    val hexDigits = "0123456789abcdef"
    for (i in bytes.indices) {
        val v = bytes[i].toInt() and 0xFF
        chars[i * 2] = hexDigits[v ushr 4]
        chars[i * 2 + 1] = hexDigits[v and 0x0F]
    }
    return String(chars)
}
