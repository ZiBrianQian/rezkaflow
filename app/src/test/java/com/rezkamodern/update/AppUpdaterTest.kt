package com.rezkamodern.update

import com.rezkamodern.data.update.AppUpdater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdaterTest {

    @Test
    fun `isNewerVersion compares semantic versions accurately`() {
        assertTrue(AppUpdater.isNewerVersion("1.0.1", "1.1.0"))
        assertFalse(AppUpdater.isNewerVersion("v1.1.0", "1.1.0"))
        assertFalse(AppUpdater.isNewerVersion("1.1.0", "v1.1.0"))
        assertFalse(AppUpdater.isNewerVersion("1.2.0", "1.1.9"))
        assertTrue(AppUpdater.isNewerVersion("1.1.0-beta", "1.1.0"))
        assertFalse(AppUpdater.isNewerVersion("1.1.0", "1.1.0-beta"))
        assertTrue(AppUpdater.isNewerVersion("1.1.0-alpha.1", "1.1.0-alpha.2"))
        assertTrue(AppUpdater.isNewerVersion("1.1.0", "1.1.0.1"))
        assertTrue(AppUpdater.isNewerVersion("1.0.9", "1.10.0"))
    }

    @Test
    fun `isNewerVersion returns false for malformed inputs`() {
        assertFalse(AppUpdater.isNewerVersion("", "1.1.0"))
        assertFalse(AppUpdater.isNewerVersion("1.0.0", ""))
        assertFalse(AppUpdater.isNewerVersion("abc", "1.2.0"))
        assertFalse(AppUpdater.isNewerVersion("1.0", "1.x.0"))
        assertFalse(AppUpdater.isNewerVersion("1..0", "1.2.0"))
        assertFalse(AppUpdater.isNewerVersion("1.0.0-alpha..1", "1.1.0"))
        assertFalse(AppUpdater.isNewerVersion("1.0.0-", "1.1.0"))
    }

    @Test
    fun `parseReleaseJson extracts apk asset and release metadata`() {
        val json = """
            {
              "tag_name": "v1.2.0",
              "html_url": "https://github.com/ZiBrianQian/rezkaflow/releases/tag/v1.2.0",
              "body": "- Added AMOLED mode\n- Fixed mirror selector",
              "assets": [
                {
                  "name": "checksums.txt",
                  "size": 128,
                  "browser_download_url": "https://example.com/checksums.txt"
                },
                {
                  "name": "RezkaFlow-v1.2.0.apk",
                  "size": 25165824,
                  "browser_download_url": "https://example.com/RezkaFlow-v1.2.0.apk"
                }
              ]
            }
        """.trimIndent()

        val info = AppUpdater.parseReleaseJson(json, currentVersion = "1.1.0")

        assertEquals("v1.2.0", info.tagName)
        assertEquals("1.2.0", info.latestVersion)
        assertEquals("- Added AMOLED mode\n- Fixed mirror selector", info.releaseNotes)
        assertEquals("https://github.com/ZiBrianQian/rezkaflow/releases/tag/v1.2.0", info.htmlUrl)
        assertEquals("https://example.com/RezkaFlow-v1.2.0.apk", info.apkDownloadUrl)
        assertEquals(25165824L, info.apkSizeBytes)
        assertTrue(info.isNewer)
    }

    @Test
    fun `parseReleaseJson marks matching version as not newer and handles missing apk`() {
        val json = """
            {
              "tag_name": "v1.1.0",
              "html_url": "https://github.com/ZiBrianQian/rezkaflow/releases/tag/v1.1.0",
              "body": "Maintenance release",
              "assets": [
                {
                  "name": "notes.md",
                  "size": 512,
                  "browser_download_url": "https://example.com/notes.md"
                }
              ]
            }
        """.trimIndent()

        val info = AppUpdater.parseReleaseJson(json, currentVersion = "1.1.0")

        assertEquals("v1.1.0", info.tagName)
        assertEquals("1.1.0", info.latestVersion)
        assertEquals("Maintenance release", info.releaseNotes)
        assertNull(info.apkDownloadUrl)
        assertEquals(0L, info.apkSizeBytes)
        assertFalse(info.isNewer)
    }

    @Test
    fun `parseReleaseJson matches uppercase apk URL with query string`() {
        val json = """
            {
              "tag_name": "V2.0.0",
              "html_url": "https://github.com/ZiBrianQian/rezkaflow/releases/tag/V2.0.0",
              "body": "Major update",
              "assets": [
                {
                  "name": "release-binary",
                  "size": 1024000,
                  "browser_download_url": "https://example.com/RezkaFlow.APK?download=1"
                }
              ]
            }
        """.trimIndent()

        val info = AppUpdater.parseReleaseJson(json, currentVersion = "1.1.0")

        assertEquals("2.0.0", info.latestVersion)
        assertEquals("https://example.com/RezkaFlow.APK?download=1", info.apkDownloadUrl)
        assertEquals(1024000L, info.apkSizeBytes)
        assertTrue(info.isNewer)
    }
}
