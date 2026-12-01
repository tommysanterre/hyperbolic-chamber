package ca.tommysanterre.snackloop

import android.content.Context
import android.content.pm.PackageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

private const val RELEASES_API_URL =
    "https://api.github.com/repos/tommysanterre/hyperbolic-chamber/releases/latest"
internal const val UPDATE_USER_AGENT = "Hyperbolic-Time-Chamber"

private val ALLOWED_RELEASE_URL_PREFIXES = listOf(
    "https://github.com/tommysanterre/hyperbolic-chamber/releases/tag/",
    "https://github.com/tommysanterre/hyperbolic-time-chamber/releases/tag/"
)

private val ALLOWED_APK_DOWNLOAD_PREFIXES = listOf(
    "https://github.com/tommysanterre/hyperbolic-chamber/releases/download/",
    "https://github.com/tommysanterre/hyperbolic-time-chamber/releases/download/"
)

private val SHA256_HEX_REGEX = Regex("^[0-9a-f]{64}$")

data class AvailableUpdate(
    val version: String,
    val releaseUrl: String,
    val apkUrl: String? = null,
    val apkSizeBytes: Long? = null,
    val apkSha256: String? = null
) {
    val canInstallInApp: Boolean get() = apkUrl != null
}

internal data class ReleaseAsset(
    val name: String,
    val downloadUrl: String,
    val sizeBytes: Long?,
    val digest: String?
)

internal fun installedVersionName(context: Context): String? =
    try {
        @Suppress("DEPRECATION")
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }

suspend fun checkForUpdate(context: Context): AvailableUpdate? = withContext(Dispatchers.IO) {
    try {
        val installedVersion = installedVersionName(context) ?: return@withContext null
        val connection = (URL(RELEASES_API_URL).openConnection() as HttpURLConnection).apply {
            connectTimeout = 5_000
            readTimeout = 5_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", UPDATE_USER_AGENT)
        }
        try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return@withContext null
            val release = connection.inputStream.bufferedReader().use { JSONObject(it.readText()) }
            val version = release.optString("tag_name")
            val releaseUrl = release.optString("html_url")
            val assets = parseReleaseAssets(release.optJSONArray("assets"))
            buildAvailableUpdate(
                version = version,
                releaseUrl = releaseUrl,
                assets = assets,
                installedVersion = installedVersion
            )
        } finally {
            connection.disconnect()
        }
    } catch (_: IOException) {
        null
    } catch (_: JSONException) {
        null
    }
}

private fun parseReleaseAssets(array: JSONArray?): List<ReleaseAsset> {
    if (array == null) return emptyList()
    val assets = mutableListOf<ReleaseAsset>()
    for (i in 0 until array.length()) {
        val item = array.optJSONObject(i) ?: continue
        val name = item.optString("name")
        val downloadUrl = item.optString("browser_download_url")
        val size = item.optLong("size", -1L).takeIf { it > 0L }
        val digest = item.optString("digest").takeIf { it.isNotBlank() }
        if (name.isNotBlank() && downloadUrl.isNotBlank()) {
            assets += ReleaseAsset(
                name = name,
                downloadUrl = downloadUrl,
                sizeBytes = size,
                digest = digest
            )
        }
    }
    return assets
}

internal fun buildAvailableUpdate(
    version: String,
    releaseUrl: String,
    assets: List<ReleaseAsset>,
    installedVersion: String
): AvailableUpdate? {
    if (!isNewerVersion(version, installedVersion)) return null
    if (!isAllowedReleaseUrl(releaseUrl)) return null
    val apkAsset = selectApkAsset(version, assets)
    return AvailableUpdate(
        version = version,
        releaseUrl = releaseUrl,
        apkUrl = apkAsset?.downloadUrl,
        apkSizeBytes = apkAsset?.sizeBytes,
        apkSha256 = apkAsset?.let { parseSha256Digest(it.digest) }
    )
}

internal fun selectApkAsset(version: String, assets: List<ReleaseAsset>): ReleaseAsset? {
    val validApks = assets.filter { asset ->
        asset.name.endsWith(".apk", ignoreCase = true) &&
            isAllowedApkDownloadUrl(asset.downloadUrl)
    }
    if (validApks.isEmpty()) return null
    val expectedName = "Hyperbolic-Time-Chamber-$version.apk"
    return validApks.firstOrNull { it.name.equals(expectedName, ignoreCase = true) }
        ?: validApks.first()
}

internal fun isAllowedReleaseUrl(url: String): Boolean =
    ALLOWED_RELEASE_URL_PREFIXES.any { url.startsWith(it) }

internal fun isAllowedApkDownloadUrl(url: String): Boolean {
    if (ALLOWED_APK_DOWNLOAD_PREFIXES.none { url.startsWith(it) }) return false
    val path = runCatching { URI(url).path }.getOrNull() ?: return false
    return path.endsWith(".apk", ignoreCase = true)
}

internal fun isAllowedRedirectUrl(url: String): Boolean {
    val uri = runCatching { URI(url) }.getOrNull() ?: return false
    if (!uri.scheme.equals("https", ignoreCase = true)) return false
    val host = uri.host?.lowercase() ?: return false
    return host == "github.com" || host.endsWith(".githubusercontent.com")
}

internal fun parseSha256Digest(digest: String?): String? {
    val value = digest?.trim() ?: return null
    if (!value.startsWith("sha256:", ignoreCase = true)) return null
    val hex = value.substringAfter(':').trim().lowercase()
    return hex.takeIf { SHA256_HEX_REGEX.matches(it) }
}

internal fun isNewerVersion(latest: String, installed: String): Boolean {
    val latestParts = parseVersion(latest) ?: return false
    val installedParts = parseVersion(installed) ?: return false
    for (index in latestParts.indices) {
        if (latestParts[index] != installedParts[index]) {
            return latestParts[index] > installedParts[index]
        }
    }
    return false
}

private fun parseVersion(value: String): List<Long>? {
    val parts = value.removePrefix("v").split('.')
    if (parts.size != 3) return null
    return parts.map { it.toLongOrNull() ?: return null }
}
