package com.oryno.piggy_ledger.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayStoreUpdateCheckerTest {

    @Test
    fun compareAppVersions_handlesCompactAndDottedDateStamps() {
        assertEquals(0, PlayStoreUpdateChecker.compareAppVersions("4.4.7.2026.12.26", "4.4.7.20261226"))
        assertTrue(PlayStoreUpdateChecker.compareAppVersions("4.4.7.2026.12.27", "4.4.7.20261226") > 0)
        assertTrue(PlayStoreUpdateChecker.compareAppVersions("4.4.8.20261201", "4.4.7.20261226") > 0)
        assertTrue(PlayStoreUpdateChecker.compareAppVersions("4.4.6.20261210", "4.4.7.20261226") < 0)
        assertTrue(PlayStoreUpdateChecker.compareAppVersions("4.4.7.20261226", "4.4.7") > 0)
        assertEquals(0, PlayStoreUpdateChecker.compareAppVersions("v4.4.7.20261226", "4.4.7.20261226"))
    }

    @Test
    fun extractPlayStoreVersion_prefersDs5AndIgnoresUnrelatedOsArrays() {
        val html = """
            <html><script>AF_initDataCallback({key: 'ds:2', hash: '1', data:[[["8.0.0"]]]});</script>
            <script>AF_initDataCallback({key: 'ds:5', hash: '2', data:[null,[[["4.4.8.20261227"]]],[["Varies with device"]]]});</script></html>
        """.trimIndent()
        assertEquals("4.4.8.20261227", PlayStoreUpdateChecker.extractPlayStoreVersion(html))
    }

    @Test
    fun extractPlayStoreVersion_supportsJsonLdAndReturnsNullWhenAbsent() {
        val jsonLd = """{"@type":"SoftwareApplication","softwareVersion":"4.5.0.2027.01.02"}"""
        assertEquals("4.5.0.2027.01.02", PlayStoreUpdateChecker.extractPlayStoreVersion(jsonLd))
        assertNull(PlayStoreUpdateChecker.extractPlayStoreVersion("<html><body>no version here</body></html>"))
        assertNull(PlayStoreUpdateChecker.extractPlayStoreVersion("""<script>AF_initDataCallback({key: 'ds:2', data:[[["9.0.0"]]]});</script>"""))
    }

    @Test
    fun resolveUpdateResult_neverFalselyReportsUpToDateOnFailure() {
        val failed = PlayStoreUpdateChecker.resolveUpdateResult(
            installedVersionName = "4.4.7.20261226",
            installedVersionCode = 834,
            playCore = PlayCoreSnapshot(status = PlayCoreStatus.UNAVAILABLE, errorReason = "no_gms"),
            webStoreVersion = null,
            webErrorReason = "http_503"
        )
        assertTrue(failed is PlayUpdateCheckResult.UnableToCheck)
        assertEquals("http_503", (failed as PlayUpdateCheckResult.UnableToCheck).reason)
    }

    @Test
    fun resolveUpdateResult_handlesPlayCoreAndWebDisagreements() {
        // Stale Play Core cache while Play Store web listing already has a newer release
        val newerOnWeb = PlayStoreUpdateChecker.resolveUpdateResult(
            installedVersionName = "4.4.7.20261226",
            installedVersionCode = 834,
            playCore = PlayCoreSnapshot(status = PlayCoreStatus.UPDATE_NOT_AVAILABLE),
            webStoreVersion = "4.4.8.2026.12.27"
        )
        assertTrue(newerOnWeb is PlayUpdateCheckResult.UpdateAvailable)
        assertEquals("play_web_newer_than_cache", (newerOnWeb as PlayUpdateCheckResult.UpdateAvailable).source)

        // Installed beta/debug build is ahead of public Play Store
        val ahead = PlayStoreUpdateChecker.resolveUpdateResult(
            installedVersionName = "4.4.7.20261226",
            installedVersionCode = 834,
            playCore = PlayCoreSnapshot(status = PlayCoreStatus.UPDATE_NOT_AVAILABLE),
            webStoreVersion = "4.4.6.20261210"
        )
        assertTrue(ahead is PlayUpdateCheckResult.UpToDate)
        assertTrue((ahead as PlayUpdateCheckResult.UpToDate).isAheadOfPlayStore)
        assertEquals("4.4.6.20261210", ahead.storeVersionName)

        // Play Core reports update available with higher version code
        val coreUpdate = PlayStoreUpdateChecker.resolveUpdateResult(
            installedVersionName = "4.4.7.20261226",
            installedVersionCode = 834,
            playCore = PlayCoreSnapshot(status = PlayCoreStatus.UPDATE_AVAILABLE, availableVersionCode = 835),
            webStoreVersion = null
        )
        assertTrue(coreUpdate is PlayUpdateCheckResult.UpdateAvailable)
        assertFalse((coreUpdate as PlayUpdateCheckResult.UpdateAvailable).isInProgress)
        assertEquals(835, coreUpdate.availableVersionCode)

        // Play Core update already in progress
        val inProgress = PlayStoreUpdateChecker.resolveUpdateResult(
            installedVersionName = "4.4.7.20261226",
            installedVersionCode = 834,
            playCore = PlayCoreSnapshot(status = PlayCoreStatus.IN_PROGRESS, availableVersionCode = 835),
            webStoreVersion = "4.4.8.20261227"
        )
        assertTrue(inProgress is PlayUpdateCheckResult.UpdateAvailable)
        assertTrue((inProgress as PlayUpdateCheckResult.UpdateAvailable).isInProgress)

        // Play Core UNKNOWN + matching Play Store listing -> UpToDate (not ahead)
        val unknownMatched = PlayStoreUpdateChecker.resolveUpdateResult(
            installedVersionName = "4.4.7.20261226",
            installedVersionCode = 834,
            playCore = PlayCoreSnapshot(status = PlayCoreStatus.UNKNOWN),
            webStoreVersion = "4.4.7.2026.12.26"
        )
        assertTrue(unknownMatched is PlayUpdateCheckResult.UpToDate)
        assertFalse((unknownMatched as PlayUpdateCheckResult.UpToDate).isAheadOfPlayStore)
    }
}
