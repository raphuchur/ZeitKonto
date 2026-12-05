package com.example

import com.example.data.update.AppUpdateManager
import com.example.data.update.UpdateCheckResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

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
    fun configurableUpdateIntervalSupportsShortIntervalsLike5MinutesAndClampsBounds() {
        val now = 1_765_000_000_000L
        val fourMinutesAgo = now - (4L * 60_000L)
        val fiveMinutesAgo = now - (5L * 60_000L)

        assertFalse(AppUpdateManager.shouldRunAutoUpdateCheck(true, fourMinutesAgo, 5, now))
        assertTrue(AppUpdateManager.shouldRunAutoUpdateCheck(true, fiveMinutesAgo, 5, now))
        assertFalse(AppUpdateManager.shouldRunAutoUpdateCheck(false, fiveMinutesAgo, 5, now))
        assertTrue(AppUpdateManager.shouldRunAutoUpdateCheck(true, null, 5, now))

        assertEquals(1, AppUpdateManager.sanitizeUpdateIntervalMinutes(0))
        assertEquals(10_080, AppUpdateManager.sanitizeUpdateIntervalMinutes(99_999))
        assertEquals("5 Minuten", AppUpdateManager.formatUpdateIntervalGerman(5))
        assertEquals("1 Stunde", AppUpdateManager.formatUpdateIntervalGerman(60))
        assertEquals("24 Stunden", AppUpdateManager.formatUpdateIntervalGerman(1440))
        assertEquals("5 Min.", AppUpdateManager.formatUpdateIntervalShort(5))
        assertEquals("24 Std.", AppUpdateManager.formatUpdateIntervalShort(1440))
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
        assertEquals(1, release.changelogEntries.size)
    }

    @Test
    fun parseReleasesListAggregatesAllSkippedVersionsAndIgnoresDrafts() {
        val json = """
            [
              {
                "tag_name": "v1.4.0-rc.1",
                "body": "Prerelease",
                "draft": false,
                "prerelease": true,
                "assets": []
              },
              {
                "tag_name": "v1.3.0",
                "name": "ZeitKonto v1.3.0",
                "body": "### Hinzugefügt\n- GFS Backup",
                "html_url": "https://github.com/raphuchur/ZeitKonto/releases/tag/v1.3.0",
                "published_at": "2026-12-05T14:00:00Z",
                "draft": false,
                "prerelease": false,
                "assets": [
                  {
                    "name": "ZeitKonto-v1.3.0.apk",
                    "browser_download_url": "https://github.com/raphuchur/ZeitKonto/releases/download/v1.3.0/ZeitKonto-v1.3.0.apk",
                    "size": 15200000
                  }
                ]
              },
              {
                "tag_name": "v1.2.0",
                "name": "ZeitKonto v1.2.0",
                "body": "### Hinzugefügt\n- Automatisches Backup",
                "published_at": "2026-12-04T10:00:00Z",
                "draft": false,
                "prerelease": false,
                "assets": []
              },
              {
                "tag_name": "v1.1.0",
                "name": "ZeitKonto v1.1.0",
                "body": "### Hinzugefügt\n- Auto-Update",
                "published_at": "2026-12-03T10:00:00Z",
                "draft": false,
                "prerelease": false,
                "assets": []
              }
            ]
        """.trimIndent()

        val fetchResult = AppUpdateManager.parseReleasesList(json, currentVersion = "1.1.0")
        assertEquals(listOf("1.3.0", "1.2.0", "1.1.0"), fetchResult.allReleases.map { it.versionName })
        assertTrue(fetchResult.updateResult is UpdateCheckResult.UpdateAvailable)

        val update = (fetchResult.updateResult as UpdateCheckResult.UpdateAvailable).release
        assertEquals("1.3.0", update.versionName)
        assertEquals(listOf("1.3.0", "1.2.0"), update.changelogEntries.map { it.versionName })
    }

    @Test
    fun parseChangelogSectionsExtractsHeadingsAndBullets() {
        val markdown = """
            ### Hinzugefügt
            - **GFS-Backup:** 5 aktuell + 7 täglich
            - **Changelog:** Formatiert

            ### Behoben
            * Alter Cache wird geleert
        """.trimIndent()

        val sections = AppUpdateManager.parseChangelogSections(markdown)
        assertEquals(2, sections.size)
        assertEquals("Hinzugefügt", sections[0].heading)
        assertEquals(2, sections[0].items.size)
        assertEquals("Behoben", sections[1].heading)
        assertEquals(listOf("Alter Cache wird geleert"), sections[1].items)
    }

    @Test
    fun cleanupDirectoryRemovesCachedApksAndPartFiles() {
        val tempDir = Files.createTempDirectory("zeitkonto_updates_test").toFile()
        try {
            val apk = File(tempDir, "ZeitKonto-v1.2.0.apk").apply { writeText("apk") }
            val part = File(tempDir, "ZeitKonto-v1.3.0.apk.part").apply { writeText("part") }

            val deleted = AppUpdateManager.cleanupDirectory(tempDir)
            assertEquals(2, deleted)
            assertFalse(apk.exists())
            assertFalse(part.exists())
        } finally {
            tempDir.deleteRecursively()
        }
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
