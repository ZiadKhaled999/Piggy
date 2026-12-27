# 2026-12-27 — Full CI Test Suite, 500K Fuzz Tests, and Maestro E2E Flows

## Summary
- Added `.github/workflows/test-suit.yml` running on `pull_request` (`main`) and `workflow_dispatch` (`fuzz_iterations`, default `100000`).
  - `static-and-fuzz`: dynamically checks and runs `ktlintCheck` / `detekt` / `koverXmlReport` when configured, runs `:app:testDebugUnitTest` with `FUZZ_ITERATIONS`, and uploads `jvm-reports`.
  - `compose-and-maestro`: builds `:app:assembleDebug` and `:app:assembleAndroidTest`, runs `.maestro/flows/` on an API 34 `x86_64` Pixel 7 emulator via `reactivecircus/android-emulator-runner@v2`, exports `reports/maestro.xml`, and uploads `maestro-reports`.
  - `firebase-robo`: runs on `workflow_dispatch` when `secrets.GCP_SA_KEY` is configured (Pixel 7 / `panther` API 34, `ar_EG`).
  - `generate-md-report`: runs `if: always()`, builds `report.md` from all downloaded JUnit XML (and optional Kover XML) via `.github/scripts/generate_test_report.py`, appends to `$GITHUB_STEP_SUMMARY`, and uploads `piggy-ledger-report-md` (no SMTP/SendGrid).
- Added deterministic JVM property/fuzz tests in `app/src/test/java/com/oryno/piggy_ledger/fuzz/FinancialPropertyFuzzTest.kt` (5 properties × `FUZZ_ITERATIONS`, default `500,000` cases).
- Added 3 Maestro flows under `.maestro/flows/` for savings goal creation, expense transaction entry, and `ar-EG`/`en` locale toggling (noting `Theme.kt` is currently light-theme-only).
- Added `AppIntegrityChecker` (`security/AppIntegrityChecker.kt`) wired silently into `PiggyLedgerApplication.onCreate()` (off the main thread) reading `BuildConfig.PLAY_SIGNING_CERT_SHA256` injected via `.env.example` and `.github/workflows/build-aab.yml` (`secrets.PLAY_SIGNING_CERT_SHA256`).
- Enabled RevenueCat `EntitlementVerificationMode.INFORMATIONAL`, rejected `VerificationResult.FAILED` and tampered release builds across `PiggyLedgerViewModel`, `PaywallBillingController`, `RevenueCatRemotePaywall`, and `SettingsScreen`, and removed the `active || isPremiumState` override in `SettingsScreen`.
- Added `AntiTamperAndHardeningTest` and `.github/scripts/check_apk_hardening.py` wired into `.github/workflows/test-suit.yml` (`anti-tamper-reports`).

## Verification
- `FUZZ_ITERATIONS=100000 ./gradlew :app:testDebugUnitTest --tests "com.oryno.piggy_ledger.fuzz.FinancialPropertyFuzzTest" --rerun-tasks -Djava.awt.headless=true` passed (5/5 tests, 500K cases in 22.85s test runtime).
- `python3 .github/scripts/check_apk_hardening.py --repo . --output /tmp/anti-tamper.xml` passed (7/7 checks, including APK archive inspection).
- `AntiTamperAndHardeningTest`, `Batch4PrivacyAndSecurityTest`, and paywall unit tests passed via `:app:testDebugUnitTest`.
- Dry-ran `.github/scripts/generate_test_report.py` on the generated JUnit XML and verified `report.md` output.
