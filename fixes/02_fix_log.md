# Fix log (running — updated as work lands)

## Strategy

Backend is external, so all fixes are client-side and tombstone-first: make `is_deleted` push reliable instead of
depending on the dead `DELETE /sync/delete` route. `deleteFromCloud()` calls are kept (harmless, may start working
if backend adds the route) but no longer load-bearing. No Room schema change → no migration needed.

## Applied (2026-10-09)

- [x] F1 Worker reliability (`SyncWorker.kt`, triggers, `PiggyLedgerApplication.kt`)
  - `doWork()` returns `retry()` on `syncAll()==false` (max 3 attempts), `success()` when logged out.
  - New `scheduleOneTime()` (KEEP + `CONNECTED` + exponential backoff) and `schedulePeriodic()` (6h, KEEP).
  - `cancelAll()` for logout wipe race. `Repository.triggerSync()` + `UserPreferences.triggerSync()` delegate to it
    (REPLACE removed). App `onCreate` schedules periodic. Why KEEP: `syncAll()` flushes everything, so coalescing
    rapid writes into one pending job is correct and cheaper; REPLACE cancelled the queued job per keystroke.
- [x] F2 Transport hygiene (`ApiClient.kt`)
  - `HttpTimeout` 30s/15s/30s; `Logging` INFO in debug, NONE in release (was ALL — JWT/PII bodies in logcat).
- [x] F3 Delete reliability (`PiggyLedgerRepository.kt`, `PiggyLedgerViewModel.kt`)
  - `deleteAccount`/`deleteGoal` now `triggerSync()` (tombstone push enqueued); `deleteFromCloud` kept best-effort.
  - `wipeLocalData()` cancels sync workers before `clearAllTables()`.
- [x] F4 Currency (`Entities.kt`, `UserPreferences.kt`)
  - Removed `@Transient` on `appCurrency` (no migration — Room column already exists); restored apply-from-cloud.
- [x] F5 Onboarding dedup (`PiggyLedgerDao.kt`, `PiggyLedgerRepository.kt`)
  - New `getOnboardingAnswersByKey()`; saves reuse newest row id per key and tombstone older duplicates.
- [x] F6 Streak guards (`SyncManager.kt`, `StreakManager.kt`)
  - Pull gained the `updatedAt` guard like all other tables; prefs merge excludes `is_deleted` rows;
    `syncStreakToDb` tombstones dates removed from prefs.
- [x] F7 `updatedAt` bumps (`PiggyLedgerRepository.kt`)
  - `updateAccount` / `markLoanAsPaid` set `updatedAt=now` so LWW compares edit time.

## Verification

- [x] grep: no `ExistingWorkPolicy.REPLACE` / `LogLevel.ALL` left under `app/src/main/java`; all `scheduleOneTime`,
  `cancelAll`, tombstone, currency touchpoints present.
- [x] `git diff` reviewed per file (incl. repair of a mangled whitespace edit in `PiggyLedgerApplication.kt`).
- [ ] Full Gradle build/tests: NOT run — no Android SDK in this container (`NO_SDK`). Needs `./gradlew :app:assembleDebug`
  + unit tests on a dev machine before merge. Risk points to watch at build time: `HttpTimeout` plugin import
  (`io.ktor.client.plugins.HttpTimeout`, ktor 3.0.0 core), `runAttemptCount` availability, `catch (_e: …)` syntax.

## Applied (Batch 1 — Data Loss, Crashes, and Parse Error Resync)

- [x] **B1.1 Migration 26→27 orphaned postings (`PiggyLedgerDatabase.kt`)**
  - Wrapped `MIGRATION_26_27` subquery in `COALESCE(..., '')` so postings referencing missing journal entries do not fail the `NOT NULL` constraint on `postings.userId`.
  - Added `Batch1DataLossAndCrashTest.migration26To27_withOrphanedPostings_fillsEmptyUserIdAndOpensValidV28Db` covering live/tombstoned postings with missing and soft-deleted parents.
- [x] **B1.2 Corruption-only DB quarantine recovery (`PiggyLedgerDatabase.kt`)**
  - Added `QuarantineAwareOpenHelperFactory` so `SupportSQLiteOpenHelper.Callback.onCorruption` propagates `SQLiteDatabaseCorruptException` instead of silently deleting the file in-place.
  - Added `isCorruptionException` (checks cause chain), `quarantineCorruptDatabaseFiles` (moves main DB + `-wal`, `-shm`, `-journal` to unique `.corrupt.<ts>`/`_<n>` backups without overwriting), and `openOrRecoverDatabase` (rethrows non-corruption exceptions untouched).
- [x] **B1.3 Account deletion crash (`PiggyLedgerDao.kt`)**
  - Updated `detachSubscriptionsFromAccount` to set `accountId = ''` instead of `NULL` (column is `NOT NULL` on `subscriptions`).
- [x] **B1.4 Parse error handling (`ApiClient.kt`, `SyncBatchModels.kt`, `SyncManager.kt`, `SyncWorker.kt`, `NotificationRemoteManager.kt`, `FcmTokenManager.kt`)**
  - Added `ApiSyncResult.ParseError` and `SyncRunStatus.PARSE_ERROR`. Caught `CancellationException`, `SerializationException`, and `ContentConvertException` before generic exceptions without setting `KEY_NEEDS_FULL_RESYNC = true`, without advancing the cursor, without deleting local rows, and without retrying in `SyncWorker`.
- [x] **Batch 1 Tests:** `Batch1DataLossAndCrashTest`, `PiggySyncManagerTest`, and `SyncWorkerTest` passed (`20 tests`).


## Applied (Batch 2 — Sync Quarantine, Logout Write-Back Guard, and Backup/Restore Integrity)

- [x] **B2.1 Sync rejection quarantine (`Entities.kt`, `SyncBatchModels.kt`, `PiggyLedgerDatabase.kt`, `PiggyLedgerDao.kt`, `SyncManager.kt`, `PiggyLedgerViewModel.kt`, `SettingsScreen.kt`)**
  - Added `SyncRejectionEntity` (`sync_rejections` table, PK `(tableName, rowId)`) with `MIGRATION_28_29` (DB version bumped to `29`).
  - Stopped calling `markAccepted(rejectedList)` on rejected pushes; instead records rejections with `rejectedUpdatedAt` while keeping `isSynced = 0` so `getUnsyncedCountByTable()` stays truthful.
  - `collectUnsyncedChunk` skips a row only while `updatedAt == rejectedUpdatedAt`; local edits with a newer `updatedAt` clear quarantine on acceptance and server updates in `applyConflicts` / `applyRemote` remove stale rejection entries.
  - Surfaced `quarantinedRejectedCount` and `syncRejections` via `SyncDiagnosticsSnapshot`, `PiggyLedgerViewModel.syncRejections`, and a warning card in `SettingsScreen.kt`.
- [x] **B2.2 Logout write-back & concurrency guard (`UserPreferences.kt`, `PiggyLedgerViewModel.kt`, `SyncManager.kt`, `DashboardScreen.kt`, `SettingsScreen.kt`)**
  - Added `logoutInProgress` + `authSessionEpoch` (`beginLogout()`, `endLogout()`, `bumpAuthSessionEpoch()`, `isWriteBlockedForSession(...)`) so logout blocks `syncPreferencesToDb()` and drops late RevenueCat callbacks without breaking legitimate signed-out `"local_user"` edits.
  - Added `SyncManager.withSyncLock` and serialized `wipeLocalData()` inside `withSyncLock`.
- [x] **B2.3 Backup export/restore integrity (`BackupHelper.kt`, `PiggyLedgerDao.kt`, `PiggyLedgerRepository.kt`, `BackupSettingsView.kt`)**
  - Added `unescapeCsvField` to strip CSV formula-injection guard `'` only before `=`, `+`, `-`, `@` without corrupting real apostrophes.
  - Preserved all existing readable columns in `generateBeautifulExcel` while appending raw ID and epoch ms columns (`Account ID`, `Goal ID`, `Created At (Epoch ms)`, `Timestamp (Epoch ms)`, `Deadline (Epoch ms)`).
  - Rewrote `parseFullExcelXml` to parse empty `<Cell/>`/`ss:Index` cells accurately, load parent sheets before child sheets, flag `isLossy` & `ambiguousMatchCount` on legacy exports, and skip unresolved/ambiguous foreign-key rows while surfacing `warnings` in `BackupSettingsView.kt`.
  - Wrapped backup restoration in a single `@Transaction` (`PiggyLedgerDao.restoreAllInTransaction`, parent tables before children).
- [x] **Batch 2 Tests:** `Batch2DataLossTests` (6 tests), updated `PiggySyncManagerTest` (12 tests, including edit-repush and 4-case orphaned postings), and `Batch1DataLossAndCrashTest` (4 tests) all passed (`22 tests`).

## Applied (Batch 3 — Money, Atomic Transactions, Loans/Deposits, and Subscriptions)

- [x] **B3.1 Pending transactions atomic claim + FX conversion (`CurrencyUtils.kt`, `PendingTransactionsScreen.kt`, `PiggyLedgerDao.kt`, `PiggyLedgerRepository.kt`, `PiggyLedgerViewModel.kt`)**
  - Extracted shared `inferCurrencyFromPendingBody`.
  - Added `claimPendingTransactionForResolution` (`UPDATE ... SET is_deleted = 1 WHERE id = :id AND is_deleted = 0`) and wrapped claim + currency conversion + `processSmsTransaction` insert in one `@Transaction` (`resolvePendingTransaction`) that throws to roll back both if recording fails.
  - Added `inFlightPendingResolutions` guard in `PiggyLedgerViewModel` and only runs sync/analytics/widget updates when `resolved == true`.
- [x] **B3.2 Transfers & wealth assets (`PiggyLedgerDao.kt`, `CreateTransferUseCase.kt`, `TransferViewModel.kt`, `AcquireAssetUseCase.kt`, `SellAssetUseCase.kt`, `WealthViewModel.kt`, `WealthCommoditiesScreen.kt`)**
  - Added `@Transaction` methods `executeValidatedTransfer`, `executeValidatedAssetAcquisition`, and `executeValidatedAssetSale` to read balances, validate funds/limits/quantity, convert FX via `CurrencyConverter.convert`, and write postings/account balances atomically.
  - Set `isSubmitting = true` synchronously before `viewModelScope.launch` in `TransferViewModel.executeTransfer` and `WealthViewModel` mutations.
  - Rejected `<= 0` purchase/sale/grams and un-funded certificates; removed blank/invalid `?: asset.weightGrams` and `?: currentValuation` fallbacks in `SellAssetBottomSheet`; disabled certificate confirmation without a funding account.
- [x] **B3.3 Loans & deposits (`AddLoanBottomSheet.kt`, `DepositBottomSheet.kt`)**
  - Added `hasCommitted` commit-once latches across `LaunchedEffect`, `onDismissRequest`, and success-box tap handlers.
  - Wrapped all `ContentResolver` cursors in `AddLoanBottomSheet` with `.use {}`.
  - Disabled drag handling in `SwipeRightToConfirmBar` when `!isEnabled` and snapped thumb back to `0f`.
- [x] **B3.4 Subscriptions (`SubscriptionAutoDebitHelper.kt`, `SubscriptionViewModel.kt`, `SubscriptionsScreen.kt`, `strings.xml`, `values-ar/strings.xml`, `values-ar-rEG/strings.xml`)**
  - Added `QUARTERLY` support to `calculateNextCycleTimestamp` (`+3 months`), `monthlyTotal` (`/ 3.0`), and cycle/renewal UI labels (replaced hardcoded `"/ per mo"` in `SubscriptionCardItem`).
  - Kept future `startDateMs` as the first renewal date (instead of `startDateMs + 1 cycle`) in `addSubscription`, `updateSubscription`, and `computeDefaultEndDate`.
  - Guarded `payNow` synchronously before `launch`, checked `paid == true` before emitting success/notifications/widgets/sync/analytics, and surfaced an error on duplicate/stale cycles.
  - Added `getSubscriptionsForCalendarMonth` to project occurrences by year, month, and billing cycle (instead of only matching `DAY_OF_MONTH`), and clamped `selectedDay` on month changes.
  - Fixed trial period picker: added `"3 Months"` (90d), `"2 Weeks"` label, and an inline validated numeric input (1–3650 days) for `"Custom"`.
  - Converted `subscription.amount` into `chosenAccount.currency` for `PayNowConfirmationBottomSheet` balance preview and disabled Confirm while `isSubmitting`.
- [x] **Batch 3 Tests:** `Batch3MoneyAndTransactionsTest` (5 tests) and `SubscriptionsScreenCrashTest` (2 tests) passed (`7 tests`).

## Applied (Batch 4 — Privacy, Security, Biometric Fail-Closed, SMS Filtering, and Widget Masking)

- [x] **B4.1 Biometric / App Lock fail-closed & serialization (`BiometricHelper.kt`, `BiometricLockScreen.kt`, `MainActivity.kt`, `strings.xml`, `values-ar/strings.xml`, `values-ar-rEG/strings.xml`)**
  - Replaced fail-open `onSuccess()` calls in `BiometricHelper.authenticateToUnhide` (missing/finishing activity, `canAuthenticate != BIOMETRIC_SUCCESS`, and caught exceptions) with `onError(...)` and an optional `onNotEnrolled` callback.
  - Added `isLockCheckInProgress` synchronous guard in `MainActivity.checkLockStatus()` and `checkBiometricLock()` (wrapping both in `try/catch/finally` and extracting `launchBiometricPrompt`) so concurrent resume/start calls cannot race or launch duplicate prompts.
  - Changed `MainActivity` unavailable/error paths to fail closed (`isAuthenticatedByBiometric = false`) while rendering recovery controls on `BiometricLockScreen` (`Set Up Screen Lock` launching `Settings.ACTION_SECURITY_SETTINGS` for `BIOMETRIC_ERROR_NONE_ENROLLED`, and `Disable App Lock` when hardware/enrollment is unavailable).
- [x] **B4.2 SMS filtering, PII log scrubbing, & R8 log stripping (`SmsReceiver.kt`, `SmsNotificationListenerService.kt`, `TransactionIngestor.kt`, `FcmTokenManager.kt`, `proguard-rules.pro`)**
  - Enforced `token.length >= 2` in `SmsReceiver.normalize` and `SmsNotificationListenerService.normalizeToken`/`isTrustedSender`.
  - Filtered OTPs via `BankNotificationListenerService.isOneTimeCode(...)` in `SmsReceiver`, `SmsNotificationListenerService`, and `TransactionIngestor.hasTransactionIntent`.
  - Ignored `FLAG_GROUP_SUMMARY`, `FLAG_ONGOING_EVENT`, and `FLAG_FOREGROUND_SERVICE` in `SmsNotificationListenerService`; reused `BankProviderRegistry.getAllKnownSmsTokens()` and replaced raw `text.contains("LE")` fallback with `TransactionIngestor.hasTransactionIntent`.
  - Removed raw SMS body/sender, merchant, `userId`, `email`, and raw backend payload dumps from log calls in `SmsReceiver`, `SmsNotificationListenerService`, `TransactionIngestor`, and `FcmTokenManager`.
  - Added `-assumenosideeffects class android.util.Log` stripping `v`/`d`/`i` in R8-optimized release builds (`proguard-rules.pro`).
- [x] **B4.3 Widget Privacy Mode masking (`SummaryWidgetProvider.kt`, `GoalsWidgetService.kt`, `GoalsWidgetProvider.kt`, `PiggyLedgerViewModel.kt`)**
  - Masked `SummaryWidgetProvider` values as `"••••"` with neutral `#64748B` color when Privacy Mode is enabled (hiding positive/negative sign color too).
  - Masked `GoalsRemoteViewsFactory` list rows (`tv_goal_saved`, `tv_goal_target`, `tv_goal_percentage`) and `GoalsWidgetProvider.showGoalDetail` amounts and progress bar (`0`) when Privacy Mode is enabled, re-reading DataStore on click so already-open details stay masked.
  - Updated `PiggyLedgerViewModel.togglePrivacyMode` (both enable and disable) to also trigger `SummaryWidgetProvider.triggerUpdate` and `GoalsWidgetProvider.triggerUpdate`.
- [x] **Batch 4 Tests:** `Batch4PrivacyAndSecurityTest` (5 tests), `SmsParsingAndMatchingTest`, and `SummaryWidgetProviderTest` passed (`BUILD SUCCESSFUL in 53s`).

## Applied (Batch 5 — Withdrawal Notification Title, Auth Double-Taps, and Backup Import/Filter Wiring)

- [x] **B5.1 Withdrawal notification title (`NotificationHelper.kt`)**
  - Replaced `R.string.notif_tx_msg_withdrawal` with `R.string.notif_tx_title_withdrawal` in `showTransactionProcessedNotification`, extracted into `NotificationHelper.txNotificationTitleRes(...)`.
- [x] **B5.2 Auth submit double-tap guards (`AuthSignInSteps.kt`, `AuthSignUpSteps.kt`)**
  - Added synchronous `if (state.isLoading) return` guards to `SignInEmailStep.submitSignInEmail`, `AuthOtpVerificationStep.submitOtp`, `SignUpNameStep.submitName`, `SignUpEmailStep.submitEmail`, `SignUpPasswordStep.submitPasswordAndRegister`, `SignUpPhoneStep.submitPhone`, secondary switch/skip handlers, and avatar/birthdate primary actions.
- [x] **B5.3 Reachable import screen & wired export toggles (`BackupHelper.kt`, `PiggyLedgerViewModel.kt`, `BackupSettingsView.kt`)**
  - Added an **Export / Import** mode switcher (`backup_mode_export_tab` / `backup_mode_import_tab`) to `BackupSettingsView.kt` now that atomic restore is fixed in Batch 2.
  - Added `BackupExportOptions`, `applyExportFilters`, and `applyJsonExportFilters` and wired the `includePending`, `includeBalances`, and `includeGoals` switches into JSON (via a local `filteredJsonLauncher`), CSV, and Excel exports in `PiggyLedgerViewModel`.
- [x] **Batch 5 Tests:** `Batch5NotificationsAuthBackupTest` (3 tests) passed (`BUILD SUCCESSFUL in 31s`).

## Applied (Batch 6 — Currency Normalization, Budget Scaling, and Credit Card Balance Preservation)

- [x] **B6.1 Currency normalization before summing (`AccountsScreen.kt`, `FinancialRingsWidgetData.kt`, `FinancialRingsWidgetTest.kt`)**
  - Converted transaction amounts in `AccountsScreen.categorySpentMap` via `CurrencyConverter.convert` (and excluded `LOAN_SYNC`/transfers) while adding `QUARTERLY` (`/ 3.0`) to `totalSubMonthly`.
  - Converted transaction amounts in `FinancialRingsWidgetData.buildFinancialRingsMetrics` using each account's currency into `targetCurrency` (`currencyCode`) before summing monthly and prior-month income/spending. Updated `FinancialRingsWidgetTest` to pass explicit `targetCurrency = "USD"`.
- [x] **B6.2 Matching summary currency symbol (`AllTransactionsScreen.kt`)**
  - Replaced `getCurrencySymbol(appCurrency)` with `getCurrencySymbol(displayCurrency)` on the `totalSpent` and `totalIncome` summary labels so the symbol always matches the account filter currency used in the sum.
- [x] **B6.3 Default wallet currency (`DashboardScreen.kt`)**
  - Replaced hardcoded `"EGP"` with `appCurrency.ifBlank { "EGP" }` when creating the default `"Main Wallet"` account on color update.
- [x] **B6.4 Scaled budget pace benchmark (`SpendingVelocityModels.kt`)**
  - Added `scaleMonthlyBudgetForPeriod` (`WEEKLY -> * 7/30`, `MONTHLY -> * 1`, `YEARLY -> * 12`) and applied it in `VelocityBenchmarkMode.BUDGET_PACE`.
- [x] **B6.5 Credit card balance preservation on metadata edits (`EditAccountScreen.kt`)**
  - Extracted `computeEditedAccountBalance` so `AccountType.CARD` only recalculates `current_balance = available - limit` when type changes to `CARD` or `credit_limit`/`available_credit` actually changes; otherwise preserves `original.current_balance`.
- [x] **Batch 6 Tests:** `Batch6CurrencyBudgetCardTest` (3 tests), `FinancialRingsWidgetTest`, and `SpendingVelocityTest` passed (`18 tests`, `BUILD SUCCESSFUL in 46s`).

