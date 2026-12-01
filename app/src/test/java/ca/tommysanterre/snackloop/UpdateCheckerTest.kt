package ca.tommysanterre.snackloop

import android.content.pm.PackageInstaller
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class UpdateCheckerTest {
    @Test
    fun `prompts only for a newer release`() {
        assertTrue(isNewerVersion("v0.3.6", "0.3.5"))
        assertTrue(isNewerVersion("v0.3.10", "0.3.9"))
        assertFalse(isNewerVersion("v0.3.5", "0.3.5"))
        assertFalse(isNewerVersion("v0.3.4", "0.3.5"))
    }

    @Test
    fun `ignores malformed versions`() {
        assertFalse(isNewerVersion("latest", "0.3.5"))
        assertFalse(isNewerVersion("v0.3.6", "unknown"))
    }

    @Test
    fun `builds available update with matching apk asset and sha256 digest`() {
        val digestHex = "929195ccb06ee0d1df0220d69fa7a95d33c71ab7ebb15d380ab4ca463066b462"
        val update = buildAvailableUpdate(
            version = "v0.3.28",
            releaseUrl = "https://github.com/tommysanterre/hyperbolic-chamber/releases/tag/v0.3.28",
            assets = listOf(
                ReleaseAsset(
                    name = "notes.txt",
                    downloadUrl = "https://github.com/tommysanterre/hyperbolic-chamber/releases/download/v0.3.28/notes.txt",
                    sizeBytes = 128L,
                    digest = null
                ),
                ReleaseAsset(
                    name = "Hyperbolic-Time-Chamber-v0.3.28.apk",
                    downloadUrl = "https://github.com/tommysanterre/hyperbolic-chamber/releases/download/v0.3.28/Hyperbolic-Time-Chamber-v0.3.28.apk",
                    sizeBytes = 13_755_073L,
                    digest = "sha256:$digestHex"
                )
            ),
            installedVersion = "0.3.27"
        )

        assertNotNull(update)
        assertTrue(update!!.canInstallInApp)
        assertEquals("v0.3.28", update.version)
        assertEquals(
            "https://github.com/tommysanterre/hyperbolic-chamber/releases/download/v0.3.28/Hyperbolic-Time-Chamber-v0.3.28.apk",
            update.apkUrl
        )
        assertEquals(13_755_073L, update.apkSizeBytes)
        assertEquals(digestHex, update.apkSha256)
    }

    @Test
    fun `falls back to release page when no trusted apk asset is present`() {
        val update = buildAvailableUpdate(
            version = "v0.3.28",
            releaseUrl = "https://github.com/tommysanterre/hyperbolic-chamber/releases/tag/v0.3.28",
            assets = listOf(
                ReleaseAsset(
                    name = "Hyperbolic-Time-Chamber-v0.3.28.apk",
                    downloadUrl = "https://evil.example.com/Hyperbolic-Time-Chamber-v0.3.28.apk",
                    sizeBytes = 1000L,
                    digest = null
                )
            ),
            installedVersion = "0.3.27"
        )

        assertNotNull(update)
        assertFalse(update!!.canInstallInApp)
        assertNull(update.apkUrl)
    }

    @Test
    fun `prefers exact versioned apk asset over other apks`() {
        val selected = selectApkAsset(
            version = "v0.4.0",
            assets = listOf(
                ReleaseAsset(
                    name = "other-debug.apk",
                    downloadUrl = "https://github.com/tommysanterre/hyperbolic-chamber/releases/download/v0.4.0/other-debug.apk",
                    sizeBytes = 100L,
                    digest = null
                ),
                ReleaseAsset(
                    name = "Hyperbolic-Time-Chamber-v0.4.0.apk",
                    downloadUrl = "https://github.com/tommysanterre/hyperbolic-chamber/releases/download/v0.4.0/Hyperbolic-Time-Chamber-v0.4.0.apk",
                    sizeBytes = 200L,
                    digest = null
                )
            )
        )

        assertEquals("Hyperbolic-Time-Chamber-v0.4.0.apk", selected?.name)
    }

    @Test
    fun `validates download and redirect urls strictly`() {
        assertTrue(
            isAllowedApkDownloadUrl(
                "https://github.com/tommysanterre/hyperbolic-chamber/releases/download/v0.3.28/Hyperbolic-Time-Chamber-v0.3.28.apk"
            )
        )
        assertFalse(
            isAllowedApkDownloadUrl(
                "http://github.com/tommysanterre/hyperbolic-chamber/releases/download/v0.3.28/Hyperbolic-Time-Chamber-v0.3.28.apk"
            )
        )
        assertFalse(
            isAllowedApkDownloadUrl(
                "https://github.com/tommysanterre/hyperbolic-chamber/releases/download/v0.3.28/notes.txt"
            )
        )
        assertFalse(
            isAllowedApkDownloadUrl(
                "https://github.com/otheruser/hyperbolic-chamber/releases/download/v0.3.28/app.apk"
            )
        )

        assertTrue(
            isAllowedRedirectUrl(
                "https://release-assets.githubusercontent.com/github-production-release-asset/123/456"
            )
        )
        assertTrue(
            isAllowedRedirectUrl(
                "https://objects.githubusercontent.com/github-production-release-asset/123/456"
            )
        )
        assertTrue(isAllowedRedirectUrl("https://github.com/tommysanterre/hyperbolic-chamber"))
        assertFalse(isAllowedRedirectUrl("http://release-assets.githubusercontent.com/asset"))
        assertFalse(isAllowedRedirectUrl("https://evil-githubusercontent.com/asset"))
        assertFalse(isAllowedRedirectUrl("https://example.com/app.apk"))
    }

    @Test
    fun `parses valid sha256 digest and rejects malformed values`() {
        val hex = "929195CCB06EE0D1DF0220D69FA7A95D33C71AB7EBB15D380AB4CA463066B462"
        assertEquals(hex.lowercase(), parseSha256Digest("sha256:$hex"))
        assertEquals(hex.lowercase(), parseSha256Digest("SHA256:$hex"))
        assertNull(parseSha256Digest("md5:$hex"))
        assertNull(parseSha256Digest("sha256:1234"))
        assertNull(parseSha256Digest("sha256:${"z".repeat(64)}"))
        assertNull(parseSha256Digest(null))
    }

    @Test
    fun `computes sha256 checksum for downloaded files`() {
        val tempFile = File.createTempFile("snackloop-update-test", ".apk")
        try {
            tempFile.writeText("abc")
            assertEquals(
                "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
                sha256File(tempFile)
            )
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun `formats download sizes and install errors cleanly`() {
        assertEquals("0 B", formatBytes(0L))
        assertEquals("512 B", formatBytes(512L))
        assertEquals("250 KB", formatBytes(250L * 1024L))
        assertEquals("13.1 MB", formatBytes(13_755_073L))

        assertTrue(
            formatInstallFailureMessage(PackageInstaller.STATUS_FAILURE_CONFLICT)
                .contains("signing key", ignoreCase = true)
        )
        assertTrue(
            formatInstallFailureMessage(PackageInstaller.STATUS_FAILURE_STORAGE)
                .contains("storage", ignoreCase = true)
        )
        assertEquals(
            "Hyperbolic-Time-Chamber-v0.3.28.apk",
            cachedApkFileName("v0.3.28")
        )
        assertEquals(
            "Hyperbolic-Time-Chamber-v0.3.28_rc1.apk",
            cachedApkFileName("v0.3.28/rc1")
        )
    }
}
