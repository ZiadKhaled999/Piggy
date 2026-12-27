# 2026-12-27 — Full CI Test Suite, 500K Fuzz Tests, and Maestro E2E Flows

## Summary
- Added `.github/workflows/test-suit.yml` running on `pull_request` (`main`) and `workflow_dispatch` (`fuzz_iterations`, default `100000`).
  - `static-and-fuzz`: dynamically checks and runs `ktlintCheck` / `detekt` / `koverXmlReport` when configured, runs `:app:testDebugUnitTest` with `FUZZ_ITERATIONS`, and uploads `jvm-reports`.
  - `compose-and-maestro`: builds `:app:assembleDebug` and `:app:assembleAndroidTest`, runs `.maestro/flows/` on an API 34 `x86_64` Pixel 7 emulator via `reactivecircus/android-emulator-runner@v2`, exports `reports/maestro.xml`, and uploads `maestro-reports`.
  - `firebase-robo`: runs on `workflow_dispatch` when `secrets.GCP_SA_KEY` is configured (Pixel 7 / `panther` API 34, `ar_EG`).
  - `generate-md-report`: runs `if: always()`, builds `report.md` from all downloaded JUnit XML (and optional Kover XML) via `.github/scripts/generate_test_report.py`, appends to `$GITHUB_STEP_SUMMARY`, and uploads `piggy-ledger-report-md` (no SMTP/SendGrid).
- Added deterministic JVM property/fuzz tests in `app/src/test/java/com/oryno/piggy_ledger/fuzz/FinancialPropertyFuzzTest.kt` (5 properties × `FUZZ_ITERATIONS`, default `500,000` cases).
- Added 3 Maestro flows under `.maestro/flows/` for savings goal creation, expense transaction entry, and `ar-EG`/`en` locale toggling (noting `Theme.kt` is currently light-theme-only).

## Verification
- `FUZZ_ITERATIONS=100000 ./gradlew :app:testDebugUnitTest --tests "com.oryno.piggy_ledger.fuzz.FinancialPropertyFuzzTest" --rerun-tasks -Djava.awt.headless=true` passed (5/5 tests, 500K cases in 22.85s test runtime).
- Dry-ran `.github/scripts/generate_test_report.py` on the generated JUnit XML and verified `report.md` output.
