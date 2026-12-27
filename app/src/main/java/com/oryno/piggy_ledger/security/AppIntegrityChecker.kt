package com.oryno.piggy_ledger.security

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import java.security.MessageDigest
import java.util.Locale

/**
 * Lightweight, Play-compliant APK integrity and anti-repackaging evaluator.
 *
 * Call [checkInstalledPackage] with your Google Play App Signing SHA-256
 * certificate digest(s) (colon-free or colon-separated uppercase/lowercase hex)
 * to detect re-signed/patched APKs without breaking debug or preview builds.
 *
 * Note: Client-side checks deter casual patching only; enforce paid feature
 * access server-side (e.g., RevenueCat entitlements + Play Integrity API).
 */
object AppIntegrityChecker {

    const val EXPECTED_PACKAGE_NAME = "com.oryno.piggy_ledger"
    private const val PLAY_STORE_INSTALLER = "com.android.vending"

    enum class IntegrityIssue {
        PACKAGE_NAME_MISMATCH,
        NO_SIGNING_CERTIFICATE,
        SIGNING_CERTIFICATE_MISMATCH,
        DEBUGGABLE_BUILD,
        UNOFFICIAL_INSTALLER
    }

    data class IntegrityReport(
        val isReleaseTrusted: Boolean,
        val observedPackageName: String,
        val observedCertSha256: Set<String>,
        val installerPackage: String?,
        val issues: Set<IntegrityIssue>
    ) {
        val hasTamperSignal: Boolean
            get() = IntegrityIssue.PACKAGE_NAME_MISMATCH in issues ||
                IntegrityIssue.NO_SIGNING_CERTIFICATE in issues ||
                IntegrityIssue.SIGNING_CERTIFICATE_MISMATCH in issues
    }

    @Volatile
    var lastReport: IntegrityReport? = null
        internal set

    fun isCurrentInstallTampered(): Boolean {
        val report = lastReport ?: return false
        return report.hasTamperSignal && IntegrityIssue.DEBUGGABLE_BUILD !in report.issues
    }

    fun parseConfiguredCertDigests(raw: String?): Set<String> {
        if (raw.isNullOrBlank() || raw.contains("placeholder", ignoreCase = true)) {
            return emptySet()
        }
        return raw.split(',', ';', '\n')
            .map(::normalizeSha256Hex)
            .filter { it.length == 64 && it.all { ch -> ch in '0'..'9' || ch in 'A'..'F' } }
            .toSet()
    }

    fun normalizeSha256Hex(raw: String): String {
        return raw.replace(":", "")
            .replace(" ", "")
            .trim()
            .uppercase(Locale.ROOT)
    }

    fun computeCertSha256Hex(certBytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(certBytes)
        return buildString(digest.size * 2) {
            for (b in digest) {
                val hex = (b.toInt() and 0xFF).toString(16).uppercase(Locale.ROOT)
                if (hex.length == 1) append('0')
                append(hex)
            }
        }
    }

    fun evaluateIntegrity(
        observedPackageName: String,
        observedCertDigests: Set<String>,
        expectedPackageName: String = EXPECTED_PACKAGE_NAME,
        expectedCertDigests: Set<String> = emptySet(),
        isDebuggable: Boolean = false,
        installerPackage: String? = null,
        requirePlayStoreInstaller: Boolean = false
    ): IntegrityReport {
        val normalizedObserved = observedCertDigests
            .map(::normalizeSha256Hex)
            .filter { it.isNotEmpty() }
            .toSet()
        val normalizedExpected = expectedCertDigests
            .map(::normalizeSha256Hex)
            .filter { it.isNotEmpty() }
            .toSet()

        val issues = linkedSetOf<IntegrityIssue>()

        if (observedPackageName != expectedPackageName) {
            issues += IntegrityIssue.PACKAGE_NAME_MISMATCH
        }

        if (normalizedObserved.isEmpty()) {
            issues += IntegrityIssue.NO_SIGNING_CERTIFICATE
        } else if (normalizedExpected.isNotEmpty() && normalizedObserved.none { it in normalizedExpected }) {
            issues += IntegrityIssue.SIGNING_CERTIFICATE_MISMATCH
        }

        if (isDebuggable) {
            issues += IntegrityIssue.DEBUGGABLE_BUILD
        }

        if (requirePlayStoreInstaller && installerPackage != PLAY_STORE_INSTALLER) {
            issues += IntegrityIssue.UNOFFICIAL_INSTALLER
        }

        val trusted = issues.none {
            it == IntegrityIssue.PACKAGE_NAME_MISMATCH ||
                it == IntegrityIssue.NO_SIGNING_CERTIFICATE ||
                it == IntegrityIssue.SIGNING_CERTIFICATE_MISMATCH ||
                (requirePlayStoreInstaller && it == IntegrityIssue.UNOFFICIAL_INSTALLER)
        }

        return IntegrityReport(
            isReleaseTrusted = trusted,
            observedPackageName = observedPackageName,
            observedCertSha256 = normalizedObserved,
            installerPackage = installerPackage,
            issues = issues
        )
    }

    fun checkInstalledPackage(
        context: Context,
        expectedCertDigests: Set<String> = emptySet(),
        requirePlayStoreInstaller: Boolean = false
    ): IntegrityReport {
        val pm = context.packageManager
        val pkgName = context.packageName
        val isDebuggable = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

        val certDigests = readSigningCertDigests(pm, pkgName)
        val installer = readInstallerPackage(pm, pkgName)

        val report = evaluateIntegrity(
            observedPackageName = pkgName,
            observedCertDigests = certDigests,
            expectedPackageName = EXPECTED_PACKAGE_NAME,
            expectedCertDigests = expectedCertDigests,
            isDebuggable = isDebuggable,
            installerPackage = installer,
            requirePlayStoreInstaller = requirePlayStoreInstaller
        )
        lastReport = report
        return report
    }

    @Suppress("DEPRECATION")
    private fun readSigningCertDigests(pm: PackageManager, pkgName: String): Set<String> {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(pkgName, PackageManager.GET_SIGNING_CERTIFICATES)
                val signingInfo = info.signingInfo ?: return emptySet()
                val signers = if (signingInfo.hasMultipleSigners()) {
                    signingInfo.apkContentsSigners
                } else {
                    signingInfo.signingCertificateHistory
                }
                signers?.map { computeCertSha256Hex(it.toByteArray()) }?.toSet().orEmpty()
            } else {
                val info = pm.getPackageInfo(pkgName, PackageManager.GET_SIGNATURES)
                info.signatures?.map { computeCertSha256Hex(it.toByteArray()) }?.toSet().orEmpty()
            }
        } catch (_: Exception) {
            emptySet()
        }
    }

    @Suppress("DEPRECATION")
    private fun readInstallerPackage(pm: PackageManager, pkgName: String): String? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                pm.getInstallSourceInfo(pkgName).installingPackageName
            } else {
                pm.getInstallerPackageName(pkgName)
            }
        } catch (_: Exception) {
            null
        }
    }
}
