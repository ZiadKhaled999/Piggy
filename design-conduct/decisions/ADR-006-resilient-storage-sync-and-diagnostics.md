# ADR-006: Resilient Local-First Storage, Tombstone Sync & Sync Diagnostics

- **Status**: Accepted
- **Date / Era**: 2026-10-09 to 2026-12-09
- **Sources**: `[owner-doc: changelog/2026-12-09_piggysync_upgrade_and_schema_parity.md]`, `[fixes: 00_diagnosis.md, 02_fix_log.md]`, `[crash-fix: 00_overview.md, 01_datastore_corruption_handler.md, 02_backup_rules.md, 03_room_v21_and_corrupt_db.md, 04_startup_guards_and_sdk_keys.md, 05_onboarding_shown_again.md]`, `[code] data/PiggyLedgerDatabase.kt`, `[code] ui/SettingsScreen.kt`, `[git: NOT FOUND]`

## Context
Two systemic failure clusters undermined user trust without touching look-and-feel:
1. **First-Install Play Crash Loops**: Empty `backup_rules.xml` / `data_extraction_rules.xml` restored partial WorkManager/SQLite WAL sidecars onto new installs; DataStore `preferences_pb` lacked corruption recovery; Room v21 skipped `MIGRATION_20_21` and opened lazily; unguarded SDK init crashed on `.env.example` placeholder keys; and fire-and-forget onboarding navigation lost completion flags before persistence (`[crash-fix: 00_overview.md]`).
2. **Silent Cross-Device Sync Loss**: Dead `DELETE /sync/delete` routes failed silently, `@Transient appCurrency` dropped currency sync, `REPLACE` WorkManager policies canceled pending syncs mid-typing, and uncoordinated logout wipes raced with queued sync workers (`[fixes: 00_diagnosis.md]`).

## Decision
1. **Fail-Safe Startup & Self-Healing Persistence**:
   - Force SQLite open inside `PiggyLedgerDatabase.getInstance()`, rebuilding corrupt files automatically; maintain explicit migrations (`MIGRATION_1_2`..`MIGRATION_25_26` at DB v26, no destructive fallback) (`[crash-fix: 03_room_v21_and_corrupt_db.md]`, `[code] AGENTS.md`).
   - Route DataStore through `ReplaceFileCorruptionHandler` + `safeData`, exclude volatile WorkManager/WAL/cache files in XML backup rules, guard Firebase/PostHog/RevenueCat/Clerk SDK initialization against missing/placeholder keys, and await DataStore commits via `onSaved` before navigating out of onboarding (`[crash-fix: 01,02,04,05]`).
2. **PiggySync SRS v1.0 & User-Visible Diagnostics**:
   - Switch deletes to tombstone (`is_deleted = 1`) upserts, restore currency sync, schedule `KEEP` + `CONNECTED` backoff workers, add HTTP `413` batch halving + `401` token refresh + FR-7 orphan quarantine, and react to connectivity restoration immediately (`[owner-doc: changelog/2026-12-09_piggysync_upgrade_and_schema_parity.md]`, `[fixes: 02_fix_log.md]`).
   - Surface sync health directly in UI via `SettingsMode.SYNC_DIAGNOSTICS` (per-table counts, last push/pull metrics, repair/reset sheet, and CSV error logging) (`[owner-doc: changelog/2026-12-09_piggysync_upgrade_and_schema_parity.md]`, `[code] ui/SettingsScreen.kt`).

## Evolution & Evidence
- Reconstructed completely from verified engineering logs under `fixes/`, `first_install_crash_fixes/`, and `changelog/2026-12-09_piggysync_upgrade_and_schema_parity.md`; commit `7c3ecf0` is referenced inside `03_room_v21_and_corrupt_db.md`, though full `.git` history is absent in this repo (`[git: NOT FOUND]`).

## Consequences & Drift
- **Positive**: Eliminates launch crash loops, guarantees onboarding durability, and exposes transparent sync diagnostics inside Settings (`BackupSettingsView` -> `SYNC_DIAGNOSTICS`) instead of opaque silent failures.
- **UX Watchpoint**: Ensure `BackupSettingsView` replaces remaining English fallback strings (`L121,134,396`) with localized resources (`[code]`, see `conduct/feedback.md`).
