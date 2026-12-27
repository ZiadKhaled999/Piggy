package com.oryno.piggy_ledger.security

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.oryno.piggy_ledger.data.UserPreferences
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AntiTamperAndHardeningTest {

    @Test
    fun appIntegrityChecker_detectsRepackagedCertificate() {
        val officialDigest = AppIntegrityChecker.computeCertSha256Hex("official-play-signing-key".toByteArray())
        val attackerDigest = AppIntegrityChecker.computeCertSha256Hex("attacker-repacked-key".toByteArray())

        val valid = AppIntegrityChecker.evaluateIntegrity(
            observedPackageName = AppIntegrityChecker.EXPECTED_PACKAGE_NAME,
            observedCertDigests = setOf(officialDigest),
            expectedCertDigests = setOf(officialDigest),
            isDebuggable = false,
            installerPackage = "com.android.vending",
            requirePlayStoreInstaller = true
        )
        assertTrue(valid.isReleaseTrusted)
        assertFalse(valid.hasTamperSignal)
        assertTrue(valid.issues.isEmpty())

        val tampered = AppIntegrityChecker.evaluateIntegrity(
            observedPackageName = AppIntegrityChecker.EXPECTED_PACKAGE_NAME,
            observedCertDigests = setOf(attackerDigest),
            expectedCertDigests = setOf(officialDigest),
            isDebuggable = false,
            installerPackage = "com.android.vending",
            requirePlayStoreInstaller = true
        )
        assertFalse(tampered.isReleaseTrusted)
        assertTrue(tampered.hasTamperSignal)
        assertTrue(AppIntegrityChecker.IntegrityIssue.SIGNING_CERTIFICATE_MISMATCH in tampered.issues)
    }

    @Test
    fun appIntegrityChecker_acceptsColonFormattedSha256AndFlagsClonedPackageOrSideload() {
        val rawBytes = "release-key-bytes".toByteArray()
        val digest = AppIntegrityChecker.computeCertSha256Hex(rawBytes)
        val colonSeparated = digest.chunked(2).joinToString(":").lowercase()

        val validColon = AppIntegrityChecker.evaluateIntegrity(
            observedPackageName = AppIntegrityChecker.EXPECTED_PACKAGE_NAME,
            observedCertDigests = setOf(digest),
            expectedCertDigests = setOf(colonSeparated)
        )
        assertTrue(validColon.isReleaseTrusted)

        val cloned = AppIntegrityChecker.evaluateIntegrity(
            observedPackageName = "com.evil.piggy_ledger.mod",
            observedCertDigests = setOf(digest),
            expectedCertDigests = setOf(digest)
        )
        assertFalse(cloned.isReleaseTrusted)
        assertTrue(cloned.hasTamperSignal)
        assertTrue(AppIntegrityChecker.IntegrityIssue.PACKAGE_NAME_MISMATCH in cloned.issues)

        val unsigned = AppIntegrityChecker.evaluateIntegrity(
            observedPackageName = AppIntegrityChecker.EXPECTED_PACKAGE_NAME,
            observedCertDigests = emptySet(),
            expectedCertDigests = setOf(digest)
        )
        assertFalse(unsigned.isReleaseTrusted)
        assertTrue(unsigned.hasTamperSignal)
        assertTrue(AppIntegrityChecker.IntegrityIssue.NO_SIGNING_CERTIFICATE in unsigned.issues)

        val sideloaded = AppIntegrityChecker.evaluateIntegrity(
            observedPackageName = AppIntegrityChecker.EXPECTED_PACKAGE_NAME,
            observedCertDigests = setOf(digest),
            expectedCertDigests = setOf(digest),
            installerPackage = "com.thirdparty.modstore",
            requirePlayStoreInstaller = true
        )
        assertFalse(sideloaded.isReleaseTrusted)
        assertTrue(AppIntegrityChecker.IntegrityIssue.UNOFFICIAL_INSTALLER in sideloaded.issues)
    }

    @Test
    fun appIntegrityChecker_handlesDebuggableFlagAndSafeColonNormalization() {
        assertEquals("AABB0123", AppIntegrityChecker.normalizeSha256Hex(" aa:bb:01:23 "))
        val digest = AppIntegrityChecker.computeCertSha256Hex("cert".toByteArray())
        val debugReport = AppIntegrityChecker.evaluateIntegrity(
            observedPackageName = AppIntegrityChecker.EXPECTED_PACKAGE_NAME,
            observedCertDigests = setOf(digest),
            expectedCertDigests = setOf(digest),
            isDebuggable = true
        )
        assertTrue(AppIntegrityChecker.IntegrityIssue.DEBUGGABLE_BUILD in debugReport.issues)
        // Debug flag is reported without crashing so debug/preview builds stay testable
        assertFalse(debugReport.hasTamperSignal)
    }

    @Test
    fun appIntegrityChecker_parsesBuildConfigDigestsAndGuardsCachedTamperState() {
        assertTrue(AppIntegrityChecker.parseConfiguredCertDigests(null).isEmpty())
        assertTrue(AppIntegrityChecker.parseConfiguredCertDigests("").isEmpty())
        assertTrue(AppIntegrityChecker.parseConfiguredCertDigests("placeholder").isEmpty())
        assertTrue(AppIntegrityChecker.parseConfiguredCertDigests("not-a-valid-hash").isEmpty())

        val d1 = AppIntegrityChecker.computeCertSha256Hex("play-key-1".toByteArray())
        val d2 = AppIntegrityChecker.computeCertSha256Hex("play-key-2".toByteArray())
        val d1Colon = d1.chunked(2).joinToString(":").lowercase()
        val parsed = AppIntegrityChecker.parseConfiguredCertDigests("$d1Colon, $d2")
        assertEquals(setOf(d1, d2), parsed)

        val previous = AppIntegrityChecker.lastReport
        try {
            AppIntegrityChecker.lastReport = null
            assertFalse(AppIntegrityChecker.isCurrentInstallTampered())

            AppIntegrityChecker.lastReport = AppIntegrityChecker.evaluateIntegrity(
                observedPackageName = AppIntegrityChecker.EXPECTED_PACKAGE_NAME,
                observedCertDigests = setOf(d2),
                expectedCertDigests = setOf(d1),
                isDebuggable = true
            )
            assertFalse("Debuggable builds must not be locked out", AppIntegrityChecker.isCurrentInstallTampered())

            AppIntegrityChecker.lastReport = AppIntegrityChecker.evaluateIntegrity(
                observedPackageName = AppIntegrityChecker.EXPECTED_PACKAGE_NAME,
                observedCertDigests = setOf(d2),
                expectedCertDigests = setOf(d1),
                isDebuggable = false
            )
            assertTrue("Re-signed release builds must flag tamper state", AppIntegrityChecker.isCurrentInstallTampered())
        } finally {
            AppIntegrityChecker.lastReport = previous
        }
    }

    @Test
    fun premiumEntitlement_failsClosedByDefaultAndRejectsExpiredSubscription() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = UserPreferences(context)

        // Ensure clean state fails closed
        prefs.savePremiumStatus(isPremium = false, expiryTimestamp = 0L, isLifetime = false, syncToDb = false)
        assertFalse("Entitlement must default to false", prefs.isPremium.first())

        // Expired timestamp must never unlock Pro
        val expiredAt = System.currentTimeMillis() - 60_000L
        prefs.savePremiumStatus(isPremium = true, expiryTimestamp = expiredAt, isLifetime = false, syncToDb = false)
        assertFalse("Expired subscription must not unlock Pro", prefs.isPremium.first())

        // Active future timestamp unlocks Pro until cleared
        val futureAt = System.currentTimeMillis() + 3_600_000L
        prefs.savePremiumStatus(isPremium = true, expiryTimestamp = futureAt, isLifetime = false, syncToDb = false)
        assertTrue("Active future subscription should unlock Pro", prefs.isPremium.first())

        // Reset back to false
        prefs.savePremiumStatus(isPremium = false, expiryTimestamp = 0L, isLifetime = false, syncToDb = false)
        assertFalse("Cleared entitlement must lock Pro", prefs.isPremium.first())
    }

    @Test
    fun releaseBuildAndProguardRules_keepObfuscationAndShrinkingEnabled() {
        val gradleFile = listOf(File("build.gradle.kts"), File("app/build.gradle.kts")).firstOrNull { it.exists() }
        val proguardFile = listOf(File("proguard-rules.pro"), File("app/proguard-rules.pro")).firstOrNull { it.exists() }

        assertTrue("app/build.gradle.kts must be readable", gradleFile != null)
        assertTrue("app/proguard-rules.pro must be readable", proguardFile != null)

        val gradleText = gradleFile!!.readText()
        val releaseIdx = gradleText.indexOf("release {")
        assertTrue("release buildType must exist", releaseIdx >= 0)
        val releaseSection = gradleText.substring(releaseIdx, (releaseIdx + 1200).coerceAtMost(gradleText.length))
        assertTrue("release buildType must enable R8 minification", releaseSection.contains("isMinifyEnabled = true"))
        assertTrue("release buildType must enable resource shrinking", releaseSection.contains("isShrinkResources = true"))

        val proguardText = proguardFile!!.readText()
        val activeRules = proguardText.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }

        assertFalse("Must not disable obfuscation", activeRules.any { it.startsWith("-dontobfuscate") })
        assertFalse("Must not disable shrinking", activeRules.any { it.startsWith("-dontshrink") })
        assertFalse("Must not disable optimization", activeRules.any { it.startsWith("-dontoptimize") })
        assertFalse(
            "Must not keep the entire app package unobfuscated",
            activeRules.any { it.contains("-keep class com.oryno.piggy_ledger.**") }
        )
        assertTrue(
            "Should strip verbose/debug/info logs in release builds",
            proguardText.contains("-assumenosideeffects class android.util.Log")
        )
    }
}
