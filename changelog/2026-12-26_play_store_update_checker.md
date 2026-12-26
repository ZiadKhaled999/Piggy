# About Screen Play Store Update Checker Overhaul (2026-12-26)

## Summary
Replaced the old `AboutScreen` update check—which could silently report "You're up to date!" on errors, timeouts, `UNKNOWN` Play Core states, or wrong HTML regex matches—with a dedicated `PlayStoreUpdateChecker` that queries both Play Core In-App Updates and Google Play's live listing payload in parallel.

## Changes
- **`ui/PlayStoreUpdateChecker.kt`**:
  - Runs Play Core (`AppUpdateManager.appUpdateInfo`, handling `UPDATE_AVAILABLE`, `DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS`, `UPDATE_NOT_AVAILABLE`, and `UNKNOWN`) in parallel with Google Play web listing fetch (`ds:5` payload, `softwareVersion` JSON-LD/microdata, and strict dated version stamps) with bounded timeouts and a shared `OkHttpClient`.
  - Normalizes and compares both `MAJOR.MINOR.PATCH.YYYYMMDD` and `MAJOR.MINOR.PATCH.YYYY.MM.DD` version strings accurately.
  - Returns an explicit `PlayUpdateCheckResult` sealed result (`UpdateAvailable`, `UpToDate` with `isAheadOfPlayStore`, or `UnableToCheck`) so failures never falsely claim the app is up to date.
  - Surfaces a newer live Play Store web version even if Play Core's local cache temporarily reports `UPDATE_NOT_AVAILABLE`.
- **`ui/AboutScreen.kt` & `strings.xml` (`en`, `ar`, `ar-rEG`)**:
  - Updated the result bottom sheet to display **Google Play** vs **Installed** versions clearly across **Up to Date** (with an ahead-of-store note when applicable), **Update Available** (with a direct **Update on Google Play** CTA), and **Couldn't Check** (with **Retry** and **Open Play Store** actions).
- **`test/.../PlayStoreUpdateCheckerTest.kt`**:
  - Added 5 unit test cases covering dotted vs compact date comparison, `ds:5` extraction vs unrelated OS arrays, JSON-LD parsing, honest failure handling, stale cache override, ahead-of-store detection, and in-progress updates.
