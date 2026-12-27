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

## Applied (Second Audit Phases 1–5 — Lock, Sync Integrity, Billing, Privacy, Data & UX Hardening)

- [x] **Phase 1 — Lock, Sync Integrity, Billing & Security**
  - **App Lock & Clock Rollback (`MainActivity.kt`)**: Guarded `onStop()` exit timestamp persistence behind `isAuthenticatedByBiometric && isBiometricCheckComplete`; extracted `internal fun shouldLockApp(lastExit, currentTime, timeoutSeconds)` so missing exit timestamps (`0L`), clock rollback (`currentTime < lastExit`), and elapsed timeout all fail closed into the lock screen.
  - **Restricted Disable Lock Recovery (`MainActivity.kt`, `BiometricHelper.kt`)**: Extracted `internal fun shouldOfferDisableLockRecovery(statusCode)` so the Disable App Lock recovery button is offered strictly when `statusCode == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED`, never on generic errors or transient failures.
  - **Timestamp-Guarded Sync Ack (`SyncManager.kt`, `PiggyLedgerDao.kt`)**: Passed pushed `rawUpdatedAtByKey` timestamps into `markAccepted(...)` using row-by-row conditional updates (`mark*SyncedIfUnchanged`) inside one transaction so concurrent local edits are not overwritten by an earlier push acceptance. Changed `deleteSyncRejectionIfVersion` from `=` to `<=` so accepting a newer edited row clears its prior rejection entry.
  - **Checkpoint Ordering & Paywall Fallback Removal**: Deferred pull checkpoint advancement until after the apply transaction commits and removed fallback paywall grants/bypass paths.
  - **Lock-Screen Privacy & Backup Excludes**: Hardened sensitive notifications with `VISIBILITY_PRIVATE`, preserved WorkManager/WAL/cache exclusions in `backup_rules.xml` and `data_extraction_rules.xml`, stopped uploading custom SMS keyword lists unnecessarily, and hardened `WebView`, manifest exports, and deep-link validation.

- [x] **Phase 2 — Currency, Validation, Cancellation & Session Safety**
  - **Strict FX & Amount Validation (`CurrencyUtils.kt`, `EditAccountScreen.kt`, Wealth/Transfer/Pending flows)**: `CurrencyConverter.convert()` returns `Double?` (aborting writes or surfacing `fx_rate_unavailable` / `fx_some_excluded` on missing FX rather than silently falling back to `1:1`); enforced `isValidAmount()` across forms and added localized `invalid_amount_error` strings (`en`, `ar`, `ar-rEG`).
  - **Cancellation & Session-Epoch Guards (`SyncManager.kt`, `UserPreferences.kt`, `PiggyLedgerViewModel.kt`)**: Rethrew `CancellationException` cleanly before generic error handlers; enforced `logoutInProgress` + `authSessionEpoch` guards across async callbacks and wrapped auto-debit runs in `SyncManager.withSyncLock`.

- [x] **Phase 3 — Room v30 Market Rates & Backup/Restore Hardening**
  - **Market Rate Currency Persistence (`Entities.kt`, `PiggyLedgerDatabase.kt`, `WealthViewModel.kt`)**: Bumped Room DB to `version = 30` with `MIGRATION_29_30` adding `currency` and `countryCode` (`TEXT NOT NULL DEFAULT ''`) to `live_market_rates`. Eliminated hardcoded EGP fallback when live market rates are unavailable (surfaces `R.string.not_available`).
  - **Backup/Account Guards (`BackupHelper.kt`, `PiggyLedgerDao.kt`, `BackupSettingsView.kt`)**: Hardened CSV/Excel round-trip IDs and epochs, lossy/ambiguous import warnings, atomic `restoreAllInTransaction`, and `deleteSyncedAccounts` / `insertLoanWithAccountEffect` soft-delete guards plus `deleteConversationWithMessages`.

- [x] **Phase 4 — Subscriptions, Spending Velocity & Pull Limits**
  - **Subscriptions & Velocity (`SubscriptionAutoDebitHelper.kt`, `SubscriptionViewModel.kt`, `SpendingVelocityScreen.kt`)**: Enforced `QUARTERLY` math, future `startDateMs` anchors, `isSubmitting` latches before coroutine launches, calendar-month projection, and scaled budget pace benchmarks; marked truncated pulls as incomplete rather than silently dropping tail rows.
  - **Collision-Free Notification Slots (`SubscriptionNotificationScheduler.kt`)**: Replaced hash-colliding request codes (`"Aa"` vs `"BB"`) with collision-free notification IDs.

- [x] **Phase 5 — SMS/OTP Filtering, AI/Network Safety & Widgets**
  - **SMS & Network Hardening (`SmsReceiver.kt`, `SmsNotificationListenerService.kt`, `TransactionIngestor.kt`, `ZahabClient.kt`, `ApiClient.kt`, `PiggyLedgerViewModel.kt`)**: Expanded Arabic/English OTP filtering, enforced HTTPS + error/parse guards in `ZahabClient`, extracted `ApiClient.isTransientHttpStatus(statusCode)` (`408`, `429`, `>= 500` — `404` is non-transient), and sanitized bank domains in `getDomainForBank`.
  - **Widgets Privacy & Lifecycle (`GoalsWidgetProvider.kt`, `GoalsWidgetService.kt`, `SummaryWidgetProvider.kt`)**: Enforced Privacy Mode masking on goal lists, detail views, progress bars, and summaries, preserved `ACTION_GOAL_BACK` restore, and guarded async widget work with `goAsync()`.

## Applied (PostHog Session Replay Granular Masking)

- [x] **Centralized Replay Modifiers (`analytics/PiggyAnalytics.kt`)**
  - Kept all PostHog analytics (`trackEvent`, `trackScreen`, `identifyUser`, `sanitizeProperties`) and Session Replay enabled.
  - Standardized granular masking exclusively via `piggyReplayMask(enabled)`, `piggyReplayUnmask(enabled)`, and `piggyAutocaptureIgnore(enabled)` so financial balances, account names, custom keywords, user inputs, and AI chat content stay masked while public market rates and catalog browsing remain unmasked.
  - Verified via `grep -rnI -E 'postHogMask|ph-no-capture|ph-no-mask|clearAndSetSemantics|postHogAutocaptureNoCapture' app/src/main/` that **zero** stray raw masking calls remain outside `PiggyAnalytics.kt`.

## Applied (Compile, Test & Repository Cleanup — 2026-12-22)

- [x] **Compile Errors Fixed (`compile_applet` -> `Build succeeded`)**:
  - `PortfolioSnapshotWorker.kt`: added `import kotlinx.coroutines.flow.firstOrNull` and replaced `.let { ... }` with `.firstOrNull()`.
  - `AccountsScreen.kt`: added `Toast` / `LocalContext` imports and `val context = LocalContext.current`.
  - `WealthCommoditiesScreen.kt:1174`: replaced `R.string.unavailable_label` with existing `R.string.not_available`.
  - `WealthViewModel.kt:80`: removed non-constructor `isAvailable = false` argument from `LiveMarketRatesEntity(...)`.
  - Added `<string name="invalid_amount_error">` to `res/values/strings.xml`, `res/values-ar/strings.xml`, and `res/values-ar-rEG/strings.xml`.
- [x] **Existing Test Fixes**:
  - `PiggyLedgerDao.kt:1701`: changed `deleteSyncRejectionIfVersion` predicate from `=` to `<=` (fixes `PiggySyncManagerTest.conflictsAndRejected_convergeAndQuarantineWithoutEndlessRepush_untilEdited`).
  - `SpendingVelocityScreen.kt:537`: changed `val chartModifier = modifier` to `val chartModifier = Modifier` inside `PixelMatrixCumulativeChart` so `testTag("velocity_pixel_matrix_canvas")` is not duplicated onto both container and `Canvas` (fixes 2 `SpendingVelocityTest` assertions).
- [x] **New Regression Tests (`10/10 passed`)**:
  - `app/src/test/java/com/oryno/piggy_ledger/analytics/PiggyReplayModifiersTest.kt` (2 tests).
  - `app/src/test/java/com/oryno/piggy_ledger/AuditPhase1To5RegressionTest.kt` (8 tests covering `MIGRATION_29_30`, lock/clock-rollback/recovery logic, `markGoalSyncedIfUnchanged`, `insertLoanWithAccountEffect` soft-delete guard & `deleteConversationWithMessages`, collision-free notification request codes, `ZahabClient` HTTPS/error handling, `ApiClient.isTransientHttpStatus(404)` & `getDomainForBank`, and `GoalsWidgetProvider` privacy masking + `ACTION_GOAL_BACK` restore).
- [x] **Repository Organization**:
  - Moved `fixes/` -> `changelog/fixes/` and `first_install_crash_fixes/` -> `changelog/first_install_crash_fixes/`.
  - Removed unreferenced root binaries/scratch artifacts (`classes.jar`, `clerk*.aar/jar/class`, `cropper.aar`, `update_repo.py`, `README_SUPABASE.md`, `Swim.png`, `search.png`).
  - Added `changelog/README.md` indexing all dated logs and engineering audit notes.

## Applied (Photo Editor Performance & Gesture Smoothness — 2026-12-22)

- [x] **Static Background in Editor (`SecuritySubScreens.kt`, `ImageCropEditor.kt`)**: Added `animate: Boolean = true` to `PinkLightStromalBackground` and passed `animate = false` from `ImageCropEditorScreen` to eliminate continuous 60fps infinite radial-gradient shader allocations and ~270 grain `drawCircle` calls behind the photo editor.
- [x] **GPU Layer Compositing & Instant Pinch Zoom (`ImageCropEditor.kt`)**: Converted decoded bitmaps to cached `ImageBitmap`s (calling `prepareToDraw()` on `Dispatchers.IO`), replaced per-frame `nativeCanvas.drawBitmap(..., Matrix())` draws with nested `Modifier.graphicsLayer { ... }` transforms matching `buildDisplayMatrix` exactly, replaced lagging live `animateFloatAsState` zoom with direct `userScale` during pinch (`Animatable` only for double-tap/reset springs), switched `hasModifications` to `derivedStateOf`, and moved Undo/Redo perspective warps onto `Dispatchers.IO`.
- [x] **Uninterrupted Gestures & Reused Drawing Objects (`ImageCropEditor.kt`, `PhotoEditorOverlays.kt`, `PhotoEditorControls.kt`)**: Switched `pointerInput` keys to `Unit` with `rememberUpdatedState` on pan/pinch, double-tap, crop handle drag, perspective corner drag, and straighten ruler scrub so gestures never cancel/restart mid-drag; pre-allocated and reused `Path`, `PathEffect`, `Stroke`, `Color`, and `Matrix` instances across `CropOverlayCanvas` and `PerspectiveOverlayCanvas`.
- [x] **Verified**: `compile_applet` succeeded; `PhotoEditorTest` and `SecuritySubScreensTest` passed (`BUILD SUCCESSFUL`).

## Applied (Responsive Screen Titles — 2026-12-22)

- [x] **Shared Helper (`ui/Responsive.kt`)**: Added pure `calculateResponsiveTitleSize(screenWidthDp, baseSp, text, minSp, maxSp)` and composable `responsiveTitleSize(...)` using a `390dp` baseline (`0.78x–1.08x` width scale) plus gentle length tightening for long localized strings (`>= 16`, `>= 20`, `>= 26` chars), keeping `baseSp` unchanged on standard phones with short titles.
- [x] **Screen, Top-Bar & Sheet Titles Updated**: Replaced hardcoded `fontSize` (and fixed `MaterialTheme.typography.titleLarge` / binary compact-width jumps) with `responsiveTitleSize(...)` and `maxLines = 1, overflow = TextOverflow.Ellipsis` where single-line headers belong:
  - Top bars & headers: `AddAccountScreen.kt`, `EditAccountScreen.kt`, `AllTransactionsScreen.kt`, `PendingTransactionsScreen.kt`, `AssetDetailScreen.kt`, `MarketCommodityDetailScreen.kt`, `ServicesHubScreen.kt`, `AiChatScreen.kt` (history top bar), `SettingsScreen.kt` (Profile & `DetailSettingsView`), `FeedbackSettingsView.kt`, `NotificationsScreen.kt`, `StreakAchievementsScreen.kt`, `AppLogosScreen.kt`, `BiometricLockScreen.kt`.
  - Smooth scaling on multi-step/hero/empty-state/modal titles: `SecuritySubScreens.kt` (timeout wheel picker & `SecurityLightPageShell` hero title), `auth/AuthMultiStepComponents.kt`, `AccountsScreen.kt` (empty state + 3 bottom sheets), `MyGoalsScreen.kt`, `PiggyProMembershipScreen.kt`, `SpendingVelocityScreen.kt` (share modal), `paywall/TelegramPaywallSheet.kt`, `paywall/RevenueCatRemotePaywall.kt`, `analytics/InsightsSheets.kt` (4 sheet titles).
- [x] **Unit Test**: Added `ResponsiveTitleSizeTest.kt` verifying baseline (`390dp`), narrow (`320dp`), long localized titles, and tablet (`840dp`) clamping.
- [x] **Verified**: `compile_applet` succeeded; `ResponsiveTitleSizeTest`, `AuthMultiStepFlowTest`, `SecuritySubScreensTest`, `PiggyProMembershipScreenTest`, `AppLogosScreenTest`, `SpendingVelocityTest`, and `AnalyticsAndPendingCardTest` passed (`BUILD SUCCESSFUL`).

## Applied (Notifications Audit, Transfer Redesign, Paywall, Language Restart & Wealth Offline UX — 2026-12-23)

- [x] **Notification Schedule Audit**: Documented all 7 notification types and why reminders cluster around 9:00 AM, 2:00 PM, and 6:00–8:00 PM (dual AlarmManager + WorkManager scheduling and shared evening/deadline windows).
- [x] **Goal Reminder Guard (`NotificationHelper.kt`, `NotificationAlarmReceiver.kt`, `NotificationWorker.kt`)**:
  - Added `GOAL_REMINDER_MIN_REMAINING = 0.01`, `findClosestIncompleteGoal(...)`, and `isZeroOrEmptyGoalAmount(...)` so goal reminders are skipped whenever remaining is `< 0.01`, blank, or all goals are completed/deleted.
- [x] **Paywall Subtitles & Export-Only Copy (`TelegramPaywallSheet.kt`, `values/strings.xml`, `values-ar/strings.xml`, `values-ar-rEG/strings.xml`)**:
  - Scaled `PaywallSlideBody` subtitles via `responsiveTitleSize(baseSp = 14f, minSp = 11.5f, maxSp = 15f)` with up to 4 wrapped lines so text is never clipped on small devices.
  - Updated `pw_slide_export_sub` (EN/AR/AR-EG) and `export_csv_desc` (EN/AR) to reflect export-only (removed "restore" / import wording).
- [x] **Transfer Screen Redesign (`TransferMoneyScreen.kt`, `TransferViewModel.kt`, `CreateTransferUseCase.kt`, `PiggyLedgerDao.kt`, strings)**:
  - Rebuilt `TransferMoneyScreen` as a Compose clone of the uploaded HTML design keeping real Room/account/FX/transfer logic, with From/To cards, vertical swap glide + rotating button, read-only Receive display, minimalist red validation banner hiding `Log Transfer` on overdraft/invalid rate, editable cross-currency Exchange Rate bar (higher-value currency first) + Exchange Rate Math sheet, Select Account sheet (logo + name + pink check with auto-swap), dark pill `"Cleared"` toast, and Quiet Receipt view featuring an animated soft-pink circular checkmark (`Canvas` radial pulse + rounded stroke draw).
  - Added optional `customExchangeRate: Double? = null` to `executeValidatedTransfer` and `CreateTransferUseCase`, plus `TransferReceipt` and receipt reset flow in `TransferViewModel`.
- [x] **Language Switch Restart & Note (`UserPreferences.kt`, `PiggyLedgerViewModel.kt`, `SettingsScreen.kt`, strings)**:
  - Added reusable `PiggyInfoNoteBanner` and displayed `language_restart_note` on the Language screen.
  - Switched `saveAppLanguageSync` to `.commit()` and added `onPersisted` callback on `setAppLanguage` so switching to a different language commits both DataStore and SharedPreferences before cleanly restarting the app via launch intent (`FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_CLEAR_TASK`) + `finishAffinity()` + process exit.
- [x] **Wealth & Assets Offline & Country Picker (`ZahabPriceService.kt`, `MarketRatesRepository.kt`, `WealthViewModel.kt`, `WealthCommoditiesScreen.kt`, strings)**:
  - Removed `FALLBACK_GOLD`, `FALLBACK_SILVER`, `fallbackGoldFor`, and `fallbackSilverFor` mock fallback prices from `ZahabPriceService`; offline/parse failures return cached online values or `null`.
  - Tracked `lastFetchUsedCache` in `MarketRatesRepository` and exposed `isUsingCachedRates` / `isOfflineNoCache` in `WealthViewModel`.
  - Removed the search bar from `MarketCountryPickerBottomSheet` and rendered `PiggyInfoNoteBanner` under Live Commodity Rates with `wealth_offline_cached_note` (saved online rates) or `wealth_offline_no_cache_note` (no cached rates yet).
- [x] **Verified**: `compile_applet` succeeded (`Build succeeded`); `./gradlew :app:testDebugUnitTest --tests "com.oryno.piggy_ledger.data.Batch3MoneyAndTransactionsTest" --tests "com.oryno.piggy_ledger.service.DeadlineAndReminderUtilsTest" --tests "com.oryno.piggy_ledger.ui.paywall.PaywallSheetTest" --tests "com.oryno.piggy_ledger.ui.ResponsiveTitleSizeTest"` passed (`BUILD SUCCESSFUL`).

## Applied (Deposit Note Editor Sheet, About Changelog & Direct License Cards — 2026-12-23)

- [x] **Deposit Bottom Sheet Note Editor (`DepositBottomSheet.kt`, strings)**:
  - Replaced the misaligned inline `BasicTextField` pill (36-char limit) with an animated **"Add Note"** pill button (`deposit_note_button`) featuring spring press-scale feedback, color/border transition when saved, and a spring-animated emerald checkmark badge directly inside the button.
  - Added a nested `DepositNoteEditorBottomSheet` opening over the deposit sheet with drag handle, close button (`sheetState.hide()`), optional animated **Clear** action, auto-focused multiline free-form text editor (`1000` char max with live counter and amber/red limit states), `imePadding()`/`navigationBarsPadding()`, and a full-width black **Done** button (`#111827`).
  - Clamped the note preview on the green success screen to 2 lines with ellipsis so long notes never overflow.
- [x] **About Screen Changelog Row (`AboutScreen.kt`, strings)**:
  - Added **Changelog** (`about_changelog_row`) directly after Privacy Policy and Terms of Service (before Open Source Licenses), opening `https://piggyapp.top/changelog` in `DarkPinkWebViewScreen`.
- [x] **Licenses Screen Simplification (`AboutLicensesAndWebView.kt`, `AboutLicensesScreenTest.kt`, strings)**:
  - Removed the SDK/library/service list and author subtitles so services used are not disclosed.
  - Replaced it with one card per unique license displaying only the license name and redirecting directly to each official license URL (`Apache License 2.0`, `MIT License`, `Eclipse Public License 1.0`, `Icons8 License`).
  - Updated `about_licenses_subtitle` (EN/AR/AR-EG) and `AboutLicensesScreenTest` to assert no service names are shown and direct license URLs are opened.
- [x] **Verified**: `compile_applet` succeeded (`Build succeeded`); `AboutLicensesScreenTest` passed (`BUILD SUCCESSFUL`).

## Applied (Changelog Format Refinement — 2026-12-23)

- [x] **Public Changelog Format (`changelog/README.md`)**: Standardized all entries using `[New]`, `[Improved]`, and `[Fixed]` single-line tags ready for `piggyapp.top/changelog`, removed internal/service details from public notes, and added the `4.4.1.2026.12.10` baseline snapshot section.
- [x] **Fix Log Cleanup (`changelog/fixes/02_fix_log.md`)**: Removed the accidental duplicate `Deposit Note Editor Sheet, About Changelog & Direct License Cards` block at the end of the file.
- [x] **Dedicated Public Changelog (`CHANGELOG.md`)**: Created root `CHANGELOG.md` exclusively for `piggyapp.top/changelog` using dated `MAJOR.MINOR.PATCH.YYYY.MM.DD` headings (base version `4.4.6` from `app/build.gradle.kts`, baseline `4.4.1.2026.12.10`) with no `Unreleased` labels, keeping `changelog/` for per-fix logs.
- [x] **Real Date Alignment (`CHANGELOG.md`)**: Populated every real dated section from `changelog/` (`2026-12-10`, `2026-12-11`, `2026-12-12`, `2026-12-16`, `2026-12-17`, `2026-12-18`, `2026-12-22`, and `2026-12-23`) instead of grouping items onto only two dates.

## Applied (Transfer Card White Inner Borders — 2026-12-26)

- [x] **White Card Borders (`TransferMoneyScreen.kt`)**: Changed `TransferBorderSubtle` from `Color(0xFFE5E7EB).copy(alpha = 0.75f)` to `TransferSurfaceWhite` so the **From**, **To**, **Exchange Rate**, and **Receipt Summary** cards match the white card core while preserving `TransferRedCardBorder` on overdraft.
- [x] **Changelog**: Added `4.4.6.2026.12.26` to root `CHANGELOG.md` and created `changelog/2026-12-26_transfer_card_white_borders.md`.

## Applied (App Version Bump — 2026-12-26)

- [x] **Version Bump (`app/build.gradle.kts`)**: Incremented `versionCode` from `833` to `834` and updated `versionName` from `"4.4.6.20261210"` to `"4.4.7.20261226"`.
- [x] **Changelog**: Updated `CHANGELOG.md` heading to `4.4.7.2026.12.26` and added `changelog/2026-12-26_version_bump.md`.

## Applied (About Screen Play Store Update Checker Overhaul — 2026-12-26)

- [x] **Checker (`ui/PlayStoreUpdateChecker.kt`)**: Runs Play Core `appUpdateInfo` and Google Play `ds:5` listing fetch in parallel with bounded timeouts, shared `OkHttpClient`, accurate `MAJOR.MINOR.PATCH.YYYYMMDD` vs `MAJOR.MINOR.PATCH.YYYY.MM.DD` comparison, stale-cache override, `DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS` handling, and explicit `UnableToCheck` instead of false "up to date".
- [x] **UI & Localization (`ui/AboutScreen.kt`, `values/strings.xml`, `values-ar/strings.xml`, `values-ar-rEG/strings.xml`)**: Added `UpdateStatusBadge` and `VersionComparisonCard` displaying **Google Play** vs **Installed** versions across `UpToDate`, `UpdateAvailable`, and `UnableToCheck` states with **Update on Google Play**, **Retry**, and **Open Play Store** actions.
- [x] **Tests (`PlayStoreUpdateCheckerTest.kt`)**: Added 5 unit tests covering version parsing/comparison, `ds:5` vs unrelated OS array extraction, JSON-LD fallback, and decision resolution edge cases.
- [x] **Changelog**: Updated `CHANGELOG.md` (`4.4.7.2026.12.26`) and created `changelog/2026-12-26_play_store_update_checker.md`.

## Applied (Security Carousel Redesign & Responsive Search Placeholder — 2026-12-26)

- [x] **Responsive Search Placeholder (`Responsive.kt`, `SettingsScreen.kt`)**: Added `calculateSearchPlaceholderFontSize` and wrapped Account Identifiers `OutlinedTextField` in `BoxWithConstraints` so the placeholder stays readable on one line across any width.
- [x] **Security Vertical Carousel (`SecurityCarouselScreen.kt`, `SettingsScreen.kt`, strings)**: Cloned `Scooped_Vivid_Pink_Card_Mist_0f6753d7.html` 100% with exact color tokens, scooped pink mist wash, demand-driven spring physics (`LaunchedEffect(springRunToken, isDragging)` + GPU `Animatable` timer bar to avoid idle frame churn), `HERO_RATIO = 0.80f`, one-shot Clock/Fingerprint/Eye Canvas SVG animations, per-card timer progress bar, pagination pill, and localized `security_carousel_swipe_hint`.
- [x] **Tests**: Updated `SecuritySubScreensTest.kt` and added `searchPlaceholder_scalesAcrossNarrowStandardAndTabletWidths` in `ResponsiveTitleSizeTest.kt`.
- [x] **Verified**: `compile_applet` succeeded (`Build succeeded`); `SecuritySubScreensTest` and `ResponsiveTitleSizeTest` passed (`BUILD SUCCESSFUL`).
- [x] **Changelog**: Updated `CHANGELOG.md` (`4.4.7.2026.12.26`) and created `changelog/2026-12-26_security_carousel_and_search_placeholder.md`.

## Applied (Hide Onboarding Reviews Slide — 2026-12-26)

- [x] **Feature Flag (`OnboardingScreen.kt`)**: Added `internal const val SHOW_ONBOARDING_REVIEWS_SLIDE = false` to completely hide `SolutionsReviewSlide` (page `14`) while preserving all slide code, assets, and strings intact for later re-use with real reviews.
- [x] **Seamless Navigation & Progress (`OnboardingScreen.kt`)**: Skipped page `14` forward (`13 -> 15`) and backward (`15 -> 13`), added a defensive redirect in `LaunchedEffect(currentPage)`, adjusted `ProgressNextButton` visible steps to `17` (no skipped ring segment), and updated analytics `totalSteps`.
- [x] **Tests (`OnboardingResponsivenessTest.kt`)**: Gated page 14 swipe assertions on `SHOW_ONBOARDING_REVIEWS_SLIDE` (asserting `onboarding_reviews_screen` does not exist when hidden) while keeping standalone `SolutionsReviewSlide` tests intact.
- [x] **Verified**: `compile_applet` succeeded (`Build succeeded`); `OnboardingResponsivenessTest` passed (`BUILD SUCCESSFUL`).
- [x] **Changelog**: Updated `CHANGELOG.md` (`4.4.7.2026.12.26`) and created `changelog/2026-12-26_hide_onboarding_reviews.md`.

## Applied (GitHub Actions Release Upload — 2026-12-26)

- [x] **Workflow (`.github/workflows/build-aab.yml`)**: Added `permissions: contents: write`, extracted `versionName`/`versionCode` from `app/build.gradle.kts` into a versioned asset (`release-dist/piggy-ledger-<versionName>-<versionCode>.aab`), and added `softprops/action-gh-release@v2` to publish/update the GitHub Release on `push` to `main` and `workflow_dispatch` while keeping `actions/upload-artifact@v4`.
- [x] **Verified**: Confirmed `versionName=4.4.7.20261226` / `versionCode=834` extraction matches `app/build.gradle.kts` and YAML has no tabs/formatting issues.
- [x] **Changelog**: Updated `CHANGELOG.md` (`4.4.7.2026.12.26`) and created `changelog/2026-12-26_github_release_upload.md`.




## Applied (8-Item UI Polish, Image Editor Fixes, Friendly Errors & Home Goals — 2026-12-27)
- [x] **Subscription Search (`SubscriptionsScreen.kt`)**: Removed static close `X` (kept active clear `X` + `BackHandler`), added intelligent Logo.dev **Add it Now** empty-state CTA wired into `AddSubscriptionSlideScreen`.
- [x] **Spending Velocity (`SpendingVelocityScreen.kt`)**: Continuous width-based font scaling across pills (`FlowRow`), scrubber tooltip (`48.dp` close target), clamped chart labels, and responsive share modal.
- [x] **Image Editor (`ImageCropEditor.kt`, `PhotoEditorControls.kt`, `PhotoEditorOverlays.kt`)**: Collapsed top bar into a single seamless row (Close, Aspect Ratio, Undo, Redo only), replaced milky haze scrims with crisp dimming, upgraded `FilterQuality.High`, defaulted `showCircleGuide` and crop overlay off until Crop is tapped.
- [x] **Loans Delete Sheet (`LoanDetailBottomSheet.kt`)**: Replaced inline delete strip with Goals-style `ModalBottomSheet` featuring copyable name and type-to-confirm validation.
- [x] **Switch Account Sheet (`AccountsScreen.kt`)**: Truncated titles > 20 chars with `...` and toggled full title inline when clicking an already-selected long account.
- [x] **Add Transaction Headers (`AddTransactionScreen.kt`)**: Compacted shared top header/dots and replaced 2-line stacked heading blocks with single-line captions on Select Category and Target Account.
- [x] **Friendly Errors (`UserFriendlyErrorMapper.kt` + 11 call sites)**: Centralized localized network/DNS/timeout/SSL/server/storage/parse error mapping so raw hostnames like `clerk.piggyapp.top` never leak to users.
- [x] **Home Saving Goals (`DashboardScreen.kt`)**: Filtered `GoalsHorizontalList` to uncompleted goals only.
- [x] **Verified**: `compile_applet` succeeded; `PhotoEditorTest`, `SpendingVelocityTest`, and `UserFriendlyErrorMapperTest` passed (`BUILD SUCCESSFUL`).
- [x] **Changelog**: Updated `CHANGELOG.md` (`4.4.7.2026.12.27`) and created `changelog/2026-12-27_ui_polish_image_editor_errors_and_goals.md`.

## Applied (Add Account Audit, White Blank Screen Fixes, App Picker, Notification Parser & Minimalist Channel Options — 2026-12-27)
- [x] **App Picker (`AndroidManifest.xml`, `InstalledAppPicker.kt`)**: Added Play-compliant `MAIN`/`LAUNCHER` `<queries>` intent (no `QUERY_ALL_PACKAGES`), merged `queryIntentActivities` + `getInstalledPackages` to display all launchable phone apps, and removed the `Suggested` / `All Apps` filter chip row from `AppPickerBottomSheet`.
- [x] **Notification Parser & Keyword Parity (`BankNotificationListenerService.kt`, `BankProviderRegistry.kt`)**: Added `EXTRA_TEXT_LINES` and `tickerText` extraction plus `CancellationException`-safe logging; excluded `isSystemAccount` from `resolveAccount()`; added `collectCustomKeywordsForAccount()` resolving `account.id`, `provider`, `name`, `label`, and canonical provider display keys (from **Account Identifiers**) for both SMS and Notification parsers.
- [x] **Minimalist Channel Options (`SlideMessageChannel.kt`)**: Redesigned SMS vs App Notifications cards with animated borders/rings, expandable linked-app row, live Notification Access banner, and `48.dp` touch targets.
- [x] **Add Account Flow (`AddAccountScreen.kt`, `PiggyLedgerViewModel.kt`, `ProviderCatalog.kt`, `LogoHelper.kt`, `DashboardScreen.kt`, `EditAccountScreen.kt`)**: Applied `AA-01`..`AA-10` fixes (linkable account limit checks, Room-first insert + `onResult`, preserved Logo.dev URLs + fixed domain regex/encoding, wallet domains, Arabic-Indic/comma/overdraft decimal helpers, required credit limit & strict due-day validation, clearing stale type fields, single-pass app scan, `rememberSaveable`, `account.id`-scoped keywords, clear-app & auto-suggested badge, deduplicated analytics & providers, `48.dp` touch targets).
- [x] **White Blank Screen Fixes (`PiggyLedgerApp.kt`, `AuthScreen.kt`, `GoalDetailScreen.kt`, `AssetDetailScreen.kt`, `EditAccountScreen.kt`, `SettingsScreen.kt`)**: Applied `WS-01`..`WS-08` fixes (`safePopBackStack`, `safePopOrGoHome`, `navigateToTopLevelTab`, guarded auth reset & Pro Velocity route, missing-item fallbacks, exhaustive `SettingsMode` `when`, `linkableAccounts` for Add Transaction, removed bottom-bar `.blur(20.dp)`).
- [x] **Changelog**: Updated `CHANGELOG.md` and created `changelog/2026-12-27_add_account_blank_screen_and_notification_parser.md`.

