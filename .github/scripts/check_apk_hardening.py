#!/usr/bin/env python3
"""Static anti-reverse-engineering, anti-tamper, and release hardening audit.

Outputs a standard JUnit XML file so results integrate directly into
generate_test_report.py and GitHub's report.md artifact.
"""

from __future__ import annotations

import argparse
import os
import re
import sys
import time
import zipfile
import xml.etree.ElementTree as ET
from dataclasses import dataclass
from pathlib import Path
from typing import List, Optional, Tuple


@dataclass
class CheckResult:
    name: str
    passed: bool
    duration_s: float
    message: str = ""
    details: str = ""


SECRET_PATTERNS: List[Tuple[str, re.Pattern[str]]] = [
    ("Google API Key", re.compile(r"AIza[0-9A-Za-z\-_]{35}")),
    ("Private Key Block", re.compile(r"-----BEGIN (?:RSA |EC |DSA |OPENSSH )?PRIVATE KEY-----")),
    ("GitHub Token", re.compile(r"\b(?:ghp|gho|ghu|ghs|ghr)_[A-Za-z0-9]{30,}\b")),
    ("OpenAI/Groq-style Secret Key", re.compile(r"\bsk-(?:proj-|live-)?[A-Za-z0-9]{24,}\b")),
]


def run_check(name: str, fn) -> CheckResult:
    start = time.monotonic()
    try:
        ok, msg, details = fn()
    except Exception as exc:  # pragma: no cover
        ok, msg, details = False, f"Audit error: {exc}", ""
    return CheckResult(name=name, passed=ok, duration_s=time.monotonic() - start, message=msg, details=details)


def check_r8_and_shrinking(repo: Path) -> Tuple[bool, str, str]:
    gradle = repo / "app" / "build.gradle.kts"
    if not gradle.exists():
        return False, "Missing app/build.gradle.kts", ""
    text = gradle.read_text(encoding="utf-8", errors="ignore")
    idx = text.find("release {")
    if idx < 0:
        return False, "Could not locate release buildType block", ""
    block = text[idx : idx + 1500]
    missing = []
    if "isMinifyEnabled = true" not in block:
        missing.append("isMinifyEnabled = true")
    if "isShrinkResources = true" not in block:
        missing.append("isShrinkResources = true")
    if "proguardFiles(" not in block:
        missing.append("proguardFiles(...)")
    if missing:
        return False, f"Release hardening missing: {', '.join(missing)}", block[:500]
    return True, "Release R8 minification and resource shrinking are enabled.", ""


def check_proguard_rules(repo: Path) -> Tuple[bool, str, str]:
    pg = repo / "app" / "proguard-rules.pro"
    if not pg.exists():
        return False, "Missing app/proguard-rules.pro", ""
    lines = [ln.strip() for ln in pg.read_text(encoding="utf-8", errors="ignore").splitlines()]
    active = [ln for ln in lines if ln and not ln.startswith("#")]
    bad = []
    for ln in active:
        if ln.startswith(("-dontobfuscate", "-dontshrink", "-dontoptimize")):
            bad.append(ln)
        if ln.startswith("-keep class com.oryno.piggy_ledger.**"):
            bad.append(ln)
    if bad:
        return False, "Weak ProGuard/R8 rules weaken reverse-engineering defense.", "\n".join(bad)
    if "-assumenosideeffects class android.util.Log" not in "\n".join(active):
        return False, "Expected Log.v/d/i stripping rule (-assumenosideeffects class android.util.Log).", ""
    return True, "ProGuard/R8 rules keep obfuscation/shrinking intact and strip debug logs.", ""


def check_manifest_flags(repo: Path) -> Tuple[bool, str, str]:
    manifest = repo / "app" / "src" / "main" / "AndroidManifest.xml"
    if not manifest.exists():
        return False, "Missing AndroidManifest.xml", ""
    text = manifest.read_text(encoding="utf-8", errors="ignore")
    findings = []
    if re.search(r'android:debuggable\s*=\s*"true"', text):
        findings.append('android:debuggable="true" is hardcoded in main manifest')
    if re.search(r'android:usesCleartextTraffic\s*=\s*"true"', text):
        findings.append('android:usesCleartextTraffic="true" allows plaintext HTTP interception')
    if re.search(r'android:testOnly\s*=\s*"true"', text):
        findings.append('android:testOnly="true" is hardcoded in main manifest')
    if findings:
        return False, "Insecure manifest flag(s) detected.", "\n".join(findings)
    return True, "Main manifest has no hardcoded debuggable, cleartext, or testOnly flags.", ""


def check_no_hardcoded_secrets(repo: Path) -> Tuple[bool, str, str]:
    src_dir = repo / "app" / "src" / "main"
    if not src_dir.exists():
        return False, "Missing app/src/main", ""
    hits: List[str] = []
    exts = {".kt", ".java", ".xml", ".json", ".properties", ".txt"}
    for path in sorted(src_dir.rglob("*")):
        if not path.is_file() or path.suffix.lower() not in exts:
            continue
        content = path.read_text(encoding="utf-8", errors="ignore")
        for label, pat in SECRET_PATTERNS:
            for match in pat.finditer(content):
                snippet = match.group(0)
                if "placeholder" in snippet.lower() or "example" in snippet.lower():
                    continue
                rel = path.relative_to(repo)
                hits.append(f"{rel}: {label} (redacted, len={len(snippet)})")
    if hits:
        return False, f"Detected {len(hits)} potential hardcoded secret literal(s).", "\n".join(hits[:25])
    return True, "No hardcoded API key or private key literals found in app/src/main.", ""


def check_entitlement_fail_closed(repo: Path) -> Tuple[bool, str, str]:
    targets = [
        repo / "app" / "src" / "main" / "java" / "com" / "oryno" / "piggy_ledger" / "data" / "UserPreferences.kt",
        repo / "app" / "src" / "main" / "java" / "com" / "oryno" / "piggy_ledger" / "ui" / "paywall" / "PaywallBillingController.kt",
        repo / "app" / "src" / "main" / "java" / "com" / "oryno" / "piggy_ledger" / "ui" / "paywall" / "RevenueCatRemotePaywall.kt",
        repo / "app" / "src" / "main" / "java" / "com" / "oryno" / "piggy_ledger" / "ui" / "SettingsScreen.kt",
    ]
    findings = []
    for path in targets:
        if not path.exists():
            findings.append(f"Missing entitlement file: {path.relative_to(repo)}")
            continue
        text = path.read_text(encoding="utf-8", errors="ignore")
        if re.search(r"prefs\[IS_PREMIUM\]\s*\?:\s*true", text):
            findings.append(f"{path.name}: IS_PREMIUM defaults to true")
        if re.search(r"prefs\[IS_LIFETIME_PREMIUM\]\s*\?:\s*true", text):
            findings.append(f"{path.name}: IS_LIFETIME_PREMIUM defaults to true")
        if re.search(r"fun\s+hasActiveProEntitlement\([^)]*\)\s*:\s*Boolean\s*\{\s*return\s+true\b", text):
            findings.append(f"{path.name}: hasActiveProEntitlement unconditionally returns true")
        if path.name == "SettingsScreen.kt" and "isPro = active || isPremiumState" in text:
            findings.append("SettingsScreen.kt: trusts local cached isPremiumState over fresh RevenueCat response")
    if findings:
        return False, "Entitlement fail-open pattern detected.", "\n".join(findings)
    return True, "Entitlement defaults and checks fail closed.", ""


def check_integrity_helper_present(repo: Path) -> Tuple[bool, str, str]:
    helper = repo / "app" / "src" / "main" / "java" / "com" / "oryno" / "piggy_ledger" / "security" / "AppIntegrityChecker.kt"
    app_cls = repo / "app" / "src" / "main" / "java" / "com" / "oryno" / "piggy_ledger" / "PiggyLedgerApplication.kt"
    if not helper.exists():
        return False, "Missing AppIntegrityChecker.kt", ""
    text = helper.read_text(encoding="utf-8", errors="ignore")
    required = ["SIGNING_CERTIFICATE_MISMATCH", "PACKAGE_NAME_MISMATCH", "computeCertSha256Hex", "parseConfiguredCertDigests"]
    missing = [r for r in required if r not in text]
    if missing:
        return False, f"AppIntegrityChecker missing: {', '.join(missing)}", ""
    if app_cls.exists():
        app_text = app_cls.read_text(encoding="utf-8", errors="ignore")
        if "entitlementVerificationMode" not in app_text:
            return False, "PiggyLedgerApplication.kt missing RevenueCat entitlementVerificationMode", ""
        if "AppIntegrityChecker.checkInstalledPackage" not in app_text:
            return False, "PiggyLedgerApplication.kt does not call AppIntegrityChecker.checkInstalledPackage", ""
    return True, "AppIntegrityChecker and RevenueCat verification are wired in startup.", ""


def check_apk_archive_if_present(repo: Path) -> Tuple[bool, str, str]:
    apks = sorted((repo / "app" / "build" / "outputs" / "apk").rglob("*.apk"))
    if not apks:
        return True, "No built APK found yet (source hardening checks still passed).", ""
    issues = []
    checked = []
    for apk in apks:
        try:
            with zipfile.ZipFile(apk, "r") as zf:
                names = set(zf.namelist())
                dex_files = sorted(n for n in names if n.endswith(".dex"))
                if not dex_files:
                    issues.append(f"{apk.name}: no DEX files found")
                has_meta_sig = any(n.startswith("META-INF/") and n.endswith((".RSA", ".DSA", ".EC")) for n in names)
                is_signed_v1 = has_meta_sig
                # v2/v3 APK Signing Block is outside zip central directory, so only check assets/res leakage here
                suspicious_assets = [n for n in names if n.startswith("assets/") and n.lower().endswith((".keystore", ".jks", ".p12", ".pem", ".key", ".env"))]
                if suspicious_assets:
                    issues.append(f"{apk.name}: sensitive file(s) bundled in assets: {suspicious_assets}")
                checked.append(f"{apk.name} ({len(dex_files)} dex, v1_sig={is_signed_v1})")
        except zipfile.BadZipFile as exc:
            issues.append(f"{apk.name}: corrupt APK archive ({exc})")
    if issues:
        return False, "APK archive hardening check failed.", "\n".join(issues)
    return True, f"Inspected {len(checked)} APK archive(s): {', '.join(checked)}", ""


def write_junit_xml(results: List[CheckResult], output_path: Path) -> None:
    failures = sum(1 for r in results if not r.passed)
    total_time = sum(r.duration_s for r in results)

    suite = ET.Element(
        "testsuite",
        attrib={
            "name": "com.oryno.piggy_ledger.security.AntiTamperHardeningAudit",
            "tests": str(len(results)),
            "failures": str(failures),
            "errors": "0",
            "skipped": "0",
            "time": f"{total_time:.3f}",
        },
    )

    for r in results:
        tc = ET.SubElement(
            suite,
            "testcase",
            attrib={
                "classname": "com.oryno.piggy_ledger.security.AntiTamperHardeningAudit",
                "name": r.name,
                "time": f"{r.duration_s:.3f}",
            },
        )
        if not r.passed:
            fail = ET.SubElement(tc, "failure", attrib={"message": r.message})
            fail.text = r.details or r.message

    output_path.parent.mkdir(parents=True, exist_ok=True)
    tree = ET.ElementTree(suite)
    ET.indent(tree, space="  ")
    tree.write(output_path, encoding="utf-8", xml_declaration=True)


def main() -> int:
    parser = argparse.ArgumentParser(description="Run static anti-tamper & APK hardening checks.")
    parser.add_argument("--repo", default=".", help="Repository root directory.")
    parser.add_argument("--output", default="reports/anti-tamper.xml", help="Output JUnit XML path.")
    args = parser.parse_args()

    repo = Path(args.repo).resolve()
    checks = [
        ("r8_minification_and_resource_shrinking", lambda: check_r8_and_shrinking(repo)),
        ("proguard_obfuscation_and_log_stripping", lambda: check_proguard_rules(repo)),
        ("manifest_no_debuggable_or_cleartext", lambda: check_manifest_flags(repo)),
        ("no_hardcoded_secrets_in_main_sources", lambda: check_no_hardcoded_secrets(repo)),
        ("entitlement_checks_fail_closed", lambda: check_entitlement_fail_closed(repo)),
        ("integrity_checker_helper_present", lambda: check_integrity_helper_present(repo)),
        ("apk_archive_no_bundled_keys_or_env", lambda: check_apk_archive_if_present(repo)),
    ]

    results = [run_check(name, fn) for name, fn in checks]
    out_path = Path(args.output)
    write_junit_xml(results, out_path)

    failed = 0
    for r in results:
        status = "PASS" if r.passed else "FAIL"
        print(f"[{status}] {r.name}: {r.message}")
        if r.details and not r.passed:
            print(r.details)
        if not r.passed:
            failed += 1

    print(f"Wrote {out_path} ({len(results)} checks, {failed} failed).")
    return 1 if failed > 0 else 0


if __name__ == "__main__":
    sys.exit(main())
