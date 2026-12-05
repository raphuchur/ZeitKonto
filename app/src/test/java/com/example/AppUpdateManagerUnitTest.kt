package com.example

import com.example.data.update.AppUpdateManager
import com.example.data.update.UpdateCheckResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateManagerUnitTest {

    @Test
    fun semVerComparisonHandlesNormalAndPrereleaseVersions() {
        assertTrue(AppUpdateManager.isNewerVersion("v1.1.0", "1.0.1"))
        assertTrue(AppUpdateManager.isNewerVersion("1.10.0", "1.2.0"))
        assertTrue(AppUpdateManager.isNewerVersion("2.0.0", "1.9.9"))
        assertTrue(AppUpdateManager.isNewerVersion("1.1.0", "1.1.0-dev.5"))

        assertFalse(AppUpdateManager.isNewerVersion("v1.1.0", "1.1.0"))
        assertFalse(AppUpdateManager.isNewerVersion("1.0.1", "1.1.0"))
        assertEquals(0, AppUpdateManager.compareSemVer("v1.2.3", "1.2.3"))
    }

    @Test
    fun dailyCheckIntervalRespectsToggleAnd24Hours() {
        val now = 1_765_000_000_000L
        val twentyThreeHoursAgo = now - (23L * 60L * 60L * 1000L)
        val twentyFiveHoursAgo = now - (25L * 60L * 60L * 1000L)

        assertTrue(AppUpdateManager.shouldRunDailyCheck(true, null, now))
        assertFalse(AppUpdateManager.shouldRunDailyCheck(true, twentyThreeHoursAgo, now))
        assertTrue(AppUpdateManager.shouldRunDailyCheck(true, twentyFiveHoursAgo, now))
        assertFalse(AppUpdateManager.shouldRunDailyCheck(false, null, now))
        assertFalse(AppUpdateManager.shouldRunDailyCheck(false, twentyFiveHoursAgo, now))
    }

    @Test
    fun parseLatestReleaseSelectsSignedApkAndIgnoresDebugAssets() {
        val json = """
            {
              "tag_name": "v1.2.0",
              "name": "ZeitKonto v1.2.0",
              "body": "### Hinzugefügt\n- Neues Feature",
              "html_url": "https://github.com/raphuchur/ZeitKonto/releases/tag/v1.2.0",
              "published_at": "2026-12-05T10:30:00Z",
              "draft": false,
              "prerelease": false,
              "assets": [
                {
                  "name": "ZeitKonto-v1.2.0-debug.apk",
                  "browser_download_url": "https://github.com/raphuchur/ZeitKonto/releases/download/v1.2.0/ZeitKonto-v1.2.0-debug.apk",
                  "size": 12000000
                },
                {
                  "name": "ZeitKonto-v1.2.0.apk",
                  "browser_download_url": "https://github.com/raphuchur/ZeitKonto/releases/download/v1.2.0/ZeitKonto-v1.2.0.apk",
                  "size": 14800000
                }
              ]
            }
        """.trimIndent()

        val result = AppUpdateManager.parseLatestRelease(json, currentVersion = "1.1.0")
        assertTrue(result is UpdateCheckResult.UpdateAvailable)
        val release = (result as UpdateCheckResult.UpdateAvailable).release
        assertEquals("1.2.0", release.versionName)
        assertEquals("ZeitKonto-v1.2.0.apk", release.apkFileName)
        assertEquals(14800000L, release.apkSizeBytes)
        assertEquals("05.12.2026", release.publishedDateFormatted)
    }

    @Test
    fun parseLatestReleaseReturnsUpToDateWhenVersionMatches() {
        val json = """
            {
              "tag_name": "v1.1.0",
              "draft": false,
              "prerelease": false,
              "assets": [
                {
                  "name": "ZeitKonto-v1.1.0.apk",
                  "browser_download_url": "https://github.com/raphuchur/ZeitKonto/releases/download/v1.1.0/ZeitKonto-v1.1.0.apk",
                  "size": 14000000
                }
              ]
            }
        """.trimIndent()

        val result = AppUpdateManager.parseLatestRelease(json, currentVersion = "1.1.0")
        assertTrue(result is UpdateCheckResult.UpToDate)
    }

    @Test
    fun fileSizeFormatsInGermanLocale() {
        assertEquals("512 KB", AppUpdateManager.formatFileSizeGerman(512L * 1024L))
        assertEquals("14,5 MB", AppUpdateManager.formatFileSizeGerman((14.5 * 1024 * 1024).toLong()))
    }
}
