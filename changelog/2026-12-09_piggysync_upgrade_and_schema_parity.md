# Changelog — 2026-12-09 (PiggySync SRS v1.0 Upgrade, Instant Connectivity Sync & 16-Table Schema Parity)

## Summary
Upgraded the PiggySync batch sync layer to full SRS v1.0 compliance, extended sync parity across all 16 user-owned synced tables (adding Wealth Assets, Subscriptions, Journal Entries, Postings, and SMS/Notification deduplication fields), eliminated connectivity reconnect latency for immediate background/foreground syncing, added an in-app **Cloud Sync & Diagnostics** screen, updated `/neon_schema.sql` for Neon PostgreSQL, and verified the full suite with Robolectric tests.

---

## Changes

### 1. PiggySync Core Engine & Protocol (`data/SyncBatchModels.kt`, `data/SyncCheckpointStore.kt`, `data/ApiClient.kt`, `service/SyncManager.kt`)
- **Full SRS v1.0 Wire Contract**: Added `SyncChange` (both push and pull/conflict entries), `PushRequest.deviceId`, `RejectedChange`, `PushResponse.ok / serverTime / rejected`, `PullResponse.resetRequired`, `SyncRunStatus`, and persisted `SyncDiagnosticsSnapshot`.
- **Per-User, Per-Device Checkpoint & Diagnostics Store**: Persists a stable installation `deviceId`, user-scoped sequence checkpoints (`ck_$userId`), logout cleanup (`clear(userId)` / `clearAll()`), and last run diagnostics (`saveDiagnostics` / `loadDiagnostics`).
- **Typed Network Error Handling & Retry**: Added `ApiSyncResult<T>` (`Success`, `HttpError`, `NetworkError`) with automatic `401` forced Clerk token refresh retry and `413 Payload Too Large` dynamic batch halving (`500` items / `4.5 MB` limits).
- **16-Table Parent-Before-Child Ordering**: Ordered push collection and server processing across `onboarding_answers`, `user_preferences`, `streak_dates`, `goals`, `accounts`, `loans`, `assets`, `subscriptions`, `journal_entries`, `transactions`, `loan_payments`, `account_transactions`, `pending_transactions`, `postings`, `ai_conversations`, and `ai_chat_messages`.
- **FR-7 Orphan Quarantine**: Filters and quarantines unsynced child rows with missing or soft-deleted parents (`transactions`, `loan_payments`, `account_transactions`, `subscriptions`, `postings`, `ai_chat_messages`) before push so broken references never stall sync loops.
- **LWW Merge, Tombstones & Full Resync (FR-5, FR-6, FR-10)**:
  - Pull only overwrites clean local rows (`isSynced == true && remote.updatedAt > local.updatedAt`), while `conflicts[]` and `rejected[]` from `POST /sync/push` resolve immediately.
  - Checkpoint advances only inside a successful Room transaction apply; `resetRequired=true` pushes pending edits first, clears only `isSynced=true` local rows, resets checkpoint to `0`, and pulls from `since=0`.
  - Applied pulled `user_preferences` directly to `UserPreferences` DataStore (`applyFromEntity`) and rebuilt streak state from `streak_dates`.
- **Testable Dependency Injection**: Extracted `SyncTransport` and `SyncAuthProvider` interfaces with in-process `Mutex` concurrency guard and live `diagnosticsFlow`.

### 2. DAO, System Accounts & Repository Sync Parity (`data/PiggyLedgerDao.kt`, `data/SystemAccountsHelper.kt`, `data/PiggyLedgerRepository.kt`, `data/StreakManager.kt`, `service/TransactionIngestor.kt`, `ai/AiChatRepository.kt`, `domain/usecase/*`, `ui/*ViewModel.kt`)
- **System Template Exclusion**: Marked system template accounts (`SYS_UNCAT_EXPENSE_ID`, `SYS_UNCAT_INCOME_ID`, `SYS_OPENING_BALANCE_ID`) `isSynced = true` and excluded `isSystemAccount = 1` from `getUnsyncedAccounts()` so local ledger templates are never pushed.
- **Tombstone & Timestamp Discipline**: Replaced hard AI chat deletions with soft tombstones, ensured conversation pin toggles update `updatedAt` and reset `isSynced = false`, stamped `userId` / `updatedAt` / `isSynced = false` across `restoreFullBackup`, SMS/Notification ingestion (`TransactionIngestor`), `StreakManager`, `AiChatRepository`, `AcquireAssetUseCase`, `SellAssetUseCase`, `CreateTransferUseCase`, `WealthViewModel`, and `TransferViewModel`, and removed deprecated `deleteFromCloud` calls.
- **Bulk Attribution & Logout Hygiene**: Added `assignUserIdToAllUnownedRows()`, `getUnsyncedCountByTable()`, and `deleteSyncedRowsForFullResync()` in `PiggyLedgerDao`, and cleared sync checkpoints/diagnostics on `wipeLocalData()`.

### 3. Instant Connectivity & Background Scheduling (`service/SyncWorker.kt`, `PiggyLedgerApplication.kt`, `MainActivity.kt`)
- **WorkManager Configuration**: Standardized unique work name to `piggy-sync` with `ExistingWorkPolicy.APPEND_OR_REPLACE`, `NetworkType.CONNECTED`, expedited execution for immediate triggers, and periodic 6-hour sync.
- **Zero-Delay Internet Detection**: Removed `delay(2000)` in `PiggyLedgerApplication.registerNetworkCallback()`, listened for both `onAvailable` and `onCapabilitiesChanged` (`NET_CAPABILITY_VALIDATED`), removed premature `clearFullResyncFlag` on launch, and triggered `SyncWorker.triggerInstantOnConnectivity(this)` on network validation as well as `MainActivity.onResume()`.
- **Immediate Debounced Flush**: Added `triggerImmediateCoalesced(context)` (150ms coalesced foreground push/pull when authenticated & online) alongside WorkManager enqueueing.

### 4. Cloud Sync & Diagnostics UI (`ui/SyncDiagnosticsView.kt`, `ui/Screens.kt`, `ui/SettingsScreen.kt`, `ui/PiggyLedgerApp.kt`, `ui/PiggyLedgerViewModel.kt`, `res/values*/strings.xml`)
- Added `SettingsMode.SYNC_DIAGNOSTICS` accessible from both the navigation drawer and Settings screen.
- Displays live sync state (`Idle`, `Syncing`, `Synced`, `Offline`, `Auth Error`, `Transient Error`, `Failed`), current user checkpoint, device ID, pending local row counts per table, last run push/pull/conflict/quarantine stats, **Sync Now** trigger, and **Force Full Resync** confirmation dialog (localized in English and Arabic).

### 5. Neon PostgreSQL Schema (`/neon_schema.sql`)
- Added `"sourceKey"`, `reference`, `"duplicateGroupId"`, and `"needsReview"` to `account_transactions` and `pending_transactions` (plus `source` and `"notificationPackage"` on `pending_transactions`).
- Added `"userId"` on `postings` with idempotent backfill from parent `journal_entries`.
- Added idempotent `ALTER TABLE ... ADD COLUMN IF NOT EXISTS` statements for all newly added Room columns (`goals`, `loans`, `accounts`, `postings`, `account_transactions`, `pending_transactions`).
- Created `sync_changes` (`seq BIGSERIAL PRIMARY KEY`, `idx_sync_changes_user_seq`, `ux_sync_changes_idempotent`, RLS policy) and idempotent `INSERT INTO sync_changes ... ON CONFLICT DO NOTHING` backfill queries for all 16 synced tables.

### 6. Tests (`test/.../service/SyncWorkerTest.kt`, `test/.../service/PiggySyncManagerTest.kt`)
- Updated `SyncWorkerTest` to assert `piggy-sync`, test `flagFullResync()`, and pin `@Config(sdk = [35])`.
- Added `PiggySyncManagerTest` covering parent-before-child ordering + system account exclusion + user attribution, FR-7 orphan quarantine, `conflicts[]` + `rejected[]` convergence, two-page LWW pull preserving dirty local edits + tombstones + prefs/streak rebuild, `resetRequired` full resync, HTTP `413` halving, HTTP `401` token refresh retry, and checkpoint safety on pull failure.
- Verified full project compilation (`compile_applet`) and `./gradlew :app:testDebugUnitTest` passing cleanly.
