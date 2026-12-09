# Changelog - 2026-12-08: Deep Audit Logic Fixes & Spending Velocity Redesign

This changelog documents all algorithm and logic corrections implemented across the codebase following the comprehensive architectural review, alongside the complete redesign of the Spending Velocity ("Orange Pixels") module.

---

## 1. Accounting & Transfers
- **Atomic Balance Updates**: Added `@Transaction executeAtomicTransfer` and `@Transaction insertAccountTransactionWithBalanceEffect` in `PiggyLedgerDao.kt` ensuring transfers and transactions synchronously update account current balances or credit card available limits.
- **Credit Card Limit Guard & Available Balance**: In `CreateTransferUseCase.kt`, enforced credit limit checks (`available_credit`) and adjusted `current_balance` / `available_credit` accurately on credit cards.
- **Multi-Currency Normalization**: Integrated `CurrencyConverter.convert(amount, fromCurrency, toCurrency)` into transfers and dashboard aggregations, preventing raw addition of mixed currency amounts.
- **Transfer Categories**: Filtered out internal transfers (`transfer`, `cat_transfer`, `LOAN_SYNC`) from spending totals in `DashboardScreen.kt`, `AddTransactionScreen.kt`, and analytics breakdowns.

## 2. Accounts & Persistence
- **DataStore Preferences Persistence**: Added `MONTHLY_BUDGET` and `CATEGORY_LIMITS_JSON` keys to `UserPreferences.kt` and wired them to `PiggyLedgerViewModel.kt` so user budget settings survive process death and app restarts.
- **Account Soft Deletion & Detachment**: Implemented `@Transaction softDeleteAccountAndDetach` in `PiggyLedgerDao.kt`, tombstoning the account while safely detaching linked subscriptions (`autoDebit = false`) and loans (`accountId = null`).
- **Account Edit Starting Balance**: Preserved `starting_balance` on credit card account edits in `EditAccountScreen.kt`, preventing accidental reset of credit limits or initial account balances.
- **Active Accounts Sync**: Updated `getAccountByIdSync` in `PiggyLedgerDao.kt` to filter out deleted accounts (`is_deleted = 0`).

## 3. Loans & Payoffs
- **Account Balance Linking**: Wired loan payments and payoffs in `PiggyLedgerDao.kt` (`insertLoanPaymentWithAccountEffect`) to adjust the selected account's balance atomically.
- **Full Payoff Auto-Completion**: In `insertLoanPaymentWithAccountEffect`, loans are automatically marked as `isPaidOff = true` once cumulative repayments equal or exceed the total principal.
- **Remaining Balance Accuracy**: Replaced naive deduction with `DeadlineAndReminderUtils.computeRemainingLoanAmount` in `DashboardScreen.kt`, correctly accounting for all repayments.
- **Loan Overdue Alert Currency**: Fixed currency resolution in `DeadlineAndReminderUtils.kt` so overdue reminders display the loan's designated currency rather than falling back to default.

## 4. Subscriptions & Auto-Debit
- **Subscription Auto-Debit Catch-Up**: Created `SubscriptionAutoDebitHelper.kt` with a thread-safe mutex and idempotent execution (`sub:<id>:<timestamp>`) to detect overdue renewal cycles upon app launch and generate corresponding ledger entries.
- **Trial Expiration & Renewal Guards**: In `SubscriptionViewModel.kt`, added guards against executing auto-debits for expired trials or paused/archived subscriptions.
- **Custom Reminder Alarm Cleanup**: Enhanced `SubscriptionNotificationScheduler.kt` and `SubscriptionReminderWorker.kt` to cancel custom lead-day alarms from `piggy_deadline_reminder_prefs` when subscriptions are deleted or modified.
- **Multi-Currency Monthly Totals**: In `SubscriptionViewModel.kt` and `SubscriptionsScreen.kt`, converted subscription cycle amounts to `appCurrency` when calculating monthly recurring commitments.

## 5. Wealth & Investments
- **Certificate Maturity Capping**: In `CalculatePortfolioValueUseCase.kt`, capped certificates at their maturity date to prevent continuous post-maturity interest accrual.
- **Realized Profit Calculation**: Fixed negative profit calculation in `SellAssetUseCase.kt` to ensure accurate accounting of capital gains/losses on asset sales.
- **Credit Card Limit Enforcement**: Enforced available credit bounds in `AcquireAssetUseCase.kt` when purchasing gold, silver, or certificates via a card account.

## 6. Goals & Streaks
- **Validation Strings**: Added missing `error_enter_goal_name` and `error_enter_valid_target_amount` strings across `strings.xml`, `values-ar/strings.xml`, and `values-ar-rEG/strings.xml`.
- **Goal Completion Projection**: In `GoalDetailScreen.kt`, fixed average daily saving pace and estimated completion date calculations.
- **UTC Date Normalization**: In `StreakManager.kt` and `DeadlineAndReminderUtils.kt`, normalized date conversions and calendar intervals to UTC to eliminate Daylight Saving Time (DST) hour-drift anomalies.

## 7. SMS Ingestion & Deduplication
- **Boundary Matching on Short Bank Aliases**: Added `matchesTextWithBoundary` in `BankProviderRegistry.kt` checking word and punctuation boundaries for short candidates (`<= 4` chars) so aliases like "we", "bm", "مصر" do not match unrelated words (e.g. "welcome", "مصرف").
- **Decimal Comma Support**: Upgraded `SmsParser.kt` to distinguish decimal commas (`100,50` -> `100.50`) from thousands separators (`1,500.00` -> `1500.00`).
- **Phone Number Exclusion**: Added negative lookahead in `SmsParser.kt` amount regex to ignore 10+ digit mobile phone numbers starting with `01` or `00`.
- **Refund Precedence**: Prioritized refund and reversal keywords ("refund", "refunded", "reversal", "استرداد", "رد مبلغ") before debit detection, classifying them as `DEPOSIT` and `isIncome = true`.
- **Boundary on POS**: Replaced substring check for "pos" with `\bpos\b` word boundary in `SmsParser.kt`.
- **Reference Character Set**: Extended reference regex in `SmsParser.kt` to allow dashes and underscores (`[A-Za-z0-9\-_]{6,25}`).
- **Promotional Keywords**: Removed `"gold"` from `promoKeywords` in `TransactionIngestor.kt` so legitimate gold purchase SMS notifications are ingested.
- **Reference Preservation**: In `TransactionIngestor.kt`, preserved `parsed.reference` instead of overwriting it with internal database UUIDs on duplicate flagging.
- **Same-Source Duplicate Handling**: In `DuplicateDetector.kt`, added same-source duplicate detection for identical raw text or reference within the deduplication window (`DROP_EXACT`) and rapid re-triggers with the same amount (`INSERT_FLAGGED`).

## 8. Cloud Sync & Backup
- **Tombstone Protection in Conflict Resolution**: Updated `applyConflicts` in `SyncManager.kt` across `goals`, `accounts`, `assets`, `subscriptions`, `transactions`, `account_transactions`, `loans`, and `loan_payments` so that local deletions (`local.is_deleted && local.updatedAt >= remote.updatedAt`) are never overwritten by non-deleted remote records.
- **Push Loop Termination Guard**: Added progress check in `SyncManager.kt` to break the push batch loop when no items are accepted, skipped, or conflicted, preventing infinite network loops.
- **Full Backup & Restore Expansion**: Extended `FullBackupData`, JSON import/export, and repository backup methods to include `assets`, `subscriptions`, `journalEntries`, and `postings`.
- **CSV Formula Injection Neutralization**: In `BackupHelper.kt`, sanitized string values starting with `=`, `+`, `-`, or `@` by prepending a quote prefix (`'`), protecting against spreadsheet formula execution upon export.

## 9. AI Chat & Visual Blocks
- **Calendar Bounds in extractTimeframe**: In `AiChatRepository.kt`, updated "today", "yesterday", "this week", "this month", and "this year" to calculate exact calendar boundaries rather than rolling 24-hour windows.
- **Credit Cards Excluded from Liquid Reserves**: In `AiVisualBlockBuilder.kt`, removed `AccountType.CARD` from `liquidTypes` so revolving credit limits are not counted as liquid cash cushion in financial what-if scenarios.

## 10. Spending Velocity ("Orange Pixels") Redesign
- **Calendar-Anchored Columns**: In `SpendingVelocityModels.kt`, monthly columns now dynamically match the exact calendar days of the active month (28, 29, 30, or 31) rather than hardcoded buckets.
- **Elimination of Synthetic Diagonal**: Removed the fake `0.88` diagonal multiplier from both the Compose canvas (`SpendingVelocityScreen.kt`) and the share card generator (`SpendingVelocityShareHelper.kt`).
- **Benchmark Cascade Modes**: Introduced `VelocityBenchmarkMode` with 4 options:
  - `PRIOR_PERIOD`: Matches spend against the identical period one cycle prior.
  - `THREE_PERIOD_AVG`: Computes an average cumulative trajectory across the 3 preceding cycles.
  - `BUDGET_PACE`: Tracks against a linear monthly budget pace.
  - `NONE`: Hides the benchmark silhouette.
- **Time-Normalized Cutoff Interpolation**: Implemented continuous fractional interpolation within the active elapsed bucket for precise pace comparison.
- **Interactive Scrubber Tooltip**: Users can tap or drag horizontally across the pixel matrix canvas to inspect interval spend, cumulative total, benchmark spend, and ahead/behind pace for any bucket.
- **Transfer & Internal Payment Exclusion**: Added an exclusion toggle filtering out internal transfers, credit card payments, and loan synchronization entries.
- **Burn & Projection Indicators**: Added daily burn rate and projected period total statistics for ongoing tracking.
