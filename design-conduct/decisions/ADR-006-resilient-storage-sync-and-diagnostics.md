# ADR-006: Resilient Local-First Storage, Tombstone Sync & Sync Diagnostics

- **Status**: Accepted
- **Date / Era**: 2026-10-09 to 2026-12-22
- **Sources**: `[owner-doc: changelog/2026-12-09_piggysync_upgrade_and_schema_parity.md]`, `[changelog/fixes: 00_diagnosis.md, 02_fix_log.md]`, `[crash-fix: changelog/first_install_crash_fixes/{00_overview,01_datastore_corruption_handler,02_backup_rules,03_room_v21_and_corrupt_db,04_startup_guards_and_sdk_keys,05_onboarding_shown_again}.md]`, `[code] data/PiggyLedgerDatabase.kt`, `[code] ui/SettingsScreen.kt`, `[git: NOT FOUND]`

## Context
Two systemic failure clusters undermined user trust without touching look-and-feel:
1. **First-Install Play Crash Loops**: Empty `backup_rules.xml` / `data_extraction_rules.xml` restored partial WorkManager/SQLite WAL sidecars onto new installs; DataStore `preferences_pb` lacked corruption recovery; Room v21 skipped `MIGRATION_20_21` and opened lazily; unguarded SDK init crashed on `.env.example` placeholder keys; and fire-and-forget onboarding navigation lost completion flags before persistence (`[crash-fix: 00_overview.md]`).
2. **Silent Cross-Device Sync Loss & Concurrent Overwrites**: Dead `DELETE /sync/delete` routes failed silently, `@Transient appCurrency` dropped currency sync, `REPLACE` WorkManager policies canceled pending syncs mid-typing, uncoordinated logout wipes raced with queued sync workers, and unguarded push acknowledgments could overwrite newer concurrent edits (`[changelog/fixes: 00_diagnosis.md, 02_fix_log.md]`).

## Decision
1. **Fail-Safe Startup & Self-Healing Persistence**:
   - Force SQLite open inside `PiggyLedgerDatabase.getInstance()` using `QuarantineAwareOpenHelperFactory` (quarantining corrupt DB/WAL/SHM/journal files before rebuild and rethrowing non-corruption errors); maintain explicit migrations (`MIGRATION_1_2`..`MIGRATION_29_30` at DB **v30**, no destructive fallback): `MIGRATION_28_29` creates `sync_rejections`, and `MIGRATION_29_30` adds `currency` and `countryCode` to `live_market_rates` (`[crash-fix: 03_room_v21_and_corrupt_db.md]`, `[code] AGENTS.md`).
   - Route DataStore through `ReplaceFileCorruptionHandler` + `safeData`, exclude volatile WorkManager/WAL/cache files in XML backup rules, guard Firebase/PostHog/RevenueCat/Clerk SDK initialization against missing/placeholder keys, and await DataStore commits via `onSaved` before navigating out of onboarding (`[crash-fix: 01,02,04,05]`).
2. **PiggySync SRS v1.0, Quarantine & User-Visible Diagnostics**:
   - Switch deletes to tombstone (`is_deleted = 1`) upserts, restore currency sync, schedule `KEEP` + `CONNECTED` backoff workers, add HTTP `413` batch halving + `401` token refresh + FR-7 orphan quarantine, mark `404` as non-transient (`ApiClient.isTransientHttpStatus`), and serialize wipes/auto-debits inside `SyncManager.withSyncLock`.
   - Record rejected pushes in `sync_rejections` instead of marking them synced; guard `markAccepted` row-by-row with pushed `rawUpdatedAtByKey` timestamps inside a single transaction (`mark*SyncedIfUnchanged`), clear prior rejections with `deleteSyncRejectionIfVersion` (`rejectedUpdatedAt <= :rejectedUpdatedAt`), and defer pull checkpoint advancement until after the apply transaction commits (`[changelog/fixes: 02_fix_log.md]`).
   - Surface sync health and `sync_rejections` quarantine counts directly in UI via `SettingsMode.SYNC_DIAGNOSTICS` (`[owner-doc: changelog/2026-12-09_piggysync_upgrade_and_schema_parity.md]`, `[code] ui/SettingsScreen.kt`).

## Evolution & Evidence
- Reconstructed completely from verified engineering logs under `changelog/fixes/`, `changelog/first_install_crash_fixes/`, and `changelog/2026-12-09_piggysync_upgrade_and_schema_parity.md`; commit `7c3ecf0` is referenced inside `03_room_v21_and_corrupt_db.md`, though full `.git` history is absent in this repo (`[git: NOT FOUND]`).

## Consequences & Drift
- **Positive**: Eliminates launch crash loops, guarantees onboarding durability, prevents concurrent-edit sync loss, quarantines rejected pushes transparently, and exposes sync diagnostics inside Settings (`BackupSettingsView` -> `SYNC_DIAGNOSTICS`).
- **UX Watchpoint**: Ensure `BackupSettingsView` replaces remaining English fallback strings (`L121,134,396`) with localized resources (`[code]`, see `conduct/feedback.md`).
