# Changelog - Subscription Formatting, Transfer Header, Expense/Income UX, Streak Sync & Startup Optimization

## December 18, 2026
- **Subscription Date & Amount Formatting**:
  - Added a shared `formatSubAmount()` helper in `SubscriptionsScreen.kt` that omits `.00` for whole numbers (e.g., `75 USD`) and preserves two decimals only when non-zero (e.g., `75.30 USD`).
  - Applied `formatSubAmount()` across `SubscriptionsScreen.kt`, `SubscriptionDetailScreen.kt`, `SubscriptionViewModel.kt`, and `AiVisualBlockBuilder.kt` (including replacing `"$0.00"` free-trial labels with `"0"`).
  - Switched full month name formats (`MMMM`) to abbreviated month formats (`MMM`, e.g., `15 Dec`) across subscription cards, calendar headers, add/edit renewal dates, detail timelines, and AI subscription cards.
  - Removed the hardcoded `EGP` / `ج.م` label from `egp_per_mo` in `values/strings.xml`, `values-ar/strings.xml`, and `values-ar-rEG/strings.xml` so the monthly recurring expense displays cleanly as `/ mo` (`/ شهر` / `/ شهرياً`) across multi-currency setups.
- **Transfer Screen Floating Back Button**:
  - Removed the `TopAppBar` and "Transfer" title from `TransferMoneyScreen.kt`.
  - Added a floating circular back button styled to match `AiChatScreen.kt` (`Color.White.copy(alpha = 0.80f)`, `BorderStroke(1.dp, Color(0xFFF3D5E5))`, `48.dp` touch target) overlaid at the top start with `statusBarsPadding()`.
- **Expense & Income Screen Cleanup & Egyptian Arabic Normalization**:
  - Replaced both `X` (`Close`) buttons in the `AddTransactionScreen.kt` header with a single `ArrowBack` button on the left and a balanced `48.dp` spacer on the right.
  - Fixed the Step 4 InstaPay fee checkbox label to use `R.string.add_instapay_fee` instead of `R.string.transfer_between_accounts`.
  - Improved horizontal and vertical spacing across Steps 0–4 (`16.dp` outer padding, refined card/button/keypad rhythm, scrollable full quick-suggestion chips in Step 3, and `verticalScroll` containers in Steps 3 & 4).
  - Replaced childish/unnatural Egyptian slang translations in `values-ar-rEG/strings.xml` for Expense/Income labels, actions, placeholders, and categories with natural, standard phrasing.
- **Home Screen Streak Sync Fix**:
  - Added a reactive `streakUpdates: StateFlow<Int>` in `StreakManager.kt` incremented whenever streak dates change (`recordAction`, `removeTodayAction`, `setActionDates`, `clear`, `syncFromCloud`, `rebuildFromRoom`).
  - Updated `PiggyLedgerViewModel.kt` to compute `refreshStreak()` on `Dispatchers.IO`, collect `StreakManager.streakUpdates`, register a `SharedPreferences.OnSharedPreferenceChangeListener` on `piggy_streak_prefs`, and unregister it in `onCleared()`.
  - Updated `StreakAchievementsScreen.kt` to also observe `StreakManager.streakUpdates`.
- **App Launch & Load Time Optimization**:
  - `PiggyLedgerApplication.kt`: cached the saved language lookup once and moved notification channel creation, notification scheduling, legacy WorkManager cleanup, sync diagnostics initialization, periodic/resync scheduling, and network callback registration onto `Dispatchers.IO` while keeping all crash-safety guards intact.
  - `MainActivity.kt`: removed duplicate synchronous notification scheduling, moved widget updates, `PiggyLedgerDatabase.getInstance(...)` / `ViewModelFactory` creation, and `getInitialDestination()` onto `Dispatchers.IO`, and deferred Play Core `AppUpdateManager` registration/check until after the first frame via `window.decorView.post`.
  - `DashboardScreen.kt`: deferred the RevenueCat `getCustomerInfo` call until the profile bottom sheet opens to avoid duplicating the startup check performed by `PiggyLedgerViewModel`.
