# AGENTS.md

## Build & test

- JDK target 17; Gradle 9.3.1 wrapper. Android SDK is provided via `ANDROID_SDK_ROOT` in cloud environments (never create or edit `local.properties`).
- `./gradlew :app:assembleDebug` — debug build.
- `./gradlew :app:testDebugUnitTest` — unit tests (Robolectric + Room in-memory).
- `./gradlew :app:testDebugUnitTest --tests "com.oryno.piggy_ledger.SmsParsingAndMatchingTest"` — single class.
- `./gradlew :app:lintDebug` — lint.
- `./gradlew bundleRelease` — release bundle (CI uses `gradle bundleRelease`).
- Secrets plugin reads `.env` (default `.env.example`). Builds pass without `.env`; keys fall back to placeholders and the app disables those SDKs.
- No `google-services.json` is committed; the google-services plugin is set to `WARN`. Firebase/Crashlytics init is guarded in `PiggyLedgerApplication`.

## Architecture

- Single module `:app`, package `com.oryno.piggy_ledger`.
- Room DB is at version 30 in `data/PiggyLedgerDatabase.kt`; migrations `MIGRATION_1_2` … `MIGRATION_29_30` are all registered (`MIGRATION_28_29` adds `sync_rejections`, `MIGRATION_29_30` adds `currency` and `countryCode` to `live_market_rates`). Add a migration for any schema change — do not rely on `fallbackToDestructiveMigration()`.
- `getInstance()` forces the SQLite open via `QuarantineAwareOpenHelperFactory` and quarantines corrupt DB/WAL/SHM/journal files before rebuilding; non-corruption exceptions are rethrown untouched.
- DataStore `user_prefs` uses `ReplaceFileCorruptionHandler` and a `safeData` stream; route reads through it.
- Backup/extraction rules (`res/xml/backup_rules.xml`, `data_extraction_rules.xml`) exclude WorkManager DB, WAL sidecars, and caches. Keep those excludes when editing backup config.
- Cloud sync is tombstone-based: `is_deleted` rows push through normal upserts. The `DELETE /sync/delete` route is dead. `deleteAccount`/`deleteGoal` must call `triggerSync()`; `wipeLocalData()` cancels sync workers and runs inside `SyncManager.withSyncLock`.
- Sync acceptance (`markAccepted`) uses timestamp-guarded `mark*SyncedIfUnchanged` updates inside one transaction, and `deleteSyncRejectionIfVersion` clears prior rejections where `rejectedUpdatedAt <= :rejectedUpdatedAt`.

## Conventions & gotchas

- Kotlin code style is `official`; configuration cache is enabled; Kotlin/KSP incremental compilation is disabled.
- `.env.example` placeholders contain `placeholder`; `PiggyLedgerApplication` treats those keys as missing for PostHog, RevenueCat, and Clerk.
- PostHog analytics and Session Replay remain enabled; route all replay masking exclusively through `piggyReplayMask`, `piggyReplayUnmask`, and `piggyAutocaptureIgnore` in `analytics/PiggyAnalytics.kt` (do not scatter raw `postHogMask()` / `ph-no-capture` calls).
- Clerk debug mode follows `BuildConfig.DEBUG`.
- Instrumented tests (`androidTest`) need a device/emulator; unit tests run under Robolectric (`@Config(sdk = [36])`).

## Reference docs

- `changelog/README.md` indexes all dated changelogs plus `changelog/fixes/` and `changelog/first_install_crash_fixes/` (verified diagnosis and fix notes for sync, startup, backup, Room, security, and onboarding). Read them before changing those areas.
- `design-conduct/INDEX.md` documents the PiggyUI design system, screens, behavioral conduct rules, and ADRs.