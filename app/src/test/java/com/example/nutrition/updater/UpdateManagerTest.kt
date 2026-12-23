package com.example.nutrition.updater

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateManagerTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    @Test
    fun parseVersionInfo_success() {
        val payload = """
            {
                "versionCode": 11,
                "versionName": "0.2.3",
                "changelog": "优化启动速度与全新品牌Logo",
                "downloadUrl": "https://github.com/Joshmax010/wedo-fitness/releases/download/v0.2.3/wedo-fitness-v0.2.3.apk",
                "releaseUrl": "https://github.com/Joshmax010/wedo-fitness/releases/tag/v0.2.3"
            }
        """.trimIndent()

        val info = json.decodeFromString<VersionInfo>(payload)
        assertEquals(11, info.versionCode)
        assertEquals("0.2.3", info.versionName)
        assertEquals("优化启动速度与全新品牌Logo", info.changelog)
        assertEquals("https://github.com/Joshmax010/wedo-fitness/releases/download/v0.2.3/wedo-fitness-v0.2.3.apk", info.downloadUrl)
    }

    @Test
    fun isNewer_versionCodeComparison() {
        val helper = UpdateManagerComparisonHelper
        assertTrue(helper.isNewer(remoteCode = 11, remoteName = "0.2.3", currentCode = 10, currentName = "0.2.2"))
        assertFalse(helper.isNewer(remoteCode = 10, remoteName = "0.2.2", currentCode = 10, currentName = "0.2.2"))
        assertFalse(helper.isNewer(remoteCode = 9, remoteName = "0.2.1", currentCode = 10, currentName = "0.2.2"))
    }

    @Test
    fun isNewer_semanticVersionFallback() {
        val helper = UpdateManagerComparisonHelper
        assertTrue(helper.isNewer(remoteCode = 0, remoteName = "0.2.3", currentCode = 10, currentName = "0.2.2"))
        assertTrue(helper.isNewer(remoteCode = 0, remoteName = "v0.3.0", currentCode = 10, currentName = "0.2.2"))
        assertTrue(helper.isNewer(remoteCode = 0, remoteName = "1.0.0", currentCode = 10, currentName = "0.2.2"))
        assertFalse(helper.isNewer(remoteCode = 0, remoteName = "0.2.2", currentCode = 10, currentName = "0.2.2"))
        assertFalse(helper.isNewer(remoteCode = 0, remoteName = "0.2.1", currentCode = 10, currentName = "0.2.2"))
        assertFalse(helper.isNewer(remoteCode = 0, remoteName = "v0.1.9", currentCode = 10, currentName = "0.2.2"))
    }

    @Test
    fun isNewer_handlesPrereleaseAndBuildMetadataTags() {
        val helper = UpdateManagerComparisonHelper
        // Suffixes such as -rc1, -beta, +build should not break numeric version comparison
        assertTrue(helper.isNewer(remoteCode = 0, remoteName = "v0.2.3-rc1", currentCode = 10, currentName = "0.2.2"))
        assertTrue(helper.isNewer(remoteCode = 0, remoteName = "0.2.3-beta.1", currentCode = 10, currentName = "0.2.2"))
        assertTrue(helper.isNewer(remoteCode = 0, remoteName = "0.2.3+11", currentCode = 10, currentName = "0.2.2"))
        assertTrue(helper.isNewer(remoteCode = 0, remoteName = "0.2.2.1", currentCode = 10, currentName = "0.2.2"))
        assertFalse(helper.isNewer(remoteCode = 0, remoteName = "0.2.1-rc2", currentCode = 10, currentName = "0.2.2"))
    }

    @Test
    fun parseVersionInfo_supportsOptionalSha256() {
        val withHash = """
            {
                "versionCode": 16,
                "versionName": "0.2.8",
                "sha256": "abc123"
            }
        """.trimIndent()
        assertEquals("abc123", json.decodeFromString<VersionInfo>(withHash).sha256)

        val withoutHash = """{"versionCode": 15, "versionName": "0.2.7"}"""
        assertEquals("", json.decodeFromString<VersionInfo>(withoutHash).sha256)
    }

    @Test
    fun downloadHelper_formatsAndValidatesProperly() {
        assertEquals("wedo-fitness-v0.2.8.apk", UpdateDownloadHelper.safeApkFileName("v0.2.8"))
        assertEquals("wedo-fitness-v0.2.8_rc1.apk", UpdateDownloadHelper.safeApkFileName("0.2.8/rc1"))
        assertEquals("0 B", UpdateDownloadHelper.formatBytes(-5))
        assertEquals("512 B", UpdateDownloadHelper.formatBytes(512))
        assertEquals("2 KB", UpdateDownloadHelper.formatBytes(2048))
        assertEquals("2.00 MB", UpdateDownloadHelper.formatBytes(2L * 1024L * 1024L))
        assertEquals("计算中...", UpdateDownloadHelper.formatSpeed(0))
        assertEquals("512 KB/s", UpdateDownloadHelper.formatSpeed(512L * 1024L))
        assertEquals(null, UpdateDownloadHelper.computeProgress(100, -1))
        assertEquals(0.5f, UpdateDownloadHelper.computeProgress(50, 100))
        assertEquals(1f, UpdateDownloadHelper.computeProgress(150, 100))

        val hash = UpdateDownloadHelper.sha256Bytes("wedo".toByteArray(Charsets.UTF_8))
        assertTrue(UpdateDownloadHelper.sha256Matches(hash, hash.uppercase()))
        assertFalse(UpdateDownloadHelper.sha256Matches(hash, "deadbeef"))
    }
}
